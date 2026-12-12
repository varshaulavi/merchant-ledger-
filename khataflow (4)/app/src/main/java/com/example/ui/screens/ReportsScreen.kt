package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.KhataUiState
import com.example.ui.MonthlyChartPoint
import com.example.ui.components.MoneyText
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPositive
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TealSecondary
import com.example.util.MoneyUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    state: KhataUiState,
    showBackButton: Boolean = true,
    onBack: () -> Unit
) {
    val potentialProfitPaise = (state.inventoryRetailValuePaise - state.inventoryCostValuePaise).coerceAtLeast(0L)

    Scaffold(
        topBar = {
            if (showBackButton) {
                TopAppBar(
                    title = { Text("Financial Reports") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("reports_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Daily Sales Breakdown (Last 7 Days)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Cash / UPI Collections vs Khata Credit",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        DailySalesBarChart(points = state.dailySales7Days)
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Monthly Cashflow (Last 6 Months)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Cash Collected vs Credit Issued",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        MonthlyCashflowChart(points = state.monthlyCashflow6Months)
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Inventory Valuation & Margin", style = MaterialTheme.typography.titleMedium)
                        ReportStatRow("Total Stock Cost Value", state.inventoryCostValuePaise, NavyPrimary)
                        ReportStatRow("Total Retail Value", state.inventoryRetailValuePaise, TealSecondary)
                        HorizontalDivider()
                        ReportStatRow("Estimated Gross Margin", potentialProfitPaise, EmeraldPositive)
                        ReportStatRow("Market Khata Receivable", state.totalOutstandingPaise, CoralDanger)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportStatRow(
    label: String,
    paise: Long,
    color: androidx.compose.ui.graphics.Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        MoneyText(paise = paise, color = color, fontSize = 16.sp, exact = true)
    }
}

@Composable
private fun MonthlyCashflowChart(points: List<MonthlyChartPoint>) {
    val maxVal = points.maxOfOrNull { maxOf(it.cashCollectedPaise, it.creditIssuedPaise) }?.coerceAtLeast(100_00L) ?: 100_00L
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChartLegendDot(color = NavyPrimary, label = "Cash Collected")
            ChartLegendDot(color = CoralDanger, label = "Credit Issued")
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
                .height(145.dp)
        ) {
            if (points.isEmpty()) return@Canvas
            val groupWidth = size.width / points.size
            val barWidth = (groupWidth * 0.28f).coerceAtLeast(10f)
            val gap = 6f
            val chartHeight = size.height - 10f

            points.forEachIndexed { idx, pt ->
                val centerX = idx * groupWidth + groupWidth / 2f
                val cashH = (pt.cashCollectedPaise.toFloat() / maxVal.toFloat()) * chartHeight
                val creditH = (pt.creditIssuedPaise.toFloat() / maxVal.toFloat()) * chartHeight

                drawRoundRect(
                    color = NavyPrimary,
                    topLeft = Offset(centerX - barWidth - gap / 2f, size.height - cashH.coerceAtLeast(4f)),
                    size = Size(barWidth, cashH.coerceAtLeast(4f)),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawRoundRect(
                    color = CoralDanger,
                    topLeft = Offset(centerX + gap / 2f, size.height - creditH.coerceAtLeast(4f)),
                    size = Size(barWidth, creditH.coerceAtLeast(4f)),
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
