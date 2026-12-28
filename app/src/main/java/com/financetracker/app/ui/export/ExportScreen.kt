package com.financetracker.app.ui.export

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.financetracker.app.data.AppDatabase
import com.financetracker.app.ui.components.WarmPocketDatePickerDialog
import com.financetracker.app.ui.components.epochDayToDisplay
import com.financetracker.app.ui.theme.LocalFinanceColors
import com.financetracker.app.ui.theme.tabular
import java.time.LocalDate

@Composable
fun ExportRoute(onBack: () -> Unit) {
  val context = LocalContext.current
  val viewModel: ExportViewModel = viewModel(
    factory = viewModelFactory {
      initializer {
        val db = AppDatabase.getInstance(context.applicationContext)
        ExportViewModel(
          context = context.applicationContext,
          transactionDao = db.transactionDao(),
          savedStateHandle = this.createSavedStateHandle()
        )
      }
    }
  )
  val state by viewModel.uiState.collectAsStateWithLifecycle()

  LaunchedEffect(state.fromEpochDay, state.toEpochDay) {
    viewModel.refreshCount()
  }

  ExportScreen(
    state = state,
    onBack = onBack,
    onFromChange = viewModel::onFromChange,
    onToChange = viewModel::onToChange,
    onRangeChange = viewModel::onRangeChange,
    onFormatChange = viewModel::onFormatChange,
    onValidateDateRange = viewModel::validateDateRange,
    onExport = viewModel::export
  )
}

private enum class PickerTarget { FROM, TO }

