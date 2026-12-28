package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.StockMovement
import kotlinx.coroutines.flow.Flow

@Dao
interface StockMovementDao {
    @Query("SELECT * FROM stock_movements ORDER BY timestampMillis DESC")
    fun observeAllMovements(): Flow<List<StockMovement>>

    @Query("SELECT * FROM stock_movements WHERE medicineId = :medicineId ORDER BY timestampMillis DESC")
    fun observeMovementsForMedicine(medicineId: Long): Flow<List<StockMovement>>

    @Query("SELECT * FROM stock_movements ORDER BY timestampMillis DESC LIMIT :limit")
    fun observeRecentMovements(limit: Int): Flow<List<StockMovement>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovement(movement: StockMovement): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovements(movements: List<StockMovement>)

    @Query("SELECT * FROM stock_movements ORDER BY timestampMillis DESC")
    suspend fun getAllMovementsSnapshot(): List<StockMovement>

    @Query("DELETE FROM stock_movements")
    suspend fun deleteAllMovements()
}
