package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.People
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.Customer
import com.example.data.remote.FirestoreProvider
import com.example.data.remote.KhataRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LanguagePreferences
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.AddEditCustomerSheet
import com.example.ui.screens.BillingScreen
import com.example.ui.screens.CustomerDetailScreen
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.ReportsAndSettingsScreen
import com.example.ui.screens.ShopProfileDialog
import com.example.ui.viewmodel.KhataViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

enum class KhataTab(
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("dashboard", Icons.Filled.Home, Icons.Outlined.Home),
    CUSTOMERS("customers", Icons.Filled.People, Icons.Outlined.People),
    BILLING("billing", Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong),
    INVENTORY("inventory", Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
    REPORTS("reports", Icons.Filled.Assessment, Icons.Outlined.Assessment);

    fun label(strings: AppStrings): String = when (this) {
        DASHBOARD -> strings.navHome
        CUSTOMERS -> strings.navKhata
        BILLING -> strings.navBill
        INVENTORY -> strings.navStock
        REPORTS -> strings.navMore
    }
}

@Composable
fun KhataApp(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val languagePrefs = remember(context) { LanguagePreferences(context.applicationContext) }
    val currentLanguage by languagePrefs.languageFlow.collectAsStateWithLifecycle(
        initialValue = AppLanguage.ENGLISH
    )
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    CompositionLocalProvider(LocalAppStrings provides stringsFor(currentLanguage)) {
        val user = currentUser
        if (user == null) {
            AuthScreen(onAuthSuccess = { currentUser = auth.currentUser })
        } else {
            val uid = user.uid
            key(uid) {
                AuthenticatedKhataShell(
                    currentUserId = uid,
                    userEmail = user.email,
                    currentLanguage = currentLanguage,
                    onSelectLanguage = { lang ->
                        scope.launch { languagePrefs.setLanguage(lang) }
                    }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedKhataShell(
    currentUserId: String,
    userEmail: String?,
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: KhataViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = FirestoreProvider.getInstance(app)
                val repo = KhataRepository(db = db, appContext = app)
                KhataViewModel(
                    repository = repo,
                    currentUserId = currentUserId,
                    appContext = app
                )
            }
        }
    )

    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val cartState by viewModel.cartState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    var currentTab by rememberSaveable { mutableStateOf(KhataTab.DASHBOARD) }
    var selectedCustomerId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingCustomer by remember { mutableStateOf<Customer?>(null) }
    var showCustomerSheet by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useNavRail && selectedCustomerId == null) {
                    NavigationBar {
                        KhataTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val tabLabel = tab.label(strings)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tabLabel
                                    )
                                },
                                label = { Text(tabLabel) },
                                modifier = Modifier.testTag("nav_${tab.route}")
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
                if (useNavRail && selectedCustomerId == null) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        KhataTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val tabLabel = tab.label(strings)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tabLabel
                                    )
                                },
                                label = { Text(tabLabel) },
                                modifier = Modifier.testTag("rail_${tab.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (val state = dashboardState) {
                        is UiState.Loading -> {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator()
                                    Text(
                                        text = strings.syncingLedger,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(top = 12.dp)
                                    )
                                }
                            }
                        }

                        is UiState.Error -> {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize().padding(24.dp)
                            ) {
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        is UiState.Success -> {
                            val data = state.data
                            val activeDetailCustomer = selectedCustomerId?.let { id ->
                                data.customers.firstOrNull { it.id == id }
                            }

                            if (activeDetailCustomer != null) {
                                CustomerDetailScreen(
                                    customer = activeDetailCustomer,
                                    shopName = data.shopProfile?.shopName ?: "StoreSync Store",
                                    transactions = data.transactions,
                                    products = data.products,
                                    allCustomers = data.customers,
                                    defaultThreshold = data.shopProfile?.lowStockThreshold ?: 5L,
                                    isSaving = isSaving,
                                    onBack = { selectedCustomerId = null },
                                    onEditCustomer = {
                                        editingCustomer = activeDetailCustomer
                                        showCustomerSheet = true
                                    },
                                    onToggleArchive = {
                                        viewModel.archiveCustomer(
                                            activeDetailCustomer,
                                            !activeDetailCustomer.archived
                                        )
                                        selectedCustomerId = null
                                    },
                                    onRecordEntry = { txType, amountPaise, mode, notes, onDone ->
                                        viewModel.recordLedgerEntry(
                                            customer = activeDetailCustomer,
                                            txType = txType,
                                            amountPaise = amountPaise,
                                            paymentMode = mode,
                                            notes = notes,
                                            onSuccess = onDone
                                        )
                                    },
                                    onBillScannedProduct = { product, qty, mode, onDone ->
                                        viewModel.billSingleProductToCustomer(
                                            product = product,
                                            customer = activeDetailCustomer,
                                            quantity = qty,
                                            paymentMode = mode,
                                            existingBillsCount = data.bills.size,
                                            onSuccess = onDone
                                        )
                                    },
                                    onCreateProductForCustomers = { name, sku, cat, unit, cost, sell, qty, threshold, selectedCustomers, qtyPerCust, payMode, onDone ->
                                        viewModel.saveProductAndAssignToCustomers(
                                            existingProduct = null,
                                            name = name,
                                            sku = sku,
                                            category = cat,
                                            unit = unit,
                                            purchasePricePaise = cost,
                                            sellingPricePaise = sell,
                                            stockQty = qty,
                                            lowStockThreshold = threshold,
                                            selectedCustomers = selectedCustomers,
                                            qtyPerCustomer = qtyPerCust,
                                            billPaymentMode = payMode,
                                            existingBillsCount = data.bills.size,
                                            onSuccess = onDone
                                        )
                                    }
                                )
                            } else {
                                when (currentTab) {
                                    KhataTab.DASHBOARD -> DashboardScreen(
                                        data = data,
                                        isOnline = isOnline,
                                        onOpenCustomers = { currentTab = KhataTab.CUSTOMERS },
                                        onOpenCustomerDetail = { cust -> selectedCustomerId = cust.id },
                                        onOpenBilling = { currentTab = KhataTab.BILLING },
                                        onOpenInventory = { currentTab = KhataTab.INVENTORY },
                                        onOpenProfileSetup = { showProfileDialog = true },
                                        onQuickRestock = { prod -> viewModel.adjustProductStock(prod, 5L) },
                                        onAddCustomerClick = {
                                            editingCustomer = null
                                            showCustomerSheet = true
                                        }
                                    )

                                    KhataTab.CUSTOMERS -> CustomersScreen(
                                        customers = data.customers,
                                        onCustomerClick = { cust -> selectedCustomerId = cust.id },
                                        onAddCustomerClick = {
                                            editingCustomer = null
                                            showCustomerSheet = true
                                        }
                                    )

                                    KhataTab.BILLING -> BillingScreen(
                                        cartState = cartState,
                                        customers = data.customers,
                                        products = data.products,
                                        bills = data.bills,
                                        shopName = data.shopProfile?.shopName ?: "StoreSync Store",
                                        defaultThreshold = data.shopProfile?.lowStockThreshold ?: 5L,
                                        isSaving = isSaving,
                                        onAddProduct = viewModel::addProductToCart,
                                        onAddCustomItem = viewModel::addCustomItemToCart,
                                        onUpdateQty = viewModel::updateCartItemQty,
                                        onSelectCustomer = viewModel::setBillingCustomer,
                                        onWalkInNameChange = viewModel::setWalkInName,
                                        onDiscountChange = viewModel::setBillingDiscount,
                                        onPaymentModeChange = viewModel::setBillingPaymentMode,
                                        onPartialPaidChange = viewModel::setPartialPaidInput,
                                        onClearCart = viewModel::clearCart,
                                        onSubmitBill = {
                                            viewModel.submitBill(
                                                customers = data.customers,
                                                products = data.products,
                                                existingBillsCount = data.bills.size
                                            )
                                        },
                                        onDismissReceipt = viewModel::clearLastGeneratedBill,
                                        onCreateProductFromScan = { name, sku, cat, unit, cost, sell, qty, threshold, onCreated ->
                                            viewModel.saveProduct(
                                                existingProduct = null,
                                                name = name,
                                                sku = sku,
                                                category = cat,
                                                unit = unit,
                                                purchasePricePaise = cost,
                                                sellingPricePaise = sell,
                                                stockQty = qty,
                                                lowStockThreshold = threshold,
                                                onSuccess = onCreated
                                            )
                                        },
                                        onNotify = viewModel::showMessage
                                    )

                                    KhataTab.INVENTORY -> InventoryScreen(
                                        products = data.products,
                                        customers = data.customers,
                                        defaultThreshold = data.shopProfile?.lowStockThreshold ?: 5L,
                                        isSaving = isSaving,
                                        onAdjustStock = viewModel::adjustProductStock,
                                        onSaveProductAndAssign = { existing, name, sku, cat, unit, cost, sell, qty, threshold, selectedCustomers, qtyPerCust, payMode, onDone ->
                                            viewModel.saveProductAndAssignToCustomers(
                                                existingProduct = existing,
                                                name = name,
                                                sku = sku,
                                                category = cat,
                                                unit = unit,
                                                purchasePricePaise = cost,
                                                sellingPricePaise = sell,
                                                stockQty = qty,
                                                lowStockThreshold = threshold,
                                                selectedCustomers = selectedCustomers,
                                                qtyPerCustomer = qtyPerCust,
                                                billPaymentMode = payMode,
                                                existingBillsCount = data.bills.size,
                                                onSuccess = onDone
                                            )
                                        }
                                    )

                                    KhataTab.REPORTS -> ReportsAndSettingsScreen(
                                        data = data,
                                        userEmail = userEmail,
                                        currentLanguage = currentLanguage,
                                        onSelectLanguage = onSelectLanguage,
                                        isSaving = isSaving,
                                        onSaveShopProfile = viewModel::saveShopProfile,
                                        onSignOut = {
                                            signOut(credentialManager = credentialManager, scope = scope)
                                        },
                                        onNotify = viewModel::showMessage
                                    )
                                }
                            }

                            if (showCustomerSheet) {
                                AddEditCustomerSheet(
                                    existingCustomer = editingCustomer,
                                    isSaving = isSaving,
                                    onDismiss = { showCustomerSheet = false },
                                    onSave = { fullName, mobile, address, openingPaise, notes ->
                                        viewModel.saveCustomer(
                                            existingCustomer = editingCustomer,
                                            fullName = fullName,
                                            mobile = mobile,
                                            address = address,
                                            openingBalancePaise = openingPaise,
                                            notes = notes,
                                            onSuccess = { newId ->
                                                showCustomerSheet = false
                                                if (editingCustomer == null) {
                                                    selectedCustomerId = newId
                                                }
                                            }
                                        )
                                    }
                                )
                            }

                            if (showProfileDialog) {
                                ShopProfileDialog(
                                    existing = data.shopProfile,
                                    isSaving = isSaving,
                                    onDismiss = { showProfileDialog = false },
                                    onSave = { shop, owner, mobile, address, threshold ->
                                        viewModel.saveShopProfile(
                                            shopName = shop,
                                            ownerName = owner,
                                            mobile = mobile,
                                            address = address,
                                            lowStockThreshold = threshold,
                                            existingProfileExists = data.shopProfile != null,
                                            onSuccess = { showProfileDialog = false }
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
