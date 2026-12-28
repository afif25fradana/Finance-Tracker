package com.financetracker.app.ui.history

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.financetracker.app.data.AppDatabase
import com.financetracker.app.data.entity.TransactionType
import com.financetracker.app.ui.components.EmptyState
import com.financetracker.app.ui.components.TransactionRowItem
import com.financetracker.app.ui.components.formatRupiahCompact
import com.financetracker.app.ui.theme.LocalFinanceColors
import com.financetracker.app.ui.theme.resolveCategoryTone
import com.financetracker.app.ui.theme.tabular
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
  onEditTransaction: (Long) -> Unit
) {
  val context = LocalContext.current
  val viewModel: HistoryViewModel = viewModel(
    factory = viewModelFactory {
      initializer {
        val db = AppDatabase.getInstance(context.applicationContext)
        HistoryViewModel(
          transactionDao = db.transactionDao(),
          categoryDao = db.categoryDao(),
          savedStateHandle = this.createSavedStateHandle()
        )
      }
    }
  )
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(colorScheme.background)
      .padding(start = 16.dp, end = 16.dp, top = 14.dp)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = "Riwayat",
        style = MaterialTheme.typography.headlineMedium,
        color = colorScheme.onBackground
      )
      Text(
        text = "${state.matchedCount} transaksi",
        style = MaterialTheme.typography.labelMedium.tabular(),
        color = colorScheme.onSurfaceVariant,
        maxLines = 1
      )
    }

    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp),
      shape = RoundedCornerShape(16.dp),
      color = colorScheme.surface,
      border = BorderStroke(1.dp, colorScheme.outline)
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Icon(
          imageVector = Icons.Default.Search,
          contentDescription = null,
          tint = colorScheme.onSurfaceVariant,
          modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        BasicTextField(
          value = state.searchQuery,
          onValueChange = viewModel::onSearchQueryChange,
          textStyle = MaterialTheme.typography.bodyMedium.copy(
            color = colorScheme.onBackground
          ),
          cursorBrush = SolidColor(colorScheme.primary),
          singleLine = true,
          modifier = Modifier
            .weight(1f)
            .padding(vertical = 12.dp),
          decorationBox = { innerTextField ->
            if (state.searchQuery.isEmpty()) {
              Text(
                text = "Cari catatan atau kategori...",
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            innerTextField()
          }
        )
        if (state.searchQuery.isNotEmpty()) {
          IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = "Hapus pencarian",
              tint = colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp)
            )
          }
        } else {
          Spacer(modifier = Modifier.width(10.dp))
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      val typeOptions = listOf(
        "Semua" to null,
        "Pengeluaran" to TransactionType.EXPENSE,
        "Pemasukan" to TransactionType.INCOME
      )
      typeOptions.forEach { (label, filter) ->
        val selected = state.typeFilter == filter
        FilterPill(
          label = label,
          selected = selected,
          dotColor = null,
          onClick = { viewModel.onTypeFilterChange(filter) }
        )
      }
    }

    if (state.availableCategories.isNotEmpty() && state.totalCount > 0) {
      Spacer(modifier = Modifier.height(8.dp))
      LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        items(state.availableCategories, key = { it.id }) { category ->
          val selected = state.categoryFilterId == category.id
          FilterPill(
            label = category.name,
            selected = selected,
            dotColor = resolveCategoryTone(category.color, financeColors.isDark),
            onClick = {
              viewModel.onCategoryFilterChange(if (selected) null else category.id)
            }
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(12.dp))

    when {
      !state.isLoaded -> Unit

      state.totalCount == 0 -> {
        EmptyState(
          message = "Belum ada transaksi",
          cta = "Catat transaksi pertama Anda lewat tombol + di bawah agar riwayat per bulan muncul di sini.",
          icon = Icons.Outlined.History
        )
      }

      state.months.isEmpty() -> {
        EmptyState(
          message = "Tidak ada transaksi yang cocok",
          cta = "Coba kata kunci lain atau ubah filter yang aktif.",
          icon = Icons.Default.Search,
          actionLabel = "Reset filter",
          onAction = viewModel::resetFilters
        )
      }

      else -> {
        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
          contentPadding = PaddingValues(bottom = 28.dp)
        ) {
          state.months.forEachIndexed { monthIndex, month ->
            item(key = "header_${month.label}") {
              Column(modifier = Modifier.fillMaxWidth()) {
                if (monthIndex > 0) {
                  HorizontalDivider(
                    modifier = Modifier.padding(top = 18.dp, bottom = 16.dp),
                    thickness = 1.dp,
                    color = financeColors.divider
                  )
                }
                MonthGroupHeader(month = month)
              }
            }

            itemsIndexed(month.rows, key = { _, row -> row.id }) { index, row ->
              TransactionRowItem(
                row = row,
                onEdit = { onEditTransaction(row.id) },
                showDivider = index < month.rows.lastIndex
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun FilterPill(
  label: String,
  selected: Boolean,
  dotColor: Color?,
  onClick: () -> Unit
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current

  Surface(
    shape = RoundedCornerShape(999.dp),
    color = if (selected) colorScheme.primary else colorScheme.surfaceContainer,
    border = if (selected) null else BorderStroke(1.dp, financeColors.cardOutline),
    modifier = Modifier
      .heightIn(min = 44.dp)
      .clip(RoundedCornerShape(999.dp))
      .clickable(role = Role.Button, onClick = onClick)
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      if (dotColor != null) {
        Box(
          modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(if (selected) colorScheme.onPrimary else dotColor)
        )
      }
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonthGroupHeader(month: HistoryMonth) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(bottom = 6.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    Text(
      text = month.label,
      style = MaterialTheme.typography.titleMedium,
      color = colorScheme.onBackground,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      if (month.income > 0L) {
        Text(
          text = "+Rp${formatRupiahCompact(month.income)}",
          style = MaterialTheme.typography.labelMedium.tabular(),
          color = financeColors.income,
          maxLines = 1
        )
      }
      if (month.expense > 0L) {
        Text(
          text = "-Rp${formatRupiahCompact(month.expense)}",
          style = MaterialTheme.typography.labelMedium.tabular(),
          color = financeColors.expense,
          maxLines = 1
        )
      }
      val netSign = if (month.net >= 0L) "+" else "-"
      Text(
        text = "Bersih ${netSign}Rp${formatRupiahCompact(abs(month.net))}",
        style = MaterialTheme.typography.labelMedium.tabular(),
        color = colorScheme.onSurfaceVariant,
        maxLines = 1
      )
    }
  }
}
