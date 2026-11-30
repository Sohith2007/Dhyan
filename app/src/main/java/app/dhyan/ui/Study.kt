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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import app.dhyan.Graph
import app.dhyan.core.ChannelRule
import app.dhyan.core.HeldNotification
import app.dhyan.core.Perms
import app.dhyan.core.StudyRules
import app.dhyan.core.WebsiteRule
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Study layer: the rules that decide what is schoolwork and what is not.
 *
 * Everything here is local. Website rules are enforced from the browser address
 * bar; channel rules from the visible channel handle. Both are conservative by
 * design: no address bar, no decision.
 */
@Composable
fun StudyScreen(graph: Graph) {
    val context = LocalContext.current
    val rev by graph.rev.collectAsState()

    var websites by remember { mutableStateOf<List<WebsiteRule>>(emptyList()) }
    var channels by remember { mutableStateOf<List<ChannelRule>>(emptyList()) }
    var held by remember { mutableStateOf<List<HeldNotification>>(emptyList()) }
    var addSite by remember { mutableStateOf(false) }
    var addChannel by remember { mutableStateOf(false) }

    LaunchedEffect(rev) {
        while (true) {
            websites = graph.db.websites()
            channels = graph.db.channels()
            held = graph.db.heldNotifications(50)
            delay(5_000)
        }
    }

    val accessibility = remember(rev) { Perms.accessibilityServiceEnabled(context) }
    val listener = remember(rev) { Perms.notificationListenerEnabled(context) }
    val websiteOn = graph.prefs.websiteBlocking
    val youtubeOn = graph.prefs.youtubeStudyMode
    val productive = graph.prefs.productiveMode
    val holding = graph.prefs.holdNotifications

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column {
            Text("Study", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Choose what deserves your attention while a focus session runs.",
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
            )
        }

        CardBox {
            ToggleRow(
                title = "Website blocking",
                subtitle = "Block the domains on your list. Other sites still open.",
                checked = websiteOn,
                onCheckedChange = {
                    graph.prefs.websiteBlocking = it
                    graph.bump()
                },
            )
            Spacer(Modifier.height(14.dp))
            ToggleRow(
                title = "YouTube study mode",
                subtitle = "Only the channels on your list can play during focus.",
                checked = youtubeOn,
                onCheckedChange = {
                    graph.prefs.youtubeStudyMode = it
                    graph.bump()
                },
            )
            Spacer(Modifier.height(14.dp))
            ToggleRow(
                title = "Productive mode",
                subtitle = "The inverse rule: only listed sites and channels are allowed.",
                checked = productive,
                onCheckedChange = {
                    graph.prefs.productiveMode = it
                    graph.bump()
                },
            )
            Spacer(Modifier.height(14.dp))
            ToggleRow(
                title = "Hold notifications",
                subtitle = "Collect distracting notifications during focus and show one digest after.",
                checked = holding,
                onCheckedChange = {
                    graph.prefs.holdNotifications = it
                    graph.bump()
                    if (it && !listener) Perms.launch(context, Perms.notificationListenerIntent())
                },
            )
            Spacer(Modifier.height(14.dp))
            ToggleRow(
                title = "Close Shorts and Reels",
                subtitle = "Experimental. Needs accessibility and only acts during focus.",
                checked = graph.prefs.blockShortsInFocus,
                onCheckedChange = {
                    graph.prefs.blockShortsInFocus = it
                    graph.bump()
                    if (it && !accessibility) Perms.launch(context, Perms.accessibilityIntent())
                },
            )
        }

        if (!accessibility && (websiteOn || youtubeOn || productive || graph.prefs.blockShortsInFocus)) {
            CardBox {
                Text("Accessibility is off", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Website and channel rules need the Dhyan Study Guard accessibility service. It inspects browser address bars and visible text and descriptions in supported video apps. Processing stays on your phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = { Perms.launch(context, Perms.accessibilityIntent()) }) {
                    Text("Open accessibility settings")
                }
            }
        }

        if (!listener && holding) {
            CardBox {
                Text("Notification access is off", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Android only lets Dhyan hold notifications after you grant notification access. Calls, alarms and navigation are never held.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = { Perms.launch(context, Perms.notificationListenerIntent()) }) {
                    Text("Open notification access")
                }
            }
        }

        SectionTitle("Websites", "${websites.size}")
        CardBox {
            Text(
                if (productive) {
                    "Productive mode is on: a site must be on the allowed list to open during focus. Blocked rules always win."
                } else {
                    "Add a domain to block it, or mark one as allowed for productive mode. Matching includes subdomains."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
            )
            Spacer(Modifier.height(10.dp))
            Button(onClick = { addSite = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Add a website")
            }
        }

        websites.forEach { rule ->
            CardBox {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rule.domain, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            when {
                                rule.allowed -> "Allowed in productive mode"
                                rule.strict -> "Blocked · strict"
                                else -> "Blocked during focus"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = when {
                                rule.allowed -> Good
                                rule.strict -> Warn
                                else -> Bad
                            },
                        )
                    }
                    if (!rule.allowed) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Strict", style = MaterialTheme.typography.bodySmall, color = Muted)
                            Switch(
                                checked = rule.strict,
                                onCheckedChange = { on ->
                                    graph.db.upsertWebsite(rule.domain, allowed = false, strict = on)
                                    graph.bump()
                                },
                            )
                        }
                    }
                }
                TextButton(onClick = {
                    graph.db.deleteWebsite(rule.domain)
                    graph.bump()
                }) {
                    Text("Remove", color = Bad)
                }
            }
        }

        SectionTitle("YouTube channels", "${channels.size}")
        CardBox {
            Text(
                "Paste a channel handle (like @khanacademy) or the channel name exactly as YouTube shows it. A video is allowed when that handle or name is visible on screen.",
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
            )
            Spacer(Modifier.height(10.dp))
            Button(onClick = { addChannel = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Add a study channel")
            }
        }

        channels.forEach { rule ->
            CardBox {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (rule.handle.startsWith("@")) rule.handle else "@${rule.handle}",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        if (rule.label.isNotBlank() && rule.label != rule.handle) {
                            Text(rule.label, style = MaterialTheme.typography.bodyMedium, color = Muted)
                        }
                    }
                }
                TextButton(onClick = {
                    graph.db.deleteChannel(rule.handle)
                    graph.bump()
                }) {
                    Text("Remove", color = Bad)
                }
            }
        }

        SectionTitle("Held notifications", "${held.size}")
        if (held.isEmpty()) {
            EmptyHint("Nothing held yet. When you focus with holding on, the inbox fills here.")
        } else {
            CardBox {
                Text(
                    "These were posted while you were focused. The original notifications were dismissed; this local list is the record.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                )
                Spacer(Modifier.height(8.dp))
                held.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                item.title.ifBlank { graph.apps.label(item.packageName) },
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            if (item.body.isNotBlank()) {
                                Text(
                                    item.body,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Muted,
                                )
                            }
                            Text(
                                "${graph.apps.label(item.packageName)} · " +
                                    Instant.ofEpochMilli(item.postedAt)
                                        .atZone(ZoneId.systemDefault())
                                        .format(DateTimeFormatter.ofPattern("HH:mm")),
                                style = MaterialTheme.typography.bodySmall,
                                color = Muted,
                            )
                        }
                        TextButton(onClick = {
                            graph.db.deleteHeldNotification(item.id)
                            graph.bump()
                        }) {
                            Text("Clear", color = Muted)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        graph.db.clearHeldNotifications()
                        graph.bump()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Clear the inbox")
                }
            }
        }

        Text(
            "Detection is deliberately conservative. If Dhyan cannot read an address bar or a channel label, it leaves the screen alone rather than interrupt a legitimate lecture.",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
        )
        Spacer(Modifier.height(8.dp))
    }

    if (addSite) {
        WebsiteDialog(
            onDismiss = { addSite = false },
            onSave = { domain, allowed, strict ->
                graph.db.upsertWebsite(domain, allowed, strict)
                graph.bump()
                addSite = false
            },
        )
    }
    if (addChannel) {
        ChannelDialog(
            onDismiss = { addChannel = false },
            onSave = { handle, label ->
                graph.db.upsertChannel(StudyRules.normalizeHandle(handle), label)
                graph.bump()
                addChannel = false
            },
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Muted)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun WebsiteDialog(
    onDismiss: () -> Unit,
    onSave: (String, Boolean, Boolean) -> Unit,
) {
    var raw by remember { mutableStateOf("") }
    var allowed by remember { mutableStateOf(false) }
    var strict by remember { mutableStateOf(false) }
    val domain = StudyRules.normalizeDomain(raw)

    Dialog(onDismissRequest = onDismiss) {
        Surface(color = Surface1, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("New website rule", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = raw,
                    onValueChange = { raw = it },
                    label = { Text("Domain") },
                    placeholder = { Text("instagram.com") },
                    singleLine = true,
                    isError = raw.isNotBlank() && domain == null,
                    supportingText = {
                        if (raw.isNotBlank() && domain == null) {
                            Text("Enter a domain like example.com, not a search phrase.")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Text("Rule", style = MaterialTheme.typography.bodyMedium, color = Muted)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Block", selected = !allowed) { allowed = false }
                    Chip("Allow", selected = allowed) { allowed = true }
                }
                if (!allowed) {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Strict", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "No five-minute snooze. The block stays.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Muted,
                            )
                        }
                        Switch(checked = strict, onCheckedChange = { strict = it })
                    }
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    enabled = domain != null,
                    onClick = {
                        val d = domain ?: return@Button
                        onSave(d, allowed, !allowed && strict)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Save rule")
                }
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text("Cancel", color = Muted)
                }
            }
        }
    }
}

@Composable
private fun ChannelDialog(
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var handle by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }
    val normalized = StudyRules.normalizeHandle(handle)
    val valid = normalized.isNotEmpty() && normalized.length >= 2

    Dialog(onDismissRequest = onDismiss) {
        Surface(color = Surface1, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("New study channel", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it },
                    label = { Text("Channel handle") },
                    placeholder = { Text("@khanacademy") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Channel name (optional)") },
                    placeholder = { Text("Khan Academy") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    enabled = valid,
                    onClick = { onSave(normalized, label.trim()) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Save channel")
                }
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text("Cancel", color = Muted)
                }
            }
        }
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) Accent else Surface2,
        shape = MaterialTheme.shapes.small,
        onClick = onClick,
    ) {
        Text(
            text,
            color = if (selected) OnAccent else Muted,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
        )
    }
}
