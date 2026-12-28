package com.financetracker.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
// Aliased to prevent KSP compiler collision between Room's @Transaction annotation and Transaction entity.
import androidx.room.Transaction as RoomTransaction
import com.financetracker.app.data.entity.Category
import com.financetracker.app.data.entity.DebtItem
import com.financetracker.app.data.entity.RecurringItem
import com.financetracker.app.data.entity.Transaction

data class BackupSnapshot(
  val categories: List<Category>,
  val transactions: List<Transaction>,
  val recurringItems: List<RecurringItem>,
  val debtItems: List<DebtItem>
)

@Dao
abstract class BackupDao {
  @Query("SELECT * FROM categories ORDER BY id ASC")
  abstract suspend fun getAllCategoriesOnce(): List<Category>

  @Query("SELECT * FROM transactions ORDER BY id ASC")
  abstract suspend fun getAllTransactionsOnce(): List<Transaction>

  @Query("SELECT * FROM recurring_items ORDER BY id ASC")
  abstract suspend fun getAllRecurringOnce(): List<RecurringItem>

  @Query("SELECT * FROM debt_items ORDER BY id ASC")
  abstract suspend fun getAllDebtItemsOnce(): List<DebtItem>

  @RoomTransaction
  open suspend fun readAllSnapshot(): BackupSnapshot = BackupSnapshot(
    categories = getAllCategoriesOnce(),
    transactions = getAllTransactionsOnce(),
    recurringItems = getAllRecurringOnce(),
    debtItems = getAllDebtItemsOnce()
  )

  @Query("DELETE FROM transactions")
  abstract suspend fun clearTransactions()

  @Query("DELETE FROM recurring_items")
  abstract suspend fun clearRecurring()

  @Query("DELETE FROM debt_items")
  abstract suspend fun clearDebtItems()

  @Query("DELETE FROM categories")
  abstract suspend fun clearCategories()

  @Insert
  abstract suspend fun insertCategories(items: List<Category>)

  @Insert
  abstract suspend fun insertRecurring(items: List<RecurringItem>)

  @Insert
  abstract suspend fun insertTransactions(items: List<Transaction>)

  @Insert
  abstract suspend fun insertDebtItems(items: List<DebtItem>)

  @RoomTransaction
  open suspend fun replaceAll(
    categories: List<Category>,
    recurringItems: List<RecurringItem>,
    transactions: List<Transaction>,
    debtItems: List<DebtItem> = emptyList()
  ) {
    // SQLite FK RESTRICT requires child-first deletion and parent-first insertion.
    clearTransactions()
    clearRecurring()
    clearDebtItems()
    clearCategories()
    insertCategories(categories)
    insertRecurring(recurringItems)
    insertTransactions(transactions)
    insertDebtItems(debtItems)
  }
}
