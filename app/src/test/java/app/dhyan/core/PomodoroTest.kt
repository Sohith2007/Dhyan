package app.dhyan.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PomodoroTest {

    @Test
    fun `first three rounds get a short break`() {
        for (round in 1..3) {
            val (phase, length) = Pomodoro.breakAfter(
                round = round,
                rounds = 4,
                shortBreakMs = 5 * 60_000L,
                longBreakMs = 15 * 60_000L,
            )
            assertEquals(FocusPhase.SHORT_BREAK, phase)
            assertEquals(5 * 60_000L, length)
        }
    }

    @Test
    fun `the last round gets the long break`() {
        val (phase, length) = Pomodoro.breakAfter(
            round = 4,
            rounds = 4,
            shortBreakMs = 5 * 60_000L,
            longBreakMs = 15 * 60_000L,
        )
        assertEquals(FocusPhase.LONG_BREAK, phase)
        assertEquals(15 * 60_000L, length)
    }

    @Test
    fun `a single round session ends after its long break`() {
        val (phase, _) = Pomodoro.breakAfter(
            round = 1,
            rounds = 1,
            shortBreakMs = 5 * 60_000L,
            longBreakMs = 15 * 60_000L,
        )
        assertEquals(FocusPhase.LONG_BREAK, phase)
        assertNull(Pomodoro.nextRoundAfterBreak(phase, round = 1, rounds = 1))
    }

    @Test
    fun `short break advances to the next round`() {
        assertEquals(
            2,
            Pomodoro.nextRoundAfterBreak(FocusPhase.SHORT_BREAK, round = 1, rounds = 4),
        )
    }

    @Test
    fun `long break before the end advances to the next round`() {
        assertEquals(
            3,
            Pomodoro.nextRoundAfterBreak(FocusPhase.LONG_BREAK, round = 2, rounds = 4),
        )
    }
}
