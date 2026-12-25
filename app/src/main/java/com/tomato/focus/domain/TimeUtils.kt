package com.tomato.focus.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

fun dayKeyOf(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate().toString()

fun dayKeyOf(date: LocalDate): String = date.toString()

fun startOfDayMillis(date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Long =
    date.atStartOfDay(zone).toInstant().toEpochMilli()

fun endOfDayMillis(date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Long =
    date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L

fun startOfWeek(date: LocalDate): LocalDate =
    date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

fun formatClock(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0)
    val hours = safe / 3600
    val minutes = (safe % 3600) / 60
    val secs = safe % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, secs)
    } else {
        "%02d:%02d".format(minutes, secs)
    }
}

fun formatDuration(seconds: Long): String {
    if (seconds <= 0) return "0 分钟"
    if (seconds < 60) return "不到 1 分钟"
    val totalMinutes = seconds / 60
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0 && minutes > 0 -> "$hours 小时 $minutes 分钟"
        hours > 0 -> "$hours 小时"
        else -> "$minutes 分钟"
    }
}

fun formatExactDuration(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0)
    val hours = safe / 3600
    val minutes = (safe % 3600) / 60
    val secs = safe % 60
    return buildList {
        if (hours > 0) add("$hours 小时")
        if (minutes > 0) add("$minutes 分钟")
        if (secs > 0 || isEmpty()) add("$secs 秒")
    }.joinToString(" ")
}

fun formatDurationValue(seconds: Long): Pair<String, String> {
    val totalMinutes = (seconds.coerceAtLeast(0) + 30) / 60
    if (seconds > 0 && totalMinutes == 0L) return "<1" to "分钟"
    return if (totalMinutes >= 60) {
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        "%.1f".format(h + m / 60.0).trimEnd('0').trimEnd('.') to "小时"
    } else {
        totalMinutes.toString() to "分钟"
    }
}

fun formatChartDuration(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0)
    if (safe == 0L) return "0"
    if (safe < 30L) return "<1m"
    val totalMinutes = (safe + 30) / 60
    if (totalMinutes < 60) return "${totalMinutes}m"
    val tenths = (safe * 10 + 1800) / 3600
    val hours = tenths / 10
    val decimal = tenths % 10
    return if (decimal == 0L) "${hours}h" else "$hours.${decimal}h"
}
