package com.example.admin

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.UserManager
import com.example.data.filter.DomainBlockEngine
import com.example.data.preferences.DnsProvider
import com.example.data.preferences.ZenSettings
import com.example.vpn.ZenDnsVpnService

enum class DevicePrivilegeStatus {
    DEVICE_OWNER,
    DEVICE_ADMIN,
    NONE
}

data class PolicyResult(
    val success: Boolean,
    val message: String
)

class DeviceOwnerManager(private val context: Context) {

    private val dpm: DevicePolicyManager? =
        context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager

    private val adminComponent = ZenDeviceAdminReceiver.componentName(context)

    fun getPrivilegeStatus(): DevicePrivilegeStatus {
        val manager = dpm ?: return DevicePrivilegeStatus.NONE
        return when {
            manager.isDeviceOwnerApp(context.packageName) -> DevicePrivilegeStatus.DEVICE_OWNER
            manager.isAdminActive(adminComponent) -> DevicePrivilegeStatus.DEVICE_ADMIN
            else -> DevicePrivilegeStatus.NONE
        }
    }

    fun isDeviceOwner(): Boolean =
        dpm?.isDeviceOwnerApp(context.packageName) == true

    fun adbProvisionCommand(): String =
        "adb shell dpm set-device-owner ${context.packageName}/${ZenDeviceAdminReceiver::class.java.name}"

    fun suspendPackages(packageNames: List<String>, suspended: Boolean): PolicyResult {
        if (packageNames.isEmpty()) return PolicyResult(true, "Không có ứng dụng nào thay đổi")
        val manager = dpm ?: return PolicyResult(false, "Thiết bị không hỗ trợ DevicePolicyManager")
        if (!isDeviceOwner()) {
            return PolicyResult(
                success = false,
                message = "Đã lưu lịch khóa trong ZenLock. Hãy kích hoạt Device Owner để hệ thống khóa cứng ứng dụng (không dùng AccessibilityService)."
            )
        }
        return runCatching {
            val failed = manager.setPackagesSuspended(
                adminComponent,
                packageNames.toTypedArray(),
                suspended
            )
            if (failed.isEmpty()) {
                val actionText = if (suspended) "Đã tạm khóa" else "Đã mở khóa"
                PolicyResult(true, "$actionText ${packageNames.size} ứng dụng ở cấp hệ thống")
            } else {
                PolicyResult(
                    true,
                    "Hoàn tất (${packageNames.size - failed.size}/${packageNames.size} ứng dụng). Một số app hệ thống không thể tạm ngưng."
                )
            }
        }.getOrElse { e ->
            PolicyResult(false, "Không thể áp dụng khóa: ${e.localizedMessage ?: "Lỗi quyền"}")
        }
    }

    fun setHidden(packageNames: List<String>, hidden: Boolean): PolicyResult {
        if (packageNames.isEmpty()) return PolicyResult(true, "Không có ứng dụng nào thay đổi")
        val manager = dpm ?: return PolicyResult(false, "Thiết bị không hỗ trợ DevicePolicyManager")
        if (!isDeviceOwner()) {
            return PolicyResult(
                success = false,
                message = "Cần quyền Device Owner để ẩn ứng dụng hoàn toàn khỏi màn hình chính."
            )
        }
        var okCount = 0
        packageNames.forEach { pkg ->
            val ok = runCatching { manager.setApplicationHidden(adminComponent, pkg, hidden) }.getOrDefault(false)
            if (ok) okCount++
        }
        val verb = if (hidden) "Đã ẩn" else "Đã hiện lại"
        return PolicyResult(okCount > 0, "$verb $okCount/${packageNames.size} ứng dụng")
    }

    fun applyPrivateDns(provider: DnsProvider): PolicyResult {
        val manager = dpm ?: return PolicyResult(false, "Thiết bị không hỗ trợ DevicePolicyManager")
        if (!isDeviceOwner()) {
            return PolicyResult(
                false,
                "Cần quyền Device Owner để ép Private DNS toàn hệ thống (${provider.privateDnsHost}). Bạn vẫn có thể bật Khiên DNS VPN ngay bên trên."
            )
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return PolicyResult(false, "Private DNS cấp Device Owner yêu cầu Android 10 trở lên.")
        }
        return runCatching {
            val result = manager.setGlobalPrivateDnsModeSpecifiedHost(adminComponent, provider.privateDnsHost)
            when (result) {
                DevicePolicyManager.PRIVATE_DNS_SET_NO_ERROR ->
                    PolicyResult(true, "Đã bật Private DNS toàn hệ thống: ${provider.privateDnsHost}")
                DevicePolicyManager.PRIVATE_DNS_SET_ERROR_HOST_NOT_SERVING ->
                    PolicyResult(false, "Không thể kết nối máy chủ DNS ${provider.privateDnsHost}. Hãy kiểm tra mạng.")
                else ->
                    PolicyResult(false, "Hệ thống từ chối đặt Private DNS (mã $result).")
            }
        }.getOrElse { e ->
            PolicyResult(false, "Lỗi đặt Private DNS: ${e.localizedMessage ?: "Không rõ"}")
        }
    }

