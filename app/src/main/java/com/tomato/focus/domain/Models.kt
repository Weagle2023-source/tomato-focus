package com.tomato.focus.domain

data class FocusTask(
    val id: Long,
    val title: String,
    val colorIndex: Int,
    val estimatedMinutes: Int,
    val createdAt: Long,
    val completedAt: Long? = null,
    val timerMode: TimerMode = TimerMode.COUNTDOWN,
) {
    val isCompleted: Boolean get() = completedAt != null
    val estimatedSeconds: Int get() = estimatedMinutes * 60
}

enum class TimerMode {
    COUNTDOWN,
    STOPWATCH,
}

data class ActiveTimer(
    val taskId: Long,
    val taskTitle: String,
    val colorIndex: Int,
    val mode: TimerMode,
    val targetSeconds: Int,
    val accumulatedSeconds: Int,
    val anchorAt: Long,
    val sessionStartedAt: Long,
) {
    val isRunning: Boolean get() = anchorAt > 0L
}

data class FocusSession(
    val id: Long,
    val taskId: Long?,
    val taskTitle: String,
    val colorIndex: Int,
    val mode: TimerMode,
    val startedAt: Long,
    val endedAt: Long,
    val seconds: Int,
    val dayKey: String,
    val isManual: Boolean,
)

data class NewManualSession(
    val title: String,
    val taskId: Long?,
    val colorIndex: Int,
    val seconds: Int,
    val startedAt: Long,
    val dayKey: String,
)

val taskColorCount = 8

val taskPalette: List<Long> = listOf(
    0xFFF45B4F,
    0xFFF59E42,
    0xFFE9B949,
    0xFF62B58A,
    0xFF4BA3C7,
    0xFF6C7CE7,
    0xFFA276D8,
    0xFFE882A8,
)
