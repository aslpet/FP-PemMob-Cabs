package com.example.fp_cabs

import android.content.res.Resources
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider
import com.example.fp_cabs.data.local.ThemePreferenceManager.ThemeMode
import com.example.fp_cabs.ui.components.LaunchOverlay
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

        // Hanya saat aplikasi benar-benar baru dibuka: bukan saat layar diputar atau dipulihkan sistem,
        // dan bukan sebelum onboarding, yang sudah diawali logo berjalan yang sama.
        val showLaunch = savedInstanceState == null && authViewModel.isOnboardingSeen
        if (showLaunch && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // LaunchOverlay menggambar logo yang sama di tempat yang sama, jadi splash sistem langsung
            // dilepas. Animasi bawaannya memudarkan logo dulu sehingga terlihat berkedip.
            splashScreen.setOnExitAnimationListener { it.remove() }
        }

        setContent {
            var launching by rememberSaveable { mutableStateOf(showLaunch) }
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

            // Splash sistem berikutnya memakai tema yang dipilih di aplikasi, bukan tema HP.
            LaunchedEffect(themeMode) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    splashScreen.setSplashScreenTheme(
                        when (themeMode) {
                            ThemeMode.LIGHT -> R.style.Theme_FP_Cabs_SplashLight
                            ThemeMode.DARK -> R.style.Theme_FP_Cabs_SplashDark
                            else -> Resources.ID_NULL
                        }
                    )
                }
            }

            // Host di luar CabsTheme supaya animasi ganti tema bisa memotret tampilan dengan warna lama.
            ThemeRevealHost {
                CabsTheme(themeMode = themeMode) {
                    Box {
                        AppNavGraph(authViewModel = authViewModel)
                        if (launching) LaunchOverlay(onFinished = { launching = false })
                    }
                }
            }
        }
    }
}
