package com.financetracker.app.backup

import com.financetracker.app.data.dao.BackupDao
import com.financetracker.app.data.entity.Category
import com.financetracker.app.data.entity.DebtItem
import com.financetracker.app.data.entity.RecurringFrequency
import com.financetracker.app.data.entity.RecurringItem
import com.financetracker.app.data.entity.Transaction
import com.financetracker.app.data.entity.TransactionType
import com.financetracker.app.ui.components.MAX_NOTE_LENGTH
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupRestorerTest {

  private open class FakeBackupDao : BackupDao() {
    val ops = mutableListOf<String>()
    var categories = mutableListOf<Category>()
    var recurring = mutableListOf<RecurringItem>()
    var transactions = mutableListOf<Transaction>()
    var debtItems = mutableListOf<DebtItem>()

    override suspend fun getAllCategoriesOnce(): List<Category> = categories.toList()
    override suspend fun getAllTransactionsOnce(): List<Transaction> = transactions.toList()
    override suspend fun getAllRecurringOnce(): List<RecurringItem> = recurring.toList()
    override suspend fun getAllDebtItemsOnce(): List<DebtItem> = debtItems.toList()

    override suspend fun insertCategories(items: List<Category>) {
      ops += "insertCategories"
      categories = items.toMutableList()
    }

    override suspend fun insertRecurring(items: List<RecurringItem>) {
      ops += "insertRecurring"
      recurring = items.toMutableList()
    }

    override suspend fun insertTransactions(items: List<Transaction>) {
      ops += "insertTransactions"
      transactions = items.toMutableList()
    }

    override suspend fun insertDebtItems(items: List<DebtItem>) {
      ops += "insertDebtItems"
      debtItems = items.toMutableList()
    }

    override suspend fun clearTransactions() {
      ops += "clearTransactions"
      transactions.clear()
    }

    override suspend fun clearRecurring() {
      ops += "clearRecurring"
      recurring.clear()
    }

    override suspend fun clearDebtItems() {
      ops += "clearDebtItems"
      debtItems.clear()
    }

    override suspend fun clearCategories() {
      ops += "clearCategories"
      categories.clear()
    }
  }

  private fun backupJson(): String = BackupCodec.encode(
    appVersion = "1.0",
    currency = "IDR",
    createdAt = "2026-09-11T00:00:00Z",
    categories = listOf(BackupCategory(1, "Groceries", "EXPENSE", 255, "shopping_cart", true)),
    transactions = listOf(BackupTransaction(7, 50000, "EXPENSE", 1, 20000, "weekly")),
    recurringItems = listOf(BackupRecurringItem(3, 1, 250000, "MONTHLY", 20100))
  )

  private fun emptyJson(): String = BackupCodec.encode(
    appVersion = "1.0",
    currency = "IDR",
    createdAt = "2026-09-11T00:00:00Z",
    categories = emptyList(),
    transactions = emptyList(),
    recurringItems = emptyList()
  )

  private suspend fun BackupRestorer.restoreFromText(text: String): BackupResult =
    when (val validated = validateFromText(text)) {
      is BackupResult.Invalid -> validated
      is BackupResult.Valid -> restore(validated.file)
    }

  @Test
  fun restore_replacesAllDataInFkSafeOrderAndPreservesIds() = runBlocking {
    val dao = FakeBackupDao().apply {
      categories.add(Category(99, "Old", TransactionType.EXPENSE, 1, "old", false))
      transactions.add(Transaction(98, 1, TransactionType.EXPENSE, 99, 1, "old"))
    }
    val rescheduled = mutableListOf<List<RecurringItem>>()
    val restorer = BackupRestorer(dao) { rescheduled += it }

    val result = restorer.restoreFromText(backupJson())

    assertTrue(result is BackupResult.Valid)
    assertEquals(
      listOf(
        "clearTransactions",
        "clearRecurring",
        "clearDebtItems",
        "clearCategories",
        "insertCategories",
        "insertRecurring",
        "insertTransactions",
        "insertDebtItems"
      ),
      dao.ops
    )
    assertEquals(listOf(1L), dao.categories.map { it.id })
    assertEquals(listOf(7L), dao.transactions.map { it.id })
    assertEquals(listOf(3L), dao.recurring.map { it.id })
    assertEquals(listOf(3L), rescheduled.single().map { it.id })
  }

  @Test
  fun restore_transactionCategoryIdResolvesInRestoredCategories() = runBlocking {
    val dao = FakeBackupDao()
    BackupRestorer(dao) {}.restoreFromText(backupJson())

    val categoryIds = dao.categories.map { it.id }.toSet()

    assertTrue(dao.transactions.isNotEmpty())
    assertTrue(dao.transactions.all { it.categoryId in categoryIds })
  }

  @Test
  fun restore_malformedFile_doesNotTouchDatabase() = runBlocking {
    val dao = FakeBackupDao()
    val result = BackupRestorer(dao) {}.restoreFromText("{ not a backup")

    assertTrue(result is BackupResult.Invalid)
    assertTrue(dao.ops.isEmpty())
  }

  @Test
  fun restore_validationFailure_doesNotTouchDatabase() = runBlocking {
    val dao = FakeBackupDao()
    val badCurrency = BackupCodec.encode(
      appVersion = "1.0",
      currency = "USD",
      createdAt = "2026-09-11T00:00:00Z",
      categories = emptyList(),
      transactions = emptyList(),
      recurringItems = emptyList()
    )

    val result = BackupRestorer(dao) {}.restoreFromText(badCurrency)

    assertTrue(result is BackupResult.Invalid)
    assertTrue(dao.ops.isEmpty())
  }

  @Test
  fun restore_emptyBackup_clearsEverything() = runBlocking {
    val dao = FakeBackupDao().apply {
      categories.add(Category(99, "Old", TransactionType.EXPENSE, 1, "old", false))
      transactions.add(Transaction(98, 1, TransactionType.EXPENSE, 99, 1, "old"))
    }

    BackupRestorer(dao) {}.restoreFromText(emptyJson())

    assertTrue(dao.categories.isEmpty())
    assertTrue(dao.transactions.isEmpty())
    assertTrue(dao.recurring.isEmpty())
    assertTrue(dao.debtItems.isEmpty())
  }

  @Test
  fun restore_replacesDatabaseBeforeCancellingAndReschedulingReminders() = runBlocking {
    val executionOrder = mutableListOf<String>()
    val dao = object : FakeBackupDao() {
      override suspend fun getAllRecurringOnce(): List<RecurringItem> {
        executionOrder += "getAllRecurringOnce"
        return super.getAllRecurringOnce()
      }

      override suspend fun clearTransactions() {
        executionOrder += "replaceAll:clearTransactions"
        super.clearTransactions()
      }
    }.apply {
      recurring.add(RecurringItem(101L, 1L, 50000L, RecurringFrequency.MONTHLY, 20000L))
      recurring.add(RecurringItem(102L, 1L, 75000L, RecurringFrequency.WEEKLY, 20005L))
    }

    var cancelledIds: List<Long>? = null
    val restorer = BackupRestorer(
      backupDao = dao,
      rescheduleReminders = { executionOrder += "rescheduleReminders" },
      cancelReminders = { ids ->
        executionOrder += "cancelReminders:$ids"
        cancelledIds = ids
      }
    )

    val result = restorer.restoreFromText(backupJson())

    assertTrue(result is BackupResult.Valid)
    assertEquals(listOf(101L, 102L), cancelledIds)

    val fetchIdx = executionOrder.indexOf("getAllRecurringOnce")
    val cancelIndex = executionOrder.indexOf("cancelReminders:[101, 102]")
    val replaceIndex = executionOrder.indexOf("replaceAll:clearTransactions")
    val rescheduleIndex = executionOrder.indexOf("rescheduleReminders")

    assertTrue("getAllRecurringOnce must be called", fetchIdx != -1)
    assertTrue("cancelReminders must be called", cancelIndex != -1)
    assertTrue("replaceAll must be called", replaceIndex != -1)
    assertTrue("rescheduleReminders must be called", rescheduleIndex != -1)
    assertTrue("getAllRecurringOnce ($fetchIdx) must execute BEFORE replaceAll ($replaceIndex)", fetchIdx < replaceIndex)
    assertTrue("replaceAll ($replaceIndex) must execute BEFORE cancelReminders ($cancelIndex)", replaceIndex < cancelIndex)
    assertTrue("replaceAll ($replaceIndex) must execute BEFORE rescheduleReminders ($rescheduleIndex)", replaceIndex < rescheduleIndex)
  }

  @Test
  fun restore_whenReplaceAllThrows_leavesExistingAlarmsIntact() = runBlocking {
    val dao = object : FakeBackupDao() {
      override suspend fun replaceAll(
        categories: List<Category>,
        recurringItems: List<RecurringItem>,
        transactions: List<Transaction>,
        debtItems: List<DebtItem>
      ) {
        throw android.database.sqlite.SQLiteException("Disk I/O error")
      }
    }.apply {
      recurring.add(RecurringItem(101L, 1L, 50000L, RecurringFrequency.MONTHLY, 20000L))
    }

    var cancelCalled = false
    var rescheduleCalled = false
    val restorer = BackupRestorer(
      backupDao = dao,
      cancelReminders = { cancelCalled = true },
      rescheduleReminders = { rescheduleCalled = true }
    )

    val result = restorer.restoreFromText(backupJson())

    assertTrue(result is BackupResult.Invalid)
    assertTrue("cancelReminders must NOT be called when replaceAll fails", !cancelCalled)
    assertTrue("rescheduleReminders must NOT be called when replaceAll fails", !rescheduleCalled)
  }

  @Test
  fun restore_whenRescheduleRemindersThrows_stillReturnsValidWithWarning() = runBlocking {
    val dao = FakeBackupDao()
    val restorer = BackupRestorer(
      backupDao = dao,
      rescheduleReminders = { throw SecurityException("Exact alarm permission not granted") }
    )

    val result = restorer.restoreFromText(backupJson())

    assertTrue(result is BackupResult.Valid)
    val valid = result as BackupResult.Valid
    assertTrue(!valid.warning.isNullOrBlank())
    assertEquals(1, dao.categories.size)
    assertEquals(1, dao.transactions.size)
    assertEquals(1, dao.recurring.size)
  }

  @Test
  fun restore_whenCancelRemindersThrows_stillReturnsValidWithWarning() = runBlocking {
    val dao = FakeBackupDao().apply {
      recurring.add(RecurringItem(101L, 1L, 50000L, RecurringFrequency.MONTHLY, 20000L))
    }
    val restorer = BackupRestorer(
      backupDao = dao,
      cancelReminders = { throw SecurityException("Alarm cancel failed") }
    )

    val result = restorer.restoreFromText(backupJson())

    assertTrue(result is BackupResult.Valid)
    val valid = result as BackupResult.Valid
    assertTrue(!valid.warning.isNullOrBlank())
    assertEquals(1, dao.categories.size)
  }

  @Test
  fun restore_whenDatabaseThrows_returnsSanitizedError() = runBlocking {
    val dao = object : FakeBackupDao() {
      override suspend fun replaceAll(
        categories: List<com.financetracker.app.data.entity.Category>,
        recurringItems: List<com.financetracker.app.data.entity.RecurringItem>,
        transactions: List<com.financetracker.app.data.entity.Transaction>,
        debtItems: List<com.financetracker.app.data.entity.DebtItem>
      ) {
        throw android.database.sqlite.SQLiteException("table /data/data/com.financetracker/databases/corrupt.db error")
      }
    }
    val restorer = BackupRestorer(backupDao = dao)
    val result = restorer.restoreFromText(backupJson())

    assertTrue(result is BackupResult.Invalid)
    val invalid = result as BackupResult.Invalid
    assertEquals("database", invalid.field)
    assertEquals("Pemulihan data tidak dapat diselesaikan.", invalid.reason)
  }

  @Test
  fun restore_legacyLongSettlementNote_validatesFullNoteAndClampsEntityNote() = runBlocking {
    val legacyNote = "[Settlement] " + "X".repeat(150)
    val json = BackupCodec.encode(
      appVersion = "1.0",
      currency = "IDR",
      createdAt = "2026-09-11T00:00:00Z",
      categories = listOf(BackupCategory(1, "Groceries", "EXPENSE", 255, "shopping_cart", true)),
      transactions = listOf(BackupTransaction(7, 50000, "EXPENSE", 1, 20000, legacyNote)),
      recurringItems = emptyList()
    )
    val dao = FakeBackupDao()
    val restorer = BackupRestorer(dao)

    val validated = restorer.validateFromText(json)
    assertTrue("Legacy settlement note <= 215 chars must validate", validated is BackupResult.Valid)
    assertEquals(legacyNote, (validated as BackupResult.Valid).file.transactions.single().note)

    val restored = restorer.restore(validated.file)
    assertTrue(restored is BackupResult.Valid)
    assertEquals(MAX_NOTE_LENGTH, dao.transactions.single().note.length)
    assertEquals(legacyNote.take(MAX_NOTE_LENGTH), dao.transactions.single().note)
  }
}
