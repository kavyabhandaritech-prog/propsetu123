package com.example

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SeedData
import com.example.data.local.VyaparDatabase
import com.example.data.model.AccessControlPolicy
import com.example.data.model.AdminImportEngine
import com.example.data.model.AdminImportReviewRow
import com.example.data.model.AdminImportSourceKind
import com.example.data.model.BhkType
import com.example.data.model.DuplicateResolutionAction
import com.example.data.model.ListingPrivateEntity
import com.example.data.model.ListingStatus
import com.example.data.model.PropertyCategory
import com.example.data.model.PropertyEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdminImportAndGateTest {

    @Test
    fun `authorized admin email strictly enforces verified kavya account`() {
        assertTrue(AccessControlPolicy.isAuthorizedAdminEmail("kavyabhandaritech@gmail.com", true))
        assertTrue(AccessControlPolicy.isAuthorizedAdminEmail("KavyaBhandariTech@gmail.com ", true))
        assertFalse(AccessControlPolicy.isAuthorizedAdminEmail("kavyabhandaritech@gmail.com", false))
        assertFalse(AccessControlPolicy.isAuthorizedAdminEmail("otheruser@gmail.com", true))
        assertFalse(AccessControlPolicy.isAuthorizedAdminEmail("", true))
        assertFalse(AccessControlPolicy.isAuthorizedAdminEmail(null, true))
    }

    @Test
    fun `seed properties are never Active by default for safe pre-launch catalog`() {
        assertTrue(SeedData.properties.isNotEmpty())
        assertTrue(SeedData.properties.none { it.listingStatus == ListingStatus.ACTIVE })
        assertTrue(
            SeedData.properties.all {
                it.listingStatus == ListingStatus.DRAFT ||
                    it.listingStatus == ListingStatus.PENDING_APPROVAL
            }
        )
    }

    @Test
    fun `parseIndianPriceInr parses K, lakh, cr and rejects ambiguous numbers`() {
        assertEquals(15_000L, AdminImportEngine.parseIndianPriceInr("15k"))
        assertEquals(15_000L, AdminImportEngine.parseIndianPriceInr("₹15K /month"))
        assertEquals(4_500_000L, AdminImportEngine.parseIndianPriceInr("45 lakh"))
        assertEquals(4_500_000L, AdminImportEngine.parseIndianPriceInr("45L"))
        assertEquals(12_000_000L, AdminImportEngine.parseIndianPriceInr("1.2 cr"))
        assertEquals(32_000L, AdminImportEngine.parseIndianPriceInr("₹32,000"))
        assertNull(AdminImportEngine.parseIndianPriceInr("45"))
        assertNull(AdminImportEngine.parseIndianPriceInr("ask price"))
        assertNull(AdminImportEngine.parseIndianPriceInr("25k-30k"))
    }

    @Test
    fun `stripPhoneNumbersForPublicText removes mobile numbers cleanly`() {
        val cleaned = AdminImportEngine.stripPhoneNumbersForPublicText(
            "2BHK flat near Indiranagar Metro. Call +91 98765-43210 or 9811122233."
        )
        assertFalse(cleaned.contains("98765"))
        assertFalse(cleaned.contains("9811122233"))
        assertTrue(cleaned.contains("2BHK flat near Indiranagar Metro"))
    }

    @Test
    fun `parseRfc4180Csv handles quoted commas newlines Hindi UTF8 and pipe photo URLs`() {
        val csv = """
            listing_code,title,purpose,property_type,bhk,price,deposit,area_sqft,furnishing,floor,locality,city,available_from,description,photo_urls,owner_name,owner_phone
            PS-201,"2 BHK, Near Metro",rent,Residential Flat,2BHK,32k,1L,980,Semi-Furnished,3rd,Indiranagar,Bengaluru,Immediate,"लाइन 1
            लाइन 2 Call 9876500001",https://img.example/1.jpg|https://img.example/2.jpg,Rohan Sharma,9876500001
        """.trimIndent()

        val doc = AdminImportEngine.parseCsvDocument("test.csv", csv)
        assertFalse(doc.needsManualMapping)
        assertEquals(1, doc.rows.size)
        val rows = AdminImportEngine.buildReviewRowsFromCsv(
            doc = doc,
            mapping = doc.mapping,
            existingProperties = emptyList(),
            existingPrivates = emptyMap()
        )
        assertEquals(1, rows.size)
        val row = rows.first()
        assertEquals("PS-201", row.listingCode)
        assertEquals("2 BHK, Near Metro", row.title)
        assertEquals("rent", row.purpose)
        assertEquals(BhkType.BHK_2, row.bhk)
        assertEquals(32_000L, row.priceInr)
        assertEquals(100_000L, row.depositInr)
        assertTrue(row.description.contains("लाइन 1"))
        assertFalse(row.description.contains("9876500001"))
        assertEquals("https://img.example/1.jpg,https://img.example/2.jpg", row.photoUrlsCsv)
        assertEquals("Rohan Sharma", row.ownerName)
        assertEquals("9876500001", row.ownerPhone)
        assertFalse(row.hasRedFlag)
    }

    @Test
    fun `evaluateReviewRow flags missing required fields and detects code or owner phone duplicates`() {
        val existingProp = PropertyEntity(
            id = "prop_existing_1",
            ownerUserId = "admin-uid",
            listingCode = "PS-999",
            purpose = "rent",
            title = "2BHK Koramangala",
            category = PropertyCategory.RESIDENTIAL_FLAT,
            description = "Nice flat",
            state = "Karnataka",
            city = "Bengaluru",
            locality = "Koramangala",
            address = "Koramangala, Bengaluru",
            pinCode = "560034",
            latitude = 12.93,
            longitude = 77.62,
            carpetAreaSqFt = 1000,
            builtUpAreaSqFt = 1100,
            monthlyRentInr = 35_000L,
            securityDepositInr = 100_000L,
            maintenanceInr = 0L,
            floorLabel = "2nd",
            furnishingStatus = com.example.data.model.FurnishingStatus.SEMI_FURNISHED,
            parkingSpaces = 1,
            possessionDate = "Immediate",
            brokerageTerms = "Zero Brokerage",
            amenitiesCsv = "",
            photoRefsCsv = "",
            brokerName = "PropSetu Desk",
            brokerPhoneMasked = "Enquire",
            bhkType = BhkType.BHK_2
        )
        val privMap = mapOf(
            "prop_existing_1" to ListingPrivateEntity(
                listingId = "prop_existing_1",
                ownerName = "Asha",
                ownerPhone = "9876501122"
            )
        )

        val missingRow = AdminImportReviewRow(
            sourceKind = AdminImportSourceKind.CSV,
            rowLabel = "Row 1",
            purpose = "",
            propertyTypeInput = "",
            priceInr = 0L,
            locality = "",
            city = ""
        )
        val evalMissing = AdminImportEngine.evaluateReviewRow(missingRow, listOf(existingProp), privMap)
        assertTrue(evalMissing.hasRedFlag)
        assertTrue(evalMissing.missingRequiredFields.containsAll(listOf("purpose", "propertyType", "price", "locality", "city")))

        val codeDupRow = AdminImportReviewRow(
            sourceKind = AdminImportSourceKind.CSV,
            rowLabel = "Row 2",
            listingCode = "PS-999",
            purpose = "rent",
            propertyTypeInput = "Residential Flat",
            bhk = BhkType.BHK_2,
            priceInr = 35_000L,
            locality = "Indiranagar",
            city = "Bengaluru"
        )
        val evalCodeDup = AdminImportEngine.evaluateReviewRow(codeDupRow, listOf(existingProp), privMap)
        assertTrue(evalCodeDup.isDuplicate)
        assertTrue(evalCodeDup.hasYellowFlag)
        assertEquals("prop_existing_1", evalCodeDup.matchedDuplicatePropertyId)
        assertEquals(DuplicateResolutionAction.SKIP, evalCodeDup.duplicateAction)

        val phoneDupRow = AdminImportReviewRow(
            sourceKind = AdminImportSourceKind.WHATSAPP,
            rowLabel = "WA #1",
            listingCode = "",
            purpose = "rent",
            propertyTypeInput = "Residential Flat",
            bhk = BhkType.BHK_2,
            priceInr = 35_000L,
            locality = "Koramangala",
            city = "Bengaluru",
            ownerPhone = "+91 9876501122"
        )
        val evalPhoneDup = AdminImportEngine.evaluateReviewRow(phoneDupRow, listOf(existingProp), privMap)
        assertTrue(evalPhoneDup.isDuplicate)
        assertEquals("prop_existing_1", evalPhoneDup.matchedDuplicatePropertyId)
    }

    @Test
    fun `whatsapp parser skips system notices greetings and media omitted`() {
        val raw = """
            [12/10/2026, 9:00 AM] System: Messages and calls are end-to-end encrypted.
            [12/10/2026, 9:01 AM] +91 98111 22233: Good morning
            [12/10/2026, 9:02 AM] +91 98111 22233: <Media omitted>
            [12/10/2026, 9:05 AM] Ramesh Broker: 2BHK semi furnished flat available in HSR Layout Sector 2
            Rent 32k deposit 1L Call 9876543210
        """.trimIndent()

        val msgs = AdminImportEngine.parseWhatsAppTextToMessages(raw)
        assertEquals(1, msgs.size)
        assertEquals("Ramesh Broker", msgs.first().senderName)
        assertTrue(msgs.first().messageText.contains("HSR Layout Sector 2"))
    }

    @Test
    fun `migration 7 to 8 preserves existing properties and creates listing_private table`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dbName = "migration_7_8_test.db"
        context.deleteDatabase(dbName)

        val helperFactory = FrameworkSQLiteOpenHelperFactory()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(7) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `properties` (
                            `id` TEXT NOT NULL,
                            `ownerUserId` TEXT NOT NULL,
                            `title` TEXT NOT NULL,
                            `category` TEXT NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        "INSERT INTO `properties` (`id`, `ownerUserId`, `title`, `category`) VALUES ('p1', 'u1', 'Test Flat', 'RESIDENTIAL_FLAT')"
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val sqliteDb = helperFactory.create(config).writableDatabase
        VyaparDatabase.MIGRATION_7_8.migrate(sqliteDb)

        sqliteDb.query("SELECT listingCode, purpose FROM properties WHERE id = 'p1'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("", cursor.getString(0))
            assertEquals("rent", cursor.getString(1))
        }
        sqliteDb.execSQL(
            "INSERT INTO `listing_private` (`listingId`, `ownerName`, `ownerPhone`, `sourceMessage`, `notes`, `createdAt`, `updatedAt`) VALUES ('p1', 'Owner', '9876500001', 'WA msg', 'note', 100, 100)"
        )
        sqliteDb.query("SELECT ownerPhone FROM listing_private WHERE listingId = 'p1'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("9876500001", cursor.getString(0))
        }
        sqliteDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `pasted 227 row Mumbai WhatsApp CSV auto-maps cleanly and flags only missing price rows`() {
        val candidatePaths = listOf(
            "public/assets/aistudio/Paste_December_25__2026_-_12_29AM_2bad16f3",
            "../public/assets/aistudio/Paste_December_25__2026_-_12_29AM_2bad16f3"
        )
        val csvFile = candidatePaths.map(::File).firstOrNull { it.exists() }
        assertTrue("Expected pasted CSV fixture to exist", csvFile != null)

        val csvText = csvFile!!.readText()
        val doc = AdminImportEngine.parseCsvDocument("pasted.csv", csvText)
        assertFalse("All required columns should auto-map cleanly", doc.needsManualMapping)
        assertEquals(227, doc.rows.size)

        val rows = AdminImportEngine.buildReviewRowsFromCsv(
            doc = doc,
            mapping = doc.mapping,
            existingProperties = emptyList(),
            existingPrivates = emptyMap()
        )
        assertEquals(227, rows.size)

        val readyRows = rows.filter { !it.hasRedFlag }
        val redRows = rows.filter { it.hasRedFlag }
        assertEquals(219, readyRows.size)
        assertEquals(8, redRows.size)
        assertEquals(
            setOf("PS-034", "PS-074", "PS-075", "PS-083", "PS-084", "PS-085", "PS-093", "PS-172"),
            redRows.map { it.listingCode }.toSet()
        )
        assertTrue(redRows.all { !it.selected && it.missingRequiredFields.contains("price") })
        assertTrue(readyRows.all { it.selected && it.purpose == "rent" && it.priceInr > 0L })

        val ps001 = rows.first { it.listingCode == "PS-001" }
        assertEquals(PropertyCategory.PG_COLIVING, ps001.category)
        assertEquals("rent", ps001.purpose)
        assertEquals(17_500L, ps001.priceInr)
        assertEquals("9022190225", ps001.ownerPhone)
        assertTrue(ps001.notes.isNotBlank())
        assertTrue(ps001.sourceMessage.isNotBlank())
        assertFalse(ps001.description.contains("9022190225"))

        val ps002 = rows.first { it.listingCode == "PS-002" }
        assertEquals(PropertyCategory.SHARED_ROOM, ps002.category)
        assertEquals(BhkType.BHK_1, ps002.bhk)
    }
}
