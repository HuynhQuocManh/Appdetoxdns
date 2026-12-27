package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ZenLockDao {

    // Locked Apps
    @Query("SELECT * FROM locked_apps WHERE isActive = 1 ORDER BY unlockAtMillis ASC")
    fun observeActiveLockedApps(): Flow<List<LockedAppEntity>>

    @Query("SELECT * FROM locked_apps WHERE isActive = 1")
    suspend fun getActiveLockedAppsOnce(): List<LockedAppEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLockedApps(apps: List<LockedAppEntity>)

    @Query("DELETE FROM locked_apps WHERE packageName IN (:packages)")
    suspend fun deleteLockedApps(packages: List<String>)

    @Query("DELETE FROM locked_apps WHERE packageName = :packageName")
    suspend fun deleteLockedApp(packageName: String)

    // Custom Blocked Domains
    @Query("SELECT * FROM custom_blocked_domains ORDER BY addedAtMillis DESC")
    fun observeCustomDomains(): Flow<List<CustomBlockedDomainEntity>>

    @Query("SELECT * FROM custom_blocked_domains WHERE isEnabled = 1")
    suspend fun getEnabledCustomDomainsOnce(): List<CustomBlockedDomainEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomDomain(domain: CustomBlockedDomainEntity)

    @Query("DELETE FROM custom_blocked_domains WHERE domain = :domain")
    suspend fun deleteCustomDomain(domain: String)

    @Query("UPDATE custom_blocked_domains SET isEnabled = :enabled WHERE domain = :domain")
    suspend fun setCustomDomainEnabled(domain: String, enabled: Boolean)

    // Protection Logs
    @Query("SELECT * FROM protection_logs ORDER BY timestampMillis DESC LIMIT 60")
    fun observeRecentLogs(): Flow<List<ProtectionLogEntity>>

    @Insert
    suspend fun insertLog(log: ProtectionLogEntity)

    @Query("DELETE FROM protection_logs WHERE id NOT IN (SELECT id FROM protection_logs ORDER BY timestampMillis DESC LIMIT 200)")
    suspend fun trimOldLogs()

    @Query("DELETE FROM protection_logs")
    suspend fun clearAllLogs()
}
