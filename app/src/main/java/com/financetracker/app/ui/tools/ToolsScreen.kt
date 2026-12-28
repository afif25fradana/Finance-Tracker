package com.financetracker.app.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.financetracker.app.ui.theme.AppPalette
import com.financetracker.app.ui.theme.AppThemeMode
import com.financetracker.app.ui.theme.ForestOliveLightCash
import com.financetracker.app.ui.theme.ForestOliveLightPrimary
import com.financetracker.app.ui.theme.LocalFinanceColors
import com.financetracker.app.ui.theme.NordicCobaltLightCash
import com.financetracker.app.ui.theme.NordicCobaltLightPrimary
import com.financetracker.app.ui.theme.ThemeConfig

@Composable
fun ToolsScreen(
  themeConfig: ThemeConfig,
  onThemeModeChange: (AppThemeMode) -> Unit,
  onPaletteChange: (AppPalette) -> Unit,
  onManageReminders: () -> Unit,
  onExport: () -> Unit,
  onBackupRestore: () -> Unit,
  modifier: Modifier = Modifier
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(colorScheme.background)
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 12.dp)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 40.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = "Alat",
        style = MaterialTheme.typography.headlineMedium,
        color = colorScheme.onBackground
      )
      Text(
        text = "Perangkat lokal",
        style = MaterialTheme.typography.labelMedium,
        color = colorScheme.onSurfaceVariant
      )
    }

    Spacer(modifier = Modifier.height(18.dp))

    Text(
      text = "Tema",
      style = MaterialTheme.typography.titleMedium,
      color = colorScheme.onBackground
    )
    Spacer(modifier = Modifier.height(8.dp))
    ThemeModeSegmentedControl(
      selectedMode = themeConfig.mode,
      onSelect = onThemeModeChange
    )

    Spacer(modifier = Modifier.height(20.dp))

    Text(
      text = "Palet",
      style = MaterialTheme.typography.titleMedium,
      color = colorScheme.onBackground
    )
    Spacer(modifier = Modifier.height(8.dp))
    PaletteSelectorRow(
      selectedPalette = themeConfig.palette,
      onSelect = onPaletteChange
    )

    Spacer(modifier = Modifier.height(24.dp))
    HorizontalDivider(color = financeColors.divider, thickness = 1.dp)
    Spacer(modifier = Modifier.height(16.dp))

    Text(
      text = "Pengelolaan data",
      style = MaterialTheme.typography.titleMedium,
      color = colorScheme.onBackground
    )
    Spacer(modifier = Modifier.height(6.dp))

    ToolHubRow(
      icon = Icons.Outlined.Notifications,
      iconContainer = financeColors.paylaterContainer,
      iconTint = financeColors.onPaylaterContainer,
      title = "Pengingat",
      subtitle = "Pengingat lokal pukul 09.00 untuk tagihan rutin",
      onClick = onManageReminders,
      testTag = "tool_reminders"
    )
    HorizontalDivider(
      modifier = Modifier.padding(start = 52.dp),
      color = financeColors.divider,
      thickness = 1.dp
    )
    ToolHubRow(
      icon = Icons.Outlined.Download,
      iconContainer = colorScheme.primaryContainer,
      iconTint = colorScheme.onPrimaryContainer,
      title = "Ekspor data",
      subtitle = "Simpan transaksi sebagai CSV atau JSON",
      onClick = onExport,
      testTag = "tool_export"
    )
    HorizontalDivider(
      modifier = Modifier.padding(start = 52.dp),
      color = financeColors.divider,
      thickness = 1.dp
    )
    ToolHubRow(
      icon = Icons.Outlined.Backup,
      iconContainer = financeColors.receivableContainer,
      iconTint = financeColors.onReceivableContainer,
      title = "Cadangkan & pulihkan",
      subtitle = "Arsip JSON v2 untuk seluruh tabel lokal",
      onClick = onBackupRestore,
      testTag = "tool_backup"
    )

    Spacer(modifier = Modifier.height(20.dp))

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .background(colorScheme.surfaceContainer)
        .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
      Text(
        text = "Semua catatan tersimpan di penyimpanan SQLite lokal perangkat ini. Tidak memerlukan akun atau sinkronisasi cloud.",
        style = MaterialTheme.typography.bodySmall,
        color = colorScheme.onSurfaceVariant
      )
    }

    Spacer(modifier = Modifier.height(16.dp))
  }
}

