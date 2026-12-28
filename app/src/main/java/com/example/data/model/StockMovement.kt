package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Entity(
    tableName = "stock_movements",
    indices = [
        Index(value = ["medicineId"]),
        Index(value = ["timestampMillis"]),
    ],
)
data class StockMovement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val medicineId: Long,
    val medicineName: String,
    val barcode: String,
    val type: String, // MovementType.name
    val quantityDelta: Int, // positive for restock/initial, negative for dispense/sale
    val quantityBefore: Int,
    val quantityAfter: Int,
    val unitPrice: Double = 0.0,
    val totalValue: Double = 0.0,
    val invoiceNumber: String = "",
    val note: String = "",
    val createdByName: String = "",
    val timestampMillis: Long = System.currentTimeMillis(),
) {
    val movementType: MovementType
        get() = MovementType.entries.firstOrNull { it.name == type } ?: MovementType.ADJUSTMENT

    fun formattedDateTime(): String {
        return SimpleDateFormat("yyyy/MM/dd  HH:mm", Locale.ENGLISH).format(Date(timestampMillis))
    }
}

enum class MovementType(val labelAr: String) {
    INITIAL("إضافة أولية"),
    RESTOCK("توريد للمستودع"),
    DISPENSE("بيع / صرف"),
    ADJUSTMENT("تعديل جرد"),
    RETURN("إرجاع / إلغاء فاتورة"),
    PRICE_CHANGE("تعديل سعر"),
}
