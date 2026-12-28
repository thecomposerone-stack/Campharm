package com.example

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.PharmacyDatabase
import com.example.data.PharmacyRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainActivityStartupTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `main activity launches renders setup screen completes admin bootstrap and navigates all tabs`() {
        composeRule.waitForIdle()
        assertNotNull(composeRule.activity)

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
            val repo = PharmacyRepository(PharmacyDatabase.getInstance(composeRule.activity.applicationContext))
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
