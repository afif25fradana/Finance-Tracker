package com.financetracker.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.financetracker.app.ui.entry.AddEditTransactionViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProcessDeathRestorationInstrumentationTest {

  @get:Rule
  val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun addEditTransaction_stateMutatesSavedStateHandle() {
    composeTestRule.onNodeWithTag("nav_add").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Catat transaksi").assertIsDisplayed()

    composeTestRule.onNodeWithText("Pemasukan").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("+50rb").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Rp50.000").assertIsDisplayed()

    composeTestRule.onNodeWithText("Lanjut").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Gaji & Pendapatan").assertIsDisplayed()

    composeTestRule.onNode(hasSetTextAction()).performTextInput("SavedState death roundtrip")
    composeTestRule.waitForIdle()
    closeSoftKeyboard()
    composeTestRule.onNodeWithText("SavedState death roundtrip").assertIsDisplayed()

    composeTestRule.activityRule.scenario.recreate()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Rp50.000").assertIsDisplayed()
    composeTestRule.onNodeWithText("Gaji & Pendapatan").assertIsDisplayed()
    composeTestRule.onNodeWithText("SavedState death roundtrip").assertIsDisplayed()

    composeTestRule.runOnIdle {
      val activity = composeTestRule.activity
      val navController = activity.navController
      assertNotNull("NavController should not be null", navController)

      val backStackEntry = navController?.currentBackStackEntry
      assertNotNull("Current back stack entry should not be null", backStackEntry)
      assertTrue(backStackEntry?.destination?.hasRoute<AddTransactionRoute>() == true)

      val viewModel = ViewModelProvider(backStackEntry!!)[AddEditTransactionViewModel::class.java]
      val savedStateHandle = viewModel.savedStateHandle
      assertNotNull("SavedStateHandle should not be null", savedStateHandle)

      assertEquals("INCOME", savedStateHandle?.get<String>(AddEditTransactionViewModel.KEY_TYPE))
      assertEquals("50000", savedStateHandle?.get<String>(AddEditTransactionViewModel.KEY_AMOUNT))
      assertEquals("SavedState death roundtrip", savedStateHandle?.get<String>(AddEditTransactionViewModel.KEY_NOTE))
      assertEquals(1, savedStateHandle?.get<Int>(AddEditTransactionViewModel.KEY_STAGE))
      assertEquals(true, savedStateHandle?.get<Boolean>(AddEditTransactionViewModel.KEY_RESTORED))
    }
  }

  @Test
  fun addEditTransaction_paylaterStateSurvivesActivityRecreate() {
    composeTestRule.onNodeWithTag("nav_add").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Paylater").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("+25rb").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Lanjut").performClick()
    composeTestRule.waitForIdle()

    // Provider starts empty rather than pre-filled with a default value
    composeTestRule.onNodeWithText("Penyedia / nama").assertIsDisplayed()
    composeTestRule.onAllNodes(hasSetTextAction())[0].performTextInput("SPaylater")
    composeTestRule.waitForIdle()
    closeSoftKeyboard()
    composeTestRule.onNodeWithText("SPaylater").assertIsDisplayed()

    composeTestRule.onNodeWithText("Jatuh tempo").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Pilih").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.activityRule.scenario.recreate()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Paylater").assertIsDisplayed()
    composeTestRule.onNodeWithText("SPaylater").assertIsDisplayed()
    composeTestRule.onNodeWithText("Jatuh tempo").assertIsDisplayed()
    composeTestRule.onNodeWithText("Rp25.000").assertIsDisplayed()

    composeTestRule.runOnIdle {
      val activity = composeTestRule.activity
      val navController = activity.navController
      assertNotNull("NavController should not be null", navController)

      val backStackEntry = navController?.currentBackStackEntry
      assertNotNull("Current back stack entry should not be null", backStackEntry)
      assertTrue(backStackEntry?.destination?.hasRoute<AddTransactionRoute>() == true)

      val viewModel = ViewModelProvider(backStackEntry!!)[AddEditTransactionViewModel::class.java]
      val savedStateHandle = viewModel.savedStateHandle
      assertNotNull("SavedStateHandle should not be null", savedStateHandle)

      assertEquals("PAYLATER", savedStateHandle?.get<String>(AddEditTransactionViewModel.KEY_PAYMENT_METHOD))
      assertEquals("SPaylater", savedStateHandle?.get<String>(AddEditTransactionViewModel.KEY_PROVIDER))
      assertNotNull("Due date should be saved in handle", savedStateHandle?.get<Long>(AddEditTransactionViewModel.KEY_DUE_DATE))
      assertEquals("25000", savedStateHandle?.get<String>(AddEditTransactionViewModel.KEY_AMOUNT))
      assertEquals(true, savedStateHandle?.get<Boolean>(AddEditTransactionViewModel.KEY_RESTORED))
    }
  }
}
