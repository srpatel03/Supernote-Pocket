package com.sunny.supernotepocket

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import com.sunny.supernotepocket.ui.NoteViewerScreen
import com.sunny.supernotepocket.ui.NoteViewerViewModel
import com.sunny.supernotepocket.ui.theme.SupernotePocketTheme
import com.sunny.supernotepocket.ui.theme.isAppInDarkTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!Python.isStarted()) {
            Python.start(AndroidPlatform(this))
        }

        enableEdgeToEdge()

        setContent {
            val viewModel: NoteViewerViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsState()
            val useDarkTheme = isAppInDarkTheme(uiState.themeMode)

            LaunchedEffect(useDarkTheme) {
                if (useDarkTheme) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                    )
                }
            }

            SupernotePocketTheme(themeMode = uiState.themeMode) {
                NoteViewerScreen(viewModel = viewModel)
            }
        }
    }
}
