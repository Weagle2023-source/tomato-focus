package com.tomato.focus

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tomato.focus.data.FocusRepository
import com.tomato.focus.domain.ActiveTimer
import com.tomato.focus.domain.FocusSession
import com.tomato.focus.domain.FocusTask
import com.tomato.focus.domain.NewManualSession
import com.tomato.focus.domain.TimerMode
import com.tomato.focus.domain.completedTimer
import com.tomato.focus.domain.formatDuration
import com.tomato.focus.domain.isCountdownFinished
import com.tomato.focus.domain.localDateTimeOf
import com.tomato.focus.domain.pauseTimer
import com.tomato.focus.domain.resumeTimer
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FinishedSummary(
    val taskTitle: String,
    val colorIndex: Int,
    val seconds: Int,
    val mode: TimerMode,
    val completedAt: Long,
)

data class FocusUiState(
    val ready: Boolean = false,
    val tasks: List<FocusTask> = emptyList(),
    val sessions: List<FocusSession> = emptyList(),
    val activeTimer: ActiveTimer? = null,
    val lastFinished: FinishedSummary? = null,
)

class FocusViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = FocusRepository(application)

    private val _ui = MutableStateFlow(FocusUiState())
    val ui: StateFlow<FocusUiState> = _ui.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var finishingSessionAt: Long? = null

    init {
        viewModelScope.launch {
            repository.initialize()
            _ui.update {
                it.copy(
                    ready = true,
                    tasks = repository.tasks.value,
                    sessions = repository.sessions.value,
                    activeTimer = repository.activeTimer.value,
                )
            }
            launch {
                repository.tasks.collect { tasks -> _ui.update { it.copy(tasks = tasks) } }
            }
            launch {
                repository.sessions.collect { sessions -> _ui.update { it.copy(sessions = sessions) } }
            }
            launch {
                repository.activeTimer.collect { timer -> _ui.update { it.copy(activeTimer = timer) } }
            }
            tick(System.currentTimeMillis())
        }
    }

    fun addTask(rawTitle: String, colorIndex: Int, estimatedMinutes: Int, mode: TimerMode) {
        val title = rawTitle.trim()
        if (title.isEmpty()) {
            notify("请输入任务名称")
            return
        }
        if (title.length > 40) {
            notify("任务名称最多 40 个字")
            return
        }
        if (estimatedMinutes !in 1..1440) {
            notify("时长需要在 1 到 1440 分钟之间")
            return
        }
        viewModelScope.launch {
            repository.addTask(title, colorIndex, estimatedMinutes, mode, System.currentTimeMillis())
            notify("已添加待办")
        }
    }

    fun toggleTask(task: FocusTask) {
        viewModelScope.launch {
            val completedAt = if (task.isCompleted) null else System.currentTimeMillis()
            repository.setTaskCompleted(task.id, completedAt)
        }
    }

    fun startTimer(task: FocusTask) {
        if (_ui.value.activeTimer != null) {
            notify("先完成或放弃当前的专注")
            return
        }
        viewModelScope.launch {
            if (repository.startTimer(task.id, System.currentTimeMillis())) {
                _ui.update { it.copy(lastFinished = null) }
            } else {
                notify("这个任务目前不能开始")
            }
        }
    }

    fun pauseTimer() {
        val timer = _ui.value.activeTimer ?: return
        if (!timer.isRunning) return
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            repository.saveActiveTimer(pauseTimer(timer, now))
            tick(now)
        }
    }

    fun resumeTimer() {
        val timer = _ui.value.activeTimer ?: return
        if (timer.isRunning) return
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            repository.saveActiveTimer(resumeTimer(timer, now))
            tick(now)
        }
    }

    fun tick(now: Long = System.currentTimeMillis()) {
        val timer = _ui.value.activeTimer ?: return
        if (timer.isCountdownFinished(now)) {
            completeTimer(timer, now)
        }
    }

    fun finishTimer() {
        val timer = _ui.value.activeTimer ?: return
        val completed = completedTimer(timer, System.currentTimeMillis())
        if (completed.seconds <= 0) {
            notify("至少专注 1 秒后再完成")
            return
        }
        completeTimer(timer, System.currentTimeMillis())
    }

    private fun completeTimer(timer: ActiveTimer, now: Long) {
        if (finishingSessionAt == timer.sessionStartedAt) return
        val completed = completedTimer(timer, now)
        if (completed.seconds <= 0) return
        finishingSessionAt = timer.sessionStartedAt
        viewModelScope.launch {
            try {
                val id = repository.finishTimer(completed)
                if (id != null) {
                    _ui.update {
                        it.copy(
                            lastFinished = FinishedSummary(
                                taskTitle = timer.taskTitle,
                                colorIndex = timer.colorIndex,
                                seconds = completed.seconds,
                                mode = timer.mode,
                                completedAt = completed.endedAt,
                            ),
                        )
                    }
                    val prefix = if (timer.mode == TimerMode.COUNTDOWN) "专注完成" else "正计时已结束"
                    notify("$prefix，记录了${formatDuration(completed.seconds.toLong())}")
                } else {
                    notify("这次计时已经结束")
                }
            } finally {
                finishingSessionAt = null
            }
        }
    }

    fun discardTimer() {
        val timer = _ui.value.activeTimer ?: return
        viewModelScope.launch {
            repository.discardTimer(timer.sessionStartedAt)
            _ui.update { it.copy(lastFinished = null) }
            notify("已放弃本次计时，没有记入统计")
        }
    }

    fun dismissFinished() {
        _ui.update { it.copy(lastFinished = null) }
    }

    fun addManualSession(
        dayKey: String,
        hour: Int,
        minute: Int,
        durationMinutes: Int,
        taskId: Long?,
        customTitle: String,
    ) {
        if (durationMinutes !in 1..1440) {
            notify("学习时长需要在 1 到 1440 分钟之间")
            return
        }
        if (hour !in 0..23 || minute !in 0..59) {
            notify("请选择有效的开始时间")
            return
        }
        val startedAt = runCatching { localDateTimeOf(dayKey, hour * 60 + minute) }.getOrNull()
        if (startedAt == null || runCatching { LocalDate.parse(dayKey) }.isFailure) {
            notify("请选择有效的日期")
            return
        }
        if (startedAt > System.currentTimeMillis() + 60_000L) {
            notify("不能记录未来的学习时间")
            return
        }
        val selectedTask = taskId?.let { id -> _ui.value.tasks.firstOrNull { it.id == id } }
        val title = (selectedTask?.title ?: customTitle.trim()).trim()
        if (title.isEmpty() || title.length > 40) {
            notify(if (title.isEmpty()) "请输入任务名称" else "任务名称最多 40 个字")
            return
        }
        val colorIndex = selectedTask?.colorIndex ?: stableManualColorIndex(title)
        viewModelScope.launch {
            repository.addManualSession(
                NewManualSession(
                    title = title,
                    taskId = selectedTask?.id,
                    colorIndex = colorIndex,
                    seconds = durationMinutes * 60,
                    startedAt = startedAt,
                    dayKey = dayKey,
                ),
            )
            notify("已补录 ${formatDuration(durationMinutes * 60L)}")
        }
    }

    private fun stableManualColorIndex(title: String): Int = ((title.hashCode() % 8) + 8) % 8

    private fun notify(message: String) {
        _messages.tryEmit(message)
    }
}
