package com.devmode.unlocker.viewmodel

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.devmode.unlocker.MainActivity
import com.devmode.unlocker.data.BrandProfile
import com.devmode.unlocker.data.DeviceInfo
import com.devmode.unlocker.service.DevModeAccessibilityService
import com.devmode.unlocker.util.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class AppScreen {
    DEVICE_SCAN,
    ACCESSIBILITY_SETUP,
    AUTOMATION_RUNNING,
    MANUAL_INSTRUCTIONS,
    COMPLETE
}

enum class AutomationState {
    IDLE,
    CHECKING_ACCESSIBILITY,
    OPENING_SETTINGS,
    WAITING_FOR_SETTINGS,
    RUNNING,
    PIN_INPUT_REQUIRED,
    VERIFYING,
    ENABLING_USB_DEBUG,
    SUCCESS,
    FAILED
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val context: Context get() = getApplication()

    private val _deviceInfo = MutableStateFlow(DeviceInfo())
    val deviceInfo: StateFlow<DeviceInfo> = _deviceInfo.asStateFlow()

    private val _currentScreen = MutableStateFlow(AppScreen.DEVICE_SCAN)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _automationState = MutableStateFlow(AutomationState.IDLE)
    val automationState: StateFlow<AutomationState> = _automationState.asStateFlow()

    private val _logEntries = MutableStateFlow<List<LogEntry>>(emptyList())
    val logEntries: StateFlow<List<LogEntry>> = _logEntries.asStateFlow()

    private val _accessibilityEnabled = MutableStateFlow(false)
    val accessibilityEnabled: StateFlow<Boolean> = _accessibilityEnabled.asStateFlow()

    private val _showAdbGrantDialog = MutableStateFlow(false)
    val showAdbGrantDialog: StateFlow<Boolean> = _showAdbGrantDialog.asStateFlow()

    private val _isLadderRunning = MutableStateFlow(false)
    val isLadderRunning: StateFlow<Boolean> = _isLadderRunning.asStateFlow()

    // Network ADB Feature State
    private val _capabilityReport = MutableStateFlow(CapabilityReport())
    val capabilityReport: StateFlow<CapabilityReport> = _capabilityReport.asStateFlow()

    private val _openAdbPort = MutableStateFlow<Int?>(null)
    val openAdbPort: StateFlow<Int?> = _openAdbPort.asStateFlow()

    /** Set by the activity. Used to tell when a Settings shortcut opened nothing. */
    var isAppInFront = false

    private val _deviceIp = MutableStateFlow(NetworkAdbManager.getDeviceIpAddress())
    val deviceIp: StateFlow<String> = _deviceIp.asStateFlow()

    private val _wirelessAdbPort = MutableStateFlow<Int?>(null)
    val wirelessAdbPort: StateFlow<Int?> = _wirelessAdbPort.asStateFlow()

    private val _factoryActivities = MutableStateFlow<List<FactoryActivityInfo>>(emptyList())
    val factoryActivities: StateFlow<List<FactoryActivityInfo>> = _factoryActivities.asStateFlow()

    private val _isNetworkLadderRunning = MutableStateFlow(false)
    val isNetworkLadderRunning: StateFlow<Boolean> = _isNetworkLadderRunning.asStateFlow()

    private companion object {
        const val MAX_ACTIVE_SECONDS = 90
        const val MAX_PIN_SECONDS = 180
    }

    private val maxRetries = 2
    private var automationJob: Job? = null
    private var logCollectorJob: Job? = null
    private var portMonitorJob: Job? = null

    init {
        refreshDeviceInfo()
        startLogSync()
        startPortMonitor()
        runCapabilityProbe()
        refreshFactoryActivities()
        initNsdDiscovery()
    }

    private fun startLogSync() {
        logCollectorJob?.cancel()
        logCollectorJob = viewModelScope.launch {
            launch {
                DevModeAccessibilityService.logMessages.collect { messages ->
                    if (messages.isNotEmpty()) {
                        val newEntries = messages.map { msg ->
                            val level = when {
                                msg.contains("✅") || msg.contains("🎉") -> LogLevel.SUCCESS
                                msg.contains("❌") -> LogLevel.ERROR
                                msg.contains("⚠️") -> LogLevel.WARNING
                                else -> LogLevel.INFO
                            }
                            LogEntry(message = msg, level = level)
                        }
                        _logEntries.value = newEntries
                    }
                }
            }
            launch {
                DevModeAccessibilityService.isPinPromptActive.collect { pinActive ->
                    if (pinActive) {
                        _automationState.value = AutomationState.PIN_INPUT_REQUIRED
                    } else if (_automationState.value == AutomationState.PIN_INPUT_REQUIRED) {
                        _automationState.value = AutomationState.RUNNING
                    }
                }
            }
        }
    }

