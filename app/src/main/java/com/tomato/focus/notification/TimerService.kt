package com.tomato.focus.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.tomato.focus.MainActivity
import com.tomato.focus.R
import com.tomato.focus.data.FocusRepository
import com.tomato.focus.domain.ActiveTimer
import com.tomato.focus.domain.TimerMode
import com.tomato.focus.domain.completedTimer
import com.tomato.focus.domain.displaySeconds
import com.tomato.focus.domain.formatClock
import com.tomato.focus.domain.isCountdownFinished
import com.tomato.focus.domain.pauseTimer
import com.tomato.focus.domain.resumeTimer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class TimerService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val commandMutex = Mutex()
    private val repository by lazy { FocusRepository.getInstance(applicationContext) }
    private var tickJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_SYNC
        val cached = repository.activeTimer.value
        val initial = cached?.let { buildTimerNotification(it, System.currentTimeMillis()) } ?: buildPlaceholder()
        startAsForeground(initial)
        scope.launch {
            commandMutex.withLock {
                handleCommand(action)
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        tickJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun handleCommand(action: String) {
        repository.initialize()
        val current = repository.activeTimer.value
        if (current == null) {
            stopTimerService()
            return
        }
        val now = System.currentTimeMillis()
        if (current.isCountdownFinished(now)) {
            completeTimer(current, now)
            return
        }
        when (action) {
            ACTION_TOGGLE_PAUSE -> {
                val updated = if (current.isRunning) pauseTimer(current, now) else resumeTimer(current, now)
                repository.saveActiveTimer(updated)
            }
            ACTION_TERMINATE -> {
                val completed = completedTimer(current, now)
                if (completed.seconds > 0) {
                    repository.finishTimer(completed)
                }
                if (repository.activeTimer.value?.sessionStartedAt == current.sessionStartedAt) {
                    repository.discardTimer(current.sessionStartedAt)
                }
                stopTimerService()
                return
            }
        }

        val updated = repository.activeTimer.value ?: run {
            stopTimerService()
            return
        }
        if (updated.isCountdownFinished(now)) {
            completeTimer(updated, now)
            return
        }
        postNotification(updated, now)
        scheduleTicks(updated)
    }

    private suspend fun completeTimer(timer: ActiveTimer, now: Long) {
        val completed = completedTimer(timer, now)
        if (completed.seconds > 0) {
            repository.finishTimer(completed)
        }
        if (repository.activeTimer.value?.sessionStartedAt == timer.sessionStartedAt) {
            repository.discardTimer(timer.sessionStartedAt)
        }
        stopTimerService()
    }

    private fun scheduleTicks(timer: ActiveTimer) {
        tickJob?.cancel()
        tickJob = null
        if (!timer.isRunning) return
        tickJob = scope.launch {
            var lastDisplay = timer.displaySeconds(System.currentTimeMillis())
            while (isActive) {
                val beforeWait = System.currentTimeMillis()
                delay(1_025L - (beforeWait % 1_000L))
                val current = repository.activeTimer.value ?: break
                if (!current.isRunning || current.sessionStartedAt != timer.sessionStartedAt) break
                val now = System.currentTimeMillis()
                if (current.isCountdownFinished(now)) {
                    commandMutex.withLock {
                        val latest = repository.activeTimer.value ?: return@withLock
                        if (latest.isRunning && latest.sessionStartedAt == timer.sessionStartedAt &&
                            latest.isCountdownFinished(now)
                        ) {
                            completeTimer(latest, now)
                        }
                    }
                    break
                }
                val display = current.displaySeconds(now)
                if (display != lastDisplay) {
                    if (!usesVivoSuperX(current)) {
                        postNotification(current, now)
                    }
                    lastDisplay = display
                }
            }
        }
    }

    private fun buildTimerNotification(timer: ActiveTimer, now: Long): Notification {
        val display = timer.displaySeconds(now)
        val timeText = formatClock(display)
        val running = timer.isRunning
        val contentText = when {
            timer.mode == TimerMode.COUNTDOWN && running -> "倒计时 $timeText · 正在专注"
            timer.mode == TimerMode.STOPWATCH && running -> "正计时 $timeText · 正在专注"
            timer.mode == TimerMode.COUNTDOWN -> "已暂停 · 剩余 $timeText"
            else -> "已暂停 · 已专注 $timeText"
        }
        val openApp = PendingIntent.getActivity(
            this,
            REQUEST_OPEN,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_focus)
            .setContentTitle(timer.taskTitle)
            .setContentText(contentText)
            .setSubText("番茄专注 · ${if (timer.mode == TimerMode.COUNTDOWN) "倒计时" else "正计时"}")
            .setContentIntent(openApp)
            .setColor(0xFFF45B4F.toInt())
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setAutoCancel(false)
            .setLocalOnly(true)
            .setShowWhen(running)
            .addAction(
                notificationAction(
                    title = if (running) "暂停" else "继续",
                    icon = if (running) R.drawable.ic_notification_pause else R.drawable.ic_notification_play,
                    action = ACTION_TOGGLE_PAUSE,
                    requestCode = REQUEST_TOGGLE,
                ),
            )
            .addAction(
                notificationAction(
                    title = "终止",
                    icon = R.drawable.ic_notification_stop,
                    action = ACTION_TERMINATE,
                    requestCode = REQUEST_TERMINATE,
                ),
            )
        if (running) {
            builder.setUsesChronometer(true)
            builder.setChronometerCountDown(timer.mode == TimerMode.COUNTDOWN)
            builder.setWhen(
                if (timer.mode == TimerMode.COUNTDOWN) {
                    now + display * 1_000L
                } else {
                    now - display * 1_000L
                },
            )
        } else {
            builder.setUsesChronometer(false)
            builder.setWhen(0L)
        }
        val isCountdown = timer.mode == TimerMode.COUNTDOWN && timer.targetSeconds > 0
        val elapsed = if (isCountdown) {
            (timer.targetSeconds.toLong() - display).coerceIn(0L, timer.targetSeconds.toLong())
        } else {
            0L
        }
        if (isCountdown) {
            builder.setProgress(timer.targetSeconds, elapsed.toInt(), false)
        }
        val family = OemNotificationSupport.deviceFamily(Build.MANUFACTURER, Build.BRAND)
        val superX = OemNotificationSupport.usesVivoSuperX(
            family = family,
            sdkInt = Build.VERSION.SDK_INT,
            mode = timer.mode,
            running = running,
            targetSeconds = timer.targetSeconds,
        ) && display > 0
        val standardPromotion = OemNotificationSupport.requestsStandardPromotion(
            family = family,
            sdkInt = Build.VERSION.SDK_INT,
            mode = timer.mode,
            running = running,
            targetSeconds = timer.targetSeconds,
        )
        if (standardPromotion && isCountdown && Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            val style = Notification.ProgressStyle()
                .setStyledByProgress(true)
                .addProgressSegment(
                    Notification.ProgressStyle.Segment(timer.targetSeconds)
                        .setColor(0xFFF45B4F.toInt()),
                )
                .setProgress(elapsed.toInt())
            builder.setStyle(style)
        }
        if (standardPromotion && Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            builder.setShortCriticalText(promotedTimeText(display))
            // Android 16 QPR1+ / Android 17 promoted ongoing notifications ("live updates").
            // The platform decides whether to promote it; the ordinary ongoing notification remains the fallback.
            val extras = Bundle().apply {
                putBoolean(PROMOTED_ONGOING_EXTRA, true)
            }
            builder.addExtras(extras)
        }
        if (superX && Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            // OriginOS / iQOO SuperX reads this bundle when the notification is owned by a foreground service.
            // This is an optional vendor extension: unsupported builds keep the standard ongoing notification and actions.
            builder.addExtras(
                VivoSuperX.extras(
                    context = applicationContext,
                    remainingMs = display * 1_000L,
                    label = "番茄专注 · ${timer.taskTitle}",
                    iconRes = R.drawable.ic_notification_focus,
                    click = openApp,
                ),
            )
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        }
        return builder.build()
    }

    private fun usesVivoSuperX(timer: ActiveTimer): Boolean = OemNotificationSupport.usesVivoSuperX(
        family = OemNotificationSupport.deviceFamily(Build.MANUFACTURER, Build.BRAND),
        sdkInt = Build.VERSION.SDK_INT,
        mode = timer.mode,
        running = timer.isRunning,
        targetSeconds = timer.targetSeconds,
    )

    private fun promotedTimeText(display: Long): String {
        val standard = formatClock(display)
        if (standard.length <= PROMOTED_TEXT_MAX_LENGTH) return standard
        val hours = display / 3_600L
        val minutes = (display % 3_600L) / 60L
        return "%dh%02dm".format(hours, minutes)
            .takeIf { it.length <= PROMOTED_TEXT_MAX_LENGTH }
            ?: "${hours}h".take(PROMOTED_TEXT_MAX_LENGTH)
    }

    private fun buildPlaceholder(): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            REQUEST_OPEN,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_focus)
            .setContentTitle("番茄专注")
            .setContentText("正在恢复专注计时…")
            .setContentIntent(openApp)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setAutoCancel(false)
            .setLocalOnly(true)
            .build()
    }

    private fun notificationAction(title: String, icon: Int, action: String, requestCode: Int): Notification.Action {
        val pendingIntent = PendingIntent.getForegroundService(
            this,
            requestCode,
            Intent(this, TimerService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Action.Builder(Icon.createWithResource(this, icon), title, pendingIntent).build()
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "专注计时",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "专注计时期间常驻状态栏和锁屏，可直接暂停或终止"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun postNotification(timer: ActiveTimer, now: Long) {
        val notification = buildTimerNotification(timer, now)
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun startAsForeground(notification: Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
    }

    private fun stopTimerService() {
        tickJob?.cancel()
        tickJob = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    companion object {
        private const val CHANNEL_ID = "focus_timer"
        private const val NOTIFICATION_ID = 20261
        private const val REQUEST_OPEN = 1
        private const val REQUEST_TOGGLE = 2
        private const val REQUEST_TERMINATE = 3
        private const val ACTION_SYNC = "com.tomato.focus.action.SYNC_TIMER"
        private const val ACTION_TOGGLE_PAUSE = "com.tomato.focus.action.TOGGLE_PAUSE"
        private const val ACTION_TERMINATE = "com.tomato.focus.action.TERMINATE"
        private const val PROMOTED_ONGOING_EXTRA = "android.requestPromotedOngoing"
        private const val PROMOTED_TEXT_MAX_LENGTH = 7
        fun sync(context: Context, timer: ActiveTimer?) {
            val appContext = context.applicationContext
            val intent = Intent(appContext, TimerService::class.java).setAction(ACTION_SYNC)
            if (timer == null) {
                appContext.stopService(intent)
            } else {
                ContextCompat.startForegroundService(appContext, intent)
            }
        }
    }
}
