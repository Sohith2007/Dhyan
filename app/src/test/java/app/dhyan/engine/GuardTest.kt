package app.dhyan.engine

import app.dhyan.core.Budget
import app.dhyan.core.FocusMode
import app.dhyan.core.FocusState
import app.dhyan.core.Foreground
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GuardTest {

    private val self = "app.dhyan"
    private val home = "com.google.android.apps.nexuslauncher"
    private val guard = Guard(self, home)
    private val now = 1_700_000_000_000L

    private fun fg(pkg: String) = Foreground(pkg, null, now)

    private fun budget(
        appId: String,
        limitMinutes: Long = 30,
        snoozeUntil: Long = 0,
        pausedUntil: Long = 0,
        enabled: Boolean = true,
        strictUntil: Long = 0,
    ) = Budget(
        appId = appId,
        limitMs = limitMinutes * 60_000L,
        enabled = enabled,
        snoozeUntil = snoozeUntil,
        pausedUntil = pausedUntil,
        streakStart = 0,
        strictUntil = strictUntil,
    )

    private fun focus(
        running: Boolean = true,
        paused: Boolean = false,
        lockedIn: Boolean = false,
        elapsedMinutes: Long = 10,
        allowedApps: Set<String> = emptySet(),
    ) = FocusState(
        running = running,
        mode = FocusMode.TIMER,
        startedAt = now - elapsedMinutes * 60_000L,
        plannedMs = 25 * 60_000L,
        paused = paused,
        lockedIn = lockedIn,
        allowedApps = allowedApps,
    )

    private fun allow(): Unit = Unit

    private fun assertAllow(verdict: Verdict) =
        assertTrue("expected Allow but was $verdict", verdict is Verdict.Allow)

    @Test
    fun `own app is never blocked`() {
        assertAllow(guard.evaluate(fg(self), focus(running = false), emptyList(), emptyMap(), now))
    }

    @Test
    fun `launcher is never blocked`() {
        assertAllow(guard.evaluate(fg(home), focus(), emptyList(), emptyMap(), now))
    }

    @Test
    fun `system ui is never blocked`() {
        assertAllow(
            guard.evaluate(fg("com.android.systemui"), focus(lockedIn = true), emptyList(), emptyMap(), now)
        )
    }

    @Test
    fun `settings is never blocked`() {
        assertAllow(guard.evaluate(fg("com.android.settings"), focus(), emptyList(), emptyMap(), now))
    }

    @Test
    fun `oem dialer is never blocked during a locked session`() {
        assertAllow(
            guard.evaluate(
                fg("com.samsung.android.dialer"),
                focus(lockedIn = true),
                emptyList(),
                emptyMap(),
                now,
            )
        )
    }

    @Test
    fun `oem clock is never blocked during a locked session`() {
        assertAllow(
            guard.evaluate(
                fg("com.google.android.deskclock"),
                focus(lockedIn = true),
                emptyList(),
                emptyMap(),
                now,
            )
        )
    }

    @Test
    fun `unknown app with no budget is allowed`() {
        assertAllow(guard.evaluate(fg("com.example.notes"), focus(running = false), emptyList(), emptyMap(), now))
    }

    @Test
    fun `usage over the limit blocks`() {
        val verdict = guard.evaluate(
            fg("com.google.android.youtube"),
            focus(running = false),
            listOf(budget("com.google.android.youtube", limitMinutes = 30)),
            mapOf("com.google.android.youtube" to 31 * 60_000L),
            now,
        )
        assertTrue(verdict is Verdict.Block)
        verdict as Verdict.Block
        assertEquals(BlockReason.LIMIT, verdict.reason)
        assertEquals(31 * 60_000L, verdict.usedMs)
        assertEquals(30 * 60_000L, verdict.limitMs)
    }

    @Test
    fun `usage under the limit is allowed`() {
        assertAllow(
            guard.evaluate(
                fg("com.google.android.youtube"),
                focus(running = false),
                listOf(budget("com.google.android.youtube")),
                mapOf("com.google.android.youtube" to 29 * 60_000L),
                now,
            )
        )
    }

    @Test
    fun `snooze suppresses the limit`() {
        assertAllow(
            guard.evaluate(
                fg("com.instagram.android"),
                focus(running = false),
                listOf(budget("com.instagram.android", snoozeUntil = now + 60_000L)),
                mapOf("com.instagram.android" to 90 * 60_000L),
                now,
            )
        )
    }

    @Test
    fun `disabled budget is ignored`() {
        assertAllow(
            guard.evaluate(
                fg("com.instagram.android"),
                focus(running = false),
                listOf(budget("com.instagram.android", enabled = false)),
                mapOf("com.instagram.android" to 90 * 60_000L),
                now,
            )
        )
    }

    @Test
    fun `locked in focus blocks an otherwise harmless app`() {
        val verdict = guard.evaluate(
            fg("com.example.calculator"),
            focus(lockedIn = true),
            emptyList(),
            emptyMap(),
            now,
        )
        assertTrue(verdict is Verdict.Block)
        assertEquals(BlockReason.FOCUS, (verdict as Verdict.Block).reason)
    }

    @Test
    fun `normal focus blocks a distracting app`() {
        val verdict = guard.evaluate(
            fg("com.google.android.youtube"),
            focus(lockedIn = false),
            emptyList(),
            emptyMap(),
            now,
        )
        assertTrue(verdict is Verdict.Block)
        assertEquals(BlockReason.FOCUS, (verdict as Verdict.Block).reason)
    }

    @Test
    fun `normal focus allows a harmless app`() {
        assertAllow(
            guard.evaluate(fg("com.example.calculator"), focus(lockedIn = false), emptyList(), emptyMap(), now)
        )
    }

    @Test
    fun `paused focus does not block`() {
        assertAllow(
            guard.evaluate(
                fg("com.google.android.youtube"),
                focus(paused = true, lockedIn = true),
                emptyList(),
                emptyMap(),
                now,
            )
        )
    }

    @Test
    fun `focus block reports elapsed time`() {
        val verdict = guard.evaluate(
            fg("com.google.android.youtube"),
            focus(lockedIn = true, elapsedMinutes = 7),
            emptyList(),
            emptyMap(),
            now,
        ) as Verdict.Block
        assertEquals(7 * 60_000L, verdict.usedMs)
        assertEquals(25 * 60_000L, verdict.limitMs)
    }

    @Test
    fun `strict limit ignores a snooze`() {
        val verdict = guard.evaluate(
            fg("com.instagram.android"),
            focus(running = false),
            listOf(
                budget(
                    "com.instagram.android",
                    snoozeUntil = now + 3_600_000L,
                    strictUntil = now + 3_600_000L,
                )
            ),
            mapOf("com.instagram.android" to 31 * 60_000L),
            now,
        ) as Verdict.Block
        assertEquals(BlockReason.LIMIT, verdict.reason)
        assertTrue(verdict.strict)
    }

    @Test
    fun `strict limit allows use under the limit`() {
        assertAllow(
            guard.evaluate(
                fg("com.instagram.android"),
                focus(running = false),
                listOf(
                    budget(
                        "com.instagram.android",
                        snoozeUntil = now + 3_600_000L,
                        strictUntil = now + 3_600_000L,
                    )
                ),
                mapOf("com.instagram.android" to 5 * 60_000L),
                now,
            )
        )
    }

    @Test
    fun `expired strict limit falls back to snooze`() {
        assertAllow(
            guard.evaluate(
                fg("com.instagram.android"),
                focus(running = false),
                listOf(
                    budget(
                        "com.instagram.android",
                        snoozeUntil = now + 3_600_000L,
                        strictUntil = now - 1L,
                    )
                ),
                mapOf("com.instagram.android" to 90 * 60_000L),
                now,
            )
        )
    }

    @Test
    fun `study package reaches the content layer during focus`() {
        assertAllow(
            guard.evaluate(
                fg("com.android.chrome"),
                focus(lockedIn = true),
                emptyList(),
                emptyMap(),
                now,
                studyPackages = setOf("com.android.chrome"),
            )
        )
    }

    @Test
    fun `browser without study rules stays blocked in locked focus`() {
        val verdict = guard.evaluate(
            fg("com.android.chrome"),
            focus(lockedIn = true),
            emptyList(),
            emptyMap(),
            now,
        )
        assertTrue(verdict is Verdict.Block)
    }

    @Test
    fun `allowed app is allowed during locked focus`() {
        assertAllow(
            guard.evaluate(
                fg("com.example.calculator"),
                focus(lockedIn = true, allowedApps = setOf("com.example.calculator")),
                emptyList(),
                emptyMap(),
                now,
            )
        )
    }

    @Test
    fun `allowed app does not bypass a daily limit outside focus`() {
        val verdict = guard.evaluate(
            fg("com.instagram.android"),
            focus(running = false, allowedApps = setOf("com.instagram.android")),
            listOf(budget("com.instagram.android")),
            mapOf("com.instagram.android" to 31 * 60_000L),
            now,
        )
        assertTrue(verdict is Verdict.Block)
        assertEquals(BlockReason.LIMIT, (verdict as Verdict.Block).reason)
    }
}
