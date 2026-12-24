package com.example.data.remote

import androidx.annotation.Keep
import com.example.data.model.AuditLogEntity
import com.example.data.model.AuthorizationStatus
import com.example.data.model.BhkType
import com.example.data.model.CandidateReviewStatus
import com.example.data.model.CollaborationStatus
import com.example.data.model.EnquiryEntity
import com.example.data.model.EnquiryStage
import com.example.data.model.FlatmateIntent
import com.example.data.model.FlatmateListingEntity
import com.example.data.model.FurnishingStatus
import com.example.data.model.HistoricalDataStatus
import com.example.data.model.ImportBatchEntity
import com.example.data.model.ImportMessageClass
import com.example.data.model.ImportRecordStatus
import com.example.data.model.ImportSourceType
import com.example.data.model.LeaseRecordEntity
import com.example.data.model.ListingPrivateEntity
import com.example.data.model.ListingStatus
import com.example.data.model.OccupancyType
import com.example.data.model.PropertyCategory
import com.example.data.model.PropertyEntity
import com.example.data.model.PropertyImportRecordEntity
import com.example.data.model.PropertyPassportEventEntity
import com.example.data.model.PublishingPermissionStatus
import com.example.data.model.ReportEntity
import com.example.data.model.ReportStatus
import com.example.data.model.RoomSharingType
import com.example.data.model.SiteVisitEntity
import com.example.data.model.SiteVisitStatus
import com.example.data.model.TenantRequirementEntity
import com.example.data.model.UserProfileEntity
import com.example.data.model.UserRole
import com.example.data.model.VerificationStatus
import com.example.data.model.WhatsAppCandidateClass
import com.example.data.model.WhatsAppImportCandidateEntity
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

inline fun <reified T : Enum<T>> safeEnumValue(raw: String, default: T): T =
    enumValues<T>().firstOrNull { it.name == raw } ?: default

