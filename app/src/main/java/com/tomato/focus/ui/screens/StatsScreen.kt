package com.tomato.focus.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tomato.focus.domain.DateRange
import com.tomato.focus.domain.FocusSession
import com.tomato.focus.domain.FocusTask
import com.tomato.focus.domain.ManualPeriod
import com.tomato.focus.domain.StatsPeriod
import com.tomato.focus.domain.StatsSummary
import com.tomato.focus.domain.dailyFocusInMonth
import com.tomato.focus.domain.dateRange
import com.tomato.focus.domain.formatDuration
import com.tomato.focus.domain.formatDurationValue
import com.tomato.focus.domain.hourlyFocusDistribution
import com.tomato.focus.domain.monthlyFocusInYear
import com.tomato.focus.domain.monthlyOnlyFocusInMonth
import com.tomato.focus.domain.manualPeriodLabel
import com.tomato.focus.domain.summarizeSessions
import com.tomato.focus.ui.components.DonutChart
import com.tomato.focus.ui.components.HourlyBarChart
import com.tomato.focus.ui.components.MonthlyDailyFocusChart
import com.tomato.focus.ui.components.YearlyFocusChart
import com.tomato.focus.ui.theme.CardWhite
import com.tomato.focus.ui.theme.Coral
import com.tomato.focus.ui.theme.HairLine
import com.tomato.focus.ui.theme.Ink
import com.tomato.focus.ui.theme.MutedInk
import com.tomato.focus.ui.theme.SoftCoral
import com.tomato.focus.ui.theme.WarmBackground
import com.tomato.focus.ui.theme.paletteColors
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    sessions: List<FocusSession>,
    tasks: List<FocusTask>,
    now: Long,
    onAddManual: (Int, Long?, String, ManualPeriod, YearMonth, LocalDate?) -> Unit,
    onRemoveManual: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = remember(now / 60_000L) { LocalDate.now() }
    var periodName by rememberSaveable { mutableStateOf(StatsPeriod.DAY.name) }
    var anchorKey by rememberSaveable { mutableStateOf(today.toString()) }
    var customStartKey by rememberSaveable { mutableStateOf(today.withDayOfMonth(1).toString()) }
    var customEndKey by rememberSaveable { mutableStateOf(today.toString()) }
    var showManualSheet by rememberSaveable { mutableStateOf(false) }
    var pickingCustomStart by rememberSaveable { mutableStateOf(false) }
    var pickingCustomEnd by rememberSaveable { mutableStateOf(false) }
    val latestMonth = remember(today) { YearMonth.from(today) }
    var insightMonthKey by rememberSaveable { mutableStateOf(latestMonth.toString()) }
    val insightMonth = remember(insightMonthKey) {
        runCatching { YearMonth.parse(insightMonthKey) }.getOrNull() ?: latestMonth
    }
    var annualYear by rememberSaveable { mutableIntStateOf(today.year) }
    val hourlyBuckets = remember(sessions, insightMonth) { hourlyFocusDistribution(sessions, insightMonth) }
    val dailyBuckets = remember(sessions, insightMonth) { dailyFocusInMonth(sessions, insightMonth) }
    val monthlyOnlySeconds = remember(sessions, insightMonth) { monthlyOnlyFocusInMonth(sessions, insightMonth) }
    val yearlyBuckets = remember(sessions, annualYear) { monthlyFocusInYear(sessions, annualYear) }

    val period = StatsPeriod.valueOf(periodName)
    val anchor = remember(anchorKey) { runCatching { LocalDate.parse(anchorKey) }.getOrDefault(today) }
    val customStart = remember(customStartKey) { runCatching { LocalDate.parse(customStartKey) }.getOrNull() ?: today }
    val customEnd = remember(customEndKey) { runCatching { LocalDate.parse(customEndKey) }.getOrNull() ?: today }
    val range = remember(period, anchorKey, customStartKey, customEndKey) {
        dateRange(period, anchor, customStart, customEnd)
    }
    val summary = remember(sessions, range.startKey, range.endKey) { summarizeSessions(sessions, range) }
    val canGoNext = period != StatsPeriod.CUSTOM && range.endInclusive < today

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 30.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("统计", style = MaterialTheme.typography.headlineLarge, color = Ink)
                Spacer(modifier = Modifier.height(4.dp))
                Text("看看时间都花在了哪里", style = MaterialTheme.typography.bodyMedium, color = MutedInk)
            }
            Surface(
                onClick = { showManualSheet = true },
                shape = RoundedCornerShape(50),
                color = Coral,
                contentColor = Color.White,
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 15.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("补录时间", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Spacer(modifier = Modifier.height(22.dp))

        PeriodSelector(
            selected = period,
            onSelect = {
                periodName = it.name
                anchorKey = today.toString()
            },
        )
        Spacer(modifier = Modifier.height(14.dp))

        if (period == StatsPeriod.CUSTOM) {
            Text(
                "自定义时间段",
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium,
                color = Ink,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DateFieldButton(
                    label = "开始日期",
                    date = customStart,
                    modifier = Modifier.weight(1f),
                    onClick = { pickingCustomStart = true },
                )
                Text("至", style = MaterialTheme.typography.bodyMedium, color = MutedInk)
                DateFieldButton(
                    label = "结束日期",
                    date = customEnd,
                    modifier = Modifier.weight(1f),
                    onClick = { pickingCustomEnd = true },
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { anchorKey = shiftAnchor(period, anchor, -1).toString() },
                ) {
                    Icon(Icons.Rounded.KeyboardArrowLeft, contentDescription = "上一个时间段", tint = Ink)
                }
                Text(
                    text = rangeTitle(period, range, today),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink,
                )
                IconButton(
                    onClick = { anchorKey = shiftAnchor(period, anchor, 1).toString() },
                    enabled = canGoNext,
                ) {
                    Icon(
                        Icons.Rounded.KeyboardArrowRight,
                        contentDescription = "下一个时间段",
                        tint = if (canGoNext) Ink else HairLine,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))

        StatsOverviewCard(summary = summary, period = period, onAddManual = { showManualSheet = true })

        if (summary.slices.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            SliceLegendCard(summary = summary)
        }
        Spacer(modifier = Modifier.height(26.dp))
        Text("月度专注", style = MaterialTheme.typography.titleLarge, color = Ink)
        Spacer(modifier = Modifier.height(3.dp))
        Text("查看某一月的专注时段与每天的变化", style = MaterialTheme.typography.bodyMedium, color = MutedInk)
        Spacer(modifier = Modifier.height(10.dp))
        MonthNavigator(
            month = insightMonth,
            canGoNext = insightMonth < latestMonth,
            onPrevious = { insightMonthKey = insightMonth.minusMonths(1).toString() },
            onNext = { insightMonthKey = insightMonth.plusMonths(1).toString() },
        )
        Spacer(modifier = Modifier.height(12.dp))
        InsightCard(
            title = "月度专注时段分布",
            subtitle = "按一天中的小时汇总 · 仅统计正常计时，不含补录",
        ) {
            if (hourlyBuckets.isEmpty()) {
                EmptyInsightState("这个月还没有正常计时记录", "补录时间不会出现在时段分布里")
            } else {
                HourlyBarChart(buckets = hourlyBuckets)
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        InsightCard(
            title = "月度专注统计",
            subtitle = "按天汇总 · 包含正常计时与精确到天的补录",
        ) {
            MonthlyDailyFocusChart(days = dailyBuckets, month = insightMonth)
            if (monthlyOnlySeconds > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = SoftCoral.copy(alpha = 0.65f),
                ) {
                    Text(
                        "另有按月补录 ${formatDuration(monthlyOnlySeconds)}，不摊到任何一天；已计入该月总时长与年度汇总。",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedInk,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(26.dp))
        Text("年度专注", style = MaterialTheme.typography.titleLarge, color = Ink)
        Spacer(modifier = Modifier.height(3.dp))
        Text("按月份回顾一整年的专注投入", style = MaterialTheme.typography.bodyMedium, color = MutedInk)
        Spacer(modifier = Modifier.height(10.dp))
        YearNavigator(
            year = annualYear,
            canGoNext = annualYear < today.year,
            onPrevious = { annualYear -= 1 },
            onNext = { annualYear += 1 },
        )
        Spacer(modifier = Modifier.height(12.dp))
        InsightCard(
            title = "年度专注统计",
            subtitle = "每个月专注总时长 · 包含正常计时与补录",
        ) {
            YearlyFocusChart(points = yearlyBuckets)
        }
        Spacer(modifier = Modifier.height(12.dp))
    }

    if (showManualSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showManualSheet = false },
            sheetState = sheetState,
            containerColor = WarmBackground,
            shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(top = 12.dp, bottom = 4.dp)
                        .size(width = 42.dp, height = 5.dp)
                        .background(HairLine, CircleShape),
                )
            },
        ) {
            AddManualSheet(
                tasks = tasks.filter { it.isActive },
                sessions = sessions,
                today = today,
                onDismiss = { showManualSheet = false },
                onRemoveManual = onRemoveManual,
                onSave = { duration, taskId, customTitle, period, month, date ->
                    onAddManual(duration, taskId, customTitle, period, month, date)
                    showManualSheet = false
                },
            )
        }
    }

    if (pickingCustomStart) {
        AppDatePickerDialog(
            initial = customStart,
            onDismiss = { pickingCustomStart = false },
            onPick = { picked ->
                customStartKey = picked.toString()
                pickingCustomStart = false
            },
        )
    }
    if (pickingCustomEnd) {
        AppDatePickerDialog(
            initial = customEnd,
            onDismiss = { pickingCustomEnd = false },
            onPick = { picked ->
                customEndKey = picked.toString()
                pickingCustomEnd = false
            },
        )
    }
}

@Composable
private fun PeriodSelector(selected: StatsPeriod, onSelect: (StatsPeriod) -> Unit) {
    Surface(
        shape = RoundedCornerShape(17.dp),
        color = Color(0xFFF5EAE5),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatsPeriod.entries.forEach { period ->
                val isSelected = period == selected
                Surface(
                    onClick = { onSelect(period) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(13.dp),
                    color = if (isSelected) CardWhite else Color.Transparent,
                    shadowElevation = if (isSelected) 1.dp else 0.dp,
                ) {
                    Text(
                        text = period.label,
                        modifier = Modifier.padding(vertical = 10.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) Coral else MutedInk,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun DateFieldButton(label: String, date: LocalDate, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(15.dp),
        color = CardWhite,
        border = BorderStroke(1.dp, HairLine),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.DateRange, contentDescription = label, tint = Coral, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "${date.year}.${date.monthValue}.${date.dayOfMonth}",
                style = MaterialTheme.typography.labelMedium,
                color = Ink,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun StatsOverviewCard(summary: StatsSummary, period: StatsPeriod, onAddManual: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = CardWhite,
        border = BorderStroke(1.dp, HairLine),
        shadowElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("专注总时长", style = MaterialTheme.typography.labelLarge, color = MutedInk)
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = formatDuration(summary.totalSeconds),
                        style = MaterialTheme.typography.titleLarge,
                        color = Ink,
                    )
                }
                Surface(shape = RoundedCornerShape(50), color = SoftCoral) {
                    Text(
                        text = when (period) {
                            StatsPeriod.DAY -> "按天"
                            StatsPeriod.WEEK -> "按周"
                            StatsPeriod.MONTH -> "按月"
                            StatsPeriod.YEAR -> "按年"
                            StatsPeriod.CUSTOM -> "自定义"
                        },
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = Coral,
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            DonutChart(
                slices = summary.slices,
                totalSeconds = summary.totalSeconds,
                modifier = Modifier.size(232.dp),
                thickness = 27.dp,
                centerContent = {
                    if (summary.totalSeconds > 0) {
                        val value = formatDurationValue(summary.totalSeconds)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                value.first,
                                style = MaterialTheme.typography.headlineLarge,
                                color = Ink,
                                maxLines = 1,
                            )
                            Text(value.second, style = MaterialTheme.typography.bodyMedium, color = MutedInk)
                        }
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("0", style = MaterialTheme.typography.headlineLarge, color = Ink)
                            Text("分钟", style = MaterialTheme.typography.bodyMedium, color = MutedInk)
                        }
                    }
                },
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (summary.totalSeconds > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SummaryDot()
                    Text(
                        "共 ${summary.sessionsCount} 次专注",
                        modifier = Modifier.padding(start = 6.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedInk,
                    )
                    Text("  ·  ", style = MaterialTheme.typography.bodyMedium, color = HairLine)
                    SummaryDot()
                    Text(
                        "${summary.activeDays} 天有记录",
                        modifier = Modifier.padding(start = 6.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedInk,
                    )
                }
            } else {
                Text(
                    "这个时间段还没有专注记录",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedInk,
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onAddManual,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, Coral.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Coral),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 9.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("补录学习时间", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun SummaryDot() {
    Box(modifier = Modifier.size(6.dp).background(Coral.copy(alpha = 0.55f), CircleShape))
}

@Composable
private fun SliceLegendCard(summary: StatsSummary) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = CardWhite,
        border = BorderStroke(1.dp, HairLine),
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 17.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "任务用时",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink,
                )
                Text(
                    "${summary.slices.size} 项",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedInk,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            summary.slices.forEachIndexed { index, slice ->
                if (index > 0) HorizontalDivider(color = HairLine.copy(alpha = 0.75f))
                val percentage = if (summary.totalSeconds > 0) {
                    slice.seconds.toDouble() * 100.0 / summary.totalSeconds.toDouble()
                } else {
                    0.0
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .background(
                                paletteColors.getOrElse(slice.colorIndex) { paletteColors.first() },
                                CircleShape,
                            ),
                    )
                    Spacer(modifier = Modifier.width(9.dp))
                    Text(
                        slice.title,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            formatDuration(slice.seconds),
                            style = MaterialTheme.typography.labelLarge,
                            color = Ink,
                        )
                        Text(
                            "%.1f%%".format(Locale.CHINA, percentage),
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedInk,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthNavigator(
    month: YearMonth,
    canGoNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    InsightNavigator(
        label = "${month.year}年${month.monthValue}月",
        canGoNext = canGoNext,
        onPrevious = onPrevious,
        onNext = onNext,
    )
}

@Composable
private fun YearNavigator(
    year: Int,
    canGoNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    InsightNavigator(
        label = "${year}年",
        canGoNext = canGoNext,
        onPrevious = onPrevious,
        onNext = onNext,
    )
}

@Composable
private fun InsightNavigator(
    label: String,
    canGoNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = CardWhite,
        border = BorderStroke(1.dp, HairLine),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onPrevious) {
                Icon(Icons.Rounded.KeyboardArrowLeft, contentDescription = "上一个", tint = Ink)
            }
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium,
                color = Ink,
            )
            IconButton(onClick = onNext, enabled = canGoNext) {
                Icon(
                    Icons.Rounded.KeyboardArrowRight,
                    contentDescription = "下一个",
                    tint = if (canGoNext) Ink else HairLine,
                )
            }
        }
    }
}

@Composable
private fun InsightCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = CardWhite,
        border = BorderStroke(1.dp, HairLine),
    ) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 17.dp, bottom = 16.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Ink)
            Spacer(modifier = Modifier.height(3.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MutedInk)
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun EmptyInsightState(title: String, hint: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = Ink)
        Spacer(modifier = Modifier.height(4.dp))
        Text(hint, style = MaterialTheme.typography.bodySmall, color = MutedInk, textAlign = TextAlign.Center)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddManualSheet(
    tasks: List<FocusTask>,
    sessions: List<FocusSession>,
    today: LocalDate,
    onDismiss: () -> Unit,
    onRemoveManual: (Long) -> Unit,
    onSave: (Int, Long?, String, ManualPeriod, YearMonth, LocalDate?) -> Unit,
) {
    var selectedTaskId by rememberSaveable { mutableStateOf<Long?>(null) }
    var taskMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var customTitle by rememberSaveable { mutableStateOf("") }
    var durationText by rememberSaveable { mutableStateOf("25") }
    val latestMonth = remember(today) { YearMonth.from(today) }
    var periodName by rememberSaveable { mutableStateOf(ManualPeriod.MONTH.name) }
    var monthKey by rememberSaveable { mutableStateOf(latestMonth.toString()) }
    var dateKey by rememberSaveable { mutableStateOf(today.toString()) }
    var pickingMonth by rememberSaveable { mutableStateOf(false) }
    var pickingDay by rememberSaveable { mutableStateOf(false) }
    var undoTargetId by rememberSaveable { mutableStateOf<Long?>(null) }
    val period = ManualPeriod.valueOf(periodName)
    val selectedMonth = remember(monthKey) { YearMonth.parse(monthKey) }
    val selectedDate = remember(dateKey) { LocalDate.parse(dateKey) }
    val manualSessions = remember(sessions) { sessions.filter { it.isManual }.sortedByDescending { it.id } }
    val selectedTask = tasks.firstOrNull { it.id == selectedTaskId }
    val duration = durationText.toIntOrNull()
    val titleOk = selectedTask != null || (customTitle.trim().isNotEmpty() && customTitle.trim().length <= 40)
    val durationOk = duration != null && duration in 1..1440
    val dateOk = when (period) {
        ManualPeriod.MONTH -> !selectedMonth.isAfter(latestMonth)
        ManualPeriod.DAY -> !selectedDate.isAfter(today)
    }
    val canSave = titleOk && durationOk && dateOk

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 22.dp, end = 22.dp, bottom = 24.dp),
    ) {
        Text("补录学习时间", style = MaterialTheme.typography.headlineMedium, color = Ink)
        Spacer(modifier = Modifier.height(6.dp))
        Text("记录已经学过的时间，可只记到月份，也可精确到某一天", style = MaterialTheme.typography.bodyMedium, color = MutedInk)
        Spacer(modifier = Modifier.height(20.dp))

        Text("学习任务", style = MaterialTheme.typography.labelLarge, color = Ink)
        Spacer(modifier = Modifier.height(8.dp))
        Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
                onClick = { taskMenuExpanded = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = CardWhite,
                border = BorderStroke(1.dp, HairLine),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 15.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (selectedTask != null) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .background(
                                    paletteColors.getOrElse(selectedTask.colorIndex) { Coral },
                                    CircleShape,
                                ),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = selectedTask?.title ?: "不关联待办，手动输入名称",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (selectedTask != null) Ink else MutedInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = if (taskMenuExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "选择任务",
                        tint = MutedInk,
                    )
                }
            }
            DropdownMenu(
                expanded = taskMenuExpanded,
                onDismissRequest = { taskMenuExpanded = false },
                containerColor = CardWhite,
                modifier = Modifier.heightIn(max = 320.dp),
            ) {
                DropdownMenuItem(
                    text = { Text("不关联待办，手动输入名称", color = MutedInk) },
                    onClick = {
                        selectedTaskId = null
                        taskMenuExpanded = false
                    },
                )
                tasks.forEach { task ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                task.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .background(paletteColors.getOrElse(task.colorIndex) { Coral }, CircleShape),
                            )
                        },
                        onClick = {
                            selectedTaskId = task.id
                            taskMenuExpanded = false
                        },
                    )
                }
            }
        }

        if (selectedTask == null) {
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = customTitle,
                onValueChange = {
                    if (it.length <= 40) customTitle = it
                },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("输入任务名称，例如：英语阅读", color = MutedInk.copy(alpha = 0.8f)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
            )
        }

        Spacer(modifier = Modifier.height(18.dp))
        Text("学习时长", style = MaterialTheme.typography.labelLarge, color = Ink)
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = durationText,
            onValueChange = {
                durationText = it.filter(Char::isDigit).take(4)
            },
            modifier = Modifier.fillMaxWidth(),
            suffix = { Text("分钟") },
            singleLine = true,
            isError = !durationOk,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(16.dp),
            supportingText = {
                if (!durationOk) {
                    Text("请输入 1–1440 分钟", color = MaterialTheme.colorScheme.error)
                } else {
                    Text("1–1440 分钟，按整数分钟记录", color = MutedInk)
                }
            },
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(15, 25, 30, 45, 60, 90).forEach { preset ->
                val selected = duration == preset
                Surface(
                    onClick = { durationText = preset.toString() },
                    shape = RoundedCornerShape(50),
                    color = if (selected) SoftCoral else CardWhite,
                    border = BorderStroke(1.dp, if (selected) Coral.copy(alpha = 0.5f) else HairLine),
                ) {
                    Text(
                        "$preset 分钟",
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) Coral else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        Text("记入时间", style = MaterialTheme.typography.labelLarge, color = Ink)
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ManualPeriod.entries.forEach { option ->
                val selected = period == option
                Surface(
                    onClick = { periodName = option.name },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) Coral else CardWhite,
                    border = BorderStroke(1.dp, if (selected) Coral else HairLine),
                ) {
                    Text(
                        if (option == ManualPeriod.MONTH) "只记到月份" else "精确到某天",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) Color.White else Ink,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Surface(
            onClick = {
                if (period == ManualPeriod.MONTH) pickingMonth = true else pickingDay = true
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = CardWhite,
            border = BorderStroke(1.dp, if (dateOk) HairLine else MaterialTheme.colorScheme.error),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 15.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.DateRange,
                    contentDescription = null,
                    tint = Coral,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (period == ManualPeriod.MONTH) {
                            "${selectedMonth.year}年${selectedMonth.monthValue}月"
                        } else {
                            "${selectedDate.year}年${selectedDate.monthValue}月${selectedDate.dayOfMonth}日"
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = Ink,
                    )
                    Text(
                        if (period == ManualPeriod.MONTH) "只计入所选月份，不算进任何一天" else "计入所选日期及包含该日的统计区间",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedInk,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text("更改", style = MaterialTheme.typography.labelMedium, color = Coral)
            }
        }
        if (!dateOk) {
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                if (period == ManualPeriod.MONTH) "不能补录到未来的月份" else "不能补录到未来的日期",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        if (manualSessions.isNotEmpty()) {
            Spacer(modifier = Modifier.height(22.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("已补录", style = MaterialTheme.typography.labelLarge, color = Ink, modifier = Modifier.weight(1f))
                Text("${manualSessions.size} 条 · 可撤销", style = MaterialTheme.typography.bodySmall, color = MutedInk)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                manualSessions.forEach { session ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = CardWhite,
                        border = BorderStroke(1.dp, HairLine),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    session.taskTitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${manualPeriodLabel(session.dayKey)} · ${formatDuration(session.seconds.toLong())}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedInk,
                                )
                            }
                            TextButton(onClick = { undoTargetId = session.id }) {
                                Text("撤销", color = Coral)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(15.dp),
            color = SoftCoral.copy(alpha = 0.6f),
        ) {
            Text(
                if (period == ManualPeriod.MONTH) {
                    "按月补录只计入所选自然月的总时长和饼图，以及年度汇总，不会摊到某一天，也不计入跨月的周或自定义区间。"
                } else {
                    "按天补录会计入所选日期、所在月份和年度的专注统计，也会计入覆盖该日的周或自定义区间。"
                } + "\n补录没有开始时刻，不计入专注时段分布。",
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MutedInk,
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = {
                if (duration == null) return@Button
                onSave(
                    duration,
                    selectedTask?.id,
                    if (selectedTask == null) customTitle.trim() else "",
                    period,
                    selectedMonth,
                    if (period == ManualPeriod.DAY) selectedDate else null,
                )
            },
            enabled = canSave,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(17.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Coral,
                contentColor = Color.White,
                disabledContainerColor = SoftCoral,
                disabledContentColor = Coral.copy(alpha = 0.45f),
            ),
        ) {
            Text("保存补录", style = MaterialTheme.typography.labelLarge)
        }
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("取消", color = MutedInk)
        }
    }

    if (pickingMonth) {
        AppMonthPickerDialog(
            initial = selectedMonth,
            latest = latestMonth,
            onDismiss = { pickingMonth = false },
            onPick = {
                monthKey = it.toString()
                pickingMonth = false
            },
        )
    }
    if (pickingDay) {
        AppDatePickerDialog(
            initial = selectedDate,
            onDismiss = { pickingDay = false },
            onPick = {
                dateKey = it.toString()
                pickingDay = false
            },
            selectableDates = latestSelectableDates(today),
        )
    }
    val undoId = undoTargetId
    if (undoId != null) {
        AlertDialog(
            onDismissRequest = { undoTargetId = null },
            containerColor = CardWhite,
            title = { Text("撤销这条补录？", color = Ink) },
            text = { Text("撤销后，这段时间会从月度、年度和对应时段的统计中移除。", color = MutedInk) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemoveManual(undoId)
                        undoTargetId = null
                    },
                ) {
                    Text("撤销", color = Coral, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { undoTargetId = null }) {
                    Text("保留", color = MutedInk)
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppDatePickerDialog(
    initial: LocalDate,
    onDismiss: () -> Unit,
    onPick: (LocalDate) -> Unit,
    selectableDates: SelectableDates = object : SelectableDates {},
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = selectableDates,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        colors = DatePickerDefaults.colors(containerColor = CardWhite),
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = state.selectedDateMillis
                    if (millis != null) {
                        onPick(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                    } else {
                        onDismiss()
                    }
                },
            ) {
                Text("确定", color = Coral, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = MutedInk)
            }
        },
    ) {
        DatePicker(
            state = state,
            colors = DatePickerDefaults.colors(
                containerColor = CardWhite,
                selectedDayContainerColor = Coral,
                todayDateBorderColor = Coral,
                todayContentColor = Coral,
            ),
        )
    }
}

@Composable
private fun AppMonthPickerDialog(
    initial: YearMonth,
    latest: YearMonth,
    onDismiss: () -> Unit,
    onPick: (YearMonth) -> Unit,
) {
    var year by remember { mutableIntStateOf(initial.year) }
    var selectedKey by remember { mutableStateOf(initial.toString()) }
    val selected = YearMonth.parse(selectedKey)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardWhite,
        title = { Text("选择补录月份", color = Ink) },
        text = {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(
                        onClick = { if (year > 2000) year -= 1 },
                        enabled = year > 2000,
                    ) {
                        Icon(Icons.Rounded.KeyboardArrowLeft, contentDescription = "上一年", tint = Coral)
                    }
                    Text("$year 年", style = MaterialTheme.typography.titleLarge, color = Ink, fontWeight = FontWeight.SemiBold)
                    IconButton(
                        onClick = { if (year < latest.year) year += 1 },
                        enabled = year < latest.year,
                    ) {
                        Icon(Icons.Rounded.KeyboardArrowRight, contentDescription = "下一年", tint = Coral)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    (1..12).chunked(3).forEach { rowMonths ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowMonths.forEach { month ->
                                val candidate = YearMonth.of(year, month)
                                val selectable = !candidate.isAfter(latest)
                                val isSelected = candidate == selected
                                Surface(
                                    onClick = { selectedKey = candidate.toString() },
                                    enabled = selectable,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    color = when {
                                        isSelected -> Coral
                                        else -> WarmBackground.copy(alpha = 0.65f)
                                    },
                                ) {
                                    Text(
                                        "${month}月",
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        textAlign = TextAlign.Center,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = when {
                                            isSelected -> Color.White
                                            selectable -> Ink
                                            else -> MutedInk.copy(alpha = 0.4f)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("只补录到月份，不选择具体日期。", style = MaterialTheme.typography.bodySmall, color = MutedInk)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onPick(selected) },
                enabled = !selected.isAfter(latest),
            ) {
                Text("确定", color = Coral, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = MutedInk)
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
private fun latestSelectableDates(today: LocalDate): SelectableDates = object : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean =
        !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isAfter(today)

    override fun isSelectableYear(year: Int): Boolean = year <= today.year
}

private fun shiftAnchor(period: StatsPeriod, anchor: LocalDate, amount: Long): LocalDate = when (period) {
    StatsPeriod.DAY -> anchor.plusDays(amount)
    StatsPeriod.WEEK -> anchor.plusWeeks(amount)
    StatsPeriod.MONTH -> anchor.plusMonths(amount)
    StatsPeriod.YEAR -> anchor.plusYears(amount)
    StatsPeriod.CUSTOM -> anchor
}

private fun rangeTitle(period: StatsPeriod, range: DateRange, today: LocalDate): String {
    val start = range.start
    val end = range.endInclusive
    return when (period) {
        StatsPeriod.DAY -> {
            val prefix = if (start == today) "今天 · " else ""
            val year = if (start.year != today.year) "${start.year}年" else ""
            prefix + year + "${start.monthValue}月${start.dayOfMonth}日 " +
                start.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Locale.CHINA)
        }
        StatsPeriod.WEEK -> {
            val containsToday = !today.isBefore(start) && !today.isAfter(end)
            val prefix = if (containsToday) "本周 · " else ""
            val yearPrefix = if (start.year != today.year) "${start.year}年" else ""
            val endYear = if (end.year != start.year) "${end.year}年" else ""
            prefix + yearPrefix + "${start.monthValue}月${start.dayOfMonth}日 – " +
                endYear + "${end.monthValue}月${end.dayOfMonth}日"
        }
        StatsPeriod.MONTH -> "${start.year}年${start.monthValue}月"
        StatsPeriod.YEAR -> "${start.year}年"
        StatsPeriod.CUSTOM -> "自定义时间段"
    }
}
