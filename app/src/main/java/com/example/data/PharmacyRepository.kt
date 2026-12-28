package com.example.data

import android.content.Context
import androidx.room.withTransaction
import com.example.data.model.DosageForm
import com.example.data.model.Invoice
import com.example.data.model.InvoiceItem
import com.example.data.model.InvoiceWithItems
import com.example.data.model.Medicine
import com.example.data.model.MedicineCategory
import com.example.data.model.MovementType
import com.example.data.model.PaymentMethod
import com.example.data.model.PharmacySettings
import com.example.data.model.StockMovement
import com.example.data.model.UserSummary
import com.example.data.model.WarehouseSection
import com.example.data.repo.AuthRepository
import com.example.data.repo.BackupRestoreSummary
import com.example.data.repo.DispenseRequestItem
import com.example.data.repo.MedicineRepository
import com.example.data.repo.RepoResult
import com.example.data.repo.ReportRepository
import com.example.data.repo.SalesInvoiceRepository
import com.example.data.repo.StockMovementRepository
import com.example.domain.Permission
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Clean facade delegating to specialized repositories:
 * [MedicineRepository], [SalesInvoiceRepository], [StockMovementRepository],
 * [ReportRepository], and [AuthRepository].
 */
class PharmacyRepository(
    private val database: PharmacyDatabase,
    val medicines: MedicineRepository = MedicineRepository(database),
    val sales: SalesInvoiceRepository = SalesInvoiceRepository(database),
    val movements: StockMovementRepository = StockMovementRepository(database),
    val reports: ReportRepository = ReportRepository(database),
    val auth: AuthRepository = AuthRepository(database),
) {
    val allMedicines: Flow<List<Medicine>> = medicines.allMedicines
    val allMovements: Flow<List<StockMovement>> = movements.allMovements
    val allInvoices: Flow<List<InvoiceWithItems>> = sales.allInvoices
    val allUsers: Flow<List<UserSummary>> = auth.allUsers
    val hasAdminAccount: Flow<Boolean> = auth.hasAdminAccount
    val pharmacySettings: Flow<PharmacySettings> = auth.pharmacySettings

    fun observeMovementsForMedicine(medicineId: Long): Flow<List<StockMovement>> =
        movements.observeMovementsForMedicine(medicineId)

    suspend fun findByBarcode(rawBarcode: String): Medicine? = medicines.findByBarcode(rawBarcode)

    suspend fun addMedicine(
        medicine: Medicine,
        actor: UserSummary? = null,
    ): RepoResult<Long> {
        if (actor != null && !actor.hasPermission(Permission.MANAGE_INVENTORY)) {
            return RepoResult.Error("ليس لديك صلاحية إضافة أصناف جديدة")
        }
        return medicines.addMedicine(medicine, actorName = actor?.displayName.orEmpty())
    }

    suspend fun updateMedicine(
        medicine: Medicine,
        actor: UserSummary? = null,
    ): RepoResult<Unit> {
        if (actor != null) {
            if (!actor.hasPermission(Permission.MANAGE_INVENTORY)) {
                return RepoResult.Error("ليس لديك صلاحية تعديل بيانات الأدوية")
            }
            val current = database.medicineDao().getMedicineById(medicine.id)
            if (current != null &&
                (current.costPrice != medicine.costPrice || current.salePrice != medicine.salePrice) &&
                !actor.hasPermission(Permission.ADJUST_PRICES)
            ) {
                return RepoResult.Error("ليس لديك صلاحية تعديل الأسعار")
            }
        }
        return medicines.updateMedicine(medicine, actorName = actor?.displayName.orEmpty())
    }

    suspend fun restockMedicine(
        medicineId: Long,
        amountToAdd: Int,
        note: String = "",
        actor: UserSummary? = null,
    ): RepoResult<Int> {
        if (actor != null && !actor.hasPermission(Permission.MANAGE_INVENTORY)) {
            return RepoResult.Error("ليس لديك صلاحية توريد المخزون")
        }
        return medicines.restockMedicine(medicineId, amountToAdd, note, actorName = actor?.displayName.orEmpty())
    }

    suspend fun adjustStock(
        medicineId: Long,
        newQuantity: Int,
        note: String = "",
        actor: UserSummary? = null,
    ): RepoResult<Int> {
        if (actor != null && !actor.hasPermission(Permission.MANAGE_INVENTORY)) {
            return RepoResult.Error("ليس لديك صلاحية تعديل الجرد")
        }
        return medicines.adjustStock(medicineId, newQuantity, note, actorName = actor?.displayName.orEmpty())
    }

    suspend fun deleteMedicine(
        medicine: Medicine,
        actor: UserSummary? = null,
    ): RepoResult<Unit> {
        if (actor != null && !actor.hasPermission(Permission.ADJUST_PRICES)) {
            return RepoResult.Error("حذف الأصناف يتطلب صلاحية تعديل الأسعار والحذف")
        }
        return medicines.deleteMedicine(medicine)
    }

    suspend fun sellSingleWithInvoice(
        medicineId: Long,
        quantity: Int,
        note: String = "بيع سريع",
        customerName: String = "",
        paymentMethod: PaymentMethod = PaymentMethod.CASH,
        actor: UserSummary? = null,
    ): RepoResult<InvoiceWithItems> {
        if (actor != null && !actor.hasPermission(Permission.SELL)) {
            return RepoResult.Error("ليس لديك صلاحية تنفيذ البيع وإصدار الفواتير")
        }
        return sales.confirmSaleAndCreateInvoice(
            items = listOf(DispenseRequestItem(medicineId, quantity)),
            customerName = customerName,
            paymentMethod = paymentMethod,
            discountAmount = 0.0,
            note = note,
            actorName = actor?.displayName.orEmpty(),
        )
    }

    suspend fun confirmSaleAndCreateInvoice(
        items: List<DispenseRequestItem>,
        customerName: String = "",
        paymentMethod: PaymentMethod = PaymentMethod.CASH,
        discountAmount: Double = 0.0,
        taxRatePercent: Double = 0.0,
        note: String = "",
        allowExpiredSale: Boolean = false,
        actor: UserSummary? = null,
    ): RepoResult<InvoiceWithItems> {
        if (actor != null && !actor.hasPermission(Permission.SELL)) {
            return RepoResult.Error("ليس لديك صلاحية تنفيذ البيع وإصدار الفواتير")
        }
        if (discountAmount > 0.0 && actor != null && !actor.hasPermission(Permission.APPLY_DISCOUNT)) {
            return RepoResult.Error("ليس لديك صلاحية منح خصم على الفاتورة")
        }
        return sales.confirmSaleAndCreateInvoice(
            items = items,
            customerName = customerName,
            paymentMethod = paymentMethod,
            discountAmount = discountAmount,
            taxRatePercent = taxRatePercent,
            note = note,
            allowExpiredSale = allowExpiredSale,
            actorName = actor?.displayName.orEmpty(),
        )
    }

    suspend fun voidInvoice(
        invoiceId: Long,
        reason: String = "",
        actor: UserSummary? = null,
    ): RepoResult<InvoiceWithItems> {
        if (actor != null && !actor.hasPermission(Permission.VOID_INVOICES)) {
            return RepoResult.Error("ليس لديك صلاحية إلغاء أو إرجاع الفواتير")
        }
        return sales.voidInvoice(invoiceId, reason, actorName = actor?.displayName.orEmpty())
    }

    suspend fun exportInventoryCsv(context: Context, actor: UserSummary? = null): RepoResult<File> {
        if (actor != null && !actor.hasPermission(Permission.EXPORT_BACKUP)) {
            return RepoResult.Error("ليس لديك صلاحية تصدير تقارير المخزون")
        }
        return reports.exportInventoryCsv(context)
    }

    suspend fun exportSalesReportCsv(context: Context, actor: UserSummary? = null): RepoResult<File> {
        if (actor != null && !actor.hasPermission(Permission.EXPORT_BACKUP)) {
            return RepoResult.Error("ليس لديك صلاحية تصدير تقارير المبيعات")
        }
        return reports.exportSalesReportCsv(context)
    }

    suspend fun createBackupJsonString(actor: UserSummary? = null): RepoResult<String> {
        if (actor != null && !actor.hasPermission(Permission.EXPORT_BACKUP)) {
            return RepoResult.Error("ليس لديك صلاحية إنشاء نسخة احتياطية")
        }
        return reports.createBackupJsonString()
    }

    suspend fun inspectBackupJson(
        jsonText: String,
        actor: UserSummary? = null,
    ): RepoResult<com.example.data.repo.BackupPreview> {
        if (actor != null && !actor.hasPermission(Permission.EXPORT_BACKUP)) {
            return RepoResult.Error("ليس لديك صلاحية استعادة النسخ الاحتياطية")
        }
        return reports.inspectBackupJson(jsonText)
    }

    suspend fun restoreFromBackupJson(
        jsonText: String,
        actor: UserSummary? = null,
    ): RepoResult<BackupRestoreSummary> {
        if (actor != null && !actor.hasPermission(Permission.EXPORT_BACKUP)) {
            return RepoResult.Error("ليس لديك صلاحية استعادة النسخ الاحتياطية")
        }
        return reports.restoreFromBackupJson(jsonText)
    }

    suspend fun loadSamplePharmacyData(): RepoResult<Int> = withContext(Dispatchers.IO) {
        val medicineDao = database.medicineDao()
        val movementDao = database.stockMovementDao()
        val invoiceDao = database.invoiceDao()
        if (medicineDao.getMedicinesCount() > 0) {
            return@withContext RepoResult.Error("توجد أدوية مسجلة بالفعل في المخزون")
        }

        fun daysFromNow(days: Int): Long {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, days)
            return cal.timeInMillis
        }

        val now = System.currentTimeMillis()
        val samples = listOf(
            Medicine(
                name = "باراسيتامول 500 ملغ",
                scientificName = "Paracetamol",
                barcode = "6281001001012",
                category = MedicineCategory.PAINKILLERS.labelAr,
                dosageForm = DosageForm.TABLETS.labelAr,
                manufacturer = "الدوائية",
                supplier = "مستودع الشفاء الطبي",
                costPrice = 7.50,
                salePrice = 12.00,
                quantity = 54,
                minThreshold = 15,
                unitLabel = "علبة",
                warehouseSection = WarehouseSection.FRONT_SHELVES.labelAr,
                shelfLocation = "A-01",
                batchNumber = "B2409A",
                expiryDateMillis = daysFromNow(420),
                lastAuditMillis = daysFromNow(-3),
                notes = "مسكن للألم وخافض حرارة",
                createdAtMillis = now - 5_000_000,
                updatedAtMillis = now - 5_000_000,
            ),
            Medicine(
                name = "أموكسيسيلين 500 ملغ",
                scientificName = "Amoxicillin",
                barcode = "6281001001029",
                category = MedicineCategory.ANTIBIOTICS.labelAr,
                dosageForm = DosageForm.CAPSULES.labelAr,
                manufacturer = "الحكمة للأدوية",
                supplier = "الشركة الوطنية للتوزيع",
                costPrice = 18.00,
                salePrice = 27.50,
                quantity = 8,
                minThreshold = 12,
                unitLabel = "علبة",
                warehouseSection = WarehouseSection.MAIN.labelAr,
                shelfLocation = "B-03",
                batchNumber = "AMX-884",
                expiryDateMillis = daysFromNow(180),
                lastAuditMillis = daysFromNow(-7),
                notes = "يُصرف بوصفة طبية فقط",
                createdAtMillis = now - 4_500_000,
                updatedAtMillis = now - 4_500_000,
            ),
            Medicine(
                name = "فيتامين د3 1000 وحدة",
                scientificName = "Cholecalciferol",
                barcode = "6281001001036",
                category = MedicineCategory.VITAMINS.labelAr,
                dosageForm = DosageForm.CAPSULES.labelAr,
                manufacturer = "نوفارتس",
                supplier = "مستودع الشفاء الطبي",
                costPrice = 32.00,
                salePrice = 48.00,
                quantity = 25,
                minThreshold = 8,
                unitLabel = "عبوة",
                warehouseSection = WarehouseSection.FRONT_SHELVES.labelAr,
                shelfLocation = "C-02",
                batchNumber = "VD-119",
                expiryDateMillis = daysFromNow(32),
                notes = "قريب الانتهاء - أولوية البيع (FEFO)",
                createdAtMillis = now - 4_000_000,
                updatedAtMillis = now - 4_000_000,
            ),
            Medicine(
                name = "شراب كحة للأطفال",
                scientificName = "Hedera Helix Extract",
                barcode = "6281001001043",
                category = MedicineCategory.PEDIATRIC.labelAr,
                dosageForm = DosageForm.SYRUP.labelAr,
                manufacturer = "سانوفي",
                supplier = "مستودع الأمل الدوائي",
                costPrice = 14.00,
                salePrice = 22.00,
                quantity = 0,
                minThreshold = 6,
                unitLabel = "زجاجة",
                warehouseSection = WarehouseSection.MAIN.labelAr,
                shelfLocation = "D-01",
                batchNumber = "SYR-502",
                expiryDateMillis = daysFromNow(260),
                notes = "يحتاج إعادة طلب توريد عاجل",
                createdAtMillis = now - 3_500_000,
                updatedAtMillis = now - 3_500_000,
            ),
            Medicine(
                name = "أوميبرازول 20 ملغ",
                scientificName = "Omeprazole",
                barcode = "6281001001050",
                category = MedicineCategory.DIGESTIVE.labelAr,
                dosageForm = DosageForm.CAPSULES.labelAr,
                manufacturer = "أسترازينيكا",
                supplier = "الشركة الوطنية للتوزيع",
                costPrice = 21.00,
                salePrice = 34.00,
                quantity = 34,
                minThreshold = 10,
                unitLabel = "علبة",
                warehouseSection = WarehouseSection.MAIN.labelAr,
                shelfLocation = "A-04",
                batchNumber = "OMP-302",
                expiryDateMillis = daysFromNow(510),
                lastAuditMillis = daysFromNow(-2),
                notes = "قبل الأكل بنصف ساعة",
                createdAtMillis = now - 3_000_000,
                updatedAtMillis = now - 3_000_000,
            ),
            Medicine(
                name = "أنسولين جلارجين (قلم)",
                scientificName = "Insulin Glargine",
                barcode = "6281001001074",
                category = MedicineCategory.DIABETES.labelAr,
                dosageForm = DosageForm.INJECTION.labelAr,
                manufacturer = "سانوفي",
                supplier = "مستودع الشفاء الطبي",
                costPrice = 92.00,
                salePrice = 128.00,
                quantity = 16,
                minThreshold = 6,
                unitLabel = "قلم",
                warehouseSection = WarehouseSection.COLD_STORAGE.labelAr,
                shelfLocation = "R-01",
                batchNumber = "INS-912",
                expiryDateMillis = daysFromNow(210),
                lastAuditMillis = daysFromNow(-1),
                notes = "يُحفظ مبرداً 2-8 درجات مئوية",
                createdAtMillis = now - 2_800_000,
                updatedAtMillis = now - 2_800_000,
            ),
            Medicine(
                name = "كريم مضاد حيوي موضعي",
                scientificName = "Fusidic Acid 2%",
                barcode = "6281001001067",
                category = MedicineCategory.DERMA.labelAr,
                dosageForm = DosageForm.CREAM.labelAr,
                manufacturer = "ليو فارما",
                supplier = "مستودع الأمل الدوائي",
                costPrice = 16.00,
                salePrice = 24.50,
                quantity = 4,
                minThreshold = 5,
                unitLabel = "أنبوب",
                warehouseSection = WarehouseSection.RESERVE.labelAr,
                shelfLocation = "E-02",
                batchNumber = "FUS-77",
                expiryDateMillis = daysFromNow(-12),
                notes = "منتهي الصلاحية - معزول للجرد",
                createdAtMillis = now - 2_500_000,
                updatedAtMillis = now - 2_500_000,
            ),
        )

        return@withContext try {
            database.withTransaction {
                val insertedMeds = samples.map { med ->
                    val id = medicineDao.insertMedicine(med)
                    movementDao.insertMovement(
                        StockMovement(
                            medicineId = id,
                            medicineName = med.name,
                            barcode = med.barcode,
                            type = MovementType.INITIAL.name,
                            quantityDelta = med.quantity,
                            quantityBefore = 0,
                            quantityAfter = med.quantity,
                            unitPrice = med.costPrice,
                            totalValue = med.costPrice * med.quantity,
                            note = "رصيد افتتاحي • ${med.warehouseSection}",
                            timestampMillis = med.createdAtMillis,
                        ),
                    )
                    med.copy(id = id)
                }

                val dayMs = 86_400_000L
                val seedInvoices = listOf(
                    Triple(daysFromNow(-4), "أحمد العتيبي" to PaymentMethod.CASH, listOf(insertedMeds[0] to 3, insertedMeds[2] to 1)),
                    Triple(daysFromNow(-2), "سارة القحطاني" to PaymentMethod.CARD_RECORD, listOf(insertedMeds[4] to 2, insertedMeds[5] to 1, insertedMeds[0] to 2)),
                    Triple(now - dayMs / 3, "عميل مباشر" to PaymentMethod.CASH, listOf(insertedMeds[1] to 2, insertedMeds[2] to 2, insertedMeds[0] to 1)),
                )

                seedInvoices.forEachIndexed { idx, (timeMillis, meta, lines) ->
                    val datePart = SimpleDateFormat("yyyyMMdd", Locale.ENGLISH).format(Date(timeMillis))
                    val invNum = "INV-$datePart-00${idx + 1}"
                    val subtotal = lines.sumOf { (m, q) -> m.salePrice * q }
                    val cost = lines.sumOf { (m, q) -> m.costPrice * q }
                    val units = lines.sumOf { it.second }
                    val invId = invoiceDao.insertInvoice(
                        Invoice(
                            invoiceNumber = invNum,
                            customerName = meta.first,
                            paymentMethod = meta.second.labelAr,
                            totalUnits = units,
                            subtotal = subtotal,
                            discountAmount = 0.0,
                            netTotal = subtotal,
                            totalCost = cost,
                            totalProfit = subtotal - cost,
                            note = "فاتورة بيع تجريبية",
                            createdAtMillis = timeMillis,
                        ),
                    )
                    invoiceDao.insertInvoiceItems(
                        lines.map { (med, qty) ->
                            val lt = med.salePrice * qty
                            val lc = med.costPrice * qty
                            InvoiceItem(
                                invoiceId = invId,
                                medicineId = med.id,
                                medicineName = med.name,
                                barcode = med.barcode,
                                unitLabel = med.unitLabel,
                                warehouseSection = med.warehouseSection,
                                quantity = qty,
                                unitCostPrice = med.costPrice,
                                unitSalePrice = med.salePrice,
                                lineTotal = lt,
                                lineProfit = lt - lc,
                            )
                        },
                    )
                    lines.forEach { (med, qty) ->
                        movementDao.insertMovement(
                            StockMovement(
                                medicineId = med.id,
                                medicineName = med.name,
                                barcode = med.barcode,
                                type = MovementType.DISPENSE.name,
                                quantityDelta = -qty,
                                quantityBefore = med.quantity + qty,
                                quantityAfter = med.quantity,
                                unitPrice = med.salePrice,
                                totalValue = med.salePrice * qty,
                                invoiceNumber = invNum,
                                note = "بيع • $invNum",
                                timestampMillis = timeMillis,
                            ),
                        )
                    }
                }
            }
            RepoResult.Success(samples.size)
        } catch (e: Exception) {
            RepoResult.Error("تعذر تحميل البيانات التجريبية: ${e.localizedMessage ?: ""}")
        }
    }
}
