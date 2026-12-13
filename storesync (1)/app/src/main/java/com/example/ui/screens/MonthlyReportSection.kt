package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.report.MonthYear
import com.example.data.report.MonthlyBreakdownRow
import com.example.data.report.MonthlyReportCalculator
import com.example.data.report.PdfSummaryReportGenerator
import com.example.data.util.MoneyFormatter
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.MoneyMediumStyle
import com.example.ui.viewmodel.KhataDashboardData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormatSymbols
import java.util.Locale

private enum class MonthPickerTarget {
    FROM, TO
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonthlyReportSection(
    data: KhataDashboardData,
    onNotify: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val currentMonth = remember { MonthYear.current() }
    var fromMonth by remember { mutableStateOf(currentMonth) }
    var toMonth by remember { mutableStateOf(currentMonth) }
    var pickerTarget by remember { mutableStateOf<MonthPickerTarget?>(null) }
    var isGeneratingPdf by remember { mutableStateOf(false) }

    val summary = remember(
        fromMonth,
        toMonth,
        data.transactions,
        data.bills,
        data.auditLogs
    ) {
        MonthlyReportCalculator.calculate(
            from = fromMonth,
            to = toMonth,
            transactions = data.transactions,
            bills = data.bills,
            auditLogs = data.auditLogs
        )
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isGeneratingPdf = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        PdfSummaryReportGenerator.writeReportPdfToStream(
                            outputStream = stream,
                            summary = summary,
                            data = data,
                            strings = strings
                        )
                    } ?: error("Could not open destination file.")
                }
            }
            isGeneratingPdf = false
            result.fold(
                onSuccess = {
                    onNotify("PDF saved: ${PdfSummaryReportGenerator.suggestedFileName(summary)}")
                },
                onFailure = { e ->
                    onNotify(e.localizedMessage ?: "Failed to save PDF report.")
                }
            )
        }
    }

    fun exportAndOpenOrShare(shareMode: Boolean) {
        scope.launch {
            isGeneratingPdf = true
            val fileResult = withContext(Dispatchers.IO) {
                runCatching {
                    PdfSummaryReportGenerator.writeReportPdfToCacheFile(
                        context = context,
                        summary = summary,
                        data = data,
                        strings = strings
                    )
                }
            }
            isGeneratingPdf = false
            fileResult.fold(
                onSuccess = { pdfFile ->
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        pdfFile
                    )
                    if (shareMode) {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(
                                Intent.EXTRA_SUBJECT,
                                "${data.shopProfile?.shopName ?: "StoreSync"} - ${summary.rangeLabel}"
                            )
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, strings.sharePdf))
                    } else {
                        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, "application/pdf")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        try {
                            context.startActivity(viewIntent)
                        } catch (_: ActivityNotFoundException) {
                            val shareFallback = Intent(Intent.ACTION_SEND).apply {
                                type = "application/pdf"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareFallback, strings.openPdf))
                        }
                    }
                },
                onFailure = { e ->
                    onNotify(e.localizedMessage ?: "Could not generate PDF report.")
                }
            )
        }
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("monthly_report_section")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = strings.monthlyReportTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.monthlyReportSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "PDF",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // From & To Month Selectors
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MonthSelectorButton(
                    label = strings.fromMonthLabel,
                    value = fromMonth.formatShort(),
                    onClick = { pickerTarget = MonthPickerTarget.FROM },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("from_month_selector")
                )
                MonthSelectorButton(
                    label = strings.toMonthLabel,
                    value = toMonth.formatShort(),
                    onClick = { pickerTarget = MonthPickerTarget.TO },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("to_month_selector")
                )
            }

            // Quick Presets
            val lastMonth = remember(currentMonth) { currentMonth.plusMonths(-1) }
            val twoMonthsAgo = remember(currentMonth) { currentMonth.plusMonths(-2) }
            val janThisYear = remember(currentMonth) { MonthYear(currentMonth.year, 0) }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = fromMonth == currentMonth && toMonth == currentMonth,
                    onClick = {
                        fromMonth = currentMonth
                        toMonth = currentMonth
                    },
                    label = { Text(strings.presetThisMonth) }
                )
                FilterChip(
                    selected = fromMonth == lastMonth && toMonth == lastMonth,
                    onClick = {
                        fromMonth = lastMonth
                        toMonth = lastMonth
                    },
                    label = { Text(strings.presetLastMonth) }
                )
                FilterChip(
                    selected = fromMonth == twoMonthsAgo && toMonth == currentMonth,
                    onClick = {
                        fromMonth = twoMonthsAgo
                        toMonth = currentMonth
                    },
                    label = { Text(strings.presetLast3Months) }
                )
                FilterChip(
                    selected = fromMonth == janThisYear && toMonth == currentMonth,
                    onClick = {
                        fromMonth = janThisYear
                        toMonth = currentMonth
                    },
                    label = { Text(strings.presetThisYear) }
                )
            }

            HorizontalDivider()

            // Summary Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${strings.summaryForPeriod}: ${summary.rangeLabel}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${summary.billCount} ${strings.billsLabel}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // 2x2 Summary KPI Grid
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportMetricBox(
                        title = strings.cashAndUpiSales,
                        value = MoneyFormatter.formatInr(summary.cashUpiSalesPaise),
                        valueColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                    ReportMetricBox(
                        title = strings.totalUdharGiven,
                        value = MoneyFormatter.formatInr(summary.udharGivenPaise),
                        valueColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportMetricBox(
                        title = strings.totalCollected,
                        value = MoneyFormatter.formatInr(summary.collectedPaise),
                        valueColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                    ReportMetricBox(
                        title = strings.totalBilled,
                        value = MoneyFormatter.formatInr(summary.totalBilledPaise),
                        valueColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Net Cash Inflow & Net Khata Change Highlight Bar
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.netCashInflow,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = MoneyFormatter.formatInr(summary.netCashInflowPaise),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = strings.netKhataChange,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val prefix = if (summary.netKhataChangePaise > 0L) "+" else ""
                        Text(
                            text = "$prefix${MoneyFormatter.formatInr(summary.netKhataChangePaise)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (summary.netKhataChangePaise > 0L) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.secondary
                            }
                        )
                    }
                }
            }

            // Month-by-Month Breakdown or Empty Notice
            if (summary.transactionCount == 0 && summary.billCount == 0) {
                Text(
                    text = strings.noActivityInRange,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (summary.monthlyRows.isNotEmpty()) {
                Text(
                    text = strings.monthlyBreakdownTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    summary.monthlyRows.forEach { row ->
                        MonthlyBreakdownCard(row = row, billsLabel = strings.billsLabel)
                    }
                }
            }

            // PDF Export Buttons
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        createDocumentLauncher.launch(
                            PdfSummaryReportGenerator.suggestedFileName(summary)
                        )
                    },
                    enabled = !isGeneratingPdf,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_pdf_report_button")
                ) {
                    if (isGeneratingPdf) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.savePdf)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { exportAndOpenOrShare(shareMode = false) },
                        enabled = !isGeneratingPdf,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_pdf_report_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.openPdf, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { exportAndOpenOrShare(shareMode = true) },
                        enabled = !isGeneratingPdf,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_pdf_report_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.sharePdf, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }

    pickerTarget?.let { target ->
        val initial = if (target == MonthPickerTarget.FROM) fromMonth else toMonth
        MonthYearPickerDialog(
            title = if (target == MonthPickerTarget.FROM) strings.fromMonthLabel else strings.toMonthLabel,
            initial = initial,
            onDismiss = { pickerTarget = null },
            onSelect = { chosen ->
                if (target == MonthPickerTarget.FROM) {
                    fromMonth = chosen
                    if (chosen > toMonth) {
                        toMonth = chosen
                    }
                } else {
                    toMonth = chosen
                    if (chosen < fromMonth) {
                        fromMonth = chosen
                    }
                }
                pickerTarget = null
            }
        )
    }
}

