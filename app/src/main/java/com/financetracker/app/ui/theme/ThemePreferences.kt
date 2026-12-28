package com.financetracker.app.ui.theme

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppThemeMode(val storageValue: String) {
  SYSTEM("system"),
  LIGHT("light"),
  DARK("dark");

  companion object {
    fun fromStorage(value: String?): AppThemeMode =
      entries.firstOrNull { it.storageValue == value } ?: SYSTEM
  }
}

enum class AppPalette(val storageValue: String) {
  FOREST_OLIVE("forest_olive"),
  NORDIC_COBALT("nordic_cobalt");

  companion object {
    fun fromStorage(value: String?): AppPalette =
      entries.firstOrNull { it.storageValue == value } ?: FOREST_OLIVE
  }
}

@Immutable
data class ThemeConfig(
  val mode: AppThemeMode = AppThemeMode.SYSTEM,
  val palette: AppPalette = AppPalette.FOREST_OLIVE
)

fun resolveIsDark(mode: AppThemeMode, systemInDarkTheme: Boolean): Boolean = when (mode) {
  AppThemeMode.SYSTEM -> systemInDarkTheme
  AppThemeMode.LIGHT -> false
  AppThemeMode.DARK -> true
}

fun resolveCanvasColorArgb(config: ThemeConfig, systemInDarkTheme: Boolean): Int {
  val isDark = resolveIsDark(config.mode, systemInDarkTheme)
  val canvas = when (config.palette) {
    AppPalette.FOREST_OLIVE -> if (isDark) ForestOliveDarkBg else ForestOliveLightBg
    AppPalette.NORDIC_COBALT -> if (isDark) NordicCobaltDarkBg else NordicCobaltLightBg
  }
  return canvas.toArgb()
}

class ThemePreferences(context: Context) {
  private val prefs: SharedPreferences =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _config = MutableStateFlow(readConfig())
  val config: StateFlow<ThemeConfig> = _config.asStateFlow()

  private fun readConfig(): ThemeConfig = ThemeConfig(
    mode = AppThemeMode.fromStorage(prefs.getString(KEY_THEME_MODE, null)),
    palette = AppPalette.fromStorage(prefs.getString(KEY_PALETTE, null))
  )

  fun setThemeMode(mode: AppThemeMode) {
    prefs.edit().putString(KEY_THEME_MODE, mode.storageValue).apply()
    _config.value = _config.value.copy(mode = mode)
  }

  fun setPalette(palette: AppPalette) {
    prefs.edit().putString(KEY_PALETTE, palette.storageValue).apply()
    _config.value = _config.value.copy(palette = palette)
  }

  companion object {
    const val PREFS_NAME = "finance_track_theme"
    const val KEY_THEME_MODE = "theme_mode"
    const val KEY_PALETTE = "palette"
  }
}
