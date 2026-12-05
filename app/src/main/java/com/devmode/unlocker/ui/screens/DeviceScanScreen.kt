package com.devmode.unlocker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.devmode.unlocker.ui.theme.*
import com.devmode.unlocker.util.CapabilityReport
import com.devmode.unlocker.util.FactoryActivityInfo
import com.devmode.unlocker.util.LogLevel
import com.devmode.unlocker.viewmodel.MainViewModel

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun DeviceScanScreen(viewModel: MainViewModel) {
    val deviceInfo by viewModel.deviceInfo.collectAsState()
    val accessibilityEnabled by viewModel.accessibilityEnabled.collectAsState()
    val showAdbDialog by viewModel.showAdbGrantDialog.collectAsState()
    val isLadderRunning by viewModel.isLadderRunning.collectAsState()
    val logEntries by viewModel.logEntries.collectAsState()

    // Network ADB State
    val capabilityReport by viewModel.capabilityReport.collectAsState()
    val openAdbPort by viewModel.openAdbPort.collectAsState()
    val deviceIp by viewModel.deviceIp.collectAsState()
    val wirelessAdbPort by viewModel.wirelessAdbPort.collectAsState()
    val factoryActivities by viewModel.factoryActivities.collectAsState()
    val isNetworkLadderRunning by viewModel.isNetworkLadderRunning.collectAsState()

    var tapCount by remember { mutableIntStateOf(0) }
    var isTapCardFocused by remember { mutableStateOf(false) }

    val initialFocusRequester = remember { FocusRequester() }
    val logListState = rememberLazyListState()

    LaunchedEffect(Unit) {
        initialFocusRequester.requestFocus()
    }

    // Auto-scroll the live console log
    LaunchedEffect(logEntries.size) {
        if (logEntries.isNotEmpty()) {
            logListState.animateScrollToItem(logEntries.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .padding(horizontal = 32.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // App Top Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "🛠️ DevMode Unlocker",
                    color = AccentGreen,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = "Developer Mode & ADB Tools for Android TV",
                    color = AccentTeal,
                    fontSize = 13.5.sp
                )
            }

            // Quick Status Pill
            Box(
                modifier = Modifier
                    .background(
                        if (deviceInfo.devOptionsEnabled) SuccessGreen.copy(alpha = 0.2f) else WarningYellow.copy(alpha = 0.2f),
                        RoundedCornerShape(20.dp)
                    )
                    .border(
                        1.dp,
                        if (deviceInfo.devOptionsEnabled) SuccessGreen else WarningYellow,
                        RoundedCornerShape(20.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (deviceInfo.devOptionsEnabled) "DEVELOPER: UNLOCKED ✅" else "DEVELOPER: LOCKED 🔒",
                    color = if (deviceInfo.devOptionsEnabled) SuccessGreen else WarningYellow,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 4. CONNECTION CARD on Main Screen (Live-refreshing Port 5555 every 3s)
        ConnectionCard(
            deviceIp = deviceIp,
            openPort = openAdbPort,
            wirelessPort = wirelessAdbPort,
            isLadderRunning = isNetworkLadderRunning,
            onEnableNetworkAdb = { viewModel.runNetworkAdbLadder() },
            onProbe = { viewModel.runCapabilityProbe() },
            initialFocus = initialFocusRequester
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Main 2-Column TV Layout
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // LEFT COLUMN (Scrollable): Capability Report Card, 7 Taps card, Device Specs
            Column(
                modifier = Modifier
                    .weight(1.15f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. CAPABILITY PROBE REPORT CARD
                CapabilityReportCard(report = capabilityReport)

                // "7 Taps: Open Developer Options" Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isTapCardFocused = it.isFocused }
                        .focusable()
                        .clickable {
                            val nextTap = tapCount + 1
                            if (nextTap >= 7) {
                                tapCount = 0
                                viewModel.runUnlockLadder()
                            } else {
                                tapCount = nextTap
                            }
                        }
                        .background(
                            if (isTapCardFocused) Color(0xFF1E2846) else BgCard,
                            RoundedCornerShape(14.dp)
                        )
                        .border(
                            width = if (isTapCardFocused) 2.5.dp else 1.dp,
                            color = if (isTapCardFocused) AccentGreen else Color(0xFF2A2A4E),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .padding(14.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "👆 7 Taps: Open Developer Options",
                                color = if (isTapCardFocused) Color(0xFF69F0AE) else AccentGreen,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isLadderRunning) "⚡ OPENING..." else "$tapCount / 7",
                                color = if (tapCount > 0) AccentTeal else TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = deviceInfo.buildDisplay,
                            color = TextPrimary,
                            fontSize = 13.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = when {
                                isLadderRunning -> "⚡ Opening Developer Options..."
                                tapCount == 0 -> "Press OK here 7 times, then turn on USB debugging"
                                tapCount in 1..6 -> "👉 ${7 - tapCount} taps to go"
                                else -> "Opening..."
                            },
                            color = if (tapCount > 0) WarningYellow else AccentTeal,
                            fontSize = 12.5.sp,
                            fontWeight = if (tapCount > 0) FontWeight.Bold else FontWeight.Normal
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        // 7-step progress indicators
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (step in 1..7) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(5.dp)
                                        .background(
                                            when {
                                                isLadderRunning -> SuccessGreen
                                                step <= tapCount -> AccentGreen
                                                else -> Color(0xFF262642)
                                            },
                                            RoundedCornerShape(3.dp)
                                        )
                                )
                            }
                        }
                    }
                }

                // Scanned Hardware & SoC Specs
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BgCard, RoundedCornerShape(14.dp))
                        .border(1.dp, Color(0xFF2A2A4E), RoundedCornerShape(14.dp))
                        .padding(14.dp)
                ) {
                    Text(
                        text = "📡 Scanned Hardware & SoC Specs",
                        color = AccentGreen,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    InfoRow("Build.MANUFACTURER", deviceInfo.manufacturer)
                    InfoRow("Build.BRAND", deviceInfo.brand)
                    InfoRow("Build.MODEL", deviceInfo.model)
                    InfoRow("Build.DEVICE", deviceInfo.device)
                    InfoRow("Android Version", "${deviceInfo.androidVersion} (API ${deviceInfo.sdkLevel})")
                    deviceInfo.matchedProfile?.let { profile ->
                        InfoRow("Brand Profile", profile.name)
                    }
                }
            }

            // RIGHT COLUMN: Factory Menu Discovery & Live Console Log
            Column(
                modifier = Modifier
                    .weight(1.25f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 3. FACTORY MENU DISCOVERY CARD
                FactoryMenuDiscoveryCard(
                    activities = factoryActivities,
                    onLaunchActivity = { viewModel.launchFactoryActivity(it) },
                    onRefresh = { viewModel.refreshFactoryActivities() }
                )

                // Live Console Log Terminal
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(Color(0xFF070712), RoundedCornerShape(14.dp))
                        .border(1.dp, Color(0xFF262648), RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "📋 Live Terminal Console Log",
                            color = AccentGreen,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${logEntries.size} events",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    if (logEntries.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Probe, ladder, and socket events appear here.",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    } else {
                        LazyColumn(
                            state = logListState,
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
                                    fontSize = 11.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.padding(vertical = 1.dp)
                                )
                            }
                        }
                    }
                }

                // Action Buttons Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { viewModel.checkAccessibilityAndProceed() },
                        modifier = Modifier
                            .weight(1.2f)
                            .height(44.dp),
                        colors = ButtonDefaults.colors(
                            containerColor = Color(0xFF262642),
                            contentColor = AccentTeal,
                            focusedContainerColor = AccentTeal,
                            focusedContentColor = Color(0xFF0D0D1A)
                        ),
                        shape = ButtonDefaults.shape(shape = RoundedCornerShape(8.dp))
                    ) {
                        Text(
                            text = "🤖 Accessibility Auto-Click",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Button(
                        onClick = { viewModel.showManualInstructions() },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        colors = ButtonDefaults.colors(
                            containerColor = Color(0xFF262642),
                            contentColor = TextPrimary,
                            focusedContainerColor = Color(0xFFFFD740),
                            focusedContentColor = Color(0xFF0D0D1A)
                        ),
                        shape = ButtonDefaults.shape(shape = RoundedCornerShape(8.dp))
                    ) {
                        Text(
                            text = "📖 Manual Guide",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Privacy note
        Text(
            text = "🔒 Safety Note: Socket checks run exclusively on your local TV interface. Zero analytics, zero internet servers.",
            color = TextSecondary,
            fontSize = 10.5.sp,
            textAlign = TextAlign.Center
        )
    }

    // Firmware Block / ADB Grant Command Dialog
    if (showAdbDialog) {
        AdbGrantDialog(
            packageName = "com.devmode.unlocker",
            onDismiss = { viewModel.dismissAdbGrantDialog() }
        )
    }
}

/**
 * 4. CONNECTION CARD on Main Screen
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun ConnectionCard(
    deviceIp: String,
    openPort: Int?,
    wirelessPort: Int?,
    isLadderRunning: Boolean,
    onEnableNetworkAdb: () -> Unit,
    onProbe: () -> Unit,
    initialFocus: FocusRequester
) {
    val isPortOpen = openPort != null
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF14172B), RoundedCornerShape(16.dp))
            .border(
                1.5.dp,
                if (isPortOpen) SuccessGreen.copy(alpha = 0.6f) else Color(0xFF353A60),
                RoundedCornerShape(16.dp)
            )
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Big IP & Status
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "TV IP: ",
                        color = TextSecondary,
                        fontSize = 16.sp
                    )
                    Text(
                        text = deviceIp,
                        color = TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.width(14.dp))

                    // Port 5555 Live Status Badge (live 3s refresh)
                    Box(
                        modifier = Modifier
                            .background(
                                if (isPortOpen) SuccessGreen.copy(alpha = 0.2f) else ErrorRed.copy(alpha = 0.2f),
                                RoundedCornerShape(16.dp)
                            )
                            .border(
                                1.dp,
                                if (isPortOpen) SuccessGreen else ErrorRed,
                                RoundedCornerShape(16.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (openPort != null) "ADB PORT $openPort: OPEN ✅" else "NETWORK ADB: CLOSED 🔒",
                            color = if (isPortOpen) SuccessGreen else ErrorRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    if (wirelessPort != null && wirelessPort > 0) {
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .background(AccentTeal.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                                .border(1.dp, AccentTeal, RoundedCornerShape(16.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "mDNS Port: $wirelessPort",
                                color = AccentTeal,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Exact PC Command
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Exact PC Command: ",
                        color = TextSecondary,
                        fontSize = 12.5.sp
                    )
                    Text(
                        text = "adb connect $deviceIp:${openPort ?: 5555}",
                        color = if (isPortOpen) AccentGreen else Color(0xFFFFD740),
                        fontSize = 14.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Right: Interactive Action Buttons
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onEnableNetworkAdb,
                    modifier = Modifier
                        .height(46.dp)
                        .focusRequester(initialFocus),
                    colors = ButtonDefaults.colors(
                        containerColor = AccentGreen,
                        contentColor = Color(0xFF0D0D1A),
                        focusedContainerColor = Color(0xFF69F0AE),
                        focusedContentColor = Color(0xFF000000)
                    ),
                    shape = ButtonDefaults.shape(shape = RoundedCornerShape(10.dp))
                ) {
                    Text(
                        text = if (isLadderRunning) "⚡ Enabling..." else "⚡ Enable Network ADB",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Button(
                    onClick = onProbe,
                    modifier = Modifier.height(46.dp),
                    colors = ButtonDefaults.colors(
                        containerColor = Color(0xFF262642),
                        contentColor = AccentTeal,
                        focusedContainerColor = AccentTeal,
                        focusedContentColor = Color(0xFF0D0D1A)
                    ),
                    shape = ButtonDefaults.shape(shape = RoundedCornerShape(10.dp))
                ) {
                    Text(
                        text = "🔍 Probe Capabilities",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/**
 * 1. CAPABILITY PROBE REPORT CARD
 */
@Composable
fun CapabilityReportCard(report: CapabilityReport) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BgCard, RoundedCornerShape(14.dp))
            .border(1.dp, Color(0xFF2A2A4E), RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "📊 Capability Probe Report Card",
                color = AccentGreen,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (report.probeTimestamp > 0) "Probed" else "Pending",
                color = TextSecondary,
                fontSize = 11.sp
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // WRITE_SECURE_SETTINGS
        ProbeRow(
            label = "WRITE_SECURE_SETTINGS",
            statusText = if (report.writeSecureSettingsGranted) "GRANTED ✅" else "Not granted (normal, not needed)",
            isGood = report.writeSecureSettingsGranted
        )

        // Root probe
        ProbeRow(
            label = "Root Privilege (su -c id)",
            statusText = if (report.isRootAvailable) "ROOT AVAILABLE ✅" else "Not rooted (normal, not needed)",
            isGood = report.isRootAvailable
        )

        // Settings.Global
        ProbeRow(
            label = "Settings.Global adb_enabled",
            statusText = if (report.adbEnabled == 1) "1 (Enabled)" else "${report.adbEnabled} (Disabled)",
            isGood = report.adbEnabled == 1
        )
        ProbeRow(
            label = "Settings.Global adb_wifi_enabled",
            statusText = if (report.adbWifiEnabled == 1) "1 (Enabled)" else "${report.adbWifiEnabled} (Disabled)",
            isGood = report.adbWifiEnabled == 1
        )
        ProbeRow(
            label = "development_settings_enabled",
            statusText = if (report.devSettingsEnabled == 1) "1 (Unlocked)" else "${report.devSettingsEnabled} (Locked)",
            isGood = report.devSettingsEnabled == 1
        )

        // getprop properties
        ProbeRow(
            label = "getprop service.adb.tcp.port",
            statusText = report.propServicePort,
            isGood = report.propServicePort.toIntOrNull() != null
        )
        ProbeRow(
            label = "getprop persist.adb.tcp.port",
            statusText = report.propPersistPort,
            isGood = report.propPersistPort.toIntOrNull() != null
        )
        ProbeRow(
            label = "getprop init.svc.adbd",
            statusText = report.propInitAdBd,
            isGood = report.propInitAdBd == "running"
        )

        // Socket tests
        ProbeRow(
            label = "Network ADB",
            statusText = report.openAdbPort?.let { "OPEN on port $it ✅" } ?: "CLOSED ❌",
            isGood = report.openAdbPort != null
        )
    }
}

@Composable
fun ProbeRow(label: String, statusText: String, isGood: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = TextSecondary,
            fontSize = 11.5.sp,
            modifier = Modifier.weight(1.2f)
        )
        Text(
            text = statusText,
            color = if (isGood) SuccessGreen else if (statusText.contains("CLOSED")) ErrorRed else Color(0xFFDCDCE8),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.End
        )
    }
}

