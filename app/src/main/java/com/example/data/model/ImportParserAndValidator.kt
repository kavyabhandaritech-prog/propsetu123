package com.example.data.model

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipInputStream
import kotlin.math.abs

data class ParsedImportInput(
    val sourceReference: String,
    val rawText: String,
    val preStructuredRow: Map<String, String> = emptyMap(),
    val originalTimestampMs: Long = 0L,
    val originalDateLabel: String = "",
    val sourceGroupName: String = "",
    val senderName: String = "",
    val attachedImageUris: List<String> = emptyList(),
    val suggestedMessageClass: ImportMessageClass = ImportMessageClass.PROPERTY_AVAILABLE,
    val messageHash: String = ""
)

data class WhatsAppZipExtractResult(
    val messages: List<ParsedImportInput>,
    val groupName: String,
    val extractedPhotoCount: Int
)

data class DuplicateMatchResult(
    val existingProperty: PropertyEntity,
    val score: Int,
    val reason: String,
    val isDifferentBroker: Boolean
)

data class ValidationOutcome(
    val missingFields: List<String>,
    val warnings: List<String>
)

object ImportParserAndValidator {

    private val WHATSAPP_LINE_REGEX = Regex(
        """^(?:\[?(\d{1,2}[/\-.]\d{1,2}[/\-.]\d{2,4}),?\s+(\d{1,2}:\d{2}(?::\d{2})?(?:\s?[apAP][mM])?)\]?\s*[-–]?\s*([^:\n]{1,60}):\s*(.*))$"""
    )
    private val ATTACHED_MEDIA_REGEX = Regex(
        """(?:<attached:\s*([^>]+)>|([\w\-. ]+\.(?:jpg|jpeg|png|webp))\s*\(file attached\))""",
        RegexOption.IGNORE_CASE
    )
    private val INDIAN_MOBILE_REGEX = Regex("""(?<!\d)(?:\+?91[\s-]?)?([6-9]\d{9})(?!\d)""")

    private val SYSTEM_NOISE_PATTERNS = listOf(
        "messages and calls are end-to-end encrypted",
        "<media omitted>",
        "image omitted",
        "video omitted",
        "document omitted",
        "this message was deleted",
        "you deleted this message",
        "created group",
        "added you",
        "joined using this group's invite link",
        "changed the subject",
        "changed this group's icon"
    )

    private const val HISTORICAL_AGE_DAYS_THRESHOLD = 30L
    private const val RECONFIRM_AGE_DAYS_THRESHOLD = 21L

    fun splitPastedAds(rawText: String): List<ParsedImportInput> {
        val cleaned = rawText.replace("\r\n", "\n").trim()
        if (cleaned.isBlank()) return emptyList()
        val blocks = cleaned.split(Regex("""(?:\n\s*---+\s*\n|\n\s*===+\s*\n|\n{3,})"""))
            .map { it.trim() }
            .filter { it.length >= 12 }
        val effective = if (blocks.isNotEmpty()) blocks else listOf(cleaned)
        return effective.take(25).mapIndexed { index, block ->
            ParsedImportInput(
                sourceReference = "Pasted Ad #${index + 1}",
                rawText = block,
                suggestedMessageClass = classifyWhatsAppMessage(block),
                messageHash = computeMessageHash(block)
            )
        }
    }

