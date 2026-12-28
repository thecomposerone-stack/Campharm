package com.example.data.repo

import android.content.Context
import androidx.room.withTransaction
import com.example.data.PharmacyDatabase
import com.example.data.model.Invoice
import com.example.data.model.InvoiceItem
import com.example.data.model.InvoiceStatus
import com.example.data.model.Medicine
import com.example.data.model.PharmacySettings
import com.example.data.model.StockMovement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupRestoreSummary(
    val medicinesCount: Int,
    val invoicesCount: Int,
    val movementsCount: Int,
    val pharmacyName: String = "",
)

data class BackupPreview(
    val medicinesCount: Int,
    val invoicesCount: Int,
    val movementsCount: Int,
    val pharmacyName: String,
    val exportedAtMillis: Long,
    val jsonText: String,
)

class ReportRepository(
    private val database: PharmacyDatabase,
) {
    private val medicineDao = database.medicineDao()
    private val movementDao = database.stockMovementDao()
    private val invoiceDao = database.invoiceDao()
    private val authDao = database.authDao()

    suspend fun exportInventoryCsv(context: Context): RepoResult<File> = withContext(Dispatchers.IO) {
        return@withContext try {
            val medicines = medicineDao.getAllMedicinesSnapshot()
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.ENGLISH).format(Date())
            val file = File(dir, "pharmacy_inventory_valuation_$timestamp.csv")

            val sb = StringBuilder()
            sb.append('\uFEFF')
            sb.appendLine("الاسم,المادة الفعالة,الباركود,التصنيف,الشكل الدوائي,المستودع,الرف,التشغيلة,الكمية,حد التنبيه,سعر التكلفة,سعر البيع,إجمالي التكلفة,القيمة البيعية,الربح المتوقع,تاريخ الانتهاء,الحالة")
            for (med in medicines) {
                val fields = listOf(
                    med.name,
                    med.scientificName,
                    med.barcode,
                    med.category,
                    med.dosageForm,
                    med.warehouseSection,
                    med.shelfLocation,
                    med.batchNumber,
                    med.quantity.toString(),
                    med.minThreshold.toString(),
                    String.format(Locale.ENGLISH, "%.2f", med.costPrice),
                    String.format(Locale.ENGLISH, "%.2f", med.salePrice),
                    String.format(Locale.ENGLISH, "%.2f", med.totalCostValue),
                    String.format(Locale.ENGLISH, "%.2f", med.totalSaleValue),
                    String.format(Locale.ENGLISH, "%.2f", med.totalSaleValue - med.totalCostValue),
                    med.formattedExpiryDate(),
                    med.stockStatus.labelAr,
                ).map { value -> "\"${value.replace("\"", "\"\"")}\"" }
                sb.appendLine(fields.joinToString(","))
            }
            file.writeText(sb.toString(), Charsets.UTF_8)
            RepoResult.Success(file)
        } catch (e: Exception) {
            RepoResult.Error("تعذر تصدير تقرير الجرد: ${e.localizedMessage ?: "خطأ"}")
        }
    }

    suspend fun exportSalesReportCsv(context: Context): RepoResult<File> = withContext(Dispatchers.IO) {
        return@withContext try {
            val invoices = invoiceDao.getAllInvoicesSnapshot()
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.ENGLISH).format(Date())
            val file = File(dir, "pharmacy_sales_invoices_$timestamp.csv")

            val sb = StringBuilder()
            sb.append('\uFEFF')
            sb.appendLine("رقم الفاتورة,الحالة,التاريخ,العميل,طريقة القيد,عدد الوحدات,المجموع الفرعي,الخصم,الصافي,التكلفة,الربح,ملاحظات")
            for (invWithItems in invoices) {
                val inv = invWithItems.invoice
                val fields = listOf(
                    inv.invoiceNumber,
                    inv.invoiceStatus.labelAr,
                    inv.formattedDateTime(),
                    inv.customerName.ifBlank { "عميل مباشر" },
                    inv.paymentMethod,
                    inv.totalUnits.toString(),
                    String.format(Locale.ENGLISH, "%.2f", inv.subtotal),
                    String.format(Locale.ENGLISH, "%.2f", inv.discountAmount),
                    String.format(Locale.ENGLISH, "%.2f", inv.netTotal),
                    String.format(Locale.ENGLISH, "%.2f", inv.totalCost),
                    String.format(Locale.ENGLISH, "%.2f", inv.totalProfit),
                    inv.note,
                ).map { value -> "\"${value.replace("\"", "\"\"")}\"" }
                sb.appendLine(fields.joinToString(","))
            }
            file.writeText(sb.toString(), Charsets.UTF_8)
            RepoResult.Success(file)
        } catch (e: Exception) {
            RepoResult.Error("تعذر تصدير تقرير المبيعات: ${e.localizedMessage ?: "خطأ"}")
        }
    }

    /**
     * Generates a self-verifying JSON backup containing medicines, invoices, invoice items,
     * and movement audit logs with a SHA-256 payload checksum to prevent corrupted restores.
     */
    suspend fun createBackupJsonString(): RepoResult<String> = withContext(Dispatchers.IO) {
        return@withContext try {
            val medicines = medicineDao.getAllMedicinesSnapshot()
            val invoices = invoiceDao.getAllInvoicesSnapshot()
            val movements = movementDao.getAllMovementsSnapshot()
            val settings = authDao.getPharmacySettings()

            val payload = JSONObject().apply {
                // Only safe non-credential pharmacy metadata is exported; user password hashes remain device-local.
                if (settings != null && settings.pharmacyName.isNotBlank()) {
                    put("pharmacySettings", JSONObject().apply {
                        put("pharmacyName", settings.pharmacyName)
                    })
                }
                put("medicines", JSONArray().apply {
                    medicines.forEach { m ->
                        put(JSONObject().apply {
                            put("id", m.id)
                            put("name", m.name)
                            put("scientificName", m.scientificName)
                            put("barcode", m.barcode)
                            put("category", m.category)
                            put("dosageForm", m.dosageForm)
                            put("manufacturer", m.manufacturer)
                            put("supplier", m.supplier)
                            put("costPrice", m.costPrice)
                            put("salePrice", m.salePrice)
                            put("quantity", m.quantity)
                            put("minThreshold", m.minThreshold)
                            put("unitLabel", m.unitLabel)
                            put("warehouseSection", m.warehouseSection)
                            put("shelfLocation", m.shelfLocation)
                            put("batchNumber", m.batchNumber)
                            if (m.expiryDateMillis != null) put("expiryDateMillis", m.expiryDateMillis)
                            if (m.lastAuditMillis != null) put("lastAuditMillis", m.lastAuditMillis)
                            put("notes", m.notes)
                            put("createdAtMillis", m.createdAtMillis)
                            put("updatedAtMillis", m.updatedAtMillis)
                        })
                    }
                })
                put("invoices", JSONArray().apply {
                    invoices.forEach { iw ->
                        val inv = iw.invoice
                        put(JSONObject().apply {
                            put("id", inv.id)
                            put("invoiceNumber", inv.invoiceNumber)
                            put("customerName", inv.customerName)
                            put("paymentMethod", inv.paymentMethod)
                            put("totalUnits", inv.totalUnits)
                            put("subtotal", inv.subtotal)
                            put("discountAmount", inv.discountAmount)
                            put("netTotal", inv.netTotal)
                            put("totalCost", inv.totalCost)
                            put("totalProfit", inv.totalProfit)
                            put("note", inv.note)
                            put("status", inv.status)
                            if (inv.voidedAtMillis != null) put("voidedAtMillis", inv.voidedAtMillis)
                            put("voidReason", inv.voidReason)
                            put("createdByName", inv.createdByName)
                            put("createdAtMillis", inv.createdAtMillis)
                            put("items", JSONArray().apply {
                                iw.items.forEach { it ->
                                    put(JSONObject().apply {
                                        put("medicineId", it.medicineId)
                                        put("medicineName", it.medicineName)
                                        put("barcode", it.barcode)
                                        put("unitLabel", it.unitLabel)
                                        put("warehouseSection", it.warehouseSection)
                                        put("quantity", it.quantity)
                                        put("unitCostPrice", it.unitCostPrice)
                                        put("unitSalePrice", it.unitSalePrice)
                                        put("lineTotal", it.lineTotal)
                                        put("lineProfit", it.lineProfit)
                                    })
                                }
                            })
                        })
                    }
                })
                put("movements", JSONArray().apply {
                    movements.forEach { mv ->
                        put(JSONObject().apply {
                            put("id", mv.id)
                            put("medicineId", mv.medicineId)
                            put("medicineName", mv.medicineName)
                            put("barcode", mv.barcode)
                            put("type", mv.type)
                            put("quantityDelta", mv.quantityDelta)
                            put("quantityBefore", mv.quantityBefore)
                            put("quantityAfter", mv.quantityAfter)
                            put("unitPrice", mv.unitPrice)
                            put("totalValue", mv.totalValue)
                            put("invoiceNumber", mv.invoiceNumber)
                            put("note", mv.note)
                            put("createdByName", mv.createdByName)
                            put("timestampMillis", mv.timestampMillis)
                        })
                    }
                })
            }

            val payloadString = payload.toString()
            val envelope = JSONObject().apply {
                put("schemaVersion", BACKUP_SCHEMA_VERSION)
                put("app", "pharmacy_erp")
                put("exportedAtMillis", System.currentTimeMillis())
                put("sha256", sha256Hex(payloadString))
                put("payload", payloadString)
            }
            RepoResult.Success(envelope.toString(2))
        } catch (e: Exception) {
            RepoResult.Error("تعذر إنشاء النسخة الاحتياطية: ${e.localizedMessage ?: "خطأ"}")
        }
    }

    /**
     * Validates schema + SHA-256 checksum and returns summary counts without modifying the database,
     * allowing the UI to display a clear confirmation dialog before replacing records.
     */
    suspend fun inspectBackupJson(jsonText: String): RepoResult<BackupPreview> =
        withContext(Dispatchers.IO) {
            return@withContext try {
                val envelope = JSONObject(jsonText)
                val schema = envelope.optInt("schemaVersion", -1)
                if (schema != BACKUP_SCHEMA_VERSION || envelope.optString("app") != "pharmacy_erp") {
                    return@withContext RepoResult.Error("ملف النسخة الاحتياطية غير صالح أو غير متوافق")
                }
                val payloadString = envelope.getString("payload")
                val expectedHash = envelope.getString("sha256")
                if (sha256Hex(payloadString) != expectedHash) {
                    return@withContext RepoResult.Error("فشل التحقق من سلامة الملف (البيانات تالفة أو معدّلة)")
                }
                val payload = JSONObject(payloadString)
                val medArray = payload.getJSONArray("medicines")
                val invArray = payload.getJSONArray("invoices")
                val mvArray = payload.getJSONArray("movements")
                val pharmacyName = payload.optJSONObject("pharmacySettings")?.optString("pharmacyName", "").orEmpty()
                RepoResult.Success(
                    BackupPreview(
                        medicinesCount = medArray.length(),
                        invoicesCount = invArray.length(),
                        movementsCount = mvArray.length(),
                        pharmacyName = pharmacyName,
                        exportedAtMillis = envelope.optLong("exportedAtMillis", 0L),
                        jsonText = jsonText,
                    ),
                )
            } catch (e: Exception) {
                RepoResult.Error("تعذر قراءة ملف النسخة الاحتياطية: ${e.localizedMessage ?: "ملف غير صالح"}")
            }
        }

    /**
     * Validates schema + SHA-256 checksum BEFORE opening the database transaction,
     * then atomically replaces local data so partial/corrupted files never erase records.
     */
    suspend fun restoreFromBackupJson(jsonText: String): RepoResult<BackupRestoreSummary> =
        withContext(Dispatchers.IO) {
            return@withContext try {
                val envelope = JSONObject(jsonText)
                val schema = envelope.optInt("schemaVersion", -1)
                if (schema != BACKUP_SCHEMA_VERSION || envelope.optString("app") != "pharmacy_erp") {
                    return@withContext RepoResult.Error("ملف النسخة الاحتياطية غير صالح أو غير متوافق")
                }
                val payloadString = envelope.getString("payload")
                val expectedHash = envelope.getString("sha256")
                if (sha256Hex(payloadString) != expectedHash) {
                    return@withContext RepoResult.Error("فشل التحقق من سلامة الملف (البيانات تالفة أو معدّلة)")
                }

                val payload = JSONObject(payloadString)
                val restoredPharmacyName = payload.optJSONObject("pharmacySettings")
                    ?.optString("pharmacyName", "")
                    ?.trim()
                    .orEmpty()
                val medArray = payload.getJSONArray("medicines")
                val invArray = payload.getJSONArray("invoices")
                val mvArray = payload.getJSONArray("movements")

                val medicines = (0 until medArray.length()).map { i ->
                    val o = medArray.getJSONObject(i)
                    Medicine(
                        id = o.getLong("id"),
                        name = o.getString("name"),
                        scientificName = o.optString("scientificName", ""),
                        barcode = o.getString("barcode"),
                        category = o.optString("category", ""),
                        dosageForm = o.optString("dosageForm", ""),
                        manufacturer = o.optString("manufacturer", ""),
                        supplier = o.optString("supplier", ""),
                        costPrice = o.optDouble("costPrice", 0.0),
                        salePrice = o.optDouble("salePrice", 0.0),
                        quantity = o.optInt("quantity", 0),
                        minThreshold = o.optInt("minThreshold", 5),
                        unitLabel = o.optString("unitLabel", "علبة"),
                        warehouseSection = o.optString("warehouseSection", "المستودع الرئيسي"),
                        shelfLocation = o.optString("shelfLocation", ""),
                        batchNumber = o.optString("batchNumber", ""),
                        expiryDateMillis = if (o.has("expiryDateMillis")) o.getLong("expiryDateMillis") else null,
                        lastAuditMillis = if (o.has("lastAuditMillis")) o.getLong("lastAuditMillis") else null,
                        notes = o.optString("notes", ""),
                        createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                        updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis()),
                    )
                }

                val invoicesWithDraftItems = (0 until invArray.length()).map { i ->
                    val o = invArray.getJSONObject(i)
                    val inv = Invoice(
                        id = o.getLong("id"),
                        invoiceNumber = o.getString("invoiceNumber"),
                        customerName = o.optString("customerName", ""),
                        paymentMethod = o.optString("paymentMethod", "نقدي"),
                        totalUnits = o.optInt("totalUnits", 0),
                        subtotal = o.optDouble("subtotal", 0.0),
                        discountAmount = o.optDouble("discountAmount", 0.0),
                        netTotal = o.optDouble("netTotal", 0.0),
                        totalCost = o.optDouble("totalCost", 0.0),
                        totalProfit = o.optDouble("totalProfit", 0.0),
                        note = o.optString("note", ""),
                        status = o.optString("status", InvoiceStatus.COMPLETED.name),
                        voidedAtMillis = if (o.has("voidedAtMillis")) o.getLong("voidedAtMillis") else null,
                        voidReason = o.optString("voidReason", ""),
                        createdByName = o.optString("createdByName", ""),
                        createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                    )
                    val itemsJson = o.getJSONArray("items")
                    val items = (0 until itemsJson.length()).map { j ->
                        val io = itemsJson.getJSONObject(j)
                        InvoiceItem(
                            invoiceId = inv.id,
                            medicineId = io.getLong("medicineId"),
                            medicineName = io.getString("medicineName"),
                            barcode = io.getString("barcode"),
                            unitLabel = io.optString("unitLabel", "علبة"),
                            warehouseSection = io.optString("warehouseSection", ""),
                            quantity = io.getInt("quantity"),
                            unitCostPrice = io.getDouble("unitCostPrice"),
                            unitSalePrice = io.getDouble("unitSalePrice"),
                            lineTotal = io.getDouble("lineTotal"),
                            lineProfit = io.getDouble("lineProfit"),
                        )
                    }
                    inv to items
                }

                val movements = (0 until mvArray.length()).map { i ->
                    val o = mvArray.getJSONObject(i)
                    StockMovement(
                        id = o.getLong("id"),
                        medicineId = o.getLong("medicineId"),
                        medicineName = o.getString("medicineName"),
                        barcode = o.getString("barcode"),
                        type = o.getString("type"),
                        quantityDelta = o.getInt("quantityDelta"),
                        quantityBefore = o.getInt("quantityBefore"),
                        quantityAfter = o.getInt("quantityAfter"),
                        unitPrice = o.optDouble("unitPrice", 0.0),
                        totalValue = o.optDouble("totalValue", 0.0),
                        invoiceNumber = o.optString("invoiceNumber", ""),
                        note = o.optString("note", ""),
                        createdByName = o.optString("createdByName", ""),
                        timestampMillis = o.optLong("timestampMillis", System.currentTimeMillis()),
                    )
                }

                // Atomic replace inside Room transaction
                database.withTransaction {
                    invoiceDao.deleteAllInvoices()
                    movementDao.deleteAllMovements()
                    medicineDao.deleteAllMedicines()

                    medicineDao.insertAllReplace(medicines)
                    invoicesWithDraftItems.forEach { (inv, items) ->
                        val insertedId = invoiceDao.insertInvoice(inv)
                        invoiceDao.insertInvoiceItems(items.map { it.copy(invoiceId = insertedId) })
                    }
                    movementDao.insertMovements(movements)
                    if (restoredPharmacyName.isNotBlank()) {
                        val existingSettings = authDao.getPharmacySettings()
                        authDao.upsertPharmacySettings(
                            (existingSettings ?: PharmacySettings()).copy(
                                id = 1,
                                pharmacyName = restoredPharmacyName,
                            ),
                        )
                    }
                }

                RepoResult.Success(
                    BackupRestoreSummary(
                        medicinesCount = medicines.size,
                        invoicesCount = invoicesWithDraftItems.size,
                        movementsCount = movements.size,
                        pharmacyName = restoredPharmacyName,
                    ),
                )
            } catch (e: Exception) {
                RepoResult.Error("تعذر استعادة النسخة الاحتياطية: ${e.localizedMessage ?: "ملف غير صالح"}")
            }
        }

    /**
     * Saves at most one automatic local backup per day inside app-private filesDir/auto_backups
     * and rotates old snapshots to keep only the last 7 daily files.
     */
    suspend fun saveAutoBackupIfDue(context: Context): RepoResult<File?> = withContext(Dispatchers.IO) {
        return@withContext try {
            val dir = File(context.filesDir, AUTO_BACKUP_DIR).apply { mkdirs() }
            val dateStamp = SimpleDateFormat("yyyyMMdd", Locale.ENGLISH).format(Date())
            val target = File(dir, "auto_backup_$dateStamp.json")
            if (target.exists() && target.length() > 0L) {
                return@withContext RepoResult.Success(null)
            }
            when (val res = createBackupJsonString()) {
                is RepoResult.Success -> {
                    target.writeText(res.value, Charsets.UTF_8)
                    val allFiles = dir.listFiles { f -> f.isFile && f.name.startsWith("auto_backup_") && f.name.endsWith(".json") }
                        ?.sortedByDescending { it.lastModified() }
                        .orEmpty()
                    allFiles.drop(MAX_AUTO_BACKUPS).forEach { it.delete() }
                    RepoResult.Success(target)
                }
                is RepoResult.Error -> res
            }
        } catch (e: Exception) {
            RepoResult.Error("تعذر حفظ النسخة التلقائية: ${e.localizedMessage ?: "خطأ"}")
        }
    }

    suspend fun getLatestAutoBackupMillis(context: Context): Long = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, AUTO_BACKUP_DIR)
            if (!dir.exists()) return@withContext 0L
            dir.listFiles { f -> f.isFile && f.name.startsWith("auto_backup_") && f.name.endsWith(".json") }
                ?.maxOfOrNull { it.lastModified() }
                ?: 0L
        }.getOrDefault(0L)
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val BACKUP_SCHEMA_VERSION = 1
        private const val AUTO_BACKUP_DIR = "auto_backups"
        private const val MAX_AUTO_BACKUPS = 7
    }
}