    /**
     * Checks every 3 seconds, while the app is on screen, whether network ADB is reachable
     */
    private fun startPortMonitor() {
        portMonitorJob?.cancel()
        portMonitorJob = viewModelScope.launch(Dispatchers.IO) {
            var ports = emptyList<Int>()
            var tick = 0
            while (isActive) {
                if (isAppInFront) {
                    // Reading the port settings starts a process, so don't do it every time.
                    if (tick++ % 5 == 0) ports = NetworkAdbManager.adbPortCandidates()
                    _deviceIp.value = NetworkAdbManager.getDeviceIpAddress()
                    _openAdbPort.value = NetworkAdbManager.findOpenPort(ports)
                    refreshLiveStatus()
                }
                delay(3000)
            }
        }
    }

    /** Keeps the report card and the LOCKED / UNLOCKED label in step with the live ADB badge. */
    private suspend fun refreshLiveStatus() {
        val port = _openAdbPort.value
        val settings = NetworkAdbManager.readDebugSettings(context)
        val old = _capabilityReport.value
        if (old.probeTimestamp > 0) {
            val changed = old.openAdbPort != port || old.adbEnabled != settings.adbEnabled
            // Reading these starts processes, so only do it when something has changed.
            val adbd = if (changed) NetworkAdbManager.getSystemProperty("init.svc.adbd") else null
            val servicePort = if (changed) NetworkAdbManager.getSystemProperty("service.adb.tcp.port") else null
            _capabilityReport.update {
                it.copy(
                    adbEnabled = settings.adbEnabled,
                    adbWifiEnabled = settings.adbWifiEnabled,
                    devSettingsEnabled = settings.devSettingsEnabled,
                    deviceIp = _deviceIp.value,
                    openAdbPort = port,
                    propInitAdBd = adbd ?: it.propInitAdBd,
                    propServicePort = servicePort ?: it.propServicePort
                )
            }
        }
        _deviceInfo.update {
            it.copy(
                devOptionsEnabled = settings.devSettingsEnabled == 1,
                usbDebuggingEnabled = settings.adbEnabled == 1
            )
        }
    }

    private fun initNsdDiscovery() {
        try {
            NetworkAdbManager.startWirelessAdbNsdDiscovery(context) { port ->
                _wirelessAdbPort.value = port
                addLog("📡 Wireless Debugging port discovered via mDNS: $port", LogLevel.SUCCESS)
            }
        } catch (_: Exception) {}
    }

    fun refreshDeviceInfo() {
        val info = DeviceScanner.scan(context)
        _deviceInfo.value = info
        _accessibilityEnabled.value = AccessibilityUtil.isServiceEnabled(context)
        // Coming back with the service on means setup is finished.
        if (_currentScreen.value == AppScreen.ACCESSIBILITY_SETUP && AccessibilityUtil.isServiceRunning()) {
            _currentScreen.value = AppScreen.DEVICE_SCAN
        }
        _deviceIp.value = NetworkAdbManager.getDeviceIpAddress()
    }

    fun refreshFactoryActivities() {
        viewModelScope.launch(Dispatchers.IO) {
            val list = NetworkAdbManager.discoverFactoryActivities(context)
            _factoryActivities.value = list
        }
    }

