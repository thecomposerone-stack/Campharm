package com.example.domain

import kotlin.math.roundToLong

data class InvoiceLineInput(
    val quantity: Int,
    val unitCostPrice: Double,
    val unitSalePrice: Double,
)

data class InvoiceCalculationResult(
    val totalUnits: Int,
    val subtotal: Double,
    val discountAmount: Double,
    val taxableAmount: Double,
    val taxAmount: Double,
    val netTotal: Double,
    val totalCost: Double,
    val totalProfit: Double,
)

/**
 * Pure Kotlin invoice calculation engine (no Android Context dependency).
 * Guards against negative quantities, negative prices, excessive discounts, and floating-point drift.
 */
object InvoiceCalculator {
    fun calculateTotals(
        lines: List<InvoiceLineInput>,
        discountAmount: Double = 0.0,
        taxRatePercent: Double = 0.0,
    ): InvoiceCalculationResult {
        var totalUnits = 0
        var subtotal = 0.0
        var totalCost = 0.0

        for (line in lines) {
            val safeQty = line.quantity.coerceAtLeast(0)
            if (safeQty == 0) continue
            val safeCost = line.unitCostPrice.coerceAtLeast(0.0)
            val safeSale = line.unitSalePrice.coerceAtLeast(0.0)
            totalUnits += safeQty
            subtotal += safeSale * safeQty
            totalCost += safeCost * safeQty
        }

        val roundedSubtotal = roundCurrency(subtotal)
        val safeDiscount = roundCurrency(discountAmount.coerceIn(0.0, roundedSubtotal))
        val taxableAmount = roundCurrency((roundedSubtotal - safeDiscount).coerceAtLeast(0.0))
        val safeTaxRate = taxRatePercent.coerceIn(0.0, 100.0)
        val taxAmount = roundCurrency(taxableAmount * (safeTaxRate / 100.0))
        val netTotal = roundCurrency((taxableAmount + taxAmount).coerceAtLeast(0.0))
        val roundedCost = roundCurrency(totalCost)
        // Profit excludes pass-through tax collected
        val totalProfit = roundCurrency(taxableAmount - roundedCost)

        return InvoiceCalculationResult(
            totalUnits = totalUnits,
            subtotal = roundedSubtotal,
            discountAmount = safeDiscount,
            taxableAmount = taxableAmount,
            taxAmount = taxAmount,
            netTotal = netTotal,
            totalCost = roundedCost,
            totalProfit = totalProfit,
        )
    }

    fun calculateLineTotal(unitSalePrice: Double, quantity: Int): Double {
        return roundCurrency(unitSalePrice.coerceAtLeast(0.0) * quantity.coerceAtLeast(0))
    }

    fun calculateLineProfit(unitCostPrice: Double, unitSalePrice: Double, quantity: Int): Double {
        val qty = quantity.coerceAtLeast(0)
        val revenue = unitSalePrice.coerceAtLeast(0.0) * qty
        val cost = unitCostPrice.coerceAtLeast(0.0) * qty
        return roundCurrency(revenue - cost)
    }

    fun roundCurrency(value: Double): Double {
        if (value.isNaN() || value.isInfinite()) return 0.0
        return (value * 100.0).roundToLong() / 100.0
    }
}
