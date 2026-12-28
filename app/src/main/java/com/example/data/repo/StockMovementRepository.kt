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
    val expectedUnitSalePrice: Double? = null,
)

class StockMovementRepository(
    database: PharmacyDatabase,
) {
    private val movementDao = database.stockMovementDao()

    /** Bounded recent stream keeps memory usage flat as audit history grows. */
    val allMovements: Flow<List<StockMovement>> = movementDao.observeRecentMovements(DEFAULT_MOVEMENTS_LIMIT)

    fun observeMovementsForMedicine(medicineId: Long): Flow<List<StockMovement>> =
        movementDao.observeMovementsForMedicine(medicineId)

    companion object {
        const val DEFAULT_MOVEMENTS_LIMIT = 300
    }
}
