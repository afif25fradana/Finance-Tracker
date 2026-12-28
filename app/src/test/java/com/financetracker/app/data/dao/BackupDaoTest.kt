package com.financetracker.app.data.dao

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import com.financetracker.app.backup.BACKUP_CURRENCY
import com.financetracker.app.backup.BackupCodec
import com.financetracker.app.backup.BackupRestorer
import com.financetracker.app.backup.BackupResult
import com.financetracker.app.backup.BackupValidator
import com.financetracker.app.backup.toBackup
import com.financetracker.app.data.AppDatabase
import com.financetracker.app.data.entity.Category
import com.financetracker.app.data.entity.DebtItem
import com.financetracker.app.data.entity.DebtType
import com.financetracker.app.data.entity.DebtStatus
import com.financetracker.app.data.entity.RecurringFrequency
import com.financetracker.app.data.entity.RecurringItem
import com.financetracker.app.data.entity.Transaction
import com.financetracker.app.data.entity.TransactionType
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupDaoTest {

  private lateinit var db: AppDatabase
  private lateinit var backupDao: BackupDao

  @Before
  fun setUp() {
    val context: Context = RuntimeEnvironment.getApplication()
    db = AppDatabase.createInMemory(context, withDefaultSeed = false)
    backupDao = db.backupDao()
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun getAllSnapshots_returnsRowsOrderedByIdAsc() = runTest {
    val cat1 = Category(id = 1, name = "Groceries", type = TransactionType.EXPENSE, color = 1, icon = "c1")
    val cat2 = Category(id = 2, name = "Salary", type = TransactionType.INCOME, color = 2, icon = "c2")
    backupDao.insertCategories(listOf(cat2, cat1))

    val categories = backupDao.getAllCategoriesOnce()
    assertEquals(listOf(1L, 2L), categories.map { it.id })

    val tx1 = Transaction(id = 1, amount = 100, type = TransactionType.EXPENSE, categoryId = 1, date = 10, note = "t1")
    val tx2 = Transaction(id = 2, amount = 200, type = TransactionType.INCOME, categoryId = 2, date = 20, note = "t2")
    backupDao.insertTransactions(listOf(tx2, tx1))

    val transactions = backupDao.getAllTransactionsOnce()
    assertEquals(listOf(1L, 2L), transactions.map { it.id })

    val rec1 = RecurringItem(id = 1, categoryId = 1, amount = 50, frequency = RecurringFrequency.MONTHLY, nextDueDate = 30)
    val rec2 = RecurringItem(id = 2, categoryId = 2, amount = 500, frequency = RecurringFrequency.YEARLY, nextDueDate = 60)
    backupDao.insertRecurring(listOf(rec2, rec1))

    val recurring = backupDao.getAllRecurringOnce()
    assertEquals(listOf(1L, 2L), recurring.map { it.id })

    val debt1 = DebtItem(id = 1, amount = 100, type = DebtType.BORROWED, status = DebtStatus.UNPAID, categoryId = 1, provider = "Spaylater", note = "d1", dueDate = 30)
    val debt2 = DebtItem(id = 2, amount = 200, type = DebtType.LENT, status = DebtStatus.UNPAID, categoryId = 2, provider = "Friend", note = "d2", dueDate = 60)
    backupDao.insertDebtItems(listOf(debt2, debt1))

    val debts = backupDao.getAllDebtItemsOnce()
    assertEquals(listOf(1L, 2L), debts.map { it.id })
  }

  @Test
  fun clearCategoriesDirectlyWithExistingTransactions_throwsForeignKeyConstraint() = runTest {
    val cat = Category(id = 1, name = "Rent", type = TransactionType.EXPENSE, color = 1, icon = "r")
    backupDao.insertCategories(listOf(cat))
    backupDao.insertTransactions(listOf(Transaction(id = 1, amount = 1000, type = TransactionType.EXPENSE, categoryId = 1, date = 10, note = "Rent")))

    assertThrows(SQLiteConstraintException::class.java) {
      kotlinx.coroutines.runBlocking {
        backupDao.clearCategories()
      }
    }
  }

  @Test
  fun replaceAll_clearsAndReplacesInForeignKeySafeOrder() = runTest {
    val oldCat = Category(id = 10, name = "OldCat", type = TransactionType.EXPENSE, color = 1, icon = "old")
    val oldTx = Transaction(id = 100, amount = 100, type = TransactionType.EXPENSE, categoryId = 10, date = 10, note = "OldTx")
    val oldRec = RecurringItem(id = 1000, categoryId = 10, amount = 50, frequency = RecurringFrequency.DAILY, nextDueDate = 15)
    val oldDebt = DebtItem(id = 1500, amount = 90, type = DebtType.BORROWED, status = DebtStatus.UNPAID, categoryId = 10, provider = "OldProvider", note = "OldDebt", dueDate = 30)

    backupDao.insertCategories(listOf(oldCat))
    backupDao.insertTransactions(listOf(oldTx))
    backupDao.insertRecurring(listOf(oldRec))
    backupDao.insertDebtItems(listOf(oldDebt))

    val newCat = Category(id = 20, name = "NewCat", type = TransactionType.INCOME, color = 2, icon = "new")
    val newTx = Transaction(id = 200, amount = 200, type = TransactionType.INCOME, categoryId = 20, date = 20, note = "NewTx")
    val newRec = RecurringItem(id = 2000, categoryId = 20, amount = 75, frequency = RecurringFrequency.WEEKLY, nextDueDate = 25)
    val newDebt = DebtItem(id = 3000, amount = 150, type = DebtType.BORROWED, status = DebtStatus.UNPAID, categoryId = 20, provider = "Spaylater", note = "NewDebt", dueDate = 40)

    backupDao.replaceAll(
      categories = listOf(newCat),
      recurringItems = listOf(newRec),
      transactions = listOf(newTx),
      debtItems = listOf(newDebt)
    )

    val currentCategories = backupDao.getAllCategoriesOnce()
    assertEquals(listOf(newCat), currentCategories)

    val currentTransactions = backupDao.getAllTransactionsOnce()
    assertEquals(listOf(newTx), currentTransactions)

    val currentRecurring = backupDao.getAllRecurringOnce()
    assertEquals(listOf(newRec), currentRecurring)

    val currentDebts = backupDao.getAllDebtItemsOnce()
    assertEquals(listOf(newDebt), currentDebts)
  }

  @Test
  fun replaceAll_withEmptyListsWipesAllDataCleanly() = runTest {
    val cat = Category(id = 1, name = "Food", type = TransactionType.EXPENSE, color = 1, icon = "f")
    val tx = Transaction(id = 1, amount = 50, type = TransactionType.EXPENSE, categoryId = 1, date = 1, note = "t")
    val rec = RecurringItem(id = 1, categoryId = 1, amount = 20, frequency = RecurringFrequency.MONTHLY, nextDueDate = 5)
    val debt = DebtItem(id = 1, amount = 30, type = DebtType.LENT, status = DebtStatus.UNPAID, categoryId = 1, provider = "Friend", note = "d", dueDate = 10)

    backupDao.insertCategories(listOf(cat))
    backupDao.insertTransactions(listOf(tx))
    backupDao.insertRecurring(listOf(rec))
    backupDao.insertDebtItems(listOf(debt))

    backupDao.replaceAll(
      categories = emptyList(),
      recurringItems = emptyList(),
      transactions = emptyList(),
      debtItems = emptyList()
    )

    assertTrue(backupDao.getAllCategoriesOnce().isEmpty())
    assertTrue(backupDao.getAllTransactionsOnce().isEmpty())
    assertTrue(backupDao.getAllRecurringOnce().isEmpty())
    assertTrue(backupDao.getAllDebtItemsOnce().isEmpty())
  }

  @Test
  fun readAllSnapshot_returnsAllFourTablesOrderedByIdAsc() = runTest {
    val cat = Category(id = 1, name = "Food", type = TransactionType.EXPENSE, color = 1, icon = "f")
    val tx = Transaction(id = 2, amount = 50, type = TransactionType.EXPENSE, categoryId = 1, date = 1, note = "t")
    val rec = RecurringItem(id = 3, categoryId = 1, amount = 20, frequency = RecurringFrequency.MONTHLY, nextDueDate = 5)
    val debt = DebtItem(id = 4, amount = 30, type = DebtType.BORROWED, status = DebtStatus.UNPAID, categoryId = 1, provider = "Spaylater", note = "d", dueDate = 10)

    backupDao.insertCategories(listOf(cat))
    backupDao.insertTransactions(listOf(tx))
    backupDao.insertRecurring(listOf(rec))
    backupDao.insertDebtItems(listOf(debt))

    val snapshot = backupDao.readAllSnapshot()
    assertEquals(listOf(cat), snapshot.categories)
    assertEquals(listOf(tx), snapshot.transactions)
    assertEquals(listOf(rec), snapshot.recurringItems)
    assertEquals(listOf(debt), snapshot.debtItems)
  }

  @Test
  fun roundTrip_codecValidatorRestorerAndDao_restoresAllFourTables() = runTest {
    val expenseCat = Category(id = 1L, name = "Makan", type = TransactionType.EXPENSE, color = 0xFF112233, icon = "restaurant", isDefault = true)
    val incomeCat = Category(id = 2L, name = "Gaji", type = TransactionType.INCOME, color = 0xFF445566, icon = "payments", isDefault = true)
    val tx1 = Transaction(id = 10L, amount = 45_000L, type = TransactionType.EXPENSE, categoryId = 1L, date = 20010L, note = "Sarapan")
    val tx2 = Transaction(id = 11L, amount = 5_000_000L, type = TransactionType.INCOME, categoryId = 2L, date = 20011L, note = "Bulanan")
    val rec1 = RecurringItem(id = 100L, categoryId = 1L, amount = 300_000L, frequency = RecurringFrequency.MONTHLY, nextDueDate = 20040L)
    val debt1 = DebtItem(
      id = 200L,
      amount = 150_000L,
      type = DebtType.BORROWED,
      status = DebtStatus.UNPAID,
      categoryId = 1L,
      provider = "SPaylater",
      note = "Cicilan",
      dueDate = 20050L
    )
    val debt2 = DebtItem(
      id = 201L,
      amount = 250_000L,
      type = DebtType.LENT,
      status = DebtStatus.SETTLED,
      categoryId = 2L,
      provider = "Budi",
      note = "Lunas",
      dueDate = 20015L,
      settledDate = 20020L,
      settlementTxId = 11L
    )

    backupDao.insertCategories(listOf(expenseCat, incomeCat))
    backupDao.insertTransactions(listOf(tx1, tx2))
    backupDao.insertRecurring(listOf(rec1))
    backupDao.insertDebtItems(listOf(debt1, debt2))

    val initialSnapshot = backupDao.readAllSnapshot()
    val encoded = BackupCodec.encode(
      appVersion = "1.1.0",
      currency = BACKUP_CURRENCY,
      createdAt = "2026-09-23T00:00:00Z",
      categories = initialSnapshot.categories.map { it.toBackup() },
      transactions = initialSnapshot.transactions.map { it.toBackup() },
      recurringItems = initialSnapshot.recurringItems.map { it.toBackup() },
      debtItems = initialSnapshot.debtItems.map { it.toBackup() }
    )

    // Wipe DB before restoring to prove restore rebuilds all 4 tables from encoded JSON.
    backupDao.replaceAll(emptyList(), emptyList(), emptyList(), emptyList())
    assertTrue(backupDao.readAllSnapshot().categories.isEmpty())

    val decoded = BackupCodec.decode(encoded)
    assertTrue("Expected decode to succeed, got $decoded", decoded is BackupResult.Valid)
    val validated = BackupValidator.validate((decoded as BackupResult.Valid).file)
    assertTrue("Expected validate to succeed, got $validated", validated is BackupResult.Valid)

    val rescheduledIds = mutableListOf<Long>()
    val restorer = BackupRestorer(
      backupDao = backupDao,
      rescheduleReminders = { items -> rescheduledIds.addAll(items.map { it.id }) }
    )
    val restored = restorer.restore((validated as BackupResult.Valid).file)
    assertTrue("Expected restore to succeed, got $restored", restored is BackupResult.Valid)

    val restoredSnapshot = backupDao.readAllSnapshot()
    assertEquals(initialSnapshot.categories, restoredSnapshot.categories)
    assertEquals(initialSnapshot.transactions, restoredSnapshot.transactions)
    assertEquals(initialSnapshot.recurringItems, restoredSnapshot.recurringItems)
    assertEquals(initialSnapshot.debtItems, restoredSnapshot.debtItems)
    assertEquals(listOf(100L), rescheduledIds)
  }
}
