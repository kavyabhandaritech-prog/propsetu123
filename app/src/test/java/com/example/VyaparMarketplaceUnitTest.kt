package com.example

import com.example.data.local.SeedData
import com.example.data.model.IndiaFormatting
import com.example.data.model.MatchingEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VyaparMarketplaceUnitTest {
    @Test
    fun indiaFormatting_formatsInrAndValidationCorrectly() {
        assertEquals("₹9.60 L", IndiaFormatting.formatInrCompact(960_000L))
        assertEquals("₹2.40 Cr", IndiaFormatting.formatInrCompact(24_000_000L))
        assertTrue(IndiaFormatting.isValidIndianMobile("9820145678"))
        assertTrue(IndiaFormatting.isValidIndianMobile("+919820145678"))
        assertFalse(IndiaFormatting.isValidIndianMobile("1234567890"))
        assertTrue(IndiaFormatting.isValidIndianPinCode("400051"))
        assertFalse(IndiaFormatting.isValidIndianPinCode("040051"))
    }

    @Test
    fun matchingEngine_scoresExactCommercialMatchAt100Percent() {
        val indiranagarShop = SeedData.properties.first { it.id == "prop_5" }
            .copy(listingStatus = com.example.data.model.ListingStatus.ACTIVE)
        val retailReq = SeedData.requirements.first().copy(
            id = "req_comm_test",
            category = com.example.data.model.PropertyCategory.RETAIL_SHOP,
            state = indiranagarShop.state,
            city = indiranagarShop.city,
            preferredLocalities = indiranagarShop.locality,
            minAreaSqFt = 900,
            maxAreaSqFt = 1400,
            minBudgetInr = 200_000L,
            maxBudgetInr = 280_000L,
            possessionTimeline = "Immediate",
            zeroBrokerageOnly = false
        )
        val result = MatchingEngine.scorePropertyAgainstRequirement(indiranagarShop, retailReq)
        assertEquals(100, result.matchPercentage)
        assertTrue(result.criteriaBreakdown.all { it.matched })
    }

    @Test
    fun seedData_includesResidentialFlatsAndPgListings() {
        val flat = SeedData.properties.first { it.category == com.example.data.model.PropertyCategory.RESIDENTIAL_FLAT }
        val pg = SeedData.properties.first { it.category == com.example.data.model.PropertyCategory.PG_COLIVING }
        assertEquals("Bengaluru", flat.city)
        assertEquals("Pune", pg.city)
        assertTrue(SeedData.properties.size >= 12)
    }

    @Test
    fun freshnessEvaluator_classifiesFreshConfirmedAndNeedsReconfirm() {
        val now = 1_700_000_000_000L
        val twoDaysAgo = now - (2L * 86_400_000L)
        val fifteenDaysAgo = now - (15L * 86_400_000L)
        val fortyDaysAgo = now - (40L * 86_400_000L)

        assertEquals(IndiaFormatting.FreshnessTier.FRESH, IndiaFormatting.evaluateFreshness(twoDaysAgo, now))
        assertEquals(IndiaFormatting.FreshnessTier.CONFIRMED, IndiaFormatting.evaluateFreshness(fifteenDaysAgo, now))
        assertEquals(IndiaFormatting.FreshnessTier.NEEDS_RECONFIRM, IndiaFormatting.evaluateFreshness(fortyDaysAgo, now))
        assertEquals(125, IndiaFormatting.rentPerSqFt(250_000L, 2000))
        assertEquals(0, IndiaFormatting.rentPerSqFt(250_000L, 0))
    }

    @Test
    fun importParser_parsesWhatsAppAndCsvAndSplitsPastedAds() {
        val whatsappChat = """
            12/04/26, 10:15 am - Messages and calls are end-to-end encrypted.
            12/04/26, 10:16 am - Ramesh Broker: <Media omitted>
            12/04/26, 10:17 am - Ramesh Broker: Available 2400 sqft fully furnished office in BKC Mumbai rent 3.8L deposit 15L 4th floor
            12/04/26, 10:18 am - Good morning everyone!
        """.trimIndent()
        val parsedWa = com.example.data.model.ImportParserAndValidator.parseWhatsAppExportText(whatsappChat, "BKC_Chat.txt")
        assertEquals(1, parsedWa.size)
        assertTrue(parsedWa.first().sourceReference.contains("Ramesh Broker"))
        assertTrue(parsedWa.first().rawText.contains("2400 sqft"))

        val csv = """
            Title,Category,City,Locality,Carpet Area,Monthly Rent,Deposit
            "Koramangala Flagship, 80ft Rd",SHOWROOM,Bengaluru,Koramangala,1800,2.5L,10L
        """.trimIndent()
        val parsedCsv = com.example.data.model.ImportParserAndValidator.parseCsvText(csv, "inventory.csv")
        assertEquals(1, parsedCsv.size)
        val record = com.example.data.model.ImportParserAndValidator.buildRecordFromStructuredRow(
            batchId = "batch_1",
            sourceType = com.example.data.model.ImportSourceType.CSV_SPREADSHEET,
            input = parsedCsv.first(),
            submittedByUserId = "broker_99",
            submittedByName = "Neha",
            defaultCity = "Bengaluru"
        )
        assertEquals("Koramangala Flagship, 80ft Rd", record.title)
        assertEquals(com.example.data.model.PropertyCategory.SHOWROOM, record.category)
        assertEquals(1800, record.carpetAreaSqFt)
        assertEquals(250_000L, record.monthlyRentInr)
        assertEquals(1_000_000L, record.securityDepositInr)
    }

    @Test
    fun importValidator_flagsContradictionsOutdatedDatesAndCrossBrokerDuplicates() {
        val seedProp = SeedData.properties.first()
        val candidate = com.example.data.model.PropertyImportRecordEntity(
            id = "imp_test",
            batchId = "batch_1",
            sourceType = com.example.data.model.ImportSourceType.PASTED_TEXT,
            sourceReference = "Test Ad",
            rawAdvertisementText = "Available Sep 2025 in ${seedProp.locality} ${seedProp.city}",
            submittedByUserId = "other_broker_uid",
            submittedByName = "Other Broker",
            title = "Similar Space",
            category = seedProp.category,
            bhkType = seedProp.bhkType,
            city = seedProp.city,
            locality = seedProp.locality,
            carpetAreaSqFt = seedProp.carpetAreaSqFt,
            builtUpAreaSqFt = seedProp.carpetAreaSqFt - 200,
            monthlyRentInr = seedProp.monthlyRentInr,
            securityDepositInr = seedProp.monthlyRentInr * 20L,
            availabilityDate = "Sep 2025",
            historicalStatus = com.example.data.model.HistoricalDataStatus.HISTORICAL
        )
        val enriched = com.example.data.model.ImportParserAndValidator.enrichWithValidationAndDuplicates(
            candidate,
            SeedData.properties
        )
        assertTrue(enriched.validationWarningsCsv.contains("exceeds built-up area"))
        assertTrue(enriched.validationWarningsCsv.contains("exceeds 15 months rent"))
        assertTrue(enriched.validationWarningsCsv.contains("Historical record"))
        assertTrue(enriched.potentialDuplicateScore >= 60)
        assertEquals(seedProp.id, enriched.potentialDuplicatePropertyId)
        assertTrue(enriched.duplicateMatchReason.contains("Different broker listing"))
    }

    @Test
    fun importParser_supportsHindiAndHinglishWhatsAppAds() {
        val mixedChat = """
            15/05/26, 11:02 am - Suresh Estate: Andheri West mein 900 sqft dukan kiraya 85K deposit 4L ground floor available
            15/05/26, 11:05 am - Rajesh Sharma: इंदिरानगर में 1500 वर्ग फुट दुकान किराया 1.2 लाख जमा 6 लाख तुरंत कब्जा
            15/05/26, 11:07 am - Suresh Estate: Ok thanks
        """.trimIndent()
        val parsed = com.example.data.model.ImportParserAndValidator.parseWhatsAppExportText(mixedChat, "Mix_Chat.txt")
        assertEquals(2, parsed.size)
        assertTrue(parsed[0].rawText.contains("dukan kiraya", ignoreCase = true))
        assertTrue(parsed[1].rawText.contains("दुकान किराया"))
    }

    @Test
    fun propertyIntelligence_calculatesOccupancyCostBenchmarksAndHonestClosedData() {
        val bkcOffice = SeedData.properties.first { it.id == "prop_1" }
        val occupancy = com.example.data.model.PropertyIntelligenceEngine.calculateOccupancyCost(bkcOffice)
        assertEquals(960_000L + 72_000L, occupancy.totalMonthlyOccupancyInr)
        assertEquals(5_760_000L + 1_032_000L, occupancy.moveInCashOutlayInr)
        assertEquals(200, occupancy.rentPerCarpetSqFt)
        assertEquals(150, occupancy.rentPerBuiltUpSqFt)

        val activeProps = SeedData.properties.map {
            it.copy(listingStatus = com.example.data.model.ListingStatus.ACTIVE)
        }
        val asking = com.example.data.model.PropertyIntelligenceEngine.compareAskingRents(bkcOffice, activeProps)
        assertTrue(asking.sampleSize >= 1)
        assertTrue(asking.sourceLabel.contains("Asking Rents", ignoreCase = true))

        val closedNone = com.example.data.model.PropertyIntelligenceEngine.evaluateCompletedTransactions(bkcOffice, SeedData.properties)
        assertEquals(0, closedNone.sampleSize)
        assertTrue(closedNone.honestDisclosure.contains("No verified completed rental records", ignoreCase = true))

        val rentedSample = bkcOffice.copy(
            id = "prop_rented_1",
            monthlyRentInr = 912_000L,
            listingStatus = com.example.data.model.ListingStatus.RENTED
        )
        val closedOne = com.example.data.model.PropertyIntelligenceEngine.evaluateCompletedTransactions(
            bkcOffice,
            SeedData.properties + rentedSample
        )
        assertEquals(1, closedOne.sampleSize)
        assertEquals(190, closedOne.medianPerSqFt)
    }

    @Test
    fun locationIntelligence_assessesSuitabilityWithNonFabricationLimitations() {
        val showroom = SeedData.properties.first { it.id == "prop_2" }
        val summary = com.example.data.model.PropertyIntelligenceEngine.evaluateLocationIntelligence(showroom)
        assertEquals(4, summary.suitabilityAssessments.size)
        val retail = summary.suitabilityAssessments.first { it.businessType.contains("Retail", ignoreCase = true) }
        assertTrue(retail.score >= 80)
        assertTrue(summary.limitationsNote.contains("never fabricates", ignoreCase = true))
        assertTrue(summary.limitationsNote.contains("pedestrian footfall", ignoreCase = true))
    }

    @Test
    fun businessExpansionAndFreshnessMatching_scoresMultiCityTargetsAndAvailability() {
        val targets = listOf(
            com.example.data.model.CityExpansionTarget("Mumbai", "Bandra Kurla Complex", 4000, 6000, 1_100_000L),
            com.example.data.model.CityExpansionTarget("Bengaluru", "Indiranagar", 1500, 3000, 400_000L)
        )
        val encoded = com.example.data.model.CityExpansionPlanCodec.encode(targets)
        val decoded = com.example.data.model.CityExpansionPlanCodec.decode(encoded)
        assertEquals(targets, decoded)

        val expansionReq = SeedData.requirements.first { it.id == "req_1" }.copy(
            category = com.example.data.model.PropertyCategory.OFFICE_SPACE,
            city = "Mumbai",
            preferredLocalities = "Bandra Kurla Complex",
            expansionMode = true,
            branchCount = 2,
            multiCityPlanJson = encoded,
            possessionTimeline = "Immediate"
        )
        val bkcOffice = SeedData.properties.first { it.id == "prop_1" }
            .copy(listingStatus = com.example.data.model.ListingStatus.ACTIVE)
        val freshMatch = MatchingEngine.scorePropertyAgainstRequirement(
            bkcOffice,
            expansionReq,
            nowMs = bkcOffice.availabilityConfirmedAt + 2L * 86_400_000L
        )
        val staleMatch = MatchingEngine.scorePropertyAgainstRequirement(
            bkcOffice,
            expansionReq,
            nowMs = bkcOffice.availabilityConfirmedAt + 45L * 86_400_000L
        )
        assertEquals("Mumbai", freshMatch.matchedCityTarget)
        assertTrue(freshMatch.matchPercentage > staleMatch.matchPercentage)

        val highLead = SeedData.enquiries.first()
        val quality = com.example.data.model.PropertyIntelligenceEngine.evaluateEnquiryQuality(highLead)
        assertTrue(quality.score >= 70)
    }

    @Test
    fun residentialMatching_excludesHistoricalAndScoresBhkAndZeroBrokerage() {
        val now = 1_780_000_000_000L
        val resFlat = SeedData.properties.first {
            it.category == com.example.data.model.PropertyCategory.RESIDENTIAL_FLAT
        }.copy(
            bhkType = com.example.data.model.BhkType.BHK_2,
            brokerageTerms = "Zero Brokerage",
            possessionDate = "Immediate",
            availabilityConfirmedAt = now - 86_400_000L,
            historicalStatus = com.example.data.model.HistoricalDataStatus.FRESH_CONFIRMED,
            listingStatus = com.example.data.model.ListingStatus.ACTIVE
        )
        val req = SeedData.requirements.first().copy(
            id = "req_res_1",
            tenantUserId = "tenant_1",
            businessName = "Ananya Family",
            category = com.example.data.model.PropertyCategory.RESIDENTIAL_FLAT,
            state = resFlat.state,
            city = resFlat.city,
            preferredLocalities = resFlat.locality,
            minAreaSqFt = (resFlat.carpetAreaSqFt - 200).coerceAtLeast(100),
            maxAreaSqFt = resFlat.carpetAreaSqFt + 200,
            minBudgetInr = (resFlat.monthlyRentInr - 5_000L).coerceAtLeast(1_000L),
            maxBudgetInr = resFlat.monthlyRentInr + 5_000L,
            possessionTimeline = "Immediate",
            bhkPreference = com.example.data.model.BhkType.BHK_2,
            zeroBrokerageOnly = true
        )
        val match = MatchingEngine.scorePropertyAgainstRequirement(resFlat, req, nowMs = now)
        assertEquals(100, match.matchPercentage)

        val historicalFlat = resFlat.copy(
            id = "prop_hist_1",
            historicalStatus = com.example.data.model.HistoricalDataStatus.HISTORICAL
        )
        val publicMatches = MatchingEngine.matchPropertiesForRequirement(listOf(historicalFlat, resFlat), req)
        assertEquals(1, publicMatches.size)
        assertEquals(resFlat.id, publicMatches.first().property.id)
    }

    @Test
    fun flatmateCompatibility_scoresLocationBudgetRoomAndLifestyle() {
        val candidate = SeedData.flatmateListings.first()
        val highCompat = MatchingEngine.scoreFlatmateCompatibility(
            candidate = candidate,
            targetCity = candidate.city,
            targetLocality = candidate.locality,
            maxBudgetInr = candidate.rentPerPersonInr + 5_000L,
            preferredRoomType = candidate.roomType,
            preferredOccupancy = candidate.occupancyType,
            lifestyleKeywords = candidate.lifestylePreferences
        )
        assertTrue(highCompat.compatibilityPercentage >= 85)
        assertTrue(highCompat.highlights.isNotEmpty())

        val mismatchCompat = MatchingEngine.scoreFlatmateCompatibility(
            candidate = candidate,
            targetCity = "Jaipur",
            targetLocality = "Malviya Nagar",
            maxBudgetInr = 2_000L,
            preferredRoomType = com.example.data.model.RoomSharingType.TRIPLE_SHARING,
            preferredOccupancy = com.example.data.model.OccupancyType.STUDENTS,
            lifestyleKeywords = "nonexistent_trait_xyz"
        )
        assertTrue(mismatchCompat.compatibilityPercentage < highCompat.compatibilityPercentage)
        assertTrue(mismatchCompat.cautionNotes.isNotEmpty())
    }

    @Test
    fun whatsAppBulkImport_classifies7TypesLocksSeptemberHistoricalAndRedactsPhones() {
        val sepChat = """
            14/09/25, 09:45 am - Rahul Broker: 2 BHK flat available in HSR Layout Bengaluru rent 32K deposit 1.5L call 9845012345
            14/09/25, 10:12 am - Priya Verma: Looking for 1 female flatmate in 3 BHK Indiranagar rent 21K no brokerage <attached: 00000042-PHOTO.jpg>
            14/09/25, 10:15 am - Karan: Safe travels everyone! See you Monday.
            14/09/25, 10:20 am - StayEasy PG: Girls PG twin sharing 14K meals included Koramangala
        """.trimIndent()

        val parsedFiltered = com.example.data.model.ImportParserAndValidator.parseWhatsAppExportText(
            rawText = sepChat,
            fileLabel = "WhatsApp Chat with Bengaluru Sept Rentals.txt",
            attachedImagesByName = mapOf("00000042-PHOTO.jpg" to "file:///tmp/00000042-PHOTO.jpg"),
            includeIrrelevantForAudit = false
        )
        assertEquals(3, parsedFiltered.size)
        assertEquals(com.example.data.model.ImportMessageClass.PROPERTY_AVAILABLE, parsedFiltered[0].suggestedMessageClass)
        assertEquals(com.example.data.model.ImportMessageClass.FLATMATE_WANTED, parsedFiltered[1].suggestedMessageClass)
        assertEquals(listOf("file:///tmp/00000042-PHOTO.jpg"), parsedFiltered[1].attachedImageUris)
        assertEquals(com.example.data.model.ImportMessageClass.PG_HOSTEL_LISTING, parsedFiltered[2].suggestedMessageClass)

        val record = com.example.data.model.ImportParserAndValidator.buildRecordFromStructuredRow(
            batchId = "batch_wa_sep",
            sourceType = com.example.data.model.ImportSourceType.WHATSAPP_ZIP,
            input = parsedFiltered[0],
            submittedByUserId = "admin_1",
            submittedByName = "Admin",
            defaultCity = "Bengaluru"
        )
        assertEquals(com.example.data.model.HistoricalDataStatus.HISTORICAL, record.historicalStatus)
        assertEquals("+91 98450 •••••", record.extractedContactHint)
        val validation = com.example.data.model.ImportParserAndValidator.validateImportedRecord(record)
        assertTrue(validation.warnings.any { it.contains("Historical record", ignoreCase = true) })

        val parsedWithAudit = com.example.data.model.ImportParserAndValidator.parseWhatsAppExportText(
            rawText = sepChat,
            fileLabel = "WhatsApp Chat with Bengaluru Sept Rentals.txt",
            includeIrrelevantForAudit = true
        )
        assertEquals(4, parsedWithAudit.size)
        assertTrue(parsedWithAudit.any { it.suggestedMessageClass == com.example.data.model.ImportMessageClass.IRRELEVANT })
    }

    @Test
    fun whatsAppCandidateCsvEngine_parses543RowsClassifies6BucketsDetectsDuplicatesAndRedactsPii() {
        val sb = StringBuilder()
        sb.appendLine("date,sender,group,message,phone")
        val templates = listOf(
            "2 BHK flat available for rent in Indiranagar rent 42K deposit 1.5L call 9845011223",
            "Looking for 2 BHK flat in Koramangala budget 35K family tenant requirement immediate",
            "1 room vacant in 3 BHK Indiranagar need 1 female flatmate rent 18K no brokerage",
            "Hi I am looking for a flatmate share or private room near HSR Layout budget 16K",
            "Boys PG single & twin sharing hostel in BTM Layout 13K meals & wifi included",
            "Good morning everyone please share updated leads today"
        )
        for (i in 1..543) {
            val tmpl = templates[(i - 1) % templates.size]
            val msg = if (i == 7) templates[0] else "$tmpl [ref#$i]"
            val date = if (i <= 540) "2025-09-14" else "2026-12-18"
            sb.appendLine("$date,Sender$i,BLR Residential Group,\"$msg\",9845011223")
        }

        val preview = com.example.data.model.WhatsAppCandidateCsvEngine.parseAndPreviewCsv(
            csvText = sb.toString(),
            fileName = "whatsapp_543_candidates.csv",
            importedByUserId = "admin_1",
            importedByName = "Platform Admin",
            defaultCity = "Bengaluru",
            existingProperties = SeedData.properties,
            existingFlatmates = SeedData.flatmateListings
        )

        assertEquals(543, preview.totalRowsParsed)
        assertEquals(543, preview.candidates.size)

        // All 6 classification buckets must be populated
        com.example.data.model.WhatsAppCandidateClass.entries.forEach { cls ->
            assertTrue("Expected >0 for $cls", (preview.classCounts[cls] ?: 0) > 0)
        }

        // Row 7 closely matches Row 1 and must be flagged NEEDS_CONFIRMATION ("Maybe duplicate")
        val row7 = preview.candidates.first { it.sourceRowNumber == 8 }
        assertEquals(com.example.data.model.CandidateReviewStatus.NEEDS_CONFIRMATION, row7.reviewStatus)
        assertTrue(row7.duplicateScore >= 65)

        // Original dates & source references preserved, raw phone isolated on candidate, nothing auto-published
        val firstCand = preview.candidates.first()
        assertEquals("2025-09-14", firstCand.originalMessageDate)
        assertTrue(firstCand.sourceReference.contains("BLR Residential Group"))
        assertEquals("9845011223", firstCand.rawContactPhone)
        assertEquals("+91 98450 •••••", firstCand.maskedContactHint)
        assertTrue(preview.candidates.none { it.reviewStatus == com.example.data.model.CandidateReviewStatus.VERIFIED })
        assertTrue(preview.candidates.all { it.convertedPropertyId.isBlank() })

        // Public description sanitizer strips Indian mobile numbers
        val sanitized = com.example.data.model.WhatsAppCandidateCsvEngine.sanitizeTextForPublicListing(
            "2 BHK flat Indiranagar call +91 9845011223 immediately"
        )
        assertFalse(sanitized.contains("9845011223"))
        assertTrue(sanitized.contains("[Contact Protected]"))
    }

    @Test
    fun moveInCostBreakdown_calculatesRefundableAndNonRefundableOutflow() {
        val base = SeedData.properties.first {
            it.category == com.example.data.model.PropertyCategory.RESIDENTIAL_FLAT
        }.copy(
            monthlyRentInr = 30_000L,
            securityDepositInr = 150_000L,
            maintenanceInr = 3_000L
        )

        val zero = IndiaFormatting.computeMoveInBreakdown(base.copy(brokerageTerms = "Zero Brokerage"))
        assertTrue(zero.isZeroBrokerage)
        assertEquals(0L, zero.estimatedBrokerageInr)
        assertEquals(150_000L, zero.totalRefundableInr)
        assertEquals(33_000L, zero.totalNonRefundableInr)
        assertEquals(183_000L, zero.totalEstimatedMoveInInr)

        val oneMonth = IndiaFormatting.computeMoveInBreakdown(base.copy(brokerageTerms = "1 Month Rent"))
        assertFalse(oneMonth.isZeroBrokerage)
        assertEquals(30_000L, oneMonth.estimatedBrokerageInr)
        assertEquals(213_000L, oneMonth.totalEstimatedMoveInInr)

        val halfMonth = IndiaFormatting.computeMoveInBreakdown(base.copy(brokerageTerms = "Half Month (15 days)"))
        assertEquals(15_000L, halfMonth.estimatedBrokerageInr)
        assertEquals(198_000L, halfMonth.totalEstimatedMoveInInr)

        val explicit = IndiaFormatting.computeMoveInBreakdown(base.copy(brokerageTerms = "Fixed ₹12,000 service fee"))
        assertEquals(12_000L, explicit.estimatedBrokerageInr)
        assertEquals(195_000L, explicit.totalEstimatedMoveInInr)

        val negotiable = IndiaFormatting.computeMoveInBreakdown(base.copy(brokerageTerms = "Negotiable on visit"))
        assertEquals(null, negotiable.estimatedBrokerageInr)
        assertTrue(negotiable.brokerageSummary.contains("confirm amount", ignoreCase = true))
    }

    @Test
    fun quickNaturalSearch_parsesEnglishHindiHinglishPinAndZeroBrokerage() {
        val eng = IndiaFormatting.parseQuickNaturalSearch("2BHK flat in Bengaluru under 35k zero brokerage")
        assertEquals("Bengaluru", eng.city)
        assertEquals(com.example.data.model.BhkType.BHK_2, eng.bhk)
        assertEquals(com.example.data.model.PropertyCategory.RESIDENTIAL_FLAT, eng.category)
        assertEquals(35_000L, eng.maxRentInr)
        assertTrue(eng.zeroBrokerageOnly)

        val hindi = IndiaFormatting.parseQuickNaturalSearch("पुणे में पीजी 10000")
        assertEquals("Pune", hindi.city)
        assertEquals(com.example.data.model.PropertyCategory.PG_COLIVING, hindi.category)
        assertEquals(10_000L, hindi.maxRentInr)

        val pin = IndiaFormatting.parseQuickNaturalSearch("1RK 560038 under 18k")
        assertEquals("560038", pin.pinCode)
        assertEquals(com.example.data.model.BhkType.RK_1, pin.bhk)
        assertEquals(18_000L, pin.maxRentInr)

        val lakh = IndiaFormatting.parseQuickNaturalSearch("Office in Mumbai under 1.5 Lakh")
        assertEquals("Mumbai", lakh.city)
        assertEquals(com.example.data.model.PropertyCategory.OFFICE_SPACE, lakh.category)
        assertEquals(150_000L, lakh.maxRentInr)
    }

    @Test
    fun whatsAppCsv_detectsColumnsValidatesInvalidRowsAndPreventsReimportDuplicatesAt543Scale() {
        val header = "date,sender,group,phone,message"
        val badRows = listOf(
            "2025-10-01,Alice,BLR Rentals,9876543210,", // missing message text (skipped)
            "2025-10-02,Bob,BLR Rentals,9876543211,hi", // too short (skipped)
            "not-a-date,Carol,BLR Rentals,9876543212,\"2 BHK flat available for rent in Indiranagar rent 42000\""
        )
        val generated543 = buildString {
            appendLine(header)
            for (i in 1..543) {
                val msg = when (i % 6) {
                    0 -> "2 BHK flat available for rent in Indiranagar Bengaluru rent ${30000 + i * 50}"
                    1 -> "Looking for 1 BHK flat in HSR Layout budget 22000"
                    2 -> "Pre-occupied 3 BHK flatmate vacancy room available in Koramangala rent ${14000 + i * 10}"
                    3 -> "I am looking for a room and flatmate to team up in Whitefield"
                    4 -> "Ladies PG accommodation with food included near Bellandur rent ${9500 + i * 5}"
                    else -> "Good morning everyone, happy weekend #$i!"
                }
                appendLine("2025-09-${(i % 28) + 1},Member$i,BLR Group,98765${String.format("%05d", i)},\"$msg\"")
            }
        }

        val firstPass = com.example.data.model.WhatsAppCandidateCsvEngine.parseAndPreviewCsv(
            csvText = generated543,
            fileName = "group_543.csv",
            importedByUserId = "admin_1",
            importedByName = "Admin"
        )
        assertEquals(543, firstPass.validRowCount)
        assertEquals(543, firstPass.candidates.size)
        assertEquals(0, firstPass.alreadyImportedCount)
        assertEquals(543, firstPass.candidates.map { it.id }.toSet().size)
        assertTrue(firstPass.detectedColumns.containsKey("Message"))
        assertTrue(firstPass.detectedColumns.containsKey("Date"))
        assertTrue(firstPass.detectedColumns.containsKey("Sender"))
        assertTrue(firstPass.detectedColumns.containsKey("Phone"))
        assertTrue(firstPass.candidates.all { it.id.startsWith("wac_") && it.messageHash.length == 32 })

        // Re-importing the exact same 543-row CSV must match every deterministic ID
        val secondPass = com.example.data.model.WhatsAppCandidateCsvEngine.parseAndPreviewCsv(
            csvText = generated543,
            fileName = "group_543.csv",
            importedByUserId = "admin_1",
            importedByName = "Admin",
            existingCandidates = firstPass.candidates
        )
        assertEquals(543, secondPass.alreadyImportedCount)

        // Validation of invalid rows & malformed dates
        val badCsv = (listOf(header) + badRows).joinToString("\n")
        val badPreview = com.example.data.model.WhatsAppCandidateCsvEngine.parseAndPreviewCsv(
            csvText = badCsv,
            fileName = "bad.csv",
            importedByUserId = "admin_1",
            importedByName = "Admin"
        )
        assertEquals(1, badPreview.validRowCount)
        assertEquals(3, badPreview.invalidRowCount)
        assertEquals(2, badPreview.invalidRows.count { it.skipped })
        assertEquals(1, badPreview.invalidRows.count { !it.skipped })
    }

    @Test
    fun whatsAppCsv_conversionGuardAndImportReportEnforceBusinessRules() {
        val engine = com.example.data.model.WhatsAppCandidateCsvEngine
        assertTrue(engine.isEligibleForPropertyConversion(com.example.data.model.WhatsAppCandidateClass.AVAILABLE_PROPERTIES))
        assertTrue(engine.isEligibleForPropertyConversion(com.example.data.model.WhatsAppCandidateClass.FLATMATE_VACANCIES))
        assertTrue(engine.isEligibleForPropertyConversion(com.example.data.model.WhatsAppCandidateClass.PG_AND_HOSTEL))
        assertFalse(engine.isEligibleForPropertyConversion(com.example.data.model.WhatsAppCandidateClass.TENANT_REQUIREMENTS))
        assertFalse(engine.isEligibleForPropertyConversion(com.example.data.model.WhatsAppCandidateClass.LOOKING_FOR_FLATMATES))
        assertFalse(engine.isEligibleForPropertyConversion(com.example.data.model.WhatsAppCandidateClass.OTHER_IRRELEVANT))

        val base = com.example.data.model.WhatsAppImportCandidateEntity(
            id = "c1",
            batchId = "b1",
            sourceFileName = "f.csv",
            sourceRowNumber = 1,
            sourceReference = "r1",
            rawMessageText = "sample message"
        )
        val samples = listOf(
            base.copy(id = "c1", messageClass = com.example.data.model.WhatsAppCandidateClass.AVAILABLE_PROPERTIES, reviewStatus = com.example.data.model.CandidateReviewStatus.VERIFIED, convertedPropertyId = "prop_1"),
            base.copy(id = "c2", messageClass = com.example.data.model.WhatsAppCandidateClass.AVAILABLE_PROPERTIES, reviewStatus = com.example.data.model.CandidateReviewStatus.DUPLICATE),
            base.copy(id = "c3", messageClass = com.example.data.model.WhatsAppCandidateClass.TENANT_REQUIREMENTS, reviewStatus = com.example.data.model.CandidateReviewStatus.PENDING),
            base.copy(id = "c4", messageClass = com.example.data.model.WhatsAppCandidateClass.FLATMATE_VACANCIES, reviewStatus = com.example.data.model.CandidateReviewStatus.NEEDS_CONFIRMATION),
            base.copy(id = "c5", messageClass = com.example.data.model.WhatsAppCandidateClass.LOOKING_FOR_FLATMATES, reviewStatus = com.example.data.model.CandidateReviewStatus.PENDING),
            base.copy(id = "c6", messageClass = com.example.data.model.WhatsAppCandidateClass.PG_AND_HOSTEL, reviewStatus = com.example.data.model.CandidateReviewStatus.PENDING),
            base.copy(id = "c7", messageClass = com.example.data.model.WhatsAppCandidateClass.OTHER_IRRELEVANT, reviewStatus = com.example.data.model.CandidateReviewStatus.REJECTED)
        )
        val report = engine.buildImportReport(samples)
        assertEquals(7, report.totalImported)
        assertEquals(2, report.availableProperties)
        assertEquals(1, report.tenantRequirements)
        assertEquals(1, report.flatmateVacancies)
        assertEquals(1, report.lookingForFlatmates)
        assertEquals(2, report.flatmateTotal)
        assertEquals(1, report.pgAndHostel)
        assertEquals(1, report.otherIrrelevant)
        assertEquals(1, report.duplicates)
        assertEquals(1, report.rejected)
        assertEquals(4, report.awaitingConfirmation)
        assertEquals(1, report.verifiedAndPublished)
    }

    @Test
    fun whatsAppCsv_handlesTwelveColumnCustomerSchemaQuirksAndRedactsSpacedPhones() {
        val header = "posted_at,category,area_mentions,bhk_mentioned,rent_amount_inr_candidate,source_group,source_message_date,raw_message_text,availability_status,publishing_status,contact_permission_status,extraction_note"
        val csv = buildString {
            appendLine(header)
            // 1. <Media omitted> caption + false 5BHK from 2.5BHK + Mumbai inference
            appendLine("2026-09-21 10:15,Property availability,Goregaon,5BHK,60000,Vile Parle - Juhu Belt - Flats & Flatmates,2026-09-21,\"<Media omitted>\n2.5bhk unfurnished flat available for rent in Goregaon West Rent - 60k\",historical_unverified,admin_review_required,not_checked,Keyword-based candidate")
            // 2. Truncated rent=23 from ₹23.5K + false 5BHK from 2.5 BHK
            appendLine("2026-09-22 11:30,Flatmate / room-sharing,Bandra,5BHK,23,Vile Parle - Juhu Belt - Flats & Flatmates,2026-09-22,\"Female Flatmates Required for a 2.5 BHK. Rent: Double Occupancy- ₹23.5K Call +91 98201 12345\",historical_unverified,admin_review_required,not_checked,Keyword-based candidate")
            // 3. Noisy category "Property availability" on a seeker message + range rent 40 from ₹40–50k
            appendLine("2026-09-25 18:01,Property availability,Andheri East; Marol; Chakala,1BHK,40,Vile Parle - Juhu Belt - Flats & Flatmates,2026-09-25,\"I’m looking for a 1 RK near Gundavali metro. Budget: ₹40–50k/month Contact 98201-54321\",historical_unverified,admin_review_required,not_checked,Keyword-based candidate")
            // 4. WhatsApp channel/group-link spam mislabeled Flatmate / room-sharing
            appendLine("2026-10-01 09:00,Flatmate / room-sharing,,, ,Vile Parle - Juhu Belt - Flats & Flatmates,2026-10-01,\"Latest Flat & Flatmates Group Links https://whatsapp.com/channel/0029VaTest12345\",historical_unverified,admin_review_required,not_checked,Keyword-based candidate")
        }

        val preview = com.example.data.model.WhatsAppCandidateCsvEngine.parseAndPreviewCsv(
            csvText = csv,
            fileName = "customer_12col_test.csv",
            importedByUserId = "admin_1",
            importedByName = "Admin"
        )

        assertEquals(4, preview.validRowCount)
        assertEquals("posted_at", preview.detectedColumns["Date"])
        assertEquals("area_mentions", preview.detectedColumns["Locality"])

        val r1 = preview.candidates[0]
        assertEquals("2026-09-21 10:15", r1.originalMessageDate)
        assertEquals(com.example.data.model.WhatsAppCandidateClass.AVAILABLE_PROPERTIES, r1.messageClass)
        assertEquals(com.example.data.model.BhkType.BHK_2, r1.bhkType)
        assertEquals("Mumbai", r1.city)
        assertEquals("Goregaon", r1.locality)
        assertEquals(60_000L, r1.monthlyRentInr)
        assertEquals("", r1.availabilityDate) // availability_status must NOT leak here
        assertEquals(com.example.data.model.HistoricalDataStatus.HISTORICAL, r1.historicalStatus)
        assertTrue(r1.auditTrail.contains("permission=not_checked"))

        val r2 = preview.candidates[1]
        assertEquals(com.example.data.model.WhatsAppCandidateClass.FLATMATE_VACANCIES, r2.messageClass)
        assertEquals(com.example.data.model.BhkType.BHK_2, r2.bhkType)
        assertEquals(23_500L, r2.monthlyRentInr)
        assertEquals("9820112345", r2.rawContactPhone)
        assertEquals("+91 98201 •••••", r2.maskedContactHint)
        assertFalse(
            com.example.data.model.WhatsAppCandidateCsvEngine.sanitizeTextForPublicListing(r2.rawMessageText)
                .contains("98201")
        )

        val r3 = preview.candidates[2]
        assertEquals(com.example.data.model.WhatsAppCandidateClass.TENANT_REQUIREMENTS, r3.messageClass)
        assertEquals(40_000L, r3.monthlyRentInr)
        assertEquals("Andheri East, Marol, Chakala", r3.locality)
        assertEquals("Mumbai", r3.city)
        assertEquals("9820154321", r3.rawContactPhone)

        val r4 = preview.candidates[3]
        assertEquals(com.example.data.model.WhatsAppCandidateClass.OTHER_IRRELEVANT, r4.messageClass)
        assertTrue(preview.candidates.none { it.reviewStatus == com.example.data.model.CandidateReviewStatus.VERIFIED })
    }
}


