package com.example

import com.example.data.model.BhkType
import com.example.data.model.CandidateReviewStatus
import com.example.data.model.DuplicateMatchKind
import com.example.data.model.FurnishingStatus
import com.example.data.model.PropertyCategory
import com.example.data.model.PropertyEntity
import com.example.data.model.RentBasis
import com.example.data.model.RoomSharingType
import com.example.data.model.SharedDuplicateChecker
import com.example.data.model.WhatsAppCandidateClass
import com.example.data.model.WhatsAppCandidateCsvEngine
import com.example.data.model.WhatsAppImportCandidateEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedDuplicateCheckerTest {

    private fun cand(
        id: String,
        sourceRef: String = "",
        fileName: String = "march_chat.csv",
        title: String = "2 BHK in Bandra West",
        msgClass: WhatsAppCandidateClass = WhatsAppCandidateClass.AVAILABLE_PROPERTIES,
        category: PropertyCategory = PropertyCategory.RESIDENTIAL_FLAT,
        bhk: BhkType = BhkType.BHK_2,
        city: String = "Mumbai",
        locality: String = "Bandra West",
        rent: Long = 65000L,
        deposit: Long = 200000L,
        phone: String = "9876543210",
        rawText: String = "2 BHK semi furnished flat in Bandra West rent 65k deposit 2L call 9876543210",
        convertedPropertyId: String = "",
        reviewStatus: CandidateReviewStatus = CandidateReviewStatus.PENDING,
        availTick: Boolean = false,
        detailsTick: Boolean = false,
        permTick: Boolean = false,
        adminNote: String = "",
        auditTrail: String = ""
    ): WhatsAppImportCandidateEntity = WhatsAppImportCandidateEntity(
        id = id,
        batchId = "batch_1",
        sourceFileName = fileName,
        sourceRowNumber = 1,
        sourceReference = sourceRef,
        sourceGroupName = "Mumbai Rentals",
        rawMessageText = rawText,
        rawContactPhone = phone,
        messageClass = msgClass,
        extractedTitle = title,
        category = category,
        bhkType = bhk,
        city = city,
        locality = locality,
        monthlyRentInr = rent,
        securityDepositInr = deposit,
        furnishingStatus = FurnishingStatus.SEMI_FURNISHED,
        reviewStatus = reviewStatus,
        messageHash = WhatsAppCandidateCsvEngine.computeStableMessageHash(rawText),
        convertedPropertyId = convertedPropertyId,
        availabilityConfirmed = availTick,
        detailsConfirmed = detailsTick,
        permissionConfirmed = permTick,
        adminConfirmationNote = adminNote,
        auditTrail = auditTrail
    )

    @Test
    fun importing148RowsTwiceKeepsExactly148Records() {
        val batch = (1..148).map { i ->
            cand(
                id = "wac_$i",
                sourceRef = "PS-${i.toString().padStart(3, '0')}",
                rent = 30000L + (i * 500L),
                rawText = "Unique flat number $i available in Andheri West rent ${30000 + i * 500} contact 98765${i.toString().padStart(5, '0')}"
            )
        }
        val first = SharedDuplicateChecker.planImport(emptyList(), batch)
        assertEquals(148, first.toInsert.size)
        assertEquals(0, first.skippedExactCount)

        val second = SharedDuplicateChecker.planImport(first.toInsert, batch)
        assertEquals(0, second.toInsert.size)
        assertEquals(0, second.toUpdate.size)
        assertEquals(148, second.skippedExactCount)
    }

    @Test
    fun menAndWomenSameRentAreNeverDuplicates() {
        val men = cand(
            id = "m1",
            sourceRef = "PS-010",
            msgClass = WhatsAppCandidateClass.PG_AND_HOSTEL,
            category = PropertyCategory.PG_COLIVING,
            bhk = BhkType.NOT_APPLICABLE,
            rent = 12000L,
            deposit = 24000L,
            rawText = "Boys PG in Powai double sharing rent 12000 per person meals included"
        )
        val women = cand(
            id = "w1",
            sourceRef = "PS-011",
            msgClass = WhatsAppCandidateClass.PG_AND_HOSTEL,
            category = PropertyCategory.PG_COLIVING,
            bhk = BhkType.NOT_APPLICABLE,
            rent = 12000L,
            deposit = 24000L,
            rawText = "Girls PG in Powai double sharing rent 12000 per person meals included"
        )
        val res = SharedDuplicateChecker.classifyPair(
            SharedDuplicateChecker.signatureOf(men),
            SharedDuplicateChecker.signatureOf(women)
        )
        assertEquals(DuplicateMatchKind.NONE, res.kind)
    }

    @Test
    fun singleVsDoubleMasterVsCommonFullFlatVsSharedAreNeverDuplicates() {
        val single = cand(
            id = "s1", msgClass = WhatsAppCandidateClass.PG_AND_HOSTEL, category = PropertyCategory.PG_COLIVING,
            bhk = BhkType.NOT_APPLICABLE, rent = 14000L,
            rawText = "Single occupancy room in Andheri rent 14000 per person"
        )
        val dbl = cand(
            id = "d1", msgClass = WhatsAppCandidateClass.PG_AND_HOSTEL, category = PropertyCategory.PG_COLIVING,
            bhk = BhkType.NOT_APPLICABLE, rent = 14000L,
            rawText = "Double sharing room in Andheri rent 14000 per person"
        )
        assertEquals(
            DuplicateMatchKind.NONE,
            SharedDuplicateChecker.classifyPair(SharedDuplicateChecker.signatureOf(single), SharedDuplicateChecker.signatureOf(dbl)).kind
        )

        val master = cand(
            id = "ma1", msgClass = WhatsAppCandidateClass.FLATMATE_VACANCIES, category = PropertyCategory.FLATMATE_SHARE,
            bhk = BhkType.BHK_2, rent = 22000L,
            rawText = "Master bedroom available in 2 BHK Lower Parel rent 22000"
        )
        val common = cand(
            id = "co1", msgClass = WhatsAppCandidateClass.FLATMATE_VACANCIES, category = PropertyCategory.FLATMATE_SHARE,
            bhk = BhkType.BHK_2, rent = 22000L,
            rawText = "Common room available in 2 BHK Lower Parel rent 22000"
        )
        assertEquals(
            DuplicateMatchKind.NONE,
            SharedDuplicateChecker.classifyPair(SharedDuplicateChecker.signatureOf(master), SharedDuplicateChecker.signatureOf(common)).kind
        )

        val fullFlat = cand(
            id = "ff1", msgClass = WhatsAppCandidateClass.AVAILABLE_PROPERTIES, category = PropertyCategory.RESIDENTIAL_FLAT,
            bhk = BhkType.BHK_2, rent = 50000L,
            rawText = "Entire flat 2 BHK Bandra rent 50000"
        )
        val shared = cand(
            id = "sh1", msgClass = WhatsAppCandidateClass.AVAILABLE_PROPERTIES, category = PropertyCategory.SHARED_ROOM,
            bhk = BhkType.BHK_2, rent = 50000L,
            rawText = "Double sharing room 2 BHK Bandra rent 50000"
        )
        assertEquals(
            DuplicateMatchKind.NONE,
            SharedDuplicateChecker.classifyPair(SharedDuplicateChecker.signatureOf(fullFlat), SharedDuplicateChecker.signatureOf(shared)).kind
        )
    }

    @Test
    fun sameFlatInTwoFilesFlaggedAsMaybeDuplicateWithoutMerging() {
        val fileA = cand(
            id = "a1", fileName = "file_a.csv", sourceRef = "A-001", rent = 65000L, deposit = 200000L,
            rawText = "2 BHK flat in Bandra West near Pali Hill rent 65k deposit 2 lakh 9876543210"
        )
        val fileB = cand(
            id = "b1", fileName = "file_b.csv", sourceRef = "B-001", rent = 66000L, deposit = 200000L,
            rawText = "Spacious 2 BHK flat Bandra West Pali Hill rent 66000 deposit 2L call 9876543210"
        )
        val plan = SharedDuplicateChecker.planImport(listOf(fileA), listOf(fileB))
        assertEquals(1, plan.toInsert.size)
        assertEquals(1, plan.probableFlaggedCount)
        assertEquals(CandidateReviewStatus.NEEDS_CONFIRMATION, plan.toInsert.first().reviewStatus)
        assertTrue(plan.toInsert.first().duplicateReason.startsWith("Maybe duplicate"))
    }

    @Test
    fun reimportOfSameListingCodePreservesAdminTicksAndNote() {
        val existing = cand(
            id = "wac_ps028",
            sourceRef = "PS-028",
            title = "Admin Verified Title",
            rent = 58000L,
            availTick = true,
            detailsTick = true,
            permTick = false,
            adminNote = "Spoke to owner Rajesh",
            auditTrail = "[ADMIN_EDITED]"
        )
        val newerCsvRow = cand(
            id = "wac_ps028_new",
            sourceRef = "PS-028",
            fileName = "april_update.csv",
            title = "Raw CSV Title",
            rent = 62000L,
            rawText = "Updated April message for PS-028 rent 62000"
        )
        val plan = SharedDuplicateChecker.planImport(listOf(existing), listOf(newerCsvRow))
        assertEquals(0, plan.toInsert.size)
        // Admin-edited PS-028 has all edited fields, ticks & notes preserved untouched
        assertEquals(0, plan.toUpdate.size)
        assertEquals(1, plan.skippedExactCount)
        assertEquals("Admin Verified Title", existing.extractedTitle)
        assertTrue(existing.availabilityConfirmed)
        assertTrue(existing.detailsConfirmed)
        assertFalse(existing.permissionConfirmed)
        assertEquals("Spoke to owner Rajesh", existing.adminConfirmationNote)

        // When an unpublished row is NOT admin-edited, a newer import with the same code updates it
        val unedited = cand(id = "wac_ps029", sourceRef = "PS-029", title = "Old Title", rent = 50000L)
        val newerUnedited = cand(
            id = "wac_ps029_new",
            sourceRef = "PS-029",
            fileName = "april_update.csv",
            title = "Updated Title",
            rent = 52000L,
            rawText = "Updated April message for PS-029 rent 52000"
        )
        val plan2 = SharedDuplicateChecker.planImport(listOf(unedited), listOf(newerUnedited))
        assertEquals(0, plan2.toInsert.size)
        assertEquals(1, plan2.toUpdate.size)
        assertEquals("Updated Title", plan2.toUpdate.first().extractedTitle)
        assertEquals(52000L, plan2.toUpdate.first().monthlyRentInr)
    }

    @Test
    fun cleanupProtectsPublishedEditedAndTickedRowsAndBuildsBackupCsv() {
        val published = cand(id = "p1", fileName = "old.csv", convertedPropertyId = "prop_123", reviewStatus = CandidateReviewStatus.VERIFIED)
        val ticked = cand(id = "t1", fileName = "old.csv", availTick = true)
        val edited = cand(id = "e1", fileName = "old.csv", auditTrail = "updated [ADMIN_EDITED]")
        val removable = cand(id = "r1", fileName = "old.csv", rawText = "Extra duplicate message")
        val keptFile = cand(id = "k1", fileName = "new.csv", rawText = "Canonical row")

        val preview = SharedDuplicateChecker.previewCleanup(
            listOf(published, ticked, edited, removable, keptFile),
            keepFileName = "new.csv",
            removeFileName = "old.csv"
        )
        assertEquals(1, preview.removableRows.size)
        assertEquals("r1", preview.removableRows.first().id)
        assertEquals(3, preview.protectedRows.size)

        val csv = SharedDuplicateChecker.buildCleanupBackupCsv(preview.removableRows)
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("Extra duplicate message"))
    }

    @Test
    fun publicListingConflictDetectedBeforePublishing() {
        val existingProp = PropertyEntity(
            id = "prop_existing",
            ownerUserId = "u1",
            title = "2 BHK Bandra West",
            category = PropertyCategory.RESIDENTIAL_FLAT,
            description = "Entire flat near Pali Hill",
            state = "Maharashtra",
            city = "Mumbai",
            locality = "Bandra West",
            address = "Bandra West, Mumbai",
            pinCode = "400050",
            latitude = 19.0596,
            longitude = 72.8295,
            carpetAreaSqFt = 0,
            builtUpAreaSqFt = 0,
            monthlyRentInr = 65000L,
            securityDepositInr = 200000L,
            maintenanceInr = 0L,
            floorLabel = "",
            furnishingStatus = FurnishingStatus.SEMI_FURNISHED,
            parkingSpaces = 0,
            possessionDate = "Immediate",
            brokerageTerms = "Standard",
            amenitiesCsv = "",
            photoRefsCsv = "",
            bhkType = BhkType.BHK_2,
            roomSharingType = RoomSharingType.ENTIRE_HOME,
            brokerName = "Test Broker",
            brokerPhoneMasked = "9876543210"
        )
        val incoming = cand(id = "c_new", rent = 65000L, deposit = 200000L)
        val conflict = SharedDuplicateChecker.findPublicListingConflict(incoming, listOf(existingProp))
        assertNotNull(conflict)
        assertEquals("prop_existing", conflict!!.existingProperty.id)

        assertNull(SharedDuplicateChecker.detectSharingType("PG room in Powai", "", PropertyCategory.PG_COLIVING))
        assertEquals(RentBasis.PER_PERSON, SharedDuplicateChecker.detectRentBasis("Double sharing 12000 per person"))
    }
}
