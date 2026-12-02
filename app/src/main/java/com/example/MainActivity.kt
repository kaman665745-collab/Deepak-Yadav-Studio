package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.StudioPreferences
import com.example.data.remote.configureAppCheck
import com.example.ui.navigation.MayaAppRoot
import com.example.ui.theme.MayaStudioTheme
import com.example.ui.theme.StudioThemeMode

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            val prefs = remember { StudioPreferences(applicationContext) }
            val prefsState by prefs.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = com.example.data.local.StudioPreferencesState()
            )
            MayaStudioTheme(themeMode = prefsState.themeMode) {
                MayaAppRoot()
            }
        }
    }
}
