package com.tomato.focus.domain

fun ActiveTimer.elapsedSeconds(now: Long): Long {
    val segment = if (isRunning) ((now - anchorAt).coerceAtLeast(0L) / 1000L) else 0L
    return (accumulatedSeconds.toLong() + segment).coerceAtLeast(0L)
}

fun ActiveTimer.displaySeconds(now: Long): Long {
    val elapsed = elapsedSeconds(now)
    return if (mode == TimerMode.COUNTDOWN) {
        (targetSeconds.toLong() - elapsed).coerceAtLeast(0L)
    } else {
        elapsed
    }
}

fun ActiveTimer.progress(now: Long): Float {
    if (targetSeconds <= 0) return 0f
    return (elapsedSeconds(now).toFloat() / targetSeconds.toFloat()).coerceIn(0f, 1f)
}

fun ActiveTimer.isCountdownFinished(now: Long): Boolean =
    mode == TimerMode.COUNTDOWN && targetSeconds > 0 &&
        elapsedSeconds(now) >= targetSeconds.toLong()

fun pauseTimer(timer: ActiveTimer, now: Long): ActiveTimer {
    if (!timer.isRunning) return timer
    val elapsed = timer.elapsedSeconds(now)
    return timer.copy(accumulatedSeconds = elapsed.toInt(), anchorAt = 0L)
}

fun resumeTimer(timer: ActiveTimer, now: Long): ActiveTimer {
    if (timer.isRunning) return timer
    return timer.copy(anchorAt = now)
}

fun newActiveTimer(
    task: FocusTask,
    mode: TimerMode,
    now: Long,
    targetSeconds: Int = if (mode == TimerMode.COUNTDOWN) task.estimatedSeconds else 0,
): ActiveTimer = ActiveTimer(
    taskId = task.id,
    taskTitle = task.title,
    colorIndex = task.colorIndex,
    mode = mode,
    targetSeconds = if (mode == TimerMode.COUNTDOWN) targetSeconds.coerceAtLeast(1) else targetSeconds.coerceAtLeast(0),
    accumulatedSeconds = 0,
    anchorAt = now,
    sessionStartedAt = now,
)

data class CompletedTimer(
    val seconds: Int,
    val endedAt: Long,
)

fun completedTimer(timer: ActiveTimer, now: Long): CompletedTimer {
    val elapsed = timer.elapsedSeconds(now)
    return if (timer.mode == TimerMode.COUNTDOWN && timer.targetSeconds > 0) {
        val seconds = elapsed.coerceAtMost(timer.targetSeconds.toLong()).toInt()
        val endedAt = if (timer.isRunning && elapsed >= timer.targetSeconds.toLong()) {
            val remainingAtAnchor = (timer.targetSeconds - timer.accumulatedSeconds).coerceAtLeast(0).toLong()
            timer.anchorAt + remainingAtAnchor * 1000L
        } else {
            now
        }
        CompletedTimer(seconds, endedAt)
    } else {
        CompletedTimer(elapsed.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), now)
    }
}
