package com.financetracker.app.backup

import com.financetracker.app.data.entity.Category
import com.financetracker.app.data.entity.RecurringFrequency
import com.financetracker.app.data.entity.RecurringItem
import com.financetracker.app.data.entity.Transaction
import com.financetracker.app.data.entity.TransactionType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {

  private val category = Category(
    id = 1,
    name = "Groceries",
    type = TransactionType.EXPENSE,
    color = 0xFF276A54,
    icon = "shopping_cart",
    isDefault = true
  )
  private val transaction = Transaction(
    id = 7,
    amount = 50000,
    type = TransactionType.EXPENSE,
    categoryId = 1,
    date = 20000,
    note = "weekly"
  )
  private val recurring = RecurringItem(
    id = 3,
    categoryId = 1,
    amount = 250000,
    frequency = RecurringFrequency.MONTHLY,
    nextDueDate = 20100
  )

  private fun encode(): String = BackupCodec.encode(
    appVersion = "1.0",
    currency = "IDR",
    createdAt = "2026-09-11T00:00:00Z",
    categories = listOf(category.toBackup()),
    transactions = listOf(transaction.toBackup()),
    recurringItems = listOf(recurring.toBackup())
  )

  @Test
  fun encode_includesRequiredTopLevelFields() {
    val root = Json.parseToJsonElement(encode()).jsonObject

    assertEquals(2, root["schemaVersion"]!!.jsonPrimitive.content.toInt())
    assertEquals("1.0", root["appVersion"]!!.jsonPrimitive.content)
    assertEquals("IDR", root["currency"]!!.jsonPrimitive.content)
    assertEquals("2026-09-11T00:00:00Z", root["createdAt"]!!.jsonPrimitive.content)
    assertTrue(root.containsKey("categories"))
    assertTrue(root.containsKey("transactions"))
    assertTrue(root.containsKey("recurringItems"))
    assertTrue(root.containsKey("debtItems"))
  }

  @Test
  fun decode_v1JsonWithoutDebtItems_deserializesEmptyDebtItemsList() {
    val v1Json = """{
      "schemaVersion": 1,
      "appVersion": "1.0",
      "currency": "IDR",
      "createdAt": "2026-09-11T00:00:00Z",
      "categories": [],
      "transactions": [],
      "recurringItems": []
    }"""
    val result = BackupCodec.decode(v1Json)
    assertTrue(result is BackupResult.Valid)
    val parsed = (result as BackupResult.Valid).file
    assertTrue(parsed.debtItems.isEmpty())
    assertEquals(1, parsed.schemaVersion)
  }

  @Test
  fun encode_amountIsJsonNumberNotString() {
    val tx = Json.parseToJsonElement(encode()).jsonObject["transactions"]!!.jsonArray[0].jsonObject
    val amount = tx["amount"]!!.jsonPrimitive

    assertFalse(amount.isString)
    assertEquals(50000L, amount.content.toLong())
  }

  @Test
  fun encode_enumSerializedByName() {
    val root = Json.parseToJsonElement(encode()).jsonObject
    val tx = root["transactions"]!!.jsonArray[0].jsonObject
    val rec = root["recurringItems"]!!.jsonArray[0].jsonObject

    assertEquals("EXPENSE", tx["type"]!!.jsonPrimitive.content)
    assertEquals("MONTHLY", rec["frequency"]!!.jsonPrimitive.content)
  }

  @Test
  fun encode_preservesIds() {
    val tx = Json.parseToJsonElement(encode()).jsonObject["transactions"]!!.jsonArray[0].jsonObject

    assertEquals(7L, tx["id"]!!.jsonPrimitive.content.toLong())
    assertEquals(1L, tx["categoryId"]!!.jsonPrimitive.content.toLong())
  }

  @Test
  fun encode_emptyTablesProduceEmptyArrays() {
    val out = BackupCodec.encode(
      appVersion = "1.0",
      currency = "IDR",
      createdAt = "2026-09-11T00:00:00Z",
      categories = emptyList(),
      transactions = emptyList(),
      recurringItems = emptyList()
    )
    val root = Json.parseToJsonElement(out).jsonObject

    assertTrue(root["categories"]!!.jsonArray.isEmpty())
    assertTrue(root["transactions"]!!.jsonArray.isEmpty())
    assertTrue(root["recurringItems"]!!.jsonArray.isEmpty())
  }

  private fun validJson(): String = """
    {
      "schemaVersion": 1,
      "appVersion": "1.0",
      "currency": "IDR",
      "createdAt": "2026-09-11T00:00:00Z",
      "categories": [
        { "id": 1, "name": "Groceries", "type": "EXPENSE", "color": 255, "icon": "shopping_cart", "isDefault": true }
      ],
      "transactions": [
        { "id": 7, "amount": 50000, "type": "EXPENSE", "categoryId": 1, "date": 20000, "note": "weekly" }
      ],
      "recurringItems": [
        { "id": 3, "categoryId": 1, "amount": 250000, "frequency": "MONTHLY", "nextDueDate": 20100 }
      ]
    }
  """.trimIndent()

  private fun invalid(result: BackupResult): BackupResult.Invalid {
    assertTrue("expected Invalid but was $result", result is BackupResult.Invalid)
    return result as BackupResult.Invalid
  }

  @Test
  fun decode_validJson_isValid() {
    assertTrue(BackupCodec.decode(validJson()) is BackupResult.Valid)
  }

  @Test
  fun decode_malformedJson_isInvalid() {
    invalid(BackupCodec.decode("{ not json"))
  }

  @Test
  fun decode_missingRequiredField_isInvalid() {
    val r = invalid(BackupCodec.decode(validJson().replace("\"currency\": \"IDR\",", "")))

    assertEquals("currency", r.field)
  }

  @Test
  fun decode_unknownField_isInvalid() {
    invalid(
      BackupCodec.decode(
        validJson().replace("\"schemaVersion\": 1,", "\"schemaVersion\": 1,\n  \"extra\": 1,")
      )
    )
  }

  @Test
  fun decode_amountAsString_isInvalid() {
    val r = invalid(BackupCodec.decode(validJson().replace("\"amount\": 50000", "\"amount\": \"50000\"")))

    assertTrue(r.field.contains("amount"))
  }

  @Test
  fun decode_amountAsDouble_isInvalid() {
    val r = invalid(BackupCodec.decode(validJson().replace("\"amount\": 50000", "\"amount\": 50000.0")))

    assertTrue(r.field.contains("amount"))
  }

  @Test
  fun decode_idAsString_isInvalid() {
    val r = invalid(BackupCodec.decode(validJson().replace("\"id\": 7", "\"id\": \"7\"")))

    assertTrue(r.field.contains("id"))
  }

  @Test
  fun decode_colorAsString_isInvalid() {
    val r = invalid(BackupCodec.decode(validJson().replace("\"color\": 255", "\"color\": \"255\"")))

    assertTrue(r.field.contains("color"))
  }

  @Test
  fun decode_dateAsString_isInvalid() {
    val r = invalid(BackupCodec.decode(validJson().replace("\"date\": 20000", "\"date\": \"20000\"")))

    assertTrue(r.field.contains("date"))
  }

  private fun validJsonWithDebt(debtEntry: String): String = """
    {
      "schemaVersion": 2,
      "appVersion": "1.0",
      "currency": "IDR",
      "createdAt": "2026-09-11T00:00:00Z",
      "categories": [
        { "id": 1, "name": "Groceries", "type": "EXPENSE", "color": 255, "icon": "shopping_cart", "isDefault": true }
      ],
      "transactions": [],
      "recurringItems": [],
      "debtItems": [ $debtEntry ]
    }
  """.trimIndent()

  @Test
  fun decode_debtItemWithNullSettlementFields_isValid() {
    val json = validJsonWithDebt(
      """{ "id": 1, "amount": 50000, "type": "BORROWED", "status": "UNPAID", "categoryId": 1, "provider": "Bank", "note": "loan", "dueDate": 20000, "settledDate": null, "settlementTxId": null }"""
    )
    assertTrue(BackupCodec.decode(json) is BackupResult.Valid)
  }

  @Test
  fun decode_debtItemWithIntegerSettlementFields_isValid() {
    val json = validJsonWithDebt(
      """{ "id": 1, "amount": 50000, "type": "BORROWED", "status": "SETTLED", "categoryId": 1, "provider": "Bank", "note": "loan", "dueDate": 20000, "settledDate": 20010, "settlementTxId": 7 }"""
    )
    assertTrue(BackupCodec.decode(json) is BackupResult.Valid)
  }

  @Test
  fun decode_debtItemWithNonIntegerSettledDate_isInvalid() {
    listOf("20010.0", "\"20010\"", "true").forEach { badValue ->
      val json = validJsonWithDebt(
        """{ "id": 1, "amount": 50000, "type": "BORROWED", "status": "SETTLED", "categoryId": 1, "provider": "Bank", "note": "loan", "dueDate": 20000, "settledDate": $badValue, "settlementTxId": 7 }"""
      )
      val r = invalid(BackupCodec.decode(json))
      assertEquals("debtItems[0].settledDate", r.field)
    }
  }

  @Test
  fun decode_debtItemWithNonIntegerSettlementTxId_isInvalid() {
    listOf("7.5", "\"7\"", "false").forEach { badValue ->
      val json = validJsonWithDebt(
        """{ "id": 1, "amount": 50000, "type": "BORROWED", "status": "SETTLED", "categoryId": 1, "provider": "Bank", "note": "loan", "dueDate": 20000, "settledDate": 20010, "settlementTxId": $badValue }"""
      )
      val r = invalid(BackupCodec.decode(json))
      assertEquals("debtItems[0].settlementTxId", r.field)
    }
  }

  @Test
  fun decode_errorMessagesAreIndonesian() {
    val rootArray = invalid(BackupCodec.decode("[]"))
    assertTrue(rootArray.reason.contains("JSON", ignoreCase = true))
    assertTrue(rootArray.reason.contains("objek", ignoreCase = true))

    val missing = invalid(BackupCodec.decode(validJson().replace("\"currency\": \"IDR\",", "")))
    assertEquals("Data wajib \"currency\" tidak ditemukan.", missing.reason)

    val badInt = invalid(BackupCodec.decode(validJson().replace("\"amount\": 50000", "\"amount\": \"50000\"")))
    assertEquals("Harus berupa bilangan bulat; ditemukan \"50000\".", badInt.reason)
  }
}
