package com.example.data.model

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Entity(
    tableName = "invoices",
    indices = [
        Index(value = ["invoiceNumber"], unique = true),
        Index(value = ["createdAtMillis"]),
    ],
)
data class Invoice(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val invoiceNumber: String,
    val customerName: String = "",
    val paymentMethod: String = PaymentMethod.CASH.labelAr,
    val totalUnits: Int = 0,
    val subtotal: Double = 0.0,
    val discountAmount: Double = 0.0,
    val netTotal: Double = 0.0,
    val totalCost: Double = 0.0,
    val totalProfit: Double = 0.0,
    val note: String = "",
    val status: String = InvoiceStatus.COMPLETED.name,
    val voidedAtMillis: Long? = null,
    val voidReason: String = "",
    val createdByName: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
) {
    val invoiceStatus: InvoiceStatus
        get() = InvoiceStatus.entries.firstOrNull { it.name == status } ?: InvoiceStatus.COMPLETED

    val isVoided: Boolean
        get() = invoiceStatus == InvoiceStatus.VOIDED

    fun formattedDateTime(): String {
        return SimpleDateFormat("yyyy/MM/dd  HH:mm", Locale.ENGLISH).format(Date(createdAtMillis))
    }

    fun formattedDate(): String {
        return SimpleDateFormat("yyyy/MM/dd", Locale.ENGLISH).format(Date(createdAtMillis))
    }

    fun formattedTimeAr(): String {
        val hhmm = SimpleDateFormat("hh:mm", Locale.ENGLISH).format(Date(createdAtMillis))
        val amPm = SimpleDateFormat("a", Locale.ENGLISH).format(Date(createdAtMillis))
        val period = if (amPm.equals("AM", ignoreCase = true)) "ص" else "م"
        return "$hhmm $period"
    }
}

enum class InvoiceStatus(val labelAr: String) {
    COMPLETED("مكتملة"),
    VOIDED("ملغاة / مرتجعة"),
}

@Entity(
    tableName = "invoice_items",
    foreignKeys = [
        ForeignKey(
            entity = Invoice::class,
            parentColumns = ["id"],
            childColumns = ["invoiceId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["invoiceId"]),
        Index(value = ["medicineId"]),
    ],
)
data class InvoiceItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val invoiceId: Long,
    val medicineId: Long,
    val medicineName: String,
    val barcode: String,
    val unitLabel: String = "علبة",
    val warehouseSection: String = "",
    val quantity: Int,
    val unitCostPrice: Double,
    val unitSalePrice: Double,
    val lineTotal: Double,
    val lineProfit: Double,
)

data class InvoiceWithItems(
    @Embedded val invoice: Invoice,
    @Relation(
        parentColumn = "id",
        entityColumn = "invoiceId",
    )
    val items: List<InvoiceItem>,
)

enum class PaymentMethod(val labelAr: String) {
    CASH("نقدي"),
    CARD_RECORD("بطاقة (قيد)"),
    TRANSFER("تحويل بنكي"),
    INSURANCE("تأمين"),
    CREDIT("آجل"),
}
