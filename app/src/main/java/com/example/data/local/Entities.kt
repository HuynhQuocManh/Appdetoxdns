package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "locked_apps")
data class LockedAppEntity(
    @PrimaryKey val packageName: String,
    val appLabel: String,
    val lockedAtMillis: Long,
    val unlockAtMillis: Long,
    val strictMode: Boolean = false,
    val hideApp: Boolean = false,
    val isActive: Boolean = true
)

@Entity(tableName = "custom_blocked_domains")
data class CustomBlockedDomainEntity(
    @PrimaryKey val domain: String,
    val category: String = "CUSTOM",
    val addedAtMillis: Long = System.currentTimeMillis(),
    val isEnabled: Boolean = true
)

@Entity(tableName = "protection_logs")
data class ProtectionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventType: String, // APP_LOCKED, APP_UNLOCKED, WEB_BLOCKED, POLICY_APPLIED, STREAK_RESET, COOLDOWN
    val title: String,
    val detail: String,
    val timestampMillis: Long = System.currentTimeMillis()
)
