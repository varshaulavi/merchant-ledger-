package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.BillCartLine
import com.example.data.local.BillEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.PaymentMode
import com.example.data.local.TxType
import com.example.ui.KhataViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MoneyText
import com.example.ui.components.PaymentReminderDraftDialog
import com.example.ui.components.ShareUtils
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPositive
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TealSecondary
import com.example.util.IndianDateUtils
import com.example.util.LocalAppStrings
import com.example.util.MoneyUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerDetailScreen(
    customerId: String,
    viewModel: KhataViewModel,
    onGoToInventory: () -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val customer by remember(customerId) { viewModel.observeCustomer(customerId) }
        .collectAsStateWithLifecycle(initialValue = null)
    val transactions by remember(customerId) { viewModel.observeCustomerTransactions(customerId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val customerBills = remember(state.billsWithProfit, customerId) {
        state.billsWithProfit.filter { it.bill.customerId == customerId }
    }

    var showDuePaymentDialog by remember { mutableStateOf(false) }
    var showReminderDraftDialog by remember { mutableStateOf(false) }

    // Step-by-step Billing State
    var productSearch by remember { mutableStateOf("") }
    val cart = remember { mutableStateMapOf<String, Int>() }
    var discountText by remember { mutableStateOf("") }
    var billError by remember { mutableStateOf<String?>(null) }
    var completedBillInfo by remember { mutableStateOf<BillMessagePayload?>(null) }
    var completedPaymentInfo by remember { mutableStateOf<PaymentMessagePayload?>(null) }

    val filteredProducts = remember(state.products, productSearch) {
        state.products.filter {
            productSearch.isBlank() ||
                it.name.contains(productSearch, ignoreCase = true) ||
                it.sku.contains(productSearch, ignoreCase = true)
        }
    }

    val cartLines = remember(cart.toMap(), state.products) {
        cart.entries.mapNotNull { (pid, qty) ->
            val p = state.products.find { it.id == pid } ?: return@mapNotNull null
            if (qty <= 0) return@mapNotNull null
            BillCartLine(
                productId = p.id,
                productName = p.name,
                sku = p.sku,
                quantity = qty,
                unitPricePaise = p.sellingPricePaise
            )
        }
    }
    val subtotalPaise = cartLines.sumOf { it.lineTotalPaise }
    val discountPaise = MoneyUtils.parseRupeesToPaise(discountText) ?: 0L
    val grandTotalPaise = (subtotalPaise - discountPaise).coerceAtLeast(0L)

    fun submitBill(cust: CustomerEntity, mode: PaymentMode) {
        val disc = if (discountText.isBlank()) 0L else MoneyUtils.parseRupeesToPaise(discountText)
        if (disc == null || disc > subtotalPaise) {
            billError = "Discount cannot exceed subtotal"
            return
        }
        val finalTotal = subtotalPaise - disc
        if (finalTotal <= 0L) {
            billError = "Total must be greater than ₹0"
            return
        }
        val paid = if (mode == PaymentMode.KHATA) 0L else finalTotal
        val credit = if (mode == PaymentMode.KHATA) finalTotal else 0L

        viewModel.createBill(
            customerId = cust.id,
            customerName = cust.fullName,
            lines = cartLines,
            discountPaise = disc,
            paidPaise = paid,
            creditPaise = credit,
            paymentMode = mode,
            notes = ""
        ) { created ->
            cart.clear()
            discountText = ""
            billError = null
            val updatedDue = if (mode == PaymentMode.KHATA) {
                cust.outstandingBalancePaise + created.creditPaise
            } else {
                cust.outstandingBalancePaise
            }
            val directMsg = viewModel.buildDirectBillMessage(created, updatedDue)
            val smsLaunched = ShareUtils.sendDirectSms(context, cust.mobile, directMsg)
            if (smsLaunched) {
                viewModel.logDirectMessageSent(cust.fullName, cust.id, "SMS", created.billNumber)
            }
            completedBillInfo = BillMessagePayload(
                bill = created,
                customerPhone = cust.mobile,
                directMessage = directMsg
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(customer?.fullName ?: strings.customersTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                    }
                },
                actions = {
                    customer?.let { c ->
                        IconButton(
                            onClick = {
                                val statement = viewModel.buildCustomerStatement(c, transactions)
                                ShareUtils.shareText(context, "${c.fullName} Statement", statement)
                            }
                        ) {
                            Icon(Icons.Rounded.Share, strings.statementLabel)
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        val cust = customer
        if (cust == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Loading customer...")
            }
        } else {
            val hasDue = cust.outstandingBalancePaise > 0L

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .testTag("customer_detail_screen"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Customer Profile & Due Hero Card
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = NavyPrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cust.fullName,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White
                                    )
                                    Text(
                                        text = buildString {
                                            append(cust.mobile)
                                            if (cust.address.isNotBlank()) append(" • ${cust.address}")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.82f)
                                    )
                                }
                                Surface(
                                    color = if (hasDue) CoralDanger else EmeraldPositive,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = if (hasDue) strings.dueBalanceLabel else strings.settledLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            Column {
                                Text(
                                    text = strings.netDueBalance,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                                MoneyText(
                                    paise = cust.outstandingBalancePaise,
                                    color = if (hasDue) Color(0xFFFCA5A5) else Color(0xFF6EE7B7),
                                    fontSize = 30.sp,
                                    exact = true
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                BreakdownPill("Opening", cust.openingBalancePaise)
                                BreakdownPill("Due Added", cust.totalCreditPaise)
                                BreakdownPill("Paid", cust.totalPaymentPaise + cust.totalAdjustmentPaise)
                            }
                        }
                    }
                }

                // 2. Record Due Payment + Send Reminder Buttons
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { showDuePaymentDialog = true },
                            enabled = hasDue,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPositive),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("record_due_payment_button")
                        ) {
                            Icon(Icons.Rounded.Payments, null, Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = strings.recordDuePayment,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FilledTonalButton(
                                onClick = { showReminderDraftDialog = true },
                                enabled = hasDue,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("send_reminder_button")
                            ) {
                                Icon(Icons.Rounded.NotificationsActive, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.sendReminder, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = {
                                    val statement = viewModel.buildCustomerStatement(cust, transactions)
                                    ShareUtils.shareText(context, "${cust.fullName} Statement", statement)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("share_statement_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ReceiptLong, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.statementLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                // 3. Step-by-Step Billing Flow: Add Purchased Products & 3-Button Checkout
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("customer_new_bill_section")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.AddShoppingCart, null, tint = TealSecondary)
                                Column {
                                    Text(
                                        text = strings.newBillSectionTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = strings.addPurchasedProducts,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (state.products.isEmpty()) {
                                EmptyStateCard(
                                    icon = Icons.Rounded.Inventory2,
                                    title = "No Inventory Products",
                                    subtitle = "Add products in the Inventory tab first so billing can deduct stock automatically.",
                                    ctaLabel = strings.navInventory,
                                    onCtaClick = onGoToInventory
                                )
                            } else {
                                OutlinedTextField(
                                    value = productSearch,
                                    onValueChange = { productSearch = it },
                                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                                    placeholder = { Text(strings.searchProductHint) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("bill_product_search_input")
                                )

                                filteredProducts.forEach { product ->
                                    val qty = cart[product.id] ?: 0
                                    val outOfStock = product.stockQty <= 0
                                    val isLow = product.stockQty in 1..product.lowStockThreshold

                                    Surface(
                                        color = if (qty > 0) TealSecondary.copy(alpha = 0.08f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Text(
                                                    text = product.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(
                                                        text = "${MoneyUtils.formatInr(product.sellingPricePaise)} / ${product.unit}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = NavyPrimary
                                                    )
                                                    Surface(
                                                        color = when {
                                                            outOfStock -> CoralDanger.copy(alpha = 0.14f)
                                                            isLow -> AmberWarning.copy(alpha = 0.16f)
                                                            else -> EmeraldPositive.copy(alpha = 0.14f)
                                                        },
                                                        shape = RoundedCornerShape(6.dp)
                                                    ) {
                                                        Text(
                                                            text = when {
                                                                outOfStock -> strings.outOfStockBadge
                                                                isLow -> strings.lowStockBadge(product.stockQty, product.unit)
                                                                else -> strings.inStockBadge(product.stockQty, product.unit)
                                                            },
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = when {
                                                                outOfStock -> CoralDanger
                                                                isLow -> AmberWarning
                                                                else -> EmeraldPositive
                                                            },
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }

                                            Spacer(Modifier.width(8.dp))

                                            if (qty == 0) {
                                                Button(
                                                    onClick = {
                                                        if (product.stockQty > 0) {
                                                            cart[product.id] = 1
                                                            billError = null
                                                        }
                                                    },
                                                    enabled = !outOfStock,
                                                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier
                                                        .height(48.dp)
                                                        .testTag("add_product_${product.id}")
                                                ) {
                                                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(strings.addBtn)
                                                }
                                            } else {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    IconButton(
                                                        onClick = {
                                                            if (qty <= 1) cart.remove(product.id)
                                                            else cart[product.id] = qty - 1
                                                        },
                                                        modifier = Modifier
                                                            .size(44.dp)
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                                    ) {
                                                        Icon(Icons.Rounded.Remove, "Decrease quantity")
                                                    }
                                                    Text(
                                                        text = qty.toString(),
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    IconButton(
                                                        onClick = {
                                                            if (qty < product.stockQty) {
                                                                cart[product.id] = qty + 1
                                                            }
                                                        },
                                                        enabled = qty < product.stockQty,
                                                        modifier = Modifier
                                                            .size(44.dp)
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .background(TealSecondary)
                                                    ) {
                                                        Icon(Icons.Rounded.Add, "Increase quantity", tint = Color.White)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Checkout Section when items are in cart
                                if (cartLines.isNotEmpty()) {
                                    HorizontalDivider()

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = strings.billSummaryLabel(cartLines.sumOf { it.quantity }),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        TextButton(onClick = { cart.clear(); billError = null }) {
                                            Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Clear")
                                        }
                                    }

                                    cartLines.forEach { line ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "${line.productName} x${line.quantity}",
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.weight(1f)
                                            )
                                            MoneyText(paise = line.lineTotalPaise, fontSize = 14.sp)
                                        }
                                    }

                                    OutlinedTextField(
                                        value = discountText,
                                        onValueChange = { discountText = it; billError = null },
                                        label = { Text(strings.discountOptional) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(strings.grandTotalLabel, style = MaterialTheme.typography.titleMedium)
                                        MoneyText(
                                            paise = grandTotalPaise,
                                            color = NavyPrimary,
                                            fontSize = 24.sp,
                                            exact = true
                                        )
                                    }

                                    if (billError != null) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.errorContainer,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = billError ?: "",
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = strings.choosePaymentMode,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    // 3 Simple One-Tap Payment Mode Checkout Buttons
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Button(
                                            onClick = { submitBill(cust, PaymentMode.CASH) },
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPositive),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(54.dp)
                                                .testTag("checkout_cash_button")
                                        ) {
                                            Icon(Icons.Rounded.Payments, null, Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(strings.cashBtn, maxLines = 1, fontWeight = FontWeight.Bold)
                                        }
                                        Button(
                                            onClick = { submitBill(cust, PaymentMode.UPI) },
                                            colors = ButtonDefaults.buttonColors(containerColor = TealSecondary),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(54.dp)
                                                .testTag("checkout_online_button")
                                        ) {
                                            Icon(Icons.Rounded.AccountBalance, null, Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(strings.onlineUpiBtn, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    Button(
                                        onClick = { submitBill(cust, PaymentMode.KHATA) },
                                        colors = ButtonDefaults.buttonColors(containerColor = CoralDanger),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(54.dp)
                                            .testTag("checkout_due_button")
                                    ) {
                                        Icon(Icons.Rounded.Schedule, null, Modifier.size(20.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = strings.duePayLaterBtn,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Customer Past Bills
                if (customerBills.isNotEmpty()) {
                    item {
                        Text(
                            text = "${strings.pastBillsHistory} (${customerBills.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    items(customerBills, key = { "bill_${it.bill.id}" }) { bwp ->
                        val bill = bwp.bill
                        val (badgeLabel, badgeColor) = when {
                            bill.creditPaise > 0L && bill.paidPaise == 0L -> strings.statusDue to CoralDanger
                            bill.creditPaise > 0L -> strings.statusSplit to AmberWarning
                            bill.paymentMode == PaymentMode.UPI.name -> strings.statusPaidOnline to TealSecondary
                            else -> strings.statusPaidCash to EmeraldPositive
                        }
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${bill.billNumber} • ${IndianDateUtils.formatDateTime(bill.createdAtMillis)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Surface(
                                        color = badgeColor.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = badgeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = badgeColor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = bill.itemsSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    MoneyText(paise = bill.totalPaise, color = NavyPrimary, fontSize = 15.sp, exact = true)
                                    Text(
                                        text = "${strings.profitPerBill}: +${MoneyUtils.formatInrExact(bwp.profitPaise)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldPositive
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Ledger History
                item {
                    Text(
                        text = "${strings.ledgerEntriesHistory} (${transactions.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                if (transactions.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                            title = "No Transactions Yet",
                            subtitle = "Bills and due payments for this customer will appear here."
                        )
                    }
                } else {
                    items(transactions, key = { it.id }) { tx ->
                        val isDebit = tx.txType == TxType.CREDIT_SALE.name
                        val color = if (isDebit) CoralDanger else EmeraldPositive
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when (tx.txType) {
                                            TxType.CREDIT_SALE.name -> "Due Bill (${tx.paymentMode})"
                                            TxType.PAYMENT_RECEIVED.name -> "Due Payment (${tx.paymentMode})"
                                            TxType.CREDIT_ADJUSTMENT.name -> "Adjustment"
                                            else -> "Paid Bill (${tx.paymentMode})"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = IndianDateUtils.formatDateTime(tx.createdAtMillis),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (tx.itemsSummary.isNotBlank()) {
                                        Text(
                                            text = tx.itemsSummary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    MoneyText(paise = tx.amountPaise, color = color, fontSize = 15.sp)
                                    Text(
                                        text = "Due: ${MoneyUtils.formatInr(tx.runningBalanceAfterPaise)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val currentCustomer = customer
    if (currentCustomer != null && showDuePaymentDialog) {
        DuePaymentDialog(
            customer = currentCustomer,
            onDismiss = { showDuePaymentDialog = false },
            onConfirm = { amountPaise, mode, notes ->
                viewModel.recordKhataEntry(
                    customerId = currentCustomer.id,
                    txType = TxType.PAYMENT_RECEIVED,
                    amountPaise = amountPaise,
                    paymentMode = mode,
                    itemsSummary = "",
                    notes = notes
                ) { updatedCustomer ->
                    showDuePaymentDialog = false
                    val directMsg = viewModel.buildDirectPaymentMessage(
                        customerName = updatedCustomer.fullName,
                        paidPaise = amountPaise,
                        paymentMode = mode,
                        remainingDuePaise = updatedCustomer.outstandingBalancePaise
                    )
                    val smsLaunched = ShareUtils.sendDirectSms(context, updatedCustomer.mobile, directMsg)
                    if (smsLaunched) {
                        viewModel.logDirectMessageSent(
                            updatedCustomer.fullName,
                            updatedCustomer.id,
                            "SMS",
                            "Payment ${MoneyUtils.formatInrExact(amountPaise)}"
                        )
                    }
                    completedPaymentInfo = PaymentMessagePayload(
                        customerName = updatedCustomer.fullName,
                        customerId = updatedCustomer.id,
                        customerPhone = updatedCustomer.mobile,
                        paidPaise = amountPaise,
                        paymentMode = mode,
                        remainingDuePaise = updatedCustomer.outstandingBalancePaise,
                        directMessage = directMsg
                    )
                }
            }
        )
    }

    if (currentCustomer != null && showReminderDraftDialog) {
        val initialDraft = remember(currentCustomer.id, currentCustomer.outstandingBalancePaise, transactions) {
            viewModel.buildPaymentReminder(
                customer = currentCustomer,
                transactions = transactions,
                includeItemized = true,
                includePaymentNote = true
            )
        }
        PaymentReminderDraftDialog(
            customerName = currentCustomer.fullName,
            customerPhone = currentCustomer.mobile,
            initialDraft = initialDraft,
            onRegenerateDraft = { itemized, payNote ->
                viewModel.buildPaymentReminder(
                    customer = currentCustomer,
                    transactions = transactions,
                    includeItemized = itemized,
                    includePaymentNote = payNote
                )
            },
            onDismiss = { showReminderDraftDialog = false },
            onSendSms = { finalText ->
                val ok = ShareUtils.sendDirectSms(context, currentCustomer.mobile, finalText)
                if (ok) {
                    viewModel.logDirectMessageSent(currentCustomer.fullName, currentCustomer.id, "SMS", "Due Reminder")
                    viewModel.markReminderShared(currentCustomer)
                } else {
                    ShareUtils.shareText(context, "Payment Reminder - ${currentCustomer.fullName}", finalText)
                }
                showReminderDraftDialog = false
            },
            onSendWhatsApp = { finalText ->
                val ok = ShareUtils.sendDirectWhatsApp(context, currentCustomer.mobile, finalText)
                if (ok) {
                    viewModel.logDirectMessageSent(currentCustomer.fullName, currentCustomer.id, "WHATSAPP", "Due Reminder")
                    viewModel.markReminderShared(currentCustomer)
                } else {
                    ShareUtils.shareText(context, "Payment Reminder - ${currentCustomer.fullName}", finalText)
                }
                showReminderDraftDialog = false
            },
            onShare = { finalText ->
                ShareUtils.shareText(context, "Payment Reminder - ${currentCustomer.fullName}", finalText)
                viewModel.markReminderShared(currentCustomer)
                showReminderDraftDialog = false
            },
            onCopied = {
                viewModel.showMessage("Reminder draft copied to clipboard")
            }
        )
    }

    completedBillInfo?.let { payload ->
        val bill = payload.bill
        AlertDialog(
            onDismissRequest = { completedBillInfo = null },
            icon = { Icon(Icons.Rounded.CheckCircle, null, tint = EmeraldPositive, modifier = Modifier.size(40.dp)) },
            title = { Text(strings.billCreatedTitle(bill.billNumber)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${bill.customerName} (${payload.customerPhone})", style = MaterialTheme.typography.titleSmall)
                    Text(IndianDateUtils.formatDateTime(bill.createdAtMillis), style = MaterialTheme.typography.bodySmall)
                    Text(bill.itemsSummary, style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider()
                    Text("Total: ${MoneyUtils.formatInrExact(bill.totalPaise)}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (bill.creditPaise > 0L) "${strings.statusDue}: ${MoneyUtils.formatInrExact(bill.creditPaise)}"
                        else "Paid (${bill.paymentMode}): ${MoneyUtils.formatInrExact(bill.paidPaise)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (bill.creditPaise > 0L) CoralDanger else EmeraldPositive,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = strings.directMessageReadyHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = TealSecondary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = payload.directMessage,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                val ok = ShareUtils.sendDirectSms(context, payload.customerPhone, payload.directMessage)
                                if (ok) {
                                    viewModel.logDirectMessageSent(bill.customerName, bill.customerId, "SMS", bill.billNumber)
                                } else {
                                    ShareUtils.shareText(context, "Bill ${bill.billNumber}", payload.directMessage)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("bill_send_sms_button")
                        ) {
                            Icon(Icons.Rounded.Sms, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.sendSmsDirect, maxLines = 1)
                        }
                        Button(
                            onClick = {
                                val ok = ShareUtils.sendDirectWhatsApp(context, payload.customerPhone, payload.directMessage)
                                if (ok) {
                                    viewModel.logDirectMessageSent(bill.customerName, bill.customerId, "WHATSAPP", bill.billNumber)
                                } else {
                                    ShareUtils.shareText(context, "Bill ${bill.billNumber}", payload.directMessage)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPositive),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("bill_send_whatsapp_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Chat, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.sendWhatsAppDirect, maxLines = 1)
                        }
                    }
                }
            },
            confirmButton = {
                OutlinedButton(
                    onClick = {
                        ShareUtils.shareText(context, "Bill ${bill.billNumber}", payload.directMessage)
                    }
                ) {
                    Icon(Icons.Rounded.Share, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.shareReceipt)
                }
            },
            dismissButton = {
                TextButton(onClick = { completedBillInfo = null }) { Text(strings.doneLabel) }
            }
        )
    }

    completedPaymentInfo?.let { payment ->
        AlertDialog(
            onDismissRequest = { completedPaymentInfo = null },
            icon = { Icon(Icons.Rounded.CheckCircle, null, tint = EmeraldPositive, modifier = Modifier.size(40.dp)) },
            title = { Text(strings.paymentReceiptTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${payment.customerName} (${payment.customerPhone})", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "${strings.cashBtn}/${strings.onlineUpiBtn}: ${MoneyUtils.formatInrExact(payment.paidPaise)} (${payment.paymentMode.label})",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldPositive,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${strings.netDueBalance}: ${MoneyUtils.formatInrExact(payment.remainingDuePaise)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (payment.remainingDuePaise > 0L) CoralDanger else EmeraldPositive,
                        fontWeight = FontWeight.SemiBold
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = strings.directMessageReadyHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = TealSecondary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = payment.directMessage,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                val ok = ShareUtils.sendDirectSms(context, payment.customerPhone, payment.directMessage)
                                if (ok) {
                                    viewModel.logDirectMessageSent(
                                        payment.customerName,
                                        payment.customerId,
                                        "SMS",
                                        "Payment ${MoneyUtils.formatInrExact(payment.paidPaise)}"
                                    )
                                } else {
                                    ShareUtils.shareText(context, "${payment.customerName} Receipt", payment.directMessage)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("payment_send_sms_button")
                        ) {
                            Icon(Icons.Rounded.Sms, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.sendSmsDirect, maxLines = 1)
                        }
                        Button(
                            onClick = {
                                val ok = ShareUtils.sendDirectWhatsApp(context, payment.customerPhone, payment.directMessage)
                                if (ok) {
                                    viewModel.logDirectMessageSent(
                                        payment.customerName,
                                        payment.customerId,
                                        "WHATSAPP",
                                        "Payment ${MoneyUtils.formatInrExact(payment.paidPaise)}"
                                    )
                                } else {
                                    ShareUtils.shareText(context, "${payment.customerName} Receipt", payment.directMessage)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPositive),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("payment_send_whatsapp_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Chat, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.sendWhatsAppDirect, maxLines = 1)
                        }
                    }
                }
            },
            confirmButton = {
                OutlinedButton(
                    onClick = {
                        ShareUtils.shareText(context, "${payment.customerName} Receipt", payment.directMessage)
                    }
                ) {
                    Icon(Icons.Rounded.Share, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.shareReceipt)
                }
            },
            dismissButton = {
                TextButton(onClick = { completedPaymentInfo = null }) { Text(strings.doneLabel) }
            }
        )
    }
}

private data class BillMessagePayload(
    val bill: BillEntity,
    val customerPhone: String,
    val directMessage: String
)

private data class PaymentMessagePayload(
    val customerName: String,
    val customerId: String,
    val customerPhone: String,
    val paidPaise: Long,
    val paymentMode: PaymentMode,
    val remainingDuePaise: Long,
    val directMessage: String
)

@Composable
private fun DuePaymentDialog(
    customer: CustomerEntity,
    onDismiss: () -> Unit,
    onConfirm: (amountPaise: Long, mode: PaymentMode, notes: String) -> Unit
) {
    val strings = LocalAppStrings.current
    var amountText by remember(customer.id) {
        mutableStateOf(MoneyUtils.paiseToInputString(customer.outstandingBalancePaise))
    }
    var paymentMode by remember { mutableStateOf(PaymentMode.CASH) }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.recordDuePayment) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${customer.fullName} • ${strings.netDueBalance}: ${MoneyUtils.formatInrExact(customer.outstandingBalancePaise)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = NavyPrimary
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; error = null },
                    label = { Text("Amount (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("due_payment_amount_input")
                )

                OutlinedButton(
                    onClick = {
                        amountText = MoneyUtils.paiseToInputString(customer.outstandingBalancePaise)
                        error = null
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Full Settle (${MoneyUtils.formatInrExact(customer.outstandingBalancePaise)})")
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = paymentMode == PaymentMode.CASH,
                        onClick = { paymentMode = PaymentMode.CASH },
                        label = { Text(strings.cashBtn) }
                    )
                    FilterChip(
                        selected = paymentMode == PaymentMode.UPI,
                        onClick = { paymentMode = PaymentMode.UPI },
                        label = { Text(strings.onlineUpiBtn) }
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (error != null) {
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = error ?: "",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val paise = MoneyUtils.parseRupeesToPaise(amountText)
                    when {
                        paise == null || paise <= 0L -> error = "Enter valid amount greater than ₹0"
                        paise > customer.outstandingBalancePaise ->
                            error = "Amount exceeds due balance of ${MoneyUtils.formatInrExact(customer.outstandingBalancePaise)}"
                        else -> onConfirm(paise, paymentMode, notes)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPositive),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("confirm_due_payment_button")
            ) {
                Text("Confirm Payment")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
private fun BreakdownPill(label: String, paise: Long) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.72f)
        )
        Text(
            text = MoneyUtils.formatInr(paise),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}
