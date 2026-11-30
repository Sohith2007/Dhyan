package app.dhyan.ui

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.dhyan.DhyanApp
import app.dhyan.Graph
import app.dhyan.MainActivity
import app.dhyan.core.FocusState
import app.dhyan.core.InstalledApp
import app.dhyan.core.Perms
import app.dhyan.core.formatClock
import app.dhyan.core.formatDuration
import app.dhyan.core.now
import kotlinx.coroutines.delay

/**
 * Optional replacement home screen. During a focus session with launcher
 * blocking enabled it shows only the apps the user allowed. Outside a session
 * it is a normal, minimal launcher with a way back to the system launcher.
 *
 * This is deliberately not a kiosk: Recents, Settings and emergency surfaces
 * remain available, and the guard overlay still covers blocked apps.
 */
class FocusHomeActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val graph = (application as DhyanApp).graph
        setContent {
            DhyanTheme(theme = graph.prefs.themeChoice) {
                Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                    FocusHome(graph)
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusHome(graph: Graph) {
    val context = LocalContext.current
    val rev by graph.rev.collectAsState()
    val focus by graph.focus.state.collectAsState()
    var nowMs by remember { mutableLongStateOf(now()) }
    BackHandler(enabled = true) { /* Home has nowhere to go back to. */ }

    LaunchedEffect(focus.running, focus.paused) {
        while (focus.running) {
            nowMs = now()
            delay(1_000)
        }
    }

    val blocking = focus.running && focus.blockLauncher && !focus.isBreak && !focus.paused
    val allApps = remember(rev) { graph.apps.launchableApps() }

    if (blocking) {
        FocusHomeLocked(
            graph = graph,
            focus = focus,
            nowMs = nowMs,
            allApps = allApps,
        )
    } else {
        NormalHome(
            graph = graph,
            allApps = allApps,
            focus = focus,
            nowMs = nowMs,
            onOpenDhyan = {
                context.startActivity(Intent(context, MainActivity::class.java))
            },
            onSystemHome = {
                val intent = Perms.otherHomeIntent(context)
                if (intent == null) {
                    Toast.makeText(context, "No other home app found. Open Settings > Apps > Default apps.", Toast.LENGTH_LONG).show()
                    Perms.launch(context, Perms.homeSettingsIntent())
                } else {
                    context.startActivity(intent)
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusHomeLocked(
    graph: Graph,
    focus: FocusState,
    nowMs: Long,
    allApps: List<InstalledApp>,
) {
    val context = LocalContext.current
    val essentials = remember(allApps) {
        val wanted = listOf(
            "com.google.android.dialer",
            "com.android.dialer",
            "com.samsung.android.dialer",
            "com.google.android.deskclock",
            "com.android.deskclock",
            "com.samsung.android.app.clockpackage",
        )
        val allowed = focus.allowedApps
        allApps.filter { it.packageName in allowed || it.packageName in wanted }
    }
    val remaining = if (focus.isCountdown) focus.remainingMs(nowMs) else focus.elapsedMs(nowMs)

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        Text("FOCUS HOME", color = Accent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text(
            if (focus.isCountdown) formatClock(remaining) else formatClock(focus.elapsedMs(nowMs)),
            style = MaterialTheme.typography.displayLarge,
        )
        Text(
            if (focus.mode.name == "POMODORO") {
                "Round ${focus.round} of ${focus.rounds} · ${focus.phase.name.replace('_', ' ').lowercase()}"
            } else {
                focus.label.ifBlank { "Focus session" }
            },
            style = MaterialTheme.typography.bodyLarge,
            color = Muted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Only these apps are available while you focus.",
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))

        if (essentials.isEmpty()) {
            EmptyHint("No apps were allowed for this session. Open Dhyan to manage it.")
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                essentials.forEach { app ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(76.dp),
                    ) {
                        Surface(
                            onClick = { launch(context, app.packageName) },
                            shape = MaterialTheme.shapes.large,
                            color = Surface2,
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                AppIcon(app.packageName, graph, 46.dp)
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            app.label,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.weight(1f))
        Button(
            onClick = { context.startActivity(Intent(context, MainActivity::class.java)) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Open Dhyan")
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Home is in focus mode. Recents and system settings are still available.",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun NormalHome(
    graph: Graph,
    allApps: List<InstalledApp>,
    focus: FocusState,
    nowMs: Long,
    onOpenDhyan: () -> Unit,
    onSystemHome: () -> Unit,
) {
    val context = LocalContext.current
    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
        Spacer(Modifier.height(18.dp))
        Text("DHYAN HOME", color = Accent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(
            if (focus.running) {
                "Session running · ${if (focus.isCountdown) formatDuration(focus.remainingMs(nowMs)) + " left" else "counting up"}"
            } else {
                "A quiet home screen for study days."
            },
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(Modifier.height(18.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                HomeApp(
                    label = "Dhyan",
                    pkg = context.packageName,
                    graph = graph,
                    onClick = onOpenDhyan,
                )
            }
            items(allApps, key = { it.packageName }) { app ->
                HomeApp(
                    label = app.label,
                    pkg = app.packageName,
                    graph = graph,
                    onClick = { launch(context, app.packageName) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(onClick = onSystemHome, modifier = Modifier.weight(1f)) {
                Text("System launcher")
            }
            Button(onClick = onOpenDhyan, modifier = Modifier.weight(1f)) {
                Text("Open Dhyan")
            }
        }
        Spacer(Modifier.height(4.dp))
        TextButton(
            onClick = { Perms.launch(context, Perms.homeSettingsIntent()) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Change default home", color = Muted)
        }
    }
}

@Composable
private fun HomeApp(label: String, pkg: String, graph: Graph, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(72.dp),
    ) {
        Surface(
            onClick = onClick,
            shape = MaterialTheme.shapes.large,
            color = Surface1,
        ) {
            Column(
                modifier = Modifier.padding(9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AppIcon(pkg, graph, 42.dp)
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

private fun launch(context: android.content.Context, pkg: String) {
    val intent = context.packageManager.getLaunchIntentForPackage(pkg)
    if (intent == null) {
        Toast.makeText(context, "This app cannot be opened.", Toast.LENGTH_SHORT).show()
        return
    }
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(context, "This app cannot be opened.", Toast.LENGTH_SHORT).show()
    }
}
