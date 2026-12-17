package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `main activity launches and displays hub tiles`() {
    composeTestRule.onNodeWithTag("hub_tile_songs").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hub_tile_dj_booth").assertIsDisplayed()
    composeTestRule.onNodeWithTag("mini_player_bar").assertIsDisplayed()
  }

  @Test
  fun `settings tab pulsating switch toggles state`() {
    composeTestRule.onNodeWithTag("hub_tile_settings").performClick()
    composeTestRule.onNodeWithTag("settings_tab_pulsating_switch")
      .performScrollTo()
      .assertIsDisplayed()
      .assertIsOn()
      .performClick()
    composeTestRule.waitUntil(timeoutMillis = 5_000L) {
      composeTestRule.onAllNodesWithTag("settings_tab_pulsating_switch")
        .fetchSemanticsNodes().isNotEmpty() &&
        runCatching {
          composeTestRule.onNodeWithTag("settings_tab_pulsating_switch").assertIsOff()
          true
        }.getOrDefault(false)
    }
    composeTestRule.onNodeWithTag("settings_tab_pulsating_switch")
      .assertIsOff()
  }
}
