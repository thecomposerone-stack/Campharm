package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "pharmacy_settings")
data class PharmacySettings(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val pharmacyName: String = "صيدليتي",
    val logoPath: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis(),
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}
