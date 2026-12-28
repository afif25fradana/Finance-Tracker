package com.financetracker.app.backup

import com.financetracker.app.data.entity.DebtStatus
import com.financetracker.app.data.entity.DebtType
import com.financetracker.app.data.entity.RecurringFrequency
import com.financetracker.app.data.entity.TransactionType
import com.financetracker.app.ui.components.MAX_CATEGORY_NAME_LENGTH
import com.financetracker.app.ui.components.MAX_INPUT_AMOUNT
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
        "Versi skema cadangan ${file.schemaVersion} tidak didukung. Aplikasi ini mendukung versi 1 hingga $BACKUP_SCHEMA_VERSION."
      )
    }
    if (file.currency != BACKUP_CURRENCY) {
      return BackupResult.Invalid(
        "currency",
        "Mata uang \"${file.currency}\" tidak didukung. Gunakan \"$BACKUP_CURRENCY\"."
      )
    }

    validateIds("categories", file.categories.map { it.id })?.let { return it }
    file.categories.forEachIndexed { index, cat ->
      if (cat.name.isBlank()) {
        return BackupResult.Invalid(
          "categories[$index].name",
          "Nama kategori tidak boleh kosong."
        )
      }
      if (cat.name.length > MAX_CATEGORY_NAME_LENGTH) {
        return BackupResult.Invalid(
          "categories[$index].name",
          "Nama kategori melebihi batas maksimum $MAX_CATEGORY_NAME_LENGTH karakter."
        )
      }
      if (cat.type !in TRANSACTION_TYPES) {
        return BackupResult.Invalid(
          "categories[$index].type",
          "Tipe kategori \"${cat.type}\" tidak dikenal."
        )
      }
    }

    val categoryTypesById = file.categories.associate { it.id to it.type }

    validateIds("transactions", file.transactions.map { it.id })?.let { return it }
    file.transactions.forEachIndexed { index, tx ->
      if (tx.amount <= 0) {
        return BackupResult.Invalid("transactions[$index].amount", "Nominal harus lebih dari nol; ditemukan ${tx.amount}.")
      }
      if (tx.amount > MAX_INPUT_AMOUNT) {
        return BackupResult.Invalid(
          "transactions[$index].amount",
          "Nominal melebihi batas maksimum $MAX_INPUT_AMOUNT; ditemukan ${tx.amount}."
        )
      }
      if (tx.date !in VALID_EPOCH_DAYS) {
        return BackupResult.Invalid(
          "transactions[$index].date",
          "Tanggal harus antara 0 dan 730.500 hari sejak 1 Januari 1970; ditemukan ${tx.date}."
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
          "Catatan melebihi batas maksimum $maxNoteLength karakter."
        )
      }
      if (tx.type !in TRANSACTION_TYPES) {
        return BackupResult.Invalid("transactions[$index].type", "Tipe transaksi \"${tx.type}\" tidak dikenal.")
      }
      val categoryType = categoryTypesById[tx.categoryId]
        ?: return BackupResult.Invalid(
          "transactions[$index].categoryId",
          "ID kategori ${tx.categoryId} tidak ditemukan dalam daftar kategori cadangan."
        )
      if (tx.type != categoryType) {
        return BackupResult.Invalid(
          "transactions[$index].categoryId",
          "Tipe transaksi ${if (tx.type == TransactionType.EXPENSE.name) "Pengeluaran" else "Pemasukan"} tidak sesuai dengan tipe kategori ${if (categoryType == TransactionType.EXPENSE.name) "Pengeluaran" else "Pemasukan"}."
        )
      }
    }

    validateIds("recurringItems", file.recurringItems.map { it.id }, maxId = Int.MAX_VALUE.toLong())?.let { return it }
    file.recurringItems.forEachIndexed { index, item ->
      if (item.amount <= 0) {
        return BackupResult.Invalid("recurringItems[$index].amount", "Nominal harus lebih dari nol; ditemukan ${item.amount}.")
      }
      if (item.amount > MAX_INPUT_AMOUNT) {
        return BackupResult.Invalid(
          "recurringItems[$index].amount",
          "Nominal melebihi batas maksimum $MAX_INPUT_AMOUNT; ditemukan ${item.amount}."
        )
      }
      if (item.nextDueDate !in VALID_EPOCH_DAYS) {
        return BackupResult.Invalid(
          "recurringItems[$index].nextDueDate",
          "Tanggal jatuh tempo berikutnya harus antara 0 dan 730.500 hari sejak 1 Januari 1970; ditemukan ${item.nextDueDate}."
        )
      }
      if (item.frequency !in FREQUENCIES) {
        return BackupResult.Invalid(
          "recurringItems[$index].frequency",
          "Frekuensi \"${item.frequency}\" tidak dikenal."
        )
      }
      if (item.categoryId !in categoryTypesById) {
        return BackupResult.Invalid(
          "recurringItems[$index].categoryId",
          "ID kategori ${item.categoryId} tidak ditemukan dalam daftar kategori cadangan."
        )
      }
    }

    validateIds("debtItems", file.debtItems.map { it.id })?.let { return it }
    file.debtItems.forEachIndexed { index, debt ->
      if (debt.amount <= 0) {
        return BackupResult.Invalid("debtItems[$index].amount", "Nominal harus lebih dari nol; ditemukan ${debt.amount}.")
      }
      if (debt.amount > MAX_INPUT_AMOUNT) {
        return BackupResult.Invalid(
          "debtItems[$index].amount",
          "Nominal melebihi batas maksimum $MAX_INPUT_AMOUNT; ditemukan ${debt.amount}."
        )
      }
      if (debt.dueDate !in VALID_EPOCH_DAYS) {
        return BackupResult.Invalid(
          "debtItems[$index].dueDate",
          "Tanggal jatuh tempo harus antara 0 dan 730.500 hari sejak 1 Januari 1970; ditemukan ${debt.dueDate}."
        )
      }
      if (debt.provider.isBlank()) {
        return BackupResult.Invalid(
          "debtItems[$index].provider",
          "Nama penyedia atau pihak terkait tidak boleh kosong."
        )
      }
      if (debt.provider.length > MAX_NOTE_LENGTH) {
        return BackupResult.Invalid(
          "debtItems[$index].provider",
          "Nama penyedia melebihi batas maksimum $MAX_NOTE_LENGTH karakter."
        )
      }
      if (debt.note.length > MAX_NOTE_LENGTH) {
        return BackupResult.Invalid(
          "debtItems[$index].note",
          "Catatan melebihi batas maksimum $MAX_NOTE_LENGTH karakter."
        )
      }
      if (debt.settledDate != null && debt.settledDate !in VALID_EPOCH_DAYS) {
        return BackupResult.Invalid(
          "debtItems[$index].settledDate",
          "Tanggal pelunasan harus antara 0 dan 730.500 hari sejak 1 Januari 1970; ditemukan ${debt.settledDate}."
        )
      }
      if (debt.settlementTxId != null && debt.settlementTxId <= 0) {
        return BackupResult.Invalid(
          "debtItems[$index].settlementTxId",
          "ID transaksi pelunasan harus lebih dari nol; ditemukan ${debt.settlementTxId}."
        )
      }
      if (debt.type !in DEBT_TYPES) {
        return BackupResult.Invalid("debtItems[$index].type", "Tipe kewajiban \"${debt.type}\" tidak dikenal.")
      }
      if (debt.status !in DEBT_STATUSES) {
        return BackupResult.Invalid("debtItems[$index].status", "Status kewajiban \"${debt.status}\" tidak dikenal.")
      }
      if (debt.status == DebtStatus.UNPAID.name && (debt.settledDate != null || debt.settlementTxId != null)) {
        return BackupResult.Invalid(
          "debtItems[$index].status",
          "Kewajiban yang belum lunas tidak boleh memiliki tanggal pelunasan atau ID transaksi pelunasan."
        )
      }
      if (debt.status == DebtStatus.SETTLED.name && debt.settledDate == null) {
        return BackupResult.Invalid(
          "debtItems[$index].settledDate",
          "Kewajiban yang sudah lunas wajib memiliki tanggal pelunasan."
        )
      }
      val categoryType = categoryTypesById[debt.categoryId]
        ?: return BackupResult.Invalid(
          "debtItems[$index].categoryId",
          "ID kategori ${debt.categoryId} tidak ditemukan dalam daftar kategori cadangan."
        )
      val expectedCategoryType = if (debt.type == DebtType.BORROWED.name) {
        TransactionType.EXPENSE.name
      } else {
        TransactionType.INCOME.name
      }
      if (categoryType != expectedCategoryType) {
        return BackupResult.Invalid(
          "debtItems[$index].categoryId",
          "Tipe kewajiban ${if (debt.type == DebtType.BORROWED.name) "Utang" else "Piutang"} memerlukan kategori ${if (expectedCategoryType == TransactionType.EXPENSE.name) "Pengeluaran" else "Pemasukan"}; ditemukan kategori ${if (categoryType == TransactionType.EXPENSE.name) "Pengeluaran" else "Pemasukan"}."
        )
      }
    }

    return BackupResult.Valid(file)
  }

  private fun validateIds(
    arrayName: String,
    ids: List<Long>,
    maxId: Long = Long.MAX_VALUE
  ): BackupResult.Invalid? {
    for (id in ids) {
      if (id <= 0) return BackupResult.Invalid(arrayName, "ID harus lebih dari nol; ditemukan $id.")
      if (id > maxId) return BackupResult.Invalid(arrayName, "ID melebihi batas maksimum $maxId; ditemukan $id.")
    }
    val seen = HashSet<Long>()
    for (id in ids) {
      if (!seen.add(id)) return BackupResult.Invalid(arrayName, "ID duplikat: $id.")
    }
    return null
  }
}
