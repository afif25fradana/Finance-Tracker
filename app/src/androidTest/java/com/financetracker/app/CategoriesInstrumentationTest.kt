package com.financetracker.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CategoriesInstrumentationTest {

  @get:Rule
  val composeTestRule = createAndroidComposeRule<MainActivity>()

  private val expectedDefaultCategories = listOf(
    "Belanja Harian",
    "Hiburan",
    "Kesehatan",
    "Makan & Minum",
    "Tagihan & Utilitas",
    "Teknologi & Langganan",
    "Tempat Tinggal",
    "Transportasi",
    "Gaji & Pendapatan"
  )

  @Test
  fun categoriesScreen_displaysDefaultCategoriesAndPersistsNewCategory() {
    composeTestRule.onNodeWithTag("nav_categories").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("nav_categories").assertIsSelected()
    composeTestRule.activityRule.scenario.onActivity {
      assertTrue(it.navController?.currentBackStackEntry?.destination?.hasRoute<CategoriesRoute>() == true)
    }

    expectedDefaultCategories.forEach { name ->
      composeTestRule.onNodeWithText(name).performScrollTo().assertIsDisplayed()
    }

    composeTestRule.onNodeWithText("Tambah").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Kategori baru").assertIsDisplayed()

    composeTestRule.onNode(hasSetTextAction()).performTextInput("Konsultasi Freelance")
    composeTestRule.waitForIdle()

    composeTestRule.onNode(hasText("Pemasukan") and hasClickAction()).performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Simpan").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Konsultasi Freelance").performScrollTo().assertIsDisplayed()
  }
}
