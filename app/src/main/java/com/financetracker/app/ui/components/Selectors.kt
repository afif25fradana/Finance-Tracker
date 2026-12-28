package com.financetracker.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.financetracker.app.data.entity.Category
import com.financetracker.app.data.entity.TransactionType
import com.financetracker.app.ui.theme.LocalFinanceColors
import com.financetracker.app.ui.theme.resolveCategoryTone

@Composable
fun TypeToggle(
  selected: TransactionType,
  onSelected: (TransactionType) -> Unit,
  modifier: Modifier = Modifier
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(999.dp),
    color = colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, financeColors.cardOutline)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(3.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      listOf(
        Triple(TransactionType.EXPENSE, "Pengeluaran", financeColors.expense),
        Triple(TransactionType.INCOME, "Pemasukan", financeColors.income)
      ).forEach { (type, label, accent) ->
        val isSelected = selected == type
        Surface(
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(role = Role.RadioButton) { onSelected(type) },
          shape = RoundedCornerShape(999.dp),
          color = if (isSelected) colorScheme.surface else Color.Transparent,
          shadowElevation = if (isSelected) 1.dp else 0.dp
        ) {
          Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = label,
              style = MaterialTheme.typography.labelLarge,
              color = if (isSelected) accent else colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }
    }
  }
}

@Composable
fun CategoryChip(
  category: Category,
  selected: Boolean,
  selectedBorderColor: Color,
  onClick: () -> Unit,
  showIcon: Boolean = false
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current
  val tone = resolveCategoryTone(category.color, financeColors.isDark)

  Surface(
    shape = RoundedCornerShape(999.dp),
    color = if (selected) colorScheme.primaryContainer else colorScheme.surfaceContainer,
    border = BorderStroke(
      width = if (selected) 1.5.dp else 1.dp,
      color = if (selected) selectedBorderColor else financeColors.cardOutline
    ),
    modifier = Modifier
      .heightIn(min = 44.dp)
      .clip(RoundedCornerShape(999.dp))
      .clickable(role = Role.Button, onClick = onClick)
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      if (showIcon) {
        CategoryIconBadge(
          iconKey = category.icon,
          colorArgb = category.color,
          size = 24.dp
        )
      } else {
        Surface(
          shape = CircleShape,
          color = tone,
          modifier = Modifier.size(10.dp)
        ) {}
      }
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = category.name,
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) colorScheme.onPrimaryContainer else colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WarmPocketDatePickerDialog(
  initialEpochDay: Long,
  onDateSelected: (Long) -> Unit,
  onDismiss: () -> Unit,
  title: String = "Pilih tanggal"
) {
  val colorScheme = MaterialTheme.colorScheme
  val datePickerState = rememberDatePickerState(
    initialSelectedDateMillis = epochDayToUtcMillis(initialEpochDay)
  )
  DatePickerDialog(
    onDismissRequest = onDismiss,
    confirmButton = {
      TextButton(
        onClick = {
          datePickerState.selectedDateMillis?.let { onDateSelected(utcMillisToEpochDay(it)) }
          onDismiss()
        }
      ) {
        Text(
          text = "OK",
          style = MaterialTheme.typography.labelLarge,
          color = colorScheme.primary
        )
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(
          text = "Batal",
          style = MaterialTheme.typography.labelLarge,
          color = colorScheme.onSurfaceVariant
        )
      }
    }
  ) {
    DatePicker(
      state = datePickerState,
      title = {
        Text(
          text = title,
          style = MaterialTheme.typography.labelMedium,
          color = colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)
        )
      }
    )
  }
}
