package com.example.fp_cabs

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.lifecycle.ViewModelProvider
import com.example.fp_cabs.data.local.ThemePreferenceManager.ThemeMode
import com.example.fp_cabs.ui.navigation.AppNavGraph
import com.example.fp_cabs.ui.theme.CabsTheme
import com.example.fp_cabs.ui.theme.ThemeRevealHost
import com.example.fp_cabs.viewmodel.AuthViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        val app = application as CabsApp
        val authViewModel = ViewModelProvider(this, app.viewModelFactory)[AuthViewModel::class.java]

        setContent {
            val themeMode by authViewModel.themeMode.observeAsState(ThemeMode.SYSTEM)
            val isDark = when (themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                else -> isSystemInDarkTheme()
            }

            // Ikon status bar mengikuti tema aplikasi, bukan tema sistem (penting saat tema dipilih manual).
            DisposableEffect(isDark) {
                val style = if (isDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                }
                onDispose { }
            }

            // Host di luar CabsTheme supaya animasi ganti tema bisa memotret tampilan dengan warna lama.
            ThemeRevealHost {
                CabsTheme(themeMode = themeMode) {
                    AppNavGraph(authViewModel = authViewModel)
                }
            }
        }
    }
}
