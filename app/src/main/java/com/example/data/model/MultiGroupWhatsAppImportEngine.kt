package com.example.data.model

import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlin.math.abs

enum class ExportFileFormat(val label: String) {
    WHATSAPP_TXT("WhatsApp TXT"),
    WHATSAPP_ZIP("WhatsApp ZIP"),
    CSV("CSV"),
    UNSUPPORTED("Unsupported")
}

enum class FileIntakeStatus(val label: String) {
    ACCEPTED("Processed"),
    DUPLICATE_FILE("Already Uploaded"),
    UNSUPPORTED("Unsupported Format"),
    CORRUPTED_OR_EMPTY("Corrupted / Empty")
}

data class RawImportFileInput(
    val fileName: String,
    val bytes: ByteArray,
    val groupLabelOverride: String = ""
)

data class MultiGroupFileStatus(
    val fileName: String,
    val groupLabel: String,
    val format: ExportFileFormat,
    val byteSize: Long,
    val sha256Short: String,
    val status: FileIntakeStatus,
    val messagesParsed: Int = 0,
    val systemOrInvalidCount: Int = 0,
    val mediaAttachmentsFound: Int = 0,
    val reason: String = ""
)

enum class WhatsAppReviewQueue(val label: String, val shortLabel: String) {
    ALL("All Candidates", "All"),
    AVAILABLE_PROPERTIES("Available Properties", "Properties"),
    PG_HOSTEL("PG / Hostel", "PG / Hostel"),
    FLATMATE_VACANCIES("Flatmate Vacancies", "Room Vacancies"),
    TENANT_REQUIREMENTS("Tenant Requirements", "Tenant Req."),
    FLATMATE_SEEKERS("Flatmate Seekers", "Seekers"),
    AMBIGUOUS("Ambiguous", "Ambiguous"),
    DUPLICATES("Duplicates", "Duplicates"),
    MISSING_INFO("Missing Information", "Missing Info"),
    PERMISSION_PENDING("Permission Pending", "Permission Pending"),
    HISTORICAL_UNVERIFIED("Historical / Unverified", "Historical"),
    REJECTED("Rejected", "Rejected")
}

data class MultiGroupBatchReport(
    val batchId: String = "",
    val createdAtMs: Long = 0L,
    val filesReceived: Int = 0,
    val acceptedFiles: Int = 0,
    val duplicateFilesSkipped: Int = 0,
    val unsupportedFilesRejected: Int = 0,
    val corruptedFiles: Int = 0,
    val fileStatuses: List<MultiGroupFileStatus> = emptyList(),
    val messagesParsed: Int = 0,
    val systemOrInvalidMessages: Int = 0,
    val exactDuplicates: Int = 0,
    val probableDuplicates: Int = 0,
    val uniqueCandidates: Int = 0,
    val propertyCandidates: Int = 0,
    val pgHostelCandidates: Int = 0,
    val flatmateVacancies: Int = 0,
    val tenantRequirements: Int = 0,
    val flatmateSeekers: Int = 0,
    val irrelevantMessages: Int = 0,
    val ambiguousMessages: Int = 0,
    val missingFieldsCount: Int = 0,
    val permissionPendingCount: Int = 0,
    val historicalCount: Int = 0,
    val approvedCount: Int = 0,
    val publishedCount: Int = 0,
    val failedRecords: Int = 0,
    val stagedLocally: Int = 0,
    val syncedToCloud: Int = 0,
    val warnings: List<String> = emptyList()
)

data class MultiGroupParseResult(
    val batchId: String,
    val candidates: List<WhatsAppImportCandidateEntity>,
    val report: MultiGroupBatchReport,
    val acceptedFileHashes: Set<String>
)

object MultiGroupWhatsAppImportEngine {

    private const val MAX_MESSAGES_PER_FILE = 5000
    private const val MAX_ZIP_ENTRY_BYTES = 20L * 1024L * 1024L

    // Supports modern WhatsApp exports including narrow non-breaking spaces (\u202F),
    // brackets, 12h/24h times, optional seconds, dash/en-dash separators, and dd/mm/yy or yyyy-mm-dd.
    private val WA_HEADER_REGEX = Regex(
        """^[\u200E\u200F\uFEFF]*(?:\[(\d{1,4}[/\-.]\d{1,2}[/\-.]\d{2,4}),?\s+(\d{1,2}:\d{2}(?::\d{2})?(?:[\s\u202F\u00A0]?[apAP][mM])?)\]|(\d{1,4}[/\-.]\d{1,2}[/\-.]\d{2,4}),?\s+(\d{1,2}:\d{2}(?::\d{2})?(?:[\s\u202F\u00A0]?[apAP][mM])?)\s*[-–—])\s*([^:\n]{1,70}):\s*(.*)$"""
    )

    // System notices with timestamp prefix and no "Sender:" colon
    private val WA_SYSTEM_LINE_REGEX = Regex(
        """^[\u200E\u200F\uFEFF]*(?:\[\d{1,4}[/\-.]\d{1,2}[/\-.]\d{2,4},?\s+\d{1,2}:\d{2}|\d{1,4}[/\-.]\d{1,2}[/\-.]\d{2,4},?\s+\d{1,2}:\d{2})"""
    )

    private val ATTACHED_MEDIA_REGEX = Regex(
        """(?:<attached:\s*([^>]+)>|([\w\-. ]+\.(?:jpg|jpeg|png|webp|pdf|mp4))\s*\(file attached\))""",
        RegexOption.IGNORE_CASE
    )

    private val SYSTEM_OR_DELETED_PATTERNS = listOf(
        "messages and calls are end-to-end encrypted",
        "this message was deleted",
        "you deleted this message",
        "waiting for this message",
        "created group",
        "added you",
        "joined using this group's invite link",
        "left",
        "removed",
        "changed the subject",
        "changed this group's icon",
        "changed their phone number",
        "security code changed",
        "pinned a message",
        "turned on disappearing messages"
    )

    private val MEDIA_ONLY_REGEX = Regex(
        """^\s*(?:<\s*media omitted\s*>|image omitted|video omitted|sticker omitted|gif omitted|audio omitted|document omitted)\s*$""",
        RegexOption.IGNORE_CASE
    )

    private val MEDIA_INLINE_REGEX = Regex(
        """<\s*media omitted\s*>|image omitted|video omitted|document omitted""",
        RegexOption.IGNORE_CASE
    )

    private val INDIAN_MOBILE_REGEX = Regex("""(?<!\d)(?:\+?91[\s\-]?)?([6-9]\d{4}[\s\-]?\d{5})(?!\d)""")

    const val CSV_TEMPLATE_HEADER =
        "listing_code,title,purpose,property_type,bhk,price,deposit,area_sqft,furnishing,floor,locality,city,available_from,description,photo_urls,owner_name,owner_phone"

    val CSV_TEMPLATE_CONTENT: String = "\uFEFF" + buildString {
        appendLine(CSV_TEMPLATE_HEADER)
        appendLine("PS-101,\"Sunlit 2 BHK Flat, Near Metro\",rent,Residential Flat,2 BHK,42000,150000,1050,Semi-Furnished,3rd Floor,Indiranagar,Bengaluru,Immediate,\"Spacious corner flat with balcony, lift, and power backup\",https://example.com/photo1.jpg|https://example.com/photo2.jpg,Rohan Verma,9876500001")
        appendLine("PS-102,\"1 BHK फ्लैट किराया 18000\",rent,Residential Flat,1 BHK,18000,50000,550,Semi-Furnished,2nd Floor,Whitefield,Bengaluru,Immediate,\"Quiet lane, covered parking\",,Anita Nair,9876500002")
        appendLine("PS-103,\"Girls PG Double Sharing\",rent,PG / Co-Living,Not Applicable,11000,22000,250,Fully Furnished,1st Floor,HSR Layout,Bengaluru,Immediate,\"Meals included, Wi-Fi, CCTV\",,Sunita Rao,9876500003")
    }

