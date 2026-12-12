package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class SyncStatus {
    PENDING,
    SYNCED,
    FAILED
}

enum class TxType(val label: String) {
    CREDIT_SALE("Credit Sale (Khata)"),
    PAYMENT_RECEIVED("Payment Received"),
    CREDIT_ADJUSTMENT("Credit Adjustment"),
    CASH_SALE("Cash / UPI Sale")
}

enum class PaymentMode(val label: String) {
    KHATA("Khata (Credit)"),
    CASH("Cash"),
    UPI("UPI"),
    BANK("Bank Transfer"),
    PARTIAL("Split (Cash + Khata)")
}

@Entity(tableName = "shop_profiles")
data class ShopProfileEntity(
    @PrimaryKey val ownerUid: String,
    val shopName: String,
    val ownerName: String,
    val mobile: String,
    val address: String,
    val gstNumber: String = "",
    val lowStockThreshold: Int = 5,
    val currency: String = "INR",
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val syncStatus: String = SyncStatus.PENDING.name
)

@Entity(
    tableName = "customers",
    indices = [
        Index(value = ["ownerUid"]),
        Index(value = ["ownerUid", "fullName"]),
        Index(value = ["ownerUid", "mobile"])
    ]
)
data class CustomerEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val fullName: String,
    val mobile: String,
    val address: String = "",
    val openingBalancePaise: Long = 0L,
    val totalCreditPaise: Long = 0L,
    val totalPaymentPaise: Long = 0L,
    val totalAdjustmentPaise: Long = 0L,
    val outstandingBalancePaise: Long = 0L,
    val notes: String = "",
    val archived: Boolean = false,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val syncStatus: String = SyncStatus.PENDING.name
)

@Entity(
    tableName = "products",
    indices = [
        Index(value = ["ownerUid"]),
        Index(value = ["ownerUid", "sku"])
    ]
)
data class ProductEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val name: String,
    val sku: String,
    val category: String,
    val unit: String = "pcs",
    val purchasePricePaise: Long,
    val sellingPricePaise: Long,
    val stockQty: Int,
    val lowStockThreshold: Int = 5,
    val archived: Boolean = false,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val syncStatus: String = SyncStatus.PENDING.name
)

@Entity(
    tableName = "ledger_transactions",
    indices = [
        Index(value = ["ownerUid"]),
        Index(value = ["ownerUid", "customerId"]),
        Index(value = ["ownerUid", "createdAtMillis"])
    ]
)
data class LedgerTransactionEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val customerId: String?,
    val customerName: String,
    val txType: String,
    val amountPaise: Long,
    val runningBalanceAfterPaise: Long,
    val paymentMode: String,
    val billId: String? = null,
    val itemsSummary: String = "",
    val notes: String = "",
    val createdAtMillis: Long,
    val syncStatus: String = SyncStatus.PENDING.name
)

@Entity(
    tableName = "bills",
    indices = [
        Index(value = ["ownerUid"]),
        Index(value = ["ownerUid", "createdAtMillis"])
    ]
)
data class BillEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val billNumber: String,
    val customerId: String?,
    val customerName: String,
    val subtotalPaise: Long,
    val discountPaise: Long,
    val totalPaise: Long,
    val paidPaise: Long,
    val creditPaise: Long,
    val paymentMode: String,
    val itemsSummary: String,
    val createdAtMillis: Long,
    val syncStatus: String = SyncStatus.PENDING.name
)

@Entity(
    tableName = "bill_items",
    indices = [Index(value = ["billId"]), Index(value = ["ownerUid"])]
)
data class BillItemEntity(
    @PrimaryKey val id: String,
    val billId: String,
    val ownerUid: String,
    val productId: String,
    val productName: String,
    val sku: String,
    val quantity: Int,
    val unitPricePaise: Long,
    val lineTotalPaise: Long,
    val costPricePaise: Long = 0L
)

@Entity(
    tableName = "audit_logs",
    indices = [Index(value = ["ownerUid"]), Index(value = ["ownerUid", "createdAtMillis"])]
)
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val action: String,
    val entityType: String,
    val entityId: String,
    val summary: String,
    val createdAtMillis: Long,
    val syncStatus: String = SyncStatus.PENDING.name
)