    /**
     * 1. CAPABILITY PROBE (runs first, shown as report card)
     */
    fun runCapabilityProbe() {
        viewModelScope.launch {
            addLog("🔍 [Capability Probe] Running comprehensive TV system audit...", LogLevel.INFO)
            val report = NetworkAdbManager.runCapabilityProbe(context)
            _capabilityReport.value = report
            _deviceIp.value = report.deviceIp
            _openAdbPort.value = report.openAdbPort

            addLog("📋 Report Card: IP=${report.deviceIp} | Root=${if (report.isRootAvailable) "YES" else "NO"} | SecureSettings=${if (report.writeSecureSettingsGranted) "GRANTED" else "not granted (normal)"}",
                if (report.isRootAvailable || report.writeSecureSettingsGranted) LogLevel.SUCCESS else LogLevel.INFO)
            addLog("Settings.Global: adb_enabled=${report.adbEnabled}, adb_wifi_enabled=${report.adbWifiEnabled}, dev_settings=${report.devSettingsEnabled}", LogLevel.INFO)
            addLog("getprop: service.adb.tcp.port='${report.propServicePort}', persist.adb.tcp.port='${report.propPersistPort}', init.svc.adbd='${report.propInitAdBd}'", LogLevel.INFO)
            addLog(
                report.openAdbPort?.let { "Network ADB: OPEN on ${report.deviceIp}:$it ✅" } ?: "Network ADB: CLOSED ❌",
                if (report.openAdbPort != null) LogLevel.SUCCESS else LogLevel.WARNING
            )
        }
    }

