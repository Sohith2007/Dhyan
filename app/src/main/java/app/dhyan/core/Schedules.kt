package app.dhyan.core

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import app.dhyan.DhyanApp
import app.dhyan.engine.ScheduleReceiver
import java.time.Instant
import java.time.ZoneId

object Schedules {

    fun sync(context: Context) {
        val app = context.applicationContext as? DhyanApp ?: return
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = now()

        for (schedule in app.graph.db.schedules()) {
            val pi = pending(context, schedule.id)
            am.cancel(pi)
            if (!schedule.enabled) continue

            val at = nextTrigger(schedule, now) ?: continue
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                } else {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                }
            } catch (e: SecurityException) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        }
    }

    fun nextTrigger(schedule: Schedule, from: Long): Long? {
        val zone = ZoneId.systemDefault()
        val start = Instant.ofEpochMilli(from).atZone(zone)
        for (i in 0..8) {
            val day = start.toLocalDate().plusDays(i.toLong())
            val bit = 1 shl (day.dayOfWeek.value - 1)
            if (schedule.daysMask and bit == 0) continue
            val at = day.atStartOfDay(zone)
                .plusMinutes(schedule.startMinute.toLong())
                .toInstant()
                .toEpochMilli()
            if (at > from + 1_000L) return at
        }
        return null
    }

    fun pending(context: Context, id: Long): PendingIntent {
        val intent = Intent(context, ScheduleReceiver::class.java)
            .putExtra(EXTRA_ID, id)
        return PendingIntent.getBroadcast(
            context,
            id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    const val EXTRA_ID = "schedule_id"
}
