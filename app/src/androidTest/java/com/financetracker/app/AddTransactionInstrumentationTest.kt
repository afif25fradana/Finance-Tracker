package com.financetracker.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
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
class AddTransactionInstrumentationTest {

  @get:Rule
  val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun addTransaction_persistsViaTwoStageEntryAndDisplaysInHistory() {
    composeTestRule.onNodeWithTag("bottom_navigation_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_dashboard").assertIsSelected()
    composeTestRule.activityRule.scenario.onActivity {
      assertTrue(it.navController?.currentBackStackEntry?.destination?.hasRoute<DashboardRoute>() == true)
    }

    composeTestRule.onNodeWithTag("nav_add").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Catat transaksi").assertIsDisplayed()
    composeTestRule.activityRule.scenario.onActivity {
      assertTrue(it.navController?.currentBackStackEntry?.destination?.hasRoute<AddTransactionRoute>() == true)
    }

    // Stage 1: Amount entry + Lanjut
    composeTestRule.onNodeWithText("+50rb").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Rp50.000").assertIsDisplayed()

    composeTestRule.onNodeWithText("Lanjut").performClick()
    composeTestRule.waitForIdle()

    // Stage 2: Optional note + 1-tap Cash category save
    composeTestRule.onNode(hasSetTextAction()).performTextInput("Kopi uji instrumentasi")
    composeTestRule.waitForIdle()
    closeSoftKeyboard()
    composeTestRule.onNodeWithText("Kopi uji instrumentasi").assertIsDisplayed()

    composeTestRule.onNodeWithText("Makan & Minum").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("bottom_navigation_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_dashboard").assertIsSelected()
    composeTestRule.onNodeWithText("Finance Tracker").assertIsDisplayed()
    composeTestRule.activityRule.scenario.onActivity {
      assertTrue(it.navController?.currentBackStackEntry?.destination?.hasRoute<DashboardRoute>() == true)
    }

    composeTestRule.onNodeWithTag("nav_history").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("nav_history").assertIsSelected()

    composeTestRule.onNodeWithText("Kopi uji instrumentasi").performScrollTo().assertIsDisplayed()
    assertTrue(composeTestRule.onAllNodesWithText("-Rp50.000").fetchSemanticsNodes().isNotEmpty())
  }
}
