package com.example.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.CustomerEntity
import com.example.ui.components.KhataTopHeader
import com.example.ui.components.PaymentReminderDraftDialog
import com.example.ui.components.ShareUtils
import com.example.ui.screens.AuditHistoryScreen
import com.example.ui.screens.CustomerDetailScreen
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.MonthlyBillReportScreen
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StoreItemsScreen
import com.example.ui.screens.TodaysProfitScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.util.AppLanguage
import com.example.util.LocalAppStrings
import com.example.util.MoneyUtils

object KhataRoutes {
    const val DASHBOARD = "dashboard"
    const val CUSTOMERS = "customers"
    const val INVENTORY = "inventory"
    const val MORE = "more"
    const val TODAYS_PROFIT = "todays_profit"
    const val MONTHLY_BILL_REPORT = "monthly_bill_report"
    const val STORE_ITEMS = "store_items"
    const val CUSTOMER_DETAIL = "customer_detail/{customerId}"
    const val TRANSACTIONS = "transactions"
    const val REPORTS = "reports"
    const val AUDIT = "audit_history"
    const val SETTINGS = "settings"

    fun customerDetail(customerId: String) = "customer_detail/$customerId"
}

private data class NavTabItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KhataAppScaffold(
    viewModel: KhataViewModel,
    userEmail: String,
    defaultOwnerName: String,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalAppStrings.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val customerDueOnly by viewModel.customerDueFilterOnly.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: KhataRoutes.DASHBOARD
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    var showAlertsSheet by remember { mutableStateOf(false) }
    var reminderTargetCustomer by remember { mutableStateOf<CustomerEntity?>(null) }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    // 4 clean, well-spaced primary tabs (Khata tab removed)
    val primaryTabs = remember(strings) {
        listOf(
            NavTabItem(KhataRoutes.DASHBOARD, strings.navDashboard, Icons.Rounded.Dashboard, "nav_dashboard"),
            NavTabItem(KhataRoutes.CUSTOMERS, strings.navCustomers, Icons.Rounded.Group, "nav_customers"),
            NavTabItem(KhataRoutes.INVENTORY, strings.navInventory, Icons.Rounded.Inventory2, "nav_inventory"),
            NavTabItem(KhataRoutes.MORE, strings.navMore, Icons.Rounded.Apps, "nav_more")
        )
    }

    val railItems = remember(strings) {
        listOf(
            NavTabItem(KhataRoutes.DASHBOARD, strings.navDashboard, Icons.Rounded.Dashboard, "rail_dashboard"),
            NavTabItem(KhataRoutes.CUSTOMERS, strings.navCustomers, Icons.Rounded.Group, "rail_customers"),
            NavTabItem(KhataRoutes.INVENTORY, strings.navInventory, Icons.Rounded.Inventory2, "rail_inventory"),
            NavTabItem(KhataRoutes.MONTHLY_BILL_REPORT, strings.monthlyBillReportTile, Icons.Rounded.PictureAsPdf, "rail_monthly_bill"),
            NavTabItem(KhataRoutes.STORE_ITEMS, strings.storeItemsStockTile, Icons.Rounded.Storefront, "rail_store_items"),
            NavTabItem(KhataRoutes.TRANSACTIONS, strings.transactionsAndBills, Icons.AutoMirrored.Rounded.ReceiptLong, "rail_transactions"),
            NavTabItem(KhataRoutes.REPORTS, strings.reportsLabel, Icons.Rounded.Assessment, "rail_reports"),
            NavTabItem(KhataRoutes.AUDIT, strings.auditLog, Icons.Rounded.History, "rail_audit"),
            NavTabItem(KhataRoutes.SETTINGS, strings.navMore, Icons.Rounded.Settings, "rail_settings")
        )
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val alertCount = state.lowStockProducts.size + state.topDebtors.size

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.navigationBars,
            topBar = {
                KhataTopHeader(
                    shopName = state.shopProfile?.shopName ?: "KhataFlow Store",
                    isOnline = state.isOnline,
                    pendingSyncCount = state.pendingSyncCount,
                    isSyncing = state.isSyncing,
                    alertCount = alertCount,
                    onSyncClick = { viewModel.syncNow(pullIfEmpty = false, silent = false) },
                    onAlertsClick = { showAlertsSheet = true },
                    onProfileClick = { navigateTopLevel(KhataRoutes.SETTINGS) }
                )
            },
            bottomBar = {
                if (!useRail && !currentRoute.startsWith("customer_detail") && currentRoute != KhataRoutes.TODAYS_PROFIT) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        val moreGroupRoutes = setOf(
                            KhataRoutes.MORE,
                            KhataRoutes.MONTHLY_BILL_REPORT,
                            KhataRoutes.STORE_ITEMS,
                            KhataRoutes.TRANSACTIONS,
                            KhataRoutes.REPORTS,
                            KhataRoutes.AUDIT,
                            KhataRoutes.SETTINGS
                        )
                        primaryTabs.forEach { tab ->
                            val selected = if (tab.route == KhataRoutes.MORE) {
                                currentRoute in moreGroupRoutes
                            } else {
                                currentRoute == tab.route
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (tab.route == KhataRoutes.CUSTOMERS) {
                                        viewModel.setCustomerDueFilter(false)
                                    }
                                    navigateTopLevel(tab.route)
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        railItems.forEach { item ->
                            NavigationRailItem(
                                selected = currentRoute == item.route,
                                onClick = { navigateTopLevel(item.route) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = KhataRoutes.DASHBOARD,
                        modifier = Modifier
                            .widthIn(max = 840.dp)
                            .fillMaxSize()
                    ) {
                        composable(KhataRoutes.DASHBOARD) {
                            DashboardScreen(
                                state = state,
                                onOpenTodaysProfit = { navController.navigate(KhataRoutes.TODAYS_PROFIT) },
                                onOpenAllCustomers = {
                                    viewModel.setCustomerDueFilter(false)
                                    navigateTopLevel(KhataRoutes.CUSTOMERS)
                                },
                                onOpenDueCustomers = {
                                    viewModel.setCustomerDueFilter(true)
                                    navigateTopLevel(KhataRoutes.CUSTOMERS)
                                },
                                onNavigateInventory = { navigateTopLevel(KhataRoutes.INVENTORY) },
                                onNavigateReports = { navController.navigate(KhataRoutes.REPORTS) },
                                onNavigateAudit = { navController.navigate(KhataRoutes.AUDIT) },
                                onNavigateSettings = { navController.navigate(KhataRoutes.SETTINGS) },
                                onOpenCustomerDetail = { cid ->
                                    navController.navigate(KhataRoutes.customerDetail(cid))
                                },
                                onQuickAddCustomer = { name, phone, onDone ->
                                    viewModel.saveCustomer(null, name, phone, "", 0L, "", onDone)
                                },
                                onLoadSampleData = { viewModel.loadSampleKiranaData() }
                            )
                        }

                        composable(KhataRoutes.TODAYS_PROFIT) {
                            TodaysProfitScreen(
                                state = state,
                                onBack = { navController.popBackStack() },
                                onGoToCustomers = {
                                    viewModel.setCustomerDueFilter(false)
                                    navigateTopLevel(KhataRoutes.CUSTOMERS)
                                }
                            )
                        }

                        composable(KhataRoutes.CUSTOMERS) {
                            CustomersScreen(
                                state = state,
                                dueOnly = customerDueOnly,
                                onDueFilterChange = { viewModel.setCustomerDueFilter(it) },
                                showBackButton = false,
                                onBack = { navController.popBackStack() },
                                onOpenCustomerDetail = { cid ->
                                    navController.navigate(KhataRoutes.customerDetail(cid))
                                },
                                onQuickAddCustomer = { name, phone, onDone ->
                                    viewModel.saveCustomer(null, name, phone, "", 0L, "", onDone)
                                },
                                onSaveCustomer = { eid, name, mobile, addr, opening, notes, onDone ->
                                    viewModel.saveCustomer(eid, name, mobile, addr, opening, notes, onDone)
                                },
                                onArchiveCustomer = { cid, archive ->
                                    viewModel.archiveCustomer(cid, archive)
                                }
                            )
                        }

                        composable(
                            route = KhataRoutes.CUSTOMER_DETAIL,
                            arguments = listOf(navArgument("customerId") { type = NavType.StringType })
                        ) { entry ->
                            val cid = entry.arguments?.getString("customerId") ?: ""
                            CustomerDetailScreen(
                                customerId = cid,
                                viewModel = viewModel,
                                onGoToInventory = { navigateTopLevel(KhataRoutes.INVENTORY) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(KhataRoutes.INVENTORY) {
                            InventoryScreen(
                                state = state,
                                onSaveProduct = { eid, name, sku, cat, unit, cost, sell, qty, threshold, onDone ->
                                    viewModel.saveProduct(
                                        eid, name, sku, cat, unit, cost, sell, qty, threshold, onDone
                                    )
                                },
                                onAdjustStock = { pid, delta, reason ->
                                    viewModel.adjustProductStock(pid, delta, reason)
                                },
                                onArchiveProduct = { pid -> viewModel.archiveProduct(pid) }
                            )
                        }

                        composable(KhataRoutes.MORE) {
                            MoreHubScreen(
                                state = state,
                                defaultOwnerName = defaultOwnerName,
                                onSelectLanguage = onSelectLanguage,
                                onOpenMonthlyBillReport = { navController.navigate(KhataRoutes.MONTHLY_BILL_REPORT) },
                                onOpenStoreItems = { navController.navigate(KhataRoutes.STORE_ITEMS) },
                                onOpenTransactions = { navController.navigate(KhataRoutes.TRANSACTIONS) },
                                onOpenReports = { navController.navigate(KhataRoutes.REPORTS) },
                                onOpenAudit = { navController.navigate(KhataRoutes.AUDIT) },
                                onOpenSettings = { navController.navigate(KhataRoutes.SETTINGS) },
                                onSignOut = onSignOut
                            )
                        }

                        composable(KhataRoutes.MONTHLY_BILL_REPORT) {
                            MonthlyBillReportScreen(
                                state = state,
                                defaultOwnerName = defaultOwnerName,
                                showBackButton = !useRail,
                                onShowMessage = { msg -> viewModel.showMessage(msg) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(KhataRoutes.STORE_ITEMS) {
                            StoreItemsScreen(
                                state = state,
                                showBackButton = !useRail,
                                onBack = { navController.popBackStack() },
                                onOpenInventory = { navigateTopLevel(KhataRoutes.INVENTORY) }
                            )
                        }

                        composable(KhataRoutes.TRANSACTIONS) {
                            TransactionsScreen(
                                state = state,
                                showBackButton = !useRail,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(KhataRoutes.REPORTS) {
                            ReportsScreen(
                                state = state,
                                showBackButton = !useRail,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(KhataRoutes.AUDIT) {
                            AuditHistoryScreen(
                                state = state,
                                showBackButton = !useRail,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(KhataRoutes.SETTINGS) {
                            SettingsScreen(
                                state = state,
                                userEmail = userEmail,
                                defaultOwnerName = defaultOwnerName,
                                showBackButton = !useRail,
                                onBack = { navController.popBackStack() },
                                onSelectLanguage = onSelectLanguage,
                                onSaveShopProfile = { sName, oName, mob, addr, gst, thresh ->
                                    viewModel.saveShopProfile(sName, oName, mob, addr, gst, thresh)
                                },
                                onSyncNow = { viewModel.syncNow(pullIfEmpty = false, silent = false) },
                                onLoadSampleData = { viewModel.loadSampleKiranaData() },
                                onSignOut = onSignOut
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAlertsSheet) {
        ModalBottomSheet(onDismissRequest = { showAlertsSheet = false }) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(strings.storeAlertsTitle, style = MaterialTheme.typography.titleLarge)
                }
                if (state.lowStockProducts.isEmpty() && state.topDebtors.isEmpty()) {
                    item {
                        Text(
                            text = strings.storeHealthyMsg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                }
                if (state.lowStockProducts.isNotEmpty()) {
                    item {
                        Text(
                            text = "${strings.lowStockAlertsHeader} (${state.lowStockProducts.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = AmberWarning
                        )
                    }
                    items(state.lowStockProducts, key = { "alert_${it.id}" }) { p ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showAlertsSheet = false
                                    navigateTopLevel(KhataRoutes.INVENTORY)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.WarningAmber, null, tint = AmberWarning)
                                Column {
                                    Text(p.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Only ${p.stockQty} ${p.unit} remaining (threshold ${p.lowStockThreshold})",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
                if (state.topDebtors.isNotEmpty()) {
                    item {
                        Text(
                            text = "${strings.dueRemindersHeader} (${state.topDebtors.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = CoralDanger
                        )
                    }
                    items(state.topDebtors, key = { "due_${it.id}" }) { cust ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showAlertsSheet = false
                                    reminderTargetCustomer = cust
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.NotificationsActive, null, tint = CoralDanger)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cust.fullName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${strings.dueBalanceLabel} ${MoneyUtils.formatInrExact(cust.outstandingBalancePaise)} • Tap to review & send reminder",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    val reminderCustomer = reminderTargetCustomer
    if (reminderCustomer != null) {
        val customerTxs = remember(reminderCustomer.id, state.transactions) {
            state.transactions.filter { it.customerId == reminderCustomer.id }
        }
        val initialDraft = remember(reminderCustomer.id, reminderCustomer.outstandingBalancePaise, customerTxs) {
            viewModel.buildPaymentReminder(
                customer = reminderCustomer,
                transactions = customerTxs,
                includeItemized = true,
                includePaymentNote = true
            )
        }
        PaymentReminderDraftDialog(
            customerName = reminderCustomer.fullName,
            customerPhone = reminderCustomer.mobile,
            initialDraft = initialDraft,
            onRegenerateDraft = { itemized, payNote ->
                viewModel.buildPaymentReminder(
                    customer = reminderCustomer,
                    transactions = customerTxs,
                    includeItemized = itemized,
                    includePaymentNote = payNote
                )
            },
            onDismiss = { reminderTargetCustomer = null },
            onSendSms = { finalText ->
                val ok = ShareUtils.sendDirectSms(context, reminderCustomer.mobile, finalText)
                if (ok) {
                    viewModel.logDirectMessageSent(reminderCustomer.fullName, reminderCustomer.id, "SMS", "Due Reminder")
                    viewModel.markReminderShared(reminderCustomer)
                } else {
                    ShareUtils.shareText(context, "Payment Reminder - ${reminderCustomer.fullName}", finalText)
                }
                reminderTargetCustomer = null
            },
            onSendWhatsApp = { finalText ->
                val ok = ShareUtils.sendDirectWhatsApp(context, reminderCustomer.mobile, finalText)
                if (ok) {
                    viewModel.logDirectMessageSent(reminderCustomer.fullName, reminderCustomer.id, "WHATSAPP", "Due Reminder")
                    viewModel.markReminderShared(reminderCustomer)
                } else {
                    ShareUtils.shareText(context, "Payment Reminder - ${reminderCustomer.fullName}", finalText)
                }
                reminderTargetCustomer = null
            },
            onShare = { finalText ->
                ShareUtils.shareText(context, "Payment Reminder - ${reminderCustomer.fullName}", finalText)
                viewModel.markReminderShared(reminderCustomer)
                reminderTargetCustomer = null
            },
            onCopied = {
                viewModel.showMessage("Reminder draft copied to clipboard")
            }
        )
    }
}
