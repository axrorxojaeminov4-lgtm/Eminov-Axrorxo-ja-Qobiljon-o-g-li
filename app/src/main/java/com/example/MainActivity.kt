package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.LexiViewModel
import com.example.ui.navigation.LexiApp
import com.example.ui.theme.LexiMasterTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: LexiViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            LexiMasterTheme(themeMode = state.settings.themeMode) {
                LexiApp(viewModel = viewModel)
            }
        }
    }
}
