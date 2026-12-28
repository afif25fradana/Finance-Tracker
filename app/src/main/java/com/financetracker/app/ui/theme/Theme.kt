package com.financetracker.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import com.patrykandpatrick.vico.compose.common.ProvideVicoTheme
import com.patrykandpatrick.vico.compose.common.VicoTheme

@Composable
fun FinanceTrackerTheme(
  themeConfig: ThemeConfig = ThemeConfig(),
  content: @Composable () -> Unit
) {
  val isDark = resolveIsDark(themeConfig.mode, isSystemInDarkTheme())

  val colorScheme = when (themeConfig.palette) {
    AppPalette.FOREST_OLIVE ->
      if (isDark) ForestOliveDarkColorScheme else ForestOliveLightColorScheme
    AppPalette.NORDIC_COBALT ->
      if (isDark) NordicCobaltDarkColorScheme else NordicCobaltLightColorScheme
  }

  val financeColors = when (themeConfig.palette) {
    AppPalette.FOREST_OLIVE ->
      if (isDark) ForestOliveDarkFinanceColors else ForestOliveLightFinanceColors
    AppPalette.NORDIC_COBALT ->
      if (isDark) NordicCobaltDarkFinanceColors else NordicCobaltLightFinanceColors
  }

  val vicoTheme = remember(isDark, themeConfig.palette) {
    VicoTheme(
      candlestickCartesianLayerColors = VicoTheme.CandlestickCartesianLayerColors(
        bullish = financeColors.income,
        neutral = colorScheme.onSurfaceVariant,
        bearish = financeColors.expense
      ),
      columnCartesianLayerColors = listOf(financeColors.income, financeColors.expense),
      lineCartesianLayerColors = listOf(financeColors.expense, financeColors.income),
      pieChartColors = listOf(
        financeColors.income,
        financeColors.expense,
        colorScheme.primary
      ),
      lineColor = financeColors.divider,
      textColor = colorScheme.onSurfaceVariant
    )
  }

  CompositionLocalProvider(LocalFinanceColors provides financeColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = Typography
    ) {
      ProvideVicoTheme(theme = vicoTheme, content = content)
    }
  }
}
