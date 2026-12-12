package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class BillCartLine(
    val productId: String,
    val productName: String,
    val sku: String,
    val quantity: Int,
    val unitPricePaise: Long
) {
    val lineTotalPaise: Long get() = unitPricePaise * quantity.toLong()
}

@Dao
interface KhataDao {
    // --- Shop Profile ---
    @Query("SELECT * FROM shop_profiles WHERE ownerUid = :uid LIMIT 1")
    fun observeShopProfile(uid: String): Flow<ShopProfileEntity?>

    @Query("SELECT * FROM shop_profiles WHERE ownerUid = :uid LIMIT 1")
    suspend fun getShopProfile(uid: String): ShopProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShopProfile(profile: ShopProfileEntity)

    @Query("UPDATE shop_profiles SET syncStatus = :status WHERE ownerUid = :uid")
    suspend fun updateShopProfileSyncStatus(uid: String, status: String)

    // --- Customers ---
    @Query("SELECT * FROM customers WHERE ownerUid = :uid AND archived = 0 ORDER BY outstandingBalancePaise DESC, fullName ASC")
    fun observeActiveCustomers(uid: String): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE ownerUid = :uid ORDER BY archived ASC, fullName ASC")
    fun observeAllCustomers(uid: String): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE ownerUid = :uid AND id = :customerId LIMIT 1")
    fun observeCustomer(uid: String, customerId: String): Flow<CustomerEntity?>

    @Query("SELECT * FROM customers WHERE ownerUid = :uid AND id = :customerId LIMIT 1")
    suspend fun getCustomer(uid: String, customerId: String): CustomerEntity?

