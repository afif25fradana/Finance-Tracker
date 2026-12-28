package com.financetracker.app.ui.export

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.financetracker.app.data.dao.TransactionDao
import com.financetracker.app.data.dao.TransactionExport
import com.financetracker.app.data.entity.Transaction
import com.financetracker.app.data.entity.TransactionType
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class ExportViewModelTest {

  private val testDispatcher = StandardTestDispatcher()

  private val dummyContext = object : android.content.ContextWrapper(null) {
    override fun getApplicationContext(): Context = this
    override fun getContentResolver(): android.content.ContentResolver? = null
  }

  private val dummyUri = android.net.TestUri("content://test/file.csv")

  private class FakeTransactionDao(
    var exportRows: List<TransactionExport> = emptyList()
  ) : TransactionDao {
    var lastFrom: Long? = null
    var lastTo: Long? = null

    override fun getAll(): Flow<List<Transaction>> = MutableStateFlow(emptyList())
    override suspend fun getByIdOnce(id: Long): Transaction? = null
    override suspend fun getBetweenOnce(fromEpochDay: Long, toEpochDay: Long): List<TransactionExport> {
      lastFrom = fromEpochDay
      lastTo = toEpochDay
      return exportRows
    }
    override suspend fun insert(transaction: Transaction): Long = 1L
    override suspend fun update(transaction: Transaction) {}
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
  fun export_whenFromDateAfterToDate_blocksExportAndSurfacesError() = runTest(testDispatcher) {
    val txDao = FakeTransactionDao()
    val viewModel = ExportViewModel(dummyContext, txDao, ioDispatcher = testDispatcher)

    viewModel.onFromChange(20010L)
    viewModel.onToChange(20000L)

    viewModel.export(dummyUri)
    advanceUntilIdle()

    assertTrue(viewModel.uiState.value.isError)
    assertEquals("Tanggal mulai harus sama dengan atau sebelum tanggal akhir.", viewModel.uiState.value.message)
    assertEquals(null, txDao.lastFrom)
  }

  @Test
  fun formChanges_updateUiStateAndPersistToSavedStateHandle() {
    val savedState = SavedStateHandle()
    val viewModel = ExportViewModel(dummyContext, FakeTransactionDao(), savedState, ioDispatcher = testDispatcher)

    viewModel.onFromChange(19500L)
    assertEquals(19500L, viewModel.uiState.value.fromEpochDay)
    assertEquals(19500L, savedState.get<Long>("export_from"))

    viewModel.onToChange(19600L)
    assertEquals(19600L, viewModel.uiState.value.toEpochDay)
    assertEquals(19600L, savedState.get<Long>("export_to"))

    viewModel.onFormatChange(ExportFormat.JSON)
    assertEquals(ExportFormat.JSON, viewModel.uiState.value.format)
    assertEquals("JSON", savedState.get<String>("export_format"))
  }

  @Test
  fun export_csv_writesContentAndUpdatesSuccessMessage() = runTest(testDispatcher) {
    val rows = listOf(
      TransactionExport(20000L, 50_000L, TransactionType.EXPENSE, "Groceries", "Weekly groceries"),
      TransactionExport(20001L, 10_000_000L, TransactionType.INCOME, "Salary", "Bonus")
    )
    val txDao = FakeTransactionDao(rows)
    val outStream = ByteArrayOutputStream()

    val viewModel = ExportViewModel(
      context = dummyContext,
      transactionDao = txDao,
      openOutputStream = { outStream },
      ioDispatcher = testDispatcher
    )

    viewModel.onFormatChange(ExportFormat.CSV)
    viewModel.onFromChange(20000L)
    viewModel.onToChange(20005L)

    viewModel.export(dummyUri)
    advanceUntilIdle()
    val state = viewModel.uiState.value

    assertFalse(state.isError)
    assertEquals("Berhasil mengekspor 2 transaksi.", state.message)

    val written = outStream.toString(Charsets.UTF_8.name())
    assertTrue(written.startsWith("Date,Amount,Category,Type,Note"))
    assertTrue(written.contains("50000"))
    assertTrue(written.contains("Groceries"))
    assertTrue(written.contains("Bonus"))
  }

  @Test
  fun export_json_writesValidJsonAndUpdatesSuccessMessage() = runTest(testDispatcher) {
    val rows = listOf(
      TransactionExport(20000L, 75_000L, TransactionType.EXPENSE, "Dining", "Dinner")
    )
    val txDao = FakeTransactionDao(rows)
    val outStream = ByteArrayOutputStream()

    val viewModel = ExportViewModel(
      context = dummyContext,
      transactionDao = txDao,
      openOutputStream = { outStream },
      ioDispatcher = testDispatcher
    )

    viewModel.onFormatChange(ExportFormat.JSON)
    viewModel.export(dummyUri)
    advanceUntilIdle()
    val state = viewModel.uiState.value

    assertFalse(state.isError)
    assertEquals("Berhasil mengekspor 1 transaksi.", state.message)

    val written = outStream.toString(Charsets.UTF_8.name())
    assertTrue(written.trim().startsWith("["))
    assertTrue(written.contains("\"Dining\""))
    assertTrue(written.contains("75000"))
  }

  @Test
  fun export_whenOutputStreamFails_surfacesErrorMessage() = runTest(testDispatcher) {
    val txDao = FakeTransactionDao(listOf(TransactionExport(20000L, 1000L, TransactionType.EXPENSE, "A", "B")))
    val viewModel = ExportViewModel(
      context = dummyContext,
      transactionDao = txDao,
      openOutputStream = { throw IOException("Disk full or permission denied") },
      ioDispatcher = testDispatcher
    )

    viewModel.export(dummyUri)
    advanceUntilIdle()
    val state = viewModel.uiState.value

    assertTrue(state.isError)
    assertNotNull(state.message)
    assertEquals("Ekspor gagal. Tidak dapat menulis ke file tujuan.", state.message)
  }

  @Test
  fun export_whenOpenOutputStreamReturnsNull_preservesErrorReason() = runTest(testDispatcher) {
    val txDao = FakeTransactionDao(listOf(TransactionExport(20000L, 1000L, TransactionType.EXPENSE, "A", "B")))
    val viewModel = ExportViewModel(
      context = dummyContext,
      transactionDao = txDao,
      openOutputStream = { null },
      ioDispatcher = testDispatcher
    )

    viewModel.export(dummyUri)
    advanceUntilIdle()
    val state = viewModel.uiState.value

    assertTrue(state.isError)
    assertEquals("Ekspor gagal. Tidak dapat membuka file tujuan.", state.message)
  }

  @Test
  fun export_whenDaoThrows_preservesDaoErrorReason() = runTest(testDispatcher) {
    val throwingDao = object : TransactionDao {
      override fun getAll(): Flow<List<Transaction>> = MutableStateFlow(emptyList())
      override suspend fun getByIdOnce(id: Long): Transaction? = null
      override suspend fun getBetweenOnce(fromEpochDay: Long, toEpochDay: Long): List<TransactionExport> {
        throw IllegalStateException("DB read error")
      }
      override suspend fun insert(transaction: Transaction): Long = 1L
      override suspend fun update(transaction: Transaction) {}
      override suspend fun deleteById(id: Long) {}
    }
    val viewModel = ExportViewModel(
      context = dummyContext,
      transactionDao = throwingDao,
      openOutputStream = { ByteArrayOutputStream() },
      ioDispatcher = testDispatcher
    )

    viewModel.export(dummyUri)
    advanceUntilIdle()
    val state = viewModel.uiState.value

    assertTrue(state.isError)
    assertEquals("Ekspor gagal. Tidak dapat membaca data transaksi.", state.message)
  }

  @Test
  fun validateDateRange_whenFromAfterTo_returnsFalseAndSetsErrorMessage() {
    val viewModel = ExportViewModel(dummyContext, FakeTransactionDao(), ioDispatcher = testDispatcher)
    viewModel.onFromChange(20010L)
    viewModel.onToChange(20000L)

    val valid = viewModel.validateDateRange()

    assertFalse(valid)
    assertTrue(viewModel.uiState.value.isError)
    assertEquals("Tanggal mulai harus sama dengan atau sebelum tanggal akhir.", viewModel.uiState.value.message)
  }

  @Test
  fun validateDateRange_whenFromOnOrBeforeTo_returnsTrue() {
    val viewModel = ExportViewModel(dummyContext, FakeTransactionDao(), ioDispatcher = testDispatcher)
    viewModel.onFromChange(20000L)
    viewModel.onToChange(20000L)

    val valid = viewModel.validateDateRange()

    assertTrue(valid)
    assertFalse(viewModel.uiState.value.isError)
  }

  @Test
  fun export_whenAlreadyInFlight_ignoresConcurrentCallAndResetsIsExporting() = runTest(testDispatcher) {
    val started = CompletableDeferred<Unit>()
    val release = CompletableDeferred<Unit>()
    var callCount = 0
    val suspendingDao = object : TransactionDao {
      override fun getAll(): Flow<List<Transaction>> = MutableStateFlow(emptyList())
      override suspend fun getByIdOnce(id: Long): Transaction? = null
      override suspend fun getBetweenOnce(fromEpochDay: Long, toEpochDay: Long): List<TransactionExport> {
        callCount++
        started.complete(Unit)
        release.await()
        return emptyList()
      }
      override suspend fun insert(transaction: Transaction): Long = 1L
      override suspend fun update(transaction: Transaction) {}
      override suspend fun deleteById(id: Long) {}
    }

    val viewModel = ExportViewModel(
      context = dummyContext,
      transactionDao = suspendingDao,
      openOutputStream = { ByteArrayOutputStream() },
      ioDispatcher = testDispatcher
    )

    viewModel.export(dummyUri)
    started.await()
    assertTrue(viewModel.uiState.value.isExporting)

    viewModel.export(dummyUri)
    release.complete(Unit)
    advanceUntilIdle()
    val finalState = viewModel.uiState.value

    assertEquals(1, callCount)
    assertFalse(finalState.isExporting)
    assertFalse(finalState.isError)
  }

  @Test
  fun export_whenCancelled_resetsIsExporting() = runTest(testDispatcher) {
    val started = CompletableDeferred<Unit>()
    val neverCompletes = CompletableDeferred<Unit>()
    val suspendingDao = object : TransactionDao {
      override fun getAll(): Flow<List<Transaction>> = MutableStateFlow(emptyList())
      override suspend fun getByIdOnce(id: Long): Transaction? = null
      override suspend fun getBetweenOnce(fromEpochDay: Long, toEpochDay: Long): List<TransactionExport> {
        started.complete(Unit)
        neverCompletes.await()
        return emptyList()
      }
      override suspend fun insert(transaction: Transaction): Long = 1L
      override suspend fun update(transaction: Transaction) {}
      override suspend fun deleteById(id: Long) {}
    }

    val viewModel = ExportViewModel(
      context = dummyContext,
      transactionDao = suspendingDao,
      openOutputStream = { ByteArrayOutputStream() },
      ioDispatcher = testDispatcher
    )

    viewModel.export(dummyUri)
    started.await()
    assertTrue(viewModel.uiState.value.isExporting)

    viewModel.viewModelScope.cancel()
    advanceUntilIdle()

    assertFalse(viewModel.uiState.value.isExporting)
  }

  @Test
  fun refreshCount_updatesMatchedCountForValidRangeAndZeroesInvalidRange() = runTest(testDispatcher) {
    val rows = listOf(
      TransactionExport(20000L, 50_000L, TransactionType.EXPENSE, "Belanja Harian", "Sayur"),
      TransactionExport(20001L, 75_000L, TransactionType.EXPENSE, "Makan & Minum", "Kopi")
    )
    val txDao = FakeTransactionDao(rows)
    val savedState = SavedStateHandle()
    val viewModel = ExportViewModel(dummyContext, txDao, savedState, ioDispatcher = testDispatcher)

    viewModel.onRangeChange(20000L, 20010L)
    assertEquals(20000L, savedState.get<Long>("export_from"))
    assertEquals(20010L, savedState.get<Long>("export_to"))

    viewModel.refreshCount()
    advanceUntilIdle()
    assertEquals(2, viewModel.uiState.value.matchedCount)

    viewModel.onRangeChange(20020L, 20010L)
    viewModel.refreshCount()
    advanceUntilIdle()
    assertEquals(0, viewModel.uiState.value.matchedCount)
  }

  @Test
  fun refreshCount_whenDaoThrows_surfacesErrorAndClearsOnRetry() = runTest(testDispatcher) {
    var shouldThrow = true
    val rows = listOf(
      TransactionExport(20000L, 50_000L, TransactionType.EXPENSE, "Belanja Harian", "Sayur")
    )
    val flakyDao = object : TransactionDao {
      override fun getAll(): Flow<List<Transaction>> = MutableStateFlow(emptyList())
      override suspend fun getByIdOnce(id: Long): Transaction? = null
      override suspend fun getBetweenOnce(fromEpochDay: Long, toEpochDay: Long): List<TransactionExport> {
        if (shouldThrow) throw RuntimeException("DB read failed")
        return rows
      }
      override suspend fun insert(transaction: Transaction): Long = 1L
      override suspend fun update(transaction: Transaction) {}
      override suspend fun deleteById(id: Long) {}
    }
    val viewModel = ExportViewModel(dummyContext, flakyDao, ioDispatcher = testDispatcher)
    viewModel.onRangeChange(20000L, 20010L)

    viewModel.refreshCount()
    advanceUntilIdle()

    assertTrue(viewModel.uiState.value.isError)
    assertEquals("Gagal menghitung transaksi untuk rentang tanggal ini.", viewModel.uiState.value.message)

    shouldThrow = false
    viewModel.refreshCount()
    advanceUntilIdle()

    assertFalse(viewModel.uiState.value.isError)
    assertNull(viewModel.uiState.value.message)
    assertEquals(1, viewModel.uiState.value.matchedCount)
  }

  @Test
  fun export_whenOpenOutputStreamThrowsSecurityException_surfacesFileWriteError() = runTest(testDispatcher) {
    val txDao = FakeTransactionDao(listOf(TransactionExport(20000L, 1000L, TransactionType.EXPENSE, "A", "B")))
    val viewModel = ExportViewModel(
      context = dummyContext,
      transactionDao = txDao,
      openOutputStream = { throw SecurityException("URI permission revoked") },
      ioDispatcher = testDispatcher
    )

    viewModel.export(dummyUri)
    advanceUntilIdle()
    val state = viewModel.uiState.value

    assertTrue(state.isError)
    assertEquals("Ekspor gagal. Tidak dapat menulis ke file tujuan.", state.message)
  }

  @Test
  fun suggestedFileName_usesFinanceTrackerPrefix() {
    val viewModel = ExportViewModel(dummyContext, FakeTransactionDao(), ioDispatcher = testDispatcher)
    viewModel.onRangeChange(20000L, 20005L)
    viewModel.onFormatChange(ExportFormat.CSV)

    assertTrue(
      "Expected FinanceTracker_ prefix, got: ${viewModel.uiState.value.suggestedFileName}",
      viewModel.uiState.value.suggestedFileName.startsWith("FinanceTracker_")
    )
    assertTrue(viewModel.uiState.value.suggestedFileName.endsWith(".csv"))
  }
}
