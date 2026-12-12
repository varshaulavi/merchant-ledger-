package com.example.data.repository

import com.example.data.local.AuditLogEntity
import com.example.data.local.BillCartLine
import com.example.data.local.BillEntity
import com.example.data.local.BillItemEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.KhataDao
import com.example.data.local.LedgerTransactionEntity
import com.example.data.local.PaymentMode
import com.example.data.local.ProductEntity
import com.example.data.local.ShopProfileEntity
import com.example.data.local.SyncStatus
import com.example.data.local.TxType
import com.example.data.remote.ConflictOutcome
import com.example.data.remote.FirestoreSyncService
import com.example.util.IndianDateUtils
import com.example.util.MoneyUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

data class SyncSummary(
    val pushedCount: Int,
    val failedCount: Int,
    val pulledCount: Int
)

class KhataRepository(
    private val dao: KhataDao,
    private val syncService: FirestoreSyncService
) {
    private val syncMutex = Mutex()

    private fun newId(): String = UUID.randomUUID().toString().replace("-", "")

    // --- Reactive Offline-First Streams (Single Source of Truth: Room SQLite) ---
    fun observeShopProfile(uid: String): Flow<ShopProfileEntity?> = dao.observeShopProfile(uid)
    fun observeActiveCustomers(uid: String): Flow<List<CustomerEntity>> = dao.observeActiveCustomers(uid)
    fun observeAllCustomers(uid: String): Flow<List<CustomerEntity>> = dao.observeAllCustomers(uid)
    fun observeCustomer(uid: String, customerId: String): Flow<CustomerEntity?> = dao.observeCustomer(uid, customerId)
    fun observeActiveProducts(uid: String): Flow<List<ProductEntity>> = dao.observeActiveProducts(uid)
    fun observeTransactions(uid: String): Flow<List<LedgerTransactionEntity>> = dao.observeTransactions(uid)
    fun observeCustomerTransactions(uid: String, customerId: String): Flow<List<LedgerTransactionEntity>> =
        dao.observeCustomerTransactions(uid, customerId)
    fun observeBills(uid: String): Flow<List<BillEntity>> = dao.observeBills(uid)
    fun observeAllBillItems(uid: String): Flow<List<BillItemEntity>> = dao.observeAllBillItems(uid)
    fun observeAuditLogs(uid: String): Flow<List<AuditLogEntity>> = dao.observeAuditLogs(uid)
    fun observePendingSyncCount(uid: String): Flow<Int> = dao.observeTotalPendingSyncCount(uid)

    // --- Shop Profile ---
    suspend fun saveShopProfile(
        uid: String,
        shopName: String,
        ownerName: String,
        mobile: String,
        address: String,
        gstNumber: String,
        lowStockThreshold: Int
    ): Result<Unit> = runCatching {
        require(shopName.isNotBlank()) { "Shop name is required" }
        require(ownerName.isNotBlank()) { "Owner name is required" }
        val now = System.currentTimeMillis()
        val existing = dao.getShopProfile(uid)
        val entity = ShopProfileEntity(
            ownerUid = uid,
            shopName = shopName.trim().take(80),
            ownerName = ownerName.trim().take(60),
            mobile = mobile.trim().take(20),
            address = address.trim().take(200),
            gstNumber = gstNumber.trim().take(20),
            lowStockThreshold = lowStockThreshold.coerceIn(1, 1000),
            currency = "INR",
            createdAtMillis = existing?.createdAtMillis ?: now,
            updatedAtMillis = now,
            syncStatus = SyncStatus.PENDING.name
        )
        dao.upsertShopProfile(entity)
        dao.insertAuditLog(
            AuditLogEntity(
                id = newId(),
                ownerUid = uid,
                action = if (existing == null) "SHOP_CREATED" else "SHOP_UPDATED",
                entityType = "SHOP_PROFILE",
                entityId = "main",
                summary = "Updated shop profile: ${entity.shopName}",
                createdAtMillis = now,
                syncStatus = SyncStatus.PENDING.name
            )
        )
    }

    // --- Customer CRUD ---
    suspend fun saveCustomer(
        uid: String,
        existingId: String?,
        fullName: String,
        mobile: String,
        address: String,
        openingBalancePaise: Long,
        notes: String
    ): Result<CustomerEntity> = runCatching {
        require(fullName.isNotBlank()) { "Customer name is required" }
        require(mobile.isNotBlank()) { "Mobile number is required" }
        require(openingBalancePaise >= 0L) { "Opening balance cannot be negative" }

        val now = System.currentTimeMillis()
        val existing = existingId?.let { dao.getCustomer(uid, it) }
        val id = existing?.id ?: newId()

        val entity = if (existing == null) {
            CustomerEntity(
                id = id,
                ownerUid = uid,
                fullName = fullName.trim().take(80),
                mobile = mobile.trim().take(20),
                address = address.trim().take(200),
                openingBalancePaise = openingBalancePaise,
                totalCreditPaise = 0L,
                totalPaymentPaise = 0L,
                totalAdjustmentPaise = 0L,
                outstandingBalancePaise = openingBalancePaise,
                notes = notes.trim().take(300),
                archived = false,
                createdAtMillis = now,
                updatedAtMillis = now,
                syncStatus = SyncStatus.PENDING.name
            )
        } else {
            val recomputedOutstanding = openingBalancePaise +
                existing.totalCreditPaise -
                existing.totalPaymentPaise -
                existing.totalAdjustmentPaise
            require(recomputedOutstanding >= 0L) {
                "Opening balance too low for existing recorded payments"
            }
            existing.copy(
                fullName = fullName.trim().take(80),
                mobile = mobile.trim().take(20),
                address = address.trim().take(200),
                openingBalancePaise = openingBalancePaise,
                outstandingBalancePaise = recomputedOutstanding,
                notes = notes.trim().take(300),
                updatedAtMillis = now,
                syncStatus = SyncStatus.PENDING.name
            )
        }
        dao.upsertCustomer(entity)
        dao.insertAuditLog(
            AuditLogEntity(
                id = newId(),
                ownerUid = uid,
                action = if (existing == null) "CUSTOMER_ADDED" else "CUSTOMER_UPDATED",
                entityType = "CUSTOMER",
                entityId = id,
                summary = "${if (existing == null) "Added" else "Updated"} customer ${entity.fullName} (${entity.mobile})",
                createdAtMillis = now,
                syncStatus = SyncStatus.PENDING.name
            )
        )
        entity
    }

    suspend fun archiveCustomer(uid: String, customerId: String, archive: Boolean): Result<Unit> = runCatching {
        val existing = dao.getCustomer(uid, customerId) ?: error("Customer not found")
        val now = System.currentTimeMillis()
        dao.upsertCustomer(
            existing.copy(
                archived = archive,
                updatedAtMillis = now,
                syncStatus = SyncStatus.PENDING.name
            )
        )
        dao.insertAuditLog(
            AuditLogEntity(
                id = newId(),
                ownerUid = uid,
                action = if (archive) "CUSTOMER_ARCHIVED" else "CUSTOMER_RESTORED",
                entityType = "CUSTOMER",
                entityId = customerId,
                summary = "${if (archive) "Archived" else "Restored"} customer ${existing.fullName}",
                createdAtMillis = now,
                syncStatus = SyncStatus.PENDING.name
            )
        )
    }

    // --- Inventory Product CRUD ---
    suspend fun saveProduct(
        uid: String,
        existingId: String?,
        name: String,
        sku: String,
        category: String,
        unit: String,
        purchasePricePaise: Long,
        sellingPricePaise: Long,
        stockQty: Int,
        lowStockThreshold: Int
    ): Result<ProductEntity> = runCatching {
        require(name.isNotBlank()) { "Product name is required" }
        require(sku.isNotBlank()) { "SKU is required" }
        require(purchasePricePaise >= 0L && sellingPricePaise >= 0L) { "Prices cannot be negative" }
        require(stockQty >= 0) { "Stock quantity cannot be negative" }

        val now = System.currentTimeMillis()
        val existing = existingId?.let { dao.getProduct(uid, it) }
        val id = existing?.id ?: newId()

        val entity = ProductEntity(
            id = id,
            ownerUid = uid,
            name = name.trim().take(100),
            sku = sku.trim().uppercase().take(40),
            category = category.trim().ifBlank { "Groceries" }.take(50),
            unit = unit.trim().ifBlank { "pcs" }.take(20),
            purchasePricePaise = purchasePricePaise,
            sellingPricePaise = sellingPricePaise,
            stockQty = stockQty,
            lowStockThreshold = lowStockThreshold.coerceIn(0, 10000),
            archived = false,
            createdAtMillis = existing?.createdAtMillis ?: now,
            updatedAtMillis = now,
            syncStatus = SyncStatus.PENDING.name
        )
        dao.upsertProduct(entity)
        dao.insertAuditLog(
            AuditLogEntity(
                id = newId(),
                ownerUid = uid,
                action = if (existing == null) "PRODUCT_ADDED" else "PRODUCT_UPDATED",
                entityType = "PRODUCT",
                entityId = id,
                summary = "${if (existing == null) "Added" else "Updated"} ${entity.name} (${entity.sku}) • Stock: ${entity.stockQty} ${entity.unit}",
                createdAtMillis = now,
                syncStatus = SyncStatus.PENDING.name
            )
        )
        entity
    }

    suspend fun adjustProductStock(uid: String, productId: String, delta: Int, reason: String): Result<Unit> = runCatching {
        val existing = dao.getProduct(uid, productId) ?: error("Product not found")
        val nextQty = existing.stockQty + delta
        require(nextQty >= 0) { "Stock cannot drop below 0" }
        val now = System.currentTimeMillis()
        dao.upsertProduct(
            existing.copy(
                stockQty = nextQty,
                updatedAtMillis = now,
                syncStatus = SyncStatus.PENDING.name
            )
        )
        dao.insertAuditLog(
            AuditLogEntity(
                id = newId(),
                ownerUid = uid,
                action = "STOCK_ADJUSTED",
                entityType = "PRODUCT",
                entityId = productId,
                summary = "${existing.name}: ${if (delta >= 0) "+$delta" else "$delta"} ${existing.unit} -> $nextQty (${reason.ifBlank { "Manual adjustment" }})",
                createdAtMillis = now,
                syncStatus = SyncStatus.PENDING.name
            )
        )
    }

    suspend fun archiveProduct(uid: String, productId: String): Result<Unit> = runCatching {
        val existing = dao.getProduct(uid, productId) ?: error("Product not found")
        val now = System.currentTimeMillis()
        dao.upsertProduct(
            existing.copy(
                archived = true,
                updatedAtMillis = now,
                syncStatus = SyncStatus.PENDING.name
            )
        )
        dao.insertAuditLog(
            AuditLogEntity(
                id = newId(),
                ownerUid = uid,
                action = "PRODUCT_ARCHIVED",
                entityType = "PRODUCT",
                entityId = productId,
                summary = "Archived product ${existing.name} (${existing.sku})",
                createdAtMillis = now,
                syncStatus = SyncStatus.PENDING.name
            )
        )
    }

    // --- Immutable Ledger Operations ---
    suspend fun recordKhataEntry(
        uid: String,
        customerId: String,
        txType: TxType,
        amountPaise: Long,
        paymentMode: PaymentMode,
        itemsSummary: String,
        notes: String
    ): Result<CustomerEntity> = runCatching {
        val now = System.currentTimeMillis()
        dao.recordCustomerLedgerEntry(
            uid = uid,
            customerId = customerId,
            txId = newId(),
            txType = txType,
            amountPaise = amountPaise,
            paymentMode = paymentMode,
            itemsSummary = itemsSummary.trim(),
            notes = notes.trim(),
            billId = null,
            nowMillis = now,
            auditId = newId()
        )
    }

    // --- Atomic Billing & Stock Deduction ---
    suspend fun createBill(
        uid: String,
        customerId: String?,
        customerName: String,
        lines: List<BillCartLine>,
        discountPaise: Long,
        paidPaise: Long,
        creditPaise: Long,
        paymentMode: PaymentMode,
        notes: String
    ): Result<BillEntity> = runCatching {
        val now = System.currentTimeMillis()
        val billSuffix = (now % 100000L).toString().padStart(5, '0')
        val billNumber = "KF-$billSuffix"
        dao.executeBillAtomic(
            uid = uid,
            billId = newId(),
            billNumber = billNumber,
            customerId = customerId,
            customerName = customerName.ifBlank { "Walk-in Customer" },
            lines = lines,
            discountPaise = discountPaise,
            paidPaise = paidPaise,
            creditPaise = creditPaise,
            paymentMode = paymentMode,
            notes = notes.trim(),
            nowMillis = now,
            creditTxId = newId(),
            cashTxId = newId(),
            auditId = newId(),
            lineIds = lines.map { newId() }
        )
    }

    // --- Customer Payment Reminder & Statement Formatting ---
    fun buildPaymentReminderText(
        shopName: String,
        customer: CustomerEntity,
        transactions: List<LedgerTransactionEntity> = emptyList(),
        includeItemized: Boolean = true,
        includePaymentNote: Boolean = true
    ): String = formatPaymentReminderText(
        shopName = shopName,
        customer = customer,
        transactions = transactions,
        includeItemized = includeItemized,
        includePaymentNote = includePaymentNote
    )

    suspend fun logReminderShared(uid: String, customer: CustomerEntity) {
        val now = System.currentTimeMillis()
        dao.insertAuditLog(
            AuditLogEntity(
                id = newId(),
                ownerUid = uid,
                action = "REMINDER_SHARED",
                entityType = "CUSTOMER",
                entityId = customer.id,
                summary = "Prepared/shared payment reminder for ${customer.fullName} (Due ${MoneyUtils.formatInrExact(customer.outstandingBalancePaise)})",
                createdAtMillis = now,
                syncStatus = SyncStatus.PENDING.name
            )
        )
    }

    suspend fun logDirectMessageSent(uid: String, customerName: String, customerId: String?, channel: String, summaryDetail: String) {
        val now = System.currentTimeMillis()
        dao.insertAuditLog(
            AuditLogEntity(
                id = newId(),
                ownerUid = uid,
                action = "CUSTOMER_MSG_$channel",
                entityType = "CUSTOMER",
                entityId = customerId ?: "walkin",
                summary = "Sent direct $channel message to $customerName: $summaryDetail",
                createdAtMillis = now,
                syncStatus = SyncStatus.PENDING.name
            )
        )
    }

    fun buildCustomerStatementText(
        shop: ShopProfileEntity?,
        customer: CustomerEntity,
        transactions: List<LedgerTransactionEntity>
    ): String {
        return buildString {
            appendLine("========================================")
            appendLine(shop?.shopName ?: "KhataFlow Merchant Store")
            if (!shop?.mobile.isNullOrBlank()) appendLine("Ph: ${shop?.mobile}")
            if (!shop?.address.isNullOrBlank()) appendLine(shop?.address)
            appendLine("========================================")
            appendLine("CUSTOMER LEDGER STATEMENT")
            appendLine("Customer: ${customer.fullName} (${customer.mobile})")
            appendLine("Generated: ${IndianDateUtils.formatDateTime(System.currentTimeMillis())}")
            appendLine("----------------------------------------")
            appendLine("Opening Balance : ${MoneyUtils.formatInrExact(customer.openingBalancePaise)}")
            appendLine("Total Credit    : ${MoneyUtils.formatInrExact(customer.totalCreditPaise)}")
            appendLine("Total Paid      : ${MoneyUtils.formatInrExact(customer.totalPaymentPaise)}")
            if (customer.totalAdjustmentPaise > 0) {
                appendLine("Adjustments     : ${MoneyUtils.formatInrExact(customer.totalAdjustmentPaise)}")
            }
            appendLine("NET DUE BALANCE : ${MoneyUtils.formatInrExact(customer.outstandingBalancePaise)}")
            appendLine("----------------------------------------")
            appendLine("TRANSACTION HISTORY (${transactions.size})")
            if (transactions.isEmpty()) {
                appendLine("No ledger transactions recorded.")
            } else {
                transactions.forEach { tx ->
                    val sign = if (tx.txType == TxType.CREDIT_SALE.name) "+" else "-"
                    appendLine("${IndianDateUtils.formatShortDate(tx.createdAtMillis)} | ${tx.txType} | $sign${MoneyUtils.formatInrExact(tx.amountPaise)} | Bal: ${MoneyUtils.formatInrExact(tx.runningBalanceAfterPaise)}")
                    if (tx.itemsSummary.isNotBlank()) appendLine("   Items: ${tx.itemsSummary}")
                    if (tx.notes.isNotBlank()) appendLine("   Note: ${tx.notes}")
                }
            }
            appendLine("========================================")
        }
    }

    // --- Deterministic Two-Way Cloud Synchronization Engine ---
    suspend fun syncPendingToCloud(uid: String, pullIfEmpty: Boolean = false): Result<SyncSummary> =
        syncMutex.withLock {
            runCatching {
                var pushed = 0
                var failed = 0
                var pulled = 0

                // 1. Push immutable records idempotently (UUID doc ID + server existence check)
                for (bill in dao.getPendingBills(uid)) {
                    if (syncService.pushBill(uid, bill).isSuccess) {
                        dao.updateBillSyncStatus(uid, bill.id, SyncStatus.SYNCED.name)
                        pushed++
                    } else {
                        dao.updateBillSyncStatus(uid, bill.id, SyncStatus.FAILED.name)
                        failed++
                    }
                }

                for (tx in dao.getPendingTransactions(uid)) {
                    if (syncService.pushTransaction(uid, tx).isSuccess) {
                        dao.updateTransactionSyncStatus(uid, tx.id, SyncStatus.SYNCED.name)
                        pushed++
                    } else {
                        dao.updateTransactionSyncStatus(uid, tx.id, SyncStatus.FAILED.name)
                        failed++
                    }
                }

                // 2. Pull cloud records & merge idempotently + resolve conflicts via LWW
                val pullRes = syncService.pullAll(uid)
                pullRes.getOrNull()?.let { bundle ->
                    if (bundle.bills.isNotEmpty()) {
                        dao.insertBills(bundle.bills)
                        pulled += bundle.bills.size
                    }
                    if (bundle.transactions.isNotEmpty()) {
                        dao.insertTransactions(bundle.transactions)
                        pulled += bundle.transactions.size
                    }
                    if (bundle.auditLogs.isNotEmpty()) {
                        dao.insertAuditLogs(bundle.auditLogs)
                        pulled += bundle.auditLogs.size
                    }

                    val existingCustomers = dao.getAllCustomersList(uid).associateBy { it.id }
                    val newRemoteCustomers = bundle.customers.filter { remote ->
                        val local = existingCustomers[remote.id]
                        local == null || (local.syncStatus == SyncStatus.SYNCED.name && remote.updatedAtMillis > local.updatedAtMillis)
                    }
                    if (newRemoteCustomers.isNotEmpty()) {
                        dao.upsertCustomers(newRemoteCustomers)
                        pulled += newRemoteCustomers.size
                    }

                    val existingProducts = dao.getAllProductsList(uid).associateBy { it.id }
                    val newRemoteProducts = bundle.products.filter { remote ->
                        val local = existingProducts[remote.id]
                        local == null || (local.syncStatus == SyncStatus.SYNCED.name && remote.updatedAtMillis > local.updatedAtMillis)
                    }
                    if (newRemoteProducts.isNotEmpty()) {
                        dao.upsertProducts(newRemoteProducts)
                        pulled += newRemoteProducts.size
                    }

                    if (pullIfEmpty && dao.getShopProfile(uid) == null && bundle.shopProfile != null) {
                        dao.upsertShopProfile(bundle.shopProfile)
                        pulled++
                    }

                    // 3. Reconcile every customer's balance deterministically from merged immutable ledger
                    dao.getAllCustomersList(uid).forEach { customer ->
                        dao.reconcileCustomerFromLedger(uid, customer.id)
                    }
                }

                // 4. Push mutable entities with LWW timestamp conflict resolution
                dao.getShopProfile(uid)?.takeIf { it.syncStatus != SyncStatus.SYNCED.name }?.let { profile ->
                    val res = syncService.pushShopProfile(uid, profile)
                    res.onSuccess { outcome ->
                        when (outcome) {
                            is ConflictOutcome.Pushed -> {
                                dao.updateShopProfileSyncStatus(uid, SyncStatus.SYNCED.name)
                                pushed++
                            }
                            is ConflictOutcome.RemoteWon -> {
                                dao.upsertShopProfile(outcome.remoteEntity)
                                dao.insertAuditLog(
                                    AuditLogEntity(
                                        id = newId(), ownerUid = uid, action = "SYNC_CONFLICT_RESOLVED",
                                        entityType = "SHOP_PROFILE", entityId = "main",
                                        summary = "Resolved shop profile conflict using latest cloud update",
                                        createdAtMillis = System.currentTimeMillis(), syncStatus = SyncStatus.PENDING.name
                                    )
                                )
                                pulled++
                            }
                        }
                    }.onFailure {
                        dao.updateShopProfileSyncStatus(uid, SyncStatus.FAILED.name)
                        failed++
                    }
                }

                for (customer in dao.getPendingCustomers(uid)) {
                    val res = syncService.pushCustomer(uid, customer)
                    res.onSuccess { outcome ->
                        when (outcome) {
                            is ConflictOutcome.Pushed -> {
                                dao.updateCustomerSyncStatus(uid, customer.id, SyncStatus.SYNCED.name)
                                pushed++
                            }
                            is ConflictOutcome.RemoteWon -> {
                                dao.upsertCustomer(outcome.remoteEntity)
                                dao.reconcileCustomerFromLedger(uid, customer.id)
                                dao.insertAuditLog(
                                    AuditLogEntity(
                                        id = newId(), ownerUid = uid, action = "SYNC_CONFLICT_RESOLVED",
                                        entityType = "CUSTOMER", entityId = customer.id,
                                        summary = "Merged customer ${customer.fullName} with newer cloud edit & reconciled ledger",
                                        createdAtMillis = System.currentTimeMillis(), syncStatus = SyncStatus.PENDING.name
                                    )
                                )
                                pulled++
                            }
                        }
                    }.onFailure {
                        dao.updateCustomerSyncStatus(uid, customer.id, SyncStatus.FAILED.name)
                        failed++
                    }
                }

                for (product in dao.getPendingProducts(uid)) {
                    val res = syncService.pushProduct(uid, product)
                    res.onSuccess { outcome ->
                        when (outcome) {
                            is ConflictOutcome.Pushed -> {
                                dao.updateProductSyncStatus(uid, product.id, SyncStatus.SYNCED.name)
                                pushed++
                            }
                            is ConflictOutcome.RemoteWon -> {
                                dao.upsertProduct(outcome.remoteEntity)
                                dao.insertAuditLog(
                                    AuditLogEntity(
                                        id = newId(), ownerUid = uid, action = "SYNC_CONFLICT_RESOLVED",
                                        entityType = "PRODUCT", entityId = product.id,
                                        summary = "Resolved inventory conflict for ${product.name} using latest cloud edit",
                                        createdAtMillis = System.currentTimeMillis(), syncStatus = SyncStatus.PENDING.name
                                    )
                                )
                                pulled++
                            }
                        }
                    }.onFailure {
                        dao.updateProductSyncStatus(uid, product.id, SyncStatus.FAILED.name)
                        failed++
                    }
                }

                // 5. Push audit logs idempotently
                for (log in dao.getPendingAuditLogs(uid)) {
                    if (syncService.pushAuditLog(uid, log).isSuccess) {
                        dao.updateAuditLogSyncStatus(uid, log.id, SyncStatus.SYNCED.name)
                        pushed++
                    } else {
                        dao.updateAuditLogSyncStatus(uid, log.id, SyncStatus.FAILED.name)
                        failed++
                    }
                }

                SyncSummary(pushedCount = pushed, failedCount = failed, pulledCount = pulled)
            }
        }

    // --- Optional Hackathon Sample Kirana Store Seeder (Explicit User Action Only) ---
    suspend fun seedSampleKiranaData(uid: String, ownerName: String): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val day = 86_400_000L

        if (dao.getShopProfile(uid) == null) {
            dao.upsertShopProfile(
                ShopProfileEntity(
                    ownerUid = uid,
                    shopName = "Shree Ganesh Kirana & General Store",
                    ownerName = ownerName.ifBlank { "Rajesh Sharma" },
                    mobile = "+91 98204 51230",
                    address = "Shop 14, Subhash Chowk, Pune 411002",
                    gstNumber = "27AABCS1429B1Z5",
                    lowStockThreshold = 6,
                    currency = "INR",
                    createdAtMillis = now - 30 * day,
                    updatedAtMillis = now,
                    syncStatus = SyncStatus.PENDING.name
                )
            )
        }

        val c1 = newId()
        val c2 = newId()
        val c3 = newId()
        val c4 = newId()

        val customers = listOf(
            CustomerEntity(
                id = c1, ownerUid = uid, fullName = "Ramesh Patel", mobile = "9820112233",
                address = "Lane 3, Shastri Nagar", openingBalancePaise = 120000L,
                totalCreditPaise = 0L, totalPaymentPaise = 0L, totalAdjustmentPaise = 0L,
                outstandingBalancePaise = 120000L, notes = "Monthly grocery settlement",
                createdAtMillis = now - 15 * day, updatedAtMillis = now
            ),
            CustomerEntity(
                id = c2, ownerUid = uid, fullName = "Sunita Deshmukh", mobile = "9765432109",
                address = "B-12 Gokul Apartments", openingBalancePaise = 45000L,
                totalCreditPaise = 0L, totalPaymentPaise = 0L, totalAdjustmentPaise = 0L,
                outstandingBalancePaise = 45000L, notes = "Pays via UPI every Friday",
                createdAtMillis = now - 12 * day, updatedAtMillis = now
            ),
            CustomerEntity(
                id = c3, ownerUid = uid, fullName = "Vikram Tea Stall", mobile = "9890123456",
                address = "Near Railway Station Gate 2", openingBalancePaise = 250000L,
                totalCreditPaise = 0L, totalPaymentPaise = 0L, totalAdjustmentPaise = 0L,
                outstandingBalancePaise = 250000L, notes = "Daily milk, sugar & tea bulk buyer",
                createdAtMillis = now - 20 * day, updatedAtMillis = now
            ),
            CustomerEntity(
                id = c4, ownerUid = uid, fullName = "Meera Joshi", mobile = "9922334455",
                address = "Rose Villa, MG Road", openingBalancePaise = 0L,
                totalCreditPaise = 0L, totalPaymentPaise = 0L, totalAdjustmentPaise = 0L,
                outstandingBalancePaise = 0L, notes = "Regular walk-in customer",
                createdAtMillis = now - 7 * day, updatedAtMillis = now
            )
        )
        dao.upsertCustomers(customers)

        val p1 = newId(); val p2 = newId(); val p3 = newId()
        val p4 = newId(); val p5 = newId(); val p6 = newId()
        val products = listOf(
            ProductEntity(p1, uid, "Aashirvaad Shudh Atta 5kg", "ATT-5KG", "Grains & Flour", "bag", 24500L, 28500L, 24, 6, false, now - 20 * day, now),
            ProductEntity(p2, uid, "Fortune Sunlite Oil 1L", "OIL-1L", "Cooking Oil", "pouch", 12200L, 14500L, 4, 8, false, now - 20 * day, now),
            ProductEntity(p3, uid, "Tata Tea Gold 500g", "TEA-500", "Beverages", "pack", 26000L, 31000L, 15, 5, false, now - 18 * day, now),
            ProductEntity(p4, uid, "Toor Dal Premium 1kg", "DAL-1KG", "Pulses", "kg", 14200L, 17500L, 3, 6, false, now - 15 * day, now),
            ProductEntity(p5, uid, "Amul Gold Milk 1L", "MLK-1L", "Dairy", "pack", 6200L, 6800L, 18, 10, false, now - 10 * day, now),
            ProductEntity(p6, uid, "Parle-G Family Pack", "BIS-800", "Snacks", "pack", 7800L, 9500L, 2, 5, false, now - 10 * day, now)
        )
        dao.upsertProducts(products)

        // Record realistic ledger & bills across past days and today
        dao.recordCustomerLedgerEntry(
            uid, c1, newId(), TxType.CREDIT_SALE, 85500L, PaymentMode.KHATA,
            "Aashirvaad Atta 5kg x3", "Weekly ration", null, now - 3 * day, newId()
        )
        dao.recordCustomerLedgerEntry(
            uid, c1, newId(), TxType.PAYMENT_RECEIVED, 50000L, PaymentMode.UPI,
            "", "GPay partial settlement", null, now - 1 * day, newId()
        )
        dao.recordCustomerLedgerEntry(
            uid, c3, newId(), TxType.CREDIT_SALE, 156000L, PaymentMode.KHATA,
            "Tata Tea Gold x4, Amul Milk x5", "Morning stall supply", null, now - 2 * day, newId()
        )
        dao.recordCustomerLedgerEntry(
            uid, c2, newId(), TxType.CREDIT_SALE, 46000L, PaymentMode.KHATA,
            "Toor Dal 1kg x2, Fortune Oil x1", "Home delivery", null, now - 3600_000L, newId()
        )
        dao.recordCustomerLedgerEntry(
            uid, c2, newId(), TxType.PAYMENT_RECEIVED, 30000L, PaymentMode.CASH,
            "", "Cash received at counter", null, now - 1800_000L, newId()
        )
        // Today's sample itemized bills (for Today's Profit & itemized breakdown)
        dao.executeBillAtomic(
            uid = uid,
            billId = newId(),
            billNumber = "KF-10101",
            customerId = c4,
            customerName = "Meera Joshi",
            lines = listOf(
                BillCartLine(p1, "Aashirvaad Shudh Atta 5kg", "ATT-5KG", 2, 28500L),
                BillCartLine(p2, "Fortune Sunlite Oil 1L", "OIL-1L", 1, 14500L)
            ),
            discountPaise = 0L,
            paidPaise = 71500L,
            creditPaise = 0L,
            paymentMode = PaymentMode.UPI,
            notes = "Today UPI counter bill",
            nowMillis = now - 900_000L,
            creditTxId = newId(),
            cashTxId = newId(),
            auditId = newId(),
            lineIds = listOf(newId(), newId())
        )
        dao.executeBillAtomic(
            uid = uid,
            billId = newId(),
            billNumber = "KF-10102",
            customerId = c1,
            customerName = "Ramesh Patel",
            lines = listOf(
                BillCartLine(p3, "Tata Tea Gold 500g", "TEA-500", 1, 31000L),
                BillCartLine(p5, "Amul Gold Milk 1L", "MLK-1L", 3, 6800L)
            ),
            discountPaise = 0L,
            paidPaise = 0L,
            creditPaise = 51400L,
            paymentMode = PaymentMode.KHATA,
            notes = "Today Due bill",
            nowMillis = now - 450_000L,
            creditTxId = newId(),
            cashTxId = newId(),
            auditId = newId(),
            lineIds = listOf(newId(), newId())
        )
        dao.insertAuditLog(
            AuditLogEntity(
                id = newId(), ownerUid = uid, action = "SAMPLE_DATA_LOADED",
                entityType = "SYSTEM", entityId = "seed",
                summary = "Loaded sample Kirana store customers, inventory, and Khata transactions",
                createdAtMillis = now, syncStatus = SyncStatus.PENDING.name
            )
        )
    }

    companion object {
        fun formatDirectBillMessage(
            shopName: String,
            bill: BillEntity,
            updatedDueBalancePaise: Long
        ): String {
            val shop = shopName.ifBlank { "KhataFlow Store" }
            val totalStr = MoneyUtils.formatInrExact(bill.totalPaise)
            val paidStr = MoneyUtils.formatInrExact(bill.paidPaise)
            val dueStr = MoneyUtils.formatInrExact(bill.creditPaise)
            val totalOutstandingStr = MoneyUtils.formatInrExact(updatedDueBalancePaise.coerceAtLeast(0L))

            return buildString {
                appendLine("Namaste ${bill.customerName},")
                if (bill.creditPaise > 0L && bill.paidPaise == 0L) {
                    appendLine("Bill ${bill.billNumber} from $shop:")
                    if (bill.itemsSummary.isNotBlank()) appendLine("Items: ${bill.itemsSummary}")
                    appendLine("Bill Due Amount: $dueStr (Pay Later)")
                    appendLine("Total Pending Due: $totalOutstandingStr")
                    append("Kindly settle via Cash or UPI. Thank you!")
                } else if (bill.creditPaise > 0L) {
                    appendLine("Bill ${bill.billNumber} from $shop:")
                    if (bill.itemsSummary.isNotBlank()) appendLine("Items: ${bill.itemsSummary}")
                    appendLine("Total: $totalStr | Paid: $paidStr | Due: $dueStr")
                    appendLine("Total Pending Due: $totalOutstandingStr")
                    append("Thank you!")
                } else {
                    val modeLabel = if (bill.paymentMode == PaymentMode.UPI.name) "Online / UPI" else "Cash"
                    appendLine("Thank you for shopping at $shop!")
                    appendLine("Bill ${bill.billNumber}: $totalStr PAID via $modeLabel.")
                    if (bill.itemsSummary.isNotBlank()) appendLine("Items: ${bill.itemsSummary}")
                    if (updatedDueBalancePaise > 0L) {
                        append("Remaining Due Balance: $totalOutstandingStr")
                    } else {
                        append("Due Balance: Settled (₹0.00)")
                    }
                }
            }
        }

        fun formatDirectPaymentMessage(
            shopName: String,
            customerName: String,
            paidPaise: Long,
            paymentMode: PaymentMode,
            remainingDuePaise: Long
        ): String {
            val shop = shopName.ifBlank { "KhataFlow Store" }
            val modeLabel = if (paymentMode == PaymentMode.UPI) "Online / UPI" else "Cash"
            val paidStr = MoneyUtils.formatInrExact(paidPaise)
            val dueStr = MoneyUtils.formatInrExact(remainingDuePaise.coerceAtLeast(0L))
            return buildString {
                appendLine("Namaste $customerName,")
                appendLine("Payment of $paidStr received via $modeLabel at $shop.")
                if (remainingDuePaise <= 0L) {
                    append("Your account is now Settled (Due: ₹0.00). Thank you!")
                } else {
                    append("Remaining Due Balance: $dueStr. Thank you!")
                }
            }
        }

        fun formatPaymentReminderText(
            shopName: String,
            customer: CustomerEntity,
            transactions: List<LedgerTransactionEntity> = emptyList(),
            includeItemized: Boolean = true,
            includePaymentNote: Boolean = true
        ): String {
            val shop = shopName.ifBlank { "our store" }
            val due = MoneyUtils.formatInrExact(customer.outstandingBalancePaise)
            val recentCredits = transactions
                .filter { it.txType == TxType.CREDIT_SALE.name }
                .sortedByDescending { it.createdAtMillis }
                .take(5)

            return buildString {
                appendLine("Namaste ${customer.fullName},")
                appendLine()
                appendLine("Gentle payment reminder from *$shop*:")
                appendLine("Total Outstanding Khata Balance: *$due*")
                appendLine("As on: ${IndianDateUtils.formatDate(System.currentTimeMillis())}")

                if (includeItemized && recentCredits.isNotEmpty()) {
                    appendLine()
                    appendLine("Recent Itemized Credit Entries:")
                    recentCredits.forEach { tx ->
                        val items = tx.itemsSummary.ifBlank { tx.notes.ifBlank { "Credit purchase" } }
                        appendLine("• ${IndianDateUtils.formatShortDate(tx.createdAtMillis)}: $items — ${MoneyUtils.formatInrExact(tx.amountPaise)}")
                    }
                }

                if (includePaymentNote) {
                    appendLine()
                    appendLine("Kindly settle at your convenience via Cash or UPI. Thank you!")
                }
            }
        }
    }
}
