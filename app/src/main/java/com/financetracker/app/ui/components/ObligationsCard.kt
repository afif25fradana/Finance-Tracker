package com.financetracker.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.financetracker.app.data.entity.DebtType
import com.financetracker.app.ui.dashboard.DebtRow
import com.financetracker.app.ui.theme.LocalFinanceColors
import com.financetracker.app.ui.theme.tabular

@Composable
fun ObligationsCard(
  debts: List<DebtRow>,
  currentCashBalance: Long,
  onSettle: (debtId: Long, settlementDate: Long, settlementNote: String?) -> Unit,
  onDelete: (debtId: Long) -> Unit,
  modifier: Modifier = Modifier
) {
  if (debts.isEmpty()) return

  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current

  var pendingSettleId by rememberSaveable { mutableStateOf<Long?>(null) }
  var pendingDeleteId by rememberSaveable { mutableStateOf<Long?>(null) }

  val settlingDebt = pendingSettleId?.let { id -> debts.firstOrNull { it.id == id } }
  val deletingDebt = pendingDeleteId?.let { id -> debts.firstOrNull { it.id == id } }

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = "Kewajiban aktif",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.ExtraBold,
        color = colorScheme.onBackground
      )
      Text(
        text = "${debts.size} aktif",
        style = MaterialTheme.typography.labelMedium.tabular(),
        color = colorScheme.onSurfaceVariant
      )
    }

    Spacer(modifier = Modifier.height(6.dp))

    debts.forEachIndexed { index, debt ->
      val isBorrowed = debt.type == DebtType.BORROWED
      val containerColor = if (isBorrowed) financeColors.paylaterContainer else financeColors.receivableContainer
      val contentColor = if (isBorrowed) financeColors.onPaylaterContainer else financeColors.onReceivableContainer
      val subtitleDetail = debt.note.ifBlank { debt.categoryName }

      Column(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(CircleShape)
              .background(containerColor),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = if (isBorrowed) Icons.Outlined.CreditCard else Icons.Outlined.AccountBalanceWallet,
              contentDescription = null,
              tint = contentColor,
              modifier = Modifier.size(19.dp)
            )
          }

          Spacer(modifier = Modifier.width(12.dp))

          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = debt.provider,
              style = MaterialTheme.typography.titleSmall,
              color = colorScheme.onBackground,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = "Jatuh tempo ${epochDayToDisplay(debt.dueDate)} · $subtitleDetail",
              style = MaterialTheme.typography.bodySmall,
              color = colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = formatRupiah(debt.amount),
              style = MaterialTheme.typography.labelLarge.tabular(),
              color = contentColor,
              maxLines = 1
            )
          }

          Spacer(modifier = Modifier.width(4.dp))

          IconButton(
            onClick = { pendingDeleteId = debt.id }
          ) {
            Icon(
              imageVector = Icons.Outlined.Delete,
              contentDescription = "Hapus ${debt.provider}",
              tint = colorScheme.onSurfaceVariant,
              modifier = Modifier.size(20.dp)
            )
          }

          Surface(
            modifier = Modifier
              .heightIn(min = 44.dp)
              .clip(RoundedCornerShape(999.dp))
              .clickable(role = Role.Button) { pendingSettleId = debt.id },
            shape = RoundedCornerShape(999.dp),
            color = containerColor
          ) {
            Box(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = if (isBorrowed) "Lunasi" else "Terima",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor
              )
            }
          }
        }

        if (index < debts.lastIndex) {
          HorizontalDivider(
            modifier = Modifier.padding(start = 52.dp),
            thickness = 1.dp,
            color = financeColors.divider
          )
        }
      }
    }
  }

  settlingDebt?.let { debt ->
    val isBorrowed = debt.type == DebtType.BORROWED
    val projectedCash = if (isBorrowed) {
      currentCashBalance - debt.amount
    } else {
      currentCashBalance + debt.amount
    }
    val deltaColor = if (isBorrowed) financeColors.expense else financeColors.income
    val deltaPrefix = if (isBorrowed) "-" else "+"

    AlertDialog(
      onDismissRequest = { pendingSettleId = null },
      shape = RoundedCornerShape(26.dp),
      containerColor = colorScheme.surface,
      titleContentColor = colorScheme.onBackground,
      textContentColor = colorScheme.onSurfaceVariant,
      title = {
        Text(
          text = if (isBorrowed) "Lunasi tagihan?" else "Terima piutang?",
          style = MaterialTheme.typography.titleLarge
        )
      },
      text = {
        Column(modifier = Modifier.fillMaxWidth()) {
          Text(
            text = if (isBorrowed) {
              "Anda akan melunasi tagihan ${debt.provider} dan mencatat satu pengeluaran baru."
            } else {
              "Anda akan menandai piutang ${debt.provider} sudah diterima dan mencatat satu pemasukan baru."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = colorScheme.onSurfaceVariant
          )
          Spacer(modifier = Modifier.height(14.dp))
          HorizontalDivider(color = financeColors.divider, thickness = 1.dp)
          CashImpactRow(
            label = "Kas saat ini",
            value = formatRupiah(currentCashBalance),
            valueColor = colorScheme.onBackground,
            bold = false
          )
          HorizontalDivider(color = financeColors.divider, thickness = 1.dp)
          CashImpactRow(
            label = if (isBorrowed) "Pembayaran" else "Penerimaan",
            value = "$deltaPrefix${formatRupiah(debt.amount)}",
            valueColor = deltaColor,
            bold = false
          )
          HorizontalDivider(color = financeColors.divider, thickness = 1.dp)
          CashImpactRow(
            label = if (isBorrowed) "Setelah dilunasi" else "Setelah diterima",
            value = formatRupiah(projectedCash),
            valueColor = colorScheme.onBackground,
            bold = true
          )
          HorizontalDivider(color = financeColors.divider, thickness = 1.dp)
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            onSettle(debt.id, todayEpochDay(), null)
            pendingSettleId = null
          }
        ) {
          Text(
            text = if (isBorrowed) "Lunasi" else "Terima",
            style = MaterialTheme.typography.labelLarge,
            color = if (isBorrowed) financeColors.onPaylaterContainer else financeColors.onReceivableContainer
          )
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingSettleId = null }) {
          Text(
            text = "Batal",
            style = MaterialTheme.typography.labelLarge,
            color = colorScheme.onSurfaceVariant
          )
        }
      }
    )
  }

  deletingDebt?.let { debt ->
    AlertDialog(
      onDismissRequest = { pendingDeleteId = null },
      shape = RoundedCornerShape(26.dp),
      containerColor = colorScheme.surface,
      titleContentColor = colorScheme.onBackground,
      textContentColor = colorScheme.onSurfaceVariant,
      title = {
        Text(
          text = "Hapus catatan?",
          style = MaterialTheme.typography.titleLarge
        )
      },
      text = {
        Text(
          text = "Catatan ${debt.provider} sebesar ${formatRupiah(debt.amount)} akan dihapus permanen tanpa mengubah saldo Kas Anda.",
          style = MaterialTheme.typography.bodyMedium,
          color = colorScheme.onSurfaceVariant
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            onDelete(debt.id)
            pendingDeleteId = null
          }
        ) {
          Text(
            text = "Hapus",
            style = MaterialTheme.typography.labelLarge,
            color = financeColors.expense
          )
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteId = null }) {
          Text(
            text = "Batal",
            style = MaterialTheme.typography.labelLarge,
            color = colorScheme.onSurfaceVariant
          )
        }
      }
    )
  }
}

@Composable
private fun CashImpactRow(
  label: String,
  value: String,
  valueColor: Color,
  bold: Boolean
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 9.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Text(
      text = value,
      style = (if (bold) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelMedium).tabular(),
      fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.SemiBold,
      color = valueColor
    )
  }
}
