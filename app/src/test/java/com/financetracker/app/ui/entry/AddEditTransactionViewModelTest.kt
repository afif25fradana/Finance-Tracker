package com.financetracker.app.ui.entry

import com.financetracker.app.data.dao.CategoryDao
import com.financetracker.app.data.dao.CategoryRefCount
import com.financetracker.app.data.dao.DebtDao
import com.financetracker.app.data.dao.TransactionDao
import com.financetracker.app.data.entity.DebtItem
import com.financetracker.app.data.entity.DebtStatus
import com.financetracker.app.data.entity.DebtType
import com.financetracker.app.data.dao.TransactionExport
import com.financetracker.app.data.entity.Category
import com.financetracker.app.data.entity.Transaction
import com.financetracker.app.data.entity.TransactionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddEditTransactionViewModelTest {

  private val testDispatcher = StandardTestDispatcher()

  private class FakeCategoryDao : CategoryDao() {
    val categoriesFlow = MutableStateFlow<List<Category>>(emptyList())
    override fun getAll(): Flow<List<Category>> = categoriesFlow
    override suspend fun getByIdOnce(id: Long): Category? = categoriesFlow.value.find { it.id == id }
    override suspend fun insert(category: Category): Long = 1L
    override suspend fun update(category: Category) {}
    override suspend fun delete(category: Category) {}
    override fun transactionCounts(): Flow<List<CategoryRefCount>> = MutableStateFlow(emptyList())
    override fun recurringCounts(): Flow<List<CategoryRefCount>> = MutableStateFlow(emptyList())
    override fun debtCounts(): Flow<List<CategoryRefCount>> = MutableStateFlow(emptyList())
    override suspend fun reassignTransactions(oldId: Long, newId: Long) {}
    override suspend fun reassignRecurring(oldId: Long, newId: Long) {}
    override suspend fun reassignDebt(oldId: Long, newId: Long) {}
    override suspend fun deleteById(id: Long) {}
  }

  private open class FakeDebtDao : DebtDao() {
    val insertedDebts = mutableListOf<DebtItem>()
    val debtsFlow = MutableStateFlow<List<DebtItem>>(emptyList())

    override fun getUnpaid(): Flow<List<DebtItem>> = debtsFlow
    override fun getAll(): Flow<List<DebtItem>> = debtsFlow
    override suspend fun getByIdOnce(id: Long): DebtItem? = insertedDebts.find { it.id == id }
    override suspend fun insert(item: DebtItem): Long {
      insertedDebts.add(item)
      return if (item.id != 0L) item.id else insertedDebts.size.toLong()
    }
    override suspend fun insertTransaction(tx: Transaction): Long = tx.id
    override suspend fun update(item: DebtItem) {}
    override suspend fun delete(item: DebtItem) {}
    override suspend fun reassignCategory(oldCategoryId: Long, newCategoryId: Long): Int = 0
    override suspend fun countByCategoryId(categoryId: Long): Int = 0
  }


  private open class FakeTransactionDao : TransactionDao {
    val continuousFlow = MutableSharedFlow<Transaction?>(replay = 1)
    var currentTransaction: Transaction? = null

    override fun getAll(): Flow<List<Transaction>> = MutableStateFlow(emptyList())

    override suspend fun getByIdOnce(id: Long): Transaction? = currentTransaction

    override suspend fun getBetweenOnce(fromEpochDay: Long, toEpochDay: Long): List<TransactionExport> = emptyList()

    val insertedTransactions = mutableListOf<Transaction>()
    override suspend fun insert(transaction: Transaction): Long {
      insertedTransactions.add(transaction)
      return transaction.id
    }

    override suspend fun update(transaction: Transaction) {
      currentTransaction = transaction
      continuousFlow.tryEmit(transaction)
    }

    override suspend fun deleteById(id: Long) {}
  }




  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun loadForEdit_loadsInitialTransactionState() = runTest(testDispatcher) {
    val fakeTxDao = FakeTransactionDao().apply {
      currentTransaction = Transaction(
        id = 10L,
        amount = 50000L,
        type = TransactionType.EXPENSE,
        categoryId = 1L,
        date = 20000L,
        note = "Original Note"
      )
    }
    val fakeCatDao = FakeCategoryDao()

    val viewModel = AddEditTransactionViewModel(
      transactionDao = fakeTxDao,
      categoryDao = fakeCatDao,
      transactionId = 10L
    )
    advanceUntilIdle()

    assertEquals("50000", viewModel.uiState.value.amountText)
    assertEquals("Original Note", viewModel.uiState.value.note)
    assertEquals(TransactionType.EXPENSE, viewModel.uiState.value.transactionType)
    assertEquals(true, viewModel.uiState.value.isEditing)
  }

  @Test
  fun midEdit_uncommittedUserEditsNotOverwrittenByFlowOrTableInvalidation() = runTest(testDispatcher) {
    val initialTx = Transaction(
      id = 10L,
      amount = 50000L,
      type = TransactionType.EXPENSE,
      categoryId = 1L,
      date = 20000L,
      note = "Original Note"
    )
    val fakeTxDao = FakeTransactionDao().apply {
      currentTransaction = initialTx
      continuousFlow.tryEmit(initialTx)
    }
    val fakeCatDao = FakeCategoryDao()

    val viewModel = AddEditTransactionViewModel(
      transactionDao = fakeTxDao,
      categoryDao = fakeCatDao,
      transactionId = 10L
    )
    advanceUntilIdle()

    // User is mid-edit, typing a new amount and a new note
    viewModel.onAmountChange("125000")
    viewModel.onNoteChange("Draft note in progress")
    advanceUntilIdle()

    assertEquals("125000", viewModel.uiState.value.amountText)
    assertEquals("Draft note in progress", viewModel.uiState.value.note)

    // Simulate an external table invalidation or concurrent DB write emitting to the continuous flow
    val externalTx = initialTx.copy(note = "External Background Change", amount = 75000L)
    fakeTxDao.continuousFlow.emit(externalTx)
    advanceUntilIdle()

    // With one-shot getByIdOnce, the continuous Flow is not collected, so active user edits survive
    assertEquals("125000", viewModel.uiState.value.amountText)
    assertEquals("Draft note in progress", viewModel.uiState.value.note)
  }

  @Test
  fun onNoteChange_pastedOversizedNote_capsAt100Chars() = runTest {
    val viewModel = AddEditTransactionViewModel(
      transactionDao = FakeTransactionDao(),
      categoryDao = FakeCategoryDao(),
      transactionId = null
    )
    val pastedText = "A".repeat(250) // 250 chars pasted
    viewModel.onNoteChange(pastedText)

    val note = viewModel.uiState.value.note
    assertEquals(com.financetracker.app.ui.components.MAX_NOTE_LENGTH, note.length)
    assertEquals(100, note.length)
    assertEquals("A".repeat(100), note)
  }

  @Test
  fun save_whenDaoThrows_resetsSavingAndSurfacesError() = runTest(testDispatcher) {
    var shouldFail = true
    val throwingDao = object : FakeTransactionDao() {
      override suspend fun insert(transaction: Transaction): Long {
        if (shouldFail) throw RuntimeException("DB Disk Full")
        return super.insert(transaction)
      }
    }
    val fakeCatDao = FakeCategoryDao().apply {
      categoriesFlow.value = listOf(
        Category(id = 1L, name = "Groceries", type = TransactionType.EXPENSE, color = 1L, icon = "cart", isDefault = false)
      )
    }
    val viewModel = AddEditTransactionViewModel(
      transactionDao = throwingDao,
      categoryDao = fakeCatDao,
      transactionId = null
    )
    advanceUntilIdle()
    viewModel.onAmountChange("50000")
    viewModel.onCategorySelected(1L)

    viewModel.save()
    advanceUntilIdle()

    assertEquals("Failed to save transaction", viewModel.uiState.value.error)
    assertFalse(viewModel.saved.value)

    shouldFail = false
    viewModel.save()
    advanceUntilIdle()

    assertTrue(viewModel.saved.value)
  }

  @Test
  fun delete_whenDaoThrows_surfacesErrorAndDoesNotMarkDeleted() = runTest(testDispatcher) {
    val throwingDao = object : FakeTransactionDao() {
      override suspend fun deleteById(id: Long) {
        throw RuntimeException("DB Delete Failed")
      }
    }
    val viewModel = AddEditTransactionViewModel(
      transactionDao = throwingDao,
      categoryDao = FakeCategoryDao(),
      transactionId = 42L
    )
    advanceUntilIdle()

    viewModel.delete()
    advanceUntilIdle()

    assertEquals("Failed to delete transaction", viewModel.uiState.value.error)
    assertFalse(viewModel.deleted.value)
  }
  @Test
  fun save_inPaylaterExpenseMode_insertsIntoDebtDaoAndNotTransactionDao() = runTest(testDispatcher) {
    val fakeTxDao = FakeTransactionDao()
    val fakeCatDao = FakeCategoryDao().apply {
      categoriesFlow.value = listOf(
        Category(id = 1L, name = "Gadgets", type = TransactionType.EXPENSE, color = 1L, icon = "devices")
      )
    }
    val fakeDebtDao = FakeDebtDao()

    val viewModel = AddEditTransactionViewModel(
      transactionDao = fakeTxDao,
      categoryDao = fakeCatDao,
      debtDao = fakeDebtDao
    )
    advanceUntilIdle()

    viewModel.onTypeSelected(TransactionType.EXPENSE)
    viewModel.onPaymentMethodChange(PaymentMethod.PAYLATER)
    viewModel.onAmountChange("300000")
    viewModel.onProviderChange("SPaylater")
    viewModel.onCategorySelected(1L)
    viewModel.onNoteChange("Monthly gadget purchase")
    viewModel.onDueDateSelected(20500L)

    viewModel.save()
    advanceUntilIdle()

    assertTrue(viewModel.saved.value)
    assertEquals(0, fakeTxDao.insertedTransactions.size)
    assertEquals(1, fakeDebtDao.insertedDebts.size)

    val savedDebt = fakeDebtDao.insertedDebts.single()
    assertEquals(300_000L, savedDebt.amount)
    assertEquals(DebtType.BORROWED, savedDebt.type)
    assertEquals(DebtStatus.UNPAID, savedDebt.status)
    assertEquals(1L, savedDebt.categoryId)
    assertEquals("SPaylater", savedDebt.provider)
    assertEquals("Monthly gadget purchase", savedDebt.note)
    assertEquals(20500L, savedDebt.dueDate)
  }

  @Test
  fun save_inTalanganIncomeMode_insertsIntoDebtDaoAndNotTransactionDao() = runTest(testDispatcher) {
    val fakeTxDao = FakeTransactionDao()
    val fakeCatDao = FakeCategoryDao().apply {
      categoriesFlow.value = listOf(
        Category(id = 2L, name = "Reimbursement", type = TransactionType.INCOME, color = 2L, icon = "payments")
      )
    }
    val fakeDebtDao = FakeDebtDao()

    val viewModel = AddEditTransactionViewModel(
      transactionDao = fakeTxDao,
      categoryDao = fakeCatDao,
      debtDao = fakeDebtDao
    )
    advanceUntilIdle()

    viewModel.onTypeSelected(TransactionType.INCOME)
    viewModel.onPaymentMethodChange(PaymentMethod.PAYLATER)
    viewModel.onAmountChange("75000")
    viewModel.onProviderChange("Budi")
    viewModel.onCategorySelected(2L)
    viewModel.onNoteChange("Lunch share")
    viewModel.onDueDateSelected(20100L)

    viewModel.save()
    advanceUntilIdle()

    assertTrue(viewModel.saved.value)
    assertEquals(0, fakeTxDao.insertedTransactions.size)
    assertEquals(1, fakeDebtDao.insertedDebts.size)

    val savedDebt = fakeDebtDao.insertedDebts.single()
    assertEquals(75_000L, savedDebt.amount)
    assertEquals(DebtType.LENT, savedDebt.type)
    assertEquals(DebtStatus.UNPAID, savedDebt.status)
    assertEquals(2L, savedDebt.categoryId)
    assertEquals("Budi", savedDebt.provider)
    assertEquals("Lunch share", savedDebt.note)
  }

  @Test
  fun save_inPaylaterMode_whenDebtDaoIsNull_failsAndDoesNotMarkSaved() = runTest(testDispatcher) {
    val fakeTxDao = FakeTransactionDao()
    val fakeCatDao = FakeCategoryDao().apply {
      categoriesFlow.value = listOf(
        Category(id = 1L, name = "Gadgets", type = TransactionType.EXPENSE, color = 1L, icon = "devices")
      )
    }

    val viewModel = AddEditTransactionViewModel(
      transactionDao = fakeTxDao,
      categoryDao = fakeCatDao,
      debtDao = null
    )
    advanceUntilIdle()

    viewModel.onTypeSelected(TransactionType.EXPENSE)
    viewModel.onPaymentMethodChange(PaymentMethod.PAYLATER)
    viewModel.onAmountChange("150000")
    viewModel.onProviderChange("SPaylater")
    viewModel.onCategorySelected(1L)

    viewModel.save()
    advanceUntilIdle()

    assertFalse(viewModel.saved.value)
    assertEquals("Failed to save transaction", viewModel.uiState.value.error)
    assertEquals(0, fakeTxDao.insertedTransactions.size)
  }

  @Test
  fun save_inPaylaterMode_whenDebtDaoThrows_resetsSavingAndAllowsRetry() = runTest(testDispatcher) {
    var shouldFail = true
    val throwingDebtDao = object : FakeDebtDao() {
      override suspend fun insert(item: DebtItem): Long {
        if (shouldFail) throw RuntimeException("Debt insert failed")
        return super.insert(item)
      }
    }
    val fakeCatDao = FakeCategoryDao().apply {
      categoriesFlow.value = listOf(
        Category(id = 1L, name = "Gadgets", type = TransactionType.EXPENSE, color = 1L, icon = "devices")
      )
    }

    val viewModel = AddEditTransactionViewModel(
      transactionDao = FakeTransactionDao(),
      categoryDao = fakeCatDao,
      debtDao = throwingDebtDao
    )
    advanceUntilIdle()

    viewModel.onTypeSelected(TransactionType.EXPENSE)
    viewModel.onPaymentMethodChange(PaymentMethod.PAYLATER)
    viewModel.onAmountChange("150000")
    viewModel.onProviderChange("SPaylater")
    viewModel.onCategorySelected(1L)

    viewModel.save()
    advanceUntilIdle()

    assertFalse(viewModel.saved.value)
    assertEquals("Failed to save transaction", viewModel.uiState.value.error)

    shouldFail = false
    viewModel.save()
    advanceUntilIdle()

    assertTrue(viewModel.saved.value)
    assertEquals(1, throwingDebtDao.insertedDebts.size)
  }
}
