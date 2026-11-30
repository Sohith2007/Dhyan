package app.dhyan.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class FocusMode { TIMER, STOPWATCH, POMODORO }

data class FocusState(
    val running: Boolean = false,
    val mode: FocusMode = FocusMode.TIMER,
    val startedAt: Long = 0L,
    val plannedMs: Long = 0L,
    val paused: Boolean = false,
    val pausedTotalMs: Long = 0L,
    val pausedAt: Long = 0L,
    val lockedIn: Boolean = false,
    val label: String = "",
    val phase: FocusPhase = FocusPhase.FOCUS,
    val round: Int = 1,
    val rounds: Int = 1,
    val focusMs: Long = 0L,
    val shortBreakMs: Long = 0L,
    val longBreakMs: Long = 0L,
    val breaksTaken: Int = 0,
    val sessionStartedAt: Long = 0L,
    val autoStartBreaks: Boolean = true,
    val autoStartFocus: Boolean = false,
    val blockNotifications: Boolean = false,
    val blockLauncher: Boolean = false,
    val blockAllApps: Boolean = false,
    val allowedApps: Set<String> = emptySet(),
    val tagColor: Int = 0,
    val endWaitSec: Int = 5,
) {
    fun elapsedMs(at: Long = now()): Long {
        if (!running) return 0L
        val end = if (paused) pausedAt else at
        return (end - startedAt - pausedTotalMs).coerceAtLeast(0L)
    }

    fun remainingMs(at: Long = now()): Long =
        if (plannedMs <= 0L) 0L else (plannedMs - elapsedMs(at)).coerceAtLeast(0L)

    fun totalElapsedMs(at: Long = now()): Long {
        if (!running || sessionStartedAt <= 0L) return 0L
        val end = if (paused) pausedAt else at
        return (end - sessionStartedAt).coerceAtLeast(0L)
    }

    val isCountdown: Boolean get() = mode != FocusMode.STOPWATCH
    val isBreak: Boolean get() = phase != FocusPhase.FOCUS
    val canPause: Boolean get() = !lockedIn || isBreak
    val canEnd: Boolean get() = !lockedIn || isBreak
}

