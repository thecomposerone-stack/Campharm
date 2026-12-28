package com.example.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.Medicine
import com.example.data.repo.RepoResult
import com.example.domain.AuthSecurity
import com.example.domain.Permission
import com.example.domain.PermissionsHelper
import com.example.domain.UserRole
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthRepositoryRobolectricTest {

    private lateinit var database: PharmacyDatabase
    private lateinit var repository: PharmacyRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PharmacyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = PharmacyRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `bootstrapAdminAccount succeeds once and blocks second bootstrap`() = runBlocking {
        assertFalse(repository.hasAdminAccount.first())

        val first = repository.auth.bootstrapAdminAccount(
            displayName = "المدير العام",
            username = "admin",
            password = "StrongPassword1",
            pharmacyName = "صيدلية النور",
            logoPath = "/files/branding/pharmacy_logo.png",
        )
        assertTrue(first is RepoResult.Success)
        assertTrue(repository.hasAdminAccount.first())

        val settings = repository.pharmacySettings.first()
        assertEquals("صيدلية النور", settings.pharmacyName)
        assertEquals("/files/branding/pharmacy_logo.png", settings.logoPath)

        val second = repository.auth.bootstrapAdminAccount(
            displayName = "مهاجم",
            username = "hacker",
            password = "StrongPassword2",
            pharmacyName = "مزيفة",
        )
        assertTrue(second is RepoResult.Error)
    }

    @Test
    fun `login locks account after 5 failed attempts and admin can unlock`() = runBlocking {
        val admin = (repository.auth.bootstrapAdminAccount(
            displayName = "د. أحمد",
            username = "admin",
            password = "AdminPass123",
            pharmacyName = "صيدلية الشفاء",
        ) as RepoResult.Success).value

        val staff = (repository.auth.createStaffAccount(
            actor = admin,
            displayName = "محمد كاشير",
            username = "cashier1",
            password = "StaffPass123",
            role = UserRole.CASHIER,
            permissions = PermissionsHelper.defaultPermissionsFor(UserRole.CASHIER),
        ) as RepoResult.Success).value

        val baseTime = 2_000_000L
        repeat(AuthSecurity.MAX_FAILED_ATTEMPTS) {
            val fail = repository.auth.login("cashier1", "WrongPass9", nowMillis = baseTime + it)
            assertTrue(fail is RepoResult.Error)
        }

        // Even right password must fail while locked
        val lockedAttempt = repository.auth.login("cashier1", "StaffPass123", nowMillis = baseTime + 1_000L)
        assertTrue(lockedAttempt is RepoResult.Error)

        // Admin unlocks -> right password succeeds
        assertTrue(repository.auth.unlockAccount(admin, staff.id) is RepoResult.Success)
        val unlockedAttempt = repository.auth.login("cashier1", "StaffPass123", nowMillis = baseTime + 2_000L)
        assertTrue(unlockedAttempt is RepoResult.Success)
    }

    @Test
    fun `only admin can create staff and RBAC guards sensitive repository mutations`() = runBlocking {
        val admin = (repository.auth.bootstrapAdminAccount(
            displayName = "د. سارة",
            username = "admin",
            password = "AdminPass123",
            pharmacyName = "صيدلية الأمل",
        ) as RepoResult.Success).value

        val cashier = (repository.auth.createStaffAccount(
            actor = admin,
            displayName = "موظف مبيعات",
            username = "seller",
            password = "SellerPass123",
            role = UserRole.CASHIER,
            permissions = setOf(Permission.SELL, Permission.MANAGE_STAFF), // MANAGE_STAFF must be stripped!
        ) as RepoResult.Success).value

        assertFalse(cashier.hasPermission(Permission.MANAGE_STAFF))
        assertTrue(cashier.hasPermission(Permission.SELL))

        // Non-admin attempting to create another staff account must fail
        val forbiddenCreate = repository.auth.createStaffAccount(
            actor = cashier,
            displayName = "موظف غير مصرح",
            username = "unauth",
            password = "ValidPass123",
            role = UserRole.PHARMACIST,
            permissions = setOf(Permission.SELL),
        )
        assertTrue(forbiddenCreate is RepoResult.Error)

        // Non-admin cashier cannot add medicines
        val forbiddenMed = repository.addMedicine(
            Medicine(name = "دواء اختبار", barcode = "123456", costPrice = 5.0, salePrice = 10.0, quantity = 5),
            actor = cashier,
        )
        assertTrue(forbiddenMed is RepoResult.Error)

        // Admin can add medicines and backup JSON must never contain password hashes
        assertTrue(
            repository.addMedicine(
                Medicine(name = "دواء مسموح", barcode = "654321", costPrice = 5.0, salePrice = 10.0, quantity = 5),
                actor = admin,
            ) is RepoResult.Success,
        )

        val backup = (repository.createBackupJsonString(actor = admin) as RepoResult.Success).value
        assertFalse(backup.contains("pbkdf2"))
        assertFalse(backup.contains("passwordHash"))
        assertFalse(backup.contains("AdminPass123"))

        // Restoring backup must preserve existing admin account
        assertTrue(repository.restoreFromBackupJson(backup, actor = admin) is RepoResult.Success)
        assertTrue(repository.hasAdminAccount.first())
    }
}
