package com.devmode.unlocker.data

data class DeviceInfo(
    val manufacturer: String = "",
    val brand: String = "",
    val model: String = "",
    val device: String = "",
    val androidVersion: String = "",
    val sdkLevel: Int = 0,
    val buildDisplay: String = "",
    val devOptionsEnabled: Boolean = false,
    val usbDebuggingEnabled: Boolean = false,
    val matchedProfile: BrandProfile? = null
)
