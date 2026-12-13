package com.example.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.R
import com.example.data.model.AuditLog
import com.example.data.model.Bill
import com.example.data.model.BillPaymentMode
import com.example.data.model.CartLineItem
import com.example.data.model.Customer
import com.example.data.model.LedgerTransaction
import com.example.data.model.PaymentMode
import com.example.data.model.Product
import com.example.data.model.ShopProfile
import com.example.data.model.TxType
import com.example.data.util.MoneyFormatter
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

object FirestoreProvider {
    @Volatile
    private var configured = false

    fun getInstance(context: Context): FirebaseFirestore {
        val db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
        if (!configured) {
            synchronized(this) {
                if (!configured) {
                    try {
                        db.firestoreSettings = firestoreSettings {
                            setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                        }
                    } catch (_: IllegalStateException) {
                        // Already started in this process; persistent cache is active by default
                    }
                    configured = true
                }
            }
        }
        return db
    }
}

class KhataRepository(
    private val db: FirebaseFirestore,
    private val appContext: Context,
    private val auth: FirebaseAuth = Firebase.auth
) {

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userRoot(uid: String) = db.collection("users").document(uid)

    private fun isNetworkConnected(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /**
     * Offline-first write completion:
     * - Local cache writes apply immediately and fire snapshot listeners synchronously.
     * - When online, awaits server confirmation (with short grace timeout) so permission or
     *   validation errors surface immediately as Result.failure.
     * - When offline, returns immediately after queuing in Firestore persistent cache while
     *   logging any delayed failures on reconnect.
     */
    private suspend fun <T> awaitOfflineFirst(
        task: Task<T>,
        operationType: OperationType,
        path: String
    ) {
        task.addOnFailureListener { error ->
            handleFirestoreError(error, operationType, path)
        }
        if (isNetworkConnected()) {
            withTimeoutOrNull(2500L) {
                task.await()
            }
        }
    }

    private fun <T> wrapListFlow(
        pathProvider: (String) -> String,
        flowFactory: (String) -> Flow<T>
    ): Flow<T> = flow {
        val uid = requireUserId()
        val path = pathProvider(uid)
        emitAll(
            flowFactory(uid).catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
        )
    }

    fun observeShopProfile(): Flow<ShopProfile?> = wrapListFlow(
        pathProvider = { uid -> "users/$uid/shop_profiles/default" },
        flowFactory = { uid ->
            userRoot(uid).collection("shop_profiles").document("default")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            ShopProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
        }
    )

    fun observeCustomers(): Flow<List<Customer>> = wrapListFlow(
        pathProvider = { uid -> "users/$uid/customers" },
        flowFactory = { uid ->
            userRoot(uid).collection("customers")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Customer::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.outstandingBalancePaise }
                }
        }
    )

    fun observeProducts(): Flow<List<Product>> = wrapListFlow(
        pathProvider = { uid -> "users/$uid/products" },
        flowFactory = { uid ->
            userRoot(uid).collection("products")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Product::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase() }
                }
        }
    )

    fun observeTransactions(): Flow<List<LedgerTransaction>> = wrapListFlow(
        pathProvider = { uid -> "users/$uid/transactions" },
        flowFactory = { uid ->
            userRoot(uid).collection("transactions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LedgerTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAtMillis }
                }
        }
    )

    fun observeBills(): Flow<List<Bill>> = wrapListFlow(
        pathProvider = { uid -> "users/$uid/bills" },
        flowFactory = { uid ->
            userRoot(uid).collection("bills")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Bill::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAtMillis }
                }
        }
    )

    fun observeAuditLogs(): Flow<List<AuditLog>> = wrapListFlow(
        pathProvider = { uid -> "users/$uid/audit_logs" },
        flowFactory = { uid ->
            userRoot(uid).collection("audit_logs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AuditLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAtMillis }
                }
        }
    )

    suspend fun saveShopProfile(
        shopName: String,
        ownerName: String,
        mobile: String,
        address: String,
        lowStockThreshold: Long,
        existingProfileExists: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/shop_profiles/default"
        return try {
            val uid = requireUserId()
            val cleanShop = shopName.trim().take(80)
            val cleanOwner = ownerName.trim().take(60)
            val cleanMobile = mobile.trim().take(20)
            val cleanAddress = address.trim().take(200)
            require(cleanShop.isNotEmpty()) { "Shop name is required." }
            require(cleanOwner.isNotEmpty()) { "Owner name is required." }
            require(lowStockThreshold in 0L..10000L) { "Threshold must be between 0 and 10,000." }

            val docRef = userRoot(uid).collection("shop_profiles").document("default")
            docPath = docRef.path

            val task = if (existingProfileExists) {
                docRef.update(
                    mapOf(
                        "shopName" to cleanShop,
                        "ownerName" to cleanOwner,
                        "mobile" to cleanMobile,
                        "address" to cleanAddress,
                        "lowStockThreshold" to lowStockThreshold,
                        "currency" to "INR",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "shopName" to cleanShop,
                        "ownerName" to cleanOwner,
                        "mobile" to cleanMobile,
                        "address" to cleanAddress,
                        "lowStockThreshold" to lowStockThreshold,
                        "currency" to "INR",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            awaitOfflineFirst(
                task,
                if (existingProfileExists) OperationType.UPDATE else OperationType.CREATE,
                docPath
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveCustomer(
        existingCustomer: Customer?,
        fullName: String,
        mobile: String,
        address: String,
        openingBalancePaise: Long,
        notes: String
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/customers"
        return try {
            val uid = requireUserId()
            val cleanName = fullName.trim().take(80)
            val cleanMobile = mobile.trim().take(20)
            val cleanAddress = address.trim().take(200)
            val cleanNotes = notes.trim().take(300)
            require(cleanName.isNotEmpty()) { "Customer name is required." }
            require(cleanMobile.isNotEmpty()) { "Mobile number is required." }
            require(openingBalancePaise in 0L..10_000_000_000L) { "Invalid opening balance." }

            val nowMillis = System.currentTimeMillis()
            val customerId = existingCustomer?.id?.takeIf { it.isNotBlank() } ?: "cust_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val docRef = userRoot(uid).collection("customers").document(customerId)
            docPath = docRef.path

            val batch = db.batch()
            if (existingCustomer == null) {
                val payload = mapOf(
                    "userId" to uid,
                    "fullName" to cleanName,
                    "mobile" to cleanMobile,
                    "address" to cleanAddress.ifEmpty { null },
                    "openingBalancePaise" to openingBalancePaise,
                    "totalCreditPaise" to 0L,
                    "totalPaymentPaise" to 0L,
                    "totalAdjustmentPaise" to 0L,
                    "outstandingBalancePaise" to openingBalancePaise,
                    "notes" to cleanNotes.ifEmpty { null },
                    "archived" to false,
                    "createdAtMillis" to nowMillis,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                batch.set(docRef, payload)
                appendAuditLog(
                    batch = batch,
                    uid = uid,
                    action = "CREATE_CUSTOMER",
                    entityType = "CUSTOMER",
                    entityId = customerId,
                    summary = "Added customer $cleanName ($cleanMobile)",
                    nowMillis = nowMillis
                )
            } else {
                val newOutstanding = MoneyFormatter.computeOutstandingBalancePaise(
                    openingPaise = openingBalancePaise,
                    creditPaise = existingCustomer.totalCreditPaise,
                    adjustmentPaise = existingCustomer.totalAdjustmentPaise,
                    paymentPaise = existingCustomer.totalPaymentPaise
                )
                batch.update(
                    docRef,
                    mapOf(
                        "fullName" to cleanName,
                        "mobile" to cleanMobile,
                        "address" to cleanAddress,
                        "openingBalancePaise" to openingBalancePaise,
                        "outstandingBalancePaise" to newOutstanding,
                        "notes" to cleanNotes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                appendAuditLog(
                    batch = batch,
                    uid = uid,
                    action = "UPDATE_CUSTOMER",
                    entityType = "CUSTOMER",
                    entityId = customerId,
                    summary = "Updated customer $cleanName",
                    nowMillis = nowMillis
                )
            }

            awaitOfflineFirst(batch.commit(), OperationType.WRITE, docPath)
            Result.success(customerId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun archiveCustomer(customer: Customer, archived: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/customers/${customer.id}"
        return try {
            val uid = requireUserId()
            require(customer.id.isNotBlank()) { "Invalid customer ID." }
            val docRef = userRoot(uid).collection("customers").document(customer.id)
            docPath = docRef.path
            val nowMillis = System.currentTimeMillis()
            val batch = db.batch()
            batch.update(
                docRef,
                mapOf(
                    "archived" to archived,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            appendAuditLog(
                batch = batch,
                uid = uid,
                action = if (archived) "ARCHIVE_CUSTOMER" else "RESTORE_CUSTOMER",
                entityType = "CUSTOMER",
                entityId = customer.id,
                summary = "${if (archived) "Archived" else "Restored"} ${customer.fullName}",
                nowMillis = nowMillis
            )
            awaitOfflineFirst(batch.commit(), OperationType.UPDATE, docPath)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordLedgerEntry(
        customer: Customer,
        txType: TxType,
        amountPaise: Long,
        paymentMode: PaymentMode,
        notes: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions"
        return try {
            val uid = requireUserId()
            require(customer.id.isNotBlank()) { "Customer is required." }
            require(amountPaise in 1L..10_000_000_000L) { "Amount must be greater than zero." }
            require(txType != TxType.CASH_SALE) { "Use billing for walk-in cash sales." }

            val nowMillis = System.currentTimeMillis()
            val newCredit = if (txType == TxType.CREDIT_SALE) {
                customer.totalCreditPaise + amountPaise
            } else {
                customer.totalCreditPaise
            }
            val newPayment = if (txType == TxType.PAYMENT_RECEIVED) {
                customer.totalPaymentPaise + amountPaise
            } else {
                customer.totalPaymentPaise
            }
            val newAdjustment = if (txType == TxType.CREDIT_ADJUSTMENT) {
                customer.totalAdjustmentPaise + amountPaise
            } else {
                customer.totalAdjustmentPaise
            }
            val newOutstanding = MoneyFormatter.computeOutstandingBalancePaise(
                openingPaise = customer.openingBalancePaise,
                creditPaise = newCredit,
                adjustmentPaise = newAdjustment,
                paymentPaise = newPayment
            )

            val txId = "tx_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val customerRef = userRoot(uid).collection("customers").document(customer.id)
            val txRef = userRoot(uid).collection("transactions").document(txId)
            docPath = txRef.path

            val cleanNotes = notes.trim().take(300)
            val txPayload = mapOf(
                "userId" to uid,
                "customerId" to customer.id,
                "customerName" to customer.fullName.take(80),
                "txType" to txType.name,
                "amountPaise" to amountPaise,
                "runningBalanceAfterPaise" to newOutstanding,
                "paymentMode" to paymentMode.name,
                "notes" to cleanNotes.ifEmpty { null },
                "createdAtMillis" to nowMillis,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            val batch = db.batch()
            batch.update(
                customerRef,
                mapOf(
                    "totalCreditPaise" to newCredit,
                    "totalPaymentPaise" to newPayment,
                    "totalAdjustmentPaise" to newAdjustment,
                    "outstandingBalancePaise" to newOutstanding,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(txRef, txPayload)
            appendAuditLog(
                batch = batch,
                uid = uid,
                action = txType.name,
                entityType = "TRANSACTION",
                entityId = txId,
                summary = "${txType.label} ${MoneyFormatter.formatInr(amountPaise)} for ${customer.fullName}",
                nowMillis = nowMillis
            )

            awaitOfflineFirst(batch.commit(), OperationType.WRITE, docPath)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveProduct(
        existingProduct: Product?,
        name: String,
        sku: String,
        category: String,
        unit: String,
        purchasePricePaise: Long,
        sellingPricePaise: Long,
        stockQty: Long,
        lowStockThreshold: Long
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(100)
            val cleanSku = sku.trim().ifEmpty { "SKU-${System.currentTimeMillis().toString().takeLast(6)}" }.take(40)
            val cleanCategory = category.trim().ifEmpty { "General" }.take(50)
            val cleanUnit = unit.trim().ifEmpty { "pcs" }.take(20)
            require(cleanName.isNotEmpty()) { "Product name is required." }
            require(purchasePricePaise in 0L..1_000_000_000L) { "Invalid purchase price." }
            require(sellingPricePaise in 0L..1_000_000_000L) { "Invalid selling price." }
            require(stockQty in 0L..10_000_000L) { "Invalid stock quantity." }
            require(lowStockThreshold in 0L..100_000L) { "Invalid low stock threshold." }

            val nowMillis = System.currentTimeMillis()
            val productId = existingProduct?.id?.takeIf { it.isNotBlank() }
                ?: "prod_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val docRef = userRoot(uid).collection("products").document(productId)
            docPath = docRef.path

            val batch = db.batch()
            if (existingProduct == null) {
                batch.set(
                    docRef,
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "sku" to cleanSku,
                        "category" to cleanCategory,
                        "unit" to cleanUnit,
                        "purchasePricePaise" to purchasePricePaise,
                        "sellingPricePaise" to sellingPricePaise,
                        "stockQty" to stockQty,
                        "lowStockThreshold" to lowStockThreshold,
                        "archived" to false,
                        "createdAtMillis" to nowMillis,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                appendAuditLog(
                    batch = batch,
                    uid = uid,
                    action = "CREATE_PRODUCT",
                    entityType = "PRODUCT",
                    entityId = productId,
                    summary = "Added product $cleanName ($stockQty $cleanUnit)",
                    nowMillis = nowMillis
                )
            } else {
                batch.update(
                    docRef,
                    mapOf(
                        "name" to cleanName,
                        "sku" to cleanSku,
                        "category" to cleanCategory,
                        "unit" to cleanUnit,
                        "purchasePricePaise" to purchasePricePaise,
                        "sellingPricePaise" to sellingPricePaise,
                        "stockQty" to stockQty,
                        "lowStockThreshold" to lowStockThreshold,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                appendAuditLog(
                    batch = batch,
                    uid = uid,
                    action = "UPDATE_PRODUCT",
                    entityType = "PRODUCT",
                    entityId = productId,
                    summary = "Updated product $cleanName (Stock: $stockQty $cleanUnit)",
                    nowMillis = nowMillis
                )
            }

            awaitOfflineFirst(batch.commit(), OperationType.WRITE, docPath)
            Result.success(productId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun adjustProductStock(product: Product, deltaQty: Long): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products/${product.id}"
        return try {
            val uid = requireUserId()
            require(product.id.isNotBlank()) { "Invalid product ID." }
            val nextQty = maxOf(0L, product.stockQty + deltaQty)
            val docRef = userRoot(uid).collection("products").document(product.id)
            docPath = docRef.path
            val nowMillis = System.currentTimeMillis()
            val batch = db.batch()
            batch.update(
                docRef,
                mapOf(
                    "stockQty" to nextQty,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            appendAuditLog(
                batch = batch,
                uid = uid,
                action = "STOCK_ADJUST",
                entityType = "PRODUCT",
                entityId = product.id,
                summary = "Adjusted ${product.name} stock: ${product.stockQty} -> $nextQty ${product.unit}",
                nowMillis = nowMillis
            )
            awaitOfflineFirst(batch.commit(), OperationType.UPDATE, docPath)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun archiveProduct(product: Product, archived: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products/${product.id}"
        return try {
            val uid = requireUserId()
            require(product.id.isNotBlank()) { "Invalid product ID." }
            val docRef = userRoot(uid).collection("products").document(product.id)
            docPath = docRef.path
            val batch = db.batch()
            batch.update(
                docRef,
                mapOf(
                    "archived" to archived,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            awaitOfflineFirst(batch.commit(), OperationType.UPDATE, docPath)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createBill(
        billNumber: String,
        customer: Customer?,
        walkInName: String,
        cartItems: List<CartLineItem>,
        catalogProducts: List<Product>,
        discountPaise: Long,
        paidPaise: Long,
        paymentMode: BillPaymentMode
    ): Result<Bill> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bills"
        return try {
            val uid = requireUserId()
            require(cartItems.isNotEmpty()) { "Add at least one item to the bill." }
            val subtotalPaise = cartItems.sumOf { it.lineTotalPaise }
            require(discountPaise in 0L..subtotalPaise) { "Discount cannot exceed subtotal." }
            val totalPaise = subtotalPaise - discountPaise
            require(totalPaise > 0L) { "Bill total must be greater than zero." }
            require(paidPaise in 0L..totalPaise) { "Paid amount must be between ₹0 and total." }
            val creditPaise = totalPaise - paidPaise
            if (creditPaise > 0L) {
                require(customer != null) { "Select a Khata customer for credit balance." }
            }

            val resolvedCustomerName = (customer?.fullName ?: walkInName.trim().ifEmpty { "Walk-in Customer" }).take(80)
            val summaryText = cartItems.joinToString(", ") {
                "${it.name} x${it.quantity}"
            }.take(500)
            val cleanBillNum = billNumber.trim().take(40)
            require(cleanBillNum.isNotEmpty()) { "Bill number is required." }

            val nowMillis = System.currentTimeMillis()
            val billId = "bill_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val billRef = userRoot(uid).collection("bills").document(billId)
            docPath = billRef.path

            val batch = db.batch()
            val billPayload = mapOf(
                "userId" to uid,
                "billNumber" to cleanBillNum,
                "customerId" to customer?.id?.takeIf { it.isNotBlank() },
                "customerName" to resolvedCustomerName,
                "subtotalPaise" to subtotalPaise,
                "discountPaise" to discountPaise,
                "totalPaise" to totalPaise,
                "paidPaise" to paidPaise,
                "creditPaise" to creditPaise,
                "paymentMode" to paymentMode.name,
                "itemsSummary" to summaryText,
                "createdAtMillis" to nowMillis,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            batch.set(billRef, billPayload)

            // Validate and decrement stock for catalog items
            val productMap = catalogProducts.associateBy { it.id }
            val requestedByProduct = cartItems
                .filter { !it.productId.isNullOrBlank() }
                .groupBy { it.productId!! }
            requestedByProduct.forEach { (prodId, lines) ->
                val prod = productMap[prodId]
                val totalRequested = lines.sumOf { it.quantity }
                val availableStock = prod?.stockQty ?: lines.firstNotNullOfOrNull { it.maxAvailableStock }
                if (availableStock != null && totalRequested > availableStock) {
                    val itemName = prod?.name ?: lines.first().name
                    val itemUnit = prod?.unit ?: lines.first().unit
                    throw IllegalArgumentException(
                        if (availableStock <= 0L) {
                            "$itemName is out of stock (0 available)."
                        } else {
                            "Cannot bill $totalRequested $itemUnit of $itemName; only $availableStock available in stock."
                        }
                    )
                }
                if (prod != null) {
                    val nextQty = maxOf(0L, prod.stockQty - totalRequested)
                    batch.update(
                        userRoot(uid).collection("products").document(prodId),
                        mapOf(
                            "stockQty" to nextQty,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            var runningBalance = customer?.outstandingBalancePaise ?: 0L

            // Record Khata credit transaction if creditPaise > 0
            if (creditPaise > 0L && customer != null) {
                val newCredit = customer.totalCreditPaise + creditPaise
                runningBalance = MoneyFormatter.computeOutstandingBalancePaise(
                    openingPaise = customer.openingBalancePaise,
                    creditPaise = newCredit,
                    adjustmentPaise = customer.totalAdjustmentPaise,
                    paymentPaise = customer.totalPaymentPaise
                )
                batch.update(
                    userRoot(uid).collection("customers").document(customer.id),
                    mapOf(
                        "totalCreditPaise" to newCredit,
                        "outstandingBalancePaise" to runningBalance,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val creditTxId = "tx_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                val creditTxPayload = mapOf(
                    "userId" to uid,
                    "customerId" to customer.id,
                    "customerName" to resolvedCustomerName,
                    "txType" to TxType.CREDIT_SALE.name,
                    "amountPaise" to creditPaise,
                    "runningBalanceAfterPaise" to runningBalance,
                    "paymentMode" to PaymentMode.KHATA.name,
                    "billId" to billId,
                    "itemsSummary" to summaryText.take(400),
                    "notes" to "Bill $cleanBillNum",
                    "createdAtMillis" to nowMillis,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                batch.set(userRoot(uid).collection("transactions").document(creditTxId), creditTxPayload)
            }

            // Record Cash/UPI sale transaction if paidPaise > 0
            if (paidPaise > 0L) {
                val cashTxId = "tx_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                val cashMode = when (paymentMode) {
                    BillPaymentMode.UPI -> PaymentMode.UPI
                    else -> PaymentMode.CASH
                }
                val cashTxPayload = mapOf(
                    "userId" to uid,
                    "customerId" to customer?.id?.takeIf { it.isNotBlank() },
                    "customerName" to resolvedCustomerName,
                    "txType" to TxType.CASH_SALE.name,
                    "amountPaise" to paidPaise,
                    "runningBalanceAfterPaise" to runningBalance,
                    "paymentMode" to cashMode.name,
                    "billId" to billId,
                    "itemsSummary" to summaryText.take(400),
                    "notes" to "Bill $cleanBillNum",
                    "createdAtMillis" to nowMillis + 1L,
                    "createdAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                batch.set(userRoot(uid).collection("transactions").document(cashTxId), cashTxPayload)
            }

            appendAuditLog(
                batch = batch,
                uid = uid,
                action = "CREATE_BILL",
                entityType = "BILL",
                entityId = billId,
                summary = "Bill $cleanBillNum (${MoneyFormatter.formatInr(totalPaise)}) for $resolvedCustomerName",
                nowMillis = nowMillis
            )

            awaitOfflineFirst(batch.commit(), OperationType.WRITE, docPath)
            Result.success(
                Bill(
                    id = billId,
                    userId = uid,
                    billNumber = cleanBillNum,
                    customerId = customer?.id,
                    customerName = resolvedCustomerName,
                    subtotalPaise = subtotalPaise,
                    discountPaise = discountPaise,
                    totalPaise = totalPaise,
                    paidPaise = paidPaise,
                    creditPaise = creditPaise,
                    paymentMode = paymentMode.name,
                    itemsSummary = summaryText,
                    createdAtMillis = nowMillis
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun appendAuditLog(
        batch: com.google.firebase.firestore.WriteBatch,
        uid: String,
        action: String,
        entityType: String,
        entityId: String,
        summary: String,
        nowMillis: Long
    ) {
        val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val logRef = userRoot(uid).collection("audit_logs").document(logId)
        batch.set(
            logRef,
            mapOf(
                "userId" to uid,
                "action" to action.take(40),
                "entityType" to entityType.take(40),
                "entityId" to entityId.take(128),
                "summary" to summary.take(400),
                "createdAtMillis" to nowMillis,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
    }
}
