package app.dhyan

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import app.dhyan.core.Perms
import app.dhyan.ui.AppRoot
import app.dhyan.ui.Bg
import app.dhyan.ui.DhyanTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val graph = (application as DhyanApp).graph
        maybeAskForNotifications()
        setContent {
            val rev by graph.rev.collectAsState()
            DhyanTheme(theme = graph.prefs.themeChoice) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Bg,
                ) {
                    AppRoot(graph)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val graph = (application as DhyanApp).graph
        graph.bump()
        if (graph.prefs.guardEnabled && Perms.hasUsageAccess(this)) {
            runCatching { Perms.startGuard(this) }
        }
    }

    private fun maybeAskForNotifications() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val prefs = (application as DhyanApp).graph.prefs
        if (prefs.notificationAsked) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) return
        prefs.notificationAsked = true
        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
    }

    private companion object {
        const val REQUEST_NOTIFICATIONS = 100
    }
}
