package app.dhyan.core.receiver

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import app.dhyan.DhyanApp
import app.dhyan.core.Notify

/**
 * Transparent uninstall friction, not a hidden anti-tamper system.
 *
 * Android does not let an ordinary app block its own uninstall. A device-admin
 * app must be deactivated first, and Dhyan tells the user when that happens.
 * There is no attempt to trap the user in a settings screen.
 */
class DhyanAdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        (context.applicationContext as? DhyanApp)?.graph?.prefs?.uninstallProtection = true
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
        (context.applicationContext as? DhyanApp)?.graph?.prefs?.uninstallProtection = false
        Notify.uninstallProtectionOff(context)
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return "Dhyan uses this admin only to add a confirmation step before uninstall. " +
            "Deactivating it will remove that protection. Your limits and focus data stay on the phone."
    }
}
