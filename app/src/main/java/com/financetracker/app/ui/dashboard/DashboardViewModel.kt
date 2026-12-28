package com.financetracker.app.ui.dashboard

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.financetracker.app.data.dao.CategoryDao
import com.financetracker.app.data.dao.DebtDao
import com.financetracker.app.data.dao.TransactionDao
import com.financetracker.app.data.entity.DebtStatus
import com.financetracker.app.data.entity.DebtType
import com.financetracker.app.data.entity.TransactionType
import com.financetracker.app.ui.components.TransactionRow
import com.financetracker.app.ui.components.epochDayToMonthLabel
import com.financetracker.app.ui.components.todayEpochDay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val MONTH_LABEL: DateTimeFormatter =
  DateTimeFormatter.ofPattern("MMM", Locale.forLanguageTag("id-ID"))

data class CashflowPoint(
  val label: String,
  val income: Long,
  val expense: Long
)

data class CategorySlice(
  val name: String,
  val color: Long,
  val iconKey: String,
  val amount: Long,
  val fraction: Float
)

data class DebtRow(
  val id: Long,
  val amount: Long,
  val type: DebtType,
  val status: DebtStatus,
  val categoryId: Long,
  val categoryName: String,
  val categoryColor: Long,
  val categoryIcon: String,
  val provider: String,
  val note: String,
  val dueDate: Long
)

data class DashboardUiState(
  val monthLabel: String = "",
  val balance: Long = 0,
  val paylaterTotal: Long = 0,
  val paylaterCount: Int = 0,
  val receivableTotal: Long = 0,
  val receivableCount: Int = 0,
  val monthIncome: Long = 0,
  val monthExpense: Long = 0,
  val monthNet: Long = 0,
  val netDeltaPercent: Float? = null,
  val cashflow: List<CashflowPoint> = emptyList(),
  val categories: List<CategorySlice> = emptyList(),
  val recent: List<TransactionRow> = emptyList(),
  val unpaidDebts: List<DebtRow> = emptyList(),
  val errorMessage: String? = null,
  val isLoaded: Boolean = false
)

