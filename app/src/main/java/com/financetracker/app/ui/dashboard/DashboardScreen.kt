package com.financetracker.app.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.financetracker.app.data.AppDatabase
import com.financetracker.app.data.entity.DebtType
import com.financetracker.app.ui.components.CashflowChart
import com.financetracker.app.ui.components.CategoryIconBadge
import com.financetracker.app.ui.components.EmptyState
import com.financetracker.app.ui.components.ObligationsCard
import com.financetracker.app.ui.components.TransactionRowItem
import com.financetracker.app.ui.components.TrendLineChart
import com.financetracker.app.ui.components.formatRupiah
import com.financetracker.app.ui.theme.LocalFinanceColors
import com.financetracker.app.ui.theme.resolveCategoryTone
import com.financetracker.app.ui.theme.tabular
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val ID_LOCALE: Locale = Locale.forLanguageTag("id-ID")

@Composable
fun DashboardScreen(
  onAddTransaction: () -> Unit,
  onHistory: () -> Unit,
  onEditTransaction: (Long) -> Unit
) {
  val context = LocalContext.current
  val viewModel: DashboardViewModel = viewModel(
    factory = viewModelFactory {
      initializer {
        val db = AppDatabase.getInstance(context.applicationContext)
        DashboardViewModel(
          transactionDao = db.transactionDao(),
          categoryDao = db.categoryDao(),
          debtDao = db.debtDao()
        )
      }
    }
  )
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current
  val listState = rememberLazyListState()
  val coroutineScope = rememberCoroutineScope()

  var balanceVisible by rememberSaveable { mutableStateOf(true) }
  var showAllCategories by rememberSaveable { mutableStateOf(false) }

  val cashflowModelProducer = remember { CartesianChartModelProducer() }
  val trendModelProducer = remember { CartesianChartModelProducer() }
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(state.errorMessage) {
    val msg = state.errorMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(message = msg, withDismissAction = true)
    viewModel.dismissError()
  }

  val hasCashflowData = state.cashflow.any { it.income > 0L || it.expense > 0L }
  val hasExpenseTrend = state.cashflow.any { it.expense > 0L }
  val isLedgerEmpty = state.recent.isEmpty() && !hasCashflowData

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(colorScheme.background)
  ) {
    LazyColumn(
      state = listState,
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 28.dp)
    ) {
      item(key = "header") {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Finance Tracker",
            style = MaterialTheme.typography.headlineMedium,
            color = colorScheme.onBackground
          )
          Text(
            text = state.monthLabel,
            style = MaterialTheme.typography.labelMedium,
            color = colorScheme.onSurfaceVariant,
            maxLines = 1
          )
        }
      }

      item(key = "pocket_deck") {
        TonalPocketDeck(
          state = state,
          balanceVisible = balanceVisible,
          onToggleVisibility = { balanceVisible = !balanceVisible },
          onJumpToObligations = {
            coroutineScope.launch {
              listState.animateScrollToItem(index = 2)
            }
          }
        )
      }

      item(key = "obligations") {
        Spacer(modifier = Modifier.height(18.dp))
        if (state.unpaidDebts.isNotEmpty()) {
          ObligationsCard(
            debts = state.unpaidDebts,
            currentCashBalance = state.balance,
            onSettle = { debtId, date, note ->
              viewModel.settleDebt(debtId, date, note)
            },
            onDelete = { debtId ->
              viewModel.deleteDebt(debtId)
            }
          )
        } else if (state.isLoaded) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              imageVector = Icons.Outlined.CheckCircle,
              contentDescription = null,
              tint = colorScheme.primary,
              modifier = Modifier.size(18.dp)
            )
            Text(
              text = "Semua beres · Tidak ada kewajiban belum lunas",
              style = MaterialTheme.typography.labelLarge,
              color = colorScheme.primary
            )
          }
        }
      }

      if (!state.isLoaded) {
        // Defer empty-state UI until Room emits the initial snapshot.
      } else if (isLedgerEmpty) {
        item(key = "empty_ledger") {
          Spacer(modifier = Modifier.height(16.dp))
          EmptyState(
            message = "Mulai buku kas lokal Anda",
            cta = "Catat transaksi tunai atau Paylater secara offline di perangkat ini. Arus kas dan rincian pengeluaran akan muncul di sini.",
            actionLabel = "Catat transaksi pertama",
            onAction = onAddTransaction
          )
        }
      } else {
        if (hasCashflowData) {
          item(key = "cashflow_chart") {
            CanvasSectionDivider()
            CashflowChart(
              data = state.cashflow,
              modelProducer = cashflowModelProducer
            )
          }
        }

        if (state.categories.isNotEmpty()) {
          item(key = "category_breakdown") {
            CanvasSectionDivider()
            CategoryBreakdownSection(
              categories = state.categories,
              showAll = showAllCategories,
              onToggleShowAll = { showAllCategories = !showAllCategories }
            )
          }
        }

        if (hasExpenseTrend) {
          item(key = "trend_chart") {
            CanvasSectionDivider()
            TrendLineChart(
              data = state.cashflow,
              modelProducer = trendModelProducer
            )
          }
        }

        item(key = "recent_header") {
          CanvasSectionDivider()
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Transaksi terbaru",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.ExtraBold,
              color = colorScheme.onBackground
            )
            TextButton(
              onClick = onHistory,
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
              Text(
                text = "Lihat semua",
                style = MaterialTheme.typography.labelLarge,
                color = colorScheme.primary
              )
            }
          }
        }

        if (state.recent.isEmpty()) {
          item(key = "recent_empty") {
            EmptyState(
              message = "Belum ada transaksi",
              cta = "Pilih tombol + di bawah untuk mencatat transaksi pertama Anda.",
              actionLabel = "Tambah transaksi",
              onAction = onAddTransaction
            )
          }
        } else {
          itemsIndexed(
            items = state.recent,
            key = { _, row -> row.id }
          ) { index, row ->
            TransactionRowItem(
              row = row,
              onEdit = { onEditTransaction(row.id) },
              showDivider = index < state.recent.lastIndex
            )
          }
        }
      }
    }

    SnackbarHost(
      hostState = snackbarHostState,
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(horizontal = 12.dp, vertical = 8.dp)
    ) { data ->
      Snackbar(
        snackbarData = data,
        containerColor = colorScheme.inverseSurface,
        contentColor = colorScheme.inverseOnSurface,
        actionColor = colorScheme.inversePrimary,
        dismissActionContentColor = colorScheme.inversePrimary,
        shape = RoundedCornerShape(16.dp)
      )
    }
  }
}