@Keep
@IgnoreExtraProperties
data class FirestoreUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val role: String = UserRole.TENANT.name,
    val companyOrAgencyName: String = "",
    val city: String = "Bengaluru",
    val state: String = "Karnataka",
    val reraNumber: String = "",
    val bio: String = "",
    val verificationStatus: String = VerificationStatus.PENDING.name,
    val preferredLanguage: String = "en",
    val onboardingCompleted: Boolean = false,
    val approvedCapabilities: List<String> = emptyList(),
    val pendingCapabilities: List<String> = emptyList(),
    val activeWorkspace: String = "",
    val capabilityStatus: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toLocalEntity(): UserProfileEntity = UserProfileEntity(
        id = userId.ifBlank { id },
        fullName = fullName,
        email = email,
        phone = phone,
        role = com.example.data.model.AccessControlPolicy.sanitizeSelfSelectedRole(
            safeEnumValue(role, UserRole.TENANT)
        ),
        companyOrAgencyName = companyOrAgencyName,
        city = city,
        state = state,
        reraNumber = reraNumber,
        bio = bio,
        verificationStatus = safeEnumValue(verificationStatus, VerificationStatus.PENDING),
        approvedCapabilitiesCsv = approvedCapabilities
            .mapNotNull { com.example.data.model.UserCapability.fromRaw(it) }
            .filterNot { it.isPrivileged }
            .joinToString(",") { it.name },
        pendingCapabilitiesCsv = pendingCapabilities
            .mapNotNull { com.example.data.model.UserCapability.fromRaw(it) }
            .filterNot { it.isPrivileged }
            .joinToString(",") { it.name },
        activeWorkspace = activeWorkspace.takeUnless { it.equals("ADMIN", ignoreCase = true) }.orEmpty(),
        capabilityStatus = capabilityStatus.ifBlank { "ACTIVE" },
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreSavedProperty(
    @DocumentId val id: String = "",
    val propertyId: String = "",
    @ServerTimestamp val savedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreListingDraft(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = PropertyCategory.RESIDENTIAL_FLAT.name,
    val city: String = "",
    val locality: String = "",
    val stepIndex: Long = 0L,
    val payloadJson: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreProperty(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val localProfileId: String = "",
    val agencyId: String = "",
    val listingCode: String = "",
    val purpose: String = "rent",
    val title: String = "",
    val category: String = PropertyCategory.RESIDENTIAL_FLAT.name,
    val description: String = "",
    val state: String = "Karnataka",
    val city: String = "Bengaluru",
    val locality: String = "",
    val address: String = "",
    val pinCode: String = "560038",
    val latitude: Double = 12.9716,
    val longitude: Double = 77.6412,
    val carpetAreaSqFt: Long = 0L,
    val builtUpAreaSqFt: Long = 0L,
    val monthlyRentInr: Long = 0L,
    val securityDepositInr: Long = 0L,
    val maintenanceInr: Long = 0L,
    val floorLabel: String = "2nd Floor",
    val furnishingStatus: String = FurnishingStatus.SEMI_FURNISHED.name,
    val parkingSpaces: Long = 0L,
    val possessionDate: String = "Immediate",
    val brokerageTerms: String = "Zero Brokerage",
    val amenitiesCsv: String = "",
    val photoRefsCsv: String = "",
    val videoUrl: String = "",
    val bhkType: String = BhkType.BHK_2.name,
    val bathrooms: Long = 2L,
    val occupancyType: String = OccupancyType.ANY.name,
    val roomSharingType: String = RoomSharingType.ENTIRE_HOME.name,
    val hasAc: Boolean = false,
    val hasKitchen: Boolean = true,
    val tenantPreference: String = "",
    val historicalStatus: String = HistoricalDataStatus.FRESH_CONFIRMED.name,
    val sourceGroup: String = "",
    val originalMessageDate: String = "",
    val brokerName: String = "",
    val brokerPhoneMasked: String = "",
    val authorizationStatus: String = AuthorizationStatus.OWNER_AUTHORIZED.name,
    val listingStatus: String = ListingStatus.ACTIVE.name,
    val duplicateFlagged: Boolean = false,
    val verifiedBroker: Boolean = false,
    @ServerTimestamp val availabilityConfirmedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toLocalEntity(): PropertyEntity {
        val parsedCategory = safeEnumValue(category, PropertyCategory.RESIDENTIAL_FLAT)
        val defaultPhoto = when (parsedCategory) {
            PropertyCategory.RESIDENTIAL_FLAT, PropertyCategory.STUDIO_APARTMENT -> "drawable:img_residential_flat"
            PropertyCategory.INDEPENDENT_HOUSE -> "drawable:img_independent_house"
            PropertyCategory.PG_COLIVING, PropertyCategory.HOSTEL, PropertyCategory.SINGLE_ROOM, PropertyCategory.SHARED_ROOM -> "drawable:img_pg_hostel"
            PropertyCategory.COLIVING, PropertyCategory.FLATMATE_SHARE -> "drawable:img_flatmate_coliving"
            PropertyCategory.WAREHOUSE, PropertyCategory.INDUSTRIAL_SHED, PropertyCategory.FACTORY -> "drawable:img_warehouse_logistics"
            PropertyCategory.RETAIL_SHOP, PropertyCategory.SHOWROOM, PropertyCategory.HOSPITALITY -> "drawable:img_retail_showroom"
            else -> "drawable:img_office_space"
        }
        return PropertyEntity(
            id = id,
            ownerUserId = localProfileId.ifBlank { ownerUid },
            agencyId = agencyId,
            title = title,
            category = parsedCategory,
            description = description,
            state = state,
            city = city,
            locality = locality,
            address = address,
            pinCode = pinCode,
            latitude = latitude.takeIf { it in -90.0..90.0 && it != 0.0 } ?: 12.9716,
            longitude = longitude.takeIf { it in -180.0..180.0 && it != 0.0 } ?: 77.6412,
            carpetAreaSqFt = carpetAreaSqFt.toInt(),
            builtUpAreaSqFt = builtUpAreaSqFt.toInt(),
            monthlyRentInr = monthlyRentInr,
            securityDepositInr = securityDepositInr,
            maintenanceInr = maintenanceInr,
            floorLabel = floorLabel,
            furnishingStatus = safeEnumValue(furnishingStatus, FurnishingStatus.SEMI_FURNISHED),
            parkingSpaces = parkingSpaces.toInt(),
            possessionDate = possessionDate,
            brokerageTerms = brokerageTerms,
            amenitiesCsv = amenitiesCsv,
            photoRefsCsv = photoRefsCsv.ifBlank { defaultPhoto },
            videoUrl = videoUrl,
            brokerName = brokerName,
            brokerPhoneMasked = brokerPhoneMasked,
            authorizationStatus = safeEnumValue(authorizationStatus, AuthorizationStatus.OWNER_AUTHORIZED),
            listingStatus = safeEnumValue(listingStatus, ListingStatus.ACTIVE),
            availabilityConfirmedAt = availabilityConfirmedAt?.toDate()?.time ?: System.currentTimeMillis(),
            isVerifiedBroker = verifiedBroker,
            isDuplicateFlagged = duplicateFlagged,
            bhkType = safeEnumValue(bhkType, BhkType.NOT_APPLICABLE),
            bathrooms = bathrooms.toInt().coerceAtLeast(1),
            occupancyType = safeEnumValue(occupancyType, OccupancyType.ANY),
            roomSharingType = safeEnumValue(roomSharingType, RoomSharingType.ENTIRE_HOME),
            hasAc = hasAc,
            hasKitchen = hasKitchen,
            tenantPreference = tenantPreference,
            historicalStatus = safeEnumValue(historicalStatus, HistoricalDataStatus.FRESH_CONFIRMED),
            sourceGroup = sourceGroup,
            originalMessageDate = originalMessageDate,
            listingCode = listingCode,
            purpose = if (purpose.equals("sale", ignoreCase = true)) "sale" else "rent",
            createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
            updatedAt = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreFlatmateListing(
    @DocumentId val id: String = "",
    val posterUid: String = "",
    val posterName: String = "",
    val posterRoleLabel: String = "Working Professional",
    val listingIntent: String = FlatmateIntent.LOOKING_FOR_FLATMATE.name,
    val title: String = "",
    val city: String = "Bengaluru",
    val state: String = "Karnataka",
    val locality: String = "",
    val bhkConfiguration: String = BhkType.BHK_2.name,
    val roomType: String = RoomSharingType.PRIVATE_ROOM.name,
    val occupancyType: String = OccupancyType.WORKING_PROFESSIONALS.name,
    val furnishingStatus: String = FurnishingStatus.FULLY_FURNISHED.name,
    val rentPerPersonInr: Long = 0L,
    val depositPerPersonInr: Long = 0L,
    val maintenancePerPersonInr: Long = 0L,
    val brokerageNote: String = "Zero Brokerage",
    val moveInDate: String = "Immediate",
    val existingOccupantsCount: Long = 1L,
    val amenitiesCsv: String = "",
    val houseRules: String = "",
    val lifestylePreferences: String = "",
    val preferredCompatibilityNotes: String = "",
    val hideContactUntilConnected: Boolean = true,
    val status: String = ListingStatus.ACTIVE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toLocalEntity(): FlatmateListingEntity = FlatmateListingEntity(
        id = id,
        posterUserId = posterUid,
        posterName = posterName,
        posterRoleLabel = posterRoleLabel,
        listingIntent = safeEnumValue(listingIntent, FlatmateIntent.LOOKING_FOR_FLATMATE),
        title = title,
        city = city,
        state = state,
        locality = locality,
        bhkConfiguration = safeEnumValue(bhkConfiguration, BhkType.BHK_2),
        roomType = safeEnumValue(roomType, RoomSharingType.PRIVATE_ROOM),
        occupancyType = safeEnumValue(occupancyType, OccupancyType.WORKING_PROFESSIONALS),
        furnishingStatus = safeEnumValue(furnishingStatus, FurnishingStatus.FULLY_FURNISHED),
        rentPerPersonInr = rentPerPersonInr,
        depositPerPersonInr = depositPerPersonInr,
        maintenancePerPersonInr = maintenancePerPersonInr,
        brokerageNote = brokerageNote,
        moveInDate = moveInDate,
        existingOccupantsCount = existingOccupantsCount.toInt(),
        amenitiesCsv = amenitiesCsv,
        houseRules = houseRules,
        lifestylePreferences = lifestylePreferences,
        preferredCompatibilityNotes = preferredCompatibilityNotes,
        contactMasked = if (hideContactUntilConnected) "Connect on PropSetu to reveal" else "Verified Member",
        hideContactUntilConnected = hideContactUntilConnected,
        status = safeEnumValue(status, ListingStatus.ACTIVE),
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        updatedAt = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

/**
 * Public-safe property projection for guest browsing (/public_properties/{id}).
 * Strictly omits ownerUid, localProfileId, agencyId, full street address, exact coordinates,
 * brokerName, brokerPhoneMasked, sourceGroup, originalMessageDate, historicalStatus, and WhatsApp info.
 */
@Keep
@IgnoreExtraProperties
data class FirestorePublicProperty(
    @DocumentId val id: String = "",
    val listingCode: String = "",
    val purpose: String = "rent",
    val title: String = "",
    val category: String = PropertyCategory.RESIDENTIAL_FLAT.name,
    val description: String = "",
    val state: String = "Karnataka",
    val city: String = "Bengaluru",
    val locality: String = "",
    val pinCode: String = "560038",
    val carpetAreaSqFt: Long = 0L,
    val builtUpAreaSqFt: Long = 0L,
    val monthlyRentInr: Long = 0L,
    val securityDepositInr: Long = 0L,
    val maintenanceInr: Long = 0L,
    val floorLabel: String = "2nd Floor",
    val furnishingStatus: String = FurnishingStatus.SEMI_FURNISHED.name,
    val parkingSpaces: Long = 0L,
    val possessionDate: String = "Immediate",
    val brokerageTerms: String = "Zero Brokerage",
    val amenitiesCsv: String = "",
    val photoRefsCsv: String = "",
    val bhkType: String = BhkType.BHK_2.name,
    val bathrooms: Long = 2L,
    val occupancyType: String = OccupancyType.ANY.name,
    val roomSharingType: String = RoomSharingType.ENTIRE_HOME.name,
    val hasAc: Boolean = false,
    val hasKitchen: Boolean = true,
    val tenantPreference: String = "",
    val authorizationStatus: String = AuthorizationStatus.OWNER_AUTHORIZED.name,
    val verifiedBroker: Boolean = false,
    val listingStatus: String = ListingStatus.ACTIVE.name,
    @ServerTimestamp val availabilityConfirmedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toLocalEntity(): PropertyEntity {
        val parsedCategory = safeEnumValue(category, PropertyCategory.RESIDENTIAL_FLAT)
        val defaultPhoto = when (parsedCategory) {
            PropertyCategory.RESIDENTIAL_FLAT, PropertyCategory.STUDIO_APARTMENT -> "drawable:img_residential_flat"
            PropertyCategory.INDEPENDENT_HOUSE -> "drawable:img_independent_house"
            PropertyCategory.PG_COLIVING, PropertyCategory.HOSTEL, PropertyCategory.SINGLE_ROOM, PropertyCategory.SHARED_ROOM -> "drawable:img_pg_hostel"
            PropertyCategory.COLIVING, PropertyCategory.FLATMATE_SHARE -> "drawable:img_flatmate_coliving"
            PropertyCategory.WAREHOUSE, PropertyCategory.INDUSTRIAL_SHED, PropertyCategory.FACTORY -> "drawable:img_warehouse_logistics"
            PropertyCategory.RETAIL_SHOP, PropertyCategory.SHOWROOM, PropertyCategory.HOSPITALITY -> "drawable:img_retail_showroom"
            else -> "drawable:img_office_space"
        }
        return PropertyEntity(
            id = id,
            ownerUserId = "",
            agencyId = "",
            title = title,
            category = parsedCategory,
            description = description,
            state = state,
            city = city,
            locality = locality,
            address = "$locality, $city",
            pinCode = pinCode,
            latitude = 0.0,
            longitude = 0.0,
            carpetAreaSqFt = carpetAreaSqFt.toInt(),
            builtUpAreaSqFt = builtUpAreaSqFt.toInt(),
            monthlyRentInr = monthlyRentInr,
            securityDepositInr = securityDepositInr,
            maintenanceInr = maintenanceInr,
            floorLabel = floorLabel,
            furnishingStatus = safeEnumValue(furnishingStatus, FurnishingStatus.SEMI_FURNISHED),
            parkingSpaces = parkingSpaces.toInt(),
            possessionDate = possessionDate,
            brokerageTerms = brokerageTerms,
            amenitiesCsv = amenitiesCsv,
            photoRefsCsv = photoRefsCsv.ifBlank { defaultPhoto },
            videoUrl = "",
            brokerName = "",
            brokerPhoneMasked = "",
            authorizationStatus = safeEnumValue(authorizationStatus, AuthorizationStatus.OWNER_AUTHORIZED),
            listingStatus = safeEnumValue(listingStatus, ListingStatus.ACTIVE),
            availabilityConfirmedAt = availabilityConfirmedAt?.toDate()?.time ?: System.currentTimeMillis(),
            isVerifiedBroker = verifiedBroker,
            isDuplicateFlagged = false,
            bhkType = safeEnumValue(bhkType, BhkType.NOT_APPLICABLE),
            bathrooms = bathrooms.toInt().coerceAtLeast(1),
            occupancyType = safeEnumValue(occupancyType, OccupancyType.ANY),
            roomSharingType = safeEnumValue(roomSharingType, RoomSharingType.ENTIRE_HOME),
            hasAc = hasAc,
            hasKitchen = hasKitchen,
            tenantPreference = tenantPreference,
            historicalStatus = HistoricalDataStatus.FRESH_CONFIRMED,
            sourceGroup = "",
            originalMessageDate = "",
            listingCode = listingCode,
            purpose = if (purpose.equals("sale", ignoreCase = true)) "sale" else "rent",
            createdAt = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
            updatedAt = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreListingPrivate(
    @DocumentId val id: String = "",
    val listingId: String = "",
    val ownerName: String = "",
    val ownerPhone: String = "",
    val sourceMessage: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toLocalEntity(): ListingPrivateEntity = ListingPrivateEntity(
        listingId = listingId.ifBlank { id },
        ownerName = ownerName,
        ownerPhone = ownerPhone,
        sourceMessage = sourceMessage,
        notes = notes,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        updatedAt = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

/**
 * Public-safe flatmate listing projection for guest browsing (/public_flatmate_listings/{id}).
 * Strictly omits posterUid, posterName, phone/email, and private WhatsApp fields.
 */
@Keep
@IgnoreExtraProperties
data class FirestorePublicFlatmateListing(
    @DocumentId val id: String = "",
    val posterRoleLabel: String = "Working Professional",
    val listingIntent: String = FlatmateIntent.LOOKING_FOR_FLATMATE.name,
    val title: String = "",
    val city: String = "Bengaluru",
    val state: String = "Karnataka",
    val locality: String = "",
    val bhkConfiguration: String = BhkType.BHK_2.name,
    val roomType: String = RoomSharingType.PRIVATE_ROOM.name,
    val occupancyType: String = OccupancyType.WORKING_PROFESSIONALS.name,
    val furnishingStatus: String = FurnishingStatus.FULLY_FURNISHED.name,
    val rentPerPersonInr: Long = 0L,
    val depositPerPersonInr: Long = 0L,
    val maintenancePerPersonInr: Long = 0L,
    val brokerageNote: String = "Zero Brokerage",
    val moveInDate: String = "Immediate",
    val existingOccupantsCount: Long = 1L,
    val amenitiesCsv: String = "",
    val houseRules: String = "",
    val lifestylePreferences: String = "",
    val preferredCompatibilityNotes: String = "",
    val status: String = ListingStatus.ACTIVE.name,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toLocalEntity(): FlatmateListingEntity = FlatmateListingEntity(
        id = id,
        posterUserId = "",
        posterName = posterRoleLabel.ifBlank { "PropSetu Member" },
        posterRoleLabel = posterRoleLabel,
        listingIntent = safeEnumValue(listingIntent, FlatmateIntent.LOOKING_FOR_FLATMATE),
        title = title,
        city = city,
        state = state,
        locality = locality,
        bhkConfiguration = safeEnumValue(bhkConfiguration, BhkType.BHK_2),
        roomType = safeEnumValue(roomType, RoomSharingType.PRIVATE_ROOM),
        occupancyType = safeEnumValue(occupancyType, OccupancyType.WORKING_PROFESSIONALS),
        furnishingStatus = safeEnumValue(furnishingStatus, FurnishingStatus.FULLY_FURNISHED),
        rentPerPersonInr = rentPerPersonInr,
        depositPerPersonInr = depositPerPersonInr,
        maintenancePerPersonInr = maintenancePerPersonInr,
        brokerageNote = brokerageNote,
        moveInDate = moveInDate,
        existingOccupantsCount = existingOccupantsCount.toInt(),
        amenitiesCsv = amenitiesCsv,
        houseRules = houseRules,
        lifestylePreferences = lifestylePreferences,
        preferredCompatibilityNotes = preferredCompatibilityNotes,
        contactMasked = "Sign in to connect",
        hideContactUntilConnected = true,
        status = safeEnumValue(status, ListingStatus.ACTIVE),
        createdAt = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
        updatedAt = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}


@Keep
@IgnoreExtraProperties
data class FirestoreRequirement(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessName: String = "",
    val showBusinessPublicly: Boolean = false,
    val category: String = PropertyCategory.RESIDENTIAL_FLAT.name,
    val city: String = "Bengaluru",
    val state: String = "Karnataka",
    val preferredLocalities: String = "",
    val minAreaSqFt: Long = 0L,
    val maxAreaSqFt: Long = 0L,
    val minBudgetInr: Long = 0L,
    val maxBudgetInr: Long = 0L,
    val possessionTimeline: String = "Immediate",
    val specialRequirements: String = "",
    val bhkPreference: String = BhkType.BHK_2.name,
    val occupancyPreference: String = OccupancyType.ANY.name,
    val zeroBrokerageOnly: Boolean = false,
    val furnishingPreference: String = "",
    val expansionMode: Boolean = false,
    val branchCount: Long = 1L,
    val multiCityPlanJson: String = "",
    val status: String = "OPEN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toLocalEntity(): TenantRequirementEntity = TenantRequirementEntity(
        id = id,
        tenantUserId = userId,
        businessName = businessName,
        showBusinessPublicly = showBusinessPublicly,
        contactName = businessName,
        contactPhone = "",
        contactEmail = "",
        category = safeEnumValue(category, PropertyCategory.RESIDENTIAL_FLAT),
        city = city,
        state = state,
        preferredLocalities = preferredLocalities,
        minAreaSqFt = minAreaSqFt.toInt(),
        maxAreaSqFt = maxAreaSqFt.toInt(),
        minBudgetInr = minBudgetInr,
        maxBudgetInr = maxBudgetInr,
        businessCategory = "Residential Search",
        possessionTimeline = possessionTimeline,
        specialRequirements = specialRequirements,
        bhkPreference = safeEnumValue(bhkPreference, BhkType.BHK_2),
        occupancyPreference = safeEnumValue(occupancyPreference, OccupancyType.ANY),
        zeroBrokerageOnly = zeroBrokerageOnly,
        furnishingPreference = furnishingPreference,
        status = status,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        expansionMode = expansionMode,
        branchCount = branchCount.toInt().coerceAtLeast(1),
        multiCityPlanJson = multiCityPlanJson
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreEnquiry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val propertyId: String = "",
    val propertyTitle: String = "",
    val propertyCity: String = "",
    val tenantName: String = "",
    val businessName: String = "",
    val brokerUserId: String = "",
    val assignedBrokerName: String = "",
    val message: String = "",
    val stage: String = EnquiryStage.NEW.name,
    val followUpDate: String = "",
    val internalNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toLocalEntity(): EnquiryEntity = EnquiryEntity(
        id = id,
        propertyId = propertyId,
        propertyTitle = propertyTitle,
        propertyCity = propertyCity,
        tenantUserId = userId,
        tenantName = tenantName,
        businessName = businessName,
        tenantPhone = "",
        brokerUserId = brokerUserId,
        assignedBrokerName = assignedBrokerName,
        message = message,
        stage = safeEnumValue(stage, EnquiryStage.NEW),
        followUpDate = followUpDate,
        internalNotes = internalNotes,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        updatedAt = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreSiteVisit(
    @DocumentId val id: String = "",
    val userId: String = "",
    val propertyId: String = "",
    val propertyTitle: String = "",
    val tenantName: String = "",
    val brokerUserId: String = "",
    val brokerName: String = "",
    val scheduledDate: String = "",
    val scheduledSlot: String = "",
    val status: String = SiteVisitStatus.REQUESTED.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toLocalEntity(): SiteVisitEntity = SiteVisitEntity(
        id = id,
        propertyId = propertyId,
        propertyTitle = propertyTitle,
        tenantUserId = userId,
        tenantName = tenantName,
        brokerUserId = brokerUserId,
        brokerName = brokerName,
        scheduledDate = scheduledDate,
        scheduledSlot = scheduledSlot,
        status = safeEnumValue(status, SiteVisitStatus.REQUESTED),
        notes = notes,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreCollaboration(
    @DocumentId val id: String = "",
    val propertyId: String = "",
    val propertyTitle: String = "",
    val listingBrokerUid: String = "",
    val listingBrokerName: String = "",
    val partnerBrokerUid: String = "",
    val partnerBrokerName: String = "",
    val participantUids: List<String> = emptyList(),
    val requirementSummary: String = "",
    val clientInfoShared: Boolean = false,
    val agreedBrokerageSplit: String = "",
    val status: String = CollaborationStatus.PENDING.name,
    val auditHistory: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val targetType: String = "LISTING",
    val targetId: String = "",
    val targetTitle: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = ReportStatus.OPEN.name,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toLocalEntity(): ReportEntity = ReportEntity(
        id = id,
        targetType = targetType,
        targetId = targetId,
        targetTitle = targetTitle,
        reporterUserId = userId,
        reason = reason,
        details = details,
        status = safeEnumValue(status, ReportStatus.OPEN),
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreImportBatch(
    @DocumentId val id: String = "",
    val sourceType: String = ImportSourceType.PASTED_TEXT.name,
    val sourceLabel: String = "",
    val sourceGroupName: String = "",
    val batchKind: String = "ADMIN_WHATSAPP",
    val submittedByUserId: String = "",
    val submittedByName: String = "",
    val totalItems: Long = 0L,
    val processedItems: Long = 0L,
    val approvedCount: Long = 0L,
    val status: String = "READY_FOR_REVIEW",
    val auditNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toLocalEntity(): ImportBatchEntity = ImportBatchEntity(
        id = id,
        sourceType = safeEnumValue(sourceType, ImportSourceType.PASTED_TEXT),
        sourceLabel = sourceLabel,
        sourceGroupName = sourceGroupName,
        batchKind = batchKind,
        submittedByUserId = submittedByUserId,
        submittedByName = submittedByName,
        totalItems = totalItems.toInt(),
        processedItems = processedItems.toInt(),
        approvedCount = approvedCount.toInt(),
        status = status,
        auditNote = auditNote,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        updatedAt = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreImportRecord(
    @DocumentId val id: String = "",
    val batchId: String = "",
    val sourceType: String = ImportSourceType.PASTED_TEXT.name,
    val sourceReference: String = "",
    val rawAdvertisementText: String = "",
    val submittedByUserId: String = "",
    val submittedByName: String = "",
    val title: String = "",
    val category: String = PropertyCategory.RESIDENTIAL_FLAT.name,
    val bhkType: String = BhkType.NOT_APPLICABLE.name,
    val bathrooms: Long = 1L,
    val maintenanceInr: Long = 0L,
    val hasAc: Boolean = false,
    val hasKitchen: Boolean = false,
    val roomSharingType: String = RoomSharingType.ENTIRE_HOME.name,
    val messageClass: String = ImportMessageClass.PROPERTY_AVAILABLE.name,
    val sourceGroupName: String = "",
    val originalMessageTimestampMs: Long = 0L,
    val originalMessageDate: String = "",
    val extractionConfidence: Long = 75L,
    val historicalStatus: String = HistoricalDataStatus.FRESH_CONFIRMED.name,
    val publishingPermissionStatus: String = PublishingPermissionStatus.UNVERIFIED.name,
    val whatsappMediaAttachedCsv: String = "",
    val duplicateMessageHash: String = "",
    val city: String = "",
    val locality: String = "",
    val address: String = "",
    val pinCode: String = "",
    val carpetAreaSqFt: Long = 0L,
    val builtUpAreaSqFt: Long = 0L,
    val monthlyRentInr: Long = 0L,
    val securityDepositInr: Long = 0L,
    val floorLabel: String = "",
    val furnishingStatus: String = FurnishingStatus.SEMI_FURNISHED.name,
    val amenitiesCsv: String = "",
    val brokerageTerms: String = "",
    val availabilityDate: String = "",
    val photoRefsCsv: String = "",
    val extractedContactHint: String = "",
    val missingFieldsCsv: String = "",
    val validationWarningsCsv: String = "",
    val potentialDuplicatePropertyId: String = "",
    val potentialDuplicateTitle: String = "",
    val potentialDuplicateOwnerId: String = "",
    val potentialDuplicateScore: Long = 0L,
    val duplicateMatchReason: String = "",
    val authorizationStatus: String = AuthorizationStatus.OWNER_AUTHORIZED.name,
    val authorizationConfirmed: Boolean = false,
    val contactPhotoConsentConfirmed: Boolean = false,
    val brokerFactsConfirmed: Boolean = false,
    val status: String = ImportRecordStatus.EXTRACTED.name,
    val linkedPropertyId: String = "",
    val adminReviewNotes: String = "",
    val auditHistory: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toLocalEntity(): PropertyImportRecordEntity = PropertyImportRecordEntity(
        id = id,
        batchId = batchId,
        sourceType = safeEnumValue(sourceType, ImportSourceType.PASTED_TEXT),
        sourceReference = sourceReference,
        rawAdvertisementText = rawAdvertisementText,
        submittedByUserId = submittedByUserId,
        submittedByName = submittedByName,
        title = title,
        category = safeEnumValue(category, PropertyCategory.RESIDENTIAL_FLAT),
        bhkType = safeEnumValue(bhkType, BhkType.NOT_APPLICABLE),
        bathrooms = bathrooms.toInt().coerceAtLeast(1),
        maintenanceInr = maintenanceInr,
        hasAc = hasAc,
        hasKitchen = hasKitchen,
        roomSharingType = safeEnumValue(roomSharingType, RoomSharingType.ENTIRE_HOME),
        messageClass = safeEnumValue(messageClass, ImportMessageClass.PROPERTY_AVAILABLE),
        sourceGroupName = sourceGroupName,
        originalMessageTimestampMs = originalMessageTimestampMs,
        originalMessageDate = originalMessageDate,
        extractionConfidence = extractionConfidence.toInt().coerceIn(0, 100),
        historicalStatus = safeEnumValue(historicalStatus, HistoricalDataStatus.FRESH_CONFIRMED),
        publishingPermissionStatus = safeEnumValue(publishingPermissionStatus, PublishingPermissionStatus.UNVERIFIED),
        whatsappMediaAttachedCsv = whatsappMediaAttachedCsv,
        duplicateMessageHash = duplicateMessageHash,
        city = city,
        locality = locality,
        address = address,
        pinCode = pinCode,
        carpetAreaSqFt = carpetAreaSqFt.toInt(),
        builtUpAreaSqFt = builtUpAreaSqFt.toInt(),
        monthlyRentInr = monthlyRentInr,
        securityDepositInr = securityDepositInr,
        floorLabel = floorLabel,
        furnishingStatus = safeEnumValue(furnishingStatus, FurnishingStatus.SEMI_FURNISHED),
        amenitiesCsv = amenitiesCsv,
        brokerageTerms = brokerageTerms,
        availabilityDate = availabilityDate,
        photoRefsCsv = photoRefsCsv,
        extractedContactHint = extractedContactHint,
        missingFieldsCsv = missingFieldsCsv,
        validationWarningsCsv = validationWarningsCsv,
        potentialDuplicatePropertyId = potentialDuplicatePropertyId,
        potentialDuplicateTitle = potentialDuplicateTitle,
        potentialDuplicateOwnerId = potentialDuplicateOwnerId,
        potentialDuplicateScore = potentialDuplicateScore.toInt(),
        duplicateMatchReason = duplicateMatchReason,
        authorizationStatus = safeEnumValue(authorizationStatus, AuthorizationStatus.OWNER_AUTHORIZED),
        authorizationConfirmed = authorizationConfirmed,
        contactPhotoConsentConfirmed = contactPhotoConsentConfirmed,
        brokerFactsConfirmed = brokerFactsConfirmed,
        status = safeEnumValue(status, ImportRecordStatus.EXTRACTED),
        linkedPropertyId = linkedPropertyId,
        adminReviewNotes = adminReviewNotes,
        auditHistory = auditHistory,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        updatedAt = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestorePassportEvent(
    @DocumentId val id: String = "",
    val propertyId: String = "",
    val eventType: String = "UPDATED",
    val title: String = "",
    val detail: String = "",
    val actorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toLocalEntity(): PropertyPassportEventEntity = PropertyPassportEventEntity(
        id = id,
        propertyId = propertyId,
        eventType = eventType,
        title = title,
        detail = detail,
        actorName = actorName,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreLeaseRecord(
    @DocumentId val id: String = "",
    val ownerUserId: String = "",
    val propertyId: String = "",
    val propertyTitle: String = "",
    val documentName: String = "",
    val sourceType: String = "PASTED_TEXT",
    val rawDocumentExcerpt: String = "",
    val landlordName: String = "",
    val tenantName: String = "",
    val monthlyRentInr: Long = 0L,
    val securityDepositInr: Long = 0L,
    val leaseStartDate: String = "",
    val leaseEndDate: String = "",
    val lockInPeriod: String = "",
    val noticePeriod: String = "",
    val escalationClause: String = "",
    val escalationQuote: String = "",
    val lockInQuote: String = "",
    val noticeQuote: String = "",
    val renewalDate: String = "",
    val renewalQuote: String = "",
    val maintenanceTerms: String = "",
    val maintenanceQuote: String = "",
    val reminderDate: String = "",
    val reminderEnabled: Boolean = false,
    val humanReviewedConfirmed: Boolean = false,
    val reviewNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toLocalEntity(): LeaseRecordEntity = LeaseRecordEntity(
        id = id,
        ownerUserId = ownerUserId,
        propertyId = propertyId,
        propertyTitle = propertyTitle,
        documentName = documentName,
        sourceType = sourceType,
        rawDocumentExcerpt = rawDocumentExcerpt,
        landlordName = landlordName,
        tenantName = tenantName,
        monthlyRentInr = monthlyRentInr,
        securityDepositInr = securityDepositInr,
        leaseStartDate = leaseStartDate,
        leaseEndDate = leaseEndDate,
        lockInPeriod = lockInPeriod,
        noticePeriod = noticePeriod,
        escalationClause = escalationClause,
        escalationQuote = escalationQuote,
        lockInQuote = lockInQuote,
        noticeQuote = noticeQuote,
        renewalDate = renewalDate,
        renewalQuote = renewalQuote,
        maintenanceTerms = maintenanceTerms,
        maintenanceQuote = maintenanceQuote,
        reminderDate = reminderDate,
        reminderEnabled = reminderEnabled,
        humanReviewedConfirmed = humanReviewedConfirmed,
        reviewNotes = reviewNotes,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        updatedAt = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreAuditLog(
    @DocumentId val id: String = "",
    val actorUserId: String = "",
    val actorName: String = "",
    val actorRole: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val detail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toLocalEntity(): AuditLogEntity = AuditLogEntity(
        id = id,
        actorUserId = actorUserId,
        actorName = actorName,
        actorRole = actorRole,
        action = action,
        targetType = targetType,
        targetId = targetId,
        detail = detail,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreWhatsAppCandidate(
    @DocumentId val id: String = "",
    val batchId: String = "",
    val sourceFileName: String = "",
    val sourceRowNumber: Long = 0L,
    val sourceReference: String = "",
    val sourceGroupName: String = "",
    val senderName: String = "",
    val originalMessageDate: String = "",
    val originalMessageTimestampMs: Long = 0L,
    val rawMessageText: String = "",
    val rawContactPhone: String = "",
    val maskedContactHint: String = "",
    val messageClass: String = WhatsAppCandidateClass.OTHER_IRRELEVANT.name,
    val classificationConfidence: Long = 75L,
    val extractedTitle: String = "",
    val category: String = PropertyCategory.RESIDENTIAL_FLAT.name,
    val bhkType: String = BhkType.NOT_APPLICABLE.name,
    val city: String = "",
    val locality: String = "",
    val monthlyRentInr: Long = 0L,
    val securityDepositInr: Long = 0L,
    val carpetAreaSqFt: Long = 0L,
    val furnishingStatus: String = FurnishingStatus.SEMI_FURNISHED.name,
    val brokerageTerms: String = "",
    val availabilityDate: String = "",
    val amenitiesCsv: String = "",
    val historicalStatus: String = HistoricalDataStatus.HISTORICAL.name,
    val reviewStatus: String = CandidateReviewStatus.PENDING.name,
    val duplicateScore: Long = 0L,
    val duplicateCandidateId: String = "",
    val duplicatePropertyId: String = "",
    val duplicateReason: String = "",
    val messageHash: String = "",
    val availabilityConfirmed: Boolean = false,
    val detailsConfirmed: Boolean = false,
    val permissionConfirmed: Boolean = false,
    val adminConfirmationNote: String = "",
    val convertedPropertyId: String = "",
    val auditTrail: String = "",
    val importedByUserId: String = "",
    val importedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toLocalEntity(): WhatsAppImportCandidateEntity = WhatsAppImportCandidateEntity(
        id = id,
        batchId = batchId,
        sourceFileName = sourceFileName,
        sourceRowNumber = sourceRowNumber.toInt(),
        sourceReference = sourceReference,
        sourceGroupName = sourceGroupName,
        senderName = senderName,
        originalMessageDate = originalMessageDate,
        originalMessageTimestampMs = originalMessageTimestampMs,
        rawMessageText = rawMessageText,
        rawContactPhone = rawContactPhone,
        maskedContactHint = maskedContactHint,
        messageClass = safeEnumValue(messageClass, WhatsAppCandidateClass.OTHER_IRRELEVANT),
        classificationConfidence = classificationConfidence.toInt().coerceIn(0, 100),
        extractedTitle = extractedTitle,
        category = safeEnumValue(category, PropertyCategory.RESIDENTIAL_FLAT),
        bhkType = safeEnumValue(bhkType, BhkType.NOT_APPLICABLE),
        city = city,
        locality = locality,
        monthlyRentInr = monthlyRentInr,
        securityDepositInr = securityDepositInr,
        carpetAreaSqFt = carpetAreaSqFt.toInt(),
        furnishingStatus = safeEnumValue(furnishingStatus, FurnishingStatus.SEMI_FURNISHED),
        brokerageTerms = brokerageTerms,
        availabilityDate = availabilityDate,
        amenitiesCsv = amenitiesCsv,
        historicalStatus = safeEnumValue(historicalStatus, HistoricalDataStatus.HISTORICAL),
        reviewStatus = safeEnumValue(reviewStatus, CandidateReviewStatus.PENDING),
        duplicateScore = duplicateScore.toInt().coerceIn(0, 100),
        duplicateCandidateId = duplicateCandidateId,
        duplicatePropertyId = duplicatePropertyId,
        duplicateReason = duplicateReason,
        messageHash = messageHash,
        availabilityConfirmed = availabilityConfirmed,
        detailsConfirmed = detailsConfirmed,
        permissionConfirmed = permissionConfirmed,
        adminConfirmationNote = adminConfirmationNote,
        convertedPropertyId = convertedPropertyId,
        auditTrail = auditTrail,
        importedByUserId = importedByUserId,
        importedByName = importedByName,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        updatedAt = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

