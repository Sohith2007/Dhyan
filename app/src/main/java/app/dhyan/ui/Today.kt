package app.dhyan.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.dhyan.Graph
import app.dhyan.core.AppsRepo
import app.dhyan.core.Budget
import app.dhyan.core.Perms
import app.dhyan.core.formatDuration
import app.dhyan.core.now
import app.dhyan.core.startOfDayMillis
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun TodayScreen(graph: Graph, onOpenFocus: () -> Unit) {
    val rev by graph.rev.collectAsState()
    var usage by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var budgets by remember { mutableStateOf<List<Budget>>(emptyList()) }
    var focusMs by remember { mutableStateOf(0L) }
    var hasAccess by remember { mutableStateOf(Perms.hasUsageAccess(graph.appContext)) }

    LaunchedEffect(rev) {
        while (true) {
            hasAccess = Perms.hasUsageAccess(graph.appContext)
            usage = if (hasAccess) graph.usage.today() else emptyMap()
            budgets = graph.db.budgets()
            val running = graph.focus.state.value
            focusMs = graph.db.focusedMillisBetween(startOfDayMillis(), now()) +
                if (running.running) running.elapsedMs() else 0L
            delay(4_000)
        }
    }

    val distractingIds = remember(budgets) {
        budgets.map { it.appId }.toSet() + AppsRepo.DEFAULT_DISTRACTING
    }
    val total = usage.values.sum()
    val distracting = usage.filterKeys { it in distractingIds }.values.sum()
    val top = usage.entries
        .filter {
            it.value > 60_000L &&
                it.key != graph.appContext.packageName &&
                it.key !in graph.apps.homePackages
        }
        .sortedByDescending { it.value }
        .take(8)
    val maxUsage = (top.firstOrNull()?.value ?: 1L).coerceAtLeast(1L)
    val goalMin = graph.prefs.dailyGoalMinutes
    val exam = graph.prefs.examName.trim()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text("Today", style = MaterialTheme.typography.headlineMedium)
                Text(
                    LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM")),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                )
                if (exam.isNotEmpty()) {
                    Text(
                        "Preparing for $exam",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Accent,
                    )
                }
            }
        }

        if (!hasAccess) {
            item {
                CardBox {
                    Text("Usage access is off", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Dhyan needs the usage-access permission to see how long each app is open. Nothing leaves this phone.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Muted,
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = {
                        Perms.launch(graph.appContext, Perms.usageAccessIntent())
                    }) { Text("Open settings") }
                }
            }
        }

        item {
            CardBox {
                Text("Screen time", style = MaterialTheme.typography.bodyMedium, color = Muted)
                Spacer(Modifier.height(2.dp))
                Text(formatDuration(total), style = MaterialTheme.typography.displaySmall)
                Spacer(Modifier.height(6.dp))
                Text(
                    if (distracting > 0) "${formatDuration(distracting)} went to distracting apps"
                    else "No distracting usage recorded yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (distracting > 0) Warn else Muted,
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                CardBox(modifier = Modifier.weight(1f)) {
                    val done = graph.db.sessionCount()
                    Text("Focused", style = MaterialTheme.typography.bodyMedium, color = Muted)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        formatDuration(focusMs),
                        style = MaterialTheme.typography.headlineSmall,
                        color = Good,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "$done session${if (done == 1) "" else "s"} all time",
                        color = Muted,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                CardBox(modifier = Modifier.weight(1f)) {
                    Text("Streak", style = MaterialTheme.typography.bodyMedium, color = Muted)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${graph.db.currentStreakDays()} days",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text("Focus on consecutive days", color = Muted, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        if (goalMin > 0) {
            item {
                val goalMs = goalMin * 60_000L
                val fraction = (focusMs.toFloat() / goalMs).coerceIn(0f, 1f)
                CardBox {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Daily study goal", style = MaterialTheme.typography.bodyMedium, color = Muted)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "${formatDuration(focusMs)} of ${goalMin}m",
                                style = MaterialTheme.typography.headlineSmall,
                            )
                        }
                        Text(
                            if (focusMs >= goalMs) "Done" else "${(fraction * 100).toInt()}%",
                            color = if (focusMs >= goalMs) Good else Accent,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = Good,
                        trackColor = Surface2,
                        drawStopIndicator = {},
                        gapSize = 0.dp,
                    )
                }
            }
        }

        item {
            Surface(
                onClick = onOpenFocus,
                color = Accent,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            "Start a focus session",
                            color = OnAccent,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "Block everything you chose",
                            color = OnAccent.copy(alpha = 0.72f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Text(
                        "→",
                        color = OnAccent,
                        style = MaterialTheme.typography.headlineSmall,
                    )
                }
            }
        }

        item { SectionTitle("Where the time went", "top ${top.size}") }

        if (top.isEmpty()) {
            item { EmptyHint(if (hasAccess) "Nothing meaningful yet. Today is young." else "Grant usage access to see this.") }
        }

        items(top) { entry ->
            val pkg = entry.key
            val budget = budgets.firstOrNull { it.appId == pkg }
            AppRow(
                pkg = pkg,
                label = graph.apps.label(pkg),
                value = formatDuration(entry.value),
                fraction = entry.value.toFloat() / maxUsage,
                graph = graph,
                accent = if (budget != null && entry.value >= budget.limitMs) Bad else Accent,
                trailing = {
                    if (budget != null) {
                        val over = entry.value >= budget.limitMs
                        Text(
                            if (over) "Limit reached" else "Limit ${formatDuration(budget.limitMs)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (over) Bad else Muted,
                        )
                    }
                },
            )
        }
    }
}
