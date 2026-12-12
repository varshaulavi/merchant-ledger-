package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.SyncStatus
import com.example.data.local.TxType
import com.example.ui.KhataUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MoneyText
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPositive
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TealSecondary
import com.example.util.IndianDateUtils
import com.example.util.MoneyUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    state: KhataUiState,
    showBackButton: Boolean = true,
    onBack: () -> Unit
) {
    var showBillsTab by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }

    val filteredTx = remember(state.transactions, search) {
        state.transactions.filter {
            search.isBlank() ||
                it.customerName.contains(search, ignoreCase = true) ||
                it.itemsSummary.contains(search, ignoreCase = true) ||
                it.notes.contains(search, ignoreCase = true)
        }
    }

    val filteredBills = remember(state.bills, search) {
        state.bills.filter {
            search.isBlank() ||
                it.billNumber.contains(search, ignoreCase = true) ||
                it.customerName.contains(search, ignoreCase = true) ||
                it.itemsSummary.contains(search, ignoreCase = true)
        }
    }

    Scaffold(
        topBar = {
            if (showBackButton) {
                TopAppBar(
                    title = { Text("Transactions & Bills") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .testTag("transactions_screen")
        ) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                placeholder = { Text("Search bill no., customer, or items...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !showBillsTab,
                    onClick = { showBillsTab = false },
                    label = { Text("Ledger (${filteredTx.size})") }
                )
                FilterChip(
                    selected = showBillsTab,
                    onClick = { showBillsTab = true },
                    label = { Text("Bills (${filteredBills.size})") }
                )
            }
            Spacer(Modifier.height(8.dp))

            if (!showBillsTab) {
                if (filteredTx.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.ReceiptLong,
                        title = "No Ledger Transactions",
                        subtitle = "Credit sales, payments, and cash bills appear here."
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(filteredTx, key = { it.id }) { tx ->
                            val isCredit = tx.txType == TxType.CREDIT_SALE.name
                            val tint = if (isCredit) CoralDanger else EmeraldPositive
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
                                            text = tx.customerName,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${tx.txType.replace("_", " ")} • ${tx.paymentMode}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TealSecondary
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
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        MoneyText(paise = tx.amountPaise, color = tint, fontSize = 15.sp)
                                        SyncChip(tx.syncStatus)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (filteredBills.isEmpty()) {
                    EmptyStateCard(
                        icon = Icons.Rounded.ReceiptLong,
                        title = "No Bills Generated",
                        subtitle = "Bills created from Billing POS appear here with cash/khata splits."
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(filteredBills, key = { it.id }) { bill ->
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
                                            text = "${bill.billNumber} • ${bill.customerName}",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        MoneyText(paise = bill.totalPaise, color = NavyPrimary, fontSize = 15.sp)
                                    }
                                    Text(
                                        text = bill.itemsSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Paid: ${MoneyUtils.formatInr(bill.paidPaise)} | Khata: ${MoneyUtils.formatInr(bill.creditPaise)} • ${IndianDateUtils.formatDate(bill.createdAtMillis)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        SyncChip(bill.syncStatus)
                                    }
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
fun SyncChip(status: String) {
    val synced = status == SyncStatus.SYNCED.name
    Surface(
        color = (if (synced) EmeraldPositive else AmberWarning).copy(alpha = 0.14f),
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = if (synced) "Synced" else "Pending",
            style = MaterialTheme.typography.labelSmall,
            color = if (synced) EmeraldPositive else AmberWarning,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
