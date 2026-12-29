package com.prashna.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prashna.app.core.network.NetworkMonitor
import com.prashna.app.core.preferences.AppPreferences
import com.prashna.app.core.preferences.ThemeMode
import com.prashna.app.core.theme.PrashnaTheme
import com.prashna.app.navigation.PrashnaNavHost
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var appPreferences: AppPreferences
    @Inject lateinit var networkMonitor: NetworkMonitor

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val themeMode by appPreferences.themeMode.collectAsStateWithLifecycle(
                initialValue = ThemeMode.SYSTEM,
            )
            val isOnline by networkMonitor.isOnline.collectAsStateWithLifecycle()

            PrashnaTheme(themeMode = themeMode) {
                PrashnaNavHost(isOnline = isOnline)
            }
        }
    }
}
