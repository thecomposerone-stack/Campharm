package com.example.ui.state

import com.example.data.model.ExpiryStatus
import com.example.data.model.InvoiceWithItems
import com.example.data.model.Medicine
import com.example.data.model.PaymentMethod
import com.example.data.model.PharmacySettings
import com.example.data.model.StockMovement
import com.example.data.model.StockStatus
import com.example.data.model.UserSummary
import com.example.domain.InventoryRules
import com.example.domain.InvoiceCalculator
import com.example.domain.InvoiceLineInput
import com.example.domain.Permission
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class InventoryFilter(val labelAr: String) {
    ALL("الكل"),
    IN_STOCK("متوفر"),
    LOW_STOCK("منخفض"),
    OUT_OF_STOCK("نفد"),
    EXPIRING_SOON("قريب الانتهاء"),
    EXPIRED("منتهي"),
}

enum class InventorySort(val labelAr: String) {
    UPDATED_DESC("الأحدث تحديثاً"),
    FEFO_ASC("الأقرب انتهاءً (FEFO)"),
    NAME_ASC("الاسم (أ - ي)"),
    QTY_ASC("الكمية (الأقل أولاً)"),
    PRICE_DESC("السعر (الأعلى أولاً)"),
}

enum class ScannerMode(val labelAr: String) {
    CHECK("تفقد وسعر"),
    DISPENSE("بيع وإضافة فاتورة"),
    ADD_RESTOCK("إضافة / توريد"),
}

enum class MovementFilter(val labelAr: String) {
    ALL("الكل"),
    DISPENSE("بيع"),
    RESTOCK("توريد"),
    RETURN("إرجاع"),
    PRICE_CHANGE("تعديل سعر"),
    ADJUSTMENT("جرد"),
    INITIAL("افتتاحي"),
}

data class DispenseCartItem(
    val medicine: Medicine,
    val quantity: Int,
) {
    val lineTotal: Double get() = InvoiceCalculator.calculateLineTotal(medicine.salePrice, quantity)
    val lineCost: Double get() = medicine.costPrice * quantity
    val lineProfit: Double get() = InvoiceCalculator.calculateLineProfit(medicine.costPrice, medicine.salePrice, quantity)
}

data class DailySalesPoint(
    val label: String,
    val revenue: Double,
    val units: Int,
)

data class CategoryBreakdownItem(
    val category: String,
    val units: Int,
    val saleValue: Double,
    val share: Float,
)

data class WarehouseSummaryItem(
    val sectionName: String,
    val itemCount: Int,
    val totalUnits: Int,
    val costValue: Double,
    val saleValue: Double,
    val lowOrOutCount: Int,
)

data class TopSellingMedicineItem(
    val name: String,
    val unitsSold: Int,
    val revenue: Double,
    val profit: Double,
)

data class DashboardMetrics(
    val totalMedicines: Int = 0,
    val totalUnits: Int = 0,
    val lowStockCount: Int = 0,
    val outOfStockCount: Int = 0,
    val expiringSoonCount: Int = 0,
    val expiringWithin30DaysCount: Int = 0,
    val expiredCount: Int = 0,
    val inventoryCostValue: Double = 0.0,
    val inventorySaleValue: Double = 0.0,
    val expectedInventoryProfit: Double = 0.0,
    val totalInvoices: Int = 0,
    val voidedInvoices: Int = 0,
    val totalSalesRevenue: Double = 0.0,
    val totalSalesProfit: Double = 0.0,
    val todaySalesRevenue: Double = 0.0,
    val todayInvoicesCount: Int = 0,
    val expiredStockValue: Double = 0.0,
) {
    val totalAlertsCount: Int
        get() = lowStockCount + outOfStockCount + expiringSoonCount + expiredCount
}

data class AnalyticsSnapshot(
    val last7DaysSales: List<DailySalesPoint> = emptyList(),
    val categoryBreakdown: List<CategoryBreakdownItem> = emptyList(),
    val warehouseSummaries: List<WarehouseSummaryItem> = emptyList(),
    val topSellingMedicines: List<TopSellingMedicineItem> = emptyList(),
)

data class ScannedFlash(
    val id: Long,
    val title: String,
    val subtitle: String,
    val isError: Boolean = false,
)

sealed interface ScannerLookupResult {
    data class Found(val medicine: Medicine) : ScannerLookupResult
    data class NotFound(val barcode: String) : ScannerLookupResult
}

enum class AppThemeMode(val storageKey: String, val labelAr: String) {
    DAY_GLASS("day_glass", "نهاري زجاجي"),
    DARK("dark", "ليلي"),
    SYSTEM("system", "تلقائي"),
    ;

    companion object {
        fun fromStorageKey(key: String?): AppThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: DAY_GLASS
    }
}

