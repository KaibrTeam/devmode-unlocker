package com.devmode.unlocker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.devmode.unlocker.ui.theme.*
import com.devmode.unlocker.util.LogLevel
import com.devmode.unlocker.viewmodel.AutomationState
import com.devmode.unlocker.viewmodel.MainViewModel

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun AutomationScreen(viewModel: MainViewModel) {
    val automationState by viewModel.automationState.collectAsState()
    val logEntries by viewModel.logEntries.collectAsState()
    val listState = rememberLazyListState()
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(logEntries.size) {
        if (logEntries.isNotEmpty()) {
            listState.animateScrollToItem(logEntries.size - 1)
        }
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .padding(horizontal = 48.dp, vertical = 24.dp)
    ) {
        // Status Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "🤖 DevMode Automation Engine",
                    color = AccentGreen,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = when (automationState) {
                        AutomationState.IDLE -> "Standing by..."
                        AutomationState.CHECKING_ACCESSIBILITY -> "Checking accessibility service..."
                        AutomationState.OPENING_SETTINGS -> "Launching TV Settings..."
                        AutomationState.WAITING_FOR_SETTINGS -> "Waiting for Settings window to appear..."
                        AutomationState.RUNNING -> "Locating Build entry & executing rapid clicks..."
                        AutomationState.PIN_INPUT_REQUIRED -> "⚠️ PIN Required: Please enter your TV PIN using the remote!"
                        AutomationState.VERIFYING -> "Verifying Developer Mode status..."
                        AutomationState.ENABLING_USB_DEBUG -> "Enabling USB / ADB Debugging..."
                        AutomationState.SUCCESS -> "Developer Mode successfully enabled!"
                        AutomationState.FAILED -> "Automation stopped. Use manual instructions below."
                    },
                    color = if (automationState == AutomationState.PIN_INPUT_REQUIRED) WarningYellow else AccentTeal,
                    fontSize = 14.sp,
                    fontWeight = if (automationState == AutomationState.PIN_INPUT_REQUIRED) FontWeight.Bold else FontWeight.Normal
                )
            }

            // Status Badge
            Box(
                modifier = Modifier
                    .background(
                        when (automationState) {
                            AutomationState.SUCCESS -> SuccessGreen.copy(alpha = 0.2f)
                            AutomationState.FAILED -> ErrorRed.copy(alpha = 0.2f)
                            AutomationState.PIN_INPUT_REQUIRED -> WarningYellow.copy(alpha = 0.2f)
                            else -> AccentGreen.copy(alpha = 0.2f)
                        },
                        RoundedCornerShape(12.dp)
                    )
                    .border(
                        1.dp,
                        when (automationState) {
                            AutomationState.SUCCESS -> SuccessGreen
                            AutomationState.FAILED -> ErrorRed
                            AutomationState.PIN_INPUT_REQUIRED -> WarningYellow
                            else -> AccentGreen
                        },
                        RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = automationState.name.replace("_", " "),
                    color = when (automationState) {
                        AutomationState.SUCCESS -> SuccessGreen
                        AutomationState.FAILED -> ErrorRed
                        AutomationState.PIN_INPUT_REQUIRED -> WarningYellow
                        else -> AccentGreen
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Progress line
        val progressFraction = when (automationState) {
            AutomationState.IDLE -> 0.05f
            AutomationState.CHECKING_ACCESSIBILITY -> 0.15f
            AutomationState.OPENING_SETTINGS -> 0.3f
            AutomationState.WAITING_FOR_SETTINGS -> 0.45f
            AutomationState.RUNNING -> 0.7f
            AutomationState.PIN_INPUT_REQUIRED -> 0.75f
            AutomationState.VERIFYING -> 0.85f
            AutomationState.ENABLING_USB_DEBUG -> 0.95f
            AutomationState.SUCCESS -> 1.0f
            AutomationState.FAILED -> 1.0f
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .background(Color(0xFF202038), RoundedCornerShape(3.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progressFraction)
                    .fillMaxHeight()
                    .background(
                        when (automationState) {
                            AutomationState.FAILED -> ErrorRed
                            AutomationState.SUCCESS -> SuccessGreen
                            AutomationState.PIN_INPUT_REQUIRED -> WarningYellow
                            else -> AccentGreen
                        },
                        RoundedCornerShape(3.dp)
                    )
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Live Log Terminal Panel
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF070712), RoundedCornerShape(14.dp))
                .border(1.dp, Color(0xFF262648), RoundedCornerShape(14.dp))
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "📋 Live Automation Console Log",
                    color = AccentGreen,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${logEntries.size} events",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize()
            ) {
                items(logEntries) { entry ->
                    val color = when (entry.level) {
                        LogLevel.SUCCESS -> SuccessGreen
                        LogLevel.ERROR -> ErrorRed
                        LogLevel.WARNING -> WarningYellow
                        LogLevel.INFO -> Color(0xFFDCDCE8)
                    }
                    Text(
                        text = "> ${entry.message}",
                        color = color,
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // TV Navigation Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)
        ) {
            if (automationState == AutomationState.FAILED) {
                Button(
                    onClick = { viewModel.startAutomation() },
                    modifier = Modifier
                        .height(48.dp)
                        .focusRequester(focusRequester),
                    colors = ButtonDefaults.colors(
                        containerColor = AccentGreen,
                        contentColor = Color(0xFF0D0D1A),
                        focusedContainerColor = Color(0xFF69F0AE),
                        focusedContentColor = Color(0xFF000000)
                    ),
                    shape = ButtonDefaults.shape(shape = RoundedCornerShape(10.dp))
                ) {
                    Text(text = "🔄 Retry Automation", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = { viewModel.showManualInstructions() },
                    modifier = Modifier.height(48.dp),
                    colors = ButtonDefaults.colors(
                        containerColor = Color(0xFF262642),
                        contentColor = WarningYellow,
                        focusedContainerColor = WarningYellow,
                        focusedContentColor = Color(0xFF0D0D1A)
                    ),
                    shape = ButtonDefaults.shape(shape = RoundedCornerShape(10.dp))
                ) {
                    Text(text = "📖 Brand Manual Instructions", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }

            Button(
                onClick = { viewModel.goToDeviceScan() },
                modifier = Modifier
                    .height(48.dp)
                    .ifThen(automationState != AutomationState.FAILED) {
                        focusRequester(focusRequester)
                    },
                colors = ButtonDefaults.colors(
                    containerColor = Color(0xFF262642),
                    contentColor = TextSecondary,
                    focusedContainerColor = Color(0xFF404060),
                    focusedContentColor = TextPrimary
                ),
                shape = ButtonDefaults.shape(shape = RoundedCornerShape(10.dp))
            ) {
                Text(text = "← Return to Device Scan", fontSize = 14.sp)
            }
        }
    }
}

// Inline helper for conditional modifier
inline fun Modifier.ifThen(condition: Boolean, modify: Modifier.() -> Modifier): Modifier {
    return if (condition) modify() else this
}
