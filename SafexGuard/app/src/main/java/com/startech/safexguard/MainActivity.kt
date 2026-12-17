package com.startech.safexguard

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen

class MainActivity : ComponentActivity() {
    private var ready = false

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        // Splash is shown for ~2 seconds on every cold start
        splash.setKeepOnScreenCondition { !ready }
        if (savedInstanceState == null) Handler(Looper.getMainLooper()).postDelayed({ ready = true }, 2000)
        else ready = true

        setContent { SafexTheme { AppRoot() } }
    }
}

@Composable
fun SafexTheme(content: @Composable () -> Unit) {
    val scheme = if (isSystemInDarkTheme()) darkColorScheme(
        primary = Color(0xFF64B5F6), onPrimary = Color(0xFF0B1F3A),
        background = Color(0xFF0B1F3A), surface = Color(0xFF0B1F3A),
        surfaceContainerHighest = Color(0xFF16305A), error = Color(0xFFEF5350)
    ) else lightColorScheme(
        primary = Color(0xFF1E88E5), background = Color.White, surface = Color.White,
        surfaceContainerHighest = Color(0xFFEAF1FA), error = Color(0xFFC62828)
    )
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun AppRoot() {
    val ctx = LocalContext.current
    // null = still loading, "" = no number saved (setup), otherwise the saved panel number
    val panel by remember { ctx.panelFlow() }.collectAsState(initial = null)
    var inSettings by rememberSaveable { mutableStateOf(false) }

    when {
        panel == null -> Box(Modifier.fillMaxSize())
        panel == "" -> { inSettings = false; SetupScreen() }
        inSettings -> SettingsScreen(panel!!, onBack = { inSettings = false })
        else -> ControlScreen(panel!!, onSettings = { inSettings = true })
    }
}
