package com.example.data.model

import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.abs

data class WhatsAppInvalidCsvRow(
    val rowNumber: Int,
    val reason: String,
    val rawPreview: String,
    val skipped: Boolean = true
)

data class WhatsAppImportReport(
    val totalImported: Int = 0,
    val availableProperties: Int = 0,
    val tenantRequirements: Int = 0,
    val flatmateVacancies: Int = 0,
    val lookingForFlatmates: Int = 0,
    val flatmateTotal: Int = 0,
    val pgAndHostel: Int = 0,
    val otherIrrelevant: Int = 0,
    val duplicates: Int = 0,
    val rejected: Int = 0,
    val awaitingConfirmation: Int = 0,
    val verifiedAndPublished: Int = 0
)

data class WhatsAppCsvPreviewResult(
    val batchId: String,
    val fileName: String,
    val totalRowsParsed: Int,
    val candidates: List<WhatsAppImportCandidateEntity>,
    val classCounts: Map<WhatsAppCandidateClass, Int>,
    val duplicateCount: Int,
    val historicalCount: Int,
    val needsConfirmationCount: Int,
    val warnings: List<String> = emptyList(),
    val detectedColumns: Map<String, String> = emptyMap(),
    val validRowCount: Int = totalRowsParsed,
    val invalidRowCount: Int = 0,
    val invalidRows: List<WhatsAppInvalidCsvRow> = emptyList(),
    val alreadyImportedCount: Int = 0
)

object WhatsAppCandidateCsvEngine {

    private val INDIAN_MOBILE_REGEX = Regex("""(?<!\d)(?:\+?91[\s\-]?)?([6-9]\d{4}[\s\-]?\d{5})(?!\d)""")
    private val KNOWN_LOCALITIES = listOf(
        "Indiranagar", "HSR Layout", "Koramangala", "Whitefield", "BTM Layout", "Bellandur",
        "Marathahalli", "Jayanagar", "JP Nagar", "Sarjapur", "Electronic City", "Hebbal", "Yelahanka",
        "Vile Parle", "Juhu", "Santacruz", "Andheri West", "Andheri East", "Andheri",
        "Bandra West", "Bandra East", "Bandra", "Powai", "Lower Parel", "Malad", "Thane West",
        "Goregaon", "Kandivali", "Borivali", "Chembur", "Worli", "Dadar", "BKC",
        "Marol", "Chakala", "JB Nagar", "Saki Naka", "MIDC", "Mahim", "Girgaon", "Wadala",
        "Kalina", "Dahisar", "Kurla", "Ghatkopar", "Versova", "Lokhandwala", "Oshiwara",
        "Jogeshwari", "Sion", "Chunabhatti", "Prabhadevi", "Ram Mandir", "Gundavali", "DN Nagar",
        "Kharadi", "Baner", "Viman Nagar", "Hinjewadi", "Kothrud", "Wakad", "Koregaon Park",
        "Gachibowli", "Madhapur", "Kondapur", "Jubilee Hills", "Banjara Hills", "Hitech City",
        "Saket", "Hauz Khas", "Lajpat Nagar", "Dwarka", "Cyber City", "Sector 56", "Sector 62", "Noida",
        "Velachery", "Adyar", "OMR", "T Nagar", "Navrangpura", "Satellite", "Salt Lake", "New Town"
    )
    private val MUMBAI_LOCALITY_HINTS = setOf(
        "vile parle", "juhu", "santacruz", "andheri", "bandra", "powai", "lower parel", "malad",
        "goregaon", "kandivali", "borivali", "chembur", "worli", "dadar", "bkc", "marol",
        "chakala", "jb nagar", "saki naka", "midc", "mahim", "girgaon", "wadala", "kalina",
        "dahisar", "kurla", "ghatkopar", "versova", "lokhandwala", "oshiwara", "jogeshwari",
        "sion", "chunabhatti", "prabhadevi", "ram mandir", "gundavali", "dn nagar", "mumbai"
    )

    private val HEADER_HINT_TOKENS = setOf(
        "message", "text", "body", "content", "msg", "advertisement", "ad_text",
        "date", "timestamp", "time", "posted_at", "message_date", "source_message_date",
        "created_at", "sent_at",
        "sender", "author", "from", "sender_name", "group", "group_name", "source_group",
        "chat", "chat_name", "source", "source_reference", "phone", "mobile", "contact",
        "number", "category", "class", "type", "city", "locality", "area_mentions",
        "location", "rent", "rent_amount_inr_candidate", "deposit", "bhk", "bhk_mentioned",
        "availability_status", "publishing_status", "contact_permission_status", "extraction_note"
    )

    private val SYSTEM_NOISE_PATTERNS = listOf(
        "messages and calls are end-to-end encrypted",
        "this message was deleted",
        "you deleted this message",
        "joined using this group's invite link",
        "changed the subject",
        "changed this group's icon"
    )
    private val MEDIA_MARKER_REGEX = Regex(
        """<\s*media omitted\s*>|image omitted|video omitted|document omitted""",
        RegexOption.IGNORE_CASE
    )
    private val GROUP_SPAM_PATTERNS = listOf(
        "whatsapp.com/channel/",
        "chat.whatsapp.com/",
        "latest flat group links",
        "latest flat & flatmates group links",
        "latest group & community links",
        "please follow the channel for latest group links",
        "flats / flatmates / pg searching groups"
    )

