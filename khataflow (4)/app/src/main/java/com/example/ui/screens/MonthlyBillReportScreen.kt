package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.PaymentMode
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
import com.example.util.MonthlyBillPdfGenerator
import com.example.util.MonthlyReportCalculator
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthlyBillReportScreen(
    state: KhataUiState,
    defaultOwnerName: String,
    showBackButton: Boolean = true,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val currentMonth = remember { IndianDateUtils.currentYearMonth() }
    var fromText by remember { mutableStateOf(IndianDateUtils.formatMonthInput(currentMonth)) }
    var toText by remember { mutableStateOf(IndianDateUtils.formatMonthInput(currentMonth)) }

    var pickingForFrom by remember { mutableStateOf<Boolean?>(null) }
    var isGeneratingPdf by remember { mutableStateOf(false) }
    var generatedPdfFile by remember { mutableStateOf<File?>(null) }
    var generatedRangeKey by remember { mutableStateOf("") }

    val parsedFrom = remember(fromText) { IndianDateUtils.parseMonthYear(fromText) }
    val parsedTo = remember(toText) { IndianDateUtils.parseMonthYear(toText) }
    val validRange = parsedFrom != null && parsedTo != null && parsedFrom <= parsedTo

    val reportSummary = remember(state.billsWithProfit, parsedFrom, parsedTo) {
        if (parsedFrom != null && parsedTo != null && parsedFrom <= parsedTo) {
            MonthlyReportCalculator.computeMonthlyBillReport(
                billsWithProfit = state.billsWithProfit,
                fromMonth = parsedFrom,
                toMonth = parsedTo
            )
        } else {
            null
        }
    }

    val currentRangeKey = "${fromText.trim()}_${toText.trim()}"

    Scaffold(
        topBar = {
            if (showBackButton) {
                TopAppBar(
                    title = { Text(strings.monthlyReportTitle) },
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
                .testTag("monthly_bill_report_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. From / To Month Selection Card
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = parsedFrom == currentMonth && parsedTo == currentMonth,
                                onClick = {
                                    fromText = IndianDateUtils.formatMonthInput(currentMonth)
                                    toText = IndianDateUtils.formatMonthInput(currentMonth)
                                },
                                label = { Text("This Month") }
                            )
                            val threeMonthsAgo = currentMonth.previousMonths(2)
                            FilterChip(
                                selected = parsedFrom == threeMonthsAgo && parsedTo == currentMonth,
                                onClick = {
                                    fromText = IndianDateUtils.formatMonthInput(threeMonthsAgo)
                                    toText = IndianDateUtils.formatMonthInput(currentMonth)
                                },
                                label = { Text("Last 3 Months") }
                            )
                            val sixMonthsAgo = currentMonth.previousMonths(5)
                            FilterChip(
                                selected = parsedFrom == sixMonthsAgo && parsedTo == currentMonth,
                                onClick = {
                                    fromText = IndianDateUtils.formatMonthInput(sixMonthsAgo)
                                    toText = IndianDateUtils.formatMonthInput(currentMonth)
                                },
                                label = { Text("Last 6 Months") }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = fromText,
                                onValueChange = { fromText = it },
                                label = { Text(strings.fromMonthLabel) },
                                placeholder = { Text("MM/YYYY") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                trailingIcon = {
                                    IconButton(
                                        onClick = { pickingForFrom = true },
                                        modifier = Modifier.testTag("pick_from_month_button")
                                    ) {
                                        Icon(Icons.Rounded.CalendarMonth, "Pick From Month")
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("from_month_input")
                            )
                            OutlinedTextField(
                                value = toText,
                                onValueChange = { toText = it },
                                label = { Text(strings.toMonthLabel) },
                                placeholder = { Text("MM/YYYY") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                trailingIcon = {
                                    IconButton(
                                        onClick = { pickingForFrom = false },
                                        modifier = Modifier.testTag("pick_to_month_button")
                                    ) {
                                        Icon(Icons.Rounded.CalendarMonth, "Pick To Month")
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("to_month_input")
                            )
                        }

                        if (!validRange) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = strings.invalidMonthRangeMsg,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Final Report Summary Hero + PDF Generation Button
            if (reportSummary != null) {
                val periodLabel = if (reportSummary.fromMonth == reportSummary.toMonth) {
                    IndianDateUtils.formatMonthDisplay(reportSummary.fromMonth)
                } else {
                    "${IndianDateUtils.formatMonthDisplay(reportSummary.fromMonth)} – ${IndianDateUtils.formatMonthDisplay(reportSummary.toMonth)}"
                }

                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(NavyPrimary, Color(0xFF103861), TealSecondary)
                                    )
                                )
                                .padding(18.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = periodLabel,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color(0xFF99F6E4),
                                        fontWeight = FontWeight.Bold
                                    )
                                    Surface(
                                        color = Color.White.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = "${reportSummary.totalBills} ${strings.totalBillsLabel}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Column {
                                    Text(
                                        text = strings.totalBilledSalesLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White.copy(alpha = 0.8f)
                                    )
                                    MoneyText(
                                        paise = reportSummary.totalBilledPaise,
                                        color = Color.White,
                                        fontSize = 30.sp,
                                        exact = true
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(
                                            text = strings.totalCollectedLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.75f)
                                        )
                                        Text(
                                            text = MoneyUtils.formatInrExact(reportSummary.totalPaidPaise),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = Color(0xFF6EE7B7),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = strings.totalDueLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.75f)
                                        )
                                        Text(
                                            text = MoneyUtils.formatInrExact(reportSummary.totalDuePaise),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = Color(0xFFFCA5A5),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = strings.totalProfitLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.75f)
                                        )
                                        Text(
                                            text = MoneyUtils.formatInrExact(reportSummary.totalProfitPaise),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = Color(0xFF6EE7B7),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        if (!isGeneratingPdf) {
                                            isGeneratingPdf = true
                                            scope.launch {
                                                val res = MonthlyBillPdfGenerator.generateMonthlyBillPdf(
                                                    context = context,
                                                    shopProfile = state.shopProfile,
                                                    fallbackOwnerName = defaultOwnerName,
                                                    report = reportSummary
                                                )
                                                isGeneratingPdf = false
                                                res.onSuccess { file ->
                                                    generatedPdfFile = file
                                                    generatedRangeKey = currentRangeKey
                                                    onShowMessage("PDF generated: ${file.name}")
                                                }.onFailure { err ->
                                                    onShowMessage("PDF failed: ${err.message ?: "Error"}")
                                                }
                                            }
                                        }
                                    },
                                    enabled = !isGeneratingPdf,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = NavyPrimary
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("generate_monthly_pdf_button")
                                ) {
                                    if (isGeneratingPdf) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                            color = NavyPrimary
                                        )
                                    } else {
                                        Icon(Icons.Rounded.PictureAsPdf, null, Modifier.size(20.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = strings.generatePdfBtn,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Ready PDF Preview / Open / Share Actions
                val activePdf = generatedPdfFile
                if (activePdf != null && generatedRangeKey == currentRangeKey && activePdf.exists()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = EmeraldPositive.copy(alpha = 0.1f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, null, tint = EmeraldPositive)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = activePdf.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "PDF ready (${(activePdf.length() / 1024).coerceAtLeast(1)} KB)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Button(
                                        onClick = { MonthlyBillPdfGenerator.openPdf(context, activePdf) },
                                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("open_monthly_pdf_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(strings.openPdfBtn)
                                    }
                                    OutlinedButton(
                                        onClick = { MonthlyBillPdfGenerator.sharePdf(context, activePdf) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("share_monthly_pdf_button")
                                    ) {
                                        Icon(Icons.Rounded.Share, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(strings.sharePdfBtn)
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Month-by-Month Breakdown
                if (reportSummary.monthlyRows.isNotEmpty()) {
                    item {
                        Text(
                            text = strings.monthlyBreakdownTitle,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    items(reportSummary.monthlyRows, key = { "${it.yearMonth.year}_${it.yearMonth.month}" }) { row ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${row.monthLabel} (${row.billCount} bills)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    MoneyText(paise = row.totalBilledPaise, color = NavyPrimary, fontSize = 16.sp, exact = true)
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Paid: ${MoneyUtils.formatInr(row.paidPaise)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TealSecondary
                                    )
                                    Text(
                                        text = "Due: ${MoneyUtils.formatInr(row.duePaise)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CoralDanger
                                    )
                                    Text(
                                        text = "${strings.profitPerBill}: ${MoneyUtils.formatInr(row.profitPaise)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldPositive,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Bills Register in Selected Range
                item {
                    Text(
                        text = "${strings.billsInPeriodTitle} (${reportSummary.bills.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                if (reportSummary.bills.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                            title = strings.noBillsInPeriodTitle,
                            subtitle = "Create bills from Customers or adjust the From / To month range above."
                        )
                    }
                } else {
                    items(reportSummary.bills, key = { it.bill.id }) { bwp ->
                        val bill = bwp.bill
                        val (statusLabel, statusColor) = when {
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
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                if (bill.itemsSummary.isNotBlank()) {
                                    Text(
                                        text = bill.itemsSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    MoneyText(paise = bill.totalPaise, color = NavyPrimary, fontSize = 15.sp, exact = true)
                                    Text(
                                        text = "${strings.profitPerBill}: +${MoneyUtils.formatInrExact(bwp.profitPaise)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldPositive,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val isPickingFrom = pickingForFrom
    if (isPickingFrom != null) {
        val seed = (if (isPickingFrom) parsedFrom else parsedTo) ?: currentMonth
        MonthYearPickerDialog(
            title = if (isPickingFrom) strings.fromMonthLabel else strings.toMonthLabel,
            initial = seed,
            onDismiss = { pickingForFrom = null },
            onSelect = { chosen ->
                val formatted = IndianDateUtils.formatMonthInput(chosen)
                if (isPickingFrom) fromText = formatted else toText = formatted
                pickingForFrom = null
            }
        )
    }
}

@Composable
private fun MonthYearPickerDialog(
    title: String,
    initial: IndianDateUtils.YearMonthValue,
    onDismiss: () -> Unit,
    onSelect: (IndianDateUtils.YearMonthValue) -> Unit
) {
    var year by remember(initial) { mutableIntStateOf(initial.year) }
    val monthNames = remember {
        listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { if (year > 2000) year-- }) {
                        Icon(Icons.Rounded.ChevronLeft, "Previous Year")
                    }
                    Text(
                        text = year.toString(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )
                    IconButton(onClick = { if (year < 2100) year++ }) {
                        Icon(Icons.Rounded.ChevronRight, "Next Year")
                    }
                }

                monthNames.chunked(3).forEachIndexed { rowIdx, rowMonths ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowMonths.forEachIndexed { colIdx, mName ->
                            val monthNum = rowIdx * 3 + colIdx + 1
                            val selected = year == initial.year && monthNum == initial.month
                            FilterChip(
                                selected = selected,
                                onClick = { onSelect(IndianDateUtils.YearMonthValue(year, monthNum)) },
                                label = { Text(mName) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
