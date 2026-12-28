package com.financetracker.app

import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.financetracker.app.backup.BackupCategory
import com.financetracker.app.backup.BackupCodec
import com.financetracker.app.backup.BackupDebtItem
import com.financetracker.app.backup.BackupTransaction
import com.financetracker.app.data.AppDatabase
import com.financetracker.app.ui.backup.BackupRestoreViewModel
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupRestoreConfirmationInstrumentationTest {

  @get:Rule
  val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun restoreConfirmationFlow_displaysAllFourTableCountsAndSafelyCancelsWithoutDataMutation() {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    val db = AppDatabase.getInstance(context)

    val initialCategoriesCount = runBlocking { db.backupDao().getAllCategoriesOnce().size }
    val initialTransactionsCount = runBlocking { db.backupDao().getAllTransactionsOnce().size }

    val backupJson = BackupCodec.encode(
      appVersion = "1.0",
      currency = "IDR",
      createdAt = "2026-09-24T00:00:00Z",
      categories = listOf(
        BackupCategory(
          id = 999,
          name = "Kategori Uji Cadangan",
          type = "EXPENSE",
          color = 0xFF1B5543,
          icon = "category",
          isDefault = false
        )
      ),
      transactions = listOf(
        BackupTransaction(
          id = 999,
          amount = 99000,
          type = "EXPENSE",
          categoryId = 999,
          date = 20720,
          note = "Transaksi uji cadangan"
        )
      ),
      recurringItems = emptyList(),
      debtItems = listOf(
        BackupDebtItem(
          id = 999,
          amount = 150000,
          type = "BORROWED",
          status = "UNPAID",
          categoryId = 999,
          provider = "SPaylater",
          note = "Cicilan uji",
          dueDate = 20730
        )
      )
    )
    val testBackupFile = File(context.cacheDir, "test_restore_confirmation.json")
    testBackupFile.writeText(backupJson)

    composeTestRule.onNodeWithTag("nav_tools").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("tool_backup").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Cadangkan & pulihkan").assertIsDisplayed()

    composeTestRule.activityRule.scenario.onActivity { activity ->
      val navController = activity.navController
      assertNotNull("NavController should not be null", navController)
      val backStackEntry = navController?.currentBackStackEntry
      assertNotNull("Current back stack entry should not be null", backStackEntry)
      assertTrue(backStackEntry?.destination?.hasRoute<BackupRestoreRoute>() == true)

      val viewModel = ViewModelProvider(backStackEntry!!)[BackupRestoreViewModel::class.java]
      viewModel.onRestoreFilePicked(Uri.fromFile(testBackupFile))
    }
    composeTestRule.waitForIdle()

    // Restore confirmation dialog displays all four table counts including obligations
    composeTestRule.onNodeWithText("Pulihkan cadangan?").assertIsDisplayed()
    composeTestRule.onNodeWithText(
      "1 kategori, 1 transaksi, 0 pengingat, dan 1 kewajiban",
      substring = true
    ).assertIsDisplayed()
    composeTestRule.onNodeWithText("Pulihkan").assertIsDisplayed()
    composeTestRule.onNodeWithText("Batal").assertIsDisplayed()

    composeTestRule.onNodeWithText("Batal").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Pulihkan cadangan?").assertDoesNotExist()

    val postCancelCategoriesCount = runBlocking { db.backupDao().getAllCategoriesOnce().size }
    val postCancelTransactionsCount = runBlocking { db.backupDao().getAllTransactionsOnce().size }
    assertEquals("Category count must be unchanged after cancel", initialCategoriesCount, postCancelCategoriesCount)
    assertEquals("Transaction count must be unchanged after cancel", initialTransactionsCount, postCancelTransactionsCount)

    testBackupFile.delete()
  }
}