@Composable
private fun CanvasSectionDivider() {
  Spacer(modifier = Modifier.height(22.dp))
  HorizontalDivider(
    thickness = 1.dp,
    color = LocalFinanceColors.current.divider
  )
  Spacer(modifier = Modifier.height(20.dp))
}

@Composable
private fun TonalPocketDeck(
  state: DashboardUiState,
  balanceVisible: Boolean,
  onToggleVisibility: () -> Unit,
  onJumpToObligations: () -> Unit
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current
  val pagerState = rememberPagerState(pageCount = { 3 })
  val coroutineScope = rememberCoroutineScope()

  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 10.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      PocketTabPill(
        label = "Kas",
        selected = pagerState.currentPage == 0,
        activeBg = colorScheme.primary,
        activeContent = colorScheme.onPrimary,
        activeBorder = Color.Transparent,
        onClick = { coroutineScope.launch { pagerState.animateScrollToPage(0) } },
        modifier = Modifier.weight(1f)
      )
      PocketTabPill(
        label = if (state.paylaterCount > 0) "Paylater (${state.paylaterCount})" else "Paylater",
        selected = pagerState.currentPage == 1,
        activeBg = financeColors.paylaterContainer,
        activeContent = financeColors.onPaylaterContainer,
        activeBorder = financeColors.paylaterRing,
        onClick = { coroutineScope.launch { pagerState.animateScrollToPage(1) } },
        modifier = Modifier.weight(1f)
      )
      PocketTabPill(
        label = if (state.receivableCount > 0) "Piutang (${state.receivableCount})" else "Piutang",
        selected = pagerState.currentPage == 2,
        activeBg = financeColors.receivableContainer,
        activeContent = financeColors.onReceivableContainer,
        activeBorder = financeColors.receivableRing,
        onClick = { coroutineScope.launch { pagerState.animateScrollToPage(2) } },
        modifier = Modifier.weight(1f)
      )
    }

    HorizontalPager(
      state = pagerState,
      pageSpacing = 12.dp,
      modifier = Modifier.fillMaxWidth()
    ) { page ->
      when (page) {
        0 -> CashPocketCard(
          state = state,
          balanceVisible = balanceVisible,
          onToggleVisibility = onToggleVisibility
        )
        1 -> ObligationPocketCard(
          title = "Tagihan Paylater",
          icon = Icons.Outlined.CreditCard,
          countLabel = "${state.paylaterCount} belum lunas",
          amount = state.paylaterTotal,
          balanceVisible = balanceVisible,
          note = "Belum mengurangi saldo Kas hingga Anda melunasinya.",
          namesPreview = state.unpaidDebts
            .filter { it.type == DebtType.BORROWED }
            .joinToString(", ") { it.provider }
            .ifEmpty { "Tidak ada tagihan aktif" },
          ctaLabel = "Lihat tagihan",
          showCta = state.paylaterCount > 0,
          containerColor = financeColors.paylaterContainer,
          contentColor = financeColors.onPaylaterContainer,
          onCtaClick = onJumpToObligations
        )
        else -> ObligationPocketCard(
          title = "Piutang",
          icon = Icons.Outlined.Payments,
          countLabel = "${state.receivableCount} belum dibayar",
          amount = state.receivableTotal,
          balanceVisible = balanceVisible,
          note = "Akan menambah saldo Kas setelah Anda menerimanya.",
          namesPreview = state.unpaidDebts
            .filter { it.type == DebtType.LENT }
            .joinToString(", ") { it.provider }
            .ifEmpty { "Tidak ada piutang aktif" },
          ctaLabel = "Lihat piutang",
          showCta = state.receivableCount > 0,
          containerColor = financeColors.receivableContainer,
          contentColor = financeColors.onReceivableContainer,
          onCtaClick = onJumpToObligations
        )
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
      verticalAlignment = Alignment.CenterVertically
    ) {
      repeat(3) { index ->
        val selected = pagerState.currentPage == index
        Box(
          modifier = Modifier
            .height(6.dp)
            .width(if (selected) 20.dp else 6.dp)
            .clip(CircleShape)
            .background(if (selected) colorScheme.primary else colorScheme.outlineVariant)
        )
      }
    }
  }
}

