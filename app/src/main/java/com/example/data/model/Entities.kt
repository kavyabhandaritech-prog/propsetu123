package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey val id: String,
    val fullName: String,
    val email: String,
    val phone: String,
    val role: UserRole,
    val companyOrAgencyName: String = "",
    val agencyId: String = "",
    val city: String = "Mumbai",
    val state: String = "Maharashtra",
    val reraNumber: String = "",
    val bio: String = "",
    val specialtiesCsv: String = "",
    val verificationStatus: VerificationStatus = VerificationStatus.PENDING,
    val subscriptionTier: String = "Free",
    val isActive: Boolean = true,
    val approvedCapabilitiesCsv: String = "",
    val pendingCapabilitiesCsv: String = "",
    val activeWorkspace: String = "",
    val capabilityStatus: String = "ACTIVE",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "agencies")
data class AgencyEntity(
    @PrimaryKey val id: String,
    val name: String,
    val ownerUserId: String,
    val city: String,
    val state: String,
    val reraRegistration: String,
    val description: String,
    val contactPhone: String,
    val contactEmail: String,
    val specialtiesCsv: String,
    val teamSize: Int,
    val verificationStatus: VerificationStatus = VerificationStatus.PENDING,
    val subscriptionTier: String = "Agency Network (Trial)",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "properties")
data class PropertyEntity(
    @PrimaryKey val id: String,
    val ownerUserId: String,
    val agencyId: String = "",
    val title: String,
    val category: PropertyCategory,
    val description: String,
    val state: String,
    val city: String,
    val locality: String,
    val address: String,
    val pinCode: String,
    val latitude: Double,
    val longitude: Double,
    val carpetAreaSqFt: Int,
    val builtUpAreaSqFt: Int,
    val monthlyRentInr: Long,
    val securityDepositInr: Long,
    val maintenanceInr: Long,
    val floorLabel: String,
    val furnishingStatus: FurnishingStatus,
    val parkingSpaces: Int,
    val possessionDate: String,
    val brokerageTerms: String,
    val amenitiesCsv: String,
    val photoRefsCsv: String,
    val videoUrl: String = "",
    val brokerName: String,
    val brokerPhoneMasked: String,
    val authorizationStatus: AuthorizationStatus = AuthorizationStatus.OWNER_AUTHORIZED,
    val listingStatus: ListingStatus = ListingStatus.ACTIVE,
    val availabilityConfirmedAt: Long = System.currentTimeMillis(),
    val isVerifiedBroker: Boolean = false,
    val isFeatured: Boolean = false,
    val isDuplicateFlagged: Boolean = false,
    val viewCount: Int = 0,
    // Residential-first fields
    val bhkType: BhkType = BhkType.NOT_APPLICABLE,
    val bathrooms: Int = 1,
    val occupancyType: OccupancyType = OccupancyType.ANY,
    val roomSharingType: RoomSharingType = RoomSharingType.ENTIRE_HOME,
    val hasAc: Boolean = false,
    val hasKitchen: Boolean = true,
    val tenantPreference: String = "",
    val historicalStatus: HistoricalDataStatus = HistoricalDataStatus.FRESH_CONFIRMED,
    val sourceGroup: String = "",
    val originalMessageDate: String = "",
    val lastAvailabilityConfirmationNote: String = "",
    // Warehouse / Industrial attributes
    val clearHeightFt: Int = 0,
    val loadingDocks: Int = 0,
    val truckAccess: String = "",
    val powerLoadKw: Int = 0,
    val storageCapacityInfo: String = "",
    val industrialZoning: String = "",
    val waterAvailability: String = "",
    // Office / shared elevator attributes
    val liftAvailable: Boolean = false,
    val powerBackup: String = "",
    // Retail / Showroom attributes
    val frontageFt: Int = 0,
    val roadWidthFt: Int = 0,
    val visibilityRating: String = "",
    val signagePermitted: Boolean = false,
    val listingCode: String = "",
    val purpose: String = "rent",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "listing_private")
data class ListingPrivateEntity(
    @PrimaryKey val listingId: String,
    val ownerName: String = "",
    val ownerPhone: String = "",
    val sourceMessage: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "flatmate_listings")
