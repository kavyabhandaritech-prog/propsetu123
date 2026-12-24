package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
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

    private fun waitForTag(tag: String) {
        composeRule.waitUntil(timeoutMillis = 10_000L) {
            composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `cold start opens the station screen then Saved Account and Sign-In cleanly`() {
        // Guests land straight on "Which station?" with no welcome wall in front of it.
        waitForTag("station_ask")
        composeRule.onNodeWithTag("station_ask").assertIsDisplayed()
        composeRule.onNodeWithTag("station_search").assertIsDisplayed()
        composeRule.onNodeWithTag("station_kind_flat").performClick()
        composeRule.onNodeWithTag("station_kind_all").performClick()

        composeRule.onNodeWithTag("nav_tab_saved").performClick()
        waitForTag("station_saved")
        composeRule.onNodeWithTag("nav_tab_home").performClick()
        waitForTag("station_ask")

        composeRule.onNodeWithTag("nav_tab_account").performClick()
        waitForTag("topbar_sign_in_btn")
        composeRule.onNodeWithTag("topbar_sign_in_btn").performClick()
        waitForTag("google_sign_in_button")
        composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
    }
}
