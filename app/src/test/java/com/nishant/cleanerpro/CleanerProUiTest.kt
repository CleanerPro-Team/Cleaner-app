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
  fun `dashboard renders and navigates across core tabs`() {
    composeRule.waitForIdle()
    composeRule.onNodeWithText("Cleaner Pro").assertIsDisplayed()
    composeRule.onNodeWithTag("deep_scan_button").assertIsDisplayed()

    composeRule.onNodeWithTag("nav_clean").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithText("Safe Cleanup").assertIsDisplayed()

    composeRule.onNodeWithTag("nav_inspect").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithText("Inspect & Analyze").assertIsDisplayed()

    composeRule.onNodeWithTag("nav_apps").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithText("App Analyzer").assertIsDisplayed()

    composeRule.onNodeWithTag("nav_access").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithText("Permissions & Analytics").assertIsDisplayed()
  }
}
