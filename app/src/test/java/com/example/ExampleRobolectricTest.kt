package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `listingDraftData json round trip preserves fields`() {
    val original = com.example.data.model.ListingDraftData(
      stepIndex = 2,
      title = "Grade-A Office BKC",
      city = "Mumbai",
      locality = "Bandra Kurla Complex",
      carpetArea = "3200",
      monthlyRent = "480000",
      savedAtMillis = 1_700_000_000_000L
    )
    val restored = com.example.data.model.ListingDraftData.fromJson(original.toJson())
    org.junit.Assert.assertEquals(original, restored)
  }

  @Test
  fun `import batch and record persist in room database`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = androidx.room.Room.inMemoryDatabaseBuilder(
      context,
      com.example.data.local.VyaparDatabase::class.java
    ).allowMainThreadQueries().build()
    try {
      val dao = db.dao()
      val batch = com.example.data.model.ImportBatchEntity(
        id = "batch_test_1",
        sourceType = com.example.data.model.ImportSourceType.WHATSAPP_EXPORT,
        sourceLabel = "Chat.txt",
        submittedByUserId = "broker_1",
        submittedByName = "Rajesh",
        totalItems = 1,
        processedItems = 1
      )
      val rec = com.example.data.model.PropertyImportRecordEntity(
        id = "imp_test_1",
        batchId = "batch_test_1",
        sourceType = com.example.data.model.ImportSourceType.WHATSAPP_EXPORT,
        sourceReference = "Chat.txt • Broker",
        rawAdvertisementText = "2000 sqft office in Andheri East",
        submittedByUserId = "broker_1",
        submittedByName = "Rajesh",
        title = "Andheri East Office",
        city = "Mumbai",
        locality = "Andheri East",
        carpetAreaSqFt = 2000,
        monthlyRentInr = 200000L
      )
      dao.upsertImportBatch(batch)
      dao.upsertImportRecord(rec)

      val savedBatches = dao.observeAllImportBatches().first()
      val savedRecords = dao.observeAllImportRecords().first()
      org.junit.Assert.assertEquals(1, savedBatches.size)
      org.junit.Assert.assertEquals(1, savedRecords.size)
      org.junit.Assert.assertEquals("Andheri East Office", savedRecords.first().title)
    } finally {
      db.close()
    }
  }

  @Test
  fun `room migration 2 to 3 preserves tenant requirements and enables passport and lease tables`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "migration_2_3_test.db"
    context.deleteDatabase(dbName)

    val helper = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory().create(
      androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
        .name(dbName)
        .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(2) {
          override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL(
              """
              CREATE TABLE IF NOT EXISTS `tenant_requirements` (
                `id` TEXT NOT NULL,
                `tenantUserId` TEXT NOT NULL,
                `tenantName` TEXT NOT NULL,
                `businessName` TEXT NOT NULL,
                `businessType` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `state` TEXT NOT NULL,
                `city` TEXT NOT NULL,
                `preferredLocalities` TEXT NOT NULL,
                `minAreaSqFt` INTEGER NOT NULL,
                `maxAreaSqFt` INTEGER NOT NULL,
                `minBudgetInr` INTEGER NOT NULL,
                `maxBudgetInr` INTEGER NOT NULL,
                `preferredFurnishing` TEXT NOT NULL,
                `possessionTimeline` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `showBusinessPublicly` INTEGER NOT NULL,
                `status` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
              )
              """.trimIndent()
            )
            db.execSQL(
              """
              INSERT INTO `tenant_requirements` VALUES (
                'req_v2', 'tenant_1', 'Ananya', 'D2C Foods', 'Retail', 'RETAIL_SHOP',
                'Karnataka', 'Bengaluru', 'Indiranagar', 1000, 1800, 100000, 200000,
                'SEMI_FURNISHED', 'Immediate', 'Corner unit', 1, 'OPEN', 1700000000000
              )
              """.trimIndent()
            )
          }
          override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        })
        .build()
    )

    try {
      val v2Db = helper.writableDatabase
      com.example.data.local.VyaparDatabase.MIGRATION_2_3.migrate(v2Db)

      val cursor = v2Db.query("SELECT id, expansionMode, branchCount, multiCityPlanJson FROM tenant_requirements WHERE id = 'req_v2'")
      assertTrue(cursor.moveToFirst())
      org.junit.Assert.assertEquals("req_v2", cursor.getString(0))
      org.junit.Assert.assertEquals(0, cursor.getInt(1))
      org.junit.Assert.assertEquals(1, cursor.getInt(2))
      org.junit.Assert.assertEquals("", cursor.getString(3))
      cursor.close()

      val tablesCursor = v2Db.query("SELECT name FROM sqlite_master WHERE type='table' AND name IN ('property_passport_events','lease_records')")
      val createdTables = mutableSetOf<String>()
      while (tablesCursor.moveToNext()) {
        createdTables.add(tablesCursor.getString(0))
      }
      tablesCursor.close()
      assertTrue(createdTables.contains("property_passport_events"))
      assertTrue(createdTables.contains("lease_records"))
    } finally {
      helper.close()
      context.deleteDatabase(dbName)
    }

    val v3Db = androidx.room.Room.inMemoryDatabaseBuilder(
      context,
      com.example.data.local.VyaparDatabase::class.java
    ).allowMainThreadQueries().build()

    try {
      val dao = v3Db.dao()
      val req = com.example.data.local.SeedData.requirements.first().copy(
        id = "req_exp",
        expansionMode = true,
        branchCount = 3,
        multiCityPlanJson = "Bengaluru|Indiranagar|1000|1800|200000"
      )
      dao.upsertRequirement(req)
      val savedReqs = dao.observeAllRequirements().first()
      assertTrue(savedReqs.any { it.id == "req_exp" && it.expansionMode && it.branchCount == 3 })

      val evt = com.example.data.model.PropertyPassportEventEntity(
        id = "pp_1",
        propertyId = "prop_1",
        eventType = "CREATED",
        title = "Listing Created",
        detail = "Verified mandate",
        actorName = "Rohan"
      )
      dao.insertPassportEvent(evt)
      val lease = com.example.data.model.LeaseRecordEntity(
        id = "lease_1",
        ownerUserId = "broker_1",
        documentName = "BKC_Lease.pdf",
        sourceType = "PDF_DOCUMENT",
        rawDocumentExcerpt = "Rent escalation of 5% every 12 months.",
        escalationClause = "5% every 12 months",
        humanReviewedConfirmed = true,
        reminderEnabled = true,
        reminderDate = "15 Oct 2027"
      )
      dao.upsertLeaseRecord(lease)
      org.junit.Assert.assertEquals(1, dao.observePassportEventsForProperty("prop_1").first().size)
      org.junit.Assert.assertEquals(1, dao.observeAllLeaseRecords().first().size)
    } finally {
      v3Db.close()
    }
  }

  @Test
  fun `room migration 3 to 4 preserves properties and enables flatmate media verification and audit tables`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "migration_3_4_test.db"
    context.deleteDatabase(dbName)

    val helper = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory().create(
      androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
        .name(dbName)
        .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(3) {
          override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL(
              """
              CREATE TABLE IF NOT EXISTS `properties` (
                `id` TEXT NOT NULL, `ownerUserId` TEXT NOT NULL, `agencyId` TEXT NOT NULL,
                `title` TEXT NOT NULL, `category` TEXT NOT NULL, `description` TEXT NOT NULL,
                `state` TEXT NOT NULL, `city` TEXT NOT NULL, `locality` TEXT NOT NULL,
                `address` TEXT NOT NULL, `pinCode` TEXT NOT NULL, `carpetAreaSqFt` INTEGER NOT NULL,
                `builtUpAreaSqFt` INTEGER NOT NULL, `monthlyRentInr` INTEGER NOT NULL,
                `securityDepositInr` INTEGER NOT NULL, `maintenanceInr` INTEGER NOT NULL,
                `floorLabel` TEXT NOT NULL, `furnishingStatus` TEXT NOT NULL,
                `parkingSpaces` INTEGER NOT NULL, `possessionDate` TEXT NOT NULL,
                `brokerageTerms` TEXT NOT NULL, `amenitiesCsv` TEXT NOT NULL,
                `photoRefsCsv` TEXT NOT NULL, `videoUrl` TEXT NOT NULL,
                `brokerName` TEXT NOT NULL, `brokerPhoneMasked` TEXT NOT NULL,
                `authorizationStatus` TEXT NOT NULL, `listingStatus` TEXT NOT NULL,
                `isDuplicateFlagged` INTEGER NOT NULL, `isVerifiedBroker` INTEGER NOT NULL,
                `availabilityConfirmedAt` INTEGER NOT NULL, `latitudePercent` REAL NOT NULL,
                `longitudePercent` REAL NOT NULL, `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`)
              )
              """.trimIndent()
            )
            db.execSQL(
              """
              INSERT INTO `properties` VALUES (
                'prop_v3', 'owner_1', '', 'BKC Office', 'OFFICE_SPACE', 'Desc',
                'Maharashtra', 'Mumbai', 'BKC', 'G Block', '400051', 2000,
                2500, 300000, 1200000, 15000, '4th Floor', 'FULLY_FURNISHED',
                2, 'Immediate', '1 Month Rent', 'Lift', '', '', 'Rajesh', '+91 98200 •••••',
                'OWNER_AUTHORIZED', 'ACTIVE', 0, 1, 1700000000000, 0.5, 0.5, 1700000000000, 1700000000000
              )
              """.trimIndent()
            )
            db.execSQL(
              """
              CREATE TABLE IF NOT EXISTS `tenant_requirements` (
                `id` TEXT NOT NULL, `tenantUserId` TEXT NOT NULL, `tenantName` TEXT NOT NULL,
                `businessName` TEXT NOT NULL, `businessType` TEXT NOT NULL, `category` TEXT NOT NULL,
                `state` TEXT NOT NULL, `city` TEXT NOT NULL, `preferredLocalities` TEXT NOT NULL,
                `minAreaSqFt` INTEGER NOT NULL, `maxAreaSqFt` INTEGER NOT NULL,
                `minBudgetInr` INTEGER NOT NULL, `maxBudgetInr` INTEGER NOT NULL,
                `preferredFurnishing` TEXT NOT NULL, `possessionTimeline` TEXT NOT NULL,
                `notes` TEXT NOT NULL, `showBusinessPublicly` INTEGER NOT NULL,
                `status` TEXT NOT NULL, `createdAt` INTEGER NOT NULL,
                `expansionMode` INTEGER NOT NULL, `branchCount` INTEGER NOT NULL,
                `multiCityPlanJson` TEXT NOT NULL, PRIMARY KEY(`id`)
              )
              """.trimIndent()
            )
            db.execSQL(
              """
              CREATE TABLE IF NOT EXISTS `import_batches` (
                `id` TEXT NOT NULL, `sourceType` TEXT NOT NULL, `sourceLabel` TEXT NOT NULL,
                `submittedByUserId` TEXT NOT NULL, `submittedByName` TEXT NOT NULL,
                `totalItems` INTEGER NOT NULL, `processedItems` INTEGER NOT NULL,
                `approvedCount` INTEGER NOT NULL, `status` TEXT NOT NULL,
                `auditNote` TEXT NOT NULL, `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`)
              )
              """.trimIndent()
            )
            db.execSQL(
              """
              CREATE TABLE IF NOT EXISTS `property_import_records` (
                `id` TEXT NOT NULL, `batchId` TEXT NOT NULL, `sourceType` TEXT NOT NULL,
                `sourceReference` TEXT NOT NULL, `rawAdvertisementText` TEXT NOT NULL,
                `submittedByUserId` TEXT NOT NULL, `submittedByName` TEXT NOT NULL,
                `title` TEXT NOT NULL, `category` TEXT NOT NULL, `city` TEXT NOT NULL,
                `locality` TEXT NOT NULL, `address` TEXT NOT NULL, `pinCode` TEXT NOT NULL,
                `carpetAreaSqFt` INTEGER NOT NULL, `builtUpAreaSqFt` INTEGER NOT NULL,
                `monthlyRentInr` INTEGER NOT NULL, `securityDepositInr` INTEGER NOT NULL,
                `floorLabel` TEXT NOT NULL, `furnishingStatus` TEXT NOT NULL,
                `amenitiesCsv` TEXT NOT NULL, `brokerageTerms` TEXT NOT NULL,
                `availabilityDate` TEXT NOT NULL, `photoRefsCsv` TEXT NOT NULL,
                `extractedContactHint` TEXT NOT NULL, `missingFieldsCsv` TEXT NOT NULL,
                `validationWarningsCsv` TEXT NOT NULL, `potentialDuplicatePropertyId` TEXT NOT NULL,
                `potentialDuplicateTitle` TEXT NOT NULL, `potentialDuplicateOwnerId` TEXT NOT NULL,
                `potentialDuplicateScore` INTEGER NOT NULL, `duplicateMatchReason` TEXT NOT NULL,
                `authorizationStatus` TEXT NOT NULL, `authorizationConfirmed` INTEGER NOT NULL,
                `contactPhotoConsentConfirmed` INTEGER NOT NULL, `brokerFactsConfirmed` INTEGER NOT NULL,
                `status` TEXT NOT NULL, `linkedPropertyId` TEXT NOT NULL,
                `adminReviewNotes` TEXT NOT NULL, `auditHistory` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`)
              )
              """.trimIndent()
            )
          }
          override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        })
        .build()
    )

    try {
      val v3Db = helper.writableDatabase
      com.example.data.local.VyaparDatabase.MIGRATION_3_4.migrate(v3Db)

      val cursor = v3Db.query("SELECT id, bhkType, historicalStatus FROM properties WHERE id = 'prop_v3'")
      assertTrue(cursor.moveToFirst())
      org.junit.Assert.assertEquals("prop_v3", cursor.getString(0))
      org.junit.Assert.assertEquals("NOT_APPLICABLE", cursor.getString(1))
      org.junit.Assert.assertEquals("FRESH_CONFIRMED", cursor.getString(2))
      cursor.close()

      val tablesCursor = v3Db.query(
        "SELECT name FROM sqlite_master WHERE type='table' AND name IN ('flatmate_listings','property_media','verification_records','audit_logs')"
      )
      val created = mutableSetOf<String>()
      while (tablesCursor.moveToNext()) created.add(tablesCursor.getString(0))
      tablesCursor.close()
      assertTrue(created.containsAll(listOf("flatmate_listings", "property_media", "verification_records", "audit_logs")))
    } finally {
      helper.close()
      context.deleteDatabase(dbName)
    }

    val v4Db = androidx.room.Room.inMemoryDatabaseBuilder(
      context,
      com.example.data.local.VyaparDatabase::class.java
    ).allowMainThreadQueries().build()

    try {
      val dao = v4Db.dao()
      val fm = com.example.data.local.SeedData.flatmateListings.first().copy(id = "fm_room_test")
      dao.upsertFlatmate(fm)
      val log = com.example.data.model.AuditLogEntity(
        id = "audit_test_1",
        actorUserId = "admin_1",
        actorName = "Admin",
        actorRole = "ADMIN",
        action = "TEST_ACTION",
        targetType = "FLATMATE",
        targetId = "fm_room_test",
        detail = "Verified Room v4 round trip"
      )
      dao.insertAuditLog(log)
      assertTrue(dao.observeAllFlatmates().first().any { it.id == "fm_room_test" })
      assertTrue(dao.observeAllAuditLogs().first().any { it.id == "audit_test_1" })
    } finally {
      v4Db.close()
    }
  }

  @Test
  fun `whatsApp zip extractor parses chat text and extracts quarantined media`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val baos = java.io.ByteArrayOutputStream()
    java.util.zip.ZipOutputStream(baos).use { zos ->
      zos.putNextEntry(java.util.zip.ZipEntry("_chat.txt"))
      zos.write(
        "10/09/25, 11:00 am - Aman: 2 BHK flat Indiranagar Bengaluru rent 38K deposit 1.5L <attached: IMG-001.jpg>\n".toByteArray()
      )
      zos.closeEntry()
      zos.putNextEntry(java.util.zip.ZipEntry("IMG-001.jpg"))
      zos.write(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte()))
      zos.closeEntry()
    }
    val outDir = java.io.File(context.cacheDir, "wa_zip_unit_test")
    val result = com.example.data.model.ImportParserAndValidator.parseWhatsAppZipStream(
      inputStream = baos.toByteArray().inputStream(),
      attachmentOutputDir = outDir,
      fileLabel = "WhatsApp Chat with Indiranagar Sep.zip"
    )
    try {
      org.junit.Assert.assertEquals(1, result.extractedPhotoCount)
      org.junit.Assert.assertEquals(1, result.messages.size)
      assertTrue(result.messages.first().attachedImageUris.first().contains("IMG-001.jpg"))
    } finally {
      outDir.deleteRecursively()
    }
  }

  @Test
  fun `room migration 4 to 5 creates whatsapp_import_candidates and preserves existing v4 tables`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "migration_4_5_test.db"
    context.deleteDatabase(dbName)

    val helper = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory().create(
      androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
        .name(dbName)
        .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(4) {
          override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `properties` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, PRIMARY KEY(`id`))")
            db.execSQL("INSERT INTO `properties` VALUES ('prop_v4', 'Koramangala 2BHK')")
          }
          override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        })
        .build()
    )

    try {
      val v4Db = helper.writableDatabase
      com.example.data.local.VyaparDatabase.MIGRATION_4_5.migrate(v4Db)

      val propCursor = v4Db.query("SELECT id, title FROM properties WHERE id = 'prop_v4'")
      assertTrue(propCursor.moveToFirst())
      org.junit.Assert.assertEquals("Koramangala 2BHK", propCursor.getString(1))
      propCursor.close()

      val tableCursor = v4Db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='whatsapp_import_candidates'")
      assertTrue(tableCursor.moveToFirst())
      tableCursor.close()
    } finally {
      helper.close()
      context.deleteDatabase(dbName)
    }

    val v5Db = androidx.room.Room.inMemoryDatabaseBuilder(
      context,
      com.example.data.local.VyaparDatabase::class.java
    ).allowMainThreadQueries().build()

    try {
      val dao = v5Db.dao()
      val cand = com.example.data.model.WhatsAppImportCandidateEntity(
        id = "wac_test_1",
        batchId = "batch_wa_543",
        sourceFileName = "543_messages.csv",
        sourceRowNumber = 1,
        sourceReference = "BLR Rentals • Sender 1",
        sourceGroupName = "BLR Rentals",
        senderName = "Sender 1",
        originalMessageDate = "2025-09-14",
        rawMessageText = "2 BHK flat available in Indiranagar rent 42K call 9845011223",
        rawContactPhone = "9845011223",
        maskedContactHint = "+91 98450 •••••",
        messageClass = com.example.data.model.WhatsAppCandidateClass.AVAILABLE_PROPERTIES,
        reviewStatus = com.example.data.model.CandidateReviewStatus.NEEDS_CONFIRMATION
      )
      dao.upsertWhatsAppCandidates(listOf(cand))
      val stored = dao.observeAllWhatsAppCandidates().first()
      org.junit.Assert.assertEquals(1, stored.size)
      org.junit.Assert.assertEquals("9845011223", stored.first().rawContactPhone)
      org.junit.Assert.assertEquals(com.example.data.model.WhatsAppCandidateClass.AVAILABLE_PROPERTIES, stored.first().messageClass)
    } finally {
      v5Db.close()
    }
  }
}


