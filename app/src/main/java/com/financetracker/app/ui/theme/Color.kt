package com.financetracker.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

// ==================== FOREST OLIVE (DEFAULT) ====================
val ForestOliveLightBg = Color(0xFFF7F7F2)
val ForestOliveLightSurface = Color(0xFFFFFFFF)
val ForestOliveLightSurfaceContainer = Color(0xFFECECE2)
val ForestOliveLightSurfaceContainerHigh = Color(0xFFE2E2D6)
val ForestOliveLightOnBg = Color(0xFF1B1D17)
val ForestOliveLightOnSurfaceVariant = Color(0xFF64685B)
val ForestOliveLightPrimary = Color(0xFF3B5B2A)
val ForestOliveLightOnPrimary = Color(0xFFFFFFFF)
val ForestOliveLightPrimaryContainer = Color(0xFFD0E3C6)
val ForestOliveLightOnPrimaryContainer = Color(0xFF233A17)
val ForestOliveLightCash = Color(0xFFE6EFE0)
val ForestOliveLightOnCash = Color(0xFF233A17)
val ForestOliveLightPaylater = Color(0xFFFBF0DD)
val ForestOliveLightOnPaylater = Color(0xFF91540B)
val ForestOliveLightReceivable = Color(0xFFE8EEF5)
val ForestOliveLightOnReceivable = Color(0xFF2A5073)
val ForestOliveLightIncome = Color(0xFF2D6B3F)
val ForestOliveLightExpense = Color(0xFFB83E2E)
val ForestOliveLightExpenseSoft = Color(0xFFFBEAE7)
val ForestOliveLightInverseSurface = Color(0xFF252820)
val ForestOliveLightInverseOnSurface = Color(0xFFF7F7F2)
val ForestOliveLightInversePrimary = Color(0xFFA5CF8B)

val ForestOliveDarkBg = Color(0xFF121410)
val ForestOliveDarkSurface = Color(0xFF1A1D17)
val ForestOliveDarkSurfaceContainer = Color(0xFF23271F)
val ForestOliveDarkSurfaceContainerHigh = Color(0xFF2C3227)
val ForestOliveDarkOnBg = Color(0xFFE9ECE4)
val ForestOliveDarkOnSurfaceVariant = Color(0xFF9CA293)
val ForestOliveDarkPrimary = Color(0xFFA5CF8B)
val ForestOliveDarkOnPrimary = Color(0xFF19320C)
val ForestOliveDarkPrimaryContainer = Color(0xFF2D4224)
val ForestOliveDarkOnPrimaryContainer = Color(0xFFD0E3C6)
val ForestOliveDarkCash = Color(0xFF1E2B19)
val ForestOliveDarkOnCash = Color(0xFFDFEFD5)
val ForestOliveDarkPaylater = Color(0xFF2E2413)
val ForestOliveDarkOnPaylater = Color(0xFFF0BF73)
val ForestOliveDarkReceivable = Color(0xFF172533)
val ForestOliveDarkOnReceivable = Color(0xFF96C1EA)
val ForestOliveDarkIncome = Color(0xFF82D496)
val ForestOliveDarkExpense = Color(0xFFF28E82)
val ForestOliveDarkExpenseSoft = ForestOliveDarkExpense.copy(alpha = 0.16f)
val ForestOliveDarkInverseSurface = Color(0xFFE9ECE4)
val ForestOliveDarkInverseOnSurface = Color(0xFF121410)
val ForestOliveDarkInversePrimary = Color(0xFF3B5B2A)