data class FlatmateListingEntity(
    @PrimaryKey val id: String,
    val posterUserId: String,
    val posterName: String,
    val posterRoleLabel: String = "Working Professional",
    val listingIntent: FlatmateIntent = FlatmateIntent.LOOKING_FOR_FLATMATE,
    val title: String,
    val city: String,
    val state: String,
    val locality: String,
    val bhkConfiguration: BhkType = BhkType.BHK_2,
    val roomType: RoomSharingType = RoomSharingType.PRIVATE_ROOM,
    val occupancyType: OccupancyType = OccupancyType.WORKING_PROFESSIONALS,
    val furnishingStatus: FurnishingStatus = FurnishingStatus.FULLY_FURNISHED,
    val rentPerPersonInr: Long,
    val depositPerPersonInr: Long,
    val maintenancePerPersonInr: Long = 0L,
    val brokerageNote: String = "Zero Brokerage",
    val moveInDate: String = "Immediate",
    val existingOccupantsCount: Int = 1,
    val amenitiesCsv: String = "Wi-Fi,Kitchen,Washing Machine",
    val houseRules: String = "Respect shared spaces and quiet hours after 11 PM.",
    val lifestylePreferences: String = "Non-smoking, Tidy kitchen, Flexible work schedule",
    val preferredCompatibilityNotes: String = "Open to friendly working professionals or students.",
    val photoRefsCsv: String = "drawable:img_flatmate_coliving",
    val contactMasked: String = "",
    val hideContactUntilConnected: Boolean = true,
    val linkedPropertyId: String = "",
    val status: ListingStatus = ListingStatus.ACTIVE,
    val isVerifiedPoster: Boolean = false,
    val historicalStatus: HistoricalDataStatus = HistoricalDataStatus.FRESH_CONFIRMED,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "tenant_requirements")
data class TenantRequirementEntity(
    @PrimaryKey val id: String,
    val tenantUserId: String,
    val businessName: String,
    val showBusinessPublicly: Boolean,
    val contactName: String,
    val contactPhone: String,
    val contactEmail: String,
    val category: PropertyCategory,
    val city: String,
    val state: String,
    val preferredLocalities: String,
    val minAreaSqFt: Int,
    val maxAreaSqFt: Int,
    val minBudgetInr: Long,
    val maxBudgetInr: Long,
    val businessCategory: String,
    val possessionTimeline: String,
    val specialRequirements: String,
    val bhkPreference: BhkType = BhkType.BHK_2,
    val occupancyPreference: OccupancyType = OccupancyType.ANY,
    val zeroBrokerageOnly: Boolean = false,
    val furnishingPreference: String = "",
    val status: String = "OPEN",
    val createdAt: Long = System.currentTimeMillis(),
    val expansionMode: Boolean = false,
    val branchCount: Int = 1,
    val multiCityPlanJson: String = ""
)

@Entity(tableName = "enquiries")
data class EnquiryEntity(
    @PrimaryKey val id: String,
    val propertyId: String,
    val propertyTitle: String,
    val propertyCity: String,
    val tenantUserId: String,
    val tenantName: String,
    val businessName: String,
    val tenantPhone: String,
    val brokerUserId: String,
    val assignedBrokerName: String,
    val agencyId: String = "",
    val message: String,
    val stage: EnquiryStage = EnquiryStage.NEW,
    val followUpDate: String = "",
    val internalNotes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "site_visits")
data class SiteVisitEntity(
    @PrimaryKey val id: String,
    val propertyId: String,
    val propertyTitle: String,
    val tenantUserId: String,
    val tenantName: String,
    val brokerUserId: String,
    val brokerName: String,
    val scheduledDate: String,
    val scheduledSlot: String,
    val status: SiteVisitStatus = SiteVisitStatus.REQUESTED,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_properties", primaryKeys = ["userId", "propertyId"])
data class SavedPropertyEntity(
    val userId: String,
    val propertyId: String,
    val savedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_searches")
data class SavedSearchEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val city: String,
    val categoryName: String,
    val maxBudgetInr: Long,
    val minAreaSqFt: Int,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "recently_viewed", primaryKeys = ["userId", "propertyId"])
data class RecentlyViewedEntity(
    val userId: String,
    val propertyId: String,
    val viewedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "broker_collaborations")
data class BrokerCollaborationEntity(
    @PrimaryKey val id: String,
    val propertyId: String,
    val propertyTitle: String,
    val listingBrokerId: String,
    val listingBrokerName: String,
    val partnerBrokerId: String,
    val partnerBrokerName: String,
    val requirementSummary: String,
    val privateClientDetails: String,
    val clientInfoShared: Boolean = false,
    val agreedBrokerageSplit: String,
    val status: CollaborationStatus = CollaborationStatus.PENDING,
    val auditHistory: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "notifications")
data class NotificationEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val message: String,
    val category: String,
    val relatedId: String = "",
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "reports")
data class ReportEntity(
    @PrimaryKey val id: String,
    val targetType: String, // "LISTING", "BROKER", "FLATMATE", "COMPLAINT"
    val targetId: String,
    val targetTitle: String,
    val reporterUserId: String,
    val reason: String,
    val details: String,
    val status: ReportStatus = ReportStatus.OPEN,
    val adminNotes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "import_batches")
data class ImportBatchEntity(
    @PrimaryKey val id: String,
    val sourceType: ImportSourceType,
    val sourceLabel: String,
    val sourceGroupName: String = "",
    val batchKind: String = "ADMIN_WHATSAPP",
    val submittedByUserId: String,
    val submittedByName: String,
    val totalItems: Int,
    val processedItems: Int,
    val approvedCount: Int = 0,
    val status: String = "READY_FOR_REVIEW",
    val auditNote: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "property_import_records")
