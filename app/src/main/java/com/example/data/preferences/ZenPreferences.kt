package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.zenDataStore: DataStore<Preferences> by preferencesDataStore(name = "zenlock_prefs")

enum class DnsProvider(
    val id: String,
    val label: String,
    val description: String,
    val primaryIp: String,
    val secondaryIp: String,
    val privateDnsHost: String,
    val dohUrl: String
) {
    CLOUDFLARE_FAMILY(
        id = "cloudflare_family",
        label = "Cloudflare Family",
        description = "Nhanh nhất • Chặn web 18+ & mã độc",
        primaryIp = "1.1.1.3",
        secondaryIp = "1.0.0.3",
        privateDnsHost = "family.cloudflare-dns.com",
        dohUrl = "https://family.cloudflare-dns.com/dns-query"
    ),
    ADGUARD_FAMILY(
        id = "adguard_family",
        label = "AdGuard Family",
        description = "Chặn web 18+, quảng cáo độc hại & bật SafeSearch",
        primaryIp = "94.140.14.15",
        secondaryIp = "94.140.15.16",
        privateDnsHost = "family.adguard-dns.com",
        dohUrl = "https://family.adguard-dns.com/dns-query"
    ),
    CLEANBROWSING_ADULT(
        id = "cleanbrowsing_adult",
        label = "CleanBrowsing Adult",
        description = "Lọc nghiêm ngặt nội dung người lớn & proxy",
        primaryIp = "185.228.168.168",
        secondaryIp = "185.228.169.168",
        privateDnsHost = "adult-filter-dns.cleanbrowsing.org",
        dohUrl = "https://doh.cleanbrowsing.org/doh/adult-filter/"
    ),
    OPENDNS_FAMILY(
        id = "opendns_family",
        label = "OpenDNS FamilyShield",
        description = "Chặn nội dung người lớn & lừa đảo toàn cầu",
        primaryIp = "208.67.222.123",
        secondaryIp = "208.67.220.123",
        privateDnsHost = "familyshield.opendns.com",
        dohUrl = "https://doh.familyshield.opendns.com/dns-query"
    );

    companion object {
        fun fromId(id: String?): DnsProvider =
            entries.firstOrNull { it.id == id } ?: CLOUDFLARE_FAMILY
    }
}

enum class ThemeMode(val id: String, val label: String) {
    SYSTEM("system", "Hệ thống"),
    LIGHT("light", "Sáng"),
    DARK("dark", "Tối");

