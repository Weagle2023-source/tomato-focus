package com.tomato.focus.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StatisticsTest {
    private fun session(
        id: Long,
        taskId: Long?,
        title: String,
        color: Int,
        seconds: Int,
        dayKey: String,
    ) = FocusSession(
        id = id,
        taskId = taskId,
        taskTitle = title,
        colorIndex = color,
        mode = if (taskId == null) TimerMode.STOPWATCH else TimerMode.COUNTDOWN,
        startedAt = 0L,
        endedAt = seconds * 1000L,
        seconds = seconds,
        dayKey = dayKey,
        isManual = taskId == null,
    )

    @Test
    fun dayRangeContainsOnlyAnchorDate() {
        val date = LocalDate.of(2026, 12, 24)
        assertEquals(DateRange(date, date), dateRange(StatsPeriod.DAY, date, null, null))
    }

    @Test
    fun weekRunsMondayThroughSundayAcrossYearBoundary() {
        val thursday = LocalDate.of(2027, 1, 1)
        val range = dateRange(StatsPeriod.WEEK, thursday, null, null)

        assertEquals(LocalDate.of(2026, 12, 28), range.start)
        assertEquals(LocalDate.of(2027, 1, 3), range.endInclusive)
        assertEquals(7, range.dayCount)
    }

    @Test
    fun monthAndLeapYearRangesUseCalendarLength() {
        val leapDay = LocalDate.of(2028, 2, 29)
        val february = dateRange(StatsPeriod.MONTH, leapDay, null, null)
        assertEquals(LocalDate.of(2028, 2, 1), february.start)
        assertEquals(LocalDate.of(2028, 2, 29), february.endInclusive)

        val year = dateRange(StatsPeriod.YEAR, leapDay, null, null)
        assertEquals(LocalDate.of(2028, 1, 1), year.start)
        assertEquals(LocalDate.of(2028, 12, 31), year.endInclusive)
        assertEquals(366, year.dayCount)
    }

    @Test
    fun customRangeNormalizesReversedDates() {
        val range = dateRange(
            StatsPeriod.CUSTOM,
            LocalDate.of(2026, 12, 24),
            LocalDate.of(2026, 12, 31),
            LocalDate.of(2026, 12, 1),
        )
        assertEquals(LocalDate.of(2026, 12, 1), range.start)
        assertEquals(LocalDate.of(2026, 12, 31), range.endInclusive)
        assertEquals(31, range.dayCount)
    }

    @Test
    fun summaryFiltersByInclusiveDayAndSumsGroups() {
        val sessions = listOf(
            session(1, 10L, "数学", 0, 1_500, "2026-12-24"),
            session(2, 10L, "数学", 0, 900, "2026-12-23"),
            session(3, 11L, "英语", 1, 600, "2026-12-24"),
            session(4, null, "阅读", 2, 300, "2026-12-24"),
            session(5, null, "阅读", 2, 600, "2026-12-24"),
            session(6, 12L, "编程", 3, 2_400, "2026-12-25"),
            session(7, 13L, "零秒", 4, 0, "2026-12-24"),
        )
        val range = DateRange(LocalDate.of(2026, 12, 23), LocalDate.of(2026, 12, 24))

        val summary = summarizeSessions(sessions, range)

        assertEquals(3_900L, summary.totalSeconds)
        assertEquals(5, summary.sessionsCount)
        assertEquals(2, summary.activeDays)
        assertEquals(listOf("数学", "阅读", "英语"), summary.slices.map { it.title })
        assertEquals(listOf(2_400L, 900L, 600L), summary.slices.map { it.seconds })
        assertEquals(summary.totalSeconds, summary.slices.sumOf { it.seconds })
    }

    @Test
    fun emptySummaryIsSafe() {
        val range = DateRange(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31))
        val summary = summarizeSessions(emptyList(), range)

        assertEquals(0L, summary.totalSeconds)
        assertEquals(0, summary.sessionsCount)
        assertEquals(0, summary.activeDays)
        assertTrue(summary.slices.isEmpty())
    }

    @Test
    fun manualRecordsWithSameTitleShareSliceButDifferentTitlesStaySeparate() {
        val range = DateRange(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31))
        val sessions = listOf(
            session(1, null, "英语阅读", 3, 1_200, "2026-12-01"),
            session(2, null, "英语阅读", 3, 1_800, "2026-12-02"),
            session(3, null, "英语听力", 4, 900, "2026-12-03"),
        )

        val summary = summarizeSessions(sessions, range)

        assertEquals(3_900L, summary.totalSeconds)
        assertEquals(2, summary.slices.size)
        assertEquals(3_000L, summary.slices.first { it.title == "英语阅读" }.seconds)
        assertEquals(900L, summary.slices.first { it.title == "英语听力" }.seconds)
    }
}
