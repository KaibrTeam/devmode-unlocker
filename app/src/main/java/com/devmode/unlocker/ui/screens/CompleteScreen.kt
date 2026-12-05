package com.devmode.unlocker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.devmode.unlocker.ui.theme.*
import com.devmode.unlocker.viewmodel.MainViewModel

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun CompleteScreen(viewModel: MainViewModel) {
    val deviceInfo by viewModel.deviceInfo.collectAsState()
    val openAdbPort by viewModel.openAdbPort.collectAsState()
    val deviceIp by viewModel.deviceIp.collectAsState()
    val primaryFocusRequester = remember { FocusRequester() }
    val usbOn = deviceInfo.usbDebuggingEnabled
    val devOn = deviceInfo.devOptionsEnabled
    val headlineColor = if (usbOn) SuccessGreen else WarningYellow

    LaunchedEffect(Unit) {
        primaryFocusRequester.requestFocus()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .padding(horizontal = 48.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = if (usbOn) "🎉" else "⚠️",
            fontSize = 52.sp
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = when {
                usbOn && devOn -> "Developer Mode & USB Debugging Are On!"
                usbOn -> "USB Debugging Is On!"
                devOn -> "Developer Mode Is On, USB Debugging Is Still Off"
                else -> "Developer Mode Is Off"
            },
            color = headlineColor,
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold
        )

        Spacer(modifier = Modifier.height(18.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth(0.7f)
                .background(BgCard, RoundedCornerShape(16.dp))
                .border(1.5.dp, headlineColor.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            StatusRow(
                "Developer Options",
                deviceInfo.devOptionsEnabled,
                if (deviceInfo.devOptionsEnabled) "Active ✅" else "Check Settings"
            )
            Spacer(modifier = Modifier.height(8.dp))
            StatusRow(
                "USB / ADB Debugging",
                deviceInfo.usbDebuggingEnabled,
                if (deviceInfo.usbDebuggingEnabled) "Active ✅" else "Configure in Settings"
            )

            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF070712), RoundedCornerShape(10.dp))
                    .border(1.dp, Color(0xFF262648), RoundedCornerShape(10.dp))
                    .padding(12.dp)
            ) {
                Column {
                    Text(
                        text = when {
                            !usbOn -> "👉 Next: open Developer Settings below and turn on:"
                            openAdbPort != null -> "🚀 Next: run this on your PC:"
                            else -> "🚀 Next: if your TV supports network ADB, run this on your PC:"
                        },
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (usbOn) "adb connect $deviceIp:${openAdbPort ?: 5555}" else "USB debugging",
                        color = AccentGreen,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Button(
                onClick = { viewModel.openDeveloperSettings() },
                modifier = Modifier
                    .height(50.dp)
                    .focusRequester(primaryFocusRequester),
                colors = ButtonDefaults.colors(
                    containerColor = AccentGreen,
                    contentColor = Color(0xFF0D0D1A),
                    focusedContainerColor = Color(0xFF69F0AE),
                    focusedContentColor = Color(0xFF000000)
                ),
                shape = ButtonDefaults.shape(shape = RoundedCornerShape(10.dp))
            ) {
                Text(
                    text = "⚙️ Open Developer Settings",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Button(
                onClick = { viewModel.refreshDeviceInfo() },
                modifier = Modifier.height(50.dp),
                colors = ButtonDefaults.colors(
                    containerColor = Color(0xFF262642),
                    contentColor = AccentTeal,
                    focusedContainerColor = AccentTeal,
                    focusedContentColor = Color(0xFF0D0D1A)
                ),
                shape = ButtonDefaults.shape(shape = RoundedCornerShape(10.dp))
            ) {
                Text(
                    text = "🔄 Refresh Status",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Button(
                onClick = { viewModel.goToDeviceScan() },
                modifier = Modifier.height(50.dp),
                colors = ButtonDefaults.colors(
                    containerColor = Color(0xFF262642),
                    contentColor = TextSecondary,
                    focusedContainerColor = Color(0xFF404060),
                    focusedContentColor = TextPrimary
                ),
                shape = ButtonDefaults.shape(shape = RoundedCornerShape(10.dp))
            ) {
                Text(text = "← Home", fontSize = 15.sp)
            }
        }
    }
}
