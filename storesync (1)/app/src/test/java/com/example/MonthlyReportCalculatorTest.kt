package com.example

import com.example.data.model.AuditLog
import com.example.data.model.Bill
import com.example.data.model.BillPaymentMode
import com.example.data.model.LedgerTransaction
import com.example.data.model.PaymentMode
import com.example.data.model.TxType
import com.example.data.report.MonthYear
import com.example.data.report.MonthlyReportCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class MonthlyReportCalculatorTest {

    private fun millisFor(year: Int, monthZeroBased: Int, day: Int, hour: Int = 12): Long {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(year, monthZeroBased, day, hour, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    @Test
    fun `monthsBetweenInclusive lists all months in ascending order`() {
        val from = MonthYear(2026, Calendar.OCTOBER)
        val to = MonthYear(2026, Calendar.DECEMBER)
        val months = MonthYear.monthsBetweenInclusive(from, to)
        assertEquals(
            listOf(
                MonthYear(2026, Calendar.OCTOBER),
                MonthYear(2026, Calendar.NOVEMBER),
                MonthYear(2026, Calendar.DECEMBER)
            ),
            months
        )
    }

    @Test
    fun `calculate aggregates totals and monthly breakdown only within selected range`() {
        val octTx = LedgerTransaction(
            id = "tx1",
            customerName = "Ramesh",
            txType = TxType.CASH_SALE.name,
            amountPaise = 50_000L,
            paymentMode = PaymentMode.UPI.name,
            createdAtMillis = millisFor(2026, Calendar.OCTOBER, 5)
        )
        val novCredit = LedgerTransaction(
            id = "tx2",
            customerName = "Suresh",
            txType = TxType.CREDIT_SALE.name,
            amountPaise = 80_000L,
            paymentMode = PaymentMode.KHATA.name,
            createdAtMillis = millisFor(2026, Calendar.NOVEMBER, 14)
        )
        val novPayment = LedgerTransaction(
            id = "tx3",
            customerName = "Suresh",
            txType = TxType.PAYMENT_RECEIVED.name,
            amountPaise = 30_000L,
            paymentMode = PaymentMode.CASH.name,
            createdAtMillis = millisFor(2026, Calendar.NOVEMBER, 20)
        )
        val decOutOfRange = LedgerTransaction(
            id = "tx4",
            customerName = "Mahesh",
            txType = TxType.CASH_SALE.name,
            amountPaise = 99_900L,
            paymentMode = PaymentMode.CASH.name,
            createdAtMillis = millisFor(2026, Calendar.DECEMBER, 2)
        )

        val bills = listOf(
            Bill(
                id = "b1",
                billNumber = "INV-1001",
                customerName = "Ramesh",
                subtotalPaise = 55_000L,
                discountPaise = 5_000L,
                totalPaise = 50_000L,
                paidPaise = 50_000L,
                creditPaise = 0L,
                paymentMode = BillPaymentMode.UPI.name,
                createdAtMillis = millisFor(2026, Calendar.OCTOBER, 5)
            ),
            Bill(
                id = "b2",
                billNumber = "INV-1002",
                customerName = "Suresh",
                subtotalPaise = 80_000L,
                discountPaise = 0L,
                totalPaise = 80_000L,
                paidPaise = 0L,
                creditPaise = 80_000L,
                paymentMode = BillPaymentMode.KHATA.name,
                createdAtMillis = millisFor(2026, Calendar.NOVEMBER, 14)
            ),
            Bill(
                id = "b3",
                billNumber = "INV-1003",
                customerName = "Mahesh",
                totalPaise = 99_900L,
                paidPaise = 99_900L,
                createdAtMillis = millisFor(2026, Calendar.DECEMBER, 2)
            )
        )

        val logs = listOf(
            AuditLog(id = "l1", createdAtMillis = millisFor(2026, Calendar.OCTOBER, 5)),
            AuditLog(id = "l2", createdAtMillis = millisFor(2026, Calendar.DECEMBER, 2))
        )

        val summary = MonthlyReportCalculator.calculate(
            from = MonthYear(2026, Calendar.OCTOBER),
            to = MonthYear(2026, Calendar.NOVEMBER),
            transactions = listOf(octTx, novCredit, novPayment, decOutOfRange),
            bills = bills,
            auditLogs = logs,
            locale = Locale.US
        )

        assertEquals(50_000L, summary.cashUpiSalesPaise)
        assertEquals(80_000L, summary.udharGivenPaise)
        assertEquals(30_000L, summary.collectedPaise)
        assertEquals(80_000L, summary.netCashInflowPaise)
        assertEquals(50_000L, summary.netKhataChangePaise)
        assertEquals(130_000L, summary.totalBilledPaise)
        assertEquals(5_000L, summary.totalDiscountPaise)
        assertEquals(2, summary.billCount)
        assertEquals(3, summary.transactionCount)
        assertEquals(1, summary.auditLogCount)
        assertEquals(50_000L, summary.upiModePaise)
        assertEquals(30_000L, summary.cashModePaise)

        assertEquals(2, summary.monthlyRows.size)
        assertEquals(1, summary.monthlyRows[0].billCount)
        assertEquals(50_000L, summary.monthlyRows[0].cashUpiSalesPaise)
        assertEquals(1, summary.monthlyRows[1].billCount)
        assertEquals(80_000L, summary.monthlyRows[1].udharGivenPaise)
        assertEquals(30_000L, summary.monthlyRows[1].collectedPaise)
        assertTrue(MonthlyReportCalculator.suggestedFileName(summary) == "StoreSync_Summary_2026_10_to_2026_11.pdf")
    }
}
