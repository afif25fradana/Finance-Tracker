package com.financetracker.app

import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.financetracker.app.data.AppDatabase
import com.financetracker.app.ui.backup.BackupRestoreRoute
import com.financetracker.app.ui.categories.CategoriesRoute
import com.financetracker.app.ui.components.formatRupiah
import com.financetracker.app.ui.dashboard.DashboardScreen
import com.financetracker.app.ui.entry.AddEditTransactionRoute
import com.financetracker.app.ui.entry.SaveResult
import com.financetracker.app.ui.export.ExportRoute
import com.financetracker.app.ui.history.HistoryScreen
import com.financetracker.app.ui.recurring.RecurringRoute
import com.financetracker.app.ui.theme.FinanceTrackerTheme
import com.financetracker.app.ui.theme.LocalFinanceColors
import com.financetracker.app.ui.theme.ThemePreferences
import com.financetracker.app.ui.theme.resolveCanvasColorArgb
import com.financetracker.app.ui.theme.resolveIsDark
import com.financetracker.app.ui.tools.ToolsScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlin.reflect.KClass

@Serializable object DashboardRoute
@Serializable object HistoryRoute
@Serializable object AddTransactionRoute
@Serializable data class EditTransactionRoute(val transactionId: Long)
@Serializable object CategoriesRoute
@Serializable object ToolsRoute
@Serializable object RecurringRoute
@Serializable object ExportRoute
@Serializable object BackupRestoreRoute

private val LIGHT_NAV_SCRIM = AndroidColor.argb(0xE6, 0xFF, 0xFF, 0xFF)
private val DARK_NAV_SCRIM = AndroidColor.argb(0x80, 0x1B, 0x1B, 0x1B)

private enum class TopTab(
  val route: Any,
  val routeClass: KClass<out Any>,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String
) {
  DASHBOARD(
    route = DashboardRoute,
    routeClass = DashboardRoute::class,
    label = "Beranda",
    selectedIcon = Icons.Filled.Home,
    unselectedIcon = Icons.Outlined.Home,
    testTag = "nav_dashboard"
  ),
  HISTORY(
    route = HistoryRoute,
    routeClass = HistoryRoute::class,
    label = "Riwayat",
    selectedIcon = Icons.AutoMirrored.Filled.ReceiptLong,
    unselectedIcon = Icons.AutoMirrored.Outlined.ReceiptLong,
    testTag = "nav_history"
  ),
  CATEGORIES(
    route = CategoriesRoute,
    routeClass = CategoriesRoute::class,
    label = "Kategori",
    selectedIcon = Icons.Filled.GridView,
    unselectedIcon = Icons.Outlined.GridView,
    testTag = "nav_categories"
  ),
  TOOLS(
    route = ToolsRoute,
    routeClass = ToolsRoute::class,
    label = "Alat",
    selectedIcon = Icons.Filled.Tune,
    unselectedIcon = Icons.Outlined.Tune,
    testTag = "nav_tools"
  )
}

private fun NavHostController.navigateToTab(route: Any) {
  if (currentDestination?.hasRoute(AddTransactionRoute::class) == true && route !is AddTransactionRoute) {
    popBackStack()
  }
  navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
  }
}

class MainActivity : ComponentActivity() {
  @VisibleForTesting
  internal var navController: NavHostController? = null
    private set

