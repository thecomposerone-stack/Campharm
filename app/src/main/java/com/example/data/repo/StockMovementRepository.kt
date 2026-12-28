package com.example.data.repo

import com.example.data.PharmacyDatabase
import com.example.data.model.StockMovement
import kotlinx.coroutines.flow.Flow

sealed interface RepoResult<out T> {
    data class Success<T>(val value: T) : RepoResult<T>
    data class Error(val message: String) : RepoResult<Nothing>
}

data class DispenseRequestItem(
    val medicineId: Long,
    val quantity: Int,
)

class StockMovementRepository(
    database: PharmacyDatabase,
) {
    private val movementDao = database.stockMovementDao()

    val allMovements: Flow<List<StockMovement>> = movementDao.observeAllMovements()

    fun observeMovementsForMedicine(medicineId: Long): Flow<List<StockMovement>> =
        movementDao.observeMovementsForMedicine(medicineId)
}