    fun parseWhatsAppExportText(
        rawText: String,
        fileLabel: String = "WhatsApp Export",
        attachedImagesByName: Map<String, String> = emptyMap(),
        includeIrrelevantForAudit: Boolean = false
    ): List<ParsedImportInput> {
        val lines = rawText.replace("\r\n", "\n").split("\n")
        val groupName = fileLabel.removeSuffix(".txt").removeSuffix(".zip")
            .replace("WhatsApp Chat with ", "", ignoreCase = true)
            .replace("WhatsApp Chat - ", "", ignoreCase = true)
            .trim()
            .ifBlank { "WhatsApp Group" }

        data class GroupedMsg(
            val ref: String,
            val dateLabel: String,
            val timestampMs: Long,
            val sender: String,
            val body: StringBuilder
        )

        val groupedMessages = mutableListOf<GroupedMsg>()

        for (line in lines) {
            val match = WHATSAPP_LINE_REGEX.matchEntire(line.trimEnd())
            if (match != null) {
                val dateStr = match.groupValues[1]
                val timeStr = match.groupValues[2]
                val sender = match.groupValues[3].trim()
                val body = match.groupValues[4].trim()
                val lowerBody = body.lowercase(Locale.ROOT)
                if (SYSTEM_NOISE_PATTERNS.any { lowerBody.contains(it) } || body.isBlank()) {
                    continue
                }
                val ts = parseWhatsAppDateTimeMillis(dateStr, timeStr)
                groupedMessages.add(
                    GroupedMsg(
                        ref = "$groupName • $sender ($dateStr $timeStr)",
                        dateLabel = "$dateStr $timeStr",
                        timestampMs = ts,
                        sender = sender,
                        body = StringBuilder(body)
                    )
                )
            } else if (groupedMessages.isNotEmpty() && line.isNotBlank()) {
                val lowerLine = line.lowercase(Locale.ROOT)
                if (SYSTEM_NOISE_PATTERNS.none { lowerLine.contains(it) }) {
                    groupedMessages.last().body.append("\n").append(line.trimEnd())
                }
            }
        }

        if (groupedMessages.isEmpty()) {
            return splitPastedAds(rawText).mapIndexed { idx, item ->
                item.copy(
                    sourceReference = "$groupName • Block #${idx + 1}",
                    sourceGroupName = groupName
                )
            }
        }

        return groupedMessages
            .map { g -> g to g.body.toString().trim() }
            .mapNotNull { (g, msg) ->
                if (msg.length < 15) return@mapNotNull null
                val msgClass = classifyWhatsAppMessage(msg)
                if (!includeIrrelevantForAudit && msgClass == ImportMessageClass.IRRELEVANT) {
                    return@mapNotNull null
                }
                val attachedFiles = ATTACHED_MEDIA_REGEX.findAll(msg).mapNotNull { m ->
                    val fname = (m.groupValues[1].ifBlank { m.groupValues[2] }).trim()
                    attachedImagesByName.entries.firstOrNull { (k, _) ->
                        k.equals(fname, ignoreCase = true) || k.endsWith(fname, ignoreCase = true)
                    }?.value
                }.distinct().toList()

                ParsedImportInput(
                    sourceReference = g.ref,
                    rawText = msg,
                    originalTimestampMs = g.timestampMs,
                    originalDateLabel = g.dateLabel,
                    sourceGroupName = groupName,
                    senderName = g.sender,
                    attachedImageUris = attachedFiles,
                    suggestedMessageClass = msgClass,
                    messageHash = computeMessageHash(msg)
                )
            }
            .take(50)
    }

