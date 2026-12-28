package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.PharmacySettings
import com.example.data.model.UserAccount
import kotlinx.coroutines.flow.Flow

@Dao
interface AuthDao {
    @Query("SELECT * FROM user_accounts ORDER BY CASE WHEN role = 'ADMIN' THEN 0 ELSE 1 END, id ASC")
    fun observeAllUsers(): Flow<List<UserAccount>>

    @Query("SELECT * FROM user_accounts ORDER BY CASE WHEN role = 'ADMIN' THEN 0 ELSE 1 END, id ASC")
    suspend fun getAllUsersSnapshot(): List<UserAccount>

    @Query("SELECT COUNT(*) FROM user_accounts WHERE role = 'ADMIN' AND isActive = 1")
    fun observeActiveAdminCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM user_accounts WHERE role = 'ADMIN'")
    suspend fun getTotalAdminCount(): Int

    @Query("SELECT COUNT(*) FROM user_accounts WHERE role = 'ADMIN' AND isActive = 1")
    suspend fun getActiveAdminCount(): Int

    @Query("SELECT * FROM user_accounts WHERE username = :username LIMIT 1")
    suspend fun getUserByUsername(username: String): UserAccount?

    @Query("SELECT * FROM user_accounts WHERE id = :id LIMIT 1")
    suspend fun getUserById(id: Long): UserAccount?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUser(user: UserAccount): Long

    @Update
    suspend fun updateUser(user: UserAccount)

    @Query("DELETE FROM user_accounts WHERE id = :id")
    suspend fun deleteUserById(id: Long)

    @Query("UPDATE user_accounts SET failedAttempts = :failedAttempts, lockedUntilMillis = :lockedUntilMillis WHERE id = :id")
    suspend fun updateLoginAttempts(id: Long, failedAttempts: Int, lockedUntilMillis: Long)

    @Query("UPDATE user_accounts SET failedAttempts = 0, lockedUntilMillis = 0, lastLoginAtMillis = :loginTimeMillis WHERE id = :id")
    suspend fun recordSuccessfulLogin(id: Long, loginTimeMillis: Long)

    @Query("UPDATE user_accounts SET passwordHash = :passwordHash, failedAttempts = 0, lockedUntilMillis = 0 WHERE id = :id")
    suspend fun updatePasswordHash(id: Long, passwordHash: String)

    @Query("UPDATE user_accounts SET isActive = :isActive, failedAttempts = 0, lockedUntilMillis = 0 WHERE id = :id")
    suspend fun updateActiveStatus(id: Long, isActive: Boolean)

    @Query("UPDATE user_accounts SET permissionsCsv = :permissionsCsv, role = :role, displayName = :displayName WHERE id = :id")
    suspend fun updateUserProfileAndPermissions(
        id: Long,
        displayName: String,
        role: String,
        permissionsCsv: String,
    )

    @Query("SELECT * FROM pharmacy_settings WHERE id = 1 LIMIT 1")
    fun observePharmacySettings(): Flow<PharmacySettings?>

    @Query("SELECT * FROM pharmacy_settings WHERE id = 1 LIMIT 1")
    suspend fun getPharmacySettings(): PharmacySettings?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPharmacySettings(settings: PharmacySettings)
}
