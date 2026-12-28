package com.financetracker.app.ui.categories

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.financetracker.app.data.AppDatabase
import com.financetracker.app.data.entity.Category
import com.financetracker.app.data.entity.TransactionType
import com.financetracker.app.ui.components.CATEGORY_ICON_KEYS
import com.financetracker.app.ui.components.CategoryChip
import com.financetracker.app.ui.components.CategoryIconBadge
import com.financetracker.app.ui.components.EmptyState
import com.financetracker.app.ui.components.MAX_CATEGORY_NAME_LENGTH
import com.financetracker.app.ui.components.TypeToggle
import com.financetracker.app.ui.components.iconKeyToVector
import com.financetracker.app.ui.theme.LocalFinanceColors
import com.financetracker.app.ui.theme.resolveCategoryTone
import com.financetracker.app.ui.theme.tabular

private val CATEGORY_PALETTE = listOf(
  0xFF1B5543, 0xFF276A54, 0xFF266B77, 0xFF3761A5, 0xFF4245B3,
  0xFF793CB3, 0xFFA03D6E, 0xFFA5384B, 0xFF8B682D
)

@Composable
fun CategoriesRoute() {
  val context = LocalContext.current
  val viewModel: CategoriesViewModel = viewModel(
    factory = viewModelFactory {
      initializer {
        val db = AppDatabase.getInstance(context.applicationContext)
        CategoriesViewModel(categoryDao = db.categoryDao())
      }
    }
  )
  val state by viewModel.uiState.collectAsStateWithLifecycle()

  CategoriesScreen(
    state = state,
    onAdd = viewModel::add,
    onUpdate = viewModel::update,
    onDelete = viewModel::delete,
    onClearError = viewModel::clearError
  )
}

@Composable
private fun CategoriesScreen(
  state: CategoriesUiState,
  onAdd: (String, TransactionType, Long, String) -> Unit,
  onUpdate: (Category) -> Unit,
  onDelete: (Category, Long?) -> Unit,
  onClearError: () -> Unit
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current

  var adding by rememberSaveable { mutableStateOf(false) }
  var editingCategoryId by rememberSaveable { mutableStateOf<Long?>(null) }
  val editing = editingCategoryId?.let { id ->
    (state.expense + state.income).firstOrNull { it.category.id == id }?.category
  }
  var deleteTargetCategoryId by rememberSaveable { mutableStateOf<Long?>(null) }
  val deleteTarget = deleteTargetCategoryId?.let { id ->
    (state.expense + state.income).firstOrNull { it.category.id == id }
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .background(colorScheme.background),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 28.dp)
  ) {
    item(key = "header") {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Kategori",
          style = MaterialTheme.typography.headlineMedium,
          color = colorScheme.onBackground
        )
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
              text = "Tambah",
              style = MaterialTheme.typography.labelLarge,
              color = colorScheme.onPrimary
            )
          }
        }
      }
    }

    if (state.isLoaded && state.expense.isEmpty() && state.income.isEmpty()) {
      item(key = "empty") {
        EmptyState(
          message = "Belum ada kategori",
          cta = "Buat kategori pengeluaran atau pemasukan untuk mengelompokkan catatan keuangan Anda.",
          icon = Icons.Outlined.Category,
          actionLabel = "Tambah kategori",
          onAction = { adding = true }
        )
      }
    }

    if (state.expense.isNotEmpty()) {
      item(key = "expense_header") {
        CategorySectionHeader(
          label = "Pengeluaran",
          count = state.expense.size,
          showTopDivider = false
        )
      }
      itemsIndexed(state.expense, key = { _, row -> row.category.id }) { index, row ->
        CategoryRowItem(
          row = row,
          showDivider = index < state.expense.lastIndex,
          onEdit = { editingCategoryId = row.category.id },
          onDelete = { deleteTargetCategoryId = row.category.id }
        )
      }
    }

    if (state.income.isNotEmpty()) {
      item(key = "income_header") {
        CategorySectionHeader(
          label = "Pemasukan",
          count = state.income.size,
          showTopDivider = state.expense.isNotEmpty()
        )
      }
      itemsIndexed(state.income, key = { _, row -> row.category.id }) { index, row ->
        CategoryRowItem(
          row = row,
          showDivider = index < state.income.lastIndex,
          onEdit = { editingCategoryId = row.category.id },
          onDelete = { deleteTargetCategoryId = row.category.id }
        )
      }
    }
  }

  if (adding || editing != null) {
    AddEditCategoryDialog(
      editing = editing,
      existingNamesForType = { type -> sameTypeNames(state, type, excludeId = editing?.id) },
      onDismiss = {
        adding = false
        editingCategoryId = null
      },
      onSave = { name, type, color, icon ->
        if (editing != null) {
          onUpdate(editing.copy(name = name, color = color, icon = icon))
        } else {
          onAdd(name, type, color, icon)
        }
        adding = false
        editingCategoryId = null
      }
    )
  }

  val target = deleteTarget
  if (target != null) {
    val sameType = if (target.category.type == TransactionType.EXPENSE) state.expense else state.income
    val others = sameType.filter { it.category.id != target.category.id }
    val referenceSummary = formatReferenceBreakdown(target)
    when {
      target.totalReferences == 0 -> ConfirmDeleteDialog(
        categoryName = target.category.name,
        isLastOfType = sameType.size == 1,
        typeLabel = typeLabel(target.category.type),
        onDismiss = { deleteTargetCategoryId = null },
        onConfirm = {
          onDelete(target.category, null)
          deleteTargetCategoryId = null
        }
      )

      others.isEmpty() -> BlockedDeleteDialog(
        categoryName = target.category.name,
        referenceSummary = referenceSummary,
        typeLabel = typeLabel(target.category.type),
        onDismiss = { deleteTargetCategoryId = null }
      )

      else -> ReassignDeleteDialog(
        categoryName = target.category.name,
        referenceSummary = referenceSummary,
        targets = others.map { it.category },
        onDismiss = { deleteTargetCategoryId = null },
        onConfirm = { newId ->
          onDelete(target.category, newId)
          deleteTargetCategoryId = null
        }
      )
    }
  }

  if (state.errorMessage != null) {
    AlertDialog(
      onDismissRequest = onClearError,
      shape = RoundedCornerShape(24.dp),
      containerColor = colorScheme.surface,
      titleContentColor = financeColors.expense,
      textContentColor = colorScheme.onSurfaceVariant,
      confirmButton = {
        TextButton(onClick = onClearError) {
          Text(
            text = "OK",
            style = MaterialTheme.typography.labelLarge,
            color = colorScheme.primary
          )
        }
      },
      title = {
        Text(
          text = "Operasi gagal",
          style = MaterialTheme.typography.titleLarge
        )
      },
      text = {
        Text(
          text = state.errorMessage,
          style = MaterialTheme.typography.bodyMedium
        )
      }
    )
  }
}

