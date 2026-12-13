package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TxType(val label: String) {
    CREDIT_SALE("Udhar / Credit"),
    PAYMENT_RECEIVED("Payment Received"),
    CREDIT_ADJUSTMENT("Adjustment"),
    CASH_SALE("Cash / UPI Sale");

    companion object {
        fun fromRaw(raw: String): TxType =
            entries.firstOrNull { it.name == raw } ?: CREDIT_SALE
    }
}

enum class PaymentMode(val label: String) {
    KHATA("Khata"),
    CASH("Cash"),
    UPI("UPI"),
    BANK("Bank");

    companion object {
        fun fromRaw(raw: String): PaymentMode =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

enum class BillPaymentMode(val label: String) {
    CASH("Cash"),
    UPI("UPI"),
    KHATA("Khata"),
    PARTIAL("Cash + Khata");

    companion object {
        fun fromRaw(raw: String): BillPaymentMode =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

@Keep
@IgnoreExtraProperties
data class ShopProfile(
    @DocumentId val id: String = "default",
    val userId: String = "",
    val shopName: String = "",
    val ownerName: String = "",
    val mobile: String = "",
    val address: String = "",
    val lowStockThreshold: Long = 5L,
    val currency: String = "INR",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val mobile: String = "",
    val address: String = "",
    val openingBalancePaise: Long = 0L,
    val totalCreditPaise: Long = 0L,
    val totalPaymentPaise: Long = 0L,
    val totalAdjustmentPaise: Long = 0L,
    val outstandingBalancePaise: Long = 0L,
    val notes: String = "",
    val archived: Boolean = false,
    val createdAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val sku: String = "",
    val category: String = "",
    val unit: String = "pcs",
    val purchasePricePaise: Long = 0L,
    val sellingPricePaise: Long = 0L,
    val stockQty: Long = 0L,
    val lowStockThreshold: Long = 5L,
    val archived: Boolean = false,
    val createdAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isLowStock: Boolean
        get() = !archived && stockQty <= lowStockThreshold
}

@Keep
@IgnoreExtraProperties
data class LedgerTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerId: String? = null,
    val customerName: String = "",
    val txType: String = TxType.CREDIT_SALE.name,
    val amountPaise: Long = 0L,
    val runningBalanceAfterPaise: Long = 0L,
    val paymentMode: String = PaymentMode.KHATA.name,
    val billId: String? = null,
    val itemsSummary: String? = null,
    val notes: String? = null,
    val createdAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val txTypeEnum: TxType
        get() = TxType.fromRaw(txType)

    val paymentModeEnum: PaymentMode
        get() = PaymentMode.fromRaw(paymentMode)
}

@Keep
@IgnoreExtraProperties
data class Bill(
    @DocumentId val id: String = "",
    val userId: String = "",
    val billNumber: String = "",
    val customerId: String? = null,
    val customerName: String = "",
    val subtotalPaise: Long = 0L,
    val discountPaise: Long = 0L,
    val totalPaise: Long = 0L,
    val paidPaise: Long = 0L,
    val creditPaise: Long = 0L,
    val paymentMode: String = BillPaymentMode.CASH.name,
    val itemsSummary: String = "",
    val createdAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val paymentModeEnum: BillPaymentMode
        get() = BillPaymentMode.fromRaw(paymentMode)
}

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val action: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val summary: String = "",
    val createdAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class CartLineItem(
    val lineId: String,
    val productId: String?,
    val name: String,
    val unit: String,
    val unitPricePaise: Long,
    val quantity: Long,
    val maxAvailableStock: Long? = null
) {
    val lineTotalPaise: Long
        get() = unitPricePaise * quantity
}
