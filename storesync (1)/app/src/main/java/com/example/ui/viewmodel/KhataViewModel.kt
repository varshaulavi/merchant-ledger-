package com.example.ui.viewmodel

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import com.example.data.remote.KhataRepository
import com.example.data.util.MoneyFormatter
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class KhataDashboardData(
    val shopProfile: ShopProfile? = null,
    val customers: List<Customer> = emptyList(),
    val products: List<Product> = emptyList(),
    val transactions: List<LedgerTransaction> = emptyList(),
    val bills: List<Bill> = emptyList(),
    val auditLogs: List<AuditLog> = emptyList()
) {
    val activeCustomers: List<Customer>
        get() = customers.filter { !it.archived }

    val activeProducts: List<Product>
        get() = products.filter { !it.archived }

    val totalReceivablePaise: Long
        get() = activeCustomers.sumOf { it.outstandingBalancePaise }

    val lowStockProducts: List<Product>
        get() = activeProducts.filter { it.isLowStock }

    val dueCustomersCount: Int
        get() = activeCustomers.count { it.outstandingBalancePaise > 0L }

    val todayStartMillis: Long
        get() {
            val cal = Calendar.getInstance()
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }

    val todayCashSalesPaise: Long
        get() = transactions
            .filter { it.createdAtMillis >= todayStartMillis && it.txTypeEnum == TxType.CASH_SALE }
            .sumOf { it.amountPaise }

    val todayCreditSalesPaise: Long
        get() = transactions
            .filter { it.createdAtMillis >= todayStartMillis && it.txTypeEnum == TxType.CREDIT_SALE }
            .sumOf { it.amountPaise }

    val todayCollectionsPaise: Long
        get() = transactions
            .filter { it.createdAtMillis >= todayStartMillis && it.txTypeEnum == TxType.PAYMENT_RECEIVED }
            .sumOf { it.amountPaise }

    val inventoryRetailValuePaise: Long
        get() = activeProducts.sumOf { it.sellingPricePaise * it.stockQty }

    val inventoryCostValuePaise: Long
        get() = activeProducts.sumOf { it.purchasePricePaise * it.stockQty }
}

data class BillingCartState(
    val items: List<CartLineItem> = emptyList(),
    val selectedCustomerId: String? = null,
    val walkInName: String = "",
    val discountInput: String = "",
    val paymentMode: BillPaymentMode = BillPaymentMode.CASH,
    val partialPaidInput: String = "",
    val isSubmitting: Boolean = false,
    val lastGeneratedBill: Bill? = null
) {
    val subtotalPaise: Long
        get() = items.sumOf { it.lineTotalPaise }

    val discountPaise: Long
        get() = (MoneyFormatter.parseRupeesToPaise(discountInput) ?: 0L).coerceIn(0L, subtotalPaise)

    val totalPaise: Long
        get() = maxOf(0L, subtotalPaise - discountPaise)
}

