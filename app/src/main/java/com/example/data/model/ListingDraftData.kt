package com.example.data.model

import org.json.JSONObject

data class ListingDraftData(
    val stepIndex: Int = 0,
    val title: String = "",
    val categoryName: String = PropertyCategory.RESIDENTIAL_FLAT.name,
    val bhkTypeName: String = BhkType.BHK_2.name,
    val bathrooms: String = "2",
    val occupancyTypeName: String = OccupancyType.ANY.name,
    val roomSharingTypeName: String = RoomSharingType.ENTIRE_HOME.name,
    val hasAc: Boolean = false,
    val hasKitchen: Boolean = true,
    val liftAvailable: Boolean = true,
    val tenantPreference: String = "",
    val description: String = "",
    val city: String = "Bengaluru",
    val state: String = "Karnataka",
    val locality: String = "",
    val address: String = "",
    val pinCode: String = "560038",
    val latText: String = "12.9716",
    val lonText: String = "77.5946",
    val carpetArea: String = "",
    val builtUpArea: String = "",
    val monthlyRent: String = "",
    val deposit: String = "",
    val maintenance: String = "0",
    val floorLabel: String = "3rd Floor",
    val furnishingName: String = FurnishingStatus.SEMI_FURNISHED.name,
    val parking: String = "1",
    val possession: String = "Immediate",
    val brokerageTerms: String = "Zero Brokerage",
    val amenities: String = "Lift,Power Backup,24x7 Security,Covered Parking",
    val videoUrl: String = "",
    val authStatusName: String = AuthorizationStatus.OWNER_AUTHORIZED.name,
    val photoUrisCsv: String = "",
    val savedAtMillis: Long = System.currentTimeMillis()
) {
    fun toJson(): String = JSONObject().apply {
        put("stepIndex", stepIndex)
        put("title", title)
        put("categoryName", categoryName)
        put("bhkTypeName", bhkTypeName)
        put("bathrooms", bathrooms)
        put("occupancyTypeName", occupancyTypeName)
        put("roomSharingTypeName", roomSharingTypeName)
        put("hasAc", hasAc)
        put("hasKitchen", hasKitchen)
        put("liftAvailable", liftAvailable)
        put("tenantPreference", tenantPreference)
        put("description", description)
        put("city", city)
        put("state", state)
        put("locality", locality)
        put("address", address)
        put("pinCode", pinCode)
        put("latText", latText)
        put("lonText", lonText)
        put("carpetArea", carpetArea)
        put("builtUpArea", builtUpArea)
        put("monthlyRent", monthlyRent)
        put("deposit", deposit)
        put("maintenance", maintenance)
        put("floorLabel", floorLabel)
        put("furnishingName", furnishingName)
        put("parking", parking)
        put("possession", possession)
        put("brokerageTerms", brokerageTerms)
        put("amenities", amenities)
        put("videoUrl", videoUrl)
        put("authStatusName", authStatusName)
        put("photoUrisCsv", photoUrisCsv)
        put("savedAtMillis", savedAtMillis)
    }.toString()

    companion object {
        fun fromJson(raw: String): ListingDraftData? {
            if (raw.isBlank()) return null
            return try {
                val j = JSONObject(raw)
                ListingDraftData(
                    stepIndex = j.optInt("stepIndex", 0).coerceIn(0, 4),
                    title = j.optString("title", ""),
                    categoryName = j.optString("categoryName", PropertyCategory.RESIDENTIAL_FLAT.name),
                    bhkTypeName = j.optString("bhkTypeName", BhkType.BHK_2.name),
                    bathrooms = j.optString("bathrooms", "2"),
                    occupancyTypeName = j.optString("occupancyTypeName", OccupancyType.ANY.name),
                    roomSharingTypeName = j.optString("roomSharingTypeName", RoomSharingType.ENTIRE_HOME.name),
                    hasAc = j.optBoolean("hasAc", false),
                    hasKitchen = j.optBoolean("hasKitchen", true),
                    liftAvailable = j.optBoolean("liftAvailable", true),
                    tenantPreference = j.optString("tenantPreference", ""),
                    description = j.optString("description", ""),
                    city = j.optString("city", "Bengaluru"),
                    state = j.optString("state", "Karnataka"),
                    locality = j.optString("locality", ""),
                    address = j.optString("address", ""),
                    pinCode = j.optString("pinCode", "560038"),
                    latText = j.optString("latText", "12.9716"),
                    lonText = j.optString("lonText", "77.5946"),
                    carpetArea = j.optString("carpetArea", ""),
                    builtUpArea = j.optString("builtUpArea", ""),
                    monthlyRent = j.optString("monthlyRent", ""),
                    deposit = j.optString("deposit", ""),
                    maintenance = j.optString("maintenance", "0"),
                    floorLabel = j.optString("floorLabel", "3rd Floor"),
                    furnishingName = j.optString("furnishingName", FurnishingStatus.SEMI_FURNISHED.name),
                    parking = j.optString("parking", "1"),
                    possession = j.optString("possession", "Immediate"),
                    brokerageTerms = j.optString("brokerageTerms", "Zero Brokerage"),
                    amenities = j.optString("amenities", "Lift,Power Backup,24x7 Security,Covered Parking"),
                    videoUrl = j.optString("videoUrl", ""),
                    authStatusName = j.optString("authStatusName", AuthorizationStatus.OWNER_AUTHORIZED.name),
                    photoUrisCsv = j.optString("photoUrisCsv", ""),
                    savedAtMillis = j.optLong("savedAtMillis", System.currentTimeMillis())
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}
