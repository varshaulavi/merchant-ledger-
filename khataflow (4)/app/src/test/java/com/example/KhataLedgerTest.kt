package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BillCartLine
import com.example.data.local.CustomerEntity
import com.example.data.local.KhataDatabase
import com.example.data.local.PaymentMode
import com.example.data.local.ProductEntity
import com.example.data.local.TxType
import com.example.util.MoneyUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KhataLedgerTest {

    private lateinit var db: KhataDatabase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, KhataDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `money utils formats indian numbering and exact paise safely`() {
        assertEquals(1245050L, MoneyUtils.parseRupeesToPaise("12450.50"))
        assertEquals("₹1,24,500.50", MoneyUtils.formatInrExact(12450050L))
        assertEquals("₹500", MoneyUtils.formatInr(50000L))
    }

    @Test
    fun `immutable ledger enforces outstanding formula and blocks overpayment`() = runBlocking {
        val dao = db.khataDao()
        val uid = "merchant_1"
        val now = 1_700_000_000_000L

        dao.upsertCustomer(
            CustomerEntity(
                id = "c1",
                ownerUid = uid,
                fullName = "Ramesh Patel",
                mobile = "9820112233",
                openingBalancePaise = 10000L, // ₹100
                outstandingBalancePaise = 10000L,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )

        val afterCredit = dao.recordCustomerLedgerEntry(
            uid = uid,
            customerId = "c1",
            txId = "tx1",
            txType = TxType.CREDIT_SALE,
            amountPaise = 25000L, // +₹250 -> ₹350
            paymentMode = PaymentMode.KHATA,
            itemsSummary = "Atta 5kg",
            notes = "",
            billId = null,
            nowMillis = now + 1000,
            auditId = "a1"
        )
        assertEquals(35000L, afterCredit.outstandingBalancePaise)

        val afterPayment = dao.recordCustomerLedgerEntry(
            uid = uid,
            customerId = "c1",
            txId = "tx2",
            txType = TxType.PAYMENT_RECEIVED,
            amountPaise = 15000L, // -₹150 -> ₹200
            paymentMode = PaymentMode.UPI,
            itemsSummary = "",
            notes = "GPay",
            billId = null,
            nowMillis = now + 2000,
            auditId = "a2"
        )
        assertEquals(20000L, afterPayment.outstandingBalancePaise)
        assertEquals(25000L, afterPayment.totalCreditPaise)
        assertEquals(15000L, afterPayment.totalPaymentPaise)

        // Overpayment (> ₹200) must throw
        var threw = false
        try {
            dao.recordCustomerLedgerEntry(
                uid = uid,
                customerId = "c1",
                txId = "tx3",
                txType = TxType.PAYMENT_RECEIVED,
                amountPaise = 25000L,
                paymentMode = PaymentMode.CASH,
                itemsSummary = "",
                notes = "",
                billId = null,
                nowMillis = now + 3000,
                auditId = "a3"
            )
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertEquals(true, threw)
    }

    @Test
    fun `atomic billing deducts stock and adds split khata credit`() = runBlocking {
        val dao = db.khataDao()
        val uid = "merchant_1"
        val now = 1_700_000_000_000L

        dao.upsertCustomer(
            CustomerEntity(
                id = "c1", ownerUid = uid, fullName = "Sunita", mobile = "9999999999",
                createdAtMillis = now, updatedAtMillis = now
            )
        )
        dao.upsertProduct(
            ProductEntity(
                id = "p1", ownerUid = uid, name = "Tata Tea", sku = "TEA1", category = "Beverages",
                unit = "pack", purchasePricePaise = 10000L, sellingPricePaise = 12000L,
                stockQty = 10, createdAtMillis = now, updatedAtMillis = now
            )
        )

        dao.executeBillAtomic(
            uid = uid,
            billId = "b1",
            billNumber = "KF-00001",
            customerId = "c1",
            customerName = "Sunita",
            lines = listOf(BillCartLine("p1", "Tata Tea", "TEA1", 3, 12000L)),
            discountPaise = 1000L, // ₹360 - ₹10 = ₹350
            paidPaise = 15000L, // ₹150 cash
            creditPaise = 20000L, // ₹200 khata
            paymentMode = PaymentMode.PARTIAL,
            notes = "",
            nowMillis = now + 1000,
            creditTxId = "tx_c",
            cashTxId = "tx_cash",
            auditId = "aud_1",
            lineIds = listOf("li_1")
        )

        val updatedProduct = dao.getProduct(uid, "p1")!!
        val updatedCustomer = dao.getCustomer(uid, "c1")!!
        assertEquals(7, updatedProduct.stockQty)
        assertEquals(20000L, updatedCustomer.outstandingBalancePaise)
    }

    @Test
    fun `idempotent transaction merge ignores duplicates and reconciles customer balance`() = runBlocking {
        val dao = db.khataDao()
        val uid = "merchant_1"
        val now = 1_700_000_000_000L

        // Simulate stale/conflicting customer snapshot pulled from another device
        dao.upsertCustomer(
            CustomerEntity(
                id = "c1",
                ownerUid = uid,
                fullName = "Vikram",
                mobile = "9890123456",
                openingBalancePaise = 5000L, // ₹50 opening
                totalCreditPaise = 0L,
                totalPaymentPaise = 0L,
                totalAdjustmentPaise = 0L,
                outstandingBalancePaise = 5000L,
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )

        val creditTx = com.example.data.local.LedgerTransactionEntity(
            id = "tx_idempotent_1",
            ownerUid = uid,
            customerId = "c1",
            customerName = "Vikram",
            txType = TxType.CREDIT_SALE.name,
            amountPaise = 30000L, // ₹300
            runningBalanceAfterPaise = 35000L,
            paymentMode = PaymentMode.KHATA.name,
            billId = null,
            itemsSummary = "Tata Tea x2",
            notes = "",
            createdAtMillis = now + 1000L
        )
        val payTx = com.example.data.local.LedgerTransactionEntity(
            id = "tx_idempotent_2",
            ownerUid = uid,
            customerId = "c1",
            customerName = "Vikram",
            txType = TxType.PAYMENT_RECEIVED.name,
            amountPaise = 10000L, // ₹100
            runningBalanceAfterPaise = 25000L,
            paymentMode = PaymentMode.UPI.name,
            billId = null,
            itemsSummary = "",
            notes = "UPI",
            createdAtMillis = now + 2000L
        )

        // Insert twice (simulating retry or duplicate cloud pull) -> OnConflictStrategy.IGNORE must prevent double counting
        dao.insertTransactions(listOf(creditTx, payTx))
        dao.insertTransactions(listOf(creditTx, payTx))

        val mergedHistory = dao.getCustomerTransactionsAsc(uid, "c1")
        assertEquals(2, mergedHistory.size)

        val reconciled = dao.reconcileCustomerFromLedger(uid, "c1")!!
        assertEquals(30000L, reconciled.totalCreditPaise)
        assertEquals(10000L, reconciled.totalPaymentPaise)
        assertEquals(25000L, reconciled.outstandingBalancePaise) // ₹50 + ₹300 - ₹100 = ₹250
    }

    @Test
    fun `billing stock deduction triggers configurable low stock alert and blocks overselling`() = runBlocking {
        val dao = db.khataDao()
        val uid = "merchant_1"
        val now = 1_700_000_000_000L

        dao.upsertProduct(
            ProductEntity(
                id = "p_oil",
                ownerUid = uid,
                name = "Fortune Oil 1L",
                sku = "OIL-1L",
                category = "Oil",
                unit = "pouch",
                purchasePricePaise = 12000L,
                sellingPricePaise = 14500L,
                stockQty = 6,
                lowStockThreshold = 4, // Configurable per-product threshold
                createdAtMillis = now,
                updatedAtMillis = now
            )
        )

        dao.executeBillAtomic(
            uid = uid,
            billId = "b_low",
            billNumber = "KF-00002",
            customerId = null,
            customerName = "Walk-in Customer",
            lines = listOf(BillCartLine("p_oil", "Fortune Oil 1L", "OIL-1L", 3, 14500L)),
            discountPaise = 0L,
            paidPaise = 43500L,
            creditPaise = 0L,
            paymentMode = PaymentMode.CASH,
            notes = "",
            nowMillis = now + 1000L,
            creditTxId = "tx_c2",
            cashTxId = "tx_cash2",
            auditId = "aud_2",
            lineIds = listOf("li_2")
        )

        val updated = dao.getProduct(uid, "p_oil")!!
        assertEquals(3, updated.stockQty)
        assertEquals(true, updated.stockQty <= updated.lowStockThreshold)

        // Attempting to bill 4 more when only 3 remain must fail cleanly
        var threw = false
        try {
            dao.executeBillAtomic(
                uid = uid,
                billId = "b_over",
                billNumber = "KF-00003",
                customerId = null,
                customerName = "Walk-in Customer",
                lines = listOf(BillCartLine("p_oil", "Fortune Oil 1L", "OIL-1L", 4, 14500L)),
                discountPaise = 0L,
                paidPaise = 58000L,
                creditPaise = 0L,
                paymentMode = PaymentMode.CASH,
                notes = "",
                nowMillis = now + 2000L,
                creditTxId = "tx_c3",
                cashTxId = "tx_cash3",
                auditId = "aud_3",
                lineIds = listOf("li_3")
            )
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertEquals(true, threw)
    }

    @Test
    fun `itemized payment reminder draft formats due amount and recent credit items`() {
        val now = 1_700_000_000_000L
        val customer = CustomerEntity(
            id = "c1",
            ownerUid = "u1",
            fullName = "Ramesh Patel",
            mobile = "9820112233",
            outstandingBalancePaise = 85500L,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        val txs = listOf(
            com.example.data.local.LedgerTransactionEntity(
                id = "t1",
                ownerUid = "u1",
                customerId = "c1",
                customerName = "Ramesh Patel",
                txType = TxType.CREDIT_SALE.name,
                amountPaise = 85500L,
                runningBalanceAfterPaise = 85500L,
                paymentMode = PaymentMode.KHATA.name,
                billId = null,
                itemsSummary = "Aashirvaad Atta 5kg x3",
                notes = "",
                createdAtMillis = now
            )
        )
        val fullDraft = com.example.data.repository.KhataRepository.formatPaymentReminderText(
            shopName = "Shree Ganesh Kirana",
            customer = customer,
            transactions = txs,
            includeItemized = true,
            includePaymentNote = true
        )
        assertEquals(true, fullDraft.contains("Ramesh Patel"))
        assertEquals(true, fullDraft.contains("Shree Ganesh Kirana"))
        assertEquals(true, fullDraft.contains("₹855.00"))
        assertEquals(true, fullDraft.contains("Aashirvaad Atta 5kg x3"))
        assertEquals(true, fullDraft.contains("Cash or UPI"))

        val conciseDraft = com.example.data.repository.KhataRepository.formatPaymentReminderText(
            shopName = "Shree Ganesh Kirana",
            customer = customer,
            transactions = txs,
            includeItemized = false,
            includePaymentNote = false
        )
        assertEquals(false, conciseDraft.contains("Aashirvaad Atta 5kg x3"))
        assertEquals(false, conciseDraft.contains("Cash or UPI"))
    }

    @Test
    fun `atomic billing records product costPricePaise for accurate profit calculation`() = runBlocking {
        val dao = db.khataDao()
        val uid = "merchant_1"
        val now = 1_700_000_000_000L

        dao.upsertCustomer(
            CustomerEntity(
                id = "c1", ownerUid = uid, fullName = "Asha", mobile = "9876543210",
                createdAtMillis = now, updatedAtMillis = now
            )
        )
        dao.upsertProduct(
            ProductEntity(
                id = "p_rice", ownerUid = uid, name = "Basmati Rice 1kg", sku = "RICE-1", category = "Grains",
                unit = "kg", purchasePricePaise = 8500L, sellingPricePaise = 11000L, // ₹25 profit/kg
                stockQty = 20, createdAtMillis = now, updatedAtMillis = now
            )
        )

        dao.executeBillAtomic(
            uid = uid,
            billId = "b_profit",
            billNumber = "KF-20201",
            customerId = "c1",
            customerName = "Asha",
            lines = listOf(BillCartLine("p_rice", "Basmati Rice 1kg", "RICE-1", 4, 11000L)),
            discountPaise = 1000L, // ₹10 discount
            paidPaise = 0L,
            creditPaise = 43000L, // Due (Pay Later): 4*110 - 10 = ₹430
            paymentMode = PaymentMode.KHATA,
            notes = "",
            nowMillis = now + 500L,
            creditTxId = "tx_due_1",
            cashTxId = "tx_cash_skip",
            auditId = "aud_profit",
            lineIds = listOf("li_profit_1")
        )

        val billItems = dao.getBillItems(uid, "b_profit")
        assertEquals(1, billItems.size)
        assertEquals(8500L, billItems.first().costPricePaise)
        // Profit = (11000 - 8500) * 4 - 1000 = 10000 - 1000 = 9000 paise (₹90)
        val itemProfit = billItems.sumOf { it.lineTotalPaise - (it.costPricePaise * it.quantity.toLong()) } - 1000L
        assertEquals(9000L, itemProfit)

        val updatedCustomer = dao.getCustomer(uid, "c1")!!
        assertEquals(43000L, updatedCustomer.outstandingBalancePaise)
        val updatedProduct = dao.getProduct(uid, "p_rice")!!
        assertEquals(16, updatedProduct.stockQty)
    }

    @Test
    fun `language preferences persist selected regional language and translate strings`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.example.util.LanguagePreferences.setLanguage(context, com.example.util.AppLanguage.KANNADA)
        val first = com.example.util.LanguagePreferences.observeLanguage(context).first()
        assertEquals(com.example.util.AppLanguage.KANNADA, first)

        val knStrings = com.example.util.stringsFor(com.example.util.AppLanguage.KANNADA)
        assertEquals("ಇಂದಿನ ಲಾಭ", knStrings.todaysProfit)

        com.example.util.LanguagePreferences.setLanguage(context, com.example.util.AppLanguage.HINDI)
        val hiStrings = com.example.util.stringsFor(com.example.util.AppLanguage.HINDI)
        assertEquals("आज का मुनाफ़ा", hiStrings.todaysProfit)
    }

    @Test
    fun `month year parser and monthly bill final report compute accurate range totals and pdf`() = runBlocking {
        val parsedSlash = com.example.util.IndianDateUtils.parseMonthYear("10/2026")
        val parsedIso = com.example.util.IndianDateUtils.parseMonthYear("2026-12")
        val parsedText = com.example.util.IndianDateUtils.parseMonthYear("Nov 2026")
        val invalid = com.example.util.IndianDateUtils.parseMonthYear("13/2026")

        assertEquals(com.example.util.IndianDateUtils.YearMonthValue(2026, 10), parsedSlash)
        assertEquals(com.example.util.IndianDateUtils.YearMonthValue(2026, 12), parsedIso)
        assertEquals(com.example.util.IndianDateUtils.YearMonthValue(2026, 11), parsedText)
        assertEquals(null, invalid)

        val octMillis = com.example.util.IndianDateUtils.startOfYearMonthMillis(parsedSlash!!) + 86_400_000L
        val decMillis = com.example.util.IndianDateUtils.startOfYearMonthMillis(parsedIso!!) + 86_400_000L
        val jan2027Millis = com.example.util.IndianDateUtils.startOfYearMonthMillis(
            com.example.util.IndianDateUtils.YearMonthValue(2027, 1)
        ) + 86_400_000L

        val billOct = com.example.ui.BillWithProfit(
            bill = com.example.data.local.BillEntity(
                id = "b_oct",
                ownerUid = "u1",
                billNumber = "KF-101",
                customerId = "c1",
                customerName = "Ramesh",
                subtotalPaise = 50000L,
                discountPaise = 0L,
                totalPaise = 50000L,
                paidPaise = 50000L,
                creditPaise = 0L,
                paymentMode = PaymentMode.CASH.name,
                itemsSummary = "Atta x5",
                createdAtMillis = octMillis
            ),
            items = emptyList(),
            profitPaise = 8000L
        )
        val billDec = com.example.ui.BillWithProfit(
            bill = com.example.data.local.BillEntity(
                id = "b_dec",
                ownerUid = "u1",
                billNumber = "KF-102",
                customerId = "c2",
                customerName = "Sita",
                subtotalPaise = 30000L,
                discountPaise = 1000L,
                totalPaise = 29000L,
                paidPaise = 0L,
                creditPaise = 29000L,
                paymentMode = PaymentMode.KHATA.name,
                itemsSummary = "Oil x2",
                createdAtMillis = decMillis
            ),
            items = emptyList(),
            profitPaise = 4500L
        )
        val billOutOfRange = com.example.ui.BillWithProfit(
            bill = com.example.data.local.BillEntity(
                id = "b_jan",
                ownerUid = "u1",
                billNumber = "KF-103",
                customerId = "c1",
                customerName = "Ramesh",
                subtotalPaise = 20000L,
                discountPaise = 0L,
                totalPaise = 20000L,
                paidPaise = 20000L,
                creditPaise = 0L,
                paymentMode = PaymentMode.UPI.name,
                itemsSummary = "Sugar x4",
                createdAtMillis = jan2027Millis
            ),
            items = emptyList(),
            profitPaise = 3000L
        )

        val report = com.example.util.MonthlyReportCalculator.computeMonthlyBillReport(
            billsWithProfit = listOf(billOct, billDec, billOutOfRange),
            fromMonth = parsedSlash,
            toMonth = parsedIso
        )

        assertEquals(2, report.totalBills)
        assertEquals(79000L, report.totalBilledPaise)
        assertEquals(50000L, report.totalPaidPaise)
        assertEquals(29000L, report.totalDuePaise)
        assertEquals(12500L, report.totalProfitPaise)
        assertEquals(2, report.monthlyRows.size)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val pdfResult = com.example.util.MonthlyBillPdfGenerator.generateMonthlyBillPdf(
            context = context,
            shopProfile = com.example.data.local.ShopProfileEntity(
                ownerUid = "u1",
                shopName = "Shree Ganesh Kirana",
                ownerName = "Mahesh",
                mobile = "9876543210",
                address = "MG Road, Bengaluru",
                createdAtMillis = decMillis,
                updatedAtMillis = decMillis
            ),
            fallbackOwnerName = "Mahesh",
            report = report
        )
        assertEquals(pdfResult.exceptionOrNull()?.stackTraceToString() ?: "ok", true, pdfResult.isSuccess)
        val file = pdfResult.getOrThrow()
        assertEquals(true, file.exists() && file.length() > 100L)
        val header = file.readBytes().take(4).toByteArray().decodeToString()
        assertEquals("%PDF", header)
    }

    @Test
    fun `direct customer message helpers normalize phones and format paid and due receipts`() {
        assertEquals("9820112233", com.example.ui.components.ShareUtils.normalizeSmsPhone("98201 12233"))
        assertEquals("+919820112233", com.example.ui.components.ShareUtils.normalizeSmsPhone("+91 98201-12233"))
        assertEquals("919820112233", com.example.ui.components.ShareUtils.toWhatsAppNumber("9820112233"))
        assertEquals("919820112233", com.example.ui.components.ShareUtils.toWhatsAppNumber("09820112233"))

        val now = 1_700_000_000_000L
        val paidBill = com.example.data.local.BillEntity(
            id = "b_paid",
            ownerUid = "u1",
            billNumber = "KF-301",
            customerId = "c1",
            customerName = "Meera Joshi",
            subtotalPaise = 45000L,
            discountPaise = 0L,
            totalPaise = 45000L,
            paidPaise = 45000L,
            creditPaise = 0L,
            paymentMode = PaymentMode.UPI.name,
            itemsSummary = "Atta x1, Oil x1",
            createdAtMillis = now
        )
        val paidMsg = com.example.data.repository.KhataRepository.formatDirectBillMessage(
            shopName = "Shree Ganesh Kirana",
            bill = paidBill,
            updatedDueBalancePaise = 0L
        )
        assertEquals(true, paidMsg.contains("Meera Joshi"))
        assertEquals(true, paidMsg.contains("₹450.00 PAID via Online / UPI"))
        assertEquals(true, paidMsg.contains("Settled (₹0.00)"))

        val dueBill = com.example.data.local.BillEntity(
            id = "b_due",
            ownerUid = "u1",
            billNumber = "KF-302",
            customerId = "c2",
            customerName = "Ramesh Patel",
            subtotalPaise = 60000L,
            discountPaise = 0L,
            totalPaise = 60000L,
            paidPaise = 0L,
            creditPaise = 60000L,
            paymentMode = PaymentMode.KHATA.name,
            itemsSummary = "Tata Tea x2",
            createdAtMillis = now
        )
        val dueMsg = com.example.data.repository.KhataRepository.formatDirectBillMessage(
            shopName = "Shree Ganesh Kirana",
            bill = dueBill,
            updatedDueBalancePaise = 145500L
        )
        assertEquals(true, dueMsg.contains("Ramesh Patel"))
        assertEquals(true, dueMsg.contains("Bill Due Amount: ₹600.00 (Pay Later)"))
        assertEquals(true, dueMsg.contains("Total Pending Due: ₹1,455.00"))

        val partialPaymentMsg = com.example.data.repository.KhataRepository.formatDirectPaymentMessage(
            shopName = "Shree Ganesh Kirana",
            customerName = "Ramesh Patel",
            paidPaise = 50000L,
            paymentMode = PaymentMode.CASH,
            remainingDuePaise = 95500L
        )
        assertEquals(true, partialPaymentMsg.contains("Payment of ₹500.00 received via Cash"))
        assertEquals(true, partialPaymentMsg.contains("Remaining Due Balance: ₹955.00"))

        val fullSettleMsg = com.example.data.repository.KhataRepository.formatDirectPaymentMessage(
            shopName = "Shree Ganesh Kirana",
            customerName = "Ramesh Patel",
            paidPaise = 95500L,
            paymentMode = PaymentMode.UPI,
            remainingDuePaise = 0L
        )
        assertEquals(true, fullSettleMsg.contains("Payment of ₹955.00 received via Online / UPI"))
        assertEquals(true, fullSettleMsg.contains("Settled (Due: ₹0.00)"))
    }
}