    fun parseAndPreviewCsv(
        csvText: String,
        fileName: String,
        importedByUserId: String,
        importedByName: String,
        defaultCity: String = "Bengaluru",
        existingProperties: List<PropertyEntity> = emptyList(),
        existingFlatmates: List<FlatmateListingEntity> = emptyList(),
        existingCandidates: List<WhatsAppImportCandidateEntity> = emptyList(),
        nowMs: Long = System.currentTimeMillis()
    ): WhatsAppCsvPreviewResult {
        val cleanText = csvText.removePrefix("\uFEFF")
        val allRows = parseRfc4180Csv(cleanText).filter { row -> row.any { it.isNotBlank() } }
        if (allRows.isEmpty()) {
            return WhatsAppCsvPreviewResult(
                batchId = "wacsv_${UUID.randomUUID().toString().take(8)}",
                fileName = fileName,
                totalRowsParsed = 0,
                candidates = emptyList(),
                classCounts = emptyMap(),
                duplicateCount = 0,
                historicalCount = 0,
                needsConfirmationCount = 0,
                warnings = listOf("The CSV file contains no readable rows.")
            )
        }

        val batchId = "wacsv_${UUID.randomUUID().toString().take(8)}"
        val firstRowLower = allRows.first().map { it.trim().lowercase(Locale.ROOT) }
        val hasHeaderRow = firstRowLower.any { cell ->
            val norm = cell.replace(" ", "_")
            HEADER_HINT_TOKENS.contains(norm) || HEADER_HINT_TOKENS.any { token ->
                norm == token || norm.contains(token)
            }
        }

        val headers = if (hasHeaderRow) firstRowLower else emptyList()
        val dataRows = if (hasHeaderRow) allRows.drop(1) else allRows
        val safeRows = dataRows.take(5000)

        val seenHashes = existingCandidates
            .filter { it.messageHash.isNotBlank() }
            .associateBy { it.messageHash }
            .toMutableMap()
        val existingCandidateIds = existingCandidates.map { it.id }.toSet()
        val builtCandidates = mutableListOf<WhatsAppImportCandidateEntity>()
        val invalidRows = mutableListOf<WhatsAppInvalidCsvRow>()
        val detectedColumns = linkedMapOf<String, String>()
        val assignedBatchIds = mutableSetOf<String>()

        if (hasHeaderRow) {
            fun recordHeader(label: String, vararg keys: String) {
                val exactMatch = keys.firstNotNullOfOrNull { k ->
                    headers.firstOrNull { h -> h == k || h.replace(" ", "_") == k }
                }
                val matched = exactMatch ?: keys.firstNotNullOfOrNull { k ->
                    headers.firstOrNull { h ->
                        h.contains(k, ignoreCase = true) &&
                            !(label == "Message" && (h.contains("date", true) || h.contains("time", true)))
                    }
                }
                if (!matched.isNullOrBlank()) {
                    detectedColumns[label] = matched
                }
            }
            recordHeader("Message", "raw_message_text", "message", "raw_message", "text", "body", "content", "msg", "advertisement", "ad_text", "description")
            recordHeader("Date", "posted_at", "message_date", "source_message_date", "original_date", "date", "timestamp", "sent_at", "created_at", "msg_date")
            recordHeader("Time", "time", "message_time", "sent_time")
            recordHeader("Group", "source_group", "group", "group_name", "chat", "chat_name", "channel")
            recordHeader("Sender", "sender", "sender_name", "author", "from", "member", "contact_name", "user")
            recordHeader("Phone", "phone", "mobile", "contact_number", "phone_number", "sender_phone", "whatsapp_number", "number")
            recordHeader("Reference", "source_reference", "reference", "ref", "message_id", "msg_id", "id")
            recordHeader("Class", "message_class", "classification", "class", "bucket", "label", "intent")
            recordHeader("Category", "category", "property_type", "type")
            recordHeader("BHK", "bhk_mentioned", "bhk", "configuration")
            recordHeader("City", "city")
            recordHeader("Locality", "area_mentions", "locality", "area_name", "location", "micro_market")
            recordHeader("Rent", "rent_amount_inr_candidate", "monthly_rent", "rent", "price", "budget")
            recordHeader("Deposit", "deposit", "security_deposit")
            recordHeader("Area", "carpet_area", "area_sqft", "sqft")
            recordHeader("Furnishing", "furnishing")
            recordHeader("Brokerage", "brokerage", "terms")
            recordHeader("Availability", "availability_date", "available_from", "possession")
            recordHeader("Governance", "availability_status", "publishing_status", "contact_permission_status")
            recordHeader("Notes", "extraction_note", "notes", "note")
        }

        val cleanGroupFallback = fileName
            .substringBeforeLast('.')
            .replace('_', ' ')
            .trim()
            .ifBlank { "WhatsApp CSV Group" }

        for ((idx, row) in safeRows.withIndex()) {
            val rowNum = if (hasHeaderRow) idx + 2 else idx + 1
            val rowMap = if (hasHeaderRow) {
                buildMap {
                    headers.forEachIndexed { colIdx, header ->
                        if (header.isNotBlank()) {
                            put(header, row.getOrElse(colIdx) { "" }.trim())
                        }
                    }
                }
            } else {
                emptyMap()
            }

            fun col(vararg keys: String): String {
                if (rowMap.isEmpty()) return ""
                for (k in keys) {
                    rowMap.entries.firstOrNull { (h, _) -> h == k || h.replace(" ", "_") == k }
                        ?.value?.takeIf { it.isNotBlank() }?.let { return it }
                }
                for (k in keys) {
                    rowMap.entries.firstOrNull { (h, _) -> h.contains(k, ignoreCase = true) }
                        ?.value?.takeIf { it.isNotBlank() }?.let { return it }
                }
                return ""
            }

            fun colExact(vararg keys: String): String {
                if (rowMap.isEmpty()) return ""
                for (k in keys) {
                    rowMap.entries.firstOrNull { (h, _) -> h == k || h.replace(" ", "_") == k }
                        ?.value?.takeIf { it.isNotBlank() }?.let { return it }
                }
                return ""
            }

            val rawDateCol = col("posted_at", "message_date", "source_message_date", "original_date", "date", "timestamp", "sent_at", "created_at", "msg_date")
            val rawTimeCol = col("time", "message_time", "sent_time")
            val combinedDateLabel = if (rawDateCol.contains(":")) rawDateCol.trim()
                else listOf(rawDateCol, rawTimeCol).filter { it.isNotBlank() }.joinToString(" ").trim()
            val groupName = col("source_group", "group", "group_name", "chat", "chat_name", "channel").ifBlank { cleanGroupFallback }
            val senderName = col("sender", "sender_name", "author", "from", "member", "contact_name", "user")
            val explicitRef = colExact("source_reference", "reference", "ref", "message_id", "msg_id", "id")

            val messageFromHeader = detectedColumns["Message"]?.let { rowMap[it].orEmpty() }
                ?: colExact("raw_message_text", "message", "raw_message", "text", "body", "content", "msg", "advertisement", "ad_text", "description")
            val rawBody = if (detectedColumns.containsKey("Message")) {
                messageFromHeader
            } else {
                messageFromHeader.ifBlank {
                    row.filter { it.isNotBlank() }.maxByOrNull { it.length }
                        ?: row.joinToString(" | ").trim()
                }
            }
            if (rawBody.isBlank()) {
                invalidRows.add(
                    WhatsAppInvalidCsvRow(
                        rowNumber = rowNum,
                        reason = "Missing message text",
                        rawPreview = row.joinToString(" | ").take(80),
                        skipped = true
                    )
                )
                continue
            }
            if (rawBody.trim().length < 3) {
                invalidRows.add(
                    WhatsAppInvalidCsvRow(
                        rowNumber = rowNum,
                        reason = "Message text too short (< 3 characters)",
                        rawPreview = rawBody.take(80),
                        skipped = true
                    )
                )
                continue
            }

            val originalTs = parseFlexibleDateTimeMillis(combinedDateLabel, rawBody)
            if (combinedDateLabel.isNotBlank() && originalTs == 0L) {
                invalidRows.add(
                    WhatsAppInvalidCsvRow(
                        rowNumber = rowNum,
                        reason = "Unrecognized date format ('$combinedDateLabel') — kept as Historical",
                        rawPreview = rawBody.take(80),
                        skipped = false
                    )
                )
            }
            val displayDate = combinedDateLabel.ifBlank {
                if (originalTs > 0L) IndiaFormatting.formatIstDateTime(originalTs) else "Undated CSV Row #$rowNum"
            }

            val sourceRef = explicitRef.ifBlank {
                buildString {
                    append(fileName)
                    append(" • Row ")
                    append(rowNum)
                    if (groupName.isNotBlank()) append(" • ").append(groupName)
                    if (senderName.isNotBlank()) append(" • ").append(senderName)
                }
            }

            val explicitPhone = colExact("phone", "mobile", "contact_number", "phone_number", "sender_phone", "whatsapp_number", "number")
            val extractedPhones = extractAllIndianPhones("$explicitPhone $rawBody")
            val rawContactPhone = extractedPhones.joinToString(", ").ifBlank { explicitPhone.trim() }
            val maskedContactHint = when {
                extractedPhones.isNotEmpty() -> extractedPhones.joinToString(", ") { "+91 ${it.take(5)} •••••" }
                explicitPhone.isNotBlank() -> maskGenericContact(explicitPhone)
                else -> ""
            }

            val classHint = colExact("message_class", "classification", "class", "bucket", "label", "intent")
            val categoryCol = colExact("category", "property_type", "type")
            val availabilityStatusCol = colExact("availability_status")
            val publishingStatusCol = colExact("publishing_status")
            val contactPermissionCol = colExact("contact_permission_status")
            val extractionNoteCol = colExact("extraction_note", "notes", "note")

            val (msgClass, confidence) = classifyCandidateMessage(
                rawText = rawBody,
                explicitClassHint = classHint,
                weakCategoryHint = categoryCol
            )

            val combinedForParsing = "$categoryCol $rawBody"
            val category = inferPropertyCategory(combinedForParsing, msgClass)
            val bhkHintCol = colExact("bhk_mentioned", "bhk", "configuration")
            val bhkType = inferSafeBhkType(bhkHintCol, rawBody)

            val areaMentionsRaw = colExact("area_mentions", "locality", "area_name", "location", "micro_market")
            val locality = areaMentionsRaw
                .split(";")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .take(3)
                .joinToString(", ")
                .ifBlank { extractLocalityHint(rawBody) }
            val city = colExact("city").ifBlank {
                inferCityWithMumbaiFallback("$groupName $locality $rawBody", defaultCity)
            }

            val rawCsvRent = ImportParserAndValidator.parseInrAmount(
                colExact("rent_amount_inr_candidate", "monthly_rent", "rent", "price", "budget")
            )
            // Ignore suspicious < ₹1,000 CSV rent candidates (often truncated "30" from "30K" or "23" from "23.5K")
            val validCsvRent = rawCsvRent.takeIf { it >= 1000L } ?: 0L
            val rent = validCsvRent.takeIf { it > 0L }
                ?: extractLabeledInr(rawBody, listOf("rent", "kiraya", "kiraye", "budget", "charges", "tariff", "double occupancy", "single occupancy", "/mo"))
            val deposit = ImportParserAndValidator.parseInrAmount(colExact("deposit", "security_deposit"))
                .takeIf { it >= 1000L } ?: extractLabeledInr(rawBody, listOf("deposit", "security", "jama"))
            val area = ImportParserAndValidator.parseIntDigits(colExact("carpet_area", "area_sqft", "sqft"))
                .takeIf { it > 0 } ?: Regex("""(\d{3,5})\s*(?:sq\.?\s*ft|sqft|sft)""", RegexOption.IGNORE_CASE)
                .find(rawBody)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            val furnishing = when {
                colExact("furnishing").contains("full", true) || rawBody.contains("fully furnished", true) -> FurnishingStatus.FULLY_FURNISHED
                colExact("furnishing").contains("semi", true) || rawBody.contains("semi furnished", true) || rawBody.contains("semi-furnished", true) -> FurnishingStatus.SEMI_FURNISHED
                colExact("furnishing").contains("unfurn", true) || rawBody.contains("unfurnished", true) -> FurnishingStatus.UNFURNISHED
                else -> FurnishingStatus.NOT_STATED
            }
            val brokerage = colExact("brokerage", "terms").ifBlank {
                when {
                    rawBody.contains("zero brok", true) || rawBody.contains("no brok", true) || rawBody.contains("direct owner", true) -> "Zero Brokerage"
                    rawBody.contains("1 month", true) || rawBody.contains("one month", true) -> "1 Month Rent"
                    rawBody.contains("15 days", true) || rawBody.contains("half month", true) -> "Half Month"
                    else -> ""
                }
            }
            // Never read availability_status ("historical_unverified") into availabilityDate
            val availabilityDate = colExact("availability_date", "available_from", "possession", "availability").ifBlank {
                if (rawBody.contains("immediate", true) || rawBody.contains("ready to move", true)) "Immediate" else ""
            }
            val amenities = colExact("amenities", "facilities").ifBlank { extractAmenitiesHint(rawBody) }
            val title = colExact("title", "listing_title").ifBlank {
                buildCandidateTitle(msgClass, bhkType, category, locality, city, senderName)
            }

            val forcedHistoricalByGovernance = availabilityStatusCol.contains("historical", true) ||
                availabilityStatusCol.contains("unverified", true)
            val historicalStatus = if (forcedHistoricalByGovernance) {
                HistoricalDataStatus.HISTORICAL
            } else if (originalTs > 0L) {
                ImportParserAndValidator.evaluateHistoricalStatus(originalTs, rawBody, availabilityDate, nowMs)
            } else {
                // Historical CSV imports default to HISTORICAL unless explicitly confirmed later
                val evaluated = ImportParserAndValidator.evaluateHistoricalStatus(0L, rawBody, availabilityDate, nowMs)
                if (evaluated == HistoricalDataStatus.NEEDS_RECONFIRMATION) HistoricalDataStatus.HISTORICAL else evaluated
            }
            val governanceTrail = listOfNotNull(
                availabilityStatusCol.takeIf { it.isNotBlank() }?.let { "availability=$it" },
                publishingStatusCol.takeIf { it.isNotBlank() }?.let { "publishing=$it" },
                contactPermissionCol.takeIf { it.isNotBlank() }?.let { "permission=$it" },
                extractionNoteCol.takeIf { it.isNotBlank() }?.let { "note=$it" }
            ).joinToString(" | ")
            val auditSuffix = if (governanceTrail.isNotBlank()) " [$governanceTrail]" else ""

            val msgHash = computeStableMessageHash(rawBody)
            val listingCode = SharedDuplicateChecker.extractListingCode(sourceRef)
            var stableId = if (listingCode.isNotBlank()) {
                computeDeterministicCandidateId("code:$listingCode", "", "", groupName)
            } else {
                computeDeterministicCandidateId(msgHash, combinedDateLabel, senderName, groupName)
            }
            if (!assignedBatchIds.add(stableId)) {
                // Distinguish repeated identical rows inside the same CSV file while keeping deterministic IDs
                stableId = computeDeterministicCandidateId("$msgHash|row=$rowNum", combinedDateLabel, senderName, groupName)
                assignedBatchIds.add(stableId)
            }

            var candidate = WhatsAppImportCandidateEntity(
                id = stableId,
                batchId = batchId,
                sourceFileName = fileName,
                sourceRowNumber = rowNum,
                sourceReference = sourceRef,
                sourceGroupName = groupName,
                senderName = senderName,
                originalMessageDate = displayDate,
                originalMessageTimestampMs = originalTs,
                rawMessageText = rawBody,
                rawContactPhone = rawContactPhone,
                maskedContactHint = maskedContactHint,
                messageClass = msgClass,
                classificationConfidence = confidence,
                extractedTitle = title,
                category = category,
                bhkType = bhkType,
                city = city,
                locality = locality,
                monthlyRentInr = rent,
                securityDepositInr = deposit,
                carpetAreaSqFt = area,
                furnishingStatus = furnishing,
                brokerageTerms = brokerage,
                availabilityDate = availabilityDate,
                amenitiesCsv = amenities,
                historicalStatus = historicalStatus,
                reviewStatus = CandidateReviewStatus.PENDING,
                messageHash = msgHash,
                importedByUserId = importedByUserId,
                importedByName = importedByName,
                auditTrail = "${IndiaFormatting.formatIstDateTime(nowMs)}: Parsed from $sourceRef (${msgClass.label}). Never auto-published.$auditSuffix",
                createdAt = nowMs,
                updatedAt = nowMs
            )

            val dupInfo = detectCandidateDuplicate(
                candidate = candidate,
                existingProperties = existingProperties,
                existingFlatmates = existingFlatmates,
                seenHashes = seenHashes,
                existingCandidates = existingCandidates + builtCandidates
            )

            val ambiguousReasons = buildList {
                if (categoryCol.contains("review", ignoreCase = true)) {
                    add("CSV category '${categoryCol.trim()}'")
                }
                if (msgClass != WhatsAppCandidateClass.OTHER_IRRELEVANT && locality.isBlank()) {
                    add("missing locality")
                }
                if (msgClass in listOf(
                        WhatsAppCandidateClass.AVAILABLE_PROPERTIES,
                        WhatsAppCandidateClass.FLATMATE_VACANCIES,
                        WhatsAppCandidateClass.PG_AND_HOSTEL
                    ) && rent <= 0L
                ) {
                    add("missing monthly rent")
                }
                if (msgClass == WhatsAppCandidateClass.AVAILABLE_PROPERTIES &&
                    bhkType == BhkType.NOT_APPLICABLE &&
                    category == PropertyCategory.RESIDENTIAL_FLAT
                ) {
                    add("missing BHK")
                }
                if (msgClass != WhatsAppCandidateClass.OTHER_IRRELEVANT && confidence < 80) {
                    add("low classifier confidence ($confidence%)")
                }
            }
            val isAmbiguous = ambiguousReasons.isNotEmpty()
            val updatedAuditTrail = if (isAmbiguous) {
                "${candidate.auditTrail} [AMBIGUOUS: ${ambiguousReasons.joinToString(", ")}]"
            } else {
                candidate.auditTrail
            }

            val initialReviewStatus = when {
                dupInfo.score >= 95 -> CandidateReviewStatus.DUPLICATE
                dupInfo.score >= 65 -> CandidateReviewStatus.NEEDS_CONFIRMATION
                isAmbiguous -> CandidateReviewStatus.NEEDS_CONFIRMATION
                msgClass == WhatsAppCandidateClass.OTHER_IRRELEVANT -> CandidateReviewStatus.PENDING
                historicalStatus == HistoricalDataStatus.HISTORICAL ->
                    CandidateReviewStatus.NEEDS_CONFIRMATION
                else -> CandidateReviewStatus.PENDING
            }

            candidate = candidate.copy(
                auditTrail = updatedAuditTrail,
                reviewStatus = initialReviewStatus,
                duplicateScore = dupInfo.score,
                duplicateCandidateId = dupInfo.matchedCandidateId,
                duplicatePropertyId = dupInfo.matchedPropertyId,
                duplicateReason = dupInfo.reason
            )

            if (msgHash.isNotBlank() && !seenHashes.containsKey(msgHash)) {
                seenHashes[msgHash] = candidate
            }
            builtCandidates.add(candidate)
        }

        val counts = WhatsAppCandidateClass.entries.associateWith { cls ->
            builtCandidates.count { it.messageClass == cls }
        }
        val alreadyImportedCount = builtCandidates.count { it.id in existingCandidateIds }
        val skippedInvalidCount = invalidRows.count { it.skipped }
        val dateIssueCount = invalidRows.count { !it.skipped }
        val warnings = mutableListOf<String>()
        if (dataRows.size > 5000) {
            warnings.add("CSV contained ${dataRows.size} rows; previewing the first 5,000 rows.")
        }
        if (skippedInvalidCount > 0) {
            warnings.add("$skippedInvalidCount invalid row(s) skipped due to missing or too-short message text.")
        }
        if (dateIssueCount > 0) {
            warnings.add("$dateIssueCount row(s) had an unrecognized date format and are staged as Historical Archive.")
        }
        if (alreadyImportedCount > 0) {
            warnings.add("$alreadyImportedCount row(s) match already-imported record IDs and will be skipped safely during batch import.")
        }
        if (!hasHeaderRow) {
            warnings.add("No standard header row detected — column mapping inferred from longest text cell.")
        }
        if (builtCandidates.any { it.rawContactPhone.isNotBlank() }) {
            warnings.add("Personal phone numbers detected in CSV — isolated to Admin-only review and masked on conversion.")
        }
        if (detectedColumns.containsKey("Governance")) {
            warnings.add("Governance flags detected — historical/unverified rows remain staged in Admin review and are never auto-published.")
        }

        return WhatsAppCsvPreviewResult(
            batchId = batchId,
            fileName = fileName,
            totalRowsParsed = builtCandidates.size + skippedInvalidCount,
            candidates = builtCandidates,
            classCounts = counts,
            duplicateCount = builtCandidates.count { it.reviewStatus == CandidateReviewStatus.DUPLICATE },
            historicalCount = builtCandidates.count { it.historicalStatus == HistoricalDataStatus.HISTORICAL },
            needsConfirmationCount = builtCandidates.count { it.reviewStatus == CandidateReviewStatus.NEEDS_CONFIRMATION },
            warnings = warnings,
            detectedColumns = detectedColumns,
            validRowCount = builtCandidates.size,
            invalidRowCount = invalidRows.size,
            invalidRows = invalidRows,
            alreadyImportedCount = alreadyImportedCount
        )
    }

