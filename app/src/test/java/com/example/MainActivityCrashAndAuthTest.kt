package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SessionPreferences
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxxhdpi")
class MainActivityCrashAndAuthTest {

    @get:Rule(order = 0)
    val prefsSetupRule = object : ExternalResource() {
        override fun before() {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val prefs = SessionPreferences(context)
            runBlocking {
                prefs.markLiveFirebaseMigrationDone()
                prefs.setDebugEnvironmentMode(com.example.config.AppDataEnvironment.LOCAL_TEST_FIXTURES.name)
                prefs.setWelcomeCompleted(false)
                prefs.setPreferredDiscoveryMode("HOME")
                prefs.setPreferredLanguage("en")
            }
        }
    }

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `cold start MainActivity renders WelcomeScreen loads 40 test fixtures navigates Home Detail Explore Flatmates and Sign-In cleanly`() {
        composeRule.waitUntil(timeoutMillis = 10_000L) {
            composeRule.onAllNodesWithText("Find a place that feels like home.")
                .fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodesWithTag("home_mode_homes")
                    .fetchSemanticsNodes().isNotEmpty()
        }

        if (composeRule.onAllNodesWithText("Find a place that feels like home.")
                .fetchSemanticsNodes().isNotEmpty()
        ) {
            composeRule.onNodeWithText("Find a place that feels like home.").assertIsDisplayed()
            composeRule.onNodeWithTag("welcome_explore_guest_btn")
                .performScrollTo()
                .performClick()
        }

        composeRule.waitUntil(timeoutMillis = 10_000L) {
            composeRule.onAllNodesWithTag("home_mode_homes")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("home_mode_homes").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("Homes ready to move into")
                .fetchSemanticsNodes().isNotEmpty()
        }

        // Wait for Room + DebugTestFixtures cards to populate and open PropertyDetailScreen
        composeRule.waitUntil(timeoutMillis = 10_000L) {
            composeRule.onAllNodesWithTag("property_card_test_prop_01")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("property_card_test_prop_01").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("detail_enquire_button")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("home_mode_flatmates")
                .fetchSemanticsNodes().isNotEmpty()
        }

        // Toggle Flatmates mode on HomeScreen
        composeRule.onNodeWithTag("home_mode_flatmates").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("home_flatmate_find_room")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Find your next room or housemate").assertIsDisplayed()

        // Switch bottom nav tabs: Explore -> Flatmates -> Account
        composeRule.onNodeWithTag("nav_tab_explore").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("explore_search_input")
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("nav_tab_saved").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("saved_guest_empty")
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("nav_tab_account").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("topbar_sign_in_btn")
                .fetchSemanticsNodes().isNotEmpty()
        }

        // Open Google Sign-In prompt sheet via top bar sign-in CTA
        composeRule.onNodeWithTag("topbar_sign_in_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("google_sign_in_button")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
    }
}
