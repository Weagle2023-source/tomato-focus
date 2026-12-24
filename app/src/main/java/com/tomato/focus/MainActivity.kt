package com.tomato.focus

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tomato.focus.ui.TomatoApp
import com.tomato.focus.ui.theme.TomatoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TomatoTheme {
                val focusViewModel: FocusViewModel = viewModel()
                val state by focusViewModel.ui.collectAsStateWithLifecycle()
                TomatoApp(state = state, viewModel = focusViewModel)
            }
        }
    }
}
