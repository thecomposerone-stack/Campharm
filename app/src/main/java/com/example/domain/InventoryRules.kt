package com.example.domain

import com.example.data.model.ExpiryStatus
import com.example.data.model.Medicine
import com.example.data.model.StockStatus
import java.util.concurrent.TimeUnit

sealed interface DeductionResult {
    data class Allowed(val newQuantity: Int) : DeductionResult
    data class Rejected(val reason: String) : DeductionResult
}

/**
 * Pure Kotlin inventory & FEFO (First Expired, First Out) rules engine.
 * Free of Android Context for deterministic JVM unit testing.
 */
object InventoryRules {
    fun classifyStockStatus(quantity: Int, minThreshold: Int): StockStatus {
        val safeThreshold = minThreshold.coerceAtLeast(0)
        return when {
            quantity <= 0 -> StockStatus.OUT_OF_STOCK
            quantity <= safeThreshold -> StockStatus.LOW_STOCK
            else -> StockStatus.IN_STOCK
        }
    }

    fun classifyExpiryStatus(
        expiryDateMillis: Long?,
        nowMillis: Long,
        expiringSoonDays: Long = Medicine.EXPIRING_SOON_DAYS,
    ): ExpiryStatus {
        val exp = expiryDateMillis ?: return ExpiryStatus.UNKNOWN
        val daysLeft = TimeUnit.MILLISECONDS.toDays(exp - nowMillis)
        return when {
            exp < nowMillis -> ExpiryStatus.EXPIRED
            daysLeft <= expiringSoonDays -> ExpiryStatus.EXPIRING_SOON
            else -> ExpiryStatus.VALID
        }
    }

    fun validateDeduction(
        medicineName: String,
        availableQuantity: Int,
        requestedQuantity: Int,
        expiryDateMillis: Long? = null,
        nowMillis: Long = System.currentTimeMillis(),
        allowExpiredSale: Boolean = false,
    ): DeductionResult {
        if (requestedQuantity <= 0) {
            return DeductionResult.Rejected("الكمية المطلوبة من $medicineName يجب أن تكون أكبر من صفر")
        }
        if (availableQuantity < requestedQuantity) {
            return DeductionResult.Rejected(
                "الكمية المتوفرة من $medicineName هي $availableQuantity فقط",
            )
        }
        if (!allowExpiredSale && classifyExpiryStatus(expiryDateMillis, nowMillis) == ExpiryStatus.EXPIRED) {
            return DeductionResult.Rejected("لا يمكن بيع $medicineName لأنه منتهي الصلاحية")
        }
        return DeductionResult.Allowed(availableQuantity - requestedQuantity)
    }

    /**
     * FEFO (First Expired, First Out): items with earliest expiry appear first;
     * items without an expiry date appear last.
     */
    fun sortByFefo(medicines: List<Medicine>): List<Medicine> {
        return medicines.sortedWith(
            compareBy<Medicine>(
                { it.expiryDateMillis == null },
                { it.expiryDateMillis ?: Long.MAX_VALUE },
                { it.name.lowercase() },
            ),
        )
    }

    /**
     * Returns prioritized inventory alerts: Expired -> Out of stock -> Expiring soon -> Low stock.
     */
    fun buildPriorityAlerts(
        medicines: List<Medicine>,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<Medicine> {
        return medicines
            .filter { med ->
                val stock = classifyStockStatus(med.quantity, med.minThreshold)
                val expiry = classifyExpiryStatus(med.expiryDateMillis, nowMillis)
                stock != StockStatus.IN_STOCK ||
                    expiry == ExpiryStatus.EXPIRED ||
                    expiry == ExpiryStatus.EXPIRING_SOON
            }
            .sortedWith(
                compareBy<Medicine>(
                    { med ->
                        val expiry = classifyExpiryStatus(med.expiryDateMillis, nowMillis)
                        val stock = classifyStockStatus(med.quantity, med.minThreshold)
                        when {
                            expiry == ExpiryStatus.EXPIRED -> 0
                            stock == StockStatus.OUT_OF_STOCK -> 1
                            expiry == ExpiryStatus.EXPIRING_SOON -> 2
                            else -> 3
                        }
                    },
                    { it.expiryDateMillis ?: Long.MAX_VALUE },
                    { it.quantity },
                ),
            )
    }
}
