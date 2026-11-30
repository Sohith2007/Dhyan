package app.dhyan.engine

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import app.dhyan.core.AppsRepo
import app.dhyan.core.Budget
import app.dhyan.core.FocusState
import app.dhyan.core.Foreground
import app.dhyan.core.now

enum class BlockReason { FOCUS, LIMIT, WEBSITE, STUDY }

sealed interface Verdict {
    data object Allow : Verdict
    data class Block(
        val reason: BlockReason,
        val appId: String,
        val usedMs: Long,
        val limitMs: Long,
        val strict: Boolean = false,
    ) : Verdict
}

/**
 * The decision layer. Deliberately free of Android dependencies so every rule
 * can be exercised on the JVM without a device.
 */
class Guard(
    private val selfPackage: String,
    private val homePackage: String?,
) {

    fun evaluate(
        fg: Foreground,
        focus: FocusState,
        budgets: List<Budget>,
        usageToday: Map<String, Long>,
        at: Long = now(),
        studyPackages: Set<String> = emptySet(),
    ): Verdict {
        val pkg = fg.packageName

        if (pkg == selfPackage) return Verdict.Allow
        if (pkg in AppsRepo.ALWAYS_ALLOWED) return Verdict.Allow
        if (pkg == homePackage) return Verdict.Allow
        // The system settings surface is the only way out of a bad permission state.
        if (pkg.startsWith("com.android.settings")) return Verdict.Allow

        if (focus.running && !focus.paused && !focus.isBreak) {
            // Study mode is enforced at the content layer (channel / domain).
            // Letting the app through here avoids a package-level block that
            // would make an allowlisted channel impossible to watch.
            if (pkg in studyPackages) return Verdict.Allow
            if (pkg in focus.allowedApps) return Verdict.Allow

            val isDistracting =
                pkg in AppsRepo.DEFAULT_DISTRACTING || budgets.any { it.appId == pkg }
            if (focus.blockAllApps || focus.lockedIn || isDistracting) {
                return Verdict.Block(
                    reason = BlockReason.FOCUS,
                    appId = pkg,
                    usedMs = focus.elapsedMs(at),
                    limitMs = focus.plannedMs,
                    strict = focus.lockedIn,
                )
            }
            return Verdict.Allow
        }

        val budget = budgets.firstOrNull { it.appId == pkg } ?: return Verdict.Allow
        if (!budget.enabled) return Verdict.Allow

        val used = usageToday[pkg] ?: 0L
        val strictActive = budget.strictUntil > at
        if (strictActive) {
            // Strict mode deliberately overrides snooze and pause. That is the
            // promise the user made when they enabled it.
            return if (used >= budget.limitMs) {
                Verdict.Block(BlockReason.LIMIT, pkg, used, budget.limitMs, strict = true)
            } else {
                Verdict.Allow
            }
        }

        if (budget.snoozeUntil > at) return Verdict.Allow
        if (budget.pausedUntil > at) return Verdict.Allow

        return if (used >= budget.limitMs) {
            Verdict.Block(BlockReason.LIMIT, pkg, used, budget.limitMs)
        } else {
            Verdict.Allow
        }
    }

    companion object {
        fun resolveHomePackage(context: Context): String? {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            return try {
                context.packageManager
                    .resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
                    ?.activityInfo?.packageName
            } catch (e: Exception) {
                null
            }
        }
    }
}
