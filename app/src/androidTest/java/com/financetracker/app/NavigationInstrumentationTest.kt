package com.financetracker.app

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationInstrumentationTest {

  @get:Rule
  val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun bottomNavigation_switchesAllTabsAndUpdatesCurrentRoute() {
    composeTestRule.onNodeWithTag("bottom_navigation_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_dashboard").assertIsSelected()
    composeTestRule.onNodeWithText("Finance Tracker").assertIsDisplayed()
    composeTestRule.activityRule.scenario.onActivity {
      assertTrue(it.navController?.currentBackStackEntry?.destination?.hasRoute<DashboardRoute>() == true)
    }

    composeTestRule.onNodeWithTag("nav_history").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("nav_history").assertIsSelected()
    composeTestRule.onNodeWithText("Search transactions...").assertIsDisplayed()
    composeTestRule.activityRule.scenario.onActivity {
      assertTrue(it.navController?.currentBackStackEntry?.destination?.hasRoute<HistoryRoute>() == true)
    }

    composeTestRule.onNodeWithTag("nav_categories").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("nav_categories").assertIsSelected()
    composeTestRule.onNodeWithText("Add Category").assertIsDisplayed()
    composeTestRule.activityRule.scenario.onActivity {
      assertTrue(it.navController?.currentBackStackEntry?.destination?.hasRoute<CategoriesRoute>() == true)
    }

    composeTestRule.onNodeWithTag("nav_add").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("nav_add").assertIsSelected()
    composeTestRule.onNodeWithText("New Transaction").assertIsDisplayed()
    composeTestRule.activityRule.scenario.onActivity {
      assertTrue(it.navController?.currentBackStackEntry?.destination?.hasRoute<AddTransactionRoute>() == true)
    }

    composeTestRule.onNodeWithTag("nav_dashboard").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("nav_dashboard").assertIsSelected()
    composeTestRule.onNodeWithText("Finance Tracker").assertIsDisplayed()
    composeTestRule.activityRule.scenario.onActivity {
      assertTrue(it.navController?.currentBackStackEntry?.destination?.hasRoute<DashboardRoute>() == true)
    }
  }

  @Test
  fun subRoutes_navigateFromDashboardAndBackPressRestoresDashboard() {
    composeTestRule.onNodeWithText("Reminders").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bottom_navigation_bar").assertDoesNotExist()
    composeTestRule.activityRule.scenario.onActivity {
      assertTrue(it.navController?.currentBackStackEntry?.destination?.hasRoute<RecurringRoute>() == true)
    }
    composeTestRule.onNodeWithContentDescription("Back").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bottom_navigation_bar").assertIsDisplayed()
    composeTestRule.onNodeWithText("Finance Tracker").assertIsDisplayed()

    composeTestRule.onNodeWithText("Export").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bottom_navigation_bar").assertDoesNotExist()
    composeTestRule.activityRule.scenario.onActivity {
      assertTrue(it.navController?.currentBackStackEntry?.destination?.hasRoute<ExportRoute>() == true)
    }
    composeTestRule.onNodeWithContentDescription("Back").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bottom_navigation_bar").assertIsDisplayed()

    composeTestRule.onNodeWithText("Backup").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bottom_navigation_bar").assertDoesNotExist()
    composeTestRule.activityRule.scenario.onActivity {
      assertTrue(it.navController?.currentBackStackEntry?.destination?.hasRoute<BackupRestoreRoute>() == true)
    }
    composeTestRule.onNodeWithContentDescription("Back").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bottom_navigation_bar").assertIsDisplayed()
  }

  @Test
  fun addTab_leavingMidEntryDiscardsDraftForm() {
    composeTestRule.onNodeWithTag("nav_add").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("+Rp50.000").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("50.000").assertIsDisplayed()

    composeTestRule.onNodeWithTag("nav_history").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Search transactions...").assertIsDisplayed()

    composeTestRule.onNodeWithTag("nav_add").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onAllNodesWithText("50.000").assertCountEquals(0)
    composeTestRule.onNodeWithText("0").assertIsDisplayed()
  }
}
