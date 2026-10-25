package com.financetracker.app.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "debt_items",
  foreignKeys = [
    ForeignKey(
      entity = Category::class,
      parentColumns = ["id"],
      childColumns = ["categoryId"],
      onDelete = ForeignKey.RESTRICT
    )
  ],
  indices = [
    Index("categoryId"),
    Index(value = ["status", "dueDate"])
  ]
)
data class DebtItem(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val amount: Long,
  val type: DebtType,
  val status: DebtStatus,
  val categoryId: Long,
  val provider: String,
  val note: String = "",
  val dueDate: Long,
  val settledDate: Long? = null,
  val settlementTxId: Long? = null
)