  private lateinit var themePreferences: ThemePreferences

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    themePreferences = ThemePreferences(applicationContext)
    val initialSystemDark =
      (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    window.setBackgroundDrawable(
      ColorDrawable(resolveCanvasColorArgb(themePreferences.config.value, initialSystemDark))
    )

    setContent {
      val themeConfig by themePreferences.config.collectAsStateWithLifecycle()
      val systemDark = isSystemInDarkTheme()
      val isDark = resolveIsDark(themeConfig.mode, systemDark)

      LaunchedEffect(themeConfig, systemDark) {
        window.setBackgroundDrawable(
          ColorDrawable(resolveCanvasColorArgb(themeConfig, systemDark))
        )
      }

      DisposableEffect(isDark) {
        enableEdgeToEdge(
          statusBarStyle = SystemBarStyle.auto(
            AndroidColor.TRANSPARENT,
            AndroidColor.TRANSPARENT
          ) { isDark },
          navigationBarStyle = SystemBarStyle.auto(
            LIGHT_NAV_SCRIM,
            DARK_NAV_SCRIM
          ) { isDark }
        )
        onDispose {}
      }

      FinanceTrackerTheme(themeConfig = themeConfig) {
        val colorScheme = MaterialTheme.colorScheme
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = colorScheme.background
        ) {
          val navController = rememberNavController()
          val snackbarHostState = remember { SnackbarHostState() }
          val rootScope = rememberCoroutineScope()
          val handleEntrySaved: (SaveResult) -> Unit = { result ->
            navController.popBackStack()
            val shouldOfferUndo = when (result) {
              is SaveResult.TransactionSaved -> !result.isEdit
              is SaveResult.DebtSaved -> true
            }
            if (shouldOfferUndo) {
              val amount = when (result) {
                is SaveResult.TransactionSaved -> result.amount
                is SaveResult.DebtSaved -> result.amount
              }
              rootScope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                val snackResult = snackbarHostState.showSnackbar(
                  message = "Tersimpan · ${formatRupiah(amount)}",
                  actionLabel = "Urungkan",
                  duration = SnackbarDuration.Short
                )
                if (snackResult == SnackbarResult.ActionPerformed) {
                  val undoSucceeded = try {
                    withContext(Dispatchers.IO) {
                      val database = AppDatabase.getInstance(applicationContext)
                      when (result) {
                        is SaveResult.TransactionSaved -> {
                          database.transactionDao().deleteById(result.id)
                          true
                        }
                        is SaveResult.DebtSaved ->
                          database.debtDao().deleteUnpaidById(result.id) > 0
                      }
                    }
                  } catch (e: CancellationException) {
                    throw e
                  } catch (e: Exception) {
                    runCatching { Log.w("MainActivity", "Failed to undo saved entry", e) }
                    false
                  }
                  if (!undoSucceeded) {
                    snackbarHostState.showSnackbar(
                      message = "Gagal membatalkan penyimpanan",
                      duration = SnackbarDuration.Short
                    )
                  }
                }
              }
            }
          }
          DisposableEffect(navController) {
            this@MainActivity.navController = navController
            onDispose { this@MainActivity.navController = null }
          }
          val backStackEntry by navController.currentBackStackEntryAsState()
          val destination = backStackEntry?.destination
          val showBottomBar = TopTab.entries.any { tab ->
            destination?.hasRoute(tab.routeClass) == true
          }

          Scaffold(
            containerColor = colorScheme.background,
            snackbarHost = {
              SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                  snackbarData = data,
                  containerColor = colorScheme.inverseSurface,
                  contentColor = colorScheme.inverseOnSurface,
                  actionColor = colorScheme.inversePrimary,
                  shape = RoundedCornerShape(16.dp)
                )
              }
            },
            bottomBar = {
              if (showBottomBar) {
                DockedBottomBar(
                  destination = destination,
                  onSelectTab = { tab -> navController.navigateToTab(tab.route) },
                  onAddClick = { navController.navigateToTab(AddTransactionRoute) }
                )
              }
            }
          ) { innerPadding ->
            NavHost(
              navController = navController,
              startDestination = DashboardRoute,
              modifier = Modifier.fillMaxSize()
            ) {
              composable<DashboardRoute> {
                Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
                  DashboardScreen(
                    onAddTransaction = { navController.navigateToTab(AddTransactionRoute) },
                    onHistory = { navController.navigateToTab(HistoryRoute) },
                    onEditTransaction = { id -> navController.navigate(EditTransactionRoute(id)) }
                  )
                }
              }
              composable<HistoryRoute> {
                Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
                  HistoryScreen(
                    onEditTransaction = { id -> navController.navigate(EditTransactionRoute(id)) }
                  )
                }
              }
              composable<AddTransactionRoute> {
                Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
                  AddEditTransactionRoute(
                    transactionId = null,
                    onBack = { navController.popBackStack() },
                    onSaved = handleEntrySaved
                  )
                }
              }
              composable<EditTransactionRoute> { entry ->
                val route = entry.toRoute<EditTransactionRoute>()
                Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
                  AddEditTransactionRoute(
                    transactionId = route.transactionId,
                    onBack = { navController.popBackStack() },
                    onSaved = handleEntrySaved
                  )
                }
              }
              composable<CategoriesRoute> {
                Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
                  CategoriesRoute()
                }
              }
              composable<ToolsRoute> {
                Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
                  ToolsScreen(
                    themeConfig = themeConfig,
                    onThemeModeChange = { themePreferences.setThemeMode(it) },
                    onPaletteChange = { themePreferences.setPalette(it) },
                    onManageReminders = { navController.navigate(RecurringRoute) },
                    onExport = { navController.navigate(ExportRoute) },
                    onBackupRestore = { navController.navigate(BackupRestoreRoute) }
                  )
                }
              }
              composable<RecurringRoute> {
                Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
                  RecurringRoute(onBack = { navController.popBackStack() })
                }
              }
              composable<ExportRoute> {
                Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
                  ExportRoute(onBack = { navController.popBackStack() })
                }
              }
              composable<BackupRestoreRoute> {
                Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
                  BackupRestoreRoute(onBack = { navController.popBackStack() })
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DockedBottomBar(
  destination: NavDestination?,
  onSelectTab: (TopTab) -> Unit,
  onAddClick: () -> Unit
) {
  val colorScheme = MaterialTheme.colorScheme
  val financeColors = LocalFinanceColors.current

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .background(colorScheme.surface)
      .navigationBarsPadding()
      .testTag("bottom_navigation_bar")
  ) {
    HorizontalDivider(color = financeColors.divider, thickness = 1.dp)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(70.dp)
        .padding(horizontal = 6.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      BottomNavSlot(
        tab = TopTab.DASHBOARD,
        selected = destination?.hasRoute(TopTab.DASHBOARD.routeClass) == true,
        onClick = { onSelectTab(TopTab.DASHBOARD) },
        modifier = Modifier.weight(1f)
      )
      BottomNavSlot(
        tab = TopTab.HISTORY,
        selected = destination?.hasRoute(TopTab.HISTORY.routeClass) == true,
        onClick = { onSelectTab(TopTab.HISTORY) },
        modifier = Modifier.weight(1f)
      )
      Box(
        modifier = Modifier.weight(1f),
        contentAlignment = Alignment.Center
      ) {
        val squircleShape = RoundedCornerShape(18.dp)
        Box(
          modifier = Modifier
            .size(50.dp)
            .shadow(elevation = 6.dp, shape = squircleShape, clip = false)
            .clip(squircleShape)
            .background(colorScheme.primary)
            .clickable(role = Role.Button, onClick = onAddClick)
            .semantics { contentDescription = "Tambah transaksi" }
            .testTag("nav_add"),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
            tint = colorScheme.onPrimary,
            modifier = Modifier.size(24.dp)
          )
        }
      }
      BottomNavSlot(
        tab = TopTab.CATEGORIES,
        selected = destination?.hasRoute(TopTab.CATEGORIES.routeClass) == true,
        onClick = { onSelectTab(TopTab.CATEGORIES) },
        modifier = Modifier.weight(1f)
      )
      BottomNavSlot(
        tab = TopTab.TOOLS,
        selected = destination?.hasRoute(TopTab.TOOLS.routeClass) == true,
        onClick = { onSelectTab(TopTab.TOOLS) },
        modifier = Modifier.weight(1f)
      )
    }
  }
}

@Composable
private fun BottomNavSlot(
  tab: TopTab,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val colorScheme = MaterialTheme.colorScheme

  Column(
    modifier = modifier
      .heightIn(min = 56.dp)
      .selectable(
        selected = selected,
        role = Role.Tab,
        onClick = onClick
      )
      .testTag(tab.testTag),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
  ) {
    Box(
      modifier = Modifier
        .width(50.dp)
        .height(30.dp)
        .clip(RoundedCornerShape(999.dp))
        .background(if (selected) colorScheme.primaryContainer else colorScheme.surface),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
        contentDescription = null,
        tint = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp)
      )
    }
    Text(
      text = tab.label,
      style = MaterialTheme.typography.labelSmall,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
      color = if (selected) colorScheme.primary else colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}
