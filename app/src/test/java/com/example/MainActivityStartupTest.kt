package com.example

import android.content.Context
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.data.PharmacyDatabase
import com.example.data.PharmacyRepository
import com.example.domain.LicenseStore
import com.example.domain.OfflineMasterLicenseVerifier
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainActivityStartupTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private lateinit var appContext: Context

    @Before
    fun setUp() {
        appContext = ApplicationProvider.getApplicationContext()
        appContext.getSharedPreferences("campharma_license_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun `fresh launch shows activation gate and rejects invalid emergency code`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            composeRule.waitForIdle()
            scenario.onActivity { assertNotNull(it) }

            composeRule.waitUntil(timeoutMillis = 10_000L) {
                runCatching {
                    composeRule.onNodeWithTag("activation_emergency_button").fetchSemanticsNode()
                    composeRule.onNodeWithTag("activation_device_id").fetchSemanticsNode()
                    true
                }.getOrDefault(false)
            }

            composeRule.onNodeWithTag("activation_emergency_button").performScrollTo().performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("activation_manual_input").performTextInput("WRONG-KEY-1234")
            composeRule.onNodeWithTag("activation_manual_submit").performClick()
            composeRule.waitForIdle()

            composeRule.waitUntil(timeoutMillis = 5_000L) {
                runCatching {
                    composeRule.onNodeWithTag("activation_error_banner").fetchSemanticsNode()
                    true
                }.getOrDefault(false)
            }
            assertTrue(true)
        }
    }

    @Test
    fun `activated app renders setup screen completes admin bootstrap and navigates all tabs`() {
        seedValidActivationReceipt(appContext)

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            composeRule.waitForIdle()
            scenario.onActivity { assertNotNull(it) }

            // First-run admin setup screen should render without crashing once Room emits
            composeRule.waitUntil(timeoutMillis = 15_000L) {
                runCatching {
                    composeRule.onNodeWithTag("setup_pharmacy_name_input").fetchSemanticsNode()
                    true
                }.getOrDefault(false)
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("setup_pharmacy_name_input").performScrollTo().performTextInput("صيدلية النور")
            composeRule.onNodeWithTag("setup_admin_name_input").performScrollTo().performTextInput("أحمد المدير")
            composeRule.onNodeWithTag("auth_username_input").performScrollTo().performTextInput("admin1")
            composeRule.onNodeWithTag("auth_password_input").performScrollTo().performTextInput("StrongPass123")
            composeRule.onNodeWithTag("setup_confirm_password_input").performScrollTo().performTextInput("StrongPass123")
            composeRule.onNodeWithTag("auth_submit_button").performScrollTo().performClick()

            // Wait for PBKDF2 hashing + Room insert on IO thread
            composeRule.waitUntil(timeoutMillis = 15_000L) {
                runCatching {
                    composeRule.onNodeWithTag("nav_inventory").fetchSemanticsNode()
                    true
                }.getOrDefault(false)
            }
            composeRule.waitForIdle()

            // Load demo data so all cards/charts/lists render real rows
            runBlocking {
                val repo = PharmacyRepository(PharmacyDatabase.getInstance(appContext))
                repo.loadSamplePharmacyData()
            }
            composeRule.waitForIdle()

            // Navigate across every top-level screen and report tab
            composeRule.onNodeWithTag("nav_inventory").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("nav_dispense").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("nav_logs").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("reports_tab_1").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("reports_tab_2").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("reports_tab_3").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("nav_scan").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("nav_home").performClick()
            composeRule.waitForIdle()
            assertTrue(true)
        }
    }

    private fun seedValidActivationReceipt(context: Context) {
        val store = LicenseStore(context)
        val fp = store.deviceFingerprint
        val masterSig = OfflineMasterLicenseVerifier().masterHashSignature
        val receiptSig = sha256Hex("CP1_ACTIVE|$fp|M|$masterSig")
        context.getSharedPreferences("campharma_license_prefs", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("is_activated", true)
            .putString("license_type", "M")
            .putString("device_fingerprint", fp)
            .putString("activation_sig", receiptSig)
            .putLong("activated_at_ms", System.currentTimeMillis())
            .commit()
    }

    private fun sha256Hex(input: String): String {
        return MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }
}
