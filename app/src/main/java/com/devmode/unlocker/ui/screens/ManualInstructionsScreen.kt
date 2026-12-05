package com.devmode.unlocker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.font.FontWeight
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
fun ManualInstructionsScreen(viewModel: MainViewModel) {
    val deviceInfo by viewModel.deviceInfo.collectAsState()
    val profile = deviceInfo.matchedProfile
    val primaryFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        primaryFocusRequester.requestFocus()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .padding(horizontal = 48.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "📖 Manual Activation Guide",
                    color = AccentGreen,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Brand Profile: ${profile?.name ?: "Generic Android TV"}",
                    color = AccentTeal,
                    fontSize = 15.sp
                )
            }

            Box(
                modifier = Modifier
                    .background(Color(0xFF262642), RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "${deviceInfo.manufacturer} ${deviceInfo.model}",
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Instructions Card with scroll
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(BgCard, RoundedCornerShape(16.dp))
                .border(1.5.dp, Color(0xFF2A2A4E), RoundedCornerShape(16.dp))
                .padding(24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            val instructions = profile?.manualInstructions
                ?: "1. Go to Settings > System (or Device Preferences) > About\n2. Find 'Android TV OS build' or 'Build'\n3. Click OK 7 times rapidly\n4. Go to Developer Options and enable USB Debugging"

            instructions.split("\n").forEach { line ->
                val isHeader = line.startsWith("1.") || line.startsWith("2.") ||
                        line.startsWith("3.") || line.startsWith("4.") ||
                        line.startsWith("5.") || line.startsWith("6.") ||
                        line.startsWith("7.")
                Text(
                    text = line,
                    color = if (isHeader) TextPrimary else Color(0xFF80CBC4),
                    fontSize = if (isHeader) 16.sp else 14.sp,
                    fontWeight = if (isHeader) FontWeight.SemiBold else FontWeight.Normal,
                    lineHeight = 22.sp,
                    modifier = Modifier.padding(vertical = 3.dp)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF13132B), RoundedCornerShape(10.dp))
                    .padding(14.dp)
            ) {
                Column {
                    Text(
                        text = "💡 Troubleshooting Tips:",
                        color = WarningYellow,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "• Click speed matters: click the Enter/OK button on your TV remote within 2-3 seconds total.\n• If a 4-digit PIN is prompted, try TV default PINs (0000 or 1234 or your parental controls PIN).\n• On Fire OS 7+, click the topmost device name (e.g. 'Fire TV Stick 4K') 7 times.\n• After enabling Developer Options, return to Settings to toggle 'USB debugging' (or 'ADB debugging') ON.",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 20.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Action Buttons
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { viewModel.openSettings() },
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
                    text = "⚙️ Open TV Settings Now",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Button(
                onClick = { viewModel.openDeveloperSettings() },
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
                    text = "🛠️ Open Developer Options",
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
                Text(text = "← Back", fontSize = 15.sp)
            }
        }
    }
}
