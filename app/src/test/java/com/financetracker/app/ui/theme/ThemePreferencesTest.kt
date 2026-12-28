package com.financetracker.app.ui.theme

import android.content.Context
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ThemePreferencesTest {

  private lateinit var context: Context

  @Before
  fun setUp() {
    context = RuntimeEnvironment.getApplication()
    context.getSharedPreferences(ThemePreferences.PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .clear()
      .commit()
  }

  @Test
  fun defaultConfig_isSystemAndForestOlive() {
    val prefs = ThemePreferences(context)
    assertEquals(ThemeConfig(AppThemeMode.SYSTEM, AppPalette.FOREST_OLIVE), prefs.config.value)
  }

  @Test
  fun setThemeMode_and_setPalette_persistSynchronouslyAcrossInstances() {
    val first = ThemePreferences(context)
    first.setThemeMode(AppThemeMode.DARK)
    first.setPalette(AppPalette.NORDIC_COBALT)

    assertEquals(ThemeConfig(AppThemeMode.DARK, AppPalette.NORDIC_COBALT), first.config.value)

    val second = ThemePreferences(context)
    assertEquals(ThemeConfig(AppThemeMode.DARK, AppPalette.NORDIC_COBALT), second.config.value)
  }

  @Test
  fun unknownStoredValues_fallBackToDefaults() {
    context.getSharedPreferences(ThemePreferences.PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putString(ThemePreferences.KEY_THEME_MODE, "invalid_mode")
      .putString(ThemePreferences.KEY_PALETTE, "invalid_palette")
      .commit()

    val prefs = ThemePreferences(context)
    assertEquals(ThemeConfig(AppThemeMode.SYSTEM, AppPalette.FOREST_OLIVE), prefs.config.value)
  }

  @Test
  fun resolveIsDark_respectsModeAndSystemFlag() {
    assertTrue(resolveIsDark(AppThemeMode.SYSTEM, systemInDarkTheme = true))
    assertFalse(resolveIsDark(AppThemeMode.SYSTEM, systemInDarkTheme = false))
    assertFalse(resolveIsDark(AppThemeMode.LIGHT, systemInDarkTheme = true))
    assertTrue(resolveIsDark(AppThemeMode.DARK, systemInDarkTheme = false))
  }

  @Test
  fun resolveCanvasColorArgb_matchesAllFourPalettes() {
    assertEquals(
      ForestOliveLightBg.toArgb(),
      resolveCanvasColorArgb(ThemeConfig(AppThemeMode.LIGHT, AppPalette.FOREST_OLIVE), true)
    )
    assertEquals(
      ForestOliveDarkBg.toArgb(),
      resolveCanvasColorArgb(ThemeConfig(AppThemeMode.DARK, AppPalette.FOREST_OLIVE), false)
    )
    assertEquals(
      NordicCobaltLightBg.toArgb(),
      resolveCanvasColorArgb(ThemeConfig(AppThemeMode.LIGHT, AppPalette.NORDIC_COBALT), true)
    )
    assertEquals(
      NordicCobaltDarkBg.toArgb(),
      resolveCanvasColorArgb(ThemeConfig(AppThemeMode.DARK, AppPalette.NORDIC_COBALT), false)
    )
  }

  @Test
  fun resolveCategoryTone_liftsLuminanceInDarkModeWithoutMutatingLightMode() {
    val seededDarkSlate = 0xFF4F6D7AL
    val lightTone = resolveCategoryTone(seededDarkSlate, isDark = false)
    val darkTone = resolveCategoryTone(seededDarkSlate, isDark = true)

    assertEquals(seededDarkSlate.toInt(), lightTone.toArgb())
    assertTrue(darkTone.red > lightTone.red)
    assertTrue(darkTone.green > lightTone.green)
    assertTrue(darkTone.blue > lightTone.blue)
  }
}