@Composable
private fun PocketTabPill(
  label: String,
  selected: Boolean,
  activeBg: Color,
  activeContent: Color,
  activeBorder: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current

  Surface(
    modifier = modifier
      .heightIn(min = 44.dp)
      .clip(RoundedCornerShape(999.dp))
      .clickable(role = Role.Tab, onClick = onClick),
    shape = RoundedCornerShape(999.dp),
    color = if (selected) activeBg else colorScheme.surfaceContainer,
    border = BorderStroke(
      width = if (selected && activeBorder != Color.Transparent) 1.5.dp else 1.dp,
      color = if (selected) activeBorder else financeColors.cardOutline
    )
  ) {
    Box(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
      contentAlignment = Alignment.Center
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = if (selected) activeContent else colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun CashPocketCard(
  state: DashboardUiState,
  balanceVisible: Boolean,
  onToggleVisibility: () -> Unit
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current

  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 186.dp),
    shape = RoundedCornerShape(24.dp),
    color = financeColors.cashContainer,
    border = BorderStroke(1.dp, financeColors.cardOutline)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(18.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
          Icon(
            imageVector = Icons.Outlined.AccountBalanceWallet,
            contentDescription = null,
            tint = financeColors.onCashContainer,
            modifier = Modifier.size(18.dp)
          )
          Text(
            text = "Kas",
            style = MaterialTheme.typography.titleSmall,
            color = financeColors.onCashContainer
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          val delta = state.netDeltaPercent
          if (delta != null) {
            val deltaLabel = if (balanceVisible) {
              String.format(ID_LOCALE, "%+.1f%% bln lalu", delta)
            } else {
              "Selisih •••"
            }
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = colorScheme.primaryContainer
            ) {
              Text(
                text = deltaLabel,
                style = MaterialTheme.typography.labelSmall.tabular(),
                fontWeight = FontWeight.Bold,
                color = colorScheme.onPrimaryContainer,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
              )
            }
          }
          IconButton(onClick = onToggleVisibility) {
            Icon(
              imageVector = if (balanceVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
              contentDescription = if (balanceVisible) "Sembunyikan saldo" else "Tampilkan saldo",
              tint = financeColors.onCashContainer,
              modifier = Modifier.size(20.dp)
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      Text(
        text = if (balanceVisible) formatRupiah(state.balance) else "Rp••••••••",
        style = MaterialTheme.typography.displayLarge.tabular(),
        color = financeColors.onCashContainer,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(
          minFontSize = 18.sp,
          maxFontSize = 32.sp,
          stepSize = 1.sp
        ),
        modifier = Modifier.fillMaxWidth()
      )

      Spacer(modifier = Modifier.height(14.dp))
      HorizontalDivider(thickness = 1.dp, color = financeColors.cashDivider)
      Spacer(modifier = Modifier.height(11.dp))

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically
      ) {
        CashInlineMetric(
          label = "Pemasukan",
          value = if (balanceVisible) "+${formatRupiah(state.monthIncome)}" else "Rp•••••",
          valueColor = financeColors.income,
          labelColor = financeColors.onCashContainer.copy(alpha = 0.78f),
          modifier = Modifier
            .weight(1f)
            .padding(end = 8.dp)
        )
        VerticalDivider(
          modifier = Modifier.fillMaxHeight(),
          thickness = 1.dp,
          color = financeColors.cashDivider
        )
        CashInlineMetric(
          label = "Pengeluaran",
          value = if (balanceVisible) "-${formatRupiah(state.monthExpense)}" else "Rp•••••",
          valueColor = financeColors.expense,
          labelColor = financeColors.onCashContainer.copy(alpha = 0.78f),
          modifier = Modifier
            .weight(1f)
            .padding(horizontal = 8.dp)
        )
        VerticalDivider(
          modifier = Modifier.fillMaxHeight(),
          thickness = 1.dp,
          color = financeColors.cashDivider
        )
        val netPrefix = if (state.monthNet < 0L) "-" else "+"
        CashInlineMetric(
          label = "Selisih",
          value = if (balanceVisible) "$netPrefix${formatRupiah(abs(state.monthNet))}" else "Rp•••••",
          valueColor = financeColors.onCashContainer,
          labelColor = financeColors.onCashContainer.copy(alpha = 0.78f),
          modifier = Modifier
            .weight(1f)
            .padding(start = 8.dp)
        )
      }
    }
  }
}

@Composable
private fun CashInlineMetric(
  label: String,
  value: String,
  valueColor: Color,
  labelColor: Color,
  modifier: Modifier = Modifier
) {
  Column(modifier = modifier) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = labelColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(
      text = value,
      style = MaterialTheme.typography.labelMedium.tabular(),
      fontWeight = FontWeight.ExtraBold,
      color = valueColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      autoSize = TextAutoSize.StepBased(
        minFontSize = 10.sp,
        maxFontSize = 13.sp,
        stepSize = 1.sp
      )
    )
  }
}

@Composable
private fun ObligationPocketCard(
  title: String,
  icon: ImageVector,
  countLabel: String,
  amount: Long,
  balanceVisible: Boolean,
  note: String,
  namesPreview: String,
  ctaLabel: String,
  showCta: Boolean,
  containerColor: Color,
  contentColor: Color,
  onCtaClick: () -> Unit
) {
  val financeColors = LocalFinanceColors.current

  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 186.dp),
    shape = RoundedCornerShape(24.dp),
    color = containerColor,
    border = BorderStroke(1.dp, financeColors.cardOutline)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(18.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(18.dp)
          )
          Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = contentColor
          )
        }
        Text(
          text = countLabel,
          style = MaterialTheme.typography.labelMedium.tabular(),
          color = contentColor.copy(alpha = 0.82f)
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      Text(
        text = if (balanceVisible) formatRupiah(amount) else "Rp••••••••",
        style = MaterialTheme.typography.displayLarge.tabular(),
        color = contentColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(
          minFontSize = 18.sp,
          maxFontSize = 32.sp,
          stepSize = 1.sp
        ),
        modifier = Modifier.fillMaxWidth()
      )

      Spacer(modifier = Modifier.height(8.dp))

      Text(
        text = note,
        style = MaterialTheme.typography.bodySmall,
        color = contentColor.copy(alpha = 0.88f)
      )

      Spacer(modifier = Modifier.height(14.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = namesPreview,
          style = MaterialTheme.typography.labelMedium,
          color = contentColor.copy(alpha = 0.92f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier
            .weight(1f)
            .padding(end = 10.dp)
        )
        if (showCta) {
          Surface(
            modifier = Modifier
              .heightIn(min = 44.dp)
              .clip(RoundedCornerShape(999.dp))
              .clickable(role = Role.Button, onClick = onCtaClick),
            shape = RoundedCornerShape(999.dp),
            color = contentColor
          ) {
            Box(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = ctaLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = containerColor
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CategoryBreakdownSection(
  categories: List<CategorySlice>,
  showAll: Boolean,
  onToggleShowAll: () -> Unit
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current
  val visible = if (showAll) categories else categories.take(5)
  val extraCount = (categories.size - 5).coerceAtLeast(0)
  val total = categories.sumOf { it.amount }

  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = "Pengeluaran bulan ini",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.ExtraBold,
        color = colorScheme.onBackground
      )
      Text(
        text = formatRupiah(total),
        style = MaterialTheme.typography.labelMedium.tabular(),
        color = colorScheme.onSurfaceVariant
      )
    }

    Spacer(modifier = Modifier.height(10.dp))

    visible.forEach { slice ->
      val pct = (slice.fraction * 100f).roundToInt()
      val tone = resolveCategoryTone(slice.color, financeColors.isDark)

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        CategoryIconBadge(
          iconKey = slice.iconKey,
          colorArgb = slice.color,
          size = 32.dp
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = slice.name,
              style = MaterialTheme.typography.titleSmall,
              color = colorScheme.onBackground,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
            )
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Text(
                text = formatRupiah(slice.amount),
                style = MaterialTheme.typography.labelMedium.tabular(),
                fontWeight = FontWeight.Bold,
                color = colorScheme.onBackground
              )
              Text(
                text = "$pct%",
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = colorScheme.onSurfaceVariant
              )
            }
          }
          Spacer(modifier = Modifier.height(5.dp))
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(7.dp)
              .clip(RoundedCornerShape(999.dp))
              .background(colorScheme.surfaceContainer)
          ) {
            Box(
              modifier = Modifier
                .fillMaxWidth(fraction = slice.fraction.coerceIn(0.04f, 1f))
                .fillMaxHeight()
                .clip(RoundedCornerShape(999.dp))
                .background(tone)
            )
          }
        }
      }
    }

    if (extraCount > 0) {
      Spacer(modifier = Modifier.height(8.dp))
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 44.dp)
          .clip(RoundedCornerShape(14.dp))
          .clickable(role = Role.Button, onClick = onToggleShowAll),
        shape = RoundedCornerShape(14.dp),
        color = colorScheme.surfaceContainer
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = if (showAll) "Tampilkan 5 teratas" else "+$extraCount kategori lainnya",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = colorScheme.onBackground
          )
        }
      }
    }
  }
}
