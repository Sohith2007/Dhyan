package app.dhyan.core

/**
 * Pure rules for the study layer: website domains and YouTube channels.
 *
 * Keeping this free of Android types makes the matching behaviour testable and
 * keeps the accessibility service honest: it only has to extract a domain or a
 * channel handle, not decide policy.
 */
data class WebsiteRule(
    val domain: String,
    val allowed: Boolean,
    val strict: Boolean = false,
)

data class ChannelRule(
    val handle: String,
    val label: String = "",
)

enum class WebsiteDecision {
    ALLOW,
    BLOCK,
    BLOCK_STRICT,
}

object StudyRules {

    /** Browsers whose address bar can be read through accessibility. */
    val BROWSER_PACKAGES = setOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.chrome.dev",
        "com.chrome.canary",
        "com.brave.browser",
        "org.mozilla.firefox",
        "org.mozilla.firefox_beta",
        "com.microsoft.emmx",
        "com.sec.android.app.sbrowser",
        "com.duckduckgo.mobile.android",
        "com.opera.browser",
        "com.opera.gx",
        "com.vivaldi.browser",
    )

    val YOUTUBE_PACKAGES = setOf(
        "com.google.android.youtube",
    )

    /**
     * Accepts what an address bar actually contains: a bare domain, a full URL,
     * or a URL with a path/query. Returns null for search text and empty values.
     */
    fun normalizeDomain(raw: String?): String? {
        var value = raw?.trim()?.lowercase().orEmpty()
        if (value.isEmpty()) return null
        if (value.startsWith("http://")) value = value.removePrefix("http://")
        if (value.startsWith("https://")) value = value.removePrefix("https://")
        value = value.substringBefore('/').substringBefore('?').substringBefore('#')
        value = value.substringBefore(':')
        value = value.removePrefix("www.")
        if (value.isEmpty()) return null
        if (value.any { it.isWhitespace() }) return null
        if (!value.contains('.')) return null
        if (value.startsWith('.') || value.endsWith('.')) return null
        if (value.contains("..")) return null
        val tld = value.substringAfterLast('.')
        if (tld.length < 2 || tld.any { !it.isLetter() }) return null
        return value
    }

    fun matches(rule: String, domain: String): Boolean {
        val r = rule.trim().lowercase().removePrefix("www.")
        if (r.isEmpty()) return false
        return domain == r || domain.endsWith(".$r")
    }

    fun decide(
        domain: String,
        rules: List<WebsiteRule>,
        productiveMode: Boolean,
    ): WebsiteDecision {
        val blocked = rules.firstOrNull { !it.allowed && matches(it.domain, domain) }
        if (blocked != null) {
            return if (blocked.strict) WebsiteDecision.BLOCK_STRICT else WebsiteDecision.BLOCK
        }
        if (productiveMode) {
            val allowed = rules.any { it.allowed && matches(it.domain, domain) }
            return if (allowed) WebsiteDecision.ALLOW else WebsiteDecision.BLOCK
        }
        return WebsiteDecision.ALLOW
    }

    fun normalizeHandle(raw: String): String =
        raw.trim().lowercase().removePrefix("@").replace(Regex("\\s+"), " ")

    /**
     * The accessibility tree exposes handles as "@name" and channel names as
     * plain text. We accept either, but require the whole normalised token to
     * appear so "history" does not match "hi".
     */
    fun channelAllowed(visibleText: String, rules: List<ChannelRule>): Boolean {
        val text = normalizeHandle(visibleText)
        if (text.isEmpty()) return false
        return rules.any { rule ->
            val handle = normalizeHandle(rule.handle)
            val label = normalizeHandle(rule.label)
            (handle.isNotEmpty() && containsToken(text, handle)) ||
                (label.isNotEmpty() && containsToken(text, label))
        }
    }

    fun containsToken(haystack: String, needle: String): Boolean {
        if (needle.isEmpty()) return false
        var index = haystack.indexOf(needle)
        while (index >= 0) {
            val before = haystack.getOrNull(index - 1)
            val after = haystack.getOrNull(index + needle.length)
            val leftOk = before == null || !before.isLetterOrDigit()
            val rightOk = after == null || !after.isLetterOrDigit()
            if (leftOk && rightOk) return true
            index = haystack.indexOf(needle, index + 1)
        }
        return false
    }

    /** A conservative signal that the YouTube surface is a feed, not a player. */
    fun looksLikeYouTubeFeed(texts: Collection<String>): Boolean {
        val set = texts.map { it.trim().lowercase() }.toSet()
        val hasHome = set.any { it == "home" || it == "shorts" }
        val hasProgress = texts.any { Regex("^\\d{1,2}:\\d{2}(:\\d{2})?$").matches(it.trim()) }
        return hasHome && !hasProgress
    }

    fun isHandleLike(text: String): Boolean {
        val t = text.trim()
        return t.startsWith("@") && t.length in 2..80 && t.count { it == '@' } == 1
    }
}
