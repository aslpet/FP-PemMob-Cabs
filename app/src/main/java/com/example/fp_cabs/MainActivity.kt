package com.example.fp_cabs

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.lifecycle.ViewModelProvider
import com.example.fp_cabs.data.local.ThemePreferenceManager.ThemeMode
import com.example.fp_cabs.ui.navigation.AppNavGraph
import com.example.fp_cabs.ui.theme.CabsTheme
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
            CabsTheme(themeMode = themeMode) {
                AppNavGraph(authViewModel = authViewModel)
            }
        }
    }
}