    /**
     * Converts Indian rent/sale price strings into plain rupees (Long).
     * Examples: "15k" -> 15000, "45 lakh" -> 4500000, "1.2 cr" -> 12000000, "₹45,000" -> 45000.
     * Returns null if ambiguous or unit is unclear (never guesses).
     */
    fun parseRupeePrice(raw: String): Long? {
        val cleaned = raw.trim()
            .lowercase(Locale.ROOT)
            .replace("₹", "")
            .replace("rs.", "")
            .replace("rs", "")
            .replace("inr", "")
            .replace(",", "")
            .trim()
        if (cleaned.isBlank()) return null

        // Reject ambiguous ranges like "40-45k" or unclear placeholders
        if (cleaned.contains("-") || cleaned.contains("to ") || cleaned.contains("ask") ||
            cleaned.contains("call") || cleaned.contains("negotiable") || cleaned.contains("?")
        ) {
            return null
        }

        val unitMatch = Regex("""^(\d+(?:\.\d+)?)\s*(k|thousand|l|lac|lacs|lakh|lakhs|cr|crore|crores)$""")
            .matchEntire(cleaned)
        if (unitMatch != null) {
            val number = unitMatch.groupValues[1].toDoubleOrNull() ?: return null
            if (number <= 0.0) return null
            val mult = when (unitMatch.groupValues[2]) {
                "k", "thousand" -> 1_000.0
                "l", "lac", "lacs", "lakh", "lakhs" -> 100_000.0
                "cr", "crore", "crores" -> 10_000_000.0
                else -> return null
            }
            return Math.round(number * mult)
        }

        // Plain numeric amount (must be >= 1000 so bare numbers like "45" with missing unit return null)
        val plainMatch = Regex("""^(\d+(?:\.\d+)?)$""").matchEntire(cleaned) ?: return null
        val plainVal = plainMatch.groupValues[1].toDoubleOrNull() ?: return null
        return if (plainVal >= 1000.0) Math.round(plainVal) else null
    }

    /**
     * Strips Indian mobile numbers from public title/description strings.
     */
    fun redactPhonesForPublicText(text: String): String {
        return text.replace(INDIAN_MOBILE_REGEX, "")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
    }

    fun computeSha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun detectFormat(fileName: String): ExportFileFormat {
        val lower = fileName.trim().lowercase(Locale.ROOT)
        return when {
            lower.endsWith(".zip") -> ExportFileFormat.WHATSAPP_ZIP
            lower.endsWith(".txt") -> ExportFileFormat.WHATSAPP_TXT
            lower.endsWith(".csv") -> ExportFileFormat.CSV
            else -> ExportFileFormat.UNSUPPORTED
        }
    }

