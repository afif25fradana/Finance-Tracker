package com.financetracker.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HistoryInstrumentationTest {

  @get:Rule
  val composeTestRule = createAndroidComposeRule<MainActivity>()

  private fun addTransaction(amountPreset: String, categoryName: String, note: String) {
    composeTestRule.waitUntil(timeoutMillis = 5_000L) {
      composeTestRule.onAllNodesWithTag("nav_add").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.waitUntil(timeoutMillis = 6_000L) {
      composeTestRule.onAllNodesWithText("Urungkan").fetchSemanticsNodes().isEmpty()
    }

    composeTestRule.onNodeWithTag("nav_add").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText(amountPreset).performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Lanjut").performClick()
    composeTestRule.waitUntil(timeoutMillis = 5_000L) {
      composeTestRule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()
    }

    composeTestRule.onNode(hasSetTextAction()).performTextInput(note)
    composeTestRule.waitForIdle()
    closeSoftKeyboard()

    composeTestRule.onNodeWithText(categoryName).performScrollTo().performClick()
    composeTestRule.waitUntil(timeoutMillis = 5_000L) {
      composeTestRule.onAllNodesWithTag("bottom_navigation_bar").fetchSemanticsNodes().isNotEmpty()
    }
  }

  @Test
  fun historyScreen_filtersTransactionsBySearchQueryAndRestoresOnClear() {
    addTransaction("+25rb", "Makan & Minum", "Kopi sore")
    addTransaction("+50rb", "Transportasi", "Kartu commuter")

    composeTestRule.onNodeWithTag("nav_history").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("nav_history").assertIsSelected()
    composeTestRule.activityRule.scenario.onActivity {
      assertTrue(it.navController?.currentBackStackEntry?.destination?.hasRoute<HistoryRoute>() == true)
    }

    composeTestRule.onNodeWithText("Kopi sore").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Kartu commuter").performScrollTo().assertIsDisplayed()

    composeTestRule.onNode(hasSetTextAction()).performTextInput("Kopi")
    composeTestRule.waitForIdle()
    closeSoftKeyboard()

    composeTestRule.onNodeWithText("Kopi sore").assertIsDisplayed()
    composeTestRule.onNodeWithText("Kartu commuter").assertDoesNotExist()

    composeTestRule.onNodeWithContentDescription("Hapus pencarian").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Kopi sore").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Kartu commuter").performScrollTo().assertIsDisplayed()
  }
}
