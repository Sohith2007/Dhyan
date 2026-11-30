package app.dhyan.core

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import java.time.LocalDate

data class Foreground(
    val packageName: String,
    val className: String?,
    val since: Long,
)

class UsageRepo(private val context: Context) {

    private val usm =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

    fun hasPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = try {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } catch (e: Exception) {
            AppOpsManager.MODE_ERRORED
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun forDay(date: LocalDate): Map<String, Long> =
        forRange(startOfDayMillis(date), endOfDayMillis(date))

    /**
     * Sums foreground time per package. Bounded to the requested window so a
     * "today" query never counts tomorrow's bucket.
     */
    fun forRange(start: Long, end: Long): Map<String, Long> {
        if (!hasPermission()) return emptyMap()
        val stats = try {
            usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end)
        } catch (e: Exception) {
            null
        } ?: return emptyMap()

        val out = HashMap<String, Long>()
        for (s in stats) {
            val pkg = s.packageName ?: continue
            val ms = s.totalTimeInForeground
            if (ms <= 0) continue
            out[pkg] = (out[pkg] ?: 0L) + ms
        }
        return out
    }

    fun today(): Map<String, Long> = forDay(java.time.LocalDate.now())

    fun totalToday(): Long = today().values.sum()

    /**
     * The foreground app right now, derived from the last usage event. Returns
     * null when the last event was a pause (i.e. the user is on the home screen).
     */
    fun foregroundNow(): Foreground? {
        if (!hasPermission()) return null
        val end = System.currentTimeMillis()
        val events = try {
            usm.queryEvents(end - 120_000L, end)
        } catch (e: Exception) {
            null
        } ?: return null

        val e = UsageEvents.Event()
        var result: Foreground? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            @Suppress("DEPRECATION")
            when (e.eventType) {
                UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                    result = Foreground(
                        packageName = e.packageName ?: continue,
                        className = e.className,
                        since = e.timeStamp,
                    )
                }
                UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                    if (result != null && result.packageName == e.packageName) result = null
                }
            }
        }
        if (result != null && System.currentTimeMillis() - result.since > 6 * 60 * 60 * 1000L) {
            // A stale resumed event after a reboot or a missed pause: distrust it.
            return null
        }
        return result
    }

    /** Events in a window, used for the hourly rollup. */
    fun eventsSince(since: Long): List<UsageEvents.Event> {
        val out = ArrayList<UsageEvents.Event>()
        val events = try {
            usm.queryEvents(since, System.currentTimeMillis())
        } catch (e: Exception) {
            null
        } ?: return out
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            out.add(e)
        }
        return out
    }
}
