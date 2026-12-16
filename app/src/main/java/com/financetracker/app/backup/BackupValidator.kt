package com.financetracker.app.backup

import com.financetracker.app.data.entity.DebtStatus
import com.financetracker.app.data.entity.DebtType
import com.financetracker.app.data.entity.RecurringFrequency
import com.financetracker.app.data.entity.TransactionType
import com.financetracker.app.ui.components.MAX_CATEGORY_NAME_LENGTH
import com.financetracker.app.ui.components.MAX_NOTE_LENGTH

object BackupValidator {

  private val SUPPORTED_SCHEMA_VERSIONS = 1..BACKUP_SCHEMA_VERSION
  private val TRANSACTION_TYPES = TransactionType.entries.map { it.name }.toSet()
  private val FREQUENCIES = RecurringFrequency.entries.map { it.name }.toSet()
  private val DEBT_TYPES = DebtType.entries.map { it.name }.toSet()
  private val DEBT_STATUSES = DebtStatus.entries.map { it.name }.toSet()
  private val VALID_EPOCH_DAYS = 0L..730_500L
  private const val LEGACY_SETTLEMENT_PREFIX = "[Settlement] "
  private const val MAX_LEGACY_SETTLEMENT_NOTE_LENGTH = 215

  fun validate(file: BackupFile): BackupResult {
    if (file.schemaVersion !in SUPPORTED_SCHEMA_VERSIONS) {
      return BackupResult.Invalid(
        "schemaVersion",
        "Unsupported backup schema version ${file.schemaVersion}; this app supports 1..$BACKUP_SCHEMA_VERSION."
      )
    }
    if (file.currency != BACKUP_CURRENCY) {
      return BackupResult.Invalid(
        "currency",
        "Unsupported currency \"${file.currency}\"; expected \"$BACKUP_CURRENCY\"."
      )
    }

    validateIds("categories", file.categories.map { it.id })?.let { return it }
    file.categories.forEachIndexed { index, cat ->
      if (cat.name.isBlank()) {
        return BackupResult.Invalid(
          "categories[$index].name",
          "Category name must not be blank."
        )
      }
      if (cat.name.length > MAX_CATEGORY_NAME_LENGTH) {
        return BackupResult.Invalid(
          "categories[$index].name",
          "Category name exceeds maximum length of $MAX_CATEGORY_NAME_LENGTH."
        )
      }
      if (cat.type !in TRANSACTION_TYPES) {
        return BackupResult.Invalid(
          "categories[$index].type",
          "Unknown transaction type \"${cat.type}\"."
        )
      }
    }

    val categoryIds = file.categories.map { it.id }.toSet()

    validateIds("transactions", file.transactions.map { it.id })?.let { return it }
    file.transactions.forEachIndexed { index, tx ->
      if (tx.amount <= 0) {
        return BackupResult.Invalid("transactions[$index].amount", "Amount must be positive; found ${tx.amount}.")
      }
      if (tx.date !in VALID_EPOCH_DAYS) {
        return BackupResult.Invalid(
          "transactions[$index].date",
          "Date must be between 0 and 730500 epoch days; found ${tx.date}."
        )
      }
      val maxNoteLength = if (tx.note.startsWith(LEGACY_SETTLEMENT_PREFIX)) {
        MAX_LEGACY_SETTLEMENT_NOTE_LENGTH
      } else {
        MAX_NOTE_LENGTH
      }
      if (tx.note.length > maxNoteLength) {
        return BackupResult.Invalid(
          "transactions[$index].note",
          "Note exceeds maximum length of $maxNoteLength."
        )
      }
      if (tx.type !in TRANSACTION_TYPES) {
        return BackupResult.Invalid("transactions[$index].type", "Unknown transaction type \"${tx.type}\".")
      }
      if (tx.categoryId !in categoryIds) {
        return BackupResult.Invalid(
          "transactions[$index].categoryId",
          "categoryId ${tx.categoryId} is not present in this backup's categories."
        )
      }
    }

    validateIds("recurringItems", file.recurringItems.map { it.id })?.let { return it }
    file.recurringItems.forEachIndexed { index, item ->
      if (item.amount <= 0) {
        return BackupResult.Invalid("recurringItems[$index].amount", "Amount must be positive; found ${item.amount}.")
      }
      if (item.nextDueDate !in VALID_EPOCH_DAYS) {
        return BackupResult.Invalid(
          "recurringItems[$index].nextDueDate",
          "Next due date must be between 0 and 730500 epoch days; found ${item.nextDueDate}."
        )
      }
      if (item.frequency !in FREQUENCIES) {
        return BackupResult.Invalid(
          "recurringItems[$index].frequency",
          "Unknown frequency \"${item.frequency}\"."
        )
      }
      if (item.categoryId !in categoryIds) {
        return BackupResult.Invalid(
          "recurringItems[$index].categoryId",
          "categoryId ${item.categoryId} is not present in this backup's categories."
        )
      }
    }

    validateIds("debtItems", file.debtItems.map { it.id })?.let { return it }
    file.debtItems.forEachIndexed { index, debt ->
      if (debt.amount <= 0) {
        return BackupResult.Invalid("debtItems[$index].amount", "Amount must be positive; found ${debt.amount}.")
      }
      if (debt.dueDate !in VALID_EPOCH_DAYS) {
        return BackupResult.Invalid(
          "debtItems[$index].dueDate",
          "Due date must be between 0 and 730500 epoch days; found ${debt.dueDate}."
        )
      }
      if (debt.provider.isBlank()) {
        return BackupResult.Invalid(
          "debtItems[$index].provider",
          "Provider must not be blank."
        )
      }
      if (debt.provider.length > MAX_NOTE_LENGTH) {
        return BackupResult.Invalid(
          "debtItems[$index].provider",
          "Provider exceeds maximum length of $MAX_NOTE_LENGTH."
        )
      }
      if (debt.note.length > MAX_NOTE_LENGTH) {
        return BackupResult.Invalid(
          "debtItems[$index].note",
          "Note exceeds maximum length of $MAX_NOTE_LENGTH."
        )
      }
      if (debt.settledDate != null && debt.settledDate !in VALID_EPOCH_DAYS) {
        return BackupResult.Invalid(
          "debtItems[$index].settledDate",
          "Settled date must be between 0 and 730500 epoch days; found ${debt.settledDate}."
        )
      }
      if (debt.settlementTxId != null && debt.settlementTxId <= 0) {
        return BackupResult.Invalid(
          "debtItems[$index].settlementTxId",
          "Settlement transaction id must be positive; found ${debt.settlementTxId}."
        )
      }
      if (debt.type !in DEBT_TYPES) {
        return BackupResult.Invalid("debtItems[$index].type", "Unknown debt type \"${debt.type}\".")
      }
      if (debt.status !in DEBT_STATUSES) {
        return BackupResult.Invalid("debtItems[$index].status", "Unknown debt status \"${debt.status}\".")
      }
      if (debt.status == DebtStatus.UNPAID.name && (debt.settledDate != null || debt.settlementTxId != null)) {
        return BackupResult.Invalid(
          "debtItems[$index].status",
          "Unpaid debt must not have settledDate or settlementTxId."
        )
      }
      if (debt.status == DebtStatus.SETTLED.name && debt.settledDate == null) {
        return BackupResult.Invalid(
          "debtItems[$index].settledDate",
          "Settled debt must have settledDate."
        )
      }
      if (debt.categoryId !in categoryIds) {
        return BackupResult.Invalid(
          "debtItems[$index].categoryId",
          "categoryId ${debt.categoryId} is not present in this backup's categories."
        )
      }
    }

    return BackupResult.Valid(file)
  }

  private fun validateIds(arrayName: String, ids: List<Long>): BackupResult.Invalid? {
    for (id in ids) {
      if (id <= 0) return BackupResult.Invalid(arrayName, "Ids must be positive; found $id.")
    }
    val seen = HashSet<Long>()
    for (id in ids) {
      if (!seen.add(id)) return BackupResult.Invalid(arrayName, "Duplicate id $id.")
    }
    return null
  }
}
