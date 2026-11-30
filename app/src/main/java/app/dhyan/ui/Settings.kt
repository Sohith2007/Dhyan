package app.dhyan.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.dhyan.Graph
import app.dhyan.core.Perms
import app.dhyan.core.ThemeChoice
import app.dhyan.engine.GuardService

@Composable
fun SettingsScreen(graph: Graph) {
    val context = LocalContext.current
    val rev by graph.rev.collectAsState()

    var guard by remember(rev) { mutableStateOf(graph.prefs.guardEnabled) }
    var focusHome by remember(rev) { mutableStateOf(graph.prefs.blockLauncher) }
    var splitBlock by remember(rev) { mutableStateOf(graph.prefs.splitPopupBlock) }
    var goal by remember(rev) { mutableStateOf(graph.prefs.dailyGoalMinutes) }
    var exam by remember(rev) { mutableStateOf(graph.prefs.examName) }

    val usageAccess = remember(rev) { Perms.hasUsageAccess(context) }
    val overlay = remember(rev) { Perms.canDrawOverlays(context) }
    val notifications = remember(rev) { Perms.notificationsEnabled(context) }
    val battery = remember(rev) { Perms.ignoresBatteryOptimizations(context) }
    val exactAlarms = remember(rev) { Perms.canScheduleExactAlarms(context) }
    val accessibility = remember(rev) { Perms.accessibilityServiceEnabled(context) }
    val listener = remember(rev) { Perms.notificationListenerEnabled(context) }
    val admin = remember(rev) { Perms.isDeviceAdminActive(context) }
    val defaultHome = remember(rev) { Perms.isDefaultHome(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)

        SectionTitle("Protection")
        CardBox {
            ToggleRow(
                title = "Guard",
                subtitle = "Watch for blocked apps and enforce limits",
                checked = guard,
                onCheckedChange = { enabled ->
                    guard = enabled
                    graph.prefs.guardEnabled = enabled
                    if (enabled) {
                        runCatching { Perms.startGuard(context) }
                    } else {
                        context.stopService(android.content.Intent(context, GuardService::class.java))
                    }
                    graph.bump()
                },
            )
            Spacer(Modifier.height(14.dp))
            ToggleRow(
                title = "Focus home by default",
                subtitle = if (defaultHome) {
                    "Only allowed apps are shown during focus."
                } else {
                    "Set Dhyan as your default home app first."
                },
                checked = focusHome,
                onCheckedChange = {
                    focusHome = it
                    graph.prefs.blockLauncher = it
                    graph.bump()
                    if (it && !defaultHome) Perms.launch(context, Perms.homeSettingsIntent())
                },
            )
            Spacer(Modifier.height(14.dp))
            ToggleRow(
                title = "Block split screen and popups",
                subtitle = "Needs accessibility. Closes two-app layouts during focus.",
                checked = splitBlock,
                onCheckedChange = {
                    splitBlock = it
                    graph.prefs.splitPopupBlock = it
                    graph.bump()
                    if (it && !accessibility) Perms.launch(context, Perms.accessibilityIntent())
                },
            )
            Spacer(Modifier.height(14.dp))
            ToggleRow(
                title = "Uninstall protection",
                subtitle = "Adds a device-admin confirmation step before uninstall. Honest limit: Android still lets you deactivate it.",
                checked = admin,
                onCheckedChange = { wanted ->
                    if (wanted) {
                        Perms.launch(context, Perms.deviceAdminIntent(context))
                    } else {
                        Perms.launch(context, Perms.removeDeviceAdminIntent(context))
                    }
                },
            )
        }

        SectionTitle("Permissions")
        CardBox {
            PermRow("Usage access", "Required to measure screen time", usageAccess) {
                Perms.launch(context, Perms.usageAccessIntent())
            }
            PermRow("Draw over apps", "Shows the block screen", overlay) {
                Perms.launch(context, Perms.overlayIntent(context))
            }
            PermRow("Notifications", "Ongoing status and session alerts", notifications) {
                Perms.launch(context, Perms.notificationSettingsIntent(context))
            }
            PermRow("Battery unrestricted", "Keeps the guard alive on aggressive OEMs", battery) {
                Perms.launch(context, Perms.batteryIntent(context))
            }
            PermRow("Exact alarms", "Starts scheduled sessions on time", exactAlarms) {
                Perms.launch(context, Perms.exactAlarmIntent(context))
            }
            PermRow("Accessibility", "Website, channel, Shorts and split-screen rules", accessibility) {
                Perms.launch(context, Perms.accessibilityIntent())
            }
            PermRow("Notification access", "Holds distracting notifications during focus", listener) {
                Perms.launch(context, Perms.notificationListenerIntent())
            }
            PermRow("Device admin", "Adds the uninstall confirmation step", admin) {
                Perms.launch(context, Perms.deviceAdminIntent(context))
            }
            PermRow("Default home", "Enables the focus home screen", defaultHome) {
                Perms.launch(context, Perms.homeSettingsIntent())
            }
        }

        SectionTitle("Appearance")
        CardBox {
            Text("Theme", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                "Four original palettes. The block screen uses the same colours.",
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
            )
            Spacer(Modifier.height(10.dp))
            ChipRow(
                selected = graph.prefs.themeChoice.label,
                options = ThemeChoice.entries.map { it.label },
                onSelect = { label ->
                    graph.prefs.themeChoice = ThemeChoice.entries.first { it.label == label }
                    graph.bump()
                },
            )
        }

        SectionTitle("Study")
        CardBox {
            Text("Daily study goal", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(30, 60, 90, 120).forEach { value ->
                    val selected = goal == value
                    Surface(
                        color = if (selected) Accent else Surface2,
                        shape = MaterialTheme.shapes.small,
                        onClick = {
                            goal = value
                            graph.prefs.dailyGoalMinutes = value
                            graph.db.setGoal(app.dhyan.core.dayKey(), value)
                            graph.bump()
                        },
                    ) {
                        Text(
                            "$value min",
                            color = if (selected) OnAccent else Muted,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = exam,
                onValueChange = {
                    exam = it
                    graph.prefs.examName = it
                },
                label = { Text("What are you preparing for?") },
                placeholder = { Text("NEET, JEE, UPSC…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        SectionTitle("About")
        CardBox {
            Text("Dhyan 1.1", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                "A screen-time guard built for study. Usage data, limits, study rules and sessions stay in a local database on this phone. There is no account, no billing, no analytics and no network permission.",
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
            )
            Spacer(Modifier.height(12.dp))
            Row {
                Text("Apps monitored", color = Muted, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.width(6.dp))
                Text("${graph.db.budgets().size}", style = MaterialTheme.typography.bodyMedium)
            }
        }

        if (!overlay) {
            Button(
                onClick = { Perms.launch(context, Perms.overlayIntent(context)) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Enable full-screen blocking") }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Muted)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PermRow(title: String, subtitle: String, granted: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Muted)
        }
        Surface(
            color = if (granted) Color(0xFF14301F) else Surface2,
            shape = MaterialTheme.shapes.small,
            onClick = onClick,
        ) {
            Text(
                if (granted) "On" else "Fix",
                color = if (granted) Good else Warn,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            )
        }
    }
}
