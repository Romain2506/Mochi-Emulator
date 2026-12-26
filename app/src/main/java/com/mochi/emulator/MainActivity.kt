package com.mochi.emulator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.core.view.WindowCompat
import com.mochi.emulator.designsystem.theme.MochiTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Enable edge-to-edge display
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            MochiTheme {
                Surface(
                    modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MochiNavHost(viewModel)
                }
            }
        }
    }
}

@Composable
fun MochiNavHost(viewModel: MainViewModel) {
    // Navigation will be implemented here
    // For now, show home screen
    HomeScreen(onGameClick = { /* TODO */ })
}

@Composable
fun HomeScreen(onGameClick: (String) -> Unit) {
    com.mochi.emulator.features.home.HomeScreen(onGameClick = { onGameClick(it.id.toString()) })
}

@Composable
fun LibraryScreen(onGameClick: (String) -> Unit) {
    com.mochi.emulator.features.library.LibraryScreen(onGameClick = { onGameClick(it.id.toString()) })
}

@Composable
fun SettingsScreen() {
    com.mochi.emulator.features.settings.SettingsScreen()
}

@Composable
fun ThemesScreen() {
    com.mochi.emulator.features.themes.ThemesScreen()
}

@HiltViewModel
class MainViewModel @Inject constructor() : androidx.lifecycle.ViewModel() {
    // Main view model for navigation state
}