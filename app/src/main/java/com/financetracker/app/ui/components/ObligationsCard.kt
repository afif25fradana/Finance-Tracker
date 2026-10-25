package com.financetracker.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.financetracker.app.data.entity.DebtStatus
import com.financetracker.app.data.entity.DebtType
import com.financetracker.app.ui.dashboard.DebtRow
import com.financetracker.app.ui.theme.SignalNegative
import com.financetracker.app.ui.theme.SignalPositive
import com.financetracker.app.ui.theme.TermBg
import com.financetracker.app.ui.theme.TermBorder
import com.financetracker.app.ui.theme.TermMuted
import com.financetracker.app.ui.theme.TermPanel
import com.financetracker.app.ui.theme.TermPanelAlt
import com.financetracker.app.ui.theme.TermText

@Composable
fun ObligationsCard(
  debts: List<DebtRow>,
  onSettle: (debtId: Long, settlementDate: Long, settlementNote: String?) -> Unit,
  modifier: Modifier = Modifier
) {
  if (debts.isEmpty()) return

  var settlingDebt by remember { mutableStateOf<DebtRow?>(null) }

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(2.dp),
    color = TermPanel,
    border = BorderStroke(1.dp, TermBorder)
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = "Obligations & Receivables",
            style = MaterialTheme.typography.labelSmall,
            color = TermMuted
          )
        }
        Text(
          text = "${debts.size} pending",
          style = MaterialTheme.typography.labelSmall,
          color = TermMuted
        )
      }

      Spacer(modifier = Modifier.height(12.dp))

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        debts.forEach { debt ->
          val isBorrowed = debt.type == DebtType.BORROWED
          val accent = if (isBorrowed) SignalNegative else SignalPositive

          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(2.dp),
            color = TermBg,
            border = BorderStroke(1.dp, TermBorder)
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
              ) {
                CategoryIconTile(
                  iconKey = debt.categoryIcon,
                  colorArgb = debt.categoryColor,
                  containerSize = 32.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                      text = debt.provider,
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = FontWeight.Bold,
                      color = TermText,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                      shape = RoundedCornerShape(2.dp),
                      color = TermPanelAlt,
                      border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
                    ) {
                      Text(
                        text = if (isBorrowed) "PAYLATER" else "TALANGAN",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                      )
                    }
                  }
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    text = "${debt.categoryName} · Due ${epochDayToDisplay(debt.dueDate)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.sp,
                    color = TermMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  if (debt.note.isNotBlank()) {
                    Text(
                      text = debt.note,
                      style = MaterialTheme.typography.bodySmall,
                      fontSize = 11.sp,
                      color = TermMuted.copy(alpha = 0.8f),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                }
              }

              Spacer(modifier = Modifier.width(8.dp))

              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = (if (isBorrowed) "-" else "+") + formatRupiah(debt.amount),
                  style = MaterialTheme.typography.bodyMedium,
                  fontFamily = FontFamily.Monospace,
                  fontWeight = FontWeight.Bold,
                  color = accent
                )
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable { settlingDebt = debt },
                  contentAlignment = Alignment.Center
                ) {
                  Surface(
                    shape = RoundedCornerShape(2.dp),
                    color = TermPanelAlt,
                    border = BorderStroke(1.dp, TermBorder)
                  ) {
                    Text(
                      text = if (isBorrowed) "Settle" else "Receive",
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      color = TermText,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  settlingDebt?.let { debt ->
    val isBorrowed = debt.type == DebtType.BORROWED
    AlertDialog(
      onDismissRequest = { settlingDebt = null },
      containerColor = TermPanel,
      titleContentColor = TermText,
      textContentColor = TermMuted,
      title = {
        Text(
          text = if (isBorrowed) "Settle Obligation" else "Confirm Reimbursement",
          fontWeight = FontWeight.Bold
        )
      },
      text = {
        Column {
          Text(
            text = "${if (isBorrowed) "Pay" else "Receive"} ${formatRupiah(debt.amount)} for ${debt.provider}?",
            style = MaterialTheme.typography.bodyMedium,
            color = TermText
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = if (isBorrowed) {
              "This will mark the debt as settled and record exactly one expense in your cashflow."
            } else {
              "This will mark the receivable as settled and record cash inflow in your cashflow."
            },
            style = MaterialTheme.typography.bodySmall,
            color = TermMuted
          )
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            onSettle(debt.id, todayEpochDay(), null)
            settlingDebt = null
          }
        ) {
          Text(
            text = if (isBorrowed) "Confirm Settle" else "Confirm Received",
            color = if (isBorrowed) SignalNegative else SignalPositive,
            fontWeight = FontWeight.Bold
          )
        }
      },
      dismissButton = {
        TextButton(onClick = { settlingDebt = null }) {
          Text(text = "Cancel", color = TermMuted)
        }
      }
    )
  }
}
