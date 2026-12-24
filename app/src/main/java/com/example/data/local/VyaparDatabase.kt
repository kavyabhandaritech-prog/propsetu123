package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.AgencyEntity
import com.example.data.model.AuditLogEntity
import com.example.data.model.BrokerCollaborationEntity
import com.example.data.model.EnquiryEntity
import com.example.data.model.FlatmateListingEntity
import com.example.data.model.ImportBatchEntity
import com.example.data.model.LeaseRecordEntity
import com.example.data.model.ListingPrivateEntity
import com.example.data.model.NotificationEntity
import com.example.data.model.PropertyEntity
import com.example.data.model.PropertyImportRecordEntity
import com.example.data.model.PropertyMediaEntity
import com.example.data.model.PropertyPassportEventEntity
import com.example.data.model.RecentlyViewedEntity
import com.example.data.model.ReportEntity
import com.example.data.model.SavedPropertyEntity
import com.example.data.model.SavedSearchEntity
import com.example.data.model.SiteVisitEntity
import com.example.data.model.TenantRequirementEntity
import com.example.data.model.UserProfileEntity
import com.example.data.model.VerificationRecordEntity
import com.example.data.model.WhatsAppImportCandidateEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Database(
    entities = [
        UserProfileEntity::class,
        AgencyEntity::class,
        PropertyEntity::class,
        FlatmateListingEntity::class,
        TenantRequirementEntity::class,
        EnquiryEntity::class,
        SiteVisitEntity::class,
        SavedPropertyEntity::class,
        SavedSearchEntity::class,
        RecentlyViewedEntity::class,
        BrokerCollaborationEntity::class,
        NotificationEntity::class,
        ReportEntity::class,
        ImportBatchEntity::class,
        PropertyImportRecordEntity::class,
        PropertyPassportEventEntity::class,
        LeaseRecordEntity::class,
        PropertyMediaEntity::class,
        VerificationRecordEntity::class,
        AuditLogEntity::class,
        WhatsAppImportCandidateEntity::class,
        ListingPrivateEntity::class
    ],
    version = 8,
    exportSchema = false
)
@TypeConverters(VyaparConverters::class)
abstract class VyaparDatabase : RoomDatabase() {
    abstract fun dao(): VyaparDao

