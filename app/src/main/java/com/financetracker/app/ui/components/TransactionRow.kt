package com.financetracker.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.financetracker.app.data.entity.TransactionType
import com.financetracker.app.ui.theme.LocalFinanceColors
import com.financetracker.app.ui.theme.tabular

data class TransactionRow(
  val id: Long,
  val note: String,
  val dateEpochDay: Long,
  val amount: Long,
  val type: TransactionType,
  val categoryName: String,
  val categoryColor: Long,
  val categoryIcon: String
)

@Composable
fun TransactionRowItem(
  row: TransactionRow,
  onEdit: () -> Unit,
  modifier: Modifier = Modifier,
  showDivider: Boolean = true
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current
  val isExpense = row.type == TransactionType.EXPENSE
  val amountColor = if (isExpense) financeColors.expense else financeColors.income
  val prefix = if (isExpense) "-" else "+"

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clickable(role = Role.Button, onClick = onEdit)
        .padding(vertical = 11.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      CategoryIconBadge(
        iconKey = row.categoryIcon,
        colorArgb = row.categoryColor,
        size = 40.dp
      )
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = row.note.ifBlank { row.categoryName },
          style = MaterialTheme.typography.titleSmall,
          color = colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = "${row.categoryName} · ${epochDayToDisplay(row.dateEpochDay)}",
          style = MaterialTheme.typography.bodySmall,
          color = colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Text(
        text = prefix + formatRupiah(row.amount),
        style = MaterialTheme.typography.labelLarge.tabular(),
        color = amountColor,
        maxLines = 1
      )
    }
    if (showDivider) {
      HorizontalDivider(
        modifier = Modifier.padding(start = 52.dp),
        thickness = 1.dp,
        color = financeColors.divider
      )
    }
  }
}
