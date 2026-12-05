package com.devmode.unlocker.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.devmode.unlocker.viewmodel.AppScreen
import com.devmode.unlocker.viewmodel.MainViewModel

@Composable
fun MainNavigation(viewModel: MainViewModel = viewModel()) {
    val currentScreen by viewModel.currentScreen.collectAsState()

    when (currentScreen) {
        AppScreen.DEVICE_SCAN -> DeviceScanScreen(viewModel)
        AppScreen.ACCESSIBILITY_SETUP -> AccessibilitySetupScreen(viewModel)
        AppScreen.AUTOMATION_RUNNING -> AutomationScreen(viewModel)
        AppScreen.MANUAL_INSTRUCTIONS -> ManualInstructionsScreen(viewModel)
        AppScreen.COMPLETE -> CompleteScreen(viewModel)
    }
}