    companion object {
        fun fromId(id: String?): ThemeMode =
            entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

data class ZenSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dnsProvider: DnsProvider = DnsProvider.CLOUDFLARE_FAMILY,
    val vpnShieldEnabled: Boolean = false,
    val blockAdult: Boolean = true,
    val blockGambling: Boolean = true,
    val blockMalware: Boolean = true,
    val blockSocial: Boolean = false,
    val antiBypassUninstall: Boolean = false,
    val antiBypassPrivateDns: Boolean = false,
    val antiBypassVpnConfig: Boolean = false,
    val antiBypassSafeBoot: Boolean = false,
    val antiBypassChromePolicy: Boolean = false,
    val antiBypassInstallApps: Boolean = false,
    val streakStartMillis: Long = System.currentTimeMillis(),
    val totalWebBlockedCount: Int = 0,
    val totalSessionsCompleted: Int = 0,
    val emergencyCooldownUntilMillis: Long = 0L,
    val emergencyCooldownTargetPkg: String? = null,
    val updateUrl: String = "",
    val updateNote: String = "",
    val lastUpdateSyncMillis: Long = 0L
)

class ZenPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DNS_PROVIDER = stringPreferencesKey("dns_provider")
        val VPN_SHIELD_ENABLED = booleanPreferencesKey("vpn_shield_enabled")
        val BLOCK_ADULT = booleanPreferencesKey("block_adult")
        val BLOCK_GAMBLING = booleanPreferencesKey("block_gambling")
        val BLOCK_MALWARE = booleanPreferencesKey("block_malware")
        val BLOCK_SOCIAL = booleanPreferencesKey("block_social")
        val ANTI_BYPASS_UNINSTALL = booleanPreferencesKey("anti_bypass_uninstall")
        val ANTI_BYPASS_PRIVATE_DNS = booleanPreferencesKey("anti_bypass_private_dns")
        val ANTI_BYPASS_VPN_CONFIG = booleanPreferencesKey("anti_bypass_vpn_config")
        val ANTI_BYPASS_SAFE_BOOT = booleanPreferencesKey("anti_bypass_safe_boot")
        val ANTI_BYPASS_CHROME = booleanPreferencesKey("anti_bypass_chrome")
        val ANTI_BYPASS_INSTALL_APPS = booleanPreferencesKey("anti_bypass_install_apps")
        val STREAK_START = longPreferencesKey("streak_start_millis")
        val WEB_BLOCKED_COUNT = intPreferencesKey("web_blocked_count")
        val SESSIONS_COMPLETED = intPreferencesKey("sessions_completed")
        val EMERGENCY_COOLDOWN_UNTIL = longPreferencesKey("emergency_cooldown_until")
        val EMERGENCY_COOLDOWN_PKG = stringPreferencesKey("emergency_cooldown_pkg")
        val UPDATE_URL = stringPreferencesKey("update_url")
        val UPDATE_NOTE = stringPreferencesKey("update_note")
        val LAST_UPDATE_SYNC = longPreferencesKey("last_update_sync_millis")
    }

    val settingsFlow: Flow<ZenSettings> = context.zenDataStore.data.map { prefs ->
        ZenSettings(
            themeMode = ThemeMode.fromId(prefs[Keys.THEME_MODE]),
            dnsProvider = DnsProvider.fromId(prefs[Keys.DNS_PROVIDER]),
            vpnShieldEnabled = prefs[Keys.VPN_SHIELD_ENABLED] ?: false,
            blockAdult = prefs[Keys.BLOCK_ADULT] ?: true,
            blockGambling = prefs[Keys.BLOCK_GAMBLING] ?: true,
            blockMalware = prefs[Keys.BLOCK_MALWARE] ?: true,
            blockSocial = prefs[Keys.BLOCK_SOCIAL] ?: false,
            antiBypassUninstall = prefs[Keys.ANTI_BYPASS_UNINSTALL] ?: false,
            antiBypassPrivateDns = prefs[Keys.ANTI_BYPASS_PRIVATE_DNS] ?: false,
            antiBypassVpnConfig = prefs[Keys.ANTI_BYPASS_VPN_CONFIG] ?: false,
            antiBypassSafeBoot = prefs[Keys.ANTI_BYPASS_SAFE_BOOT] ?: false,
            antiBypassChromePolicy = prefs[Keys.ANTI_BYPASS_CHROME] ?: false,
            antiBypassInstallApps = prefs[Keys.ANTI_BYPASS_INSTALL_APPS] ?: false,
            streakStartMillis = prefs[Keys.STREAK_START] ?: System.currentTimeMillis(),
            totalWebBlockedCount = prefs[Keys.WEB_BLOCKED_COUNT] ?: 0,
            totalSessionsCompleted = prefs[Keys.SESSIONS_COMPLETED] ?: 0,
            emergencyCooldownUntilMillis = prefs[Keys.EMERGENCY_COOLDOWN_UNTIL] ?: 0L,
            emergencyCooldownTargetPkg = prefs[Keys.EMERGENCY_COOLDOWN_PKG],
            updateUrl = prefs[Keys.UPDATE_URL] ?: "",
            updateNote = prefs[Keys.UPDATE_NOTE] ?: "",
            lastUpdateSyncMillis = prefs[Keys.LAST_UPDATE_SYNC] ?: 0L
        )
    }

    suspend fun getSettingsOnce(): ZenSettings = settingsFlow.first()

    suspend fun ensureStreakInitialized() {
        context.zenDataStore.edit { prefs ->
            if (prefs[Keys.STREAK_START] == null) {
                prefs[Keys.STREAK_START] = System.currentTimeMillis()
            }
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.zenDataStore.edit { it[Keys.THEME_MODE] = mode.id }
    }

    suspend fun setDnsProvider(provider: DnsProvider) {
        context.zenDataStore.edit { it[Keys.DNS_PROVIDER] = provider.id }
    }

    suspend fun setVpnShieldEnabled(enabled: Boolean) {
        context.zenDataStore.edit { it[Keys.VPN_SHIELD_ENABLED] = enabled }
    }

    suspend fun setBlockCategory(
        adult: Boolean? = null,
        gambling: Boolean? = null,
        malware: Boolean? = null,
        social: Boolean? = null
    ) {
        context.zenDataStore.edit { prefs ->
            adult?.let { prefs[Keys.BLOCK_ADULT] = it }
            gambling?.let { prefs[Keys.BLOCK_GAMBLING] = it }
            malware?.let { prefs[Keys.BLOCK_MALWARE] = it }
            social?.let { prefs[Keys.BLOCK_SOCIAL] = it }
        }
    }

    suspend fun setAntiBypass(
        uninstall: Boolean? = null,
        privateDns: Boolean? = null,
        vpnConfig: Boolean? = null,
        safeBoot: Boolean? = null,
        chromePolicy: Boolean? = null,
        installApps: Boolean? = null
    ) {
        context.zenDataStore.edit { prefs ->
            uninstall?.let { prefs[Keys.ANTI_BYPASS_UNINSTALL] = it }
            privateDns?.let { prefs[Keys.ANTI_BYPASS_PRIVATE_DNS] = it }
            vpnConfig?.let { prefs[Keys.ANTI_BYPASS_VPN_CONFIG] = it }
            safeBoot?.let { prefs[Keys.ANTI_BYPASS_SAFE_BOOT] = it }
            chromePolicy?.let { prefs[Keys.ANTI_BYPASS_CHROME] = it }
            installApps?.let { prefs[Keys.ANTI_BYPASS_INSTALL_APPS] = it }
        }
    }

    suspend fun incrementWebBlockedCount() {
        context.zenDataStore.edit { prefs ->
            val current = prefs[Keys.WEB_BLOCKED_COUNT] ?: 0
            prefs[Keys.WEB_BLOCKED_COUNT] = current + 1
        }
    }

    suspend fun incrementCompletedSessions(count: Int = 1) {
        context.zenDataStore.edit { prefs ->
            val current = prefs[Keys.SESSIONS_COMPLETED] ?: 0
            prefs[Keys.SESSIONS_COMPLETED] = current + count
        }
    }

    suspend fun resetStreak() {
        context.zenDataStore.edit { it[Keys.STREAK_START] = System.currentTimeMillis() }
    }

    suspend fun setEmergencyCooldown(untilMillis: Long, packageName: String?) {
        context.zenDataStore.edit { prefs ->
            prefs[Keys.EMERGENCY_COOLDOWN_UNTIL] = untilMillis
            if (packageName != null) {
                prefs[Keys.EMERGENCY_COOLDOWN_PKG] = packageName
            } else {
                prefs.remove(Keys.EMERGENCY_COOLDOWN_PKG)
            }
        }
    }

    suspend fun setUpdateConfig(url: String, note: String, syncedAtMillis: Long) {
        context.zenDataStore.edit { prefs ->
            prefs[Keys.UPDATE_URL] = url
            prefs[Keys.UPDATE_NOTE] = note
            prefs[Keys.LAST_UPDATE_SYNC] = syncedAtMillis
        }
    }
}
