package app.dhyan.engine

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.dhyan.DhyanApp
import app.dhyan.core.Chime
import app.dhyan.core.FocusMode
import app.dhyan.core.Notify
import app.dhyan.core.Perms
import app.dhyan.core.Schedules

class ScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? DhyanApp ?: return
        val id = intent.getLongExtra(Schedules.EXTRA_ID, -1L)
        val schedule = app.graph.db.schedules().firstOrNull { it.id == id } ?: return
        if (!schedule.enabled) return

        val focus = app.graph.focus.state.value
        if (focus.running) {
            // Never stack sessions; reschedule for the next occurrence.
            Schedules.sync(context)
            return
        }

        val prefs = app.graph.prefs
        app.graph.focus.start(
            mode = FocusMode.TIMER,
            plannedMs = schedule.durationMin * 60_000L,
            lockedIn = schedule.strict,
            label = schedule.name,
            blockNotifications = schedule.blockNotifications || prefs.holdNotifications,
            blockLauncher = schedule.blockLauncher || prefs.blockLauncher,
            blockAllApps = schedule.strict || prefs.blockAllInFocus,
            allowedApps = prefs.allowedApps,
            endWaitSec = prefs.focusEndWaitSec,
        )
        runCatching { Perms.startGuard(context) }
        Notify.updateFocus(context, app.graph.focus.state.value)

        if (schedule.alarmEnabled) {
            Chime.play(context)
            Notify.scheduleAlarm(context, schedule.name, schedule.id)
        }
        Schedules.sync(context)
    }
}
