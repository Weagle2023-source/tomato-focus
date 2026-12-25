package com.tomato.focus.domain

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class StatsPeriod(val label: String) {
    DAY("日"),
    WEEK("周"),
    MONTH("月"),
    YEAR("年"),
    CUSTOM("自定义"),
}

data class DateRange(val start: LocalDate, val endInclusive: LocalDate) {
    val startKey: String get() = start.toString()
    val endKey: String get() = endInclusive.toString()
    val dayCount: Long get() = endInclusive.toEpochDay() - start.toEpochDay() + 1
}

fun dateRange(period: StatsPeriod, anchor: LocalDate, customStart: LocalDate?, customEnd: LocalDate?): DateRange =
    when (period) {
        StatsPeriod.DAY -> DateRange(anchor, anchor)
        StatsPeriod.WEEK -> {
            val start = startOfWeek(anchor)
            DateRange(start, start.plusDays(6))
        }
        StatsPeriod.MONTH -> DateRange(anchor.withDayOfMonth(1), anchor.withDayOfMonth(anchor.lengthOfMonth()))
        StatsPeriod.YEAR -> DateRange(anchor.withDayOfYear(1), anchor.withDayOfYear(anchor.lengthOfYear()))
        StatsPeriod.CUSTOM -> {
            val a = customStart ?: anchor
            val b = customEnd ?: anchor
            DateRange(minOf(a, b), maxOf(a, b))
        }
    }

data class TaskSlice(
    val key: String,
    val title: String,
    val colorIndex: Int,
    val seconds: Long,
)

data class StatsSummary(
    val totalSeconds: Long,
    val sessionsCount: Int,
    val activeDays: Int,
    val slices: List<TaskSlice>,
)

private data class SliceKey(val taskId: Long?, val manualTitle: String?)

private fun sessionMonth(dayKey: String): YearMonth? =
    if (dayKey.length == 7) {
        runCatching { YearMonth.parse(dayKey) }.getOrNull()
    } else {
        runCatching { YearMonth.from(LocalDate.parse(dayKey)) }.getOrNull()
    }

private fun belongsToRange(dayKey: String, range: DateRange): Boolean {
    if (dayKey.length == 7) {
        val month = runCatching { YearMonth.parse(dayKey) }.getOrNull() ?: return false
        return !month.atDay(1).isBefore(range.start) && !month.atEndOfMonth().isAfter(range.endInclusive)
    }
    return dayKey.length == 10 && dayKey >= range.startKey && dayKey <= range.endKey
}

fun summarizeSessions(sessions: List<FocusSession>, range: DateRange): StatsSummary {
    val inRange = sessions.filter {
        it.seconds > 0 && belongsToRange(it.dayKey, range)
    }
    val byKey = LinkedHashMap<SliceKey, Pair<String, Long>>()
    for (session in inRange) {
        val sliceKey = SliceKey(session.taskId, if (session.taskId == null) session.taskTitle else null)
        val previous = byKey[sliceKey]?.second ?: 0L
        byKey[sliceKey] = session.taskTitle to (previous + session.seconds.toLong())
    }
    val slices = byKey.map { (key, value) ->
        val colorIndex = inRange.firstOrNull { session ->
            session.taskId == key.taskId &&
                (key.taskId != null || session.taskTitle == key.manualTitle)
        }?.colorIndex ?: 0
        TaskSlice(
            key = if (key.taskId != null) "task:${key.taskId}" else "manual:${key.manualTitle.orEmpty()}",
            title = value.first,
            colorIndex = colorIndex,
            seconds = value.second,
        )
    }.sortedWith(compareByDescending<TaskSlice> { it.seconds }.thenBy { it.title })
    return StatsSummary(
        totalSeconds = inRange.sumOf { it.seconds.toLong() },
        sessionsCount = inRange.size,
        activeDays = inRange.filter { it.dayKey.length == 10 }.map { it.dayKey }.distinct().size,
        slices = slices,
    )
}

data class HourlyFocus(val hour: Int, val seconds: Long)

data class DailyFocus(
    val date: LocalDate,
    val seconds: Long,
)

data class MonthlyFocus(
    val month: Int,
    val seconds: Long,
)

fun hourlyFocusDistribution(
    sessions: List<FocusSession>,
    month: YearMonth,
    zone: ZoneId = ZoneId.systemDefault(),
): List<HourlyFocus> {
    val monthStart = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val monthEnd = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val millisByHour = LongArray(24)
    for (session in sessions) {
        if (session.isManual || session.seconds <= 0) continue
        val intervals = if (session.segments.isNotEmpty()) {
            session.segments
        } else {
            // v1 records did not store pause segments. Attribute their active duration from the original start.
            listOf(FocusSegment(session.startedAt, session.startedAt + session.seconds * 1000L))
        }
        for (segment in intervals) {
            var cursor = maxOf(segment.startedAt, monthStart)
            val end = minOf(segment.endedAt, monthEnd)
            while (cursor < end) {
                val local = Instant.ofEpochMilli(cursor).atZone(zone)
                val nextHour = local.truncatedTo(ChronoUnit.HOURS).plusHours(1).toInstant().toEpochMilli()
                val pieceEnd = minOf(end, nextHour)
                millisByHour[local.hour] += pieceEnd - cursor
                cursor = pieceEnd
            }
        }
    }
    return millisByHour.indices.mapNotNull { hour ->
        val seconds = millisByHour[hour] / 1000L
        if (seconds > 0) HourlyFocus(hour, seconds) else null
    }
}

fun dailyFocusInMonth(
    sessions: List<FocusSession>,
    month: YearMonth,
): List<DailyFocus> {
    val totals = LongArray(month.lengthOfMonth())
    for (session in sessions) {
        if (session.seconds <= 0) continue
        if (session.dayKey.length != 10) continue
        val date = runCatching { LocalDate.parse(session.dayKey) }.getOrNull() ?: continue
        if (YearMonth.from(date) == month) {
            totals[date.dayOfMonth - 1] += session.seconds.toLong()
        }
    }
    return totals.mapIndexed { index, seconds ->
        DailyFocus(month.atDay(index + 1), seconds)
    }
}

fun monthlyFocusInYear(
    sessions: List<FocusSession>,
    year: Int,
): List<MonthlyFocus> {
    val totals = LongArray(12)
    for (session in sessions) {
        if (session.seconds <= 0) continue
        val month = sessionMonth(session.dayKey) ?: continue
        if (month.year == year) totals[month.monthValue - 1] += session.seconds.toLong()
    }
    return totals.mapIndexed { index, seconds -> MonthlyFocus(index + 1, seconds) }
}

fun monthlyOnlyFocusInMonth(
    sessions: List<FocusSession>,
    month: YearMonth,
): Long = sessions.filter {
    it.seconds > 0 && it.dayKey.length == 7 && runCatching { YearMonth.parse(it.dayKey) }.getOrNull() == month
}.sumOf { it.seconds.toLong() }