internal fun sameTypeNames(state: CategoriesUiState, type: TransactionType, excludeId: Long?): Set<String> {
  val rows = if (type == TransactionType.EXPENSE) state.expense else state.income
  return rows
    .filter { it.category.id != excludeId }
    .map { it.category.name.trim().lowercase() }
    .toSet()
}

private fun typeLabel(type: TransactionType): String =
  if (type == TransactionType.EXPENSE) "pengeluaran" else "pemasukan"

private fun formatReferenceBreakdown(row: CategoryRow): String {
  val parts = buildList {
    if (row.transactionCount > 0) add("${row.transactionCount} transaksi")
    if (row.recurringCount > 0) add("${row.recurringCount} pengingat")
    if (row.debtCount > 0) add("${row.debtCount} kewajiban")
  }
  return when (parts.size) {
    0 -> "0 data"
    1 -> parts[0]
    2 -> "${parts[0]} dan ${parts[1]}"
    else -> "${parts[0]}, ${parts[1]}, dan ${parts[2]}"
  }
}

private fun formatRowUsage(row: CategoryRow): String {
  val usage = if (row.totalReferences > 0) {
    listOfNotNull(
      row.transactionCount.takeIf { it > 0 }?.let { "$it transaksi" },
      row.recurringCount.takeIf { it > 0 }?.let { "$it pengingat" },
      row.debtCount.takeIf { it > 0 }?.let { "$it kewajiban" }
    ).joinToString(" · ")
  } else {
    "Belum digunakan"
  }
  return if (row.isDefault) "Bawaan · $usage" else usage
}

private fun iconKeyContentDescription(key: String): String = when (key) {
  "payments" -> "Ikon gaji dan pembayaran"
  "home" -> "Ikon rumah dan hunian"
  "shopping_cart" -> "Ikon belanja"
  "restaurant" -> "Ikon makanan dan minuman"
  "directions_car" -> "Ikon transportasi"
  "movie" -> "Ikon hiburan"
  "bolt" -> "Ikon listrik dan tagihan"
  "devices" -> "Ikon teknologi dan langganan"
  "medical_services" -> "Ikon kesehatan"
  else -> "Ikon kategori"
}

@Composable
private fun CategorySectionHeader(
  label: String,
  count: Int,
  showTopDivider: Boolean
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current

  Column(modifier = Modifier.fillMaxWidth()) {
    if (showTopDivider) {
      HorizontalDivider(
        modifier = Modifier.padding(top = 18.dp, bottom = 16.dp),
        thickness = 1.dp,
        color = financeColors.divider
      )
    }
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 6.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.titleMedium,
        color = colorScheme.onBackground
      )
      Text(
        text = "$count kategori",
        style = MaterialTheme.typography.labelMedium.tabular(),
        color = colorScheme.onSurfaceVariant
      )
    }
  }
}

