package com.example.domain

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import java.security.MessageDigest
import java.util.Locale

enum class LicenseType(val code: String, val labelAr: String) {
    MASTER("M", "تفعيل رئيسي"),
    DEVICE_BOUND("D", "ترخيص جهاز محدد"),
}

sealed interface LicenseVerificationResult {
    data class Activated(val licenseType: LicenseType) : LicenseVerificationResult
    data class InvalidCode(val message: String, val remainingAttempts: Int) : LicenseVerificationResult
    data class LockedOut(val remainingSeconds: Long) : LicenseVerificationResult
}

/**
 * Pluggable license verification contract.
 * Swap [OfflineMasterLicenseVerifier] with a server-backed or asymmetric-key
 * per-device verifier when adding the full licensing control panel later.
 */
interface LicenseVerifier {
    val masterHashSignature: String
    fun verify(rawCode: String, deviceFingerprint: String): LicenseType?
}

/**
 * Default offline verifier for v1 master QR activation codes (`CP1-M-XXXX-XXXX-XXXX`).
 * Stores only the salted SHA-256 hash — the plaintext token is never kept in source code.
 */
class OfflineMasterLicenseVerifier : LicenseVerifier {
    override val masterHashSignature: String = MASTER_HASH_HEX

    override fun verify(rawCode: String, deviceFingerprint: String): LicenseType? {
        val normalized = normalizeActivationCode(rawCode) ?: return null
        // Future hook: handle CP1-D-... per-device signed expiring QR tokens here.
        if (!normalized.startsWith("CP1-M-")) return null

        val computed = sha256Bytes("$MASTER_SALT:$normalized")
        val expected = hexToBytes(MASTER_HASH_HEX)
        return if (MessageDigest.isEqual(computed, expected)) {
            LicenseType.MASTER
        } else {
            null
        }
    }

    companion object {
        private const val MASTER_SALT = "f44aca278adfb573c07345c03c9cd0cc"
        private const val MASTER_HASH_HEX = "8fbb742dbcf7a25b8d3877c7856b89e0688373bc084f420445b9d2410b49d24b"

        /**
         * Normalizes scanned or manually typed activation codes so minor spacing
         * or missing dashes in emergency manual entry still match cleanly.
         */
        fun normalizeActivationCode(raw: String): String? {
            val cleaned = raw.trim()
                .uppercase(Locale.ENGLISH)
                .replace(" ", "")
                .replace("\n", "")
                .replace("\r", "")
                .replace("\t", "")
            if (cleaned.isEmpty()) return null
            val alnum = cleaned.replace("-", "")
            // Standard format: CP1 + M + 12 chars = 16 chars
            return if (alnum.length == 16 && alnum.startsWith("CP1M")) {
                "CP1-M-${alnum.substring(4, 8)}-${alnum.substring(8, 12)}-${alnum.substring(12, 16)}"
            } else {
                cleaned
            }
        }
    }
}

/**
 * Local offline activation receipt store bound to the current Android device fingerprint.
 * Enforces temporary lockout after 5 consecutive failed attempts.
 */