    fun applyChromeManagedPolicies(settings: ZenSettings, customDomains: List<String>): PolicyResult {
        val manager = dpm ?: return PolicyResult(false, "Thiết bị không hỗ trợ DevicePolicyManager")
        if (!isDeviceOwner()) {
            return PolicyResult(
                false,
                "Cần quyền Device Owner để khóa chế độ Ẩn danh & ép SafeSearch trong Chrome."
            )
        }
        return runCatching {
            val blocklist = DomainBlockEngine.buildChromeUrlBlocklist(settings, customDomains)
            val bundle = Bundle().apply {
                // 1 = Incognito mode disabled
                putInt("IncognitoModeAvailability", 1)
                putBoolean("ForceGoogleSafeSearch", true)
                // 2 = Strict YouTube restriction
                putInt("ForceYouTubeRestrict", 2)
                // Prevent bypassing DNS filter with custom DoH
                putString("DnsOverHttpsMode", "secure")
                putString("DnsOverHttpsTemplates", settings.dnsProvider.dohUrl)
                putStringArray("URLBlocklist", blocklist)
                // Disable guest browsing
                putBoolean("BrowserGuestModeEnabled", false)
            }
            manager.setApplicationRestrictions(adminComponent, "com.android.chrome", bundle)
            PolicyResult(
                true,
                "Đã áp dụng chính sách Chrome: Tắt Ẩn danh, ép SafeSearch & chặn ${blocklist.size} tên miền"
            )
        }.getOrElse { e ->
            PolicyResult(false, "Không thể đặt chính sách Chrome: ${e.localizedMessage ?: "Không rõ"}")
        }
    }

    fun clearChromePolicies(): PolicyResult {
        val manager = dpm ?: return PolicyResult(false, "Thiết bị không hỗ trợ")
        if (!isDeviceOwner()) return PolicyResult(false, "Chưa có quyền Device Owner")
        return runCatching {
            manager.setApplicationRestrictions(adminComponent, "com.android.chrome", Bundle())
            PolicyResult(true, "Đã gỡ chính sách giới hạn Chrome")
        }.getOrElse { PolicyResult(false, "Lỗi gỡ chính sách Chrome") }
    }

    fun setUninstallBlocked(blocked: Boolean): PolicyResult {
        val manager = dpm ?: return PolicyResult(false, "Thiết bị không hỗ trợ")
        if (!isDeviceOwner()) {
            return PolicyResult(false, "Cần quyền Device Owner để chặn gỡ cài đặt ZenLock.")
        }
        return runCatching {
            manager.setUninstallBlocked(adminComponent, context.packageName, blocked)
            PolicyResult(
                true,
                if (blocked) "Đã khóa gỡ cài đặt ZenLock" else "Đã cho phép gỡ cài đặt ZenLock"
            )
        }.getOrElse { e ->
            PolicyResult(false, "Lỗi cập nhật chặn gỡ cài đặt: ${e.localizedMessage ?: ""}")
        }
    }

    fun setUserRestriction(key: String, enabled: Boolean, label: String): PolicyResult {
        val manager = dpm ?: return PolicyResult(false, "Thiết bị không hỗ trợ")
        if (!isDeviceOwner()) {
            return PolicyResult(false, "Cần quyền Device Owner để bật \"$label\".")
        }
        return runCatching {
            if (enabled) {
                manager.addUserRestriction(adminComponent, key)
            } else {
                manager.clearUserRestriction(adminComponent, key)
            }
            PolicyResult(true, if (enabled) "Đã bật: $label" else "Đã tắt: $label")
        }.getOrElse { e ->
            PolicyResult(false, "Không thể thay đổi $label: ${e.localizedMessage ?: ""}")
        }
    }

