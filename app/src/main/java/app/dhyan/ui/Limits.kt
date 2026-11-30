package app.dhyan.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import app.dhyan.Graph
import app.dhyan.core.AppsRepo
import app.dhyan.core.Budget
import app.dhyan.core.Perms
import app.dhyan.core.endOfDayMillis
import app.dhyan.core.formatDuration
import app.dhyan.core.now
import kotlinx.coroutines.delay

private val LIMIT_PRESETS = listOf(15, 30, 45, 60, 90, 120)

@Composable
fun LimitsScreen(graph: Graph) {
    val rev by graph.rev.collectAsState()
    var budgets by remember { mutableStateOf<List<Budget>>(emptyList()) }
    var usage by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var showPicker by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(rev) {
        while (true) {
            budgets = graph.db.budgets()
            usage = if (Perms.hasUsageAccess(graph.appContext)) graph.usage.today() else emptyMap()
            delay(4_000)
        }
    }

    val suggested = remember(budgets) {
        val taken = budgets.map { it.appId }.toSet()
        graph.apps.installedAmong(AppsRepo.DEFAULT_DISTRACTING)
            .filter { it.packageName !in taken }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column {
            Text("Limits", style = MaterialTheme.typography.headlineMedium)
            Text(
                "A daily budget per app. When it runs out, Dhyan steps in.",
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
            )
        }

        Button(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Add an app limit")
        }

        if (budgets.isEmpty()) {
            EmptyHint("No limits yet. Start with the app that eats your evenings.")
        }

        budgets.forEach { budget ->
            CardBox {
                AppRow(
                    pkg = budget.appId,
                    label = graph.apps.label(budget.appId),
                    value = "${formatDuration(usage[budget.appId] ?: 0L)} of ${formatDuration(budget.limitMs)}",
                    fraction = ((usage[budget.appId] ?: 0L).toFloat() / budget.limitMs.toFloat()),
                    graph = graph,
                    accent = if ((usage[budget.appId] ?: 0L) >= budget.limitMs) Bad else Accent,
                    onClick = { editing = budget.appId },
                )
                if (!budget.enabled) {
                    Text("Paused", color = Warn, style = MaterialTheme.typography.bodyMedium)
                }
                if (budget.strictUntil > System.currentTimeMillis()) {
                    Text(
                        "Strict · no snooze · ${formatDuration(budget.strictUntil - System.currentTimeMillis())} left",
                        color = Warn,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else if (budget.snoozeUntil > System.currentTimeMillis()) {
                    Text(
                        "Snoozed · ${formatDuration(budget.snoozeUntil - System.currentTimeMillis())} left",
                        color = Muted,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }

        if (suggested.isNotEmpty()) {
            SectionTitle("Apps worth limiting")
            CardBox {
                Column {
                    suggested.take(6).forEach { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editing = app.packageName }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIcon(app.packageName, graph, 34.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(app.label, modifier = Modifier.weight(1f))
                            Text("Set limit", color = Accent, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }

    if (showPicker) {
        AppPickerDialog(
            graph = graph,
            onDismiss = { showPicker = false },
            onPick = { pkg ->
                showPicker = false
                editing = pkg
            },
        )
    }

    val target = editing
    if (target != null) {
        LimitDialog(
            graph = graph,
            appId = target,
            current = budgets.firstOrNull { it.appId == target },
            onDismiss = { editing = null },
        )
    }
}

@Composable
private fun AppPickerDialog(graph: Graph, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    val all = remember { graph.apps.launchableApps() }
    val filtered = remember(query, all) {
        all.filter {
            it.label.contains(query, ignoreCase = true) ||
                it.packageName.contains(query, ignoreCase = true)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = Surface1,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("Choose an app", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("Search installed apps") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    items(filtered, key = { it.packageName }) { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPick(app.packageName) }
                                .padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIcon(app.packageName, graph, 34.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(app.label, modifier = Modifier.weight(1f))
                        }
                    }
                    if (filtered.isEmpty()) {
                        item { EmptyHint("No apps match that search.") }
                    }
                }
            }
        }
    }
}

@Composable
private fun LimitDialog(graph: Graph, appId: String, current: Budget?, onDismiss: () -> Unit) {
    var minutes by remember {
        mutableStateOf(
            (current?.limitMs?.div(60_000L)?.toInt())
                ?: graph.prefs.defaultLimitMinutes
        )
    }
    var strictChoice by remember {
        mutableStateOf(
            when {
                current == null || current.strictUntil <= now() -> 0
                current.strictUntil >= endOfDayMillis() - 60_000L -> 2
                else -> 1
            }
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(color = Surface1, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(appId, graph, 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(graph.apps.label(appId), style = MaterialTheme.typography.titleMedium)
                        Text("Daily limit", style = MaterialTheme.typography.bodyMedium, color = Muted)
                    }
                }
                Spacer(Modifier.height(18.dp))

                LIMIT_PRESETS.chunked(3).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        row.forEach { preset ->
                            val selected = minutes == preset
                            Surface(
                                color = if (selected) Accent else Surface2,
                                shape = MaterialTheme.shapes.small,
                                onClick = { minutes = preset },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    "$preset min",
                                    color = if (selected) OnAccent else Muted,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                Spacer(Modifier.height(6.dp))
                Text("Strict mode", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Strict removes the snooze button for a set time. The limit still ends at midnight.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Off" to 0, "1 hour" to 1, "Today" to 2).forEach { (option, value) ->
                        val selected = strictChoice == value
                        Surface(
                            color = if (selected) Accent else Surface2,
                            shape = MaterialTheme.shapes.small,
                            onClick = { strictChoice = value },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                option,
                                color = if (selected) OnAccent else Muted,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(vertical = 10.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        graph.db.setBudgetLimit(appId, minutes * 60_000L)
                        val strictUntil = when (strictChoice) {
                            1 -> now() + 3_600_000L
                            2 -> endOfDayMillis()
                            else -> 0L
                        }
                        graph.db.setBudgetStrict(appId, strictUntil)
                        graph.prefs.defaultLimitMinutes = minutes
                        graph.bump()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Save limit") }

                if (current != null) {
                    TextButton(
                        onClick = {
                            graph.db.deleteBudget(appId)
                            graph.bump()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Remove limit", color = Bad)
                    }
                }
            }
        }
    }
}
