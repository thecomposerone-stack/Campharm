package com.example.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.Medicine
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicineDao {
    @Query("SELECT * FROM medicines ORDER BY updatedAtMillis DESC")
    fun observeAllMedicines(): Flow<List<Medicine>>

    @Query("SELECT * FROM medicines WHERE id = :id LIMIT 1")
    suspend fun getMedicineById(id: Long): Medicine?

    @Query("SELECT * FROM medicines WHERE id = :id LIMIT 1")
    fun observeMedicineById(id: Long): Flow<Medicine?>

    @Query("SELECT * FROM medicines WHERE barcode = :barcode LIMIT 1")
    suspend fun getMedicineByBarcode(barcode: String): Medicine?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMedicine(medicine: Medicine): Long

    @Update
    suspend fun updateMedicine(medicine: Medicine)

    @Delete
    suspend fun deleteMedicine(medicine: Medicine)

    @Query("UPDATE medicines SET quantity = :newQuantity, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun updateQuantity(id: Long, newQuantity: Int, updatedAt: Long)

    @Query("UPDATE medicines SET quantity = :newQuantity, lastAuditMillis = :auditTime, updatedAtMillis = :auditTime WHERE id = :id")
    suspend fun updateQuantityAndAudit(id: Long, newQuantity: Int, auditTime: Long)

    @Query("SELECT COUNT(*) FROM medicines")
    suspend fun getMedicinesCount(): Int

    @Query("SELECT * FROM medicines ORDER BY name ASC")
    suspend fun getAllMedicinesSnapshot(): List<Medicine>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllReplace(medicines: List<Medicine>)

    @Query("DELETE FROM medicines")
    suspend fun deleteAllMedicines()
}
