package com.financetracker.app.ui.entry

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.financetracker.app.data.AppDatabase
import com.financetracker.app.data.entity.Category
import com.financetracker.app.data.entity.TransactionType
import com.financetracker.app.ui.components.CategoryIconBadge
import com.financetracker.app.ui.components.MAX_NOTE_LENGTH
import com.financetracker.app.ui.components.ThousandsSeparatorVisualTransformation
import com.financetracker.app.ui.components.epochDayToDisplay
import com.financetracker.app.ui.components.epochDayToUtcMillis
import com.financetracker.app.ui.components.formatAmountInput
import com.financetracker.app.ui.components.formatRupiah
import com.financetracker.app.ui.components.parseAmount
import com.financetracker.app.ui.components.utcMillisToEpochDay
import com.financetracker.app.ui.theme.LocalFinanceColors
import com.financetracker.app.ui.theme.ManropeFontFamily
import com.financetracker.app.ui.theme.tabular

private data class QuickAmountChip(
  val amount: Long,
  val label: String
)

private val QUICK_ADD_CHIPS = listOf(
  QuickAmountChip(10_000L, "+10rb"),
  QuickAmountChip(25_000L, "+25rb"),
  QuickAmountChip(50_000L, "+50rb"),
  QuickAmountChip(100_000L, "+100rb")
)

private enum class EntryMode(
  val label: String,
  val transactionType: TransactionType,
  val paymentMethod: PaymentMethod
) {
  EXPENSE("Pengeluaran", TransactionType.EXPENSE, PaymentMethod.CASH),
  INCOME("Pemasukan", TransactionType.INCOME, PaymentMethod.CASH),
  PAYLATER("Paylater", TransactionType.EXPENSE, PaymentMethod.PAYLATER),
  RECEIVABLE("Piutang", TransactionType.INCOME, PaymentMethod.PAYLATER);

  companion object {
    fun from(type: TransactionType, method: PaymentMethod): EntryMode = when {
      method == PaymentMethod.CASH && type == TransactionType.EXPENSE -> EXPENSE
      method == PaymentMethod.CASH && type == TransactionType.INCOME -> INCOME
      method == PaymentMethod.PAYLATER && type == TransactionType.EXPENSE -> PAYLATER
      else -> RECEIVABLE
    }
  }
}

