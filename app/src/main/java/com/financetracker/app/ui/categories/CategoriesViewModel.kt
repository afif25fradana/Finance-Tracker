package com.financetracker.app.ui.categories

import android.database.sqlite.SQLiteConstraintException
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.financetracker.app.data.dao.CategoryDao
import com.financetracker.app.data.entity.Category
import com.financetracker.app.data.entity.TransactionType
import com.financetracker.app.ui.components.MAX_CATEGORY_NAME_LENGTH
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CategoryRow(
  val category: Category,
  val transactionCount: Int,
  val recurringCount: Int,
  val debtCount: Int = 0
) {
  val totalReferences: Int get() = transactionCount + recurringCount + debtCount
  val isDefault: Boolean get() = category.isDefault
}

data class CategoriesUiState(
  val expense: List<CategoryRow> = emptyList(),
  val income: List<CategoryRow> = emptyList(),
  val errorMessage: String? = null,
  val isLoaded: Boolean = false
)

class CategoriesViewModel(
  private val categoryDao: CategoryDao
) : ViewModel() {

  private val _errorMessage = MutableStateFlow<String?>(null)

  val uiState: StateFlow<CategoriesUiState> =
    combine(
      categoryDao.getAll(),
      categoryDao.transactionCounts(),
      categoryDao.recurringCounts(),
      categoryDao.debtCounts(),
      _errorMessage
    ) { categories, txCounts, recurringCounts, debtCounts, error ->
      val txByCategory = txCounts.associate { it.categoryId to it.refCount }
      val recurringByCategory = recurringCounts.associate { it.categoryId to it.refCount }
      val debtByCategory = debtCounts.associate { it.categoryId to it.refCount }
      val rows = categories.map { cat ->
        CategoryRow(
          category = cat,
          transactionCount = txByCategory[cat.id] ?: 0,
          recurringCount = recurringByCategory[cat.id] ?: 0,
          debtCount = debtByCategory[cat.id] ?: 0
        )
      }
      CategoriesUiState(
        expense = rows.filter { it.category.type == TransactionType.EXPENSE },
        income = rows.filter { it.category.type == TransactionType.INCOME },
        errorMessage = error,
        isLoaded = true
      )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CategoriesUiState())

  fun add(
    name: String,
    type: TransactionType,
    color: Long,
    icon: String = "payments"
  ) {
    val cleanName = name.trim().take(MAX_CATEGORY_NAME_LENGTH)
    if (cleanName.isEmpty()) return
    val cleanIcon = icon.trim().ifEmpty { "payments" }
    viewModelScope.launch {
      try {
        categoryDao.insert(
          Category(
            name = cleanName,
            type = type,
            color = color,
            icon = cleanIcon,
            isDefault = false
          )
        )
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        runCatching { Log.w("CategoriesViewModel", "Failed to add category '$cleanName'", e) }
        _errorMessage.value = "Gagal menambahkan kategori '$cleanName'."
      }
    }
  }

  fun update(category: Category) {
    val clean = category.copy(
      name = category.name.trim().take(MAX_CATEGORY_NAME_LENGTH),
      icon = category.icon.trim().ifEmpty { "payments" }
    )
    if (clean.name.isEmpty()) return
    viewModelScope.launch {
      try {
        categoryDao.update(clean)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        runCatching { Log.w("CategoriesViewModel", "Failed to update category '${clean.name}'", e) }
        _errorMessage.value = "Gagal memperbarui kategori '${clean.name}'."
      }
    }
  }

  fun delete(category: Category, reassignTo: Long?) {
    viewModelScope.launch {
      try {
        if (reassignTo == null) {
          categoryDao.delete(category)
        } else {
          if (reassignTo == category.id) {
            _errorMessage.value =
              "Kategori tujuan pengalihan tidak boleh sama dengan '${category.name}'."
            return@launch
          }
          val target = categoryDao.getByIdOnce(reassignTo)
          if (target == null || target.type != category.type) {
            _errorMessage.value =
              "Kategori tujuan pengalihan harus bertipe sama dengan '${category.name}'."
            return@launch
          }
          categoryDao.reassignAndDelete(category.id, reassignTo)
        }
      } catch (e: SQLiteConstraintException) {
        runCatching { Log.w("CategoriesViewModel", "Constraint prevented deleting '${category.name}'", e) }
        _errorMessage.value =
          "Tidak dapat menghapus kategori '${category.name}' karena masih digunakan oleh transaksi, pengingat, atau kewajiban."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        runCatching { Log.w("CategoriesViewModel", "Failed to delete category '${category.name}'", e) }
        _errorMessage.value = "Gagal menghapus kategori '${category.name}'."
      }
    }
  }

  fun clearError() {
    _errorMessage.value = null
  }
}
