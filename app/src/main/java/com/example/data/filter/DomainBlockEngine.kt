package com.example.data.filter

import com.example.data.preferences.ZenSettings
import java.util.Locale

data class DomainCheckResult(
    val normalizedDomain: String,
    val isBlocked: Boolean,
    val category: String, // SAFE, ADULT, GAMBLING, MALWARE, SOCIAL, CUSTOM
    val reason: String
)

object DomainBlockEngine {

    // Essential allowlist to guarantee banking, government, search, and OS updates stay safe
    private val SAFE_ALLOWLIST = setOf(
        "vietcombank.com.vn", "techcombank.com.vn", "mbbank.com.vn",
        "bidv.com.vn", "agribank.com.vn", "acb.com.vn", "vpbank.com.vn",
        "tpb.vn", "sacombank.com.vn", "vib.com.vn", "shb.com.vn",
        "hdbank.com.vn", "ocb.com.vn", "msb.com.vn", "seabank.com.vn",
        "momo.vn", "zalopay.vn", "vnpay.vn", "napas.com.vn",
        "google.com", "gstatic.com", "googleapis.com", "android.com",
        "cloudflare.com", "cloudflare-dns.com", "adguard-dns.com",
        "cleanbrowsing.org", "opendns.com", "wikipedia.org",
        "chinhphu.vn", "baochinhphu.vn", "gov.vn", "edu.vn"
    )

    // Curated domain patterns for local DNS blocking (paired with Family DNS upstream 1.1.1.3 / 94.140.14.15)
    private val ADULT_DOMAINS = setOf(
        "pornhub.com", "xvideos.com", "xnxx.com", "xhamster.com",
        "redtube.com", "youporn.com", "spankbang.com", "eporner.com",
        "beeg.com", "tube8.com", "chaturbate.com", "stripchat.com",
        "cam4.com", "bongacams.com", "livejasmin.com", "onlyfans.com",
        "brazzers.com", "bangbros.com", "naughtyamerica.com",
        "realitykings.com", "rule34.xxx", "nhentai.net", "hanime.tv",
        "hentaihaven.xxx", "missav.com", "javhd.com", "javbus.com",
        "vlxx.com", "vlxx.tv", "sextop1.net", "phimsex.vn",
        "thiendia.com", "xamvn.id", "porntrex.com", "motherless.com",
        "efukt.com", "hqporner.com", "txxx.com", "thumbzilla.com",
        "porn.com", "sex.com", "xxx.com", "fansly.com"
    )

    // Keywords checked strictly on domain labels (avoids blocking safe substrings like "assets", "class", "essex")
    private val ADULT_DOMAIN_TOKENS = setOf(
        "porn", "porno", "pornhub", "xvideos", "xnxx", "xhamster",
        "hentai", "nsfw", "xxx", "javhd", "missav", "vlxx", "sextop",
        "phimsex", "truyensex", "chaturbate", "stripchat", "camgirl",
        "redtube", "youporn", "spankbang", "onlyfans", "brazzers",
        "nhentai", "rule34", "erotica", "fetish", "webcamsex", "adultvideo"
    )

    private val ADULT_TLDS = setOf(".xxx", ".adult", ".porn", ".sex", ".cam")

    private val GAMBLING_DOMAINS = setOf(
        "bet365.com", "1xbet.com", "fun88.com", "w88.com", "fb88.com",
        "m88.com", "bk8.com", "kubet.com", "jun88.com", "hi88.com",
        "shbet.com", "f8bet.com", "go88.com", "sunwin.com", "rikvip.com",
        "stake.com", "roobet.com", "bwin.com", "pokerstars.com", "draftkings.com",
        "888casino.com", "williamhill.com", "unibet.com", "melbet.com"
    )

    private val GAMBLING_TOKENS = setOf(
        "casino", "kubet", "jun88", "hi88", "shbet", "f8bet",
        "go88", "sunwin", "rikvip", "tx88", "nhacai", "cacuoc",
        "lode", "xoso88", "bet88", "w88", "fb88", "1xbet", "bet365"
    )

    private val MALWARE_SCAM_DOMAINS = setOf(
        "grabify.link", "iplogger.org", "bit-ly-verify.com",
        "secure-login-update.xyz", "free-robux-claim.xyz",
        "crypto-giveaway-live.com", "wallet-restore-now.top"
    )

    private val SOCIAL_DOMAINS = setOf(
        "tiktok.com", "vm.tiktok.com", "facebook.com", "fb.com", "m.facebook.com",
        "instagram.com", "reddit.com", "twitter.com", "x.com",
        "threads.net", "snapchat.com", "twitch.tv", "9gag.com", "pinterest.com"
    )

    fun normalizeDomain(raw: String): String {
        var cleaned = raw.trim().lowercase(Locale.ROOT)
        cleaned = cleaned.removePrefix("https://").removePrefix("http://")
        cleaned = cleaned.substringBefore("/").substringBefore("?").substringBefore("#")
        cleaned = cleaned.substringBefore(":")
        cleaned = cleaned.removePrefix("www.")
        cleaned = cleaned.trimEnd('.')
        return cleaned
    }

