package com.devmode.unlocker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
fun AccessibilitySetupScreen(viewModel: MainViewModel) {
    val primaryFocusRequester = remember { FocusRequester() }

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
            text = "⚡ Accessibility Service Required",
            color = WarningYellow,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(16.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .background(BgCard, RoundedCornerShape(16.dp))
                .border(1.5.dp, WarningYellow.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                .padding(24.dp)
        ) {
            Text(
                text = "To automate clicking the Build row 7 times, Android TV requires you to enable DevMode Unlocker's accessibility service once.",
                color = TextPrimary,
                fontSize = 15.sp,
                lineHeight = 22.sp
            )

            Spacer(modifier = Modifier.height(14.dp))

            val steps = listOf(
                "1. Press the button below. If it opens the main Settings page, go to Device Preferences (or System) > Accessibility",
                "2. Under 'Services' or 'Downloaded apps', find 'DevMode Unlocker'",
                "3. Select it and toggle the switch to ON / Enabled",
                "4. This app should come back by itself. If it doesn't, open it again"
            )

            steps.forEach { step ->
                Text(
                    text = step,
                    color = AccentTeal,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(vertical = 3.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF13132B), RoundedCornerShape(8.dp))
                    .padding(10.dp)
            ) {
                Text(
                    text = "🔒 Safety Scope: The service only activates when you press 'Enable', only operates inside this TV's preinstalled Settings apps, and disarms itself immediately.",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Large D-pad Focusable Buttons
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { viewModel.openAccessibilitySettings() },
                modifier = Modifier
                    .height(52.dp)
                    .focusRequester(primaryFocusRequester),
                colors = ButtonDefaults.colors(
                    containerColor = AccentGreen,
                    contentColor = Color(0xFF0D0D1A),
                    focusedContainerColor = Color(0xFF69F0AE),
                    focusedContentColor = Color(0xFF000000)
                ),
                shape = ButtonDefaults.shape(shape = RoundedCornerShape(12.dp))
            ) {
                Text(
                    text = "⚙️ Open Accessibility Settings",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Button(
                onClick = { viewModel.onReturnFromAccessibilitySettings() },
                modifier = Modifier.height(52.dp),
                colors = ButtonDefaults.colors(
                    containerColor = Color(0xFF262642),
                    contentColor = AccentTeal,
                    focusedContainerColor = AccentTeal,
                    focusedContentColor = Color(0xFF0D0D1A)
                ),
                shape = ButtonDefaults.shape(shape = RoundedCornerShape(12.dp))
            ) {
                Text(
                    text = "✅ I've Enabled It",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Button(
                onClick = { viewModel.goToDeviceScan() },
                modifier = Modifier.height(52.dp),
                colors = ButtonDefaults.colors(
                    containerColor = Color(0xFF262642),
                    contentColor = TextSecondary,
                    focusedContainerColor = Color(0xFF404060),
                    focusedContentColor = TextPrimary
                ),
                shape = ButtonDefaults.shape(shape = RoundedCornerShape(12.dp))
            ) {
                Text(
                    text = "← Back",
                    fontSize = 15.sp
                )
            }
        }
    }
}
