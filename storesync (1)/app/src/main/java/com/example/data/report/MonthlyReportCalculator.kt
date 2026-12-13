package com.example.data.report

import com.example.data.model.AuditLog
import com.example.data.model.Bill
import com.example.data.model.LedgerTransaction
import com.example.data.model.PaymentMode
import com.example.data.model.TxType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class MonthYear(
    val year: Int,
    val monthZeroBased: Int
) : Comparable<MonthYear> {

    init {
        require(monthZeroBased in 0..11) { "monthZeroBased must be 0..11, was $monthZeroBased" }
    }

    override fun compareTo(other: MonthYear): Int {
        return if (year != other.year) year.compareTo(other.year)
        else monthZeroBased.compareTo(other.monthZeroBased)
    }

    fun startMillis(): Long {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(year, monthZeroBased, 1, 0, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun endMillis(): Long {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(year, monthZeroBased, 1, 23, 59, 59)
        cal.set(Calendar.MILLISECOND, 999)
        cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
        return cal.timeInMillis
    }

    fun plusMonths(delta: Int): MonthYear {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(year, monthZeroBased, 1, 0, 0, 0)
        cal.add(Calendar.MONTH, delta)
        return MonthYear(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
    }

    fun formatShort(locale: Locale = Locale.getDefault()): String {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(year, monthZeroBased, 1)
        return SimpleDateFormat("MMM yyyy", locale).format(cal.time)
    }

    fun formatFileToken(): String {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(year, monthZeroBased, 1)
        return SimpleDateFormat("yyyy_MM", Locale.US).format(cal.time)
    }

    companion object {
        fun current(): MonthYear {
            val cal = Calendar.getInstance()
            return MonthYear(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
        }

        fun fromMillis(millis: Long): MonthYear {
            val cal = Calendar.getInstance()
            cal.timeInMillis = millis
            return MonthYear(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
        }

        fun monthsBetweenInclusive(from: MonthYear, to: MonthYear): List<MonthYear> {
            val (start, end) = if (from <= to) from to to else to to from
            val result = mutableListOf<MonthYear>()
            var cursor = start
            var guard = 0
            while (cursor <= end && guard < 120) {
                result.add(cursor)
                cursor = cursor.plusMonths(1)
                guard++
            }
            return result
        }
    }
}

data class MonthlyBreakdownRow(
    val monthYear: MonthYear,
    val label: String,
    val billCount: Int,
    val cashUpiSalesPaise: Long,
    val udharGivenPaise: Long,
    val collectedPaise: Long,
    val billedTotalPaise: Long
)

data class MonthlyReportSummary(
    val from: MonthYear,
    val to: MonthYear,
    val rangeLabel: String,
    val cashUpiSalesPaise: Long,
    val udharGivenPaise: Long,
    val adjustmentPaise: Long,
    val collectedPaise: Long,
    val totalBilledPaise: Long,
    val totalDiscountPaise: Long,
    val netCashInflowPaise: Long,
    val netKhataChangePaise: Long,
    val billCount: Int,
    val transactionCount: Int,
    val auditLogCount: Int,
    val cashModePaise: Long,
    val upiModePaise: Long,
    val bankModePaise: Long,
    val monthlyRows: List<MonthlyBreakdownRow>,
    val filteredBills: List<Bill>,
    val filteredTransactions: List<LedgerTransaction>
)

object MonthlyReportCalculator {

    fun calculate(
        from: MonthYear,
        to: MonthYear,
        transactions: List<LedgerTransaction>,
        bills: List<Bill>,
        auditLogs: List<AuditLog>,
        locale: Locale = Locale.getDefault()
    ): MonthlyReportSummary {
        val (safeFrom, safeTo) = if (from <= to) from to to else to to from
        val startMs = safeFrom.startMillis()
        val endMs = safeTo.endMillis()

        val filteredTx = transactions.filter { tx ->
            val ms = effectiveTxMillis(tx)
            ms in startMs..endMs
        }.sortedByDescending { effectiveTxMillis(it) }

        val filteredBills = bills.filter { bill ->
            val ms = effectiveBillMillis(bill)
            ms in startMs..endMs
        }.sortedByDescending { effectiveBillMillis(it) }

        val filteredLogsCount = auditLogs.count { log ->
            val ms = effectiveAuditMillis(log)
            ms in startMs..endMs
        }

        val cashUpiSalesPaise = filteredTx
            .filter { it.txTypeEnum == TxType.CASH_SALE }
            .sumOf { it.amountPaise }
        val creditSalesPaise = filteredTx
            .filter { it.txTypeEnum == TxType.CREDIT_SALE }
            .sumOf { it.amountPaise }
        val adjustmentPaise = filteredTx
            .filter { it.txTypeEnum == TxType.CREDIT_ADJUSTMENT }
            .sumOf { it.amountPaise }
        val udharGivenPaise = creditSalesPaise + adjustmentPaise
        val collectedPaise = filteredTx
            .filter { it.txTypeEnum == TxType.PAYMENT_RECEIVED }
            .sumOf { it.amountPaise }

        val totalBilledPaise = filteredBills.sumOf { it.totalPaise }
        val totalDiscountPaise = filteredBills.sumOf { it.discountPaise }

        val netCashInflowPaise = cashUpiSalesPaise + collectedPaise
        val netKhataChangePaise = udharGivenPaise - collectedPaise

        val cashModePaise = filteredTx
            .filter {
                (it.txTypeEnum == TxType.CASH_SALE || it.txTypeEnum == TxType.PAYMENT_RECEIVED) &&
                    it.paymentModeEnum == PaymentMode.CASH
            }
            .sumOf { it.amountPaise }
        val upiModePaise = filteredTx
            .filter {
                (it.txTypeEnum == TxType.CASH_SALE || it.txTypeEnum == TxType.PAYMENT_RECEIVED) &&
                    it.paymentModeEnum == PaymentMode.UPI
            }
            .sumOf { it.amountPaise }
        val bankModePaise = filteredTx
            .filter {
                (it.txTypeEnum == TxType.CASH_SALE || it.txTypeEnum == TxType.PAYMENT_RECEIVED) &&
                    it.paymentModeEnum == PaymentMode.BANK
            }
            .sumOf { it.amountPaise }

        val txByMonth = filteredTx.groupBy { MonthYear.fromMillis(effectiveTxMillis(it)) }
        val billsByMonth = filteredBills.groupBy { MonthYear.fromMillis(effectiveBillMillis(it)) }

        val months = MonthYear.monthsBetweenInclusive(safeFrom, safeTo)
        val monthlyRows = months.map { m ->
            val mTx = txByMonth[m].orEmpty()
            val mBills = billsByMonth[m].orEmpty()
            MonthlyBreakdownRow(
                monthYear = m,
                label = m.formatShort(locale),
                billCount = mBills.size,
                cashUpiSalesPaise = mTx.filter { it.txTypeEnum == TxType.CASH_SALE }.sumOf { it.amountPaise },
                udharGivenPaise = mTx.filter {
                    it.txTypeEnum == TxType.CREDIT_SALE || it.txTypeEnum == TxType.CREDIT_ADJUSTMENT
                }.sumOf { it.amountPaise },
                collectedPaise = mTx.filter { it.txTypeEnum == TxType.PAYMENT_RECEIVED }.sumOf { it.amountPaise },
                billedTotalPaise = mBills.sumOf { it.totalPaise }
            )
        }

        val rangeLabel = if (safeFrom == safeTo) {
            safeFrom.formatShort(locale)
        } else {
            "${safeFrom.formatShort(locale)} – ${safeTo.formatShort(locale)}"
        }

        return MonthlyReportSummary(
            from = safeFrom,
            to = safeTo,
            rangeLabel = rangeLabel,
            cashUpiSalesPaise = cashUpiSalesPaise,
            udharGivenPaise = udharGivenPaise,
            adjustmentPaise = adjustmentPaise,
            collectedPaise = collectedPaise,
            totalBilledPaise = totalBilledPaise,
            totalDiscountPaise = totalDiscountPaise,
            netCashInflowPaise = netCashInflowPaise,
            netKhataChangePaise = netKhataChangePaise,
            billCount = filteredBills.size,
            transactionCount = filteredTx.size,
            auditLogCount = filteredLogsCount,
            cashModePaise = cashModePaise,
            upiModePaise = upiModePaise,
            bankModePaise = bankModePaise,
            monthlyRows = monthlyRows,
            filteredBills = filteredBills,
            filteredTransactions = filteredTx
        )
    }

    fun suggestedFileName(summary: MonthlyReportSummary): String {
        val fromTok = summary.from.formatFileToken()
        val toTok = summary.to.formatFileToken()
        return if (fromTok == toTok) {
            "StoreSync_Summary_${fromTok}.pdf"
        } else {
            "StoreSync_Summary_${fromTok}_to_${toTok}.pdf"
        }
    }

    fun effectiveTxMillis(tx: LedgerTransaction): Long =
        if (tx.createdAtMillis > 0L) tx.createdAtMillis else (tx.createdAt?.toDate()?.time ?: 0L)

    fun effectiveBillMillis(bill: Bill): Long =
        if (bill.createdAtMillis > 0L) bill.createdAtMillis else (bill.createdAt?.toDate()?.time ?: 0L)

    fun effectiveAuditMillis(log: AuditLog): Long =
        if (log.createdAtMillis > 0L) log.createdAtMillis else (log.createdAt?.toDate()?.time ?: 0L)
}
