package com.devmode.unlocker.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import com.devmode.unlocker.MainActivity
import com.devmode.unlocker.data.BrandProfile
import com.devmode.unlocker.util.DeviceScanner
import com.devmode.unlocker.util.SettingsNavigator
import com.devmode.unlocker.util.SetupReturn
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class DevModeAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "DevModeA11y"

        private const val TICK_MS = 500L
        private const val MAX_TICKS_WITHOUT_SETTINGS = 30
        private const val MAX_IDLE_TICKS = 4
        private const val MAX_MENU_DEPTH = 3
        private const val MAX_SCROLLS = 60
        private const val MAX_STALE_SCROLLS = 10
        private const val MAX_PIN_PROMPTS = 2
        private const val MAX_USB_CLICKS = 2

        /** Menu rows that lead to the Build row, most direct first. */
        private val ABOUT_LABELS = listOf(
            "About", "About TV", "About this TV", "About device", "About phone", "About tablet",
            "Device info", "Device information", "System information", "System info",
            "Software information", "Version information"
        )
        private val PARENT_LABELS = listOf(
            "System", "Device Preferences", "My Fire TV", "Device & Software", "More settings",
            "All settings", "Advanced settings", "Other settings", "General", "General settings"
        )
        private val NAVIGATION_LABELS = ABOUT_LABELS + PARENT_LABELS

        private val USB_LABELS = listOf(
            "USB debugging", "ADB debugging", "USB デバッグ", "Depuración por USB",
            "Débogage USB", "USB-Debugging"
        )
        private val USB_DIALOG_TERMS = listOf(
            "Allow USB debugging", "Allow ADB debugging", "intended for development purposes"
        )
        private val CONFIRM_LABELS = listOf(
            "OK", "Allow", "Yes", "Confirm", "Turn on", "確定", "はい", "Aceptar", "Accepter"
        )

        var instance: DevModeAccessibilityService? = null
            private set

        private val _logMessages = MutableStateFlow<List<String>>(emptyList())
        val logMessages: StateFlow<List<String>> = _logMessages.asStateFlow()

        private val _automationComplete = MutableStateFlow(false)
        val automationComplete: StateFlow<Boolean> = _automationComplete.asStateFlow()

        private val _isPinPromptActive = MutableStateFlow(false)
        val isPinPromptActive: StateFlow<Boolean> = _isPinPromptActive.asStateFlow()

        var pendingAutomation: AutomationTask? = null
            private set

        fun addLog(msg: String) {
            _logMessages.value = _logMessages.value + msg
            Log.d(TAG, msg)
        }

        fun clearLogs() {
            _logMessages.value = emptyList()
            _automationComplete.value = false
            _isPinPromptActive.value = false
        }

        /**
         * Arms the automation. If Developer Mode is already on, it goes straight to USB debugging.
         * The caller opens Settings first, except when [usbDebuggingOnly] is set.
         */
        fun requestAutomation(profile: BrandProfile, usbDebuggingOnly: Boolean = false) {
            _automationComplete.value = false
            _isPinPromptActive.value = false
            pendingAutomation = AutomationTask(profile, usbDebuggingOnly)
            addLog("Automation armed for profile: ${profile.name}")
            instance?.startPendingTask()
        }

        /** Stops acting immediately. Does nothing if no automation is armed. */
        fun cancelAutomation() {
            if (pendingAutomation == null) return
            pendingAutomation = null
            _isPinPromptActive.value = false
            _automationComplete.value = true
            addLog("Automation stopped.")
        }
    }

    enum class AutomationPhase { CLICKING_BUILD, WAITING_PIN, TOGGLING_USB_DEBUG }

    class AutomationTask(val profile: BrandProfile, val usbDebuggingOnly: Boolean) {
        var phase = AutomationPhase.CLICKING_BUILD
        var ticksWithoutSettings = 0
        var idleTicks = 0

        /** Menu rows opened so far, and every row already tried from each place. */
        val path = mutableListOf<String>()
        val triedRows = mutableSetOf<String>()

        val clickedBuildRows = mutableSetOf<String>()
        var pinPrompts = 0
        var usbClicks = 0
        var scrolls = 0
        var staleScrolls = 0

        fun onScreenChanged() {
            scrolls = 0
            staleScrolls = 0
            idleTicks = 0
        }
    }

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var automationJob: Job? = null
    private var allowedPackages: Set<String> = emptySet()

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        allowedPackages = SettingsNavigator.settingsPackages(this)

        serviceInfo = serviceInfo?.apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                    AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                    AccessibilityEvent.TYPE_VIEW_CLICKED or
                    AccessibilityEvent.TYPE_VIEW_FOCUSED or
                    AccessibilityEvent.TYPE_VIEW_SCROLLED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            flags = AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                    AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS or
                    AccessibilityServiceInfo.DEFAULT
            notificationTimeout = 100
            packageNames = allowedPackages.toTypedArray()
        }
        addLog("DevMode Accessibility Service is active and ready.")
        startPendingTask()
        if (SetupReturn.consume(this)) returnToAppAfterSetup()
    }

    private fun returnToAppAfterSetup() {
        serviceScope.launch {
            delay(800) // Let Settings finish switching the service on
            try {
                startActivity(
                    Intent(this@DevModeAccessibilityService, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                )
                Toast.makeText(
                    this@DevModeAccessibilityService,
                    "Service is on. Now press Accessibility Auto-Click.",
                    Toast.LENGTH_LONG
                ).show()
            } catch (e: Exception) {
                Log.w(TAG, "Could not return to the app", e)
            }
        }
    }

    // The automation polls the screen while a task is armed, so a screen that is already open
    // and sends no events still gets handled. Events only keep Android's view of it current.
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    private fun startPendingTask() {
        val task = pendingAutomation ?: return
        automationJob?.cancel()
        automationJob = serviceScope.launch {
            if (task.usbDebuggingOnly) advanceToUsbDebugging(task)
            while (isActive && isArmed(task)) {
                try {
                    step(task)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    addLog("❌ Error: ${e.message}")
                    Log.e(TAG, "Automation error", e)
                    if (++task.idleTicks > MAX_IDLE_TICKS) finishAutomation(task)
                }
                delay(TICK_MS)
            }
        }
    }

    private fun isArmed(task: AutomationTask) = pendingAutomation === task

    /** The current screen, or null unless a Settings app is in front. */
    private fun settingsRoot(): AccessibilityNodeInfo? {
        val root = rootInActiveWindow ?: return null
        if (root.packageName?.toString() !in allowedPackages) return null
        return root
    }

    private suspend fun step(task: AutomationTask) {
        val root = settingsRoot()
        if (root == null) {
            if (++task.ticksWithoutSettings > MAX_TICKS_WITHOUT_SETTINGS) {
                addLog("⚠️ The Settings app is not on screen.")
                finishAutomation(task)
            }
            return
        }
        task.ticksWithoutSettings = 0

        when (task.phase) {
            AutomationPhase.CLICKING_BUILD -> handleBuildPhase(root, task)
            AutomationPhase.WAITING_PIN -> handlePinPhase(root, task)
            AutomationPhase.TOGGLING_USB_DEBUG -> handleUsbPhase(root, task)
        }
    }

    // ---- Finding and clicking the Build row ----

    private suspend fun handleBuildPhase(root: AccessibilityNodeInfo, task: AutomationTask) {
        if (detectPinPrompt(root)) {
            waitForPin(task)
            return
        }
        if (DeviceScanner.isDevOptionsEnabled(applicationContext)) {
            addLog("✅ Developer options confirmed enabled!")
            advanceToUsbDebugging(task)
            return
        }

        val buildNode = findBuildNode(root, task)
        if (buildNode != null) {
            clickBuildRow(buildNode, task)
            return
        }
        if (openRowTowardsAbout(root, task)) return
        if (scrollForward(root, task)) {
            task.idleTicks = 0
            return
        }

        // Nothing to do here. Allow for a page that is still loading before moving on.
        if (++task.idleTicks < MAX_IDLE_TICKS) return

        when {
            task.clickedBuildRows.isNotEmpty() -> {
                // Some TVs don't report the unlock, so see if Developer Options works anyway.
                addLog("⚠️ The TV has not confirmed Developer Mode. Trying Developer Options anyway...")
                advanceToUsbDebugging(task)
            }
            task.path.isNotEmpty() -> {
                addLog("No Build row under '${task.path.last()}'. Going back...")
                performGlobalAction(GLOBAL_ACTION_BACK)
                task.path.removeAt(task.path.lastIndex)
                task.onScreenChanged()
                delay(1000)
            }
            else -> {
                addLog("⚠️ Could not find the Build row in this TV's Settings.")
                finishAutomation(task)
            }
        }
    }

    private suspend fun clickBuildRow(buildNode: AccessibilityNodeInfo, task: AutomationTask) {
        val rowName = describe(buildNode)
        addLog("Found Build row: '$rowName'")
        task.clickedBuildRows.add(rowName)
        task.idleTicks = 0
        val target = clickableAncestor(buildNode) ?: buildNode

        for (i in 1..task.profile.clickCount) {
            if (!isArmed(task)) return
            addLog("Click $i/${task.profile.clickCount}")
            target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            delay(320)

            val current = settingsRoot() ?: continue
            if (detectPinPrompt(current)) {
                waitForPin(task)
                return
            }
            if (DeviceScanner.isDevOptionsEnabled(applicationContext)) return
        }
        addLog("Finished clicks. Verifying Developer Mode status...")
        delay(1200)
    }

    /** Opens About, or a menu that may contain it. Returns false if there is nothing new to open. */
    private suspend fun openRowTowardsAbout(root: AccessibilityNodeInfo, task: AutomationTask): Boolean {
        if (task.path.size >= MAX_MENU_DEPTH) return false

        for (label in NAVIGATION_LABELS) {
            if (label in task.path) continue
            val key = (task.path + label).joinToString("/")
            if (key in task.triedRows) continue
            val row = nodesWithText(root, label)
                .filter { hasExactText(it, label) }
                .firstNotNullOfOrNull { clickableAncestor(it) } ?: continue

            task.triedRows.add(key)
            val before = screenSignature(root)
            if (!row.performAction(AccessibilityNodeInfo.ACTION_CLICK)) continue
            addLog("Opening '$label'...")
            delay(1500)
            if (settingsRoot()?.let { screenSignature(it) } != before) {
                task.path.add(label)
                task.onScreenChanged()
            }
            return true
        }
        return false
    }

    private fun findBuildNode(root: AccessibilityNodeInfo, task: AutomationTask): AccessibilityNodeInfo? {
        fun usable(node: AccessibilityNodeInfo) = describe(node) !in task.clickedBuildRows

        for (resId in task.profile.targetResourceIds) {
            val ids = if (resId.contains(":id/")) listOf(resId)
            else listOf("${root.packageName}:id/$resId", "android:id/$resId")
            for (id in ids) {
                root.findAccessibilityNodeInfosByViewId(id)?.firstOrNull(::usable)?.let { return it }
            }
        }

        val labels = task.profile.targetLabels
        for (label in labels) {
            nodesWithText(root, label).firstOrNull { hasExactText(it, label) && usable(it) }
                ?.let { return it }
        }
        // Partial matches, e.g. "Build: 1.2.3". Skip menu rows ("My Fire TV") and long help text.
        for (label in labels) {
            nodesWithText(root, label).firstOrNull { node ->
                val text = describe(node)
                text.length <= 60 && usable(node) &&
                        NAVIGATION_LABELS.none { it.equals(text, ignoreCase = true) }
            }?.let { return it }
        }
        return null
    }

    // ---- PIN prompt: always left to the user ----

    private fun waitForPin(task: AutomationTask) {
        if (++task.pinPrompts > MAX_PIN_PROMPTS) {
            addLog("⚠️ The PIN was not accepted.")
            finishAutomation(task)
            return
        }
        _isPinPromptActive.value = true
        task.phase = AutomationPhase.WAITING_PIN
        addLog("⚠️ PIN prompt detected — please enter your TV PIN with your remote.")
    }

    private suspend fun handlePinPhase(root: AccessibilityNodeInfo, task: AutomationTask) {
        if (detectPinPrompt(root)) return
        addLog("PIN prompt closed. Verifying...")
        delay(1000)
        _isPinPromptActive.value = false
        task.clickedBuildRows.clear() // Click again if the PIN alone did not unlock it
        task.phase = AutomationPhase.CLICKING_BUILD
    }

    // ---- USB debugging ----

    private suspend fun advanceToUsbDebugging(task: AutomationTask) {
        if (DeviceScanner.isUsbDebuggingEnabled(applicationContext)) {
            finishAutomation(task)
            return
        }
        task.phase = AutomationPhase.TOGGLING_USB_DEBUG
        task.onScreenChanged()
        addLog("Opening Developer Options to turn on USB debugging...")
        if (SettingsNavigator.openDeveloperOptions(this, ::addLog)) {
            delay(2000)
        } else {
            addLog("⚠️ Could not open Developer Options on this TV.")
            finishAutomation(task)
        }
    }

    private suspend fun handleUsbPhase(root: AccessibilityNodeInfo, task: AutomationTask) {
        if (DeviceScanner.isUsbDebuggingEnabled(applicationContext)) {
            finishAutomation(task)
            return
        }

        if (USB_DIALOG_TERMS.any { nodesWithText(root, it).isNotEmpty() }) {
            if (confirmDialog(root)) {
                addLog("Confirmed the USB debugging prompt.")
                task.idleTicks = 0
                delay(1200)
                return
            }
        }

        val row = findUsbRow(root)
        if (row != null && task.usbClicks < MAX_USB_CLICKS) {
            // Only reached while debugging is off, so this can't switch it off.
            task.usbClicks++
            task.idleTicks = 0
            addLog("Found '${describe(row)}'. Turning it on...")
            (clickableAncestor(row) ?: row).performAction(AccessibilityNodeInfo.ACTION_CLICK)
            delay(1500)
            return
        }
        if (row == null && scrollForward(root, task)) {
            task.idleTicks = 0
            return
        }
        if (++task.idleTicks >= MAX_IDLE_TICKS) finishAutomation(task)
    }

    private fun findUsbRow(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        for (label in USB_LABELS) {
            val nodes = nodesWithText(root, label)
            // Must start with the label: "Revoke USB debugging authorizations" is another row.
            (nodes.firstOrNull { hasExactText(it, label) }
                ?: nodes.firstOrNull { describe(it).startsWith(label, ignoreCase = true) })
                ?.let { return it }
        }
        return null
    }

    private fun confirmDialog(root: AccessibilityNodeInfo): Boolean {
        for (label in CONFIRM_LABELS) {
            val button = nodesWithText(root, label)
                .filter { hasExactText(it, label) }
                .firstNotNullOfOrNull { clickableAncestor(it) } ?: continue
            if (button.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
        }
        return false
    }

    /** Disarms, then reports only what the system settings actually say. */
    private fun finishAutomation(task: AutomationTask) {
        if (!isArmed(task)) return
        pendingAutomation = null
        _isPinPromptActive.value = false

        val developerMode = DeviceScanner.isDevOptionsEnabled(applicationContext)
        val usbDebugging = DeviceScanner.isUsbDebuggingEnabled(applicationContext)
        addLog(
            when {
                usbDebugging -> "✅ USB debugging is confirmed ON."
                developerMode -> "⚠️ Developer Mode is on, but USB debugging is still off."
                else -> "⚠️ Developer Mode is still off."
            }
        )
        _automationComplete.value = true
    }

    // ---- Screen helpers ----

    private fun nodesWithText(root: AccessibilityNodeInfo, text: String): List<AccessibilityNodeInfo> =
        root.findAccessibilityNodeInfosByText(text).orEmpty().filterNotNull()

    private fun describe(node: AccessibilityNodeInfo): String =
        (node.text?.toString()?.takeIf { it.isNotBlank() }
            ?: node.contentDescription?.toString()
            ?: node.viewIdResourceName
            ?: "").trim()

    private fun hasExactText(node: AccessibilityNodeInfo, label: String) =
        describe(node).equals(label, ignoreCase = true)

    private fun clickableAncestor(node: AccessibilityNodeInfo): AccessibilityNodeInfo? =
        generateSequence(node) { it.parent }.firstOrNull { it.isClickable && it.isEnabled }

    private fun allNodes(root: AccessibilityNodeInfo): Sequence<AccessibilityNodeInfo> = sequence {
        yield(root)
        for (i in 0 until root.childCount) {
            root.getChild(i)?.let { yieldAll(allNodes(it)) }
        }
    }

    private fun screenSignature(root: AccessibilityNodeInfo): String =
        allNodes(root).mapNotNull { it.text?.toString() }.joinToString("|")

    private suspend fun scrollForward(root: AccessibilityNodeInfo, task: AutomationTask): Boolean {
        if (task.scrolls >= MAX_SCROLLS || task.staleScrolls >= MAX_STALE_SCROLLS) return false
        val before = screenSignature(root)
        val scrolled = allNodes(root).filter { it.isScrollable }
            .any { it.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) }
        if (!scrolled) return false

        if (task.scrolls++ == 0) addLog("Scrolling down...")
        delay(350)
        // TV lists may move one row per scroll, so several can pass before new rows appear.
        val changed = settingsRoot()?.let { screenSignature(it) } != before
        task.staleScrolls = if (changed) 0 else task.staleScrolls + 1
        return true
    }

    private fun detectPinPrompt(root: AccessibilityNodeInfo): Boolean {
        val pinTerms = listOf("PIN", "password", "pattern", "passcode")
        if (pinTerms.none { nodesWithText(root, it).isNotEmpty() }) return false
        return allNodes(root).any { node ->
            val className = node.className?.toString() ?: ""
            node.isEditable || className.contains("EditText", ignoreCase = true) ||
                    className.contains("PinEntry", ignoreCase = true) ||
                    className.contains("NumberPicker", ignoreCase = true)
        }
    }

    override fun onInterrupt() {
        Log.d(TAG, "Accessibility service interrupted")
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
        serviceScope.cancel()
        Log.d(TAG, "Accessibility service destroyed")
    }
}
