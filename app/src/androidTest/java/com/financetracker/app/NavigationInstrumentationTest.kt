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
    composeTestRule.onNodeWithText("Cari catatan atau kategori...").assertIsDisplayed()
    composeTestRule.activityRule.scenario.onActivity {
      assertTrue(it.navController?.currentBackStackEntry?.destination?.hasRoute<HistoryRoute>() == true)
    }

    composeTestRule.onNodeWithTag("nav_categories").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("nav_categories").assertIsSelected()
    composeTestRule.onNodeWithText("Tambah").assertIsDisplayed()
    composeTestRule.activityRule.scenario.onActivity {
      assertTrue(it.navController?.currentBackStackEntry?.destination?.hasRoute<CategoriesRoute>() == true)
    }

    composeTestRule.onNodeWithTag("nav_tools").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("nav_tools").assertIsSelected()
    composeTestRule.onNodeWithTag("tool_reminders").assertIsDisplayed()
    composeTestRule.onNodeWithTag("tool_export").assertIsDisplayed()
    composeTestRule.onNodeWithTag("tool_backup").assertIsDisplayed()
    composeTestRule.activityRule.scenario.onActivity {
      assertTrue(it.navController?.currentBackStackEntry?.destination?.hasRoute<ToolsRoute>() == true)
    }

    composeTestRule.onNodeWithTag("nav_add").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bottom_navigation_bar").assertDoesNotExist()
    composeTestRule.onNodeWithText("Catat transaksi").assertIsDisplayed()
    composeTestRule.activityRule.scenario.onActivity {
      assertTrue(it.navController?.currentBackStackEntry?.destination?.hasRoute<AddTransactionRoute>() == true)
    }

    composeTestRule.onNodeWithContentDescription("Tutup").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bottom_navigation_bar").assertIsDisplayed()

    composeTestRule.onNodeWithTag("nav_dashboard").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("nav_dashboard").assertIsSelected()
    composeTestRule.onNodeWithText("Finance Tracker").assertIsDisplayed()
    composeTestRule.activityRule.scenario.onActivity {
      assertTrue(it.navController?.currentBackStackEntry?.destination?.hasRoute<DashboardRoute>() == true)
    }
  }

  @Test
  fun subRoutes_navigateFromToolsHubAndBackPressRestoresTools() {
    composeTestRule.onNodeWithTag("nav_tools").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("nav_tools").assertIsSelected()

    composeTestRule.onNodeWithTag("tool_reminders").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bottom_navigation_bar").assertDoesNotExist()
    composeTestRule.onNodeWithText("Pengingat").assertIsDisplayed()
    composeTestRule.activityRule.scenario.onActivity {
      assertTrue(it.navController?.currentBackStackEntry?.destination?.hasRoute<RecurringRoute>() == true)
    }
    composeTestRule.onNodeWithContentDescription("Kembali").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bottom_navigation_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_tools").assertIsSelected()

    composeTestRule.onNodeWithTag("tool_export").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bottom_navigation_bar").assertDoesNotExist()
    composeTestRule.activityRule.scenario.onActivity {
      assertTrue(it.navController?.currentBackStackEntry?.destination?.hasRoute<ExportRoute>() == true)
    }
    composeTestRule.onNodeWithContentDescription("Kembali").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bottom_navigation_bar").assertIsDisplayed()

    composeTestRule.onNodeWithTag("tool_backup").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bottom_navigation_bar").assertDoesNotExist()
    composeTestRule.onNodeWithText("Cadangkan & pulihkan").assertIsDisplayed()
    composeTestRule.activityRule.scenario.onActivity {
      assertTrue(it.navController?.currentBackStackEntry?.destination?.hasRoute<BackupRestoreRoute>() == true)
    }
    composeTestRule.onNodeWithContentDescription("Kembali").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bottom_navigation_bar").assertIsDisplayed()
  }

  @Test
  fun addTab_leavingMidEntryDiscardsDraftForm() {
    composeTestRule.onNodeWithTag("nav_add").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("+50rb").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Rp50.000").assertIsDisplayed()

    composeTestRule.onNodeWithContentDescription("Tutup").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("bottom_navigation_bar").assertIsDisplayed()

    composeTestRule.onNodeWithTag("nav_add").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onAllNodesWithText("Rp50.000").assertCountEquals(0)
    composeTestRule.onNodeWithText("Rp0").assertIsDisplayed()
  }
}
