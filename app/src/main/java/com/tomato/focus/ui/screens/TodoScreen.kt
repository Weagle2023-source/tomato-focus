package com.tomato.focus.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomato.focus.FocusUiState
import com.tomato.focus.domain.ActiveTimer
import com.tomato.focus.domain.FocusTask
import com.tomato.focus.domain.TimerMode
import com.tomato.focus.domain.dayKeyOf
import com.tomato.focus.domain.displaySeconds
import com.tomato.focus.domain.formatClock
import com.tomato.focus.domain.formatDuration
import com.tomato.focus.ui.theme.CardWhite
import com.tomato.focus.ui.theme.Coral
import com.tomato.focus.ui.theme.HairLine
import com.tomato.focus.ui.theme.MutedInk
import com.tomato.focus.ui.theme.SoftCoral
import com.tomato.focus.ui.theme.SoftPeach
import com.tomato.focus.ui.theme.WarmBackground
import com.tomato.focus.ui.theme.paletteColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoScreen(
    state: FocusUiState,
    now: Long,
    onToggleTask: (FocusTask) -> Unit,
    onStartTask: (FocusTask) -> Unit,
    onOpenActive: () -> Unit,
    onAddTask: (String, Int, Int, TimerMode) -> Unit,
    showAddSheet: Boolean,
    onShowAddSheet: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val todayKey = remember(now / 60_000L) { dayKeyOf(now) }
    val todaySeconds = remember(state.sessions, todayKey) {
        state.sessions.filter { it.dayKey == todayKey }.sumOf { it.seconds.toLong() }
    }
    val pending = remember(state.tasks) { state.tasks.filter { !it.isCompleted } }
    val completed = remember(state.tasks) { state.tasks.filter { it.isCompleted } }

    Column(modifier = modifier.fillMaxSize()) {
        TodoHeader(todaySeconds = todaySeconds)

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.activeTimer?.let { active ->
                item(key = "active_banner") {
                    ActiveTimerBanner(timer = active, now = now, onClick = onOpenActive)
                }
            }

            if (state.ready && state.tasks.isEmpty()) {
                item(key = "empty") {
                    EmptyTodo(onAdd = { onShowAddSheet(true) })
                }
            }

            if (pending.isNotEmpty()) {
                item(key = "pending_label") {
                    SectionLabel("进行中", "${pending.size} 项")
                }
            }
            items(pending, key = { "task_${it.id}" }) { task ->
                val active = state.activeTimer
                TaskCard(
                    task = task,
                    isActive = active?.taskId == task.id,
                    activeIsRunning = active?.taskId == task.id && active.isRunning,
                    onToggle = { onToggleTask(task) },
                    onStart = { if (active?.taskId == task.id) onOpenActive() else onStartTask(task) },
                )
            }

            if (completed.isNotEmpty()) {
                item(key = "completed_label") {
                    Spacer(modifier = Modifier.height(4.dp))
                    SectionLabel("已完成", "${completed.size} 项")
                }
                items(completed, key = { "task_${it.id}" }) { task ->
                    TaskCard(
                        task = task,
                        isActive = false,
                        activeIsRunning = false,
                        onToggle = { onToggleTask(task) },
                        onStart = {},
                    )
                }
            }
        }
    }

    if (showAddSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { onShowAddSheet(false) },
            sheetState = sheetState,
            containerColor = WarmBackground,
            shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(top = 12.dp, bottom = 4.dp)
                        .size(width = 42.dp, height = 5.dp)
                        .background(HairLine, CircleShape),
                )
            },
        ) {
            AddTaskSheet(
                onDismiss = { onShowAddSheet(false) },
                onAdd = { title, color, minutes, mode ->
                    onAddTask(title, color, minutes, mode)
                    onShowAddSheet(false)
                },
            )
        }
    }
}

@Composable
private fun TodoHeader(todaySeconds: Long) {
    val dateLabel = remember {
        SimpleDateFormat("M月d日 EEEE", Locale.CHINA).format(Date())
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "待办",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MutedInk,
            )
        }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = SoftPeach,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.End,
            ) {
                Text("今日专注", style = MaterialTheme.typography.labelMedium, color = MutedInk)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (todaySeconds > 0) formatDuration(todaySeconds) else "还未开始",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFF8C5A2B),
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(title: String, trailing: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        Spacer(modifier = Modifier.width(8.dp))
        Text(trailing, style = MaterialTheme.typography.bodySmall, color = MutedInk)
    }
}

