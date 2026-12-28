package com.financetracker.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.financetracker.app.ui.theme.LocalFinanceColors
import com.financetracker.app.ui.theme.resolveCategoryContainer
import com.financetracker.app.ui.theme.resolveCategoryTone

val CATEGORY_ICON_KEYS: List<String> = listOf(
  "payments",
  "home",
  "shopping_cart",
  "restaurant",
  "directions_car",
  "movie",
  "bolt",
  "devices",
  "medical_services"
)

private val DEFAULT_CATEGORY_ICON: ImageVector = Icons.AutoMirrored.Filled.Label

fun iconKeyToVector(key: String): ImageVector = when (key) {
  "payments" -> Icons.Default.Payments
  "home" -> Icons.Default.Home
  "shopping_cart" -> Icons.Default.ShoppingCart
  "restaurant" -> Icons.Default.Restaurant
  "directions_car" -> Icons.Default.DirectionsCar
  "movie" -> Icons.Default.Movie
  "bolt" -> Icons.Default.Bolt
  "devices" -> Icons.Default.Devices
  "medical_services" -> Icons.Default.MedicalServices
  "category" -> DEFAULT_CATEGORY_ICON
  else -> DEFAULT_CATEGORY_ICON
}

@Composable
fun CategoryIconTile(
  iconKey: String,
  colorArgb: Long,
  containerSize: Dp = 20.dp,
  modifier: Modifier = Modifier
) {
  val isDark = LocalFinanceColors.current.isDark
  val tone = resolveCategoryTone(colorArgb, isDark)
  val container = resolveCategoryContainer(colorArgb, isDark)

  Box(
    modifier = modifier
      .size(containerSize)
      .clip(CircleShape)
      .background(container),
    contentAlignment = Alignment.Center
  ) {
    Icon(
      imageVector = iconKeyToVector(iconKey),
      contentDescription = null,
      tint = tone,
      modifier = Modifier.size(containerSize * 0.52f)
    )
  }
}

@Composable
fun CategoryIconBadge(
  iconKey: String,
  colorArgb: Long,
  size: Dp = 40.dp,
  modifier: Modifier = Modifier
) {
  CategoryIconTile(
    iconKey = iconKey,
    colorArgb = colorArgb,
    containerSize = size,
    modifier = modifier
  )
}
