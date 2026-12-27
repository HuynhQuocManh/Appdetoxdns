package com.example.data.repository

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.admin.DeviceOwnerManager
import com.example.admin.DevicePrivilegeStatus
import com.example.admin.PolicyResult
import com.example.data.apps.InstalledAppInfo
import com.example.data.apps.InstalledAppsProvider
import com.example.data.filter.DomainBlockEngine
import com.example.data.local.CustomBlockedDomainEntity
import com.example.data.local.LockedAppEntity
import com.example.data.local.ProtectionLogEntity
import com.example.data.local.ZenLockDao
import com.example.data.preferences.DnsProvider
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.ZenPreferences
import com.example.data.preferences.ZenSettings
import com.example.receiver.BootAndAlarmReceiver
import kotlinx.coroutines.flow.Flow

class ZenLockRepository(
    private val context: Context,
    private val dao: ZenLockDao,
    val preferences: ZenPreferences,
    val deviceOwnerManager: DeviceOwnerManager,
    private val appsProvider: InstalledAppsProvider
) {
    val activeLockedApps: Flow<List<LockedAppEntity>> = dao.observeActiveLockedApps()
    val customDomains: Flow<List<CustomBlockedDomainEntity>> = dao.observeCustomDomains()
    val recentLogs: Flow<List<ProtectionLogEntity>> = dao.observeRecentLogs()
    val settings: Flow<ZenSettings> = preferences.settingsFlow

    suspend fun loadInstalledApps(): List<InstalledAppInfo> = appsProvider.loadLaunchableApps()

    fun getPrivilegeStatus(): DevicePrivilegeStatus = deviceOwnerManager.getPrivilegeStatus()

    suspend fun lockApps(
        apps: List<InstalledAppInfo>,
        durationMillis: Long,
        strictMode: Boolean,
        hideApps: Boolean
    ): PolicyResult {
        if (apps.isEmpty()) return PolicyResult(false, "Vui lòng chọn ít nhất một ứng dụng")
        val now = System.currentTimeMillis()
        val unlockAt = now + durationMillis

        val entities = apps.map { app ->
            LockedAppEntity(
                packageName = app.packageName,
                appLabel = app.label,
                lockedAtMillis = now,
                unlockAtMillis = unlockAt,
                strictMode = strictMode,
                hideApp = hideApps,
                isActive = true
            )
        }
        dao.upsertLockedApps(entities)

        val packages = apps.map { it.packageName }
        val result = if (hideApps && deviceOwnerManager.isDeviceOwner()) {
            deviceOwnerManager.setHidden(packages, true)
        } else {
            deviceOwnerManager.suspendPackages(packages, true)
        }

        if (strictMode && deviceOwnerManager.isDeviceOwner()) {
            deviceOwnerManager.setUninstallBlocked(true)
            preferences.setAntiBypass(uninstall = true)
        }

        dao.insertLog(
            ProtectionLogEntity(
                eventType = "APP_LOCKED",
                title = "Đã khóa ${apps.size} ứng dụng",
                detail = apps.joinToString(", ") { it.label }.take(120)
            )
        )
        dao.trimOldLogs()
        scheduleNextExpirationAlarm()
        return result
    }

    suspend fun unlockApp(entity: LockedAppEntity): PolicyResult {
        dao.deleteLockedApp(entity.packageName)
        val result = if (entity.hideApp && deviceOwnerManager.isDeviceOwner()) {
            deviceOwnerManager.setHidden(listOf(entity.packageName), false)
        } else {
            deviceOwnerManager.suspendPackages(listOf(entity.packageName), false)
        }
        dao.insertLog(
            ProtectionLogEntity(
                eventType = "APP_UNLOCKED",
                title = "Đã mở khóa ${entity.appLabel}",
                detail = "Mở khóa hoàn tất"
            )
        )
        scheduleNextExpirationAlarm()
        return PolicyResult(true, "Đã mở khóa ${entity.appLabel}")
    }

    suspend fun extendLock(entity: LockedAppEntity, extraMillis: Long): PolicyResult {
        val updated = entity.copy(unlockAtMillis = maxOf(entity.unlockAtMillis, System.currentTimeMillis()) + extraMillis)
        dao.upsertLockedApps(listOf(updated))
        scheduleNextExpirationAlarm()
        return PolicyResult(true, "Đã gia hạn khóa cho ${entity.appLabel}")
    }

    suspend fun reconcileExpiredLocks(): Int {
        val now = System.currentTimeMillis()
        val active = dao.getActiveLockedAppsOnce()
        val expired = active.filter { it.unlockAtMillis <= now }
        if (expired.isEmpty()) {
            scheduleNextExpirationAlarm()
            return 0
        }

        val toUnsuspend = expired.filter { !it.hideApp }.map { it.packageName }
        val toUnhide = expired.filter { it.hideApp }.map { it.packageName }
        if (toUnsuspend.isNotEmpty()) deviceOwnerManager.suspendPackages(toUnsuspend, false)
        if (toUnhide.isNotEmpty()) deviceOwnerManager.setHidden(toUnhide, false)

        dao.deleteLockedApps(expired.map { it.packageName })
        preferences.incrementCompletedSessions(expired.size)
        dao.insertLog(
            ProtectionLogEntity(
                eventType = "APP_UNLOCKED",
                title = "Hoàn thành phiên khóa (${expired.size} ứng dụng)",
                detail = expired.joinToString(", ") { it.appLabel }.take(120)
            )
        )
        scheduleNextExpirationAlarm()
        return expired.size
    }

    suspend fun reapplyActiveLocks() {
        val active = dao.getActiveLockedAppsOnce()
        if (active.isEmpty() || !deviceOwnerManager.isDeviceOwner()) return
        val toSuspend = active.filter { !it.hideApp }.map { it.packageName }
        val toHide = active.filter { it.hideApp }.map { it.packageName }
        if (toSuspend.isNotEmpty()) deviceOwnerManager.suspendPackages(toSuspend, true)
        if (toHide.isNotEmpty()) deviceOwnerManager.setHidden(toHide, true)
        scheduleNextExpirationAlarm()
    }

    fun scheduleNextExpirationAlarm() {
        // Trigger check dynamically using coroutine-friendly AlarmManager without exact-alarm permission
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, BootAndAlarmReceiver::class.java).apply {
            action = BootAndAlarmReceiver.ACTION_CHECK_LOCK_EXPIRATION
        }
        val pi = PendingIntent.getBroadcast(
            context,
            401,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        alarmManager.cancel(pi)
        val triggerAt = System.currentTimeMillis() + 60_000L
        runCatching {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    suspend fun addCustomDomain(rawInput: String): PolicyResult {
        val normalized = DomainBlockEngine.normalizeDomain(rawInput)
        if (!DomainBlockEngine.isValidDomainFormat(normalized)) {
            return PolicyResult(false, "Tên miền không hợp lệ (ví dụ đúng: example.com)")
        }
        dao.upsertCustomDomain(
            CustomBlockedDomainEntity(
                domain = normalized,
                category = "CUSTOM",
                isEnabled = true
            )
        )
        dao.insertLog(
            ProtectionLogEntity(
                eventType = "POLICY_APPLIED",
                title = "Đã thêm tên miền chặn",
                detail = normalized
            )
        )
        if (deviceOwnerManager.isDeviceOwner()) {
            val s = preferences.getSettingsOnce()
            if (s.antiBypassChromePolicy) {
                val allCustom = dao.getEnabledCustomDomainsOnce().map { it.domain }
                deviceOwnerManager.applyChromeManagedPolicies(s, allCustom)
            }
        }
        return PolicyResult(true, "Đã thêm \"$normalized\" vào danh sách chặn")
    }

    suspend fun removeCustomDomain(domain: String) {
        dao.deleteCustomDomain(domain)
    }

    suspend fun toggleCustomDomain(domain: String, enabled: Boolean) {
        dao.setCustomDomainEnabled(domain, enabled)
    }

    suspend fun updateDnsProvider(provider: DnsProvider): PolicyResult {
        preferences.setDnsProvider(provider)
        val res = if (deviceOwnerManager.isDeviceOwner()) {
            deviceOwnerManager.applyPrivateDns(provider)
        } else {
            PolicyResult(true, "Đã chọn ${provider.label} cho Khiên DNS VPN.")
        }
        dao.insertLog(
            ProtectionLogEntity(
                eventType = "POLICY_APPLIED",
                title = "Cập nhật DNS bảo vệ",
                detail = "${provider.label} (${provider.privateDnsHost})"
            )
        )
        return res
    }

    suspend fun applyChromePoliciesNow(): PolicyResult {
        val settings = preferences.getSettingsOnce()
        val custom = dao.getEnabledCustomDomainsOnce().map { it.domain }
        val res = deviceOwnerManager.applyChromeManagedPolicies(settings, custom)
        if (res.success) {
            preferences.setAntiBypass(chromePolicy = true)
            dao.insertLog(
                ProtectionLogEntity(
                    eventType = "POLICY_APPLIED",
                    title = "Đã khóa chế độ ẩn danh Chrome",
                    detail = "SafeSearch + YouTube Strict + Danh sách chặn"
                )
            )
        }
        return res
    }

    suspend fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)

    suspend fun resetStreak() {
        preferences.resetStreak()
        dao.insertLog(
            ProtectionLogEntity(
                eventType = "STREAK_RESET",
                title = "Bắt đầu lại chuỗi ngày tỉnh thức",
                detail = "Mỗi ngày mới là một cơ hội làm chủ tâm trí"
            )
        )
    }

    suspend fun clearLogs() = dao.clearAllLogs()
}