data class PharmacyUiState(
    val isLoaded: Boolean = false,
    val isAuthChecked: Boolean = false,
    val hasAdminAccount: Boolean = false,
    val currentUser: UserSummary? = null,
    val allUsers: List<UserSummary> = emptyList(),
    val pharmacySettings: PharmacySettings = PharmacySettings(),
    val authErrorMessage: String? = null,
    val authBusy: Boolean = false,
    val allMedicines: List<Medicine> = emptyList(),
    val filteredMedicines: List<Medicine> = emptyList(),
    val allMovements: List<StockMovement> = emptyList(),
    val filteredMovements: List<StockMovement> = emptyList(),
    val allInvoices: List<InvoiceWithItems> = emptyList(),
    val filteredInvoices: List<InvoiceWithItems> = emptyList(),
    val alertMedicines: List<Medicine> = emptyList(),
    val metrics: DashboardMetrics = DashboardMetrics(),
    val analytics: AnalyticsSnapshot = AnalyticsSnapshot(),
    val currencySymbol: String = "ر.س",
    val searchQuery: String = "",
    val invoiceSearchQuery: String = "",
    val selectedFilter: InventoryFilter = InventoryFilter.ALL,
    val selectedSort: InventorySort = InventorySort.UPDATED_DESC,
    val movementFilter: MovementFilter = MovementFilter.ALL,
    val dispenseCart: List<DispenseCartItem> = emptyList(),
    val customerName: String = "",
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val discountText: String = "",
    val dispenseNote: String = "",
    val scannerMode: ScannerMode = ScannerMode.DISPENSE,
    val scannerResult: ScannerLookupResult? = null,
    val lastScannedFlash: ScannedFlash? = null,
    val generatedInvoice: InvoiceWithItems? = null,
    val isCheckingOut: Boolean = false,
    val pendingRestoreBackup: com.example.data.repo.BackupPreview? = null,
    val lastAutoBackupMillis: Long = 0L,
    val rememberedUsername: String = "",
    val themeMode: AppThemeMode = AppThemeMode.DAY_GLASS,
) {
    fun can(permission: Permission): Boolean = currentUser?.hasPermission(permission) == true
    private val cartCalc
        get() = InvoiceCalculator.calculateTotals(
            lines = dispenseCart.map {
                InvoiceLineInput(it.quantity, it.medicine.costPrice, it.medicine.salePrice)
            },
            discountAmount = discountText.toDoubleOrNull() ?: 0.0,
        )

    val cartTotalUnits: Int get() = cartCalc.totalUnits
    val cartTotalItems: Int get() = dispenseCart.size
    val cartSubtotal: Double get() = cartCalc.subtotal
    val cartDiscount: Double get() = cartCalc.discountAmount
    val cartNetTotal: Double get() = cartCalc.netTotal
    val cartEstimatedProfit: Double get() = cartCalc.totalProfit
}

fun formatAmountOnly(amount: Double): String {
    return if (amount % 1.0 == 0.0) {
        String.format(Locale.ENGLISH, "%,.0f", amount)
    } else {
        String.format(Locale.ENGLISH, "%,.2f", amount)
    }
}

fun formatMoney(amount: Double, currency: String = "ر.س"): String {
    return "${formatAmountOnly(amount)} $currency"
}

