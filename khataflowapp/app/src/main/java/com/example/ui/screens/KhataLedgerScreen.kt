package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.CreditScore
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CustomerEntity
import com.example.data.local.PaymentMode
import com.example.data.local.TxType
import com.example.ui.KhataUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MoneyText
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPositive
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TealSecondary
import com.example.util.IndianDateUtils
import com.example.util.MoneyUtils

enum class DateFilterOption(val label: String) {
    ALL("All Time"),
    TODAY("Today"),
    WEEK("7 Days"),
    MONTH("This Month")
}

@Composable
fun KhataLedgerScreen(
    state: KhataUiState,
    onOpenCustomerDetail: (String) -> Unit,
    onRecordEntry: (
        customerId: String,
        txType: TxType,
        amountPaise: Long,
        paymentMode: PaymentMode,
        itemsSummary: String,
        notes: String,
        onDone: () -> Unit
    ) -> Unit,
    onGoToCustomers: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf<TxType?>(null) }
    var dateFilter by remember { mutableStateOf(DateFilterOption.ALL) }
    var sortHighest by remember { mutableStateOf(false) }
    var modalType by remember { mutableStateOf<TxType?>(null) }

    val filtered = remember(state.transactions, search, selectedType, dateFilter, sortHighest) {
        val now = System.currentTimeMillis()
        val minTime = when (dateFilter) {
            DateFilterOption.ALL -> 0L
            DateFilterOption.TODAY -> IndianDateUtils.startOfTodayMillis(now)
            DateFilterOption.WEEK -> IndianDateUtils.startOfDaysAgoMillis(6, now)
            DateFilterOption.MONTH -> IndianDateUtils.startOfMonthMillis(0, now)
        }
        state.transactions
            .filter { it.createdAtMillis >= minTime }
            .filter { selectedType == null || it.txType == selectedType?.name }
            .filter {
                search.isBlank() ||
                    it.customerName.contains(search, ignoreCase = true) ||
                    it.notes.contains(search, ignoreCase = true) ||
                    it.itemsSummary.contains(search, ignoreCase = true)
            }
            .let { list ->
                if (sortHighest) list.sortedByDescending { it.amountPaise } else list
            }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("khata_ledger_screen")
    ) {
        Spacer(Modifier.height(12.dp))

        // Summary Header Strip
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = NavyPrimary),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Total Khata Receivable",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                    MoneyText(
                        paise = state.totalOutstandingPaise,
                        color = Color.White,
                        fontSize = 22.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { modalType = TxType.CREDIT_SALE },
                        enabled = state.activeCustomers.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = CoralDanger),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("khata_give_credit_button")
                    ) {
                        Icon(Icons.Rounded.AddCard, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Credit", fontSize = 12.sp)
                    }
                    Button(
                        onClick = { modalType = TxType.PAYMENT_RECEIVED },
                        enabled = state.activeCustomers.any { it.outstandingBalancePaise > 0L },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPositive),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("khata_receive_payment_button")
                    ) {
                        Icon(Icons.Rounded.Payments, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Payment", fontSize = 12.sp)
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            placeholder = { Text("Search customer, items, or notes...") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedType == null,
                onClick = { selectedType = null },
                label = { Text("All") }
            )
            FilterChip(
                selected = selectedType == TxType.CREDIT_SALE,
                onClick = { selectedType = TxType.CREDIT_SALE },
                label = { Text("Credit Sales") }
            )
            FilterChip(
                selected = selectedType == TxType.PAYMENT_RECEIVED,
                onClick = { selectedType = TxType.PAYMENT_RECEIVED },
                label = { Text("Payments") }
            )
            FilterChip(
                selected = sortHighest,
                onClick = { sortHighest = !sortHighest },
                label = { Text(if (sortHighest) "Sort: Highest" else "Sort: Latest") }
            )
            DateFilterOption.entries.forEach { opt ->
                FilterChip(
                    selected = dateFilter == opt,
                    onClick = { dateFilter = opt },
                    label = { Text(opt.label) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        if (state.activeCustomers.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Rounded.CreditScore,
                title = "Add a Customer First",
                subtitle = "Register a customer to start recording Khata credit sales and payments.",
                ctaLabel = "Manage Customers",
                onCtaClick = onGoToCustomers
            )
        } else if (filtered.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Rounded.CreditScore,
                title = "No Ledger Entries Match",
                subtitle = "Try clearing filters or record a new Khata entry."
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(filtered, key = { it.id }) { tx ->
                    val isCredit = tx.txType == TxType.CREDIT_SALE.name
                    val color = if (isCredit) CoralDanger else EmeraldPositive
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = tx.customerId != null) {
                                tx.customerId?.let(onOpenCustomerDetail)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tx.customerName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${tx.txType.replace("_", " ")} • ${IndianDateUtils.formatDateTime(tx.createdAtMillis)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (tx.itemsSummary.isNotBlank()) {
                                    Text(
                                        text = tx.itemsSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (tx.notes.isNotBlank()) {
                                    Text(
                                        text = tx.notes,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TealSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                MoneyText(paise = tx.amountPaise, color = color, fontSize = 15.sp)
                                if (tx.customerId != null) {
                                    Text(
                                        text = "Bal: ${MoneyUtils.formatInr(tx.runningBalanceAfterPaise)}",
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

    modalType?.let { type ->
        LedgerEntryDialog(
            customers = state.activeCustomers,
            lockedCustomer = null,
            initialTxType = type,
            onDismiss = { modalType = null },
            onSubmit = { cid, chosenType, amountPaise, mode, items, notes ->
                onRecordEntry(cid, chosenType, amountPaise, mode, items, notes) {
                    modalType = null
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerEntryDialog(
    customers: List<CustomerEntity>,
    lockedCustomer: CustomerEntity?,
    initialTxType: TxType,
    onDismiss: () -> Unit,
    onSubmit: (
        customerId: String,
        txType: TxType,
        amountPaise: Long,
        paymentMode: PaymentMode,
        itemsSummary: String,
        notes: String
    ) -> Unit
) {
    var txType by remember(initialTxType) { mutableStateOf(initialTxType) }
    val selectableCustomers = remember(customers, txType) {
        if (txType == TxType.PAYMENT_RECEIVED || txType == TxType.CREDIT_ADJUSTMENT) {
            customers.filter { it.outstandingBalancePaise > 0L }.ifEmpty { customers }
        } else customers
    }
    var selectedCustomer by remember(lockedCustomer, selectableCustomers) {
        mutableStateOf(lockedCustomer ?: selectableCustomers.firstOrNull())
    }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var amountText by remember { mutableStateOf("") }
    var paymentMode by remember(txType) {
        mutableStateOf(if (txType == TxType.CREDIT_SALE) PaymentMode.KHATA else PaymentMode.CASH)
    }
    var itemsSummary by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(txType.label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf(TxType.CREDIT_SALE, TxType.PAYMENT_RECEIVED, TxType.CREDIT_ADJUSTMENT).forEach { opt ->
                        FilterChip(
                            selected = txType == opt,
                            onClick = {
                                txType = opt
                                paymentMode = if (opt == TxType.CREDIT_SALE) PaymentMode.KHATA else PaymentMode.CASH
                                error = null
                            },
                            label = {
                                Text(
                                    when (opt) {
                                        TxType.CREDIT_SALE -> "Credit Sale"
                                        TxType.PAYMENT_RECEIVED -> "Payment"
                                        else -> "Adjustment"
                                    }
                                )
                            }
                        )
                    }
                }

                if (lockedCustomer == null) {
                    ExposedDropdownMenuBox(
                        expanded = dropdownExpanded,
                        onExpandedChange = { dropdownExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedCustomer?.let {
                                "${it.fullName} (Due ${MoneyUtils.formatInr(it.outstandingBalancePaise)})"
                            } ?: "Select Customer",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Customer *") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(dropdownExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = dropdownExpanded,
                            onDismissRequest = { dropdownExpanded = false }
                        ) {
                            selectableCustomers.forEach { c ->
                                DropdownMenuItem(
                                    text = {
                                        Text("${c.fullName} • Due ${MoneyUtils.formatInr(c.outstandingBalancePaise)}")
                                    },
                                    onClick = {
                                        selectedCustomer = c
                                        dropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "${lockedCustomer.fullName} • Due: ${MoneyUtils.formatInrExact(lockedCustomer.outstandingBalancePaise)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = NavyPrimary
                    )
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; error = null },
                    label = { Text("Amount (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ledger_amount_input")
                )

                if (txType != TxType.CREDIT_SALE && (selectedCustomer?.outstandingBalancePaise ?: 0L) > 0L) {
                    OutlinedButton(
                        onClick = {
                            val due = selectedCustomer?.outstandingBalancePaise ?: 0L
                            amountText = MoneyUtils.paiseToInputString(due)
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Full Settle (${MoneyUtils.formatInrExact(selectedCustomer?.outstandingBalancePaise ?: 0L)})")
                    }
                }

                if (txType == TxType.PAYMENT_RECEIVED) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(PaymentMode.CASH, PaymentMode.UPI, PaymentMode.BANK).forEach { m ->
                            FilterChip(
                                selected = paymentMode == m,
                                onClick = { paymentMode = m },
                                label = { Text(m.label) }
                            )
                        }
                    }
                }

                if (txType == TxType.CREDIT_SALE) {
                    OutlinedTextField(
                        value = itemsSummary,
                        onValueChange = { itemsSummary = it },
                        label = { Text("Items Purchased (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes / Reference") },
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
                    val cust = selectedCustomer
                    val paise = MoneyUtils.parseRupeesToPaise(amountText)
                    when {
                        cust == null -> error = "Please select a customer"
                        paise == null || paise <= 0L -> error = "Enter a valid amount greater than ₹0"
                        txType != TxType.CREDIT_SALE && paise > cust.outstandingBalancePaise ->
                            error = "Amount exceeds outstanding balance of ${MoneyUtils.formatInrExact(cust.outstandingBalancePaise)}"
                        else -> onSubmit(cust.id, txType, paise, paymentMode, itemsSummary, notes)
                    }
                },
                modifier = Modifier.testTag("confirm_ledger_entry_button")
            ) {
                Text("Record Entry")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
