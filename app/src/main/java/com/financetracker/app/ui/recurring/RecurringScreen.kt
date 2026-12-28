package com.financetracker.app.ui.recurring

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.financetracker.app.data.AppDatabase
import com.financetracker.app.data.entity.Category
import com.financetracker.app.data.entity.RecurringFrequency
import com.financetracker.app.data.entity.RecurringItem
import com.financetracker.app.data.entity.TransactionType
import com.financetracker.app.ui.components.CategoryChip
import com.financetracker.app.ui.components.CategoryIconBadge
import com.financetracker.app.ui.components.EmptyState
import com.financetracker.app.ui.components.ThousandsSeparatorVisualTransformation
import com.financetracker.app.ui.components.TypeToggle
import com.financetracker.app.ui.components.WarmPocketDatePickerDialog
import com.financetracker.app.ui.components.digitsOnly
import com.financetracker.app.ui.components.epochDayToDisplay
import com.financetracker.app.ui.components.formatRupiah
import com.financetracker.app.ui.components.parseAmount
import com.financetracker.app.ui.components.todayEpochDay
import com.financetracker.app.ui.theme.LocalFinanceColors
import com.financetracker.app.ui.theme.tabular

@Composable
fun RecurringRoute(onBack: () -> Unit) {
  val context = LocalContext.current
  val viewModel: RecurringViewModel = viewModel(
    factory = viewModelFactory {
      initializer {
        val db = AppDatabase.getInstance(context.applicationContext)
        RecurringViewModel(
          context = context.applicationContext,
          recurringItemDao = db.recurringItemDao(),
          categoryDao = db.categoryDao()
        )
      }
    }
  )
  val state by viewModel.uiState.collectAsStateWithLifecycle()

  RecurringScreen(
    state = state,
    onBack = onBack,
    onAdd = viewModel::add,
    onUpdate = viewModel::update,
    onDelete = viewModel::delete,
    onDismissMessage = viewModel::dismissMessage
  )
}

private data class PendingReminderSave(
  val editingId: Long?,
  val amount: Long,
  val categoryId: Long,
  val frequency: RecurringFrequency,
  val nextDueDate: Long
)

private val PendingReminderSaveSaver = listSaver<PendingReminderSave?, Any>(
  save = { pending ->
    if (pending == null) {
      emptyList()
    } else {
      listOf(
        pending.editingId ?: -1L,
        pending.amount,
        pending.categoryId,
        pending.frequency.name,
        pending.nextDueDate
      )
    }
  },
  restore = { list ->
    if (list.size < 5) {
      null
    } else {
      val editingId = (list[0] as? Long)?.takeIf { it >= 0L }
      val amount = list[1] as Long
      val categoryId = list[2] as Long
      val frequency = runCatching { RecurringFrequency.valueOf(list[3] as String) }
        .getOrDefault(RecurringFrequency.MONTHLY)
      val nextDueDate = list[4] as Long
      PendingReminderSave(editingId, amount, categoryId, frequency, nextDueDate)
    }
  }
)

