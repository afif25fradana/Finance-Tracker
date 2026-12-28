package com.financetracker.app.ui.components

import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class FormatTest {

  @Test
  fun epochDayToUtcMillis_and_utcMillisToEpochDay_roundTrip() {
    val testEpochDay = LocalDate.of(2026, 10, 1).toEpochDay()
    val millis = epochDayToUtcMillis(testEpochDay)
    val convertedBack = utcMillisToEpochDay(millis)

    assertEquals(testEpochDay, convertedBack)
    assertEquals(testEpochDay * 86_400_000L, millis)
  }

  @Test
  fun parseAmount_validNumericStrings_returnsLong() {
    assertEquals(50000L, parseAmount("50000"))
    assertEquals(123456789012L, parseAmount("123456789012"))
    assertEquals(100L, parseAmount("  100  "))
  }

  @Test
  fun parseAmount_invalidOrEmpty_returnsNull() {
    assertNull(parseAmount(""))
    assertNull(parseAmount("   "))
    assertNull(parseAmount("abc"))
    assertNull(parseAmount("12.34"))
    assertNull(parseAmount("12,34"))
  }

  @Test
  fun thousandsSeparatorVisualTransformation_formatsExpectedLengths() {
    val transformation = ThousandsSeparatorVisualTransformation()

    assertEquals("", transformation.filter(AnnotatedString("")).text.text)
    assertEquals("1", transformation.filter(AnnotatedString("1")).text.text)
    assertEquals("123", transformation.filter(AnnotatedString("123")).text.text)
    assertEquals("1.234", transformation.filter(AnnotatedString("1234")).text.text)
    assertEquals("1.234.567", transformation.filter(AnnotatedString("1234567")).text.text)
  }

  @Test
  fun thousandsSeparatorVisualTransformation_offsetMappingBoundariesAndMidOffsets() {
    val transformation = ThousandsSeparatorVisualTransformation()

    // 4-digit test: "1234" -> "1.234"
    val transformed4 = transformation.filter(AnnotatedString("1234"))
    val map4 = transformed4.offsetMapping

    assertEquals(0, map4.originalToTransformed(0))
    assertEquals(2, map4.originalToTransformed(1))
    assertEquals(3, map4.originalToTransformed(2))
    assertEquals(4, map4.originalToTransformed(3))
    assertEquals(5, map4.originalToTransformed(4))

    assertEquals(0, map4.transformedToOriginal(0))
    assertEquals(1, map4.transformedToOriginal(1))
    assertEquals(1, map4.transformedToOriginal(2))
    assertEquals(2, map4.transformedToOriginal(3))
    assertEquals(3, map4.transformedToOriginal(4))
    assertEquals(4, map4.transformedToOriginal(5))

    // 7-digit test: "1234567" -> "1.234.567"
    val transformed7 = transformation.filter(AnnotatedString("1234567"))
    val map7 = transformed7.offsetMapping

    assertEquals(0, map7.originalToTransformed(0))
    assertEquals(2, map7.originalToTransformed(1))
    assertEquals(4, map7.originalToTransformed(3))
    assertEquals(6, map7.originalToTransformed(4))
    assertEquals(9, map7.originalToTransformed(7))

    assertEquals(0, map7.transformedToOriginal(0))
    assertEquals(1, map7.transformedToOriginal(1))
    assertEquals(1, map7.transformedToOriginal(2))
    assertEquals(4, map7.transformedToOriginal(6))
    assertEquals(7, map7.transformedToOriginal(9))

    val emptyTransformed = transformation.filter(AnnotatedString(""))
    val emptyMap = emptyTransformed.offsetMapping
    assertEquals(0, emptyMap.originalToTransformed(0))
    assertEquals(0, emptyMap.transformedToOriginal(0))
  }

  @Test
  fun indonesianDateFormatters_formatDisplayMonthAndShortMonth() {
    val dec18 = LocalDate.of(2026, 12, 18).toEpochDay()
    val aug5 = LocalDate.of(2026, 8, 5).toEpochDay()

    assertEquals("18 Des 2026", epochDayToDisplay(dec18))
    assertEquals("Desember 2026", epochDayToMonthLabel(dec18))
    assertEquals("Des", epochDayToShortMonth(dec18))

    assertEquals("5 Agu 2026", epochDayToDisplay(aug5))
    assertEquals("Agustus 2026", epochDayToMonthLabel(aug5))
    assertEquals("Agu", epochDayToShortMonth(aug5))
  }

  @Test
  fun formatRupiah_and_formatRupiahCompact_coverAllScales() {
    assertEquals("Rp0", formatRupiah(0L))
    assertEquals("Rp1.250.000", formatRupiah(1_250_000L))
    assertEquals("-Rp50.000", formatRupiah(-50_000L))

    assertEquals("0", formatRupiahCompact(0L))
    assertEquals("750", formatRupiahCompact(750L))
    assertEquals("500rb", formatRupiahCompact(500_000L))
    assertEquals("12,5rb", formatRupiahCompact(12_500L))
    assertEquals("1jt", formatRupiahCompact(1_000_000L))
    assertEquals("1,5jt", formatRupiahCompact(1_500_000L))
    assertEquals("-2,3jt", formatRupiahCompact(-2_300_000L))
    assertEquals("1,2M", formatRupiahCompact(1_200_000_000L))
  }
}
