package com.financetracker.app.ui.backup

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.financetracker.app.backup.BACKUP_CURRENCY
import com.financetracker.app.backup.BackupCodec
import com.financetracker.app.backup.BackupFile
import com.financetracker.app.backup.BackupRestorer
import com.financetracker.app.backup.BackupResult
import com.financetracker.app.backup.toBackup
import com.financetracker.app.data.dao.BackupDao
import com.financetracker.app.reminder.ReminderScheduler
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class BackupTableCounts(
  val categories: Int = 0,
  val transactions: Int = 0,
  val recurringItems: Int = 0,
  val debtItems: Int = 0
)

data class BackupRestoreUiState(
  val isWorking: Boolean = false,
  val pendingRestore: BackupFile? = null,
  val tableCounts: BackupTableCounts = BackupTableCounts(),
  val message: String? = null,
  val isError: Boolean = false
)

private val FILE_NAME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss")

class BackupRestoreViewModel(
  context: Context,
  private val backupDao: BackupDao,
  private val savedStateHandle: SavedStateHandle? = null,
  restorer: BackupRestorer? = null,
  openInputStream: ((Uri) -> InputStream?)? = null,
  openOutputStream: ((Uri) -> OutputStream?)? = null,
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ViewModel() {
  private val appContext = context.applicationContext
  private val restorer: BackupRestorer = restorer ?: BackupRestorer(
    backupDao = backupDao,
    rescheduleReminders = { items ->
      if (!ReminderScheduler.rescheduleAll(appContext, items)) {
        throw IllegalStateException("Reminder alarm update failed")
      }
    },
    cancelReminders = { ids ->
      if (!ReminderScheduler.cancelAll(appContext, ids)) {
        throw IllegalStateException("Reminder alarm update failed")
      }
    }
  )
  private val openInputStream: (Uri) -> InputStream? =
    openInputStream ?: { uri -> appContext.contentResolver.openInputStream(uri) }
  private val openOutputStream: (Uri) -> OutputStream? =
    openOutputStream ?: { uri -> appContext.contentResolver.openOutputStream(uri, "wt") }

  companion object {
    const val MAX_BACKUP_BYTES = 10 * 1024 * 1024
    private const val KEY_MESSAGE = "backup_message"
    private const val KEY_IS_ERROR = "backup_is_error"
    private const val COUNTS_ERROR_MSG = "Gagal memuat jumlah data."
  }

  private val _uiState = MutableStateFlow(
    BackupRestoreUiState(
      message = savedStateHandle?.get<String>(KEY_MESSAGE),
      isError = savedStateHandle?.get<Boolean>(KEY_IS_ERROR) ?: false
    )
  )
  val uiState: StateFlow<BackupRestoreUiState> = _uiState.asStateFlow()

  fun suggestedFileName(): String =
    "FinanceTracker_Backup_${LocalDateTime.now().format(FILE_NAME_FORMATTER)}.json"

  fun refreshCounts() {
    viewModelScope.launch {
      try {
        val counts = withContext(ioDispatcher) {
          val snapshot = backupDao.readAllSnapshot()
          BackupTableCounts(
            categories = snapshot.categories.size,
            transactions = snapshot.transactions.size,
            recurringItems = snapshot.recurringItems.size,
            debtItems = snapshot.debtItems.size
          )
        }
        _uiState.update {
          if (it.message == COUNTS_ERROR_MSG) {
            it.copy(tableCounts = counts, message = null, isError = false)
          } else {
            it.copy(tableCounts = counts)
          }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        runCatching { Log.w("BackupRestoreViewModel", "Failed to load table counts", e) }
        _uiState.update {
          it.copy(message = COUNTS_ERROR_MSG, isError = true)
        }
      }
    }
  }

  private class UserFacingBackupException(message: String) : IllegalStateException(message)

  fun createBackup(uri: Uri) {
    if (_uiState.value.isWorking) return
    viewModelScope.launch {
      _uiState.update { it.copy(isWorking = true, message = null) }
      try {
        val snapshot = withContext(ioDispatcher) {
          val version = appVersion()
          val data = backupDao.readAllSnapshot()
          val json = BackupCodec.encode(
            appVersion = version,
            currency = BACKUP_CURRENCY,
            createdAt = Instant.now().toString(),
            categories = data.categories.map { it.toBackup() },
            transactions = data.transactions.map { it.toBackup() },
            recurringItems = data.recurringItems.map { it.toBackup() },
            debtItems = data.debtItems.map { it.toBackup() }
          )
          openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            ?: throw UserFacingBackupException("Tidak dapat membuka file tujuan untuk menulis.")
          data
        }
        val msg = "Cadangan dibuat: ${snapshot.transactions.size} transaksi."
        savedStateHandle?.set(KEY_MESSAGE, msg)
        savedStateHandle?.set(KEY_IS_ERROR, false)
        _uiState.update {
          it.copy(
            tableCounts = BackupTableCounts(
              categories = snapshot.categories.size,
              transactions = snapshot.transactions.size,
              recurringItems = snapshot.recurringItems.size,
              debtItems = snapshot.debtItems.size
            ),
            message = msg,
            isError = false
          )
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        runCatching { Log.w("BackupRestoreViewModel", "Backup creation failed", e) }
        val msg = if (e is UserFacingBackupException) {
          e.message ?: "Gagal membuat cadangan. Tidak dapat menulis file."
        } else {
          "Gagal membuat cadangan. Tidak dapat menulis file."
        }
        savedStateHandle?.set(KEY_MESSAGE, msg)
        savedStateHandle?.set(KEY_IS_ERROR, true)
        _uiState.update {
          it.copy(message = msg, isError = true)
        }
      } finally {
        _uiState.update { it.copy(isWorking = false) }
      }
    }
  }

  fun onRestoreFilePicked(uri: Uri) {
    if (_uiState.value.isWorking) return
    viewModelScope.launch {
      _uiState.update { it.copy(isWorking = true, message = null) }
      try {
        val result = withContext(ioDispatcher) {
          openInputStream(uri)?.use { stream ->
            val boundedStream = object : InputStream() {
              private var total = 0
              override fun read(): Int {
                val r = stream.read()
                if (r != -1) {
                  total++
                  if (total > MAX_BACKUP_BYTES) {
                    throw UserFacingBackupException("Ukuran file melebihi batas maksimum cadangan 10 MB.")
                  }
                }
                return r
              }
              override fun read(b: ByteArray, off: Int, len: Int): Int {
                val r = stream.read(b, off, len)
                if (r != -1) {
                  total += r
                  if (total > MAX_BACKUP_BYTES) {
                    throw UserFacingBackupException("Ukuran file melebihi batas maksimum cadangan 10 MB.")
                  }
                }
                return r
              }
            }
            restorer.validateFromStream(boundedStream)
          } ?: throw UserFacingBackupException("Tidak dapat membuka file yang dipilih.")
        }
        when (result) {
          is BackupResult.Valid ->
            _uiState.update { it.copy(pendingRestore = result.file) }
          is BackupResult.Invalid -> {
            val msg = result.displayMessage()
            savedStateHandle?.set(KEY_MESSAGE, msg)
            savedStateHandle?.set(KEY_IS_ERROR, true)
            _uiState.update { it.copy(message = msg, isError = true) }
          }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        runCatching { Log.w("BackupRestoreViewModel", "Failed to read restore file", e) }
        val msg = if (e is UserFacingBackupException) {
          e.message ?: "Tidak dapat membaca file: file tidak valid atau rusak."
        } else {
          "Tidak dapat membaca file: file tidak valid atau rusak."
        }
        savedStateHandle?.set(KEY_MESSAGE, msg)
        savedStateHandle?.set(KEY_IS_ERROR, true)
        _uiState.update {
          it.copy(message = msg, isError = true)
        }
      } finally {
        _uiState.update { it.copy(isWorking = false) }
      }
    }
  }

  fun confirmRestore() {
    val file = _uiState.value.pendingRestore ?: return
    if (_uiState.value.isWorking) return
    viewModelScope.launch {
      _uiState.update { it.copy(isWorking = true, pendingRestore = null, message = null) }
      try {
        when (val result = withContext(ioDispatcher + NonCancellable) { restorer.restore(file) }) {
          is BackupResult.Valid -> {
            val baseMsg = "Pemulihan selesai. ${file.transactions.size} transaksi dipulihkan."
            val msg = if (result.warning != null) "$baseMsg Peringatan: ${result.warning}" else baseMsg
            savedStateHandle?.set(KEY_MESSAGE, msg)
            savedStateHandle?.set(KEY_IS_ERROR, false)
            _uiState.update {
              it.copy(
                tableCounts = BackupTableCounts(
                  categories = file.categories.size,
                  transactions = file.transactions.size,
                  recurringItems = file.recurringItems.size,
                  debtItems = file.debtItems.size
                ),
                message = msg,
                isError = false
              )
            }
          }
          is BackupResult.Invalid -> {
            val msg = result.displayMessage()
            savedStateHandle?.set(KEY_MESSAGE, msg)
            savedStateHandle?.set(KEY_IS_ERROR, true)
            _uiState.update { it.copy(message = msg, isError = true) }
          }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        runCatching { Log.w("BackupRestoreViewModel", "Restore failed", e) }
        val msg = "Pemulihan data tidak dapat diselesaikan."
        savedStateHandle?.set(KEY_MESSAGE, msg)
        savedStateHandle?.set(KEY_IS_ERROR, true)
        _uiState.update { it.copy(message = msg, isError = true) }
      } finally {
        _uiState.update { it.copy(isWorking = false) }
      }
    }
  }

  fun cancelRestore() {
    _uiState.update { it.copy(pendingRestore = null) }
  }

  private fun appVersion(): String {
    val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      appContext.packageManager.getPackageInfo(appContext.packageName, PackageManager.PackageInfoFlags.of(0))
    } else {
      @Suppress("DEPRECATION")
      appContext.packageManager.getPackageInfo(appContext.packageName, 0)
    }
    return info.versionName ?: "unknown"
  }
}

private fun BackupResult.Invalid.displayMessage(): String = "$field: $reason"