    /**
     * 2. ENABLE LADDER (each step in try/catch, re-runs socket test after each)
     */
    fun runNetworkAdbLadder() {
        if (_isNetworkLadderRunning.value) return
        _isNetworkLadderRunning.value = true

        viewModelScope.launch {
            val currentIp = NetworkAdbManager.getDeviceIpAddress()
            _deviceIp.value = currentIp
            addLog("══════ ⚡ STARTING NETWORK ADB ENABLE LADDER ══════", LogLevel.INFO)
            addLog("Target: ${SettingsNavigator.deviceLabel()} (IP: $currentIp)", LogLevel.INFO)

            if (checkAndLogSocket("Start")) {
                finishLadderSuccess()
                return@launch
            }

            // Step a: Settings.Global.putInt adb_enabled=1 and adb_wifi_enabled=1
            var settingsWritten = false
            addLog("[Step A] Setting Settings.Global adb_enabled=1 & adb_wifi_enabled=1...", LogLevel.INFO)
            try {
                val resolver = context.contentResolver
                Settings.Global.putInt(resolver, Settings.Global.ADB_ENABLED, 1)
                Settings.Global.putInt(resolver, "adb_enabled", 1)
                Settings.Global.putInt(resolver, "adb_wifi_enabled", 1)
                settingsWritten = true
                addLog("Settings.Global values written.", LogLevel.SUCCESS)
            } catch (e: SecurityException) {
                addLog("Android only lets you turn this on yourself, in Developer Options. This is normal.", LogLevel.INFO)
            } catch (e: Exception) {
                addLog("Step A Exception: ${e.message}", LogLevel.WARNING)
            }

            // ADB takes a few seconds to start after the setting changes
            if (checkAndLogSocket("Step A", waitSeconds = if (settingsWritten) 8 else 0)) {
                finishLadderSuccess()
                return@launch
            }

            // Step b: If su works: su -c "setprop service.adb.tcp.port 5555; setprop persist.adb.tcp.port 5555; stop adbd; start adbd"
            addLog("[Step B] Checking if 'su' is available for privileged adbd port configuration...", LogLevel.INFO)
            val (isRoot, rootDetails) = NetworkAdbManager.probeRoot()
            if (isRoot) {
                addLog("Root available! Executing su port configuration...", LogLevel.SUCCESS)
                try {
                    val suCmd = "setprop service.adb.tcp.port 5555; setprop persist.adb.tcp.port 5555; stop adbd; start adbd"
                    val res = NetworkAdbManager.runShellCommand("su -c \"$suCmd\"", 4000)
                    addLog("su execution exit: ${res.exitCode} ${if (res.stderr.isNotBlank()) "stderr: ${res.stderr}" else ""}",
                        if (res.exitCode == 0) LogLevel.SUCCESS else LogLevel.WARNING)
                } catch (e: Exception) {
                    addLog("Step B su error: ${e.message}", LogLevel.ERROR)
                }

                if (checkAndLogSocket("Step B (Root)", waitSeconds = 8)) {
                    finishLadderSuccess()
                    return@launch
                }
            } else {
                addLog("su not available (${rootDetails.first}: ${rootDetails.second})", LogLevel.INFO)

                // Step c: Without su: try Runtime.exec "setprop service.adb.tcp.port 5555" and log the failure reason
                addLog("[Step C] Attempting non-root Runtime.exec setprop service.adb.tcp.port 5555...", LogLevel.INFO)
                try {
                    val nonRoot = NetworkAdbManager.runShellCommand("setprop service.adb.tcp.port 5555", 2000)
                    if (nonRoot.exitCode == 0) {
                        addLog("setprop returned exit code 0", LogLevel.SUCCESS)
                    } else {
                        val reason = if (nonRoot.stderr.isNotBlank()) nonRoot.stderr else "Exit code ${nonRoot.exitCode} (SELinux setprop restricted)"
                        addLog("Step C setprop failed: $reason", LogLevel.WARNING)
                    }
                } catch (e: Exception) {
                    addLog("Step C Exception: ${e.message}", LogLevel.WARNING)
                }

                delay(500)
                if (checkAndLogSocket("Step C (Non-Root)")) {
                    finishLadderSuccess()
                    return@launch
                }
            }

            // Step d: Open Wireless/Network debugging screens
            addLog("[Step D] Opening Wireless/Network Debugging screens...", LogLevel.INFO)
            val devTargets = listOf(
                Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
                Intent().setComponent(ComponentName("com.android.settings", "com.android.settings.development.WirelessDebuggingActivity")),
                Intent().setComponent(ComponentName("com.android.tv.settings", "com.android.tv.settings.system.development.DevelopmentActivity")),
                Intent().setComponent(ComponentName("com.android.tvsettings", "com.android.tvsettings.system.development.DevelopmentActivity"))
            )

            var screenOpened = false
            for (intent in devTargets) {
                try {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                    val label = intent.component?.shortClassName ?: intent.action ?: "Settings"
                    addLog("✅ Launched $label", LogLevel.SUCCESS)
                    screenOpened = true
                    break
                } catch (e: Exception) {
                    // Try next
                }
            }
            if (!screenOpened) {
                addLog("Could not open wireless debugging screen directly.", LogLevel.INFO)
            }

            delay(1000)
            if (checkAndLogSocket("Step D (Settings Screen)")) {
                finishLadderSuccess()
                return@launch
            }

            // Step e: Discover wireless debugging with NsdManager
            addLog("[Step E] Polling for mDNS Wireless Debugging advertisement (_adb-tls-connect._tcp)...", LogLevel.INFO)
            val dynamicPort = _wirelessAdbPort.value
            if (dynamicPort != null && dynamicPort > 0) {
                addLog("Found active Wireless Debugging on dynamic port: $dynamicPort!", LogLevel.SUCCESS)
                val testDyn = NetworkAdbManager.testTcpPort(currentIp, dynamicPort, 800)
                if (testDyn) {
                    addLog("🎉 Dynamic Wireless ADB Port $dynamicPort is OPEN & REACHABLE!", LogLevel.SUCCESS)
                    addLog("Command for PC: adb connect $currentIp:$dynamicPort", LogLevel.SUCCESS)
                    _openAdbPort.value = dynamicPort
                    _isNetworkLadderRunning.value = false
                    return@launch
                }
            } else {
                addLog("No active mDNS advertisement detected on local network.", LogLevel.INFO)
            }

            // Final evaluation
            if (checkAndLogSocket("Final")) {
                finishLadderSuccess()
            } else if (screenOpened) {
                // Developer Options is on screen, so don't put a warning behind it.
                addLog("⚠️ Network ADB is still off. In Developer Options, turn on USB debugging, and network or wireless debugging if your TV has it.", LogLevel.WARNING)
            } else {
                addLog("⚠️ Network ADB is still off and this TV did not let the app turn it on.", LogLevel.WARNING)
                _showAdbGrantDialog.value = true
            }

            _isNetworkLadderRunning.value = false
        }
    }

    private suspend fun checkAndLogSocket(stepLabel: String, waitSeconds: Int = 0): Boolean {
        var port = NetworkAdbManager.findOpenPort(NetworkAdbManager.adbPortCandidates())
        var waited = 0
        while (port == null && waited < waitSeconds) {
            delay(1000)
            waited++
            port = NetworkAdbManager.findOpenPort(NetworkAdbManager.adbPortCandidates())
        }
        _openAdbPort.value = port

        if (port != null) {
            addLog("[$stepLabel] Network ADB is OPEN on port $port ✅", LogLevel.SUCCESS)
            return true
        }
        addLog("[$stepLabel] Network ADB is closed.", LogLevel.INFO)
        return false
    }

