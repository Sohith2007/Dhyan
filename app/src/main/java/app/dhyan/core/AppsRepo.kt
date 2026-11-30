package app.dhyan.core

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable

data class InstalledApp(val packageName: String, val label: String)

class AppsRepo(private val context: Context) {

    private val pm: PackageManager = context.packageManager
    private val labelCache = HashMap<String, String>()
    private val iconCache = HashMap<String, Drawable?>()

    fun launchableApps(): List<InstalledApp> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val infos = pm.queryIntentActivities(intent, 0)
        val seen = HashSet<String>()
        val out = ArrayList<InstalledApp>()
        for (info in infos) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == context.packageName) continue
            if (!seen.add(pkg)) continue
            out.add(InstalledApp(pkg, label(pkg)))
        }
        return out.sortedBy { it.label.lowercase() }
    }

    fun label(pkg: String): String = labelCache.getOrPut(pkg) {
        try {
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (e: Exception) {
            pkg.substringAfterLast('.')
        }
    }

    fun icon(pkg: String): Drawable? {
        if (iconCache.containsKey(pkg)) return iconCache[pkg]
        val d = try {
            pm.getApplicationIcon(pkg)
        } catch (e: Exception) {
            null
        }
        iconCache[pkg] = d
        return d
    }

    fun isInstalled(pkg: String): Boolean = try {
        pm.getApplicationInfo(pkg, 0)
        true
    } catch (e: Exception) {
        false
    }

    /** Every package that can act as the home screen. Never block these. */
    val homePackages: Set<String> by lazy {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        try {
            pm.queryIntentActivities(intent, 0)
                .mapNotNull { it.activityInfo?.packageName }
                .toSet()
        } catch (e: Exception) {
            emptySet()
        }
    }

    fun installedAmong(packages: Collection<String>): List<InstalledApp> =
        packages.filter { isInstalled(it) }.map { InstalledApp(it, label(it)) }

    companion object {
        /** The short-form and social apps this product exists to contain. */
        val DEFAULT_DISTRACTING = listOf(
            "com.google.android.youtube",
            "com.instagram.android",
            "com.facebook.katana",
            "com.snapchat.android",
            "com.twitter.android",
            "com.zhiliaoapp.musically",
            "com.reddit.frontpage",
            "tv.twitch.android.app",
            "com.linkedin.android",
        )

        /** System surfaces that must never be blocked or the device becomes unusable. */
        val ALWAYS_ALLOWED = setOf(
            "android",
            "com.android.systemui",
            "com.android.settings",
            "com.android.phone",
            "com.android.dialer",
            "com.google.android.dialer",
            "com.samsung.android.dialer",
            "com.samsung.android.incallui",
            "com.oneplus.dialer",
            "com.oplus.dialer",
            "com.coloros.dialer",
            "com.miui.dialer",
            "com.huawei.contacts",
            "com.transsion.dialer",
            "com.android.incallui",
            "com.android.server.telecom",
            "com.android.emergency",
            "com.google.android.emergency",
            "com.android.deskclock",
            "com.google.android.deskclock",
            "com.samsung.android.app.clockpackage",
            "com.oneplus.deskclock",
            "com.oplus.deskclock",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
        )
    }
}
