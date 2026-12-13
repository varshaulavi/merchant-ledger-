package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.BillPaymentMode
import com.example.data.model.Customer
import com.example.data.model.LedgerTransaction
import com.example.data.model.PaymentMode
import com.example.data.model.Product
import com.example.data.model.TxType
import com.example.data.util.MoneyFormatter
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusToneColors
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.MoneyLargeStyle
import com.example.ui.theme.MoneyMediumStyle
import com.example.ui.theme.MoneySmallStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerDetailScreen(
    customer: Customer,
    shopName: String,
    transactions: List<LedgerTransaction>,
    products: List<Product>,
    allCustomers: List<Customer>,
    defaultThreshold: Long,
    isSaving: Boolean,
    onBack: () -> Unit,
    onEditCustomer: () -> Unit,
    onToggleArchive: () -> Unit,
    onRecordEntry: (txType: TxType, amountPaise: Long, paymentMode: PaymentMode, notes: String, onDone: () -> Unit) -> Unit,
    onBillScannedProduct: (product: Product, qty: Long, paymentMode: BillPaymentMode, onDone: () -> Unit) -> Unit,
    onCreateProductForCustomers: (
        name: String,
        sku: String,
        category: String,
        unit: String,
        purchasePaise: Long,
        sellingPaise: Long,
        stockQty: Long,
        threshold: Long,
        selectedCustomers: List<Customer>,
        qtyPerCustomer: Long,
        paymentMode: BillPaymentMode,
        onDone: () -> Unit
    ) -> Unit
) {
    BackHandler(onBack = onBack)

    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var activeEntryType by remember { mutableStateOf<TxType?>(null) }
    var showBarcodeScanner by remember { mutableStateOf(false) }
    var matchedScannedProduct by remember { mutableStateOf<Product?>(null) }
    var unknownScannedCode by remember { mutableStateOf<String?>(null) }

    val customerTx = remember(transactions, customer.id) {
        transactions.filter { it.customerId == customer.id }
    }
    val isDue = customer.outstandingBalancePaise > 0L
    val (balanceBg, balanceFg) = StatusToneColors(isDue = isDue)

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = customer.fullName,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = customer.mobile,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.testTag("customer_detail_back")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Customers"
                    )
                }
            },
            actions = {
                IconButton(onClick = {
                    val msg = buildString {
                        append("Namaste ${customer.fullName},\n")
                        append("Your Khata balance at ${shopName.ifBlank { "our shop" }} is ")
                        append(MoneyFormatter.formatInr(customer.outstandingBalancePaise))
                        append(".\nThank you!")
                    }
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, msg)
                    }
                    context.startActivity(Intent.createChooser(intent, "Send Payment Reminder"))
                }) {
                    Icon(Icons.Default.Share, contentDescription = "Share Khata Reminder")
                }
                IconButton(onClick = onEditCustomer) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit Customer")
                }
                IconButton(onClick = onToggleArchive) {
                    Icon(
                        imageVector = if (customer.archived) Icons.Default.Unarchive else Icons.Default.Archive,
                        contentDescription = if (customer.archived) "Restore Customer" else "Archive Customer"
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        )

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = balanceBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = if (isDue) strings.outstandingKhataDue else strings.accountSettled,
                                style = MaterialTheme.typography.labelMedium,
                                color = balanceFg
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = MoneyFormatter.formatInr(customer.outstandingBalancePaise),
                                style = MoneyLargeStyle,
                                color = balanceFg
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                BreakdownColumn("Opening", customer.openingBalancePaise)
                                BreakdownColumn("Total Udhar", customer.totalCreditPaise + customer.totalAdjustmentPaise)
                                BreakdownColumn("Total Paid", customer.totalPaymentPaise)
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { activeEntryType = TxType.CREDIT_SALE },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("give_udhar_button")
                        ) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.giveUdhar, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { activeEntryType = TxType.PAYMENT_RECEIVED },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("got_payment_button")
                        ) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.gotPayment, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    FilledTonalButton(
                        onClick = { showBarcodeScanner = true },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("customer_scan_product_button")
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("${strings.scanAndAddProductTo} ${customer.fullName}", fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { activeEntryType = TxType.CREDIT_ADJUSTMENT },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text(strings.addCreditAdjustment)
                    }
                }

                item {
                    Text(
                        text = "${strings.passbookHistory} (${customerTx.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                if (customerTx.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Default.ArrowUpward,
                            title = "No Ledger Entries Yet",
                            subtitle = "Use Give Udhar, Got Payment, or Scan & Add Product above for ${customer.fullName}."
                        )
                    }
                } else {
                    items(customerTx, key = { it.id }) { tx ->
                        TransactionRowCard(tx = tx)
                    }
                }
            }
        }
    }

    val entryType = activeEntryType
    if (entryType != null) {
        RecordLedgerEntrySheet(
            customer = customer,
            txType = entryType,
            isSaving = isSaving,
            onDismiss = { activeEntryType = null },
            onSubmit = { amountPaise, mode, notes ->
                onRecordEntry(entryType, amountPaise, mode, notes) {
                    activeEntryType = null
                }
            }
        )
    }

    if (showBarcodeScanner) {
        BarcodeScannerDialog(
            title = "Scan Product for ${customer.fullName}",
            subtitle = "Scans existing item or lets you add & bill a new one",
            onBarcodeScanned = { code ->
                showBarcodeScanner = false
                val matched = products.firstOrNull { !it.archived && it.sku.equals(code, ignoreCase = true) }
                if (matched != null) {
                    matchedScannedProduct = matched
                } else {
                    unknownScannedCode = code
                }
            },
            onDismiss = { showBarcodeScanner = false }
        )
    }

    val scannedProd = matchedScannedProduct
    if (scannedProd != null) {
        ConfirmProductForCustomerDialog(
            product = scannedProd,
            customer = customer,
            isSaving = isSaving,
            onDismiss = { matchedScannedProduct = null },
            onConfirm = { qty, mode ->
                onBillScannedProduct(scannedProd, qty, mode) {
                    matchedScannedProduct = null
                }
            }
        )
    }

    val newCode = unknownScannedCode
    if (newCode != null) {
        AddEditProductSheet(
            existingProduct = null,
            initialBarcode = newCode,
            customers = allCustomers.filter { !it.archived },
            initialSelectedCustomerIds = setOf(customer.id),
            defaultThreshold = defaultThreshold,
            isSaving = isSaving,
            onDismiss = { unknownScannedCode = null },
            onSave = { name, sku, category, unit, cost, sell, qty, threshold, selectedCustomers, qtyPerCust, payMode ->
                onCreateProductForCustomers(
                    name,
                    sku,
                    category,
                    unit,
                    cost,
                    sell,
                    qty,
                    threshold,
                    selectedCustomers,
                    qtyPerCust,
                    payMode
                ) {
                    unknownScannedCode = null
                }
            }
        )
    }
}

