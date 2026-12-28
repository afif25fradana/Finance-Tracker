package com.financetracker.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WarmPocketFlowInstrumentationTest {

  @get:Rule
  val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun twoStageCashEntry_undoSnackbarDeletesSavedTransaction() {
    val uniqueNote = "Urungkan kopi uji"

    composeTestRule.onNodeWithTag("nav_add").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("+25rb").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Lanjut").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNode(hasSetTextAction()).performTextInput(uniqueNote)
    composeTestRule.waitForIdle()
    closeSoftKeyboard()

    composeTestRule.onNodeWithText("Makan & Minum").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Urungkan").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("nav_history").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText(uniqueNote).assertDoesNotExist()
  }

  @Test
  fun toolsHub_switchesThemeAndPaletteLiveWithoutActivityRecreation() {
    val initialActivity = composeTestRule.activity

    composeTestRule.onNodeWithTag("nav_tools").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("theme_mode_dark").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("theme_mode_dark").assertIsSelected()

    composeTestRule.onNodeWithTag("palette_nordic_cobalt").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("palette_nordic_cobalt").assertIsSelected()

    composeTestRule.onNodeWithTag("theme_mode_light").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("theme_mode_light").assertIsSelected()

    composeTestRule.onNodeWithTag("palette_forest_olive").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("palette_forest_olive").assertIsSelected()

    assertSame(
      "Theme and palette switching must happen live without recreating MainActivity",
      initialActivity,
      composeTestRule.activity
    )
  }

  @Test
  fun dashboard_deletesUnpaidObligationViaConfirmationDialog() {
    val providerName = "Uji Hapus Paylater"

    composeTestRule.onNodeWithTag("nav_add").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Paylater").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("+50rb").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Lanjut").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onAllNodes(hasSetTextAction())[0].performTextInput(providerName)
    composeTestRule.waitForIdle()
    closeSoftKeyboard()

    composeTestRule.onNodeWithText("Belanja Harian").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Simpan").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    // Verify the newly created obligation appears on Dashboard and can be deleted
    composeTestRule.onNodeWithText("Kewajiban aktif").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText(providerName).performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithContentDescription("Hapus $providerName").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Hapus catatan?").assertIsDisplayed()
    composeTestRule.onNodeWithText("Hapus").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText(providerName).assertDoesNotExist()
  }
}
