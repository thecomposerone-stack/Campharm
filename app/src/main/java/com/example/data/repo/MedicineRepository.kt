package com.example.data.repo

import androidx.room.withTransaction
import com.example.data.PharmacyDatabase
import com.example.data.model.Medicine
import com.example.data.model.MovementType
import com.example.data.model.StockMovement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class MedicineRepository(
    private val database: PharmacyDatabase,
) {
    private val medicineDao = database.medicineDao()
    private val movementDao = database.stockMovementDao()

    val allMedicines: Flow<List<Medicine>> = medicineDao.observeAllMedicines()

    fun observeMedicineById(id: Long): Flow<Medicine?> = medicineDao.observeMedicineById(id)

    suspend fun findByBarcode(rawBarcode: String): Medicine? {
        val normalized = rawBarcode.trim()
        if (normalized.isEmpty()) return null
        return medicineDao.getMedicineByBarcode(normalized)
    }

    suspend fun addMedicine(
        medicine: Medicine,
        actorName: String = "",
    ): RepoResult<Long> = withContext(Dispatchers.IO) {
        val cleanName = medicine.name.trim()
        val cleanBarcode = medicine.barcode.trim()
        if (cleanName.isEmpty()) {
            return@withContext RepoResult.Error("يرجى إدخال اسم الدواء")
        }
        if (cleanBarcode.isEmpty()) {
            return@withContext RepoResult.Error("يرجى إدخال أو مسح باركود الدواء")
        }
        if (medicine.quantity < 0) {
            return@withContext RepoResult.Error("الكمية لا يمكن أن تكون أقل من صفر")
        }

        val existing = medicineDao.getMedicineByBarcode(cleanBarcode)
        if (existing != null) {
            return@withContext RepoResult.Error("يوجد دواء مسجل بنفس الباركود: ${existing.name}")
        }

        return@withContext try {
            val now = System.currentTimeMillis()
            val cleanCost = medicine.costPrice.coerceAtLeast(0.0)
            val cleanSale = medicine.salePrice.coerceAtLeast(0.0)
            val newId = database.withTransaction {
                val id = medicineDao.insertMedicine(
                    medicine.copy(
                        name = cleanName,
                        barcode = cleanBarcode,
                        costPrice = cleanCost,
                        salePrice = cleanSale,
                        createdAtMillis = now,
                        updatedAtMillis = now,
                    ),
                )
                movementDao.insertMovement(
                    StockMovement(
                        medicineId = id,
                        medicineName = cleanName,
                        barcode = cleanBarcode,
                        type = MovementType.INITIAL.name,
                        quantityDelta = medicine.quantity,
                        quantityBefore = 0,
                        quantityAfter = medicine.quantity,
                        unitPrice = cleanCost,
                        totalValue = cleanCost * medicine.quantity,
                        note = buildString {
                            append(medicine.warehouseSection)
                            if (medicine.batchNumber.isNotBlank()) {
                                append(" • تشغيلة: ")
                                append(medicine.batchNumber)
                            }
                        },
                        createdByName = actorName,
                        timestampMillis = now,
                    ),
                )
                id
            }
            RepoResult.Success(newId)
        } catch (e: Exception) {
            RepoResult.Error("تعذر حفظ الدواء: ${e.localizedMessage ?: "خطأ غير معروف"}")
        }
    }

    suspend fun updateMedicine(
        medicine: Medicine,
        actorName: String = "",
    ): RepoResult<Unit> = withContext(Dispatchers.IO) {
        val cleanName = medicine.name.trim()
        val cleanBarcode = medicine.barcode.trim()
        if (cleanName.isEmpty() || cleanBarcode.isEmpty()) {
            return@withContext RepoResult.Error("الاسم والباركود مطلوبان")
        }

        val existingSameBarcode = medicineDao.getMedicineByBarcode(cleanBarcode)
        if (existingSameBarcode != null && existingSameBarcode.id != medicine.id) {
            return@withContext RepoResult.Error("الباركود مستخدم لدواء آخر: ${existingSameBarcode.name}")
        }

        return@withContext try {
            val now = System.currentTimeMillis()
            database.withTransaction {
                val current = medicineDao.getMedicineById(medicine.id)
                    ?: throw IllegalStateException("الدواء غير موجود")
                val updated = medicine.copy(
                    name = cleanName,
                    barcode = cleanBarcode,
                    costPrice = medicine.costPrice.coerceAtLeast(0.0),
                    salePrice = medicine.salePrice.coerceAtLeast(0.0),
                    quantity = medicine.quantity.coerceAtLeast(0),
                    updatedAtMillis = now,
                )
                medicineDao.updateMedicine(updated)

                if (current.quantity != updated.quantity) {
                    val delta = updated.quantity - current.quantity
                    movementDao.insertMovement(
                        StockMovement(
                            medicineId = updated.id,
                            medicineName = updated.name,
                            barcode = updated.barcode,
                            type = MovementType.ADJUSTMENT.name,
                            quantityDelta = delta,
                            quantityBefore = current.quantity,
                            quantityAfter = updated.quantity,
                            unitPrice = updated.costPrice,
                            totalValue = updated.costPrice * delta,
                            note = "تعديل كمية من بطاقة الدواء (${updated.warehouseSection})",
                            createdByName = actorName,
                            timestampMillis = now,
                        ),
                    )
                }

                // Sensitive audit entry for price modifications
                if (current.costPrice != updated.costPrice || current.salePrice != updated.salePrice) {
                    movementDao.insertMovement(
                        StockMovement(
                            medicineId = updated.id,
                            medicineName = updated.name,
                            barcode = updated.barcode,
                            type = MovementType.PRICE_CHANGE.name,
                            quantityDelta = 0,
                            quantityBefore = updated.quantity,
                            quantityAfter = updated.quantity,
                            unitPrice = updated.salePrice,
                            totalValue = 0.0,
                            note = "تكلفة: ${current.costPrice}←${updated.costPrice} | بيع: ${current.salePrice}←${updated.salePrice}",
                            createdByName = actorName,
                            timestampMillis = now + 1,
                        ),
                    )
                }
            }
            RepoResult.Success(Unit)
        } catch (e: Exception) {
            RepoResult.Error("تعذر تحديث البيانات: ${e.localizedMessage ?: "خطأ غير معروف"}")
        }
    }

    suspend fun restockMedicine(
        medicineId: Long,
        amountToAdd: Int,
        note: String = "",
        actorName: String = "",
    ): RepoResult<Int> = withContext(Dispatchers.IO) {
        if (amountToAdd <= 0) {
            return@withContext RepoResult.Error("يرجى إدخال كمية توريد أكبر من صفر")
        }
        return@withContext try {
            val now = System.currentTimeMillis()
            val afterQty = database.withTransaction {
                val current = medicineDao.getMedicineById(medicineId)
                    ?: throw IllegalStateException("الدواء غير موجود")
                val newQty = current.quantity + amountToAdd
                medicineDao.updateQuantity(medicineId, newQty, now)
                movementDao.insertMovement(
                    StockMovement(
                        medicineId = current.id,
                        medicineName = current.name,
                        barcode = current.barcode,
                        type = MovementType.RESTOCK.name,
                        quantityDelta = amountToAdd,
                        quantityBefore = current.quantity,
                        quantityAfter = newQty,
                        unitPrice = current.costPrice,
                        totalValue = current.costPrice * amountToAdd,
                        note = note.trim().ifEmpty { "توريد إلى ${current.warehouseSection}" },
                        createdByName = actorName,
                        timestampMillis = now,
                    ),
                )
                newQty
            }
            RepoResult.Success(afterQty)
        } catch (e: Exception) {
            RepoResult.Error("تعذر تنفيذ التوريد: ${e.localizedMessage ?: "خطأ غير معروف"}")
        }
    }

    suspend fun adjustStock(
        medicineId: Long,
        newQuantity: Int,
        note: String = "",
        actorName: String = "",
    ): RepoResult<Int> = withContext(Dispatchers.IO) {
        if (newQuantity < 0) {
            return@withContext RepoResult.Error("الكمية الجديدة لا يمكن أن تكون سالبة")
        }
        return@withContext try {
            val now = System.currentTimeMillis()
            database.withTransaction {
                val current = medicineDao.getMedicineById(medicineId)
                    ?: throw IllegalStateException("الدواء غير موجود")
                medicineDao.updateQuantityAndAudit(medicineId, newQuantity, now)
                if (current.quantity != newQuantity) {
                    val delta = newQuantity - current.quantity
                    movementDao.insertMovement(
                        StockMovement(
                            medicineId = current.id,
                            medicineName = current.name,
                            barcode = current.barcode,
                            type = MovementType.ADJUSTMENT.name,
                            quantityDelta = delta,
                            quantityBefore = current.quantity,
                            quantityAfter = newQuantity,
                            unitPrice = current.costPrice,
                            totalValue = current.costPrice * delta,
                            note = note.trim().ifEmpty { "تسوية جرد • ${current.warehouseSection}" },
                            createdByName = actorName,
                            timestampMillis = now,
                        ),
                    )
                }
            }
            RepoResult.Success(newQuantity)
        } catch (e: Exception) {
            RepoResult.Error("تعذر تعديل المخزون: ${e.localizedMessage ?: "خطأ غير معروف"}")
        }
    }

    suspend fun deleteMedicine(medicine: Medicine): RepoResult<Unit> = withContext(Dispatchers.IO) {
        return@withContext try {
            medicineDao.deleteMedicine(medicine)
            RepoResult.Success(Unit)
        } catch (e: Exception) {
            RepoResult.Error("تعذر حذف الدواء: ${e.localizedMessage ?: "خطأ غير معروف"}")
        }
    }
}