    companion object {
        @Volatile
        private var INSTANCE: VyaparDatabase? = null
        @Volatile
        private var hasSeededInProcess: Boolean = false
        private val seedMutex = Mutex()

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `import_batches` (
                        `id` TEXT NOT NULL,
                        `sourceType` TEXT NOT NULL,
                        `sourceLabel` TEXT NOT NULL,
                        `submittedByUserId` TEXT NOT NULL,
                        `submittedByName` TEXT NOT NULL,
                        `totalItems` INTEGER NOT NULL,
                        `processedItems` INTEGER NOT NULL,
                        `approvedCount` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `auditNote` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `property_import_records` (
                        `id` TEXT NOT NULL,
                        `batchId` TEXT NOT NULL,
                        `sourceType` TEXT NOT NULL,
                        `sourceReference` TEXT NOT NULL,
                        `rawAdvertisementText` TEXT NOT NULL,
                        `submittedByUserId` TEXT NOT NULL,
                        `submittedByName` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `city` TEXT NOT NULL,
                        `locality` TEXT NOT NULL,
                        `address` TEXT NOT NULL,
                        `pinCode` TEXT NOT NULL,
                        `carpetAreaSqFt` INTEGER NOT NULL,
                        `builtUpAreaSqFt` INTEGER NOT NULL,
                        `monthlyRentInr` INTEGER NOT NULL,
                        `securityDepositInr` INTEGER NOT NULL,
                        `floorLabel` TEXT NOT NULL,
                        `furnishingStatus` TEXT NOT NULL,
                        `amenitiesCsv` TEXT NOT NULL,
                        `brokerageTerms` TEXT NOT NULL,
                        `availabilityDate` TEXT NOT NULL,
                        `photoRefsCsv` TEXT NOT NULL,
                        `extractedContactHint` TEXT NOT NULL,
                        `missingFieldsCsv` TEXT NOT NULL,
                        `validationWarningsCsv` TEXT NOT NULL,
                        `potentialDuplicatePropertyId` TEXT NOT NULL,
                        `potentialDuplicateTitle` TEXT NOT NULL,
                        `potentialDuplicateOwnerId` TEXT NOT NULL,
                        `potentialDuplicateScore` INTEGER NOT NULL,
                        `duplicateMatchReason` TEXT NOT NULL,
                        `authorizationStatus` TEXT NOT NULL,
                        `authorizationConfirmed` INTEGER NOT NULL,
                        `contactPhotoConsentConfirmed` INTEGER NOT NULL,
                        `brokerFactsConfirmed` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `linkedPropertyId` TEXT NOT NULL,
                        `adminReviewNotes` TEXT NOT NULL,
                        `auditHistory` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `tenant_requirements` ADD COLUMN `expansionMode` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `tenant_requirements` ADD COLUMN `branchCount` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `tenant_requirements` ADD COLUMN `multiCityPlanJson` TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `property_passport_events` (
                        `id` TEXT NOT NULL,
                        `propertyId` TEXT NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `detail` TEXT NOT NULL,
                        `actorName` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `lease_records` (
                        `id` TEXT NOT NULL,
                        `ownerUserId` TEXT NOT NULL,
                        `propertyId` TEXT NOT NULL,
                        `propertyTitle` TEXT NOT NULL,
                        `documentName` TEXT NOT NULL,
                        `sourceType` TEXT NOT NULL,
                        `rawDocumentExcerpt` TEXT NOT NULL,
                        `landlordName` TEXT NOT NULL,
                        `tenantName` TEXT NOT NULL,
                        `monthlyRentInr` INTEGER NOT NULL,
                        `securityDepositInr` INTEGER NOT NULL,
                        `leaseStartDate` TEXT NOT NULL,
                        `leaseEndDate` TEXT NOT NULL,
                        `lockInPeriod` TEXT NOT NULL,
                        `noticePeriod` TEXT NOT NULL,
                        `escalationClause` TEXT NOT NULL,
                        `escalationQuote` TEXT NOT NULL,
                        `lockInQuote` TEXT NOT NULL,
                        `noticeQuote` TEXT NOT NULL,
                        `renewalDate` TEXT NOT NULL,
                        `renewalQuote` TEXT NOT NULL,
                        `maintenanceTerms` TEXT NOT NULL,
                        `maintenanceQuote` TEXT NOT NULL,
                        `reminderDate` TEXT NOT NULL,
                        `reminderEnabled` INTEGER NOT NULL,
                        `humanReviewedConfirmed` INTEGER NOT NULL,
                        `reviewNotes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Residential & historical metadata on properties
                db.execSQL("ALTER TABLE `properties` ADD COLUMN `bhkType` TEXT NOT NULL DEFAULT 'NOT_APPLICABLE'")
                db.execSQL("ALTER TABLE `properties` ADD COLUMN `bathrooms` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `properties` ADD COLUMN `occupancyType` TEXT NOT NULL DEFAULT 'ANY'")
                db.execSQL("ALTER TABLE `properties` ADD COLUMN `roomSharingType` TEXT NOT NULL DEFAULT 'ENTIRE_HOME'")
                db.execSQL("ALTER TABLE `properties` ADD COLUMN `hasAc` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `properties` ADD COLUMN `hasKitchen` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `properties` ADD COLUMN `tenantPreference` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `properties` ADD COLUMN `historicalStatus` TEXT NOT NULL DEFAULT 'FRESH_CONFIRMED'")
                db.execSQL("ALTER TABLE `properties` ADD COLUMN `sourceGroup` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `properties` ADD COLUMN `originalMessageDate` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `properties` ADD COLUMN `lastAvailabilityConfirmationNote` TEXT NOT NULL DEFAULT ''")

                // Residential preferences on tenant requirements
                db.execSQL("ALTER TABLE `tenant_requirements` ADD COLUMN `bhkPreference` TEXT NOT NULL DEFAULT 'BHK_2'")
                db.execSQL("ALTER TABLE `tenant_requirements` ADD COLUMN `occupancyPreference` TEXT NOT NULL DEFAULT 'ANY'")
                db.execSQL("ALTER TABLE `tenant_requirements` ADD COLUMN `zeroBrokerageOnly` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `tenant_requirements` ADD COLUMN `furnishingPreference` TEXT NOT NULL DEFAULT ''")

                // Multi-group & historical support on import batches & records
                db.execSQL("ALTER TABLE `import_batches` ADD COLUMN `sourceGroupName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `import_batches` ADD COLUMN `batchKind` TEXT NOT NULL DEFAULT 'ADMIN_WHATSAPP'")

                db.execSQL("ALTER TABLE `property_import_records` ADD COLUMN `bhkType` TEXT NOT NULL DEFAULT 'NOT_APPLICABLE'")
                db.execSQL("ALTER TABLE `property_import_records` ADD COLUMN `bathrooms` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `property_import_records` ADD COLUMN `maintenanceInr` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `property_import_records` ADD COLUMN `hasAc` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `property_import_records` ADD COLUMN `hasKitchen` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `property_import_records` ADD COLUMN `roomSharingType` TEXT NOT NULL DEFAULT 'ENTIRE_HOME'")
                db.execSQL("ALTER TABLE `property_import_records` ADD COLUMN `messageClass` TEXT NOT NULL DEFAULT 'PROPERTY_AVAILABLE'")
                db.execSQL("ALTER TABLE `property_import_records` ADD COLUMN `sourceGroupName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `property_import_records` ADD COLUMN `originalMessageTimestampMs` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `property_import_records` ADD COLUMN `originalMessageDate` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `property_import_records` ADD COLUMN `extractionConfidence` INTEGER NOT NULL DEFAULT 75")
                db.execSQL("ALTER TABLE `property_import_records` ADD COLUMN `historicalStatus` TEXT NOT NULL DEFAULT 'FRESH_CONFIRMED'")
                db.execSQL("ALTER TABLE `property_import_records` ADD COLUMN `publishingPermissionStatus` TEXT NOT NULL DEFAULT 'UNVERIFIED'")
                db.execSQL("ALTER TABLE `property_import_records` ADD COLUMN `whatsappMediaAttachedCsv` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `property_import_records` ADD COLUMN `duplicateMessageHash` TEXT NOT NULL DEFAULT ''")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `flatmate_listings` (
                        `id` TEXT NOT NULL,
                        `posterUserId` TEXT NOT NULL,
                        `posterName` TEXT NOT NULL,
                        `posterRoleLabel` TEXT NOT NULL,
                        `listingIntent` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `city` TEXT NOT NULL,
                        `state` TEXT NOT NULL,
                        `locality` TEXT NOT NULL,
                        `bhkConfiguration` TEXT NOT NULL,
                        `roomType` TEXT NOT NULL,
                        `occupancyType` TEXT NOT NULL,
                        `furnishingStatus` TEXT NOT NULL,
                        `rentPerPersonInr` INTEGER NOT NULL,
                        `depositPerPersonInr` INTEGER NOT NULL,
                        `maintenancePerPersonInr` INTEGER NOT NULL,
                        `brokerageNote` TEXT NOT NULL,
                        `moveInDate` TEXT NOT NULL,
                        `existingOccupantsCount` INTEGER NOT NULL,
                        `amenitiesCsv` TEXT NOT NULL,
                        `houseRules` TEXT NOT NULL,
                        `lifestylePreferences` TEXT NOT NULL,
                        `preferredCompatibilityNotes` TEXT NOT NULL,
                        `photoRefsCsv` TEXT NOT NULL,
                        `contactMasked` TEXT NOT NULL,
                        `hideContactUntilConnected` INTEGER NOT NULL,
                        `linkedPropertyId` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `isVerifiedPoster` INTEGER NOT NULL,
                        `historicalStatus` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `property_media` (
                        `id` TEXT NOT NULL,
                        `propertyId` TEXT NOT NULL,
                        `mediaType` TEXT NOT NULL,
                        `mediaUri` TEXT NOT NULL,
                        `caption` TEXT NOT NULL,
                        `consentVerified` INTEGER NOT NULL,
                        `sourceOrigin` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `verification_records` (
                        `id` TEXT NOT NULL,
                        `targetType` TEXT NOT NULL,
                        `targetId` TEXT NOT NULL,
                        `verifiedByUserId` TEXT NOT NULL,
                        `verifiedByName` TEXT NOT NULL,
                        `verificationStatus` TEXT NOT NULL,
                        `checklistSummary` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `audit_logs` (
                        `id` TEXT NOT NULL,
                        `actorUserId` TEXT NOT NULL,
                        `actorName` TEXT NOT NULL,
                        `actorRole` TEXT NOT NULL,
                        `action` TEXT NOT NULL,
                        `targetType` TEXT NOT NULL,
                        `targetId` TEXT NOT NULL,
                        `detail` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `whatsapp_import_candidates` (
                        `id` TEXT NOT NULL,
                        `batchId` TEXT NOT NULL,
                        `sourceFileName` TEXT NOT NULL,
                        `sourceRowNumber` INTEGER NOT NULL,
                        `sourceReference` TEXT NOT NULL,
                        `sourceGroupName` TEXT NOT NULL,
                        `senderName` TEXT NOT NULL,
                        `originalMessageDate` TEXT NOT NULL,
                        `originalMessageTimestampMs` INTEGER NOT NULL,
                        `rawMessageText` TEXT NOT NULL,
                        `rawContactPhone` TEXT NOT NULL,
                        `maskedContactHint` TEXT NOT NULL,
                        `messageClass` TEXT NOT NULL,
                        `classificationConfidence` INTEGER NOT NULL,
                        `extractedTitle` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `bhkType` TEXT NOT NULL,
                        `city` TEXT NOT NULL,
                        `locality` TEXT NOT NULL,
                        `monthlyRentInr` INTEGER NOT NULL,
                        `securityDepositInr` INTEGER NOT NULL,
                        `carpetAreaSqFt` INTEGER NOT NULL,
                        `furnishingStatus` TEXT NOT NULL,
                        `brokerageTerms` TEXT NOT NULL,
                        `availabilityDate` TEXT NOT NULL,
                        `amenitiesCsv` TEXT NOT NULL,
                        `historicalStatus` TEXT NOT NULL,
                        `reviewStatus` TEXT NOT NULL,
                        `duplicateScore` INTEGER NOT NULL,
                        `duplicateCandidateId` TEXT NOT NULL,
                        `duplicatePropertyId` TEXT NOT NULL,
                        `duplicateReason` TEXT NOT NULL,
                        `messageHash` TEXT NOT NULL,
                        `availabilityConfirmed` INTEGER NOT NULL,
                        `detailsConfirmed` INTEGER NOT NULL,
                        `permissionConfirmed` INTEGER NOT NULL,
                        `adminConfirmationNote` TEXT NOT NULL,
                        `convertedPropertyId` TEXT NOT NULL,
                        `auditTrail` TEXT NOT NULL,
                        `importedByUserId` TEXT NOT NULL,
                        `importedByName` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `user_profiles` ADD COLUMN `approvedCapabilitiesCsv` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `user_profiles` ADD COLUMN `pendingCapabilitiesCsv` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `user_profiles` ADD COLUMN `activeWorkspace` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `user_profiles` ADD COLUMN `capabilityStatus` TEXT NOT NULL DEFAULT 'ACTIVE'")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `properties` ADD COLUMN `listingCode` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `properties` ADD COLUMN `purpose` TEXT NOT NULL DEFAULT 'rent'")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `listing_private` (
                        `listingId` TEXT NOT NULL,
                        `ownerName` TEXT NOT NULL,
                        `ownerPhone` TEXT NOT NULL,
                        `sourceMessage` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`listingId`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): VyaparDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    VyaparDatabase::class.java,
                    "propsetu_marketplace.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_6_7,
                        MIGRATION_7_8
                    )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                seedInitialData(force = true)
                            }
                        }

                        override fun onDestructiveMigration(db: SupportSQLiteDatabase) {
                            super.onDestructiveMigration(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                seedInitialData(force = true)
                            }
                        }

                        override fun onOpen(db: SupportSQLiteDatabase) {
                            super.onOpen(db)
                            if (!hasSeededInProcess) {
                                CoroutineScope(Dispatchers.IO).launch {
                                    seedInitialData(force = false)
                                }
                            }
                        }

                        private suspend fun seedInitialData(force: Boolean) {
                            seedMutex.withLock {
                                if (!force && hasSeededInProcess) return
                                val dao = INSTANCE?.dao() ?: return
                                dao.insertUsers(SeedData.users)
                                dao.insertAgencies(SeedData.agencies)
                                dao.insertProperties(SeedData.properties)
                                dao.insertFlatmates(SeedData.flatmateListings)
                                dao.insertRequirements(SeedData.requirements)
                                dao.insertEnquiries(SeedData.enquiries)
                                dao.insertSiteVisits(SeedData.siteVisits)
                                dao.insertCollaborations(SeedData.collaborations)
                                dao.insertNotifications(SeedData.notifications)
                                dao.insertReports(SeedData.reports)
                                dao.insertAuditLogs(SeedData.auditLogs)
                                hasSeededInProcess = true
                            }
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