    private fun finishLadderSuccess() {
        _isNetworkLadderRunning.value = false
        val ip = _deviceIp.value
        val port = _openAdbPort.value ?: NetworkAdbManager.DEFAULT_ADB_PORT
        addLog("🎉🎉 NETWORK ADB IS FULLY ACTIVE! Connect from your PC:", LogLevel.SUCCESS)
        addLog("👉 adb connect $ip:$port", LogLevel.SUCCESS)
        refreshDeviceInfo()
    }

    /**
     * 3. FACTORY MENU DISCOVERY
     */
    fun launchFactoryActivity(info: FactoryActivityInfo) {
        viewModelScope.launch {
            addLog("Launching Factory Menu: ${info.activityName} (${info.packageName})...", LogLevel.INFO)
            try {
                val intent = Intent().apply {
                    component = ComponentName(info.packageName, info.activityName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                addLog("✅ Launched ${info.label}", LogLevel.SUCCESS)
            } catch (e: SecurityException) {
                addLog("❌ SecurityException launching ${info.label} (Not exported or requires system permission): ${e.message}", LogLevel.ERROR)
            } catch (e: Exception) {
                addLog("❌ Error launching ${info.label}: ${e.message}", LogLevel.ERROR)
            }
        }
    }

    fun dismissAdbGrantDialog() {
        _showAdbGrantDialog.value = false
    }

    fun showAdbGrantDialog() {
        _showAdbGrantDialog.value = true
    }

    /**
     * Developer Mode Unlock Ladder: stops at the first step that works
     */
    fun runUnlockLadder() {
        if (_isLadderRunning.value) return
        _isLadderRunning.value = true

        viewModelScope.launch {
            addLog("🚀 Opening Developer Options...", LogLevel.INFO)
            delay(200)

            val hasWriteSecure = context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED
            if (hasWriteSecure) {
                addLog("[Step 1] WRITE_SECURE_SETTINGS permission: GRANTED ✅", LogLevel.SUCCESS)
            } else {
                addLog("[Step 1] Special permission not granted. This is normal and not needed.", LogLevel.INFO)
            }
            delay(300)

            var directWriteSuccessful = false

            // Without the permission Android always refuses this, so don't try.
            if (hasWriteSecure) try {
                addLog("[Step 2] Attempting Settings.Global.putInt for DevMode & ADB...", LogLevel.INFO)
                val devResult = Settings.Global.putInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 1)
                val adbResult = Settings.Global.putInt(context.contentResolver, Settings.Global.ADB_ENABLED, 1)

                val devVerified = Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
                val adbVerified = Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1

                addLog("Verification: DevSettings=$devVerified (call: $devResult), ADB=$adbVerified (call: $adbResult)",
                    if (devVerified) LogLevel.SUCCESS else LogLevel.WARNING)

                if (devVerified) {
                    directWriteSuccessful = true
                    addLog("✅ Direct unlock SUCCESSFUL via WRITE_SECURE_SETTINGS!", LogLevel.SUCCESS)
                    refreshDeviceInfo()
                } else {
                    addLog("⚠️ putInt succeeded without exception but system did not persist setting.", LogLevel.WARNING)
                }
            } catch (e: SecurityException) {
                addLog("❌ SecurityException in Step 2: ${e.message}", LogLevel.ERROR)
            } catch (e: Exception) {
                addLog("❌ Exception in Step 2: ${e.message}", LogLevel.ERROR)
            }

            if (directWriteSuccessful) {
                addLog("🎉 Developer Mode is now active!", LogLevel.SUCCESS)
                _isLadderRunning.value = false
                refreshDeviceInfo()
                return@launch
            }

            delay(400)

            addLog("[Step 3] Trying to open Developer Options...", LogLevel.INFO)
            if (SettingsNavigator.openDeveloperOptions(context) { addLog(it) }) {
                // Stop here so nothing opens on top of Developer Options.
                addLog("Turn on Enable developer options and USB debugging on that screen.", LogLevel.SUCCESS)
                showToast("Turn on \"Enable developer options\" and \"USB debugging\" here")
                addLog("If that screen closed or was empty, use Accessibility Auto-Click instead.", LogLevel.WARNING)
                _isLadderRunning.value = false
                return@launch
            }

            addLog("[Step 4] Developer Options is unavailable. Opening the About page...", LogLevel.INFO)
            if (SettingsNavigator.openDeviceInfo(context, Settings.ACTION_DEVICE_INFO_SETTINGS)) {
                addLog("Press OK 7 times on the Build row to unlock Developer Mode.", LogLevel.INFO)
            } else {
                addLog("⚠️ This TV blocked every direct method.", LogLevel.WARNING)
                _showAdbGrantDialog.value = true
            }

            _isLadderRunning.value = false
        }
    }

    fun checkAccessibilityAndProceed() {
        refreshDeviceInfo()
        val isEnabled = AccessibilityUtil.isServiceEnabled(context)
        _accessibilityEnabled.value = isEnabled

        if (isEnabled) {
            startAutomation()
        } else {
            _currentScreen.value = AppScreen.ACCESSIBILITY_SETUP
        }
    }

    fun openAccessibilitySettings() {
        viewModelScope.launch {
            SetupReturn.start(context)
            if (SettingsNavigator.openAccessibilitySettings(context)) {
                // Some TVs accept this shortcut but close it at once. If this app is still in
                // front after a moment, nothing opened.
                delay(1500)
                if (!isAppInFront) return@launch
            }
            if (SettingsNavigator.openMainSettings(context)) {
                showToast("Go to Device Preferences (or System) > Accessibility > DevMode Unlocker")
            } else {
                showToast("Open your TV's Settings and look for Accessibility > DevMode Unlocker")
            }
        }
    }

    private fun showToast(message: String) =
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()

    fun onReturnFromAccessibilitySettings() {
        refreshDeviceInfo()
        if (_accessibilityEnabled.value) {
            _currentScreen.value = AppScreen.DEVICE_SCAN
            addLog("Accessibility Service verified enabled!", LogLevel.SUCCESS)
        } else {
            addLog("Accessibility Service not yet turned ON. Please check Settings.", LogLevel.WARNING)
        }
    }

    fun startAutomation() {
        val profile = _deviceInfo.value.matchedProfile ?: return
        automationJob?.cancel()
        DevModeAccessibilityService.cancelAutomation()
        DevModeAccessibilityService.clearLogs()
        _logEntries.value = emptyList()
        _automationState.value = AutomationState.CHECKING_ACCESSIBILITY
        _currentScreen.value = AppScreen.AUTOMATION_RUNNING

        automationJob = viewModelScope.launch {
            val usbWasOn = DeviceScanner.isUsbDebuggingEnabled(context)
            if (DeviceScanner.isDevOptionsEnabled(context) && DeviceScanner.isUsbDebuggingEnabled(context)) {
                automationLog("✅ Developer Mode and USB debugging are already on.")
                showComplete()
                return@launch
            }

            if (!awaitAccessibilityService()) {
                automationLog("❌ The accessibility service is not running. Turn it off and on again in Settings.")
                _currentScreen.value = AppScreen.ACCESSIBILITY_SETUP
                return@launch
            }

            automationLog("Starting automated activation for ${profile.name}...")
            for (attempt in 0..maxRetries) {
                if (attempt > 0) {
                    automationLog("⚠️ Retrying automation (attempt $attempt of $maxRetries)...")
                    delay(1500)
                }
                runAutomationAttempt(profile, attempt)

                _automationState.value = AutomationState.VERIFYING
                if (!DeviceScanner.isDevOptionsEnabled(context)) delay(1200)
                // Only the system settings decide whether this worked.
                // Some older TVs turn debugging on without setting the Developer Mode flag.
                if (DeviceScanner.isDevOptionsEnabled(context) ||
                    (!usbWasOn && DeviceScanner.isUsbDebuggingEnabled(context))
                ) {
                    showComplete()
                    return@launch
                }
            }

            automationLog("❌ Developer Mode is still off. Switching to manual instructions...")
            refreshDeviceInfo()
            _automationState.value = AutomationState.FAILED
            _currentScreen.value = AppScreen.MANUAL_INSTRUCTIONS
            returnToApp()
        }
    }

    private suspend fun runAutomationAttempt(profile: BrandProfile, attempt: Int) {
        if (DeviceScanner.isDevOptionsEnabled(context)) {
            automationLog("Developer Mode is already on. Turning on USB debugging...")
            _automationState.value = AutomationState.ENABLING_USB_DEBUG
            DevModeAccessibilityService.requestAutomation(profile, usbDebuggingOnly = true)
        } else {
            _automationState.value = AutomationState.OPENING_SETTINGS
            // The second attempt starts from the main page, in case the shortcut led somewhere else.
            val opened = (attempt != 1 && SettingsNavigator.openDeviceInfo(context, profile.settingsAction)) ||
                    SettingsNavigator.openMainSettings(context)
            if (!opened) {
                automationLog("❌ Could not open this TV's Settings app.")
                return
            }
            _automationState.value = AutomationState.WAITING_FOR_SETTINGS
            // On a retry Settings is already open, so give it time to reset to its first page.
            if (attempt > 0) delay(2000)
            _automationState.value = AutomationState.RUNNING
            DevModeAccessibilityService.requestAutomation(profile)
        }

        var activeSeconds = 0
        var pinSeconds = 0
        while (!DevModeAccessibilityService.automationComplete.value) {
            delay(1000)
            if (DevModeAccessibilityService.isPinPromptActive.value) pinSeconds++ else activeSeconds++
            if (activeSeconds >= MAX_ACTIVE_SECONDS || pinSeconds >= MAX_PIN_SECONDS) {
                automationLog("⚠️ Timed out waiting for the Settings app.")
                DevModeAccessibilityService.cancelAutomation()
            }
        }
    }

    /** Android can list the service as enabled a moment before it has actually started. */
    private suspend fun awaitAccessibilityService(): Boolean {
        repeat(10) {
            if (AccessibilityUtil.isServiceRunning()) return true
            delay(500)
        }
        return AccessibilityUtil.isServiceRunning()
    }

    private fun showComplete() {
        refreshDeviceInfo()
        _automationState.value = AutomationState.SUCCESS
        _currentScreen.value = AppScreen.COMPLETE
        returnToApp()
    }

    /**
     * Shows the result instead of leaving the user in Settings. Some TV firmware also force-stops
     * apps that stay in the background for more than a few seconds.
     */
    private fun returnToApp() {
        try {
            // Android lets a running accessibility service open a screen from the background.
            val launcher: Context = DevModeAccessibilityService.instance ?: context
            launcher.startActivity(
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        } catch (e: Exception) {
            automationLog("Could not return to the app: ${e.message}")
        }
    }

    /** The service's log replaces the on-screen log, so automation messages must go through it. */
    private fun automationLog(message: String) = DevModeAccessibilityService.addLog(message)

    fun openDeveloperSettings() {
        if (SettingsNavigator.openDeveloperOptions(context)) {
            addLog("Opened Developer Options screen.", LogLevel.INFO)
        } else {
            addLog("Could not open Developer Options on this TV.", LogLevel.WARNING)
            showToast("This TV did not open Developer Options. Look for it in Settings.")
        }
    }

    /** Opens Settings for the manual steps, with the next step on screen over it. */
    fun openSettings() {
        if (SettingsNavigator.openMainSettings(context)) {
            addLog("Opened Settings", LogLevel.INFO)
            showToast(
                if (_deviceInfo.value.matchedProfile?.id == "fire_tv") {
                    "Go to My Fire TV > About, then press OK 7 times on the device name"
                } else {
                    "Go to Device Preferences (or System) > About, then press OK 7 times on Build"
                }
            )
        } else {
            addLog("Could not open Settings on this TV.", LogLevel.ERROR)
            showToast("This TV did not open Settings. Open it with your remote.")
        }
    }

    fun showManualInstructions() {
        _currentScreen.value = AppScreen.MANUAL_INSTRUCTIONS
    }

    fun goToDeviceScan() {
        refreshDeviceInfo()
        automationJob?.cancel()
        DevModeAccessibilityService.cancelAutomation()
        _currentScreen.value = AppScreen.DEVICE_SCAN
        _automationState.value = AutomationState.IDLE
    }

    fun addLog(message: String, level: LogLevel = LogLevel.INFO) {
        val entry = LogEntry(message = message, level = level)
        _logEntries.value = _logEntries.value + entry
    }
}
