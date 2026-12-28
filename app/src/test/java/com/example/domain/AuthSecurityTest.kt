package com.example.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthSecurityTest {

    @Test
    fun `hashPassword uses unique salt and verifies matching password only`() {
        val hash1 = AuthSecurity.hashPassword("Pharma2026", iterations = 10_000)
        val hash2 = AuthSecurity.hashPassword("Pharma2026", iterations = 10_000)

        assertNotEquals("Salted hashes must differ for same password", hash1, hash2)
        assertTrue(AuthSecurity.verifyPassword("Pharma2026", hash1))
        assertTrue(AuthSecurity.verifyPassword("Pharma2026", hash2))
        assertFalse(AuthSecurity.verifyPassword("WrongPass1", hash1))
        assertFalse(AuthSecurity.verifyPassword("", hash1))
        assertFalse(AuthSecurity.verifyPassword("Pharma2026", "corrupted"))
    }

    @Test
    fun `validateUsername and validateStrongPassword enforce expected rules`() {
        assertTrue(AuthSecurity.validateUsername("admin") is ValidationResult.Valid)
        assertTrue(AuthSecurity.validateUsername("pharma.user_1") is ValidationResult.Valid)
        assertTrue(AuthSecurity.validateUsername("ab") is ValidationResult.Invalid)
        assertTrue(AuthSecurity.validateUsername("bad user!") is ValidationResult.Invalid)

        assertTrue(AuthSecurity.validateStrongPassword("1234567") is ValidationResult.Invalid)
        assertTrue(AuthSecurity.validateStrongPassword("abcdefgh") is ValidationResult.Invalid)
        assertTrue(AuthSecurity.validateStrongPassword("12345678") is ValidationResult.Invalid)
        assertTrue(AuthSecurity.validateStrongPassword("Pharma12") is ValidationResult.Valid)
    }

    @Test
    fun `computeFailedAttemptState locks account on fifth consecutive failure`() {
        val now = 1_000_000L
        var state = AuthSecurity.computeFailedAttemptState(0, now)
        assertEquals(1, state.failedAttempts)
        assertFalse(state.justLocked)

        state = AuthSecurity.computeFailedAttemptState(3, now)
        assertEquals(4, state.failedAttempts)
        assertFalse(state.justLocked)

        state = AuthSecurity.computeFailedAttemptState(4, now)
        assertEquals(5, state.failedAttempts)
        assertTrue(state.justLocked)
        assertTrue(AuthSecurity.isAccountLocked(state.lockedUntilMillis, now + 10_000L))
        assertFalse(AuthSecurity.isAccountLocked(state.lockedUntilMillis, state.lockedUntilMillis + 1L))
    }

    @Test
    fun `non-admin effectivePermissions never include MANAGE_STAFF even if tampered`() {
        val tamperedCsv = "SELL,MANAGE_STAFF,VOID_INVOICES"
        assertFalse(
            PermissionsHelper.hasPermission(UserRole.CASHIER, tamperedCsv, Permission.MANAGE_STAFF),
        )
        assertTrue(
            PermissionsHelper.hasPermission(UserRole.CASHIER, tamperedCsv, Permission.SELL),
        )
        assertTrue(
            PermissionsHelper.hasPermission(UserRole.ADMIN, "", Permission.MANAGE_STAFF),
        )
    }
}
