package com.tomato.focus.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tomato.focus.domain.TaskSlice
import com.tomato.focus.ui.theme.HairLine
import com.tomato.focus.ui.theme.paletteColors

@Composable
fun DonutChart(
    slices: List<TaskSlice>,
    totalSeconds: Long,
    modifier: Modifier = Modifier,
    thickness: Dp = 26.dp,
    gapDegrees: Float = 2.2f,
    centerContent: @Composable () -> Unit = {},
) {
    val animationKey = slices.joinToString("|") { "${it.key}:${it.seconds}" } + totalSeconds
    val anim = remember(animationKey) { Animatable(0f) }
    LaunchedEffect(animationKey) {
        anim.animateTo(1f, animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing))
    }

    Box(modifier = modifier, contentAlignment = androidx.compose.ui.Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = thickness.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = HairLine,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            if (totalSeconds <= 0L) return@Canvas
            val totalSweep = 360f * anim.value
            val gap = if (slices.size > 1) gapDegrees else 0f
            var start = -90f
            slices.forEach { slice ->
                val fullSweep = 360f * (slice.seconds.toFloat() / totalSeconds.toFloat())
                val sweep = (fullSweep - gap).coerceAtLeast(0.6f) * anim.value
                val color = paletteColors.getOrElse(slice.colorIndex) { paletteColors.first() }
                drawArc(
                    color = color,
                    startAngle = start,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
                start += fullSweep * (totalSweep / 360f)
            }
        }
        centerContent()
    }
}