    @Query("SELECT * FROM customers WHERE ownerUid = :uid")
    suspend fun getAllCustomersList(uid: String): List<CustomerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomer(customer: CustomerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomers(customers: List<CustomerEntity>)

    @Query("SELECT * FROM customers WHERE ownerUid = :uid AND syncStatus != 'SYNCED'")
    suspend fun getPendingCustomers(uid: String): List<CustomerEntity>

    @Query("UPDATE customers SET syncStatus = :status WHERE ownerUid = :uid AND id = :id")
    suspend fun updateCustomerSyncStatus(uid: String, id: String, status: String)

    @Query("SELECT COUNT(*) FROM customers WHERE ownerUid = :uid AND archived = 0")
    suspend fun countActiveCustomers(uid: String): Int

    // --- Products ---
    @Query("SELECT * FROM products WHERE ownerUid = :uid AND archived = 0 ORDER BY name ASC")
    fun observeActiveProducts(uid: String): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE ownerUid = :uid AND id = :productId LIMIT 1")
    suspend fun getProduct(uid: String, productId: String): ProductEntity?

    @Query("SELECT * FROM products WHERE ownerUid = :uid")
    suspend fun getAllProductsList(uid: String): List<ProductEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProduct(product: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProducts(products: List<ProductEntity>)

    @Query("SELECT * FROM products WHERE ownerUid = :uid AND syncStatus != 'SYNCED'")
    suspend fun getPendingProducts(uid: String): List<ProductEntity>

    @Query("UPDATE products SET syncStatus = :status WHERE ownerUid = :uid AND id = :id")
    suspend fun updateProductSyncStatus(uid: String, id: String, status: String)

    // --- Immutable Ledger Transactions ---
    @Query("SELECT * FROM ledger_transactions WHERE ownerUid = :uid ORDER BY createdAtMillis DESC")
    fun observeTransactions(uid: String): Flow<List<LedgerTransactionEntity>>

    @Query("SELECT * FROM ledger_transactions WHERE ownerUid = :uid AND customerId = :customerId ORDER BY createdAtMillis DESC")
    fun observeCustomerTransactions(uid: String, customerId: String): Flow<List<LedgerTransactionEntity>>

    @Query("SELECT * FROM ledger_transactions WHERE ownerUid = :uid AND customerId = :customerId ORDER BY createdAtMillis ASC")
    suspend fun getCustomerTransactionsAsc(uid: String, customerId: String): List<LedgerTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTransaction(tx: LedgerTransactionEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTransactions(txs: List<LedgerTransactionEntity>)

    @Query("SELECT * FROM ledger_transactions WHERE ownerUid = :uid AND syncStatus != 'SYNCED'")
    suspend fun getPendingTransactions(uid: String): List<LedgerTransactionEntity>

    @Query("UPDATE ledger_transactions SET syncStatus = :status WHERE ownerUid = :uid AND id = :id")
    suspend fun updateTransactionSyncStatus(uid: String, id: String, status: String)

    // --- Bills ---
    @Query("SELECT * FROM bills WHERE ownerUid = :uid ORDER BY createdAtMillis DESC")
    fun observeBills(uid: String): Flow<List<BillEntity>>

    @Query("SELECT * FROM bill_items WHERE ownerUid = :uid")
    fun observeAllBillItems(uid: String): Flow<List<BillItemEntity>>

    @Query("SELECT * FROM bill_items WHERE ownerUid = :uid AND billId = :billId")
    suspend fun getBillItems(uid: String, billId: String): List<BillItemEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBill(bill: BillEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBills(bills: List<BillEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBillItems(items: List<BillItemEntity>)

    @Query("SELECT * FROM bills WHERE ownerUid = :uid AND syncStatus != 'SYNCED'")
    suspend fun getPendingBills(uid: String): List<BillEntity>

    @Query("UPDATE bills SET syncStatus = :status WHERE ownerUid = :uid AND id = :id")
    suspend fun updateBillSyncStatus(uid: String, id: String, status: String)

    // --- Audit Logs ---
    @Query("SELECT * FROM audit_logs WHERE ownerUid = :uid ORDER BY createdAtMillis DESC LIMIT 200")
    fun observeAuditLogs(uid: String): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAuditLog(log: AuditLogEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAuditLogs(logs: List<AuditLogEntity>)

    @Query("SELECT * FROM audit_logs WHERE ownerUid = :uid AND syncStatus != 'SYNCED'")
    suspend fun getPendingAuditLogs(uid: String): List<AuditLogEntity>

    @Query("UPDATE audit_logs SET syncStatus = :status WHERE ownerUid = :uid AND id = :id")
    suspend fun updateAuditLogSyncStatus(uid: String, id: String, status: String)

    // --- Pending Sync Counters ---
    @Query("SELECT COUNT(*) FROM shop_profiles WHERE ownerUid = :uid AND syncStatus != 'SYNCED'")
    fun observePendingShopCount(uid: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM customers WHERE ownerUid = :uid AND syncStatus != 'SYNCED'")
    fun observePendingCustomerCount(uid: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM products WHERE ownerUid = :uid AND syncStatus != 'SYNCED'")
    fun observePendingProductCount(uid: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM ledger_transactions WHERE ownerUid = :uid AND syncStatus != 'SYNCED'")
    fun observePendingTxCount(uid: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM bills WHERE ownerUid = :uid AND syncStatus != 'SYNCED'")
    fun observePendingBillCount(uid: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM audit_logs WHERE ownerUid = :uid AND syncStatus != 'SYNCED'")
    fun observePendingAuditCount(uid: String): Flow<Int>

    fun observeTotalPendingSyncCount(uid: String): Flow<Int> = combine(
        observePendingShopCount(uid),
        observePendingCustomerCount(uid),
        observePendingProductCount(uid),
        observePendingTxCount(uid),
        observePendingBillCount(uid),
        observePendingAuditCount(uid)
    ) { counts -> counts.sum() }

    /**
     * IMMUTABLE LEDGER TRANSACTION EXECUTION:
     * Recomputes customer outstanding balance strictly from the immutable ledger formula:
     * Outstanding = OpeningBalance + TotalCreditSales - TotalPayments - TotalAdjustments
     */
    @Transaction
    suspend fun recordCustomerLedgerEntry(
        uid: String,
        customerId: String,
        txId: String,
        txType: TxType,
        amountPaise: Long,
        paymentMode: PaymentMode,
        itemsSummary: String,
        notes: String,
        billId: String?,
        nowMillis: Long,
        auditId: String
    ): CustomerEntity {
        require(amountPaise > 0L) { "Amount must be greater than ₹0" }
        val customer = getCustomer(uid, customerId)
            ?: throw IllegalStateException("Customer not found")

        // Recompute totals from immutable ledger rows for strict financial truth
        val history = getCustomerTransactionsAsc(uid, customerId)
        val priorCredit = history.filter { it.txType == TxType.CREDIT_SALE.name }.sumOf { it.amountPaise }
        val priorPayment = history.filter { it.txType == TxType.PAYMENT_RECEIVED.name }.sumOf { it.amountPaise }
        val priorAdjustment = history.filter { it.txType == TxType.CREDIT_ADJUSTMENT.name }.sumOf { it.amountPaise }
        val currentOutstanding = customer.openingBalancePaise + priorCredit - priorPayment - priorAdjustment

        val newCredit: Long
        val newPayment: Long
        val newAdjustment: Long
        when (txType) {
            TxType.CREDIT_SALE -> {
                newCredit = priorCredit + amountPaise
                newPayment = priorPayment
                newAdjustment = priorAdjustment
            }
            TxType.PAYMENT_RECEIVED -> {
                require(amountPaise <= currentOutstanding) {
                    "Payment exceeds outstanding balance of ₹${currentOutstanding / 100.0}"
                }
                newCredit = priorCredit
                newPayment = priorPayment + amountPaise
                newAdjustment = priorAdjustment
            }
            TxType.CREDIT_ADJUSTMENT -> {
                require(amountPaise <= currentOutstanding) {
                    "Adjustment exceeds outstanding balance"
                }
                newCredit = priorCredit
                newPayment = priorPayment
                newAdjustment = priorAdjustment + amountPaise
            }
            TxType.CASH_SALE -> throw IllegalArgumentException("Use recordWalkInCashSale for cash sales")
        }

        val updatedOutstanding = customer.openingBalancePaise + newCredit - newPayment - newAdjustment
        require(updatedOutstanding >= 0L) { "Outstanding balance cannot become negative" }

        val tx = LedgerTransactionEntity(
            id = txId,
            ownerUid = uid,
            customerId = customerId,
            customerName = customer.fullName,
            txType = txType.name,
            amountPaise = amountPaise,
            runningBalanceAfterPaise = updatedOutstanding,
            paymentMode = paymentMode.name,
            billId = billId,
            itemsSummary = itemsSummary.take(400),
            notes = notes.take(300),
            createdAtMillis = nowMillis,
            syncStatus = SyncStatus.PENDING.name
        )
        insertTransaction(tx)

        val updatedCustomer = customer.copy(
            totalCreditPaise = newCredit,
            totalPaymentPaise = newPayment,
            totalAdjustmentPaise = newAdjustment,
            outstandingBalancePaise = updatedOutstanding,
            updatedAtMillis = nowMillis,
            syncStatus = SyncStatus.PENDING.name
        )
        upsertCustomer(updatedCustomer)

        insertAuditLog(
            AuditLogEntity(
                id = auditId,
                ownerUid = uid,
                action = txType.name,
                entityType = "TRANSACTION",
                entityId = txId,
                summary = "${txType.label} of ₹${amountPaise / 100.0} for ${customer.fullName}".take(400),
                createdAtMillis = nowMillis,
                syncStatus = SyncStatus.PENDING.name
            )
        )
        return updatedCustomer
    }

    /**
     * ATOMIC BILLING EXECUTION:
     * 1. Validates stock for all cart lines
     * 2. Deducts stock on each product
     * 3. Inserts immutable Bill + BillItems
     * 4. Records Khata credit / Cash sale ledger entries atomically
     * 5. Appends Audit Log entry
     */
    @Transaction
    suspend fun executeBillAtomic(
        uid: String,
        billId: String,
        billNumber: String,
        customerId: String?,
        customerName: String,
        lines: List<BillCartLine>,
        discountPaise: Long,
        paidPaise: Long,
        creditPaise: Long,
        paymentMode: PaymentMode,
        notes: String,
        nowMillis: Long,
        creditTxId: String,
        cashTxId: String,
        auditId: String,
        lineIds: List<String>
    ): BillEntity {
        require(lines.isNotEmpty()) { "Cart cannot be empty" }
        val subtotalPaise = lines.sumOf { it.lineTotalPaise }
        require(discountPaise in 0L..subtotalPaise) { "Invalid discount" }
        val totalPaise = subtotalPaise - discountPaise
        require(totalPaise > 0L) { "Bill total must be greater than ₹0" }
        require(paidPaise >= 0L && creditPaise >= 0L && paidPaise + creditPaise == totalPaise) {
            "Paid + Credit must equal Bill Total"
        }
        if (creditPaise > 0L) {
            require(!customerId.isNullOrBlank()) { "Select a customer for Khata credit billing" }
        }

        // 1 & 2. Validate and deduct inventory stock (capture cost price snapshot)
        val costPriceByProductId = mutableMapOf<String, Long>()
        for (line in lines) {
            val product = getProduct(uid, line.productId)
                ?: throw IllegalStateException("Product ${line.productName} no longer exists")
            require(line.quantity > 0) { "Quantity must be positive" }
            require(product.stockQty >= line.quantity) {
                "Insufficient stock for ${product.name} (available: ${product.stockQty} ${product.unit})"
            }
            costPriceByProductId[product.id] = product.purchasePricePaise
            upsertProduct(
                product.copy(
                    stockQty = product.stockQty - line.quantity,
                    updatedAtMillis = nowMillis,
                    syncStatus = SyncStatus.PENDING.name
                )
            )
        }

        val itemsSummary = lines.joinToString(", ") { "${it.productName} x${it.quantity}" }.take(500)

        // 3. Save Bill & BillItems
        val bill = BillEntity(
            id = billId,
            ownerUid = uid,
            billNumber = billNumber,
            customerId = customerId,
            customerName = customerName,
            subtotalPaise = subtotalPaise,
            discountPaise = discountPaise,
            totalPaise = totalPaise,
            paidPaise = paidPaise,
            creditPaise = creditPaise,
            paymentMode = paymentMode.name,
            itemsSummary = itemsSummary,
            createdAtMillis = nowMillis,
            syncStatus = SyncStatus.PENDING.name
        )
        insertBill(bill)

        val billItems = lines.mapIndexed { idx, line ->
            BillItemEntity(
                id = lineIds[idx],
                billId = billId,
                ownerUid = uid,
                productId = line.productId,
                productName = line.productName,
                sku = line.sku,
                quantity = line.quantity,
                unitPricePaise = line.unitPricePaise,
                lineTotalPaise = line.lineTotalPaise,
                costPricePaise = costPriceByProductId[line.productId] ?: 0L
            )
        }
        insertBillItems(billItems)

        // 4. Ledger entries
        var latestBalanceAfter = 0L
        if (creditPaise > 0L && customerId != null) {
            val updatedCustomer = recordCustomerLedgerEntry(
                uid = uid,
                customerId = customerId,
                txId = creditTxId,
                txType = TxType.CREDIT_SALE,
                amountPaise = creditPaise,
                paymentMode = PaymentMode.KHATA,
                itemsSummary = itemsSummary,
                notes = if (notes.isBlank()) "Bill $billNumber" else "$billNumber • $notes",
                billId = billId,
                nowMillis = nowMillis,
                auditId = "${auditId}_credit"
            )
            latestBalanceAfter = updatedCustomer.outstandingBalancePaise
        } else if (customerId != null) {
            latestBalanceAfter = getCustomer(uid, customerId)?.outstandingBalancePaise ?: 0L
        }

        if (paidPaise > 0L) {
            val cashMode = if (paymentMode == PaymentMode.UPI) PaymentMode.UPI else PaymentMode.CASH
            insertTransaction(
                LedgerTransactionEntity(
                    id = cashTxId,
                    ownerUid = uid,
                    customerId = customerId,
                    customerName = customerName,
                    txType = TxType.CASH_SALE.name,
                    amountPaise = paidPaise,
                    runningBalanceAfterPaise = latestBalanceAfter,
                    paymentMode = cashMode.name,
                    billId = billId,
                    itemsSummary = itemsSummary.take(400),
                    notes = if (notes.isBlank()) "Bill $billNumber" else "$billNumber • $notes",
                    createdAtMillis = nowMillis + 1L,
                    syncStatus = SyncStatus.PENDING.name
                )
            )
        }

        // 5. Audit log
        insertAuditLog(
            AuditLogEntity(
                id = auditId,
                ownerUid = uid,
                action = "BILL_CREATED",
                entityType = "BILL",
                entityId = billId,
                summary = "Bill $billNumber for $customerName • Total ₹${totalPaise / 100.0} (Paid ₹${paidPaise / 100.0}, Khata ₹${creditPaise / 100.0})".take(400),
                createdAtMillis = nowMillis,
                syncStatus = SyncStatus.PENDING.name
            )
        )
        return bill
    }

    /**
     * Deterministically recomputes a customer's credit, payment, adjustment, and
     * outstanding balance directly from the merged immutable ledger transactions.
     */
    @Transaction
    suspend fun reconcileCustomerFromLedger(uid: String, customerId: String): CustomerEntity? {
        val customer = getCustomer(uid, customerId) ?: return null
        val history = getCustomerTransactionsAsc(uid, customerId)
        val totalCredit = history.filter { it.txType == TxType.CREDIT_SALE.name }.sumOf { it.amountPaise }
        val totalPayment = history.filter { it.txType == TxType.PAYMENT_RECEIVED.name }.sumOf { it.amountPaise }
        val totalAdjustment = history.filter { it.txType == TxType.CREDIT_ADJUSTMENT.name }.sumOf { it.amountPaise }
        val recomputedOutstanding = (customer.openingBalancePaise + totalCredit - totalPayment - totalAdjustment)
            .coerceAtLeast(0L)

        if (totalCredit == customer.totalCreditPaise &&
            totalPayment == customer.totalPaymentPaise &&
            totalAdjustment == customer.totalAdjustmentPaise &&
            recomputedOutstanding == customer.outstandingBalancePaise
        ) {
            return customer
        }

        val reconciled = customer.copy(
            totalCreditPaise = totalCredit,
            totalPaymentPaise = totalPayment,
            totalAdjustmentPaise = totalAdjustment,
            outstandingBalancePaise = recomputedOutstanding,
            updatedAtMillis = System.currentTimeMillis(),
            syncStatus = SyncStatus.PENDING.name
        )
        upsertCustomer(reconciled)
        return reconciled
    }
}
