package com.nishant.cleanerpro

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CleanerProUiTest {

  @get:Rule
  val composeRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun `hero splash transitions to landing, skips onboarding, and navigates across all 5 tabs`() {
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("hero_splash_skip").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("start_cleaning_button").assertIsDisplayed().performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("skip_onboarding_button").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("deep_scan_button").assertIsDisplayed()

    composeRule.onNodeWithTag("nav_clean").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithText("Smart Clean").assertIsDisplayed()

    composeRule.onNodeWithTag("nav_files").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithText("File Manager").assertIsDisplayed()

    composeRule.onNodeWithTag("nav_apps").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithText("Device Suite").assertIsDisplayed()

    composeRule.onNodeWithTag("nav_settings").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithText("Settings").assertIsDisplayed()

    composeRule.onNodeWithTag("nav_home").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("deep_scan_button").assertIsDisplayed()
  }
}