class KhataViewModel(
    private val repository: KhataRepository,
    val currentUserId: String,
    appContext: Context
) : ViewModel() {

    private companion object {
        const val TAG = "KhataViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }

    val isOnline: StateFlow<Boolean> = observeNetworkConnectivity(appContext.applicationContext)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = true
        )

    private val profileAndCatalogFlow = combine(
        repository.observeShopProfile(),
        repository.observeCustomers(),
        repository.observeProducts()
    ) { profile, customers, products ->
        Triple(profile, customers, products)
    }

    private val ledgerAndBillsFlow = combine(
        repository.observeTransactions(),
        repository.observeBills(),
        repository.observeAuditLogs()
    ) { transactions, bills, logs ->
        Triple(transactions, bills, logs)
    }

    val dashboardState: StateFlow<UiState<KhataDashboardData>> = combine(
        profileAndCatalogFlow,
        ledgerAndBillsFlow
    ) { (profile, customers, products), (transactions, bills, logs) ->
        UiState.Success(
            KhataDashboardData(
                shopProfile = profile,
                customers = customers,
                products = products,
                transactions = transactions,
                bills = bills,
                auditLogs = logs
            )
        ) as UiState<KhataDashboardData>
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing StoreSync streams", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to sync shop ledger."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _cartState = MutableStateFlow(BillingCartState())
    val cartState: StateFlow<BillingCartState> = _cartState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun saveShopProfile(
        shopName: String,
        ownerName: String,
        mobile: String,
        address: String,
        lowStockThreshold: Long,
        existingProfileExists: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveShopProfile(
                shopName = shopName,
                ownerName = ownerName,
                mobile = mobile,
                address = address,
                lowStockThreshold = lowStockThreshold,
                existingProfileExists = existingProfileExists
            )
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _snackbarMessage.value = "Shop profile saved."
                    onSuccess()
                },
                onFailure = { e ->
                    _snackbarMessage.value = e.localizedMessage ?: "Could not save shop profile."
                }
            )
        }
    }

    fun saveCustomer(
        existingCustomer: Customer?,
        fullName: String,
        mobile: String,
        address: String,
        openingBalancePaise: Long,
        notes: String,
        onSuccess: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveCustomer(
                existingCustomer = existingCustomer,
                fullName = fullName,
                mobile = mobile,
                address = address,
                openingBalancePaise = openingBalancePaise,
                notes = notes
            )
            _isSaving.value = false
            result.fold(
                onSuccess = { id ->
                    _snackbarMessage.value = if (existingCustomer == null) {
                        "Customer $fullName added to Khata."
                    } else {
                        "Customer $fullName updated."
                    }
                    onSuccess(id)
                },
                onFailure = { e ->
                    _snackbarMessage.value = e.localizedMessage ?: "Failed to save customer."
                }
            )
        }
    }

    fun archiveCustomer(customer: Customer, archived: Boolean) {
        viewModelScope.launch {
            val result = repository.archiveCustomer(customer, archived)
            result.fold(
                onSuccess = {
                    _snackbarMessage.value = if (archived) {
                        "${customer.fullName} archived."
                    } else {
                        "${customer.fullName} restored."
                    }
                },
                onFailure = { e ->
                    _snackbarMessage.value = e.localizedMessage ?: "Action failed."
                }
            )
        }
    }

    fun recordLedgerEntry(
        customer: Customer,
        txType: TxType,
        amountPaise: Long,
        paymentMode: PaymentMode,
        notes: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.recordLedgerEntry(
                customer = customer,
                txType = txType,
                amountPaise = amountPaise,
                paymentMode = paymentMode,
                notes = notes
            )
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _snackbarMessage.value = "${txType.label} of ${MoneyFormatter.formatInr(amountPaise)} recorded."
                    onSuccess()
                },
                onFailure = { e ->
                    _snackbarMessage.value = e.localizedMessage ?: "Could not record entry."
                }
            )
        }
    }

    fun saveProduct(
        existingProduct: Product?,
        name: String,
        sku: String,
        category: String,
        unit: String,
        purchasePricePaise: Long,
        sellingPricePaise: Long,
        stockQty: Long,
        lowStockThreshold: Long,
        onSuccess: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveProduct(
                existingProduct = existingProduct,
                name = name,
                sku = sku,
                category = category,
                unit = unit,
                purchasePricePaise = purchasePricePaise,
                sellingPricePaise = sellingPricePaise,
                stockQty = stockQty,
                lowStockThreshold = lowStockThreshold
            )
            _isSaving.value = false
            result.fold(
                onSuccess = { productId ->
                    _snackbarMessage.value = if (existingProduct == null) {
                        "$name added to inventory."
                    } else {
                        "$name updated."
                    }
                    onSuccess(productId)
                },
                onFailure = { e ->
                    _snackbarMessage.value = e.localizedMessage ?: "Could not save product."
                }
            )
        }
    }

    fun saveProductAndAssignToCustomers(
        existingProduct: Product?,
        name: String,
        sku: String,
        category: String,
        unit: String,
        purchasePricePaise: Long,
        sellingPricePaise: Long,
        stockQty: Long,
        lowStockThreshold: Long,
        selectedCustomers: List<Customer>,
        qtyPerCustomer: Long,
        billPaymentMode: BillPaymentMode,
        existingBillsCount: Int,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val totalAssigned = selectedCustomers.size.toLong() * qtyPerCustomer
            if (selectedCustomers.isNotEmpty() && totalAssigned > stockQty) {
                _snackbarMessage.value = "Total assigned quantity ($totalAssigned) exceeds available stock ($stockQty)."
                return@launch
            }
            _isSaving.value = true
            val saveResult = repository.saveProduct(
                existingProduct = existingProduct,
                name = name,
                sku = sku,
                category = category,
                unit = unit,
                purchasePricePaise = purchasePricePaise,
                sellingPricePaise = sellingPricePaise,
                stockQty = stockQty,
                lowStockThreshold = lowStockThreshold
            )
            saveResult.fold(
                onSuccess = { productId ->
                    if (selectedCustomers.isEmpty() || qtyPerCustomer <= 0L || sellingPricePaise <= 0L) {
                        _isSaving.value = false
                        _snackbarMessage.value = if (existingProduct == null) {
                            "$name added to inventory."
                        } else {
                            "$name updated."
                        }
                        onSuccess()
                        return@fold
                    }

                    val savedProd = Product(
                        id = productId,
                        userId = currentUserId,
                        name = name.trim(),
                        sku = sku.trim(),
                        category = category.trim(),
                        unit = unit.trim(),
                        purchasePricePaise = purchasePricePaise,
                        sellingPricePaise = sellingPricePaise,
                        stockQty = stockQty,
                        lowStockThreshold = lowStockThreshold
                    )
                    var remainingStock = stockQty
                    var billedCount = 0
                    var lastError: String? = null
                    selectedCustomers.forEachIndexed { index, customer ->
                        val lineItem = CartLineItem(
                            lineId = UUID.randomUUID().toString(),
                            productId = productId,
                            name = savedProd.name,
                            unit = savedProd.unit.ifBlank { "pcs" },
                            unitPricePaise = sellingPricePaise,
                            quantity = qtyPerCustomer,
                            maxAvailableStock = remainingStock
                        )
                        val totalPaise = lineItem.lineTotalPaise
                        val paidPaise = if (billPaymentMode == BillPaymentMode.KHATA) 0L else totalPaise
                        val billResult = repository.createBill(
                            billNumber = "INV-${1001 + existingBillsCount + index}",
                            customer = customer,
                            walkInName = customer.fullName,
                            cartItems = listOf(lineItem),
                            catalogProducts = listOf(savedProd.copy(stockQty = remainingStock)),
                            discountPaise = 0L,
                            paidPaise = paidPaise,
                            paymentMode = billPaymentMode
                        )
                        billResult.fold(
                            onSuccess = {
                                billedCount++
                                remainingStock = maxOf(0L, remainingStock - qtyPerCustomer)
                            },
                            onFailure = { e ->
                                lastError = e.localizedMessage
                            }
                        )
                    }
                    _isSaving.value = false
                    _snackbarMessage.value = if (lastError != null && billedCount == 0) {
                        lastError
                    } else if (billedCount > 0) {
                        "$name saved & billed to $billedCount customer(s)."
                    } else {
                        "$name saved."
                    }
                    onSuccess()
                },
                onFailure = { e ->
                    _isSaving.value = false
                    _snackbarMessage.value = e.localizedMessage ?: "Could not save product."
                }
            )
        }
    }

    fun billSingleProductToCustomer(
        product: Product,
        customer: Customer,
        quantity: Long,
        paymentMode: BillPaymentMode,
        existingBillsCount: Int,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            if (product.stockQty <= 0L) {
                _snackbarMessage.value = "${product.name} is out of stock (0 available)."
                return@launch
            }
            if (quantity > product.stockQty) {
                _snackbarMessage.value = "Only ${product.stockQty} ${product.unit} of ${product.name} available in stock."
                return@launch
            }
            _isSaving.value = true
            val lineItem = CartLineItem(
                lineId = UUID.randomUUID().toString(),
                productId = product.id,
                name = product.name,
                unit = product.unit.ifBlank { "pcs" },
                unitPricePaise = product.sellingPricePaise,
                quantity = quantity,
                maxAvailableStock = product.stockQty
            )
            val totalPaise = lineItem.lineTotalPaise
            val paidPaise = if (paymentMode == BillPaymentMode.KHATA) 0L else totalPaise
            val result = repository.createBill(
                billNumber = "INV-${1001 + existingBillsCount}",
                customer = customer,
                walkInName = customer.fullName,
                cartItems = listOf(lineItem),
                catalogProducts = listOf(product),
                discountPaise = 0L,
                paidPaise = paidPaise,
                paymentMode = paymentMode
            )
            _isSaving.value = false
            result.fold(
                onSuccess = { bill ->
                    _snackbarMessage.value = "${product.name} x$quantity added to ${customer.fullName} (${bill.billNumber})."
                    onSuccess()
                },
                onFailure = { e ->
                    _snackbarMessage.value = e.localizedMessage ?: "Could not bill item."
                }
            )
        }
    }

    fun adjustProductStock(product: Product, delta: Long) {
        viewModelScope.launch {
            val result = repository.adjustProductStock(product, delta)
            result.onFailure { e ->
                _snackbarMessage.value = e.localizedMessage ?: "Could not update stock."
            }
        }
    }

    fun archiveProduct(product: Product, archived: Boolean) {
        viewModelScope.launch {
            val result = repository.archiveProduct(product, archived)
            result.fold(
                onSuccess = {
                    _snackbarMessage.value = if (archived) "${product.name} archived." else "${product.name} restored."
                },
                onFailure = { e ->
                    _snackbarMessage.value = e.localizedMessage ?: "Failed to update product."
                }
            )
        }
    }

    // --- POS Billing Cart Operations ---

    fun addProductToCart(product: Product) {
        if (product.stockQty <= 0L) {
            _snackbarMessage.value = "${product.name} is out of stock (0 available)."
            return
        }
        var exceededStock = false
        _cartState.update { state ->
            val existing = state.items.firstOrNull { it.productId == product.id }
            if (existing != null && existing.quantity >= product.stockQty) {
                exceededStock = true
                state
            } else {
                val updatedItems = if (existing != null) {
                    state.items.map {
                        if (it.lineId == existing.lineId) {
                            it.copy(
                                quantity = it.quantity + 1L,
                                maxAvailableStock = product.stockQty
                            )
                        } else it
                    }
                } else {
                    state.items + CartLineItem(
                        lineId = UUID.randomUUID().toString(),
                        productId = product.id,
                        name = product.name,
                        unit = product.unit,
                        unitPricePaise = product.sellingPricePaise,
                        quantity = 1L,
                        maxAvailableStock = product.stockQty
                    )
                }
                state.copy(items = updatedItems)
            }
        }
        if (exceededStock) {
            _snackbarMessage.value = "Only ${product.stockQty} ${product.unit} of ${product.name} available in stock."
        }
    }

    fun addCustomItemToCart(name: String, unitPricePaise: Long, quantity: Long) {
        if (name.isBlank() || unitPricePaise <= 0L || quantity <= 0L) return
        _cartState.update { state ->
            state.copy(
                items = state.items + CartLineItem(
                    lineId = UUID.randomUUID().toString(),
                    productId = null,
                    name = name.trim(),
                    unit = "item",
                    unitPricePaise = unitPricePaise,
                    quantity = quantity,
                    maxAvailableStock = null
                )
            )
        }
    }

    fun updateCartItemQty(lineId: String, newQty: Long) {
        var cappedItem: CartLineItem? = null
        _cartState.update { state ->
            val updated = if (newQty <= 0L) {
                state.items.filterNot { it.lineId == lineId }
            } else {
                state.items.map { line ->
                    if (line.lineId == lineId) {
                        val maxStock = line.maxAvailableStock
                        if (maxStock != null && newQty > maxStock) {
                            cappedItem = line
                            line.copy(quantity = maxStock)
                        } else {
                            line.copy(quantity = newQty)
                        }
                    } else line
                }
            }
            state.copy(items = updated)
        }
        cappedItem?.let { line ->
            val maxStock = line.maxAvailableStock ?: return@let
            _snackbarMessage.value = if (maxStock <= 0L) {
                "${line.name} is out of stock (0 available)."
            } else {
                "Only $maxStock ${line.unit} of ${line.name} available in stock."
            }
        }
    }

    fun setBillingCustomer(customerId: String?) {
        _cartState.update { it.copy(selectedCustomerId = customerId) }
    }

    fun setWalkInName(name: String) {
        _cartState.update { it.copy(walkInName = name) }
    }

    fun setBillingDiscount(input: String) {
        _cartState.update { it.copy(discountInput = input) }
    }

    fun setBillingPaymentMode(mode: BillPaymentMode) {
        _cartState.update { it.copy(paymentMode = mode) }
    }

    fun setPartialPaidInput(input: String) {
        _cartState.update { it.copy(partialPaidInput = input) }
    }

    fun clearLastGeneratedBill() {
        _cartState.update { it.copy(lastGeneratedBill = null) }
    }

    fun clearCart() {
        _cartState.value = BillingCartState()
    }

    fun submitBill(customers: List<Customer>, products: List<Product>, existingBillsCount: Int) {
        val state = _cartState.value
        if (state.items.isEmpty()) {
            _snackbarMessage.value = "Add at least one item to generate a bill."
            return
        }
        val productMap = products.associateBy { it.id }
        for (line in state.items) {
            val prodId = line.productId
            if (!prodId.isNullOrBlank()) {
                val liveStock = productMap[prodId]?.stockQty ?: line.maxAvailableStock
                if (liveStock != null && line.quantity > liveStock) {
                    _snackbarMessage.value = if (liveStock <= 0L) {
                        "${line.name} is out of stock (0 available)."
                    } else {
                        "Only $liveStock ${line.unit} of ${line.name} available in stock."
                    }
                    return
                }
            }
        }
        val totalPaise = state.totalPaise
        if (totalPaise <= 0L) {
            _snackbarMessage.value = "Bill total must be greater than ₹0."
            return
        }
        val selectedCustomer = customers.firstOrNull { it.id == state.selectedCustomerId }
        val paidPaise = when (state.paymentMode) {
            BillPaymentMode.CASH, BillPaymentMode.UPI -> totalPaise
            BillPaymentMode.KHATA -> 0L
            BillPaymentMode.PARTIAL -> {
                val parsed = MoneyFormatter.parseRupeesToPaise(state.partialPaidInput) ?: 0L
                parsed.coerceIn(0L, totalPaise)
            }
        }
        val creditPaise = totalPaise - paidPaise
        if (creditPaise > 0L && selectedCustomer == null) {
            _snackbarMessage.value = "Select a Khata customer for unpaid balance."
            return
        }

        val invoiceNum = "INV-${1001 + existingBillsCount}"
        viewModelScope.launch {
            _cartState.update { it.copy(isSubmitting = true) }
            val result = repository.createBill(
                billNumber = invoiceNum,
                customer = selectedCustomer,
                walkInName = state.walkInName,
                cartItems = state.items,
                catalogProducts = products,
                discountPaise = state.discountPaise,
                paidPaise = paidPaise,
                paymentMode = state.paymentMode
            )
            result.fold(
                onSuccess = { createdBill ->
                    _cartState.value = BillingCartState(lastGeneratedBill = createdBill)
                    _snackbarMessage.value = "Bill ${createdBill.billNumber} saved."
                },
                onFailure = { e ->
                    _cartState.update { it.copy(isSubmitting = false) }
                    _snackbarMessage.value = e.localizedMessage ?: "Failed to create bill."
                }
            )
        }
    }

    private fun observeNetworkConnectivity(context: Context): Flow<Boolean> = callbackFlow {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            trySend(true)
            close()
            return@callbackFlow
        }

        fun checkCurrent(): Boolean {
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }

        trySend(checkCurrent())

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(true)
            }

            override fun onLost(network: Network) {
                trySend(checkCurrent())
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                trySend(networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
            }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        cm.registerNetworkCallback(request, callback)
        awaitClose { cm.unregisterNetworkCallback(callback) }
    }
}
