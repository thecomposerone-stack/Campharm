package com.example.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class InvoiceCalculatorTest {

    @Test
    fun `calculateTotals computes subtotal discount tax and profit accurately`() {
        val result = InvoiceCalculator.calculateTotals(
            lines = listOf(
                InvoiceLineInput(quantity = 2, unitCostPrice = 10.0, unitSalePrice = 15.0),
                InvoiceLineInput(quantity = 1, unitCostPrice = 20.0, unitSalePrice = 30.0),
            ),
            discountAmount = 5.0,
            taxRatePercent = 15.0,
        )

        assertEquals(3, result.totalUnits)
        assertEquals(60.0, result.subtotal, 0.001)
        assertEquals(5.0, result.discountAmount, 0.001)
        assertEquals(55.0, result.taxableAmount, 0.001)
        assertEquals(8.25, result.taxAmount, 0.001)
        assertEquals(63.25, result.netTotal, 0.001)
        assertEquals(40.0, result.totalCost, 0.001)
        // Profit excludes pass-through tax: 55.0 - 40.0 = 15.0
        assertEquals(15.0, result.totalProfit, 0.001)
    }

    @Test
    fun `calculateTotals clamps excessive discount and prevents negative net total`() {
        val result = InvoiceCalculator.calculateTotals(
            lines = listOf(
                InvoiceLineInput(quantity = 2, unitCostPrice = 8.0, unitSalePrice = 10.0),
            ),
            discountAmount = 999.0,
            taxRatePercent = 15.0,
        )

        assertEquals(20.0, result.subtotal, 0.001)
        assertEquals(20.0, result.discountAmount, 0.001)
        assertEquals(0.0, result.taxableAmount, 0.001)
        assertEquals(0.0, result.taxAmount, 0.001)
        assertEquals(0.0, result.netTotal, 0.001)
        assertEquals(-16.0, result.totalProfit, 0.001)
    }

    @Test
    fun `calculateTotals ignores negative quantities and negative prices`() {
        val result = InvoiceCalculator.calculateTotals(
            lines = listOf(
                InvoiceLineInput(quantity = -3, unitCostPrice = 5.0, unitSalePrice = 10.0),
                InvoiceLineInput(quantity = 2, unitCostPrice = -4.0, unitSalePrice = -9.0),
                InvoiceLineInput(quantity = 1, unitCostPrice = 12.0, unitSalePrice = 20.0),
            ),
            discountAmount = -10.0,
            taxRatePercent = -5.0,
        )

        assertEquals(3, result.totalUnits)
        assertEquals(20.0, result.subtotal, 0.001)
        assertEquals(0.0, result.discountAmount, 0.001)
        assertEquals(0.0, result.taxAmount, 0.001)
        assertEquals(20.0, result.netTotal, 0.001)
        assertEquals(12.0, result.totalCost, 0.001)
        assertEquals(8.0, result.totalProfit, 0.001)
    }

    @Test
    fun `calculateTotals handles floating point rounding cleanly`() {
        val result = InvoiceCalculator.calculateTotals(
            lines = listOf(
                InvoiceLineInput(quantity = 3, unitCostPrice = 0.1, unitSalePrice = 0.2),
            ),
            discountAmount = 0.0,
            taxRatePercent = 0.0,
        )

        assertEquals(0.6, result.subtotal, 0.0001)
        assertEquals(0.3, result.totalCost, 0.0001)
        assertEquals(0.3, result.totalProfit, 0.0001)
        assertEquals(0.0, InvoiceCalculator.roundCurrency(Double.NaN), 0.0001)
        assertEquals(0.0, InvoiceCalculator.roundCurrency(Double.POSITIVE_INFINITY), 0.0001)
    }

    @Test
    fun `calculateLineTotal and calculateLineProfit clamp negative values`() {
        assertEquals(0.0, InvoiceCalculator.calculateLineTotal(15.0, -2), 0.001)
        assertEquals(0.0, InvoiceCalculator.calculateLineTotal(-15.0, 2), 0.001)
        assertEquals(37.5, InvoiceCalculator.calculateLineTotal(12.5, 3), 0.001)
        assertEquals(10.5, InvoiceCalculator.calculateLineProfit(6.5, 10.0, 3), 0.001)
        assertEquals(0.0, InvoiceCalculator.calculateLineProfit(6.5, 10.0, -1), 0.001)
    }

    @Test
    fun `calculateTotals caps tax rate at 100 percent`() {
        val result = InvoiceCalculator.calculateTotals(
            lines = listOf(InvoiceLineInput(quantity = 1, unitCostPrice = 50.0, unitSalePrice = 100.0)),
            taxRatePercent = 250.0,
        )
        assertEquals(100.0, result.taxAmount, 0.001)
        assertEquals(200.0, result.netTotal, 0.001)
    }
}
