package com.fitpulse.planner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitpulse.planner.ui.FitPulseApp
import com.fitpulse.planner.ui.FitPulseViewModel
import com.fitpulse.planner.ui.theme.FitPulseTheme
import com.fitpulse.planner.ui.theme.FitPulseThemeBackground

class MainActivity : ComponentActivity() {
    private val viewModel: FitPulseViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.refreshToday()
        setContent {
            val ready by viewModel.ready.collectAsStateWithLifecycle()
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val themePalette by viewModel.themePalette.collectAsStateWithLifecycle()
            val backgroundVersion by viewModel.themeBackgroundVersion.collectAsStateWithLifecycle()
            FitPulseTheme(mode = themeMode, palette = themePalette) {
                FitPulseThemeBackground(version = backgroundVersion) {
                    FitPulseApp(viewModel = viewModel, ready = ready)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshToday()
    }
}
