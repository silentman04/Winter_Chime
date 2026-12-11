package com.manuv.winterchime

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.manuv.winterchime.data.ChimePreferences
import com.manuv.winterchime.data.ChimeSettings
import com.manuv.winterchime.ui.ChimeScreen
import com.manuv.winterchime.ui.theme.WinterChimeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val prefs = remember { ChimePreferences(applicationContext) }
            val settings by prefs.settingsFlow.collectAsStateWithLifecycle(
                initialValue = ChimeSettings()
            )

            WinterChimeTheme(
                themeMode = settings.themeMode,
                useDynamicColor = settings.useDynamicColor
            ) {
                ChimeScreen(
                    settings = settings,
                    prefs = prefs
                )
            }
        }
    }
}
