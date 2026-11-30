package app.dhyan.core

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.dhyan.MainActivity
import app.dhyan.R
import app.dhyan.ui.AlarmActivity

object Notify {

    const val CH_GUARD = "guard"
    const val CH_FOCUS = "focus"
    const val CH_ALERT = "alert"
    const val CH_HELD = "held"
    const val CH_ALARM = "alarm"

    const val ID_GUARD = 1001
    const val ID_FOCUS = 1002
    const val ID_ALERT = 1003
    const val ID_HELD = 1004
    const val ID_ALARM = 1005

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CH_GUARD, "Protection", NotificationManager.IMPORTANCE_MIN).apply {
                description = "Keeps the screen-time guard alive"
                setShowBadge(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_FOCUS, "Focus sessions", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Countdown while a focus session runs"
                setShowBadge(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_ALERT, "Alerts", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Limit reached and session reminders"
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_HELD, "Held notifications", NotificationManager.IMPORTANCE_LOW).apply {
                description = "A digest of notifications held during focus"
                setShowBadge(true)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_ALARM, "Schedule alarms", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Alarm at the start of a scheduled focus session"
                enableVibration(true)
            }
        )
    }

    private fun openIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    fun guard(context: Context, blockedCount: Int): Notification {
        val text =
            if (blockedCount > 0) "$blockedCount block${if (blockedCount == 1) "" else "s"} so far"
            else "Watching for the apps you chose"
        return NotificationCompat.Builder(context, CH_GUARD)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Dhyan is on")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openIntent(context))
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    fun focus(context: Context, state: FocusState): Notification {
        val elapsed = state.elapsedMs()
        val title = when {
            state.isBreak -> Pomodoro.label(state.phase)
            state.label.isNotBlank() -> state.label
            else -> "Focus session"
        }
        val builder = NotificationCompat.Builder(context, CH_FOCUS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openIntent(context))

        if (state.isCountdown) {
            if (state.paused) {
                builder.setContentText("Paused · ${formatDuration(elapsed)} focused")
                builder.setShowWhen(false)
            } else {
                val endsAtMs = System.currentTimeMillis() + state.remainingMs()
                val endsAt = android.text.format.DateFormat
                    .getTimeFormat(context)
                    .format(java.util.Date(endsAtMs))
                builder.setContentText("Ends at $endsAt")
                builder.setUsesChronometer(true)
                builder.setChronometerCountDown(true)
                builder.setWhen(endsAtMs)
            }
        } else {
            builder.setContentText("Counting up")
            builder.setUsesChronometer(true)
            builder.setWhen(System.currentTimeMillis() - elapsed)
        }
        return builder.build()
    }

    fun updateFocus(context: Context, state: FocusState) {
        if (!Perms.notificationsEnabled(context)) return
        post(context, ID_FOCUS, focus(context, state))
    }

    fun updateGuard(context: Context, blockedCount: Int) {
        if (!Perms.notificationsEnabled(context)) return
        post(context, ID_GUARD, guard(context, blockedCount))
    }

    fun cancelFocus(context: Context) {
        NotificationManagerCompat.from(context).cancel(ID_FOCUS)
    }

    fun alert(context: Context, title: String, text: String) {
        if (!Perms.notificationsEnabled(context)) return
        val n = NotificationCompat.Builder(context, CH_ALERT)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(openIntent(context))
            .build()
        post(context, ID_ALERT, n)
    }

    fun heldDigest(context: Context, count: Int) {
        if (!Perms.notificationsEnabled(context)) return
        val n = NotificationCompat.Builder(context, CH_HELD)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("$count notification${if (count == 1) "" else "s"} held")
            .setContentText("You were focused. Review them when you are ready.")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("You were focused. Dhyan held $count notification${if (count == 1) "" else "s"}. Open Dhyan to review the list.")
            )
            .setAutoCancel(true)
            .setContentIntent(openIntent(context))
            .build()
        post(context, ID_HELD, n)
    }

    fun scheduleAlarm(context: Context, name: String, scheduleId: Long) {
        if (!Perms.notificationsEnabled(context)) return
        val intent = Intent(context, AlarmActivity::class.java)
            .putExtra(AlarmActivity.EXTRA_NAME, name)
            .putExtra(AlarmActivity.EXTRA_SCHEDULE_ID, scheduleId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val full = PendingIntent.getActivity(
            context,
            (scheduleId % Int.MAX_VALUE).toInt(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, CH_ALARM)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(name)
            .setContentText("Your scheduled focus session is starting.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(full)
            .setFullScreenIntent(full, true)
            .build()
        post(context, ID_ALARM, n)
    }

    fun uninstallProtectionOff(context: Context) {
        alert(
            context,
            "Uninstall protection is off",
            "Dhyan's device-admin protection was deactivated. Re-enable it in Settings if you still want the extra step before uninstall.",
        )
    }

    /** POST_NOTIFICATIONS can be revoked between the check and the call. */
    @SuppressLint("MissingPermission")
    private fun post(context: Context, id: Int, notification: Notification) {
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (e: SecurityException) {
            // Notifications are optional; the guard still runs without them.
        }
    }
}
