package com.tomato.focus.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.tomato.focus.FocusUiState
import com.tomato.focus.FocusViewModel
import com.tomato.focus.ui.screens.StatsScreen
import com.tomato.focus.ui.screens.TimerScreen
import com.tomato.focus.ui.screens.TodoScreen
import com.tomato.focus.ui.theme.CardWhite
import com.tomato.focus.ui.theme.Coral
import com.tomato.focus.ui.theme.HairLine
import com.tomato.focus.ui.theme.MutedInk
import com.tomato.focus.ui.theme.SoftCoral
import com.tomato.focus.ui.theme.WarmBackground
import kotlinx.coroutines.delay

@Composable
fun TomatoApp(state: FocusUiState, viewModel: FocusViewModel) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var timerOpen by rememberSaveable { mutableStateOf(false) }
    var showAddSheet by rememberSaveable { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var openedSessionAt by remember { mutableLongStateOf(-1L) }
    val active = state.activeTimer
    val finished = state.lastFinished
    val timerVisible = timerOpen && (active != null || finished != null)
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message = message)
        }
    }

    val heartbeatActive = active?.isRunning == true
    LaunchedEffect(heartbeatActive) {
        while (true) {
            now = System.currentTimeMillis()
            if (heartbeatActive) {
                viewModel.tick(now)
                delay(250L)
            } else {
                delay(1000L)
            }
        }
    }

    LaunchedEffect(active?.sessionStartedAt, state.ready) {
        if (state.ready && active != null && openedSessionAt != active.sessionStartedAt) {
            openedSessionAt = active.sessionStartedAt
            timerOpen = true
            showAddSheet = false
        }
    }

    LaunchedEffect(timerOpen, state.ready, active, finished) {
        if (timerOpen && state.ready && active == null && finished == null) {
            timerOpen = false
        }
    }

    BackHandler(enabled = !timerVisible && selectedTab != 0) {
        selectedTab = 0
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = WarmBackground,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (!timerVisible) {
                BottomBar(
                    selectedTab = selectedTab,
                    onSelect = { selectedTab = it },
                )
            }
        },
        floatingActionButtonPosition = FabPosition.End,
        floatingActionButton = {
            if (!timerVisible && selectedTab == 0) {
                FloatingActionButton(
                    onClick = { showAddSheet = true },
                    shape = RoundedCornerShape(19.dp),
                    containerColor = Coral,
                    contentColor = Color.White,
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 4.dp,
                        pressedElevation = 2.dp,
                    ),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "新建待办")
                }
            }
        },
    ) { innerPadding ->
        when {
            timerVisible -> {
                TimerScreen(
                    activeTimer = active,
                    finished = finished,
                    now = now,
                    onPause = viewModel::pauseTimer,
                    onResume = viewModel::resumeTimer,
                    onFinish = viewModel::finishTimer,
                    onDiscard = viewModel::discardTimer,
                    onBack = { timerOpen = false },
                    onDismissFinished = viewModel::dismissFinished,
                    onViewStats = {
                        viewModel.dismissFinished()
                        timerOpen = false
                        selectedTab = 1
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                )
            }
            selectedTab == 0 -> {
                TodoScreen(
                    state = state,
                    now = now,
                    onStartTask = viewModel::startTimer,
                    onOpenActive = { timerOpen = true },
                    onAddTask = viewModel::addTask,
                    onUpdateTask = viewModel::updateTask,
                    onDeleteTask = viewModel::deleteTask,
                    showAddSheet = showAddSheet,
                    onShowAddSheet = { showAddSheet = it },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                )
            }
            else -> {
                StatsScreen(
                    sessions = state.sessions,
                    tasks = state.tasks,
                    now = now,
                    onAddManual = viewModel::addManualSession,
                    onRemoveManual = viewModel::removeManualSession,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                )
            }
        }
    }
}

@Composable
private fun BottomBar(selectedTab: Int, onSelect: (Int) -> Unit) {
    Surface(
        color = CardWhite,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        shadowElevation = 10.dp,
        border = BorderStroke(0.6.dp, HairLine.copy(alpha = 0.8f)),
    ) {
        NavigationBar(
            containerColor = Color.Transparent,
            tonalElevation = 0.dp,
        ) {
            val itemColors = NavigationBarItemDefaults.colors(
                selectedIconColor = Coral,
                selectedTextColor = Coral,
                indicatorColor = SoftCoral,
                unselectedIconColor = MutedInk,
                unselectedTextColor = MutedInk,
            )
            NavigationBarItem(
                selected = selectedTab == 0,
                onClick = { onSelect(0) },
                icon = {
                    Icon(
                        imageVector = if (selectedTab == 0) Icons.Rounded.FormatListBulleted else Icons.Outlined.FormatListBulleted,
                        contentDescription = null,
                    )
                },
                label = { Text("待办", style = MaterialTheme.typography.labelMedium) },
                colors = itemColors,
            )
            NavigationBarItem(
                selected = selectedTab == 1,
                onClick = { onSelect(1) },
                icon = {
                    Icon(
                        imageVector = if (selectedTab == 1) Icons.Rounded.PieChart else Icons.Outlined.PieChart,
                        contentDescription = null,
                    )
                },
                label = { Text("统计", style = MaterialTheme.typography.labelMedium) },
                colors = itemColors,
            )
        }
    }
}
