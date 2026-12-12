package com.example.data.remote

import com.example.data.local.AuditLogEntity
import com.example.data.local.BillEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.LedgerTransactionEntity
import com.example.data.local.ProductEntity
import com.example.data.local.ShopProfileEntity
import com.example.data.local.SyncStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.cancellation.CancellationException

data class SyncPushResult(
    val syncedIds: List<String>,
    val failedIds: List<String>
)

data class CloudPullBundle(
    val shopProfile: ShopProfileEntity?,
    val customers: List<CustomerEntity>,
    val products: List<ProductEntity>,
    val transactions: List<LedgerTransactionEntity>,
    val bills: List<BillEntity>,
    val auditLogs: List<AuditLogEntity>
)

sealed interface ConflictOutcome<out T> {
    data object Pushed : ConflictOutcome<Nothing>
    data class RemoteWon<T>(val remoteEntity: T) : ConflictOutcome<T>
}

class FirestoreSyncService(
    private val db: FirebaseFirestore
) {
    private val auth = Firebase.auth

    private fun requireUserId(expectedUid: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before syncing.")
        check(uid == expectedUid) { "Signed-in user changed; refusing cross-user sync." }
        return uid
    }

    suspend fun pushShopProfile(uid: String, profile: ShopProfileEntity): Result<ConflictOutcome<ShopProfileEntity>> {
        val path = "users/$uid/shop_profiles/main"
        return try {
            val verifiedUid = requireUserId(uid)
            val docRef = db.collection("users").document(verifiedUid)
                .collection("shop_profiles").document("main")
            val remoteSnap = docRef.get().await()
            if (remoteSnap.exists()) {
                val remoteUpdatedMillis = remoteSnap.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
                if (remoteUpdatedMillis > profile.updatedAtMillis + 2000L) {
                    val resolved = ShopProfileEntity(
                        ownerUid = verifiedUid,
                        shopName = remoteSnap.getString("shopName") ?: profile.shopName,
                        ownerName = remoteSnap.getString("ownerName") ?: profile.ownerName,
                        mobile = remoteSnap.getString("mobile") ?: profile.mobile,
                        address = remoteSnap.getString("address") ?: profile.address,
                        gstNumber = profile.gstNumber,
                        lowStockThreshold = (remoteSnap.getLong("lowStockThreshold") ?: profile.lowStockThreshold.toLong()).toInt(),
                        currency = remoteSnap.getString("currency") ?: "INR",
                        createdAtMillis = profile.createdAtMillis,
                        updatedAtMillis = remoteUpdatedMillis,
                        syncStatus = SyncStatus.SYNCED.name
                    )
                    return Result.success(ConflictOutcome.RemoteWon(resolved))
                }
                docRef.update(
                    mapOf(
                        "shopName" to profile.shopName.take(80).ifBlank { "My Kirana Store" },
                        "ownerName" to profile.ownerName.take(60).ifBlank { "Owner" },
                        "mobile" to profile.mobile.take(20),
                        "address" to profile.address.take(200),
                        "lowStockThreshold" to profile.lowStockThreshold.coerceIn(0, 10000).toLong(),
                        "currency" to "INR",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to verifiedUid,
                        "shopName" to profile.shopName.take(80).ifBlank { "My Kirana Store" },
                        "ownerName" to profile.ownerName.take(60).ifBlank { "Owner" },
                        "mobile" to profile.mobile.take(20),
                        "address" to profile.address.take(200),
                        "lowStockThreshold" to profile.lowStockThreshold.coerceIn(0, 10000).toLong(),
                        "currency" to "INR",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(ConflictOutcome.Pushed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushCustomer(uid: String, customer: CustomerEntity): Result<ConflictOutcome<CustomerEntity>> {
        val path = "users/$uid/customers/${customer.id}"
        return try {
            val verifiedUid = requireUserId(uid)
            val docRef = db.collection("users").document(verifiedUid)
                .collection("customers").document(customer.id)
            val remoteSnap = docRef.get().await()
            if (remoteSnap.exists()) {
                val remoteUpdatedMillis = remoteSnap.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
                if (remoteUpdatedMillis > customer.updatedAtMillis + 2000L) {
                    val resolved = CustomerEntity(
                        id = remoteSnap.id,
                        ownerUid = verifiedUid,
                        fullName = remoteSnap.getString("fullName") ?: customer.fullName,
                        mobile = remoteSnap.getString("mobile") ?: customer.mobile,
                        address = remoteSnap.getString("address") ?: customer.address,
                        openingBalancePaise = remoteSnap.getLong("openingBalancePaise") ?: customer.openingBalancePaise,
                        totalCreditPaise = remoteSnap.getLong("totalCreditPaise") ?: customer.totalCreditPaise,
                        totalPaymentPaise = remoteSnap.getLong("totalPaymentPaise") ?: customer.totalPaymentPaise,
                        totalAdjustmentPaise = remoteSnap.getLong("totalAdjustmentPaise") ?: customer.totalAdjustmentPaise,
                        outstandingBalancePaise = remoteSnap.getLong("outstandingBalancePaise") ?: customer.outstandingBalancePaise,
                        notes = remoteSnap.getString("notes") ?: customer.notes,
                        archived = remoteSnap.getBoolean("archived") ?: customer.archived,
                        createdAtMillis = remoteSnap.getLong("createdAtMillis") ?: customer.createdAtMillis,
                        updatedAtMillis = remoteUpdatedMillis,
                        syncStatus = SyncStatus.SYNCED.name
                    )
                    return Result.success(ConflictOutcome.RemoteWon(resolved))
                }
                val updates = mutableMapOf<String, Any>(
                    "fullName" to customer.fullName.take(80),
                    "mobile" to customer.mobile.take(20),
                    "openingBalancePaise" to customer.openingBalancePaise.coerceAtLeast(0L),
                    "totalCreditPaise" to customer.totalCreditPaise.coerceAtLeast(0L),
                    "totalPaymentPaise" to customer.totalPaymentPaise.coerceAtLeast(0L),
                    "totalAdjustmentPaise" to customer.totalAdjustmentPaise.coerceAtLeast(0L),
                    "outstandingBalancePaise" to customer.outstandingBalancePaise.coerceAtLeast(0L),
                    "archived" to customer.archived,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (customer.address.isNotBlank()) updates["address"] = customer.address.take(200)
                if (customer.notes.isNotBlank()) updates["notes"] = customer.notes.take(300)
                docRef.update(updates).await()
            } else {
                val payload = mapOf(
                    "userId" to verifiedUid,
                    "fullName" to customer.fullName.take(80),
                    "mobile" to customer.mobile.take(20),
                    "address" to customer.address.take(200).ifBlank { null },
                    "openingBalancePaise" to customer.openingBalancePaise.coerceAtLeast(0L),
                    "totalCreditPaise" to customer.totalCreditPaise.coerceAtLeast(0L),
                    "totalPaymentPaise" to customer.totalPaymentPaise.coerceAtLeast(0L),
                    "totalAdjustmentPaise" to customer.totalAdjustmentPaise.coerceAtLeast(0L),
                    "outstandingBalancePaise" to customer.outstandingBalancePaise.coerceAtLeast(0L),
                    "notes" to customer.notes.take(300).ifBlank { null },
                    "archived" to customer.archived,
                    "createdAtMillis" to customer.createdAtMillis,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(ConflictOutcome.Pushed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushProduct(uid: String, product: ProductEntity): Result<ConflictOutcome<ProductEntity>> {
        val path = "users/$uid/products/${product.id}"
        return try {
            val verifiedUid = requireUserId(uid)
            val docRef = db.collection("users").document(verifiedUid)
                .collection("products").document(product.id)
            val remoteSnap = docRef.get().await()
            if (remoteSnap.exists()) {
                val remoteUpdatedMillis = remoteSnap.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
                if (remoteUpdatedMillis > product.updatedAtMillis + 2000L) {
                    val resolved = ProductEntity(
                        id = remoteSnap.id,
                        ownerUid = verifiedUid,
                        name = remoteSnap.getString("name") ?: product.name,
                        sku = remoteSnap.getString("sku") ?: product.sku,
                        category = remoteSnap.getString("category") ?: product.category,
                        unit = remoteSnap.getString("unit") ?: product.unit,
                        purchasePricePaise = remoteSnap.getLong("purchasePricePaise") ?: product.purchasePricePaise,
                        sellingPricePaise = remoteSnap.getLong("sellingPricePaise") ?: product.sellingPricePaise,
                        stockQty = (remoteSnap.getLong("stockQty") ?: product.stockQty.toLong()).toInt(),
                        lowStockThreshold = (remoteSnap.getLong("lowStockThreshold") ?: product.lowStockThreshold.toLong()).toInt(),
                        archived = remoteSnap.getBoolean("archived") ?: product.archived,
                        createdAtMillis = remoteSnap.getLong("createdAtMillis") ?: product.createdAtMillis,
                        updatedAtMillis = remoteUpdatedMillis,
                        syncStatus = SyncStatus.SYNCED.name
                    )
                    return Result.success(ConflictOutcome.RemoteWon(resolved))
                }
                docRef.update(
                    mapOf(
                        "name" to product.name.take(100),
                        "sku" to product.sku.take(40),
                        "category" to product.category.take(50),
                        "unit" to product.unit.take(20),
                        "purchasePricePaise" to product.purchasePricePaise.coerceAtLeast(0L),
                        "sellingPricePaise" to product.sellingPricePaise.coerceAtLeast(0L),
                        "stockQty" to product.stockQty.coerceAtLeast(0).toLong(),
                        "lowStockThreshold" to product.lowStockThreshold.coerceAtLeast(0).toLong(),
                        "archived" to product.archived,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to verifiedUid,
                        "name" to product.name.take(100),
                        "sku" to product.sku.take(40),
                        "category" to product.category.take(50),
                        "unit" to product.unit.take(20),
                        "purchasePricePaise" to product.purchasePricePaise.coerceAtLeast(0L),
                        "sellingPricePaise" to product.sellingPricePaise.coerceAtLeast(0L),
                        "stockQty" to product.stockQty.coerceAtLeast(0).toLong(),
                        "lowStockThreshold" to product.lowStockThreshold.coerceAtLeast(0).toLong(),
                        "archived" to product.archived,
                        "createdAtMillis" to product.createdAtMillis,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(ConflictOutcome.Pushed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun pushTransaction(uid: String, tx: LedgerTransactionEntity): Result<Unit> {
        val path = "users/$uid/transactions/${tx.id}"
        return try {
            val verifiedUid = requireUserId(uid)
            val docRef = db.collection("users").document(verifiedUid)
                .collection("transactions").document(tx.id)
            if (docRef.get().await().exists()) {
                return Result.success(Unit)
            }
            val payload = mapOf(
                "userId" to verifiedUid,
                "customerId" to tx.customerId?.takeIf { it.isNotBlank() },
                "customerName" to tx.customerName.take(80),
                "txType" to tx.txType,
                "amountPaise" to tx.amountPaise,
                "runningBalanceAfterPaise" to tx.runningBalanceAfterPaise,
                "paymentMode" to tx.paymentMode,
                "billId" to tx.billId?.takeIf { it.isNotBlank() },
                "itemsSummary" to tx.itemsSummary.take(400).ifBlank { null },
                "notes" to tx.notes.take(300).ifBlank { null },
                "createdAtMillis" to tx.createdAtMillis,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun pushBill(uid: String, bill: BillEntity): Result<Unit> {
        val path = "users/$uid/bills/${bill.id}"
        return try {
            val verifiedUid = requireUserId(uid)
            val docRef = db.collection("users").document(verifiedUid)
                .collection("bills").document(bill.id)
            if (docRef.get().await().exists()) {
                return Result.success(Unit)
            }
            val payload = mapOf(
                "userId" to verifiedUid,
                "billNumber" to bill.billNumber.take(40),
                "customerId" to bill.customerId?.takeIf { it.isNotBlank() },
                "customerName" to bill.customerName.take(80),
                "subtotalPaise" to bill.subtotalPaise,
                "discountPaise" to bill.discountPaise,
                "totalPaise" to bill.totalPaise,
                "paidPaise" to bill.paidPaise,
                "creditPaise" to bill.creditPaise,
                "paymentMode" to bill.paymentMode,
                "itemsSummary" to bill.itemsSummary.take(500).ifBlank { "Retail Bill" },
                "createdAtMillis" to bill.createdAtMillis,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun pushAuditLog(uid: String, log: AuditLogEntity): Result<Unit> {
        val path = "users/$uid/audit_logs/${log.id}"
        return try {
            val verifiedUid = requireUserId(uid)
            val docRef = db.collection("users").document(verifiedUid)
                .collection("audit_logs").document(log.id)
            if (docRef.get().await().exists()) {
                return Result.success(Unit)
            }
            docRef.set(
                mapOf(
                    "userId" to verifiedUid,
                    "action" to log.action.take(40),
                    "entityType" to log.entityType.take(40),
                    "entityId" to log.entityId.take(128),
                    "summary" to log.summary.take(400),
                    "createdAtMillis" to log.createdAtMillis,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun pullAll(uid: String): Result<CloudPullBundle> {
        val basePath = "users/$uid"
        return try {
            val verifiedUid = requireUserId(uid)
            val userRef = db.collection("users").document(verifiedUid)

            val shopDoc = userRef.collection("shop_profiles").document("main").get().await()
            val shopProfile = if (shopDoc.exists()) {
                val now = System.currentTimeMillis()
                ShopProfileEntity(
                    ownerUid = verifiedUid,
                    shopName = shopDoc.getString("shopName") ?: "My Kirana Store",
                    ownerName = shopDoc.getString("ownerName") ?: "Merchant",
                    mobile = shopDoc.getString("mobile") ?: "",
                    address = shopDoc.getString("address") ?: "",
                    lowStockThreshold = (shopDoc.getLong("lowStockThreshold") ?: 5L).toInt(),
                    currency = shopDoc.getString("currency") ?: "INR",
                    createdAtMillis = now,
                    updatedAtMillis = now,
                    syncStatus = SyncStatus.SYNCED.name
                )
            } else null

            val customers = userRef.collection("customers").get().await().documents.map { doc ->
                CustomerEntity(
                    id = doc.id,
                    ownerUid = verifiedUid,
                    fullName = doc.getString("fullName") ?: "Customer",
                    mobile = doc.getString("mobile") ?: "",
                    address = doc.getString("address") ?: "",
                    openingBalancePaise = doc.getLong("openingBalancePaise") ?: 0L,
                    totalCreditPaise = doc.getLong("totalCreditPaise") ?: 0L,
                    totalPaymentPaise = doc.getLong("totalPaymentPaise") ?: 0L,
                    totalAdjustmentPaise = doc.getLong("totalAdjustmentPaise") ?: 0L,
                    outstandingBalancePaise = doc.getLong("outstandingBalancePaise") ?: 0L,
                    notes = doc.getString("notes") ?: "",
                    archived = doc.getBoolean("archived") ?: false,
                    createdAtMillis = doc.getLong("createdAtMillis") ?: System.currentTimeMillis(),
                    updatedAtMillis = System.currentTimeMillis(),
                    syncStatus = SyncStatus.SYNCED.name
                )
            }

            val products = userRef.collection("products").get().await().documents.map { doc ->
                ProductEntity(
                    id = doc.id,
                    ownerUid = verifiedUid,
                    name = doc.getString("name") ?: "Product",
                    sku = doc.getString("sku") ?: "",
                    category = doc.getString("category") ?: "General",
                    unit = doc.getString("unit") ?: "pcs",
                    purchasePricePaise = doc.getLong("purchasePricePaise") ?: 0L,
                    sellingPricePaise = doc.getLong("sellingPricePaise") ?: 0L,
                    stockQty = (doc.getLong("stockQty") ?: 0L).toInt(),
                    lowStockThreshold = (doc.getLong("lowStockThreshold") ?: 5L).toInt(),
                    archived = doc.getBoolean("archived") ?: false,
                    createdAtMillis = doc.getLong("createdAtMillis") ?: System.currentTimeMillis(),
                    updatedAtMillis = System.currentTimeMillis(),
                    syncStatus = SyncStatus.SYNCED.name
                )
            }

            val transactions = userRef.collection("transactions").get().await().documents.map { doc ->
                LedgerTransactionEntity(
                    id = doc.id,
                    ownerUid = verifiedUid,
                    customerId = doc.getString("customerId"),
                    customerName = doc.getString("customerName") ?: "Walk-in Customer",
                    txType = doc.getString("txType") ?: "CREDIT_SALE",
                    amountPaise = doc.getLong("amountPaise") ?: 0L,
                    runningBalanceAfterPaise = doc.getLong("runningBalanceAfterPaise") ?: 0L,
                    paymentMode = doc.getString("paymentMode") ?: "KHATA",
                    billId = doc.getString("billId"),
                    itemsSummary = doc.getString("itemsSummary") ?: "",
                    notes = doc.getString("notes") ?: "",
                    createdAtMillis = doc.getLong("createdAtMillis") ?: System.currentTimeMillis(),
                    syncStatus = SyncStatus.SYNCED.name
                )
            }

            val bills = userRef.collection("bills").get().await().documents.map { doc ->
                BillEntity(
                    id = doc.id,
                    ownerUid = verifiedUid,
                    billNumber = doc.getString("billNumber") ?: doc.id.take(8),
                    customerId = doc.getString("customerId"),
                    customerName = doc.getString("customerName") ?: "Walk-in Customer",
                    subtotalPaise = doc.getLong("subtotalPaise") ?: 0L,
                    discountPaise = doc.getLong("discountPaise") ?: 0L,
                    totalPaise = doc.getLong("totalPaise") ?: 0L,
                    paidPaise = doc.getLong("paidPaise") ?: 0L,
                    creditPaise = doc.getLong("creditPaise") ?: 0L,
                    paymentMode = doc.getString("paymentMode") ?: "CASH",
                    itemsSummary = doc.getString("itemsSummary") ?: "",
                    createdAtMillis = doc.getLong("createdAtMillis") ?: System.currentTimeMillis(),
                    syncStatus = SyncStatus.SYNCED.name
                )
            }

            val auditLogs = userRef.collection("audit_logs").get().await().documents.map { doc ->
                AuditLogEntity(
                    id = doc.id,
                    ownerUid = verifiedUid,
                    action = doc.getString("action") ?: "ACTION",
                    entityType = doc.getString("entityType") ?: "SYSTEM",
                    entityId = doc.getString("entityId") ?: "",
                    summary = doc.getString("summary") ?: "",
                    createdAtMillis = doc.getLong("createdAtMillis") ?: System.currentTimeMillis(),
                    syncStatus = SyncStatus.SYNCED.name
                )
            }

            Result.success(
                CloudPullBundle(
                    shopProfile = shopProfile,
                    customers = customers,
                    products = products,
                    transactions = transactions,
                    bills = bills,
                    auditLogs = auditLogs
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, basePath)
            Result.failure(e)
        }
    }
}
