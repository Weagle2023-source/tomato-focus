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
    val added = (elapsed.toInt() - timer.accumulatedSeconds).coerceAtLeast(0)
    val segment = if (added > 0) {
        FocusSegment(timer.anchorAt, timer.anchorAt + added * 1000L)
    } else {
        null
    }
    return timer.copy(
        accumulatedSeconds = elapsed.toInt(),
        anchorAt = 0L,
        segments = if (segment == null) timer.segments else timer.segments + segment,
    )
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
    val segments: List<FocusSegment> = emptyList(),
)

fun completedTimer(timer: ActiveTimer, now: Long): CompletedTimer {
    val elapsed = timer.elapsedSeconds(now)
    val seconds: Int
    val endedAt: Long
    if (timer.mode == TimerMode.COUNTDOWN && timer.targetSeconds > 0) {
        seconds = elapsed.coerceAtMost(timer.targetSeconds.toLong()).toInt()
        endedAt = if (timer.isRunning && elapsed >= timer.targetSeconds.toLong()) {
            val remainingAtAnchor = (timer.targetSeconds - timer.accumulatedSeconds).coerceAtLeast(0).toLong()
            timer.anchorAt + remainingAtAnchor * 1000L
        } else {
            now
        }
    } else {
        seconds = elapsed.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        endedAt = now
    }
    val added = (seconds - timer.accumulatedSeconds).coerceAtLeast(0)
    val current = if (timer.isRunning && added > 0) {
        FocusSegment(timer.anchorAt, timer.anchorAt + added * 1000L)
    } else {
        null
    }
    return CompletedTimer(
        seconds = seconds,
        endedAt = endedAt,
        segments = if (current == null) timer.segments else timer.segments + current,
    )
}
