package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Bill
import com.example.data.model.BillPaymentMode
import com.example.data.model.CartLineItem
import com.example.data.model.Customer
import com.example.data.model.Product
import com.example.data.util.MoneyFormatter
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.MoneyLargeStyle
import com.example.ui.theme.MoneyMediumStyle
import com.example.ui.theme.MoneySmallStyle
import com.example.ui.viewmodel.BillingCartState

@Composable
fun BillingScreen(
    cartState: BillingCartState,
    customers: List<Customer>,
    products: List<Product>,
    bills: List<Bill>,
    shopName: String,
    defaultThreshold: Long,
    isSaving: Boolean,
    onAddProduct: (Product) -> Unit,
    onAddCustomItem: (name: String, pricePaise: Long, qty: Long) -> Unit,
    onUpdateQty: (lineId: String, qty: Long) -> Unit,
    onSelectCustomer: (String?) -> Unit,
    onWalkInNameChange: (String) -> Unit,
    onDiscountChange: (String) -> Unit,
    onPaymentModeChange: (BillPaymentMode) -> Unit,
    onPartialPaidChange: (String) -> Unit,
    onClearCart: () -> Unit,
    onSubmitBill: () -> Unit,
    onDismissReceipt: () -> Unit,
    onCreateProductFromScan: (
        name: String,
        sku: String,
        category: String,
        unit: String,
        purchasePaise: Long,
        sellingPaise: Long,
        qty: Long,
        threshold: Long,
        onCreated: (String) -> Unit
    ) -> Unit,
    onNotify: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showProductPicker by remember { mutableStateOf(false) }
    var showCustomerPicker by remember { mutableStateOf(false) }
    var showCustomItemDialog by remember { mutableStateOf(false) }
    var showBarcodeScanner by remember { mutableStateOf(false) }
    var unknownScannedCode by remember { mutableStateOf<String?>(null) }

    val selectedCustomer = remember(customers, cartState.selectedCustomerId) {
        customers.firstOrNull { it.id == cartState.selectedCustomerId }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("${strings.createBillTab} (${cartState.items.size})") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("${strings.invoicesTab} (${bills.size})") }
                )
            }

            if (selectedTab == 0) {
                Column(modifier = Modifier.weight(1f)) {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        // Customer selector
                        item {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showCustomerPicker = true }
                                    .testTag("billing_customer_picker")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = selectedCustomer?.fullName ?: strings.walkInCustomer,
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = selectedCustomer?.let {
                                                "${strings.duePrefix} ${MoneyFormatter.formatInr(it.outstandingBalancePaise)}"
                                            } ?: strings.tapToLinkCustomer,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = strings.change,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            if (selectedCustomer == null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = cartState.walkInName,
                                    onValueChange = { onWalkInNameChange(it.take(80)) },
                                    label = { Text("${strings.walkInCustomer} (Optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        // Add Item Row with Camera Barcode Scan
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { showBarcodeScanner = true },
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("billing_scan_barcode_button")
                                ) {
                                    Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(strings.scanAction, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { showProductPicker = true },
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("billing_add_from_stock_button")
                                ) {
                                    Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(strings.stockAction, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { showCustomItemDialog = true },
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("billing_add_custom_item_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(strings.customAction, maxLines = 1)
                                }
                            }
                        }

                        if (cartState.items.isEmpty()) {
                            item {
                                EmptyStatePanel(
                                    icon = Icons.Default.QrCodeScanner,
                                    title = strings.billCartEmpty,
                                    subtitle = strings.billCartEmptySubtitle
                                )
                            }
                        } else {
                            items(cartState.items, key = { it.lineId }) { line ->
                                CartLineCard(
                                    line = line,
                                    onDecrement = { onUpdateQty(line.lineId, line.quantity - 1L) },
                                    onIncrement = { onUpdateQty(line.lineId, line.quantity + 1L) },
                                    onRemove = { onUpdateQty(line.lineId, 0L) }
                                )
                            }

                            item {
                                OutlinedTextField(
                                    value = cartState.discountInput,
                                    onValueChange = onDiscountChange,
                                    label = { Text(strings.discountLabel) },
                                    placeholder = { Text("0") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            item {
                                Text(
                                    text = strings.paymentModeLabel,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(BillPaymentMode.entries) { mode ->
                                        FilterChip(
                                            selected = cartState.paymentMode == mode,
                                            onClick = { onPaymentModeChange(mode) },
                                            label = { Text(mode.label) }
                                        )
                                    }
                                }
                                if (cartState.paymentMode == BillPaymentMode.PARTIAL) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = cartState.partialPaidInput,
                                        onValueChange = onPartialPaidChange,
                                        label = { Text("Paid Now (₹) — Remainder goes to Khata") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }

                    if (cartState.items.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 4.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Column {
                                    Text(
                                        text = strings.billTotal,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = MoneyFormatter.formatInr(cartState.totalPaise),
                                        style = MoneyLargeStyle,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = onClearCart) {
                                        Text(strings.clear)
                                    }
                                    Button(
                                        onClick = onSubmitBill,
                                        enabled = !cartState.isSubmitting,
                                        shape = MaterialTheme.shapes.medium,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("generate_bill_button")
                                    ) {
                                        Text(
                                            text = if (cartState.isSubmitting) strings.saving else strings.generateBill,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (bills.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                        EmptyStatePanel(
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            title = strings.noBillsYet,
                            subtitle = "Generated bills and split-payment invoices appear here automatically."
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(bills, key = { it.id }) { bill ->
                            BillHistoryCard(bill = bill, shopName = shopName)
                        }
                    }
                }
            }
        }
    }

    if (showBarcodeScanner) {
        BarcodeScannerDialog(
            title = "Scan Product to Bill",
            subtitle = selectedCustomer?.let { "Adding to ${it.fullName}'s bill" }
                ?: "Adds matched stock item to current bill",
            onBarcodeScanned = { code ->
                showBarcodeScanner = false
                val matched = products.firstOrNull { !it.archived && it.sku.equals(code, ignoreCase = true) }
                if (matched != null) {
                    val inCartQty = cartState.items.firstOrNull { it.productId == matched.id }?.quantity ?: 0L
                    onAddProduct(matched)
                    if (matched.stockQty > 0L && inCartQty < matched.stockQty) {
                        onNotify("Added ${matched.name} to bill.")
                    }
                } else {
                    unknownScannedCode = code
                }
            },
            onDismiss = { showBarcodeScanner = false }
        )
    }

    val newCode = unknownScannedCode
    if (newCode != null) {
        AddEditProductSheet(
            existingProduct = null,
            initialBarcode = newCode,
            customers = emptyList(),
            defaultThreshold = defaultThreshold,
            isSaving = isSaving,
            onDismiss = { unknownScannedCode = null },
            onSave = { name, sku, category, unit, cost, sell, qty, threshold, _, _, _ ->
                onCreateProductFromScan(name, sku, category, unit, cost, sell, qty, threshold) { newProductId ->
                    onAddProduct(
                        Product(
                            id = newProductId,
                            name = name,
                            sku = sku.ifBlank { newCode },
                            category = category,
                            unit = unit.ifBlank { "pcs" },
                            purchasePricePaise = cost,
                            sellingPricePaise = sell,
                            stockQty = qty,
                            lowStockThreshold = threshold
                        )
                    )
                    unknownScannedCode = null
                }
            }
        )
    }

    if (showProductPicker) {
        ProductPickerSheet(
            products = products.filter { !it.archived },
            onDismiss = { showProductPicker = false },
            onSelect = { product ->
                onAddProduct(product)
                showProductPicker = false
            }
        )
    }

    if (showCustomerPicker) {
        CustomerPickerSheet(
            customers = customers.filter { !it.archived },
            onDismiss = { showCustomerPicker = false },
            onSelect = { custId ->
                onSelectCustomer(custId)
                showCustomerPicker = false
            }
        )
    }

    if (showCustomItemDialog) {
        CustomItemDialog(
            onDismiss = { showCustomItemDialog = false },
            onAdd = { name, pricePaise, qty ->
                onAddCustomItem(name, pricePaise, qty)
                showCustomItemDialog = false
            }
        )
    }

    val generated = cartState.lastGeneratedBill
    if (generated != null) {
        BillReceiptDialog(
            bill = generated,
            shopName = shopName,
            onDismiss = onDismissReceipt
        )
    }
}

@Composable
private fun CartLineCard(
    line: CartLineItem,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onRemove: () -> Unit
) {
    val strings = LocalAppStrings.current
    val maxStock = line.maxAvailableStock
    val atStockLimit = maxStock != null && line.quantity >= maxStock

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = line.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${MoneyFormatter.formatInr(line.unitPricePaise)} / ${line.unit}",
                    style = MoneySmallStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (maxStock != null) {
                    Text(
                        text = if (atStockLimit) "${strings.maxAvailablePrefix} ($maxStock ${line.unit})" else "${strings.inStockPrefix} $maxStock ${line.unit}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (atStockLimit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDecrement, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Remove, contentDescription = "Decrease quantity")
                }
                Text(
                    text = line.quantity.toString(),
                    style = MoneyMediumStyle
                )
                IconButton(
                    onClick = onIncrement,
                    enabled = !atStockLimit,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Increase quantity")
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = MoneyFormatter.formatInr(line.lineTotalPaise),
                    style = MoneyMediumStyle,
                    color = MaterialTheme.colorScheme.primary
                )
                IconButton(onClick = onRemove, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Remove line",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun BillHistoryCard(bill: Bill, shopName: String) {
    val context = LocalContext.current
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${bill.billNumber} • ${bill.customerName}",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "${bill.paymentModeEnum.label} • ${MoneyFormatter.formatDateTime(bill.createdAtMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = MoneyFormatter.formatInr(bill.totalPaise),
                    style = MoneyMediumStyle,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = bill.itemsSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Paid: ${MoneyFormatter.formatInr(bill.paidPaise)} | Khata: ${MoneyFormatter.formatInr(bill.creditPaise)}",
                    style = MoneySmallStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                IconButton(onClick = {
                    val receipt = buildReceiptText(bill, shopName)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, receipt)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share Receipt"))
                }) {
                    Icon(Icons.Default.Share, contentDescription = "Share Bill Receipt")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductPickerSheet(
    products: List<Product>,
    onDismiss: () -> Unit,
    onSelect: (Product) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    val filtered = remember(products, query) {
        val q = query.trim().lowercase()
        products.filter { q.isEmpty() || it.name.lowercase().contains(q) || it.sku.lowercase().contains(q) }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Pick Stock Item", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search product or SKU...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (filtered.isEmpty()) {
                Text(
                    text = "No matching inventory items. Add products in the Stock tab or use Scan / Custom Item.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { prod ->
                        val isOutOfStock = prod.stockQty <= 0L
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(
                                alpha = if (isOutOfStock) 0.45f else 1f
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(prod) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(prod.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = if (isOutOfStock) "Out of stock (0 available)" else "Stock: ${prod.stockQty} ${prod.unit}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isOutOfStock) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = MoneyFormatter.formatInr(prod.sellingPricePaise),
                                    style = MoneyMediumStyle,
                                    color = if (isOutOfStock) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerPickerSheet(
    customers: List<Customer>,
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Select Customer", style = MaterialTheme.typography.titleLarge)
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(null) }
            ) {
                Text(
                    text = "Walk-in / Cash Customer",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(14.dp)
                )
            }
            LazyColumn(
                modifier = Modifier.height(300.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(customers, key = { it.id }) { cust ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(cust.id) }
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Column {
                                Text(cust.fullName, style = MaterialTheme.typography.titleSmall)
                                Text(cust.mobile, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                text = MoneyFormatter.formatInr(cust.outstandingBalancePaise),
                                style = MoneySmallStyle
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomItemDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, pricePaise: Long, qty: Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var qty by remember { mutableStateOf("1") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Custom Line Item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Item Name *") },
                    singleLine = true,
                    modifier = Modifier.testTag("custom_item_name")
                )
                OutlinedTextField(
                    value = price,
                    onValueChange = { price = it; error = null },
                    label = { Text("Unit Price (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.testTag("custom_item_price")
                )
                OutlinedTextField(
                    value = qty,
                    onValueChange = { qty = it; error = null },
                    label = { Text("Quantity *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.testTag("custom_item_qty")
                )
                if (error != null) {
                    Text(error ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val p = MoneyFormatter.parseRupeesToPaise(price)
                val q = qty.trim().toLongOrNull()
                if (name.isBlank() || p == null || p <= 0L || q == null || q <= 0L) {
                    error = "Enter valid name, price > 0, and qty > 0."
                    return@Button
                }
                onAdd(name.trim(), p, q)
            }) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun BillReceiptDialog(
    bill: Bill,
    shopName: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        },
        title = { Text("Bill ${bill.billNumber} Created") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Customer: ${bill.customerName}", style = MaterialTheme.typography.titleSmall)
                Text(bill.itemsSummary, style = MaterialTheme.typography.bodySmall)
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("Total: ${MoneyFormatter.formatInr(bill.totalPaise)}", style = MoneyMediumStyle)
                Text(
                    text = "Paid (${bill.paymentModeEnum.label}): ${MoneyFormatter.formatInr(bill.paidPaise)} | Khata: ${MoneyFormatter.formatInr(bill.creditPaise)}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Done") }
        },
        dismissButton = {
            TextButton(onClick = {
                val receipt = buildReceiptText(bill, shopName)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, receipt)
                }
                context.startActivity(Intent.createChooser(intent, "Share Bill Receipt"))
            }) {
                Text("Share Receipt")
            }
        }
    )
}

private fun buildReceiptText(bill: Bill, shopName: String): String = buildString {
    appendLine(shopName.ifBlank { "StoreSync Store" })
    appendLine("Invoice: ${bill.billNumber}")
    appendLine("Customer: ${bill.customerName}")
    appendLine("Items: ${bill.itemsSummary}")
    appendLine("Total: ${MoneyFormatter.formatInr(bill.totalPaise)}")
    appendLine("Paid: ${MoneyFormatter.formatInr(bill.paidPaise)} (${bill.paymentModeEnum.label})")
    if (bill.creditPaise > 0L) {
        appendLine("Added to Khata: ${MoneyFormatter.formatInr(bill.creditPaise)}")
    }
    append("Thank you for shopping with us!")
}
