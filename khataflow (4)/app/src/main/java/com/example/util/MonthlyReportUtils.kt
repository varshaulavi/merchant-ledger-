package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.local.PaymentMode
import com.example.data.local.ShopProfileEntity
import com.example.ui.BillWithProfit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class MonthlyBreakdownRow(
    val yearMonth: IndianDateUtils.YearMonthValue,
    val monthLabel: String,
    val billCount: Int,
    val totalBilledPaise: Long,
    val paidPaise: Long,
    val duePaise: Long,
    val discountPaise: Long,
    val profitPaise: Long
)

data class MonthlyBillReportSummary(
    val fromMonth: IndianDateUtils.YearMonthValue,
    val toMonth: IndianDateUtils.YearMonthValue,
    val totalBills: Int,
    val totalBilledPaise: Long,
    val totalPaidPaise: Long,
    val totalDuePaise: Long,
    val totalDiscountPaise: Long,
    val totalProfitPaise: Long,
    val monthlyRows: List<MonthlyBreakdownRow>,
    val bills: List<BillWithProfit>
)

object MonthlyReportCalculator {
    fun computeMonthlyBillReport(
        billsWithProfit: List<BillWithProfit>,
        fromMonth: IndianDateUtils.YearMonthValue,
        toMonth: IndianDateUtils.YearMonthValue
    ): MonthlyBillReportSummary {
        require(fromMonth <= toMonth) { "From month must be on or before To month" }
        val startMillis = IndianDateUtils.startOfYearMonthMillis(fromMonth)
        val endMillis = IndianDateUtils.endOfYearMonthExclusiveMillis(toMonth)

        val filteredBills = billsWithProfit
            .filter { it.bill.createdAtMillis in startMillis until endMillis }
            .sortedByDescending { it.bill.createdAtMillis }

        val grouped = filteredBills.groupBy { IndianDateUtils.yearMonthFromMillis(it.bill.createdAtMillis) }
        val monthlyRows = grouped.entries
            .sortedBy { it.key }
            .map { (ym, entries) ->
                MonthlyBreakdownRow(
                    yearMonth = ym,
                    monthLabel = IndianDateUtils.formatMonthDisplay(ym),
                    billCount = entries.size,
                    totalBilledPaise = entries.sumOf { it.bill.totalPaise },
                    paidPaise = entries.sumOf { it.bill.paidPaise },
                    duePaise = entries.sumOf { it.bill.creditPaise },
                    discountPaise = entries.sumOf { it.bill.discountPaise },
                    profitPaise = entries.sumOf { it.profitPaise }
                )
            }

        return MonthlyBillReportSummary(
            fromMonth = fromMonth,
            toMonth = toMonth,
            totalBills = filteredBills.size,
            totalBilledPaise = filteredBills.sumOf { it.bill.totalPaise },
            totalPaidPaise = filteredBills.sumOf { it.bill.paidPaise },
            totalDuePaise = filteredBills.sumOf { it.bill.creditPaise },
            totalDiscountPaise = filteredBills.sumOf { it.bill.discountPaise },
            totalProfitPaise = filteredBills.sumOf { it.profitPaise },
            monthlyRows = monthlyRows,
            bills = filteredBills
        )
    }
}

object MonthlyBillPdfGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_X * 2f)

    suspend fun generateMonthlyBillPdf(
        context: Context,
        shopProfile: ShopProfileEntity?,
        fallbackOwnerName: String,
        report: MonthlyBillReportSummary
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
            val fromSlug = "${report.fromMonth.year}-${report.fromMonth.month.toString().padStart(2, '0')}"
            val toSlug = "${report.toMonth.year}-${report.toMonth.month.toString().padStart(2, '0')}"
            val outFile = File(reportsDir, "KhataFlow_Monthly_Report_${fromSlug}_to_${toSlug}.pdf")

            val nativeResult = runCatching {
                writeNativeAndroidPdf(outFile, shopProfile, fallbackOwnerName, report)
            }
            if (nativeResult.isFailure) {
                val err = nativeResult.exceptionOrNull()
                if (err is IllegalStateException || err is UnsatisfiedLinkError) {
                    writeFallbackPlainPdf(outFile, shopProfile, fallbackOwnerName, report)
                } else if (err != null) {
                    throw err
                }
            }
            outFile
        }
    }

    private fun writeNativeAndroidPdf(
        outFile: File,
        shopProfile: ShopProfileEntity?,
        fallbackOwnerName: String,
        report: MonthlyBillReportSummary
    ) {
        val document = PdfDocument()
        try {
            val navyColor = Color.rgb(11, 37, 69)
            val tealColor = Color.rgb(13, 148, 136)
            val emeraldColor = Color.rgb(5, 150, 105)
            val coralColor = Color.rgb(220, 38, 38)
            val slateBg = Color.rgb(241, 245, 249)
            val darkText = Color.rgb(15, 23, 42)
            val mutedText = Color.rgb(100, 116, 139)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val headerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(203, 213, 225)
                textSize = 10f
            }
            val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = navyColor
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedText
                textSize = 9.5f
            }
            val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = darkText
                textSize = 10.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = darkText
                textSize = 9.5f
            }
            val boxFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
            }
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(226, 232, 240)
                strokeWidth = 1f
            }

            var pageNumber = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            var canvas = page.canvas
            var y = 0f

            fun startNewPage() {
                labelPaint.textAlign = Paint.Align.CENTER
                canvas.drawText(
                    "KhataFlow Store Report • Page $pageNumber",
                    PAGE_WIDTH / 2f,
                    PAGE_HEIGHT - 22f,
                    labelPaint
                )
                labelPaint.textAlign = Paint.Align.LEFT
                document.finishPage(page)
                pageNumber += 1
                page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas
                y = 42f
            }

            fun ensureSpace(neededHeight: Float) {
                if (y + neededHeight > PAGE_HEIGHT - 44f) {
                    startNewPage()
                }
            }

            boxFillPaint.color = navyColor
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 112f, boxFillPaint)

            val shopName = shopProfile?.shopName?.ifBlank { "KhataFlow Store" } ?: "KhataFlow Store"
            val ownerName = shopProfile?.ownerName?.ifBlank { fallbackOwnerName } ?: fallbackOwnerName
            val phone = shopProfile?.mobile?.ifBlank { "N/A" } ?: "N/A"
            val periodText = if (report.fromMonth == report.toMonth) {
                IndianDateUtils.formatMonthDisplay(report.fromMonth)
            } else {
                "${IndianDateUtils.formatMonthDisplay(report.fromMonth)} - ${IndianDateUtils.formatMonthDisplay(report.toMonth)}"
            }

            canvas.drawText(shopName.take(40), MARGIN_X, 34f, titlePaint)
            canvas.drawText("MONTHLY STORE BILL FINAL REPORT", MARGIN_X, 54f, headerSubPaint.apply {
                color = Color.rgb(153, 246, 228)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            })
            headerSubPaint.typeface = Typeface.DEFAULT
            headerSubPaint.color = Color.rgb(226, 232, 240)
            canvas.drawText("Owner: $ownerName  |  Phone: $phone", MARGIN_X, 74f, headerSubPaint)
            canvas.drawText(
                "Period: $periodText  |  Generated: ${IndianDateUtils.formatDateTime(System.currentTimeMillis())}",
                MARGIN_X,
                92f,
                headerSubPaint
            )

            y = 132f

            canvas.drawText("FINAL PERIOD SUMMARY", MARGIN_X, y, sectionPaint)
            y += 10f
            boxFillPaint.color = slateBg
            canvas.drawRoundRect(RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 78f), 8f, 8f, boxFillPaint)

            val col1X = MARGIN_X + 14f
            val col2X = MARGIN_X + CONTENT_WIDTH * 0.36f
            val col3X = MARGIN_X + CONTENT_WIDTH * 0.70f

            canvas.drawText("Total Bills", col1X, y + 20f, labelPaint)
            canvas.drawText(report.totalBills.toString(), col1X, y + 36f, boldBodyPaint)

            canvas.drawText("Final Billed Total", col2X, y + 20f, labelPaint)
            canvas.drawText(MoneyUtils.formatInrExact(report.totalBilledPaise), col2X, y + 36f, boldBodyPaint)

            canvas.drawText("Total Net Profit", col3X, y + 20f, labelPaint)
            boldBodyPaint.color = emeraldColor
            canvas.drawText(MoneyUtils.formatInrExact(report.totalProfitPaise), col3X, y + 36f, boldBodyPaint)
            boldBodyPaint.color = darkText

            canvas.drawText("Paid (Cash / Online)", col1X, y + 54f, labelPaint)
            boldBodyPaint.color = tealColor
            canvas.drawText(MoneyUtils.formatInrExact(report.totalPaidPaise), col1X, y + 69f, boldBodyPaint)

            canvas.drawText("Due (Pay Later)", col2X, y + 54f, labelPaint)
            boldBodyPaint.color = coralColor
            canvas.drawText(MoneyUtils.formatInrExact(report.totalDuePaise), col2X, y + 69f, boldBodyPaint)

            canvas.drawText("Discounts Given", col3X, y + 54f, labelPaint)
            boldBodyPaint.color = darkText
            canvas.drawText(MoneyUtils.formatInrExact(report.totalDiscountPaise), col3X, y + 69f, boldBodyPaint)

            y += 100f

            if (report.monthlyRows.isNotEmpty()) {
                ensureSpace(56f)
                canvas.drawText("MONTH-BY-MONTH BREAKDOWN", MARGIN_X, y, sectionPaint)
                y += 10f

                boxFillPaint.color = navyColor
                canvas.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 22f, boxFillPaint)
                val thPaint = Paint(boldBodyPaint).apply {
                    color = Color.WHITE
                    textSize = 9f
                }
                val mCol1 = MARGIN_X + 8f
                val mCol2 = MARGIN_X + 108f
                val mCol3 = MARGIN_X + 165f
                val mCol4 = MARGIN_X + 265f
                val mCol5 = MARGIN_X + 365f
                val mCol6 = MARGIN_X + 455f

                canvas.drawText("Month", mCol1, y + 14.5f, thPaint)
                canvas.drawText("Bills", mCol2, y + 14.5f, thPaint)
                canvas.drawText("Billed", mCol3, y + 14.5f, thPaint)
                canvas.drawText("Paid", mCol4, y + 14.5f, thPaint)
                canvas.drawText("Due", mCol5, y + 14.5f, thPaint)
                canvas.drawText("Profit", mCol6, y + 14.5f, thPaint)
                y += 22f

                report.monthlyRows.forEachIndexed { idx, row ->
                    ensureSpace(24f)
                    if (idx % 2 == 1) {
                        boxFillPaint.color = slateBg
                        canvas.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 20f, boxFillPaint)
                    }
                    canvas.drawText(row.monthLabel, mCol1, y + 13.5f, bodyPaint)
                    canvas.drawText(row.billCount.toString(), mCol2, y + 13.5f, bodyPaint)
                    canvas.drawText(MoneyUtils.formatInrExact(row.totalBilledPaise), mCol3, y + 13.5f, bodyPaint)
                    canvas.drawText(MoneyUtils.formatInrExact(row.paidPaise), mCol4, y + 13.5f, bodyPaint)
                    canvas.drawText(MoneyUtils.formatInrExact(row.duePaise), mCol5, y + 13.5f, bodyPaint)
                    bodyPaint.color = emeraldColor
                    canvas.drawText(MoneyUtils.formatInrExact(row.profitPaise), mCol6, y + 13.5f, bodyPaint)
                    bodyPaint.color = darkText
                    y += 20f
                }
                y += 18f
            }

            ensureSpace(56f)
            canvas.drawText("BILLS REGISTER (${report.bills.size})", MARGIN_X, y, sectionPaint)
            y += 10f

            fun drawBillsTableHeader() {
                boxFillPaint.color = tealColor
                canvas.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 22f, boxFillPaint)
                val thPaint = Paint(boldBodyPaint).apply {
                    color = Color.WHITE
                    textSize = 9f
                }
                canvas.drawText("Bill #", MARGIN_X + 8f, y + 14.5f, thPaint)
                canvas.drawText("Date", MARGIN_X + 82f, y + 14.5f, thPaint)
                canvas.drawText("Customer", MARGIN_X + 154f, y + 14.5f, thPaint)
                canvas.drawText("Mode", MARGIN_X + 305f, y + 14.5f, thPaint)
                canvas.drawText("Total", MARGIN_X + 375f, y + 14.5f, thPaint)
                canvas.drawText("Profit", MARGIN_X + 455f, y + 14.5f, thPaint)
                y += 22f
            }

            if (report.bills.isEmpty()) {
                canvas.drawText("No bills recorded in this selected month range.", MARGIN_X, y + 16f, bodyPaint)
                y += 28f
            } else {
                drawBillsTableHeader()
                report.bills.forEachIndexed { idx, bwp ->
                    if (y + 24f > PAGE_HEIGHT - 44f) {
                        startNewPage()
                        drawBillsTableHeader()
                    }
                    if (idx % 2 == 1) {
                        boxFillPaint.color = slateBg
                        canvas.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + 20f, boxFillPaint)
                    }
                    val bill = bwp.bill
                    val modeStr = when {
                        bill.creditPaise > 0L && bill.paidPaise == 0L -> "Due"
                        bill.creditPaise > 0L -> "Split"
                        bill.paymentMode == PaymentMode.UPI.name -> "UPI"
                        else -> "Cash"
                    }
                    canvas.drawText(bill.billNumber.take(12), MARGIN_X + 8f, y + 13.5f, bodyPaint)
                    canvas.drawText(IndianDateUtils.formatShortDate(bill.createdAtMillis), MARGIN_X + 82f, y + 13.5f, bodyPaint)
                    canvas.drawText(bill.customerName.take(24), MARGIN_X + 154f, y + 13.5f, bodyPaint)
                    canvas.drawText(modeStr, MARGIN_X + 305f, y + 13.5f, bodyPaint)
                    canvas.drawText(MoneyUtils.formatInrExact(bill.totalPaise), MARGIN_X + 375f, y + 13.5f, bodyPaint)
                    bodyPaint.color = emeraldColor
                    canvas.drawText(MoneyUtils.formatInrExact(bwp.profitPaise), MARGIN_X + 455f, y + 13.5f, bodyPaint)
                    bodyPaint.color = darkText
                    canvas.drawLine(MARGIN_X, y + 20f, PAGE_WIDTH - MARGIN_X, y + 20f, linePaint)
                    y += 20f
                }
            }

            labelPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(
                "KhataFlow Store Report • Page $pageNumber",
                PAGE_WIDTH / 2f,
                PAGE_HEIGHT - 22f,
                labelPaint
            )
            labelPaint.textAlign = Paint.Align.LEFT
            document.finishPage(page)

            FileOutputStream(outFile).use { fos ->
                document.writeTo(fos)
            }
        } finally {
            document.close()
        }
    }

    private fun writeFallbackPlainPdf(
        outFile: File,
        shopProfile: ShopProfileEntity?,
        fallbackOwnerName: String,
        report: MonthlyBillReportSummary
    ) {
        val shopName = shopProfile?.shopName?.ifBlank { "KhataFlow Store" } ?: "KhataFlow Store"
        val ownerName = shopProfile?.ownerName?.ifBlank { fallbackOwnerName } ?: fallbackOwnerName
        val phone = shopProfile?.mobile?.ifBlank { "N/A" } ?: "N/A"
        val period = "${IndianDateUtils.formatMonthDisplay(report.fromMonth)} - ${IndianDateUtils.formatMonthDisplay(report.toMonth)}"

        val lines = buildList {
            add("$shopName - MONTHLY STORE BILL FINAL REPORT")
            add("Owner: $ownerName | Phone: $phone | Period: $period")
            add("Total Bills: ${report.totalBills} | Billed: ${MoneyUtils.formatInrExact(report.totalBilledPaise)} | Profit: ${MoneyUtils.formatInrExact(report.totalProfitPaise)}")
            add("Paid: ${MoneyUtils.formatInrExact(report.totalPaidPaise)} | Due: ${MoneyUtils.formatInrExact(report.totalDuePaise)}")
            report.monthlyRows.forEach { row ->
                add("${row.monthLabel}: ${row.billCount} bills | Total ${MoneyUtils.formatInrExact(row.totalBilledPaise)} | Profit ${MoneyUtils.formatInrExact(row.profitPaise)}")
            }
            report.bills.forEach { bwp ->
                add("${bwp.bill.billNumber} | ${bwp.bill.customerName} | ${MoneyUtils.formatInrExact(bwp.bill.totalPaise)}")
            }
        }

        val streamBody = buildString {
            appendLine("BT")
            appendLine("/F1 11 Tf")
            appendLine("40 790 Td")
            lines.take(42).forEachIndexed { idx, line ->
                val safe = line.replace("₹", "Rs.").replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")
                if (idx > 0) appendLine("0 -16 Td")
                appendLine("($safe) Tj")
            }
            appendLine("ET")
        }

        val objs = listOf(
            "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n",
            "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n",
            "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>\nendobj\n",
            "4 0 obj\n<< /Length ${streamBody.toByteArray(Charsets.US_ASCII).size} >>\nstream\n$streamBody\nendstream\nendobj\n",
            "5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n"
        )

        val sb = StringBuilder("%PDF-1.4\n")
        val offsets = mutableListOf(0)
        for (obj in objs) {
            offsets.add(sb.length)
            sb.append(obj)
        }
        val xrefStart = sb.length
        sb.append("xref\n0 ${objs.size + 1}\n0000000000 65535 f \n")
        for (i in 1..objs.size) {
            sb.append(offsets[i].toString().padStart(10, '0')).append(" 00000 n \n")
        }
        sb.append("trailer\n<< /Size ${objs.size + 1} /Root 1 0 R >>\nstartxref\n$xrefStart\n%%EOF\n")
        outFile.writeText(sb.toString(), Charsets.US_ASCII)
    }

    fun openPdf(context: Context, file: File): Boolean {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return try {
            context.startActivity(Intent.createChooser(viewIntent, "Open Monthly Bill PDF"))
            true
        } catch (_: ActivityNotFoundException) {
            sharePdf(context, file)
            false
        }
    }

    fun sharePdf(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_SUBJECT, "KhataFlow Monthly Bill Report")
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Monthly Bill PDF"))
    }
}