    fun setAlwaysOnVpn(enabled: Boolean): PolicyResult {
        val manager = dpm ?: return PolicyResult(false, "Thiết bị không hỗ trợ")
        if (!isDeviceOwner()) {
            return PolicyResult(false, "Cần quyền Device Owner để bật Always-on VPN tự động.")
        }
        return runCatching {
            manager.setAlwaysOnVpnPackage(
                adminComponent,
                if (enabled) context.packageName else null,
                false // Do NOT lockdown all traffic so banking apps never lose network
            )
            PolicyResult(
                true,
                if (enabled) "Đã ghim Khiên DNS ZenLock luôn chạy (Always-on)" else "Đã tắt ghim Always-on VPN"
            )
        }.getOrElse { e ->
            PolicyResult(false, "Không thể cấu hình Always-on VPN: ${e.localizedMessage ?: ""}")
        }
    }

    fun applyAllAntiBypass(settings: ZenSettings, customDomains: List<String>) {
        if (!isDeviceOwner()) return
        setUninstallBlocked(settings.antiBypassUninstall)
        setUserRestriction(
            UserManager.DISALLOW_CONFIG_PRIVATE_DNS,
            settings.antiBypassPrivateDns,
            "Khóa Private DNS"
        )
        setUserRestriction(
            UserManager.DISALLOW_CONFIG_VPN,
            settings.antiBypassVpnConfig,
            "Khóa cài đặt VPN"
        )
        setUserRestriction(
            UserManager.DISALLOW_SAFE_BOOT,
            settings.antiBypassSafeBoot,
            "Chặn Safe Boot"
        )
        setUserRestriction(
            UserManager.DISALLOW_INSTALL_APPS,
            settings.antiBypassInstallApps,
            "Chặn cài app mới"
        )
        if (settings.antiBypassChromePolicy) {
            applyChromeManagedPolicies(settings, customDomains)
        } else {
            clearChromePolicies()
        }
    }

    fun isPrivateDnsConfigured(): Boolean {
        if (!isDeviceOwner() || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return runCatching {
            dpm?.getGlobalPrivateDnsMode(adminComponent) == DevicePolicyManager.PRIVATE_DNS_MODE_PROVIDER_HOSTNAME
        }.getOrDefault(false)
    }

    fun getCurrentPrivateDnsHost(): String? {
        if (!isDeviceOwner() || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching { dpm?.getGlobalPrivateDnsHost(adminComponent) }.getOrNull()
    }

    fun clearDeviceOwnerSafely(lockedPackages: List<String>): PolicyResult {
        val manager = dpm ?: return PolicyResult(false, "Thiết bị không hỗ trợ")
        if (!isDeviceOwner()) {
            return PolicyResult(false, "ZenLock hiện không phải Device Owner.")
        }
        return runCatching {
            // Release all suspended/hidden apps first so nothing stays trapped
            if (lockedPackages.isNotEmpty()) {
                runCatching {
                    manager.setPackagesSuspended(adminComponent, lockedPackages.toTypedArray(), false)
                }
                lockedPackages.forEach { pkg ->
                    runCatching { manager.setApplicationHidden(adminComponent, pkg, false) }
                }
            }
            manager.setUninstallBlocked(adminComponent, context.packageName, false)
            manager.clearUserRestriction(adminComponent, UserManager.DISALLOW_CONFIG_PRIVATE_DNS)
            manager.clearUserRestriction(adminComponent, UserManager.DISALLOW_CONFIG_VPN)
            manager.clearUserRestriction(adminComponent, UserManager.DISALLOW_SAFE_BOOT)
            manager.clearUserRestriction(adminComponent, UserManager.DISALLOW_INSTALL_APPS)
            manager.setApplicationRestrictions(adminComponent, "com.android.chrome", Bundle())
            runCatching { manager.setAlwaysOnVpnPackage(adminComponent, null, false) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching { manager.setGlobalPrivateDnsModeOpportunistic(adminComponent) }
            }
            @Suppress("DEPRECATION")
            manager.clearDeviceOwnerApp(context.packageName)
            PolicyResult(true, "Đã gỡ quyền Device Owner an toàn và mở lại toàn bộ ứng dụng.")
        }.getOrElse { e ->
            PolicyResult(false, "Lỗi gỡ Device Owner: ${e.localizedMessage ?: "Không rõ"}")
        }
    }

    @Suppress("UNUSED_PARAMETER")
    fun startVpnServiceIfReady() {
        ZenDnsVpnService.start(context)
    }
}
