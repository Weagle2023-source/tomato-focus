package com.tomato.focus.data

import android.content.Context
import com.tomato.focus.domain.ActiveTimer
import com.tomato.focus.domain.CompletedTimer
import com.tomato.focus.domain.FocusSegment
import com.tomato.focus.domain.FocusSession
import com.tomato.focus.domain.FocusTask
import com.tomato.focus.domain.NewManualSession
import com.tomato.focus.domain.TimerMode
import com.tomato.focus.domain.dayKeyOf
import com.tomato.focus.domain.taskColorCount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class FocusRepository private constructor(context: Context) {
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
                val id = database.insertTask(
                    title,
                    colorIndex.coerceIn(0, taskColorCount - 1),
                    estimatedMinutes,
                    now,
                    timerMode,
                )
                _tasks.value = database.getTasks()
                id
            }
        }

    suspend fun updateTask(taskId: Long, title: String, estimatedMinutes: Int, timerMode: TimerMode): Boolean =
        withContext(io) {
            mutex.withLock {
                if (_tasks.value.none { it.id == taskId && it.isActive }) return@withLock false
                val changed = database.updateTask(taskId, title, estimatedMinutes, timerMode)
                if (changed) _tasks.value = database.getTasks()
                changed
            }
        }

    suspend fun deleteTask(taskId: Long, deletedAt: Long): Boolean = withContext(io) {
        mutex.withLock {
            if (database.softDeleteTask(taskId, deletedAt)) {
                _tasks.value = database.getTasks()
                true
            } else {
                false
            }
        }
    }

    suspend fun startTimer(taskId: Long, now: Long): Boolean =
        withContext(io) {
            mutex.withLock {
                if (_activeTimer.value != null) return@withLock false
                val task = _tasks.value.firstOrNull { it.id == taskId && it.isActive } ?: return@withLock false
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
            val endedAt = completed.endedAt.coerceAtLeast(timer.sessionStartedAt)
            val segments = completed.segments.ifEmpty {
                listOf(FocusSegment(timer.sessionStartedAt, timer.sessionStartedAt + completed.seconds * 1000L))
            }
            val id = database.insertSession(
                taskId = timer.taskId,
                taskTitle = timer.taskTitle,
                colorIndex = timer.colorIndex,
                mode = timer.mode,
                startedAt = timer.sessionStartedAt,
                endedAt = endedAt,
                seconds = completed.seconds,
                dayKey = dayKeyOf(endedAt),
                isManual = false,
                segments = segments,
            )
            _sessions.value = database.getSessions()
            writeActiveTimer(null)
            id
        }
    }

    suspend fun addManualSession(session: NewManualSession, recordedAt: Long) = withContext(io) {
        mutex.withLock {
            database.insertManualSession(session, recordedAt)
            _sessions.value = database.getSessions()
        }
    }

    suspend fun deleteManualSession(sessionId: Long): Boolean = withContext(io) {
        mutex.withLock {
            if (!database.deleteManualSession(sessionId)) return@withLock false
            _sessions.value = database.getSessions()
            true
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
                .put("segments", encodeSegments(timer.segments))
            prefs.edit().putString(KEY_ACTIVE_TIMER, json.toString()).commit()
        }
        _activeTimer.value = timer
    }

    private fun readActiveTimer(): ActiveTimer? {
        val raw = prefs.getString(KEY_ACTIVE_TIMER, null) ?: return null
        return runCatching {
            val json = JSONObject(raw)
            val accumulatedSeconds = json.getInt("accumulatedSeconds").coerceAtLeast(0)
            val anchorAt = json.getLong("anchorAt").coerceAtLeast(0)
            val sessionStartedAt = json.getLong("sessionStartedAt")
            val storedSegments = decodeSegments(json.optJSONArray("segments"))
            val segments = if (storedSegments.isEmpty() && accumulatedSeconds > 0) {
                listOf(FocusSegment(sessionStartedAt, sessionStartedAt + accumulatedSeconds * 1000L))
            } else {
                storedSegments
            }
            ActiveTimer(
                taskId = json.getLong("taskId"),
                taskTitle = json.getString("taskTitle"),
                colorIndex = json.getInt("colorIndex").coerceIn(0, taskColorCount - 1),
                mode = TimerMode.valueOf(json.getString("mode")),
                targetSeconds = json.getInt("targetSeconds").coerceAtLeast(0),
                accumulatedSeconds = accumulatedSeconds,
                anchorAt = anchorAt,
                sessionStartedAt = sessionStartedAt,
                segments = segments,
            )
        }.getOrNull()
    }

    companion object {
        @Volatile
        private var instance: FocusRepository? = null

        fun getInstance(context: Context): FocusRepository =
            instance ?: synchronized(this) {
                instance ?: FocusRepository(context.applicationContext).also { instance = it }
            }

        const val PREFS_NAME = "tomato_focus_state"
        const val KEY_ACTIVE_TIMER = "active_timer"

        fun encodeSegments(segments: List<FocusSegment>): JSONArray {
            val array = JSONArray()
            segments.forEach { segment ->
                array.put(JSONArray().put(segment.startedAt).put(segment.endedAt))
            }
            return array
        }

        fun decodeSegments(array: JSONArray?): List<FocusSegment> {
            if (array == null) return emptyList()
            return buildList {
                for (index in 0 until array.length()) {
                    val pair = array.optJSONArray(index) ?: continue
                    if (pair.length() < 2) continue
                    val start = pair.optLong(0)
                    val end = pair.optLong(1)
                    if (start > 0L && end > start) add(FocusSegment(start, end))
                }
            }
        }
    }
}
