package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.local.BillCartLine
import com.example.data.local.BillEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.PaymentMode
import com.example.ui.KhataUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MoneyText
import com.example.ui.components.ShareUtils
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPositive
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TealSecondary
import com.example.util.IndianDateUtils
import com.example.util.MoneyUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillingScreen(
    state: KhataUiState,
    onCreateBill: (
        customerId: String?,
        customerName: String,
        lines: List<BillCartLine>,
        discountPaise: Long,
        paidPaise: Long,
        creditPaise: Long,
        paymentMode: PaymentMode,
        notes: String,
        onCreated: (BillEntity) -> Unit
    ) -> Unit,
    onGoToInventory: () -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    val cart = remember { mutableStateMapOf<String, Int>() }
    var selectedCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var customerMenuOpen by remember { mutableStateOf(false) }
    var paymentMode by remember { mutableStateOf(PaymentMode.CASH) }
    var discountText by remember { mutableStateOf("") }
    var paidNowText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var completedBill by remember { mutableStateOf<BillEntity?>(null) }

    val availableProducts = remember(state.products, searchQuery) {
        state.products
            .filter {
                searchQuery.isBlank() ||
                    it.name.contains(searchQuery, ignoreCase = true) ||
                    it.sku.contains(searchQuery, ignoreCase = true)
            }
    }

    val cartLines = remember(cart.toMap(), state.products) {
        cart.entries.mapNotNull { (productId, qty) ->
            val p = state.products.find { it.id == productId } ?: return@mapNotNull null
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
    val totalPaise = (subtotalPaise - discountPaise).coerceAtLeast(0L)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("billing_screen")
    ) {
        Spacer(Modifier.height(10.dp))

        if (state.products.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Rounded.Inventory2,
                title = "No Inventory Products",
                subtitle = "Add products in Inventory first so billing can auto-deduct stock.",
                ctaLabel = "Go to Inventory",
                onCtaClick = onGoToInventory
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        placeholder = { Text("Search product or SKU to add to bill...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                items(availableProducts, key = { it.id }) { product ->
                    val inCartQty = cart[product.id] ?: 0
                    val outOfStock = product.stockQty <= 0
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (inCartQty > 0) TealSecondary.copy(alpha = 0.08f)
                            else MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = product.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${MoneyUtils.formatInr(product.sellingPricePaise)} / ${product.unit} • Stock: ${product.stockQty}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (outOfStock) CoralDanger else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (inCartQty == 0) {
                                Button(
                                    onClick = {
                                        if (product.stockQty > 0) {
                                            cart[product.id] = 1
                                            validationError = null
                                        }
                                    },
                                    enabled = !outOfStock,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (outOfStock) "Empty" else "Add")
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    IconButton(
                                        onClick = {
                                            if (inCartQty <= 1) cart.remove(product.id)
                                            else cart[product.id] = inCartQty - 1
                                        },
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                    ) {
                                        Icon(Icons.Rounded.Remove, "Decrease quantity", Modifier.size(18.dp))
                                    }
                                    Text(
                                        text = inCartQty.toString(),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    IconButton(
                                        onClick = {
                                            if (inCartQty < product.stockQty) {
                                                cart[product.id] = inCartQty + 1
                                            }
                                        },
                                        enabled = inCartQty < product.stockQty,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(TealSecondary)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Add,
                                            "Increase quantity",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Checkout Card when cart has items
                if (cartLines.isNotEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Bill Summary (${cartLines.sumOf { it.quantity }} items)",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    TextButton(onClick = { cart.clear() }) {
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
                                        MoneyText(
                                            paise = line.lineTotalPaise,
                                            fontSize = 13.sp
                                        )
                                    }
                                }

                                HorizontalDivider()

                                // Customer Selector
                                ExposedDropdownMenuBox(
                                    expanded = customerMenuOpen,
                                    onExpandedChange = { customerMenuOpen = it }
                                ) {
                                    OutlinedTextField(
                                        value = selectedCustomer?.fullName ?: "Walk-in Cash Customer",
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Customer") },
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(customerMenuOpen) },
                                        modifier = Modifier
                                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                            .fillMaxWidth()
                                    )
                                    ExposedDropdownMenu(
                                        expanded = customerMenuOpen,
                                        onDismissRequest = { customerMenuOpen = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Walk-in Cash Customer") },
                                            onClick = {
                                                selectedCustomer = null
                                                if (paymentMode == PaymentMode.KHATA || paymentMode == PaymentMode.PARTIAL) {
                                                    paymentMode = PaymentMode.CASH
                                                }
                                                customerMenuOpen = false
                                            }
                                        )
                                        state.activeCustomers.forEach { c ->
                                            DropdownMenuItem(
                                                text = { Text("${c.fullName} (${c.mobile})") },
                                                onClick = {
                                                    selectedCustomer = c
                                                    customerMenuOpen = false
                                                }
                                            )
                                        }
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    listOf(PaymentMode.CASH, PaymentMode.UPI, PaymentMode.KHATA, PaymentMode.PARTIAL).forEach { m ->
                                        FilterChip(
                                            selected = paymentMode == m,
                                            onClick = {
                                                paymentMode = m
                                                validationError = null
                                            },
                                            label = { Text(m.label) }
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = discountText,
                                        onValueChange = { discountText = it; validationError = null },
                                        label = { Text("Discount (₹)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (paymentMode == PaymentMode.PARTIAL) {
                                        OutlinedTextField(
                                            value = paidNowText,
                                            onValueChange = { paidNowText = it; validationError = null },
                                            label = { Text("Cash Paid (₹)") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = notes,
                                    onValueChange = { notes = it },
                                    label = { Text("Bill Notes (optional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Grand Total", style = MaterialTheme.typography.titleMedium)
                                    MoneyText(
                                        paise = totalPaise,
                                        color = NavyPrimary,
                                        fontSize = 22.sp,
                                        exact = true
                                    )
                                }

                                if (validationError != null) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = validationError ?: "",
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        val disc = if (discountText.isBlank()) 0L else MoneyUtils.parseRupeesToPaise(discountText)
                                        if (disc == null || disc > subtotalPaise) {
                                            validationError = "Discount cannot exceed subtotal"
                                            return@Button
                                        }
                                        val finalTotal = subtotalPaise - disc
                                        if (finalTotal <= 0L) {
                                            validationError = "Total must be greater than ₹0"
                                            return@Button
                                        }

                                        val paidPaise: Long
                                        val creditPaise: Long
                                        when (paymentMode) {
                                            PaymentMode.CASH, PaymentMode.UPI -> {
                                                paidPaise = finalTotal
                                                creditPaise = 0L
                                            }
                                            PaymentMode.KHATA -> {
                                                if (selectedCustomer == null) {
                                                    validationError = "Select a registered customer for Khata credit"
                                                    return@Button
                                                }
                                                paidPaise = 0L
                                                creditPaise = finalTotal
                                            }
                                            PaymentMode.PARTIAL -> {
                                                if (selectedCustomer == null) {
                                                    validationError = "Select a customer for partial Khata split"
                                                    return@Button
                                                }
                                                val paid = MoneyUtils.parseRupeesToPaise(paidNowText)
                                                if (paid == null || paid <= 0L || paid >= finalTotal) {
                                                    validationError = "Enter cash paid between ₹1 and total"
                                                    return@Button
                                                }
                                                paidPaise = paid
                                                creditPaise = finalTotal - paid
                                            }
                                            PaymentMode.BANK -> {
                                                paidPaise = finalTotal
                                                creditPaise = 0L
                                            }
                                        }

                                        onCreateBill(
                                            selectedCustomer?.id,
                                            selectedCustomer?.fullName ?: "Walk-in Customer",
                                            cartLines,
                                            disc,
                                            paidPaise,
                                            creditPaise,
                                            paymentMode,
                                            notes
                                        ) { created ->
                                            cart.clear()
                                            discountText = ""
                                            paidNowText = ""
                                            notes = ""
                                            completedBill = created
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = TealSecondary),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("generate_bill_button")
                                ) {
                                    Icon(Icons.Rounded.ReceiptLong, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Generate Bill & Deduct Stock")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    completedBill?.let { bill ->
        AlertDialog(
            onDismissRequest = { completedBill = null },
            icon = { Icon(Icons.Rounded.CheckCircle, null, tint = EmeraldPositive, modifier = Modifier.size(40.dp)) },
            title = { Text("Bill ${bill.billNumber} Created") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Customer: ${bill.customerName}", style = MaterialTheme.typography.titleSmall)
                    Text("Date: ${IndianDateUtils.formatDateTime(bill.createdAtMillis)}", style = MaterialTheme.typography.bodySmall)
                    Text("Items: ${bill.itemsSummary}", style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider()
                    Text("Total: ${MoneyUtils.formatInrExact(bill.totalPaise)}", style = MaterialTheme.typography.titleMedium)
                    Text("Paid: ${MoneyUtils.formatInrExact(bill.paidPaise)} • Khata Credit: ${MoneyUtils.formatInrExact(bill.creditPaise)}", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val shopName = state.shopProfile?.shopName ?: "KhataFlow Store"
                        val receipt = buildString {
                            appendLine("*$shopName* - Receipt ${bill.billNumber}")
                            appendLine("Date: ${IndianDateUtils.formatDateTime(bill.createdAtMillis)}")
                            appendLine("Customer: ${bill.customerName}")
                            appendLine("Items: ${bill.itemsSummary}")
                            appendLine("Total: ${MoneyUtils.formatInrExact(bill.totalPaise)}")
                            appendLine("Paid: ${MoneyUtils.formatInrExact(bill.paidPaise)} | Khata: ${MoneyUtils.formatInrExact(bill.creditPaise)}")
                            appendLine("Thank you for shopping with us!")
                        }
                        ShareUtils.shareText(context, "Bill ${bill.billNumber}", receipt)
                    }
                ) {
                    Icon(Icons.Rounded.Share, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share Receipt")
                }
            },
            dismissButton = {
                TextButton(onClick = { completedBill = null }) { Text("Done") }
            }
        )
    }
}
