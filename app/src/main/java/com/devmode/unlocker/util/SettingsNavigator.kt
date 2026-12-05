package com.devmode.unlocker.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings

/**
 * Finds and opens the TV's Settings app, whichever package the manufacturer ships it in.
 */
object SettingsNavigator {

    private val KNOWN_SETTINGS_PACKAGES = setOf(
        "com.android.tv.settings",
        "com.android.tvsettings",
        "com.android.settings",
        "com.amazon.tv.settings.v2",
        "com.amazon.device.settings",
        "com.amazon.tv.launcher"
    )

    private val SETTINGS_ACTIONS = listOf(
        Settings.ACTION_SETTINGS,
        Settings.ACTION_DEVICE_INFO_SETTINGS,
        Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS
    )

    private val FULL_TV_SETTINGS =
        ComponentName("com.android.tv.settings", "com.android.tv.settings.MainSettings")

    private val DEVELOPER_COMPONENTS = listOf(
        ComponentName("com.android.tv.settings", "com.android.tv.settings.system.development.DevelopmentActivity"),
        ComponentName("com.android.tvsettings", "com.android.tvsettings.system.development.DevelopmentActivity"),
        ComponentName("com.android.settings", "com.android.settings.development.DevelopmentSettingsDashboardActivity"),
        ComponentName("com.android.settings", "com.android.settings.DevelopmentSettings")
    )

    /**
     * Packages the automation may act in: the known Settings apps, plus preinstalled apps that
     * answer Android's Settings intents or have "settings" in their package name.
     * User-installed apps are never included.
     */
    @Suppress("DEPRECATION")
    fun settingsPackages(context: Context): Set<String> {
        val pm = context.packageManager
        val found = KNOWN_SETTINGS_PACKAGES.toMutableSet()

        for (action in SETTINGS_ACTIONS) {
            try {
                pm.queryIntentActivities(Intent(action), 0)
                    .mapNotNull { it.activityInfo }
                    .filter { isSystemApp(it.applicationInfo) }
                    .forEach { found.add(it.packageName) }
            } catch (_: Exception) {
            }
        }

        try {
            pm.getInstalledApplications(0)
                .filter { isSystemApp(it) && it.packageName.contains("settings", ignoreCase = true) }
                .forEach { found.add(it.packageName) }
        } catch (_: Exception) {
        }

        return found.filterNot { it == "android" || isStub(it) }.toSet()
    }

    /** Opens the About page directly. Returns false if this TV has no such shortcut. */
    fun openDeviceInfo(context: Context, action: String): Boolean =
        startAction(context, action, clearTask = true)

    /**
     * Opens the first page of Settings. Some manufacturers answer the normal shortcut with their
     * own cut-down menu, so the full Android TV menu is tried first.
     */
    fun openMainSettings(context: Context): Boolean =
        startComponent(context, FULL_TV_SETTINGS, clearTask = true) ||
                startAction(context, Settings.ACTION_SETTINGS, clearTask = true)

    /** Returns true if the TV accepted the shortcut. Some TVs accept it and then show nothing. */
    fun openAccessibilitySettings(context: Context): Boolean =
        startAction(context, Settings.ACTION_ACCESSIBILITY_SETTINGS)

    /** Opens Developer Options, stopping at the first method that works. */
    @Suppress("DEPRECATION")
    fun openDeveloperOptions(context: Context, log: (String) -> Unit = {}): Boolean {
        if (startAction(context, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) {
            log("Opened Developer Options with the standard shortcut.")
            return true
        }
        log("Standard Developer Options shortcut is unavailable.")

        for (component in DEVELOPER_COMPONENTS) {
            if (startComponent(context, component)) {
                log("Opened ${component.flattenToShortString()}")
                return true
            }
        }

        for (pkg in settingsPackages(context)) {
            val activities = try {
                context.packageManager.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES).activities
            } catch (_: Exception) {
                null
            } ?: continue

            for (activity in activities) {
                if (activity.exported && activity.name.contains("evelopment", ignoreCase = true) &&
                    startComponent(context, ComponentName(pkg, activity.name))
                ) {
                    log("Opened ${activity.name}")
                    return true
                }
            }
        }
        return false
    }

    private fun startAction(context: Context, action: String, clearTask: Boolean = false): Boolean {
        val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (clearTask) intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
        return try {
            val target = intent.resolveActivity(context.packageManager)
            // Google TV ships stubs that accept these intents but only say "not supported".
            if (target == null || isStub(target.packageName)) return false
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun startComponent(
        context: Context,
        component: ComponentName,
        clearTask: Boolean = false
    ): Boolean = try {
        val intent = Intent().setComponent(component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (clearTask) intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }

    private fun isStub(packageName: String) = packageName.contains("frameworkpackagestubs")

    private fun isSystemApp(info: ApplicationInfo): Boolean =
        info.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0

    /** For example "Skyworth 43E20 (Android 12)". */
    fun deviceLabel(): String =
        "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})"
}
