package com.financetracker.app.data.dao

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import com.financetracker.app.data.AppDatabase
import com.financetracker.app.data.entity.Category
import com.financetracker.app.data.entity.DebtItem
import com.financetracker.app.data.entity.DebtStatus
import com.financetracker.app.data.entity.DebtType
import com.financetracker.app.data.entity.TransactionType
import com.financetracker.app.ui.components.MAX_NOTE_LENGTH
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
class DebtDaoTest {

  private lateinit var db: AppDatabase
  private lateinit var categoryDao: CategoryDao
  private lateinit var transactionDao: TransactionDao
  private lateinit var debtDao: DebtDao
  private var defaultCategoryId: Long = 0

  @Before
  fun setUp() = runTest {
    val context: Context = RuntimeEnvironment.getApplication()
    db = AppDatabase.createInMemory(context, withDefaultSeed = false)
    categoryDao = db.categoryDao()
    transactionDao = db.transactionDao()
    debtDao = db.debtDao()

    defaultCategoryId = categoryDao.insert(
      Category(
        name = "Tech & Subs",
        type = TransactionType.EXPENSE,
        color = 0xFF123456,
        icon = "devices",
        isDefault = true
      )
    )
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun insertAndGetByIdOnce_returnsItem() = runTest {
    val debt = DebtItem(
      amount = 350000,
      type = DebtType.BORROWED,
      status = DebtStatus.UNPAID,
      categoryId = defaultCategoryId,
      provider = "SPaylater",
      note = "Keyboard",
      dueDate = 20730
    )
    val id = debtDao.insert(debt)

    val loaded = debtDao.getByIdOnce(id)
    assertNotNull(loaded)
    assertEquals(id, loaded?.id)
    assertEquals(350000L, loaded?.amount)
    assertEquals(DebtType.BORROWED, loaded?.type)
    assertEquals(DebtStatus.UNPAID, loaded?.status)
    assertEquals("SPaylater", loaded?.provider)
    assertEquals("Keyboard", loaded?.note)
    assertEquals(20730L, loaded?.dueDate)
    assertNull(loaded?.settledDate)
    assertNull(loaded?.settlementTxId)
  }

  @Test
  fun getUnpaid_onlyReturnsUnpaidSortedByDueDateAscending() = runTest {
    debtDao.insert(
      DebtItem(
        amount = 100000,
        type = DebtType.BORROWED,
        status = DebtStatus.UNPAID,
        categoryId = defaultCategoryId,
        provider = "SPaylater",
        note = "Due later",
        dueDate = 20750
      )
    )
    debtDao.insert(
      DebtItem(
        amount = 50000,
        type = DebtType.BORROWED,
        status = DebtStatus.UNPAID,
        categoryId = defaultCategoryId,
        provider = "GoPay Later",
        note = "Due sooner",
        dueDate = 20720
      )
    )
    debtDao.insert(
      DebtItem(
        amount = 200000,
        type = DebtType.BORROWED,
        status = DebtStatus.SETTLED,
        categoryId = defaultCategoryId,
        provider = "Old Bill",
        note = "Settled already",
        dueDate = 20710,
        settledDate = 20710
      )
    )

    val unpaid = debtDao.getUnpaid().first()
    assertEquals(2, unpaid.size)
    assertEquals(20720L, unpaid[0].dueDate)
    assertEquals("GoPay Later", unpaid[0].provider)
    assertEquals(20750L, unpaid[1].dueDate)
    assertEquals("SPaylater", unpaid[1].provider)
  }

  @Test
  fun settleDebt_forBorrowed_createsExpenseTransactionAndMarksSettled() = runTest {
    val debtId = debtDao.insert(
      DebtItem(
        amount = 150000,
        type = DebtType.BORROWED,
        status = DebtStatus.UNPAID,
        categoryId = defaultCategoryId,
        provider = "SPaylater",
        note = "Earphones",
        dueDate = 20740
      )
    )

    val txId = debtDao.settleDebt(debtId, settlementDate = 20740)
    assertTrue("Generated txId must be positive", txId > 0)

    val settled = debtDao.getByIdOnce(debtId)
    assertNotNull(settled)
    assertEquals(DebtStatus.SETTLED, settled?.status)
    assertEquals(20740L, settled?.settledDate)
    assertEquals(txId, settled?.settlementTxId)

    val tx = transactionDao.getAll().first().firstOrNull { it.id == txId }
    assertNotNull(tx)
    assertEquals(150000L, tx?.amount)
    assertEquals(TransactionType.EXPENSE, tx?.type)
    assertEquals(defaultCategoryId, tx?.categoryId)
    assertEquals(20740L, tx?.date)
    assertEquals("[Settlement] SPaylater: Earphones", tx?.note)
  }

  @Test
  fun settleDebt_forLent_createsIncomeTransactionAndMarksSettled() = runTest {
    val debtId = debtDao.insert(
      DebtItem(
        amount = 50000,
        type = DebtType.LENT,
        status = DebtStatus.UNPAID,
        categoryId = defaultCategoryId,
        provider = "Budi",
        note = "Lunch front",
        dueDate = 20735
      )
    )

    val txId = debtDao.settleDebt(debtId, settlementDate = 20735)
    assertTrue("Generated txId must be positive", txId > 0)

    val settled = debtDao.getByIdOnce(debtId)
    assertEquals(DebtStatus.SETTLED, settled?.status)

    val tx = transactionDao.getAll().first().firstOrNull { it.id == txId }
    assertNotNull(tx)
    assertEquals(50000L, tx?.amount)
    assertEquals(TransactionType.INCOME, tx?.type)
    assertEquals("[Settlement] Budi: Lunch front", tx?.note)
  }

  @Test
  fun settleDebt_isIdempotent_doesNotDuplicateExpenseOnRepeatedCall() = runTest {
    val debtId = debtDao.insert(
      DebtItem(
        amount = 100000,
        type = DebtType.BORROWED,
        status = DebtStatus.UNPAID,
        categoryId = defaultCategoryId,
        provider = "SPaylater",
        note = "Book",
        dueDate = 20730
      )
    )

    val txId1 = debtDao.settleDebt(debtId, settlementDate = 20730)
    val txCountBefore = transactionDao.getAll().first().size

    // Repeated call should return existing txId and create zero new transactions
    val txId2 = debtDao.settleDebt(debtId, settlementDate = 20730)
    val txCountAfter = transactionDao.getAll().first().size

    assertEquals(txId1, txId2)
    assertEquals(txCountBefore, txCountAfter)
  }

  @Test
  fun foreignKeyRestrict_blocksCategoryDeletionWhenReferencedByDebt() = runTest {
    val specialCategoryId = categoryDao.insert(
      Category(
        name = "Special Category",
        type = TransactionType.EXPENSE,
        color = 0xFF654321,
        icon = "star",
        isDefault = false
      )
    )

    debtDao.insert(
      DebtItem(
        amount = 75000,
        type = DebtType.BORROWED,
        status = DebtStatus.UNPAID,
        categoryId = specialCategoryId,
        provider = "SPaylater",
        note = "Special item",
        dueDate = 20730
      )
    )

    // Direct deletion must throw SQLiteConstraintException
    assertThrows(SQLiteConstraintException::class.java) {
      kotlinx.coroutines.runBlocking {
        categoryDao.deleteById(specialCategoryId)
      }
    }

    // Reassign and delete must succeed cleanly
    categoryDao.reassignAndDelete(specialCategoryId, defaultCategoryId)
    assertNull(categoryDao.getByIdOnce(specialCategoryId))

    val updatedDebt = debtDao.getUnpaid().first().first()
    assertEquals(defaultCategoryId, updatedDebt.categoryId)
  }

  @Test
  fun settleDebt_longProviderAndNote_capsGeneratedNoteToMaxNoteLength() = runTest {
    val provider = "P".repeat(60)
    val note = "N".repeat(60)
    val debtId = debtDao.insert(
      DebtItem(
        amount = 150000,
        type = DebtType.BORROWED,
        status = DebtStatus.UNPAID,
        categoryId = defaultCategoryId,
        provider = provider,
        note = note,
        dueDate = 20740
      )
    )

    val txId = debtDao.settleDebt(debtId, settlementDate = 20740)
    val tx = transactionDao.getAll().first().first { it.id == txId }
    val expected = "[Settlement] $provider: $note".take(MAX_NOTE_LENGTH)

    assertEquals(MAX_NOTE_LENGTH, tx.note.length)
    assertEquals(expected, tx.note)
  }

  @Test
  fun settleDebt_longCustomSettlementNote_capsToMaxNoteLength() = runTest {
    val debtId = debtDao.insert(
      DebtItem(
        amount = 150000,
        type = DebtType.BORROWED,
        status = DebtStatus.UNPAID,
        categoryId = defaultCategoryId,
        provider = "SPaylater",
        note = "Earphones",
        dueDate = 20740
      )
    )

    val customNote = "A".repeat(MAX_NOTE_LENGTH + 50)
    val txId = debtDao.settleDebt(debtId, settlementDate = 20740, settlementNote = customNote)
    val tx = transactionDao.getAll().first().first { it.id == txId }

    assertEquals(MAX_NOTE_LENGTH, tx.note.length)
    assertEquals("A".repeat(MAX_NOTE_LENGTH), tx.note)
  }

  @Test
  fun deleteUnpaidById_deletesUnpaidItemAndReturnsOne() = runTest {
    val debtId = debtDao.insert(
      DebtItem(
        amount = 120000,
        type = DebtType.BORROWED,
        status = DebtStatus.UNPAID,
        categoryId = defaultCategoryId,
        provider = "SPaylater",
        note = "Mouse",
        dueDate = 20740
      )
    )

    val deletedCount = debtDao.deleteUnpaidById(debtId)

    assertEquals(1, deletedCount)
    assertNull(debtDao.getByIdOnce(debtId))
    assertTrue(debtDao.getUnpaid().first().isEmpty())
  }

  @Test
  fun deleteUnpaidById_ignoresSettledItemAndReturnsZero() = runTest {
    val debtId = debtDao.insert(
      DebtItem(
        amount = 120000,
        type = DebtType.BORROWED,
        status = DebtStatus.SETTLED,
        categoryId = defaultCategoryId,
        provider = "SPaylater",
        note = "Settled item",
        dueDate = 20740,
        settledDate = 20740
      )
    )

    val deletedCount = debtDao.deleteUnpaidById(debtId)

    assertEquals(0, deletedCount)
    assertNotNull(debtDao.getByIdOnce(debtId))
  }

  @Test
  fun deleteUnpaidById_missingIdReturnsZero() = runTest {
    val deletedCount = debtDao.deleteUnpaidById(999_999L)

    assertEquals(0, deletedCount)
  }
}
