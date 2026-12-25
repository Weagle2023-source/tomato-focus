package com.tomato.focus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerLogicTest {
    private val base = 1_800_000_000_000L

    private fun task(mode: TimerMode, minutes: Int = 25) = FocusTask(
        id = 7L,
        title = "背单词",
        colorIndex = 2,
        estimatedMinutes = minutes,
        createdAt = base,
        completedAt = null,
        timerMode = mode,
    )

    @Test
    fun countdownUsesWallClockWhileRunning() {
        val timer = newActiveTimer(task(TimerMode.COUNTDOWN), TimerMode.COUNTDOWN, base)

        assertEquals(1_500, timer.targetSeconds)
        assertEquals(1_500L, timer.displaySeconds(base + 400L))
        assertEquals(1_200L, timer.displaySeconds(base + 300_900L))
        assertEquals(0L, timer.displaySeconds(base + 2_000_000L))
        assertEquals(1f, timer.progress(base + 2_000_000L))
        assertFalse(timer.isCountdownFinished(base + 1_499_999L))
        assertTrue(timer.isCountdownFinished(base + 1_500_000L))
    }

    @Test
    fun stopwatchIsOpenEndedAndNeverFinishesByItself() {
        val timer = newActiveTimer(task(TimerMode.STOPWATCH, 5), TimerMode.STOPWATCH, base)

        assertEquals(0, timer.targetSeconds)
        assertEquals(0L, timer.displaySeconds(base + 999L))
        assertEquals(7_201L, timer.displaySeconds(base + 7_201_900L))
        assertFalse(timer.isCountdownFinished(base + 100_000_000L))
    }

    @Test
    fun pauseFreezesProgressAndResumeContinuesFromThere() {
        val running = newActiveTimer(task(TimerMode.STOPWATCH, 5), TimerMode.STOPWATCH, base)
        val paused = pauseTimer(running, base + 10_900L)

        assertFalse(paused.isRunning)
        assertEquals(10, paused.accumulatedSeconds)
        assertEquals(0L, paused.anchorAt)
        assertEquals(10L, paused.elapsedSeconds(base + 100_000L))
        assertEquals(listOf(FocusSegment(base, base + 10_000L)), paused.segments)

        val anotherPause = pauseTimer(paused, base + 200_000L)
        assertEquals(paused, anotherPause)

        val resumed = resumeTimer(paused, base + 300_000L)
        assertTrue(resumed.isRunning)
        assertEquals(base + 300_000L, resumed.anchorAt)
        assertEquals(14L, resumed.elapsedSeconds(base + 304_900L))
        assertEquals(resumed, resumeTimer(resumed, base + 500_000L))
        val completed = completedTimer(resumed, base + 304_900L)
        assertEquals(14, completed.seconds)
        assertEquals(
            listOf(
                FocusSegment(base, base + 10_000L),
                FocusSegment(base + 300_000L, base + 304_000L),
            ),
            completed.segments,
        )
    }

    @Test
    fun pausedCountdownCanStillBeFinishedEarly() {
        val running = newActiveTimer(task(TimerMode.COUNTDOWN), TimerMode.COUNTDOWN, base)
        val paused = pauseTimer(running, base + 61_500L)
        val completed = completedTimer(paused, base + 500_000L)

        assertEquals(61, completed.seconds)
        assertEquals(base + 500_000L, completed.endedAt)
        assertFalse(paused.isCountdownFinished(base + 500_000L))
    }

    @Test
    fun countdownCompletionCapsDurationAndRecordsActualEndTime() {
        val running = newActiveTimer(task(TimerMode.COUNTDOWN), TimerMode.COUNTDOWN, base)
        val completed = completedTimer(running, base + 9_999_000L)

        assertEquals(1_500, completed.seconds)
        assertEquals(base + 1_500_000L, completed.endedAt)
        assertEquals(listOf(FocusSegment(base, base + 1_500_000L)), completed.segments)
    }

    @Test
    fun countdownCompletionAfterPauseAndResumeKeepsExactTarget() {
        val running = newActiveTimer(task(TimerMode.COUNTDOWN), TimerMode.COUNTDOWN, base)
        val paused = pauseTimer(running, base + 100_900L)
        val resumed = resumeTimer(paused, base + 500_000L)
        val completed = completedTimer(resumed, base + 1_900_000L)

        assertEquals(1_500, completed.seconds)
        assertEquals(base + 500_000L + 1_400_000L, completed.endedAt)
        assertEquals(
            listOf(
                FocusSegment(base, base + 100_000L),
                FocusSegment(base + 500_000L, base + 1_900_000L),
            ),
            completed.segments,
        )
    }

    @Test
    fun stopwatchCompletionRecordsRealElapsedTime() {
        val running = newActiveTimer(task(TimerMode.STOPWATCH, 5), TimerMode.STOPWATCH, base)
        val completed = completedTimer(running, base + 98_765L)

        assertEquals(98, completed.seconds)
        assertEquals(base + 98_765L, completed.endedAt)
    }

    @Test
    fun clockFormattingSwitchesToHoursOnlyWhenNeeded() {
        assertEquals("00:00", formatClock(0))
        assertEquals("59:59", formatClock(3_599))
        assertEquals("1:00:00", formatClock(3_600))
        assertEquals("02:05", formatClock(125))
        assertEquals("00:00", formatClock(-10))
    }
}