@Composable
private fun RecurringScreen(
  state: RecurringUiState,
  onBack: () -> Unit,
  onAdd: (Long, Long, RecurringFrequency, Long) -> Unit,
  onUpdate: (RecurringItem, Long, Long, RecurringFrequency, Long) -> Unit,
  onDelete: (RecurringItem) -> Unit,
  onDismissMessage: () -> Unit
) {
  val context = LocalContext.current
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current

  var adding by rememberSaveable { mutableStateOf(false) }
  var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
  val editing = editingId?.let { id -> state.rows.firstOrNull { it.item.id == id } }
  var deleteTargetId by rememberSaveable { mutableStateOf<Long?>(null) }
  val deleteTarget = deleteTargetId?.let { id -> state.rows.firstOrNull { it.item.id == id } }
  var pendingSave by rememberSaveable(stateSaver = PendingReminderSaveSaver) {
    mutableStateOf<PendingReminderSave?>(null)
  }
  var readyToCommitPending by rememberSaveable { mutableStateOf(false) }
  var permissionWarning by rememberSaveable { mutableStateOf<String?>(null) }
  val snackbarHostState = remember { SnackbarHostState() }
  val activeMessage = state.errorMessage ?: state.warningMessage ?: permissionWarning

  LaunchedEffect(activeMessage) {
    val msg = activeMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(message = msg, withDismissAction = true)
    if (state.errorMessage != null || state.warningMessage != null) {
      onDismissMessage()
    } else {
      permissionWarning = null
    }
  }

  fun commitSave(save: PendingReminderSave): Boolean {
    if (save.editingId == null) {
      onAdd(save.amount, save.categoryId, save.frequency, save.nextDueDate)
      return true
    }
    val existingItem = state.rows.firstOrNull { it.item.id == save.editingId }?.item ?: return false
    onUpdate(existingItem, save.amount, save.categoryId, save.frequency, save.nextDueDate)
    return true
  }

  LaunchedEffect(pendingSave, readyToCommitPending, state.isLoaded, state.rows) {
    val save = pendingSave ?: return@LaunchedEffect
    if (!readyToCommitPending) return@LaunchedEffect
    if (save.editingId != null && !state.isLoaded) return@LaunchedEffect
    commitSave(save)
    pendingSave = null
    readyToCommitPending = false
  }

  val permissionLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission()
  ) { granted ->
    if (!granted) {
      permissionWarning =
        "Izin notifikasi ditolak. Pengingat tetap disimpan, tetapi notifikasi tidak akan muncul."
    }
    if (pendingSave != null) {
      readyToCommitPending = true
    }
  }

  fun runSave(save: PendingReminderSave) {
    val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
      PackageManager.PERMISSION_GRANTED
    if (needsPermission) {
      pendingSave = save
      readyToCommitPending = false
      permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    } else {
      commitSave(save)
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(colorScheme.background)
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp)
    ) {
      item(key = "header") {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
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
              text = "Pengingat",
              style = MaterialTheme.typography.headlineMedium,
              color = colorScheme.onBackground
            )
          }

          Surface(
            shape = RoundedCornerShape(999.dp),
            color = colorScheme.primary,
            modifier = Modifier
              .heightIn(min = 44.dp)
              .clip(RoundedCornerShape(999.dp))
              .clickable(role = Role.Button) { adding = true }
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                tint = colorScheme.onPrimary,
                modifier = Modifier.size(16.dp)
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "Baru",
                style = MaterialTheme.typography.labelLarge,
                color = colorScheme.onPrimary
              )
            }
          }
        }
      }

      item(key = "caption") {
        Text(
          text = "Alarm lokal pukul 09.00 mengingatkan tanggal jatuh tempo tanpa membuat transaksi otomatis.",
          style = MaterialTheme.typography.bodySmall,
          color = colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(bottom = 14.dp)
        )
      }

      if (state.isLoaded && state.rows.isEmpty()) {
        item(key = "empty") {
          EmptyState(
            message = "Belum ada pengingat rutin",
            cta = "Tambahkan pengingat agar tagihan atau pemasukan berkala tidak terlewat.",
            icon = Icons.Outlined.Notifications,
            actionLabel = "Tambah pengingat",
            onAction = { adding = true }
          )
        }
      } else {
        itemsIndexed(state.rows, key = { _, row -> row.item.id }) { index, row ->
          RecurringRowItem(
            row = row,
            showDivider = index < state.rows.lastIndex,
            onEdit = { editingId = row.item.id },
            onDelete = { deleteTargetId = row.item.id }
          )
        }
      }
    }

    SnackbarHost(
      hostState = snackbarHostState,
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(16.dp)
    ) { data ->
      Snackbar(
        snackbarData = data,
        shape = RoundedCornerShape(16.dp),
        containerColor = if (state.errorMessage != null) financeColors.expenseSoft else colorScheme.inverseSurface,
        contentColor = if (state.errorMessage != null) financeColors.expense else colorScheme.inverseOnSurface,
        dismissActionContentColor = if (state.errorMessage != null) financeColors.expense else colorScheme.inverseOnSurface
      )
    }
  }

  if (adding || editing != null) {
    val editingRow = editing
    AddEditReminderDialog(
      editingRow = editingRow,
      allCategories = state.categories,
      onDismiss = {
        adding = false
        editingId = null
      },
      onSave = { amount, categoryId, frequency, nextDueDate ->
        runSave(
          PendingReminderSave(
            editingId = editingRow?.item?.id,
            amount = amount,
            categoryId = categoryId,
            frequency = frequency,
            nextDueDate = nextDueDate
          )
        )
        adding = false
        editingId = null
      }
    )
  }

  val target = deleteTarget
  if (target != null) {
    AlertDialog(
      onDismissRequest = { deleteTargetId = null },
      shape = RoundedCornerShape(26.dp),
      containerColor = colorScheme.surface,
      titleContentColor = colorScheme.onBackground,
      textContentColor = colorScheme.onSurfaceVariant,
      confirmButton = {
        TextButton(onClick = {
          onDelete(target.item)
          deleteTargetId = null
        }) {
          Text(
            text = "Hapus",
            style = MaterialTheme.typography.labelLarge,
            color = financeColors.expense,
            fontWeight = FontWeight.Bold
          )
        }
      },
      dismissButton = {
        TextButton(onClick = { deleteTargetId = null }) {
          Text(
            text = "Batal",
            style = MaterialTheme.typography.labelLarge,
            color = colorScheme.onSurfaceVariant
          )
        }
      },
      title = {
        Text(
          text = "Hapus pengingat?",
          style = MaterialTheme.typography.titleLarge
        )
      },
      text = {
        Text(
          text = "Pengingat ini akan dibatalkan dan tidak dapat dikembalikan. Transaksi yang sudah ada tidak akan dihapus.",
          style = MaterialTheme.typography.bodyMedium
        )
      }
    )
  }
}

