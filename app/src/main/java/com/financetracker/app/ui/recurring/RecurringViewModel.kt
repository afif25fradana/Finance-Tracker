package com.financetracker.app.ui.recurring

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.financetracker.app.data.dao.CategoryDao
import com.financetracker.app.data.dao.RecurringItemDao
import com.financetracker.app.data.entity.Category
import com.financetracker.app.data.entity.RecurringFrequency
import com.financetracker.app.data.entity.RecurringItem
import com.financetracker.app.reminder.ReminderScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RecurringRow(
  val item: RecurringItem,
  val category: Category?
)

data class RecurringUiState(
  val rows: List<RecurringRow> = emptyList(),
  val categories: List<Category> = emptyList(),
  val errorMessage: String? = null,
  val warningMessage: String? = null,
  val isLoaded: Boolean = false
)

class RecurringViewModel(
  context: Context,
  private val recurringItemDao: RecurringItemDao,
  categoryDao: CategoryDao,
  scheduleReminder: ((Context, RecurringItem) -> Unit)? = null,
  cancelReminder: ((Context, Long) -> Unit)? = null
) : ViewModel() {
  private val appContext = context.applicationContext
  private val scheduleReminder: (Context, RecurringItem) -> Unit =
    scheduleReminder ?: { ctx, item -> ReminderScheduler.schedule(ctx.applicationContext, item) }
  private val cancelReminder: (Context, Long) -> Unit =
    cancelReminder ?: { ctx, id -> ReminderScheduler.cancel(ctx.applicationContext, id) }

  private val _errorMessage = MutableStateFlow<String?>(null)
  private val _warningMessage = MutableStateFlow<String?>(null)

  val uiState: StateFlow<RecurringUiState> =
    combine(
      recurringItemDao.getAll(),
      categoryDao.getAll(),
      _errorMessage,
      _warningMessage
    ) { items, categories, errorMessage, warningMessage ->
      val categoriesById = categories.associateBy { it.id }
      RecurringUiState(
        rows = items.map { item -> RecurringRow(item, categoriesById[item.categoryId]) },
        categories = categories,
        errorMessage = errorMessage,
        warningMessage = warningMessage,
        isLoaded = true
      )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RecurringUiState())

  fun dismissMessage() {
    _errorMessage.value = null
    _warningMessage.value = null
  }

  fun add(amount: Long, categoryId: Long, frequency: RecurringFrequency, nextDueDate: Long) {
    viewModelScope.launch {
      val id = try {
        recurringItemDao.insert(
          RecurringItem(
            categoryId = categoryId,
            amount = amount,
            frequency = frequency,
            nextDueDate = nextDueDate
          )
        )
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.w("RecurringViewModel", "Failed to save recurring reminder", e)
        _errorMessage.value = "Gagal menyimpan pengingat."
        return@launch
      }
      try {
        scheduleReminder(appContext, RecurringItem(id, categoryId, amount, frequency, nextDueDate))
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.w("RecurringViewModel", "Failed to schedule alarm", e)
        _warningMessage.value = "Pengingat tersimpan, tetapi jadwal alarm gagal dibuat."
      }
    }
  }

  fun update(item: RecurringItem, amount: Long, categoryId: Long, frequency: RecurringFrequency, nextDueDate: Long) {
    val updated = item.copy(
      amount = amount,
      categoryId = categoryId,
      frequency = frequency,
      nextDueDate = nextDueDate
    )
    viewModelScope.launch {
      try {
        recurringItemDao.update(updated)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.w("RecurringViewModel", "Failed to update recurring reminder", e)
        _errorMessage.value = "Gagal memperbarui pengingat."
        return@launch
      }
      try {
        scheduleReminder(appContext, updated)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.w("RecurringViewModel", "Failed to schedule alarm", e)
        _warningMessage.value = "Pengingat diperbarui, tetapi jadwal alarm gagal dibuat."
      }
    }
  }

  fun delete(item: RecurringItem) {
    viewModelScope.launch {
      try {
        recurringItemDao.delete(item)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.w("RecurringViewModel", "Failed to delete recurring reminder", e)
        _errorMessage.value = "Gagal menghapus pengingat."
        return@launch
      }
      try {
        cancelReminder(appContext, item.id)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.w("RecurringViewModel", "Failed to cancel alarm", e)
        _warningMessage.value = "Pengingat dihapus, tetapi pembatalan alarm gagal."
      }
    }
  }
}
