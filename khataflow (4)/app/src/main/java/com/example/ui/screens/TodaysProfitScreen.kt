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
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.PaymentMode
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
import com.example.util.LocalAppStrings
import com.example.util.MoneyUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodaysProfitScreen(
    state: KhataUiState,
    onBack: () -> Unit,
    onGoToCustomers: () -> Unit
) {
    val strings = LocalAppStrings.current
    val todaysNonBillTxs = state.todaysTransactions.filter { it.billId == null }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.todaysProfitTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("todays_profit_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Today's Profit Summary Hero Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = NavyPrimary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = strings.totalProfitToday,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                        MoneyText(
                            paise = state.todaysProfitPaise,
                            color = Color(0xFF6EE7B7),
                            fontSize = 30.sp,
                            exact = true
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = strings.totalSalesToday,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                                Text(
                                    text = MoneyUtils.formatInrExact(state.todaysBillsTotalPaise),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = strings.todaysBillsHeader(state.todaysBillsWithProfit.size),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                                Text(
                                    text = IndianDateUtils.formatDate(System.currentTimeMillis()),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color(0xFF99F6E4)
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = strings.todaysBillsHeader(state.todaysBillsWithProfit.size),
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (state.todaysBillsWithProfit.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Rounded.TrendingUp,
                        title = strings.noBillsTodayTitle,
                        subtitle = strings.noBillsTodaySubtitle,
                        ctaLabel = strings.navCustomers,
                        onCtaClick = onGoToCustomers
                    )
                }
            } else {
                items(state.todaysBillsWithProfit, key = { it.bill.id }) { entry ->
                    val bill = entry.bill
                    val (statusLabel, statusColor) = when {
                        bill.creditPaise > 0L && bill.paidPaise == 0L -> strings.statusDue to CoralDanger
                        bill.creditPaise > 0L -> strings.statusSplit to AmberWarning
                        bill.paymentMode == PaymentMode.UPI.name -> strings.statusPaidOnline to TealSecondary
                        else -> strings.statusPaidCash to EmeraldPositive
                    }

                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("todays_bill_card_${bill.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${bill.billNumber} • ${bill.customerName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = IndianDateUtils.formatDateTime(bill.createdAtMillis),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    color = statusColor.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = statusLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = statusColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            if (entry.items.isNotEmpty()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                                entry.items.forEach { item ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${item.productName} x${item.quantity}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                text = "${strings.sellLabel}: ${MoneyUtils.formatInr(item.unitSellingPaise)} | ${strings.costLabel}: ${MoneyUtils.formatInr(item.unitCostPaise)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = MoneyUtils.formatInrExact(item.lineTotalPaise),
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "+${MoneyUtils.formatInrExact(item.lineProfitPaise)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (item.lineProfitPaise >= 0) EmeraldPositive else CoralDanger
                                            )
                                        }
                                    }
                                }
                            } else if (bill.itemsSummary.isNotBlank()) {
                                Text(
                                    text = bill.itemsSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Total: ${MoneyUtils.formatInrExact(bill.totalPaise)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = NavyPrimary
                                )
                                Surface(
                                    color = EmeraldPositive.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "${strings.profitPerBill}: ${MoneyUtils.formatInrExact(entry.profitPaise)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldPositive,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (todaysNonBillTxs.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = strings.todaysOtherTxHeader(todaysNonBillTxs.size),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(todaysNonBillTxs, key = { it.id }) { tx ->
                    val isCredit = tx.txType == TxType.CREDIT_SALE.name
                    val color = if (isCredit) CoralDanger else EmeraldPositive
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
                                Text(tx.customerName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${tx.txType.replace("_", " ")} (${tx.paymentMode}) • ${IndianDateUtils.formatDateTime(tx.createdAtMillis)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            MoneyText(paise = tx.amountPaise, color = color, fontSize = 15.sp, exact = true)
                        }
                    }
                }
            }
        }
    }
}