class LicenseStore(
    context: Context,
    private val verifier: LicenseVerifier = OfflineMasterLicenseVerifier(),
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val deviceFingerprint: String by lazy {
        val rawId = readSafeAndroidId(appContext)
        sha256Hex("DEV|$rawId|${appContext.packageName}")
    }

    /** Short human-readable device code displayed on the activation gate for future licensing. */
    val displayDeviceId: String by lazy {
        val chunk = deviceFingerprint.take(8).uppercase(Locale.ENGLISH)
        "CP-${chunk.substring(0, 4)}-${chunk.substring(4, 8)}"
    }

    fun isActivated(): Boolean {
        if (!prefs.getBoolean(KEY_ACTIVATED, false)) return false
        val savedType = prefs.getString(KEY_LICENSE_TYPE, null) ?: return false
        val savedDevice = prefs.getString(KEY_DEVICE_FP, null) ?: return false
        val savedSig = prefs.getString(KEY_ACTIVATION_SIG, null) ?: return false
        if (savedDevice != deviceFingerprint) return false
        val expectedSig = computeReceiptSignature(savedDevice, savedType)
        return MessageDigest.isEqual(hexToBytes(savedSig), hexToBytes(expectedSig))
    }

    fun remainingLockoutSeconds(): Long {
        val until = prefs.getLong(KEY_LOCKED_UNTIL_MS, 0L)
        val remainingMs = until - clockMillis()
        return if (remainingMs > 0L) (remainingMs + 999L) / 1000L else 0L
    }

    fun activate(rawCode: String): LicenseVerificationResult {
        val lockSecs = remainingLockoutSeconds()
        if (lockSecs > 0L) {
            return LicenseVerificationResult.LockedOut(lockSecs)
        }

        val verifiedType = verifier.verify(rawCode, deviceFingerprint)
        if (verifiedType != null) {
            val sig = computeReceiptSignature(deviceFingerprint, verifiedType.code)
            prefs.edit()
                .putBoolean(KEY_ACTIVATED, true)
                .putString(KEY_LICENSE_TYPE, verifiedType.code)
                .putString(KEY_DEVICE_FP, deviceFingerprint)
                .putString(KEY_ACTIVATION_SIG, sig)
                .putLong(KEY_ACTIVATED_AT_MS, clockMillis())
                .remove(KEY_FAILED_ATTEMPTS)
                .remove(KEY_LOCKED_UNTIL_MS)
                .apply()
            return LicenseVerificationResult.Activated(verifiedType)
        }

        val fails = prefs.getInt(KEY_FAILED_ATTEMPTS, 0) + 1
        return if (fails >= MAX_FAILED_ATTEMPTS) {
            val until = clockMillis() + LOCKOUT_DURATION_MS
            prefs.edit()
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putLong(KEY_LOCKED_UNTIL_MS, until)
                .apply()
            LicenseVerificationResult.LockedOut(LOCKOUT_DURATION_MS / 1000L)
        } else {
            prefs.edit().putInt(KEY_FAILED_ATTEMPTS, fails).apply()
            val remaining = MAX_FAILED_ATTEMPTS - fails
            LicenseVerificationResult.InvalidCode(
                message = "رمز التفعيل غير صحيح (متبقي $remaining محاولات)",
                remainingAttempts = remaining,
            )
        }
    }

    private fun computeReceiptSignature(deviceFp: String, licenseTypeCode: String): String {
        return sha256Hex("CP1_ACTIVE|$deviceFp|$licenseTypeCode|${verifier.masterHashSignature}")
    }

    @SuppressLint("HardwareIds")
    private fun readSafeAndroidId(ctx: Context): String {
        return runCatching {
            Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty().ifBlank { "fallback-device" }
    }

    companion object {
        private const val PREFS_NAME = "campharma_license_prefs"
        private const val KEY_ACTIVATED = "is_activated"
        private const val KEY_LICENSE_TYPE = "license_type"
        private const val KEY_DEVICE_FP = "device_fingerprint"
        private const val KEY_ACTIVATION_SIG = "activation_sig"
        private const val KEY_ACTIVATED_AT_MS = "activated_at_ms"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_LOCKED_UNTIL_MS = "locked_until_ms"

        const val MAX_FAILED_ATTEMPTS = 5
        const val LOCKOUT_DURATION_MS = 60_000L
    }
}

private fun sha256Bytes(input: String): ByteArray {
    return MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
}

private fun sha256Hex(input: String): String {
    return sha256Bytes(input).joinToString("") { "%02x".format(it) }
}

private fun hexToBytes(hex: String): ByteArray {
    if (hex.length % 2 != 0) return ByteArray(0)
    return ByteArray(hex.length / 2) { i ->
        hex.substring(i * 2, i * 2 + 2).toIntOrNull(16)?.toByte() ?: 0
    }
}
