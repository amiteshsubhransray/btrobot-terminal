package com.example.btrobotterminal

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.btrobotterminal.ui.SettingsScreen
import com.example.btrobotterminal.ui.TerminalScreen
import com.example.btrobotterminal.ui.theme.BtRobotTheme

private enum class Screen { Terminal, Settings }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { BtRobotTheme { AppRoot() } }
    }
}

@Composable
private fun AppRoot() {
    var screen by rememberSaveable { mutableStateOf(Screen.Terminal) }
    BackHandler(enabled = screen != Screen.Terminal) { screen = Screen.Terminal }
    when (screen) {
        Screen.Terminal -> TerminalScreen(onOpenSettings = { screen = Screen.Settings })
        Screen.Settings -> SettingsScreen(onBack = { screen = Screen.Terminal })
    }
}