@Composable
fun AddEditTransactionRoute(
  transactionId: Long?,
  onBack: () -> Unit,
  onSaved: (SaveResult) -> Unit = { onBack() }
) {
  val context = LocalContext.current
  val viewModel: AddEditTransactionViewModel = viewModel(
    factory = viewModelFactory {
      initializer {
        val db = AppDatabase.getInstance(context.applicationContext)
        AddEditTransactionViewModel(
          transactionDao = db.transactionDao(),
          categoryDao = db.categoryDao(),
          debtDao = db.debtDao(),
          transactionId = transactionId,
          savedStateHandle = this.createSavedStateHandle()
        )
      }
    }
  )

  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val saveResult by viewModel.saveResult.collectAsStateWithLifecycle()
  val deleted by viewModel.deleted.collectAsStateWithLifecycle()

  LaunchedEffect(saveResult) {
    val result = saveResult ?: return@LaunchedEffect
    viewModel.consumeSaveResult()
    viewModel.onSaveHandled()
    onSaved(result)
  }

  LaunchedEffect(deleted) {
    if (deleted) {
      viewModel.onDeleteHandled()
      onBack()
    }
  }

  AddEditTransactionScreen(
    state = state,
    onBack = onBack,
    onModeSelected = viewModel::onModeSelected,
    onTypeSelected = viewModel::onTypeSelected,
    onAmountChange = viewModel::onAmountChange,
    onKeypadPress = viewModel::onKeypadPress,
    onQuickAdd = viewModel::onQuickAdd,
    onGoToStage = viewModel::goToStage,
    onAdvanceToStage2 = viewModel::advanceToStage2,
    onNoteChange = viewModel::onNoteChange,
    onProviderChange = viewModel::onProviderChange,
    onCategorySelected = viewModel::onCategorySelected,
    onSelectCategoryAndSaveCash = viewModel::selectCategoryAndSaveCash,
    onDateSelected = viewModel::onDateSelected,
    onDueDateSelected = viewModel::onDueDateSelected,
    onSave = viewModel::save,
    onDelete = viewModel::delete
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddEditTransactionScreen(
  state: EntryUiState,
  onBack: () -> Unit,
  onModeSelected: (TransactionType, PaymentMethod) -> Unit,
  onTypeSelected: (TransactionType) -> Unit,
  onAmountChange: (String) -> Unit,
  onKeypadPress: (String) -> Unit,
  onQuickAdd: (Long) -> Unit,
  onGoToStage: (Int) -> Unit,
  onAdvanceToStage2: () -> Unit,
  onNoteChange: (String) -> Unit,
  onProviderChange: (String) -> Unit,
  onCategorySelected: (Long) -> Unit,
  onSelectCategoryAndSaveCash: (Long) -> Unit,
  onDateSelected: (Long) -> Unit,
  onDueDateSelected: (Long) -> Unit,
  onSave: () -> Unit,
  onDelete: () -> Unit
) {
  var showDatePicker by rememberSaveable { mutableStateOf(false) }
  var showDueDatePicker by rememberSaveable { mutableStateOf(false) }
  var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }

  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current

  Surface(
    modifier = Modifier
      .fillMaxSize()
      .background(colorScheme.background)
      .imePadding(),
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    color = colorScheme.surface
  ) {
    if (state.isEditing) {
      EditTransactionContent(
        state = state,
        onBack = onBack,
        onTypeSelected = onTypeSelected,
        onAmountChange = onAmountChange,
        onQuickAdd = onQuickAdd,
        onNoteChange = onNoteChange,
        onCategorySelected = onCategorySelected,
        onOpenDatePicker = { showDatePicker = true },
        onSave = onSave,
        onRequestDelete = { showDeleteConfirm = true }
      )
    } else if (state.stage == 0) {
      NewEntryStage1Content(
        state = state,
        onBack = onBack,
        onModeSelected = onModeSelected,
        onQuickAdd = onQuickAdd,
        onKeypadPress = onKeypadPress,
        onNext = onAdvanceToStage2
      )
    } else {
      NewEntryStage2Content(
        state = state,
        onBackToStage1 = { onGoToStage(0) },
        onClose = onBack,
        onNoteChange = onNoteChange,
        onProviderChange = onProviderChange,
        onOpenDatePicker = { showDatePicker = true },
        onOpenDueDatePicker = { showDueDatePicker = true },
        onCategorySelected = onCategorySelected,
        onSelectCategoryAndSaveCash = onSelectCategoryAndSaveCash,
        onSave = onSave
      )
    }
  }

  if (showDatePicker) {
    val datePickerState = rememberDatePickerState(
      initialSelectedDateMillis = epochDayToUtcMillis(state.dateEpochDay)
    )
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      confirmButton = {
        TextButton(onClick = {
          datePickerState.selectedDateMillis?.let { onDateSelected(utcMillisToEpochDay(it)) }
          showDatePicker = false
        }) {
          Text("Pilih", color = colorScheme.primary)
        }
      },
      dismissButton = {
        TextButton(onClick = { showDatePicker = false }) {
          Text("Batal", color = colorScheme.onSurfaceVariant)
        }
      }
    ) {
      DatePicker(state = datePickerState)
    }
  }

  if (showDueDatePicker) {
    val dueDatePickerState = rememberDatePickerState(
      initialSelectedDateMillis = epochDayToUtcMillis(state.dueDateEpochDay)
    )
    DatePickerDialog(
      onDismissRequest = { showDueDatePicker = false },
      confirmButton = {
        TextButton(onClick = {
          dueDatePickerState.selectedDateMillis?.let { onDueDateSelected(utcMillisToEpochDay(it)) }
          showDueDatePicker = false
        }) {
          Text("Pilih", color = colorScheme.primary)
        }
      },
      dismissButton = {
        TextButton(onClick = { showDueDatePicker = false }) {
          Text("Batal", color = colorScheme.onSurfaceVariant)
        }
      }
    ) {
      DatePicker(state = dueDatePickerState)
    }
  }

  if (showDeleteConfirm) {
    AlertDialog(
      onDismissRequest = { showDeleteConfirm = false },
      containerColor = colorScheme.surface,
      titleContentColor = colorScheme.onSurface,
      textContentColor = colorScheme.onSurfaceVariant,
      title = {
        Text(
          text = "Hapus transaksi?",
          style = MaterialTheme.typography.titleLarge
        )
      },
      text = {
        Text(
          text = "Transaksi ini akan dihapus permanen dan tidak dapat dikembalikan.",
          style = MaterialTheme.typography.bodyMedium
        )
      },
      confirmButton = {
        TextButton(onClick = {
          showDeleteConfirm = false
          onDelete()
        }) {
          Text(
            text = "Hapus",
            color = financeColors.expense,
            fontWeight = FontWeight.Bold
          )
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteConfirm = false }) {
          Text("Batal", color = colorScheme.onSurfaceVariant)
        }
      }
    )
  }
}

