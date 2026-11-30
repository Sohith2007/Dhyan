package app.dhyan.ui

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.dhyan.DhyanApp
import app.dhyan.MainActivity

/**
 * Full-screen alarm shown when a scheduled session starts. It does not create a
 * second session; ScheduleReceiver has already started it.
 */
class AlarmActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val graph = (application as DhyanApp).graph
        val name = intent.getStringExtra(EXTRA_NAME) ?: "Scheduled session"
        setContent {
            DhyanTheme(theme = graph.prefs.themeChoice) {
                Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                    AlarmBody(
                        name = name,
                        onOpen = {
                            startActivity(android.content.Intent(this, MainActivity::class.java))
                            finish()
                        },
                        onDismiss = { finishAndRemoveTask() },
                    )
                }
            }
        }
    }

    companion object {
        const val EXTRA_NAME = "alarm_name"
        const val EXTRA_SCHEDULE_ID = "alarm_schedule_id"
    }
}

@Composable
private fun AlarmBody(name: String, onOpen: () -> Unit, onDismiss: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("DHYAN", color = Accent, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        Text("Time to focus", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(10.dp))
        Text(
            name,
            style = MaterialTheme.typography.headlineSmall,
            color = Muted,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "Your session has started. The apps you chose are blocked until it ends.",
            style = MaterialTheme.typography.bodyLarge,
            color = Muted,
        )
        Spacer(Modifier.height(32.dp))
        Button(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
            Text("Open Dhyan")
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
            Text("Dismiss")
        }
    }
}
