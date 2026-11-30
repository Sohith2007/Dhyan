package app.dhyan.core

enum class FocusPhase {
    FOCUS,
    SHORT_BREAK,
    LONG_BREAK,
}

/**
 * Pure pomodoro sequencing. A cycle of N focus rounds has N-1 short breaks and
 * one long break; the session finishes after the long break.
 */
object Pomodoro {

    fun breakAfter(
        round: Int,
        rounds: Int,
        shortBreakMs: Long,
        longBreakMs: Long,
    ): Pair<FocusPhase, Long> {
        val safeRounds = rounds.coerceAtLeast(1)
        return if (round % safeRounds == 0) {
            FocusPhase.LONG_BREAK to longBreakMs
        } else {
            FocusPhase.SHORT_BREAK to shortBreakMs
        }
    }

    /**
     * Returns the next round number, or null when the long break ended the
     * whole session.
     */
    fun nextRoundAfterBreak(phase: FocusPhase, round: Int, rounds: Int): Int? {
        if (phase == FocusPhase.LONG_BREAK && round >= rounds.coerceAtLeast(1)) return null
        return round + 1
    }

    fun label(phase: FocusPhase): String = when (phase) {
        FocusPhase.FOCUS -> "Focus"
        FocusPhase.SHORT_BREAK -> "Short break"
        FocusPhase.LONG_BREAK -> "Long break"
    }
}
