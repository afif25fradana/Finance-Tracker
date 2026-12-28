package com.financetracker.app.backup

import android.util.Log
import com.financetracker.app.data.dao.BackupDao
import com.financetracker.app.data.entity.Category
import com.financetracker.app.data.entity.DebtItem
import com.financetracker.app.data.entity.RecurringItem
import com.financetracker.app.data.entity.Transaction
import java.io.InputStream
import kotlinx.coroutines.CancellationException

class BackupRestorer(
  private val backupDao: BackupDao,
  private val cancelReminders: (List<Long>) -> Unit = {},
  private val rescheduleReminders: (List<RecurringItem>) -> Unit = {}
) {

  fun validateFromText(text: String): BackupResult =
    validateFromStream(text.byteInputStream(Charsets.UTF_8))

  fun validateFromStream(stream: InputStream): BackupResult =
    when (val decoded = BackupCodec.decode(stream)) {
      is BackupResult.Invalid -> decoded
      is BackupResult.Valid -> BackupValidator.validate(decoded.file)
    }

  suspend fun restore(file: BackupFile): BackupResult {
    val categories: List<Category>
    val recurringItems: List<RecurringItem>
    val transactions: List<Transaction>
    val debtItems: List<DebtItem>
    val existingRecurringIds: List<Long>
    try {
      categories = file.categories.map { it.toEntity() }
      recurringItems = file.recurringItems.map { it.toEntity() }
      transactions = file.transactions.map { it.toEntity() }
      debtItems = file.debtItems.map { it.toEntity() }

      existingRecurringIds = backupDao.getAllRecurringOnce().map { it.id }
      backupDao.replaceAll(categories, recurringItems, transactions, debtItems)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      runCatching { Log.w("BackupRestorer", "Database restore failed", e) }
      return BackupResult.Invalid("database", "Pemulihan data tidak dapat diselesaikan.")
    }

    val cancelFailed = runCatching { cancelReminders(existingRecurringIds) }
      .onFailure { e ->
        if (e is CancellationException) throw e
        runCatching { Log.w("BackupRestorer", "Failed to cancel existing reminders", e) }
      }
      .isFailure
    val rescheduleFailed = runCatching { rescheduleReminders(recurringItems) }
      .onFailure { e ->
        if (e is CancellationException) throw e
        runCatching { Log.w("BackupRestorer", "Failed to reschedule restored reminders", e) }
      }
      .isFailure

    val warning = if (cancelFailed || rescheduleFailed) {
      "Alarm pengingat tidak dapat diperbarui."
    } else {
      null
    }
    return BackupResult.Valid(file, warning = warning)
  }
}