fun computeMetricsAndAnalytics(
    medicines: List<Medicine>,
    invoices: List<InvoiceWithItems>,
    nowMillis: Long = System.currentTimeMillis(),
): Pair<DashboardMetrics, AnalyticsSnapshot> {
    var totalUnits = 0
    var lowStock = 0
    var outOfStock = 0
    var expiringSoon = 0
    var expiring30 = 0
    var expired = 0
    var inventoryCost = 0.0
    var inventorySale = 0.0
    var expiredValue = 0.0

    for (med in medicines) {
        totalUnits += med.quantity
        inventoryCost += med.totalCostValue
        inventorySale += med.totalSaleValue
        when (InventoryRules.classifyStockStatus(med.quantity, med.minThreshold)) {
            StockStatus.LOW_STOCK -> lowStock++
            StockStatus.OUT_OF_STOCK -> outOfStock++
            StockStatus.IN_STOCK -> Unit
        }
        when (InventoryRules.classifyExpiryStatus(med.expiryDateMillis, nowMillis)) {
            ExpiryStatus.EXPIRING_SOON -> {
                expiringSoon++
                val days = med.daysUntilExpiry(nowMillis)
                if (days != null && days in 0..30) expiring30++
            }
            ExpiryStatus.EXPIRED -> {
                expired++
                expiredValue += med.totalCostValue
            }
            else -> Unit
        }
    }

    val dayFormat = SimpleDateFormat("yyyyMMdd", Locale.ENGLISH)
    val shortDayLabel = SimpleDateFormat("MM/dd", Locale.ENGLISH)
    val todayKey = dayFormat.format(Date(nowMillis))

    var totalSalesRevenue = 0.0
    var totalSalesProfit = 0.0
    var todayRevenue = 0.0
    var todayCount = 0
    var completedInvoicesCount = 0
    var voidedInvoicesCount = 0

    val revenueByDay = mutableMapOf<String, Double>()
    val unitsByDay = mutableMapOf<String, Int>()
    val topMedMap = mutableMapOf<String, TopSellingMedicineItem>()

    for (invWithItems in invoices) {
        val inv = invWithItems.invoice
        if (inv.isVoided) {
            voidedInvoicesCount++
            continue
        }
        completedInvoicesCount++
        totalSalesRevenue += inv.netTotal
        totalSalesProfit += inv.totalProfit
        val dayKey = dayFormat.format(Date(inv.createdAtMillis))
        revenueByDay[dayKey] = (revenueByDay[dayKey] ?: 0.0) + inv.netTotal
        unitsByDay[dayKey] = (unitsByDay[dayKey] ?: 0) + inv.totalUnits
        if (dayKey == todayKey) {
            todayRevenue += inv.netTotal
            todayCount++
        }
        for (item in invWithItems.items) {
            val prev = topMedMap[item.medicineName]
            topMedMap[item.medicineName] = TopSellingMedicineItem(
                name = item.medicineName,
                unitsSold = (prev?.unitsSold ?: 0) + item.quantity,
                revenue = (prev?.revenue ?: 0.0) + item.lineTotal,
                profit = (prev?.profit ?: 0.0) + item.lineProfit,
            )
        }
    }

    val last7Days = (6 downTo 0).map { daysAgo ->
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -daysAgo)
        }
        val key = dayFormat.format(cal.time)
        DailySalesPoint(
            label = if (daysAgo == 0) "اليوم" else shortDayLabel.format(cal.time),
            revenue = revenueByDay[key] ?: 0.0,
            units = unitsByDay[key] ?: 0,
        )
    }

    val categoryTotals = medicines
        .groupBy { it.category }
        .map { (cat, list) ->
            Triple(cat, list.sumOf { it.quantity }, list.sumOf { it.totalSaleValue })
        }
        .sortedByDescending { it.third.takeIf { v -> v > 0.0 } ?: it.second.toDouble() }
        .take(6)

    val catDenom = categoryTotals.sumOf { it.third }.takeIf { it > 0.0 }
        ?: categoryTotals.sumOf { it.second }.toDouble().coerceAtLeast(1.0)
    val useValueShare = categoryTotals.any { it.third > 0.0 }

    val categoryBreakdown = categoryTotals.map { (cat, units, saleVal) ->
        val numerator = if (useValueShare) saleVal else units.toDouble()
        CategoryBreakdownItem(
            category = cat,
            units = units,
            saleValue = saleVal,
            share = (numerator / catDenom).toFloat().coerceIn(0f, 1f),
        )
    }

    val warehouseSummaries = medicines
        .groupBy { it.warehouseSection.ifBlank { "المستودع الرئيسي" } }
        .map { (section, list) ->
            WarehouseSummaryItem(
                sectionName = section,
                itemCount = list.size,
                totalUnits = list.sumOf { it.quantity },
                costValue = list.sumOf { it.totalCostValue },
                saleValue = list.sumOf { it.totalSaleValue },
                lowOrOutCount = list.count {
                    InventoryRules.classifyStockStatus(it.quantity, it.minThreshold) != StockStatus.IN_STOCK
                },
            )
        }
        .sortedByDescending { it.saleValue }

    val topSelling = topMedMap.values.sortedByDescending { it.revenue }.take(5)

    return DashboardMetrics(
        totalMedicines = medicines.size,
        totalUnits = totalUnits,
        lowStockCount = lowStock,
        outOfStockCount = outOfStock,
        expiringSoonCount = expiringSoon,
        expiringWithin30DaysCount = expiring30,
        expiredCount = expired,
        inventoryCostValue = InvoiceCalculator.roundCurrency(inventoryCost),
        inventorySaleValue = InvoiceCalculator.roundCurrency(inventorySale),
        expectedInventoryProfit = InvoiceCalculator.roundCurrency(inventorySale - inventoryCost),
        totalInvoices = completedInvoicesCount,
        voidedInvoices = voidedInvoicesCount,
        totalSalesRevenue = InvoiceCalculator.roundCurrency(totalSalesRevenue),
        totalSalesProfit = InvoiceCalculator.roundCurrency(totalSalesProfit),
        todaySalesRevenue = InvoiceCalculator.roundCurrency(todayRevenue),
        todayInvoicesCount = todayCount,
        expiredStockValue = InvoiceCalculator.roundCurrency(expiredValue),
    ) to AnalyticsSnapshot(
        last7DaysSales = last7Days,
        categoryBreakdown = categoryBreakdown,
        warehouseSummaries = warehouseSummaries,
        topSellingMedicines = topSelling,
    )
}