@Composable
private fun SheetHandle() {
  val colorScheme = MaterialTheme.colorScheme
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .padding(top = 10.dp, bottom = 6.dp),
    contentAlignment = Alignment.Center
  ) {
    Box(
      modifier = Modifier
        .width(36.dp)
        .height(4.dp)
        .clip(CircleShape)
        .background(colorScheme.surfaceContainerHigh)
    )
  }
}

@Composable
private fun NewEntryStage1Content(
  state: EntryUiState,
  onBack: () -> Unit,
  onModeSelected: (TransactionType, PaymentMethod) -> Unit,
  onQuickAdd: (Long) -> Unit,
  onKeypadPress: (String) -> Unit,
  onNext: () -> Unit
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current
  val currentMode = EntryMode.from(state.transactionType, state.paymentMethod)
  val parsedAmount = parseAmount(state.amountText) ?: 0L
  val hasAmount = parsedAmount > 0L

  val displayAmount = if (state.amountText.isEmpty()) {
    "Rp0"
  } else {
    "Rp${formatAmountInput(state.amountText)}"
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp)
      .padding(bottom = 16.dp),
    verticalArrangement = Arrangement.SpaceBetween
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      SheetHandle()

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Catat transaksi",
          style = MaterialTheme.typography.titleLarge,
          color = colorScheme.onSurface
        )
        IconButton(onClick = onBack) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Tutup",
            tint = colorScheme.onSurfaceVariant
          )
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        EntryMode.entries.forEach { mode ->
          val selected = mode == currentMode
          val (activeBg, activeFg, activeBorder) = modeToneColors(mode)
          Surface(
            modifier = Modifier
              .heightIn(min = 40.dp)
              .clip(RoundedCornerShape(999.dp))
              .clickable(role = Role.Tab) {
                onModeSelected(mode.transactionType, mode.paymentMethod)
              },
            shape = RoundedCornerShape(999.dp),
            color = if (selected) activeBg else colorScheme.surfaceContainer,
            border = BorderStroke(
              width = if (selected) 1.5.dp else 1.dp,
              color = if (selected) activeBorder else financeColors.cardOutline
            )
          ) {
            Box(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = mode.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) activeFg else colorScheme.onSurfaceVariant,
                maxLines = 1
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = displayAmount,
          style = TextStyle(
            fontFamily = ManropeFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 44.sp,
            letterSpacing = (-1.0).sp,
            fontFeatureSettings = "tnum"
          ),
          color = if (hasAmount) colorScheme.onSurface else colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Ellipsis,
          textAlign = TextAlign.Center,
          autoSize = TextAutoSize.StepBased(
            minFontSize = 24.sp,
            maxFontSize = 44.sp,
            stepSize = 1.sp
          ),
          modifier = Modifier.fillMaxWidth()
        )
      }

      if (state.error != null) {
        Text(
          text = state.error,
          style = MaterialTheme.typography.bodySmall,
          color = financeColors.expense,
          textAlign = TextAlign.Center,
          modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
        )
      }
    }

    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        QUICK_ADD_CHIPS.forEach { chip ->
          Surface(
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 40.dp)
              .clip(RoundedCornerShape(999.dp))
              .clickable(role = Role.Button) { onQuickAdd(chip.amount) },
            shape = RoundedCornerShape(999.dp),
            color = colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, financeColors.cardOutline)
          ) {
            Box(
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = chip.label,
                style = MaterialTheme.typography.labelMedium.tabular(),
                color = colorScheme.onSurface,
                maxLines = 1
              )
            }
          }
        }
      }

      NumericKeypad(onKeyPress = onKeypadPress)

      Button(
        onClick = onNext,
        enabled = hasAmount,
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
        Text(
          text = "Lanjut",
          style = MaterialTheme.typography.labelLarge
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NumericKeypad(
  onKeyPress: (String) -> Unit
) {
  val colorScheme = MaterialTheme.colorScheme
  val rows = listOf(
    listOf("1", "2", "3"),
    listOf("4", "5", "6"),
    listOf("7", "8", "9"),
    listOf("000", "0", "BACKSPACE")
  )

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    rows.forEach { row ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        row.forEach { key ->
          val isBackspace = key == "BACKSPACE"
          val shape = RoundedCornerShape(16.dp)
          Box(
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .height(52.dp)
              .clip(shape)
              .background(colorScheme.surfaceContainer)
              .then(
                if (isBackspace) {
                  Modifier
                    .combinedClickable(
                      role = Role.Button,
                      onClick = { onKeyPress("BACKSPACE") },
                      onLongClick = { onKeyPress("CLEAR") }
                    )
                    .semantics { contentDescription = "Hapus angka" }
                } else {
                  Modifier.clickable(role = Role.Button) { onKeyPress(key) }
                }
              ),
            contentAlignment = Alignment.Center
          ) {
            if (isBackspace) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Backspace,
                contentDescription = null,
                tint = colorScheme.onSurface,
                modifier = Modifier.size(21.dp)
              )
            } else {
              Text(
                text = key,
                style = MaterialTheme.typography.headlineSmall.tabular(),
                color = colorScheme.onSurface
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun NewEntryStage2Content(
  state: EntryUiState,
  onBackToStage1: () -> Unit,
  onClose: () -> Unit,
  onNoteChange: (String) -> Unit,
  onProviderChange: (String) -> Unit,
  onOpenDatePicker: () -> Unit,
  onOpenDueDatePicker: () -> Unit,
  onCategorySelected: (Long) -> Unit,
  onSelectCategoryAndSaveCash: (Long) -> Unit,
  onSave: () -> Unit
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current
  val currentMode = EntryMode.from(state.transactionType, state.paymentMethod)
  val isPaylater = state.paymentMethod == PaymentMethod.PAYLATER
  val isReceivable = isPaylater && state.transactionType == TransactionType.INCOME
  val amount = parseAmount(state.amountText) ?: 0L
  val (pillBg, pillFg, _) = modeToneColors(currentMode)
  val filteredCategories = remember(state.categories, state.transactionType) {
    state.categories.filter { it.type == state.transactionType }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp)
  ) {
    SheetHandle()

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      IconButton(onClick = onBackToStage1) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = "Kembali ke nominal",
          tint = colorScheme.onSurface
        )
      }

      Row(
        modifier = Modifier
          .weight(1f)
          .heightIn(min = 44.dp)
          .clip(RoundedCornerShape(999.dp))
          .background(colorScheme.surfaceContainer)
          .clickable(role = Role.Button, onClick = onBackToStage1)
          .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = pillBg
        ) {
          Text(
            text = currentMode.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = pillFg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
          )
        }
        Text(
          text = formatRupiah(amount),
          style = MaterialTheme.typography.titleMedium.tabular(),
          color = colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      IconButton(onClick = onClose) {
        Icon(
          imageVector = Icons.Rounded.Close,
          contentDescription = "Tutup",
          tint = colorScheme.onSurfaceVariant
        )
      }
    }

    Column(
      modifier = Modifier
        .weight(1f)
        .verticalScroll(rememberScrollState())
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      if (isPaylater) {
        val boxBg = if (isReceivable) financeColors.receivableContainer else financeColors.paylaterContainer
        val boxInk = if (isReceivable) financeColors.onReceivableContainer else financeColors.onPaylaterContainer
        val providerPlaceholder = if (isReceivable) "Contoh: Budi, Andi" else "Contoh: SPaylater, GoPay Later"

        Surface(
          shape = RoundedCornerShape(20.dp),
          color = boxBg,
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = "Penyedia / nama",
                style = MaterialTheme.typography.labelMedium,
                color = boxInk
              )
              WarmTextInput(
                value = state.provider,
                onValueChange = onProviderChange,
                placeholder = providerPlaceholder,
                containerColor = colorScheme.surface
              )
            }

            HorizontalDivider(color = boxInk.copy(alpha = 0.16f), thickness = 1.dp)

            Row(
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button, onClick = onOpenDueDatePicker)
                .padding(vertical = 4.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "Jatuh tempo",
                style = MaterialTheme.typography.labelMedium,
                color = boxInk
              )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Text(
                  text = epochDayToDisplay(state.dueDateEpochDay),
                  style = MaterialTheme.typography.titleSmall.tabular(),
                  color = boxInk
                )
                Icon(
                  imageVector = Icons.Outlined.CalendarToday,
                  contentDescription = null,
                  tint = boxInk,
                  modifier = Modifier.size(16.dp)
                )
              }
            }
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Catatan (opsional)",
            style = MaterialTheme.typography.labelMedium,
            color = colorScheme.onSurfaceVariant
          )
          WarmTextInput(
            value = state.note,
            onValueChange = { onNoteChange(it.take(MAX_NOTE_LENGTH)) },
            placeholder = "Rincian cicilan atau talangan",
            containerColor = colorScheme.background
          )
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Surface(
            modifier = Modifier
              .heightIn(min = 44.dp)
              .clip(RoundedCornerShape(999.dp))
              .clickable(role = Role.Button, onClick = onOpenDatePicker),
            shape = RoundedCornerShape(999.dp),
            color = colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, financeColors.cardOutline)
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Icon(
                imageVector = Icons.Outlined.CalendarToday,
                contentDescription = "Pilih tanggal",
                tint = colorScheme.primary,
                modifier = Modifier.size(16.dp)
              )
              Text(
                text = epochDayToDisplay(state.dateEpochDay),
                style = MaterialTheme.typography.labelMedium.tabular(),
                color = colorScheme.onSurface,
                maxLines = 1
              )
            }
          }

          WarmTextInput(
            value = state.note,
            onValueChange = { onNoteChange(it.take(MAX_NOTE_LENGTH)) },
            placeholder = "Catatan (opsional)",
            containerColor = colorScheme.background,
            modifier = Modifier.weight(1f)
          )
        }
      }

      Text(
        text = if (isPaylater) {
          "Pilih kategori lalu simpan kewajiban"
        } else {
          "Pilih kategori untuk langsung menyimpan"
        },
        style = MaterialTheme.typography.bodySmall,
        color = colorScheme.onSurfaceVariant
      )

      CategoryGrid(
        categories = filteredCategories,
        selectedCategoryId = if (isPaylater) state.selectedCategoryId else null,
        onCategoryClick = { categoryId ->
          if (isPaylater) {
            onCategorySelected(categoryId)
          } else {
            onSelectCategoryAndSaveCash(categoryId)
          }
        }
      )

      if (state.error != null) {
        Text(
          text = state.error,
          style = MaterialTheme.typography.bodySmall,
          color = financeColors.expense
        )
      }

      if (isPaylater) {
        Button(
          onClick = onSave,
          shape = RoundedCornerShape(999.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = colorScheme.primary,
            contentColor = colorScheme.onPrimary
          ),
          contentPadding = PaddingValues(vertical = 14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
        ) {
          Text(
            text = "Simpan",
            style = MaterialTheme.typography.labelLarge
          )
        }
      }
    }
  }
}

