package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.Permission
import com.example.domain.PermissionsHelper
import com.example.domain.UserRole

@Entity(
    tableName = "user_accounts",
    indices = [
        Index(value = ["username"], unique = true),
    ],
)
data class UserAccount(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val username: String,
    val displayName: String,
    val role: String, // UserRole.name
    val passwordHash: String,
    val permissionsCsv: String,
    val isActive: Boolean = true,
    val failedAttempts: Int = 0,
    val lockedUntilMillis: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val lastLoginAtMillis: Long? = null,
) {
    fun toSummary(): UserSummary = UserSummary(
        id = id,
        username = username,
        displayName = displayName,
        role = PermissionsHelper.parseRole(role),
        permissions = PermissionsHelper.effectivePermissions(
            PermissionsHelper.parseRole(role),
            permissionsCsv,
        ),
        isActive = isActive,
        failedAttempts = failedAttempts,
        lockedUntilMillis = lockedUntilMillis,
        createdAtMillis = createdAtMillis,
        lastLoginAtMillis = lastLoginAtMillis,
    )
}

/**
 * Sanitized user projection safe to hold in ViewModel/Compose UI state.
 * Never contains passwordHash or salt material.
 */
data class UserSummary(
    val id: Long,
    val username: String,
    val displayName: String,
    val role: UserRole,
    val permissions: Set<Permission>,
    val isActive: Boolean,
    val failedAttempts: Int = 0,
    val lockedUntilMillis: Long = 0L,
    val createdAtMillis: Long = 0L,
    val lastLoginAtMillis: Long? = null,
) {
    val isAdmin: Boolean get() = role == UserRole.ADMIN

    fun hasPermission(permission: Permission): Boolean {
        if (isAdmin) return true
        if (permission == Permission.MANAGE_STAFF) return false
        return permission in permissions
    }

    fun isCurrentlyLocked(nowMillis: Long = System.currentTimeMillis()): Boolean =
        lockedUntilMillis > nowMillis
}
