package com.financetracker.app.ui.backup

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.financetracker.app.data.AppDatabase
import com.financetracker.app.ui.theme.LocalFinanceColors
import com.financetracker.app.ui.theme.tabular

@Composable
fun BackupRestoreRoute(onBack: () -> Unit) {
  val context = LocalContext.current
  val viewModel: BackupRestoreViewModel = viewModel(
    factory = viewModelFactory {
      initializer {
        val db = AppDatabase.getInstance(context.applicationContext)
        BackupRestoreViewModel(
          context = context.applicationContext,
          backupDao = db.backupDao(),
          savedStateHandle = this.createSavedStateHandle()
        )
      }
    }
  )
  val state by viewModel.uiState.collectAsStateWithLifecycle()

  LaunchedEffect(Unit) {
    viewModel.refreshCounts()
  }

  BackupRestoreScreen(
    state = state,
    suggestedFileName = viewModel::suggestedFileName,
    onBack = onBack,
    onCreateBackup = viewModel::createBackup,
    onRestoreFilePicked = viewModel::onRestoreFilePicked,
    onConfirmRestore = viewModel::confirmRestore,
    onCancelRestore = viewModel::cancelRestore
  )
}

@Composable
private fun BackupRestoreScreen(
  state: BackupRestoreUiState,
  suggestedFileName: () -> String,
  onBack: () -> Unit,
  onCreateBackup: (Uri) -> Unit,
  onRestoreFilePicked: (Uri) -> Unit,
  onConfirmRestore: () -> Unit,
  onCancelRestore: () -> Unit
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current

  val saveLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument("application/json")
  ) { uri ->
    if (uri != null) onCreateBackup(uri)
  }
  val openLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) onRestoreFilePicked(uri)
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
          text = "Cadangkan & pulihkan",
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

    item(key = "overview") {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Arsip JSON v2",
          style = MaterialTheme.typography.titleMedium,
          color = colorScheme.onBackground
        )
        Text(
          text = "4 tabel",
          style = MaterialTheme.typography.labelMedium,
          color = colorScheme.onSurfaceVariant
        )
      }
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = "Mencakup seluruh tabel lokal agar kategori, transaksi, pengingat, dan kewajiban tetap utuh saat berpindah perangkat.",
        style = MaterialTheme.typography.bodySmall,
        color = colorScheme.onSurfaceVariant
      )
    }

    item(key = "kv_list") {
      Spacer(modifier = Modifier.height(16.dp))
      Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = financeColors.divider, thickness = 1.dp)
        TableCountRow(label = "Kategori", count = state.tableCounts.categories)
        HorizontalDivider(color = financeColors.divider, thickness = 1.dp)
        TableCountRow(label = "Transaksi", count = state.tableCounts.transactions)
        HorizontalDivider(color = financeColors.divider, thickness = 1.dp)
        TableCountRow(label = "Pengingat", count = state.tableCounts.recurringItems)
        HorizontalDivider(color = financeColors.divider, thickness = 1.dp)
        TableCountRow(label = "Kewajiban", count = state.tableCounts.debtItems)
        HorizontalDivider(color = financeColors.divider, thickness = 1.dp)
      }
    }

    item(key = "actions") {
      Spacer(modifier = Modifier.height(20.dp))
      Button(
        onClick = { saveLauncher.launch(suggestedFileName()) },
        enabled = !state.isWorking,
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
          imageVector = Icons.Outlined.Backup,
          contentDescription = null,
          modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "Buat cadangan JSON",
          style = MaterialTheme.typography.labelLarge
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      Button(
        onClick = { openLauncher.launch(arrayOf("*/*")) },
        enabled = !state.isWorking,
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = colorScheme.surfaceContainer,
          contentColor = colorScheme.onSurface,
          disabledContainerColor = colorScheme.surfaceContainerHigh,
          disabledContentColor = colorScheme.onSurfaceVariant
        ),
        contentPadding = PaddingValues(vertical = 14.dp),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 50.dp)
      ) {
        Icon(
          imageVector = Icons.Outlined.Restore,
          contentDescription = null,
          modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "Pulihkan dari cadangan",
          style = MaterialTheme.typography.labelLarge
        )
      }

      if (state.isWorking) {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
          text = "Memproses...",
          style = MaterialTheme.typography.bodySmall,
          color = colorScheme.onSurfaceVariant
        )
      }
    }
  }

  val pending = state.pendingRestore
  if (pending != null) {
    AlertDialog(
      onDismissRequest = { if (!state.isWorking) onCancelRestore() },
      shape = RoundedCornerShape(26.dp),
      containerColor = colorScheme.surface,
      titleContentColor = colorScheme.onBackground,
      textContentColor = colorScheme.onSurfaceVariant,
      title = {
        Text(
          text = "Pulihkan cadangan?",
          style = MaterialTheme.typography.titleLarge
        )
      },
      text = {
        Text(
          text = "Pemulihan akan menggantikan seluruh data saat ini dan tidak dapat dibatalkan.\n\n" +
            "Cadangan ini berisi ${pending.categories.size} kategori, " +
            "${pending.transactions.size} transaksi, " +
            "${pending.recurringItems.size} pengingat, dan " +
            "${pending.debtItems.size} kewajiban.",
          style = MaterialTheme.typography.bodyMedium
        )
      },
      confirmButton = {
        TextButton(
          onClick = onConfirmRestore,
          enabled = !state.isWorking
        ) {
          Text(
            text = "Pulihkan",
            style = MaterialTheme.typography.labelLarge,
            color = if (state.isWorking) colorScheme.onSurfaceVariant else financeColors.expense,
            fontWeight = FontWeight.Bold
          )
        }
      },
      dismissButton = {
        TextButton(
          onClick = onCancelRestore,
          enabled = !state.isWorking
        ) {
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
private fun TableCountRow(
  label: String,
  count: Int
) {
  val colorScheme = MaterialTheme.colorScheme
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 48.dp)
      .padding(vertical = 12.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = colorScheme.onSurfaceVariant
    )
    Text(
      text = count.toString(),
      style = MaterialTheme.typography.titleSmall.tabular(),
      color = colorScheme.onBackground
    )
  }
}
