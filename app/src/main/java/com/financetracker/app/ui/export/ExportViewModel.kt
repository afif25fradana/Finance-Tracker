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
  val isExporting: Boolean = false,
  val message: String? = null,
  val isError: Boolean = false
) {
  val suggestedFileName: String
    get() = "FinanceTrack_${epochDayToIso(fromEpochDay)}_${epochDayToIso(toEpochDay)}.${format.extension}"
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
    openOutputStream ?: { uri -> appContext.contentResolver.openOutputStream(uri) }

  companion object {
    private const val KEY_FROM = "export_from"
    private const val KEY_TO = "export_to"
    private const val KEY_FORMAT = "export_format"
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
    _uiState.update { it.copy(fromEpochDay = epochDay, message = null) }
  }

  fun onToChange(epochDay: Long) {
    savedStateHandle?.set(KEY_TO, epochDay)
    _uiState.update { it.copy(toEpochDay = epochDay, message = null) }
  }

  fun onFormatChange(format: ExportFormat) {
    savedStateHandle?.set(KEY_FORMAT, format.name)
    _uiState.update { it.copy(format = format, message = null) }
  }

  private class UserFacingExportException(message: String) : IllegalStateException(message)

  fun validateDateRange(): Boolean {
    val state = _uiState.value
    if (state.fromEpochDay > state.toEpochDay) {
      _uiState.update { it.copy(message = "From date must be on or before To date.", isError = true) }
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
            ?: throw UserFacingExportException("Export failed. Could not open destination file.")
          rows
        }
        val noun = if (rows.size == 1) "transaction" else "transactions"
        _uiState.update { it.copy(message = "Exported ${rows.size} $noun.", isError = false) }
      } catch (e: CancellationException) {
        throw e
      } catch (e: UserFacingExportException) {
        runCatching { Log.w("ExportViewModel", "Export failed: ${e.message}", e) }
        _uiState.update { it.copy(message = e.message, isError = true) }
      } catch (e: IOException) {
        runCatching { Log.w("ExportViewModel", "Export I/O failed", e) }
        _uiState.update { it.copy(message = "Export failed. Could not write to destination.", isError = true) }
      } catch (e: Exception) {
        runCatching { Log.w("ExportViewModel", "Export failed", e) }
        _uiState.update { it.copy(message = "Export failed. Could not read transactions.", isError = true) }
      } finally {
        _uiState.update { it.copy(isExporting = false) }
      }
    }
  }
}
