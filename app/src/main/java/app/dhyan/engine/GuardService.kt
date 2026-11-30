package app.dhyan.engine

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.ServiceCompat
import app.dhyan.DhyanApp
import app.dhyan.Graph
import app.dhyan.core.Budget
import app.dhyan.core.FocusPhase
import app.dhyan.core.FocusState
import app.dhyan.core.Foreground
import app.dhyan.core.Notify
import app.dhyan.core.Perms
import app.dhyan.core.StudyRules
import app.dhyan.core.ThemeChoice
import app.dhyan.core.endOfDayMillis
import app.dhyan.core.formatDuration
import app.dhyan.core.now
import app.dhyan.core.paletteFor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * One foreground service owns all enforcement: foreground polling, the block
 * overlay, the focus-session clock and the focus soundtrack. No second service
 * decides whether this one is healthy.
 */
class GuardService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var graph: Graph
    private lateinit var guard: Guard
    private lateinit var overlay: BlockOverlay

    private var screenOn = true
    private var blockedCount = 0
    private var usageCache: Map<String, Long> = emptyMap()
    private var usageCacheAt = 0L
    private var budgetCache: List<Budget> = emptyList()
    private var budgetCacheAt = 0L
    private var lastSessionStart = 0L
    private val suppressedUntil = HashMap<String, Long>()
    private var notificationJob: Job? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_ON -> screenOn = true
                Intent.ACTION_SCREEN_OFF -> {
                    screenOn = false
                    overlay.hide()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        graph = (application as DhyanApp).graph
        guard = Guard(packageName, Guard.resolveHomePackage(this))
        overlay = BlockOverlay(
            context = this,
            apps = graph.apps,
            palette = paletteFor(graph.prefs.themeChoice),
        )
        Notify.ensureChannels(this)

        val power = getSystemService(Context.POWER_SERVICE) as PowerManager
        screenOn = power.isInteractive

        ServiceCompat.startForeground(
            this,
            Notify.ID_GUARD,
            Notify.guard(this, 0),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            },
        )

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(screenReceiver, filter)
        }

        scope.launch {
            graph.focus.state.collectLatest { state -> onFocusChanged(state) }
        }
        scope.launch { tickLoop() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        overlay.hide()
        graph.sound.stop()
        runCatching { unregisterReceiver(screenReceiver) }
        scope.cancel()
        super.onDestroy()
    }

    private fun onFocusChanged(state: FocusState) {
        if (state.running) {
            Notify.updateFocus(this, state)
            if (state.sessionStartedAt > 0L) lastSessionStart = state.sessionStartedAt
        } else {
            Notify.cancelFocus(this)
            graph.sound.stop()
            if (lastSessionStart > 0L) {
                val held = graph.db.heldCountSince(lastSessionStart)
                if (held > 0 && graph.prefs.notificationDigest) {
                    Notify.heldDigest(this, held)
                }
                lastSessionStart = 0L
            }
        }
        graph.sound.sync(state, graph.prefs.focusSound, graph.prefs.focusSoundVolume)
        notificationJob?.cancel()
        notificationJob = scope.launch {
            Notify.updateGuard(this@GuardService, blockedCount)
        }
    }

    private suspend fun tickLoop() {
        while (scope.isActive) {
            try {
                delay(1_000)
                val at = now()

                val before = graph.focus.state.value
                val finished = graph.focus.tick()
                val after = graph.focus.state.value
                if (finished) {
                    if (before.isBreak) {
                        Notify.alert(
                            this,
                            "Pomodoro complete",
                            "You finished all ${before.rounds} rounds. Take a real break.",
                        )
                    } else {
                        Notify.alert(
                            this,
                            "Session complete",
                            "You focused for ${formatDuration(before.elapsedMs(at))}. Take a real break.",
                        )
                    }
                } else if (before.running && after.running && before.phase != after.phase) {
                    if (after.phase == FocusPhase.FOCUS) {
                        Notify.alert(
                            this,
                            "Break over",
                            if (after.paused) {
                                "Round ${after.round} of ${after.rounds}. The next focus block is ready."
                            } else {
                                "Round ${after.round} of ${after.rounds} has started."
                            },
                        )
                    } else {
                        Notify.alert(
                            this,
                            "Focus block complete",
                            "Take a ${if (after.phase == FocusPhase.LONG_BREAK) "long" else "short"} break. " +
                                "Blocking is paused until you start again.",
                        )
                    }
                }

                if (!screenOn) continue
                if (!graph.prefs.guardEnabled) {
                    overlay.hide()
                    continue
                }

                val fg = graph.usage.foregroundNow()
                if (fg == null) {
                    // Permission revoked, or no foreground event: never leave a stale block screen.
                    overlay.hide()
                    continue
                }

                if (fg.packageName == packageName) {
                    overlay.hide()
                    continue
                }

                if ((suppressedUntil[fg.packageName] ?: 0L) > at) continue

                refreshCaches(at)
                val verdict = guard.evaluate(
                    fg = fg,
                    focus = after,
                    budgets = budgetCache,
                    usageToday = usageCache,
                    at = at,
                    studyPackages = studyPackages(),
                )
                when (verdict) {
                    is Verdict.Allow -> overlay.hide()
                    is Verdict.Block -> showBlock(verdict, fg)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "tick failed", e)
                delay(2_000)
            }
        }
    }

    /**
     * Packages that must reach the accessibility content layer instead of being
     * blocked as a whole. Only granted when accessibility is actually enabled,
     * so a missing permission never silently disables the guard.
     */
    private fun studyPackages(): Set<String> {
        if (!Perms.accessibilityServiceEnabled(this)) return emptySet()
        val out = HashSet<String>()
        if (graph.prefs.websiteBlocking || graph.prefs.productiveMode) {
            out.addAll(StudyRules.BROWSER_PACKAGES)
        }
        if (graph.prefs.youtubeStudyMode || graph.prefs.productiveMode) {
            out.addAll(StudyRules.YOUTUBE_PACKAGES)
        }
        return out
    }

    private fun refreshCaches(at: Long) {
        if (at - usageCacheAt > 20_000L) {
            usageCache = graph.usage.today()
            usageCacheAt = at
        }
        if (at - budgetCacheAt > 10_000L) {
            budgetCache = graph.db.budgets()
            budgetCacheAt = at
        }
    }

    private fun showBlock(verdict: Verdict.Block, fg: Foreground) {
        val current = graph.focus.state.value
        val reasonChanged = overlay.showingFor == fg.packageName && overlay.reason != verdict.reason
        if (overlay.showingFor == fg.packageName && !reasonChanged) return

        val label = graph.apps.label(fg.packageName)
        val title = when (verdict.reason) {
            BlockReason.FOCUS -> "You're in a focus session"
            BlockReason.LIMIT -> "That's your limit for today"
            BlockReason.WEBSITE -> "That site is blocked"
            BlockReason.STUDY -> "Study mode"
        }
        val body = when (verdict.reason) {
            BlockReason.FOCUS ->
                "$label is blocked until the session ends." +
                    if (current.isCountdown) " ${formatDuration(current.remainingMs())} left." else ""
            BlockReason.LIMIT ->
                "$label · ${formatDuration(verdict.usedMs)} used of ${formatDuration(verdict.limitMs)} today."
            BlockReason.WEBSITE, BlockReason.STUDY -> "$label is blocked."
        }

        val spec = BlockSpec(
            appId = fg.packageName,
            appLabel = label,
            reason = verdict.reason,
            title = title,
            body = body,
            canEndSession = verdict.reason == BlockReason.FOCUS && !current.lockedIn,
            strict = verdict.strict,
            canSnooze = verdict.reason == BlockReason.LIMIT && !verdict.strict,
            canIgnoreToday = verdict.reason == BlockReason.LIMIT && !verdict.strict,
        )

        overlay.updatePalette(paletteFor(graph.prefs.themeChoice))
        val shown = overlay.show(spec) { action -> handleAction(action, fg.packageName) }
        blockedCount++
        Notify.updateGuard(this, blockedCount)
        if (!shown) {
            // No overlay permission: fall back to a notification so the block is at least
            // visible, and stay quiet for a while instead of alerting every second.
            Notify.alert(this, title, body)
            suppress(fg.packageName, 60_000L)
        }
    }

    private fun handleAction(action: OverlayAction, appId: String) {
        when (action) {
            is OverlayAction.Leave -> {
                overlay.hide()
                suppress(appId, 8_000L)
                goHome()
            }
            is OverlayAction.Snooze -> {
                graph.db.snoozeBudget(appId, now() + action.ms)
                graph.bump()
                suppress(appId, action.ms)
                overlay.hide()
            }
            is OverlayAction.IgnoreToday -> {
                val until = endOfDayMillis()
                graph.db.snoozeBudget(appId, until)
                graph.bump()
                suppress(appId, until - now())
                overlay.hide()
            }
            is OverlayAction.EndSession -> {
                graph.focus.end(completed = false)
                overlay.hide()
            }
        }
    }

    private fun suppress(appId: String, ms: Long) {
        suppressedUntil[appId] = now() + ms
    }

    private fun goHome() {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(intent)
        } catch (e: Exception) {
            Log.w(TAG, "could not go home", e)
        }
    }

    companion object {
        private const val TAG = "GuardService"
    }
}