@Composable
private fun EditTransactionContent(
  state: EntryUiState,
  onBack: () -> Unit,
  onTypeSelected: (TransactionType) -> Unit,
  onAmountChange: (String) -> Unit,
  onQuickAdd: (Long) -> Unit,
  onNoteChange: (String) -> Unit,
  onCategorySelected: (Long) -> Unit,
  onOpenDatePicker: () -> Unit,
  onSave: () -> Unit,
  onRequestDelete: () -> Unit
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val accent = if (state.transactionType == TransactionType.EXPENSE) {
    financeColors.expense
  } else {
    financeColors.income
  }
  val filteredCategories = remember(state.categories, state.transactionType) {
    state.categories.filter { it.type == state.transactionType }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp)
  ) {
    SheetHandle()

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        IconButton(onClick = onBack) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Kembali",
            tint = colorScheme.onSurface
          )
        }
        Text(
          text = "Edit transaksi",
          style = MaterialTheme.typography.titleLarge,
          color = colorScheme.onSurface
        )
      }

      Surface(
        modifier = Modifier
          .heightIn(min = 44.dp)
          .clip(RoundedCornerShape(999.dp))
          .clickable(role = Role.Button, onClick = onRequestDelete),
        shape = RoundedCornerShape(999.dp),
        color = financeColors.expenseSoft
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Icon(
            imageVector = Icons.Outlined.Delete,
            contentDescription = null,
            tint = financeColors.expense,
            modifier = Modifier.size(16.dp)
          )
          Text(
            text = "Hapus",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = financeColors.expense
          )
        }
      }
    }

    Column(
      modifier = Modifier
        .weight(1f)
        .verticalScroll(rememberScrollState())
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(999.dp))
          .background(colorScheme.surfaceContainer)
          .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        listOf(
          TransactionType.EXPENSE to "Pengeluaran",
          TransactionType.INCOME to "Pemasukan"
        ).forEach { (type, label) ->
          val selected = state.transactionType == type
          Surface(
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 40.dp)
              .clip(RoundedCornerShape(999.dp))
              .clickable(role = Role.Tab) { onTypeSelected(type) },
            shape = RoundedCornerShape(999.dp),
            color = if (selected) colorScheme.surface else Color.Transparent
          ) {
            Box(
              modifier = Modifier.padding(vertical = 8.dp),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) colorScheme.onSurface else colorScheme.onSurfaceVariant
              )
            }
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Nominal",
          style = MaterialTheme.typography.labelMedium,
          color = colorScheme.onSurfaceVariant
        )
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colorScheme.background)
            .border(1.dp, colorScheme.outline, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Rp",
            style = MaterialTheme.typography.headlineSmall.tabular(),
            color = accent
          )
          Spacer(modifier = Modifier.width(8.dp))
          BasicTextField(
            value = state.amountText,
            onValueChange = onAmountChange,
            visualTransformation = remember { ThousandsSeparatorVisualTransformation() },
            textStyle = TextStyle(
              fontFamily = ManropeFontFamily,
              fontSize = 26.sp,
              fontWeight = FontWeight.ExtraBold,
              fontFeatureSettings = "tnum",
              color = colorScheme.onSurface
            ),
            cursorBrush = SolidColor(colorScheme.primary),
            keyboardOptions = KeyboardOptions(
              keyboardType = KeyboardType.Number,
              imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { keyboardController?.hide() }),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { innerTextField ->
              Box {
                if (state.amountText.isEmpty()) {
                  Text(
                    text = "0",
                    style = TextStyle(
                      fontFamily = ManropeFontFamily,
                      fontSize = 26.sp,
                      fontWeight = FontWeight.ExtraBold,
                      fontFeatureSettings = "tnum",
                      color = colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                  )
                }
                innerTextField()
              }
            }
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          QUICK_ADD_CHIPS.forEach { chip ->
            Surface(
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 38.dp)
                .clip(RoundedCornerShape(999.dp))
                .clickable(role = Role.Button) { onQuickAdd(chip.amount) },
              shape = RoundedCornerShape(999.dp),
              color = colorScheme.surfaceContainer,
              border = BorderStroke(1.dp, financeColors.cardOutline)
            ) {
              Box(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = chip.label,
                  style = MaterialTheme.typography.labelMedium.tabular(),
                  color = colorScheme.onSurface,
                  maxLines = 1
                )
              }
            }
          }
        }
      }

      HorizontalDivider(color = financeColors.divider, thickness = 1.dp)

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(colorScheme.background)
          .border(1.dp, colorScheme.outline, RoundedCornerShape(14.dp))
          .clickable(role = Role.Button, onClick = onOpenDatePicker)
          .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Tanggal",
          style = MaterialTheme.typography.labelMedium,
          color = colorScheme.onSurfaceVariant
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Text(
            text = epochDayToDisplay(state.dateEpochDay),
            style = MaterialTheme.typography.titleSmall.tabular(),
            color = colorScheme.onSurface
          )
          Icon(
            imageVector = Icons.Outlined.CalendarToday,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
          )
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "Catatan (opsional)",
          style = MaterialTheme.typography.labelMedium,
          color = colorScheme.onSurfaceVariant
        )
        WarmTextInput(
          value = state.note,
          onValueChange = { onNoteChange(it.take(MAX_NOTE_LENGTH)) },
          placeholder = "Tambahkan catatan singkat",
          containerColor = colorScheme.background
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Kategori",
          style = MaterialTheme.typography.labelMedium,
          color = colorScheme.onSurfaceVariant
        )
        CategoryGrid(
          categories = filteredCategories,
          selectedCategoryId = state.selectedCategoryId,
          onCategoryClick = onCategorySelected
        )
      }

      if (state.error != null) {
        Text(
          text = state.error,
          style = MaterialTheme.typography.bodySmall,
          color = financeColors.expense
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Surface(
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(role = Role.Button, onClick = onBack),
          shape = RoundedCornerShape(999.dp),
          color = colorScheme.surfaceContainer
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = "Batal",
              style = MaterialTheme.typography.labelLarge,
              color = colorScheme.onSurface
            )
          }
        }

        Button(
          onClick = onSave,
          shape = RoundedCornerShape(999.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = colorScheme.primary,
            contentColor = colorScheme.onPrimary
          ),
          contentPadding = PaddingValues(vertical = 14.dp),
          modifier = Modifier
            .weight(1.6f)
            .heightIn(min = 50.dp)
        ) {
          Text(
            text = "Simpan perubahan",
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
    }
  }
}

