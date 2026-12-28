package com.financetracker.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction as RoomTransaction
import androidx.room.Update
import com.financetracker.app.data.entity.DebtItem
import com.financetracker.app.data.entity.DebtStatus
import com.financetracker.app.data.entity.DebtType
import com.financetracker.app.data.entity.Transaction
import com.financetracker.app.data.entity.TransactionType
import com.financetracker.app.ui.components.MAX_NOTE_LENGTH
import kotlinx.coroutines.flow.Flow

@Dao
abstract class DebtDao {
  @Query("SELECT * FROM debt_items WHERE status = 'UNPAID' ORDER BY dueDate ASC")
  abstract fun getUnpaid(): Flow<List<DebtItem>>

  @Query("SELECT * FROM debt_items ORDER BY dueDate DESC, id DESC")
  abstract fun getAll(): Flow<List<DebtItem>>

  @Query("SELECT * FROM debt_items WHERE id = :id")
  abstract suspend fun getByIdOnce(id: Long): DebtItem?

  @Insert(onConflict = OnConflictStrategy.ABORT)
  abstract suspend fun insert(item: DebtItem): Long

  @Insert(onConflict = OnConflictStrategy.ABORT)
  abstract suspend fun insertTransaction(tx: Transaction): Long

  @Update
  abstract suspend fun update(item: DebtItem)

  @Delete
  abstract suspend fun delete(item: DebtItem)

  @RoomTransaction
  open suspend fun deleteUnpaidById(id: Long): Int {
    val item = getByIdOnce(id) ?: return 0
    if (item.status != DebtStatus.UNPAID) return 0
    delete(item)
    return 1
  }

  @Query("UPDATE debt_items SET categoryId = :newCategoryId WHERE categoryId = :oldCategoryId")
  abstract suspend fun reassignCategory(oldCategoryId: Long, newCategoryId: Long): Int

  @Query("SELECT COUNT(*) FROM debt_items WHERE categoryId = :categoryId")
  abstract suspend fun countByCategoryId(categoryId: Long): Int

  @RoomTransaction
  open suspend fun settleDebt(
    debtId: Long,
    settlementDate: Long,
    settlementNote: String? = null
  ): Long {
    val debt = getByIdOnce(debtId) ?: return -1L
    if (debt.status != DebtStatus.UNPAID) {
      return debt.settlementTxId ?: -1L
    }

    val txType = if (debt.type == DebtType.LENT) TransactionType.INCOME else TransactionType.EXPENSE
    val noteText = (settlementNote ?: "[Settlement] ${debt.provider}${if (debt.note.isNotBlank()) ": " + debt.note else ""}")
      .take(MAX_NOTE_LENGTH)

    val txId = insertTransaction(
      Transaction(
        amount = debt.amount,
        type = txType,
        categoryId = debt.categoryId,
        date = settlementDate,
        note = noteText
      )
    )

    update(
      debt.copy(
        status = DebtStatus.SETTLED,
        settledDate = settlementDate,
        settlementTxId = txId
      )
    )
    return txId
  }
}
