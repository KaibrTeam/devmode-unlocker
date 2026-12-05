package com.devmode.unlocker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import com.devmode.unlocker.ui.theme.DevModeTheme
import com.devmode.unlocker.ui.screens.MainNavigation
import com.devmode.unlocker.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    @OptIn(ExperimentalTvMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DevModeTheme {
                Surface(
                    modifier = Modifier.fillMaxSize()
                ) {
                    MainNavigation(viewModel = viewModel)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.isAppInFront = true
        viewModel.refreshDeviceInfo()
    }

    override fun onPause() {
        viewModel.isAppInFront = false
        super.onPause()
    }
}
