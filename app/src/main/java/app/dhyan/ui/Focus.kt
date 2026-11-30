package app.dhyan.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import app.dhyan.Graph
import app.dhyan.core.FocusMode
import app.dhyan.core.FocusPhase
import app.dhyan.core.FocusSound
import app.dhyan.core.FocusState
import app.dhyan.core.Perms
import app.dhyan.core.Pomodoro
import app.dhyan.core.Schedule
import app.dhyan.core.Schedules
import app.dhyan.core.Session
import app.dhyan.core.formatClock
import app.dhyan.core.formatDuration
import app.dhyan.core.formatMinuteOfDay
import app.dhyan.core.now
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val MODES = listOf(
    "Timer" to FocusMode.TIMER,
    "Stopwatch" to FocusMode.STOPWATCH,
    "Pomodoro" to FocusMode.POMODORO,
)
private val DURATIONS = listOf(15, 25, 45, 60, 90)
private val FOCUS_LENGTHS = listOf(15, 25, 45, 60)
private val SHORT_BREAKS = listOf(3, 5, 10)
private val LONG_BREAKS = listOf(10, 15, 20, 30)
private val ROUND_CHOICES = listOf(2, 3, 4, 5, 6)

@Composable
fun FocusScreen(graph: Graph) {
    val context = LocalContext.current
    val state by graph.focus.state.collectAsState()
    val rev by graph.rev.collectAsState()

    var nowMs by remember { mutableLongStateOf(now()) }
    var mode by remember { mutableStateOf(FocusMode.TIMER) }
    var minutes by remember { mutableStateOf(25) }
    var pomoFocus by remember { mutableStateOf(graph.prefs.pomodoroFocusMin) }
    var pomoShort by remember { mutableStateOf(graph.prefs.pomodoroShortBreakMin) }
    var pomoLong by remember { mutableStateOf(graph.prefs.pomodoroLongBreakMin) }
    var pomoRounds by remember { mutableStateOf(graph.prefs.pomodoroRounds) }
    var label by remember { mutableStateOf("") }
    var locked by remember { mutableStateOf(graph.prefs.focusLockedByDefault) }
    var blockNotifications by remember { mutableStateOf(graph.prefs.holdNotifications) }
    var blockLauncher by remember { mutableStateOf(graph.prefs.blockLauncher) }
    var blockAllApps by remember { mutableStateOf(graph.prefs.blockAllInFocus) }
    var allowedApps by remember { mutableStateOf(graph.prefs.allowedApps) }
    var sound by remember { mutableStateOf(graph.prefs.focusSound) }
    var volume by remember { mutableFloatStateOf(graph.prefs.focusSoundVolume) }

    var sessions by remember { mutableStateOf<List<Session>>(emptyList()) }
    var schedules by remember { mutableStateOf<List<Schedule>>(emptyList()) }
    var showAdd by remember { mutableStateOf(false) }
    var showAllowed by remember { mutableStateOf(false) }

    val running = state.running
    val paused = state.paused
    val accessibility = remember(rev) { Perms.accessibilityServiceEnabled(context) }
    val listener = remember(rev) { Perms.notificationListenerEnabled(context) }
    val defaultHome = remember(rev) { Perms.isDefaultHome(context) }

    LaunchedEffect(running, paused) {
        while (running) {
            nowMs = now()
            delay(1_000)
        }
    }
    LaunchedEffect(rev) {
        sessions = graph.db.sessions(8)
        schedules = graph.db.schedules()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Focus", style = MaterialTheme.typography.headlineMedium)

        if (state.running) {
            RunningSession(
                graph = graph,
                state = state,
                nowMs = nowMs,
                onPause = { graph.focus.togglePause() },
                onResumePhase = { graph.focus.resumePhase() },
                onSkipBreak = { graph.focus.skipBreak() },
                onEnd = { graph.focus.end(completed = false) },
            )
        } else {
            CardBox {
                Text("Mode", style = MaterialTheme.typography.bodyMedium, color = Muted)
                Spacer(Modifier.height(10.dp))
                ChipRow(
                    selected = modeLabel(mode),
                    options = MODES.map { it.first },
                    onSelect = { label -> mode = MODES.first { it.first == label }.second },
                )

                if (mode == FocusMode.TIMER) {
                    Spacer(Modifier.height(18.dp))
                    Text("Length", style = MaterialTheme.typography.bodyMedium, color = Muted)
                    Spacer(Modifier.height(10.dp))
                    ChipRow(
                        selected = "$minutes min",
                        options = DURATIONS.map { "$it min" },
                        onSelect = { option -> minutes = option.substringBefore(" ").toInt() },
                    )
                }

                if (mode == FocusMode.POMODORO) {
                    Spacer(Modifier.height(18.dp))
                    Text("Pomodoro shape", style = MaterialTheme.typography.bodyMedium, color = Muted)
                    Spacer(Modifier.height(10.dp))
                    Text("Focus block", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(8.dp))
                    ChipRow(
                        selected = "$pomoFocus min",
                        options = FOCUS_LENGTHS.map { "$it min" },
                        onSelect = { option -> pomoFocus = option.substringBefore(" ").toInt() },
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("Short break", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(8.dp))
                    ChipRow(
                        selected = "$pomoShort min",
                        options = SHORT_BREAKS.map { "$it min" },
                        onSelect = { option -> pomoShort = option.substringBefore(" ").toInt() },
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("Long break", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(8.dp))
                    ChipRow(
                        selected = "$pomoLong min",
                        options = LONG_BREAKS.map { "$it min" },
                        onSelect = { option -> pomoLong = option.substringBefore(" ").toInt() },
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("Rounds", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(8.dp))
                    ChipRow(
                        selected = "$pomoRounds",
                        options = ROUND_CHOICES.map { "$it" },
                        onSelect = { option -> pomoRounds = option.toInt() },
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "$pomoFocus minutes of focus, then a $pomoShort-minute break. " +
                            "After $pomoRounds rounds the long break ends the session. " +
                            "Blocks pause during breaks.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Muted,
                    )
                }

                Spacer(Modifier.height(18.dp))
                OutlinedTextField(
                    value = label,
                    onValueChange = { if (it.length <= 60) label = it },
                    label = { Text("Session label (optional)") },
                    placeholder = { Text("Physics revision") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(18.dp))
                if (mode == FocusMode.STOPWATCH) {
                    Text(
                        "Stopwatch sessions are open-ended, so they cannot be locked in.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Muted,
                    )
                } else {
                    FocusToggle(
                        title = "Lock me in",
                        subtitle = "No pause and no early end. Blocks every app except your allowed list.",
                        checked = locked,
                        onCheckedChange = { locked = it },
                    )
                }
            }

            SectionTitle("Protection")
            CardBox {
                FocusToggle(
                    title = "Hold notifications",
                    subtitle = if (listener) {
                        "Calls, alarms and navigation still come through."
                    } else {
                        "Needs notification access before it can hold anything."
                    },
                    checked = blockNotifications,
                    onCheckedChange = {
                        blockNotifications = it
                        if (it && !listener) Perms.launch(context, Perms.notificationListenerIntent())
                    },
                )
                if (blockNotifications && !listener) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { Perms.launch(context, Perms.notificationListenerIntent()) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Grant notification access") }
                }

                Spacer(Modifier.height(14.dp))
                FocusToggle(
                    title = "Focus home",
                    subtitle = if (defaultHome) {
                        "Dhyan is your home screen; only allowed apps show during focus."
                    } else {
                        "Needs Dhyan set as the default home app."
                    },
                    checked = blockLauncher,
                    onCheckedChange = {
                        blockLauncher = it
                        if (it && !defaultHome) Perms.launch(context, Perms.homeSettingsIntent())
                    },
                )
                if (blockLauncher && !defaultHome) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { Perms.launch(context, Perms.homeSettingsIntent()) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Choose Dhyan as home") }
                }

                Spacer(Modifier.height(14.dp))
                FocusToggle(
                    title = "Block every app",
                    subtitle = "Everything except system essentials and your allowed apps.",
                    checked = blockAllApps,
                    onCheckedChange = { blockAllApps = it },
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Allowed apps", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            if (allowedApps.isEmpty()) {
                                "None chosen. Calls, the clock and system settings are always allowed."
                            } else {
                                "${allowedApps.size} app${if (allowedApps.size == 1) "" else "s"} stay available."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Muted,
                        )
                    }
                    TextButton(onClick = { showAllowed = true }) { Text("Manage") }
                }

                if (!accessibility) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Website and channel study rules need accessibility. Without it they stay off; app blocking still works.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Warn,
                    )
                }
            }

            SectionTitle("Sound")
            CardBox {
                Text(
                    "Focus soundscapes are synthesised on this phone. Nothing is downloaded and nothing loops from another app.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                )
                Spacer(Modifier.height(12.dp))
                ChipRow(
                    selected = sound.label,
                    options = FocusSound.entries.map { it.label },
                    onSelect = { option ->
                        sound = FocusSound.entries.first { it.label == option }
                        graph.prefs.focusSound = sound
                    },
                )
                if (sound != FocusSound.OFF) {
                    Spacer(Modifier.height(12.dp))
                    Text("Volume", style = MaterialTheme.typography.bodyMedium, color = Muted)
                    Slider(
                        value = volume,
                        onValueChange = {
                            volume = it
                            graph.prefs.focusSoundVolume = it
                        },
                        valueRange = 0f..1f,
                    )
                }
            }

            Button(
                onClick = {
                    graph.prefs.focusLockedByDefault = locked
                    graph.prefs.pomodoroFocusMin = pomoFocus
                    graph.prefs.pomodoroShortBreakMin = pomoShort
                    graph.prefs.pomodoroLongBreakMin = pomoLong
                    graph.prefs.pomodoroRounds = pomoRounds
                    graph.prefs.blockLauncher = blockLauncher
                    graph.prefs.blockAllInFocus = blockAllApps
                    graph.prefs.allowedApps = allowedApps
                    graph.prefs.focusSound = sound
                    graph.prefs.focusSoundVolume = volume

                    val focusMs = when (mode) {
                        FocusMode.POMODORO -> pomoFocus * 60_000L
                        FocusMode.TIMER -> minutes * 60_000L
                        FocusMode.STOPWATCH -> 0L
                    }
                    graph.focus.start(
                        mode = mode,
                        plannedMs = focusMs,
                        lockedIn = locked,
                        label = label.trim(),
                        focusMs = focusMs,
                        shortBreakMs = pomoShort * 60_000L,
                        longBreakMs = pomoLong * 60_000L,
                        rounds = pomoRounds,
                        autoStartBreaks = true,
                        autoStartFocus = false,
                        blockNotifications = blockNotifications,
                        blockLauncher = blockLauncher,
                        blockAllApps = blockAllApps || locked,
                        allowedApps = allowedApps,
                        endWaitSec = graph.prefs.focusEndWaitSec,
                    )
                    runCatching { Perms.startGuard(context) }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Start focus session", fontWeight = FontWeight.SemiBold)
            }

            if (!Perms.canDrawOverlays(context)) {
                Text(
                    "Overlay permission is off, so blocks will arrive as notifications instead of a full screen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                )
            }
        }

        SectionTitle("Scheduled sessions", "${schedules.size}")

        if (schedules.isNotEmpty() && !Perms.canScheduleExactAlarms(context)) {
            Text(
                "Schedules can start up to an hour late until you allow exact alarms in Settings.",
                style = MaterialTheme.typography.bodyMedium,
                color = Warn,
            )
        }

        if (schedules.isEmpty()) {
            EmptyHint("A schedule starts the session for you. No willpower required.")
        } else {
            schedules.forEach { schedule ->
                CardBox {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(schedule.name, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "${daysSummary(schedule.daysMask)} · ${formatMinuteOfDay(schedule.startMinute)} · ${schedule.durationMin} min",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Muted,
                            )
                            val badges = buildList {
                                if (schedule.strict) add("Locked")
                                if (schedule.blockNotifications) add("Notif. held")
                                if (schedule.blockLauncher) add("Focus home")
                                if (schedule.alarmEnabled) add("Alarm")
                            }
                            if (badges.isNotEmpty()) {
                                Text(
                                    badges.joinToString(" · "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Accent,
                                )
                            }
                        }
                        Switch(
                            checked = schedule.enabled,
                            onCheckedChange = { enabled ->
                                graph.db.setScheduleEnabled(schedule.id, enabled)
                                Schedules.sync(context)
                                graph.bump()
                            },
                        )
                    }
                    TextButton(onClick = {
                        graph.db.deleteSchedule(schedule.id)
                        Schedules.sync(context)
                        graph.bump()
                    }) {
                        Text("Remove", color = Bad)
                    }
                }
            }
        }

        Button(onClick = { showAdd = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Add a schedule")
        }

        SectionTitle("Recent sessions", "${sessions.size}")
        if (sessions.isEmpty()) {
            EmptyHint("No sessions yet. Start with 25 minutes.")
        } else {
            CardBox {
                Column {
                    sessions.forEachIndexed { index, session ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (session.label.isNotBlank()) {
                                        session.label
                                    } else {
                                        "${modeLabel(session.mode)} · ${formatDuration(session.plannedMs)}"
                                    },
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                Text(
                                    "${modeLabel(session.mode)} · " +
                                        Instant.ofEpochMilli(session.startedAt)
                                            .atZone(ZoneId.systemDefault())
                                            .format(DateTimeFormatter.ofPattern("d MMM, HH:mm")),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Muted,
                                )
                            }
                            Surface(
                                color = if (session.completed) Color(0xFF14301F) else Surface2,
                                shape = MaterialTheme.shapes.small,
                            ) {
                                Text(
                                    if (session.completed) "done" else "ended",
                                    color = if (session.completed) Good else Muted,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                        if (index != sessions.lastIndex) Spacer(Modifier.height(2.dp))
                    }
                }
            }
        }
    }

    if (showAdd) {
        ScheduleDialog(
            onDismiss = { showAdd = false },
            onSave = { name, daysMask, minute, duration, strict, notif, home, alarm ->
                graph.db.insertSchedule(
                    name = name,
                    daysMask = daysMask,
                    startMinute = minute,
                    durationMin = duration,
                    strict = strict,
                    blockNotifications = notif,
                    blockLauncher = home,
                    alarmEnabled = alarm,
                )
                Schedules.sync(context)
                graph.bump()
                showAdd = false
            },
        )
    }

    if (showAllowed) {
        AllowedAppsDialog(
            graph = graph,
            selected = allowedApps,
            onDismiss = { showAllowed = false },
            onSave = {
                allowedApps = it
                graph.prefs.allowedApps = it
                graph.bump()
                showAllowed = false
            },
        )
    }
}

@Composable
private fun RunningSession(
    graph: Graph,
    state: FocusState,
    nowMs: Long,
    onPause: () -> Unit,
    onResumePhase: () -> Unit,
    onSkipBreak: () -> Unit,
    onEnd: () -> Unit,
) {
    val elapsed = state.elapsedMs(nowMs)
    val remaining = state.remainingMs(nowMs)
    val prepared = state.paused && state.isCountdown && remaining >= state.plannedMs - 1_000L
    val progress = when {
        state.isCountdown && state.plannedMs > 0L -> 1f - (remaining.toFloat() / state.plannedMs)
        else -> ((elapsed % 3_600_000L).toFloat() / 3_600_000f)
    }
    val trackColor = Outline1
    val ringColor = when {
        prepared -> Warn
        state.paused -> Warn
        state.isBreak -> Good
        else -> Accent
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.size(250.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 14.dp.toPx()
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * progress.coerceIn(0f, 1f),
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (state.isCountdown) formatClock(remaining) else formatClock(elapsed),
                    style = MaterialTheme.typography.displaySmall,
                )
                Text(
                    when {
                        prepared -> if (state.isBreak) "Break ready" else "Next round ready"
                        state.paused -> "Paused"
                        state.isBreak -> Pomodoro.label(state.phase)
                        state.mode == FocusMode.POMODORO -> "Round ${state.round} of ${state.rounds}"
                        else -> modeLabel(state.mode)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (state.paused || prepared) Warn else Muted,
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        if (state.label.isNotBlank()) {
            Text(
                state.label,
                style = MaterialTheme.typography.titleMedium,
                color = Muted,
            )
            Spacer(Modifier.height(4.dp))
        }

        when {
            prepared -> {
                Text(
                    if (state.isBreak) {
                        "The next break is ready. Start it when you want to step away."
                    } else {
                        "Round ${state.round} of ${state.rounds} is ready."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = onResumePhase, modifier = Modifier.fillMaxWidth()) {
                    Text(if (state.isBreak) "Start break" else "Start focus block")
                }
                if (state.isBreak) {
                    TextButton(onClick = onSkipBreak, modifier = Modifier.fillMaxWidth()) {
                        Text("Skip break", color = Muted)
                    }
                }
            }

            state.isBreak -> {
                Button(onClick = onPause, modifier = Modifier.fillMaxWidth()) {
                    Text(if (state.paused) "Resume break" else "Pause break")
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onSkipBreak, modifier = Modifier.weight(1f)) {
                        Text("Skip break")
                    }
                    OutlinedButton(onClick = onEnd, modifier = Modifier.weight(1f)) {
                        Text("End session")
                    }
                }
            }

            state.lockedIn -> {
                Text(
                    "Locked in. No pause, no early end. The timer finishes on its own, and leaving this screen does not stop it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                )
            }

            else -> {
                Button(onClick = onPause, modifier = Modifier.fillMaxWidth()) {
                    Text(if (state.paused) "Resume" else "Pause")
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = onEnd, modifier = Modifier.fillMaxWidth()) {
                    Text("End session")
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        val extras = buildList {
            if (state.blockNotifications) add("notifications held")
            if (state.blockLauncher) add("focus home")
            if (state.blockAllApps) add("all apps blocked")
        }
        if (extras.isNotEmpty()) {
            Text(
                extras.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
        }
        if (state.isBreak) {
            Text(
                "Blocking is off during the break.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
        }
    }
}

@Composable
private fun FocusToggle(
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
private fun AllowedAppsDialog(
    graph: Graph,
    selected: Set<String>,
    onDismiss: () -> Unit,
    onSave: (Set<String>) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var chosen by remember { mutableStateOf(selected) }
    val all = remember { graph.apps.launchableApps() }
    val filtered = remember(query, all) {
        all.filter {
            it.label.contains(query, ignoreCase = true) ||
                it.packageName.contains(query, ignoreCase = true)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(color = Surface1, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("Allowed during focus", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Calls, the clock, Dhyan and system settings are always available and do not need to be listed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("Search installed apps") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                    items(filtered, key = { it.packageName }) { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    chosen = if (app.packageName in chosen) {
                                        chosen - app.packageName
                                    } else {
                                        chosen + app.packageName
                                    }
                                }
                                .padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIcon(app.packageName, graph, 34.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(app.label, modifier = Modifier.weight(1f))
                            Checkbox(
                                checked = app.packageName in chosen,
                                onCheckedChange = {
                                    chosen = if (app.packageName in chosen) {
                                        chosen - app.packageName
                                    } else {
                                        chosen + app.packageName
                                    }
                                },
                            )
                        }
                    }
                    if (filtered.isEmpty()) {
                        item { EmptyHint("No apps match that search.") }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(onClick = { onSave(chosen) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Save allowed apps")
                }
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text("Cancel", color = Muted)
                }
            }
        }
    }
}

@Composable
private fun ScheduleDialog(
    onDismiss: () -> Unit,
    onSave: (String, Int, Int, Int, Boolean, Boolean, Boolean, Boolean) -> Unit,
) {
    var name by remember { mutableStateOf("Study session") }
    var time by remember { mutableStateOf("19:00") }
    var days by remember { mutableStateOf(setOf(0, 1, 2, 3, 4)) }
    var duration by remember { mutableStateOf(45) }
    var strict by remember { mutableStateOf(false) }
    var hold by remember { mutableStateOf(false) }
    var home by remember { mutableStateOf(false) }
    var alarm by remember { mutableStateOf(false) }

    val parsed = parseTime(time)
    val valid = parsed != null && days.isNotEmpty() && name.isNotBlank()

    Dialog(onDismissRequest = onDismiss) {
        Surface(color = Surface1, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("New schedule", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = time,
                    onValueChange = { time = it },
                    label = { Text("Start time (HH:mm)") },
                    singleLine = true,
                    isError = parsed == null,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(16.dp))
                Text("Days", style = MaterialTheme.typography.bodyMedium, color = Muted)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su").forEachIndexed { index, letter ->
                        val on = index in days
                        Surface(
                            color = if (on) Accent else Surface2,
                            shape = CircleShape,
                            onClick = { days = if (on) days - index else days + index },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                letter,
                                color = if (on) Color.White else Muted,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(vertical = 10.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                listOf(25, 45, 60, 90).chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pair.forEach { value ->
                            val on = duration == value
                            Surface(
                                color = if (on) Accent else Surface2,
                                shape = MaterialTheme.shapes.small,
                                onClick = { duration = value },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    "$value min",
                                    color = if (on) Color.White else Muted,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(vertical = 11.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Spacer(Modifier.height(6.dp))
                FocusToggle(
                    title = "Lock me in",
                    subtitle = "No pause, no early end.",
                    checked = strict,
                    onCheckedChange = { strict = it },
                )
                Spacer(Modifier.height(10.dp))
                FocusToggle(
                    title = "Hold notifications",
                    subtitle = "Needs notification access.",
                    checked = hold,
                    onCheckedChange = { hold = it },
                )
                Spacer(Modifier.height(10.dp))
                FocusToggle(
                    title = "Focus home",
                    subtitle = "Needs Dhyan as the default home app.",
                    checked = home,
                    onCheckedChange = { home = it },
                )
                Spacer(Modifier.height(10.dp))
                FocusToggle(
                    title = "Alarm at start",
                    subtitle = "Full-screen reminder and a short chime.",
                    checked = alarm,
                    onCheckedChange = { alarm = it },
                )
                Spacer(Modifier.height(14.dp))
                Button(
                    enabled = valid,
                    onClick = {
                        val p = parseTime(time)
                        if (p != null && days.isNotEmpty()) {
                            val mask = days.sumOf { 1 shl it }
                            onSave(
                                name.trim(),
                                mask,
                                p.first * 60 + p.second,
                                duration,
                                strict,
                                hold,
                                home,
                                alarm,
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Save schedule")
                }
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text("Cancel", color = Muted)
                }
            }
        }
    }
}

private fun parseTime(raw: String): Pair<Int, Int>? {
    val parts = raw.trim().split(":")
    if (parts.size != 2) return null
    val hour = parts[0].toIntOrNull() ?: return null
    val minute = parts[1].toIntOrNull() ?: return null
    if (hour !in 0..23 || minute !in 0..59) return null
    return hour to minute
}

private fun daysSummary(mask: Int): String {
    val labels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    val days = labels.filterIndexed { index, _ -> mask and (1 shl index) != 0 }
    return when {
        days.size == 7 -> "Every day"
        days == listOf("Mon", "Tue", "Wed", "Thu", "Fri") -> "Weekdays"
        days == listOf("Sat", "Sun") -> "Weekends"
        days.isEmpty() -> "No days"
        else -> days.joinToString(" ")
    }
}

private fun modeLabel(mode: FocusMode): String = when (mode) {
    FocusMode.TIMER -> "Timer"
    FocusMode.STOPWATCH -> "Stopwatch"
    FocusMode.POMODORO -> "Pomodoro"
}

private fun modeLabel(raw: String): String = when (raw) {
    "STOPWATCH" -> "Stopwatch"
    "POMODORO" -> "Pomodoro"
    else -> "Timer"
}
