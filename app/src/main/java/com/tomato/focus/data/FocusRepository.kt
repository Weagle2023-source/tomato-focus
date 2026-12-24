package com.tomato.focus.data

import android.content.Context
import com.tomato.focus.domain.ActiveTimer
import com.tomato.focus.domain.CompletedTimer
import com.tomato.focus.domain.FocusSession
import com.tomato.focus.domain.FocusTask
import com.tomato.focus.domain.NewManualSession
import com.tomato.focus.domain.TimerMode
import com.tomato.focus.domain.dayKeyOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

class FocusRepository(context: Context) {
    private val appContext = context.applicationContext
    private val database = FocusDatabase(appContext)
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val mutex = Mutex()
    private val io = Dispatchers.IO

    private val _tasks = MutableStateFlow<List<FocusTask>>(emptyList())
    val tasks: StateFlow<List<FocusTask>> = _tasks.asStateFlow()

    private val _sessions = MutableStateFlow<List<FocusSession>>(emptyList())
    val sessions: StateFlow<List<FocusSession>> = _sessions.asStateFlow()

    private val _activeTimer = MutableStateFlow<ActiveTimer?>(null)
    val activeTimer: StateFlow<ActiveTimer?> = _activeTimer.asStateFlow()

    suspend fun initialize() = withContext(io) {
        mutex.withLock {
            _tasks.value = database.getTasks()
            _sessions.value = database.getSessions()
            _activeTimer.value = readActiveTimer()
        }
    }

    suspend fun addTask(
        title: String,
        colorIndex: Int,
        estimatedMinutes: Int,
        timerMode: TimerMode,
        now: Long,
    ): Long =
        withContext(io) {
            mutex.withLock {
                val id = database.insertTask(title, colorIndex.coerceIn(0, 7), estimatedMinutes, now, timerMode)
                _tasks.value = database.getTasks()
                id
            }
        }

    suspend fun setTaskCompleted(taskId: Long, completedAt: Long?) = withContext(io) {
        mutex.withLock {
            if (database.updateTaskCompletion(taskId, completedAt)) {
                _tasks.value = database.getTasks()
            }
        }
    }

    suspend fun startTimer(taskId: Long, now: Long): Boolean =
        withContext(io) {
            mutex.withLock {
                if (_activeTimer.value != null) return@withLock false
                val task = _tasks.value.firstOrNull { it.id == taskId && !it.isCompleted } ?: return@withLock false
                val timer = ActiveTimer(
                    taskId = task.id,
                    taskTitle = task.title,
                    colorIndex = task.colorIndex,
                    mode = task.timerMode,
                    targetSeconds = if (task.timerMode == TimerMode.COUNTDOWN) {
                        task.estimatedSeconds.coerceAtLeast(1)
                    } else {
                        0
                    },
                    accumulatedSeconds = 0,
                    anchorAt = now,
                    sessionStartedAt = now,
                )
                writeActiveTimer(timer)
                true
            }
        }

    suspend fun saveActiveTimer(timer: ActiveTimer) = withContext(io) {
        mutex.withLock {
            if (_activeTimer.value?.sessionStartedAt == timer.sessionStartedAt) {
                writeActiveTimer(timer)
            }
        }
    }

    suspend fun discardTimer(sessionStartedAt: Long) = withContext(io) {
        mutex.withLock {
            if (_activeTimer.value?.sessionStartedAt == sessionStartedAt) {
                writeActiveTimer(null)
            }
        }
    }

    suspend fun finishTimer(completed: CompletedTimer): Long? = withContext(io) {
        mutex.withLock {
            val timer = _activeTimer.value ?: return@withLock null
            if (completed.seconds <= 0) return@withLock null
            val id = database.insertSession(
                taskId = timer.taskId,
                taskTitle = timer.taskTitle,
                colorIndex = timer.colorIndex,
                mode = timer.mode,
                startedAt = timer.sessionStartedAt,
                endedAt = completed.endedAt.coerceAtLeast(timer.sessionStartedAt),
                seconds = completed.seconds,
                dayKey = dayKeyOf(completed.endedAt.coerceAtLeast(timer.sessionStartedAt)),
                isManual = false,
            )
            _sessions.value = database.getSessions()
            writeActiveTimer(null)
            id
        }
    }

    suspend fun addManualSession(session: NewManualSession) = withContext(io) {
        mutex.withLock {
            database.insertManualSession(session)
            _sessions.value = database.getSessions()
        }
    }

    private fun writeActiveTimer(timer: ActiveTimer?) {
        if (timer == null) {
            prefs.edit().remove(KEY_ACTIVE_TIMER).commit()
        } else {
            val json = JSONObject()
                .put("taskId", timer.taskId)
                .put("taskTitle", timer.taskTitle)
                .put("colorIndex", timer.colorIndex)
                .put("mode", timer.mode.name)
                .put("targetSeconds", timer.targetSeconds)
                .put("accumulatedSeconds", timer.accumulatedSeconds)
                .put("anchorAt", timer.anchorAt)
                .put("sessionStartedAt", timer.sessionStartedAt)
            prefs.edit().putString(KEY_ACTIVE_TIMER, json.toString()).commit()
        }
        _activeTimer.value = timer
    }

    private fun readActiveTimer(): ActiveTimer? {
        val raw = prefs.getString(KEY_ACTIVE_TIMER, null) ?: return null
        return runCatching {
            val json = JSONObject(raw)
            ActiveTimer(
                taskId = json.getLong("taskId"),
                taskTitle = json.getString("taskTitle"),
                colorIndex = json.getInt("colorIndex").coerceIn(0, 7),
                mode = TimerMode.valueOf(json.getString("mode")),
                targetSeconds = json.getInt("targetSeconds").coerceAtLeast(0),
                accumulatedSeconds = json.getInt("accumulatedSeconds").coerceAtLeast(0),
                anchorAt = json.getLong("anchorAt").coerceAtLeast(0),
                sessionStartedAt = json.getLong("sessionStartedAt"),
            )
        }.getOrNull()
    }

    private companion object {
        const val PREFS_NAME = "tomato_focus_state"
        const val KEY_ACTIVE_TIMER = "active_timer"
    }
}
