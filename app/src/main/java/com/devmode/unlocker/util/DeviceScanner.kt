package com.devmode.unlocker.util

import android.content.Context
import android.os.Build
import android.provider.Settings
import com.devmode.unlocker.data.DeviceInfo
import com.devmode.unlocker.data.BrandProfileLoader

object DeviceScanner {

    fun scan(context: Context): DeviceInfo {
        val manufacturer = Build.MANUFACTURER ?: "Unknown"
        val brand = Build.BRAND ?: "Unknown"
        val model = Build.MODEL ?: "Unknown"
        val device = Build.DEVICE ?: "Unknown"
        val androidVersion = Build.VERSION.RELEASE ?: "Unknown"
        val sdkLevel = Build.VERSION.SDK_INT
        val buildDisplay = Build.DISPLAY ?: "Unknown"

        val devOptionsEnabled = try {
            Settings.Global.getInt(
                context.contentResolver,
                Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
                0
            ) == 1
        } catch (e: Exception) {
            false
        }

        val usbDebuggingEnabled = try {
            Settings.Global.getInt(
                context.contentResolver,
                Settings.Global.ADB_ENABLED,
                0
            ) == 1
        } catch (e: Exception) {
            false
        }

        val profile = BrandProfileLoader.matchProfile(context, manufacturer, brand, model)

        return DeviceInfo(
            manufacturer = manufacturer,
            brand = brand,
            model = model,
            device = device,
            androidVersion = androidVersion,
            sdkLevel = sdkLevel,
            buildDisplay = buildDisplay,
            devOptionsEnabled = devOptionsEnabled,
            usbDebuggingEnabled = usbDebuggingEnabled,
            matchedProfile = profile
        )
    }

    fun isDevOptionsEnabled(context: Context): Boolean {
        return try {
            Settings.Global.getInt(
                context.contentResolver,
                Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
                0
            ) == 1
        } catch (e: Exception) {
            false
        }
    }

    fun isUsbDebuggingEnabled(context: Context): Boolean {
        return try {
            Settings.Global.getInt(
                context.contentResolver,
                Settings.Global.ADB_ENABLED,
                0
            ) == 1
        } catch (e: Exception) {
            false
        }
    }
}