// ==================== NORDIC COBALT ====================
val NordicCobaltLightBg = Color(0xFFF5F7FA)
val NordicCobaltLightSurface = Color(0xFFFFFFFF)
val NordicCobaltLightSurfaceContainer = Color(0xFFE9EEF5)
val NordicCobaltLightSurfaceContainerHigh = Color(0xFFDEE5F0)
val NordicCobaltLightOnBg = Color(0xFF141923)
val NordicCobaltLightOnSurfaceVariant = Color(0xFF5C677A)
val NordicCobaltLightPrimary = Color(0xFF1E4E8C)
val NordicCobaltLightOnPrimary = Color(0xFFFFFFFF)
val NordicCobaltLightPrimaryContainer = Color(0xFFCFE0F7)
val NordicCobaltLightOnPrimaryContainer = Color(0xFF10325E)
val NordicCobaltLightCash = Color(0xFFE3ECF9)
val NordicCobaltLightOnCash = Color(0xFF10325E)
val NordicCobaltLightPaylater = Color(0xFFFDECE6)
val NordicCobaltLightOnPaylater = Color(0xFFA83B1C)
val NordicCobaltLightReceivable = Color(0xFFE5F3EF)
val NordicCobaltLightOnReceivable = Color(0xFF136154)
val NordicCobaltLightIncome = Color(0xFF12735B)
val NordicCobaltLightExpense = Color(0xFFC43C4A)
val NordicCobaltLightExpenseSoft = Color(0xFFFCE9EC)
val NordicCobaltLightInverseSurface = Color(0xFF1D2430)
val NordicCobaltLightInverseOnSurface = Color(0xFFF5F7FA)
val NordicCobaltLightInversePrimary = Color(0xFF89B8F7)

val NordicCobaltDarkBg = Color(0xFF0D1117)
val NordicCobaltDarkSurface = Color(0xFF151B24)
val NordicCobaltDarkSurfaceContainer = Color(0xFF1D2532)
val NordicCobaltDarkSurfaceContainerHigh = Color(0xFF252F40)
val NordicCobaltDarkOnBg = Color(0xFFE6ECF5)
val NordicCobaltDarkOnSurfaceVariant = Color(0xFF909DB2)
val NordicCobaltDarkPrimary = Color(0xFF89B8F7)
val NordicCobaltDarkOnPrimary = Color(0xFF06274F)
val NordicCobaltDarkPrimaryContainer = Color(0xFF1C3759)
val NordicCobaltDarkOnPrimaryContainer = Color(0xFFCFE0F7)
val NordicCobaltDarkCash = Color(0xFF15253B)
val NordicCobaltDarkOnCash = Color(0xFFD7E7FC)
val NordicCobaltDarkPaylater = Color(0xFF301D18)
val NordicCobaltDarkOnPaylater = Color(0xFFF5A48B)
val NordicCobaltDarkReceivable = Color(0xFF122A26)
val NordicCobaltDarkOnReceivable = Color(0xFF6CD4BF)
val NordicCobaltDarkIncome = Color(0xFF5FD4B3)
val NordicCobaltDarkExpense = Color(0xFFF38B96)
val NordicCobaltDarkExpenseSoft = NordicCobaltDarkExpense.copy(alpha = 0.16f)
val NordicCobaltDarkInverseSurface = Color(0xFFE6ECF5)
val NordicCobaltDarkInverseOnSurface = Color(0xFF0D1117)
val NordicCobaltDarkInversePrimary = Color(0xFF1E4E8C)

@Immutable
data class FinanceColors(
  val cashContainer: Color,
  val onCashContainer: Color,
  val cashDivider: Color,
  val paylaterContainer: Color,
  val onPaylaterContainer: Color,
  val paylaterRing: Color,
  val receivableContainer: Color,
  val onReceivableContainer: Color,
  val receivableRing: Color,
  val income: Color,
  val expense: Color,
  val expenseSoft: Color,
  val divider: Color,
  val cardOutline: Color,
  val chartHighlight: Color,
  val isDark: Boolean
)

val ForestOliveLightFinanceColors = FinanceColors(
  cashContainer = ForestOliveLightCash,
  onCashContainer = ForestOliveLightOnCash,
  cashDivider = ForestOliveLightOnCash.copy(alpha = 0.15f),
  paylaterContainer = ForestOliveLightPaylater,
  onPaylaterContainer = ForestOliveLightOnPaylater,
  paylaterRing = ForestOliveLightOnPaylater.copy(alpha = 0.24f),
  receivableContainer = ForestOliveLightReceivable,
  onReceivableContainer = ForestOliveLightOnReceivable,
  receivableRing = ForestOliveLightOnReceivable.copy(alpha = 0.24f),
  income = ForestOliveLightIncome,
  expense = ForestOliveLightExpense,
  expenseSoft = ForestOliveLightExpenseSoft,
  divider = ForestOliveLightOnBg.copy(alpha = 0.09f),
  cardOutline = ForestOliveLightOnBg.copy(alpha = 0.06f),
  chartHighlight = ForestOliveLightPrimary.copy(alpha = 0.08f),
  isDark = false
)

