package com.tomato.focus.domain

import java.time.LocalDate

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

private data class SliceKey(val taskId: Long?, val manualTitle: String?, val colorIndex: Int)

fun summarizeSessions(sessions: List<FocusSession>, range: DateRange): StatsSummary {
    val inRange = sessions.filter {
        it.seconds > 0 && it.dayKey >= range.startKey && it.dayKey <= range.endKey
    }
    val byKey = LinkedHashMap<SliceKey, Pair<String, Long>>()
    for (session in inRange) {
        val sliceKey = SliceKey(session.taskId, if (session.taskId == null) session.taskTitle else null, session.colorIndex)
        val previous = byKey[sliceKey]?.second ?: 0L
        byKey[sliceKey] = session.taskTitle to (previous + session.seconds.toLong())
    }
    val slices = byKey.map { (key, value) ->
        TaskSlice(
            key = "${key.taskId ?: "manual"}:${key.manualTitle.orEmpty()}:${key.colorIndex}",
            title = value.first,
            colorIndex = key.colorIndex,
            seconds = value.second,
        )
    }.sortedWith(compareByDescending<TaskSlice> { it.seconds }.thenBy { it.title })
    return StatsSummary(
        totalSeconds = inRange.sumOf { it.seconds.toLong() },
        sessionsCount = inRange.size,
        activeDays = inRange.map { it.dayKey }.distinct().size,
        slices = slices,
    )
}
