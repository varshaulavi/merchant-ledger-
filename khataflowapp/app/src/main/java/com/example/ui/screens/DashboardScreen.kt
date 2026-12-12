package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CreditScore
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.TxType
import com.example.ui.DailyChartPoint
import com.example.ui.KhataUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.MoneyText
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPositive
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TealSecondary
import com.example.util.IndianDateUtils
import com.example.util.MoneyUtils

@Composable
fun DashboardScreen(
    state: KhataUiState,
    onNavigateBilling: () -> Unit,
    onNavigateKhata: () -> Unit,
    onNavigateCustomers: () -> Unit,
    onNavigateInventory: () -> Unit,
    onNavigateTransactions: () -> Unit,
    onNavigateReports: () -> Unit,
    onNavigateAudit: () -> Unit,
    onNavigateSettings: () -> Unit,
    onOpenCustomerDetail: (String) -> Unit,
    onLoadSampleData: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dashboard_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // First-Run / Empty Store Onboarding Banner
        if (state.activeCustomers.isEmpty() && state.products.isEmpty()) {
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Storefront,
                                contentDescription = null,
                                tint = Color(0xFF5EEAD4)
                            )
                            Text(
                                text = "Welcome to KhataFlow",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                        }
                        Text(
                            text = "Start adding your customers & inventory, or load a sample Indian Kirana store to evaluate Khata ledger, billing, stock alerts, and charts immediately.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = onLoadSampleData,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = TealSecondary,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("load_sample_data_button")
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Load Sample Kirana", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onNavigateSettings,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Shop Setup")
                            }
                        }
                    }
                }
            }
        }

        // Quick Action Row
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onNavigateBilling,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TealSecondary),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("quick_new_bill_button")
                ) {
                    Icon(Icons.Rounded.AddShoppingCart, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Bill", maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onNavigateKhata,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("quick_khata_button")
                ) {
                    Icon(Icons.Rounded.CreditScore, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Khata Entry", maxLines = 1)
                }
            }
        }

        // 6 Financial Summary KPI Cards (2x3 Grid)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    KpiMetricCard(
                        title = "Today's Sales",
                        valuePaise = state.todaysSalesPaise,
                        subtitle = "Cash + Khata Bills",
                        icon = Icons.Rounded.PointOfSale,
                        accentColor = NavyPrimary,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateTransactions
                    )
                    KpiMetricCard(
                        title = "Cash Received",
                        valuePaise = state.todaysCashReceivedPaise,
                        subtitle = "Today's Collections",
                        icon = Icons.Rounded.Payments,
                        accentColor = EmeraldPositive,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateTransactions
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    KpiMetricCard(
                        title = "Today's Credit",
                        valuePaise = state.todaysCreditSalesPaise,
                        subtitle = "Added to Khata",
                        icon = Icons.Rounded.CreditScore,
                        accentColor = TealSecondary,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateKhata
                    )
                    KpiMetricCard(
                        title = "Total Outstanding",
                        valuePaise = state.totalOutstandingPaise,
                        subtitle = "Market Receivable",
                        icon = Icons.Rounded.AccountBalanceWallet,
                        accentColor = CoralDanger,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateCustomers
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    KpiMetricCard(
                        title = "Total Customers",
                        countText = state.activeCustomers.size.toString(),
                        subtitle = "${state.topDebtors.size} with due balance",
                        icon = Icons.Rounded.Group,
                        accentColor = TealSecondary,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateCustomers
                    )
                    KpiMetricCard(
                        title = "Total Products",
                        countText = state.products.size.toString(),
                        subtitle = "${state.lowStockProducts.size} low stock alerts",
                        icon = Icons.Rounded.Inventory2,
                        accentColor = if (state.lowStockProducts.isNotEmpty()) AmberWarning else EmeraldPositive,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateInventory
                    )
                }
            }
        }

        // Daily Sales Chart (7 Days)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text(
                                text = "7-Day Sales & Collections",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Cash/UPI vs Khata Credit",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = onNavigateReports) {
                            Text("Reports")
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(16.dp))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    DailySalesBarChart(points = state.dailySales7Days)
                }
            }
        }

        // Customers with Highest Outstanding Balances
        item {
            SectionHeaderRow(
                title = "Highest Outstanding Balances",
                actionLabel = "All Customers",
                onAction = onNavigateCustomers
            )
        }
        if (state.topDebtors.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Group,
                    title = "No Pending Customer Dues",
                    subtitle = "All customer accounts are settled or no credit sales recorded yet.",
                    ctaLabel = "View Customers",
                    onCtaClick = onNavigateCustomers
                )
            }
        } else {
            items(state.topDebtors, key = { it.id }) { customer ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenCustomerDetail(customer.id) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(CoralDanger.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = customer.fullName.take(1).uppercase(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CoralDanger
                                )
                            }
                            Column {
                                Text(
                                    text = customer.fullName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = customer.mobile,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        MoneyText(
                            paise = customer.outstandingBalancePaise,
                            color = CoralDanger,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }

        // Low-Stock Products Alert Section
        if (state.lowStockProducts.isNotEmpty()) {
            item {
                SectionHeaderRow(
                    title = "Low-Stock Inventory (${state.lowStockProducts.size})",
                    actionLabel = "Restock",
                    onAction = onNavigateInventory
                )
            }
            items(state.lowStockProducts.take(4), key = { it.id }) { product ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateInventory() }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = "Low stock warning",
                                tint = AmberWarning
                            )
                            Column {
                                Text(
                                    text = product.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "SKU: ${product.sku} • Min: ${product.lowStockThreshold}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            color = AmberWarning.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "${product.stockQty} ${product.unit} left",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberWarning,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // Recent Transactions
        item {
            SectionHeaderRow(
                title = "Recent Ledger Transactions",
                actionLabel = "See All",
                onAction = onNavigateTransactions
            )
        }
        if (state.transactions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.PointOfSale,
                    title = "No Transactions Yet",
                    subtitle = "Create a retail bill or record a Khata credit/payment entry to track live cashflow.",
                    ctaLabel = "Create First Bill",
                    onCtaClick = onNavigateBilling
                )
            }
        } else {
            items(state.transactions.take(5), key = { it.id }) { tx ->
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
                                text = "${tx.txType.replace("_", " ")} • ${IndianDateUtils.formatDateTime(tx.createdAtMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (tx.itemsSummary.isNotBlank()) {
                                Text(
                                    text = tx.itemsSummary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        MoneyText(
                            paise = tx.amountPaise,
                            color = tint,
                            fontSize = 15.sp,
                            showSign = false
                        )
                    }
                }
            }
        }

        // Recent Activity Link
        item {
            SectionHeaderRow(
                title = "Recent Activity & Audit (${state.auditLogs.size})",
                actionLabel = "Audit Log",
                onAction = onNavigateAudit
            )
            state.auditLogs.firstOrNull()?.let { latest ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateAudit() }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = latest.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = IndianDateUtils.formatDateTime(latest.createdAtMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        TextButton(onClick = onAction) {
            Text(actionLabel)
        }
    }
}

@Composable
fun DailySalesBarChart(points: List<DailyChartPoint>) {
    val maxVal = points.maxOfOrNull { maxOf(it.cashPaise, it.creditPaise) }?.coerceAtLeast(100_00L) ?: 100_00L
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChartLegendDot(color = EmeraldPositive, label = "Cash / UPI")
            ChartLegendDot(color = TealSecondary, label = "Khata Credit")
            Spacer(Modifier.weight(1f))
            Text(
                text = "Peak ${MoneyUtils.formatCompactInr(maxVal)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            if (points.isEmpty()) return@Canvas
            val groupWidth = size.width / points.size
            val barWidth = (groupWidth * 0.28f).coerceAtLeast(8f)
            val gap = 6f
            val chartHeight = size.height - 10f

            points.forEachIndexed { idx, pt ->
                val centerX = idx * groupWidth + groupWidth / 2f
                val cashHeight = (pt.cashPaise.toFloat() / maxVal.toFloat()) * chartHeight
                val creditHeight = (pt.creditPaise.toFloat() / maxVal.toFloat()) * chartHeight

                // Cash bar
                drawRoundRect(
                    color = EmeraldPositive,
                    topLeft = Offset(centerX - barWidth - gap / 2f, size.height - cashHeight.coerceAtLeast(4f)),
                    size = Size(barWidth, cashHeight.coerceAtLeast(4f)),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                // Credit bar
                drawRoundRect(
                    color = TealSecondary,
                    topLeft = Offset(centerX + gap / 2f, size.height - creditHeight.coerceAtLeast(4f)),
                    size = Size(barWidth, creditHeight.coerceAtLeast(4f)),
                    cornerRadius = CornerRadius(6f, 6f)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.forEach { pt ->
                Text(
                    text = pt.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
fun ChartLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
