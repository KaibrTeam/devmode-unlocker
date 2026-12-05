package com.devmode.unlocker.util

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import com.devmode.unlocker.service.DevModeAccessibilityService

object AccessibilityUtil {

    fun isServiceEnabled(context: Context): Boolean {
        // Direct instance check
        if (DevModeAccessibilityService.instance != null) {
            return true
        }

        // AccessibilityManager check with FEEDBACK_ALL_MASK
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        if (am != null) {
            val enabledServices = am.getEnabledAccessibilityServiceList(
                AccessibilityServiceInfo.FEEDBACK_ALL_MASK
            )
            val myComponent = ComponentName(context, DevModeAccessibilityService::class.java)

            val isFoundInAm = enabledServices.any { info ->
                val serviceComponent = ComponentName.unflattenFromString(info.id)
                serviceComponent == myComponent ||
                        info.id.contains(context.packageName)
            }
            if (isFoundInAm) return true
        }

        // Settings.Secure fallback check
        try {
            val enabledServicesSetting = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: ""
            val myPackage = context.packageName
            val myClass = DevModeAccessibilityService::class.java.name

            if (enabledServicesSetting.contains(myPackage) &&
                (enabledServicesSetting.contains(myClass) || enabledServicesSetting.contains("DevModeAccessibilityService"))
            ) {
                return true
            }
        } catch (_: Exception) {
            // Ignored on restricted profiles
        }

        return false
    }

    fun isServiceRunning(): Boolean {
        return DevModeAccessibilityService.instance != null
    }

    fun getServiceComponentName(context: Context): String {
        val component = ComponentName(context, DevModeAccessibilityService::class.java)
        return component.flattenToShortString()
    }
}
