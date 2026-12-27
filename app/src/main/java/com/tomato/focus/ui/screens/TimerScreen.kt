package com.tomato.focus.ui.screens

import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.core.net.toUri
import com.tomato.focus.FinishedSummary
import com.tomato.focus.domain.ActiveTimer
import com.tomato.focus.domain.TimerMode
import com.tomato.focus.domain.displaySeconds
import com.tomato.focus.domain.elapsedSeconds
import com.tomato.focus.domain.formatClock
import com.tomato.focus.domain.formatExactDuration
import com.tomato.focus.domain.isCountdownFinished
import com.tomato.focus.notification.OemNotificationSupport
import com.tomato.focus.ui.theme.CardWhite
import com.tomato.focus.ui.theme.Coral
import com.tomato.focus.ui.theme.HairLine
import com.tomato.focus.ui.theme.Ink
import com.tomato.focus.ui.theme.MutedInk
import com.tomato.focus.ui.theme.SoftCoral
import com.tomato.focus.ui.theme.SoftPeach
import com.tomato.focus.ui.theme.WarmBackground
import com.tomato.focus.ui.theme.paletteColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TimerScreen(
    activeTimer: ActiveTimer?,
    finished: FinishedSummary?,
    now: Long,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    onDiscard: () -> Unit,
    onBack: () -> Unit,
    onDismissFinished: () -> Unit,
    onViewStats: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (activeTimer != null) {
        BackHandler(onBack = onBack)
        ActiveTimerContent(
            timer = activeTimer,
            now = now,
            onPause = onPause,
            onResume = onResume,
            onFinish = onFinish,
            onDiscard = onDiscard,
            onBack = onBack,
            modifier = modifier,
        )
    } else if (finished != null) {
        BackHandler {
            onDismissFinished()
            onBack()
        }
        FinishedContent(
            summary = finished,
            onBack = {
                onDismissFinished()
                onBack()
            },
            onViewStats = onViewStats,
            modifier = modifier,
        )
    }
}

