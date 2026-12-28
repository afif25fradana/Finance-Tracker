package com.financetracker.app.ui.export

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.financetracker.app.data.dao.TransactionDao
import com.financetracker.app.export.exportToCsv
import com.financetracker.app.export.exportToJson
import com.financetracker.app.ui.components.epochDayToIso
import com.financetracker.app.ui.components.todayEpochDay
import java.io.IOException
import java.io.OutputStream
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ExportFormat(val label: String, val mime: String, val extension: String) {
  CSV("CSV", "text/csv", "csv"),
  JSON("JSON", "application/json", "json")
}

data class ExportUiState(
  val fromEpochDay: Long = LocalDate.now().withDayOfMonth(1).toEpochDay(),
  val toEpochDay: Long = todayEpochDay(),
  val format: ExportFormat = ExportFormat.CSV,
  val matchedCount: Int = 0,
  val isExporting: Boolean = false,
  val message: String? = null,
  val isError: Boolean = false
) {
  val suggestedFileName: String
    get() = "FinanceTracker_${epochDayToIso(fromEpochDay)}_${epochDayToIso(toEpochDay)}.${format.extension}"
}

class ExportViewModel(
  context: Context,
  private val transactionDao: TransactionDao,
  private val savedStateHandle: SavedStateHandle? = null,
  openOutputStream: ((Uri) -> OutputStream?)? = null,
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {
  private val appContext = context.applicationContext
  private val openOutputStream: (Uri) -> OutputStream? =
    openOutputStream ?: { uri -> appContext.contentResolver.openOutputStream(uri, "wt") }
  private var countJob: Job? = null

  companion object {
    private const val KEY_FROM = "export_from"
    private const val KEY_TO = "export_to"
    private const val KEY_FORMAT = "export_format"
    private const val COUNTS_ERROR_MSG = "Gagal menghitung transaksi untuk rentang tanggal ini."
  }

  private val _uiState = MutableStateFlow(
    ExportUiState(
      fromEpochDay = savedStateHandle?.get<Long>(KEY_FROM) ?: LocalDate.now().withDayOfMonth(1).toEpochDay(),
      toEpochDay = savedStateHandle?.get<Long>(KEY_TO) ?: todayEpochDay(),
      format = savedStateHandle?.get<String>(KEY_FORMAT)?.let { runCatching { ExportFormat.valueOf(it) }.getOrNull() } ?: ExportFormat.CSV
    )
  )
  val uiState: StateFlow<ExportUiState> = _uiState.asStateFlow()

  fun onFromChange(epochDay: Long) {
    savedStateHandle?.set(KEY_FROM, epochDay)
    _uiState.update { it.copy(fromEpochDay = epochDay, message = null, isError = false) }
  }

  fun onToChange(epochDay: Long) {
    savedStateHandle?.set(KEY_TO, epochDay)
    _uiState.update { it.copy(toEpochDay = epochDay, message = null, isError = false) }
  }

  fun onRangeChange(fromEpochDay: Long, toEpochDay: Long) {
    savedStateHandle?.set(KEY_FROM, fromEpochDay)
    savedStateHandle?.set(KEY_TO, toEpochDay)
    _uiState.update {
      it.copy(
        fromEpochDay = fromEpochDay,
        toEpochDay = toEpochDay,
        message = null,
        isError = false
      )
    }
  }

  fun onFormatChange(format: ExportFormat) {
    savedStateHandle?.set(KEY_FORMAT, format.name)
    _uiState.update { it.copy(format = format, message = null, isError = false) }
  }

  fun refreshCount() {
    countJob?.cancel()
    val state = _uiState.value
    if (state.fromEpochDay > state.toEpochDay) {
      _uiState.update { it.copy(matchedCount = 0) }
      return
    }
    val from = state.fromEpochDay
    val to = state.toEpochDay
    countJob = viewModelScope.launch {
      try {
        val count = withContext(ioDispatcher) {
          transactionDao.getBetweenOnce(from, to).size
        }
        _uiState.update {
          if (it.message == COUNTS_ERROR_MSG) {
            it.copy(matchedCount = count, message = null, isError = false)
          } else {
            it.copy(matchedCount = count)
          }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        runCatching { Log.w("ExportViewModel", "Failed to count transactions for range", e) }
        _uiState.update {
          it.copy(message = COUNTS_ERROR_MSG, isError = true)
        }
      }
    }
  }

  private class UserFacingExportException(message: String) : IllegalStateException(message)

  fun validateDateRange(): Boolean {
    val state = _uiState.value
    if (state.fromEpochDay > state.toEpochDay) {
      _uiState.update {
        it.copy(
          message = "Tanggal mulai harus sama dengan atau sebelum tanggal akhir.",
          isError = true
        )
      }
      return false
    }
    return true
  }

  fun export(uri: Uri) {
    if (_uiState.value.isExporting) return
    if (!validateDateRange()) return
    val state = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(isExporting = true, message = null, isError = false) }
      try {
        val rows = withContext(ioDispatcher) {
          val rows = transactionDao.getBetweenOnce(state.fromEpochDay, state.toEpochDay)
          val content = when (state.format) {
            ExportFormat.CSV -> exportToCsv(rows)
            ExportFormat.JSON -> exportToJson(rows)
          }
          openOutputStream(uri)?.use { it.write(content.toByteArray(Charsets.UTF_8)) }
            ?: throw UserFacingExportException("Ekspor gagal. Tidak dapat membuka file tujuan.")
          rows
        }
        _uiState.update {
          it.copy(
            matchedCount = rows.size,
            message = "Berhasil mengekspor ${rows.size} transaksi.",
            isError = false
          )
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: UserFacingExportException) {
        runCatching { Log.w("ExportViewModel", "Export failed: ${e.message}", e) }
        _uiState.update { it.copy(message = e.message, isError = true) }
      } catch (e: IOException) {
        runCatching { Log.w("ExportViewModel", "Export I/O failed", e) }
        _uiState.update {
          it.copy(
            message = "Ekspor gagal. Tidak dapat menulis ke file tujuan.",
            isError = true
          )
        }
      } catch (e: SecurityException) {
        runCatching { Log.w("ExportViewModel", "Export permission denied", e) }
        _uiState.update {
          it.copy(
            message = "Ekspor gagal. Tidak dapat menulis ke file tujuan.",
            isError = true
          )
        }
      } catch (e: Exception) {
        runCatching { Log.w("ExportViewModel", "Export failed", e) }
        _uiState.update {
          it.copy(
            message = "Ekspor gagal. Tidak dapat membaca data transaksi.",
            isError = true
          )
        }
      } finally {
        _uiState.update { it.copy(isExporting = false) }
      }
    }
  }
}