val ForestOliveDarkFinanceColors = FinanceColors(
  cashContainer = ForestOliveDarkCash,
  onCashContainer = ForestOliveDarkOnCash,
  cashDivider = ForestOliveDarkOnCash.copy(alpha = 0.16f),
  paylaterContainer = ForestOliveDarkPaylater,
  onPaylaterContainer = ForestOliveDarkOnPaylater,
  paylaterRing = ForestOliveDarkOnPaylater.copy(alpha = 0.34f),
  receivableContainer = ForestOliveDarkReceivable,
  onReceivableContainer = ForestOliveDarkOnReceivable,
  receivableRing = ForestOliveDarkOnReceivable.copy(alpha = 0.34f),
  income = ForestOliveDarkIncome,
  expense = ForestOliveDarkExpense,
  expenseSoft = ForestOliveDarkExpenseSoft,
  divider = ForestOliveDarkOnBg.copy(alpha = 0.10f),
  cardOutline = ForestOliveDarkOnBg.copy(alpha = 0.07f),
  chartHighlight = ForestOliveDarkPrimary.copy(alpha = 0.12f),
  isDark = true
)

val NordicCobaltLightFinanceColors = FinanceColors(
  cashContainer = NordicCobaltLightCash,
  onCashContainer = NordicCobaltLightOnCash,
  cashDivider = NordicCobaltLightOnCash.copy(alpha = 0.15f),
  paylaterContainer = NordicCobaltLightPaylater,
  onPaylaterContainer = NordicCobaltLightOnPaylater,
  paylaterRing = NordicCobaltLightOnPaylater.copy(alpha = 0.24f),
  receivableContainer = NordicCobaltLightReceivable,
  onReceivableContainer = NordicCobaltLightOnReceivable,
  receivableRing = NordicCobaltLightOnReceivable.copy(alpha = 0.24f),
  income = NordicCobaltLightIncome,
  expense = NordicCobaltLightExpense,
  expenseSoft = NordicCobaltLightExpenseSoft,
  divider = NordicCobaltLightOnBg.copy(alpha = 0.09f),
  cardOutline = NordicCobaltLightOnBg.copy(alpha = 0.06f),
  chartHighlight = NordicCobaltLightPrimary.copy(alpha = 0.08f),
  isDark = false
)

val NordicCobaltDarkFinanceColors = FinanceColors(
  cashContainer = NordicCobaltDarkCash,
  onCashContainer = NordicCobaltDarkOnCash,
  cashDivider = NordicCobaltDarkOnCash.copy(alpha = 0.16f),
  paylaterContainer = NordicCobaltDarkPaylater,
  onPaylaterContainer = NordicCobaltDarkOnPaylater,
  paylaterRing = NordicCobaltDarkOnPaylater.copy(alpha = 0.34f),
  receivableContainer = NordicCobaltDarkReceivable,
  onReceivableContainer = NordicCobaltDarkOnReceivable,
  receivableRing = NordicCobaltDarkOnReceivable.copy(alpha = 0.34f),
  income = NordicCobaltDarkIncome,
  expense = NordicCobaltDarkExpense,
  expenseSoft = NordicCobaltDarkExpenseSoft,
  divider = NordicCobaltDarkOnBg.copy(alpha = 0.10f),
  cardOutline = NordicCobaltDarkOnBg.copy(alpha = 0.07f),
  chartHighlight = NordicCobaltDarkPrimary.copy(alpha = 0.12f),
  isDark = true
)

val LocalFinanceColors = staticCompositionLocalOf { ForestOliveLightFinanceColors }

