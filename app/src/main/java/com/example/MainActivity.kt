package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.auth.signOutGoogle
import com.example.data.model.Debt
import com.example.data.repository.LedgerRepository
import com.example.notifications.ReminderScheduler
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DebtDetailScreen
import com.example.ui.screens.LedgerListScreen
import com.example.ui.screens.PaymentHistoryScreen
import com.example.ui.sheets.AccountRemindersSheet
import com.example.ui.sheets.AddEditDebtSheet
import com.example.ui.sheets.RecordPaymentSheet
import com.example.ui.theme.AstorTheme
import com.example.ui.theme.AstorThemeTokens
import com.example.ui.viewmodel.LedgerViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_LEDGER = "ledger"
const val ROUTE_HISTORY = "history"
const val ROUTE_DEBT_DETAIL = "debt_detail/{debtId}"

private data class TopLevelDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val TopLevelDestinations = listOf(
    TopLevelDestination(
        route = ROUTE_DASHBOARD,
        labelRes = R.string.nav_dashboard,
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
    ),
    TopLevelDestination(
        route = ROUTE_LEDGER,
        labelRes = R.string.nav_ledger,
        selectedIcon = Icons.Filled.AccountBalanceWallet,
        unselectedIcon = Icons.Outlined.AccountBalanceWallet,
    ),
    TopLevelDestination(
        route = ROUTE_HISTORY,
        labelRes = R.string.nav_history,
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
    ),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        ReminderScheduler(this).ensureNotificationChannel()
        setContent {
            AstorTheme {
                AstorRootApp()
            }
        }
    }
}

@Composable
fun AstorRootApp() {
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            AstorAuthenticatedShell(user = user)
        }
    }
}