data class PropertyImportRecordEntity(
    @PrimaryKey val id: String,
    val batchId: String,
    val sourceType: ImportSourceType,
    val sourceReference: String,
    val rawAdvertisementText: String,
    val submittedByUserId: String,
    val submittedByName: String,
    val title: String = "",
    val category: PropertyCategory = PropertyCategory.RESIDENTIAL_FLAT,
    val bhkType: BhkType = BhkType.NOT_APPLICABLE,
    val bathrooms: Int = 1,
    val roomSharingType: RoomSharingType = RoomSharingType.ENTIRE_HOME,
    val hasAc: Boolean = false,
    val hasKitchen: Boolean = false,
    val city: String = "",
    val locality: String = "",
    val address: String = "",
    val pinCode: String = "",
    val carpetAreaSqFt: Int = 0,
    val builtUpAreaSqFt: Int = 0,
    val monthlyRentInr: Long = 0L,
    val securityDepositInr: Long = 0L,
    val maintenanceInr: Long = 0L,
    val floorLabel: String = "",
    val furnishingStatus: FurnishingStatus = FurnishingStatus.SEMI_FURNISHED,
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
    val potentialDuplicateScore: Int = 0,
    val duplicateMatchReason: String = "",
    val messageClass: ImportMessageClass = ImportMessageClass.PROPERTY_AVAILABLE,
    val sourceGroupName: String = "",
    val originalMessageTimestampMs: Long = 0L,
    val originalMessageDate: String = "",
    val extractionConfidence: Int = 75,
    val historicalStatus: HistoricalDataStatus = HistoricalDataStatus.FRESH_CONFIRMED,
    val publishingPermissionStatus: PublishingPermissionStatus = PublishingPermissionStatus.UNVERIFIED,
    val whatsappMediaAttachedCsv: String = "",
    val duplicateMessageHash: String = "",
    val authorizationStatus: AuthorizationStatus = AuthorizationStatus.OWNER_AUTHORIZED,
    val authorizationConfirmed: Boolean = false,
    val contactPhotoConsentConfirmed: Boolean = false,
    val brokerFactsConfirmed: Boolean = false,
    val status: ImportRecordStatus = ImportRecordStatus.EXTRACTED,
    val linkedPropertyId: String = "",
    val adminReviewNotes: String = "",
    val auditHistory: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "property_passport_events")
data class PropertyPassportEventEntity(
    @PrimaryKey val id: String,
    val propertyId: String,
    val eventType: String,
    val title: String,
    val detail: String,
    val actorName: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "lease_records")
data class LeaseRecordEntity(
    @PrimaryKey val id: String,
    val ownerUserId: String,
    val propertyId: String = "",
    val propertyTitle: String = "",
    val documentName: String,
    val sourceType: String,
    val rawDocumentExcerpt: String,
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
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "property_media")
data class PropertyMediaEntity(
    @PrimaryKey val id: String,
    val propertyId: String,
    val mediaType: String = "PHOTO", // PHOTO, VIDEO, BROCHURE
    val mediaUri: String,
    val caption: String = "",
    val consentVerified: Boolean = true,
    val sourceOrigin: String = "DIRECT_UPLOAD",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "verification_records")
data class VerificationRecordEntity(
    @PrimaryKey val id: String,
    val targetType: String, // USER, PROPERTY, FLATMATE, IMPORT_RECORD
    val targetId: String,
    val verifiedByUserId: String,
    val verifiedByName: String,
    val verificationStatus: VerificationStatus,
    val checklistSummary: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val actorUserId: String,
    val actorName: String,
    val actorRole: String,
    val action: String,
    val targetType: String,
    val targetId: String,
    val detail: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "whatsapp_import_candidates")
data class WhatsAppImportCandidateEntity(
    @PrimaryKey val id: String,
    val batchId: String,
    val sourceFileName: String,
    val sourceRowNumber: Int,
    val sourceReference: String,
    val sourceGroupName: String = "",
    val senderName: String = "",
    val originalMessageDate: String = "",
    val originalMessageTimestampMs: Long = 0L,
    val rawMessageText: String,
    val rawContactPhone: String = "",
    val maskedContactHint: String = "",
    val messageClass: WhatsAppCandidateClass = WhatsAppCandidateClass.OTHER_IRRELEVANT,
    val classificationConfidence: Int = 75,
    val extractedTitle: String = "",
    val category: PropertyCategory = PropertyCategory.RESIDENTIAL_FLAT,
    val bhkType: BhkType = BhkType.NOT_APPLICABLE,
    val city: String = "",
    val locality: String = "",
    val monthlyRentInr: Long = 0L,
    val securityDepositInr: Long = 0L,
    val carpetAreaSqFt: Int = 0,
    val furnishingStatus: FurnishingStatus = FurnishingStatus.NOT_STATED,
    val brokerageTerms: String = "",
    val availabilityDate: String = "",
    val amenitiesCsv: String = "",
    val historicalStatus: HistoricalDataStatus = HistoricalDataStatus.HISTORICAL,
    val reviewStatus: CandidateReviewStatus = CandidateReviewStatus.PENDING,
    val duplicateScore: Int = 0,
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
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

