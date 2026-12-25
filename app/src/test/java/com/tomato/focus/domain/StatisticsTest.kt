package com.tomato.focus.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneOffset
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

    @Test
    fun manualRecordsWithTheSameTitleMergeEvenIfTheirStoredColorDiffers() {
        val range = DateRange(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31))
        val sessions = listOf(
            session(1, null, "阅读", 0, 1_200, "2026-12-01"),
            session(2, null, "阅读", 5, 1_800, "2026-12-02"),
        )

        val summary = summarizeSessions(sessions, range)

        assertEquals(1, summary.slices.size)
        assertEquals(3_000L, summary.slices.single().seconds)
    }

    private fun at(value: String): Long = LocalDateTime.parse(value).toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun timedSession(
        id: Long,
        seconds: Int,
        startedAt: Long,
        endedAt: Long,
        segments: List<FocusSegment> = emptyList(),
        manual: Boolean = false,
    ) = FocusSession(
        id = id,
        taskId = if (manual) null else 10L + id,
        taskTitle = if (manual) "补录" else "计时",
        colorIndex = 0,
        mode = TimerMode.COUNTDOWN,
        startedAt = startedAt,
        endedAt = endedAt,
        seconds = seconds,
        dayKey = "2026-12-01",
        isManual = manual,
        segments = segments,
    )

    @Test
    fun hourlyDistributionExcludesManualRecordsAndSplitsAcrossHours() {
        val month = YearMonth.of(2026, 12)
        val sessions = listOf(
            timedSession(
                id = 1,
                seconds = 1_500,
                startedAt = at("2026-12-01T10:50:00"),
                endedAt = at("2026-12-01T11:15:00"),
                segments = listOf(FocusSegment(at("2026-12-01T10:50:00"), at("2026-12-01T11:15:00"))),
            ),
            timedSession(
                id = 2,
                seconds = 7_200,
                startedAt = at("2026-12-01T12:00:00"),
                endedAt = at("2026-12-01T12:00:00"),
                manual = true,
            ),
        )

        val buckets = hourlyFocusDistribution(sessions, month, ZoneOffset.UTC)

        assertEquals(listOf(HourlyFocus(10, 600), HourlyFocus(11, 900)), buckets)
    }

    @Test
    fun hourlyDistributionUsesPauseSegmentsInsteadOfTheWallClockInterval() {
        val month = YearMonth.of(2026, 12)
        val session = timedSession(
            id = 1,
            seconds = 1_500,
            startedAt = at("2026-12-01T09:40:00"),
            endedAt = at("2026-12-01T10:40:00"),
            segments = listOf(
                FocusSegment(at("2026-12-01T09:40:00"), at("2026-12-01T09:50:00")),
                FocusSegment(at("2026-12-01T10:20:00"), at("2026-12-01T10:35:00")),
            ),
        )

        assertEquals(
            listOf(HourlyFocus(9, 600), HourlyFocus(10, 900)),
            hourlyFocusDistribution(listOf(session), month, ZoneOffset.UTC),
        )
    }

    @Test
    fun hourlyDistributionFallsBackForVersionOneSessionsWithoutSegments() {
        val month = YearMonth.of(2026, 12)
        val session = timedSession(
            id = 1,
            seconds = 1_800,
            startedAt = at("2026-12-02T08:45:00"),
            endedAt = at("2026-12-02T09:15:00"),
        )

        assertEquals(
            listOf(HourlyFocus(8, 900), HourlyFocus(9, 900)),
            hourlyFocusDistribution(listOf(session), month, ZoneOffset.UTC),
        )
    }

    @Test
    fun hourlyDistributionClipsAcrossMonthBoundaryAndOmitsUnusedHours() {
        val segment = FocusSegment(at("2026-11-30T23:50:00"), at("2026-12-01T00:10:00"))
        val session = timedSession(
            id = 1,
            seconds = 1_200,
            startedAt = at("2026-11-30T23:50:00"),
            endedAt = at("2026-12-01T00:10:00"),
            segments = listOf(segment),
        )

        assertEquals(
            listOf(HourlyFocus(0, 600)),
            hourlyFocusDistribution(listOf(session), YearMonth.of(2026, 12), ZoneOffset.UTC),
        )
        assertEquals(
            listOf(HourlyFocus(23, 600)),
            hourlyFocusDistribution(listOf(session), YearMonth.of(2026, 11), ZoneOffset.UTC),
        )
    }

    @Test
    fun hourlyDistributionIsEmptyWhenOnlyManualRecordsExist() {
        val session = timedSession(
            id = 1,
            seconds = 3_600,
            startedAt = at("2026-12-01T12:00:00"),
            endedAt = at("2026-12-01T12:00:00"),
            manual = true,
        )
        assertTrue(hourlyFocusDistribution(listOf(session), YearMonth.of(2026, 12), ZoneOffset.UTC).isEmpty())
    }

    @Test
    fun dailySeriesIncludesManualTimeAndZeroDaysForTheWholeMonth() {
        val month = YearMonth.of(2026, 12)
        val sessions = listOf(
            session(1, 10L, "数学", 0, 1_500, "2026-12-01"),
            session(2, null, "阅读", 1, 600, "2026-12-01"),
            session(3, 10L, "数学", 0, 900, "2026-12-03"),
            session(4, 10L, "数学", 0, 1_200, "2027-01-01"),
        )

        val days = dailyFocusInMonth(sessions, month)

        assertEquals(31, days.size)
        assertEquals(2_100L, days[0].seconds)
        assertEquals(0L, days[1].seconds)
        assertEquals(900L, days[2].seconds)
        assertEquals(0L, days[30].seconds)
    }

    @Test
    fun yearlySeriesSumsEachCalendarMonthAndIncludesManualTime() {
        val sessions = listOf(
            session(1, 10L, "数学", 0, 1_500, "2026-01-15"),
            session(2, null, "阅读", 1, 600, "2026-01-20"),
            session(3, 10L, "数学", 0, 900, "2026-12-03"),
            session(4, 10L, "数学", 0, 1_200, "2025-12-31"),
        )

        val months = monthlyFocusInYear(sessions, 2026)

        assertEquals(12, months.size)
        assertEquals(1, months.first().month)
        assertEquals(2_100L, months.first().seconds)
        assertEquals(900L, months.last().seconds)
        assertEquals(0L, months[5].seconds)
        assertEquals(3_000L, months.sumOf { it.seconds })
    }

    @Test
    fun monthOnlyRecordCountsInItsMonthAndYearButNotInDaysOrPartialWeeks() {
        val sessions = listOf(
            session(1, 10L, "数学", 0, 1_800, "2026-12-10"),
            session(2, null, "月度复盘", 1, 7_200, "2026-12"),
        )
        val december = YearMonth.of(2026, 12)

        assertEquals(1_800L, summarizeSessions(sessions, DateRange(LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 10))).totalSeconds)
        assertEquals(1_800L, summarizeSessions(sessions, dateRange(StatsPeriod.WEEK, LocalDate.of(2026, 12, 10), null, null)).totalSeconds)
        assertEquals(1_800L, summarizeSessions(sessions, DateRange(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 30))).totalSeconds)

        val monthSummary = summarizeSessions(sessions, dateRange(StatsPeriod.MONTH, LocalDate.of(2026, 12, 10), null, null))
        val yearSummary = summarizeSessions(sessions, dateRange(StatsPeriod.YEAR, LocalDate.of(2026, 12, 10), null, null))
        assertEquals(9_000L, monthSummary.totalSeconds)
        assertEquals(1, monthSummary.activeDays)
        assertEquals(7_200L, monthSummary.slices.first { it.title == "月度复盘" }.seconds)
        assertEquals(9_000L, yearSummary.totalSeconds)
        assertEquals(1, yearSummary.activeDays)
        val partialRange = summarizeSessions(sessions, DateRange(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 10)))
        assertEquals(1_800L, partialRange.totalSeconds)
        assertTrue(partialRange.slices.none { it.title == "月度复盘" })

        assertTrue(dailyFocusInMonth(sessions, december).all { it.seconds == 0L || it.date == LocalDate.of(2026, 12, 10) })
        assertEquals(7_200L, monthlyOnlyFocusInMonth(sessions, december))
        assertEquals(9_000L, monthlyFocusInYear(sessions, 2026).first { it.month == 12 }.seconds)
    }

    @Test
    fun manualRecordLocationAndLabelsDistinguishMonthFromDay() {
        val month = YearMonth.of(2026, 11)
        val day = LocalDate.of(2026, 11, 8)

        assertEquals("2026-11", manualDayKey(ManualPeriod.MONTH, month, day))
        assertEquals("2026-11-08", manualDayKey(ManualPeriod.DAY, month, day))
        assertEquals("2026年11月 · 仅记到月", manualPeriodLabel("2026-11"))
        assertEquals("2026年11月8日", manualPeriodLabel("2026-11-08"))
    }

    @Test
    fun malformedOrWrongYearMonthKeysNeverLeakIntoARange() {
        val sessions = listOf(
            session(1, null, "错误键", 0, 600, "2026-13"),
            session(2, null, "非本月", 0, 600, "2025-12"),
            session(3, null, "非日期", 0, 600, "2026-12-99"),
        )

        assertEquals(0L, summarizeSessions(sessions, dateRange(StatsPeriod.YEAR, LocalDate.of(2026, 6, 1), null, null)).totalSeconds)
        assertEquals(600L, summarizeSessions(sessions, DateRange(LocalDate.of(2025, 12, 1), LocalDate.of(2025, 12, 31))).totalSeconds)
        assertEquals(0L, monthlyOnlyFocusInMonth(sessions, YearMonth.of(2026, 12)))
    }

    @Test
    fun autoColorUsesUnusedPaletteEntriesFirstThenLeastUsedEntry() {
        assertEquals(0, pickAutoColorIndex(emptyList(), paletteSize = 8))
        assertEquals(3, pickAutoColorIndex(listOf(0, 1, 2), paletteSize = 8))
        assertEquals(0, pickAutoColorIndex(listOf(0, 1, 2, 3, 4, 5, 6, 7, 2), paletteSize = 8))
        assertEquals(0, pickAutoColorIndex(listOf(0, 1, 2, 3, 4, 5, 6, 7), paletteSize = 8))
        assertEquals(1, pickAutoColorIndex(listOf(-1, 0, 99), paletteSize = 8))
    }

    @Test
    fun chartDurationFormattingIsCompactAndStable() {
        assertEquals("0", formatChartDuration(0))
        assertEquals("<1m", formatChartDuration(10))
        assertEquals("25m", formatChartDuration(1_500))
        assertEquals("1h", formatChartDuration(3_600))
        assertEquals("1.5h", formatChartDuration(5_400))
        assertEquals("2.1h", formatChartDuration(7_560))
    }
}
