package com.financetracker.app.ui.history

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.financetracker.app.data.dao.CategoryDao
import com.financetracker.app.data.dao.TransactionDao
import com.financetracker.app.data.entity.Category
import com.financetracker.app.data.entity.TransactionType
import com.financetracker.app.ui.components.MAX_SEARCH_QUERY_LENGTH
import com.financetracker.app.ui.components.TransactionRow
import com.financetracker.app.ui.components.epochDayToMonthLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth

data class HistoryMonth(
  val label: String,
  val income: Long,
  val expense: Long,
  val rows: List<TransactionRow>
) {
  val net: Long get() = income - expense
}

data class HistoryUiState(
  val searchQuery: String = "",
  val typeFilter: TransactionType? = null,
  val categoryFilterId: Long? = null,
  val availableCategories: List<Category> = emptyList(),
  val totalCount: Int = 0,
  val matchedCount: Int = 0,
  val months: List<HistoryMonth> = emptyList(),
  val isLoaded: Boolean = false
) {
  val hasActiveFilters: Boolean
    get() = searchQuery.isNotBlank() || typeFilter != null || categoryFilterId != null
}

class HistoryViewModel(
  transactionDao: TransactionDao,
  categoryDao: CategoryDao,
  private val savedStateHandle: SavedStateHandle? = null
) : ViewModel() {

  companion object {
    private const val KEY_SEARCH = "history_search"
    private const val KEY_TYPE_FILTER = "history_type_filter"
    private const val KEY_CATEGORY_FILTER = "history_category_filter"
  }

  private val searchQuery = MutableStateFlow(savedStateHandle?.get<String>(KEY_SEARCH) ?: "")
  private val typeFilter = MutableStateFlow<TransactionType?>(
    savedStateHandle?.get<String>(KEY_TYPE_FILTER)?.let { runCatching { TransactionType.valueOf(it) }.getOrNull() }
  )
  private val categoryFilterId = MutableStateFlow<Long?>(
    savedStateHandle?.get<Long>(KEY_CATEGORY_FILTER)
  )

  val uiState: StateFlow<HistoryUiState> =
    combine(
      transactionDao.getAll(),
      categoryDao.getAll(),
      searchQuery,
      typeFilter,
      categoryFilterId
    ) { transactions, categories, query, filter, catFilter ->
      val byId = categories.associateBy { it.id }
      val visibleCategories = if (filter == null) categories else categories.filter { it.type == filter }
      val effectiveCatFilter = catFilter?.takeIf { id -> visibleCategories.any { it.id == id } }
      val normalizedQuery = query.trim().lowercase()

      val allRows = transactions.map { tx ->
        val category = byId[tx.categoryId]
        TransactionRow(
          id = tx.id,
          note = tx.note,
          dateEpochDay = tx.date,
          amount = tx.amount,
          type = tx.type,
          categoryName = category?.name ?: "Kategori tidak diketahui",
          categoryColor = category?.color ?: 0xFF8A8A8A,
          categoryIcon = category?.icon ?: ""
        )
      }

      val filtered = transactions.zip(allRows).filter { (tx, row) ->
        val matchesType = filter == null || row.type == filter
        val matchesCategory = effectiveCatFilter == null || tx.categoryId == effectiveCatFilter
        val matchesQuery = normalizedQuery.isEmpty() ||
            row.note.lowercase().contains(normalizedQuery) ||
            row.categoryName.lowercase().contains(normalizedQuery)
        matchesType && matchesCategory && matchesQuery
      }.map { it.second }

      val months = filtered
        .groupBy { YearMonth.from(LocalDate.ofEpochDay(it.dateEpochDay)) }
        .entries
        .sortedByDescending { it.key }
        .map { (yearMonth, rows) ->
          HistoryMonth(
            label = epochDayToMonthLabel(yearMonth.atDay(1).toEpochDay()),
            income = rows.filter { it.type == TransactionType.INCOME }.sumOf { it.amount },
            expense = rows.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount },
            rows = rows
          )
        }

      HistoryUiState(
        searchQuery = query,
        typeFilter = filter,
        categoryFilterId = effectiveCatFilter,
        availableCategories = visibleCategories,
        totalCount = transactions.size,
        matchedCount = filtered.size,
        months = months,
        isLoaded = true
      )
    }.flowOn(Dispatchers.Default)
      .stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        HistoryUiState(
          searchQuery = searchQuery.value,
          typeFilter = typeFilter.value,
          categoryFilterId = categoryFilterId.value
        )
      )

  fun onSearchQueryChange(value: String) {
    val capped = value.take(MAX_SEARCH_QUERY_LENGTH)
    savedStateHandle?.set(KEY_SEARCH, capped)
    searchQuery.value = capped
  }

  fun onTypeFilterChange(value: TransactionType?) {
    savedStateHandle?.set(KEY_TYPE_FILTER, value?.name)
    typeFilter.value = value
  }

  fun onCategoryFilterChange(value: Long?) {
    savedStateHandle?.set(KEY_CATEGORY_FILTER, value)
    categoryFilterId.value = value
  }

  fun resetFilters() {
    onSearchQueryChange("")
    onTypeFilterChange(null)
    onCategoryFilterChange(null)
  }
}
