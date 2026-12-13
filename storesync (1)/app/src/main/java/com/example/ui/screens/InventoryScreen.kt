package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BillPaymentMode
import com.example.data.model.Customer
import com.example.data.model.Product
import com.example.data.util.MoneyFormatter
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LowStockToneColors
import com.example.ui.components.StatusToneColors
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.MoneyMediumStyle
import com.example.ui.theme.MoneySmallStyle

private enum class StockFilter {
    ALL,
    LOW_STOCK,
    OUT_OF_STOCK,
    ARCHIVED;

    fun label(strings: AppStrings): String = when (this) {
        ALL -> strings.filterAll
        LOW_STOCK -> strings.filterLowStock
        OUT_OF_STOCK -> strings.filterOutOfStock
        ARCHIVED -> strings.filterArchived
    }
}

@Composable
fun InventoryScreen(
    products: List<Product>,
    customers: List<Customer>,
    defaultThreshold: Long,
    isSaving: Boolean,
    onAdjustStock: (Product, Long) -> Unit,
    onSaveProductAndAssign: (
        existing: Product?,
        name: String,
        sku: String,
        category: String,
        unit: String,
        purchasePaise: Long,
        sellingPaise: Long,
        stockQty: Long,
        lowThreshold: Long,
        selectedCustomers: List<Customer>,
        qtyPerCustomer: Long,
        paymentMode: BillPaymentMode,
        onDone: () -> Unit
    ) -> Unit
) {
    val strings = LocalAppStrings.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(StockFilter.ALL) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var scannedBarcodeForSheet by remember { mutableStateOf<String?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }
    var showQuickScanner by remember { mutableStateOf(false) }

    val filteredProducts = remember(products, searchQuery, selectedFilter) {
        products.filter { prod ->
            val matchesFilter = when (selectedFilter) {
                StockFilter.ALL -> !prod.archived
                StockFilter.LOW_STOCK -> !prod.archived && prod.isLowStock
                StockFilter.OUT_OF_STOCK -> !prod.archived && prod.stockQty == 0L
                StockFilter.ARCHIVED -> prod.archived
            }
            val q = searchQuery.trim().lowercase()
            val matchesSearch = q.isEmpty() ||
                prod.name.lowercase().contains(q) ||
                prod.sku.lowercase().contains(q) ||
                prod.category.lowercase().contains(q)
            matchesFilter && matchesSearch
        }
    }

    val active = remember(products) { products.filter { !it.archived } }
    val lowCount = remember(active) { active.count { it.isLowStock } }
    val totalRetailValue = remember(active) { active.sumOf { it.sellingPricePaise * it.stockQty } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SmallFloatingActionButton(
                    onClick = { showQuickScanner = true },
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.testTag("inventory_scan_fab")
                ) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan Product Barcode")
                }
                FloatingActionButton(
                    onClick = {
                        editingProduct = null
                        scannedBarcodeForSheet = null
                        showAddSheet = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_product_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Product")
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.stockInventoryTitle,
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = "${active.size} SKUs • ${MoneyFormatter.formatInr(totalRetailValue)} • $lowCount ${strings.filterLowStock}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { showQuickScanner = true },
                        modifier = Modifier.height(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.scanAction)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(strings.searchProductHint) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = strings.clear)
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("inventory_search_input")
                )

                Spacer(modifier = Modifier.height(8.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(StockFilter.entries) { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter.label(strings)) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (filteredProducts.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(top = 24.dp)) {
                        EmptyStatePanel(
                            icon = Icons.Default.Inventory2,
                            title = if (products.isEmpty()) strings.noProductsInStock else strings.noMatchingCustomers,
                            subtitle = if (products.isEmpty()) {
                                "Scan a product barcode with the camera or tap + to add inventory and assign to customers."
                            } else {
                                "Adjust your search or filter to view products."
                            },
                            actionLabel = if (products.isEmpty()) strings.scanAndAddProduct else null,
                            onActionClick = if (products.isEmpty()) {
                                { showQuickScanner = true }
                            } else null
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredProducts, key = { it.id }) { prod ->
                            ProductCard(
                                product = prod,
                                onClick = {
                                    editingProduct = prod
                                    scannedBarcodeForSheet = null
                                    showAddSheet = true
                                },
                                onDecrement = { onAdjustStock(prod, -1L) },
                                onIncrement = { onAdjustStock(prod, 1L) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showQuickScanner) {
        BarcodeScannerDialog(
            title = "Scan Product Barcode",
            subtitle = "Matches existing SKU or creates a new product",
            onBarcodeScanned = { code ->
                showQuickScanner = false
                val matched = products.firstOrNull { !it.archived && it.sku.equals(code, ignoreCase = true) }
                if (matched != null) {
                    editingProduct = matched
                    scannedBarcodeForSheet = null
                } else {
                    editingProduct = null
                    scannedBarcodeForSheet = code
                }
                showAddSheet = true
            },
            onDismiss = { showQuickScanner = false }
        )
    }

    if (showAddSheet) {
        AddEditProductSheet(
            existingProduct = editingProduct,
            initialBarcode = scannedBarcodeForSheet,
            customers = customers.filter { !it.archived },
            defaultThreshold = defaultThreshold,
            isSaving = isSaving,
            onDismiss = { showAddSheet = false },
            onSave = { name, sku, category, unit, purchasePaise, sellingPaise, qty, threshold, selectedCustomers, qtyPerCust, payMode ->
                onSaveProductAndAssign(
                    editingProduct,
                    name,
                    sku,
                    category,
                    unit,
                    purchasePaise,
                    sellingPaise,
                    qty,
                    threshold,
                    selectedCustomers,
                    qtyPerCust,
                    payMode
                ) {
                    showAddSheet = false
                }
            }
        )
    }
}

@Composable
private fun ProductCard(
    product: Product,
    onClick: () -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    val (stockBg, stockFg) = when {
        product.stockQty == 0L -> StatusToneColors(isDue = true)
        product.isLowStock -> LowStockToneColors()
        else -> StatusToneColors(isDue = false)
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${product.category} • ${product.sku}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Sell ${MoneyFormatter.formatInr(product.sellingPricePaise)}",
                        style = MoneySmallStyle,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Buy ${MoneyFormatter.formatInr(product.purchasePricePaise)}",
                        style = MoneySmallStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(color = stockBg, shape = MaterialTheme.shapes.small) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDecrement, modifier = Modifier.size(44.dp)) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Decrease stock",
                            tint = stockFg,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = product.stockQty.toString(),
                            style = MoneyMediumStyle,
                            color = stockFg
                        )
                        Text(
                            text = product.unit,
                            style = MaterialTheme.typography.labelSmall,
                            color = stockFg
                        )
                    }
                    IconButton(onClick = onIncrement, modifier = Modifier.size(44.dp)) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Increase stock",
                            tint = stockFg,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditProductSheet(
    existingProduct: Product?,
    initialBarcode: String? = null,
    customers: List<Customer> = emptyList(),
    initialSelectedCustomerIds: Set<String> = emptySet(),
    defaultThreshold: Long = 5L,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        sku: String,
        category: String,
        unit: String,
        purchasePaise: Long,
        sellingPaise: Long,
        qty: Long,
        threshold: Long,
        selectedCustomers: List<Customer>,
        qtyPerCustomer: Long,
        paymentMode: BillPaymentMode
    ) -> Unit
) {
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(existingProduct) { mutableStateOf(existingProduct?.name ?: "") }
    var sku by remember(existingProduct, initialBarcode) {
        mutableStateOf(existingProduct?.sku ?: initialBarcode.orEmpty())
    }
    var category by remember(existingProduct) { mutableStateOf(existingProduct?.category ?: "Groceries") }
    var unit by remember(existingProduct) { mutableStateOf(existingProduct?.unit ?: "pcs") }
    var purchaseText by remember(existingProduct) {
        mutableStateOf(
            existingProduct?.let { MoneyFormatter.formatEditableRupees(it.purchasePricePaise) } ?: ""
        )
    }
    var sellingText by remember(existingProduct) {
        mutableStateOf(
            existingProduct?.let { MoneyFormatter.formatEditableRupees(it.sellingPricePaise) } ?: ""
        )
    }
    var stockText by remember(existingProduct) {
        mutableStateOf(existingProduct?.stockQty?.toString() ?: "10")
    }
    var thresholdText by remember(existingProduct) {
        mutableStateOf((existingProduct?.lowStockThreshold ?: defaultThreshold).toString())
    }

    var selectedCustomerIds by remember(initialSelectedCustomerIds) {
        mutableStateOf(initialSelectedCustomerIds)
    }
    var qtyPerCustomerText by remember { mutableStateOf("1") }
    var assignPaymentMode by remember { mutableStateOf(BillPaymentMode.KHATA) }
    var showBarcodeScanner by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingProduct == null) strings.addProductTitle else strings.editProductTitle,
                    style = MaterialTheme.typography.headlineSmall
                )
                OutlinedButton(
                    onClick = { showBarcodeScanner = true },
                    modifier = Modifier
                        .height(42.dp)
                        .testTag("sheet_scan_barcode_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.QrCodeScanner,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.scanBarcode)
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(100); errorMsg = null },
                label = { Text("Product Name *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("product_name_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = sku,
                    onValueChange = { sku = it.take(40) },
                    label = { Text("Barcode / SKU") },
                    placeholder = { Text("Scan or auto") },
                    trailingIcon = {
                        IconButton(onClick = { showBarcodeScanner = true }) {
                            Icon(
                                imageVector = Icons.Default.QrCodeScanner,
                                contentDescription = "Scan barcode into SKU"
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1.3f).testTag("product_sku_input")
                )
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it.take(20) },
                    label = { Text("Unit *") },
                    placeholder = { Text("kg / pcs") },
                    singleLine = true,
                    modifier = Modifier.weight(0.7f)
                )
            }
            OutlinedTextField(
                value = category,
                onValueChange = { category = it.take(50) },
                label = { Text("Category") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = purchaseText,
                    onValueChange = { purchaseText = it; errorMsg = null },
                    label = { Text("Cost (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("product_cost_input")
                )
                OutlinedTextField(
                    value = sellingText,
                    onValueChange = { sellingText = it; errorMsg = null },
                    label = { Text("Selling (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("product_price_input")
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = stockText,
                    onValueChange = { stockText = it; errorMsg = null },
                    label = { Text("Stock Qty *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = thresholdText,
                    onValueChange = { thresholdText = it; errorMsg = null },
                    label = { Text("Low Alert At") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            // Assign / Bill Product directly to Respected or Wanted Customer(s)
            if (customers.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.PersonAdd,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.alsoAddToCustomers,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    customers.forEach { customer ->
                        val isSelected = customer.id in selectedCustomerIds
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedCustomerIds = if (isSelected) {
                                    selectedCustomerIds - customer.id
                                } else {
                                    selectedCustomerIds + customer.id
                                }
                            },
                            label = { Text(customer.fullName) }
                        )
                    }
                }
                if (selectedCustomerIds.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = qtyPerCustomerText,
                            onValueChange = { qtyPerCustomerText = it },
                            label = { Text("Qty / Person") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.width(120.dp)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(BillPaymentMode.KHATA, BillPaymentMode.CASH, BillPaymentMode.UPI).forEach { mode ->
                                FilterChip(
                                    selected = assignPaymentMode == mode,
                                    onClick = { assignPaymentMode = mode },
                                    label = { Text(mode.label) }
                                )
                            }
                        }
                    }
                }
            }

            if (errorMsg != null) {
                Text(errorMsg ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = {
                    val cleanName = name.trim()
                    if (cleanName.isEmpty()) {
                        errorMsg = "Product name is required."
                        return@Button
                    }
                    val costPaise = if (purchaseText.isBlank()) 0L else MoneyFormatter.parseRupeesToPaise(purchaseText)
                    val sellPaise = MoneyFormatter.parseRupeesToPaise(sellingText)
                    val qty = stockText.trim().toLongOrNull()
                    val threshold = thresholdText.trim().toLongOrNull() ?: defaultThreshold
                    if (costPaise == null || sellPaise == null || qty == null || qty < 0L || threshold < 0L) {
                        errorMsg = "Enter valid prices and non-negative stock numbers."
                        return@Button
                    }
                    val assignedList = customers.filter { it.id in selectedCustomerIds }
                    val qtyPerCust = qtyPerCustomerText.trim().toLongOrNull() ?: 1L
                    if (assignedList.isNotEmpty() && (sellPaise <= 0L || qtyPerCust <= 0L)) {
                        errorMsg = "Selling price and customer quantity must be > 0 to assign to customers."
                        return@Button
                    }
                    val totalAssigned = assignedList.size.toLong() * qtyPerCust
                    if (assignedList.isNotEmpty() && totalAssigned > qty) {
                        errorMsg = "Total assigned qty ($totalAssigned) exceeds available stock ($qty)."
                        return@Button
                    }
                    onSave(
                        cleanName,
                        sku.trim(),
                        category.trim(),
                        unit.trim(),
                        costPaise,
                        sellPaise,
                        qty,
                        threshold,
                        assignedList,
                        qtyPerCust,
                        assignPaymentMode
                    )
                },
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_product_button")
            ) {
                val label = when {
                    isSaving -> strings.saving
                    selectedCustomerIds.isNotEmpty() -> "${strings.saveAndAddToCustomersPrefix} (${selectedCustomerIds.size})"
                    else -> strings.saveProduct
                }
                Text(label, fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showBarcodeScanner) {
        BarcodeScannerDialog(
            title = "Scan Product Barcode",
            subtitle = "Auto-fills SKU / Barcode field",
            onBarcodeScanned = { code ->
                sku = code
                showBarcodeScanner = false
            },
            onDismiss = { showBarcodeScanner = false }
        )
    }
}
