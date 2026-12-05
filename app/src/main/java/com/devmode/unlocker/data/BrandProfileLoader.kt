package com.devmode.unlocker.data

import android.content.Context
import com.google.gson.Gson
import java.io.InputStreamReader

object BrandProfileLoader {

    private var cachedProfiles: List<BrandProfile>? = null

    fun loadProfiles(context: Context): List<BrandProfile> {
        cachedProfiles?.let { return it }
        return try {
            val inputStream = context.assets.open("brand_profiles.json")
            val reader = InputStreamReader(inputStream)
            val profileList = Gson().fromJson(reader, BrandProfileList::class.java)
            reader.close()
            cachedProfiles = profileList.profiles
            profileList.profiles
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun matchProfile(context: Context, manufacturer: String, brand: String, model: String): BrandProfile {
        val profiles = loadProfiles(context)
        val mfgLower = manufacturer.lowercase()
        val brandLower = brand.lowercase()
        val modelLower = model.lowercase()

        // First try model pattern match (most specific)
        for (profile in profiles) {
            if (profile.id == "generic") continue
            for (pattern in profile.modelPatterns) {
                if (modelLower.contains(pattern.lowercase())) {
                    return profile
                }
            }
        }

        // Then try manufacturer match
        for (profile in profiles) {
            if (profile.id == "generic") continue
            for (mfg in profile.manufacturers) {
                if (mfgLower.contains(mfg.lowercase()) || mfg.lowercase().contains(mfgLower)) {
                    return profile
                }
            }
        }

        // Then try brand match
        for (profile in profiles) {
            if (profile.id == "generic") continue
            for (b in profile.brands) {
                if (brandLower.contains(b.lowercase()) || b.lowercase().contains(brandLower)) {
                    return profile
                }
            }
        }

        // Fallback to generic
        return profiles.find { it.id == "generic" } ?: BrandProfile(
            id = "generic",
            name = "Generic Android TV",
            manufacturers = emptyList(),
            brands = emptyList(),
            modelPatterns = emptyList(),
            settingsAction = "android.settings.DEVICE_INFO_SETTINGS",
            settingsPackage = "com.android.tv.settings",
            targetLabels = listOf("Build", "Build number"),
            targetResourceIds = listOf("build_number"),
            clickCount = 7,
            manualInstructions = "Go to Settings > About, find Build number, click 7 times."
        )
    }
}