class FocusController(
    private val prefs: Prefs,
    private val db: Db,
    private val onChanged: () -> Unit = {},
) {
    private val _state = MutableStateFlow(load())
    val state: StateFlow<FocusState> = _state.asStateFlow()

    private fun load(): FocusState = FocusState(
        running = prefs.focusRunning,
        mode = runCatching { FocusMode.valueOf(prefs.focusMode) }.getOrDefault(FocusMode.TIMER),
        startedAt = prefs.focusStartedAt,
        plannedMs = prefs.focusPlannedMs,
        paused = prefs.focusPaused,
        pausedTotalMs = prefs.focusPausedTotalMs,
        pausedAt = prefs.focusPausedAt,
        lockedIn = prefs.focusLockedIn,
        label = prefs.focusLabel,
        phase = runCatching { FocusPhase.valueOf(prefs.focusPhase) }.getOrDefault(FocusPhase.FOCUS),
        round = prefs.focusRound,
        rounds = prefs.focusRounds,
        focusMs = prefs.focusFocusMs,
        shortBreakMs = prefs.focusShortBreakMs,
        longBreakMs = prefs.focusLongBreakMs,
        breaksTaken = prefs.focusBreaksTaken,
        sessionStartedAt = prefs.focusSessionStartedAt,
        autoStartBreaks = prefs.focusAutoBreak,
        autoStartFocus = prefs.focusAutoFocus,
        blockNotifications = prefs.focusBlockNotifications,
        blockLauncher = prefs.focusBlockLauncher,
        blockAllApps = prefs.focusBlockAllApps,
        allowedApps = prefs.focusAllowedApps,
        tagColor = prefs.focusTagColor,
        endWaitSec = prefs.focusEndWaitSec,
    )

    private fun persist(s: FocusState) {
        prefs.focusRunning = s.running
        prefs.focusMode = s.mode.name
        prefs.focusStartedAt = s.startedAt
        prefs.focusPlannedMs = s.plannedMs
        prefs.focusPaused = s.paused
        prefs.focusPausedTotalMs = s.pausedTotalMs
        prefs.focusPausedAt = s.pausedAt
        prefs.focusLockedIn = s.lockedIn
        prefs.focusLabel = s.label
        prefs.focusPhase = s.phase.name
        prefs.focusRound = s.round
        prefs.focusRounds = s.rounds
        prefs.focusFocusMs = s.focusMs
        prefs.focusShortBreakMs = s.shortBreakMs
        prefs.focusLongBreakMs = s.longBreakMs
        prefs.focusBreaksTaken = s.breaksTaken
        prefs.focusSessionStartedAt = s.sessionStartedAt
        prefs.focusAutoBreak = s.autoStartBreaks
        prefs.focusAutoFocus = s.autoStartFocus
        prefs.focusBlockNotifications = s.blockNotifications
        prefs.focusBlockLauncher = s.blockLauncher
        prefs.focusBlockAllApps = s.blockAllApps
        prefs.focusAllowedApps = s.allowedApps
        prefs.focusTagColor = s.tagColor
        prefs.focusEndWaitSec = s.endWaitSec
        _state.value = s
        onChanged()
    }

    fun start(
        mode: FocusMode,
        plannedMs: Long,
        lockedIn: Boolean,
        label: String = "",
        tagColor: Int = 0,
        focusMs: Long = plannedMs,
        shortBreakMs: Long = 0L,
        longBreakMs: Long = 0L,
        rounds: Int = 1,
        autoStartBreaks: Boolean = true,
        autoStartFocus: Boolean = false,
        blockNotifications: Boolean = false,
        blockLauncher: Boolean = false,
        blockAllApps: Boolean = false,
        allowedApps: Set<String> = emptySet(),
        endWaitSec: Int = 5,
    ) {
        // A stopwatch has no end time; locking it would trap the user forever.
        val locked = lockedIn && mode != FocusMode.STOPWATCH
        val at = now()
        val safeRounds = if (mode == FocusMode.POMODORO) rounds.coerceAtLeast(1) else 1
        persist(
            FocusState(
                running = true,
                mode = mode,
                startedAt = at,
                plannedMs = if (mode == FocusMode.STOPWATCH) 0L else plannedMs,
                paused = false,
                pausedTotalMs = 0L,
                pausedAt = 0L,
                lockedIn = locked,
                label = label,
                phase = FocusPhase.FOCUS,
                round = 1,
                rounds = safeRounds,
                focusMs = if (mode == FocusMode.POMODORO) focusMs else plannedMs,
                shortBreakMs = shortBreakMs,
                longBreakMs = longBreakMs,
                breaksTaken = 0,
                sessionStartedAt = at,
                autoStartBreaks = autoStartBreaks,
                autoStartFocus = autoStartFocus,
                blockNotifications = blockNotifications,
                blockLauncher = blockLauncher,
                blockAllApps = blockAllApps,
                allowedApps = allowedApps,
                tagColor = tagColor,
                endWaitSec = endWaitSec.coerceIn(0, 60),
            )
        )
    }

    fun togglePause() {
        val s = _state.value
        if (!s.running || !s.canPause) return
        if (s.paused) {
            persist(
                s.copy(
                    paused = false,
                    pausedTotalMs = s.pausedTotalMs + (now() - s.pausedAt),
                    pausedAt = 0L,
                )
            )
        } else {
            persist(s.copy(paused = true, pausedAt = now()))
        }
    }

    /** Starts the phase that was prepared but not auto-started. */
    fun resumePhase() {
        val s = _state.value
        if (!s.running || !s.paused) return
        persist(
            s.copy(
                paused = false,
                pausedTotalMs = s.pausedTotalMs + (now() - s.pausedAt),
                pausedAt = 0L,
            )
        )
    }

    fun skipBreak() {
        val s = _state.value
        if (!s.running || !s.isBreak) return
        advanceFromBreak(s, now())
    }

    fun end(completed: Boolean) {
        val s = _state.value
        if (!s.running) return
        val endedAt = now()
        if (s.phase == FocusPhase.FOCUS) {
            recordFocusPhase(s, endedAt, completed)
        }
        persist(FocusState())
    }

    /**
     * Called from the guard service tick. Auto-completes the current phase.
     * Returns true when the whole session ended on this tick.
     */
    fun tick(): Boolean {
        val s = _state.value
        if (!s.running || s.paused || !s.isCountdown) return false
        if (s.remainingMs() > 0L) return false

        val at = now()
        if (s.mode != FocusMode.POMODORO) {
            end(completed = true)
            return true
        }

        if (s.phase == FocusPhase.FOCUS) {
            recordFocusPhase(s, at, completed = true)
            val (phase, duration) = Pomodoro.breakAfter(
                round = s.round,
                rounds = s.rounds,
                shortBreakMs = s.shortBreakMs,
                longBreakMs = s.longBreakMs,
            )
            enterPhase(s, phase, duration, s.autoStartBreaks, at)
            return false
        }

        return advanceFromBreak(s, at)
    }

    private fun advanceFromBreak(s: FocusState, at: Long): Boolean {
        val nextRound = Pomodoro.nextRoundAfterBreak(s.phase, s.round, s.rounds)
        if (nextRound == null) {
            persist(FocusState())
            return true
        }
        enterPhase(s, FocusPhase.FOCUS, s.focusMs, s.autoStartFocus, at, nextRound)
        return false
    }

    private fun enterPhase(
        s: FocusState,
        phase: FocusPhase,
        durationMs: Long,
        autoStart: Boolean,
        at: Long,
        round: Int = s.round,
    ) {
        persist(
            s.copy(
                startedAt = at,
                plannedMs = durationMs,
                paused = !autoStart,
                pausedAt = if (autoStart) 0L else at,
                pausedTotalMs = 0L,
                phase = phase,
                round = round,
                breaksTaken = s.breaksTaken + if (phase == FocusPhase.FOCUS) 0 else 1,
            )
        )
    }

    private fun recordFocusPhase(s: FocusState, endedAt: Long, completed: Boolean) {
        val planned = if (s.mode == FocusMode.POMODORO) s.focusMs else s.plannedMs
        db.insertSession(
            mode = s.mode.name,
            plannedMs = planned,
            startedAt = s.startedAt,
            endedAt = endedAt,
            completed = completed,
            label = s.label,
            tagColor = s.tagColor,
        )
    }

    /** A locked-in focus phase cannot be ended early from the UI. */
    fun canEndFromUi(): Boolean = _state.value.canEnd
}
