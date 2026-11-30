package app.dhyan.core

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import app.dhyan.DhyanApp

/**
 * Holds notifications while a focus phase is running, then lets the app deliver
 * one digest when the session ends. Calls, alarms, navigation and ongoing
 * notifications always pass through.
 */
class DhyanNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn ?: return
        val graph = (application as? DhyanApp)?.graph ?: return
        val focus = graph.focus.state.value
        if (!focus.running || focus.paused || focus.isBreak) return
        if (!focus.blockNotifications) return

        val pkg = notification.packageName ?: return
        if (pkg == packageName) return
        if (pkg in AppsRepo.ALWAYS_ALLOWED) return
        if (pkg in focus.allowedApps) return

        val n = notification.notification ?: return
        if (notification.isOngoing) return
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val category = n.category
        if (category in BYPASS_CATEGORIES) return
        if (n.flags and Notification.FLAG_ONGOING_EVENT != 0) return

        val extras = n.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val body = (
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_TEXT)
            )?.toString().orEmpty()
        if (title.isBlank() && body.isBlank()) return

        graph.db.holdNotification(pkg, title, body, notification.postTime)
        try {
            cancelNotification(notification.key)
        } catch (e: Exception) {
            Log.w(TAG, "could not cancel notification", e)
        }
        Log.i(TAG, "held notification from $pkg")
    }

    companion object {
        private const val TAG = "DhyanNotifications"
        private val BYPASS_CATEGORIES = setOf(
            Notification.CATEGORY_CALL,
            Notification.CATEGORY_ALARM,
            Notification.CATEGORY_NAVIGATION,
            Notification.CATEGORY_SERVICE,
            Notification.CATEGORY_TRANSPORT,
            Notification.CATEGORY_SYSTEM,
            Notification.CATEGORY_REMINDER,
            Notification.CATEGORY_EVENT,
        )
    }
}