@Composable
private fun MonthSelectorButton(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.CalendarMonth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ReportMetricBox(
    title: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = value,
                style = MoneyMediumStyle,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MonthlyBreakdownCard(
    row: MonthlyBreakdownRow,
    billsLabel: String
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${row.billCount} $billsLabel • Billed ${MoneyFormatter.formatInr(row.billedTotalPaise)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "In ${MoneyFormatter.formatInr(row.cashUpiSalesPaise + row.collectedPaise)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Udhar ${MoneyFormatter.formatInr(row.udharGivenPaise)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}

@Composable
private fun MonthYearPickerDialog(
    title: String,
    initial: MonthYear,
    onDismiss: () -> Unit,
    onSelect: (MonthYear) -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedYear by remember(initial) { mutableIntStateOf(initial.year) }
    val monthNames = remember {
        DateFormatSymbols(Locale.getDefault()).shortMonths.take(12)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = strings.selectMonthTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { selectedYear-- }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous Year"
                        )
                    }
                    Text(
                        text = selectedYear.toString(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = { selectedYear++ }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next Year"
                        )
                    }
                }

                // 4 rows x 3 columns of months
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (rowIdx in 0 until 4) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (colIdx in 0 until 3) {
                                val mIdx = rowIdx * 3 + colIdx
                                val isCurrentSelection = selectedYear == initial.year && mIdx == initial.monthZeroBased
                                val monthText = monthNames.getOrElse(mIdx) { "M${mIdx + 1}" }
                                if (isCurrentSelection) {
                                    Button(
                                        onClick = { onSelect(MonthYear(selectedYear, mIdx)) },
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("pick_month_${selectedYear}_$mIdx")
                                    ) {
                                        Text(monthText, maxLines = 1)
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = { onSelect(MonthYear(selectedYear, mIdx)) },
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("pick_month_${selectedYear}_$mIdx")
                                    ) {
                                        Text(monthText, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}
