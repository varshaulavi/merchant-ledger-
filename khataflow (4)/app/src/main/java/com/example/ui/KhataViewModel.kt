package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AuditLogEntity
import com.example.data.local.BillCartLine
import com.example.data.local.BillEntity
import com.example.data.local.BillItemEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.LedgerTransactionEntity
import com.example.data.local.PaymentMode
import com.example.data.local.ProductEntity
import com.example.data.local.ShopProfileEntity
import com.example.data.local.TxType
import com.example.data.repository.KhataRepository
import com.example.util.ConnectivityMonitor
import com.example.util.IndianDateUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DailyChartPoint(
    val label: String,
    val cashPaise: Long,
    val creditPaise: Long
)

data class MonthlyChartPoint(
    val label: String,
    val creditIssuedPaise: Long,
    val cashCollectedPaise: Long
)

data class BillItemProfitDetail(
    val productName: String,
    val quantity: Int,
    val unitSellingPaise: Long,
    val unitCostPaise: Long,
    val lineTotalPaise: Long,
    val lineProfitPaise: Long
)

data class BillWithProfit(
    val bill: BillEntity,
    val items: List<BillItemProfitDetail>,
    val profitPaise: Long
)

data class KhataUiState(
    val isLoading: Boolean = true,
    val currentUserId: String = "",
    val shopProfile: ShopProfileEntity? = null,
    val activeCustomers: List<CustomerEntity> = emptyList(),
    val allCustomers: List<CustomerEntity> = emptyList(),
    val products: List<ProductEntity> = emptyList(),
    val transactions: List<LedgerTransactionEntity> = emptyList(),
    val bills: List<BillEntity> = emptyList(),
    val billsWithProfit: List<BillWithProfit> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList(),
    val pendingSyncCount: Int = 0,
    val isOnline: Boolean = true,
    val isSyncing: Boolean = false,
    val lastSyncSummary: String? = null,
    val snackbarMessage: String? = null,
    // Derived Dashboard & Analytics KPIs
    val todaysSalesPaise: Long = 0L,
    val todaysProfitPaise: Long = 0L,
    val todaysBillsTotalPaise: Long = 0L,
    val todaysBillsWithProfit: List<BillWithProfit> = emptyList(),
    val todaysTransactions: List<LedgerTransactionEntity> = emptyList(),
    val todaysCashReceivedPaise: Long = 0L,
    val todaysCreditSalesPaise: Long = 0L,
    val totalOutstandingPaise: Long = 0L,
    val dueCustomersCount: Int = 0,
    val lowStockProducts: List<ProductEntity> = emptyList(),
    val topDebtors: List<CustomerEntity> = emptyList(),
    val dailySales7Days: List<DailyChartPoint> = emptyList(),
    val monthlyCashflow6Months: List<MonthlyChartPoint> = emptyList(),
    val inventoryCostValuePaise: Long = 0L,
    val inventoryRetailValuePaise: Long = 0L
)

