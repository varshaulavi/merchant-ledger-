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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.CustomerEntity
import com.example.data.local.PaymentMode
import com.example.data.local.TxType
import com.example.ui.KhataViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MoneyText
import com.example.ui.components.PaymentReminderDraftDialog
import com.example.ui.components.ShareUtils
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPositive
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TealSecondary
import com.example.util.IndianDateUtils
import com.example.util.MoneyUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerDetailScreen(
    customerId: String,
    viewModel: KhataViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val customer by remember(customerId) { viewModel.observeCustomer(customerId) }
        .collectAsStateWithLifecycle(initialValue = null)
    val transactions by remember(customerId) { viewModel.observeCustomerTransactions(customerId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var activeModalType by remember { mutableStateOf<TxType?>(null) }
    var showReminderDraftDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(customer?.fullName ?: "Customer Ledger") },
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
                                ShareUtils.shareText(context, "${c.fullName} Ledger Statement", statement)
                            }
                        ) {
                            Icon(Icons.Rounded.Share, "Share Statement")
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
                Text("Loading customer ledger...")
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .testTag("customer_detail_screen"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Outstanding Hero Card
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
                                Column {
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
                                        color = Color.White.copy(alpha = 0.8f)
                                    )
                                }
                                Surface(
                                    color = if (cust.outstandingBalancePaise > 0) CoralDanger else EmeraldPositive,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = if (cust.outstandingBalancePaise > 0) "Due" else "Settled",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Column {
                                Text(
                                    text = "Net Outstanding Balance",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.75f)
                                )
                                MoneyText(
                                    paise = cust.outstandingBalancePaise,
                                    color = Color.White,
                                    fontSize = 28.sp,
                                    exact = true
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                BreakdownPill("Opening", cust.openingBalancePaise)
                                BreakdownPill("Credit (+)", cust.totalCreditPaise)
                                BreakdownPill("Paid (-)", cust.totalPaymentPaise + cust.totalAdjustmentPaise)
                            }
                        }
                    }
                }

                // Actions: Add Credit / Receive Payment / Reminder / Statement
                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { activeModalType = TxType.CREDIT_SALE },
                            colors = ButtonDefaults.buttonColors(containerColor = CoralDanger),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("customer_add_credit_button")
                        ) {
                            Icon(Icons.Rounded.AddCard, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Give Credit", maxLines = 1)
                        }
                        Button(
                            onClick = { activeModalType = TxType.PAYMENT_RECEIVED },
                            enabled = cust.outstandingBalancePaise > 0L,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPositive),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("customer_receive_payment_button")
                        ) {
                            Icon(Icons.Rounded.Payments, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Got Payment", maxLines = 1)
                        }
                    }
                }

                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FilledTonalButton(
                            onClick = { showReminderDraftDialog = true },
                            enabled = cust.outstandingBalancePaise > 0L,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("send_reminder_button")
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, null, Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Send Reminder", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val statement = viewModel.buildCustomerStatement(cust, transactions)
                                ShareUtils.shareText(context, "${cust.fullName} Statement", statement)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("share_statement_button")
                        ) {
                            Icon(Icons.Rounded.ReceiptLong, null, Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Statement", maxLines = 1)
                        }
                    }
                }

                // Transaction History
                item {
                    Text(
                        text = "Immutable Ledger Entries (${transactions.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                if (transactions.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.ReceiptLong,
                            title = "No Transactions Recorded",
                            subtitle = "Record a Khata credit sale or cash payment above."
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
                                            TxType.CREDIT_SALE.name -> "Credit Given (Khata)"
                                            TxType.PAYMENT_RECEIVED.name -> "Payment Received (${tx.paymentMode})"
                                            TxType.CREDIT_ADJUSTMENT.name -> "Credit Adjustment"
                                            else -> "Cash Sale (${tx.paymentMode})"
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
                                    if (tx.notes.isNotBlank()) {
                                        Text(
                                            text = tx.notes,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TealSecondary
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    MoneyText(
                                        paise = tx.amountPaise,
                                        color = color,
                                        fontSize = 15.sp
                                    )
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

    val currentCustomer = customer
    val modalType = activeModalType
    if (currentCustomer != null && modalType != null) {
        LedgerEntryDialog(
            customers = listOf(currentCustomer),
            lockedCustomer = currentCustomer,
            initialTxType = modalType,
            onDismiss = { activeModalType = null },
            onSubmit = { cid, type, amountPaise, mode, items, notes ->
                viewModel.recordKhataEntry(cid, type, amountPaise, mode, items, notes) {
                    activeModalType = null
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
}

@Composable
private fun BreakdownPill(label: String, paise: Long) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.7f)
        )
        Text(
            text = MoneyUtils.formatInr(paise),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}
