package com.example

import com.example.data.model.BhkType
import com.example.data.model.CandidateReviewStatus
import com.example.data.model.ExportFileFormat
import com.example.data.model.FileIntakeStatus
import com.example.data.model.HistoricalDataStatus
import com.example.data.model.MultiGroupWhatsAppImportEngine
import com.example.data.model.RawImportFileInput
import com.example.data.model.WhatsAppCandidateClass
import com.example.data.model.WhatsAppReviewQueue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class MultiGroupWhatsAppImportTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun buildZipBytes(entries: Map<String, ByteArray>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            entries.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    @Test
    fun mixedBatch_parsesTxtZipCsv_reportsUnsupportedAndCorrupted_preservesPrivateMedia() {
        val txtContent = buildString {
            appendLine("12/01/2025, 10:15\u202FAM - Messages and calls are end-to-end encrypted. No one outside of this chat can read or listen to them.")
            appendLine("12/01/2025, 10:16\u202FAM - Owner A: 2 BHK flat available for rent in Indiranagar, Bengaluru.")
            appendLine("Rent 42k, deposit 1.5 lakh, semi furnished, immediate possession.")
            appendLine("Call 9876543210")
            appendLine("12/01/2025, 10:17\u202FAM - User B: <Media omitted>")
            appendLine("12/01/2025, 10:18\u202FAM - User C: This message was deleted")
            appendLine("12/01/2025, 10:20\u202FAM - Hindi Poster: 1 BHK फ्लैट किराया 18000 Whitefield Bengaluru \uD83C\uDFE0")
            appendLine("12/01/2025, 10:22\u202FAM - Seeker D: I am looking for a female flatmate to team up and hunt together in Koramangala, budget 14k")
            appendLine("12/01/2025, 10:25\u202FAM - PG Owner: Girls PG available in HSR Layout, double sharing, rent 11000")
            appendLine("12/01/2025, 10:26\u202FAM - Tenant E: Need 2 BHK flat for family in Bandra West Mumbai, budget 65k")
            appendLine("12/01/2025, 10:27\u202FAM - Flatmate Vac: 1 room vacant in 3 BHK flat in Koramangala, male flatmate replacement needed, rent 19000")
            appendLine("12/01/2025, 10:28\u202FAM - Random: Good morning everyone have a nice Sunday!")
        }

        val zipChat = """
            [13/01/25, 09:05:12] Admin Group: 2 BHK flat available in Powai Mumbai rent 55000 deposit 200000 <attached: IMG-0001.jpg>
        """.trimIndent()
        val fakeJpg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3)
        val zipBytes = buildZipBytes(
            mapOf(
                "_chat.txt" to zipChat.toByteArray(Charsets.UTF_8),
                "IMG-0001.jpg" to fakeJpg,
                "__MACOSX/._chat.txt" to byteArrayOf(0, 1, 2)
            )
        )

        val csvContent = """
            source_group,message_date,sender,raw_message,category
            Previous Batch Group,2024-12-01,Rohan,"3 BHK flat available for rent in Baner Pune rent 38000",available_properties
        """.trimIndent()

        val files = listOf(
            RawImportFileInput("WhatsApp Chat with Bengaluru Rentals.txt", txtContent.toByteArray(Charsets.UTF_8)),
            RawImportFileInput("WhatsApp Chat with Mumbai Flats.zip", zipBytes),
            RawImportFileInput("prior_import.csv", csvContent.toByteArray(Charsets.UTF_8)),
            RawImportFileInput("brochure.pdf", "%PDF-1.4 dummy".toByteArray(Charsets.UTF_8)),
            RawImportFileInput("empty_export.txt", ByteArray(0)),
            RawImportFileInput("corrupted_binary.txt", byteArrayOf(0x00, 0x01, 0x02, 0x03))
        )

        val mediaDir = tempFolder.newFolder("wa_private_media")
        val result = MultiGroupWhatsAppImportEngine.parseMixedExportsBatch(
            files = files,
            importedByUserId = "admin_1",
            importedByName = "Admin",
            defaultCity = "Bengaluru",
            attachmentOutputDir = mediaDir,
            batchId = "batch_test_01"
        )

        assertEquals("batch_test_01", result.batchId)
        assertEquals(6, result.report.filesReceived)
        assertEquals(3, result.report.acceptedFiles)
        assertEquals(1, result.report.unsupportedFilesRejected)
        assertEquals(2, result.report.corruptedFiles)
        assertEquals(0, result.report.duplicateFilesSkipped)
        assertEquals(3, result.acceptedFileHashes.size)

        // Unsupported and corrupted files explicitly explained
        val pdfStatus = result.report.fileStatuses.first { it.fileName == "brochure.pdf" }
        assertEquals(FileIntakeStatus.UNSUPPORTED, pdfStatus.status)
        assertEquals(ExportFileFormat.UNSUPPORTED, pdfStatus.format)
        assertTrue(pdfStatus.reason.contains(".pdf"))

        val emptyStatus = result.report.fileStatuses.first { it.fileName == "empty_export.txt" }
        assertEquals(FileIntakeStatus.CORRUPTED_OR_EMPTY, emptyStatus.status)
        val binaryStatus = result.report.fileStatuses.first { it.fileName == "corrupted_binary.txt" }
        assertEquals(FileIntakeStatus.CORRUPTED_OR_EMPTY, binaryStatus.status)

        // Group labels preserved cleanly
        val txtStatus = result.report.fileStatuses.first { it.fileName.contains("Bengaluru Rentals") }
        assertEquals("Bengaluru Rentals", txtStatus.groupLabel)
        assertTrue("Expected system/media/deleted notices counted", txtStatus.systemOrInvalidCount >= 3)

        // ZIP private media attachment extracted and linked privately
        val zipCandidate = result.candidates.firstOrNull { it.locality == "Powai" }
        assertNotNull(zipCandidate)
        val mediaTag = MultiGroupWhatsAppImportEngine.extractMetaTag(zipCandidate!!.auditTrail, "[MEDIA:")
        assertTrue("Expected private-file:// reference, got: $mediaTag", mediaTag.startsWith("private-file://"))
        assertTrue(mediaDir.listFiles()?.any { it.name.endsWith("IMG-0001.jpg") } == true)

        // Phone number masked for public hints & raw retained only in admin candidate
        val indiranagar = result.candidates.first { it.locality == "Indiranagar" }
        assertEquals("9876543210", indiranagar.rawContactPhone)
        assertTrue(indiranagar.maskedContactHint.contains("•••••"))
        assertEquals(42_000L, indiranagar.monthlyRentInr)
        assertEquals(150_000L, indiranagar.securityDepositInr)
        assertEquals(BhkType.BHK_2, indiranagar.bhkType)
        assertEquals(HistoricalDataStatus.HISTORICAL, indiranagar.historicalStatus)
        assertFalse(indiranagar.permissionConfirmed)
        assertFalse(indiranagar.availabilityConfirmed)

        // Never fabricate missing values (Hindi message has no deposit or availability date)
        val hindiCand = result.candidates.first { it.rawMessageText.contains("फ्लैट") }
        assertEquals(18_000L, hindiCand.monthlyRentInr)
        assertEquals(0L, hindiCand.securityDepositInr)
        assertEquals("", hindiCand.availabilityDate)
        val missingHindi = MultiGroupWhatsAppImportEngine.computeMissingFields(hindiCand)
        assertTrue(missingHindi.contains("Deposit"))
        assertTrue(missingHindi.contains("Availability Date"))

        // Extra extraction tags populated ONLY when explicit
        val pgCand = result.candidates.first { it.messageClass == WhatsAppCandidateClass.PG_AND_HOSTEL }
        assertEquals("Girls PG", MultiGroupWhatsAppImportEngine.extractMetaTag(pgCand.auditTrail, "[PG_TYPE:"))
        assertEquals("Girls / Female Only", MultiGroupWhatsAppImportEngine.extractMetaTag(pgCand.auditTrail, "[GENDER:"))
        assertEquals("Double / Twin Sharing", MultiGroupWhatsAppImportEngine.extractMetaTag(pgCand.auditTrail, "[OCC:"))
        assertEquals("", MultiGroupWhatsAppImportEngine.extractMetaTag(indiranagar.auditTrail, "[PG_TYPE:"))
        assertEquals("", MultiGroupWhatsAppImportEngine.extractMetaTag(indiranagar.auditTrail, "[GENDER:"))

        // Classifications separated accurately
        assertTrue(result.candidates.any { it.messageClass == WhatsAppCandidateClass.AVAILABLE_PROPERTIES })
        assertTrue(result.candidates.any { it.messageClass == WhatsAppCandidateClass.PG_AND_HOSTEL })
        assertTrue(result.candidates.any { it.messageClass == WhatsAppCandidateClass.FLATMATE_VACANCIES })
        assertTrue(result.candidates.any { it.messageClass == WhatsAppCandidateClass.TENANT_REQUIREMENTS })
        assertTrue(result.candidates.any { it.messageClass == WhatsAppCandidateClass.LOOKING_FOR_FLATMATES })
        assertTrue(result.candidates.any { it.messageClass == WhatsAppCandidateClass.OTHER_IRRELEVANT })

        // Verify all 11 review queues + ALL work cleanly
        assertEquals(
            result.candidates.size,
            MultiGroupWhatsAppImportEngine.filterByReviewQueue(result.candidates, WhatsAppReviewQueue.ALL).size
        )
        assertEquals(
            result.report.propertyCandidates,
            MultiGroupWhatsAppImportEngine.filterByReviewQueue(result.candidates, WhatsAppReviewQueue.AVAILABLE_PROPERTIES).size
        )
        assertEquals(
            result.report.pgHostelCandidates,
            MultiGroupWhatsAppImportEngine.filterByReviewQueue(result.candidates, WhatsAppReviewQueue.PG_HOSTEL).size
        )
        assertEquals(
            result.report.flatmateVacancies,
            MultiGroupWhatsAppImportEngine.filterByReviewQueue(result.candidates, WhatsAppReviewQueue.FLATMATE_VACANCIES).size
        )
        assertEquals(
            result.report.tenantRequirements,
            MultiGroupWhatsAppImportEngine.filterByReviewQueue(result.candidates, WhatsAppReviewQueue.TENANT_REQUIREMENTS).size
        )
        assertEquals(
            result.report.flatmateSeekers,
            MultiGroupWhatsAppImportEngine.filterByReviewQueue(result.candidates, WhatsAppReviewQueue.FLATMATE_SEEKERS).size
        )
        assertEquals(
            result.report.ambiguousMessages,
            MultiGroupWhatsAppImportEngine.filterByReviewQueue(result.candidates, WhatsAppReviewQueue.AMBIGUOUS).size
        )
        assertEquals(
            result.report.exactDuplicates + result.report.probableDuplicates,
            MultiGroupWhatsAppImportEngine.filterByReviewQueue(result.candidates, WhatsAppReviewQueue.DUPLICATES).size
        )
        assertEquals(
            result.report.historicalCount,
            result.candidates.count { it.historicalStatus == HistoricalDataStatus.HISTORICAL }
        )
        assertTrue(
            MultiGroupWhatsAppImportEngine.filterByReviewQueue(result.candidates, WhatsAppReviewQueue.MISSING_INFO).isNotEmpty()
        )
        assertTrue(
            MultiGroupWhatsAppImportEngine.filterByReviewQueue(result.candidates, WhatsAppReviewQueue.PERMISSION_PENDING).isNotEmpty()
        )
        assertTrue(
            MultiGroupWhatsAppImportEngine.filterByReviewQueue(result.candidates, WhatsAppReviewQueue.HISTORICAL_UNVERIFIED).isNotEmpty()
        )
        assertEquals(
            0,
            MultiGroupWhatsAppImportEngine.filterByReviewQueue(result.candidates, WhatsAppReviewQueue.REJECTED).size
        )
        assertEquals(0, result.report.publishedCount)
    }

    @Test
    fun duplicateFileDetection_skipsMatchingSha256UnlessOverridden() {
        val bytes = "12/01/2025, 10:15 AM - Owner: 2 BHK flat available for rent in Indiranagar, rent 45000".toByteArray(Charsets.UTF_8)
        val input = RawImportFileInput("group_a.txt", bytes)

        val first = MultiGroupWhatsAppImportEngine.parseMixedExportsBatch(
            files = listOf(input),
            importedByUserId = "admin",
            importedByName = "Admin"
        )
        assertEquals(1, first.report.acceptedFiles)
        assertEquals(1, first.acceptedFileHashes.size)

        val second = MultiGroupWhatsAppImportEngine.parseMixedExportsBatch(
            files = listOf(input),
            importedByUserId = "admin",
            importedByName = "Admin",
            previouslyUploadedFileHashes = first.acceptedFileHashes
        )
        assertEquals(0, second.report.acceptedFiles)
        assertEquals(1, second.report.duplicateFilesSkipped)
        assertEquals(FileIntakeStatus.DUPLICATE_FILE, second.report.fileStatuses.first().status)

        val forced = MultiGroupWhatsAppImportEngine.parseMixedExportsBatch(
            files = listOf(input),
            importedByUserId = "admin",
            importedByName = "Admin",
            previouslyUploadedFileHashes = first.acceptedFileHashes,
            allowDuplicateFiles = true
        )
        assertEquals(1, forced.report.acceptedFiles)
        assertEquals(0, forced.report.duplicateFilesSkipped)
    }

    @Test
    fun crossGroupDeduplication_flagsExactAndProbableWithoutAutoMerging_andSupportsMergeOrSeparate() {
        val group1 = "12/01/2025, 10:00 AM - Alice: 2 BHK flat available for rent in Indiranagar, Bengaluru, rent 40000 contact 9876500001"
        val group2Exact = "13/01/2025, 11:00 AM - Bob: 2 BHK flat available for rent in Indiranagar, Bengaluru, rent 40000 contact 9876500001"
        val group3Probable = "14/01/2025, 12:00 PM - Carol: 2 BHK flat available for rent in Indiranagar, Bengaluru, rent 41000 deposit 160000 contact 9876500001"
        val group4DistinctOwner = "15/01/2025, 01:00 PM - Dave: Corner 2 BHK flat on 4th floor with balcony in Indiranagar, Bengaluru, rent 41000 call 9988776655"

        val batch = MultiGroupWhatsAppImportEngine.parseMixedExportsBatch(
            files = listOf(
                RawImportFileInput("group_one.txt", group1.toByteArray(Charsets.UTF_8)),
                RawImportFileInput("group_two.txt", group2Exact.toByteArray(Charsets.UTF_8)),
                RawImportFileInput("group_three.txt", group3Probable.toByteArray(Charsets.UTF_8)),
                RawImportFileInput("group_four.txt", group4DistinctOwner.toByteArray(Charsets.UTF_8))
            ),
            importedByUserId = "admin",
            importedByName = "Admin"
        )

        // Never auto-merged: all 4 remain separate candidate records (distinct owner stays unique)
        assertEquals(4, batch.candidates.size)
        assertEquals(2, batch.report.uniqueCandidates)
        assertEquals(1, batch.report.exactDuplicates)
        assertEquals(1, batch.report.probableDuplicates)

        val primary = batch.candidates[0]
        val exactDup = batch.candidates[1]
        val probableDup = batch.candidates[2]
        val distinct = batch.candidates[3]

        assertEquals(CandidateReviewStatus.DUPLICATE, exactDup.reviewStatus)
        assertEquals("EXACT", MultiGroupWhatsAppImportEngine.extractMetaTag(exactDup.auditTrail, "[DUP_KIND:"))
        assertEquals(primary.id, exactDup.duplicateCandidateId)

        assertEquals(CandidateReviewStatus.NEEDS_CONFIRMATION, probableDup.reviewStatus)
        assertEquals("PROBABLE", MultiGroupWhatsAppImportEngine.extractMetaTag(probableDup.auditTrail, "[DUP_KIND:"))
        assertEquals(CandidateReviewStatus.NEEDS_CONFIRMATION, distinct.reviewStatus)

        // Merge fills blank deposit on primary and retains source provenance
        assertEquals(0L, primary.securityDepositInr)
        val merged = MultiGroupWhatsAppImportEngine.mergeCandidateIntoTarget(
            target = primary,
            duplicate = probableDup,
            actorName = "Admin",
            timestampLabel = "2025-01-15 10:00 IST"
        )
        assertEquals(160_000L, merged.securityDepositInr)
        assertEquals(40_000L, merged.monthlyRentInr)
        assertTrue(merged.auditTrail.contains("Merged source"))
        assertTrue(merged.auditTrail.contains("group three"))

        // Keep Separate clears duplicate linkage and DUP_KIND tag
        val separated = MultiGroupWhatsAppImportEngine.separateDuplicateCandidate(
            candidate = probableDup,
            actorName = "Admin",
            timestampLabel = "2025-01-15 10:05 IST"
        )
        assertEquals(CandidateReviewStatus.NEEDS_CONFIRMATION, separated.reviewStatus)
        assertEquals("", separated.duplicateCandidateId)
        assertEquals(0, separated.duplicateScore)
        assertEquals("", MultiGroupWhatsAppImportEngine.extractMetaTag(separated.auditTrail, "[DUP_KIND:"))
    }

    @Test
    fun parseRupeePrice_convertsIndianUnitsAndRejectsAmbiguousValues() {
        assertEquals(15_000L, MultiGroupWhatsAppImportEngine.parseRupeePrice("15k"))
        assertEquals(15_000L, MultiGroupWhatsAppImportEngine.parseRupeePrice("₹15K"))
        assertEquals(4_500_000L, MultiGroupWhatsAppImportEngine.parseRupeePrice("45 lakh"))
        assertEquals(4_500_000L, MultiGroupWhatsAppImportEngine.parseRupeePrice("45 lac"))
        assertEquals(12_000_000L, MultiGroupWhatsAppImportEngine.parseRupeePrice("1.2 cr"))
        assertEquals(45_000L, MultiGroupWhatsAppImportEngine.parseRupeePrice("₹45,000"))
        assertEquals(18_500L, MultiGroupWhatsAppImportEngine.parseRupeePrice("Rs. 18,500"))
        // Ambiguous or unclear values must return null (never guess)
        assertEquals(null, MultiGroupWhatsAppImportEngine.parseRupeePrice("45"))
        assertEquals(null, MultiGroupWhatsAppImportEngine.parseRupeePrice("40-45k"))
        assertEquals(null, MultiGroupWhatsAppImportEngine.parseRupeePrice("call for price"))
        assertEquals(null, MultiGroupWhatsAppImportEngine.parseRupeePrice(""))
    }

    @Test
    fun csvTemplate_has17ColumnsAndParsesBomQuotedCommasAndHindiUtf8() {
        val headerCols = MultiGroupWhatsAppImportEngine.CSV_TEMPLATE_HEADER.split(",")
        assertEquals(17, headerCols.size)
        assertEquals("listing_code", headerCols.first())
        assertEquals("owner_phone", headerCols.last())

        val result = MultiGroupWhatsAppImportEngine.parseMixedExportsBatch(
            files = listOf(
                RawImportFileInput(
                    "propsetu_listings_template.csv",
                    MultiGroupWhatsAppImportEngine.CSV_TEMPLATE_CONTENT.toByteArray(Charsets.UTF_8)
                )
            ),
            importedByUserId = "admin",
            importedByName = "Admin"
        )
        assertEquals(1, result.report.acceptedFiles)
        assertEquals(3, result.candidates.size)
        assertTrue(result.candidates.all { it.historicalStatus == HistoricalDataStatus.HISTORICAL })
        assertEquals(0, result.report.publishedCount)
    }

    @Test
    fun redactPhonesForPublicText_removesIndianMobileNumbers() {
        val cleaned = MultiGroupWhatsAppImportEngine.redactPhonesForPublicText(
            "2 BHK Flat in Indiranagar call +91 98765 43210 or 9812345678 today"
        )
        assertFalse(cleaned.contains("98765"))
        assertFalse(cleaned.contains("9812345678"))
        assertTrue(cleaned.contains("2 BHK Flat in Indiranagar"))
    }
}