@Composable
private fun ActiveTimerBanner(timer: ActiveTimer, now: Long, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFFFFEAE4),
        border = BorderStroke(1.dp, Color(0xFFFFD4C9)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(Coral, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, tint = Color.White, modifier = Modifier.size(21.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (timer.isRunning) "正在专注" else "专注已暂停",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFF8C2C22),
                )
                Text(
                    text = timer.taskTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF98625A),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = formatClock(timer.displaySeconds(now)),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Coral,
            )
            Spacer(modifier = Modifier.width(2.dp))
            Icon(Icons.Rounded.KeyboardArrowRight, contentDescription = "进入计时页面", tint = Coral)
        }
    }
}

@Composable
private fun TaskCard(
    task: FocusTask,
    isActive: Boolean,
    activeIsRunning: Boolean,
    onToggle: () -> Unit,
    onStart: () -> Unit,
) {
    val color = paletteColors.getOrElse(task.colorIndex) { paletteColors.first() }
    val cardColor = if (task.isCompleted) Color(0xFFFCF6F2) else CardWhite
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardColor,
        border = if (isActive) BorderStroke(1.5.dp, Coral.copy(alpha = 0.55f)) else BorderStroke(1.dp, HairLine),
        shadowElevation = if (task.isCompleted) 0.dp else 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 82.dp)
                .padding(start = 8.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onToggle, modifier = Modifier.size(44.dp)) {
                Box(
                    modifier = Modifier
                        .size(23.dp)
                        .background(if (task.isCompleted) Color(0xFF6AAA86) else Color.Transparent, CircleShape)
                        .border(
                            width = if (task.isCompleted) 0.dp else 1.8.dp,
                            color = if (task.isCompleted) Color.Transparent else color.copy(alpha = 0.8f),
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (task.isCompleted) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = "标记为未完成",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(4.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 2.dp),
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else null,
                    ),
                    color = if (task.isCompleted) MutedInk else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(if (task.isCompleted) MutedInk.copy(alpha = 0.5f) else color, CircleShape),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = if (task.timerMode == TimerMode.COUNTDOWN) Icons.Outlined.Schedule else Icons.Outlined.TrendingUp,
                        contentDescription = null,
                        tint = MutedInk,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = when {
                            task.isCompleted -> "已完成"
                            task.timerMode == TimerMode.COUNTDOWN -> "${task.estimatedMinutes} 分钟倒计时"
                            else -> "正计时 · 按实际用时记录"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedInk,
                        maxLines = 1,
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            if (!task.isCompleted) {
                Surface(
                    onClick = onStart,
                    shape = RoundedCornerShape(50),
                    color = if (isActive) Coral else SoftCoral,
                    contentColor = if (isActive) Color.White else Coral,
                ) {
                    Row(
                        modifier = Modifier.padding(start = 11.dp, end = 14.dp, top = 9.dp, bottom = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (isActive) Icons.Outlined.Schedule else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = when {
                                !isActive -> "开始"
                                activeIsRunning -> "查看"
                                else -> "继续"
                            },
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyTodo(onAdd: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 64.dp, bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(112.dp)
                .background(SoftCoral, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(Coral, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(34.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(26.dp))
        Text("今天想专注做什么？", style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "添加一个待办，点开始就能进入专注计时",
            style = MaterialTheme.typography.bodyMedium,
            color = MutedInk,
        )
        Spacer(modifier = Modifier.height(22.dp))
        OutlinedButton(
            onClick = onAdd,
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, Coral.copy(alpha = 0.5f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Coral),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text("新建待办")
        }
    }
}

@Composable
private fun AddTaskSheet(
    onDismiss: () -> Unit,
    onAdd: (String, Int, Int, TimerMode) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var colorIndex by rememberSaveable { mutableStateOf(0) }
    var modeName by rememberSaveable { mutableStateOf(TimerMode.COUNTDOWN.name) }
    var minutesText by rememberSaveable { mutableStateOf("25") }
    val mode = TimerMode.valueOf(modeName)
    val minutes = minutesText.toIntOrNull()
    val titleValid = title.trim().isNotEmpty() && title.trim().length <= 40
    val minutesValid = mode == TimerMode.STOPWATCH || minutes != null && minutes in 1..1440
    val canSave = titleValid && minutesValid

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding()
            .padding(start = 22.dp, end = 22.dp, bottom = 22.dp),
    ) {
        Text("新建待办", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(6.dp))
        Text("给要做的事起个名字，选一种计时方式", style = MaterialTheme.typography.bodyMedium, color = MutedInk)
        Spacer(modifier = Modifier.height(20.dp))

        Text("任务名称", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = title,
            onValueChange = { if (it.length <= 40) title = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("例如：背 30 个单词", color = MutedInk.copy(alpha = 0.8f)) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            supportingText = { Text("${title.trim().length}/40") },
        )

        Spacer(modifier = Modifier.height(10.dp))
        Text("标记颜色", style = MaterialTheme.typography.labelLarge)
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            paletteColors.forEachIndexed { index, color ->
                val selected = colorIndex == index
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(if (selected) color.copy(alpha = 0.18f) else Color.Transparent, CircleShape)
                        .border(1.5.dp, if (selected) color else Color.Transparent, CircleShape)
                        .clickable { colorIndex = index },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .background(color, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = "已选择此颜色",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        Text("计时方式", style = MaterialTheme.typography.labelLarge)
        Spacer(modifier = Modifier.height(9.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ModeChoice(
                title = "倒计时",
                subtitle = "到点自动完成",
                icon = Icons.Outlined.Schedule,
                selected = mode == TimerMode.COUNTDOWN,
                modifier = Modifier.weight(1f),
                onClick = { modeName = TimerMode.COUNTDOWN.name },
            )
            ModeChoice(
                title = "正计时",
                subtitle = "自由计时，随时结束",
                icon = Icons.Outlined.TrendingUp,
                selected = mode == TimerMode.STOPWATCH,
                modifier = Modifier.weight(1f),
                onClick = { modeName = TimerMode.STOPWATCH.name },
            )
        }

        if (mode == TimerMode.COUNTDOWN) {
            Spacer(modifier = Modifier.height(18.dp))
            Text("预计专注时长", style = MaterialTheme.typography.labelLarge)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = minutesText,
                    onValueChange = { value ->
                        val digits = value.filter(Char::isDigit).take(4)
                        minutesText = digits
                    },
                    modifier = Modifier.width(142.dp),
                    singleLine = true,
                    suffix = { Text("分钟") },
                    isError = !minutesValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(16.dp),
                )
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(25, 45, 60).forEach { preset ->
                        val selected = minutes == preset
                        Surface(
                            onClick = { minutesText = preset.toString() },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) SoftCoral else CardWhite,
                            border = BorderStroke(1.dp, if (selected) Coral.copy(alpha = 0.45f) else HairLine),
                        ) {
                            Text(
                                text = preset.toString(),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 10.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) Coral else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (!minutesValid) {
                Text(
                    "请输入 1–1440 之间的分钟数",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        } else {
            Spacer(modifier = Modifier.height(16.dp))
            Surface(shape = RoundedCornerShape(14.dp), color = SoftPeach) {
                Text(
                    "从 00:00 开始向上计时，点击“完成”时按实际用时记入统计。",
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF8C5A2B),
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        HorizontalDivider(color = HairLine)
        Spacer(modifier = Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, HairLine),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
            ) {
                Text("取消")
            }
            Button(
                onClick = { onAdd(title.trim(), colorIndex, minutes ?: 25, mode) },
                enabled = canSave,
                modifier = Modifier
                    .weight(1.6f)
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Coral,
                    contentColor = Color.White,
                    disabledContainerColor = SoftCoral,
                    disabledContentColor = Coral.copy(alpha = 0.45f),
                ),
            ) {
                Text("保存待办", style = MaterialTheme.typography.labelLarge)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun ModeChoice(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) SoftCoral else CardWhite,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) Coral.copy(alpha = 0.65f) else HairLine),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = if (selected) Coral else MutedInk, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) Coral else MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = if (selected) Color(0xFF98625A) else MutedInk,
                maxLines = 1,
            )
        }
    }
}
