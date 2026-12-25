package com.tomato.focus.domain

import java.time.LocalDate
import java.time.YearMonth

enum class ManualPeriod {
    MONTH,
    DAY,
}

fun manualDayKey(period: ManualPeriod, month: YearMonth, date: LocalDate?): String = when (period) {
    ManualPeriod.MONTH -> month.toString()
    ManualPeriod.DAY -> requireNotNull(date).toString()
}

fun manualPeriodLabel(dayKey: String): String {
    if (dayKey.length == 7) {
        val month = runCatching { YearMonth.parse(dayKey) }.getOrNull() ?: return dayKey
        return "${month.year}年${month.monthValue}月 · 仅记到月"
    }
    val date = runCatching { LocalDate.parse(dayKey) }.getOrNull() ?: return dayKey
    return "${date.year}年${date.monthValue}月${date.dayOfMonth}日"
}
