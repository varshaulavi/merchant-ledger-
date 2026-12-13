package com.example.data.report

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import com.example.data.model.TxType
import com.example.data.util.MoneyFormatter
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.EnglishStrings
import com.example.ui.viewmodel.KhataDashboardData
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfSummaryReportGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 32f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN * 2f)
    private const val FOOTER_Y = PAGE_HEIGHT - 24f
    private const val MAX_Y = PAGE_HEIGHT - 46f

    private val INDIGO_DARK = Color.parseColor("#1B2A6B")
    private val INDIGO_PRIMARY = Color.parseColor("#283593")
    private val TEAL_ACCENT = Color.parseColor("#00796B")
    private val SURFACE_TINT = Color.parseColor("#F4F6FB")
    private val BORDER_GRAY = Color.parseColor("#D8DEE9")
    private val TEXT_PRIMARY = Color.parseColor("#111827")
    private val TEXT_MUTED = Color.parseColor("#4B5563")
    private val CREDIT_AMBER = Color.parseColor("#B45309")
    private val GREEN_OK = Color.parseColor("#15803D")

    fun suggestedFileName(summary: MonthlyReportSummary): String =
        MonthlyReportCalculator.suggestedFileName(summary)

    fun writeReportPdfToCacheFile(
        context: Context,
        summary: MonthlyReportSummary,
        data: KhataDashboardData,
        strings: AppStrings = EnglishStrings
    ): File {
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val fileName = suggestedFileName(summary)
        val target = File(reportsDir, fileName)
        FileOutputStream(target).use { out ->
            writeReportPdfToStream(out, summary, data, strings)
        }
        return target
    }

    fun writeReportPdfToStream(
        outputStream: OutputStream,
        summary: MonthlyReportSummary,
        data: KhataDashboardData,
        strings: AppStrings = EnglishStrings
    ) {
        val document = PdfDocument()
        try {
            val state = PdfRenderState(document, summary, data, strings)
            state.render()
            document.writeTo(outputStream)
            outputStream.flush()
        } finally {
            document.close()
        }
    }

    private class PdfRenderState(
        private val document: PdfDocument,
        private val summary: MonthlyReportSummary,
        private val data: KhataDashboardData,
        private val strings: AppStrings
    ) {
        private var pageNumber = 0
        private lateinit var currentPage: PdfDocument.Page
        private lateinit var canvas: Canvas
        private var y = MARGIN

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = BORDER_GRAY
        }
        private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val whiteBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E0E7FF")
            textSize = 9.5f
        }
        private val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INDIGO_PRIMARY
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MUTED
            textSize = 8.5f
        }
        private val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_PRIMARY
            textSize = 9f
        }
        private val bodyBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_PRIMARY
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val kpiValuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_PRIMARY
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val tableHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INDIGO_DARK
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        fun render() {
            startNewPage(isContinuation = false)
            drawHeaderBanner()
            drawExecutiveKpis()
            drawModeAndSnapshotStrip()
            drawMonthlyBreakdownTable()
            drawTopCustomerDues()
            drawBillsRegister()
            drawTransactionsRegister()
            finishCurrentPage()
        }

        private fun startNewPage(isContinuation: Boolean) {
            if (pageNumber > 0) {
                finishCurrentPage()
            }
            pageNumber++
            val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            currentPage = document.startPage(info)
            canvas = currentPage.canvas
            y = MARGIN

            if (isContinuation) {
                val shopTitle = data.shopProfile?.shopName?.takeIf { it.isNotBlank() } ?: "StoreSync"
                drawElidedText(
                    "$shopTitle — ${strings.monthlyReportTitle} (${summary.rangeLabel})",
                    MARGIN,
                    y + 10f,
                    CONTENT_WIDTH,
                    labelPaint
                )
                y += 18f
                canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, strokePaint)
                y += 12f
            }
        }

        private fun finishCurrentPage() {
            canvas.drawLine(MARGIN, FOOTER_Y - 12f, PAGE_WIDTH - MARGIN, FOOTER_Y - 12f, strokePaint)
            val generatedAt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
            drawElidedText(
                "StoreSync • Generated $generatedAt",
                MARGIN,
                FOOTER_Y,
                CONTENT_WIDTH - 70f,
                labelPaint
            )
            val pageStr = "Page $pageNumber"
            val pageWidth = labelPaint.measureText(pageStr)
            canvas.drawText(pageStr, PAGE_WIDTH - MARGIN - pageWidth, FOOTER_Y, labelPaint)
            document.finishPage(currentPage)
        }

        private fun ensureSpace(requiredHeight: Float) {
            if (y + requiredHeight > MAX_Y) {
                startNewPage(isContinuation = true)
            }
        }

        private fun drawHeaderBanner() {
            val bannerHeight = 84f
            val rect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + bannerHeight)
            fillPaint.color = INDIGO_DARK
            canvas.drawRoundRect(rect, 10f, 10f, fillPaint)

            val shop = data.shopProfile
            val shopTitle = shop?.shopName?.takeIf { it.isNotBlank() } ?: strings.myStoreDefault
            drawElidedText(shopTitle, MARGIN + 14f, y + 25f, CONTENT_WIDTH - 190f, titlePaint)

            val ownerLine = buildString {
                if (shop != null && shop.ownerName.isNotBlank()) {
                    append(shop.ownerName)
                }
                if (shop != null && shop.mobile.isNotBlank()) {
                    if (isNotEmpty()) append(" • ")
                    append(shop.mobile)
                }
                if (shop != null && shop.address.isNotBlank()) {
                    if (isNotEmpty()) append(" • ")
                    append(shop.address)
                }
                if (isEmpty()) {
                    append("StoreSync Business Summary")
                }
            }
            drawElidedText(ownerLine, MARGIN + 14f, y + 43f, CONTENT_WIDTH - 28f, whiteBodyPaint)

            // Period pill on right + summary subtitle
            drawElidedText(
                "${strings.monthlyReportTitle}: ${summary.rangeLabel}",
                MARGIN + 14f,
                y + 66f,
                CONTENT_WIDTH - 28f,
                whiteBodyPaint.apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
            )
            whiteBodyPaint.typeface = Typeface.DEFAULT

            val badgeText = "StoreSync PDF"
            val badgeW = whiteBodyPaint.measureText(badgeText) + 18f
            val badgeRect = RectF(PAGE_WIDTH - MARGIN - badgeW - 14f, y + 12f, PAGE_WIDTH - MARGIN - 14f, y + 30f)
            fillPaint.color = TEAL_ACCENT
            canvas.drawRoundRect(badgeRect, 10f, 10f, fillPaint)
            canvas.drawText(badgeText, badgeRect.left + 9f, badgeRect.top + 12.5f, whiteBodyPaint)

            y += bannerHeight + 16f
        }

        private fun drawExecutiveKpis() {
            ensureSpace(128f)
            canvas.drawText("${strings.summaryForPeriod}: ${summary.rangeLabel}", MARGIN, y + 10f, sectionPaint)
            y += 18f

            val gap = 10f
            val cardW = (CONTENT_WIDTH - gap * 2f) / 3f
            val cardH = 48f

            val row1 = listOf(
                Triple(strings.cashAndUpiSales, MoneyFormatter.formatInr(summary.cashUpiSalesPaise), TEAL_ACCENT),
                Triple(strings.totalUdharGiven, MoneyFormatter.formatInr(summary.udharGivenPaise), CREDIT_AMBER),
                Triple(strings.totalCollected, MoneyFormatter.formatInr(summary.collectedPaise), GREEN_OK)
            )
            row1.forEachIndexed { idx, (title, value, accent) ->
                val left = MARGIN + idx * (cardW + gap)
                drawKpiCard(left, y, cardW, cardH, title, value, accent)
            }
            y += cardH + 8f

            val khataPrefix = if (summary.netKhataChangePaise > 0L) "+" else ""
            val row2 = listOf(
                Triple(strings.netCashInflow, MoneyFormatter.formatInr(summary.netCashInflowPaise), INDIGO_PRIMARY),
                Triple("${strings.totalBilled} (${summary.billCount})", MoneyFormatter.formatInr(summary.totalBilledPaise), TEXT_PRIMARY),
                Triple(strings.netKhataChange, "$khataPrefix${MoneyFormatter.formatInr(summary.netKhataChangePaise)}", CREDIT_AMBER)
            )
            row2.forEachIndexed { idx, (title, value, accent) ->
                val left = MARGIN + idx * (cardW + gap)
                drawKpiCard(left, y, cardW, cardH, title, value, accent)
            }
            y += cardH + 14f
        }

        private fun drawKpiCard(
            left: Float,
            top: Float,
            width: Float,
            height: Float,
            title: String,
            value: String,
            valueColor: Int
        ) {
            val rect = RectF(left, top, left + width, top + height)
            fillPaint.color = SURFACE_TINT
            canvas.drawRoundRect(rect, 8f, 8f, fillPaint)
            canvas.drawRoundRect(rect, 8f, 8f, strokePaint)

            drawElidedText(title, left + 10f, top + 16f, width - 20f, labelPaint)
            val savedColor = kpiValuePaint.color
            kpiValuePaint.color = valueColor
            drawElidedText(value, left + 10f, top + 36f, width - 20f, kpiValuePaint)
            kpiValuePaint.color = savedColor
        }

        private fun drawModeAndSnapshotStrip() {
            ensureSpace(44f)
            val rect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 34f)
            fillPaint.color = Color.WHITE
            canvas.drawRoundRect(rect, 6f, 6f, fillPaint)
            canvas.drawRoundRect(rect, 6f, 6f, strokePaint)

            val stripText = buildString {
                append("Cash: ${MoneyFormatter.formatInr(summary.cashModePaise)}")
                append("  •  UPI: ${MoneyFormatter.formatInr(summary.upiModePaise)}")
                if (summary.bankModePaise > 0L) {
                    append("  •  Bank: ${MoneyFormatter.formatInr(summary.bankModePaise)}")
                }
                if (summary.totalDiscountPaise > 0L) {
                    append("  •  Discounts: ${MoneyFormatter.formatInr(summary.totalDiscountPaise)}")
                }
                append("  •  ${strings.pendingReceivable}: ${MoneyFormatter.formatInr(data.totalReceivablePaise)}")
            }
            drawElidedText(stripText, MARGIN + 10f, y + 20f, CONTENT_WIDTH - 20f, bodyPaint)
            y += 46f
        }

        private fun drawMonthlyBreakdownTable() {
            if (summary.monthlyRows.isEmpty()) return
            ensureSpace(64f)
            canvas.drawText(strings.monthlyBreakdownTitle, MARGIN, y + 10f, sectionPaint)
            y += 18f

            val colX = floatArrayOf(
                MARGIN + 8f,
                MARGIN + 115f,
                MARGIN + 175f,
                MARGIN + 275f,
                MARGIN + 375f,
                MARGIN + 465f
            )
            drawTableHeader(
                colX,
                listOf("Month", "Bills", "Cash/UPI", "Udhar", "Collected", "Billed")
            )

            summary.monthlyRows.forEachIndexed { idx, row ->
                ensureSpace(20f)
                if (idx % 2 == 1) {
                    fillPaint.color = SURFACE_TINT
                    canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 18f, fillPaint)
                }
                val baseline = y + 12.5f
                drawElidedText(row.label, colX[0], baseline, 102f, bodyBoldPaint)
                drawElidedText(row.billCount.toString(), colX[1], baseline, 55f, bodyPaint)
                drawElidedText(MoneyFormatter.formatInr(row.cashUpiSalesPaise), colX[2], baseline, 94f, bodyPaint)
                drawElidedText(MoneyFormatter.formatInr(row.udharGivenPaise), colX[3], baseline, 94f, bodyPaint)
                drawElidedText(MoneyFormatter.formatInr(row.collectedPaise), colX[4], baseline, 84f, bodyPaint)
                drawElidedText(MoneyFormatter.formatInr(row.billedTotalPaise), colX[5], baseline, 64f, bodyBoldPaint)
                y += 18f
            }
            canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, strokePaint)
            y += 16f
        }

        private fun drawTopCustomerDues() {
            val dueCustomers = data.activeCustomers.filter { it.outstandingBalancePaise > 0L }.take(10)
            if (dueCustomers.isEmpty()) return
            ensureSpace(58f)
            canvas.drawText("${strings.duePaymentReminders} (${dueCustomers.size})", MARGIN, y + 10f, sectionPaint)
            y += 18f

            val colX = floatArrayOf(MARGIN + 8f, MARGIN + 220f, MARGIN + 350f, MARGIN + 445f)
            drawTableHeader(colX, listOf("Customer", "Mobile", "Total Udhar", "Balance Due"))

            dueCustomers.forEachIndexed { idx, cust ->
                ensureSpace(19f)
                if (idx % 2 == 1) {
                    fillPaint.color = SURFACE_TINT
                    canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 18f, fillPaint)
                }
                val baseline = y + 12.5f
                drawElidedText(cust.fullName, colX[0], baseline, 205f, bodyBoldPaint)
                drawElidedText(cust.mobile, colX[1], baseline, 124f, bodyPaint)
                drawElidedText(MoneyFormatter.formatInr(cust.totalCreditPaise), colX[2], baseline, 90f, bodyPaint)
                drawElidedText(MoneyFormatter.formatInr(cust.outstandingBalancePaise), colX[3], baseline, 82f, bodyBoldPaint)
                y += 18f
            }
            canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, strokePaint)
            y += 16f
        }

        private fun drawBillsRegister() {
            if (summary.filteredBills.isEmpty()) return
            ensureSpace(58f)
            canvas.drawText("${strings.invoicesTab} (${summary.filteredBills.size})", MARGIN, y + 10f, sectionPaint)
            y += 18f

            val colX = floatArrayOf(MARGIN + 8f, MARGIN + 82f, MARGIN + 178f, MARGIN + 318f, MARGIN + 402f, MARGIN + 468f)
            drawTableHeader(colX, listOf("Bill #", "Date", "Customer", "Mode", "Paid", "Total"))

            summary.filteredBills.take(80).forEachIndexed { idx, bill ->
                ensureSpace(19f)
                if (idx % 2 == 1) {
                    fillPaint.color = SURFACE_TINT
                    canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 18f, fillPaint)
                }
                val baseline = y + 12.5f
                val ms = MonthlyReportCalculator.effectiveBillMillis(bill)
                drawElidedText(bill.billNumber, colX[0], baseline, 70f, bodyBoldPaint)
                drawElidedText(MoneyFormatter.formatShortDate(ms), colX[1], baseline, 90f, bodyPaint)
                drawElidedText(bill.customerName, colX[2], baseline, 134f, bodyPaint)
                drawElidedText(bill.paymentModeEnum.label, colX[3], baseline, 78f, bodyPaint)
                drawElidedText(MoneyFormatter.formatInr(bill.paidPaise), colX[4], baseline, 62f, bodyPaint)
                drawElidedText(MoneyFormatter.formatInr(bill.totalPaise), colX[5], baseline, 62f, bodyBoldPaint)
                y += 18f
            }
            canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, strokePaint)
            y += 16f
        }

        private fun drawTransactionsRegister() {
            if (summary.filteredTransactions.isEmpty()) return
            ensureSpace(58f)
            canvas.drawText("Ledger Entries (${summary.filteredTransactions.size})", MARGIN, y + 10f, sectionPaint)
            y += 18f

            val colX = floatArrayOf(MARGIN + 8f, MARGIN + 102f, MARGIN + 245f, MARGIN + 365f, MARGIN + 455f)
            drawTableHeader(colX, listOf("Date", "Customer", "Type", "Mode", "Amount"))

            summary.filteredTransactions.take(100).forEachIndexed { idx, tx ->
                ensureSpace(19f)
                if (idx % 2 == 1) {
                    fillPaint.color = SURFACE_TINT
                    canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 18f, fillPaint)
                }
                val baseline = y + 12.5f
                val ms = MonthlyReportCalculator.effectiveTxMillis(tx)
                val typeLabel = when (tx.txTypeEnum) {
                    TxType.CASH_SALE -> "Cash/UPI Sale"
                    TxType.CREDIT_SALE -> "Udhar Given"
                    TxType.PAYMENT_RECEIVED -> "Payment Recd"
                    TxType.CREDIT_ADJUSTMENT -> "Adjustment"
                }
                drawElidedText(MoneyFormatter.formatShortDate(ms), colX[0], baseline, 88f, bodyPaint)
                drawElidedText(tx.customerName.ifBlank { "Walk-in" }, colX[1], baseline, 136f, bodyBoldPaint)
                drawElidedText(typeLabel, colX[2], baseline, 114f, bodyPaint)
                drawElidedText(tx.paymentModeEnum.label, colX[3], baseline, 82f, bodyPaint)
                drawElidedText(MoneyFormatter.formatInr(tx.amountPaise), colX[4], baseline, 72f, bodyBoldPaint)
                y += 18f
            }
            canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, strokePaint)
            y += 12f
        }

        private fun drawTableHeader(colX: FloatArray, headers: List<String>) {
            fillPaint.color = Color.parseColor("#E8ECF8")
            canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f, fillPaint)
            headers.forEachIndexed { idx, title ->
                val maxW = if (idx < colX.lastIndex) colX[idx + 1] - colX[idx] - 6f else (PAGE_WIDTH - MARGIN - colX[idx])
                drawElidedText(title, colX[idx], y + 13.5f, maxW, tableHeaderPaint)
            }
            y += 20f
        }

        private fun drawElidedText(
            text: String,
            x: Float,
            baselineY: Float,
            maxWidth: Float,
            paint: TextPaint
        ) {
            val safeWidth = maxOf(10f, maxWidth)
            val ellipsized = TextUtils.ellipsize(text, paint, safeWidth, TextUtils.TruncateAt.END)
            canvas.drawText(ellipsized, 0, ellipsized.length, x, baselineY, paint)
        }
    }
}
