package com.example.ui

import android.app.Application
import android.os.UserManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ZenLockApp
import com.example.admin.DevicePrivilegeStatus
import com.example.data.apps.AppCategory
import com.example.data.apps.InstalledAppInfo
import com.example.data.filter.DomainBlockEngine
import com.example.data.filter.DomainCheckResult
import com.example.data.local.CustomBlockedDomainEntity
import com.example.data.local.LockedAppEntity
import com.example.data.local.ProtectionLogEntity
import com.example.data.preferences.DnsProvider
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.ZenSettings
import com.example.vpn.ZenDnsVpnService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MainTab(val label: String) {
    LOCK("Khóa App"),
    WEB("Chặn Web"),
    WELLNESS("Sức Khỏe"),
    SYSTEM("Hệ Thống")
}

data class ZenUiState(
    val isLoadingApps: Boolean = true,
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val lockedApps: List<LockedAppEntity> = emptyList(),
    val customDomains: List<CustomBlockedDomainEntity> = emptyList(),
    val recentLogs: List<ProtectionLogEntity> = emptyList(),
    val settings: ZenSettings = ZenSettings(),
    val privilegeStatus: DevicePrivilegeStatus = DevicePrivilegeStatus.NONE,
    val isVpnRunning: Boolean = false,
    val privateDnsHostActive: String? = null,
    val nowMillis: Long = System.currentTimeMillis(),
    val selectedPackages: Set<String> = emptySet(),
    val searchQuery: String = "",
    val selectedCategory: AppCategory = AppCategory.ALL,
    val domainCheckResult: DomainCheckResult? = null,
    val adbCommand: String = ""
) {
    val activeRuleCount: Int
        get() = DomainBlockEngine.countRules(settings, customDomains.count { it.isEnabled })

    val lockedPackageSet: Set<String>
        get() = lockedApps.map { it.packageName }.toSet()

    val nextUnlockApp: LockedAppEntity?
        get() = lockedApps.minByOrNull { it.unlockAtMillis }
}

private data class LocalTransientState(
    val isLoadingApps: Boolean = true,
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val privilegeStatus: DevicePrivilegeStatus = DevicePrivilegeStatus.NONE,
    val privateDnsHostActive: String? = null,
    val nowMillis: Long = System.currentTimeMillis(),
    val selectedPackages: Set<String> = emptySet(),
    val searchQuery: String = "",
    val selectedCategory: AppCategory = AppCategory.ALL,
    val domainCheckResult: DomainCheckResult? = null
)

class ZenLockViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as ZenLockApp).container
    private val repository = container.repository
    private val deviceOwnerManager = container.deviceOwnerManager
    private val preferences = container.preferences

    private val transient = MutableStateFlow(
        LocalTransientState(
            privilegeStatus = deviceOwnerManager.getPrivilegeStatus(),
            privateDnsHostActive = deviceOwnerManager.getCurrentPrivateDnsHost()
        )
    )

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val uiState: StateFlow<ZenUiState> = combine(
        repository.activeLockedApps,
        repository.customDomains,
        repository.recentLogs,
        repository.settings,
        ZenDnsVpnService.isRunning,
        transient
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val locked = values[0] as List<LockedAppEntity>
        @Suppress("UNCHECKED_CAST")
        val custom = values[1] as List<CustomBlockedDomainEntity>
        @Suppress("UNCHECKED_CAST")
        val logs = values[2] as List<ProtectionLogEntity>
        val settings = values[3] as ZenSettings
        val vpnRunning = values[4] as Boolean
        val t = values[5] as LocalTransientState

        ZenUiState(
            isLoadingApps = t.isLoadingApps,
            installedApps = t.installedApps,
            lockedApps = locked,
            customDomains = custom,
            recentLogs = logs,
            settings = settings,
            privilegeStatus = t.privilegeStatus,
            isVpnRunning = vpnRunning,
            privateDnsHostActive = t.privateDnsHostActive,
            nowMillis = t.nowMillis,
            selectedPackages = t.selectedPackages,
            searchQuery = t.searchQuery,
            selectedCategory = t.selectedCategory,
            domainCheckResult = t.domainCheckResult,
            adbCommand = deviceOwnerManager.adbProvisionCommand()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ZenUiState(
            privilegeStatus = deviceOwnerManager.getPrivilegeStatus(),
            adbCommand = deviceOwnerManager.adbProvisionCommand()
        )
    )

    init {
        viewModelScope.launch {
            preferences.ensureStreakInitialized()
            repository.reconcileExpiredLocks()
            refreshInstalledApps()
        }
        startTicker()
    }

    private fun startTicker() {
        viewModelScope.launch {
            var tickCount = 0
            while (true) {
                delay(1_000L)
                tickCount++
                val now = System.currentTimeMillis()
                transient.value = transient.value.copy(nowMillis = now)
                if (tickCount % 5 == 0) {
                    val unlocked = repository.reconcileExpiredLocks()
                    if (unlocked > 0) {
                        _messages.tryEmit("Đã tự động mở khóa $unlocked ứng dụng hết hạn.")
                    }
                }
            }
        }
    }

    fun refreshPrivilegeAndApps() {
        viewModelScope.launch {
            transient.value = transient.value.copy(
                privilegeStatus = deviceOwnerManager.getPrivilegeStatus(),
                privateDnsHostActive = deviceOwnerManager.getCurrentPrivateDnsHost()
            )
            refreshInstalledApps()
            _messages.tryEmit(
                when (deviceOwnerManager.getPrivilegeStatus()) {
                    DevicePrivilegeStatus.DEVICE_OWNER -> "Device Owner đang hoạt động! Bảo vệ tối đa."
                    DevicePrivilegeStatus.DEVICE_ADMIN -> "Đang ở quyền Device Admin. Hãy chạy lệnh ADB để lên Device Owner."
                    DevicePrivilegeStatus.NONE -> "Chưa kích hoạt Device Owner. Bạn vẫn dùng được Khiên DNS VPN."
                }
            )
        }
    }

    private suspend fun refreshInstalledApps() {
        transient.value = transient.value.copy(isLoadingApps = true)
        val apps = repository.loadInstalledApps()
        transient.value = transient.value.copy(
            isLoadingApps = false,
            installedApps = apps,
            privilegeStatus = deviceOwnerManager.getPrivilegeStatus(),
            privateDnsHostActive = deviceOwnerManager.getCurrentPrivateDnsHost()
        )
    }

    fun updateSearch(query: String) {
        transient.value = transient.value.copy(searchQuery = query)
    }

    fun selectCategory(category: AppCategory) {
        transient.value = transient.value.copy(selectedCategory = category)
    }

    fun togglePackageSelection(pkg: String) {
        val current = transient.value.selectedPackages
        val next = if (pkg in current) current - pkg else current + pkg
        transient.value = transient.value.copy(selectedPackages = next)
    }

    fun quickSelectDistractingApps() {
        val locked = uiState.value.lockedPackageSet
        val candidates = transient.value.installedApps.filter {
            !it.isBankingSafe && !it.isProtectedSystem && it.packageName !in locked &&
                (it.category == AppCategory.SOCIAL || it.category == AppCategory.ENTERTAINMENT || it.category == AppCategory.GAME)
        }.map { it.packageName }.toSet()
        if (candidates.isEmpty()) {
            _messages.tryEmit("Không tìm thấy app mạng xã hội / giải trí chưa khóa.")
            return
        }
        transient.value = transient.value.copy(selectedPackages = candidates)
        _messages.tryEmit("Đã chọn ${candidates.size} app dễ gây xao nhãng (đã loại trừ app ngân hàng).")
    }

    fun clearSelection() {
        transient.value = transient.value.copy(selectedPackages = emptySet())
    }

    fun lockSelectedApps(durationMillis: Long, strictMode: Boolean, hideApps: Boolean) {
        val selectedPkgs = transient.value.selectedPackages
        val appsToLock = transient.value.installedApps.filter { it.packageName in selectedPkgs }
        if (appsToLock.isEmpty()) return

        viewModelScope.launch {
            val result = repository.lockApps(
                apps = appsToLock,
                durationMillis = durationMillis,
                strictMode = strictMode,
                hideApps = hideApps
            )
            transient.value = transient.value.copy(selectedPackages = emptySet())
            _messages.tryEmit(result.message)
        }
    }

    fun unlockApp(entity: LockedAppEntity) {
        if (entity.strictMode) {
            val settings = uiState.value.settings
            val now = System.currentTimeMillis()
            if (settings.emergencyCooldownTargetPkg == entity.packageName &&
                settings.emergencyCooldownUntilMillis in 1..now
            ) {
                viewModelScope.launch {
                    preferences.setEmergencyCooldown(0L, null)
                    val res = repository.unlockApp(entity)
                    _messages.tryEmit(res.message)
                }
            } else {
                viewModelScope.launch {
                    val cooldownUntil = now + 180_000L // 3-minute calm reflection cooldown
                    preferences.setEmergencyCooldown(cooldownUntil, entity.packageName)
                    _messages.tryEmit("Chế độ nghiêm ngặt: Đã bắt đầu chờ 3 phút suy ngẫm trước khi mở sớm ${entity.appLabel}.")
                }
            }
            return
        }
        viewModelScope.launch {
            val res = repository.unlockApp(entity)
            _messages.tryEmit(res.message)
        }
    }

    fun extendLock(entity: LockedAppEntity, extraMillis: Long) {
        viewModelScope.launch {
            val res = repository.extendLock(entity, extraMillis)
            _messages.tryEmit(res.message)
        }
    }

    fun updateDnsProvider(provider: DnsProvider) {
        viewModelScope.launch {
            val res = repository.updateDnsProvider(provider)
            transient.value = transient.value.copy(
                privateDnsHostActive = deviceOwnerManager.getCurrentPrivateDnsHost()
            )
            _messages.tryEmit(res.message)
        }
    }

    fun applyPrivateDnsSystemWide() {
        viewModelScope.launch {
            val res = deviceOwnerManager.applyPrivateDns(uiState.value.settings.dnsProvider)
            transient.value = transient.value.copy(
                privateDnsHostActive = deviceOwnerManager.getCurrentPrivateDnsHost()
            )
            _messages.tryEmit(res.message)
        }
    }

    fun applyChromePolicies() {
        viewModelScope.launch {
            val res = repository.applyChromePoliciesNow()
            _messages.tryEmit(res.message)
        }
    }

    fun toggleBlockCategory(adult: Boolean? = null, gambling: Boolean? = null, malware: Boolean? = null, social: Boolean? = null) {
        viewModelScope.launch {
            preferences.setBlockCategory(adult = adult, gambling = gambling, malware = malware, social = social)
            val s = preferences.getSettingsOnce()
            if (deviceOwnerManager.isDeviceOwner() && s.antiBypassChromePolicy) {
                val custom = container.database.zenLockDao().getEnabledCustomDomainsOnce().map { it.domain }
                deviceOwnerManager.applyChromeManagedPolicies(s, custom)
            }
        }
    }

    fun addCustomDomain(rawDomain: String) {
        viewModelScope.launch {
            val res = repository.addCustomDomain(rawDomain)
            _messages.tryEmit(res.message)
        }
    }

    fun removeCustomDomain(domain: String) {
        viewModelScope.launch {
            repository.removeCustomDomain(domain)
            _messages.tryEmit("Đã xóa $domain khỏi danh sách chặn.")
        }
    }

    fun toggleCustomDomain(domain: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleCustomDomain(domain, enabled)
        }
    }

    fun testDomain(rawDomain: String) {
        val state = uiState.value
        val enabledCustom = state.customDomains.filter { it.isEnabled }.map { it.domain }.toSet()
        val result = DomainBlockEngine.checkDomain(rawDomain, state.settings, enabledCustom)
        transient.value = transient.value.copy(domainCheckResult = result)
    }

    fun clearDomainCheck() {
        transient.value = transient.value.copy(domainCheckResult = null)
    }

    fun toggleAntiBypass(
        uninstall: Boolean? = null,
        privateDns: Boolean? = null,
        vpnConfig: Boolean? = null,
        safeBoot: Boolean? = null,
        chromePolicy: Boolean? = null,
        installApps: Boolean? = null
    ) {
        viewModelScope.launch {
            val result = when {
                uninstall != null -> {
                    val r = deviceOwnerManager.setUninstallBlocked(uninstall)
                    if (r.success) preferences.setAntiBypass(uninstall = uninstall)
                    r
                }
                privateDns != null -> {
                    val r = deviceOwnerManager.setUserRestriction(
                        UserManager.DISALLOW_CONFIG_PRIVATE_DNS,
                        privateDns,
                        "Khóa Private DNS"
                    )
                    if (r.success) preferences.setAntiBypass(privateDns = privateDns)
                    r
                }
                vpnConfig != null -> {
                    val r = deviceOwnerManager.setUserRestriction(
                        UserManager.DISALLOW_CONFIG_VPN,
                        vpnConfig,
                        "Khóa cài đặt VPN"
                    )
                    if (r.success) preferences.setAntiBypass(vpnConfig = vpnConfig)
                    r
                }
                safeBoot != null -> {
                    val r = deviceOwnerManager.setUserRestriction(
                        UserManager.DISALLOW_SAFE_BOOT,
                        safeBoot,
                        "Chặn Safe Boot"
                    )
                    if (r.success) preferences.setAntiBypass(safeBoot = safeBoot)
                    r
                }
                installApps != null -> {
                    val r = deviceOwnerManager.setUserRestriction(
                        UserManager.DISALLOW_INSTALL_APPS,
                        installApps,
                        "Chặn cài app mới"
                    )
                    if (r.success) preferences.setAntiBypass(installApps = installApps)
                    r
                }
                chromePolicy != null -> {
                    val r = if (chromePolicy) {
                        repository.applyChromePoliciesNow()
                    } else {
                        val cr = deviceOwnerManager.clearChromePolicies()
                        if (cr.success) preferences.setAntiBypass(chromePolicy = false)
                        cr
                    }
                    r
                }
                else -> return@launch
            }
            _messages.tryEmit(result.message)
        }
    }

    fun pinAlwaysOnVpn(enabled: Boolean) {
        viewModelScope.launch {
            val res = deviceOwnerManager.setAlwaysOnVpn(enabled)
            _messages.tryEmit(res.message)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun resetStreak() {
        viewModelScope.launch {
            repository.resetStreak()
            _messages.tryEmit("Đã bắt đầu lại chuỗi ngày tỉnh thức. Cố lên bạn nhé!")
        }
    }

    fun clearLogs() {
        viewModelScope.launch {
            repository.clearLogs()
            _messages.tryEmit("Đã xóa nhật ký bảo vệ.")
        }
    }

    fun clearDeviceOwnerSafely() {
        viewModelScope.launch {
            val lockedPkgs = uiState.value.lockedApps.map { it.packageName }
            val res = deviceOwnerManager.clearDeviceOwnerSafely(lockedPkgs)
            if (res.success) {
                preferences.setAntiBypass(
                    uninstall = false,
                    privateDns = false,
                    vpnConfig = false,
                    safeBoot = false,
                    chromePolicy = false,
                    installApps = false
                )
            }
            transient.value = transient.value.copy(
                privilegeStatus = deviceOwnerManager.getPrivilegeStatus(),
                privateDnsHostActive = deviceOwnerManager.getCurrentPrivateDnsHost()
            )
            _messages.tryEmit(res.message)
        }
    }

    fun saveAndApplyUpdateConfig(rawUrl: String, note: String, onOpenUrl: ((String) -> Unit)? = null) {
        viewModelScope.launch {
            val trimmedUrl = rawUrl.trim()
            val validUrl = when {
                trimmedUrl.isEmpty() -> ""
                trimmedUrl.startsWith("https://", ignoreCase = true) ||
                    trimmedUrl.startsWith("http://", ignoreCase = true) -> trimmedUrl
                else -> {
                    _messages.tryEmit("URL cập nhật phải bắt đầu bằng https:// hoặc http://")
                    return@launch
                }
            }
            val now = System.currentTimeMillis()
            preferences.setUpdateConfig(validUrl, note.trim(), now)

            val settings = preferences.getSettingsOnce()
            val customDomains = container.database.zenLockDao().getEnabledCustomDomainsOnce().map { it.domain }
            if (deviceOwnerManager.isDeviceOwner()) {
                deviceOwnerManager.applyAllAntiBypass(settings, customDomains)
                if (deviceOwnerManager.isPrivateDnsConfigured()) {
                    deviceOwnerManager.applyPrivateDns(settings.dnsProvider)
                }
                repository.reapplyActiveLocks()
                transient.value = transient.value.copy(
                    privilegeStatus = deviceOwnerManager.getPrivilegeStatus(),
                    privateDnsHostActive = deviceOwnerManager.getCurrentPrivateDnsHost()
                )
            }

            if (validUrl.isNotEmpty() && onOpenUrl != null) {
                onOpenUrl(validUrl)
                _messages.tryEmit("Đã lưu cấu hình & mở trang cập nhật qua trình duyệt.")
            } else {
                _messages.tryEmit(
                    if (deviceOwnerManager.isDeviceOwner()) {
                        "Đã lưu & cập nhật toàn bộ chính sách Device Owner."
                    } else {
                        "Đã lưu cấu hình cập nhật."
                    }
                )
            }
        }
    }

    fun notifyMessage(msg: String) {
        _messages.tryEmit(msg)
    }
}