@Composable
private fun WarmTextInput(
  value: String,
  onValueChange: (String) -> Unit,
  placeholder: String,
  containerColor: Color,
  modifier: Modifier = Modifier
) {
  val colorScheme = MaterialTheme.colorScheme
  val keyboardController = LocalSoftwareKeyboardController.current

  Box(
    modifier = modifier
      .fillMaxWidth()
      .heightIn(min = 44.dp)
      .clip(RoundedCornerShape(14.dp))
      .background(containerColor)
      .border(1.dp, colorScheme.outline, RoundedCornerShape(14.dp))
      .padding(horizontal = 12.dp, vertical = 11.dp),
    contentAlignment = Alignment.CenterStart
  ) {
    BasicTextField(
      value = value,
      onValueChange = onValueChange,
      textStyle = MaterialTheme.typography.bodyMedium.copy(color = colorScheme.onSurface),
      cursorBrush = SolidColor(colorScheme.primary),
      singleLine = true,
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
      keyboardActions = KeyboardActions(onDone = { keyboardController?.hide() }),
      modifier = Modifier.fillMaxWidth(),
      decorationBox = { innerTextField ->
        Box {
          if (value.isEmpty()) {
            Text(
              text = placeholder,
              style = MaterialTheme.typography.bodyMedium,
              color = colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          innerTextField()
        }
      }
    )
  }
}

@Composable
private fun CategoryGrid(
  categories: List<Category>,
  selectedCategoryId: Long?,
  onCategoryClick: (Long) -> Unit
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current

  if (categories.isEmpty()) {
    Text(
      text = "Belum ada kategori untuk jenis ini",
      style = MaterialTheme.typography.bodySmall,
      color = colorScheme.onSurfaceVariant
    )
    return
  }

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    categories.chunked(3).forEach { rowItems ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        rowItems.forEach { category ->
          val selected = category.id == selectedCategoryId
          Surface(
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 86.dp)
              .clip(RoundedCornerShape(18.dp))
              .clickable(role = Role.Button) { onCategoryClick(category.id) },
            shape = RoundedCornerShape(18.dp),
            color = if (selected) colorScheme.primaryContainer else colorScheme.background,
            border = BorderStroke(
              width = if (selected) 1.5.dp else 1.dp,
              color = if (selected) colorScheme.primary else financeColors.cardOutline
            )
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
            ) {
              CategoryIconBadge(
                iconKey = category.icon,
                colorArgb = category.color,
                size = 38.dp
              )
              Text(
                text = category.name,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
              )
            }
          }
        }
        repeat(3 - rowItems.size) {
          Spacer(modifier = Modifier.weight(1f))
        }
      }
    }
  }
}

@Composable
private fun modeToneColors(mode: EntryMode): Triple<Color, Color, Color> {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current
  return when (mode) {
    EntryMode.EXPENSE -> Triple(
      financeColors.expenseSoft,
      financeColors.expense,
      financeColors.expense.copy(alpha = 0.35f)
    )
    EntryMode.INCOME -> Triple(
      colorScheme.primaryContainer,
      colorScheme.onPrimaryContainer,
      colorScheme.primary.copy(alpha = 0.35f)
    )
    EntryMode.PAYLATER -> Triple(
      financeColors.paylaterContainer,
      financeColors.onPaylaterContainer,
      financeColors.paylaterRing
    )
    EntryMode.RECEIVABLE -> Triple(
      financeColors.receivableContainer,
      financeColors.onReceivableContainer,
      financeColors.receivableRing
    )
  }
}