    fun isValidDomainFormat(raw: String): Boolean {
        val domain = normalizeDomain(raw)
        if (domain.length < 3 || domain.length > 253 || !domain.contains('.')) return false
        val regex = Regex("^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?)+$")
        return regex.matches(domain)
    }

    fun checkDomain(
        rawDomain: String,
        settings: ZenSettings,
        customDomains: Set<String>
    ): DomainCheckResult {
        val domain = normalizeDomain(rawDomain)
        if (domain.isBlank()) {
            return DomainCheckResult("", false, "SAFE", "Tên miền trống")
        }

        // Never block critical safe allowlist (banking, OS, DNS resolvers)
        if (matchesDomainSet(domain, SAFE_ALLOWLIST)) {
            return DomainCheckResult(
                normalizedDomain = domain,
                isBlocked = false,
                category = "SAFE",
                reason = "Thuộc danh sách an toàn (ngân hàng / hệ thống)"
            )
        }

        // 1. Custom user blocklist (highest block priority)
        if (matchesDomainSet(domain, customDomains)) {
            return DomainCheckResult(
                normalizedDomain = domain,
                isBlocked = true,
                category = "CUSTOM",
                reason = "Nằm trong danh sách chặn tùy chỉnh của bạn"
            )
        }

        // 2. Adult / 18+ filter
        if (settings.blockAdult) {
            if (matchesDomainSet(domain, ADULT_DOMAINS) ||
                ADULT_TLDS.any { domain.endsWith(it) } ||
                matchesToken(domain, ADULT_DOMAIN_TOKENS)
            ) {
                return DomainCheckResult(
                    normalizedDomain = domain,
                    isBlocked = true,
                    category = "ADULT",
                    reason = "Nội dung người lớn (18+) bị chặn bởi Khiên ZenLock"
                )
            }
        }

        // 3. Gambling & betting filter
        if (settings.blockGambling) {
            if (matchesDomainSet(domain, GAMBLING_DOMAINS) ||
                matchesToken(domain, GAMBLING_TOKENS)
            ) {
                return DomainCheckResult(
                    normalizedDomain = domain,
                    isBlocked = true,
                    category = "GAMBLING",
                    reason = "Trang cờ bạc / cá cược trực tuyến bị chặn"
                )
            }
        }

        // 4. Malware & phishing filter
        if (settings.blockMalware && matchesDomainSet(domain, MALWARE_SCAM_DOMAINS)) {
            return DomainCheckResult(
                normalizedDomain = domain,
                isBlocked = true,
                category = "MALWARE",
                reason = "Trang nghi ngờ lừa đảo / mã độc"
            )
        }

        // 5. Optional Social media detox
        if (settings.blockSocial && matchesDomainSet(domain, SOCIAL_DOMAINS)) {
            return DomainCheckResult(
                normalizedDomain = domain,
                isBlocked = true,
                category = "SOCIAL",
                reason = "Mạng xã hội đang bị tạm chặn trong chế độ cai nghiện"
            )
        }

        return DomainCheckResult(
            normalizedDomain = domain,
            isBlocked = false,
            category = "SAFE",
            reason = "Cho phép truy cập (sẽ tiếp tục lọc qua ${settings.dnsProvider.label})"
        )
    }

    /**
     * Generates a Chrome URLBlocklist array for DevicePolicyManager.setApplicationRestrictions()
     * so Chromium enforces blocking directly in addition to Private DNS / local VPN DNS.
     */
    fun buildChromeUrlBlocklist(
        settings: ZenSettings,
        customDomains: List<String>
    ): Array<String> {
        val list = linkedSetOf<String>()
        customDomains.forEach { d ->
            val norm = normalizeDomain(d)
            if (norm.isNotBlank()) list.add(norm)
        }
        if (settings.blockAdult) {
            list.addAll(ADULT_DOMAINS)
        }
        if (settings.blockGambling) {
            list.addAll(GAMBLING_DOMAINS)
        }
        if (settings.blockMalware) {
            list.addAll(MALWARE_SCAM_DOMAINS)
        }
        if (settings.blockSocial) {
            list.addAll(SOCIAL_DOMAINS)
        }
        return list.toTypedArray()
    }

    fun countRules(settings: ZenSettings, customCount: Int): Int {
        var total = customCount
        if (settings.blockAdult) total += ADULT_DOMAINS.size + ADULT_DOMAIN_TOKENS.size
        if (settings.blockGambling) total += GAMBLING_DOMAINS.size + GAMBLING_TOKENS.size
        if (settings.blockMalware) total += MALWARE_SCAM_DOMAINS.size
        if (settings.blockSocial) total += SOCIAL_DOMAINS.size
        return total
    }

    private fun matchesDomainSet(domain: String, rules: Set<String>): Boolean {
        if (domain in rules) return true
        var idx = domain.indexOf('.')
        while (idx >= 0 && idx < domain.length - 1) {
            val parent = domain.substring(idx + 1)
            if (parent in rules) return true
            idx = domain.indexOf('.', idx + 1)
        }
        return false
    }

    private fun matchesToken(domain: String, tokens: Set<String>): Boolean {
        val labels = domain.split('.', '-', '_')
        return labels.any { label ->
            tokens.any { token ->
                label == token || (token.length >= 5 && label.contains(token))
            }
        }
    }
}