@Composable
private fun RecurringRowItem(
  row: RecurringRow,
  showDivider: Boolean,
  onEdit: () -> Unit,
  onDelete: () -> Unit
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current
  val category = row.category

  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 64.dp)
        .padding(vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      CategoryIconBadge(
        iconKey = category?.icon ?: "",
        colorArgb = category?.color ?: 0xFF8A8A8AL,
        size = 40.dp
      )
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = category?.name ?: "Kategori tidak diketahui",
          style = MaterialTheme.typography.titleSmall,
          color = colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = "${formatRupiah(row.item.amount)} · ${row.item.frequency.label} · Jatuh tempo ${epochDayToDisplay(row.item.nextDueDate)}",
          style = MaterialTheme.typography.bodySmall.tabular(),
          color = colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )
      }
      IconButton(onClick = onEdit) {
        Icon(
          imageVector = Icons.Outlined.Edit,
          contentDescription = "Edit",
          tint = colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp)
        )
      }
      IconButton(onClick = onDelete) {
        Icon(
          imageVector = Icons.Outlined.Delete,
          contentDescription = "Hapus",
          tint = financeColors.expense,
          modifier = Modifier.size(20.dp)
        )
      }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddEditReminderDialog(
  editingRow: RecurringRow?,
  allCategories: List<Category>,
  onDismiss: () -> Unit,
  onSave: (Long, Long, RecurringFrequency, Long) -> Unit
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current
  val editing = editingRow?.item
  val categoryType = editingRow?.category?.type

  var typeInput by rememberSaveable { mutableStateOf(categoryType ?: TransactionType.EXPENSE) }
  var amountInput by rememberSaveable {
    mutableStateOf(if (editing != null) editing.amount.toString() else "")
  }
  var categoryId by rememberSaveable {
    mutableStateOf(editing?.categoryId ?: allCategories.firstOrNull { it.type == TransactionType.EXPENSE }?.id)
  }
  var frequencyInput by rememberSaveable {
    mutableStateOf(editing?.frequency ?: RecurringFrequency.MONTHLY)
  }
  var nextDueInput by rememberSaveable {
    mutableStateOf(editing?.nextDueDate ?: todayEpochDay())
  }
  var showDatePicker by rememberSaveable { mutableStateOf(false) }
  var error by rememberSaveable { mutableStateOf<String?>(null) }

  val amountVisualTransformation = remember { ThousandsSeparatorVisualTransformation() }

  fun attemptSave() {
    val amount = parseAmount(amountInput)
    val selectedCategoryId = categoryId
    when {
      amount == null || amount <= 0 -> error = "Masukkan nominal lebih dari nol"
      selectedCategoryId == null -> error = "Pilih kategori terlebih dahulu"
      nextDueInput < todayEpochDay() -> error = "Tanggal jatuh tempo tidak boleh di masa lalu"
      else -> onSave(amount, selectedCategoryId, frequencyInput, nextDueInput)
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(26.dp),
    containerColor = colorScheme.surface,
    titleContentColor = colorScheme.onBackground,
    textContentColor = colorScheme.onSurfaceVariant,
    confirmButton = {
      TextButton(onClick = ::attemptSave) {
        Text(
          text = "Simpan",
          style = MaterialTheme.typography.labelLarge,
          color = colorScheme.primary,
          fontWeight = FontWeight.Bold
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
    },
    title = {
      Text(
        text = if (editing != null) "Edit pengingat" else "Pengingat baru",
        style = MaterialTheme.typography.titleLarge,
        color = colorScheme.onBackground
      )
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        if (categoryType == null) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = "Tipe",
              style = MaterialTheme.typography.labelMedium,
              color = colorScheme.onSurfaceVariant
            )
            TypeToggle(
              selected = typeInput,
              onSelected = {
                typeInput = it
                categoryId = allCategories.firstOrNull { c -> c.type == it }?.id
                error = null
              }
            )
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Nominal",
            style = MaterialTheme.typography.labelMedium,
            color = colorScheme.onSurfaceVariant
          )
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = colorScheme.background,
            border = BorderStroke(1.dp, colorScheme.outline),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "Rp",
                style = MaterialTheme.typography.titleSmall,
                color = colorScheme.primary
              )
              Spacer(modifier = Modifier.width(8.dp))
              BasicTextField(
                value = amountInput,
                onValueChange = {
                  amountInput = digitsOnly(it)
                  error = null
                },
                visualTransformation = amountVisualTransformation,
                textStyle = MaterialTheme.typography.titleSmall.tabular().copy(
                  color = colorScheme.onBackground
                ),
                cursorBrush = SolidColor(colorScheme.primary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { innerTextField ->
                  if (amountInput.isEmpty()) {
                    Text(
                      text = "0",
                      style = MaterialTheme.typography.titleSmall.tabular(),
                      color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                  }
                  innerTextField()
                }
              )
            }
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Kategori",
            style = MaterialTheme.typography.labelMedium,
            color = colorScheme.onSurfaceVariant
          )
          val available = allCategories.filter { it.type == typeInput }
          if (available.isEmpty()) {
            val typeLabel = if (typeInput == TransactionType.EXPENSE) "pengeluaran" else "pemasukan"
            Text(
              text = "Belum ada kategori $typeLabel",
              style = MaterialTheme.typography.bodySmall,
              color = colorScheme.onSurfaceVariant
            )
          } else {
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              available.forEach { cat ->
                CategoryChip(
                  category = cat,
                  selected = cat.id == categoryId,
                  selectedBorderColor = colorScheme.primary,
                  onClick = {
                    categoryId = cat.id
                    error = null
                  }
                )
              }
            }
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Frekuensi",
            style = MaterialTheme.typography.labelMedium,
            color = colorScheme.onSurfaceVariant
          )
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            RecurringFrequency.entries.forEach { freq ->
              val selected = frequencyInput == freq
              Surface(
                modifier = Modifier
                  .heightIn(min = 44.dp)
                  .clip(RoundedCornerShape(999.dp))
                  .clickable(role = Role.RadioButton) { frequencyInput = freq },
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
                    text = freq.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) colorScheme.onPrimaryContainer else colorScheme.onBackground,
                    textAlign = TextAlign.Center
                  )
                }
              }
            }
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Jatuh tempo berikutnya",
            style = MaterialTheme.typography.labelMedium,
            color = colorScheme.onSurfaceVariant
          )
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .clip(RoundedCornerShape(14.dp))
              .clickable(role = Role.Button) { showDatePicker = true },
            shape = RoundedCornerShape(14.dp),
            color = colorScheme.background,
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
                text = epochDayToDisplay(nextDueInput),
                style = MaterialTheme.typography.bodyMedium.tabular(),
                color = colorScheme.onBackground
              )
              Icon(
                imageVector = Icons.Outlined.CalendarToday,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(18.dp)
              )
            }
          }
        }

        Text(
          text = "Transaksi tidak dibuat otomatis. Pengingat hanya mengirim notifikasi agar Anda mencatatnya secara manual.",
          style = MaterialTheme.typography.bodySmall,
          color = colorScheme.onSurfaceVariant
        )

        if (error != null) {
          Text(
            text = error.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = financeColors.expense
          )
        }
      }
    }
  )

  if (showDatePicker) {
    WarmPocketDatePickerDialog(
      initialEpochDay = nextDueInput,
      onDateSelected = {
        nextDueInput = it
        error = null
      },
      onDismiss = { showDatePicker = false },
      title = "Pilih tanggal jatuh tempo"
    )
  }
}
