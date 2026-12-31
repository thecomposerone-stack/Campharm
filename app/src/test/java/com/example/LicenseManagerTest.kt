package com.example

import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.example.domain.LicenseStore
import com.example.domain.LicenseType
import com.example.domain.LicenseVerificationResult
import com.example.domain.LicenseVerifier
import com.example.domain.OfflineMasterLicenseVerifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LicenseManagerTest {

    private lateinit var context: Context
    private var nowMs: Long = 1_700_000_000_000L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("campharma_license_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        Settings.Secure.putString(context.contentResolver, Settings.Secure.ANDROID_ID, "device-alpha-01")
    }

    @Test
    fun `normalizeActivationCode handles whitespace lowercase and missing dashes`() {
        assertEquals(
            "CP1-M-ABCD-1234-WXYZ",
            OfflineMasterLicenseVerifier.normalizeActivationCode("  cp1mabcd1234wxyz \n "),
        )
        assertEquals(
            "CP1-M-ABCD-1234-WXYZ",
            OfflineMasterLicenseVerifier.normalizeActivationCode("cp1-m-abcd 1234-wxyz"),
        )
        assertNull(OfflineMasterLicenseVerifier.normalizeActivationCode("   "))
    }

    @Test
    fun `default offline verifier rejects invalid and unimplemented device tokens`() {
        val verifier = OfflineMasterLicenseVerifier()
        assertNull(verifier.verify("WRONG-CODE", "fp"))
        assertNull(verifier.verify("CP1-D-ABCD-1234-WXYZ", "fp"))
        assertNull(verifier.verify("CP1-M-0000-0000-0000", "fp"))
    }

    @Test
    fun `license store activates binds to device fingerprint and rejects copied prefs`() {
        val fakeVerifier = object : LicenseVerifier {
            override val masterHashSignature: String = "test-sig-v1"
            override fun verify(rawCode: String, deviceFingerprint: String): LicenseType? {
                return if (rawCode == "TEST-VALID") LicenseType.MASTER else null
            }
        }
        val store = LicenseStore(context, verifier = fakeVerifier, clockMillis = { nowMs })
        assertFalse(store.isActivated())
        assertTrue(store.displayDeviceId.startsWith("CP-"))

        val result = store.activate("TEST-VALID")
        assertTrue(result is LicenseVerificationResult.Activated)
        assertTrue(store.isActivated())

        // Simulate prefs restored onto a different device with a different ANDROID_ID
        Settings.Secure.putString(context.contentResolver, Settings.Secure.ANDROID_ID, "device-beta-99")
        val clonedDeviceStore = LicenseStore(context, verifier = fakeVerifier, clockMillis = { nowMs })
        assertFalse(clonedDeviceStore.isActivated())
    }

    @Test
    fun `five failed attempts trigger 60 second persisted lockout then recover`() {
        val fakeVerifier = object : LicenseVerifier {
            override val masterHashSignature: String = "test-sig-v1"
            override fun verify(rawCode: String, deviceFingerprint: String): LicenseType? {
                return if (rawCode == "TEST-VALID") LicenseType.MASTER else null
            }
        }
        val store = LicenseStore(context, verifier = fakeVerifier, clockMillis = { nowMs })

        repeat(4) { idx ->
            val res = store.activate("BAD-$idx")
            assertTrue(res is LicenseVerificationResult.InvalidCode)
            assertEquals(4 - idx, (res as LicenseVerificationResult.InvalidCode).remainingAttempts)
        }

        val locked = store.activate("BAD-FINAL")
        assertTrue(locked is LicenseVerificationResult.LockedOut)
        assertEquals(60L, (locked as LicenseVerificationResult.LockedOut).remainingSeconds)

        // Even the valid code is blocked during lockout
        val blockedValid = store.activate("TEST-VALID")
        assertTrue(blockedValid is LicenseVerificationResult.LockedOut)

        // Re-instantiating store preserves lockout
        nowMs += 20_000L
        val reopened = LicenseStore(context, verifier = fakeVerifier, clockMillis = { nowMs })
        assertEquals(40L, reopened.remainingLockoutSeconds())

        // After 60 seconds, valid code succeeds
        nowMs += 41_000L
        assertEquals(0L, reopened.remainingLockoutSeconds())
        assertTrue(reopened.activate("TEST-VALID") is LicenseVerificationResult.Activated)
        assertTrue(reopened.isActivated())
    }
}