@Composable
private fun CategoryRowItem(
  row: CategoryRow,
  showDivider: Boolean,
  onEdit: () -> Unit,
  onDelete: () -> Unit
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current

  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      CategoryIconBadge(
        iconKey = row.category.icon,
        colorArgb = row.category.color,
        size = 40.dp
      )
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = row.category.name,
          style = MaterialTheme.typography.titleSmall,
          color = colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = formatRowUsage(row),
          style = MaterialTheme.typography.bodySmall.tabular(),
          color = colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
      IconButton(onClick = onEdit) {
        Icon(
          imageVector = Icons.Outlined.Edit,
          contentDescription = "Edit ${row.category.name}",
          tint = colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp)
        )
      }
      IconButton(onClick = onDelete) {
        Icon(
          imageVector = Icons.Outlined.Delete,
          contentDescription = "Hapus ${row.category.name}",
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
private fun AddEditCategoryDialog(
  editing: Category?,
  existingNamesForType: (TransactionType) -> Set<String>,
  onDismiss: () -> Unit,
  onSave: (String, TransactionType, Long, String) -> Unit
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current

  val isEditing = editing != null
  val fixedType = editing?.type
  var nameInput by rememberSaveable { mutableStateOf(editing?.name ?: "") }
  var typeInput by rememberSaveable { mutableStateOf(editing?.type ?: TransactionType.EXPENSE) }
  var colorInput by rememberSaveable { mutableStateOf(editing?.color ?: CATEGORY_PALETTE.first()) }
  var iconInput by rememberSaveable {
    mutableStateOf(editing?.icon ?: CATEGORY_ICON_KEYS.first())
  }
  var error by rememberSaveable { mutableStateOf<String?>(null) }

  fun attemptSave() {
    val name = nameInput.trim().take(MAX_CATEGORY_NAME_LENGTH)
    val existingNames = existingNamesForType(typeInput)
    when {
      name.isEmpty() -> error = "Nama kategori wajib diisi"
      name.lowercase() in existingNames ->
        error = "Kategori ${typeLabel(typeInput)} dengan nama ini sudah ada"
      else -> onSave(name, typeInput, colorInput, iconInput)
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(24.dp),
    containerColor = colorScheme.surface,
    titleContentColor = colorScheme.onBackground,
    textContentColor = colorScheme.onSurfaceVariant,
    confirmButton = {
      TextButton(onClick = ::attemptSave) {
        Text(
          text = "Simpan",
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
    },
    title = {
      Text(
        text = if (isEditing) "Edit kategori" else "Kategori baru",
        style = MaterialTheme.typography.titleLarge,
        color = colorScheme.onBackground
      )
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Nama kategori",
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
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
              contentAlignment = Alignment.CenterStart
            ) {
              BasicTextField(
                value = nameInput,
                onValueChange = {
                  nameInput = it.take(MAX_CATEGORY_NAME_LENGTH)
                  error = null
                },
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                  color = colorScheme.onBackground
                ),
                cursorBrush = SolidColor(colorScheme.primary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { innerTextField ->
                  if (nameInput.isEmpty()) {
                    Text(
                      text = "Contoh: Langganan",
                      style = MaterialTheme.typography.bodyMedium,
                      color = colorScheme.onSurfaceVariant
                    )
                  }
                  innerTextField()
                }
              )
            }
          }
        }

        if (isEditing && fixedType != null) {
          Text(
            text = "Tipe: Kategori ${typeLabel(fixedType)}",
            style = MaterialTheme.typography.labelMedium,
            color = colorScheme.onSurfaceVariant
          )
        } else {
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
                error = null
              }
            )
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Warna",
            style = MaterialTheme.typography.labelMedium,
            color = colorScheme.onSurfaceVariant
          )
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            CATEGORY_PALETTE.forEach { colorLong ->
              val selected = colorInput == colorLong
              val swatchColor = resolveCategoryTone(colorLong, financeColors.isDark)
              Box(
                modifier = Modifier
                  .size(44.dp)
                  .clip(CircleShape)
                  .clickable(role = Role.RadioButton) {
                    colorInput = colorLong
                    error = null
                  },
                contentAlignment = Alignment.Center
              ) {
                Box(
                  modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(swatchColor)
                    .then(
                      if (selected) {
                        Modifier.border(2.5.dp, colorScheme.onBackground, CircleShape)
                      } else {
                        Modifier
                      }
                    ),
                  contentAlignment = Alignment.Center
                ) {
                  if (selected) {
                    Icon(
                      imageVector = Icons.Default.Check,
                      contentDescription = "Warna dipilih",
                      tint = if (financeColors.isDark) colorScheme.background else Color.White,
                      modifier = Modifier.size(16.dp)
                    )
                  }
                }
              }
            }
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Ikon",
            style = MaterialTheme.typography.labelMedium,
            color = colorScheme.onSurfaceVariant
          )
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            CATEGORY_ICON_KEYS.forEach { key ->
              val selected = iconInput == key
              Surface(
                modifier = Modifier
                  .size(44.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .clickable(role = Role.RadioButton) {
                    iconInput = key
                    error = null
                  },
                shape = RoundedCornerShape(12.dp),
                color = if (selected) colorScheme.primaryContainer else colorScheme.surfaceContainer,
                border = BorderStroke(
                  width = if (selected) 2.dp else 1.dp,
                  color = if (selected) colorScheme.primary else financeColors.cardOutline
                )
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = iconKeyToVector(key),
                    contentDescription = iconKeyContentDescription(key),
                    tint = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                  )
                }
              }
            }
          }
        }

        if (error != null) {
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = error.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = financeColors.expense
          )
        }
      }
    }
  )
}

