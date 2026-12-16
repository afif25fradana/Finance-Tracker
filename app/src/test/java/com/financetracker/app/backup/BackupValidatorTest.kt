package com.financetracker.app.backup

import com.financetracker.app.data.entity.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupValidatorTest {

  private fun category(id: Long = 1) =
    BackupCategory(id, "Groceries", TransactionType.EXPENSE.name, 255, "shopping_cart", true)

  private fun transaction(id: Long = 7, categoryId: Long = 1, type: String = TransactionType.EXPENSE.name) =
    BackupTransaction(id, 50000, type, categoryId, 20000, "weekly")

  private fun recurring(id: Long = 3, categoryId: Long = 1, frequency: String = "MONTHLY") =
    BackupRecurringItem(id, categoryId, 250000, frequency, 20100)

  private fun debt(
    id: Long = 1,
    amount: Long = 150000,
    type: String = "BORROWED",
    status: String = "UNPAID",
    categoryId: Long = 1,
    provider: String = "Spaylater",
    note: String = "Shoes",
    dueDate: Long = 20200,
    settledDate: Long? = null,
    settlementTxId: Long? = null
  ) = BackupDebtItem(
    id = id,
    amount = amount,
    type = type,
    status = status,
    categoryId = categoryId,
    provider = provider,
    note = note,
    dueDate = dueDate,
    settledDate = settledDate,
    settlementTxId = settlementTxId
  )

  private fun file(
    schemaVersion: Int = 1,
    currency: String = "IDR",
    categories: List<BackupCategory> = listOf(category()),
    transactions: List<BackupTransaction> = listOf(transaction()),
    recurringItems: List<BackupRecurringItem> = listOf(recurring()),
    debtItems: List<BackupDebtItem> = emptyList()
  ) = BackupFile(
    schemaVersion = schemaVersion,
    appVersion = "1.0",
    currency = currency,
    createdAt = "2026-09-11T00:00:00Z",
    categories = categories,
    transactions = transactions,
    recurringItems = recurringItems,
    debtItems = debtItems
  )

  private fun invalid(result: BackupResult): BackupResult.Invalid {
    assertTrue("expected Invalid but was $result", result is BackupResult.Invalid)
    return result as BackupResult.Invalid
  }

  @Test
  fun validate_happyPath_isValid() {
    assertEquals(BackupResult.Valid(file()), BackupValidator.validate(file()))
  }

  @Test
  fun validate_unknownSchemaVersion_isInvalid() {
    val r = invalid(BackupValidator.validate(file(schemaVersion = 99)))

    assertEquals("schemaVersion", r.field)
  }

  @Test
  fun validate_supportedSchemaVersions_areValid() {
    assertEquals(BackupResult.Valid(file(schemaVersion = 1)), BackupValidator.validate(file(schemaVersion = 1)))
    assertEquals(BackupResult.Valid(file(schemaVersion = 2)), BackupValidator.validate(file(schemaVersion = 2)))
  }

  @Test
  fun validate_wrongCurrency_isInvalid() {
    val r = invalid(BackupValidator.validate(file(currency = "USD")))

    assertEquals("currency", r.field)
  }

  @Test
  fun validate_zeroId_isInvalid() {
    val r = invalid(BackupValidator.validate(file(categories = listOf(category(id = 0)))))

    assertEquals("categories", r.field)
  }

  @Test
  fun validate_duplicateId_isInvalid() {
    val r = invalid(BackupValidator.validate(file(categories = listOf(category(1), category(1)))))

    assertEquals("categories", r.field)
  }

  @Test
  fun validate_transactionFkMismatch_isInvalid() {
    val r = invalid(BackupValidator.validate(file(transactions = listOf(transaction(categoryId = 99)))))

    assertEquals("transactions[0].categoryId", r.field)
  }

  @Test
  fun validate_recurringFkMismatch_isInvalid() {
    val r = invalid(BackupValidator.validate(file(recurringItems = listOf(recurring(categoryId = 99)))))

    assertEquals("recurringItems[0].categoryId", r.field)
  }

  @Test
  fun validate_invalidTransactionType_isInvalid() {
    val r = invalid(BackupValidator.validate(file(transactions = listOf(transaction(type = "TRANSFER")))))

    assertEquals("transactions[0].type", r.field)
  }

  @Test
  fun validate_invalidFrequency_isInvalid() {
    val r = invalid(BackupValidator.validate(file(recurringItems = listOf(recurring(frequency = "FORTNIGHTLY")))))

    assertEquals("recurringItems[0].frequency", r.field)
  }

  @Test
  fun validate_categoryNameTooLong_isInvalid() {
    val longName = "A".repeat(37)
    val r = invalid(BackupValidator.validate(file(categories = listOf(category().copy(name = longName)))))

    assertEquals("categories[0].name", r.field)
  }

  @Test
  fun validate_transactionAmountNonPositive_isInvalid() {
    val r = invalid(BackupValidator.validate(file(transactions = listOf(transaction().copy(amount = 0)))))

    assertEquals("transactions[0].amount", r.field)
  }

  @Test
  fun validate_transactionNoteTooLong_isInvalid() {
    val longNote = "A".repeat(101)
    val r = invalid(BackupValidator.validate(file(transactions = listOf(transaction().copy(note = longNote)))))

    assertEquals("transactions[0].note", r.field)
  }

  @Test
  fun validate_recurringAmountNonPositive_isInvalid() {
    val r = invalid(BackupValidator.validate(file(recurringItems = listOf(recurring().copy(amount = -100)))))

    assertEquals("recurringItems[0].amount", r.field)
  }

  @Test
  fun validate_recurringAmountZero_isInvalid() {
    val r = invalid(BackupValidator.validate(file(recurringItems = listOf(recurring().copy(amount = 0)))))

    assertEquals("recurringItems[0].amount", r.field)
  }

  @Test
  fun validate_transactionAmountNegative_isInvalid() {
    val r = invalid(BackupValidator.validate(file(transactions = listOf(transaction().copy(amount = -50)))))

    assertEquals("transactions[0].amount", r.field)
  }

  @Test
  fun validate_invalidCategoryType_isInvalid() {
    val r = invalid(BackupValidator.validate(file(categories = listOf(category().copy(type = "TRANSFER")))))

    assertEquals("categories[0].type", r.field)
  }

  @Test
  fun validate_blankCategoryName_isInvalid() {
    val r = invalid(BackupValidator.validate(file(categories = listOf(category().copy(name = "   ")))))

    assertEquals("categories[0].name", r.field)
  }

  @Test
  fun validate_transactionDateNegative_isInvalid() {
    val r = invalid(BackupValidator.validate(file(transactions = listOf(transaction().copy(date = -1L)))))

    assertEquals("transactions[0].date", r.field)
  }

  @Test
  fun validate_transactionDateTooLarge_isInvalid() {
    val r = invalid(BackupValidator.validate(file(transactions = listOf(transaction().copy(date = 730_501L)))))

    assertEquals("transactions[0].date", r.field)
  }

  @Test
  fun validate_recurringNextDueDateNegative_isInvalid() {
    val r = invalid(BackupValidator.validate(file(recurringItems = listOf(recurring().copy(nextDueDate = -1L)))))

    assertEquals("recurringItems[0].nextDueDate", r.field)
  }

  @Test
  fun validate_recurringNextDueDateTooLarge_isInvalid() {
    val r = invalid(BackupValidator.validate(file(recurringItems = listOf(recurring().copy(nextDueDate = 730_501L)))))

    assertEquals("recurringItems[0].nextDueDate", r.field)
  }
  @Test
  fun validate_debtFkMismatch_isInvalid() {
    val r = invalid(BackupValidator.validate(file(debtItems = listOf(debt(categoryId = 99)))))
    assertEquals("debtItems[0].categoryId", r.field)
  }

  @Test
  fun validate_invalidDebtType_isInvalid() {
    val r = invalid(BackupValidator.validate(file(debtItems = listOf(debt(type = "LOAN")))))
    assertEquals("debtItems[0].type", r.field)
  }

  @Test
  fun validate_invalidDebtStatus_isInvalid() {
    val r = invalid(BackupValidator.validate(file(debtItems = listOf(debt(status = "PENDING")))))
    assertEquals("debtItems[0].status", r.field)
  }

  @Test
  fun validate_debtAmountNonPositive_isInvalid() {
    val r = invalid(BackupValidator.validate(file(debtItems = listOf(debt(amount = 0)))))
    assertEquals("debtItems[0].amount", r.field)
  }

  @Test
  fun validate_debtProviderBlank_isInvalid() {
    val r = invalid(BackupValidator.validate(file(debtItems = listOf(debt(provider = "   ")))))
    assertEquals("debtItems[0].provider", r.field)
  }

  @Test
  fun validate_legacySettlementTransactionNoteUpTo215Chars_isValid() {
    val legacyNote = "[Settlement] " + "A".repeat(202)
    assertEquals(215, legacyNote.length)
    val f = file(transactions = listOf(transaction().copy(note = legacyNote)))
    assertEquals(BackupResult.Valid(f), BackupValidator.validate(f))
  }

  @Test
  fun validate_legacySettlementTransactionNoteOver215Chars_isInvalid() {
    val tooLongLegacyNote = "[Settlement] " + "A".repeat(203)
    assertEquals(216, tooLongLegacyNote.length)
    val r = invalid(BackupValidator.validate(file(transactions = listOf(transaction().copy(note = tooLongLegacyNote)))))
    assertEquals("transactions[0].note", r.field)
  }

  @Test
  fun validate_nonPrefixSettlementTransactionNoteOver100Chars_isInvalid() {
    val note = " [Settlement] " + "A".repeat(90)
    val r = invalid(BackupValidator.validate(file(transactions = listOf(transaction().copy(note = note)))))
    assertEquals("transactions[0].note", r.field)
  }

  @Test
  fun validate_debtProviderTooLong_isInvalid() {
    val r = invalid(BackupValidator.validate(file(debtItems = listOf(debt(provider = "A".repeat(101))))))
    assertEquals("debtItems[0].provider", r.field)
  }

  @Test
  fun validate_debtSettledDateOutOfRange_isInvalid() {
    val negative = invalid(
      BackupValidator.validate(file(debtItems = listOf(debt(status = "SETTLED", settledDate = -1L))))
    )
    assertEquals("debtItems[0].settledDate", negative.field)

    val tooLarge = invalid(
      BackupValidator.validate(file(debtItems = listOf(debt(status = "SETTLED", settledDate = 730_501L))))
    )
    assertEquals("debtItems[0].settledDate", tooLarge.field)
  }

  @Test
  fun validate_debtSettlementTxIdNonPositive_isInvalid() {
    val zero = invalid(
      BackupValidator.validate(file(debtItems = listOf(debt(status = "SETTLED", settledDate = 20200L, settlementTxId = 0L))))
    )
    assertEquals("debtItems[0].settlementTxId", zero.field)

    val negative = invalid(
      BackupValidator.validate(file(debtItems = listOf(debt(status = "SETTLED", settledDate = 20200L, settlementTxId = -5L))))
    )
    assertEquals("debtItems[0].settlementTxId", negative.field)
  }

  @Test
  fun validate_unpaidDebtWithSettlementMetadata_isInvalid() {
    val withDate = invalid(
      BackupValidator.validate(file(debtItems = listOf(debt(status = "UNPAID", settledDate = 20200L))))
    )
    assertEquals("debtItems[0].status", withDate.field)

    val withTxId = invalid(
      BackupValidator.validate(file(debtItems = listOf(debt(status = "UNPAID", settlementTxId = 10L))))
    )
    assertEquals("debtItems[0].status", withTxId.field)
  }

  @Test
  fun validate_settledDebtWithOrphanedSettlementTxId_isValid() {
    val f = file(
      transactions = emptyList(),
      debtItems = listOf(debt(status = "SETTLED", settledDate = 20200L, settlementTxId = 9999L))
    )
    assertEquals(BackupResult.Valid(f), BackupValidator.validate(f))
  }

  @Test
  fun validate_settledDebtWithoutSettledDate_isInvalid() {
    val r = invalid(
      BackupValidator.validate(file(debtItems = listOf(debt(status = "SETTLED", settledDate = null, settlementTxId = null))))
    )
    assertEquals("debtItems[0].settledDate", r.field)
  }

  @Test
  fun validate_settledDebtWithSettledDateAndNullSettlementTxId_isValid() {
    val f = file(
      debtItems = listOf(debt(status = "SETTLED", settledDate = 20200L, settlementTxId = null))
    )
    assertEquals(BackupResult.Valid(f), BackupValidator.validate(f))
  }
}
