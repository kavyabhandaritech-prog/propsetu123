package com.example.data.model

import com.example.data.remote.AdminAiExtractedListing
import com.example.data.remote.AdminAiExtractedRequirement
import com.example.data.remote.AdminWhatsAppSourceMessage
import java.io.ByteArrayInputStream
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream

enum class AdminImportSourceKind(val label: String) {
    CSV("CSV"),
    WHATSAPP("WhatsApp")
}

enum class DuplicateResolutionAction(val label: String) {
    SKIP("Skip"),
    UPDATE_EXISTING("Update existing"),
    ADD_AS_NEW("Add as new")
}

enum class AdminTemplateField(val headerKey: String, val label: String, val required: Boolean = false) {
    LISTING_CODE("listing_code", "Listing Code"),
    TITLE("title", "Title"),
    PURPOSE("purpose", "Purpose (rent/sale)", required = true),
    PROPERTY_TYPE("property_type", "Property Type", required = true),
    BHK("bhk", "BHK"),
    PRICE("price", "Price (INR)", required = true),
    DEPOSIT("deposit", "Deposit (INR)"),
    AREA_SQFT("area_sqft", "Area (sq.ft.)"),
    FURNISHING("furnishing", "Furnishing"),
    FLOOR("floor", "Floor"),
    LOCALITY("locality", "Locality", required = true),
    CITY("city", "City", required = true),
    AVAILABLE_FROM("available_from", "Available From"),
    DESCRIPTION("description", "Description"),
    PHOTO_URLS("photo_urls", "Photo URLs"),
    OWNER_NAME("owner_name", "Owner Name (Private)"),
    OWNER_PHONE("owner_phone", "Owner Phone (Private)")
}

data class CsvColumnMapping(
    val columnIndexByField: Map<AdminTemplateField, Int?>
)

data class ParsedCsvDocument(
    val fileName: String,
    val headers: List<String>,
    val rows: List<List<String>>,
    val mapping: CsvColumnMapping,
    val needsManualMapping: Boolean
)

data class AdminImportReviewRow(
    val rowId: String = "imp_row_${UUID.randomUUID().toString().take(8)}",
    val sourceKind: AdminImportSourceKind,
    val rowLabel: String,
    val selected: Boolean = true,
    val listingCode: String = "",
    val title: String = "",
    val purpose: String = "rent",
    val category: PropertyCategory = PropertyCategory.RESIDENTIAL_FLAT,
    val propertyTypeInput: String = PropertyCategory.RESIDENTIAL_FLAT.label,
    val bhk: BhkType = BhkType.NOT_APPLICABLE,
    val priceInr: Long = 0L,
    val unsurePrice: Boolean = false,
    val depositInr: Long = 0L,
    val areaSqFt: Int = 0,
    val furnishing: FurnishingStatus = FurnishingStatus.SEMI_FURNISHED,
    val floor: String = "",
    val locality: String = "",
    val city: String = "",
    val availableFrom: String = "",
    val description: String = "",
    val photoUrlsCsv: String = "",
    // Strictly Admin-only private fields (saved to listingPrivate/{id}, NEVER to properties)
    val ownerName: String = "",
    val ownerPhone: String = "",
    val sourceMessage: String = "",
    val notes: String = "",
    // Validation & duplicate state
    val missingRequiredFields: List<String> = emptyList(),
    val extractionNote: String = "",
    val matchedDuplicatePropertyId: String? = null,
    val matchedDuplicateTitle: String? = null,
    val duplicateReason: String? = null,
    val duplicateAction: DuplicateResolutionAction = DuplicateResolutionAction.SKIP
) {
    val hasRedFlag: Boolean get() = missingRequiredFields.isNotEmpty()
    val isDuplicate: Boolean get() = !matchedDuplicatePropertyId.isNullOrBlank()
    val hasYellowFlag: Boolean get() = !hasRedFlag && (unsurePrice || isDuplicate || extractionNote.isNotBlank())
}

data class AdminImportedRequirementRow(
    val id: String = "req_imp_${UUID.randomUUID().toString().take(8)}",
    val seekerName: String = "",
    val seekerPhone: String = "",
    val purpose: String = "rent",
    val bhkPreference: String = "",
    val budgetInr: Long = 0L,
    val locality: String = "",
    val city: String = "",
    val summary: String = "",
    val sourceMessage: String = ""
)

data class AdminImportRowFailure(
    val rowLabel: String,
    val reason: String
)

data class AdminImportSummary(
    val added: Int = 0,
    val updated: Int = 0,
    val skipped: Int = 0,
    val failed: Int = 0,
    val failures: List<AdminImportRowFailure> = emptyList()
)

object AdminImportEngine {

    const val TEMPLATE_HEADER =
        "listing_code,title,purpose,property_type,bhk,price,deposit,area_sqft,furnishing,floor,locality,city,available_from,description,photo_urls,owner_name,owner_phone"

