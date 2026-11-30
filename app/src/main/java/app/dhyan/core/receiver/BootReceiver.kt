package app.dhyan.core.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import app.dhyan.DhyanApp
import app.dhyan.core.Perms
import app.dhyan.core.Schedules
import app.dhyan.engine.GuardService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return

        val app = context.applicationContext as? DhyanApp ?: return
        if (app.graph.prefs.guardEnabled && Perms.hasUsageAccess(context)) {
            runCatching {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, GuardService::class.java)
                )
            }
        }
        Schedules.sync(context)
    }
}
