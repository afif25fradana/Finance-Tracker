package com.financetracker.app.ui.categories

import android.database.sqlite.SQLiteConstraintException
import com.financetracker.app.data.dao.CategoryDao
import com.financetracker.app.data.dao.CategoryRefCount
import com.financetracker.app.data.entity.Category
import com.financetracker.app.data.entity.TransactionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CategoriesViewModelTest {

  private val testDispatcher = StandardTestDispatcher()

  private open class TestCategoryDao : CategoryDao() {
    val categoriesFlow = MutableStateFlow<List<Category>>(emptyList())
    val txCountFlow = MutableStateFlow<List<CategoryRefCount>>(emptyList())
    val recurringCountFlow = MutableStateFlow<List<CategoryRefCount>>(emptyList())
    val debtCountFlow = MutableStateFlow<List<CategoryRefCount>>(emptyList())

    var deletedCategories = mutableListOf<Category>()
    var reassignedCalls = mutableListOf<Pair<Long, Long>>()
    var throwOnDelete: Throwable? = null

    override fun getAll(): Flow<List<Category>> = categoriesFlow
    override suspend fun getByIdOnce(id: Long): Category? = categoriesFlow.value.find { it.id == id }
    override suspend fun insert(category: Category): Long = 1L
    override suspend fun update(category: Category) {}
    override suspend fun delete(category: Category) {
      throwOnDelete?.let { throw it }
      deletedCategories.add(category)
    }
    override fun transactionCounts(): Flow<List<CategoryRefCount>> = txCountFlow
    override fun recurringCounts(): Flow<List<CategoryRefCount>> = recurringCountFlow
    override fun debtCounts(): Flow<List<CategoryRefCount>> = debtCountFlow
    override suspend fun reassignTransactions(oldId: Long, newId: Long) {}
    override suspend fun reassignRecurring(oldId: Long, newId: Long) {}
    override suspend fun reassignDebt(oldId: Long, newId: Long) {}
    override suspend fun deleteById(id: Long) {}
    override suspend fun reassignAndDelete(oldId: Long, newId: Long) {
      reassignedCalls.add(oldId to newId)
      super.reassignAndDelete(oldId, newId)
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
  fun delete_whenCategoryDaoThrowsConstraintException_catchesAndSetsErrorMessageInUiState() = runTest(testDispatcher) {
    val category = Category(
      id = 10L,
      name = "Utilities",
      type = TransactionType.EXPENSE,
      color = 0xFF123456,
      icon = "bolt"
    )

    val dao = TestCategoryDao().apply {
      categoriesFlow.value = listOf(category)
      throwOnDelete = SQLiteConstraintException("FOREIGN KEY constraint failed: categories.id referenced")
    }

    val viewModel = CategoriesViewModel(categoryDao = dao)
    val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      viewModel.uiState.collect {}
    }
    advanceUntilIdle()

    viewModel.delete(category, reassignTo = null)
    advanceUntilIdle()

    val errorMessage = viewModel.uiState.value.errorMessage
    assertNotNull("Expected errorMessage to be set when delete fails with SQLiteConstraintException", errorMessage)
    assertTrue("Error message should mention category name", errorMessage!!.contains("Utilities"))
    assertTrue("Error message should mention transaksi", errorMessage.contains("transaksi"))
    assertTrue("Error message should mention pengingat", errorMessage.contains("pengingat"))
    assertTrue("Error message should mention kewajiban", errorMessage.contains("kewajiban"))

    viewModel.clearError()
    advanceUntilIdle()
    assertNull("Expected errorMessage to be cleared", viewModel.uiState.value.errorMessage)

    collectJob.cancel()
  }

  @Test
  fun delete_whenSuccessful_removesCategoryAndNoError() = runTest(testDispatcher) {
    val category = Category(
      id = 10L,
      name = "Groceries",
      type = TransactionType.EXPENSE,
      color = 0xFF123456,
      icon = "cart"
    )

    val dao = TestCategoryDao().apply {
      categoriesFlow.value = listOf(category)
    }

    val viewModel = CategoriesViewModel(categoryDao = dao)
    val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      viewModel.uiState.collect {}
    }
    advanceUntilIdle()

    viewModel.delete(category, reassignTo = null)
    advanceUntilIdle()

    assertEquals(listOf(category), dao.deletedCategories)
    assertNull(viewModel.uiState.value.errorMessage)

    collectJob.cancel()
  }

  @Test
  fun add_pastedOversizedCategoryName_capsAt36Chars() = runTest(testDispatcher) {
    var inserted: Category? = null
    val dao = object : TestCategoryDao() {
      override suspend fun insert(category: Category): Long {
        inserted = category
        return 10L
      }
    }
    val viewModel = CategoriesViewModel(categoryDao = dao)
    val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      viewModel.uiState.collect {}
    }
    advanceUntilIdle()

    val pastedText = "Extremely Long Category Name Pasted From Clipboard Exceeding Thirty Six Characters"
    viewModel.add(name = pastedText, type = TransactionType.EXPENSE, color = 0xFF123456)
    advanceUntilIdle()

    assertNotNull(inserted)
    assertEquals(com.financetracker.app.ui.components.MAX_CATEGORY_NAME_LENGTH, inserted?.name?.length)
    assertEquals(36, inserted?.name?.length)
    assertEquals(pastedText.take(36), inserted?.name)

    collectJob.cancel()
  }

  @Test
  fun add_whenDaoThrows_setsErrorMessage() = runTest(testDispatcher) {
    val dao = object : TestCategoryDao() {
      override suspend fun insert(category: Category): Long = throw RuntimeException("DB Disk Full")
    }
    val viewModel = CategoriesViewModel(categoryDao = dao)
    val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      viewModel.uiState.collect {}
    }
    advanceUntilIdle()

    viewModel.add(name = "New Category", type = TransactionType.EXPENSE, color = 0xFF123456)
    advanceUntilIdle()

    assertEquals("Gagal menambahkan kategori 'New Category'.", viewModel.uiState.value.errorMessage)
    collectJob.cancel()
  }

  @Test
  fun update_whenDaoThrows_setsErrorMessage() = runTest(testDispatcher) {
    val category = Category(id = 1L, name = "Food", type = TransactionType.EXPENSE, color = 1L, icon = "cart")
    val dao = object : TestCategoryDao() {
      override suspend fun update(category: Category) {
        throw RuntimeException("DB Locked")
      }
    }
    val viewModel = CategoriesViewModel(categoryDao = dao)
    val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      viewModel.uiState.collect {}
    }
    advanceUntilIdle()

    viewModel.update(category)
    advanceUntilIdle()

    assertEquals("Gagal memperbarui kategori 'Food'.", viewModel.uiState.value.errorMessage)
    collectJob.cancel()
  }

  @Test
  fun sameTypeNames_evaluatesNamesPerTypeAndExcludesCurrentId() {
    val expenseCat1 = Category(id = 1L, name = "Groceries", type = TransactionType.EXPENSE, color = 1L, icon = "cart")
    val expenseCat2 = Category(id = 2L, name = "Dining", type = TransactionType.EXPENSE, color = 2L, icon = "food")
    val incomeCat1 = Category(id = 3L, name = "Salary", type = TransactionType.INCOME, color = 3L, icon = "cash")
    val incomeCat2 = Category(id = 4L, name = "Groceries", type = TransactionType.INCOME, color = 4L, icon = "cart")

    val state = CategoriesUiState(
      expense = listOf(CategoryRow(expenseCat1, 0, 0), CategoryRow(expenseCat2, 0, 0)),
      income = listOf(CategoryRow(incomeCat1, 0, 0), CategoryRow(incomeCat2, 0, 0))
    )

    val expenseNames = sameTypeNames(state, TransactionType.EXPENSE, excludeId = null)
    assertEquals(setOf("groceries", "dining"), expenseNames)

    val incomeNames = sameTypeNames(state, TransactionType.INCOME, excludeId = null)
    assertEquals(setOf("salary", "groceries"), incomeNames)

    val editingExpenseNames = sameTypeNames(state, TransactionType.EXPENSE, excludeId = 1L)
    assertEquals(setOf("dining"), editingExpenseNames)
  }

  @Test
  fun add_persistsChosenIconAndDefaultsToPaymentsIcon() = runTest(testDispatcher) {
    val inserted = mutableListOf<Category>()
    val updated = mutableListOf<Category>()
    val dao = object : TestCategoryDao() {
      override suspend fun insert(category: Category): Long {
        inserted.add(category)
        return inserted.size.toLong()
      }

      override suspend fun update(category: Category) {
        updated.add(category)
      }
    }
    val viewModel = CategoriesViewModel(categoryDao = dao)
    val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      viewModel.uiState.collect {}
    }
    advanceUntilIdle()

    viewModel.add(
      name = "Makan Siang",
      type = TransactionType.EXPENSE,
      color = 0xFF1B5543,
      icon = "restaurant"
    )
    viewModel.add(
      name = "Lainnya",
      type = TransactionType.EXPENSE,
      color = 0xFF276A54
    )
    viewModel.add(
      name = "Kosong",
      type = TransactionType.EXPENSE,
      color = 0xFF276A54,
      icon = "   "
    )
    viewModel.update(
      Category(id = 1L, name = "Ubah", type = TransactionType.EXPENSE, color = 0xFF276A54, icon = "")
    )
    advanceUntilIdle()

    assertEquals(3, inserted.size)
    assertEquals("restaurant", inserted[0].icon)
    assertEquals("payments", inserted[1].icon)
    assertEquals("payments", inserted[2].icon)
    assertEquals("payments", updated.single().icon)

    collectJob.cancel()
  }

  @Test
  fun uiState_startsNotLoadedAndBecomesLoadedAfterFirstEmission() = runTest(testDispatcher) {
    val viewModel = CategoriesViewModel(categoryDao = TestCategoryDao())
    org.junit.Assert.assertFalse(viewModel.uiState.value.isLoaded)

    val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      viewModel.uiState.collect {}
    }
    advanceUntilIdle()

    assertTrue(viewModel.uiState.value.isLoaded)
    collectJob.cancel()
  }

  @Test
  fun delete_withSameTypeReassignTarget_callsReassignAndDelete() = runTest(testDispatcher) {
    val source = Category(id = 10L, name = "Jajan", type = TransactionType.EXPENSE, color = 1L, icon = "cart")
    val target = Category(id = 11L, name = "Makan", type = TransactionType.EXPENSE, color = 2L, icon = "food")
    val dao = TestCategoryDao().apply {
      categoriesFlow.value = listOf(source, target)
    }

    val viewModel = CategoriesViewModel(categoryDao = dao)
    val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      viewModel.uiState.collect {}
    }
    advanceUntilIdle()

    viewModel.delete(source, reassignTo = target.id)
    advanceUntilIdle()

    assertEquals(listOf(10L to 11L), dao.reassignedCalls)
    assertNull(viewModel.uiState.value.errorMessage)
    collectJob.cancel()
  }

  @Test
  fun delete_withCrossTypeReassignTarget_rejectsWithoutCallingDao() = runTest(testDispatcher) {
    val expenseCat = Category(id = 10L, name = "Jajan", type = TransactionType.EXPENSE, color = 1L, icon = "cart")
    val incomeCat = Category(id = 20L, name = "Gaji", type = TransactionType.INCOME, color = 2L, icon = "cash")
    val dao = TestCategoryDao().apply {
      categoriesFlow.value = listOf(expenseCat, incomeCat)
    }

    val viewModel = CategoriesViewModel(categoryDao = dao)
    val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      viewModel.uiState.collect {}
    }
    advanceUntilIdle()

    viewModel.delete(expenseCat, reassignTo = incomeCat.id)
    advanceUntilIdle()

    assertTrue("DAO reassignAndDelete must not be called for cross-type target", dao.reassignedCalls.isEmpty())
    assertTrue(dao.deletedCategories.isEmpty())
    val error = viewModel.uiState.value.errorMessage
    assertNotNull("Expected error message for cross-type reassignment", error)
    assertTrue("Error message should be Indonesian", error!!.contains("Kategori", ignoreCase = true))
    collectJob.cancel()
  }

  @Test
  fun delete_withSelfReassignTarget_rejectsWithoutCallingDao() = runTest(testDispatcher) {
    val expenseCat = Category(id = 10L, name = "Jajan", type = TransactionType.EXPENSE, color = 1L, icon = "cart")
    val dao = TestCategoryDao().apply {
      categoriesFlow.value = listOf(expenseCat)
    }

    val viewModel = CategoriesViewModel(categoryDao = dao)
    val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      viewModel.uiState.collect {}
    }
    advanceUntilIdle()

    viewModel.delete(expenseCat, reassignTo = expenseCat.id)
    advanceUntilIdle()

    assertTrue("DAO reassignAndDelete must not be called for self-reassignment", dao.reassignedCalls.isEmpty())
    assertTrue(dao.deletedCategories.isEmpty())
    val error = viewModel.uiState.value.errorMessage
    assertNotNull("Expected error message for self-reassignment", error)
    assertTrue("Error message should be Indonesian", error!!.contains("Kategori", ignoreCase = true))
    collectJob.cancel()
  }
}