@Composable
private fun ConfirmDeleteDialog(
  categoryName: String,
  isLastOfType: Boolean,
  typeLabel: String,
  onDismiss: () -> Unit,
  onConfirm: () -> Unit
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(24.dp),
    containerColor = colorScheme.surface,
    titleContentColor = colorScheme.onBackground,
    textContentColor = colorScheme.onSurfaceVariant,
    confirmButton = {
      TextButton(onClick = onConfirm) {
        Text(
          text = "Hapus",
          style = MaterialTheme.typography.labelLarge,
          color = financeColors.expense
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
        text = "Hapus kategori?",
        style = MaterialTheme.typography.titleLarge
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Hapus \"$categoryName\"? Tindakan ini tidak dapat dibatalkan.",
          style = MaterialTheme.typography.bodyMedium
        )
        if (isLastOfType) {
          Text(
            text = "Ini adalah kategori $typeLabel terakhir Anda. Halaman tambah transaksi tidak akan menampilkan kategori $typeLabel hingga Anda menambahkannya.",
            style = MaterialTheme.typography.bodySmall,
            color = financeColors.expense
          )
        }
      }
    }
  )
}

@Composable
private fun BlockedDeleteDialog(
  categoryName: String,
  referenceSummary: String,
  typeLabel: String,
  onDismiss: () -> Unit
) {
  val colorScheme = MaterialTheme.colorScheme

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(24.dp),
    containerColor = colorScheme.surface,
    titleContentColor = colorScheme.onBackground,
    textContentColor = colorScheme.onSurfaceVariant,
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text(
          text = "OK",
          style = MaterialTheme.typography.labelLarge,
          color = colorScheme.primary
        )
      }
    },
    title = {
      Text(
        text = "Tidak dapat menghapus kategori",
        style = MaterialTheme.typography.titleLarge
      )
    },
    text = {
      Text(
        text = "\"$categoryName\" adalah satu-satunya kategori $typeLabel dan masih digunakan oleh $referenceSummary. Tambah kategori $typeLabel lain terlebih dahulu, lalu hapus kategori ini.",
        style = MaterialTheme.typography.bodyMedium
      )
    }
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReassignDeleteDialog(
  categoryName: String,
  referenceSummary: String,
  targets: List<Category>,
  onDismiss: () -> Unit,
  onConfirm: (Long) -> Unit
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current
  var selectedId by rememberSaveable { mutableStateOf(targets.first().id) }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(24.dp),
    containerColor = colorScheme.surface,
    titleContentColor = colorScheme.onBackground,
    textContentColor = colorScheme.onSurfaceVariant,
    confirmButton = {
      TextButton(onClick = { onConfirm(selectedId) }) {
        Text(
          text = "Pindahkan dan hapus",
          style = MaterialTheme.typography.labelLarge,
          color = financeColors.expense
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
        text = "Pindahkan data kategori?",
        style = MaterialTheme.typography.titleLarge
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "\"$categoryName\" masih digunakan oleh $referenceSummary. Pilih kategori pengganti sebelum menghapus:",
          style = MaterialTheme.typography.bodyMedium
        )
        FlowRow(
          modifier = Modifier
            .heightIn(max = 180.dp)
            .verticalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          targets.forEach { cat ->
            CategoryChip(
              category = cat,
              selected = cat.id == selectedId,
              selectedBorderColor = colorScheme.primary,
              showIcon = true,
              onClick = { selectedId = cat.id }
            )
          }
        }
      }
    }
  )
}