@Composable
private fun ThemeModeSegmentedControl(
  selectedMode: AppThemeMode,
  onSelect: (AppThemeMode) -> Unit
) {
  val colorScheme = MaterialTheme.colorScheme
  val options = listOf(
    Triple(AppThemeMode.SYSTEM, "Sistem", "theme_mode_system"),
    Triple(AppThemeMode.LIGHT, "Terang", "theme_mode_light"),
    Triple(AppThemeMode.DARK, "Gelap", "theme_mode_dark")
  )

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(999.dp))
      .background(colorScheme.surfaceContainer)
      .padding(4.dp)
      .selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    options.forEach { (mode, label, tag) ->
      val selected = mode == selectedMode
      Box(
        modifier = Modifier
          .weight(1f)
          .heightIn(min = 44.dp)
          .clip(RoundedCornerShape(999.dp))
          .background(if (selected) colorScheme.surface else Color.Transparent)
          .selectable(
            selected = selected,
            role = Role.RadioButton,
            onClick = { onSelect(mode) }
          )
          .testTag(tag),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = label,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
          color = if (selected) colorScheme.onSurface else colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
  }
}

@Composable
private fun PaletteSelectorRow(
  selectedPalette: AppPalette,
  onSelect: (AppPalette) -> Unit
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    PaletteOptionChip(
      label = "Forest Olive",
      primarySwatch = ForestOliveLightPrimary,
      tintSwatch = ForestOliveLightCash,
      selected = selectedPalette == AppPalette.FOREST_OLIVE,
      onClick = { onSelect(AppPalette.FOREST_OLIVE) },
      testTag = "palette_forest_olive",
      modifier = Modifier.weight(1f)
    )
    PaletteOptionChip(
      label = "Nordic Cobalt",
      primarySwatch = NordicCobaltLightPrimary,
      tintSwatch = NordicCobaltLightCash,
      selected = selectedPalette == AppPalette.NORDIC_COBALT,
      onClick = { onSelect(AppPalette.NORDIC_COBALT) },
      testTag = "palette_nordic_cobalt",
      modifier = Modifier.weight(1f)
    )
  }
}

@Composable
private fun PaletteOptionChip(
  label: String,
  primarySwatch: Color,
  tintSwatch: Color,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current
  val shape = RoundedCornerShape(18.dp)

  Row(
    modifier = modifier
      .heightIn(min = 52.dp)
      .clip(shape)
      .background(if (selected) colorScheme.primaryContainer else colorScheme.surfaceContainer)
      .border(
        width = if (selected) 1.5.dp else 1.dp,
        color = if (selected) colorScheme.primary else financeColors.cardOutline,
        shape = shape
      )
      .selectable(
        selected = selected,
        role = Role.RadioButton,
        onClick = onClick
      )
      .padding(horizontal = 12.dp, vertical = 10.dp)
      .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      Box(
        modifier = Modifier
          .size(16.dp)
          .clip(CircleShape)
          .background(primarySwatch)
          .border(1.dp, colorScheme.onSurface.copy(alpha = 0.14f), CircleShape)
      )
      Box(
        modifier = Modifier
          .size(16.dp)
          .clip(CircleShape)
          .background(tintSwatch)
          .border(1.dp, colorScheme.onSurface.copy(alpha = 0.14f), CircleShape)
      )
    }
    Text(
      text = label,
      style = MaterialTheme.typography.titleSmall,
      color = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}

@Composable
private fun ToolHubRow(
  icon: ImageVector,
  iconContainer: Color,
  iconTint: Color,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
  testTag: String
) {
  val colorScheme = MaterialTheme.colorScheme

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 64.dp)
      .clickable(onClick = onClick)
      .padding(vertical = 12.dp)
      .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Box(
      modifier = Modifier
        .size(40.dp)
        .clip(CircleShape)
        .background(iconContainer),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = iconTint,
        modifier = Modifier.size(20.dp)
      )
    }
    Spacer(modifier = Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
      )
    }
    Spacer(modifier = Modifier.width(8.dp))
    Icon(
      imageVector = Icons.Rounded.ChevronRight,
      contentDescription = null,
      tint = colorScheme.onSurfaceVariant,
      modifier = Modifier.size(20.dp)
    )
  }
}
