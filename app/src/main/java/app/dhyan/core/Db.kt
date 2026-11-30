package app.dhyan.core

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Budget(
    val appId: String,
    val limitMs: Long,
    val enabled: Boolean,
    val snoozeUntil: Long,
    val pausedUntil: Long,
    val streakStart: Long,
    val strictUntil: Long = 0L,
)

data class Session(
    val id: Long,
    val mode: String,
    val plannedMs: Long,
    val startedAt: Long,
    val endedAt: Long,
    val completed: Boolean,
    val label: String,
    val tagColor: Int = 0,
)

data class Schedule(
    val id: Long,
    val name: String,
    val daysMask: Int,
    val startMinute: Int,
    val durationMin: Int,
    val enabled: Boolean,
    val strict: Boolean,
    val blockNotifications: Boolean = false,
    val blockLauncher: Boolean = false,
    val alarmEnabled: Boolean = false,
)

data class HeldNotification(
    val id: Long,
    val packageName: String,
    val title: String,
    val body: String,
    val postedAt: Long,
)

class Db(context: Context) : SQLiteOpenHelper(context, "dhyan.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE budget(
                app_id TEXT PRIMARY KEY,
                limit_ms INTEGER NOT NULL,
                enabled INTEGER NOT NULL DEFAULT 1,
                snooze_until INTEGER NOT NULL DEFAULT 0,
                paused_until INTEGER NOT NULL DEFAULT 0,
                streak_start INTEGER NOT NULL DEFAULT 0,
                strict_until INTEGER NOT NULL DEFAULT 0,
                updated_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE usage_daily(
                app_id TEXT NOT NULL,
                day TEXT NOT NULL,
                foreground_ms INTEGER NOT NULL DEFAULT 0,
                productive_ms INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY(app_id, day)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE focus_session(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                mode TEXT NOT NULL,
                planned_ms INTEGER NOT NULL,
                started_at INTEGER NOT NULL,
                ended_at INTEGER NOT NULL DEFAULT 0,
                completed INTEGER NOT NULL DEFAULT 0,
                label TEXT NOT NULL DEFAULT '',
                tag_color INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE schedule(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                days_mask INTEGER NOT NULL,
                start_minute INTEGER NOT NULL,
                duration_min INTEGER NOT NULL,
                enabled INTEGER NOT NULL DEFAULT 1,
                strict INTEGER NOT NULL DEFAULT 0,
                block_notifications INTEGER NOT NULL DEFAULT 0,
                block_launcher INTEGER NOT NULL DEFAULT 0,
                alarm_enabled INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE TABLE goal(day TEXT PRIMARY KEY, target_ms INTEGER NOT NULL, achieved_ms INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE daily_total(day TEXT PRIMARY KEY, total_ms INTEGER NOT NULL, distracting_ms INTEGER NOT NULL)"
        )
        createStudyTables(db)
    }

    private fun createStudyTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS website(
                domain TEXT PRIMARY KEY,
                allowed INTEGER NOT NULL DEFAULT 0,
                strict INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS channel(
                handle TEXT PRIMARY KEY,
                label TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS held_notification(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                package_name TEXT NOT NULL,
                title TEXT NOT NULL DEFAULT '',
                body TEXT NOT NULL DEFAULT '',
                posted_at INTEGER NOT NULL,
                seen INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE budget ADD COLUMN strict_until INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE focus_session ADD COLUMN tag_color INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE schedule ADD COLUMN block_notifications INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE schedule ADD COLUMN block_launcher INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE schedule ADD COLUMN alarm_enabled INTEGER NOT NULL DEFAULT 0")
            createStudyTables(db)
        }
    }

    // ---- budgets ----

    fun budgets(): List<Budget> {
        val out = ArrayList<Budget>()
        readableDatabase.query("budget", null, null, null, null, null, "limit_ms ASC").use { c ->
            while (c.moveToNext()) {
                out.add(
                    Budget(
                        appId = c.str("app_id"),
                        limitMs = c.long("limit_ms"),
                        enabled = c.int("enabled") == 1,
                        snoozeUntil = c.long("snooze_until"),
                        pausedUntil = c.long("paused_until"),
                        streakStart = c.long("streak_start"),
                        strictUntil = c.long("strict_until"),
                    )
                )
            }
        }
        return out
    }

    fun upsertBudget(b: Budget) {
        val cv = ContentValues().apply {
            put("app_id", b.appId)
            put("limit_ms", b.limitMs)
            put("enabled", if (b.enabled) 1 else 0)
            put("snooze_until", b.snoozeUntil)
            put("paused_until", b.pausedUntil)
            put("streak_start", b.streakStart)
            put("strict_until", b.strictUntil)
            put("updated_at", now())
        }
        writableDatabase.insertWithOnConflict("budget", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun setBudgetLimit(appId: String, limitMs: Long) {
        val existing = budgets().firstOrNull { it.appId == appId }
        upsertBudget(
            existing?.copy(limitMs = limitMs, enabled = true)
                ?: Budget(appId, limitMs, true, 0, 0, 0)
        )
    }

    fun snoozeBudget(appId: String, until: Long) {
        val existing = budgets().firstOrNull { it.appId == appId } ?: return
        upsertBudget(existing.copy(snoozeUntil = until))
    }

    fun setBudgetStrict(appId: String, until: Long) {
        val existing = budgets().firstOrNull { it.appId == appId } ?: return
        upsertBudget(existing.copy(strictUntil = until))
    }

    fun setBudgetPaused(appId: String, until: Long) {
        val existing = budgets().firstOrNull { it.appId == appId } ?: return
        upsertBudget(existing.copy(pausedUntil = until))
    }

    fun deleteBudget(appId: String) {
        writableDatabase.delete("budget", "app_id = ?", arrayOf(appId))
    }

    // ---- usage snapshots ----

    fun recordUsage(day: String, appId: String, foregroundMs: Long, productiveMs: Long) {
        val cv = ContentValues().apply {
            put("app_id", appId)
            put("day", day)
            put("foreground_ms", foregroundMs)
            put("productive_ms", productiveMs)
        }
        writableDatabase.insertWithOnConflict("usage_daily", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun usageForDay(day: String): Map<String, Long> {
        val out = HashMap<String, Long>()
        readableDatabase.query(
            "usage_daily", arrayOf("app_id", "foreground_ms"), "day = ?", arrayOf(day),
            null, null, null
        ).use { c ->
            while (c.moveToNext()) out[c.str("app_id")] = c.long("foreground_ms")
        }
        return out
    }

    fun recordDailyTotal(day: String, totalMs: Long, distractingMs: Long) {
        val cv = ContentValues().apply {
            put("day", day)
            put("total_ms", totalMs)
            put("distracting_ms", distractingMs)
        }
        writableDatabase.insertWithOnConflict("daily_total", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun dailyTotals(days: Int): List<Pair<String, Long>> {
        val out = ArrayList<Pair<String, Long>>()
        readableDatabase.query(
            "daily_total", arrayOf("day", "total_ms"), null, null, null, null, "day DESC", days.toString()
        ).use { c ->
            while (c.moveToNext()) out.add(c.str("day") to c.long("total_ms"))
        }
        return out.reversed()
    }

    // ---- focus sessions ----

    fun insertSession(
        mode: String,
        plannedMs: Long,
        startedAt: Long,
        endedAt: Long,
        completed: Boolean,
        label: String,
        tagColor: Int = 0,
    ) {
        val cv = ContentValues().apply {
            put("mode", mode)
            put("planned_ms", plannedMs)
            put("started_at", startedAt)
            put("ended_at", endedAt)
            put("completed", if (completed) 1 else 0)
            put("label", label)
            put("tag_color", tagColor)
        }
        writableDatabase.insert("focus_session", null, cv)
    }

    fun sessions(limit: Int = 50): List<Session> {
        val out = ArrayList<Session>()
        readableDatabase.query(
            "focus_session", null, null, null, null, null, "started_at DESC", limit.toString()
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    Session(
                        id = c.long("id"),
                        mode = c.str("mode"),
                        plannedMs = c.long("planned_ms"),
                        startedAt = c.long("started_at"),
                        endedAt = c.long("ended_at"),
                        completed = c.int("completed") == 1,
                        label = c.str("label"),
                        tagColor = c.int("tag_color"),
                    )
                )
            }
        }
        return out
    }

    fun focusedMillisBetween(from: Long, to: Long): Long {
        var total = 0L
        readableDatabase.query(
            "focus_session",
            arrayOf("started_at", "ended_at", "planned_ms", "completed"),
            "started_at >= ? AND started_at < ?", arrayOf(from.toString(), to.toString()),
            null, null, null
        ).use { c ->
            while (c.moveToNext()) {
                val started = c.long("started_at")
                val ended = c.long("ended_at").takeIf { it > 0 } ?: started
                total += (ended - started).coerceAtLeast(0)
            }
        }
        return total
    }

    fun sessionCount(): Int {
        var n = 0
        readableDatabase.rawQuery("SELECT COUNT(*) FROM focus_session", null).use { c ->
            if (c.moveToFirst()) n = c.getInt(0)
        }
        return n
    }

    fun currentStreakDays(): Int {
        // A streak stays alive until today ends, so if nothing is completed today
        // yet, count back from yesterday instead of showing zero all morning.
        var day = today()
        if (!completedBetween(startOfDayMillis(day), startOfDayMillis(day.plusDays(1)))) {
            day = day.minusDays(1)
        }
        var streak = 0
        while (completedBetween(startOfDayMillis(day), startOfDayMillis(day.plusDays(1)))) {
            streak++
            day = day.minusDays(1)
        }
        return streak
    }

    private fun completedBetween(from: Long, to: Long): Boolean {
        readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM focus_session WHERE completed = 1 AND started_at >= ? AND started_at < ?",
            arrayOf(from.toString(), to.toString())
        ).use { c -> return c.moveToFirst() && c.getInt(0) > 0 }
    }

    // ---- schedules ----

    fun schedules(): List<Schedule> {
        val out = ArrayList<Schedule>()
        readableDatabase.query("schedule", null, null, null, null, null, "start_minute ASC").use { c ->
            while (c.moveToNext()) {
                out.add(
                    Schedule(
                        id = c.long("id"),
                        name = c.str("name"),
                        daysMask = c.int("days_mask"),
                        startMinute = c.int("start_minute"),
                        durationMin = c.int("duration_min"),
                        enabled = c.int("enabled") == 1,
                        strict = c.int("strict") == 1,
                        blockNotifications = c.int("block_notifications") == 1,
                        blockLauncher = c.int("block_launcher") == 1,
                        alarmEnabled = c.int("alarm_enabled") == 1,
                    )
                )
            }
        }
        return out
    }

    fun insertSchedule(
        name: String,
        daysMask: Int,
        startMinute: Int,
        durationMin: Int,
        strict: Boolean,
        blockNotifications: Boolean = false,
        blockLauncher: Boolean = false,
        alarmEnabled: Boolean = false,
    ): Long {
        val cv = ContentValues().apply {
            put("name", name)
            put("days_mask", daysMask)
            put("start_minute", startMinute)
            put("duration_min", durationMin)
            put("enabled", 1)
            put("strict", if (strict) 1 else 0)
            put("block_notifications", if (blockNotifications) 1 else 0)
            put("block_launcher", if (blockLauncher) 1 else 0)
            put("alarm_enabled", if (alarmEnabled) 1 else 0)
        }
        return writableDatabase.insert("schedule", null, cv)
    }

    fun setScheduleEnabled(id: Long, enabled: Boolean) {
        val cv = ContentValues().apply { put("enabled", if (enabled) 1 else 0) }
        writableDatabase.update("schedule", cv, "id = ?", arrayOf(id.toString()))
    }

    fun deleteSchedule(id: Long) {
        writableDatabase.delete("schedule", "id = ?", arrayOf(id.toString()))
    }

    // ---- study rules ----

    fun websites(): List<WebsiteRule> {
        val out = ArrayList<WebsiteRule>()
        readableDatabase.query(
            "website", arrayOf("domain", "allowed", "strict"),
            null, null, null, null, "created_at ASC"
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    WebsiteRule(
                        domain = c.str("domain"),
                        allowed = c.int("allowed") == 1,
                        strict = c.int("strict") == 1,
                    )
                )
            }
        }
        return out
    }

    fun upsertWebsite(domain: String, allowed: Boolean, strict: Boolean) {
        val cv = ContentValues().apply {
            put("domain", domain)
            put("allowed", if (allowed) 1 else 0)
            put("strict", if (strict) 1 else 0)
            put("created_at", now())
        }
        writableDatabase.insertWithOnConflict("website", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteWebsite(domain: String) {
        writableDatabase.delete("website", "domain = ?", arrayOf(domain))
    }

    fun channels(): List<ChannelRule> {
        val out = ArrayList<ChannelRule>()
        readableDatabase.query(
            "channel", arrayOf("handle", "label"),
            null, null, null, null, "created_at ASC"
        ).use { c ->
            while (c.moveToNext()) {
                out.add(ChannelRule(handle = c.str("handle"), label = c.str("label")))
            }
        }
        return out
    }

    fun upsertChannel(handle: String, label: String) {
        val cv = ContentValues().apply {
            put("handle", handle)
            put("label", label)
            put("created_at", now())
        }
        writableDatabase.insertWithOnConflict("channel", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteChannel(handle: String) {
        writableDatabase.delete("channel", "handle = ?", arrayOf(handle))
    }

    // ---- held notifications ----

    fun holdNotification(packageName: String, title: String, body: String, postedAt: Long) {
        val cv = ContentValues().apply {
            put("package_name", packageName)
            put("title", title)
            put("body", body)
            put("posted_at", postedAt)
        }
        writableDatabase.insert("held_notification", null, cv)
        // Keep the inbox small; this is a focus aid, not a message archive.
        writableDatabase.execSQL(
            "DELETE FROM held_notification WHERE id NOT IN " +
                "(SELECT id FROM held_notification ORDER BY posted_at DESC LIMIT 200)"
        )
    }

    fun heldNotifications(limit: Int = 100): List<HeldNotification> {
        val out = ArrayList<HeldNotification>()
        readableDatabase.query(
            "held_notification", null, null, null, null, null,
            "posted_at DESC", limit.toString()
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    HeldNotification(
                        id = c.long("id"),
                        packageName = c.str("package_name"),
                        title = c.str("title"),
                        body = c.str("body"),
                        postedAt = c.long("posted_at"),
                    )
                )
            }
        }
        return out
    }

    fun heldCountSince(since: Long): Int {
        var n = 0
        readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM held_notification WHERE posted_at >= ?",
            arrayOf(since.toString())
        ).use { c -> if (c.moveToFirst()) n = c.getInt(0) }
        return n
    }

    fun heldCount(): Int {
        var n = 0
        readableDatabase.rawQuery("SELECT COUNT(*) FROM held_notification", null).use { c ->
            if (c.moveToFirst()) n = c.getInt(0)
        }
        return n
    }

    fun clearHeldNotifications() {
        writableDatabase.delete("held_notification", null, null)
    }

    fun deleteHeldNotification(id: Long) {
        writableDatabase.delete("held_notification", "id = ?", arrayOf(id.toString()))
    }

    // ---- goal ----

    fun setGoal(day: String, minutes: Int) {
        val target = minutes * 60_000L
        val achieved = goalAchievedMs(day)
        val cv = ContentValues().apply {
            put("day", day)
            put("target_ms", target)
            put("achieved_ms", achieved)
        }
        writableDatabase.insertWithOnConflict("goal", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun goalMinutes(day: String): Int {
        var minutes = 0
        readableDatabase.query("goal", arrayOf("target_ms"), "day = ?", arrayOf(day), null, null, null).use { c ->
            if (c.moveToFirst()) minutes = (c.getLong(0) / 60_000).toInt()
        }
        return minutes
    }

    fun setGoalAchieved(day: String, achievedMs: Long) {
        val cv = ContentValues().apply { put("achieved_ms", achievedMs) }
        writableDatabase.update("goal", cv, "day = ?", arrayOf(day))
    }

    fun goalAchievedMs(day: String): Long {
        var ms = 0L
        readableDatabase.query("goal", arrayOf("achieved_ms"), "day = ?", arrayOf(day), null, null, null).use { c ->
            if (c.moveToFirst()) ms = c.getLong(0)
        }
        return ms
    }

    private fun Cursor.str(name: String): String = getString(getColumnIndexOrThrow(name)) ?: ""
    private fun Cursor.long(name: String): Long = getLong(getColumnIndexOrThrow(name))
    private fun Cursor.int(name: String): Int = getInt(getColumnIndexOrThrow(name))
}
