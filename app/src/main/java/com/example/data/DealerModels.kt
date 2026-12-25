package com.example.data

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Immutable
@Keep
@IgnoreExtraProperties
data class DealerProfile(
    @DocumentId val id: String = "info",
    val shopName: String = "আমার মোবাইল ডিলারশিপ",
    val ownerName: String = "",
    val phone: String = "",
    val address: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Immutable
@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val brand: String = "",
    val modelName: String = "",
    val variant: String = "",
    val buyPrice: Long = 0L,
    val sellPrice: Long = 0L,
    val stockQty: Long = 0L,
    val lowStockThreshold: Long = 3L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val displayName: String
        get() = listOf(brand, modelName, variant)
            .filter { it.isNotBlank() }
            .joinToString(" ")

    val lowStock: Boolean
        get() = stockQty in 1..lowStockThreshold

    val outOfStock: Boolean
        get() = stockQty <= 0L

    val unitProfit: Long
        get() = sellPrice - buyPrice
}

@Immutable
@Keep
@IgnoreExtraProperties
data class PriceHistoryEntry(
    @DocumentId val id: String = "",
    val productId: String = "",
    val oldBuyPrice: Long = 0L,
    val newBuyPrice: Long = 0L,
    val oldSellPrice: Long = 0L,
    val newSellPrice: Long = 0L,
    val reason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Immutable
@Keep
@IgnoreExtraProperties
data class StockLogEntry(
    @DocumentId val id: String = "",
    val productId: String = "",
    val deltaQty: Long = 0L,
    val previousQty: Long = 0L,
    val newQty: Long = 0L,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Immutable
@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val name: String = "",
    val shopName: String = "",
    val phone: String = "",
    val address: String = "",
    val totalPurchase: Long = 0L,
    val totalDue: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val displayTitle: String
        get() = if (shopName.isNotBlank()) "$shopName ($name)" else name
}

/**
 * Frozen line-item snapshot embedded inside a Memo document.
 * NEVER references live catalog prices — immune to subsequent price updates.
 */
@Immutable
@Keep
@IgnoreExtraProperties
data class MemoLineItem(
    val productId: String = "",
    val brand: String = "",
    val modelName: String = "",
    val variant: String = "",
    val unitBuyPrice: Long = 0L,
    val unitSellPrice: Long = 0L,
    val quantity: Long = 1L,
    val lineTotal: Long = 0L,
    val lineProfit: Long = 0L,
) {
    val displayName: String
        get() = listOf(brand, modelName, variant)
            .filter { it.isNotBlank() }
            .joinToString(" ")

    fun toMap(): Map<String, Any> = mapOf(
        "productId" to productId,
        "brand" to brand,
        "modelName" to modelName,
        "variant" to variant,
        "unitBuyPrice" to unitBuyPrice,
        "unitSellPrice" to unitSellPrice,
        "quantity" to quantity,
        "lineTotal" to lineTotal,
        "lineProfit" to lineProfit,
    )
}

@Immutable
@Keep
@IgnoreExtraProperties
data class Memo(
    @DocumentId val id: String = "",
    val memoNumber: String = "",
    val customerId: String = "walk_in",
    val customerName: String = "",
    val customerShopName: String = "",
    val customerPhone: String = "",
    val dateKey: String = "",
    val monthKey: String = "",
    val items: List<MemoLineItem> = emptyList(),
    val totalUnits: Long = 0L,
    val subtotal: Long = 0L,
    val discount: Long = 0L,
    val commissionPercent: Double = 0.0,
    val grandTotal: Long = 0L,
    val paidAmount: Long = 0L,
    val dueAmount: Long = 0L,
    val totalProfit: Long = 0L,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val commissionAmount: Long
        get() = discount

    val shopLabel: String
        get() = customerShopName.ifBlank { customerName }

    val effectiveCommissionPercent: Double
        get() = when {
            commissionPercent > 0.0 -> commissionPercent
            discount > 0L && subtotal > 0L -> kotlin.math.round((discount.toDouble() / subtotal.toDouble()) * 1000.0) / 10.0
            else -> 0.0
        }
}

enum class PaymentMethod(val labelBn: String) {
    CASH("নগদ"),
    BKASH("বিকাশ"),
    NAGAD("নগদ অ্যাপ"),
    BANK("ব্যাংক"),
    ;

    companion object {
        fun fromRaw(raw: String): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

@Immutable
@Keep
@IgnoreExtraProperties
data class DuePayment(
    @DocumentId val id: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val amount: Long = 0L,
    val method: String = PaymentMethod.CASH.name,
    val note: String = "",
    val dateKey: String = "",
    val monthKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val paymentMethod: PaymentMethod
        get() = PaymentMethod.fromRaw(method)
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
