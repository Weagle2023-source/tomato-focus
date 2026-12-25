package com.tomato.focus.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomato.focus.domain.DailyFocus
import com.tomato.focus.domain.HourlyFocus
import com.tomato.focus.domain.MonthlyFocus
import com.tomato.focus.domain.formatChartDuration
import com.tomato.focus.domain.formatDuration
import com.tomato.focus.ui.theme.Coral
import com.tomato.focus.ui.theme.HairLine
import com.tomato.focus.ui.theme.Ink
import com.tomato.focus.ui.theme.MutedInk
import com.tomato.focus.ui.theme.SoftCoral
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale
import kotlin.math.roundToInt

private val chartAxisStyle = TextStyle(color = MutedInk, fontSize = 10.sp)
private val chartValueStyle = TextStyle(color = Ink, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
private val chartSelectedStyle = TextStyle(color = Coral, fontSize = 11.sp, fontWeight = FontWeight.Bold)

private fun chartAxisMaximum(maxSeconds: Long): Long = when {
    maxSeconds <= 30 * 60 -> 30 * 60L
    maxSeconds <= 60 * 60 -> 60 * 60L
    maxSeconds <= 2 * 3600 -> 2 * 3600L
    maxSeconds <= 4 * 3600 -> 4 * 3600L
    maxSeconds <= 6 * 3600 -> 6 * 3600L
    maxSeconds <= 8 * 3600 -> 8 * 3600L
    else -> ((maxSeconds + 3599) / 3600) * 3600L
}

@Composable
fun HourlyBarChart(
    buckets: List<HourlyFocus>,
    modifier: Modifier = Modifier,
) {
    if (buckets.isEmpty()) return
    val textMeasurer = rememberTextMeasurer()
    val scroll = rememberScrollState()
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val chartWidth = maxOf(maxWidth, 44.dp * buckets.size)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scroll),
        ) {
            Canvas(
                modifier = Modifier
                    .width(chartWidth)
                    .height(192.dp),
            ) {
                val top = 26.dp.toPx()
                val plotBottom = size.height - 30.dp.toPx()
                val plotHeight = plotBottom - top
                val maxSeconds = buckets.maxOf { it.seconds }.coerceAtLeast(1L)
                val slot = size.width / buckets.size
                val barWidth = minOf(28.dp.toPx(), slot * 0.56f)
                drawLine(
                    color = HairLine,
                    start = Offset(0f, plotBottom),
                    end = Offset(size.width, plotBottom),
                    strokeWidth = 1.dp.toPx(),
                )
                buckets.forEachIndexed { index, bucket ->
                    val centerX = slot * (index + 0.5f)
                    val barHeight = (plotHeight * bucket.seconds / maxSeconds.toFloat())
                        .coerceAtLeast(4.dp.toPx())
                    val barTop = plotBottom - barHeight
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Coral, Coral.copy(alpha = 0.55f)),
                            startY = barTop,
                            endY = plotBottom,
                        ),
                        topLeft = Offset(centerX - barWidth / 2f, barTop),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                    )
                    val value = textMeasurer.measure(formatChartDuration(bucket.seconds), chartValueStyle)
                    drawText(
                        textLayoutResult = value,
                        topLeft = Offset(centerX - value.size.width / 2f, (barTop - value.size.height - 2.dp.toPx()).coerceAtLeast(0f)),
                    )
                    val label = textMeasurer.measure("${bucket.hour}时", chartAxisStyle)
                    drawText(
                        textLayoutResult = label,
                        topLeft = Offset(centerX - label.size.width / 2f, plotBottom + 8.dp.toPx()),
                    )
                }
            }
        }
    }
}