    fun cleanGroupLabel(fileName: String, override: String = ""): String {
        if (override.isNotBlank()) return override.trim().take(100)
        return fileName
            .substringBeforeLast('.')
            .replace("WhatsApp Chat with ", "", ignoreCase = true)
            .replace("WhatsApp Chat - ", "", ignoreCase = true)
            .replace("_chat", "", ignoreCase = true)
            .replace('_', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()
            .ifBlank { "WhatsApp Group" }
            .take(100)
    }

    /**
     * Parses a mixed batch of WhatsApp TXT, WhatsApp ZIP (with media refs), and CSV files together.
     * - Detects already-uploaded files by SHA-256 fingerprint (never reprocesses accidentally).
     * - Reports unsupported/corrupted files explicitly (never silently discarded).
     * - Deduplicates across ALL uploaded groups AND existing candidates.
     * - Never auto-merges uncertain probable duplicates or auto-publishes any record.
     * - Marks historical imports HISTORICAL / unverified and isolates PII to admin-only storage.
     */
    fun parseMixedExportsBatch(
        files: List<RawImportFileInput>,
        importedByUserId: String,
        importedByName: String,
        defaultCity: String = "Bengaluru",
        previouslyUploadedFileHashes: Set<String> = emptySet(),
        existingProperties: List<PropertyEntity> = emptyList(),
        existingFlatmates: List<FlatmateListingEntity> = emptyList(),
        existingCandidates: List<WhatsAppImportCandidateEntity> = emptyList(),
        attachmentOutputDir: File? = null,
        batchId: String = "wamg_${UUID.randomUUID().toString().take(8)}",
        nowMs: Long = System.currentTimeMillis(),
        allowDuplicateFiles: Boolean = false
    ): MultiGroupParseResult {
        val fileStatuses = mutableListOf<MultiGroupFileStatus>()
        val acceptedHashes = mutableSetOf<String>()
        val seenBatchFileHashes = mutableSetOf<String>()
        val combinedCandidates = mutableListOf<WhatsAppImportCandidateEntity>()
        val warnings = mutableListOf<String>()

        var totalMessagesParsed = 0
        var totalSystemInvalid = 0

        for (file in files) {
            val format = detectFormat(file.fileName)
            val groupLabel = cleanGroupLabel(file.fileName, file.groupLabelOverride)
            val byteSize = file.bytes.size.toLong()

            if (format == ExportFileFormat.UNSUPPORTED) {
                val ext = file.fileName.substringAfterLast('.', missingDelimiterValue = "unknown")
                fileStatuses.add(
                    MultiGroupFileStatus(
                        fileName = file.fileName,
                        groupLabel = groupLabel,
                        format = format,
                        byteSize = byteSize,
                        sha256Short = "",
                        status = FileIntakeStatus.UNSUPPORTED,
                        reason = "Unsupported file format (.$ext). Upload WhatsApp .txt, .zip, or .csv exports."
                    )
                )
                continue
            }

            if (file.bytes.isEmpty()) {
                fileStatuses.add(
                    MultiGroupFileStatus(
                        fileName = file.fileName,
                        groupLabel = groupLabel,
                        format = format,
                        byteSize = 0L,
                        sha256Short = "",
                        status = FileIntakeStatus.CORRUPTED_OR_EMPTY,
                        reason = "File is empty (0 bytes) or could not be read."
                    )
                )
                continue
            }

            val sha256 = computeSha256Hex(file.bytes)
            val shortHash = sha256.take(12)

            if (!allowDuplicateFiles && (sha256 in previouslyUploadedFileHashes || sha256 in seenBatchFileHashes)) {
                fileStatuses.add(
                    MultiGroupFileStatus(
                        fileName = file.fileName,
                        groupLabel = groupLabel,
                        format = format,
                        byteSize = byteSize,
                        sha256Short = shortHash,
                        status = FileIntakeStatus.DUPLICATE_FILE,
                        reason = "Matches a previously uploaded file (SHA-256: $shortHash). Skipped to prevent accidental reprocessing."
                    )
                )
                continue
            }

            val priorAndBatchCandidates = existingCandidates + combinedCandidates

            when (format) {
                ExportFileFormat.WHATSAPP_TXT -> {
                    val isBinary = file.bytes.take(1024).any { it == 0.toByte() }
                    if (isBinary) {
                        fileStatuses.add(
                            MultiGroupFileStatus(
                                fileName = file.fileName,
                                groupLabel = groupLabel,
                                format = format,
                                byteSize = byteSize,
                                sha256Short = shortHash,
                                status = FileIntakeStatus.CORRUPTED_OR_EMPTY,
                                reason = "File contains binary bytes and does not appear to be a UTF-8 WhatsApp .txt export."
                            )
                        )
                        continue
                    }
                    val txt = file.bytes.toString(Charsets.UTF_8)
                    val parsed = parseWhatsAppChatText(
                        rawText = txt,
                        fileName = file.fileName,
                        groupLabel = groupLabel,
                        batchId = batchId,
                        fileHashShort = shortHash,
                        importedByUserId = importedByUserId,
                        importedByName = importedByName,
                        defaultCity = defaultCity,
                        mediaMap = emptyMap(),
                        existingProperties = existingProperties,
                        existingFlatmates = existingFlatmates,
                        existingCandidates = priorAndBatchCandidates,
                        nowMs = nowMs
                    )
                    if (parsed.candidates.isEmpty() && parsed.systemOrInvalidCount == 0) {
                        fileStatuses.add(
                            MultiGroupFileStatus(
                                fileName = file.fileName,
                                groupLabel = groupLabel,
                                format = format,
                                byteSize = byteSize,
                                sha256Short = shortHash,
                                status = FileIntakeStatus.CORRUPTED_OR_EMPTY,
                                reason = "No readable WhatsApp messages detected in this .txt file."
                            )
                        )
                    } else {
                        combinedCandidates.addAll(parsed.candidates)
                        totalMessagesParsed += parsed.messagesParsed
                        totalSystemInvalid += parsed.systemOrInvalidCount
                        acceptedHashes.add(sha256)
                        seenBatchFileHashes.add(sha256)
                        fileStatuses.add(
                            MultiGroupFileStatus(
                                fileName = file.fileName,
                                groupLabel = groupLabel,
                                format = format,
                                byteSize = byteSize,
                                sha256Short = shortHash,
                                status = FileIntakeStatus.ACCEPTED,
                                messagesParsed = parsed.messagesParsed,
                                systemOrInvalidCount = parsed.systemOrInvalidCount,
                                mediaAttachmentsFound = parsed.mediaRefsCount,
                                reason = "Parsed ${parsed.candidates.size} candidate(s) (${parsed.systemOrInvalidCount} system/deleted/empty skipped)."
                            )
                        )
                    }
                }

                ExportFileFormat.CSV -> {
                    val isBinary = file.bytes.take(1024).any { it == 0.toByte() }
                    if (isBinary) {
                        fileStatuses.add(
                            MultiGroupFileStatus(
                                fileName = file.fileName,
                                groupLabel = groupLabel,
                                format = format,
                                byteSize = byteSize,
                                sha256Short = shortHash,
                                status = FileIntakeStatus.CORRUPTED_OR_EMPTY,
                                reason = "CSV file contains binary bytes instead of UTF-8 text."
                            )
                        )
                        continue
                    }
                    val csvText = file.bytes.toString(Charsets.UTF_8)
                    val csvPreview = WhatsAppCandidateCsvEngine.parseAndPreviewCsv(
                        csvText = csvText,
                        fileName = file.fileName,
                        importedByUserId = importedByUserId,
                        importedByName = importedByName,
                        defaultCity = defaultCity,
                        existingProperties = existingProperties,
                        existingFlatmates = existingFlatmates,
                        existingCandidates = priorAndBatchCandidates,
                        nowMs = nowMs
                    )
                    if (csvPreview.candidates.isEmpty() && csvPreview.invalidRowCount == 0) {
                        fileStatuses.add(
                            MultiGroupFileStatus(
                                fileName = file.fileName,
                                groupLabel = groupLabel,
                                format = format,
                                byteSize = byteSize,
                                sha256Short = shortHash,
                                status = FileIntakeStatus.CORRUPTED_OR_EMPTY,
                                reason = "CSV contains no readable rows."
                            )
                        )
                    } else {
                        val enriched = csvPreview.candidates.map { c ->
                            enrichMetadataTags(
                                candidate = c.copy(
                                    batchId = batchId,
                                    sourceGroupName = c.sourceGroupName.ifBlank { groupLabel }
                                ),
                                fileHashShort = shortHash,
                                mediaRefs = emptyList()
                            )
                        }
                        combinedCandidates.addAll(enriched)
                        totalMessagesParsed += csvPreview.totalRowsParsed
                        totalSystemInvalid += csvPreview.invalidRows.count { it.skipped }
                        acceptedHashes.add(sha256)
                        seenBatchFileHashes.add(sha256)
                        fileStatuses.add(
                            MultiGroupFileStatus(
                                fileName = file.fileName,
                                groupLabel = groupLabel,
                                format = format,
                                byteSize = byteSize,
                                sha256Short = shortHash,
                                status = FileIntakeStatus.ACCEPTED,
                                messagesParsed = csvPreview.totalRowsParsed,
                                systemOrInvalidCount = csvPreview.invalidRows.count { it.skipped },
                                reason = "Parsed ${enriched.size} CSV candidate(s) (${csvPreview.invalidRowCount} validation note(s))."
                            )
                        )
                    }
                }

                ExportFileFormat.WHATSAPP_ZIP -> {
                    val zipOutcome = parseZipBytes(
                        zipBytes = file.bytes,
                        fileName = file.fileName,
                        groupLabel = groupLabel,
                        batchId = batchId,
                        fileHashShort = shortHash,
                        importedByUserId = importedByUserId,
                        importedByName = importedByName,
                        defaultCity = defaultCity,
                        attachmentOutputDir = attachmentOutputDir,
                        existingProperties = existingProperties,
                        existingFlatmates = existingFlatmates,
                        existingCandidates = priorAndBatchCandidates,
                        nowMs = nowMs
                    )
                    if (zipOutcome.errorMessage != null) {
                        fileStatuses.add(
                            MultiGroupFileStatus(
                                fileName = file.fileName,
                                groupLabel = groupLabel,
                                format = format,
                                byteSize = byteSize,
                                sha256Short = shortHash,
                                status = FileIntakeStatus.CORRUPTED_OR_EMPTY,
                                reason = zipOutcome.errorMessage
                            )
                        )
                    } else {
                        combinedCandidates.addAll(zipOutcome.candidates)
                        totalMessagesParsed += zipOutcome.messagesParsed
                        totalSystemInvalid += zipOutcome.systemOrInvalidCount
                        acceptedHashes.add(sha256)
                        seenBatchFileHashes.add(sha256)
                        fileStatuses.add(
                            MultiGroupFileStatus(
                                fileName = file.fileName,
                                groupLabel = groupLabel,
                                format = format,
                                byteSize = byteSize,
                                sha256Short = shortHash,
                                status = FileIntakeStatus.ACCEPTED,
                                messagesParsed = zipOutcome.messagesParsed,
                                systemOrInvalidCount = zipOutcome.systemOrInvalidCount,
                                mediaAttachmentsFound = zipOutcome.mediaCount,
                                reason = "Extracted ${zipOutcome.candidates.size} candidate(s) and ${zipOutcome.mediaCount} private media ref(s)."
                            )
                        )
                    }
                }

                ExportFileFormat.UNSUPPORTED -> Unit
            }
        }

        // Cross-group deduplication pass (exact + conservative probable, NEVER auto-merged)
        val deduped = applyCrossGroupDuplicateFlags(combinedCandidates, existingCandidates)

        if (fileStatuses.any { it.status == FileIntakeStatus.UNSUPPORTED }) {
            warnings.add("One or more unsupported files were skipped — see per-file status below.")
        }
        if (fileStatuses.any { it.status == FileIntakeStatus.DUPLICATE_FILE }) {
            warnings.add("Previously uploaded file(s) were detected by SHA-256 and skipped.")
        }
        if (deduped.any { it.rawContactPhone.isNotBlank() }) {
            warnings.add("Personal phone numbers detected — isolated to Admin-only storage and masked on publication.")
        }
        if (deduped.any { it.historicalStatus == HistoricalDataStatus.HISTORICAL }) {
            warnings.add("Historical messages remain marked HISTORICAL & UNVERIFIED until admin confirms current availability and permission.")
        }

        val report = buildBatchReport(
            batchId = batchId,
            candidates = deduped,
            fileStatuses = fileStatuses,
            messagesParsed = totalMessagesParsed,
            systemOrInvalidMessages = totalSystemInvalid,
            createdAtMs = nowMs,
            warnings = warnings
        )

        return MultiGroupParseResult(
            batchId = batchId,
            candidates = deduped,
            report = report,
            acceptedFileHashes = acceptedHashes
        )
    }

    private data class ZipParseOutcome(
        val candidates: List<WhatsAppImportCandidateEntity> = emptyList(),
        val messagesParsed: Int = 0,
        val systemOrInvalidCount: Int = 0,
        val mediaCount: Int = 0,
        val errorMessage: String? = null
    )

    private fun parseZipBytes(
        zipBytes: ByteArray,
        fileName: String,
        groupLabel: String,
        batchId: String,
        fileHashShort: String,
        importedByUserId: String,
        importedByName: String,
        defaultCity: String,
        attachmentOutputDir: File?,
        existingProperties: List<PropertyEntity>,
        existingFlatmates: List<FlatmateListingEntity>,
        existingCandidates: List<WhatsAppImportCandidateEntity>,
        nowMs: Long
    ): ZipParseOutcome {
        return try {
            val chatEntries = mutableListOf<Pair<String, String>>()
            val csvEntries = mutableListOf<Pair<String, String>>()
            val mediaMap = linkedMapOf<String, String>()
            val canonicalDir = attachmentOutputDir?.let {
                if (!it.exists()) it.mkdirs()
                it.canonicalPath + File.separator
            }

            ZipInputStream(ByteArrayInputStream(zipBytes)).use { zip ->
                var entry = zip.nextEntry
                var entryCount = 0
                while (entry != null && entryCount < 2000) {
                    entryCount++
                    val rawName = entry.name.orEmpty()
                    if (!entry.isDirectory && !rawName.contains("__MACOSX")) {
                        val safeName = File(rawName).name
                        val lower = safeName.lowercase(Locale.ROOT)
                        when {
                            lower.endsWith(".txt") -> {
                                val bytes = readEntryBounded(zip, MAX_ZIP_ENTRY_BYTES)
                                if (bytes.isNotEmpty() && bytes.take(512).none { it == 0.toByte() }) {
                                    chatEntries.add(safeName to bytes.toString(Charsets.UTF_8))
                                }
                            }
                            lower.endsWith(".csv") -> {
                                val bytes = readEntryBounded(zip, MAX_ZIP_ENTRY_BYTES)
                                if (bytes.isNotEmpty() && bytes.take(512).none { it == 0.toByte() }) {
                                    csvEntries.add(safeName to bytes.toString(Charsets.UTF_8))
                                }
                            }
                            lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
                                lower.endsWith(".png") || lower.endsWith(".webp") ||
                                lower.endsWith(".pdf") || lower.endsWith(".mp4") -> {
                                if (attachmentOutputDir != null && canonicalDir != null) {
                                    val dest = File(attachmentOutputDir, "${fileHashShort}_${safeName}")
                                    if (dest.canonicalPath.startsWith(canonicalDir)) {
                                        val bytes = readEntryBounded(zip, MAX_ZIP_ENTRY_BYTES)
                                        FileOutputStream(dest).use { out -> out.write(bytes) }
                                        mediaMap[safeName] = "private-file://${dest.name}"
                                    } else {
                                        mediaMap[safeName] = "private-ref://$safeName"
                                    }
                                } else {
                                    mediaMap[safeName] = "private-ref://$safeName"
                                }
                            }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }

            if (chatEntries.isEmpty() && csvEntries.isEmpty()) {
                return ZipParseOutcome(
                    mediaCount = mediaMap.size,
                    errorMessage = "ZIP archive contains no readable WhatsApp .txt or .csv chat export."
                )
            }

            val allCandidates = mutableListOf<WhatsAppImportCandidateEntity>()
            var parsedTotal = 0
            var invalidTotal = 0

            for ((txtName, txtContent) in chatEntries) {
                val subGroup = if (txtName.equals("_chat.txt", true)) groupLabel
                else "$groupLabel • ${txtName.removeSuffix(".txt")}".take(100)
                val out = parseWhatsAppChatText(
                    rawText = txtContent,
                    fileName = "$fileName/$txtName",
                    groupLabel = subGroup,
                    batchId = batchId,
                    fileHashShort = fileHashShort,
                    importedByUserId = importedByUserId,
                    importedByName = importedByName,
                    defaultCity = defaultCity,
                    mediaMap = mediaMap,
                    existingProperties = existingProperties,
                    existingFlatmates = existingFlatmates,
                    existingCandidates = existingCandidates + allCandidates,
                    nowMs = nowMs
                )
                allCandidates.addAll(out.candidates)
                parsedTotal += out.messagesParsed
                invalidTotal += out.systemOrInvalidCount
            }

            for ((csvName, csvContent) in csvEntries) {
                val preview = WhatsAppCandidateCsvEngine.parseAndPreviewCsv(
                    csvText = csvContent,
                    fileName = "$fileName/$csvName",
                    importedByUserId = importedByUserId,
                    importedByName = importedByName,
                    defaultCity = defaultCity,
                    existingProperties = existingProperties,
                    existingFlatmates = existingFlatmates,
                    existingCandidates = existingCandidates + allCandidates,
                    nowMs = nowMs
                )
                val enriched = preview.candidates.map { c ->
                    enrichMetadataTags(
                        candidate = c.copy(
                            batchId = batchId,
                            sourceGroupName = c.sourceGroupName.ifBlank { groupLabel }
                        ),
                        fileHashShort = fileHashShort,
                        mediaRefs = emptyList()
                    )
                }
                allCandidates.addAll(enriched)
                parsedTotal += preview.totalRowsParsed
                invalidTotal += preview.invalidRows.count { it.skipped }
            }

            ZipParseOutcome(
                candidates = allCandidates,
                messagesParsed = parsedTotal,
                systemOrInvalidCount = invalidTotal,
                mediaCount = mediaMap.size
            )
        } catch (e: Exception) {
            ZipParseOutcome(
                errorMessage = "Corrupted or unreadable ZIP archive: ${e.localizedMessage ?: "invalid zip structure"}"
            )
        }
    }

    private fun readEntryBounded(zip: ZipInputStream, maxBytes: Long): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0L
        while (true) {
            val n = zip.read(buf)
            if (n <= 0) break
            total += n
            if (total > maxBytes) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private data class TxtParseOutcome(
        val candidates: List<WhatsAppImportCandidateEntity>,
        val messagesParsed: Int,
        val systemOrInvalidCount: Int,
        val mediaRefsCount: Int
    )

    private fun parseWhatsAppChatText(
        rawText: String,
        fileName: String,
        groupLabel: String,
        batchId: String,
        fileHashShort: String,
        importedByUserId: String,
        importedByName: String,
        defaultCity: String,
        mediaMap: Map<String, String>,
        existingProperties: List<PropertyEntity>,
        existingFlatmates: List<FlatmateListingEntity>,
        existingCandidates: List<WhatsAppImportCandidateEntity>,
        nowMs: Long
    ): TxtParseOutcome {
        val normalized = rawText.removePrefix("\uFEFF").replace("\r\n", "\n").replace("\r", "\n")
        val lines = normalized.split("\n")

        data class RawMsg(
            val rowNum: Int,
            val dateLabel: String,
            val timestampMs: Long,
            val sender: String,
            val body: StringBuilder
        )

        val messages = mutableListOf<RawMsg>()
        var systemOrInvalid = 0

        for ((idx, rawLine) in lines.withIndex()) {
            val line = rawLine.trimEnd()
            val match = WA_HEADER_REGEX.matchEntire(line)
            if (match != null) {
                val dateStr = match.groupValues[1].ifBlank { match.groupValues[3] }
                val timeStr = match.groupValues[2].ifBlank { match.groupValues[4] }
                    .replace('\u202F', ' ')
                    .replace('\u00A0', ' ')
                val sender = match.groupValues[5].trim()
                val body = match.groupValues[6].trim()
                val lowerBody = body.lowercase(Locale.ROOT)
                val isSystemOrEmpty = body.isBlank() ||
                    MEDIA_ONLY_REGEX.matches(body) ||
                    SYSTEM_OR_DELETED_PATTERNS.any { lowerBody == it || lowerBody.contains("end-to-end encrypted") || lowerBody.contains("this message was deleted") || lowerBody.contains("you deleted this message") }
                if (isSystemOrEmpty) {
                    systemOrInvalid++
                    continue
                }
                val ts = ImportParserAndValidator.parseWhatsAppDateTimeMillis(dateStr, timeStr)
                messages.add(
                    RawMsg(
                        rowNum = idx + 1,
                        dateLabel = "$dateStr $timeStr".trim(),
                        timestampMs = ts,
                        sender = sender,
                        body = StringBuilder(body)
                    )
                )
            } else if (WA_SYSTEM_LINE_REGEX.containsMatchIn(line)) {
                systemOrInvalid++
            } else if (messages.isNotEmpty()) {
                val trimmed = line.trim()
                if (trimmed.isNotEmpty()) {
                    messages.last().body.append('\n').append(line)
                }
            } else if (line.isNotBlank()) {
                systemOrInvalid++
            }
        }

        val cappedMessages = messages.take(MAX_MESSAGES_PER_FILE)
        val built = mutableListOf<WhatsAppImportCandidateEntity>()
        val assignedIds = mutableSetOf<String>()
        var totalMediaRefs = 0

        for ((msgIdx, msg) in cappedMessages.withIndex()) {
            val rawBody = msg.body.toString().trim()
            val cleanedForSignal = rawBody.replace(MEDIA_INLINE_REGEX, " ").trim()
            if (cleanedForSignal.length < 4) {
                systemOrInvalid++
                continue
            }

            val mediaRefs = ATTACHED_MEDIA_REGEX.findAll(rawBody).mapNotNull { m ->
                val fname = (m.groupValues[1].ifBlank { m.groupValues[2] }).trim()
                mediaMap.entries.firstOrNull { (k, _) ->
                    k.equals(fname, ignoreCase = true) || k.endsWith(fname, ignoreCase = true)
                }?.value ?: "private-ref://$fname"
            }.distinct().toList()
            totalMediaRefs += mediaRefs.size

            val (msgClass, confidence) = WhatsAppCandidateCsvEngine.classifyCandidateMessage(cleanedForSignal)
            val phones = INDIAN_MOBILE_REGEX.findAll(cleanedForSignal)
                .map { it.groupValues[1].filter(Char::isDigit).takeLast(10) }
                .distinct()
                .toList()
            val rawPhone = phones.joinToString(", ")
            val maskedPhone = phones.joinToString(", ") { "+91 ${it.take(5)} •••••" }

            val locality = extractLocalitySafe(cleanedForSignal)
            val city = inferCitySafe("$groupLabel $locality $cleanedForSignal", defaultCity)
            val category = inferCategorySafe(cleanedForSignal, msgClass)
            val bhk = inferBhkSafe(cleanedForSignal)
            val rent = extractInrAmount(
                text = cleanedForSignal,
                labels = listOf("rent", "kiraya", "kiraye", "किराया", "किराये", "budget", "tariff", "/mo", "monthly"),
                opposingLabels = listOf("deposit", "security", "jama", "जमा", "डिपॉजिट")
            )
            val deposit = extractInrAmount(
                text = cleanedForSignal,
                labels = listOf("deposit", "security", "jama", "जमा", "डिपॉजिट"),
                opposingLabels = listOf("rent", "kiraya", "kiraye", "किराया", "किराये", "budget", "tariff")
            )
            val area = Regex("""(\d{3,5})\s*(?:sq\.?\s*ft|sqft|sft)""", RegexOption.IGNORE_CASE)
                .find(cleanedForSignal)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            val furnishing = when {
                cleanedForSignal.contains("fully furnished", true) || cleanedForSignal.contains("full furnished", true) -> FurnishingStatus.FULLY_FURNISHED
                cleanedForSignal.contains("semi furnished", true) || cleanedForSignal.contains("semi-furnished", true) -> FurnishingStatus.SEMI_FURNISHED
                cleanedForSignal.contains("unfurnished", true) -> FurnishingStatus.UNFURNISHED
                else -> FurnishingStatus.NOT_STATED
            }
            val brokerage = when {
                cleanedForSignal.contains("zero brok", true) || cleanedForSignal.contains("no brok", true) || cleanedForSignal.contains("direct owner", true) -> "Zero Brokerage"
                cleanedForSignal.contains("1 month", true) || cleanedForSignal.contains("one month", true) -> "1 Month Rent"
                cleanedForSignal.contains("15 days", true) || cleanedForSignal.contains("half month", true) -> "Half Month"
                else -> ""
            }
            val availability = if (cleanedForSignal.contains("immediate", true) || cleanedForSignal.contains("ready to move", true)) "Immediate" else ""
            val title = buildTitle(msgClass, bhk, category, locality, city)
            val msgHash = WhatsAppCandidateCsvEngine.computeStableMessageHash(cleanedForSignal)
            var stableId = WhatsAppCandidateCsvEngine.computeDeterministicCandidateId(msgHash, msg.dateLabel, msg.sender, groupLabel)
            if (!assignedIds.add(stableId)) {
                stableId = WhatsAppCandidateCsvEngine.computeDeterministicCandidateId("$msgHash|row=${msg.rowNum}", msg.dateLabel, msg.sender, groupLabel)
                assignedIds.add(stableId)
            }

            // Historical by default unless explicitly confirmed later by admin
            val historicalStatus = HistoricalDataStatus.HISTORICAL
            val sourceRef = "$fileName • Line ${msg.rowNum} • $groupLabel" +
                if (msg.sender.isNotBlank()) " • ${msg.sender}" else ""

            var candidate = WhatsAppImportCandidateEntity(
                id = stableId,
                batchId = batchId,
                sourceFileName = fileName,
                sourceRowNumber = msgIdx + 1,
                sourceReference = sourceRef.take(200),
                sourceGroupName = groupLabel,
                senderName = msg.sender.take(100),
                originalMessageDate = msg.dateLabel,
                originalMessageTimestampMs = msg.timestampMs,
                rawMessageText = rawBody.take(7900),
                rawContactPhone = rawPhone,
                maskedContactHint = maskedPhone,
                messageClass = msgClass,
                classificationConfidence = confidence,
                extractedTitle = title,
                category = category,
                bhkType = bhk,
                city = city,
                locality = locality,
                monthlyRentInr = rent,
                securityDepositInr = deposit,
                carpetAreaSqFt = area,
                furnishingStatus = furnishing,
                brokerageTerms = brokerage,
                availabilityDate = availability,
                historicalStatus = historicalStatus,
                reviewStatus = CandidateReviewStatus.NEEDS_CONFIRMATION,
                messageHash = msgHash,
                importedByUserId = importedByUserId,
                importedByName = importedByName,
                auditTrail = "${IndiaFormatting.formatIstDateTime(nowMs)}: Parsed from $sourceRef (${msgClass.label}). Marked HISTORICAL & UNVERIFIED; never auto-published.",
                createdAt = nowMs,
                updatedAt = nowMs
            )

            // Flag ambiguous candidates conservatively without fabricating values
            val missing = computeMissingFields(candidate)
            val isAmbiguous = (msgClass != WhatsAppCandidateClass.OTHER_IRRELEVANT && confidence < 80) ||
                (msgClass in listOf(
                    WhatsAppCandidateClass.AVAILABLE_PROPERTIES,
                    WhatsAppCandidateClass.PG_AND_HOSTEL,
                    WhatsAppCandidateClass.FLATMATE_VACANCIES
                ) && (locality.isBlank() || rent <= 0L))
            if (isAmbiguous) {
                candidate = candidate.copy(
                    auditTrail = "${candidate.auditTrail} [AMBIGUOUS: ${missing.ifEmpty { listOf("low confidence $confidence%") }.joinToString(", ")}]"
                )
            }

            candidate = enrichMetadataTags(candidate, fileHashShort, mediaRefs)
            built.add(candidate)
        }

        return TxtParseOutcome(
            candidates = built,
            messagesParsed = built.size + systemOrInvalid,
            systemOrInvalidCount = systemOrInvalid,
            mediaRefsCount = totalMediaRefs
        )
    }

    /**
     * Cross-group deduplication pass across ALL uploaded files AND existing candidates.
     * Exact matches are marked [DUP_KIND:EXACT]; uncertain probable matches are marked
     * [DUP_KIND:PROBABLE] and kept separate for admin Merge / Separate decisions.
     */
    fun applyCrossGroupDuplicateFlags(
        newCandidates: List<WhatsAppImportCandidateEntity>,
        existingCandidates: List<WhatsAppImportCandidateEntity>
    ): List<WhatsAppImportCandidateEntity> {
        val seenByHash = LinkedHashMap<String, WhatsAppImportCandidateEntity>()
        existingCandidates.forEach { cand ->
            val key = cand.messageHash.ifBlank { WhatsAppCandidateCsvEngine.computeStableMessageHash(cand.rawMessageText) }
            if (!seenByHash.containsKey(key)) seenByHash[key] = cand
        }

        val pool = existingCandidates.toMutableList()
        val result = mutableListOf<WhatsAppImportCandidateEntity>()

        for (cand in newCandidates) {
            val candSig = SharedDuplicateChecker.signatureOf(cand)
            var certainMatch: Pair<WhatsAppImportCandidateEntity, DuplicateAssessment>? = null
            var probableMatch: Pair<WhatsAppImportCandidateEntity, DuplicateAssessment>? = null

            for (other in pool) {
                if (other.id == cand.id) continue
                val res = SharedDuplicateChecker.classifyPair(
                    SharedDuplicateChecker.signatureOf(other),
                    candSig
                )
                when (res.kind) {
                    DuplicateMatchKind.CERTAIN_CODE, DuplicateMatchKind.CERTAIN_HASH -> {
                        certainMatch = other to res
                        break
                    }
                    DuplicateMatchKind.PROBABLE -> {
                        if (probableMatch == null || res.score > probableMatch.second.score) {
                            probableMatch = other to res
                        }
                    }
                    DuplicateMatchKind.NONE -> Unit
                }
            }

            when {
                certainMatch != null -> {
                    val (matched, assessment) = certainMatch
                    val flagged = cand.copy(
                        reviewStatus = CandidateReviewStatus.DUPLICATE,
                        duplicateScore = assessment.score,
                        duplicateCandidateId = matched.id,
                        duplicateReason = "${assessment.reason} ('${matched.sourceGroupName}' • ${matched.sourceFileName} #${matched.sourceRowNumber})",
                        auditTrail = LeadIntelligenceEngine.upsertAuditTag(
                            cand.auditTrail,
                            "[DUP_KIND:",
                            "EXACT"
                        )
                    )
                    result.add(flagged)
                    pool.add(flagged)
                }
                probableMatch != null -> {
                    val (matched, assessment) = probableMatch
                    val flagged = cand.copy(
                        reviewStatus = if (cand.reviewStatus == CandidateReviewStatus.PENDING) {
                            CandidateReviewStatus.NEEDS_CONFIRMATION
                        } else cand.reviewStatus,
                        duplicateScore = assessment.score,
                        duplicateCandidateId = matched.id,
                        duplicateReason = "${assessment.reason} ('${matched.sourceGroupName}' • ${matched.sourceFileName} #${matched.sourceRowNumber})",
                        auditTrail = LeadIntelligenceEngine.upsertAuditTag(
                            cand.auditTrail,
                            "[DUP_KIND:",
                            "PROBABLE"
                        )
                    )
                    result.add(flagged)
                    pool.add(flagged)
                }
                else -> {
                    result.add(cand)
                    pool.add(cand)
                }
            }
        }
        return result
    }

    /**
     * Merges a duplicate candidate into the chosen survivor record, keeping source refs &
     * filling only blank/0 fields (never fabricating missing values).
     */
    fun mergeCandidateIntoTarget(
        target: WhatsAppImportCandidateEntity,
        duplicate: WhatsAppImportCandidateEntity,
        actorName: String,
        timestampLabel: String
    ): WhatsAppImportCandidateEntity {
        val dupRef = "${duplicate.sourceGroupName} (${duplicate.sourceFileName} • #${duplicate.sourceRowNumber})"
        val existingMedia = extractMetaTag(target.auditTrail, "[MEDIA:")
        val dupMedia = extractMetaTag(duplicate.auditTrail, "[MEDIA:")
        val mergedMedia = listOf(existingMedia, dupMedia)
            .flatMap { it.split("|") }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString("|")

        var merged = target.copy(
            monthlyRentInr = if (target.monthlyRentInr > 0L) target.monthlyRentInr else duplicate.monthlyRentInr,
            securityDepositInr = if (target.securityDepositInr > 0L) target.securityDepositInr else duplicate.securityDepositInr,
            carpetAreaSqFt = if (target.carpetAreaSqFt > 0) target.carpetAreaSqFt else duplicate.carpetAreaSqFt,
            bhkType = if (target.bhkType != BhkType.NOT_APPLICABLE) target.bhkType else duplicate.bhkType,
            locality = target.locality.ifBlank { duplicate.locality },
            city = target.city.ifBlank { duplicate.city },
            availabilityDate = target.availabilityDate.ifBlank { duplicate.availabilityDate },
            brokerageTerms = target.brokerageTerms.ifBlank { duplicate.brokerageTerms },
            amenitiesCsv = target.amenitiesCsv.ifBlank { duplicate.amenitiesCsv },
            rawContactPhone = target.rawContactPhone.ifBlank { duplicate.rawContactPhone },
            maskedContactHint = target.maskedContactHint.ifBlank { duplicate.maskedContactHint },
            auditTrail = "${target.auditTrail}\n$timestampLabel: Merged source $dupRef by $actorName".takeLast(3800)
        )
        if (mergedMedia.isNotBlank()) {
            merged = merged.copy(auditTrail = LeadIntelligenceEngine.upsertAuditTag(merged.auditTrail, "[MEDIA:", mergedMedia))
        }
        return merged
    }

    /**
     * Marks a flagged duplicate as separate so the admin can review & process it independently.
     */
    fun separateDuplicateCandidate(
        candidate: WhatsAppImportCandidateEntity,
        actorName: String,
        timestampLabel: String
    ): WhatsAppImportCandidateEntity {
        val cleanedTrail = candidate.auditTrail
            .replace(Regex("""\[DUP_KIND:[^\]]*\]"""), "")
            .trim()
        return candidate.copy(
            reviewStatus = CandidateReviewStatus.NEEDS_CONFIRMATION,
            duplicateScore = 0,
            duplicateCandidateId = "",
            duplicatePropertyId = "",
            duplicateReason = "",
            auditTrail = "$cleanedTrail\n$timestampLabel: Marked separate from duplicate by $actorName".takeLast(3800)
        )
    }

    fun filterByReviewQueue(
        candidates: List<WhatsAppImportCandidateEntity>,
        queue: WhatsAppReviewQueue
    ): List<WhatsAppImportCandidateEntity> = when (queue) {
        WhatsAppReviewQueue.ALL -> candidates
        WhatsAppReviewQueue.AVAILABLE_PROPERTIES -> candidates.filter { it.messageClass == WhatsAppCandidateClass.AVAILABLE_PROPERTIES }
        WhatsAppReviewQueue.PG_HOSTEL -> candidates.filter { it.messageClass == WhatsAppCandidateClass.PG_AND_HOSTEL }
        WhatsAppReviewQueue.FLATMATE_VACANCIES -> candidates.filter { it.messageClass == WhatsAppCandidateClass.FLATMATE_VACANCIES }
        WhatsAppReviewQueue.TENANT_REQUIREMENTS -> candidates.filter { it.messageClass == WhatsAppCandidateClass.TENANT_REQUIREMENTS }
        WhatsAppReviewQueue.FLATMATE_SEEKERS -> candidates.filter { it.messageClass == WhatsAppCandidateClass.LOOKING_FOR_FLATMATES }
        WhatsAppReviewQueue.AMBIGUOUS -> candidates.filter { WhatsAppCandidateCsvEngine.isAmbiguousCandidate(it) }
        WhatsAppReviewQueue.DUPLICATES -> candidates.filter { it.reviewStatus == CandidateReviewStatus.DUPLICATE }
        WhatsAppReviewQueue.MISSING_INFO -> candidates.filter { computeMissingFields(it).isNotEmpty() && it.messageClass != WhatsAppCandidateClass.OTHER_IRRELEVANT }
        WhatsAppReviewQueue.PERMISSION_PENDING -> candidates.filter { !it.permissionConfirmed && it.messageClass != WhatsAppCandidateClass.OTHER_IRRELEVANT && it.reviewStatus != CandidateReviewStatus.REJECTED }
        WhatsAppReviewQueue.HISTORICAL_UNVERIFIED -> candidates.filter { it.historicalStatus == HistoricalDataStatus.HISTORICAL || !it.availabilityConfirmed }
        WhatsAppReviewQueue.REJECTED -> candidates.filter { it.reviewStatus == CandidateReviewStatus.REJECTED }
    }

    fun buildBatchReport(
        batchId: String,
        candidates: List<WhatsAppImportCandidateEntity>,
        fileStatuses: List<MultiGroupFileStatus> = emptyList(),
        messagesParsed: Int = candidates.size,
        systemOrInvalidMessages: Int = 0,
        createdAtMs: Long = System.currentTimeMillis(),
        warnings: List<String> = emptyList(),
        stagedLocally: Int = 0,
        syncedToCloud: Int = 0,
        failedRecords: Int = 0
    ): MultiGroupBatchReport {
        val exactDups = candidates.count {
            it.reviewStatus == CandidateReviewStatus.DUPLICATE &&
                extractMetaTag(it.auditTrail, "[DUP_KIND:") == "EXACT"
        }
        val probableDups = candidates.count {
            extractMetaTag(it.auditTrail, "[DUP_KIND:") == "PROBABLE" ||
                (it.reviewStatus == CandidateReviewStatus.DUPLICATE &&
                    extractMetaTag(it.auditTrail, "[DUP_KIND:") != "EXACT")
        }
        val unique = candidates.count {
            it.reviewStatus != CandidateReviewStatus.DUPLICATE &&
                extractMetaTag(it.auditTrail, "[DUP_KIND:") != "PROBABLE"
        }
        val nonIrrelActive = candidates.filter {
            it.messageClass != WhatsAppCandidateClass.OTHER_IRRELEVANT &&
                it.reviewStatus != CandidateReviewStatus.REJECTED
        }
        return MultiGroupBatchReport(
            batchId = batchId,
            createdAtMs = createdAtMs,
            filesReceived = fileStatuses.size,
            acceptedFiles = fileStatuses.count { it.status == FileIntakeStatus.ACCEPTED },
            duplicateFilesSkipped = fileStatuses.count { it.status == FileIntakeStatus.DUPLICATE_FILE },
            unsupportedFilesRejected = fileStatuses.count { it.status == FileIntakeStatus.UNSUPPORTED },
            corruptedFiles = fileStatuses.count { it.status == FileIntakeStatus.CORRUPTED_OR_EMPTY },
            fileStatuses = fileStatuses,
            messagesParsed = messagesParsed,
            systemOrInvalidMessages = systemOrInvalidMessages,
            exactDuplicates = exactDups,
            probableDuplicates = probableDups,
            uniqueCandidates = unique,
            propertyCandidates = candidates.count { it.messageClass == WhatsAppCandidateClass.AVAILABLE_PROPERTIES },
            pgHostelCandidates = candidates.count { it.messageClass == WhatsAppCandidateClass.PG_AND_HOSTEL },
            flatmateVacancies = candidates.count { it.messageClass == WhatsAppCandidateClass.FLATMATE_VACANCIES },
            tenantRequirements = candidates.count { it.messageClass == WhatsAppCandidateClass.TENANT_REQUIREMENTS },
            flatmateSeekers = candidates.count { it.messageClass == WhatsAppCandidateClass.LOOKING_FOR_FLATMATES },
            irrelevantMessages = candidates.count { it.messageClass == WhatsAppCandidateClass.OTHER_IRRELEVANT },
            ambiguousMessages = candidates.count { WhatsAppCandidateCsvEngine.isAmbiguousCandidate(it) },
            missingFieldsCount = nonIrrelActive.count { computeMissingFields(it).isNotEmpty() },
            permissionPendingCount = nonIrrelActive.count { !it.permissionConfirmed },
            historicalCount = candidates.count { it.historicalStatus == HistoricalDataStatus.HISTORICAL },
            approvedCount = candidates.count {
                it.availabilityConfirmed && it.detailsConfirmed && it.permissionConfirmed &&
                    it.reviewStatus != CandidateReviewStatus.REJECTED
            },
            publishedCount = candidates.count {
                it.reviewStatus == CandidateReviewStatus.VERIFIED && it.convertedPropertyId.isNotBlank()
            },
            failedRecords = failedRecords,
            stagedLocally = stagedLocally,
            syncedToCloud = syncedToCloud,
            warnings = warnings
        )
    }

    fun extractGenderPreference(raw: String): String {
        val lower = raw.lowercase(Locale.ROOT)
        return when {
            listOf("female only", "girls only", "ladies only", "girls pg", "ladies pg", "female flatmate", "female roommate", "for girls", "for females").any { it in lower } ->
                "Girls / Female Only"
            listOf("male only", "boys only", "gents only", "boys pg", "gents pg", "male flatmate", "male roommate", "for boys", "for males").any { it in lower } ->
                "Boys / Male Only"
            "family only" in lower || "only family" in lower || "for family" in lower -> "Family"
            "bachelor" in lower -> "Bachelors"
            "co-ed" in lower || "coed" in lower || "unisex" in lower -> "Co-ed / Any"
            else -> ""
        }
    }

    fun extractRoomOccupancy(raw: String): String {
        val lower = raw.lowercase(Locale.ROOT)
        return when {
            "triple sharing" in lower || "3 sharing" in lower -> "Triple Sharing"
            "double sharing" in lower || "twin sharing" in lower || "2 sharing" in lower -> "Double / Twin Sharing"
            "single occupancy" in lower || "single room" in lower || "private room" in lower -> "Single / Private"
            "shared room" in lower -> "Shared Room"
            else -> ""
        }
    }

    fun extractPgHostelType(raw: String): String {
        val lower = raw.lowercase(Locale.ROOT)
        return when {
            "girls pg" in lower || "ladies pg" in lower -> "Girls PG"
            "boys pg" in lower || "gents pg" in lower -> "Boys PG"
            "co-living" in lower || "coliving" in lower -> "Co-Living"
            "hostel" in lower -> "Hostel"
            "paying guest" in lower || " pg" in lower || "pg " in lower -> "Paying Guest (PG)"
            else -> ""
        }
    }

    fun computeMissingFields(c: WhatsAppImportCandidateEntity): List<String> {
        if (c.messageClass == WhatsAppCandidateClass.OTHER_IRRELEVANT) return emptyList()
        return buildList {
            if (c.city.isBlank()) add("City")
            if (c.locality.isBlank()) add("Locality")
            if (c.monthlyRentInr <= 0L) add("Rent")
            if (c.messageClass == WhatsAppCandidateClass.AVAILABLE_PROPERTIES &&
                c.category == PropertyCategory.RESIDENTIAL_FLAT &&
                c.bhkType == BhkType.NOT_APPLICABLE
            ) add("BHK")
            if (c.messageClass in listOf(
                    WhatsAppCandidateClass.AVAILABLE_PROPERTIES,
                    WhatsAppCandidateClass.PG_AND_HOSTEL,
                    WhatsAppCandidateClass.FLATMATE_VACANCIES
                )
            ) {
                if (c.securityDepositInr <= 0L) add("Deposit")
                if (c.availabilityDate.isBlank()) add("Availability Date")
            }
        }
    }

    fun extractMetaTag(auditTrail: String, prefix: String): String =
        LeadIntelligenceEngine.extractTag(auditTrail, prefix).orEmpty()

    private fun enrichMetadataTags(
        candidate: WhatsAppImportCandidateEntity,
        fileHashShort: String,
        mediaRefs: List<String>
    ): WhatsAppImportCandidateEntity {
        var trail = candidate.auditTrail
        trail = LeadIntelligenceEngine.upsertAuditTag(trail, "[FILE_HASH:", fileHashShort)
        val gender = extractGenderPreference(candidate.rawMessageText)
        if (gender.isNotBlank()) trail = LeadIntelligenceEngine.upsertAuditTag(trail, "[GENDER:", gender)
        val occ = extractRoomOccupancy(candidate.rawMessageText)
        if (occ.isNotBlank()) trail = LeadIntelligenceEngine.upsertAuditTag(trail, "[OCC:", occ)
        val pgType = extractPgHostelType(candidate.rawMessageText)
        if (pgType.isNotBlank()) trail = LeadIntelligenceEngine.upsertAuditTag(trail, "[PG_TYPE:", pgType)
        if (mediaRefs.isNotEmpty()) trail = LeadIntelligenceEngine.upsertAuditTag(trail, "[MEDIA:", mediaRefs.joinToString("|"))
        val missing = computeMissingFields(candidate)
        if (missing.isNotEmpty()) trail = LeadIntelligenceEngine.upsertAuditTag(trail, "[MISSING:", missing.joinToString(", "))
        return candidate.copy(auditTrail = trail.takeLast(3800))
    }

    private fun extractLocalitySafe(text: String): String {
        val known = listOf(
            "Indiranagar", "HSR Layout", "Koramangala", "Whitefield", "BTM Layout", "Bellandur",
            "Marathahalli", "Jayanagar", "JP Nagar", "Sarjapur", "Electronic City", "Hebbal",
            "Andheri West", "Andheri East", "Andheri", "Bandra West", "Bandra East", "Bandra",
            "Powai", "Lower Parel", "Malad", "Thane West", "Goregaon", "Kandivali", "Borivali",
            "Chembur", "Worli", "Dadar", "BKC", "Juhu", "Santacruz", "Vile Parle", "Versova",
            "Kharadi", "Baner", "Viman Nagar", "Hinjewadi", "Kothrud", "Wakad", "Koregaon Park",
            "Gachibowli", "Madhapur", "Kondapur", "Jubilee Hills", "Banjara Hills", "Hitech City",
            "Saket", "Hauz Khas", "Lajpat Nagar", "Dwarka", "Cyber City", "Sector 56", "Sector 62", "Noida"
        )
        return known.firstOrNull { text.contains(it, ignoreCase = true) }.orEmpty()
    }

    private fun inferCitySafe(text: String, defaultCity: String): String {
        val lower = text.lowercase(Locale.ROOT)
        return when {
            listOf("bengaluru", "bangalore", "indiranagar", "hsr", "koramangala", "whitefield", "bellandur", "marathahalli", "jayanagar").any { it in lower } -> "Bengaluru"
            listOf("mumbai", "andheri", "bandra", "powai", "juhu", "santacruz", "vile parle", "malad", "bkc", "worli", "dadar", "goregaon").any { it in lower } -> "Mumbai"
            listOf("pune", "kharadi", "baner", "viman nagar", "hinjewadi", "kothrud", "wakad", "koregaon park").any { it in lower } -> "Pune"
            listOf("hyderabad", "gachibowli", "madhapur", "kondapur", "jubilee hills", "banjara hills", "hitech city").any { it in lower } -> "Hyderabad"
            listOf("delhi", "saket", "hauz khas", "lajpat nagar", "dwarka").any { it in lower } -> "New Delhi"
            listOf("gurugram", "gurgaon", "cyber city", "sector 56").any { it in lower } -> "Gurugram"
            listOf("noida", "sector 62").any { it in lower } -> "Noida"
            else -> defaultCity.ifBlank { "Bengaluru" }
        }
    }

    private fun inferCategorySafe(text: String, msgClass: WhatsAppCandidateClass): PropertyCategory {
        val lower = text.lowercase(Locale.ROOT)
        return when (msgClass) {
            WhatsAppCandidateClass.PG_AND_HOSTEL ->
                if ("hostel" in lower) PropertyCategory.HOSTEL else PropertyCategory.PG_COLIVING
            WhatsAppCandidateClass.FLATMATE_VACANCIES, WhatsAppCandidateClass.LOOKING_FOR_FLATMATES ->
                PropertyCategory.SHARED_ROOM
            else -> when {
                "independent house" in lower || "villa" in lower -> PropertyCategory.INDEPENDENT_HOUSE
                "studio" in lower -> PropertyCategory.STUDIO_APARTMENT
                "office" in lower -> PropertyCategory.OFFICE_SPACE
                "shop" in lower || "showroom" in lower -> PropertyCategory.RETAIL_SHOP
                else -> PropertyCategory.RESIDENTIAL_FLAT
            }
        }
    }

    private fun inferBhkSafe(text: String): BhkType {
        val lower = text.lowercase(Locale.ROOT)
        return when {
            Regex("""\b[4-9]\s*bhk\b""").containsMatchIn(lower) -> BhkType.BHK_4_PLUS
            Regex("""\b3\s*bhk\b""").containsMatchIn(lower) -> BhkType.BHK_3
            Regex("""\b2\s*bhk\b""").containsMatchIn(lower) -> BhkType.BHK_2
            Regex("""\b1\s*bhk\b""").containsMatchIn(lower) -> BhkType.BHK_1
            Regex("""\b1\s*rk\b|\bstudio\b""").containsMatchIn(lower) -> BhkType.RK_1
            else -> BhkType.NOT_APPLICABLE
        }
    }

    private fun extractInrAmount(
        text: String,
        labels: List<String>,
        opposingLabels: List<String> = emptyList()
    ): Long {
        val lower = text.lowercase(Locale.ROOT)
        // Single left-to-right regex so "42k, deposit 1.5 lakh" always picks 42k first.
        val amountRegex = Regex("""(\d+(?:\.\d+)?)\s*(lakh|lac|lacs|k)\b|\b(\d[\d,]{3,7})\b""")
        for (label in labels) {
            var searchFrom = 0
            while (searchFrom < lower.length) {
                val idx = lower.indexOf(label, startIndex = searchFrom)
                if (idx < 0) break
                val afterLabel = idx + label.length
                var windowEnd = (afterLabel + 28).coerceAtMost(lower.length)
                for (opp in opposingLabels) {
                    val oppIdx = lower.indexOf(opp, startIndex = afterLabel)
                    if (oppIdx in afterLabel until windowEnd) {
                        windowEnd = oppIdx
                    }
                }
                val window = lower.substring(afterLabel, windowEnd)
                val match = amountRegex.find(window)
                if (match != null) {
                    val unitNum = match.groupValues[1]
                    val unit = match.groupValues[2]
                    if (unitNum.isNotBlank() && unit.isNotBlank()) {
                        val v = unitNum.toDoubleOrNull()
                        if (v != null && v > 0.0) {
                            return if (unit == "k") (v * 1_000.0).toLong() else (v * 100_000.0).toLong()
                        }
                    } else {
                        val plain = match.groupValues[3].replace(",", "").toLongOrNull()
                        if (plain != null && plain >= 1000L) return plain
                    }
                }
                searchFrom = afterLabel
            }
        }
        return 0L
    }

    private fun buildTitle(
        msgClass: WhatsAppCandidateClass,
        bhk: BhkType,
        category: PropertyCategory,
        locality: String,
        city: String
    ): String {
        val loc = locality.ifBlank { city }
        return when (msgClass) {
            WhatsAppCandidateClass.AVAILABLE_PROPERTIES ->
                "${if (bhk != BhkType.NOT_APPLICABLE) "${bhk.shortLabel} " else ""}${category.shortLabel} in $loc"
            WhatsAppCandidateClass.PG_AND_HOSTEL -> "${category.shortLabel} in $loc"
            WhatsAppCandidateClass.FLATMATE_VACANCIES -> "Vacant Room in $loc"
            WhatsAppCandidateClass.TENANT_REQUIREMENTS -> "Tenant Requirement in $loc"
            WhatsAppCandidateClass.LOOKING_FOR_FLATMATES -> "Flatmate Seeker in $loc"
            WhatsAppCandidateClass.OTHER_IRRELEVANT -> "WhatsApp Message ($city)"
        }
    }
}