class DashboardViewModel(
  transactionDao: TransactionDao,
  categoryDao: CategoryDao,
  private val debtDao: DebtDao? = null,
  private val todayProvider: () -> Long = ::todayEpochDay
) : ViewModel() {

  private val _errorMessage = MutableStateFlow<String?>(null)

  val uiState: StateFlow<DashboardUiState> =
    combine(
      transactionDao.getAll(),
      categoryDao.getAll(),
      debtDao?.getUnpaid() ?: flowOf(emptyList()),
      _errorMessage
    ) { transactions, categories, unpaidDebts, errorMessage ->
      val byId = categories.associateBy { it.id }
      val todayEpoch = todayProvider()
      val today = LocalDate.ofEpochDay(todayEpoch)
      val thisMonth = YearMonth.from(today)
      val months = (4 downTo 0).map { thisMonth.minusMonths(it.toLong()) }
      val monthStarts = LongArray(5) { months[it].atDay(1).toEpochDay() }
      val monthEnds = LongArray(5) { months[it].atEndOfMonth().toEpochDay() }
      val windowStart = monthStarts[0]
      val windowEnd = monthEnds[4]

      var balance = 0L
      val cashflowIncome = LongArray(5)
      val cashflowExpense = LongArray(5)
      val expenseByCategory = HashMap<Long, Long>()

      for (tx in transactions) {
        if (tx.type == TransactionType.INCOME) {
          balance += tx.amount
        } else {
          balance -= tx.amount
        }

        if (tx.date in windowStart..windowEnd) {
          for (i in 4 downTo 0) {
            if (tx.date in monthStarts[i]..monthEnds[i]) {
              if (tx.type == TransactionType.INCOME) {
                cashflowIncome[i] += tx.amount
              } else {
                cashflowExpense[i] += tx.amount
                if (i == 4) {
                  expenseByCategory[tx.categoryId] = (expenseByCategory[tx.categoryId] ?: 0L) + tx.amount
                }
              }
              break
            }
          }
        }
      }

      val monthIncome = cashflowIncome[4]
      val monthExpense = cashflowExpense[4]
      val prevNet = cashflowIncome[3] - cashflowExpense[3]
      val monthNet = monthIncome - monthExpense

      val delta = if (prevNet != 0L) {
        ((monthNet - prevNet).toFloat() / abs(prevNet).toFloat()) * 100f
      } else null

      val cashflow = List(5) { i ->
        CashflowPoint(
          label = months[i].atDay(1).format(MONTH_LABEL),
          income = cashflowIncome[i],
          expense = cashflowExpense[i]
        )
      }

      val monthExpenses = expenseByCategory.entries
        .mapNotNull { (id, amount) ->
          val cat = byId[id]
          if (cat != null && amount > 0L) Pair(cat, amount) else null
        }
        .sortedByDescending { it.second }

      val totalExpense = monthExpenses.sumOf { it.second }.coerceAtLeast(1)
      val categorySlices = monthExpenses.map { (cat, amount) ->
        CategorySlice(
          name = cat.name,
          color = cat.color,
          iconKey = cat.icon,
          amount = amount,
          fraction = amount.toFloat() / totalExpense
        )
      }

      val recent = transactions.take(5).map { tx ->
        val cat = byId[tx.categoryId]
        TransactionRow(
          id = tx.id,
          note = tx.note,
          dateEpochDay = tx.date,
          amount = tx.amount,
          type = tx.type,
          categoryName = cat?.name ?: "Kategori tidak diketahui",
          categoryColor = cat?.color ?: 0xFF8A8A8A,
          categoryIcon = cat?.icon ?: ""
        )
      }

      var paylaterTotal = 0L
      var paylaterCount = 0
      var receivableTotal = 0L
      var receivableCount = 0

      val debtRows = unpaidDebts.map { debt ->
        if (debt.type == DebtType.BORROWED) {
          paylaterTotal += debt.amount
          paylaterCount++
        } else {
          receivableTotal += debt.amount
          receivableCount++
        }
        val cat = byId[debt.categoryId]
        DebtRow(
          id = debt.id,
          amount = debt.amount,
          type = debt.type,
          status = debt.status,
          categoryId = debt.categoryId,
          categoryName = cat?.name ?: "Kategori tidak diketahui",
          categoryColor = cat?.color ?: 0xFF8A8A8A,
          categoryIcon = cat?.icon ?: "",
          provider = debt.provider,
          note = debt.note,
          dueDate = debt.dueDate
        )
      }

      DashboardUiState(
        monthLabel = epochDayToMonthLabel(today.toEpochDay()),
        balance = balance,
        paylaterTotal = paylaterTotal,
        paylaterCount = paylaterCount,
        receivableTotal = receivableTotal,
        receivableCount = receivableCount,
        monthIncome = monthIncome,
        monthExpense = monthExpense,
        monthNet = monthNet,
        netDeltaPercent = delta,
        cashflow = cashflow,
        categories = categorySlices,
        recent = recent,
        unpaidDebts = debtRows,
        errorMessage = errorMessage,
        isLoaded = true
      )
    }.flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState())

  fun dismissError() {
    _errorMessage.value = null
  }

  fun settleDebt(debtId: Long, date: Long = todayEpochDay(), note: String? = null) {
    viewModelScope.launch {
      try {
        val dao = debtDao ?: run {
          _errorMessage.value = "Tidak dapat melunasi catatan: fitur catatan utang tidak tersedia."
          return@launch
        }
        val txId = dao.settleDebt(debtId, date, note)
        if (txId < 0L) {
          _errorMessage.value = "Tidak dapat melunasi catatan. Coba lagi."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        runCatching { Log.w("DashboardViewModel", "Failed to settle debt $debtId", e) }
        _errorMessage.value = "Gagal melunasi catatan."
      }
    }
  }

  fun deleteDebt(debtId: Long) {
    viewModelScope.launch {
      try {
        val dao = debtDao ?: run {
          _errorMessage.value = "Tidak dapat menghapus catatan: fitur catatan utang tidak tersedia."
          return@launch
        }
        val deleted = dao.deleteUnpaidById(debtId)
        if (deleted <= 0) {
          _errorMessage.value = "Catatan tidak dapat dihapus karena sudah lunas atau tidak ditemukan."
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        runCatching { Log.w("DashboardViewModel", "Failed to delete debt $debtId", e) }
        _errorMessage.value = "Gagal menghapus catatan."
      }
    }
  }
}