@Composable
private fun ActiveTimerContent(
    timer: ActiveTimer,
    now: Long,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinish: () -> Unit,
    onDiscard: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val notificationManager = remember(context) {
        context.getSystemService(NotificationManager::class.java)
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val family = remember {
        OemNotificationSupport.deviceFamily(Build.MANUFACTURER, Build.BRAND)
    }
    var canPostPromoted by remember { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner, notificationManager) {
        fun refreshPromotedAccess() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                canPostPromoted = notificationManager.canPostPromotedNotifications()
            }
        }
        refreshPromotedAccess()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshPromotedAccess()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val showLiveUpdateSettings = OemNotificationSupport.offersStandardPromotionSettings(
        family = family,
        sdkInt = Build.VERSION.SDK_INT,
        mode = timer.mode,
        targetSeconds = timer.targetSeconds,
        canPostPromoted = canPostPromoted,
    )
    val accent = paletteColors.getOrElse(timer.colorIndex) { Coral }
    val elapsed = timer.elapsedSeconds(now).toFloat()
    val rawProgress = when {
        timer.mode == TimerMode.COUNTDOWN && timer.targetSeconds > 0 ->
            (elapsed / timer.targetSeconds.toFloat()).coerceIn(0f, 1f)
        timer.mode == TimerMode.STOPWATCH -> ((elapsed % 60f) / 60f).coerceIn(0f, 1f)
        else -> 0f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 360, easing = LinearEasing),
        label = "timer_progress",
    )
    val display = formatClock(timer.displaySeconds(now))
    val countdownText = if (timer.mode == TimerMode.COUNTDOWN) {
        "倒计时 · ${timer.targetSeconds / 60} 分钟"
    } else {
        "正计时 · 按实际用时记录"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(WarmBackground),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回待办",
                    tint = Ink,
                )
            }
            Text(
                "专注计时",
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .background(if (timer.isRunning) accent else MutedInk.copy(alpha = 0.5f), CircleShape),
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = accent.copy(alpha = 0.12f),
                modifier = Modifier.widthIn(max = 300.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.size(8.dp).background(accent, CircleShape))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = timer.taskTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.height(9.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (timer.mode == TimerMode.COUNTDOWN) Icons.Outlined.Schedule else Icons.Outlined.TrendingUp,
                    contentDescription = null,
                    tint = MutedInk,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(countdownText, style = MaterialTheme.typography.bodyMedium, color = MutedInk)
            }
            if (showLiveUpdateSettings) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SoftCoral.copy(alpha = 0.55f),
                    modifier = Modifier.widthIn(max = 310.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "状态栏和锁屏实时更新未开启",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = Ink,
                        )
                        TextButton(onClick = { openLiveUpdateSettings(context) }) {
                            Text("去开启", style = MaterialTheme.typography.labelMedium, color = Coral)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(if (showLiveUpdateSettings) 18.dp else 30.dp))

            Box(
                modifier = Modifier.size(304.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = CircleShape,
                    color = CardWhite,
                    shadowElevation = 3.dp,
                ) {}
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(19.dp),
                ) {
                    val stroke = 13.dp.toPx()
                    val inset = stroke / 2f
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    val topLeft = Offset(inset, inset)
                    drawArc(
                        color = HairLine,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                    if (animatedProgress > 0.004f) {
                        drawArc(
                            color = accent,
                            startAngle = -90f,
                            sweepAngle = 360f * animatedProgress,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (timer.isRunning) "正在专注" else "已暂停",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (timer.isRunning) Coral else MutedInk,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = display,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = if (display.length > 5) 50.sp else 62.sp,
                            letterSpacing = (-1.5).sp,
                        ),
                        color = Ink,
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (timer.mode == TimerMode.COUNTDOWN) {
                            if (timer.isRunning) "保持专注，剩下的交给时间" else "休息一下，准备好了再继续"
                        } else {
                            if (timer.isRunning) "每一秒都算数" else "进度已保存，随时可以继续"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedInk,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Spacer(modifier = Modifier.height(if (showLiveUpdateSettings) 20.dp else 38.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = if (timer.isRunning) onPause else onResume,
                    modifier = Modifier
                        .weight(1f)
                        .height(58.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Coral, contentColor = Color.White),
                ) {
                    Icon(
                        imageVector = if (timer.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (timer.isRunning) "暂停" else "继续", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onFinish,
                    modifier = Modifier
                        .weight(1f)
                        .height(58.dp),
                    shape = RoundedCornerShape(18.dp),
                    border = androidx.compose.foundation.BorderStroke(1.2.dp, Coral.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Coral),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(21.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("完成", style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = { confirmDiscard = true }) {
                Text(
                    "放弃本次专注",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedInk,
                )
            }
        }

        Text(
            text = if (timer.isRunning) {
                "离开页面计时也不会中断，关机后重新打开会按真实时间继续"
            } else {
                "已暂停，退出应用后这次专注的进度也会保留"
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 16.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MutedInk,
            textAlign = TextAlign.Center,
        )
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = CardWhite,
            title = { Text("放弃本次专注？", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "这次计时不会记入统计，已经专注的时间也不会保留。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDiscard = false
                        onDiscard()
                    },
                ) {
                    Text("确认放弃", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) {
                    Text("继续专注", color = Coral)
                }
            },
        )
    }
}

@Composable
private fun FinishedContent(
    summary: FinishedSummary,
    onBack: () -> Unit,
    onViewStats: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = paletteColors.getOrElse(summary.colorIndex) { Coral }
    val dateLabel = remember(summary.completedAt) {
        SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(Date(summary.completedAt))
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(WarmBackground)
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.weight(0.75f))
        Box(
            modifier = Modifier
                .size(142.dp)
                .background(SoftCoral, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .background(Coral, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(54.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(28.dp))
        Text(
            text = if (summary.mode == TimerMode.COUNTDOWN) "专注完成！" else "本次专注已记录",
            style = MaterialTheme.typography.headlineLarge,
            color = Ink,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text("每一段专注，都算数", style = MaterialTheme.typography.bodyLarge, color = MutedInk)
        Spacer(modifier = Modifier.height(26.dp))
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CardWhite,
            border = androidx.compose.foundation.BorderStroke(1.dp, HairLine),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .background(accent, CircleShape),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        summary.taskTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = Ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = formatExactDuration(summary.seconds.toLong()),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Coral,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "$dateLabel · 已记入专注统计",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedInk,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Spacer(modifier = Modifier.height(28.dp))
        Button(
            onClick = onBack,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Coral, contentColor = Color.White),
        ) {
            Text("返回待办", style = MaterialTheme.typography.labelLarge)
        }
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(onClick = onViewStats, modifier = Modifier.height(48.dp)) {
            Text("查看统计数据", style = MaterialTheme.typography.labelLarge, color = Coral)
        }
        Spacer(modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.height(12.dp))
    }
}

private fun openLiveUpdateSettings(context: Context) {
    val packageName = context.packageName
    val destinations = mutableListOf(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()),
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
        destinations.add(
            0,
            Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
        )
    }
    for (intent in destinations) {
        try {
            context.startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) {
        } catch (_: SecurityException) {
        }
    }
}