private data class DateRangePreset(
  val label: String,
  val fromEpochDay: Long,
  val toEpochDay: Long
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExportScreen(
  state: ExportUiState,
  onBack: () -> Unit,
  onFromChange: (Long) -> Unit,
  onToChange: (Long) -> Unit,
  onRangeChange: (Long, Long) -> Unit,
  onFormatChange: (ExportFormat) -> Unit,
  onValidateDateRange: () -> Boolean,
  onExport: (Uri) -> Unit
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current
  var pickerTarget by rememberSaveable { mutableStateOf<PickerTarget?>(null) }

  val today = LocalDate.now()
  val todayEpoch = today.toEpochDay()
  val presets = listOf(
    DateRangePreset("Bulan ini", today.withDayOfMonth(1).toEpochDay(), todayEpoch),
    DateRangePreset("30 hari", today.minusDays(29).toEpochDay(), todayEpoch),
    DateRangePreset("3 bulan", today.minusMonths(3).toEpochDay(), todayEpoch),
    DateRangePreset("Tahun ini", today.withDayOfYear(1).toEpochDay(), todayEpoch)
  )

  val saveLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument(state.format.mime)
  ) { uri ->
    if (uri != null) onExport(uri)
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .background(colorScheme.background),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp)
  ) {
    item(key = "header") {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        IconButton(onClick = onBack) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Kembali",
            tint = colorScheme.onBackground,
            modifier = Modifier.size(22.dp)
          )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text = "Ekspor data",
          style = MaterialTheme.typography.headlineMedium,
          color = colorScheme.onBackground
        )
      }
    }

    val message = state.message
    if (message != null) {
      item(key = "banner") {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (state.isError) financeColors.expenseSoft else colorScheme.primaryContainer)
            .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
          Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = if (state.isError) financeColors.expense else colorScheme.onPrimaryContainer
          )
        }
      }
    }

    item(key = "presets") {
      Text(
        text = "Rentang tanggal",
        style = MaterialTheme.typography.titleMedium,
        color = colorScheme.onBackground
      )
      Spacer(modifier = Modifier.height(10.dp))
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        presets.forEach { preset ->
          val selected = state.fromEpochDay == preset.fromEpochDay && state.toEpochDay == preset.toEpochDay
          Surface(
            modifier = Modifier
              .heightIn(min = 44.dp)
              .clip(RoundedCornerShape(999.dp))
              .clickable(role = Role.RadioButton) {
                onRangeChange(preset.fromEpochDay, preset.toEpochDay)
              },
            shape = RoundedCornerShape(999.dp),
            color = if (selected) colorScheme.primaryContainer else colorScheme.surfaceContainer,
            border = BorderStroke(
              width = if (selected) 1.5.dp else 1.dp,
              color = if (selected) colorScheme.primary else financeColors.cardOutline
            )
          ) {
            Box(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = preset.label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurface
              )
            }
          }
        }
      }
    }

    item(key = "date_fields") {
      Spacer(modifier = Modifier.height(14.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        RangeField(
          label = "Dari",
          epochDay = state.fromEpochDay,
          onPick = { pickerTarget = PickerTarget.FROM },
          modifier = Modifier.weight(1f)
        )
        RangeField(
          label = "Sampai",
          epochDay = state.toEpochDay,
          onPick = { pickerTarget = PickerTarget.TO },
          modifier = Modifier.weight(1f)
        )
      }
    }

    item(key = "format_section") {
      Spacer(modifier = Modifier.height(20.dp))
      HorizontalDivider(color = financeColors.divider, thickness = 1.dp)
      Spacer(modifier = Modifier.height(16.dp))

      Text(
        text = "Format file",
        style = MaterialTheme.typography.titleMedium,
        color = colorScheme.onBackground
      )
      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(999.dp))
          .background(colorScheme.surfaceContainer)
          .padding(4.dp)
          .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        ExportFormat.entries.forEach { format ->
          val selected = state.format == format
          Box(
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 44.dp)
              .clip(RoundedCornerShape(999.dp))
              .background(if (selected) colorScheme.surface else Color.Transparent)
              .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = { onFormatChange(format) }
              ),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = format.label,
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

    item(key = "summary_and_cta") {
      Spacer(modifier = Modifier.height(18.dp))
      Text(
        text = "${state.matchedCount} transaksi dalam rentang dipilih",
        style = MaterialTheme.typography.bodyMedium.tabular(),
        color = colorScheme.onSurfaceVariant
      )
      Spacer(modifier = Modifier.height(16.dp))

      Button(
        onClick = {
          if (onValidateDateRange()) {
            saveLauncher.launch(state.suggestedFileName)
          }
        },
        enabled = !state.isExporting,
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = colorScheme.primary,
          contentColor = colorScheme.onPrimary,
          disabledContainerColor = colorScheme.surfaceContainerHigh,
          disabledContentColor = colorScheme.onSurfaceVariant
        ),
        contentPadding = PaddingValues(vertical = 14.dp),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 50.dp)
      ) {
        Icon(
          imageVector = Icons.Outlined.Download,
          contentDescription = null,
          modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = if (state.isExporting) "Mengekspor..." else "Ekspor data",
          style = MaterialTheme.typography.labelLarge
        )
      }

      Spacer(modifier = Modifier.height(12.dp))
      Text(
        text = "Nama file bawaan \"${state.suggestedFileName}\" dapat diubah saat memilih lokasi penyimpanan.",
        style = MaterialTheme.typography.bodySmall,
        color = colorScheme.onSurfaceVariant
      )
    }
  }

  val target = pickerTarget
  if (target != null) {
    val current = if (target == PickerTarget.FROM) state.fromEpochDay else state.toEpochDay
    WarmPocketDatePickerDialog(
      initialEpochDay = current,
      onDateSelected = { epochDay ->
        if (target == PickerTarget.FROM) onFromChange(epochDay) else onToChange(epochDay)
      },
      onDismiss = { pickerTarget = null },
      title = if (target == PickerTarget.FROM) "Pilih tanggal mulai" else "Pilih tanggal akhir"
    )
  }
}

@Composable
private fun RangeField(
  label: String,
  epochDay: Long,
  onPick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val colorScheme = MaterialTheme.colorScheme

  Column(modifier = modifier) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = colorScheme.onSurfaceVariant
    )
    Spacer(modifier = Modifier.height(6.dp))
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .clip(RoundedCornerShape(14.dp))
        .clickable(role = Role.Button, onClick = onPick),
      shape = RoundedCornerShape(14.dp),
      color = colorScheme.surface,
      border = BorderStroke(1.dp, colorScheme.outline)
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = epochDayToDisplay(epochDay),
          style = MaterialTheme.typography.bodyMedium.tabular(),
          color = colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Icon(
          imageVector = Icons.Outlined.CalendarToday,
          contentDescription = null,
          tint = colorScheme.primary,
          modifier = Modifier.size(16.dp)
        )
      }
    }
  }
}