@Composable
private fun ConfirmProductForCustomerDialog(
    product: Product,
    customer: Customer,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (qty: Long, mode: BillPaymentMode) -> Unit
) {
    val maxStock = product.stockQty
    val isOutOfStock = maxStock <= 0L
    var qty by remember(product.id) { mutableLongStateOf(if (isOutOfStock) 0L else 1L) }
    var paymentMode by remember { mutableStateOf(BillPaymentMode.KHATA) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to ${customer.fullName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(product.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${MoneyFormatter.formatInr(product.sellingPricePaise)} / ${product.unit} • In Stock: ${product.stockQty}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isOutOfStock) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isOutOfStock) {
                    Text(
                        text = "This item is out of stock (0 available) and cannot be billed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Quantity", style = MaterialTheme.typography.titleSmall)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { if (qty > 1L) qty-- },
                                enabled = qty > 1L
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "Decrease quantity")
                            }
                            Text(qty.toString(), style = MoneyMediumStyle)
                            IconButton(
                                onClick = { if (qty < maxStock) qty++ },
                                enabled = qty < maxStock
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Increase quantity")
                            }
                        }
                    }
                    if (qty >= maxStock) {
                        Text(
                            text = "Maximum available stock reached ($maxStock ${product.unit}).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(BillPaymentMode.KHATA, BillPaymentMode.CASH, BillPaymentMode.UPI).forEach { mode ->
                            FilterChip(
                                selected = paymentMode == mode,
                                onClick = { paymentMode = mode },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    Text(
                        text = "Total: ${MoneyFormatter.formatInr(product.sellingPricePaise * qty)}",
                        style = MoneyMediumStyle,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(qty, paymentMode) },
                enabled = !isSaving && !isOutOfStock && qty in 1L..maxStock
            ) {
                Text(if (isSaving) "Adding..." else "Confirm & Bill")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun BreakdownColumn(label: String, paise: Long) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = MoneyFormatter.formatInr(paise),
            style = MoneySmallStyle,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordLedgerEntrySheet(
    customer: Customer,
    txType: TxType,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (amountPaise: Long, paymentMode: PaymentMode, notes: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var amountText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    val allowedModes = if (txType == TxType.PAYMENT_RECEIVED) {
        listOf(PaymentMode.CASH, PaymentMode.UPI, PaymentMode.BANK)
    } else {
        listOf(PaymentMode.KHATA)
    }
    var selectedMode by remember(txType) { mutableStateOf(allowedModes.first()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "${txType.label} • ${customer.fullName}",
                style = MaterialTheme.typography.headlineSmall
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it
                    errorMsg = null
                },
                label = { Text("Amount (₹) *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ledger_amount_input")
            )

            if (txType == TxType.PAYMENT_RECEIVED && customer.outstandingBalancePaise > 0L) {
                AssistChip(
                    onClick = {
                        amountText = MoneyFormatter.formatEditableRupees(customer.outstandingBalancePaise)
                        errorMsg = null
                    },
                    label = {
                        Text("Settle full due (${MoneyFormatter.formatInr(customer.outstandingBalancePaise)})")
                    }
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                allowedModes.forEach { mode ->
                    FilterChip(
                        selected = selectedMode == mode,
                        onClick = { selectedMode = mode },
                        label = { Text(mode.label) }
                    )
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(300) },
                label = { Text("Item / Note (Optional)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            if (errorMsg != null) {
                Text(
                    text = errorMsg ?: "",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Button(
                onClick = {
                    val paise = MoneyFormatter.parseRupeesToPaise(amountText)
                    if (paise == null || paise <= 0L) {
                        errorMsg = "Enter an amount greater than ₹0."
                        return@Button
                    }
                    onSubmit(paise, selectedMode, notes.trim())
                },
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("submit_ledger_entry_button")
            ) {
                Text(if (isSaving) "Saving..." else "Confirm Entry", fontWeight = FontWeight.Bold)
            }
        }
    }
}
