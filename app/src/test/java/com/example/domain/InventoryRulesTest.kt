package com.example.domain

import com.example.data.model.ExpiryStatus
import com.example.data.model.Medicine
import com.example.data.model.StockStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class InventoryRulesTest {

    private val now = 1_700_000_000_000L
    private fun daysFromNow(days: Long): Long = now + TimeUnit.DAYS.toMillis(days)

    @Test
    fun `classifyStockStatus distinguishes out of stock low stock and in stock`() {
        assertEquals(StockStatus.OUT_OF_STOCK, InventoryRules.classifyStockStatus(quantity = 0, minThreshold = 5))
        assertEquals(StockStatus.OUT_OF_STOCK, InventoryRules.classifyStockStatus(quantity = -2, minThreshold = 5))
        assertEquals(StockStatus.LOW_STOCK, InventoryRules.classifyStockStatus(quantity = 5, minThreshold = 5))
        assertEquals(StockStatus.LOW_STOCK, InventoryRules.classifyStockStatus(quantity = 1, minThreshold = 5))
        assertEquals(StockStatus.IN_STOCK, InventoryRules.classifyStockStatus(quantity = 6, minThreshold = 5))
        // Negative threshold safety
        assertEquals(StockStatus.IN_STOCK, InventoryRules.classifyStockStatus(quantity = 1, minThreshold = -5))
    }

    @Test
    fun `classifyExpiryStatus distinguishes expired expiring soon valid and unknown`() {
        assertEquals(ExpiryStatus.UNKNOWN, InventoryRules.classifyExpiryStatus(null, now))
        assertEquals(ExpiryStatus.EXPIRED, InventoryRules.classifyExpiryStatus(daysFromNow(-1), now))
        assertEquals(ExpiryStatus.EXPIRING_SOON, InventoryRules.classifyExpiryStatus(daysFromNow(0), now))
        assertEquals(ExpiryStatus.EXPIRING_SOON, InventoryRules.classifyExpiryStatus(daysFromNow(60), now))
        assertEquals(ExpiryStatus.VALID, InventoryRules.classifyExpiryStatus(daysFromNow(61), now))
    }

    @Test
    fun `validateDeduction allows valid deductions and rejects invalid ones`() {
        val exact = InventoryRules.validateDeduction(
            medicineName = "باراسيتامول",
            availableQuantity = 5,
            requestedQuantity = 5,
        )
        assertEquals(DeductionResult.Allowed(newQuantity = 0), exact)

        val partial = InventoryRules.validateDeduction(
            medicineName = "باراسيتامول",
            availableQuantity = 10,
            requestedQuantity = 3,
        )
        assertEquals(DeductionResult.Allowed(newQuantity = 7), partial)

        val zeroQty = InventoryRules.validateDeduction("باراسيتامول", 10, 0)
        assertTrue(zeroQty is DeductionResult.Rejected)

        val negativeQty = InventoryRules.validateDeduction("باراسيتامول", 10, -2)
        assertTrue(negativeQty is DeductionResult.Rejected)

        val insufficient = InventoryRules.validateDeduction("باراسيتامول", 2, 5)
        assertTrue(insufficient is DeductionResult.Rejected)

        val expiredBlocked = InventoryRules.validateDeduction(
            medicineName = "مضاد",
            availableQuantity = 10,
            requestedQuantity = 1,
            expiryDateMillis = daysFromNow(-5),
            nowMillis = now,
            allowExpiredSale = false,
        )
        assertTrue(expiredBlocked is DeductionResult.Rejected)

        val expiredAllowed = InventoryRules.validateDeduction(
            medicineName = "مضاد",
            availableQuantity = 10,
            requestedQuantity = 1,
            expiryDateMillis = daysFromNow(-5),
            nowMillis = now,
            allowExpiredSale = true,
        )
        assertEquals(DeductionResult.Allowed(9), expiredAllowed)
    }

    @Test
    fun `sortByFefo orders soonest expiry first with nulls last and name tie breaker`() {
        val medicines = listOf(
            Medicine(id = 1, name = "بدون تاريخ", barcode = "1", expiryDateMillis = null),
            Medicine(id = 2, name = "بعيد", barcode = "2", expiryDateMillis = daysFromNow(180)),
            Medicine(id = 3, name = "ب", barcode = "3", expiryDateMillis = daysFromNow(15)),
            Medicine(id = 4, name = "أ", barcode = "4", expiryDateMillis = daysFromNow(15)),
            Medicine(id = 5, name = "منتهي", barcode = "5", expiryDateMillis = daysFromNow(-10)),
        )

        val sorted = InventoryRules.sortByFefo(medicines)
        assertEquals(listOf(5L, 4L, 3L, 2L, 1L), sorted.map { it.id })
    }

    @Test
    fun `buildPriorityAlerts orders expired then out of stock then expiring soon then low stock`() {
        val healthy = Medicine(id = 1, name = "سليم", barcode = "1", quantity = 30, minThreshold = 5, expiryDateMillis = daysFromNow(200))
        val lowStock = Medicine(id = 2, name = "منخفض", barcode = "2", quantity = 3, minThreshold = 5, expiryDateMillis = daysFromNow(200))
        val expiringSoon = Medicine(id = 3, name = "قريب الانتهاء", barcode = "3", quantity = 20, minThreshold = 5, expiryDateMillis = daysFromNow(25))
        val outOfStock = Medicine(id = 4, name = "نافد", barcode = "4", quantity = 0, minThreshold = 5, expiryDateMillis = daysFromNow(200))
        val expired = Medicine(id = 5, name = "منتهي", barcode = "5", quantity = 10, minThreshold = 5, expiryDateMillis = daysFromNow(-5))

        val alerts = InventoryRules.buildPriorityAlerts(
            medicines = listOf(healthy, lowStock, expiringSoon, outOfStock, expired),
            nowMillis = now,
        )

        assertEquals(listOf(5L, 4L, 3L, 2L), alerts.map { it.id })
    }
}