internal val ForestOliveLightColorScheme: ColorScheme = lightColorScheme(
  primary = ForestOliveLightPrimary,
  onPrimary = ForestOliveLightOnPrimary,
  primaryContainer = ForestOliveLightPrimaryContainer,
  onPrimaryContainer = ForestOliveLightOnPrimaryContainer,
  secondary = ForestOliveLightOnReceivable,
  onSecondary = Color.White,
  secondaryContainer = ForestOliveLightReceivable,
  onSecondaryContainer = ForestOliveLightOnReceivable,
  tertiary = ForestOliveLightOnPaylater,
  onTertiary = Color.White,
  tertiaryContainer = ForestOliveLightPaylater,
  onTertiaryContainer = ForestOliveLightOnPaylater,
  error = ForestOliveLightExpense,
  onError = Color.White,
  errorContainer = ForestOliveLightExpenseSoft,
  onErrorContainer = ForestOliveLightExpense,
  background = ForestOliveLightBg,
  onBackground = ForestOliveLightOnBg,
  surface = ForestOliveLightSurface,
  onSurface = ForestOliveLightOnBg,
  surfaceVariant = ForestOliveLightSurfaceContainer,
  onSurfaceVariant = ForestOliveLightOnSurfaceVariant,
  surfaceContainerLowest = ForestOliveLightSurface,
  surfaceContainerLow = ForestOliveLightBg,
  surfaceContainer = ForestOliveLightSurfaceContainer,
  surfaceContainerHigh = ForestOliveLightSurfaceContainerHigh,
  surfaceContainerHighest = ForestOliveLightSurfaceContainerHigh,
  outline = ForestOliveLightOnBg.copy(alpha = 0.16f),
  outlineVariant = ForestOliveLightOnBg.copy(alpha = 0.11f),
  inverseSurface = ForestOliveLightInverseSurface,
  inverseOnSurface = ForestOliveLightInverseOnSurface,
  inversePrimary = ForestOliveLightInversePrimary
)

internal val ForestOliveDarkColorScheme: ColorScheme = darkColorScheme(
  primary = ForestOliveDarkPrimary,
  onPrimary = ForestOliveDarkOnPrimary,
  primaryContainer = ForestOliveDarkPrimaryContainer,
  onPrimaryContainer = ForestOliveDarkOnPrimaryContainer,
  secondary = ForestOliveDarkOnReceivable,
  onSecondary = ForestOliveDarkReceivable,
  secondaryContainer = ForestOliveDarkReceivable,
  onSecondaryContainer = ForestOliveDarkOnReceivable,
  tertiary = ForestOliveDarkOnPaylater,
  onTertiary = ForestOliveDarkPaylater,
  tertiaryContainer = ForestOliveDarkPaylater,
  onTertiaryContainer = ForestOliveDarkOnPaylater,
  error = ForestOliveDarkExpense,
  onError = ForestOliveDarkBg,
  errorContainer = ForestOliveDarkExpenseSoft,
  onErrorContainer = ForestOliveDarkExpense,
  background = ForestOliveDarkBg,
  onBackground = ForestOliveDarkOnBg,
  surface = ForestOliveDarkSurface,
  onSurface = ForestOliveDarkOnBg,
  surfaceVariant = ForestOliveDarkSurfaceContainer,
  onSurfaceVariant = ForestOliveDarkOnSurfaceVariant,
  surfaceContainerLowest = ForestOliveDarkBg,
  surfaceContainerLow = ForestOliveDarkSurface,
  surfaceContainer = ForestOliveDarkSurfaceContainer,
  surfaceContainerHigh = ForestOliveDarkSurfaceContainerHigh,
  surfaceContainerHighest = ForestOliveDarkSurfaceContainerHigh,
  outline = ForestOliveDarkOnBg.copy(alpha = 0.18f),
  outlineVariant = ForestOliveDarkOnBg.copy(alpha = 0.12f),
  inverseSurface = ForestOliveDarkInverseSurface,
  inverseOnSurface = ForestOliveDarkInverseOnSurface,
  inversePrimary = ForestOliveDarkInversePrimary
)

