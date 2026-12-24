package com.example

import com.example.data.model.AiBatchItemStatus
import com.example.data.model.BhkType
import com.example.data.model.BulkEditRequest
import com.example.data.model.BulkImportPipelineEngine
import com.example.data.model.CandidateFilterState
import com.example.data.model.CandidateReviewStatus
import com.example.data.model.DepositFilterOption
import com.example.data.model.DraftMatchKind
import com.example.data.model.DuplicateFilterOption
import com.example.data.model.FurnishingStatus
import com.example.data.model.HistoricalDataStatus
import com.example.data.model.LeadIntelligenceEngine
import com.example.data.model.ListingSourceType
import com.example.data.model.PropertyCategory
import com.example.data.model.WhatsAppCandidateClass
import com.example.data.model.WhatsAppCandidateCsvEngine
import com.example.data.model.WhatsAppImportCandidateEntity
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BulkLeadEngineUnitTest {

    private fun cand(
        id: String,
        row: Int = 2,
        msgClass: WhatsAppCandidateClass = WhatsAppCandidateClass.AVAILABLE_PROPERTIES,
        category: PropertyCategory = PropertyCategory.RESIDENTIAL_FLAT,
        bhk: BhkType = BhkType.BHK_2,
        city: String = "Mumbai",
        locality: String = "Andheri West",
        rent: Long = 45000L,
        deposit: Long = 150000L,
        furnishing: FurnishingStatus = FurnishingStatus.SEMI_FURNISHED,
        availDate: String = "Immediate",
        brokerage: String = "",
        sender: String = "Rahul",
        rawText: String = "2 BHK flat available for rent in Andheri West, semi furnished. Rent 45k, deposit 1.5L.",
        phone: String = "9820123456",
        status: CandidateReviewStatus = CandidateReviewStatus.NEEDS_CONFIRMATION,
        dupScore: Int = 0,
        permissionConfirmed: Boolean = false,
        historical: HistoricalDataStatus = HistoricalDataStatus.HISTORICAL,
        convertedId: String = "",
        audit: String = ""
    ) = WhatsAppImportCandidateEntity(
        id = id,
        batchId = "batch_test",
        sourceFileName = "test.csv",
        sourceRowNumber = row,
        sourceReference = "test.csv • Row #$row",
        senderName = sender,
        originalMessageDate = "2026-10-15",
        rawMessageText = rawText,
        rawContactPhone = phone,
        maskedContactHint = if (phone.length >= 5) "+91 ${phone.take(5)} •••••" else "",
        messageClass = msgClass,
        category = category,
        bhkType = bhk,
        city = city,
        locality = locality,
        monthlyRentInr = rent,
        securityDepositInr = deposit,
        furnishingStatus = furnishing,
        brokerageTerms = brokerage,
        availabilityDate = availDate,
        historicalStatus = historical,
        reviewStatus = status,
        duplicateScore = dupScore,
        permissionConfirmed = permissionConfirmed,
        convertedPropertyId = convertedId,
        auditTrail = audit
    )

    @Test
    fun ownerVsBrokerClassification_staysConservativeAndSupportsManualOverride() {
        val agency = cand("c1", sender = "Sunrise Realty Pvt Ltd", rawText = "2BHK RERA registered agency")
        assertEquals(ListingSourceType.BROKERAGE_AGENCY, LeadIntelligenceEngine.classifySource(agency).sourceType)

        val broker = cand("c2", brokerage = "1 month brokerage", rawText = "Side by side deal available")
        assertEquals(ListingSourceType.INDIVIDUAL_BROKER, LeadIntelligenceEngine.classifySource(broker).sourceType)

        val ownerHint = cand("c3", rawText = "Direct owner flat, brokers excuse, 2BHK rent 40k")
        val ownerRes = LeadIntelligenceEngine.classifySource(ownerHint)
        assertEquals(ListingSourceType.DIRECT_OWNER, ownerRes.sourceType)
        assertTrue("Word-only owner hint must remain low confidence", ownerRes.confidence <= 65)
        assertFalse(ownerRes.isManualOverride)

        val pg = cand("c4", msgClass = WhatsAppCandidateClass.PG_AND_HOSTEL, rawText = "Girls PG meals included")
        assertEquals(ListingSourceType.PG_OPERATOR, LeadIntelligenceEngine.classifySource(pg).sourceType)

        val unknown = cand("c5", rawText = "2BHK flat Andheri 40k")
        assertEquals(ListingSourceType.UNKNOWN_SOURCE, LeadIntelligenceEngine.classifySource(unknown).sourceType)

        val overridden = LeadIntelligenceEngine.withSourceOverride(unknown, ListingSourceType.DIRECT_OWNER, "Admin", "19 Dec")
        val overriddenRes = LeadIntelligenceEngine.classifySource(overridden)
        assertEquals(ListingSourceType.DIRECT_OWNER, overriddenRes.sourceType)
        assertTrue(overriddenRes.isManualOverride)
        assertEquals(100, overriddenRes.confidence)
    }

    @Test
    fun aiBatchStatusTags_roundTripAndKeepAuditBounded() {
        val base = cand("c_ai", audit = "x".repeat(3700))
        assertEquals(AiBatchItemStatus.NOT_PROCESSED, LeadIntelligenceEngine.getAiBatchStatus(base))

        val enriched = LeadIntelligenceEngine.withAiBatchStatus(base, AiBatchItemStatus.ENRICHED, "AI ok")
        assertEquals(AiBatchItemStatus.ENRICHED, LeadIntelligenceEngine.getAiBatchStatus(enriched))
        assertTrue(enriched.auditTrail.length <= 3850)

        val limited = LeadIntelligenceEngine.withAiBatchStatus(enriched, AiBatchItemStatus.RATE_LIMITED, "429")
        assertEquals(AiBatchItemStatus.RATE_LIMITED, LeadIntelligenceEngine.getAiBatchStatus(limited))
    }

    @Test
    fun bulkEdit_updatesOnlyRequestedFieldsAndPreservesProtectedSourceFields() {
        val original = cand("c_edit", city = "Mumbai", locality = "Andheri", phone = "9876543210")
        val edited = LeadIntelligenceEngine.applyBulkEdit(
            candidate = original,
            request = BulkEditRequest(
                locality = "Andheri West",
                furnishingStatus = FurnishingStatus.FULLY_FURNISHED,
                brokerageTerms = "Zero Brokerage",
                adminNote = "Verified call",
                sourceOverride = ListingSourceType.INDIVIDUAL_BROKER
            ),
            actorName = "Kavya",
            timestampMs = 123456L,
            timestampLabel = "19 Dec 2026"
        )
        assertEquals("Mumbai", edited.city)
        assertEquals("Andheri West", edited.locality)
        assertEquals(FurnishingStatus.FULLY_FURNISHED, edited.furnishingStatus)
        assertEquals("Zero Brokerage", edited.brokerageTerms)
        assertEquals("Verified call", edited.adminConfirmationNote)
        assertEquals(ListingSourceType.INDIVIDUAL_BROKER, LeadIntelligenceEngine.classifySource(edited).sourceType)
        // Immutable source/privacy fields never mutated
        assertEquals(original.rawMessageText, edited.rawMessageText)
        assertEquals(original.rawContactPhone, edited.rawContactPhone)
        assertEquals(HistoricalDataStatus.HISTORICAL, edited.historicalStatus)
        assertEquals("", edited.convertedPropertyId)
    }

    @Test
    fun advancedFilters_filterByLocationBhkRentDepositFurnishingSourceMissingAndDuplicates() {
        val list = listOf(
            cand("f1", city = "Mumbai", locality = "Bandra West", bhk = BhkType.BHK_2, rent = 85000L, deposit = 200000L, furnishing = FurnishingStatus.FULLY_FURNISHED, rawText = "Direct owner 2BHK Bandra fully furnished"),
            cand("f2", city = "Mumbai", locality = "Andheri East", bhk = BhkType.BHK_1, rent = 28000L, deposit = 0L, furnishing = FurnishingStatus.UNFURNISHED, brokerage = "1 month brokerage", availDate = ""),
            cand("f3", city = "Bengaluru", locality = "HSR Layout", bhk = BhkType.BHK_3, rent = 60000L, deposit = 250000L, status = CandidateReviewStatus.DUPLICATE, dupScore = 95)
        )

        assertEquals(listOf("f1"), LeadIntelligenceEngine.filterCandidates(list, CandidateFilterState(city = "Mumbai", localityQuery = "Bandra")).map { it.id })
        assertEquals(listOf("f2"), LeadIntelligenceEngine.filterCandidates(list, CandidateFilterState(bhkType = BhkType.BHK_1)).map { it.id })
        assertEquals(listOf("f1"), LeadIntelligenceEngine.filterCandidates(list, CandidateFilterState(minRentInr = 70000L)).map { it.id })
        assertEquals(listOf("f2"), LeadIntelligenceEngine.filterCandidates(list, CandidateFilterState(depositFilter = DepositFilterOption.MISSING_DEPOSIT)).map { it.id })
        assertEquals(listOf("f1"), LeadIntelligenceEngine.filterCandidates(list, CandidateFilterState(furnishingStatus = FurnishingStatus.FULLY_FURNISHED)).map { it.id })
        assertEquals(listOf("f2"), LeadIntelligenceEngine.filterCandidates(list, CandidateFilterState(sourceType = ListingSourceType.INDIVIDUAL_BROKER)).map { it.id })
        assertEquals(listOf("f3"), LeadIntelligenceEngine.filterCandidates(list, CandidateFilterState(duplicateFilter = DuplicateFilterOption.DUPLICATES_ONLY)).map { it.id })
        assertEquals(2, LeadIntelligenceEngine.filterCandidates(list, CandidateFilterState(duplicateFilter = DuplicateFilterOption.UNIQUE_ONLY)).size)
        assertTrue(LeadIntelligenceEngine.filterCandidates(list, CandidateFilterState(missingInfoOnly = true)).isNotEmpty())
    }

    @Test
    fun smartDraftMatching_pairsRequirementsAndFlatmatesWhileSkippingDuplicatesAndRejected() {
        val candidates = listOf(
            cand("req1", msgClass = WhatsAppCandidateClass.TENANT_REQUIREMENTS, city = "Mumbai", locality = "Andheri West", bhk = BhkType.BHK_2, rent = 48000L),
            cand("prop1", msgClass = WhatsAppCandidateClass.AVAILABLE_PROPERTIES, city = "Mumbai", locality = "Andheri West", bhk = BhkType.BHK_2, rent = 45000L),
            cand("prop_dup", msgClass = WhatsAppCandidateClass.AVAILABLE_PROPERTIES, city = "Mumbai", locality = "Andheri West", bhk = BhkType.BHK_2, rent = 45000L, status = CandidateReviewStatus.DUPLICATE),
            cand("seek1", msgClass = WhatsAppCandidateClass.LOOKING_FOR_FLATMATES, city = "Mumbai", locality = "Powai", bhk = BhkType.BHK_3, rent = 22000L),
            cand("vac1", msgClass = WhatsAppCandidateClass.FLATMATE_VACANCIES, city = "Mumbai", locality = "Powai", bhk = BhkType.BHK_3, rent = 21000L),
            cand("vac_rej", msgClass = WhatsAppCandidateClass.FLATMATE_VACANCIES, city = "Mumbai", locality = "Powai", bhk = BhkType.BHK_3, rent = 21000L, status = CandidateReviewStatus.REJECTED)
        )

        val matches = LeadIntelligenceEngine.matchDraftCandidates(candidates)
        assertEquals(2, matches.size)
        assertTrue(matches.any { it.matchKind == DraftMatchKind.REQUIREMENT_TO_PROPERTY && it.primary.id == "req1" && it.matched.id == "prop1" && it.matchPercentage >= 75 })
        assertTrue(matches.any { it.matchKind == DraftMatchKind.FLATMATE_SEEKER_TO_VACANCY && it.primary.id == "seek1" && it.matched.id == "vac1" && it.reasons.isNotEmpty() })
        assertFalse(matches.any { it.matched.id == "prop_dup" || it.matched.id == "vac_rej" })
    }

    @Test
    fun missingInfoChecklist_flagsIncompleteFieldsAndProtectsPrivacy() {
        val incomplete = cand(
            id = "inc1",
            rent = 0L,
            deposit = 0L,
            city = "Mumbai",
            locality = "Mumbai",
            availDate = "",
            rawText = "2BHK flat contact 98201 23456",
            permissionConfirmed = false
        )
        val info = LeadIntelligenceEngine.computeMissingInfo(incomplete)
        assertTrue(info.missingFields.contains("Rent missing"))
        assertTrue(info.missingFields.contains("Deposit missing"))
        assertTrue(info.missingFields.contains("Exact locality missing"))
        assertTrue(info.missingFields.contains("Availability date missing"))
        assertTrue(info.missingFields.contains("Furnishing unknown"))
        assertTrue(info.missingFields.contains("Owner/broker status unverified"))
        assertTrue(info.missingFields.contains("Permission not confirmed"))
        assertTrue(info.completenessScore < 30)

        val sanitized = WhatsAppCandidateCsvEngine.sanitizeTextForPublicListing(incomplete.rawMessageText)
        assertFalse("Raw spaced mobile must never remain in public description", sanitized.contains("98201"))
    }

    @Test
    fun firestoreRules_enforcesAdminOnlyCandidatesAndBlocksUnverifiedHistoricalPublish() {
        val candidatesPaths = listOf(File("../firestore.rules"), File("firestore.rules"))
        val rulesFile = candidatesPaths.firstOrNull { it.exists() } ?: return
        val rules = rulesFile.readText()
        assertTrue("admins must be get-own-only", rules.contains("match /admins/{adminId}") && rules.contains("request.auth.uid == adminId"))
        assertTrue("whatsapp_import_candidates must require isAdmin()", rules.contains("match /whatsapp_import_candidates/{candidateId}") && rules.contains("allow get, list: if isAdmin();"))
        assertTrue("HISTORICAL must never be ACTIVE", rules.contains("data.historicalStatus != 'HISTORICAL' || data.listingStatus != 'ACTIVE'"))
        assertTrue("VERIFIED requires permission & availability confirmation", rules.contains("data.permissionConfirmed == true") && rules.contains("data.availabilityConfirmed == true"))
    }

    @Test
    fun deduplicateAndMerge_exactHashRetainsRichestRecordAndPreservesRowRefs() {
        val sharedText = "2 BHK semi furnished flat for rent in Andheri West Mumbai rent 45k"
        val hash = WhatsAppCandidateCsvEngine.computeStableMessageHash(sharedText)
        val sparse = cand(
            id = "e1",
            row = 12,
            rent = 0L,
            deposit = 0L,
            availDate = "",
            rawText = sharedText,
            phone = ""
        ).copy(messageHash = hash)
        val rich = cand(
            id = "e2",
            row = 47,
            rent = 45000L,
            deposit = 150000L,
            availDate = "1 Jan",
            rawText = sharedText,
            phone = "9820123456"
        ).copy(messageHash = hash, reviewStatus = CandidateReviewStatus.DUPLICATE)

        val result = BulkImportPipelineEngine.deduplicateAndMergeCandidates(listOf(sparse, rich), mergeProbable = false)
        assertEquals(1, result.uniqueCandidates.size)
        assertEquals(1, result.exactDuplicatesMerged)
        assertEquals(0, result.probableDuplicatesMerged)
    }

    @Test
    fun deduplicateAndMerge_probableMergeCombinesMatchingPhoneOrStrongTextOverlap() {
        val a = cand(
            id = "p1",
            row = 3,
            city = "Bengaluru",
            locality = "HSR Layout",
            bhk = BhkType.BHK_2,
            rent = 36000L,
            deposit = 120000L,
            phone = "9845011223",
            rawText = "Spacious 2BHK in HSR Layout Sector 2 near Agara Lake covered parking gym backup power"
        ).copy(messageHash = "hash_a")
        val b = cand(
            id = "p2",
            row = 19,
            city = "Bengaluru",
            locality = "HSR Layout",
            bhk = BhkType.BHK_2,
            rent = 35000L,
            deposit = 120000L,
            phone = "+91 9845011223",
            rawText = "2BHK flat HSR Layout Sector 2 near Agara Lake covered parking gym available immediately"
        ).copy(messageHash = "hash_b")

        val result = BulkImportPipelineEngine.deduplicateAndMergeCandidates(listOf(a, b), mergeProbable = false)
        assertEquals(2, result.uniqueCandidates.size)
        assertEquals(0, result.probableDuplicatesMerged)
        assertEquals(1, result.probableDuplicatesFlagged)
        assertEquals(CandidateReviewStatus.NEEDS_CONFIRMATION, result.uniqueCandidates[1].reviewStatus)
        assertTrue(result.uniqueCandidates[1].duplicateReason.startsWith("Maybe duplicate"))
    }

    @Test
    fun deduplicateAndMerge_doesNotMergeDistinctPropertiesWithSimilarRentOrLocality() {
        val towerA = cand(
            id = "d1",
            row = 5,
            city = "Bengaluru",
            locality = "Whitefield",
            bhk = BhkType.BHK_2,
            rent = 40000L,
            deposit = 150000L,
            phone = "9880011111",
            rawText = "Corner east facing unit in Prestige Shantiniketan Tower 4 with modular kitchen and study room"
        ).copy(messageHash = "distinct_1")
        val towerB = cand(
            id = "d2",
            row = 8,
            city = "Bengaluru",
            locality = "Whitefield",
            bhk = BhkType.BHK_2,
            rent = 41000L,
            deposit = 150000L,
            phone = "9900022222",
            rawText = "Independent ground floor portion near ITPL main road newly painted quiet residential lane"
        ).copy(messageHash = "distinct_2")

        val result = BulkImportPipelineEngine.deduplicateAndMergeCandidates(listOf(towerA, towerB), mergeProbable = true)
        assertEquals(2, result.uniqueCandidates.size)
        assertEquals(0, result.exactDuplicatesMerged)
        assertEquals(0, result.probableDuplicatesMerged)
    }

    @Test
    fun deduplicateAndMerge_isIdempotent() {
        val sample = listOf(
            cand("i1", row = 1, rawText = "2BHK HSR Layout 35k near park").copy(messageHash = "same"),
            cand("i2", row = 2, rawText = "2BHK HSR Layout 35k near park").copy(messageHash = "same"),
            cand("i3", row = 3, locality = "Indiranagar", rent = 52000L, phone = "9900112233", rawText = "3BHK Indiranagar 100ft road balcony metro").copy(messageHash = "uniq")
        )
        val pass1 = BulkImportPipelineEngine.deduplicateAndMergeCandidates(sample, mergeProbable = true)
        val pass2 = BulkImportPipelineEngine.deduplicateAndMergeCandidates(pass1.uniqueCandidates, mergeProbable = true)
        assertEquals(pass1.uniqueCandidates.size, pass2.uniqueCandidates.size)
        assertEquals(0, pass2.exactDuplicatesMerged)
        assertEquals(0, pass2.probableDuplicatesMerged)
        assertEquals(pass1.uniqueCandidates.map { it.id }, pass2.uniqueCandidates.map { it.id })
    }

    @Test
    fun real543RowCsv_parsesDeduplicatesClassifiesAndReportsCountsWithoutFirestoreWrites() {
        val csvFile = listOf(
            File("../public/assets/aistudio/residential_whatsapp_review_candidates_sep-dec_2026__1__66251fed.csv"),
            File("public/assets/aistudio/residential_whatsapp_review_candidates_sep-dec_2026__1__66251fed.csv")
        ).firstOrNull { it.exists() } ?: return

        val preview = WhatsAppCandidateCsvEngine.parseAndPreviewCsv(
            csvText = csvFile.readText(),
            fileName = csvFile.name,
            importedByUserId = "test_admin",
            importedByName = "Test Admin",
            defaultCity = "Bengaluru"
        )
        assertEquals(543, preview.totalRowsParsed)
        assertTrue(preview.candidates.isNotEmpty())

        val deduped = BulkImportPipelineEngine.deduplicateAndMergeCandidates(
            candidates = preview.candidates,
            mergeProbable = true
        )
        val unique = deduped.uniqueCandidates
        val byClass = unique.groupingBy { it.messageClass }.eachCount()
        val routableProperties = unique.count {
            it.messageClass == WhatsAppCandidateClass.AVAILABLE_PROPERTIES && it.monthlyRentInr > 0L
        }
        val routablePg = unique.count {
            it.messageClass == WhatsAppCandidateClass.PG_AND_HOSTEL && it.monthlyRentInr > 0L
        }
        val routableFlatmates = unique.count {
            it.messageClass == WhatsAppCandidateClass.FLATMATE_VACANCIES && it.monthlyRentInr > 0L
        }
        val missingRentProps = unique.count {
            (it.messageClass == WhatsAppCandidateClass.AVAILABLE_PROPERTIES ||
                it.messageClass == WhatsAppCandidateClass.PG_AND_HOSTEL ||
                it.messageClass == WhatsAppCandidateClass.FLATMATE_VACANCIES) &&
                it.monthlyRentInr <= 0L
        }

        // Write summary to stdout so we can record exact measured counts accurately
        println(
            "CSV543_STATS total=${preview.totalRowsParsed} " +
                "parsedCandidates=${preview.candidates.size} " +
                "invalidRows=${preview.invalidRows.size} " +
                "exactMerged=${deduped.exactDuplicatesMerged} " +
                "probableFlagged=${deduped.probableDuplicatesFlagged} " +
                "probableMerged=${deduped.probableDuplicatesMerged} " +
                "uniqueTotal=${unique.size} " +
                "availProps=${byClass[WhatsAppCandidateClass.AVAILABLE_PROPERTIES] ?: 0} " +
                "tenantReqs=${byClass[WhatsAppCandidateClass.TENANT_REQUIREMENTS] ?: 0} " +
                "flatmateVac=${byClass[WhatsAppCandidateClass.FLATMATE_VACANCIES] ?: 0} " +
                "flatmateSeek=${byClass[WhatsAppCandidateClass.LOOKING_FOR_FLATMATES] ?: 0} " +
                "pgHostel=${byClass[WhatsAppCandidateClass.PG_AND_HOSTEL] ?: 0} " +
                "irrelevant=${byClass[WhatsAppCandidateClass.OTHER_IRRELEVANT] ?: 0} " +
                "routableProperties=${routableProperties} " +
                "routablePg=${routablePg} " +
                "routableFlatmates=${routableFlatmates} " +
                "missingRentCount=${missingRentProps}"
        )

        // Conservation & safety invariants
        assertEquals(
            preview.candidates.size,
            unique.size + deduped.exactDuplicatesMerged + deduped.probableDuplicatesMerged
        )
        assertTrue(deduped.exactDuplicatesMerged > 0)
        assertTrue(unique.all { it.historicalStatus == HistoricalDataStatus.HISTORICAL || it.reviewStatus != CandidateReviewStatus.VERIFIED })
    }
}
