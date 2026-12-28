package com.financetracker.app.ui.entry

import androidx.lifecycle.SavedStateHandle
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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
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
    var currentTransaction: Transaction? = null

    override fun getAll(): Flow<List<Transaction>> = MutableStateFlow(emptyList())

    override suspend fun getByIdOnce(id: Long): Transaction? = currentTransaction

    override suspend fun getBetweenOnce(fromEpochDay: Long, toEpochDay: Long): List<TransactionExport> = emptyList()

    val insertedTransactions = mutableListOf<Transaction>()
    val updatedTransactions = mutableListOf<Transaction>()
    val deletedIds = mutableListOf<Long>()

    override suspend fun insert(transaction: Transaction): Long {
      insertedTransactions.add(transaction)
      return if (transaction.id != 0L) transaction.id else insertedTransactions.size.toLong()
    }

    override suspend fun update(transaction: Transaction) {
      currentTransaction = transaction
      updatedTransactions.add(transaction)
    }

    override suspend fun deleteById(id: Long) {
      deletedIds.add(id)
    }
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
  fun midEdit_uncommittedUserEditsSurviveCategoryFlowEmission() = runTest(testDispatcher) {
    val initialCat = Category(id = 1L, name = "Food", type = TransactionType.EXPENSE, color = 1L, icon = "food")
    val newCat = Category(id = 2L, name = "Transport", type = TransactionType.EXPENSE, color = 2L, icon = "car")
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
    }
    val fakeCatDao = FakeCategoryDao().apply {
      categoriesFlow.value = listOf(initialCat)
    }

    val viewModel = AddEditTransactionViewModel(
      transactionDao = fakeTxDao,
      categoryDao = fakeCatDao,
      transactionId = 10L
    )
    advanceUntilIdle()

    viewModel.onAmountChange("125000")
    viewModel.onNoteChange("Draft note in progress")
    advanceUntilIdle()

    assertEquals("125000", viewModel.uiState.value.amountText)
    assertEquals("Draft note in progress", viewModel.uiState.value.note)

    fakeCatDao.categoriesFlow.value = listOf(initialCat, newCat)
    advanceUntilIdle()

    assertEquals("125000", viewModel.uiState.value.amountText)
    assertEquals("Draft note in progress", viewModel.uiState.value.note)
    assertEquals(1L, viewModel.uiState.value.selectedCategoryId)
    assertEquals(2, viewModel.uiState.value.categories.size)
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

    assertEquals("Gagal menyimpan transaksi", viewModel.uiState.value.error)
    assertFalse(viewModel.saved.value)

    shouldFail = false
    viewModel.save()
    advanceUntilIdle()

    assertTrue(viewModel.saved.value)
  }

  @Test
  fun delete_whenDaoThrows_surfacesErrorAndDoesNotMarkDeleted() = runTest(testDispatcher) {
    val throwingDao = object : FakeTransactionDao() {
      init {
        currentTransaction = Transaction(
          id = 42L,
          amount = 50000L,
          type = TransactionType.EXPENSE,
          categoryId = 1L,
          date = 20000L,
          note = "Lunch"
        )
      }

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

    assertEquals("Gagal menghapus transaksi", viewModel.uiState.value.error)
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
    assertEquals("Gagal menyimpan transaksi", viewModel.uiState.value.error)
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
    assertEquals("Gagal menyimpan transaksi", viewModel.uiState.value.error)

    shouldFail = false
    viewModel.save()
    advanceUntilIdle()

    assertTrue(viewModel.saved.value)
    assertEquals(1, throwingDebtDao.insertedDebts.size)
  }

  @Test
  fun init_withInvalidSavedStateEnums_fallsBackToDefaults() = runTest(testDispatcher) {
    val savedState = SavedStateHandle(
      mapOf(
        AddEditTransactionViewModel.KEY_RESTORED to true,
        AddEditTransactionViewModel.KEY_TYPE to "CORRUPTED_TYPE",
        AddEditTransactionViewModel.KEY_PAYMENT_METHOD to "CORRUPTED_METHOD",
        AddEditTransactionViewModel.KEY_AMOUNT to "45000"
      )
    )

    val viewModel = AddEditTransactionViewModel(
      transactionDao = FakeTransactionDao(),
      categoryDao = FakeCategoryDao(),
      savedStateHandle = savedState
    )
    advanceUntilIdle()

    assertEquals(TransactionType.EXPENSE, viewModel.uiState.value.transactionType)
    assertEquals(PaymentMethod.CASH, viewModel.uiState.value.paymentMethod)
    assertEquals("45000", viewModel.uiState.value.amountText)
  }

  @Test
  fun init_whenGetByIdOnceThrows_surfacesLoadErrorAndBlocksSaveEvenAfterFieldEdit() = runTest(testDispatcher) {
    val throwingDao = object : FakeTransactionDao() {
      override suspend fun getByIdOnce(id: Long): Transaction? {
        throw RuntimeException("DB read error")
      }
    }
    val fakeCatDao = FakeCategoryDao().apply {
      categoriesFlow.value = listOf(
        Category(id = 1L, name = "Food", type = TransactionType.EXPENSE, color = 1L, icon = "food")
      )
    }
    val savedState = SavedStateHandle()

    val viewModel = AddEditTransactionViewModel(
      transactionDao = throwingDao,
      categoryDao = fakeCatDao,
      transactionId = 10L,
      savedStateHandle = savedState
    )
    advanceUntilIdle()

    assertTrue(viewModel.uiState.value.isEditing)
    assertEquals("Gagal memuat transaksi", viewModel.uiState.value.error)
    assertFalse(savedState.get<Boolean>(AddEditTransactionViewModel.KEY_RESTORED) == true)

    viewModel.onAmountChange("50000")
    assertEquals(null, viewModel.uiState.value.error)

    viewModel.save()
    advanceUntilIdle()

    assertEquals("Gagal memuat transaksi", viewModel.uiState.value.error)
    assertFalse(viewModel.saved.value)
    assertTrue(throwingDao.insertedTransactions.isEmpty())
    assertTrue(throwingDao.updatedTransactions.isEmpty())
  }

  @Test
  fun init_whenTransactionNotFound_surfacesNotFoundErrorAndBlocksSaveEvenAfterFieldEdit() = runTest(testDispatcher) {
    val fakeTxDao = FakeTransactionDao().apply { currentTransaction = null }
    val fakeCatDao = FakeCategoryDao().apply {
      categoriesFlow.value = listOf(
        Category(id = 1L, name = "Food", type = TransactionType.EXPENSE, color = 1L, icon = "food")
      )
    }
    val savedState = SavedStateHandle()

    val viewModel = AddEditTransactionViewModel(
      transactionDao = fakeTxDao,
      categoryDao = fakeCatDao,
      transactionId = 99L,
      savedStateHandle = savedState
    )
    advanceUntilIdle()

    assertTrue(viewModel.uiState.value.isEditing)
    assertEquals("Transaksi tidak ditemukan", viewModel.uiState.value.error)
    assertFalse(savedState.get<Boolean>(AddEditTransactionViewModel.KEY_RESTORED) == true)

    viewModel.onAmountChange("50000")
    viewModel.onCategorySelected(1L)
    assertEquals(null, viewModel.uiState.value.error)

    viewModel.save()
    advanceUntilIdle()

    assertEquals("Transaksi tidak ditemukan", viewModel.uiState.value.error)
    assertFalse(viewModel.saved.value)
    assertTrue(fakeTxDao.insertedTransactions.isEmpty())
    assertTrue(fakeTxDao.updatedTransactions.isEmpty())
  }

  @Test
  fun delete_whenGetByIdOnceThrows_blocksDeleteAndSurfacesLoadError() = runTest(testDispatcher) {
    val throwingDao = object : FakeTransactionDao() {
      override suspend fun getByIdOnce(id: Long): Transaction? {
        throw RuntimeException("DB read error")
      }
    }
    val viewModel = AddEditTransactionViewModel(
      transactionDao = throwingDao,
      categoryDao = FakeCategoryDao(),
      transactionId = 10L
    )
    advanceUntilIdle()

    viewModel.onAmountChange("50000")
    assertEquals(null, viewModel.uiState.value.error)

    viewModel.delete()
    advanceUntilIdle()

    assertEquals("Gagal memuat transaksi", viewModel.uiState.value.error)
    assertFalse(viewModel.deleted.value)
    assertTrue(throwingDao.deletedIds.isEmpty())
  }

  @Test
  fun delete_whenTransactionNotFound_blocksDeleteAndSurfacesNotFoundError() = runTest(testDispatcher) {
    val fakeTxDao = FakeTransactionDao().apply { currentTransaction = null }
    val viewModel = AddEditTransactionViewModel(
      transactionDao = fakeTxDao,
      categoryDao = FakeCategoryDao(),
      transactionId = 99L
    )
    advanceUntilIdle()

    viewModel.onAmountChange("50000")
    assertEquals(null, viewModel.uiState.value.error)

    viewModel.delete()
    advanceUntilIdle()

    assertEquals("Transaksi tidak ditemukan", viewModel.uiState.value.error)
    assertFalse(viewModel.deleted.value)
    assertTrue(fakeTxDao.deletedIds.isEmpty())
  }

  @Test
  fun delete_happyPath_deletesTransactionAndMarksDeleted() = runTest(testDispatcher) {
    val fakeTxDao = FakeTransactionDao().apply {
      currentTransaction = Transaction(
        id = 42L,
        amount = 50000L,
        type = TransactionType.EXPENSE,
        categoryId = 1L,
        date = 20000L,
        note = "Lunch"
      )
    }
    val viewModel = AddEditTransactionViewModel(
      transactionDao = fakeTxDao,
      categoryDao = FakeCategoryDao(),
      transactionId = 42L
    )
    advanceUntilIdle()

    viewModel.delete()
    advanceUntilIdle()

    assertEquals(listOf(42L), fakeTxDao.deletedIds)
    assertTrue(viewModel.deleted.value)
    assertEquals(null, viewModel.uiState.value.error)
  }

  @Test
  fun delete_doubleTapAndSaveMutualExclusion_guardsInFlightOperations() = runTest(testDispatcher) {
    val deleteStarted = CompletableDeferred<Unit>()
    val releaseDelete = CompletableDeferred<Unit>()
    var deleteCalls = 0
    val suspendingDeleteDao = object : FakeTransactionDao() {
      init {
        currentTransaction = Transaction(
          id = 42L,
          amount = 50000L,
          type = TransactionType.EXPENSE,
          categoryId = 1L,
          date = 20000L,
          note = "Lunch"
        )
      }

      override suspend fun deleteById(id: Long) {
        deleteCalls++
        deleteStarted.complete(Unit)
        releaseDelete.await()
        super.deleteById(id)
      }
    }
    val fakeCatDao = FakeCategoryDao().apply {
      categoriesFlow.value = listOf(
        Category(id = 1L, name = "Food", type = TransactionType.EXPENSE, color = 1L, icon = "food")
      )
    }

    val vm1 = AddEditTransactionViewModel(
      transactionDao = suspendingDeleteDao,
      categoryDao = fakeCatDao,
      transactionId = 42L
    )
    advanceUntilIdle()

    vm1.delete()
    deleteStarted.await()
    vm1.delete()
    vm1.save()
    releaseDelete.complete(Unit)
    advanceUntilIdle()

    assertEquals(1, deleteCalls)
    assertEquals(listOf(42L), suspendingDeleteDao.deletedIds)
    assertTrue(suspendingDeleteDao.updatedTransactions.isEmpty())
    assertTrue(vm1.deleted.value)
    assertFalse(vm1.saved.value)

    val saveStarted = CompletableDeferred<Unit>()
    val releaseSave = CompletableDeferred<Unit>()
    val suspendingSaveDao = object : FakeTransactionDao() {
      init {
        currentTransaction = Transaction(
          id = 43L,
          amount = 50000L,
          type = TransactionType.EXPENSE,
          categoryId = 1L,
          date = 20000L,
          note = "Dinner"
        )
      }

      override suspend fun update(transaction: Transaction) {
        saveStarted.complete(Unit)
        releaseSave.await()
        super.update(transaction)
      }
    }

    val vm2 = AddEditTransactionViewModel(
      transactionDao = suspendingSaveDao,
      categoryDao = fakeCatDao,
      transactionId = 43L
    )
    advanceUntilIdle()

    vm2.save()
    saveStarted.await()
    vm2.delete()
    releaseSave.complete(Unit)
    advanceUntilIdle()

    assertTrue(suspendingSaveDao.deletedIds.isEmpty())
    assertFalse(vm2.deleted.value)
    assertTrue(vm2.saved.value)
    assertEquals(1, suspendingSaveDao.updatedTransactions.size)
  }

  @Test
  fun save_invalidInputs_surfacesValidationErrors() = runTest(testDispatcher) {
    val fakeTxDao = FakeTransactionDao()
    val fakeDebtDao = FakeDebtDao()
    val fakeCatDao = FakeCategoryDao()

    val vmNoCategory = AddEditTransactionViewModel(
      transactionDao = fakeTxDao,
      categoryDao = fakeCatDao,
      debtDao = fakeDebtDao
    )
    advanceUntilIdle()

    vmNoCategory.save()
    assertEquals("Masukkan nominal lebih dari nol", vmNoCategory.uiState.value.error)

    vmNoCategory.onAmountChange("50000")
    vmNoCategory.save()
    assertEquals("Pilih kategori terlebih dahulu", vmNoCategory.uiState.value.error)

    fakeCatDao.categoriesFlow.value = listOf(
      Category(id = 1L, name = "Gadgets", type = TransactionType.EXPENSE, color = 1L, icon = "devices")
    )
    advanceUntilIdle()

    vmNoCategory.onPaymentMethodChange(PaymentMethod.PAYLATER)
    vmNoCategory.onProviderChange("   ")
    vmNoCategory.save()
    assertEquals("Masukkan nama penyedia atau pihak terkait", vmNoCategory.uiState.value.error)

    assertFalse(vmNoCategory.saved.value)
    assertTrue(fakeTxDao.insertedTransactions.isEmpty())
    assertTrue(fakeDebtDao.insertedDebts.isEmpty())
  }

  @Test
  fun save_inEditMode_updatesExistingTransaction() = runTest(testDispatcher) {
    val fakeTxDao = FakeTransactionDao().apply {
      currentTransaction = Transaction(
        id = 10L,
        amount = 50000L,
        type = TransactionType.EXPENSE,
        categoryId = 1L,
        date = 20000L,
        note = "Old"
      )
    }
    val fakeCatDao = FakeCategoryDao().apply {
      categoriesFlow.value = listOf(
        Category(id = 1L, name = "Food", type = TransactionType.EXPENSE, color = 1L, icon = "food")
      )
    }
    val viewModel = AddEditTransactionViewModel(
      transactionDao = fakeTxDao,
      categoryDao = fakeCatDao,
      transactionId = 10L
    )
    advanceUntilIdle()

    viewModel.onAmountChange("80000")
    viewModel.onNoteChange("Updated")
    viewModel.save()
    advanceUntilIdle()

    assertTrue(viewModel.saved.value)
    assertTrue(fakeTxDao.insertedTransactions.isEmpty())
    assertEquals(1, fakeTxDao.updatedTransactions.size)
    val updated = fakeTxDao.updatedTransactions.single()
    assertEquals(10L, updated.id)
    assertEquals(80000L, updated.amount)
    assertEquals("Updated", updated.note)
  }

  @Test
  fun save_doubleTapConcurrencyGuard_insertsOnlyOnce() = runTest(testDispatcher) {
    val started = CompletableDeferred<Unit>()
    val release = CompletableDeferred<Unit>()
    var insertCalls = 0
    val suspendingDao = object : FakeTransactionDao() {
      override suspend fun insert(transaction: Transaction): Long {
        insertCalls++
        started.complete(Unit)
        release.await()
        return super.insert(transaction)
      }
    }
    val fakeCatDao = FakeCategoryDao().apply {
      categoriesFlow.value = listOf(
        Category(id = 1L, name = "Food", type = TransactionType.EXPENSE, color = 1L, icon = "food")
      )
    }

    val viewModel = AddEditTransactionViewModel(
      transactionDao = suspendingDao,
      categoryDao = fakeCatDao
    )
    advanceUntilIdle()

    viewModel.onAmountChange("50000")
    viewModel.save()
    started.await()
    viewModel.save()
    release.complete(Unit)
    advanceUntilIdle()

    assertEquals(1, insertCalls)
    assertEquals(1, suspendingDao.insertedTransactions.size)
    assertTrue(viewModel.saved.value)
  }

  @Test
  fun defaultProvider_isEmptyString() = runTest(testDispatcher) {
    val viewModel = AddEditTransactionViewModel(
      transactionDao = FakeTransactionDao(),
      categoryDao = FakeCategoryDao()
    )
    advanceUntilIdle()

    assertEquals("", viewModel.uiState.value.provider)
  }

  @Test
  fun onKeypadPress_handlesDigitsTripleZeroBackspaceClearAndDigitCap() = runTest(testDispatcher) {
    val savedState = SavedStateHandle()
    val viewModel = AddEditTransactionViewModel(
      transactionDao = FakeTransactionDao(),
      categoryDao = FakeCategoryDao(),
      savedStateHandle = savedState
    )
    advanceUntilIdle()

    // Leading zero and 000 on empty input stay empty
    viewModel.onKeypadPress("0")
    assertEquals("", viewModel.uiState.value.amountText)
    viewModel.onKeypadPress("000")
    assertEquals("", viewModel.uiState.value.amountText)

    // Build 25000
    viewModel.onKeypadPress("2")
    viewModel.onKeypadPress("5")
    viewModel.onKeypadPress("000")
    assertEquals("25000", viewModel.uiState.value.amountText)
    assertEquals("25000", savedState.get<String>(AddEditTransactionViewModel.KEY_AMOUNT))

    // Backspace removes one digit
    viewModel.onKeypadPress("BACKSPACE")
    assertEquals("2500", viewModel.uiState.value.amountText)

    // Clear resets to empty
    viewModel.onKeypadPress("CLEAR")
    assertEquals("", viewModel.uiState.value.amountText)

    // Cap at MAX_AMOUNT_DIGITS (12)
    repeat(15) { viewModel.onKeypadPress("9") }
    assertEquals(12, viewModel.uiState.value.amountText.length)
    viewModel.onKeypadPress("000")
    assertEquals(12, viewModel.uiState.value.amountText.length)
  }

  @Test
  fun advanceToStage2_validatesPositiveAmountAndPersistsStage() = runTest(testDispatcher) {
    val savedState = SavedStateHandle()
    val viewModel = AddEditTransactionViewModel(
      transactionDao = FakeTransactionDao(),
      categoryDao = FakeCategoryDao(),
      savedStateHandle = savedState
    )
    advanceUntilIdle()

    assertEquals(0, viewModel.uiState.value.stage)
    viewModel.advanceToStage2()
    assertEquals(0, viewModel.uiState.value.stage)
    assertEquals("Masukkan nominal lebih dari nol", viewModel.uiState.value.error)

    viewModel.onKeypadPress("5")
    viewModel.onKeypadPress("000")
    viewModel.advanceToStage2()

    assertEquals(1, viewModel.uiState.value.stage)
    assertEquals(null, viewModel.uiState.value.error)
    assertEquals(1, savedState.get<Int>(AddEditTransactionViewModel.KEY_STAGE))

    viewModel.goToStage(0)
    assertEquals(0, viewModel.uiState.value.stage)
    assertEquals(0, savedState.get<Int>(AddEditTransactionViewModel.KEY_STAGE))
  }

  @Test
  fun selectCategoryAndSaveCash_insertsEmitsSaveResultAndGuardsDoubleTap() = runTest(testDispatcher) {
    val started = CompletableDeferred<Unit>()
    val release = CompletableDeferred<Unit>()
    var insertCalls = 0
    val suspendingDao = object : FakeTransactionDao() {
      override suspend fun insert(transaction: Transaction): Long {
        insertCalls++
        started.complete(Unit)
        release.await()
        return super.insert(transaction)
      }
    }
    val fakeCatDao = FakeCategoryDao().apply {
      categoriesFlow.value = listOf(
        Category(id = 7L, name = "Makanan", type = TransactionType.EXPENSE, color = 1L, icon = "restaurant")
      )
    }

    val viewModel = AddEditTransactionViewModel(
      transactionDao = suspendingDao,
      categoryDao = fakeCatDao
    )
    advanceUntilIdle()

    viewModel.onKeypadPress("4")
    viewModel.onKeypadPress("5")
    viewModel.onKeypadPress("000")
    viewModel.onNoteChange("Nasi Padang")

    viewModel.selectCategoryAndSaveCash(7L)
    started.await()
    viewModel.selectCategoryAndSaveCash(7L)
    release.complete(Unit)
    advanceUntilIdle()

    assertEquals(1, insertCalls)
    assertTrue(viewModel.saved.value)
    assertEquals(
      SaveResult.TransactionSaved(
        id = 1L,
        amount = 45_000L,
        categoryName = "Makanan",
        isEdit = false
      ),
      viewModel.saveResult.value
    )
    val inserted = suspendingDao.insertedTransactions.single()
    assertEquals(7L, inserted.categoryId)
    assertEquals(45_000L, inserted.amount)
    assertEquals("Nasi Padang", inserted.note)

    viewModel.consumeSaveResult()
    assertEquals(null, viewModel.saveResult.value)
  }

  @Test
  fun save_emitsSaveResultForEditAndDebt() = runTest(testDispatcher) {
    val fakeTxDao = FakeTransactionDao().apply {
      currentTransaction = Transaction(
        id = 15L,
        amount = 20_000L,
        type = TransactionType.EXPENSE,
        categoryId = 3L,
        date = 20_000L,
        note = "Kopi"
      )
    }
    val fakeCatDao = FakeCategoryDao().apply {
      categoriesFlow.value = listOf(
        Category(id = 3L, name = "Minuman", type = TransactionType.EXPENSE, color = 1L, icon = "restaurant")
      )
    }

    val editVm = AddEditTransactionViewModel(
      transactionDao = fakeTxDao,
      categoryDao = fakeCatDao,
      transactionId = 15L
    )
    advanceUntilIdle()

    editVm.onAmountChange("35000")
    editVm.save()
    advanceUntilIdle()

    assertEquals(
      SaveResult.TransactionSaved(
        id = 15L,
        amount = 35_000L,
        categoryName = "Minuman",
        isEdit = true
      ),
      editVm.saveResult.value
    )

    val fakeDebtDao = FakeDebtDao()
    val debtVm = AddEditTransactionViewModel(
      transactionDao = FakeTransactionDao(),
      categoryDao = fakeCatDao,
      debtDao = fakeDebtDao
    )
    advanceUntilIdle()

    debtVm.onModeSelected(TransactionType.EXPENSE, PaymentMethod.PAYLATER)
    debtVm.onAmountChange("120000")
    debtVm.onProviderChange("SPaylater")
    debtVm.save()
    advanceUntilIdle()

    assertEquals(
      SaveResult.DebtSaved(
        id = 1L,
        amount = 120_000L,
        provider = "SPaylater",
        debtType = DebtType.BORROWED
      ),
      debtVm.saveResult.value
    )
  }
}