@Composable
fun MonthlyDailyFocusChart(
    days: List<DailyFocus>,
    month: YearMonth,
    modifier: Modifier = Modifier,
) {
    if (days.isEmpty()) return
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val now = LocalDate.now()
    val targetDay = if (month == YearMonth.from(now)) now.dayOfMonth.coerceIn(1, days.size) else days.size
    val maxStart = (days.size - 7).coerceAtLeast(0)
    val initialStart = (targetDay - 1 - 3).coerceIn(0, maxStart)
    val axisMax = chartAxisMaximum(days.maxOf { it.seconds })

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val slotWidth = maxWidth / 7
        val slotPx = with(density) { slotWidth.toPx() }
        val totalWidth = slotWidth * days.size
        val scroll = rememberScrollState()
        val selectedIndex by remember(days.size, slotPx) {
            derivedStateOf {
                ((scroll.value / slotPx) + 3f).roundToInt().coerceIn(0, days.lastIndex)
            }
        }
        val selected = days[selectedIndex]

        LaunchedEffect(month, days.size, initialStart, slotPx, scroll.maxValue) {
            scroll.scrollTo((initialStart * slotPx).roundToInt().coerceIn(0, scroll.maxValue))
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "${selected.date.monthValue}月${selected.date.dayOfMonth}日 · " +
                            selected.date.dayOfWeek.getDisplayName(JavaTextStyle.SHORT, Locale.CHINA),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedInk,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        if (selected.seconds > 0) formatDuration(selected.seconds) else "0 分钟",
                        style = MaterialTheme.typography.titleLarge,
                        color = Ink,
                    )
                }
                Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(50), color = SoftCoral) {
                    Text(
                        "当日专注",
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = Coral,
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Canvas(
                    modifier = Modifier
                        .width(34.dp)
                        .height(192.dp),
                ) {
                    val plotTop = 10.dp.toPx()
                    val plotBottom = size.height - 32.dp.toPx()
                    listOf(1f, 0.5f, 0f).forEach { fraction ->
                        val y = plotBottom - (plotBottom - plotTop) * fraction
                        val label = textMeasurer.measure(formatChartDuration((axisMax * fraction).toLong()), chartAxisStyle)
                        drawText(
                            textLayoutResult = label,
                            topLeft = Offset(size.width - label.size.width - 4.dp.toPx(), y - label.size.height / 2f),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(scroll),
                ) {
                    Canvas(
                        modifier = Modifier
                            .width(totalWidth)
                            .height(192.dp),
                    ) {
                        val plotTop = 10.dp.toPx()
                        val plotBottom = size.height - 32.dp.toPx()
                        val plotHeight = plotBottom - plotTop
                        drawLine(HairLine, Offset(0f, plotTop), Offset(size.width, plotTop), 1.dp.toPx())
                        drawLine(
                            HairLine.copy(alpha = 0.65f),
                            Offset(0f, (plotTop + plotBottom) / 2f),
                            Offset(size.width, (plotTop + plotBottom) / 2f),
                            1.dp.toPx(),
                        )
                        drawLine(HairLine, Offset(0f, plotBottom), Offset(size.width, plotBottom), 1.dp.toPx())

                        val points = days.mapIndexed { index, day ->
                            Offset(
                                x = slotPx * (index + 0.5f),
                                y = plotBottom - plotHeight * (day.seconds / axisMax.toFloat()),
                            )
                        }
                        val linePath = Path()
                        points.forEachIndexed { index, point ->
                            if (index == 0) linePath.moveTo(point.x, point.y) else linePath.lineTo(point.x, point.y)
                        }
                        val areaPath = Path().apply {
                            addPath(linePath)
                            lineTo(points.last().x, plotBottom)
                            lineTo(points.first().x, plotBottom)
                            close()
                        }
                        drawPath(
                            path = areaPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(Coral.copy(alpha = 0.23f), Color.Transparent),
                                startY = plotTop,
                                endY = plotBottom,
                            ),
                        )
                        drawPath(
                            path = linePath,
                            color = Coral,
                            style = Stroke(
                                width = 2.2.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                        points.forEachIndexed { index, point ->
                            if (days[index].seconds > 0) {
                                drawCircle(Coral.copy(alpha = 0.8f), radius = 2.dp.toPx(), center = point)
                            }
                        }
                        days.forEachIndexed { index, day ->
                            val style = if (index == selectedIndex) chartSelectedStyle else chartAxisStyle
                            val label = textMeasurer.measure(day.date.dayOfMonth.toString(), style)
                            drawText(
                                textLayoutResult = label,
                                topLeft = Offset(points[index].x - label.size.width / 2f, plotBottom + 8.dp.toPx()),
                            )
                        }

                        val cursorX = points[selectedIndex].x
                        drawLine(
                            color = Coral.copy(alpha = 0.62f),
                            start = Offset(cursorX, plotTop),
                            end = Offset(cursorX, plotBottom),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 7f)),
                        )
                        val cursorPoint = points[selectedIndex]
                        drawCircle(Color.White, radius = 6.5.dp.toPx(), center = cursorPoint)
                        drawCircle(Coral, radius = 4.2.dp.toPx(), center = cursorPoint)
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "左右滑动折线图，选择日期（一屏显示 7 天）",
                style = MaterialTheme.typography.bodySmall,
                color = MutedInk,
            )
        }
    }
}

@Composable
fun YearlyFocusChart(
    points: List<MonthlyFocus>,
    modifier: Modifier = Modifier,
) {
    if (points.isEmpty()) return
    val textMeasurer = rememberTextMeasurer()
    val axisMax = chartAxisMaximum(points.maxOf { it.seconds })
    val totalSeconds = points.sumOf { it.seconds }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("全年合计", style = MaterialTheme.typography.bodyMedium, color = MutedInk)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    if (totalSeconds > 0) formatDuration(totalSeconds) else "0 分钟",
                    style = MaterialTheme.typography.titleLarge,
                    color = Ink,
                )
            }
            Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(50), color = SoftCoral) {
                Text(
                    "${points.size} 个月",
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = Coral,
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(202.dp),
        ) {
            val left = 34.dp.toPx()
            val right = 7.dp.toPx()
            val plotTop = 14.dp.toPx()
            val plotBottom = size.height - 30.dp.toPx()
            val plotHeight = plotBottom - plotTop
            val plotWidth = size.width - left - right
            listOf(1f, 0.5f, 0f).forEach { fraction ->
                val y = plotBottom - plotHeight * fraction
                drawLine(HairLine.copy(alpha = if (fraction == 0.5f) 0.65f else 1f), Offset(left, y), Offset(left + plotWidth, y), 1.dp.toPx())
                val label = textMeasurer.measure(formatChartDuration((axisMax * fraction).toLong()), chartAxisStyle)
                drawText(
                    textLayoutResult = label,
                    topLeft = Offset(left - label.size.width - 5.dp.toPx(), y - label.size.height / 2f),
                )
            }
            val step = plotWidth / points.size
            val plotted = points.mapIndexed { index, point ->
                Offset(
                    x = left + step * (index + 0.5f),
                    y = plotBottom - plotHeight * (point.seconds / axisMax.toFloat()),
                )
            }
            val linePath = Path()
            plotted.forEachIndexed { index, point ->
                if (index == 0) linePath.moveTo(point.x, point.y) else linePath.lineTo(point.x, point.y)
            }
            val areaPath = Path().apply {
                addPath(linePath)
                lineTo(plotted.last().x, plotBottom)
                lineTo(plotted.first().x, plotBottom)
                close()
            }
            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(Coral.copy(alpha = 0.23f), Color.Transparent),
                    startY = plotTop,
                    endY = plotBottom,
                ),
            )
            drawPath(
                path = linePath,
                color = Coral,
                style = Stroke(
                    width = 2.2.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
            plotted.forEachIndexed { index, point ->
                drawCircle(
                    color = if (points[index].seconds > 0) Coral else Color.White,
                    radius = if (points[index].seconds > 0) 3.dp.toPx() else 2.dp.toPx(),
                    center = point,
                )
                if (points[index].seconds == 0L) {
                    drawCircle(HairLine, radius = 2.3.dp.toPx(), center = point, style = Stroke(1.dp.toPx()))
                }
                val label = textMeasurer.measure("${points[index].month}月", chartAxisStyle.copy(fontSize = 9.sp))
                drawText(
                    textLayoutResult = label,
                    topLeft = Offset(point.x - label.size.width / 2f, plotBottom + 8.dp.toPx()),
                )
            }
        }
    }
}