internal val NordicCobaltLightColorScheme: ColorScheme = lightColorScheme(
  primary = NordicCobaltLightPrimary,
  onPrimary = NordicCobaltLightOnPrimary,
  primaryContainer = NordicCobaltLightPrimaryContainer,
  onPrimaryContainer = NordicCobaltLightOnPrimaryContainer,
  secondary = NordicCobaltLightOnReceivable,
  onSecondary = Color.White,
  secondaryContainer = NordicCobaltLightReceivable,
  onSecondaryContainer = NordicCobaltLightOnReceivable,
  tertiary = NordicCobaltLightOnPaylater,
  onTertiary = Color.White,
  tertiaryContainer = NordicCobaltLightPaylater,
  onTertiaryContainer = NordicCobaltLightOnPaylater,
  error = NordicCobaltLightExpense,
  onError = Color.White,
  errorContainer = NordicCobaltLightExpenseSoft,
  onErrorContainer = NordicCobaltLightExpense,
  background = NordicCobaltLightBg,
  onBackground = NordicCobaltLightOnBg,
  surface = NordicCobaltLightSurface,
  onSurface = NordicCobaltLightOnBg,
  surfaceVariant = NordicCobaltLightSurfaceContainer,
  onSurfaceVariant = NordicCobaltLightOnSurfaceVariant,
  surfaceContainerLowest = NordicCobaltLightSurface,
  surfaceContainerLow = NordicCobaltLightBg,
  surfaceContainer = NordicCobaltLightSurfaceContainer,
  surfaceContainerHigh = NordicCobaltLightSurfaceContainerHigh,
  surfaceContainerHighest = NordicCobaltLightSurfaceContainerHigh,
  outline = NordicCobaltLightOnBg.copy(alpha = 0.16f),
  outlineVariant = NordicCobaltLightOnBg.copy(alpha = 0.11f),
  inverseSurface = NordicCobaltLightInverseSurface,
  inverseOnSurface = NordicCobaltLightInverseOnSurface,
  inversePrimary = NordicCobaltLightInversePrimary
)

internal val NordicCobaltDarkColorScheme: ColorScheme = darkColorScheme(
  primary = NordicCobaltDarkPrimary,
  onPrimary = NordicCobaltDarkOnPrimary,
  primaryContainer = NordicCobaltDarkPrimaryContainer,
  onPrimaryContainer = NordicCobaltDarkOnPrimaryContainer,
  secondary = NordicCobaltDarkOnReceivable,
  onSecondary = NordicCobaltDarkReceivable,
  secondaryContainer = NordicCobaltDarkReceivable,
  onSecondaryContainer = NordicCobaltDarkOnReceivable,
  tertiary = NordicCobaltDarkOnPaylater,
  onTertiary = NordicCobaltDarkPaylater,
  tertiaryContainer = NordicCobaltDarkPaylater,
  onTertiaryContainer = NordicCobaltDarkOnPaylater,
  error = NordicCobaltDarkExpense,
  onError = NordicCobaltDarkBg,
  errorContainer = NordicCobaltDarkExpenseSoft,
  onErrorContainer = NordicCobaltDarkExpense,
  background = NordicCobaltDarkBg,
  onBackground = NordicCobaltDarkOnBg,
  surface = NordicCobaltDarkSurface,
  onSurface = NordicCobaltDarkOnBg,
  surfaceVariant = NordicCobaltDarkSurfaceContainer,
  onSurfaceVariant = NordicCobaltDarkOnSurfaceVariant,
  surfaceContainerLowest = NordicCobaltDarkBg,
  surfaceContainerLow = NordicCobaltDarkSurface,
  surfaceContainer = NordicCobaltDarkSurfaceContainer,
  surfaceContainerHigh = NordicCobaltDarkSurfaceContainerHigh,
  surfaceContainerHighest = NordicCobaltDarkSurfaceContainerHigh,
  outline = NordicCobaltDarkOnBg.copy(alpha = 0.18f),
  outlineVariant = NordicCobaltDarkOnBg.copy(alpha = 0.12f),
  inverseSurface = NordicCobaltDarkInverseSurface,
  inverseOnSurface = NordicCobaltDarkInverseOnSurface,
  inversePrimary = NordicCobaltDarkInversePrimary
)

/**
 * ADR-0011-safe tonal lift for seeded category hues: in Dark mode, lifts dark category hues
 * 44% toward white so icons and bars remain legible on dark surfaces without altering Room data.
 */
fun resolveCategoryTone(colorArgb: Long, isDark: Boolean): Color {
  val base = Color(colorArgb)
  return if (isDark) lerp(base, Color.White, 0.44f) else base
}

fun resolveCategoryContainer(colorArgb: Long, isDark: Boolean): Color {
  val tone = resolveCategoryTone(colorArgb, isDark)
  return tone.copy(alpha = if (isDark) 0.17f else 0.13f)
}
