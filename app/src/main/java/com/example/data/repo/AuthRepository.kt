package com.example.data.repo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.room.withTransaction
import com.example.data.PharmacyDatabase
import com.example.data.model.PharmacySettings
import com.example.data.model.UserAccount
import com.example.data.model.UserSummary
import com.example.domain.AuthSecurity
import com.example.domain.Permission
import com.example.domain.PermissionsHelper
import com.example.domain.UserRole
import com.example.domain.ValidationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

/**
 * Handles offline local authentication, first-run Admin bootstrap,
 * Admin-only staff account provisioning, RBAC permission updates, and pharmacy branding/logo storage.
 */
class AuthRepository(
    private val database: PharmacyDatabase,
) {
    private val authDao = database.authDao()

    val allUsers: Flow<List<UserSummary>> = authDao.observeAllUsers().map { rows ->
        rows.map { it.toSummary() }
    }

    val hasAdminAccount: Flow<Boolean> = authDao.observeActiveAdminCount().map { count ->
        count > 0
    }

    val pharmacySettings: Flow<PharmacySettings> = authDao.observePharmacySettings().map {
        it ?: PharmacySettings()
    }

    /**
     * One-time initial bootstrap: creates the very first ADMIN account and optional pharmacy branding.
     * Strictly fails if ANY admin account already exists to prevent takeover.
     */
    suspend fun bootstrapAdminAccount(
        displayName: String,
        username: String,
        password: String,
        pharmacyName: String,
        logoPath: String = "",
    ): RepoResult<UserSummary> = withContext(Dispatchers.IO) {
        val cleanDisplay = displayName.trim()
        val cleanUsername = AuthSecurity.normalizeUsername(username)
        val cleanPharmacyName = pharmacyName.trim().ifEmpty { "صيدليتي" }

        if (cleanDisplay.length < 2) {
            return@withContext RepoResult.Error("يرجى إدخال اسم المدير بالكامل")
        }
        when (val uCheck = AuthSecurity.validateUsername(cleanUsername)) {
            is ValidationResult.Invalid -> return@withContext RepoResult.Error(uCheck.message)
            ValidationResult.Valid -> Unit
        }
        when (val pCheck = AuthSecurity.validateStrongPassword(password)) {
            is ValidationResult.Invalid -> return@withContext RepoResult.Error(pCheck.message)
            ValidationResult.Valid -> Unit
        }

        val passwordHash = AuthSecurity.hashPassword(password)
        return@withContext try {
            val created = database.withTransaction {
                if (authDao.getTotalAdminCount() > 0) {
                    throw IllegalStateException("تم إنشاء حساب المدير مسبقاً ولا يمكن تكرار التهيئة")
                }
                val now = System.currentTimeMillis()
                val adminEntity = UserAccount(
                    username = cleanUsername,
                    displayName = cleanDisplay,
                    role = UserRole.ADMIN.name,
                    passwordHash = passwordHash,
                    permissionsCsv = PermissionsHelper.serialize(PermissionsHelper.allPermissions),
                    isActive = true,
                    failedAttempts = 0,
                    lockedUntilMillis = 0L,
                    createdAtMillis = now,
                    lastLoginAtMillis = now,
                )
                val id = authDao.insertUser(adminEntity)
                authDao.upsertPharmacySettings(
                    PharmacySettings(
                        id = PharmacySettings.SINGLETON_ID,
                        pharmacyName = cleanPharmacyName,
                        logoPath = logoPath.trim(),
                        updatedAtMillis = now,
                    ),
                )
                adminEntity.copy(id = id).toSummary()
            }
            RepoResult.Success(created)
        } catch (e: Exception) {
            RepoResult.Error(e.localizedMessage ?: "تعذر إنشاء حساب المدير")
        }
    }

    /**
     * Authenticates a user with constant-time PBKDF2 verification and persistent lockout protection.
     */
    suspend fun login(
        rawUsername: String,
        password: String,
        nowMillis: Long = System.currentTimeMillis(),
    ): RepoResult<UserSummary> = withContext(Dispatchers.IO) {
        val username = AuthSecurity.normalizeUsername(rawUsername)
        if (username.isEmpty() || password.isEmpty()) {
            return@withContext RepoResult.Error("يرجى إدخال اسم المستخدم وكلمة المرور")
        }
        val user = authDao.getUserByUsername(username)
            ?: return@withContext RepoResult.Error("بيانات الدخول غير صحيحة")

        if (!user.isActive) {
            return@withContext RepoResult.Error("هذا الحساب موقوف حالياً. راجع مدير النظام")
        }
        if (AuthSecurity.isAccountLocked(user.lockedUntilMillis, nowMillis)) {
            val seconds = AuthSecurity.remainingLockSeconds(user.lockedUntilMillis, nowMillis)
            val minutes = (seconds / 60L).coerceAtLeast(1L)
            return@withContext RepoResult.Error("الحساب مقفل مؤقتاً بسبب محاولات خاطئة متكررة. حاول بعد $minutes دقيقة")
        }

        val valid = AuthSecurity.verifyPassword(password, user.passwordHash)
        if (!valid) {
            val outcome = AuthSecurity.computeFailedAttemptState(user.failedAttempts, nowMillis)
            authDao.updateLoginAttempts(user.id, outcome.failedAttempts, outcome.lockedUntilMillis)
            return@withContext if (outcome.justLocked) {
                RepoResult.Error("تم قفل الحساب مؤقتاً لمدة 5 دقائق بعد ${AuthSecurity.MAX_FAILED_ATTEMPTS} محاولات خاطئة")
            } else {
                val left = (AuthSecurity.MAX_FAILED_ATTEMPTS - outcome.failedAttempts).coerceAtLeast(1)
                RepoResult.Error("بيانات الدخول غير صحيحة (متبقٍ $left محاولات قبل القفل المؤقت)")
            }
        }

        authDao.recordSuccessfulLogin(user.id, nowMillis)
        RepoResult.Success(
            user.copy(
                failedAttempts = 0,
                lockedUntilMillis = 0L,
                lastLoginAtMillis = nowMillis,
            ).toSummary(),
        )
    }

    suspend fun createStaffAccount(
        actor: UserSummary?,
        displayName: String,
        username: String,
        password: String,
        role: UserRole,
        permissions: Set<Permission>,
    ): RepoResult<UserSummary> = withContext(Dispatchers.IO) {
        if (!isAuthorizedAdmin(actor)) {
            return@withContext RepoResult.Error("إضافة العاملين متاحة لحساب المدير فقط")
        }
        val cleanDisplay = displayName.trim()
        val cleanUsername = AuthSecurity.normalizeUsername(username)
        if (cleanDisplay.length < 2) {
            return@withContext RepoResult.Error("يرجى إدخال اسم الموظف")
        }
        when (val uCheck = AuthSecurity.validateUsername(cleanUsername)) {
            is ValidationResult.Invalid -> return@withContext RepoResult.Error(uCheck.message)
            ValidationResult.Valid -> Unit
        }
        when (val pCheck = AuthSecurity.validateStrongPassword(password)) {
            is ValidationResult.Invalid -> return@withContext RepoResult.Error(pCheck.message)
            ValidationResult.Valid -> Unit
        }
        if (authDao.getUserByUsername(cleanUsername) != null) {
            return@withContext RepoResult.Error("اسم المستخدم مسجل مسبقاً")
        }

        val effectivePerms = if (role == UserRole.ADMIN) {
            PermissionsHelper.allPermissions
        } else {
            permissions - Permission.MANAGE_STAFF
        }
        val passwordHash = AuthSecurity.hashPassword(password)
        return@withContext try {
            val entity = UserAccount(
                username = cleanUsername,
                displayName = cleanDisplay,
                role = role.name,
                passwordHash = passwordHash,
                permissionsCsv = PermissionsHelper.serialize(effectivePerms),
                isActive = true,
                createdAtMillis = System.currentTimeMillis(),
            )
            val id = authDao.insertUser(entity)
            RepoResult.Success(entity.copy(id = id).toSummary())
        } catch (e: Exception) {
            RepoResult.Error(e.localizedMessage ?: "تعذر إنشاء حساب الموظف")
        }
    }

    suspend fun updateStaffPermissions(
        actor: UserSummary?,
        userId: Long,
        displayName: String,
        role: UserRole,
        permissions: Set<Permission>,
    ): RepoResult<Unit> = withContext(Dispatchers.IO) {
        if (!isAuthorizedAdmin(actor)) {
            return@withContext RepoResult.Error("تعديل الصلاحيات متاح لحساب المدير فقط")
        }
        val target = authDao.getUserById(userId)
            ?: return@withContext RepoResult.Error("الحساب غير موجود")
        val cleanDisplay = displayName.trim().ifEmpty { target.displayName }

        if (PermissionsHelper.parseRole(target.role) == UserRole.ADMIN && role != UserRole.ADMIN) {
            if (authDao.getActiveAdminCount() <= 1 && target.isActive) {
                return@withContext RepoResult.Error("لا يمكن تغيير صلاحية آخر مدير نشط في النظام")
            }
        }

        val effectivePerms = if (role == UserRole.ADMIN) {
            PermissionsHelper.allPermissions
        } else {
            permissions - Permission.MANAGE_STAFF
        }
        authDao.updateUserProfileAndPermissions(
            id = userId,
            displayName = cleanDisplay,
            role = role.name,
            permissionsCsv = PermissionsHelper.serialize(effectivePerms),
        )
        RepoResult.Success(Unit)
    }

    suspend fun toggleStaffActive(
        actor: UserSummary?,
        userId: Long,
        isActive: Boolean,
    ): RepoResult<Unit> = withContext(Dispatchers.IO) {
        if (!isAuthorizedAdmin(actor)) {
            return@withContext RepoResult.Error("تفعيل أو إيقاف الحسابات متاح للمدير فقط")
        }
        val target = authDao.getUserById(userId)
            ?: return@withContext RepoResult.Error("الحساب غير موجود")
        if (!isActive && PermissionsHelper.parseRole(target.role) == UserRole.ADMIN) {
            if (authDao.getActiveAdminCount() <= 1 && target.isActive) {
                return@withContext RepoResult.Error("لا يمكن إيقاف آخر حساب مدير نشط")
            }
        }
        authDao.updateActiveStatus(userId, isActive)
        RepoResult.Success(Unit)
    }

    suspend fun unlockAccount(
        actor: UserSummary?,
        userId: Long,
    ): RepoResult<Unit> = withContext(Dispatchers.IO) {
        if (!isAuthorizedAdmin(actor)) {
            return@withContext RepoResult.Error("فك قفل الحساب متاح للمدير فقط")
        }
        authDao.updateLoginAttempts(userId, 0, 0L)
        RepoResult.Success(Unit)
    }

    suspend fun resetStaffPassword(
        actor: UserSummary?,
        userId: Long,
        newPassword: String,
    ): RepoResult<Unit> = withContext(Dispatchers.IO) {
        if (!isAuthorizedAdmin(actor)) {
            return@withContext RepoResult.Error("إعادة تعيين كلمة المرور متاحة للمدير فقط")
        }
        when (val pCheck = AuthSecurity.validateStrongPassword(newPassword)) {
            is ValidationResult.Invalid -> return@withContext RepoResult.Error(pCheck.message)
            ValidationResult.Valid -> Unit
        }
        if (authDao.getUserById(userId) == null) {
            return@withContext RepoResult.Error("الحساب غير موجود")
        }
        val newHash = AuthSecurity.hashPassword(newPassword)
        authDao.updatePasswordHash(userId, newHash)
        RepoResult.Success(Unit)
    }

    suspend fun deleteStaffAccount(
        actor: UserSummary?,
        userId: Long,
    ): RepoResult<Unit> = withContext(Dispatchers.IO) {
        if (!isAuthorizedAdmin(actor)) {
            return@withContext RepoResult.Error("حذف الحسابات متاح للمدير فقط")
        }
        val target = authDao.getUserById(userId)
            ?: return@withContext RepoResult.Error("الحساب غير موجود")
        if (target.id == actor?.id) {
            return@withContext RepoResult.Error("لا يمكنك حذف حسابك النشط حالياً")
        }
        if (PermissionsHelper.parseRole(target.role) == UserRole.ADMIN && authDao.getActiveAdminCount() <= 1 && target.isActive) {
            return@withContext RepoResult.Error("لا يمكن حذف آخر حساب مدير نشط")
        }
        authDao.deleteUserById(userId)
        RepoResult.Success(Unit)
    }

    suspend fun updatePharmacyBranding(
        actor: UserSummary?,
        pharmacyName: String,
        logoPath: String?,
    ): RepoResult<PharmacySettings> = withContext(Dispatchers.IO) {
        if (!isAuthorizedAdmin(actor)) {
            return@withContext RepoResult.Error("تعديل اسم أو شعار الصيدلية متاح للمدير فقط")
        }
        val current = authDao.getPharmacySettings() ?: PharmacySettings()
        val updated = current.copy(
            pharmacyName = pharmacyName.trim().ifEmpty { current.pharmacyName.ifEmpty { "صيدليتي" } },
            logoPath = logoPath?.trim() ?: current.logoPath,
            updatedAtMillis = System.currentTimeMillis(),
        )
        authDao.upsertPharmacySettings(updated)
        RepoResult.Success(updated)
    }

    /**
     * Imports a user-selected image via zero-permission Photo Picker URI,
     * validates size/type safely, downscales if needed, and stores inside app-private filesDir.
     */
    suspend fun saveLogoFromUri(
        context: Context,
        uri: Uri,
        fileName: String = LOGO_FILE_NAME,
    ): RepoResult<String> = withContext(Dispatchers.IO) {
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        if (safeName.isEmpty() || safeName.contains("..")) {
            return@withContext RepoResult.Error("اسم ملف الشعار غير صالح")
        }
        return@withContext try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_LOGO_BYTES) {
                        return@withContext RepoResult.Error("حجم الشعار كبير جداً (الحد الأقصى 5 ميجابايت)")
                    }
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            } ?: return@withContext RepoResult.Error("تعذر قراءة الصورة المختارة")

            if (bytes.isEmpty()) {
                return@withContext RepoResult.Error("ملف الصورة فارغ")
            }

            // Decode to confirm valid image format and avoid spoofed files
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return@withContext RepoResult.Error("الملف المختار ليس صورة صالحة")
            }

            val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_LOGO_DIMENSION_PX)
            val decoded = BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size,
                BitmapFactory.Options().apply { inSampleSize = sampleSize },
            ) ?: return@withContext RepoResult.Error("تعذر معالجة صورة الشعار")

            val brandingDir = File(context.filesDir, BRANDING_DIR).apply { mkdirs() }
            val destFile = File(brandingDir, safeName)
            if (!destFile.canonicalPath.startsWith(brandingDir.canonicalPath + File.separator)) {
                return@withContext RepoResult.Error("مسار الحفظ غير آمن")
            }

            FileOutputStream(destFile).use { fos ->
                decoded.compress(Bitmap.CompressFormat.PNG, 92, fos)
                fos.flush()
            }
            decoded.recycle()
            RepoResult.Success(destFile.absolutePath)
        } catch (e: Exception) {
            RepoResult.Error("تعذر حفظ الشعار: ${e.localizedMessage ?: "خطأ"}")
        }
    }

    private fun isAuthorizedAdmin(actor: UserSummary?): Boolean =
        actor != null && actor.isActive && actor.isAdmin && actor.hasPermission(Permission.MANAGE_STAFF)

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        while ((width / sample) > maxDim * 2 || (height / sample) > maxDim * 2) {
            sample *= 2
        }
        return sample
    }

    companion object {
        private const val BRANDING_DIR = "branding"
        private const val LOGO_FILE_NAME = "pharmacy_logo.png"
        private const val MAX_LOGO_BYTES = 5 * 1024 * 1024
        private const val MAX_LOGO_DIMENSION_PX = 512
    }
}
