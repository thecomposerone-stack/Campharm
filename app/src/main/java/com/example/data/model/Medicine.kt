package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@Entity(
    tableName = "medicines",
    indices = [
        Index(value = ["barcode"], unique = true),
        Index(value = ["name"]),
        Index(value = ["expiryDateMillis"]),
    ],
)
data class Medicine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val scientificName: String = "",
    val barcode: String,
    val category: String = MedicineCategory.GENERAL.labelAr,
    val dosageForm: String = DosageForm.TABLETS.labelAr,
    val manufacturer: String = "",
    val supplier: String = "",
    val costPrice: Double = 0.0,
    val salePrice: Double = 0.0,
    val quantity: Int = 0,
    val minThreshold: Int = 5,
    val unitLabel: String = "علبة",
    val warehouseSection: String = WarehouseSection.MAIN.labelAr,
    val shelfLocation: String = "",
    val batchNumber: String = "",
    val expiryDateMillis: Long? = null,
    val lastAuditMillis: Long? = null,
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
) {
    val stockStatus: StockStatus
        get() = when {
            quantity <= 0 -> StockStatus.OUT_OF_STOCK
            quantity <= minThreshold -> StockStatus.LOW_STOCK
            else -> StockStatus.IN_STOCK
        }

    val unitProfit: Double
        get() = salePrice - costPrice

    val profitMarginPercent: Double
        get() = if (salePrice > 0.0) ((salePrice - costPrice) / salePrice) * 100.0 else 0.0

    val totalCostValue: Double
        get() = costPrice * quantity.coerceAtLeast(0)

    val totalSaleValue: Double
        get() = salePrice * quantity.coerceAtLeast(0)

    fun expiryStatus(nowMillis: Long = System.currentTimeMillis()): ExpiryStatus {
        val exp = expiryDateMillis ?: return ExpiryStatus.UNKNOWN
        val daysLeft = TimeUnit.MILLISECONDS.toDays(exp - nowMillis)
        return when {
            exp < nowMillis -> ExpiryStatus.EXPIRED
            daysLeft <= EXPIRING_SOON_DAYS -> ExpiryStatus.EXPIRING_SOON
            else -> ExpiryStatus.VALID
        }
    }

    fun daysUntilExpiry(nowMillis: Long = System.currentTimeMillis()): Long? {
        val exp = expiryDateMillis ?: return null
        return TimeUnit.MILLISECONDS.toDays(exp - nowMillis)
    }

    fun formattedExpiryDate(): String {
        val exp = expiryDateMillis ?: return "غير محدد"
        return SimpleDateFormat("yyyy/MM/dd", Locale.ENGLISH).format(Date(exp))
    }

    companion object {
        const val EXPIRING_SOON_DAYS = 60L
    }
}

enum class WarehouseSection(val labelAr: String) {
    MAIN("المستودع الرئيسي"),
    FRONT_SHELVES("الرفوف الأمامية"),
    COLD_STORAGE("الثلاجة الطبية"),
    CONTROLLED("قسم الخاضع للرقابة"),
    RESERVE("مخزن الاحتياط"),
}

enum class StockStatus(val labelAr: String) {
    IN_STOCK("متوفر"),
    LOW_STOCK("منخفض"),
    OUT_OF_STOCK("نفد"),
}

enum class ExpiryStatus(val labelAr: String) {
    VALID("صالح"),
    EXPIRING_SOON("قريب الانتهاء"),
    EXPIRED("منتهي"),
    UNKNOWN("غير محدد"),
}

enum class DosageForm(val labelAr: String) {
    TABLETS("أقراص"),
    CAPSULES("كبسولات"),
    SYRUP("شراب"),
    INJECTION("حقن"),
    CREAM("كريم / مرهم"),
    DROPS("قطرات"),
    SPRAY("بخاخ"),
    SACHETS("أكياس"),
    SUPPLIES("مستلزمات طبية"),
}

enum class MedicineCategory(val labelAr: String) {
    GENERAL("عام"),
    ANTIBIOTICS("مضادات حيوية"),
    PAINKILLERS("مسكنات وخافضات حرارة"),
    COLD_FLU("نزلات البرد والإنفلونزا"),
    DIGESTIVE("الجهاز الهضمي"),
    CARDIO("القلب والضغط"),
    DIABETES("السكري"),
    VITAMINS("فيتامينات ومكملات"),
    DERMA("الجلدية والتجميل"),
    PEDIATRIC("أطفال"),
    CHRONIC("أمراض مزمنة"),
    FIRST_AID("إسعافات أولية"),
}