@Composable
private fun AstorAuthenticatedShell(user: FirebaseUser) {
    val uid = user.uid
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: LedgerViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                LedgerViewModel(
                    repository = LedgerRepository(db),
                    reminderScheduler = ReminderScheduler(app),
                    currentUserId = uid,
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val ledgerFilter by viewModel.ledgerFilter.collectAsStateWithLifecycle()
    val ledgerSort by viewModel.ledgerSort.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val historyFilter by viewModel.historyFilter.collectAsStateWithLifecycle()
    val isMutating by viewModel.isMutating.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    var showAddEditSheet by remember { mutableStateOf(false) }
    var editingDebt by remember { mutableStateOf<Debt?>(null) }
    var paymentTargetDebt by remember { mutableStateOf<Debt?>(null) }
    var showAccountSheet by remember { mutableStateOf(false) }
    var hasNotifPermission by remember { mutableStateOf(viewModel.hasNotificationPermission()) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted || viewModel.hasNotificationPermission()
    }

    val requestNotificationPermissionIfNeeded: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !viewModel.hasNotificationPermission()) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            hasNotifPermission = viewModel.hasNotificationPermission()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val navigateTopLevel: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val isTopLevelRoute = currentRoute in listOf(ROUTE_DASHBOARD, ROUTE_LEDGER, ROUTE_HISTORY)
    val userInitial = (user.displayName?.firstOrNull() ?: user.email?.firstOrNull())
        ?.uppercaseChar()?.toString() ?: ""

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavRail && isTopLevelRoute) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
                ) {
                    TopLevelDestinations.forEach { dest ->
                        val selected = currentRoute == dest.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopLevel(dest.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = stringResource(dest.labelRes),
                                )
                            },
                            label = { Text(stringResource(dest.labelRes)) },
                            modifier = Modifier.testTag("nav_rail_${dest.route}"),
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            actionColor = AstorThemeTokens.extended.goldBright,
                            shape = RoundedCornerShape(12.dp),
                        )
                    }
                },
                bottomBar = {
                    if (!useNavRail && isTopLevelRoute) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            tonalElevation = 0.dp,
                        ) {
                            TopLevelDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes),
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(dest.labelRes),
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_tab_${dest.route}"),
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primary,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    if (currentRoute == ROUTE_DASHBOARD || currentRoute == ROUTE_LEDGER) {
                        FloatingActionButton(
                            onClick = {
                                editingDebt = null
                                showAddEditSheet = true
                            },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.testTag("add_debt_fab"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = stringResource(R.string.cd_add_debt),
                            )
                        }
                    }
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_DASHBOARD,
                    ) {
                        composable(ROUTE_DASHBOARD) {
                            DashboardScreen(
                                uiState = uiState,
                                userInitial = userInitial,
                                onRetry = viewModel::retry,
                                onOpenAccountSheet = {
                                    hasNotifPermission = viewModel.hasNotificationPermission()
                                    showAccountSheet = true
                                },
                                onOpenLedgerWithFilter = { filter ->
                                    viewModel.setLedgerFilter(filter)
                                    navigateTopLevel(ROUTE_LEDGER)
                                },
                                onOpenDebtDetail = { debtId ->
                                    navController.navigate("debt_detail/$debtId")
                                },
                                onQuickPayDebt = { debt ->
                                    paymentTargetDebt = debt
                                },
                                onAddDebt = {
                                    editingDebt = null
                                    showAddEditSheet = true
                                },
                            )
                        }

                        composable(ROUTE_LEDGER) {
                            LedgerListScreen(
                                uiState = uiState,
                                selectedFilter = ledgerFilter,
                                selectedSort = ledgerSort,
                                searchQuery = searchQuery,
                                onFilterChange = viewModel::setLedgerFilter,
                                onSortChange = viewModel::setLedgerSort,
                                onSearchChange = viewModel::setSearchQuery,
                                onRetry = viewModel::retry,
                                onOpenDebtDetail = { debtId ->
                                    navController.navigate("debt_detail/$debtId")
                                },
                                onQuickPayDebt = { debt ->
                                    paymentTargetDebt = debt
                                },
                                onAddDebt = {
                                    editingDebt = null
                                    showAddEditSheet = true
                                },
                            )
                        }

                        composable(ROUTE_HISTORY) {
                            PaymentHistoryScreen(
                                uiState = uiState,
                                selectedFilter = historyFilter,
                                onFilterChange = viewModel::setHistoryFilter,
                                onRetry = viewModel::retry,
                                onOpenDebtDetail = { debtId ->
                                    navController.navigate("debt_detail/$debtId")
                                },
                                onDeletePayment = viewModel::deletePayment,
                            )
                        }

                        composable(
                            route = ROUTE_DEBT_DETAIL,
                            arguments = listOf(navArgument("debtId") { type = NavType.StringType }),
                        ) { entry ->
                            val debtId = entry.arguments?.getString("debtId").orEmpty()
                            val snapshot = (uiState as? UiState.Success)?.data
                            val debt = snapshot?.debtById(debtId)
                            val debtPayments = snapshot?.paymentsForDebt(debtId).orEmpty()

                            DebtDetailScreen(
                                debt = debt,
                                payments = debtPayments,
                                onNavigateBack = { navController.popBackStack() },
                                onEditDebt = { target ->
                                    editingDebt = target
                                    showAddEditSheet = true
                                },
                                onDeleteDebt = { target ->
                                    viewModel.deleteDebt(target.id) {
                                        navController.popBackStack()
                                    }
                                },
                                onRecordPayment = { target ->
                                    paymentTargetDebt = target
                                },
                                onToggleReminder = { target, enabled ->
                                    if (enabled) requestNotificationPermissionIfNeeded()
                                    viewModel.updateReminder(
                                        debtId = target.id,
                                        enabled = enabled,
                                        daysBefore = target.reminderDaysBefore,
                                    )
                                },
                                onDeletePayment = viewModel::deletePayment,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddEditSheet) {
        AddEditDebtSheet(
            existingDebt = editingDebt,
            isSaving = isMutating,
            onDismiss = {
                showAddEditSheet = false
                editingDebt = null
            },
            onRequestNotificationPermission = requestNotificationPermissionIfNeeded,
            onSave = { draft ->
                viewModel.saveDebt(draft) {
                    showAddEditSheet = false
                    editingDebt = null
                }
            },
        )
    }

    paymentTargetDebt?.let { target ->
        RecordPaymentSheet(
            debt = target,
            isSaving = isMutating,
            onDismiss = { paymentTargetDebt = null },
            onSubmit = { draft ->
                viewModel.recordPayment(draft) {
                    paymentTargetDebt = null
                }
            },
        )
    }

    if (showAccountSheet) {
        val activeReminders = (uiState as? UiState.Success)?.data?.activeReminderCount ?: 0
        AccountRemindersSheet(
            displayName = user.displayName.orEmpty(),
            email = user.email.orEmpty(),
            activeRemindersCount = activeReminders,
            hasNotificationPermission = hasNotifPermission,
            onRequestPermission = requestNotificationPermissionIfNeeded,
            onSendTestReminder = {
                viewModel.sendTestReminder()
            },
            onSignOut = {
                showAccountSheet = false
                signOutGoogle(credentialManager = credentialManager, scope = scope)
            },
            onDismiss = { showAccountSheet = false },
        )
    }
}