    fun parseWhatsAppZipStream(
        inputStream: InputStream,
        attachmentOutputDir: File,
        fileLabel: String = "WhatsApp Export.zip"
    ): WhatsAppZipExtractResult {
        if (!attachmentOutputDir.exists()) {
            attachmentOutputDir.mkdirs()
        }
        val chatTexts = mutableListOf<Pair<String, String>>()
        val imagePathsByName = mutableMapOf<String, String>()
        val canonicalDir = attachmentOutputDir.canonicalPath + File.separator

        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val safeName = File(entry.name).name
                    val lower = safeName.lowercase(Locale.ROOT)
                    when {
                        lower.endsWith(".txt") -> {
                            val text = zip.readBytes().toString(Charsets.UTF_8)
                            chatTexts.add(safeName to text)
                        }
                        lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp") -> {
                            val destFile = File(attachmentOutputDir, safeName)
                            if (destFile.canonicalPath.startsWith(canonicalDir)) {
                                FileOutputStream(destFile).use { out ->
                                    zip.copyTo(out)
                                }
                                imagePathsByName[safeName] = "file://${destFile.absolutePath}"
                            }
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val groupName = fileLabel.removeSuffix(".zip")
            .replace("WhatsApp Chat with ", "", ignoreCase = true)
            .replace("WhatsApp Chat - ", "", ignoreCase = true)
            .trim()
            .ifBlank { "WhatsApp Zip Group" }

        val combinedMessages = chatTexts.flatMap { (txtName, txtContent) ->
            val label = if (txtName.equals("_chat.txt", true)) groupName else "$groupName • ${txtName.removeSuffix(".txt")}"
            parseWhatsAppExportText(
                rawText = txtContent,
                fileLabel = label,
                attachedImagesByName = imagePathsByName,
                includeIrrelevantForAudit = true
            )
        }

        return WhatsAppZipExtractResult(
            messages = combinedMessages,
            groupName = groupName,
            extractedPhotoCount = imagePathsByName.size
        )
    }

    fun classifyWhatsAppMessage(raw: String): ImportMessageClass {
        val lower = raw.lowercase(Locale.ROOT)
        val hasRealEstateSignal = listOf(
            "bhk", "1rk", "flat", "apartment", "house", "villa", "room", "pg", "hostel",
            "co-living", "coliving", "flatmate", "roommate", "rent", "deposit", "sqft",
            "sq.ft", "broker", "brokerage", "kiraya", "kiraye", "makaan", "कमरा", "फ्लैट",
            "किराया", "पीजी", "रूममेट", "office", "shop", "showroom", "warehouse", "godown"
        ).any { lower.contains(it) }

        if (!hasRealEstateSignal) return ImportMessageClass.IRRELEVANT

        return when {
            listOf("flatmate", "roommate", "replacement", "sharing partner", "need a male flatmate", "need a female flatmate", "looking for flatmate", "रूममेट")
                .any { lower.contains(it) } -> ImportMessageClass.FLATMATE_WANTED
            listOf("pg ", "p.g.", "paying guest", "hostel", "co-living", "coliving", "meals included", "twin sharing", "triple sharing", "पीजी", "हॉस्टल")
                .any { lower.contains(it) } -> ImportMessageClass.PG_HOSTEL_LISTING
            listOf("looking for", "wanted", "needed", "required", "requirement", "chahiye", "चाहिए", "searching for", "tenant looking")
                .any { lower.contains(it) } && !lower.contains("available for rent") && !lower.contains("available immediately") ->
                ImportMessageClass.TENANT_LOOKING
            listOf("single room", "private room", "1 room available", "room available", "shared room", "attached bath room")
                .any { lower.contains(it) } -> ImportMessageClass.ROOM_AVAILABLE
            listOf("broker inventory", "direct broker", "side by side", "co-broke", "mandate", "multiple options", "inventory list", "1.")
                .any { lower.contains(it) } && lower.lines().count { it.contains("bhk", true) || it.contains("rent", true) } >= 2 ->
                ImportMessageClass.BROKER_INVENTORY
            else -> ImportMessageClass.PROPERTY_AVAILABLE
        }
    }

    fun evaluateHistoricalStatus(
        originalTimestampMs: Long,
        rawText: String = "",
        availabilityDate: String = "",
        nowMs: Long = System.currentTimeMillis()
    ): HistoricalDataStatus {
        val dayMs = 86_400_000L
        if (originalTimestampMs > 0L) {
            val ageDays = ((nowMs - originalTimestampMs).coerceAtLeast(0L)) / dayMs
            return when {
                ageDays >= HISTORICAL_AGE_DAYS_THRESHOLD -> HistoricalDataStatus.HISTORICAL
                ageDays >= RECONFIRM_AGE_DAYS_THRESHOLD -> HistoricalDataStatus.NEEDS_RECONFIRMATION
                else -> HistoricalDataStatus.FRESH_CONFIRMED
            }
        }
        val combined = "$availabilityDate $rawText".lowercase(Locale.ROOT)
        if (Regex("""\b(201\d|202[0-5])\b""").containsMatchIn(combined) ||
            combined.contains("september") || combined.contains("sep 20") || combined.contains("old post")
        ) {
            return HistoricalDataStatus.HISTORICAL
        }
        return HistoricalDataStatus.NEEDS_RECONFIRMATION
    }

    fun parseWhatsAppDateTimeMillis(dateStr: String, timeStr: String): Long {
        val cleanDate = dateStr.trim().replace(".", "/").replace("-", "/")
        val cleanTime = timeStr.trim().uppercase(Locale.ROOT)
        val combined = "$cleanDate $cleanTime"
        val yearPart = cleanDate.substringAfterLast("/", "")
        val twoDigitPatterns = listOf(
            "dd/MM/yy hh:mm:ss a",
            "dd/MM/yy hh:mm a",
            "dd/MM/yy HH:mm:ss",
            "dd/MM/yy HH:mm",
            "MM/dd/yy hh:mm a"
        )
        val fourDigitPatterns = listOf(
            "dd/MM/yyyy hh:mm:ss a",
            "dd/MM/yyyy hh:mm a",
            "dd/MM/yyyy HH:mm:ss",
            "dd/MM/yyyy HH:mm",
            "MM/dd/yyyy hh:mm a"
        )
        val patterns = if (yearPart.length <= 2) twoDigitPatterns else fourDigitPatterns
        for (p in patterns) {
            try {
                val sdf = SimpleDateFormat(p, Locale.US)
                sdf.timeZone = TimeZone.getTimeZone("Asia/Kolkata")
                sdf.isLenient = false
                val parsed = sdf.parse(combined)
                if (parsed != null && parsed.time > 0L) return parsed.time
            } catch (_: Exception) {
            }
        }
        return 0L
    }

    fun redactPhoneHints(raw: String): String {
        val matches = INDIAN_MOBILE_REGEX.findAll(raw).map { it.groupValues[1] }.distinct().toList()
        if (matches.isEmpty()) return ""
        return matches.joinToString(", ") { digits ->
            "+91 ${digits.take(5)} •••••"
        }
    }

    fun computeMessageHash(raw: String): String {
        val norm = raw.lowercase(Locale.ROOT).replace(Regex("""\s+"""), " ").trim()
        return norm.hashCode().toUInt().toString(16)
    }

    fun parseCsvText(csvText: String, fileLabel: String = "CSV Sheet"): List<ParsedImportInput> {
        val rows = parseRfc4180Csv(csvText)
        if (rows.size < 2) return emptyList()
        val headers = rows.first().map { it.trim().lowercase(Locale.ROOT) }
        return rows.drop(1)
            .filter { row -> row.any { it.isNotBlank() } }
            .take(30)
            .mapIndexed { idx, row ->
                val map = buildMap {
                    headers.forEachIndexed { colIdx, header ->
                        if (header.isNotBlank()) {
                            put(header, row.getOrElse(colIdx) { "" }.trim())
                        }
                    }
                }
                val rawSummary = headers.mapIndexedNotNull { colIdx, header ->
                    val cell = row.getOrElse(colIdx) { "" }.trim()
                    if (header.isNotBlank() && cell.isNotBlank()) "$header: $cell" else null
                }.joinToString(" | ")
                ParsedImportInput(
                    sourceReference = "$fileLabel • Row ${idx + 2}",
                    rawText = rawSummary,
                    preStructuredRow = map,
                    suggestedMessageClass = classifyWhatsAppMessage(rawSummary),
                    messageHash = computeMessageHash(rawSummary)
                )
            }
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

    fun parseXlsxStream(inputStream: InputStream, fileLabel: String = "Excel Sheet"): List<ParsedImportInput> {
        val sharedStrings = mutableListOf<String>()
        var sheetBytes: ByteArray? = null

        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                when {
                    entry.name.equals("xl/sharedStrings.xml", ignoreCase = true) -> {
                        val bytes = zip.readBytes()
                        sharedStrings.addAll(parseSharedStringsXml(bytes))
                    }
                    entry.name.equals("xl/worksheets/sheet1.xml", ignoreCase = true) -> {
                        sheetBytes = zip.readBytes()
                    }
                    sheetBytes == null && entry.name.startsWith("xl/worksheets/sheet", ignoreCase = true) &&
                        entry.name.endsWith(".xml", ignoreCase = true) -> {
                        sheetBytes = zip.readBytes()
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val bytes = sheetBytes ?: return emptyList()
        val rows = parseWorksheetXml(bytes, sharedStrings)
        if (rows.size < 2) return emptyList()
        val headers = rows.first().map { it.trim().lowercase(Locale.ROOT) }
        return rows.drop(1)
            .filter { row -> row.any { it.isNotBlank() } }
            .take(30)
            .mapIndexed { idx, row ->
                val map = buildMap {
                    headers.forEachIndexed { colIdx, header ->
                        if (header.isNotBlank()) {
                            put(header, row.getOrElse(colIdx) { "" }.trim())
                        }
                    }
                }
                val rawSummary = headers.mapIndexedNotNull { colIdx, header ->
                    val cell = row.getOrElse(colIdx) { "" }.trim()
                    if (header.isNotBlank() && cell.isNotBlank()) "$header: $cell" else null
                }.joinToString(" | ")
                ParsedImportInput(
                    sourceReference = "$fileLabel • Row ${idx + 2}",
                    rawText = rawSummary,
                    preStructuredRow = map,
                    suggestedMessageClass = classifyWhatsAppMessage(rawSummary),
                    messageHash = computeMessageHash(rawSummary)
                )
            }
    }

    private fun parseSharedStringsXml(bytes: ByteArray): List<String> {
        val result = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(bytes.inputStream(), "UTF-8")
        var inSi = false
        var inT = false
        val current = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "si" -> { inSi = true; current.clear() }
                        "t" -> if (inSi) inT = true
                    }
                }
                XmlPullParser.TEXT -> if (inSi && inT) current.append(parser.text.orEmpty())
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "t" -> inT = false
                        "si" -> { inSi = false; result.add(current.toString()) }
                    }
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun parseWorksheetXml(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser()
        parser.setInput(bytes.inputStream(), "UTF-8")
        var currentRow = mutableListOf<String>()
        var cellType = ""
        var cellRef = ""
        var inValue = false
        var inInlineT = false
        val valueBuf = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "row" -> currentRow = mutableListOf()
                    "c" -> {
                        cellType = parser.getAttributeValue(null, "t").orEmpty()
                        cellRef = parser.getAttributeValue(null, "r").orEmpty()
                        valueBuf.clear()
                    }
                    "v" -> inValue = true
                    "t" -> inInlineT = true
                }
                XmlPullParser.TEXT -> if (inValue || inInlineT) valueBuf.append(parser.text.orEmpty())
                XmlPullParser.END_TAG -> when (parser.name) {
                    "v" -> inValue = false
                    "t" -> inInlineT = false
                    "c" -> {
                        val rawVal = valueBuf.toString().trim()
                        val resolved = when (cellType) {
                            "s" -> rawVal.toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                            else -> rawVal
                        }
                        val colIdx = columnIndexFromRef(cellRef)
                        while (currentRow.size < colIdx) currentRow.add("")
                        if (colIdx == currentRow.size) currentRow.add(resolved) else currentRow[colIdx] = resolved
                    }
                    "row" -> rows.add(currentRow)
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun columnIndexFromRef(ref: String): Int {
        val letters = ref.takeWhile { it.isLetter() }.uppercase(Locale.ROOT)
        if (letters.isEmpty()) return 0
        var col = 0
        for (ch in letters) {
            col = col * 26 + (ch - 'A' + 1)
        }
        return (col - 1).coerceAtLeast(0)
    }

    fun buildRecordFromStructuredRow(
        batchId: String,
        sourceType: ImportSourceType,
        input: ParsedImportInput,
        submittedByUserId: String,
        submittedByName: String,
        defaultCity: String
    ): PropertyImportRecordEntity {
        val row = input.preStructuredRow
        fun findCol(vararg keys: String): String {
            for (k in keys) {
                row.entries.firstOrNull { (header, _) -> header.contains(k, ignoreCase = true) }
                    ?.value?.takeIf { it.isNotBlank() }?.let { return it }
            }
            return ""
        }

        val catText = findCol("category", "property_type", "type", "space_type")
        val combinedText = "$catText ${input.rawText}"
        val category = inferCategory(combinedText)
        val bhk = inferBhkType(combinedText)
        val city = findCol("city").ifBlank { inferCity(input.rawText, defaultCity) }
        val locality = findCol("locality", "area_name", "location", "micro_market")
        val title = findCol("title", "listing_title", "property_name", "name").ifBlank {
            val bhkPrefix = if (bhk != BhkType.NOT_APPLICABLE) "${bhk.shortLabel} " else ""
            "$bhkPrefix${category.shortLabel} in ${locality.ifBlank { city }}"
        }
        val rent = parseInrAmount(findCol("monthly_rent", "rent", "price", "budget"))
        val deposit = parseInrAmount(findCol("deposit", "security_deposit"))
        val maint = parseInrAmount(findCol("maintenance", "society_charges"))
        val carpet = parseIntDigits(findCol("carpet_area", "carpet", "area_sqft", "sqft", "area"))
        val builtUp = parseIntDigits(findCol("builtup_area", "built_up", "super_area"))
        val floor = findCol("floor")
        val furnishRaw = findCol("furnishing", "furnish")
        val furnishing = when {
            furnishRaw.contains("bare", true) -> FurnishingStatus.BARE_SHELL
            furnishRaw.contains("full", true) -> FurnishingStatus.FULLY_FURNISHED
            furnishRaw.contains("unfurn", true) -> FurnishingStatus.UNFURNISHED
            else -> FurnishingStatus.SEMI_FURNISHED
        }
        val amenities = findCol("amenities", "facilities")
        val brokerage = findCol("brokerage", "commission", "terms")
        val availability = findCol("availability", "possession", "available_from")
        val address = findCol("address", "building", "street")
        val pin = findCol("pin", "pincode", "postal").filter(Char::isDigit).take(6)
        val contact = redactPhoneHints(findCol("contact", "phone", "mobile", "owner_phone").ifBlank { input.rawText })
        val historical = evaluateHistoricalStatus(input.originalTimestampMs, input.rawText, availability)

        return PropertyImportRecordEntity(
            id = "imp_${java.util.UUID.randomUUID().toString().take(8)}",
            batchId = batchId,
            sourceType = sourceType,
            sourceReference = input.sourceReference,
            rawAdvertisementText = input.rawText,
            submittedByUserId = submittedByUserId,
            submittedByName = submittedByName,
            title = title,
            category = category,
            bhkType = bhk,
            hasAc = combinedText.contains("ac", true) || combinedText.contains("air condition", true),
            hasKitchen = combinedText.contains("kitchen", true) || category in listOf(PropertyCategory.RESIDENTIAL_FLAT, PropertyCategory.INDEPENDENT_HOUSE),
            roomSharingType = inferRoomSharingType(combinedText, category),
            messageClass = input.suggestedMessageClass,
            sourceGroupName = input.sourceGroupName,
            originalMessageTimestampMs = input.originalTimestampMs,
            originalMessageDate = input.originalDateLabel,
            extractionConfidence = 82,
            historicalStatus = historical,
            publishingPermissionStatus = PublishingPermissionStatus.PRIVATE_REDACTED,
            whatsappMediaAttachedCsv = input.attachedImageUris.joinToString(","),
            duplicateMessageHash = input.messageHash,
            city = city,
            locality = locality,
            address = address,
            pinCode = pin,
            carpetAreaSqFt = carpet,
            builtUpAreaSqFt = builtUp,
            monthlyRentInr = rent,
            securityDepositInr = deposit,
            maintenanceInr = maint,
            floorLabel = floor,
            furnishingStatus = furnishing,
            amenitiesCsv = amenities,
            brokerageTerms = brokerage,
            availabilityDate = availability,
            extractedContactHint = contact,
            auditHistory = "Imported from ${input.sourceReference} by $submittedByName"
        )
    }

    fun inferBhkType(text: String): BhkType {
        val lower = text.lowercase(Locale.ROOT)
        return when {
            Regex("""\b4\s*\+?\s*bhk\b|\b5\s*bhk\b""").containsMatchIn(lower) -> BhkType.BHK_4_PLUS
            Regex("""\b3\s*bhk\b""").containsMatchIn(lower) -> BhkType.BHK_3
            Regex("""\b2\s*bhk\b""").containsMatchIn(lower) -> BhkType.BHK_2
            Regex("""\b1\s*bhk\b""").containsMatchIn(lower) -> BhkType.BHK_1
            Regex("""\b1\s*rk\b|\bstudio\b""").containsMatchIn(lower) -> BhkType.RK_1
            else -> BhkType.NOT_APPLICABLE
        }
    }

    fun inferRoomSharingType(text: String, category: PropertyCategory): RoomSharingType {
        val lower = text.lowercase(Locale.ROOT)
        return when {
            "triple" in lower || "3 sharing" in lower || "3-sharing" in lower -> RoomSharingType.TRIPLE_SHARING
            "twin" in lower || "double sharing" in lower || "2 sharing" in lower || category == PropertyCategory.SHARED_ROOM -> RoomSharingType.TWIN_SHARING
            "private room" in lower || "single room" in lower || category in listOf(PropertyCategory.SINGLE_ROOM, PropertyCategory.FLATMATE_SHARE) -> RoomSharingType.PRIVATE_ROOM
            else -> RoomSharingType.ENTIRE_HOME
        }
    }

    fun inferCategory(text: String): PropertyCategory {
        val lower = text.lowercase(Locale.ROOT)
        return when {
            "flatmate" in lower || "roommate" in lower || "replacement" in lower || "रूममेट" in lower -> PropertyCategory.FLATMATE_SHARE
            "co-living" in lower || "coliving" in lower -> PropertyCategory.COLIVING
            "hostel" in lower || "हॉस्टल" in lower -> PropertyCategory.HOSTEL
            "pg" in lower || "paying guest" in lower || "पीजी" in lower -> PropertyCategory.PG_COLIVING
            "studio" in lower || "1rk" in lower || "1 rk" in lower -> PropertyCategory.STUDIO_APARTMENT
            "shared room" in lower || "twin sharing" in lower -> PropertyCategory.SHARED_ROOM
            "single room" in lower || "private room" in lower -> PropertyCategory.SINGLE_ROOM
            "villa" in lower || "independent house" in lower || "kothi" in lower || "मकान" in lower -> PropertyCategory.INDEPENDENT_HOUSE
            "flat" in lower || "bhk" in lower || "apartment" in lower || "फ्लैट" in lower -> PropertyCategory.RESIDENTIAL_FLAT
            "warehouse" in lower || "godown" in lower || "गोदाम" in lower -> PropertyCategory.WAREHOUSE
            "industrial shed" in lower || "shed" in lower || "शेड" in lower -> PropertyCategory.INDUSTRIAL_SHED
            "factory" in lower || "manufacturing" in lower || "फैक्ट्री" in lower -> PropertyCategory.FACTORY
            "showroom" in lower || "शोरूम" in lower -> PropertyCategory.SHOWROOM
            "retail" in lower || "shop" in lower || "dukaan" in lower || "dukan" in lower || "दुकान" in lower -> PropertyCategory.RETAIL_SHOP
            "coworking" in lower || "co-working" in lower -> PropertyCategory.COWORKING
            "building" in lower || "tower" in lower || "इमारत" in lower -> PropertyCategory.COMMERCIAL_BUILDING
            "clinic" in lower || "hospital" in lower || "diagnostic" in lower || "क्लिनिक" in lower -> PropertyCategory.HEALTHCARE
            "restaurant" in lower || "cafe" in lower || "hotel" in lower || "रेस्टोरेंट" in lower -> PropertyCategory.HOSPITALITY
            "school" in lower || "institute" in lower || "coaching" in lower || "कोचिंग" in lower -> PropertyCategory.INSTITUTIONAL
            "office" in lower || "ऑफिस" in lower -> PropertyCategory.OFFICE_SPACE
            else -> PropertyCategory.RESIDENTIAL_FLAT
        }
    }

    fun inferCity(text: String, defaultCity: String): String {
        for (city in IndiaGeoData.majorCities) {
            if (text.contains(city, ignoreCase = true)) return city
        }
        if (text.contains("delhi", ignoreCase = true) || text.contains("ncr", ignoreCase = true) || text.contains("दिल्ली")) return "New Delhi"
        if (text.contains("bangalore", ignoreCase = true) || text.contains("बेंगलुरु")) return "Bengaluru"
        if (text.contains("gurgaon", ignoreCase = true) || text.contains("गुरुग्राम")) return "Gurugram"
        if (text.contains("bombay", ignoreCase = true) || text.contains("मुंबई")) return "Mumbai"
        if (text.contains("पुणे")) return "Pune"
        if (text.contains("हैदराबाद")) return "Hyderabad"
        if (text.contains("चेन्नई")) return "Chennai"
        return defaultCity.ifBlank { "Bengaluru" }
    }

    fun parseInrAmount(raw: String): Long {
        if (raw.isBlank()) return 0L
        val lower = raw.lowercase(Locale.ROOT).replace(",", "").trim()
        val numMatch = Regex("""(\d+(?:\.\d+)?)""").find(lower) ?: return 0L
        val num = numMatch.groupValues[1].toDoubleOrNull() ?: return 0L
        return when {
            "cr" in lower || "crore" in lower || "करोड़" in lower || "करोड" in lower -> (num * 10_000_000.0).toLong()
            "lac" in lower || "lakh" in lower || "लाख" in lower || Regex("""\d\s*l\b""").containsMatchIn(lower) -> (num * 100_000.0).toLong()
            Regex("""\d\s*k\b""").containsMatchIn(lower) || "हजार" in lower || "हज़ार" in lower -> (num * 1_000.0).toLong()
            else -> num.toLong()
        }
    }

    fun parseIntDigits(raw: String): Int {
        val cleaned = raw.replace(",", "").trim()
        return Regex("""(\d+)""").find(cleaned)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    }

    fun validateImportedRecord(record: PropertyImportRecordEntity): ValidationOutcome {
        val missing = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        if (record.title.trim().length < 5) missing.add("Title")
        if (record.city.isBlank()) missing.add("City")
        if (record.locality.isBlank()) missing.add("Locality")
        if (record.category.isResidential && record.bhkType == BhkType.NOT_APPLICABLE &&
            record.category in listOf(PropertyCategory.RESIDENTIAL_FLAT, PropertyCategory.INDEPENDENT_HOUSE)
        ) {
            missing.add("BHK Config")
        }
        if (record.carpetAreaSqFt <= 0 && !record.category.isResidential) missing.add("Carpet Area")
        if (record.monthlyRentInr <= 0L) missing.add("Monthly Rent")
        if (record.securityDepositInr <= 0L) missing.add("Security Deposit")
        if (record.brokerageTerms.isBlank()) missing.add("Brokerage Terms")
        if (record.availabilityDate.isBlank()) missing.add("Availability Date")
        if (!IndiaFormatting.isValidIndianPinCode(record.pinCode)) missing.add("6-digit PIN Code")

        if (record.historicalStatus == HistoricalDataStatus.HISTORICAL) {
            warnings.add("Historical record (${record.originalMessageDate.ifBlank { "Past Date" }}) — NEVER displayed as live availability until owner/broker re-confirms.")
        } else if (record.historicalStatus == HistoricalDataStatus.NEEDS_RECONFIRMATION) {
            warnings.add("Message older than 21 days — verify fresh availability before publishing.")
        }

        if (record.carpetAreaSqFt > 0 && record.builtUpAreaSqFt > 0 && record.carpetAreaSqFt > record.builtUpAreaSqFt) {
            warnings.add("Carpet area (${record.carpetAreaSqFt} sq.ft.) exceeds built-up area (${record.builtUpAreaSqFt} sq.ft.) — please correct.")
        }

        if (record.carpetAreaSqFt > 0 && record.monthlyRentInr > 0L && !record.category.isResidential) {
            val rate = record.monthlyRentInr / record.carpetAreaSqFt
            if (rate < 10L) {
                warnings.add("Monthly rent (${IndiaFormatting.formatInrCompact(record.monthlyRentInr)}) is unusually low for ${record.carpetAreaSqFt} sq.ft. (₹$rate/sq.ft.).")
            }
        }

        if (record.securityDepositInr > 0L && record.monthlyRentInr > 0L) {
            if (record.securityDepositInr > record.monthlyRentInr * 15L) {
                warnings.add("Security deposit exceeds 15 months rent — verify deposit figure.")
            }
        }

        if (record.sourceType == ImportSourceType.IMAGE_BROCHURE) {
            warnings.add("Image extraction only reads visible text — never assume ownership or live availability without mandate confirmation.")
        }

        if (record.whatsappMediaAttachedCsv.isNotBlank() && !record.contactPhotoConsentConfirmed) {
            warnings.add("Private WhatsApp chat photos attached — keep private until owner/broker consent is confirmed.")
        }

        return ValidationOutcome(missingFields = missing, warnings = warnings)
    }

    fun detectBestDuplicate(
        record: PropertyImportRecordEntity,
        existingProperties: List<PropertyEntity>,
        existingImports: List<PropertyImportRecordEntity> = emptyList()
    ): DuplicateMatchResult? {
        if (record.duplicateMessageHash.isNotBlank()) {
            val dupMsg = existingImports.firstOrNull {
                it.id != record.id && it.duplicateMessageHash == record.duplicateMessageHash
            }
            if (dupMsg != null) {
                // Keep property duplicate check below as primary for property linking, or surface if no property match
            }
        }
        if (record.city.isBlank() || record.monthlyRentInr <= 0L) return null

        val candidatePhotos = record.photoRefsCsv.split(",")
            .map { it.trim() }.filter { it.isNotEmpty() }.toSet()

        var best: DuplicateMatchResult? = null
        for (prop in existingProperties) {
            if (prop.listingStatus == ListingStatus.ARCHIVED) continue
            if (prop.id == record.linkedPropertyId) continue

            var score = 0
            val reasons = mutableListOf<String>()

            val sameCity = prop.city.equals(record.city, ignoreCase = true)
            val sameLocality = record.locality.isNotBlank() && (
                prop.locality.equals(record.locality, ignoreCase = true) ||
                    prop.locality.contains(record.locality, ignoreCase = true) ||
                    record.locality.contains(prop.locality, ignoreCase = true)
                )
            if (sameCity && sameLocality) {
                score += 35
                reasons.add("Same city & locality (${prop.locality})")
            } else if (sameCity) {
                score += 10
            } else {
                continue
            }

            if (prop.category == record.category) {
                score += 20
                reasons.add("Same type (${prop.category.shortLabel})")
            }

            if (record.carpetAreaSqFt > 0 && prop.carpetAreaSqFt > 0) {
                val areaDiff = abs(prop.carpetAreaSqFt - record.carpetAreaSqFt)
                val areaTol = (record.carpetAreaSqFt * 0.12).toInt().coerceAtLeast(80)
                if (areaDiff <= areaTol) {
                    score += 20
                    reasons.add("Area within 12% (${prop.carpetAreaSqFt} sq.ft.)")
                }
            } else if (record.bhkType != BhkType.NOT_APPLICABLE && prop.bhkType == record.bhkType) {
                score += 20
                reasons.add("Same ${prop.bhkType.shortLabel}")
            }

            val rentDiff = abs(prop.monthlyRentInr - record.monthlyRentInr)
            val rentTol = (record.monthlyRentInr * 0.15).toLong().coerceAtLeast(3_000L)
            if (rentDiff <= rentTol) {
                score += 15
                reasons.add("Rent within 15% (${IndiaFormatting.formatInrCompact(prop.monthlyRentInr)})")
            }

            val propPhotos = prop.photoRefsCsv.split(",")
                .map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            if (candidatePhotos.isNotEmpty() && candidatePhotos.intersect(propPhotos).isNotEmpty()) {
                score += 15
                reasons.add("Matching photograph reference")
            }

            if (score >= 60 && (best == null || score > best.score)) {
                val crossBroker = prop.ownerUserId != record.submittedByUserId
                best = DuplicateMatchResult(
                    existingProperty = prop,
                    score = score.coerceAtMost(100),
                    reason = reasons.joinToString(" • "),
                    isDifferentBroker = crossBroker
                )
            }
        }
        return best
    }

    fun enrichWithValidationAndDuplicates(
        record: PropertyImportRecordEntity,
        existingProperties: List<PropertyEntity>,
        existingImports: List<PropertyImportRecordEntity> = emptyList()
    ): PropertyImportRecordEntity {
        val validation = validateImportedRecord(record)
        val dup = detectBestDuplicate(record, existingProperties, existingImports)
        val dupMsgMatch = if (dup == null && record.duplicateMessageHash.isNotBlank()) {
            existingImports.firstOrNull { it.id != record.id && it.duplicateMessageHash == record.duplicateMessageHash }
        } else null

        return record.copy(
            missingFieldsCsv = validation.missingFields.joinToString(", "),
            validationWarningsCsv = validation.warnings.joinToString("\n"),
            potentialDuplicatePropertyId = dup?.existingProperty?.id ?: "",
            potentialDuplicateTitle = dup?.existingProperty?.title ?: (dupMsgMatch?.title?.let { "Duplicate Chat Ad: $it" } ?: ""),
            potentialDuplicateOwnerId = dup?.existingProperty?.ownerUserId ?: "",
            potentialDuplicateScore = dup?.score ?: if (dupMsgMatch != null) 90 else 0,
            duplicateMatchReason = when {
                dup != null -> {
                    val crossLabel = if (dup.isDifferentBroker) "Different broker listing (never auto-merged) — " else "Your existing listing — "
                    crossLabel + dup.reason
                }
                dupMsgMatch != null -> "Identical message already imported in batch (${dupMsgMatch.sourceReference})"
                else -> ""
            }
        )
    }
}