    fun generateTemplateCsv(): String = "\uFEFF" + buildString {
        appendLine(TEMPLATE_HEADER)
        appendLine("PS-101,\"2 BHK Flat near Metro\",rent,Residential Flat,2BHK,32000,100000,980,Semi-Furnished,3rd Floor,Indiranagar,Bengaluru,Immediate,\"Spacious 2BHK with balcony and covered parking\",https://example.com/1.jpg|https://example.com/2.jpg,Rohan Sharma,9876500001")
        appendLine("PS-102,\"3 BHK Apartment Resale\",sale,Residential Flat,3BHK,12000000,0,1550,Fully Furnished,7th Floor,HSR Layout,Bengaluru,Ready to Move,\"Corner east-facing 3BHK flat\",,Meera Nair,9876500002")
    }

    private val PHONE_STRIP_REGEX = Regex(
        """(?<!\d)(?:\+?\d{1,3}[\s\-]?)?(?:\(?\d{3,5}\)?[\s\-]?)?[6-9]\d{4}[\s\-]?\d{5}(?!\d)|(?<!\d)\d{3,4}[\s\-]?\d{6,8}(?!\d)"""
    )

    private val GREETING_WORDS = setOf(
        "hi", "hello", "hey", "gm", "good morning", "good afternoon", "good evening",
        "good night", "gn", "ok", "okay", "thanks", "thank you", "thx", "namaste",
        "happy diwali", "happy holi", "eid mubarak", "welcome", "noted", "done", "yes", "no"
    )

    private val SYSTEM_SKIP_PHRASES = listOf(
        "messages and calls are end-to-end encrypted",
        "this message was deleted",
        "you deleted this message",
        "created group",
        "added you",
        "joined using this group's invite link",
        "changed the subject",
        "changed this group's icon",
        "changed their phone number",
        "security code changed",
        "turned on disappearing messages",
        "waiting for this message"
    )

    private val MEDIA_OMITTED_REGEX = Regex(
        """^\s*(?:<\s*media omitted\s*>|image omitted|video omitted|sticker omitted|gif omitted|audio omitted|document omitted)\s*$""",
        RegexOption.IGNORE_CASE
    )

    private val WA_ANDROID_OR_IOS_HEADER = Regex(
        """^[\u200E\u200F\uFEFF]*(?:\[(\d{1,4}[/\-.]\d{1,2}[/\-.]\d{2,4}),?\s+(\d{1,2}:\d{2}(?::\d{2})?(?:[\s\u202F\u00A0]?[apAP][mM])?)\]|(\d{1,4}[/\-.]\d{1,2}[/\-.]\d{2,4}),?\s+(\d{1,2}:\d{2}(?::\d{2})?(?:[\s\u202F\u00A0]?[apAP][mM])?)\s*[-–—])\s*([^:\n]{1,80}):\s*(.*)$"""
    )

    private val WA_SYSTEM_TIMESTAMP_ONLY = Regex(
        """^[\u200E\u200F\uFEFF]*(?:\[\d{1,4}[/\-.]\d{1,2}[/\-.]\d{2,4},?\s+\d{1,2}:\d{2}|\d{1,4}[/\-.]\d{1,2}[/\-.]\d{2,4},?\s+\d{1,2}:\d{2})"""
    )

    fun stripPhoneNumbersForPublicText(text: String): String {
        return text
            .replace(PHONE_STRIP_REGEX, "")
            .replace(Regex("""(?i)\b(?:call|contact|mob|mobile|ph|phone|whatsapp|wa)\s*[:\-]?\s*$"""), "")
            .replace(Regex("""[ \t]{2,}"""), " ")
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()
    }

    /**
     * Parses Indian currency notation cleanly:
     * - "15k" / "15K" -> 15000
     * - "45 lakh" / "45L" -> 4500000
     * - "1.2 cr" / "1.2 crore" -> 12000000
     * - "₹32,000" / "32000" -> 32000
     * Returns null when ambiguous or missing unit (e.g. "45", "ask", "negotiable").
     */
    fun parseIndianPriceInr(raw: String): Long? {
        val cleaned = raw.trim()
            .lowercase(Locale.ROOT)
            .replace("₹", "")
            .replace("rs.", "")
            .replace("rs", "")
            .replace("inr", "")
            .replace("/month", "")
            .replace("/mo", "")
            .replace("per month", "")
            .replace("pm", "")
            .replace(",", "")
            .trim()
        if (cleaned.isBlank()) return null
        if (cleaned.contains("-") || cleaned.contains("to ") || cleaned.contains("?") ||
            cleaned.contains("ask") || cleaned.contains("call") || cleaned.contains("neg")
        ) {
            return null
        }
        val unitMatch = Regex("""^(\d+(?:\.\d+)?)\s*(k|thousand|l|lac|lacs|lakh|lakhs|cr|crore|crores)$""")
            .matchEntire(cleaned)
        if (unitMatch != null) {
            val amount = unitMatch.groupValues[1].toDoubleOrNull() ?: return null
            if (amount <= 0.0) return null
            val mult = when (unitMatch.groupValues[2]) {
                "k", "thousand" -> 1_000.0
                "l", "lac", "lacs", "lakh", "lakhs" -> 100_000.0
                "cr", "crore", "crores" -> 10_000_000.0
                else -> return null
            }
            return Math.round(amount * mult)
        }
        val plainMatch = Regex("""^(\d+(?:\.\d+)?)$""").matchEntire(cleaned) ?: return null
        val plain = plainMatch.groupValues[1].toDoubleOrNull() ?: return null
        return if (plain >= 1000.0) Math.round(plain) else null
    }

