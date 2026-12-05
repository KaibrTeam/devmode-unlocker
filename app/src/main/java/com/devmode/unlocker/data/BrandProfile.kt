package com.devmode.unlocker.data

import com.google.gson.annotations.SerializedName

data class BrandProfileList(
    @SerializedName("profiles") val profiles: List<BrandProfile>
)

data class BrandProfile(
    @SerializedName("id") val id: String,
    @SerializedName("name") val name: String,
    @SerializedName("manufacturers") val manufacturers: List<String>,
    @SerializedName("brands") val brands: List<String>,
    @SerializedName("modelPatterns") val modelPatterns: List<String>,
    @SerializedName("settingsAction") val settingsAction: String,
    @SerializedName("settingsPackage") val settingsPackage: String,
    @SerializedName("targetLabels") val targetLabels: List<String>,
    @SerializedName("targetResourceIds") val targetResourceIds: List<String>,
    @SerializedName("clickCount") val clickCount: Int,
    @SerializedName("manualInstructions") val manualInstructions: String
)