    fun isEligibleForPropertyConversion(messageClass: WhatsAppCandidateClass): Boolean {
        return messageClass == WhatsAppCandidateClass.AVAILABLE_PROPERTIES ||
            messageClass == WhatsAppCandidateClass.FLATMATE_VACANCIES ||
            messageClass == WhatsAppCandidateClass.PG_AND_HOSTEL
    }

    fun isAmbiguousCandidate(candidate: WhatsAppImportCandidateEntity): Boolean =
        candidate.auditTrail.contains("[AMBIGUOUS", ignoreCase = true)

    fun computeStableMessageHash(raw: String): String {
        val norm = raw.lowercase(Locale.ROOT).replace(Regex("""\s+"""), " ").trim()
        return sha256Hex(norm).take(32)
    }

    fun computeDeterministicCandidateId(
        messageHash: String,
        originalDateLabel: String,
        senderName: String,
        groupName: String
    ): String {
        val seed = listOf(
            messageHash.trim().lowercase(Locale.ROOT),
            originalDateLabel.trim().lowercase(Locale.ROOT),
            senderName.trim().lowercase(Locale.ROOT),
            groupName.trim().lowercase(Locale.ROOT)
        ).joinToString("|")
        return "wac_${sha256Hex(seed).take(24)}"
    }

