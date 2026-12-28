package com.financetracker.app.ui.backup

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.cancel
import com.financetracker.app.backup.BackupCategory
import com.financetracker.app.backup.BackupCodec
import com.financetracker.app.backup.BackupRecurringItem
import com.financetracker.app.backup.BackupRestorer
import com.financetracker.app.backup.BackupResult
import com.financetracker.app.backup.BackupTransaction
import com.financetracker.app.data.dao.BackupDao
import com.financetracker.app.data.entity.Category
import com.financetracker.app.data.entity.DebtItem
import com.financetracker.app.data.entity.DebtStatus
import com.financetracker.app.data.entity.DebtType
import com.financetracker.app.data.entity.RecurringFrequency
import com.financetracker.app.data.entity.RecurringItem
import com.financetracker.app.data.entity.Transaction
import com.financetracker.app.data.entity.TransactionType
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

import android.app.AlarmManager
import com.financetracker.app.reminder.ReminderScheduler
import com.financetracker.app.reminder.ReminderSchedulerTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupRestoreViewModelTest {

  private val testDispatcher = StandardTestDispatcher()

  private val dummyContext = object : android.content.ContextWrapper(null) {
    override fun getApplicationContext(): Context = this
    override fun getContentResolver(): android.content.ContentResolver? = null
    override fun getPackageName(): String = "com.financetracker.app"
  }

  private val dummyUri = Uri.parse("content://test/backup.json")

  private open class FakeBackupDao(
    val executionLog: MutableList<String> = mutableListOf()
  ) : BackupDao() {
    var existingCategories = mutableListOf<Category>()
    var existingRecurring = mutableListOf<RecurringItem>()
    var existingTransactions = mutableListOf<Transaction>()
    var existingDebtItems = mutableListOf<DebtItem>()

    var replacedCategories = listOf<Category>()
    var replacedRecurring = listOf<RecurringItem>()
    var replacedTransactions = listOf<Transaction>()
    var replacedDebtItems = listOf<DebtItem>()
    var onReplaceAllHook: (suspend () -> Unit)? = null

    override suspend fun getAllCategoriesOnce(): List<Category> = existingCategories
    override suspend fun getAllTransactionsOnce(): List<Transaction> = existingTransactions
    override suspend fun getAllRecurringOnce(): List<RecurringItem> {
      executionLog += "getAllRecurringOnce"
      return existingRecurring
    }
    override suspend fun getAllDebtItemsOnce(): List<DebtItem> = existingDebtItems

    override suspend fun readAllSnapshot(): com.financetracker.app.data.dao.BackupSnapshot {
      executionLog += "readAllSnapshot"
      return super.readAllSnapshot()
    }

    override suspend fun clearTransactions() { executionLog += "clearTransactions" }
    override suspend fun clearRecurring() { executionLog += "clearRecurring" }
    override suspend fun clearDebtItems() { executionLog += "clearDebtItems" }
    override suspend fun clearCategories() { executionLog += "clearCategories" }
    override suspend fun insertCategories(items: List<Category>) {}
    override suspend fun insertRecurring(items: List<RecurringItem>) {}
    override suspend fun insertTransactions(items: List<Transaction>) {}
    override suspend fun insertDebtItems(items: List<DebtItem>) {}

    override suspend fun replaceAll(
      categories: List<Category>,
      recurringItems: List<RecurringItem>,
      transactions: List<Transaction>,
      debtItems: List<DebtItem>
    ) {
      executionLog += "replaceAll"
      onReplaceAllHook?.invoke()
      replacedCategories = categories
      replacedRecurring = recurringItems
      replacedTransactions = transactions
      replacedDebtItems = debtItems
    }
  }

  private fun sampleValidJson(): String = BackupCodec.encode(
    appVersion = "1.0",
    currency = "IDR",
    createdAt = "2026-09-23T00:00:00Z",
    categories = listOf(BackupCategory(1L, "Food", "EXPENSE", 0xFF123456, "restaurant", true)),
    transactions = listOf(BackupTransaction(10L, 50_000L, "EXPENSE", 1L, 20000L, "Lunch")),
    recurringItems = listOf(BackupRecurringItem(100L, 1L, 250_000L, "MONTHLY", 20050L))
  )

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    ReminderSchedulerTest.ThrowingAlarmManagerShadow.throwOnRequestCode = null
    Dispatchers.resetMain()
  }

  @Test
  fun confirmRestore_replacesDatabaseBeforeUpdatingAlarms() = runTest(testDispatcher) {
    val executionLog = mutableListOf<String>()
    val dao = FakeBackupDao(executionLog).apply {
      existingRecurring.add(RecurringItem(101L, 1L, 100_000L, RecurringFrequency.MONTHLY, 20010L))
      existingRecurring.add(RecurringItem(102L, 1L, 200_000L, RecurringFrequency.WEEKLY, 20015L))
    }

    var cancelledAlarmIds: List<Long>? = null
    var rescheduledAlarmItems: List<RecurringItem>? = null

    val restorer = BackupRestorer(
      backupDao = dao,
      cancelReminders = { ids ->
        executionLog += "cancelReminders:$ids"
        cancelledAlarmIds = ids
      },
      rescheduleReminders = { items ->
        executionLog += "rescheduleReminders:${items.map { it.id }}"
        rescheduledAlarmItems = items
      }
    )

    val validJson = sampleValidJson()
    val viewModel = BackupRestoreViewModel(
      context = dummyContext,
      backupDao = dao,
      restorer = restorer,
      openInputStream = { ByteArrayInputStream(validJson.toByteArray(Charsets.UTF_8)) },
      ioDispatcher = testDispatcher
    )

    viewModel.onRestoreFilePicked(dummyUri)
    val pickedState = viewModel.uiState.first { !it.isWorking && it.pendingRestore != null }
    assertNotNull(pickedState.pendingRestore)

    viewModel.confirmRestore()
    val restoredState = viewModel.uiState.first { !it.isWorking && it.message != null }

    assertEquals(listOf(101L, 102L), cancelledAlarmIds)
    assertEquals(listOf(100L), rescheduledAlarmItems?.map { it.id })

    val fetchIdx = executionLog.indexOf("getAllRecurringOnce")
    val cancelIdx = executionLog.indexOfFirst { it.startsWith("cancelReminders") }
    val replaceIdx = executionLog.indexOf("replaceAll")
    val rescheduleIdx = executionLog.indexOfFirst { it.startsWith("rescheduleReminders") }

    assertTrue("getAllRecurringOnce must execute", fetchIdx != -1)
    assertTrue("cancelReminders must execute", cancelIdx != -1)
    assertTrue("replaceAll must execute", replaceIdx != -1)
    assertTrue("rescheduleReminders must execute", rescheduleIdx != -1)
    assertTrue("Recurring IDs must be fetched before DB replace", fetchIdx < replaceIdx)
    assertTrue("DB replace must run before alarm cancellation", replaceIdx < cancelIdx)
    assertTrue("DB replace must run before alarm rescheduling", replaceIdx < rescheduleIdx)

    assertFalse(restoredState.isError)
    assertNull(restoredState.pendingRestore)
    assertTrue(restoredState.message!!.contains("Pemulihan selesai"))
  }

  @Test
  fun confirmRestore_whenViewModelScopeCancelledMidRestore_completesReplaceAllAndResetsIsWorking() = runTest(testDispatcher) {
    val dao = FakeBackupDao()
    val replaceAllStarted = CompletableDeferred<Unit>()
    val releaseReplaceAll = CompletableDeferred<Unit>()
    var replaceAllCompleted = false

    dao.onReplaceAllHook = {
      replaceAllStarted.complete(Unit)
      releaseReplaceAll.await()
      replaceAllCompleted = true
    }

    val restorer = BackupRestorer(backupDao = dao)
    val validJson = sampleValidJson()

    val viewModel = BackupRestoreViewModel(
      context = dummyContext,
      backupDao = dao,
      restorer = restorer,
      openInputStream = { ByteArrayInputStream(validJson.toByteArray(Charsets.UTF_8)) },
      ioDispatcher = testDispatcher
    )

    viewModel.onRestoreFilePicked(dummyUri)
    val pickedState = viewModel.uiState.first { !it.isWorking && it.pendingRestore != null }
    assertNotNull(pickedState.pendingRestore)

    viewModel.confirmRestore()
    replaceAllStarted.await()
    assertTrue(viewModel.uiState.value.isWorking)

    // Cancel viewModelScope while replaceAll() is suspended mid-restore
    viewModel.viewModelScope.cancel()
    releaseReplaceAll.complete(Unit)
    advanceUntilIdle()

    assertTrue("replaceAll should have completed under NonCancellable", replaceAllCompleted)
    assertEquals(1, dao.replacedCategories.size)
    assertEquals(1, dao.replacedTransactions.size)
    assertFalse("isWorking must reset to false after cancellation", viewModel.uiState.value.isWorking)
  }

  @Test
  fun cancelRestore_clearsPendingRestore() = runTest(testDispatcher) {
    val validJson = sampleValidJson()
    val viewModel = BackupRestoreViewModel(
      context = dummyContext,
      backupDao = FakeBackupDao(),
      openInputStream = { ByteArrayInputStream(validJson.toByteArray(Charsets.UTF_8)) },
      ioDispatcher = testDispatcher
    )

    viewModel.onRestoreFilePicked(dummyUri)
    val pickedState = viewModel.uiState.first { !it.isWorking && it.pendingRestore != null }
    assertNotNull(pickedState.pendingRestore)

    viewModel.cancelRestore()
    assertNull(viewModel.uiState.value.pendingRestore)
  }

  @Test
  fun onRestoreFilePicked_whenMalformed_surfacesError() = runTest(testDispatcher) {
    val viewModel = BackupRestoreViewModel(
      context = dummyContext,
      backupDao = FakeBackupDao(),
      openInputStream = { ByteArrayInputStream("{ malformed json".toByteArray(Charsets.UTF_8)) },
      ioDispatcher = testDispatcher
    )

    viewModel.onRestoreFilePicked(dummyUri)
    val errorState = viewModel.uiState.first { !it.isWorking && it.message != null }

    assertTrue(errorState.isError)
    assertNull(errorState.pendingRestore)
    assertNotNull(errorState.message)
  }

  @Test
  fun defaultRestorerWiring_cancelsExistingAlarmsAndReschedulesRestoredAlarms() = runTest(testDispatcher) {
    val context = RuntimeEnvironment.getApplication()
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val shadowAlarmManager = Shadows.shadowOf(alarmManager)

    val existingItem = RecurringItem(999L, 1L, 100_000L, RecurringFrequency.WEEKLY, 20010L)
    ReminderScheduler.schedule(context, existingItem)
    assertEquals(1, shadowAlarmManager.scheduledAlarms.size)

    val dao = FakeBackupDao().apply {
      existingRecurring.add(existingItem)
    }

    val validJson = sampleValidJson()
    val viewModel = BackupRestoreViewModel(
      context = context,
      backupDao = dao,
      openInputStream = { ByteArrayInputStream(validJson.toByteArray(Charsets.UTF_8)) },
      ioDispatcher = testDispatcher
    )

    viewModel.onRestoreFilePicked(dummyUri)
    val pickedState = viewModel.uiState.first { !it.isWorking && it.pendingRestore != null }
    assertNotNull(pickedState.pendingRestore)

    viewModel.confirmRestore()
    val restoredState = viewModel.uiState.first { !it.isWorking && it.message != null }
    assertFalse(restoredState.isError)

    assertEquals(1, shadowAlarmManager.scheduledAlarms.size)
    val remainingAlarm = shadowAlarmManager.scheduledAlarms.first()
    assertEquals(100, Shadows.shadowOf(remainingAlarm.operation).requestCode)
  }

  @Test
  fun onRestoreFilePicked_whenExceedsMaxSize_surfacesError() = runTest(testDispatcher) {
    val oversizedStream = object : java.io.InputStream() {
      private var bytesRead = 0
      override fun read(): Int {
        return if (bytesRead++ < BackupRestoreViewModel.MAX_BACKUP_BYTES + 2) 'a'.code else -1
      }
      override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (bytesRead >= BackupRestoreViewModel.MAX_BACKUP_BYTES + 2) return -1
        val toRead = minOf(len, BackupRestoreViewModel.MAX_BACKUP_BYTES + 2 - bytesRead)
        java.util.Arrays.fill(b, off, off + toRead, 'a'.code.toByte())
        bytesRead += toRead
        return toRead
      }
    }

    val viewModel = BackupRestoreViewModel(
      context = dummyContext,
      backupDao = FakeBackupDao(),
      openInputStream = { oversizedStream },
      ioDispatcher = testDispatcher
    )

    viewModel.onRestoreFilePicked(dummyUri)
    val errorState = viewModel.uiState.first { !it.isWorking && it.message != null }

    assertTrue(errorState.isError)
    assertNull(errorState.pendingRestore)
    assertEquals("Ukuran file melebihi batas maksimum cadangan 10 MB.", errorState.message)
  }

  @Test
  fun onRestoreFilePicked_whenOpenStreamReturnsNull_preservesExactMessage() = runTest(testDispatcher) {
    val viewModel = BackupRestoreViewModel(
      context = dummyContext,
      backupDao = FakeBackupDao(),
      openInputStream = { null },
      ioDispatcher = testDispatcher
    )

    viewModel.onRestoreFilePicked(dummyUri)
    val errorState = viewModel.uiState.first { !it.isWorking && it.message != null }

    assertTrue(errorState.isError)
    assertEquals("Tidak dapat membuka file yang dipilih.", errorState.message)
  }

  @Test
  fun createBackup_whenOpenOutputStreamReturnsNull_resetsIsWorkingAndSetsError() = runTest(testDispatcher) {
    val viewModel = BackupRestoreViewModel(
      context = RuntimeEnvironment.getApplication(),
      backupDao = FakeBackupDao(),
      openOutputStream = { null },
      ioDispatcher = testDispatcher
    )

    viewModel.createBackup(dummyUri)
    val errorState = viewModel.uiState.first { !it.isWorking && it.message != null }

    assertFalse(errorState.isWorking)
    assertTrue(errorState.isError)
    assertEquals("Tidak dapat membuka file tujuan untuk menulis.", errorState.message)
  }

  @Test
  fun confirmRestore_whenAlarmRescheduleFails_surfacesWarningWithoutError() = runTest(testDispatcher) {
    val dao = FakeBackupDao()
    val restorer = BackupRestorer(
      backupDao = dao,
      rescheduleReminders = { throw SecurityException("Exact alarm permission denied") }
    )
    val validJson = sampleValidJson()
    val viewModel = BackupRestoreViewModel(
      context = dummyContext,
      backupDao = dao,
      restorer = restorer,
      openInputStream = { ByteArrayInputStream(validJson.toByteArray(Charsets.UTF_8)) },
      ioDispatcher = testDispatcher
    )

    viewModel.onRestoreFilePicked(dummyUri)
    viewModel.uiState.first { !it.isWorking && it.pendingRestore != null }

    viewModel.confirmRestore()
    val restoredState = viewModel.uiState.first { !it.isWorking && it.message != null }

    assertFalse(restoredState.isError)
    assertTrue(restoredState.message!!.contains("Pemulihan selesai"))
    assertTrue(restoredState.message!!.contains("alarm", ignoreCase = true))
  }

  @Test
  @Config(sdk = [34], shadows = [ReminderSchedulerTest.ThrowingAlarmManagerShadow::class])
  fun defaultRestorerWiring_whenRescheduleThrows_surfacesWarningWithoutError() = runTest(testDispatcher) {
    val context = RuntimeEnvironment.getApplication()
    ReminderSchedulerTest.ThrowingAlarmManagerShadow.throwOnRequestCode = 100

    val dao = FakeBackupDao()
    val validJson = sampleValidJson()
    val viewModel = BackupRestoreViewModel(
      context = context,
      backupDao = dao,
      openInputStream = { ByteArrayInputStream(validJson.toByteArray(Charsets.UTF_8)) },
      ioDispatcher = testDispatcher
    )

    viewModel.onRestoreFilePicked(dummyUri)
    viewModel.uiState.first { !it.isWorking && it.pendingRestore != null }

    viewModel.confirmRestore()
    val restoredState = viewModel.uiState.first { !it.isWorking && it.message != null }

    assertFalse(restoredState.isError)
    assertTrue(restoredState.message!!.contains("Pemulihan selesai"))
    assertTrue(restoredState.message!!.contains("Alarm pengingat tidak dapat diperbarui."))
  }

  @Test
  @Config(sdk = [34], shadows = [ReminderSchedulerTest.ThrowingAlarmManagerShadow::class])
  fun defaultRestorerWiring_whenCancelThrows_surfacesWarningWithoutError() = runTest(testDispatcher) {
    val context = RuntimeEnvironment.getApplication()
    val existingItem = RecurringItem(999L, 1L, 100_000L, RecurringFrequency.WEEKLY, 20010L)
    ReminderScheduler.schedule(context, existingItem)
    ReminderSchedulerTest.ThrowingAlarmManagerShadow.throwOnRequestCode = 999

    val dao = FakeBackupDao().apply {
      existingRecurring.add(existingItem)
    }
    val validJson = sampleValidJson()
    val viewModel = BackupRestoreViewModel(
      context = context,
      backupDao = dao,
      openInputStream = { ByteArrayInputStream(validJson.toByteArray(Charsets.UTF_8)) },
      ioDispatcher = testDispatcher
    )

    viewModel.onRestoreFilePicked(dummyUri)
    viewModel.uiState.first { !it.isWorking && it.pendingRestore != null }

    viewModel.confirmRestore()
    val restoredState = viewModel.uiState.first { !it.isWorking && it.message != null }

    assertFalse(restoredState.isError)
    assertTrue(restoredState.message!!.contains("Pemulihan selesai"))
    assertTrue(restoredState.message!!.contains("Alarm pengingat tidak dapat diperbarui."))
  }

  @Test
  fun createBackup_encodesAllFourEntityTypesIncludingDebtItemsAndSetsSuccessState() = runTest(testDispatcher) {
    val dao = FakeBackupDao().apply {
      existingCategories.add(
        Category(id = 1L, name = "Food", type = TransactionType.EXPENSE, color = 0xFF123456, icon = "restaurant", isDefault = true)
      )
      existingTransactions.add(
        Transaction(id = 10L, amount = 50_000L, type = TransactionType.EXPENSE, categoryId = 1L, date = 20000L, note = "Lunch")
      )
      existingRecurring.add(
        RecurringItem(id = 100L, categoryId = 1L, amount = 250_000L, frequency = RecurringFrequency.MONTHLY, nextDueDate = 20050L)
      )
      existingDebtItems.add(
        DebtItem(
          id = 200L,
          amount = 150_000L,
          type = DebtType.BORROWED,
          status = DebtStatus.UNPAID,
          categoryId = 1L,
          provider = "SPaylater",
          note = "Installment",
          dueDate = 20080L
        )
      )
    }
    val outStream = ByteArrayOutputStream()
    val viewModel = BackupRestoreViewModel(
      context = RuntimeEnvironment.getApplication(),
      backupDao = dao,
      openOutputStream = { outStream },
      ioDispatcher = testDispatcher
    )

    viewModel.createBackup(dummyUri)
    advanceUntilIdle()

    val state = viewModel.uiState.value
    assertFalse(state.isWorking)
    assertFalse(state.isError)
    assertEquals("Cadangan dibuat: 1 transaksi.", state.message)

    val decoded = BackupCodec.decode(outStream.toString(Charsets.UTF_8.name()))
    assertTrue(decoded is BackupResult.Valid)
    val backup = (decoded as BackupResult.Valid).file
    assertEquals(1, backup.categories.size)
    assertEquals(1, backup.transactions.size)
    assertEquals(1, backup.recurringItems.size)
    assertEquals(1, backup.debtItems.size)
    val debt = backup.debtItems.single()
    assertEquals(200L, debt.id)
    assertEquals(150_000L, debt.amount)
    assertEquals("BORROWED", debt.type)
    assertEquals("UNPAID", debt.status)
    assertEquals("SPaylater", debt.provider)
    assertEquals(20080L, debt.dueDate)
  }

  @Test
  fun refreshCounts_populatesAllFourTableCounts() = runTest(testDispatcher) {
    val dao = FakeBackupDao().apply {
      existingCategories.add(
        Category(id = 1L, name = "Makan & Minum", type = TransactionType.EXPENSE, color = 0xFF123456, icon = "restaurant", isDefault = true)
      )
      existingTransactions.add(
        Transaction(id = 10L, amount = 50_000L, type = TransactionType.EXPENSE, categoryId = 1L, date = 20000L, note = "Kopi")
      )
      existingTransactions.add(
        Transaction(id = 11L, amount = 25_000L, type = TransactionType.EXPENSE, categoryId = 1L, date = 20001L, note = "Teh")
      )
      existingRecurring.add(
        RecurringItem(id = 100L, categoryId = 1L, amount = 250_000L, frequency = RecurringFrequency.MONTHLY, nextDueDate = 20050L)
      )
      existingDebtItems.add(
        DebtItem(
          id = 200L,
          amount = 150_000L,
          type = DebtType.BORROWED,
          status = DebtStatus.UNPAID,
          categoryId = 1L,
          provider = "SPaylater",
          note = "Cicilan",
          dueDate = 20080L
        )
      )
    }
    val viewModel = BackupRestoreViewModel(
      context = dummyContext,
      backupDao = dao,
      ioDispatcher = testDispatcher
    )

    viewModel.refreshCounts()
    advanceUntilIdle()

    val counts = viewModel.uiState.value.tableCounts
    assertEquals(1, counts.categories)
    assertEquals(2, counts.transactions)
    assertEquals(1, counts.recurringItems)
    assertEquals(1, counts.debtItems)
  }

  @Test
  fun refreshCounts_whenDaoThrows_surfacesErrorAndClearsOnRetry() = runTest(testDispatcher) {
    var shouldThrow = true
    val flakyDao = object : FakeBackupDao() {
      override suspend fun getAllCategoriesOnce(): List<Category> {
        if (shouldThrow) throw RuntimeException("DB read failed")
        return super.getAllCategoriesOnce()
      }
    }.apply {
      existingCategories.add(
        Category(id = 1L, name = "Food", type = TransactionType.EXPENSE, color = 0xFF123456, icon = "restaurant", isDefault = true)
      )
    }
    val viewModel = BackupRestoreViewModel(
      context = dummyContext,
      backupDao = flakyDao,
      ioDispatcher = testDispatcher
    )

    viewModel.refreshCounts()
    advanceUntilIdle()

    assertTrue(viewModel.uiState.value.isError)
    assertEquals("Gagal memuat jumlah data.", viewModel.uiState.value.message)

    shouldThrow = false
    viewModel.refreshCounts()
    advanceUntilIdle()

    assertFalse(viewModel.uiState.value.isError)
    assertNull(viewModel.uiState.value.message)
    assertEquals(1, viewModel.uiState.value.tableCounts.categories)
  }

  @Test
  fun refreshCounts_whenSucceeds_preservesSavedStateHandleMessage() = runTest(testDispatcher) {
    val savedMsg = "Gagal membuat cadangan. Tidak dapat menulis file."
    val savedState = SavedStateHandle(
      mapOf(
        "backup_message" to savedMsg,
        "backup_is_error" to true
      )
    )
    val dao = FakeBackupDao().apply {
      existingCategories.add(
        Category(id = 1L, name = "Food", type = TransactionType.EXPENSE, color = 0xFF123456, icon = "restaurant", isDefault = true)
      )
    }
    val viewModel = BackupRestoreViewModel(
      context = dummyContext,
      backupDao = dao,
      savedStateHandle = savedState,
      ioDispatcher = testDispatcher
    )

    viewModel.refreshCounts()
    advanceUntilIdle()

    assertEquals(savedMsg, viewModel.uiState.value.message)
    assertTrue(viewModel.uiState.value.isError)
    assertEquals(savedMsg, savedState.get<String>("backup_message"))
    assertEquals(true, savedState.get<Boolean>("backup_is_error"))
  }

  @Test
  fun createBackup_usesReadAllSnapshotInsideIoDispatcher() = runTest(testDispatcher) {
    val executionLog = mutableListOf<String>()
    val dao = FakeBackupDao(executionLog).apply {
      existingCategories.add(
        Category(id = 1L, name = "Food", type = TransactionType.EXPENSE, color = 0xFF123456, icon = "restaurant", isDefault = true)
      )
      existingTransactions.add(
        Transaction(id = 10L, amount = 50_000L, type = TransactionType.EXPENSE, categoryId = 1L, date = 20000L, note = "Lunch")
      )
    }
    val outStream = ByteArrayOutputStream()
    val viewModel = BackupRestoreViewModel(
      context = RuntimeEnvironment.getApplication(),
      backupDao = dao,
      openOutputStream = { outStream },
      ioDispatcher = testDispatcher
    )

    viewModel.createBackup(dummyUri)
    advanceUntilIdle()

    assertTrue("Expected readAllSnapshot to be called", "readAllSnapshot" in executionLog)
    assertFalse(viewModel.uiState.value.isError)
    assertTrue(outStream.size() > 0)
  }

  @Test
  fun suggestedFileName_usesFinanceTrackerBackupPrefix() {
    val viewModel = BackupRestoreViewModel(
      context = dummyContext,
      backupDao = FakeBackupDao(),
      ioDispatcher = testDispatcher
    )

    val name = viewModel.suggestedFileName()
    assertTrue("Expected FinanceTracker_Backup_ prefix, got: $name", name.startsWith("FinanceTracker_Backup_"))
    assertTrue(name.endsWith(".json"))
  }
}
