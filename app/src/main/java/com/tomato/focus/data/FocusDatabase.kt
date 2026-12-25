package com.tomato.focus.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.tomato.focus.domain.FocusSegment
import com.tomato.focus.domain.FocusSession
import com.tomato.focus.domain.FocusTask
import com.tomato.focus.domain.NewManualSession
import com.tomato.focus.domain.TimerMode
import org.json.JSONArray

class FocusDatabase(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE tasks (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                color_index INTEGER NOT NULL,
                estimated_minutes INTEGER NOT NULL,
                created_at INTEGER NOT NULL,
                completed_at INTEGER,
                timer_mode TEXT NOT NULL DEFAULT 'COUNTDOWN',
                deleted_at INTEGER
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE sessions (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                task_id INTEGER,
                task_title TEXT NOT NULL,
                color_index INTEGER NOT NULL,
                mode TEXT NOT NULL,
                started_at INTEGER NOT NULL,
                ended_at INTEGER NOT NULL,
                seconds INTEGER NOT NULL,
                day_key TEXT NOT NULL,
                is_manual INTEGER NOT NULL DEFAULT 0,
                segments_json TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX index_sessions_day ON sessions(day_key)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE tasks ADD COLUMN deleted_at INTEGER")
            db.execSQL("ALTER TABLE sessions ADD COLUMN segments_json TEXT NOT NULL DEFAULT ''")
        }
    }

    fun getTasks(): List<FocusTask> {
        val result = ArrayList<FocusTask>()
        readableDatabase.rawQuery(
            """
            SELECT id, title, color_index, estimated_minutes, created_at, completed_at, timer_mode, deleted_at
            FROM tasks
            ORDER BY CASE WHEN completed_at IS NULL AND deleted_at IS NULL THEN 0 ELSE 1 END,
                created_at DESC, id DESC
            """.trimIndent(),
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += FocusTask(
                    id = cursor.long("id"),
                    title = cursor.string("title"),
                    colorIndex = cursor.int("color_index"),
                    estimatedMinutes = cursor.int("estimated_minutes"),
                    createdAt = cursor.long("created_at"),
                    completedAt = cursor.nullableLong("completed_at"),
                    timerMode = runCatching { TimerMode.valueOf(cursor.string("timer_mode")) }
                        .getOrDefault(TimerMode.COUNTDOWN),
                    deletedAt = cursor.nullableLong("deleted_at"),
                )
            }
        }
        return result
    }

    fun insertTask(
        title: String,
        colorIndex: Int,
        estimatedMinutes: Int,
        createdAt: Long,
        timerMode: TimerMode,
    ): Long {
        val values = ContentValues().apply {
            put("title", title)
            put("color_index", colorIndex)
            put("estimated_minutes", estimatedMinutes)
            put("created_at", createdAt)
            put("timer_mode", timerMode.name)
        }
        return writableDatabase.insertOrThrow("tasks", null, values)
    }

    fun updateTask(id: Long, title: String, estimatedMinutes: Int, timerMode: TimerMode): Boolean {
        val values = ContentValues().apply {
            put("title", title)
            put("estimated_minutes", estimatedMinutes)
            put("timer_mode", timerMode.name)
        }
        return writableDatabase.update("tasks", values, "id = ?", arrayOf(id.toString())) > 0
    }

    fun softDeleteTask(id: Long, deletedAt: Long): Boolean {
        val values = ContentValues().apply { put("deleted_at", deletedAt) }
        return writableDatabase.update(
            "tasks",
            values,
            "id = ? AND completed_at IS NULL AND deleted_at IS NULL",
            arrayOf(id.toString()),
        ) > 0
    }

    fun getSessions(): List<FocusSession> {
        val result = ArrayList<FocusSession>()
        readableDatabase.rawQuery(
            """
            SELECT id, task_id, task_title, color_index, mode, started_at, ended_at, seconds, day_key, is_manual, segments_json
            FROM sessions
            ORDER BY ended_at DESC, id DESC
            """.trimIndent(),
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += FocusSession(
                    id = cursor.long("id"),
                    taskId = cursor.nullableLong("task_id"),
                    taskTitle = cursor.string("task_title"),
                    colorIndex = cursor.int("color_index"),
                    mode = runCatching { TimerMode.valueOf(cursor.string("mode")) }.getOrDefault(TimerMode.COUNTDOWN),
                    startedAt = cursor.long("started_at"),
                    endedAt = cursor.long("ended_at"),
                    seconds = cursor.int("seconds"),
                    dayKey = cursor.string("day_key"),
                    isManual = cursor.int("is_manual") != 0,
                    segments = parseSegments(cursor.getStringOrEmpty("segments_json")),
                )
            }
        }
        return result
    }

    fun insertSession(
        taskId: Long?,
        taskTitle: String,
        colorIndex: Int,
        mode: TimerMode,
        startedAt: Long,
        endedAt: Long,
        seconds: Int,
        dayKey: String,
        isManual: Boolean,
        segments: List<FocusSegment> = emptyList(),
    ): Long {
        val values = ContentValues().apply {
            if (taskId == null) putNull("task_id") else put("task_id", taskId)
            put("task_title", taskTitle)
            put("color_index", colorIndex)
            put("mode", mode.name)
            put("started_at", startedAt)
            put("ended_at", endedAt)
            put("seconds", seconds)
            put("day_key", dayKey)
            put("is_manual", if (isManual) 1 else 0)
            put("segments_json", encodeSegments(segments))
        }
        return writableDatabase.insertOrThrow("sessions", null, values)
    }

    fun insertManualSession(session: NewManualSession, recordedAt: Long): Long = insertSession(
        taskId = session.taskId,
        taskTitle = session.title,
        colorIndex = session.colorIndex,
        mode = TimerMode.COUNTDOWN,
        startedAt = recordedAt,
        endedAt = recordedAt,
        seconds = session.seconds,
        dayKey = session.dayKey,
        isManual = true,
    )

    fun deleteManualSession(sessionId: Long): Boolean = writableDatabase.delete(
        "sessions",
        "id = ? AND is_manual = 1",
        arrayOf(sessionId.toString()),
    ) > 0

    private fun Cursor.string(column: String): String = getString(getColumnIndexOrThrow(column))

    private fun Cursor.int(column: String): Int = getInt(getColumnIndexOrThrow(column))

    private fun Cursor.long(column: String): Long = getLong(getColumnIndexOrThrow(column))

    private fun Cursor.nullableLong(column: String): Long? {
        val index = getColumnIndexOrThrow(column)
        return if (isNull(index)) null else getLong(index)
    }

    private fun Cursor.getStringOrEmpty(column: String): String {
        val index = getColumnIndexOrThrow(column)
        return if (isNull(index)) "" else getString(index)
    }

    private companion object {
        const val DATABASE_NAME = "tomato_focus.db"
        const val DATABASE_VERSION = 2

        fun encodeSegments(segments: List<FocusSegment>): String {
            if (segments.isEmpty()) return ""
            val array = JSONArray()
            segments.forEach { segment ->
                array.put(JSONArray().put(segment.startedAt).put(segment.endedAt))
            }
            return array.toString()
        }

        fun parseSegments(raw: String): List<FocusSegment> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val array = JSONArray(raw)
                buildList {
                    for (index in 0 until array.length()) {
                        val pair = array.optJSONArray(index) ?: continue
                        if (pair.length() < 2) continue
                        val start = pair.getLong(0)
                        val end = pair.getLong(1)
                        if (start > 0L && end > start) add(FocusSegment(start, end))
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