    fun normalizePhoneDigits(phone: String): String {
        val digits = phone.filter(Char::isDigit)
        return when {
            digits.length >= 10 -> digits.takeLast(10)
            else -> digits
        }
    }

    /**
     * Full RFC-4180 CSV parser supporting quoted fields, escaped quotes (""),
     * commas & newlines inside quotes, UTF-8 BOM, and blank cells.
     */
    fun parseRfc4180Csv(csvText: String): List<List<String>> {
        val input = csvText.removePrefix("\uFEFF")
        if (input.isBlank()) return emptyList()
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < input.length && input[i + 1] == '"') {
                        cell.append('"')
                        i += 2
                        continue
                    } else {
                        inQuotes = false
                        i++
                        continue
                    }
                } else {
                    cell.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> {
                        if (cell.isEmpty()) {
                            inQuotes = true
                        } else {
                            cell.append(ch)
                        }
                    }
                    ',' -> {
                        currentRow.add(cell.toString().trim())
                        cell.setLength(0)
                    }
                    '\r' -> {
                        if (i + 1 < input.length && input[i + 1] == '\n') {
                            i++
                        }
                        currentRow.add(cell.toString().trim())
                        cell.setLength(0)
                        if (currentRow.any { it.isNotEmpty() }) {
                            rows.add(currentRow.toList())
                        }
                        currentRow.clear()
                    }
                    '\n' -> {
                        currentRow.add(cell.toString().trim())
                        cell.setLength(0)
                        if (currentRow.any { it.isNotEmpty() }) {
                            rows.add(currentRow.toList())
                        }
                        currentRow.clear()
                    }
                    else -> cell.append(ch)
                }
            }
            i++
        }
        if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(cell.toString().trim())
            if (currentRow.any { it.isNotEmpty() }) {
                rows.add(currentRow.toList())
            }
        }
        return rows
    }

    fun inferColumnMapping(headers: List<String>): Pair<CsvColumnMapping, Boolean> {
        val normalized = headers.map {
            it.trim().lowercase(Locale.ROOT).replace(" ", "_").replace("-", "_")
        }
        val aliases = mapOf(
            AdminTemplateField.LISTING_CODE to listOf("listing_code", "source_reference", "ref_code", "reference", "ref", "code", "id", "listing_id"),
            AdminTemplateField.TITLE to listOf("title", "heading", "property_title", "name"),
            AdminTemplateField.PURPOSE to listOf("purpose", "transaction", "listing_for", "rent_or_sale", "type"),
            AdminTemplateField.PROPERTY_TYPE to listOf("property_type", "category", "property_category"),
            AdminTemplateField.BHK to listOf("bhk", "bhk_mentioned", "configuration", "bhk_type", "rooms"),
            AdminTemplateField.PRICE to listOf("price", "rent_amount_inr_candidate", "monthly_rent_inr", "monthly_rent", "rent_amount", "rent", "rate", "amount", "asking_price"),
            AdminTemplateField.DEPOSIT to listOf("deposit", "security_deposit"),
            AdminTemplateField.AREA_SQFT to listOf("area_sqft", "area", "sqft", "carpet_area", "size"),
            AdminTemplateField.FURNISHING to listOf("furnishing", "furnished", "furnishing_status"),
            AdminTemplateField.FLOOR to listOf("floor", "floor_label", "floor_no"),
            AdminTemplateField.LOCALITY to listOf("locality", "area_mentions", "area_name", "location", "sector", "neighborhood"),
            AdminTemplateField.CITY to listOf("city", "town"),
            AdminTemplateField.AVAILABLE_FROM to listOf("available_from", "availability_date", "possession", "move_in", "availability"),
            AdminTemplateField.DESCRIPTION to listOf("description", "raw_message_text", "message_text", "raw_message", "details", "remarks", "about"),
            AdminTemplateField.PHOTO_URLS to listOf("photo_urls", "photos", "images", "image_urls"),
            AdminTemplateField.OWNER_NAME to listOf("owner_name", "contact_name", "sender_name", "sender", "owner", "landlord"),
            AdminTemplateField.OWNER_PHONE to listOf("owner_phone", "phone", "mobile", "phone_number", "contact_number", "contact")
        )
        val usedIndices = mutableSetOf<Int>()
        val resultMap = mutableMapOf<AdminTemplateField, Int?>()
        for (field in AdminTemplateField.entries) {
            val idx = aliases[field].orEmpty().firstNotNullOfOrNull { alias ->
                normalized.withIndex().firstOrNull { (i, h) -> i !in usedIndices && h == alias }?.index
            }
            if (idx != null) usedIndices.add(idx)
            resultMap[field] = idx
        }
        val expectedExact = AdminTemplateField.entries.map { it.headerKey }
        val exactMatch = normalized == expectedExact
        val hasCoreMapped = resultMap[AdminTemplateField.PRICE] != null &&
            resultMap[AdminTemplateField.LOCALITY] != null &&
            resultMap[AdminTemplateField.CITY] != null
        val needsManualMapping = !exactMatch && !hasCoreMapped
        return CsvColumnMapping(resultMap) to needsManualMapping
    }

    fun parseCsvDocument(fileName: String, csvText: String): ParsedCsvDocument {
        val table = parseRfc4180Csv(csvText)
        if (table.isEmpty()) {
            return ParsedCsvDocument(
                fileName = fileName,
                headers = emptyList(),
                rows = emptyList(),
                mapping = CsvColumnMapping(emptyMap()),
                needsManualMapping = false
            )
        }
        val headers = table.first()
        val dataRows = table.drop(1)
        val (mapping, needsManual) = inferColumnMapping(headers)
        return ParsedCsvDocument(
            fileName = fileName,
            headers = headers,
            rows = dataRows,
            mapping = mapping,
            needsManualMapping = needsManual
        )
    }

    fun parsePurpose(raw: String): String {
        val lower = raw.trim().lowercase(Locale.ROOT)
        return when {
            lower == "sale" || lower == "buy" || lower == "sell" || lower == "resale" || lower == "purchase" -> "sale"
            lower == "rent" || lower == "rental" || lower == "lease" || lower == "let" || lower == "pg" -> "rent"
            else -> ""
        }
    }

    fun parseCategory(raw: String): PropertyCategory? {
        val lower = raw.trim().lowercase(Locale.ROOT)
        if (lower.isBlank()) return null
        return enumValues<PropertyCategory>().firstOrNull {
            it.name.equals(raw.trim(), ignoreCase = true) || it.label.equals(raw.trim(), ignoreCase = true)
        } ?: when {
            "flatmate" in lower || "roommate" in lower -> PropertyCategory.FLATMATE_SHARE
            "pg" in lower || "paying guest" in lower -> PropertyCategory.PG_COLIVING
            "hostel" in lower -> PropertyCategory.HOSTEL
            "shared" in lower || "hall sharing" in lower || "twin" in lower || "triple" in lower -> PropertyCategory.SHARED_ROOM
            "independent" in lower || "villa" in lower || "bungalow" in lower || "house" in lower -> PropertyCategory.INDEPENDENT_HOUSE
            "studio" in lower || "1rk" in lower -> PropertyCategory.STUDIO_APARTMENT
            "single room" in lower || "private room" in lower || "room" in lower -> PropertyCategory.SINGLE_ROOM
            "cowork" in lower -> PropertyCategory.COWORKING
            "office" in lower || "it park" in lower -> PropertyCategory.OFFICE_SPACE
            "shop" in lower || "retail" in lower -> PropertyCategory.RETAIL_SHOP
            "showroom" in lower -> PropertyCategory.SHOWROOM
            "warehouse" in lower || "godown" in lower -> PropertyCategory.WAREHOUSE
            "flat" in lower || "apartment" in lower || "bhk" in lower || "residential" in lower -> PropertyCategory.RESIDENTIAL_FLAT
            else -> null
        }
    }

    fun parseBhk(raw: String): BhkType {
        val lower = raw.trim().lowercase(Locale.ROOT).replace(" ", "")
        return when {
            "1rk" in lower || "rk" == lower || "studio" in lower -> BhkType.RK_1
            "1bhk" in lower || lower == "1" -> BhkType.BHK_1
            "2bhk" in lower || lower == "2" -> BhkType.BHK_2
            "3bhk" in lower || lower == "3" -> BhkType.BHK_3
            "4bhk" in lower || "5bhk" in lower || lower == "4" || "4+" in lower -> BhkType.BHK_4_PLUS
            else -> BhkType.NOT_APPLICABLE
        }
    }

    fun parseFurnishing(raw: String): FurnishingStatus {
        val lower = raw.trim().lowercase(Locale.ROOT)
        return when {
            "full" in lower -> FurnishingStatus.FULLY_FURNISHED
            "semi" in lower -> FurnishingStatus.SEMI_FURNISHED
            "unfurn" in lower || "bare" in lower -> FurnishingStatus.UNFURNISHED
            else -> FurnishingStatus.SEMI_FURNISHED
        }
    }

    fun buildReviewRowsFromCsv(
        doc: ParsedCsvDocument,
        mapping: CsvColumnMapping,
        existingProperties: List<PropertyEntity>,
        existingPrivates: Map<String, ListingPrivateEntity>
    ): List<AdminImportReviewRow> {
        val normHeaders = doc.headers.map {
            it.trim().lowercase(Locale.ROOT).replace(" ", "_").replace("-", "_")
        }
        val priceHeaderNorm = mapping.columnIndexByField[AdminTemplateField.PRICE]
            ?.let { normHeaders.getOrNull(it).orEmpty() }
            .orEmpty()
        val messageClassIdx = normHeaders.indexOfFirst { it == "message_class" || it == "classification" }.takeIf { it >= 0 }
        val extractionNoteIdx = normHeaders.indexOfFirst { it == "extraction_note" || it == "notes" || it == "note" }.takeIf { it >= 0 }
        val brokerageIdx = normHeaders.indexOfFirst { it == "brokerage" }.takeIf { it >= 0 }
        val sourceGroupIdx = normHeaders.indexOfFirst { it == "source_group" || it == "group" || it == "group_name" }.takeIf { it >= 0 }
        val postedAtIdx = normHeaders.indexOfFirst { it == "posted_at" || it == "date" || it == "message_date" }.takeIf { it >= 0 }
        val rawMsgIdx = normHeaders.indexOfFirst { it == "raw_message_text" || it == "raw_message" }.takeIf { it >= 0 }

        fun cell(row: List<String>, field: AdminTemplateField): String {
            val idx = mapping.columnIndexByField[field] ?: return ""
            return row.getOrNull(idx)?.trim().orEmpty()
        }

        fun extra(row: List<String>, idx: Int?): String =
            if (idx != null) row.getOrNull(idx)?.trim().orEmpty() else ""

        return doc.rows.mapIndexed { index, row ->
            val rawPrice = cell(row, AdminTemplateField.PRICE)
            val parsedPrice = parseIndianPriceInr(rawPrice)
            val unsurePrice = rawPrice.isNotBlank() && parsedPrice == null
            val messageClass = extra(row, messageClassIdx)
            val rawTitle = cell(row, AdminTemplateField.TITLE)
            val rawDesc = cell(row, AdminTemplateField.DESCRIPTION)
            val rawPurpose = cell(row, AdminTemplateField.PURPOSE)
            val parsedPurpose = parsePurpose(rawPurpose).ifBlank {
                if (mapping.columnIndexByField[AdminTemplateField.PURPOSE] == null) {
                    val combinedLower = "$rawTitle $rawDesc".lowercase(Locale.ROOT)
                    when {
                        "for sale" in combinedLower || "resale" in combinedLower -> "sale"
                        "rent" in priceHeaderNorm ||
                            "rent" in messageClass.lowercase(Locale.ROOT) ||
                            "pg" in messageClass.lowercase(Locale.ROOT) ||
                            "flatmate" in messageClass.lowercase(Locale.ROOT) ||
                            "available" in messageClass.lowercase(Locale.ROOT) -> "rent"
                        else -> ""
                    }
                } else {
                    ""
                }
            }
            val rawPropType = cell(row, AdminTemplateField.PROPERTY_TYPE)
            val parsedCat = parseCategory(rawPropType) ?: parseCategory(messageClass)
            val bhk = parseBhk(cell(row, AdminTemplateField.BHK))
            val deposit = parseIndianPriceInr(cell(row, AdminTemplateField.DEPOSIT)) ?: 0L
            val area = cell(row, AdminTemplateField.AREA_SQFT).filter(Char::isDigit).toIntOrNull() ?: 0
            val furnishing = parseFurnishing(cell(row, AdminTemplateField.FURNISHING))
            val locality = cell(row, AdminTemplateField.LOCALITY)
            val city = cell(row, AdminTemplateField.CITY)
            val cleanTitle = stripPhoneNumbersForPublicText(rawTitle).ifBlank {
                listOfNotNull(
                    bhk.takeIf { it != BhkType.NOT_APPLICABLE }?.shortLabel,
                    parsedCat?.shortLabel,
                    locality.takeIf { it.isNotBlank() }?.let { "in $it" }
                ).joinToString(" ").ifBlank { "Property Listing" }
            }
            val brokerageText = extra(row, brokerageIdx)
            val cleanDescBase = stripPhoneNumbersForPublicText(rawDesc)
            val cleanDesc = if (brokerageText.isNotBlank() &&
                !brokerageText.equals("Ask poster", ignoreCase = true) &&
                !cleanDescBase.contains(brokerageText, ignoreCase = true)
            ) {
                if (cleanDescBase.isBlank()) brokerageText else "$cleanDescBase • $brokerageText"
            } else {
                cleanDescBase
            }
            val photos = cell(row, AdminTemplateField.PHOTO_URLS)
                .split("|", ",")
                .map { it.trim() }
                .filter { it.startsWith("https://") || it.startsWith("http://") || it.startsWith("drawable:") }
                .joinToString(",")
            val extractionNote = extra(row, extractionNoteIdx)
            val sourceGroup = extra(row, sourceGroupIdx)
            val postedAt = extra(row, postedAtIdx)
            val rawMsg = extra(row, rawMsgIdx).ifBlank { rawDesc }
            val formattedSourceMsg = buildString {
                if (postedAt.isNotBlank()) append("[$postedAt] ")
                if (sourceGroup.isNotBlank()) append("($sourceGroup) ")
                if (rawMsg.isNotBlank()) append(rawMsg)
                else append("CSV Row #${index + 2} (${doc.fileName}): ${row.joinToString(" | ")}")
            }.trim()

            val baseRow = AdminImportReviewRow(
                sourceKind = AdminImportSourceKind.CSV,
                rowLabel = "CSV Row #${index + 2}",
                listingCode = cell(row, AdminTemplateField.LISTING_CODE),
                title = cleanTitle,
                purpose = parsedPurpose,
                category = parsedCat ?: PropertyCategory.RESIDENTIAL_FLAT,
                propertyTypeInput = parsedCat?.label ?: rawPropType,
                bhk = bhk,
                priceInr = parsedPrice ?: 0L,
                unsurePrice = unsurePrice,
                depositInr = deposit,
                areaSqFt = area,
                furnishing = furnishing,
                floor = cell(row, AdminTemplateField.FLOOR),
                locality = locality,
                city = city,
                availableFrom = cell(row, AdminTemplateField.AVAILABLE_FROM),
                description = cleanDesc,
                photoUrlsCsv = photos,
                ownerName = cell(row, AdminTemplateField.OWNER_NAME),
                ownerPhone = cell(row, AdminTemplateField.OWNER_PHONE),
                sourceMessage = formattedSourceMsg,
                notes = extractionNote
            )
            evaluateReviewRow(baseRow, existingProperties, existingPrivates).let {
                it.copy(selected = !it.hasRedFlag)
            }
        }
    }

    /**
     * Parses pasted WhatsApp messages or `.txt`/`.zip` chat exports into cleaned multi-line
     * messages, skipping system notices, greetings, and `<Media omitted>`.
     */
    fun extractSourceMessagesFromWhatsAppBytes(
        fileName: String,
        bytes: ByteArray
    ): List<AdminWhatsAppSourceMessage> {
        val lower = fileName.lowercase(Locale.ROOT)
        val texts = mutableListOf<String>()
        if (lower.endsWith(".zip")) {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory && entry.name.lowercase(Locale.ROOT).endsWith(".txt")) {
                        val content = zis.readBytes().toString(Charsets.UTF_8)
                        if (content.isNotBlank()) texts.add(content)
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } else {
            val content = bytes.toString(Charsets.UTF_8)
            if (content.isNotBlank()) texts.add(content)
        }
        return texts.flatMap { parseWhatsAppTextToMessages(it) }
    }

    fun parseWhatsAppTextToMessages(rawText: String): List<AdminWhatsAppSourceMessage> {
        val normalized = rawText.removePrefix("\uFEFF").trim()
        if (normalized.isBlank()) return emptyList()

        val lines = normalized.lines()
        val hasTimestamps = lines.any { WA_ANDROID_OR_IOS_HEADER.containsMatchIn(it) }
        val grouped = mutableListOf<Triple<String, String, StringBuilder>>()

        if (hasTimestamps) {
            for (line in lines) {
                val match = WA_ANDROID_OR_IOS_HEADER.matchEntire(line)
                if (match != null) {
                    val date = match.groupValues[1].ifBlank { match.groupValues[3] }.trim()
                    val sender = match.groupValues[5].trim()
                    val msg = match.groupValues[6]
                    grouped.add(Triple(sender, date, StringBuilder(msg)))
                } else if (WA_SYSTEM_TIMESTAMP_ONLY.containsMatchIn(line)) {
                    // WhatsApp timestamped system event with no sender colon -> skip
                    continue
                } else if (grouped.isNotEmpty()) {
                    grouped.last().third.append('\n').append(line)
                }
            }
        } else {
            // Pasted multi-message text separated by blank lines or message dividers
            val blocks = normalized.split(Regex("""\r?\n\s*\r?\n"""))
                .map { it.trim() }
                .filter { it.isNotBlank() }
            blocks.forEach { block ->
                grouped.add(Triple("", "", StringBuilder(block)))
            }
        }

        val cleaned = mutableListOf<AdminWhatsAppSourceMessage>()
        grouped.forEach { (sender, date, buf) ->
            val text = buf.toString().trim()
            if (!shouldSkipWhatsAppMessage(text)) {
                cleaned.add(
                    AdminWhatsAppSourceMessage(
                        sourceIndex = cleaned.size,
                        senderName = sender,
                        messageDate = date,
                        messageText = text
                    )
                )
            }
        }
        return cleaned
    }

    fun shouldSkipWhatsAppMessage(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.length < 10) {
            val lowerShort = trimmed.lowercase(Locale.ROOT).replace(Regex("""[^\p{L}\p{N}\s]"""), "").trim()
            if (lowerShort.isBlank() || lowerShort in GREETING_WORDS) return true
        }
        if (MEDIA_OMITTED_REGEX.matches(trimmed)) return true
        val lower = trimmed.lowercase(Locale.ROOT)
        if (SYSTEM_SKIP_PHRASES.any { it in lower }) return true
        val alphaNumOnly = lower.replace(Regex("""[^\p{L}\p{N}\s]"""), "").trim()
        if (alphaNumOnly.isBlank() || alphaNumOnly in GREETING_WORDS) return true
        return false
    }

    fun buildReviewRowsFromAi(
        listings: List<AdminAiExtractedListing>,
        sourceMessagesByIndex: Map<Int, AdminWhatsAppSourceMessage>,
        existingProperties: List<PropertyEntity>,
        existingPrivates: Map<String, ListingPrivateEntity>
    ): List<AdminImportReviewRow> {
        return listings.mapIndexed { idx, item ->
            val src = sourceMessagesByIndex[item.sourceIndex]
            val parsedPurpose = parsePurpose(item.purpose)
            val parsedCat = parseCategory(item.propertyType)
            val parsedBhk = parseBhk(item.bhk)
            val parsedFurnishing = parseFurnishing(item.furnishing)
            val cleanTitle = stripPhoneNumbersForPublicText(item.title).ifBlank {
                listOfNotNull(
                    parsedBhk.takeIf { it != BhkType.NOT_APPLICABLE }?.shortLabel,
                    parsedCat?.shortLabel,
                    item.locality.takeIf { it.isNotBlank() }?.let { "in $it" }
                ).joinToString(" ").ifBlank { "WhatsApp Flat #${idx + 1}" }
            }
            val cleanDesc = stripPhoneNumbersForPublicText(item.description)
            val baseRow = AdminImportReviewRow(
                sourceKind = AdminImportSourceKind.WHATSAPP,
                rowLabel = "WA #${idx + 1}",
                listingCode = item.listingCode.trim(),
                title = cleanTitle,
                purpose = parsedPurpose.ifBlank { "rent" },
                category = parsedCat ?: PropertyCategory.RESIDENTIAL_FLAT,
                propertyTypeInput = parsedCat?.label ?: item.propertyType,
                bhk = parsedBhk,
                priceInr = item.priceInr.coerceAtLeast(0L),
                unsurePrice = item.unsurePrice,
                depositInr = item.depositInr.coerceAtLeast(0L),
                areaSqFt = item.areaSqFt.coerceAtLeast(0),
                furnishing = parsedFurnishing,
                floor = item.floor.trim(),
                locality = item.locality.trim(),
                city = item.city.trim(),
                availableFrom = item.availableFrom.trim(),
                description = cleanDesc,
                photoUrlsCsv = "",
                ownerName = item.ownerName.ifBlank { src?.senderName.orEmpty() },
                ownerPhone = item.ownerPhone.trim(),
                sourceMessage = buildString {
                    if (!src?.messageDate.isNullOrBlank()) append("[${src?.messageDate}] ")
                    if (!src?.senderName.isNullOrBlank()) append("${src?.senderName}: ")
                    append(src?.messageText.orEmpty())
                }.trim(),
                notes = item.notes.trim(),
                extractionNote = if (item.unsurePrice) "Check extracted price" else ""
            )
            evaluateReviewRow(baseRow, existingProperties, existingPrivates).let {
                it.copy(selected = !it.hasRedFlag)
            }
        }
    }

    fun buildRequirementsFromAi(
        requirements: List<AdminAiExtractedRequirement>,
        sourceMessagesByIndex: Map<Int, AdminWhatsAppSourceMessage>
    ): List<AdminImportedRequirementRow> {
        return requirements.map { req ->
            val src = sourceMessagesByIndex[req.sourceIndex]
            AdminImportedRequirementRow(
                seekerName = req.seekerName.ifBlank { src?.senderName.orEmpty() },
                seekerPhone = req.seekerPhone,
                purpose = parsePurpose(req.purpose).ifBlank { "rent" },
                bhkPreference = req.bhkPreference,
                budgetInr = req.budgetInr.coerceAtLeast(0L),
                locality = req.locality,
                city = req.city,
                summary = req.summary.ifBlank { src?.messageText?.take(160).orEmpty() },
                sourceMessage = src?.messageText.orEmpty()
            )
        }
    }

    fun evaluateReviewRow(
        row: AdminImportReviewRow,
        existingProperties: List<PropertyEntity>,
        existingPrivates: Map<String, ListingPrivateEntity>
    ): AdminImportReviewRow {
        val missing = buildList {
            if (parsePurpose(row.purpose).isBlank()) add("purpose")
            if (row.propertyTypeInput.isBlank()) add("propertyType")
            if (row.priceInr <= 0L) add("price")
            if (row.locality.isBlank()) add("locality")
            if (row.city.isBlank()) add("city")
        }

        val cleanCode = row.listingCode.trim()
        val cleanPhone = normalizePhoneDigits(row.ownerPhone)
        val cleanLoc = row.locality.trim().lowercase(Locale.ROOT)

        var dupProp: PropertyEntity? = null
        var dupReason: String? = null

        if (cleanCode.isNotBlank()) {
            dupProp = existingProperties.firstOrNull {
                it.listingCode.trim().equals(cleanCode, ignoreCase = true) && it.listingCode.isNotBlank()
            }
            if (dupProp != null) {
                dupReason = "Same listing_code ($cleanCode)"
            }
        }

        if (dupProp == null && cleanPhone.length >= 10 && cleanLoc.isNotBlank() && row.priceInr > 0L) {
            dupProp = existingProperties.firstOrNull { prop ->
                val priv = existingPrivates[prop.id]
                val propPhone = normalizePhoneDigits(priv?.ownerPhone.orEmpty())
                propPhone == cleanPhone &&
                    prop.locality.trim().lowercase(Locale.ROOT) == cleanLoc &&
                    prop.bhkType == row.bhk &&
                    prop.monthlyRentInr == row.priceInr
            }
            if (dupProp != null) {
                dupReason = "Same owner phone + locality + BHK + price"
            }
        }

        return row.copy(
            missingRequiredFields = missing,
            matchedDuplicatePropertyId = dupProp?.id,
            matchedDuplicateTitle = dupProp?.title,
            duplicateReason = dupReason
        )
    }

    fun buildPropertyAndPrivatePair(
        row: AdminImportReviewRow,
        adminUid: String,
        targetPropertyId: String,
        existingProperty: PropertyEntity? = null,
        existingPrivate: ListingPrivateEntity? = null
    ): Pair<PropertyEntity, ListingPrivateEntity> {
        val now = System.currentTimeMillis()
        val safePurpose = parsePurpose(row.purpose).ifBlank { "rent" }
        val safeCity = row.city.trim().ifBlank { "Bengaluru" }
        val safeLocality = row.locality.trim().ifBlank { safeCity }
        val state = IndiaGeoData.cityToState[safeCity] ?: existingProperty?.state ?: "Karnataka"
        val cleanTitle = stripPhoneNumbersForPublicText(row.title).ifBlank {
            listOfNotNull(
                row.bhk.takeIf { it != BhkType.NOT_APPLICABLE }?.shortLabel,
                row.category.shortLabel,
                "in $safeLocality"
            ).joinToString(" ")
        }.take(150)
        val cleanDescription = stripPhoneNumbersForPublicText(row.description).ifBlank {
            "$cleanTitle in $safeLocality, $safeCity."
        }.take(2000)
        val defaultPhoto = when (row.category) {
            PropertyCategory.RESIDENTIAL_FLAT, PropertyCategory.STUDIO_APARTMENT -> "drawable:img_residential_flat"
            PropertyCategory.INDEPENDENT_HOUSE -> "drawable:img_independent_house"
            PropertyCategory.PG_COLIVING, PropertyCategory.HOSTEL, PropertyCategory.SINGLE_ROOM -> "drawable:img_pg_hostel"
            PropertyCategory.SHARED_ROOM, PropertyCategory.FLATMATE_SHARE, PropertyCategory.COLIVING -> "drawable:img_flatmate_coliving"
            PropertyCategory.WAREHOUSE, PropertyCategory.INDUSTRIAL_SHED, PropertyCategory.FACTORY -> "drawable:img_warehouse_logistics"
            PropertyCategory.RETAIL_SHOP, PropertyCategory.SHOWROOM, PropertyCategory.HOSPITALITY -> "drawable:img_retail_showroom"
            else -> "drawable:img_office_space"
        }
        val cleanPhotos = row.photoUrlsCsv
            .split("|", ",")
            .map { it.trim() }
            .filter { it.startsWith("https://") || it.startsWith("http://") || it.startsWith("drawable:") }
            .joinToString(",")
            .ifBlank { existingProperty?.photoRefsCsv ?: defaultPhoto }

        val property = (existingProperty ?: PropertyEntity(
            id = targetPropertyId,
            ownerUserId = adminUid,
            title = cleanTitle,
            category = row.category,
            description = cleanDescription,
            state = state,
            city = safeCity,
            locality = safeLocality,
            address = "$safeLocality, $safeCity",
            pinCode = "",
            latitude = existingProperty?.latitude ?: 12.9716,
            longitude = existingProperty?.longitude ?: 77.6412,
            carpetAreaSqFt = row.areaSqFt.coerceAtLeast(0),
            builtUpAreaSqFt = 0,
            monthlyRentInr = row.priceInr.coerceAtLeast(0L),
            securityDepositInr = row.depositInr.coerceAtLeast(0L),
            maintenanceInr = 0L,
            floorLabel = row.floor.trim(),
            furnishingStatus = row.furnishing,
            parkingSpaces = 0,
            possessionDate = row.availableFrom.trim().ifBlank { "Immediate" },
            brokerageTerms = "Zero Brokerage",
            amenitiesCsv = "",
            photoRefsCsv = cleanPhotos,
            brokerName = "PropSetu Desk",
            brokerPhoneMasked = "Enquire on PropSetu",
            authorizationStatus = AuthorizationStatus.OWNER_AUTHORIZED,
            listingStatus = ListingStatus.DRAFT,
            bhkType = row.bhk,
            historicalStatus = HistoricalDataStatus.FRESH_CONFIRMED,
            listingCode = row.listingCode.trim(),
            purpose = safePurpose,
            createdAt = now,
            updatedAt = now
        )).copy(
            id = targetPropertyId,
            listingCode = row.listingCode.trim(),
            purpose = safePurpose,
            title = cleanTitle,
            category = row.category,
            description = cleanDescription,
            state = state,
            city = safeCity,
            locality = safeLocality,
            address = "$safeLocality, $safeCity",
            carpetAreaSqFt = row.areaSqFt.coerceAtLeast(0),
            monthlyRentInr = row.priceInr.coerceAtLeast(0L),
            securityDepositInr = row.depositInr.coerceAtLeast(0L),
            floorLabel = row.floor.trim(),
            furnishingStatus = row.furnishing,
            possessionDate = row.availableFrom.trim().ifBlank { "Immediate" },
            photoRefsCsv = cleanPhotos,
            bhkType = row.bhk,
            brokerName = "PropSetu Desk",
            brokerPhoneMasked = "Enquire on PropSetu",
            listingStatus = ListingStatus.DRAFT,
            historicalStatus = HistoricalDataStatus.FRESH_CONFIRMED,
            updatedAt = now
        )

        val priv = ListingPrivateEntity(
            listingId = targetPropertyId,
            ownerName = row.ownerName.trim(),
            ownerPhone = row.ownerPhone.trim(),
            sourceMessage = row.sourceMessage.trim().ifBlank { existingPrivate?.sourceMessage.orEmpty() },
            notes = row.notes.trim().ifBlank { existingPrivate?.notes.orEmpty() },
            createdAt = existingPrivate?.createdAt ?: now,
            updatedAt = now
        )
        return property to priv
    }
}