class KhataViewModel(
    private val repository: KhataRepository,
    private val connectivityMonitor: ConnectivityMonitor,
    private val currentUserId: String,
    private val defaultOwnerName: String
) : ViewModel() {

    private val isSyncingFlow = MutableStateFlow(false)
    private val lastSyncSummaryFlow = MutableStateFlow<String?>(null)
    private val snackbarFlow = MutableStateFlow<String?>(null)

    private val _customerDueFilterOnly = MutableStateFlow(false)
    val customerDueFilterOnly: StateFlow<Boolean> = _customerDueFilterOnly

    fun setCustomerDueFilter(dueOnly: Boolean) {
        _customerDueFilterOnly.value = dueOnly
    }

    private val coreDataFlow = combine(
        repository.observeShopProfile(currentUserId),
        repository.observeActiveCustomers(currentUserId),
        repository.observeAllCustomers(currentUserId),
        repository.observeActiveProducts(currentUserId),
        repository.observeTransactions(currentUserId)
    ) { shop, activeCustomers, allCustomers, products, transactions ->
        CoreBundle(shop, activeCustomers, allCustomers, products, transactions)
    }

    private val secondaryDataFlow = combine(
        repository.observeBills(currentUserId),
        repository.observeAllBillItems(currentUserId),
        repository.observeAuditLogs(currentUserId),
        repository.observePendingSyncCount(currentUserId),
        connectivityMonitor.isOnline
    ) { bills, billItems, audits, pendingCount, isOnline ->
        SecondaryBundle(bills, billItems, audits, pendingCount, isOnline)
    }

    val uiState: StateFlow<KhataUiState> = combine(
        coreDataFlow,
        secondaryDataFlow,
        isSyncingFlow,
        lastSyncSummaryFlow,
        snackbarFlow
    ) { core, sec, isSyncing, syncMsg, snack ->
        val now = System.currentTimeMillis()
        val todayStart = IndianDateUtils.startOfTodayMillis(now)

        val productById = core.products.associateBy { it.id }
        val itemsByBillId = sec.billItems.groupBy { it.billId }

        val billsWithProfit = sec.bills.map { bill ->
            val rawItems = itemsByBillId[bill.id].orEmpty()
            val detailRows = rawItems.map { item ->
                val resolvedUnitCost = if (item.costPricePaise > 0L) {
                    item.costPricePaise
                } else {
                    productById[item.productId]?.purchasePricePaise ?: 0L
                }
                val itemProfit = item.lineTotalPaise - (resolvedUnitCost * item.quantity.toLong())
                BillItemProfitDetail(
                    productName = item.productName,
                    quantity = item.quantity,
                    unitSellingPaise = item.unitPricePaise,
                    unitCostPaise = resolvedUnitCost,
                    lineTotalPaise = item.lineTotalPaise,
                    lineProfitPaise = itemProfit
                )
            }
            val grossProfit = if (detailRows.isNotEmpty()) {
                detailRows.sumOf { it.lineProfitPaise } - bill.discountPaise
            } else {
                0L
            }
            BillWithProfit(
                bill = bill,
                items = detailRows,
                profitPaise = grossProfit
            )
        }

        val todaysBills = billsWithProfit.filter { it.bill.createdAtMillis >= todayStart }
        val todaysProfit = todaysBills.sumOf { it.profitPaise }
        val todaysBillsTotal = todaysBills.sumOf { it.bill.totalPaise }

        val todaysTxs = core.transactions.filter { it.createdAtMillis >= todayStart }
        val todaysCreditSales = todaysTxs
            .filter { it.txType == TxType.CREDIT_SALE.name }
            .sumOf { it.amountPaise }
        val todaysCashSales = todaysTxs
            .filter { it.txType == TxType.CASH_SALE.name }
            .sumOf { it.amountPaise }
        val todaysPayments = todaysTxs
            .filter { it.txType == TxType.PAYMENT_RECEIVED.name }
            .sumOf { it.amountPaise }

        val todaysSales = todaysCreditSales + todaysCashSales
        val todaysCashReceived = todaysCashSales + todaysPayments
        val totalOutstanding = core.activeCustomers.sumOf { it.outstandingBalancePaise }
        val dueCustomers = core.activeCustomers.filter { it.outstandingBalancePaise > 0L }
        val lowStock = core.products.filter { it.stockQty <= it.lowStockThreshold }
        val topDebtors = dueCustomers
            .sortedByDescending { it.outstandingBalancePaise }
            .take(5)

        val daily7 = (6 downTo 0).map { daysAgo ->
            val start = IndianDateUtils.startOfDaysAgoMillis(daysAgo, now)
            val end = if (daysAgo == 0) Long.MAX_VALUE else IndianDateUtils.startOfDaysAgoMillis(daysAgo - 1, now)
            val dayTxs = core.transactions.filter { it.createdAtMillis in start until end }
            DailyChartPoint(
                label = IndianDateUtils.formatDayLabel(start),
                cashPaise = dayTxs.filter { it.txType == TxType.CASH_SALE.name || it.txType == TxType.PAYMENT_RECEIVED.name }.sumOf { it.amountPaise },
                creditPaise = dayTxs.filter { it.txType == TxType.CREDIT_SALE.name }.sumOf { it.amountPaise }
            )
        }

        val monthly6 = (5 downTo 0).map { monthsAgo ->
            val start = IndianDateUtils.startOfMonthMillis(monthsAgo, now)
            val end = if (monthsAgo == 0) Long.MAX_VALUE else IndianDateUtils.startOfMonthMillis(monthsAgo - 1, now)
            val mTxs = core.transactions.filter { it.createdAtMillis in start until end }
            MonthlyChartPoint(
                label = IndianDateUtils.formatMonthLabel(start),
                creditIssuedPaise = mTxs.filter { it.txType == TxType.CREDIT_SALE.name }.sumOf { it.amountPaise },
                cashCollectedPaise = mTxs.filter { it.txType == TxType.PAYMENT_RECEIVED.name || it.txType == TxType.CASH_SALE.name }.sumOf { it.amountPaise }
            )
        }

        val invCost = core.products.sumOf { it.purchasePricePaise * it.stockQty.toLong() }
        val invRetail = core.products.sumOf { it.sellingPricePaise * it.stockQty.toLong() }

        KhataUiState(
            isLoading = false,
            currentUserId = currentUserId,
            shopProfile = core.shop,
            activeCustomers = core.activeCustomers,
            allCustomers = core.allCustomers,
            products = core.products,
            transactions = core.transactions,
            bills = sec.bills,
            billsWithProfit = billsWithProfit,
            auditLogs = sec.audits,
            pendingSyncCount = sec.pendingCount,
            isOnline = sec.isOnline,
            isSyncing = isSyncing,
            lastSyncSummary = syncMsg,
            snackbarMessage = snack,
            todaysSalesPaise = todaysSales,
            todaysProfitPaise = todaysProfit,
            todaysBillsTotalPaise = todaysBillsTotal,
            todaysBillsWithProfit = todaysBills,
            todaysTransactions = todaysTxs,
            todaysCashReceivedPaise = todaysCashReceived,
            todaysCreditSalesPaise = todaysCreditSales,
            totalOutstandingPaise = totalOutstanding,
            dueCustomersCount = dueCustomers.size,
            lowStockProducts = lowStock,
            topDebtors = topDebtors,
            dailySales7Days = daily7,
            monthlyCashflow6Months = monthly6,
            inventoryCostValuePaise = invCost,
            inventoryRetailValuePaise = invRetail
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = KhataUiState(currentUserId = currentUserId)
    )

    init {
        viewModelScope.launch {
            connectivityMonitor.isOnline
                .collect { online ->
                    if (online) {
                        syncNow(pullIfEmpty = true, silent = true)
                    }
                }
        }
    }

    fun clearSnackbar() {
        snackbarFlow.value = null
    }

    fun showMessage(msg: String) {
        snackbarFlow.value = msg
    }

    fun observeCustomer(customerId: String) = repository.observeCustomer(currentUserId, customerId)

    fun observeCustomerTransactions(customerId: String) =
        repository.observeCustomerTransactions(currentUserId, customerId)

    fun buildPaymentReminder(
        customer: CustomerEntity,
        transactions: List<LedgerTransactionEntity> = uiState.value.transactions.filter { it.customerId == customer.id },
        includeItemized: Boolean = true,
        includePaymentNote: Boolean = true
    ): String {
        val shopName = uiState.value.shopProfile?.shopName ?: "KhataFlow Store"
        return repository.buildPaymentReminderText(
            shopName = shopName,
            customer = customer,
            transactions = transactions,
            includeItemized = includeItemized,
            includePaymentNote = includePaymentNote
        )
    }

    fun markReminderShared(customer: CustomerEntity) {
        viewModelScope.launch {
            repository.logReminderShared(currentUserId, customer)
            snackbarFlow.value = "Payment reminder logged for ${customer.fullName}"
            syncIfOnline()
        }
    }

    fun buildDirectBillMessage(bill: BillEntity, updatedDueBalancePaise: Long): String {
        val shopName = uiState.value.shopProfile?.shopName ?: "KhataFlow Store"
        return KhataRepository.formatDirectBillMessage(
            shopName = shopName,
            bill = bill,
            updatedDueBalancePaise = updatedDueBalancePaise
        )
    }

    fun buildDirectPaymentMessage(
        customerName: String,
        paidPaise: Long,
        paymentMode: PaymentMode,
        remainingDuePaise: Long
    ): String {
        val shopName = uiState.value.shopProfile?.shopName ?: "KhataFlow Store"
        return KhataRepository.formatDirectPaymentMessage(
            shopName = shopName,
            customerName = customerName,
            paidPaise = paidPaise,
            paymentMode = paymentMode,
            remainingDuePaise = remainingDuePaise
        )
    }

    fun logDirectMessageSent(customerName: String, customerId: String?, channel: String, detail: String) {
        viewModelScope.launch {
            repository.logDirectMessageSent(currentUserId, customerName, customerId, channel, detail)
            syncIfOnline()
        }
    }

    fun buildCustomerStatement(customer: CustomerEntity, txs: List<LedgerTransactionEntity>): String {
        return repository.buildCustomerStatementText(uiState.value.shopProfile, customer, txs)
    }

    fun saveShopProfile(
        shopName: String,
        ownerName: String,
        mobile: String,
        address: String,
        gstNumber: String,
        lowStockThreshold: Int
    ) {
        viewModelScope.launch {
            val res = repository.saveShopProfile(
                currentUserId, shopName, ownerName, mobile, address, gstNumber, lowStockThreshold
            )
            res.onSuccess {
                snackbarFlow.value = "Shop profile saved"
                syncIfOnline()
            }.onFailure {
                snackbarFlow.value = it.message ?: "Failed to save shop profile"
            }
        }
    }

    fun saveCustomer(
        existingId: String?,
        fullName: String,
        mobile: String,
        address: String,
        openingBalancePaise: Long,
        notes: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.saveCustomer(
                currentUserId, existingId, fullName, mobile, address, openingBalancePaise, notes
            )
            res.onSuccess {
                snackbarFlow.value = if (existingId == null) "Customer added" else "Customer updated"
                onSuccess()
                syncIfOnline()
            }.onFailure {
                snackbarFlow.value = it.message ?: "Failed to save customer"
            }
        }
    }

    fun archiveCustomer(customerId: String, archive: Boolean) {
        viewModelScope.launch {
            val res = repository.archiveCustomer(currentUserId, customerId, archive)
            res.onSuccess {
                snackbarFlow.value = if (archive) "Customer archived" else "Customer restored"
                syncIfOnline()
            }.onFailure {
                snackbarFlow.value = it.message ?: "Action failed"
            }
        }
    }

    fun saveProduct(
        existingId: String?,
        name: String,
        sku: String,
        category: String,
        unit: String,
        purchasePricePaise: Long,
        sellingPricePaise: Long,
        stockQty: Int,
        lowStockThreshold: Int,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.saveProduct(
                currentUserId, existingId, name, sku, category, unit,
                purchasePricePaise, sellingPricePaise, stockQty, lowStockThreshold
            )
            res.onSuccess {
                snackbarFlow.value = if (existingId == null) "Product added" else "Product updated"
                onSuccess()
                syncIfOnline()
            }.onFailure {
                snackbarFlow.value = it.message ?: "Failed to save product"
            }
        }
    }

    fun adjustProductStock(productId: String, delta: Int, reason: String) {
        viewModelScope.launch {
            val res = repository.adjustProductStock(currentUserId, productId, delta, reason)
            res.onSuccess {
                snackbarFlow.value = "Stock updated"
                syncIfOnline()
            }.onFailure {
                snackbarFlow.value = it.message ?: "Stock adjustment failed"
            }
        }
    }

    fun archiveProduct(productId: String) {
        viewModelScope.launch {
            val res = repository.archiveProduct(currentUserId, productId)
            res.onSuccess {
                snackbarFlow.value = "Product removed from catalog"
                syncIfOnline()
            }.onFailure {
                snackbarFlow.value = it.message ?: "Failed to remove product"
            }
        }
    }

    fun recordKhataEntry(
        customerId: String,
        txType: TxType,
        amountPaise: Long,
        paymentMode: PaymentMode,
        itemsSummary: String,
        notes: String,
        onSuccess: (CustomerEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.recordKhataEntry(
                currentUserId, customerId, txType, amountPaise, paymentMode, itemsSummary, notes
            )
            res.onSuccess { updatedCustomer ->
                snackbarFlow.value = "${txType.label} recorded"
                onSuccess(updatedCustomer)
                syncIfOnline()
            }.onFailure {
                snackbarFlow.value = it.message ?: "Failed to record ledger entry"
            }
        }
    }

    fun createBill(
        customerId: String?,
        customerName: String,
        lines: List<BillCartLine>,
        discountPaise: Long,
        paidPaise: Long,
        creditPaise: Long,
        paymentMode: PaymentMode,
        notes: String,
        onCreated: (BillEntity) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.createBill(
                currentUserId, customerId, customerName, lines,
                discountPaise, paidPaise, creditPaise, paymentMode, notes
            )
            res.onSuccess { bill ->
                snackbarFlow.value = "Bill ${bill.billNumber} saved & stock updated"
                onCreated(bill)
                syncIfOnline()
            }.onFailure {
                snackbarFlow.value = it.message ?: "Failed to create bill"
            }
        }
    }

    fun loadSampleKiranaData() {
        viewModelScope.launch {
            val res = repository.seedSampleKiranaData(currentUserId, defaultOwnerName)
            res.onSuccess {
                snackbarFlow.value = "Sample Kirana Store loaded!"
                syncIfOnline()
            }.onFailure {
                snackbarFlow.value = it.message ?: "Failed to load sample data"
            }
        }
    }

    fun syncNow(pullIfEmpty: Boolean = false, silent: Boolean = false) {
        connectivityMonitor.refresh()
        if (!connectivityMonitor.isOnline.value) {
            if (!silent) snackbarFlow.value = "Offline mode: changes queued safely in local SQLite"
            return
        }
        if (isSyncingFlow.value) return
        viewModelScope.launch {
            isSyncingFlow.value = true
            val res = repository.syncPendingToCloud(currentUserId, pullIfEmpty = pullIfEmpty)
            isSyncingFlow.value = false
            res.onSuccess { summary ->
                val msg = when {
                    summary.failedCount > 0 -> "Synced ${summary.pushedCount}, ${summary.failedCount} pending retry"
                    summary.pushedCount > 0 || summary.pulledCount > 0 ->
                        "Cloud sync complete (${summary.pushedCount} pushed, ${summary.pulledCount} restored)"
                    else -> "All records synced with cloud"
                }
                lastSyncSummaryFlow.value = msg
                if (!silent) snackbarFlow.value = msg
            }.onFailure { err ->
                val msg = "Sync deferred: ${err.message ?: "Network unavailable"}"
                lastSyncSummaryFlow.value = msg
                if (!silent) snackbarFlow.value = msg
            }
        }
    }

    private fun syncIfOnline() {
        if (connectivityMonitor.isOnline.value) {
            syncNow(pullIfEmpty = false, silent = true)
        }
    }

    private data class CoreBundle(
        val shop: ShopProfileEntity?,
        val activeCustomers: List<CustomerEntity>,
        val allCustomers: List<CustomerEntity>,
        val products: List<ProductEntity>,
        val transactions: List<LedgerTransactionEntity>
    )

    private data class SecondaryBundle(
        val bills: List<BillEntity>,
        val billItems: List<BillItemEntity>,
        val audits: List<AuditLogEntity>,
        val pendingCount: Int,
        val isOnline: Boolean
    )
}
