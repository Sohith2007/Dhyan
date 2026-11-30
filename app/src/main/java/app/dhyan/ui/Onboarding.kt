package app.dhyan.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.dhyan.Graph
import app.dhyan.core.AppsRepo
import app.dhyan.core.InstalledApp
import app.dhyan.core.Perms
import androidx.core.content.ContextCompat
import app.dhyan.engine.GuardService
import kotlinx.coroutines.delay

@Composable
fun OnboardingScreen(graph: Graph, onDone: () -> Unit) {
    var step by remember { mutableStateOf(0) }
    val context = LocalContext.current
    val selected = remember { mutableStateMapOf<String, Boolean>() }
    val distractors = remember { graph.apps.installedAmong(AppsRepo.DEFAULT_DISTRACTING) }

    LaunchedEffect(Unit) {
        distractors.forEach { selected[it.packageName] = true }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .padding(24.dp),
    ) {
        when (step) {
            0 -> WelcomeStep(onNext = { step = 1 })
            1 -> PermissionStep(
                graph = graph,
                onNext = { step = 2 },
                onSkip = { step = 2 },
            )
            2 -> AppSelectionStep(
                graph = graph,
                distractors = distractors,
                selected = selected,
                onToggle = { pkg -> selected[pkg] = !(selected[pkg] ?: false) },
                onFinish = {
                    val chosen = selected.filterValues { it }.keys
                    chosen.forEach { pkg ->
                        graph.db.setBudgetLimit(pkg, graph.prefs.defaultLimitMinutes * 60_000L)
                    }
                    graph.prefs.distractionSelectionDone = true
                    graph.prefs.onboardingDone = true
                    graph.bump()
                    runCatching {
                        ContextCompat.startForegroundService(
                            context,
                            android.content.Intent(context, GuardService::class.java),
                        )
                    }
                    onDone()
                },
            )
        }

        Row(
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            repeat(3) { index ->
                Box(
                    modifier = Modifier
                        .size(if (index == step) 22.dp else 8.dp, 8.dp)
                        .background(
                            if (index == step) Accent else Outline1,
                            CircleShape,
                        ),
                )
            }
        }
    }
}

@Composable
private fun WelcomeStep(onNext: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(40.dp))
        Text("DHYAN", color = Accent, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        Text(
            "Your phone is eating your study hours.",
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "Not in one big chunk. In forty small openings a day, each one costing twenty minutes of attention.",
            style = MaterialTheme.typography.bodyLarge,
            color = Muted,
        )
        Spacer(Modifier.height(28.dp))

        listOf(
            "A daily budget for the apps you choose",
            "Pomodoro rounds, breaks and a focus timer that holds",
            "Website and YouTube channel rules for study hours",
            "A block screen instead of a notification you swipe away",
        ).forEach {
            Row(modifier = Modifier.padding(vertical = 6.dp)) {
                Text("•", color = Accent, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.width(10.dp))
                Text(it, style = MaterialTheme.typography.bodyLarge)
            }
        }

        Spacer(Modifier.height(32.dp))
        Button(onClick = onNext, modifier = Modifier.fillMaxWidth()) {
            Text("Let's begin", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Everything stays on this phone. No account, no network, no subscription.",
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PermissionStep(graph: Graph, onNext: () -> Unit, onSkip: () -> Unit) {
    var usage by remember { mutableStateOf(Perms.hasUsageAccess(graph.appContext)) }
    var overlay by remember { mutableStateOf(Perms.canDrawOverlays(graph.appContext)) }
    var notifications by remember { mutableStateOf(Perms.notificationsEnabled(graph.appContext)) }

    LaunchedEffect(Unit) {
        while (true) {
            usage = Perms.hasUsageAccess(graph.appContext)
            overlay = Perms.canDrawOverlays(graph.appContext)
            notifications = Perms.notificationsEnabled(graph.appContext)
            delay(1_000)
        }
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(32.dp))
        Text("A few permissions, then it works.", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(
            "Android makes screen-time apps ask for these one by one. Each opens a settings page.",
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
        )
        Spacer(Modifier.height(22.dp))

        PermissionCard(
            title = "Usage access",
            body = "Lets Dhyan read how long each app was open today.",
            granted = usage,
            required = true,
        ) { Perms.launch(graph.appContext, Perms.usageAccessIntent()) }

        PermissionCard(
            title = "Draw over apps",
            body = "The block screen. Without it, Dhyan can only send a notification.",
            granted = overlay,
            required = false,
        ) { Perms.launch(graph.appContext, Perms.overlayIntent(graph.appContext)) }

        if (!notifications) {
            PermissionCard(
                title = "Notifications",
                body = "For the ongoing status and session alerts.",
                granted = false,
                required = false,
            ) { Perms.launch(graph.appContext, Perms.notificationSettingsIntent(graph.appContext)) }
        }

        Spacer(Modifier.height(6.dp))
        Text(
            "Optional study extras (website and channel rules, held notifications, focus home) are explained in Study and Settings. They stay off until you turn them on.",
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
        )

        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onNext,
            enabled = usage,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (usage) "Next" else "Grant usage access to continue")
        }
        TextButton(onClick = onSkip, modifier = Modifier.fillMaxWidth()) {
            Text("I'll do this later", color = Muted)
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    body: String,
    granted: Boolean,
    required: Boolean,
    onClick: () -> Unit,
) {
    CardBox(modifier = Modifier.padding(bottom = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(body, style = MaterialTheme.typography.bodyMedium, color = Muted)
                if (required && !granted) {
                    Text("Required", color = Warn, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Spacer(Modifier.width(12.dp))
            Surface(
                color = if (granted) Good.copy(alpha = 0.16f) else Accent,
                shape = MaterialTheme.shapes.small,
                onClick = onClick,
            ) {
                Text(
                    if (granted) "Done" else "Allow",
                    color = if (granted) Good else OnAccent,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                )
            }
        }
    }
}

@Composable
private fun AppSelectionStep(
    graph: Graph,
    distractors: List<InstalledApp>,
    selected: Map<String, Boolean>,
    onToggle: (String) -> Unit,
    onFinish: () -> Unit,
) {
    val chosen = selected.count { it.value }

    Column(modifier = Modifier.fillMaxSize()) {
        Spacer(Modifier.height(28.dp))
        Text("Pick the apps that steal your time.", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(6.dp))
        Text(
            "Each one gets a 30-minute daily limit. You can change this any time.",
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
        )
        Spacer(Modifier.height(18.dp))

        if (distractors.isEmpty()) {
            EmptyHint("None of the usual suspects are installed. You can add limits later.")
        } else {
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(distractors, key = { it.packageName }) { app ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIcon(app.packageName, graph, 38.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(app.label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        Checkbox(
                            checked = selected[app.packageName] == true,
                            onCheckedChange = { onToggle(app.packageName) },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Button(onClick = onFinish, modifier = Modifier.fillMaxWidth()) {
            Text(
                when (chosen) {
                    0 -> "Continue without limits"
                    1 -> "Start protecting · 1 app"
                    else -> "Start protecting · $chosen apps"
                },
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(6.dp))
    }
}