    fun buildImportReport(candidates: List<WhatsAppImportCandidateEntity>): WhatsAppImportReport {
        val flatmateVac = candidates.count { it.messageClass == WhatsAppCandidateClass.FLATMATE_VACANCIES }
        val flatmateSeek = candidates.count { it.messageClass == WhatsAppCandidateClass.LOOKING_FOR_FLATMATES }
        return WhatsAppImportReport(
            totalImported = candidates.size,
            availableProperties = candidates.count { it.messageClass == WhatsAppCandidateClass.AVAILABLE_PROPERTIES },
            tenantRequirements = candidates.count { it.messageClass == WhatsAppCandidateClass.TENANT_REQUIREMENTS },
            flatmateVacancies = flatmateVac,
            lookingForFlatmates = flatmateSeek,
            flatmateTotal = flatmateVac + flatmateSeek,
            pgAndHostel = candidates.count { it.messageClass == WhatsAppCandidateClass.PG_AND_HOSTEL },
            otherIrrelevant = candidates.count { it.messageClass == WhatsAppCandidateClass.OTHER_IRRELEVANT },
            duplicates = candidates.count { it.reviewStatus == CandidateReviewStatus.DUPLICATE },
            rejected = candidates.count { it.reviewStatus == CandidateReviewStatus.REJECTED },
            awaitingConfirmation = candidates.count {
                it.reviewStatus == CandidateReviewStatus.PENDING ||
                    it.reviewStatus == CandidateReviewStatus.NEEDS_CONFIRMATION
            },
            verifiedAndPublished = candidates.count {
                it.reviewStatus == CandidateReviewStatus.VERIFIED && it.convertedPropertyId.isNotBlank()
            }
        )
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun classifyCandidateMessage(
        rawText: String,
        explicitClassHint: String = "",
        weakCategoryHint: String = ""
    ): Pair<WhatsAppCandidateClass, Int> {
        val hintLower = explicitClassHint.lowercase(Locale.ROOT).trim()
        if (hintLower.isNotBlank()) {
            when {
                hintLower.contains("flatmate vacanc") || hintLower.contains("room vacanc") ->
                    return WhatsAppCandidateClass.FLATMATE_VACANCIES to 95
                hintLower.contains("looking for flatmate") || hintLower.contains("flatmate seeker") ->
                    return WhatsAppCandidateClass.LOOKING_FOR_FLATMATES to 95
                hintLower.contains("tenant req") || hintLower.contains("tenant_looking") ->
                    return WhatsAppCandidateClass.TENANT_REQUIREMENTS to 95
                hintLower.contains("pg") || hintLower.contains("hostel") ->
                    return WhatsAppCandidateClass.PG_AND_HOSTEL to 95
                hintLower.contains("available propert") || hintLower.contains("property_available") ->
                    return WhatsAppCandidateClass.AVAILABLE_PROPERTIES to 95
                hintLower.contains("irrelevant") || hintLower.contains("other") ->
                    return WhatsAppCandidateClass.OTHER_IRRELEVANT to 95
            }
        }

        // Strip inline <Media omitted> markers so captioned property photos are NOT dropped as noise
        val stripped = rawText.replace(MEDIA_MARKER_REGEX, " ").replace(Regex("""\s+"""), " ").trim()
        val lower = stripped.lowercase(Locale.ROOT)
        if (lower.length < 10 || SYSTEM_NOISE_PATTERNS.any { lower.contains(it) }) {
            return WhatsAppCandidateClass.OTHER_IRRELEVANT to 95
        }
        if (GROUP_SPAM_PATTERNS.any { lower.contains(it) }) {
            return WhatsAppCandidateClass.OTHER_IRRELEVANT to 92
        }

        // Strong weak-category check only for unambiguous non-noisy buckets
        val weakLower = weakCategoryHint.lowercase(Locale.ROOT).trim()
        if (weakLower.contains("irrelevant") || weakLower.contains("other")) {
            return WhatsAppCandidateClass.OTHER_IRRELEVANT to 90
        }

        val realEstateSignals = listOf(
            "bhk", "1rk", "1 rk", "2 rk", "studio", "flat", "apartment", "house", "villa", "room",
            "pg", "p.g.", "paying guest", "hostel", "co-living", "coliving", "flatmate", "roommate",
            "rent", "deposit", "budget", "furnished", "sqft", "sq.ft", "sft", "broker", "brokerage",
            "kiraya", "kiraye", "makaan", "dukan", "office", "shop", "showroom", "warehouse",
            "replacement", "sharing", "occupancy", "occupied", "कमरा", "फ्लैट", "किराया", "पीजी", "रूममेट", "हॉस्टल"
        )
        if (realEstateSignals.none { lower.contains(it) }) {
            return WhatsAppCandidateClass.OTHER_IRRELEVANT to 90
        }

        val isPgHostel = listOf(
            "pg ", " pg", "p.g.", "paying guest", "hostel", "co-living", "coliving",
            "meals included", "food included", "twin sharing", "double sharing",
            "triple sharing", "bed available", "girls pg", "boys pg", "ladies pg", "gents pg",
            "पीजी", "हॉस्टल"
        ).any { lower.contains(it) }
        if (isPgHostel) {
            return WhatsAppCandidateClass.PG_AND_HOSTEL to 88
        }

        val hasFlatmateWord = listOf("flatmate", "roommate", "sharing partner", "replacement", "रूममेट")
            .any { lower.contains(it) }

        val vacancySignals = listOf(
            "vacant", "vacancy", "available in", "pre-occupied", "preoccupied",
            "room available in", "1 room in", "one room in", "master bedroom available",
            "occupied flat", "move in", "immediate vacancy", "replacement needed",
            "replacement required", "for 1", "in 2bhk", "in 3bhk", "in 2 bhk", "in 3 bhk",
            "in my flat", "in our flat", "looking for a flatmate for", "need a flatmate for",
            "need 1 flatmate", "need female flatmate", "need male flatmate",
            "looking for female flatmate", "looking for male flatmate"
        )
        val seekerSignals = listOf(
            "i am looking for", "i'm looking for", "im looking for", "we are looking for",
            "seeking a flatmate", "looking for a room", "looking for room",
            "looking for shared", "looking for flatmate to", "team up", "buddy up",
            "hunt together", "search together", "need a room", "want a room",
            "my budget is", "shifting to", "moving to", "male professional looking",
            "female professional looking", "student looking for", "it professional looking"
        )

        val isVacancyCue = vacancySignals.any { lower.contains(it) }
        val isSeekerCue = seekerSignals.any { lower.contains(it) }

        if (hasFlatmateWord || lower.contains("single room") || lower.contains("shared room")) {
            return when {
                isSeekerCue && !lower.contains("pre-occupied") && !lower.contains("preoccupied") && !lower.contains("room available") ->
                    WhatsAppCandidateClass.LOOKING_FOR_FLATMATES to 84
                hasFlatmateWord && (isVacancyCue || lower.contains("rent") || lower.contains("deposit")) ->
                    WhatsAppCandidateClass.FLATMATE_VACANCIES to 85
                hasFlatmateWord ->
                    WhatsAppCandidateClass.LOOKING_FOR_FLATMATES to 78
                else ->
                    WhatsAppCandidateClass.FLATMATE_VACANCIES to 76
            }
        }

        val isTenantReq = listOf(
            "looking for", "wanted", "needed", "required", "requirement",
            "chahiye", "चाहिए", "searching for", "tenant looking", "family looking",
            "bachelor looking", "need 1bhk", "need 2bhk", "need 3bhk", "need flat",
            "need 1 bhk", "need 2 bhk", "need 3 bhk", "client requirement"
        ).any { lower.contains(it) }
        val explicitlyAvailable = listOf(
            "available for rent", "available immediately", "for rent", "to let", "to-let",
            "ready to move", "vacant", "direct owner", "flat available", "house available"
        ).any { lower.contains(it) }

        if (isTenantReq && !explicitlyAvailable) {
            return WhatsAppCandidateClass.TENANT_REQUIREMENTS to 84
        }

        return WhatsAppCandidateClass.AVAILABLE_PROPERTIES to 82
    }

    private data class CandidateDupResult(
        val score: Int = 0,
        val matchedCandidateId: String = "",
        val matchedPropertyId: String = "",
        val reason: String = ""
    )

    private fun detectCandidateDuplicate(
        candidate: WhatsAppImportCandidateEntity,
        existingProperties: List<PropertyEntity>,
        existingFlatmates: List<FlatmateListingEntity>,
        seenHashes: Map<String, WhatsAppImportCandidateEntity>,
        existingCandidates: List<WhatsAppImportCandidateEntity>
    ): CandidateDupResult {
        val candSig = SharedDuplicateChecker.signatureOf(candidate)

        // Check against already-saved and earlier batch candidates using the single shared checker
        var bestProbable: DuplicateAssessment? = null
        val pool = (seenHashes.values + existingCandidates).distinctBy { it.id }
        for (other in pool) {
            if (other.id == candidate.id) continue
            val res = SharedDuplicateChecker.classifyPair(SharedDuplicateChecker.signatureOf(other), candSig)
            when (res.kind) {
                DuplicateMatchKind.CERTAIN_CODE, DuplicateMatchKind.CERTAIN_HASH -> {
                    return CandidateDupResult(
                        score = res.score,
                        matchedCandidateId = other.id,
                        reason = "${res.reason} (Row #${other.sourceRowNumber}, ${other.sourceFileName})"
                    )
                }
                DuplicateMatchKind.PROBABLE -> {
                    if (bestProbable == null || res.score > bestProbable.score) {
                        bestProbable = res
                    }
                }
                DuplicateMatchKind.NONE -> Unit
            }
        }

        // Check against existing public properties using the same shared rules
        for (prop in existingProperties) {
            if (prop.listingStatus == ListingStatus.ARCHIVED) continue
            val res = SharedDuplicateChecker.classifyPair(SharedDuplicateChecker.signatureOf(prop), candSig)
            if (res.kind == DuplicateMatchKind.CERTAIN_CODE || res.kind == DuplicateMatchKind.CERTAIN_HASH) {
                return CandidateDupResult(
                    score = res.score,
                    matchedPropertyId = prop.id,
                    reason = "${res.reason} — live listing '${prop.title}'"
                )
            } else if (res.kind == DuplicateMatchKind.PROBABLE &&
                (bestProbable == null || res.score > bestProbable.score)
            ) {
                bestProbable = res.copy(matchedId = "prop:${prop.id}")
            }
        }

        if (bestProbable != null) {
            val isProp = bestProbable.matchedId.startsWith("prop:")
            return CandidateDupResult(
                score = bestProbable.score.coerceAtMost(92),
                matchedCandidateId = if (isProp) "" else bestProbable.matchedId,
                matchedPropertyId = if (isProp) bestProbable.matchedId.removePrefix("prop:") else "",
                reason = bestProbable.reason
            )
        }

        return CandidateDupResult()
    }

    private fun tokenizeForSimilarity(raw: String): Set<String> {
        return raw.replace(MEDIA_MARKER_REGEX, " ")
            .replace(INDIAN_MOBILE_REGEX, " ")
            .replace(Regex("""https?://\S+""", RegexOption.IGNORE_CASE), " ")
            .lowercase(Locale.ROOT)
            .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
            .split(Regex("""\s+"""))
            .filter { it.length >= 2 }
            .toSet()
    }

    fun sanitizeTextForPublicListing(raw: String): String {
        return raw.replace(INDIAN_MOBILE_REGEX, "[Contact Protected]")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun extractAllIndianPhones(raw: String): List<String> =
        INDIAN_MOBILE_REGEX.findAll(raw)
            .map { it.groupValues[1].filter(Char::isDigit) }
            .filter { it.length == 10 }
            .distinct()
            .toList()

    private fun maskGenericContact(raw: String): String {
        val digits = raw.filter(Char::isDigit)
        return when {
            digits.length >= 10 -> "+91 ${digits.takeLast(10).take(5)} •••••"
            digits.length >= 4 -> "${digits.take(3)}••••"
            else -> "Protected"
        }
    }

    private fun inferPropertyCategory(text: String, msgClass: WhatsAppCandidateClass): PropertyCategory {
        return when (msgClass) {
            WhatsAppCandidateClass.PG_AND_HOSTEL -> {
                if (text.contains("hostel", true) || text.contains("हॉस्टल")) PropertyCategory.HOSTEL
                else if (text.contains("co-living", true) || text.contains("coliving", true)) PropertyCategory.COLIVING
                else PropertyCategory.PG_COLIVING
            }
            WhatsAppCandidateClass.FLATMATE_VACANCIES, WhatsAppCandidateClass.LOOKING_FOR_FLATMATES ->
                PropertyCategory.FLATMATE_SHARE
            else -> ImportParserAndValidator.inferCategory(text)
        }
    }

    private fun buildCandidateTitle(
        msgClass: WhatsAppCandidateClass,
        bhk: BhkType,
        category: PropertyCategory,
        locality: String,
        city: String,
        senderName: String
    ): String {
        val locLabel = locality.ifBlank { city.ifBlank { "India" } }
        val bhkTag = if (bhk != BhkType.NOT_APPLICABLE) "${bhk.shortLabel} " else ""
        return when (msgClass) {
            WhatsAppCandidateClass.AVAILABLE_PROPERTIES -> "${bhkTag}${category.shortLabel} in $locLabel"
            WhatsAppCandidateClass.TENANT_REQUIREMENTS -> "Wanted: ${bhkTag}${category.shortLabel} in $locLabel"
            WhatsAppCandidateClass.FLATMATE_VACANCIES -> "Flatmate Vacancy (${bhkTag}Room) in $locLabel"
            WhatsAppCandidateClass.LOOKING_FOR_FLATMATES -> "Flatmate Seeker in $locLabel"
            WhatsAppCandidateClass.PG_AND_HOSTEL -> "${category.shortLabel} Accommodation in $locLabel"
            WhatsAppCandidateClass.OTHER_IRRELEVANT ->
                "Non-Listing Chat${if (senderName.isNotBlank()) " ($senderName)" else ""}"
        }
    }

    private fun extractLocalityHint(raw: String): String =
        KNOWN_LOCALITIES.firstOrNull { raw.contains(it, ignoreCase = true) }.orEmpty()

    private fun extractAmenitiesHint(raw: String): String {
        val signals = listOf(
            "Wi-Fi" to listOf("wifi", "wi-fi", "internet"),
            "AC" to listOf(" ac ", "air condition", "with ac"),
            "Power Backup" to listOf("backup", "dg", "inverter"),
            "Parking" to listOf("parking", "car park", "bike park"),
            "Lift" to listOf("lift", "elevator"),
            "Gated Security" to listOf("security", "gated", "cctv"),
            "Meals Included" to listOf("meals", "food included", "tiffin"),
            "Washing Machine" to listOf("washing machine", "laundry"),
            "Fridge" to listOf("fridge", "refrigerator")
        )
        return signals.filter { (_, keys) -> keys.any { raw.contains(it, ignoreCase = true) } }
            .joinToString(", ") { it.first }
    }

    private fun inferSafeBhkType(bhkHintCol: String, rawBody: String): BhkType {
        val lowerBody = rawBody.lowercase(Locale.ROOT)
        // Guard against false "5BHK" extracted from "1.5 BHK", "2.5 BHK", "3.5 BHK", or ".5 in 1.5/2.5 bhk"
        val hasDecimalHalfBhk = Regex("""(?:[123]\.5\s*bhk|\.5\s+in\s+1\.5)""").containsMatchIn(lowerBody)
        val hasTrueFiveBhk = Regex("""(?<!\.)\b5\s*bhk\b""").containsMatchIn(lowerBody)
        val cleanHint = if (bhkHintCol.contains("5") && hasDecimalHalfBhk && !hasTrueFiveBhk) "" else bhkHintCol

        if (cleanHint.isNotBlank()) {
            val fromHint = ImportParserAndValidator.inferBhkType(cleanHint)
            if (fromHint != BhkType.NOT_APPLICABLE) return fromHint
        }
        return when {
            Regex("""\b3\.5\s*bhk\b""").containsMatchIn(lowerBody) -> BhkType.BHK_3
            Regex("""\b2\.5\s*bhk\b""").containsMatchIn(lowerBody) -> BhkType.BHK_2
            Regex("""\b1\.5\s*bhk\b""").containsMatchIn(lowerBody) && !lowerBody.contains("1.5/2.5") -> BhkType.BHK_1
            hasTrueFiveBhk || Regex("""\b4\s*\+?\s*bhk\b""").containsMatchIn(lowerBody) -> BhkType.BHK_4_PLUS
            Regex("""(?<!\.)\b3\s*bhk\b""").containsMatchIn(lowerBody) -> BhkType.BHK_3
            Regex("""(?<!\.)\b2\s*bhk\b""").containsMatchIn(lowerBody) -> BhkType.BHK_2
            Regex("""(?<!\.)\b1\s*bhk\b""").containsMatchIn(lowerBody) -> BhkType.BHK_1
            Regex("""\b1\s*rk\b|\bstudio\b""").containsMatchIn(lowerBody) -> BhkType.RK_1
            else -> BhkType.NOT_APPLICABLE
        }
    }

    private fun inferCityWithMumbaiFallback(combinedText: String, defaultCity: String): String {
        val sentinel = "__NO_EXPLICIT_CITY__"
        val explicitCity = ImportParserAndValidator.inferCity(combinedText, sentinel)
        if (explicitCity != sentinel) return explicitCity
        val lower = combinedText.lowercase(Locale.ROOT)
        if (MUMBAI_LOCALITY_HINTS.any { lower.contains(it) }) return "Mumbai"
        return defaultCity.ifBlank { "Bengaluru" }
    }

    private fun extractLabeledInr(raw: String, labels: List<String>): Long {
        val pattern = labels.joinToString("|")
        // Support ranges like "₹20–21K", "₹15k-20k", "₹23.5K", "upto ₹ 18k", "₹40–50k/month"
        val rangeWithSuffix = Regex(
            """(?:$pattern)[^0-9]{0,24}(?:upto\s*)?(?:rs\.?|₹|inr)?\s*(\d+(?:\.\d+)?)\s*(?:[–\-]|to)\s*(?:rs\.?|₹|inr)?\s*\d+(?:\.\d+)?\s*(cr|crore|lac|lakh|l|k)\b""",
            RegexOption.IGNORE_CASE
        ).find(raw)
        if (rangeWithSuffix != null) {
            val amount = ImportParserAndValidator.parseInrAmount(
                "${rangeWithSuffix.groupValues[1]}${rangeWithSuffix.groupValues[2]}"
            )
            if (amount >= 1000L) return amount
        }
        val match = Regex(
            """(?:$pattern)[^0-9]{0,24}(?:upto\s*)?(?:rs\.?|₹|inr)?\s*([\d,]+(?:\.\d+)?\s*(?:cr|crore|lac|lakh|l|k)?)\b""",
            RegexOption.IGNORE_CASE
        ).find(raw)
        if (match != null) {
            val parsed = ImportParserAndValidator.parseInrAmount(match.groupValues[1])
            if (parsed >= 1000L) return parsed
        }
        if (labels.contains("rent")) {
            val fallback = Regex("""(?:₹|rs\.?)\s*(\d+(?:\.\d+)?\s*(?:lac|lakh|l|k))\b""", RegexOption.IGNORE_CASE).find(raw)
            if (fallback != null) {
                val parsed = ImportParserAndValidator.parseInrAmount(fallback.groupValues[1])
                if (parsed >= 1000L) return parsed
            }
        }
        return 0L
    }

    fun parseFlexibleDateTimeMillis(dateLabel: String, rawBodyFallback: String = ""): Long {
        val candidate = dateLabel.trim()
        if (candidate.isNotBlank()) {
            // Epoch timestamp?
            val digitsOnly = candidate.toLongOrNull()
            if (digitsOnly != null) {
                return when {
                    digitsOnly > 1_000_000_000_000L -> digitsOnly
                    digitsOnly > 1_000_000_000L -> digitsOnly * 1000L
                    else -> 0L
                }
            }
            val patterns = listOf(
                "yyyy-MM-dd'T'HH:mm:ss",
                "yyyy-MM-dd HH:mm:ss",
                "yyyy-MM-dd HH:mm",
                "yyyy-MM-dd",
                "dd/MM/yyyy hh:mm:ss a",
                "dd/MM/yyyy hh:mm a",
                "dd/MM/yyyy HH:mm:ss",
                "dd/MM/yyyy HH:mm",
                "dd/MM/yyyy",
                "dd-MM-yyyy HH:mm",
                "dd-MM-yyyy",
                "dd/MM/yy hh:mm a",
                "dd/MM/yy HH:mm",
                "dd/MM/yy",
                "dd MMM yyyy",
                "MMM dd, yyyy",
                "MM/dd/yyyy"
            )
            val norm = candidate.replace(".", "/").trim()
            for (p in patterns) {
                try {
                    val sdf = SimpleDateFormat(p, Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("Asia/Kolkata")
                        isLenient = false
                    }
                    val parsed = sdf.parse(norm)
                    if (parsed != null && parsed.time > 0L) return parsed.time
                } catch (_: Exception) {
                }
            }
        }
        // Fallback: try WhatsApp inline prefix in message text if present
        val inlineMatch = Regex("""^\[?(\d{1,2}[/\-.]\d{1,2}[/\-.]\d{2,4}),?\s+(\d{1,2}:\d{2}(?:\s?[apAP][mM])?)\]?""")
            .find(rawBodyFallback.trim())
        if (inlineMatch != null) {
            return ImportParserAndValidator.parseWhatsAppDateTimeMillis(
                inlineMatch.groupValues[1],
                inlineMatch.groupValues[2]
            )
        }
        return 0L
    }

    private fun parseRfc4180Csv(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        val normalized = input.replace("\r\n", "\n").replace("\r", "\n")

        while (i < normalized.length) {
            val ch = normalized[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < normalized.length && normalized[i + 1] == '"') {
                        cell.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    cell.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(cell.toString())
                        cell.clear()
                    }
                    '\n' -> {
                        currentRow.add(cell.toString())
                        cell.clear()
                        rows.add(currentRow)
                        currentRow = mutableListOf()
                    }
                    else -> cell.append(ch)
                }
            }
            i++
        }
        if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(cell.toString())
            rows.add(currentRow)
        }
        return rows
    }
}
