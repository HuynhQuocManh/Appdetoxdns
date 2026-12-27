package com.example.data.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

enum class AppCategory(val label: String) {
    ALL("Tất cả"),
    SOCIAL("Mạng xã hội"),
    BROWSER("Trình duyệt"),
    ENTERTAINMENT("Giải trí"),
    GAME("Game"),
    BANKING("Ngân hàng"),
    OTHER("Khác")
}

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val category: AppCategory,
    val icon: Drawable?,
    val isBankingSafe: Boolean,
    val isProtectedSystem: Boolean
)

class InstalledAppsProvider(private val context: Context) {

    // Critical apps that must NEVER be locked so the device stays callable & recoverable
    private val protectedPackages = setOf(
        context.packageName,
        "com.android.settings",
        "com.android.systemui",
        "com.android.phone",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.android.mms",
        "com.google.android.apps.messaging",
        "com.android.contacts",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller"
    )

    private val bankingKeywords = listOf(
        "vietcombank", "vcb", "techcombank", "tcb", "mbbank", "bidv", "agribank",
        "vpbank", "tpbank", "acb", "sacombank", "vib", "shb", "hdbank", "ocb",
        "msb", "seabank", "eximbank", "lpbank", "cake", "timo", "momo", "zalopay",
        "vnpay", "viettelpay", "viettelmoney", "shopee.pay", "airpay", "bank",
        "banking", "ebanking", "smartbanking", "digibank", "mbv", "abbank",
        "baovietbank", "namabank", "ncb", "pgbank", "pvcombank"
    )

    private val browserKeywords = listOf(
        "chrome", "browser", "firefox", "opera", "brave", "edge", "samsunginternet",
        "sbrowser", "coccoc", "duckduckgo", "ucbrowser", "kiwi", "vivaldi", "torproject",
        "yandex", "puffin", "via.gp", "mark.via"
    )

    private val socialKeywords = listOf(
        "facebook", "katana", "orca", "messenger", "instagram", "tiktok", "musically",
        "trill", "twitter", "reddit", "threads", "snapchat", "telegram", "zalo",
        "discord", "tumblr", "pinterest", "vkontakte", "wechat", "line.android"
    )

    private val entertainmentKeywords = listOf(
        "youtube", "netflix", "spotify", "twitch", "bilibili", "vieon", "fptplay",
        "vtvgo", "iqiyi", "wetv", "zingmp3", "soundcloud", "douyin", "kuaishou",
        "vimeo", "dailymotion", "disney"
    )

    private val gameKeywords = listOf(
        "game", "garena", "riot", "supercell", "pubg", "mobile.legends", "roblox",
        "minecraft", "genshin", "honkai", "freefire", "lienquan", "fifa", "codm",
        "clash", "brawl", "candycrush", "ea.gp", "gameloft", "mihoyo", "hoyoverse"
    )

    suspend fun loadLaunchableApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

        val homePackage = resolveDefaultHomePackage(pm)
        val seen = mutableSetOf<String>()

        resolved.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            if (!seen.add(pkg)) return@mapNotNull null
            if (pkg == context.packageName) return@mapNotNull null
            if (pkg == homePackage) return@mapNotNull null

            val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
            val icon = runCatching { info.loadIcon(pm) }.getOrNull()
            val isBanking = isBankingApp(pkg, label)
            val isSystemProtected = pkg in protectedPackages
            val category = classifyApp(pkg, label, isBanking)

            InstalledAppInfo(
                packageName = pkg,
                label = label,
                category = category,
                icon = icon,
                isBankingSafe = isBanking,
                isProtectedSystem = isSystemProtected
            )
        }.sortedWith(
            compareBy<InstalledAppInfo> { it.isProtectedSystem }
                .thenBy { it.isBankingSafe }
                .thenBy { categorySortOrder(it.category) }
                .thenBy { it.label.lowercase(Locale.ROOT) }
        )
    }

    private fun resolveDefaultHomePackage(pm: PackageManager): String? {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val res = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.resolveActivity(homeIntent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return res?.activityInfo?.packageName
    }

    private fun isBankingApp(pkg: String, label: String): Boolean {
        val combined = "${pkg.lowercase(Locale.ROOT)} ${label.lowercase(Locale.ROOT)}"
        return bankingKeywords.any { combined.contains(it) }
    }

    private fun classifyApp(pkg: String, label: String, isBanking: Boolean): AppCategory {
        if (isBanking) return AppCategory.BANKING
        val combined = "${pkg.lowercase(Locale.ROOT)} ${label.lowercase(Locale.ROOT)}"
        return when {
            browserKeywords.any { combined.contains(it) } -> AppCategory.BROWSER
            socialKeywords.any { combined.contains(it) } -> AppCategory.SOCIAL
            entertainmentKeywords.any { combined.contains(it) } -> AppCategory.ENTERTAINMENT
            gameKeywords.any { combined.contains(it) } -> AppCategory.GAME
            else -> AppCategory.OTHER
        }
    }

    private fun categorySortOrder(category: AppCategory): Int = when (category) {
        AppCategory.SOCIAL -> 0
        AppCategory.BROWSER -> 1
        AppCategory.ENTERTAINMENT -> 2
        AppCategory.GAME -> 3
        AppCategory.OTHER -> 4
        AppCategory.BANKING -> 5
        AppCategory.ALL -> 6
    }
}