/**
 * 3. FACTORY MENU DISCOVERY CARD
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun FactoryMenuDiscoveryCard(
    activities: List<FactoryActivityInfo>,
    onLaunchActivity: (FactoryActivityInfo) -> Unit,
    onRefresh: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(BgCard, RoundedCornerShape(14.dp))
            .border(1.dp, Color(0xFF2A2A4E), RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "🏭 Factory & Engineering Menus",
                color = AccentGreen,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Button(
                onClick = onRefresh,
                modifier = Modifier.height(28.dp),
                colors = ButtonDefaults.colors(
                    containerColor = Color(0xFF262642),
                    contentColor = AccentTeal,
                    focusedContainerColor = AccentTeal,
                    focusedContentColor = Color(0xFF0D0D1A)
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                shape = ButtonDefaults.shape(shape = RoundedCornerShape(6.dp))
            ) {
                Text(text = "Scan", fontSize = 11.sp)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Remote codes that only exist on some HiSilicon / MStar / CVTE boards
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF13132B), RoundedCornerShape(8.dp))
                .border(1.dp, Color(0xFF303058), RoundedCornerShape(8.dp))
                .padding(8.dp)
        ) {
            Column {
                Text(
                    text = "📺 Some HiSilicon / MStar / CVTE TVs only:",
                    color = WarningYellow,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "1. Switch to HDMI / Live TV input on your TV.\n2. Press MENU on remote, then rapidly press: 1 1 4 7 (or 2 5 8 0 / 0 8 1 6 / 8 2 0 2).\n3. In Factory Menu: select DEBUG (or OTHER) > set ADB ENABLE to ON.\nDo not change anything else: wrong factory settings can stop a TV from working.",
                    color = Color(0xFFC0C0D8),
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (activities.isEmpty()) {
            Text(
                text = "No factory menus found on this TV.",
                color = TextSecondary,
                fontSize = 11.sp
            )
        } else {
            Text(
                text = "Detected ${activities.size} possible factory menus (open with care):",
                color = AccentTeal,
                fontSize = 11.sp
            )
            Spacer(modifier = Modifier.height(4.dp))

            // Show top discovered activities as focusable buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                activities.take(3).forEach { act ->
                    Button(
                        onClick = { onLaunchActivity(act) },
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp),
                        colors = ButtonDefaults.colors(
                            containerColor = Color(0xFF262642),
                            contentColor = TextPrimary,
                            focusedContainerColor = AccentGreen,
                            focusedContentColor = Color(0xFF0D0D1A)
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        shape = ButtonDefaults.shape(shape = RoundedCornerShape(6.dp))
                    ) {
                        Text(
                            text = act.label,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun AdbGrantDialog(
    packageName: String,
    onDismiss: () -> Unit
) {
    val dismissFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        dismissFocusRequester.requestFocus()
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .width(620.dp)
                .background(Color(0xFF14142B), RoundedCornerShape(18.dp))
                .border(2.dp, WarningYellow, RoundedCornerShape(18.dp))
                .padding(26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "⚠️ This TV Blocked the Direct Methods",
                color = WarningYellow,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Android does not let a normal app turn on Developer Mode or network ADB by itself. Close this and try Accessibility Auto-Click first. If that fails, these may help:",
                color = TextPrimary,
                fontSize = 13.5.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Two Solution Paths
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF070712), RoundedCornerShape(10.dp))
                    .border(1.dp, Color(0xFF2E2E50), RoundedCornerShape(10.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = "If ADB already works over USB: run this once on your PC",
                    color = AccentTeal,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS",
                    color = AccentGreen,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Some HiSilicon / MStar / CVTE TVs only: factory menu",
                    color = WarningYellow,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Switch to HDMI > Press MENU > Press 1 1 4 7 > DEBUG > ADB ENABLE = ON",
                    color = Color(0xFFDCDCE8),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .width(200.dp)
                    .height(46.dp)
                    .focusRequester(dismissFocusRequester),
                colors = ButtonDefaults.colors(
                    containerColor = AccentGreen,
                    contentColor = Color(0xFF0D0D1A),
                    focusedContainerColor = Color(0xFF69F0AE),
                    focusedContentColor = Color(0xFF000000)
                ),
                shape = ButtonDefaults.shape(shape = RoundedCornerShape(10.dp))
            ) {
                Text(
                    text = "Got it / Close",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = TextSecondary,
            fontSize = 12.sp,
            modifier = Modifier.weight(1.1f)
        )
        Text(
            text = value,
            color = TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1.4f),
            textAlign = TextAlign.End
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun StatusRow(label: String, enabled: Boolean, statusText: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (enabled) SuccessGreen.copy(alpha = 0.12f) else Color(0x22FF5252),
                RoundedCornerShape(8.dp)
            )
            .border(
                1.dp,
                if (enabled) SuccessGreen.copy(alpha = 0.4f) else Color(0x44FF5252),
                RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = TextPrimary,
            fontSize = 13.sp
        )
        Text(
            text = statusText,
            color = if (enabled) SuccessGreen else ErrorRed,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
