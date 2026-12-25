package com.tomato.focus.domain

data class FocusTask(
    val id: Long,
    val title: String,
    val colorIndex: Int,
    val estimatedMinutes: Int,
    val createdAt: Long,
    val completedAt: Long? = null,
    val timerMode: TimerMode = TimerMode.COUNTDOWN,
    val deletedAt: Long? = null,
) {
    val isCompleted: Boolean get() = completedAt != null
    val isDeleted: Boolean get() = deletedAt != null
    val isActive: Boolean get() = !isCompleted && !isDeleted
    val estimatedSeconds: Int get() = estimatedMinutes * 60
}

enum class TimerMode {
    COUNTDOWN,
    STOPWATCH,
}

data class FocusSegment(
    val startedAt: Long,
    val endedAt: Long,
)

data class ActiveTimer(
    val taskId: Long,
    val taskTitle: String,
    val colorIndex: Int,
    val mode: TimerMode,
    val targetSeconds: Int,
    val accumulatedSeconds: Int,
    val anchorAt: Long,
    val sessionStartedAt: Long,
    val segments: List<FocusSegment> = emptyList(),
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
    val segments: List<FocusSegment> = emptyList(),
)

data class NewManualSession(
    val title: String,
    val taskId: Long?,
    val colorIndex: Int,
    val seconds: Int,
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

fun pickAutoColorIndex(usedColors: List<Int>, paletteSize: Int = taskColorCount): Int {
    val counts = IntArray(paletteSize)
    usedColors.forEach { color ->
        if (color in counts.indices) counts[color] += 1
    }
    return counts.indices.minWithOrNull(
        compareBy<Int> { counts[it] }.thenBy { it },
    ) ?: 0
}
