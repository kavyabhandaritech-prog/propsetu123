package com.example.data.model

import java.util.Locale
import kotlin.math.abs

enum class DuplicateMatchKind(val label: String) {
    NONE("No match"),
    CERTAIN_CODE("Same listing code"),
    CERTAIN_HASH("Exact same message"),
    PROBABLE("Maybe duplicate")
}

enum class RentBasis(val label: String, val shortLabel: String) {
    UNKNOWN("Not stated", ""),
    PER_PERSON("per person", "per person"),
    PER_ROOM("per room", "per room"),
    WHOLE_FLAT("whole flat", "whole flat");

    companion object {
        fun fromRawOrText(rawBasis: String, text: String, category: PropertyCategory? = null): RentBasis {
            val lower = rawBasis.trim().lowercase(Locale.ROOT)
            when {
                lower.contains("person") || lower.contains("bed") || lower.contains("head") || lower.contains("sharing") -> return PER_PERSON
                lower.contains("room") -> return PER_ROOM
                lower.contains("flat") || lower.contains("house") || lower.contains("entire") || lower.contains("whole") || lower.contains("unit") -> return WHOLE_FLAT
            }
            val t = text.lowercase(Locale.ROOT)
            return when {
                t.contains("per person") || t.contains("per bed") || t.contains("pp ") ||
                    t.contains("/person") || t.contains("double sharing") || t.contains("twin sharing") ||
                    t.contains("triple sharing") || t.contains("2 sharing") || t.contains("3 sharing") -> PER_PERSON
                t.contains("per room") || t.contains("/room") || t.contains("single room") ||
                    t.contains("master bedroom") || t.contains("common room") || t.contains("private room") -> PER_ROOM
                t.contains("entire flat") || t.contains("full flat") || t.contains("whole flat") ||
                    t.contains("for family") || t.contains("independent house") -> WHOLE_FLAT
                category == PropertyCategory.PG_COLIVING || category == PropertyCategory.HOSTEL -> PER_PERSON
                category == PropertyCategory.SINGLE_ROOM || category == PropertyCategory.SHARED_ROOM || category == PropertyCategory.FLATMATE_SHARE -> PER_ROOM
                category == PropertyCategory.RESIDENTIAL_FLAT || category == PropertyCategory.INDEPENDENT_HOUSE || category == PropertyCategory.STUDIO_APARTMENT -> WHOLE_FLAT
                else -> UNKNOWN
            }
        }
    }
}

enum class GenderGroup { ANY, MEN, WOMEN }
enum class SharingGroup { UNKNOWN, ENTIRE_HOME, SINGLE, DOUBLE, TRIPLE }
enum class RoomKind { UNKNOWN, FULL_FLAT, MASTER, COMMON, SHARED_ROOM }

data class ListingSignature(
    val id: String,
    val listingCode: String,
    val messageHash: String,
    val sourceFileName: String,
    val city: String,
    val locality: String,
    val bhk: BhkType,
    val listingType: String,
    val rentBasis: RentBasis,
    val monthlyRentInr: Long,
    val securityDepositInr: Long,
    val phones: Set<String>,
    val normalizedText: String,
    val genderGroup: GenderGroup,
    val sharingGroup: SharingGroup,
    val roomKind: RoomKind
)

data class DuplicateAssessment(
    val kind: DuplicateMatchKind,
    val matchedId: String = "",
    val score: Int = 0,
    val reason: String = ""
)

data class SharedDedupePlan(
    val toInsert: List<WhatsAppImportCandidateEntity>,
    val toUpdate: List<WhatsAppImportCandidateEntity>,
    val skippedExactCount: Int,
    val updatedByCodeCount: Int,
    val probableFlaggedCount: Int
)

data class FileImportGroup(
    val fileName: String,
    val dateRangeLabel: String,
    val latestTimestampMs: Long,
    val totalRows: Int,
    val protectedRows: Int,
    val removableRows: Int,
    val candidates: List<WhatsAppImportCandidateEntity>
)

data class CleanupPreviewSummary(
    val keepFileName: String,
    val removeFileName: String,
    val removableRows: List<WhatsAppImportCandidateEntity>,
    val protectedRows: List<WhatsAppImportCandidateEntity>,
    val examples: List<String>
)

data class CleanupExecutionResult(
    val removedCount: Int,
    val keptCount: Int,
    val failedCount: Int,
    val message: String
)

data class PublishConflict(
    val candidate: WhatsAppImportCandidateEntity,
    val existingProperty: PropertyEntity,
    val matchKind: DuplicateMatchKind,
    val reason: String
)

/**
 * Single shared duplicate checker used by:
 * - Single CSV import
 * - Multi-file WhatsApp import
 * - Automatic import pipeline
 * - Publishing against already-public listings
 * - Admin duplicate cleanup screen
 */
object SharedDuplicateChecker {

    private val LISTING_CODE_REGEX = Regex("""\b([A-Z]{2,5}-\d{2,6})\b""")
    private val INDIAN_MOBILE_REGEX = Regex("""(?<!\d)(?:\+?91[\s\-]?)?([6-9]\d{4}[\s\-]?\d{5})(?!\d)""")
    private val STOP_WORDS = setOf(
        "the", "and", "for", "with", "from", "available", "rent", "flat", "room",
        "bhk", "near", "media", "omitted", "please", "contact", "call", "only",
        "this", "that", "have", "are", "per", "month", "monthly", "deposit"
    )

    fun extractListingCode(sourceReference: String): String {
        val trimmed = sourceReference.trim().uppercase(Locale.ROOT)
        return LISTING_CODE_REGEX.find(trimmed)?.groupValues?.get(1).orEmpty()
    }

    fun extractPhones(vararg sources: String): Set<String> = buildSet {
        sources.forEach { src ->
            INDIAN_MOBILE_REGEX.findAll(src).forEach { m ->
                val digits = m.groupValues[1].filter(Char::isDigit).takeLast(10)
                if (digits.length == 10) add(digits)
            }
        }
    }

    fun detectRentBasis(rawText: String, title: String = "", category: PropertyCategory? = null): RentBasis =
        RentBasis.fromRawOrText("", "$title $rawText", category)

    fun detectSharingType(rawText: String, title: String = "", category: PropertyCategory? = null): RoomSharingType? {
        val lower = "$title $rawText".lowercase(Locale.ROOT)
        return when {
            lower.contains("triple") || lower.contains("3 sharing") || lower.contains("3-sharing") ||
                lower.contains("three sharing") || lower.contains("4 sharing") -> RoomSharingType.TRIPLE_SHARING
            lower.contains("twin") || lower.contains("double sharing") || lower.contains("2 sharing") ||
                lower.contains("2-sharing") || lower.contains("two sharing") || lower.contains("shared room") -> RoomSharingType.TWIN_SHARING
            lower.contains("single occupancy") || lower.contains("single sharing") || lower.contains("single room") ||
                lower.contains("private room") || lower.contains("master bedroom") || lower.contains("master room") ||
                lower.contains("common room") || lower.contains("non-sharing") || lower.contains("solo room") -> RoomSharingType.PRIVATE_ROOM
            lower.contains("entire flat") || lower.contains("full flat") || lower.contains("whole flat") ||
                lower.contains("independent house") || lower.contains("for family") -> RoomSharingType.ENTIRE_HOME
            category == PropertyCategory.RESIDENTIAL_FLAT || category == PropertyCategory.INDEPENDENT_HOUSE ||
                category == PropertyCategory.STUDIO_APARTMENT -> RoomSharingType.ENTIRE_HOME
            else -> null // Unknown: caller should show/save "Not stated" instead of inventing twin sharing
        }
    }

    fun detectGenderGroup(text: String): GenderGroup {
        val lower = text.lowercase(Locale.ROOT)
        val hasWomen = Regex("""\b(female|females|girls?|women|woman|ladies|lady|f\s+only)\b""").containsMatchIn(lower)
        val hasMen = Regex("""\b(male|males|boys?|men|man|gents?|bachelor\s+boys?)\b""").containsMatchIn(lower)
        return when {
            hasWomen && !hasMen -> GenderGroup.WOMEN
            hasMen && !hasWomen -> GenderGroup.MEN
            else -> GenderGroup.ANY
        }
    }

    private fun detectSharingGroup(text: String, category: PropertyCategory?): SharingGroup {
        val lower = text.lowercase(Locale.ROOT)
        return when {
            lower.contains("triple") || lower.contains("3 sharing") || lower.contains("3-sharing") ||
                lower.contains("three sharing") -> SharingGroup.TRIPLE
            lower.contains("double sharing") || lower.contains("twin sharing") || lower.contains("2 sharing") ||
                lower.contains("2-sharing") || lower.contains("two sharing") -> SharingGroup.DOUBLE
            lower.contains("single sharing") || lower.contains("single room") || lower.contains("single occupancy") ||
                lower.contains("private room") || lower.contains("non sharing") || lower.contains("non-sharing") -> SharingGroup.SINGLE
            lower.contains("entire flat") || lower.contains("full flat") || lower.contains("whole flat") -> SharingGroup.ENTIRE_HOME
            category == PropertyCategory.RESIDENTIAL_FLAT || category == PropertyCategory.INDEPENDENT_HOUSE ||
                category == PropertyCategory.STUDIO_APARTMENT -> SharingGroup.ENTIRE_HOME
            else -> SharingGroup.UNKNOWN
        }
    }

    private fun detectRoomKind(text: String, category: PropertyCategory?): RoomKind {
        val lower = text.lowercase(Locale.ROOT)
        return when {
            lower.contains("master bedroom") || lower.contains("master room") -> RoomKind.MASTER
            lower.contains("common room") || lower.contains("non master") || lower.contains("non-master") -> RoomKind.COMMON
            lower.contains("shared room") || lower.contains("double sharing") || lower.contains("twin sharing") ||
                lower.contains("triple sharing") || lower.contains("pg ") || lower.startsWith("pg") -> RoomKind.SHARED_ROOM
            lower.contains("entire flat") || lower.contains("full flat") || lower.contains("whole flat") ||
                category == PropertyCategory.RESIDENTIAL_FLAT || category == PropertyCategory.INDEPENDENT_HOUSE -> RoomKind.FULL_FLAT
            else -> RoomKind.UNKNOWN
        }
    }

    fun signatureOf(c: WhatsAppImportCandidateEntity): ListingSignature {
        val combinedText = "${c.extractedTitle} ${c.rawMessageText}"
        val listingType = when (c.messageClass) {
            WhatsAppCandidateClass.AVAILABLE_PROPERTIES -> "FLAT"
            WhatsAppCandidateClass.PG_AND_HOSTEL -> "PG"
            WhatsAppCandidateClass.FLATMATE_VACANCIES -> "ROOM_FLATMATE"
            WhatsAppCandidateClass.LOOKING_FOR_FLATMATES -> "SEEKER"
            WhatsAppCandidateClass.TENANT_REQUIREMENTS -> "REQUIREMENT"
            WhatsAppCandidateClass.OTHER_IRRELEVANT -> "OTHER"
        }
        return ListingSignature(
            id = c.id,
            listingCode = extractListingCode(c.sourceReference),
            messageHash = c.messageHash.ifBlank { WhatsAppCandidateCsvEngine.computeStableMessageHash(c.rawMessageText) },
            sourceFileName = c.sourceFileName.trim().lowercase(Locale.ROOT),
            city = normalizeBasic(c.city),
            locality = normalizeLocality(c.locality),
            bhk = c.bhkType,
            listingType = listingType,
            rentBasis = detectRentBasis(c.rawMessageText, c.extractedTitle, c.category),
            monthlyRentInr = c.monthlyRentInr,
            securityDepositInr = c.securityDepositInr,
            phones = extractPhones(c.rawContactPhone, c.rawMessageText),
            normalizedText = combinedText,
            genderGroup = detectGenderGroup(combinedText),
            sharingGroup = detectSharingGroup(combinedText, c.category),
            roomKind = detectRoomKind(combinedText, c.category)
        )
    }

    fun signatureOf(p: PropertyEntity): ListingSignature {
        val combinedText = "${p.title} ${p.description} ${p.tenantPreference}"
        val listingType = when (p.category) {
            PropertyCategory.PG_COLIVING, PropertyCategory.HOSTEL, PropertyCategory.COLIVING -> "PG"
            PropertyCategory.SINGLE_ROOM, PropertyCategory.SHARED_ROOM, PropertyCategory.FLATMATE_SHARE -> "ROOM_FLATMATE"
            else -> "FLAT"
        }
        val sharingGroup = when (p.roomSharingType) {
            RoomSharingType.PRIVATE_ROOM -> SharingGroup.SINGLE
            RoomSharingType.TWIN_SHARING -> SharingGroup.DOUBLE
            RoomSharingType.TRIPLE_SHARING -> SharingGroup.TRIPLE
            RoomSharingType.ENTIRE_HOME -> SharingGroup.ENTIRE_HOME
            RoomSharingType.NOT_STATED -> SharingGroup.UNKNOWN
        }
        val gender = when (p.occupancyType) {
            OccupancyType.MEN_ONLY -> GenderGroup.MEN
            OccupancyType.WOMEN_ONLY -> GenderGroup.WOMEN
            else -> detectGenderGroup(combinedText)
        }
        return ListingSignature(
            id = p.id,
            listingCode = extractListingCode(p.lastAvailabilityConfirmationNote.ifBlank { p.title }),
            messageHash = "",
            sourceFileName = p.sourceGroup.trim().lowercase(Locale.ROOT),
            city = normalizeBasic(p.city),
            locality = normalizeLocality(p.locality),
            bhk = p.bhkType,
            listingType = listingType,
            rentBasis = detectRentBasis(p.description, p.title, p.category),
            monthlyRentInr = p.monthlyRentInr,
            securityDepositInr = p.securityDepositInr,
            phones = extractPhones(p.brokerPhoneMasked),
            normalizedText = combinedText,
            genderGroup = gender,
            sharingGroup = sharingGroup,
            roomKind = detectRoomKind(combinedText, p.category)
        )
    }

    /**
     * Exact specification:
     * - Never duplicates: different listing codes in same file, men vs women, single vs double sharing,
     *   master vs common room, full flat vs shared room.
     * - Certain duplicate: same listingCode (e.g. PS-028) OR same messageHash.
     * - Probable duplicate ("Maybe duplicate"): same city, locality, BHK, listing type, rent basis,
     *   rent within 5%, deposit within 10% (when both known), AND same phone OR strongly similar text.
     */
    fun classifyPair(existing: ListingSignature, incoming: ListingSignature): DuplicateAssessment {
        // Hard exclusions: never treat genuinely distinct rooms/categories as duplicates
        if (existing.listingCode.isNotBlank() &&
            incoming.listingCode.isNotBlank() &&
            existing.listingCode != incoming.listingCode &&
            existing.sourceFileName.isNotBlank() &&
            existing.sourceFileName == incoming.sourceFileName
        ) {
            return DuplicateAssessment(DuplicateMatchKind.NONE)
        }
        if ((existing.genderGroup == GenderGroup.MEN && incoming.genderGroup == GenderGroup.WOMEN) ||
            (existing.genderGroup == GenderGroup.WOMEN && incoming.genderGroup == GenderGroup.MEN)
        ) {
            return DuplicateAssessment(DuplicateMatchKind.NONE)
        }
        if ((existing.sharingGroup == SharingGroup.SINGLE && (incoming.sharingGroup == SharingGroup.DOUBLE || incoming.sharingGroup == SharingGroup.TRIPLE)) ||
            (incoming.sharingGroup == SharingGroup.SINGLE && (existing.sharingGroup == SharingGroup.DOUBLE || existing.sharingGroup == SharingGroup.TRIPLE)) ||
            (existing.sharingGroup == SharingGroup.DOUBLE && incoming.sharingGroup == SharingGroup.TRIPLE) ||
            (existing.sharingGroup == SharingGroup.TRIPLE && incoming.sharingGroup == SharingGroup.DOUBLE)
        ) {
            return DuplicateAssessment(DuplicateMatchKind.NONE)
        }
        if ((existing.roomKind == RoomKind.MASTER && incoming.roomKind == RoomKind.COMMON) ||
            (existing.roomKind == RoomKind.COMMON && incoming.roomKind == RoomKind.MASTER)
        ) {
            return DuplicateAssessment(DuplicateMatchKind.NONE)
        }
        if ((existing.roomKind == RoomKind.FULL_FLAT && incoming.roomKind == RoomKind.SHARED_ROOM) ||
            (existing.roomKind == RoomKind.SHARED_ROOM && incoming.roomKind == RoomKind.FULL_FLAT) ||
            (existing.sharingGroup == SharingGroup.ENTIRE_HOME && incoming.sharingGroup in listOf(SharingGroup.SINGLE, SharingGroup.DOUBLE, SharingGroup.TRIPLE)) ||
            (incoming.sharingGroup == SharingGroup.ENTIRE_HOME && existing.sharingGroup in listOf(SharingGroup.SINGLE, SharingGroup.DOUBLE, SharingGroup.TRIPLE))
        ) {
            return DuplicateAssessment(DuplicateMatchKind.NONE)
        }

        // Certain duplicate 1: same listing code (e.g. PS-028)
        if (existing.listingCode.isNotBlank() && existing.listingCode == incoming.listingCode) {
            return DuplicateAssessment(
                kind = DuplicateMatchKind.CERTAIN_CODE,
                matchedId = existing.id,
                score = 100,
                reason = "Same listing code (${existing.listingCode})"
            )
        }

        // Certain duplicate 2: exact same normalized message hash
        if (existing.messageHash.isNotBlank() && existing.messageHash == incoming.messageHash) {
            return DuplicateAssessment(
                kind = DuplicateMatchKind.CERTAIN_HASH,
                matchedId = existing.id,
                score = 100,
                reason = "Exact same message"
            )
        }

        // Probable duplicate checks
        if (existing.listingType == "OTHER" || incoming.listingType == "OTHER") {
            return DuplicateAssessment(DuplicateMatchKind.NONE)
        }
        if (existing.listingType != incoming.listingType) return DuplicateAssessment(DuplicateMatchKind.NONE)
        if (existing.city.isBlank() || incoming.city.isBlank() || existing.city != incoming.city) {
            return DuplicateAssessment(DuplicateMatchKind.NONE)
        }
        if (existing.locality.isBlank() || incoming.locality.isBlank()) {
            return DuplicateAssessment(DuplicateMatchKind.NONE)
        }
        val locMatch = existing.locality == incoming.locality ||
            existing.locality.contains(incoming.locality) ||
            incoming.locality.contains(existing.locality)
        if (!locMatch) return DuplicateAssessment(DuplicateMatchKind.NONE)

        if (existing.bhk != incoming.bhk) return DuplicateAssessment(DuplicateMatchKind.NONE)
        if (existing.rentBasis != RentBasis.UNKNOWN && incoming.rentBasis != RentBasis.UNKNOWN &&
            existing.rentBasis != incoming.rentBasis
        ) {
            return DuplicateAssessment(DuplicateMatchKind.NONE)
        }

        // Rent within 5%
        if (existing.monthlyRentInr <= 0L || incoming.monthlyRentInr <= 0L) {
            return DuplicateAssessment(DuplicateMatchKind.NONE)
        }
        val maxRent = maxOf(existing.monthlyRentInr, incoming.monthlyRentInr)
        val rentDiff = abs(existing.monthlyRentInr - incoming.monthlyRentInr)
        if (rentDiff > (maxRent * 0.05).toLong()) {
            return DuplicateAssessment(DuplicateMatchKind.NONE)
        }

        // Deposit within 10% when both known
        if (existing.securityDepositInr > 0L && incoming.securityDepositInr > 0L) {
            val maxDep = maxOf(existing.securityDepositInr, incoming.securityDepositInr)
            val depDiff = abs(existing.securityDepositInr - incoming.securityDepositInr)
            if (depDiff > (maxDep * 0.10).toLong()) {
                return DuplicateAssessment(DuplicateMatchKind.NONE)
            }
        }

        val samePhone = existing.phones.isNotEmpty() &&
            incoming.phones.isNotEmpty() &&
            existing.phones.intersect(incoming.phones).isNotEmpty()
        val similarity = tokenJaccard(existing.normalizedText, incoming.normalizedText)

        if (samePhone || similarity >= 0.55) {
            val why = if (samePhone) "same phone number" else "very similar wording (${(similarity * 100).toInt()}%)"
            return DuplicateAssessment(
                kind = DuplicateMatchKind.PROBABLE,
                matchedId = existing.id,
                score = if (samePhone) 88 else (similarity * 100).toInt().coerceIn(65, 92),
                reason = "Maybe duplicate: same area, BHK, rent within 5% & $why"
            )
        }

        return DuplicateAssessment(DuplicateMatchKind.NONE)
    }

    /**
     * Checks incoming rows against existing saved rows and each other.
     * - Certain duplicate (same code): updates unpublished row while preserving admin edits/ticks.
     * - Certain duplicate (same hash): skipped (never stored twice).
     * - Probable duplicate: kept and flagged "Maybe duplicate" (never auto-merged or deleted).
     */
    fun planImport(
        existing: List<WhatsAppImportCandidateEntity>,
        incoming: List<WhatsAppImportCandidateEntity>
    ): SharedDedupePlan {
        val allSigs = existing.map { it to signatureOf(it) }.toMutableList()
        val toInsert = mutableListOf<WhatsAppImportCandidateEntity>()
        val toUpdate = mutableListOf<WhatsAppImportCandidateEntity>()
        var skippedExact = 0
        var updatedByCode = 0
        var probableFlagged = 0

        for (raw in incoming) {
            val inSig = signatureOf(raw)
            var matchedCertainCode: Pair<WhatsAppImportCandidateEntity, DuplicateAssessment>? = null
            var matchedCertainHash = false
            var matchedProbable: DuplicateAssessment? = null

            for ((ex, exSig) in allSigs) {
                val res = classifyPair(exSig, inSig)
                when (res.kind) {
                    DuplicateMatchKind.CERTAIN_CODE -> {
                        matchedCertainCode = ex to res
                        break
                    }
                    DuplicateMatchKind.CERTAIN_HASH -> {
                        matchedCertainHash = true
                        break
                    }
                    DuplicateMatchKind.PROBABLE -> {
                        if (matchedProbable == null || res.score > matchedProbable.score) {
                            matchedProbable = res
                        }
                    }
                    DuplicateMatchKind.NONE -> Unit
                }
            }

            when {
                matchedCertainCode != null -> {
                    val existingRow = matchedCertainCode.first
                    if (isPublished(existingRow)) {
                        skippedExact++
                    } else {
                        val merged = mergePreservingAdminEdits(existingRow, raw)
                        if (merged != existingRow) {
                            toUpdate.add(merged)
                            updatedByCode++
                            val idx = allSigs.indexOfFirst { it.first.id == existingRow.id }
                            if (idx >= 0) allSigs[idx] = merged to signatureOf(merged)
                        } else {
                            skippedExact++
                        }
                    }
                }
                matchedCertainHash -> {
                    skippedExact++
                }
                matchedProbable != null -> {
                    val flagged = raw.copy(
                        reviewStatus = if (raw.reviewStatus == CandidateReviewStatus.PENDING) {
                            CandidateReviewStatus.NEEDS_CONFIRMATION
                        } else raw.reviewStatus,
                        duplicateScore = maxOf(raw.duplicateScore, matchedProbable.score),
                        duplicateCandidateId = matchedProbable.matchedId,
                        duplicateReason = matchedProbable.reason
                    )
                    toInsert.add(flagged)
                    allSigs.add(flagged to signatureOf(flagged))
                    probableFlagged++
                }
                else -> {
                    toInsert.add(raw)
                    allSigs.add(raw to inSig)
                }
            }
        }

        return SharedDedupePlan(
            toInsert = toInsert,
            toUpdate = toUpdate,
            skippedExactCount = skippedExact,
            updatedByCodeCount = updatedByCode,
            probableFlaggedCount = probableFlagged
        )
    }

    /**
     * Updates an unpublished row from a newer import of the same listing code,
     * WITHOUT ever overwriting admin edits, notes, or confirmation ticks.
     */
    fun mergePreservingAdminEdits(
        existing: WhatsAppImportCandidateEntity,
        incoming: WhatsAppImportCandidateEntity
    ): WhatsAppImportCandidateEntity {
        if (isPublished(existing)) return existing
        val adminEdited = hasAdminEditsOrTicks(existing)
        val candidateMerged = existing.copy(
            extractedTitle = if (adminEdited) existing.extractedTitle else incoming.extractedTitle.ifBlank { existing.extractedTitle },
            city = if (adminEdited) existing.city else incoming.city.ifBlank { existing.city },
            locality = if (adminEdited) existing.locality else incoming.locality.ifBlank { existing.locality },
            monthlyRentInr = if (adminEdited && existing.monthlyRentInr > 0L) existing.monthlyRentInr else if (incoming.monthlyRentInr > 0L) incoming.monthlyRentInr else existing.monthlyRentInr,
            securityDepositInr = if (adminEdited && existing.securityDepositInr > 0L) existing.securityDepositInr else if (incoming.securityDepositInr > 0L) incoming.securityDepositInr else existing.securityDepositInr,
            carpetAreaSqFt = if (adminEdited && existing.carpetAreaSqFt > 0) existing.carpetAreaSqFt else if (incoming.carpetAreaSqFt > 0) incoming.carpetAreaSqFt else existing.carpetAreaSqFt,
            furnishingStatus = if (adminEdited) existing.furnishingStatus else incoming.furnishingStatus,
            brokerageTerms = if (adminEdited) existing.brokerageTerms else incoming.brokerageTerms.ifBlank { existing.brokerageTerms },
            availabilityDate = if (adminEdited) existing.availabilityDate else incoming.availabilityDate.ifBlank { existing.availabilityDate },
            amenitiesCsv = existing.amenitiesCsv.ifBlank { incoming.amenitiesCsv },
            rawContactPhone = existing.rawContactPhone.ifBlank { incoming.rawContactPhone },
            maskedContactHint = existing.maskedContactHint.ifBlank { incoming.maskedContactHint },
            availabilityConfirmed = existing.availabilityConfirmed,
            detailsConfirmed = existing.detailsConfirmed,
            permissionConfirmed = existing.permissionConfirmed,
            adminConfirmationNote = existing.adminConfirmationNote,
            sourceFileName = if (adminEdited) existing.sourceFileName else incoming.sourceFileName.ifBlank { existing.sourceFileName }
        )
        return if (candidateMerged != existing) {
            candidateMerged.copy(updatedAt = System.currentTimeMillis())
        } else {
            existing
        }
    }

    fun findPublicListingConflict(
        candidate: WhatsAppImportCandidateEntity,
        publicProperties: List<PropertyEntity>
    ): PublishConflict? {
        val cSig = signatureOf(candidate)
        for (prop in publicProperties) {
            if (prop.id == candidate.convertedPropertyId) continue
            if (prop.listingStatus != ListingStatus.ACTIVE && prop.listingStatus != ListingStatus.PAUSED) continue
            val pSig = signatureOf(prop)
            val assessment = classifyPair(pSig, cSig)
            if (assessment.kind != DuplicateMatchKind.NONE) {
                return PublishConflict(
                    candidate = candidate,
                    existingProperty = prop,
                    matchKind = assessment.kind,
                    reason = assessment.reason
                )
            }
        }
        return null
    }

    fun isPublished(c: WhatsAppImportCandidateEntity): Boolean =
        c.convertedPropertyId.isNotBlank() || c.reviewStatus == CandidateReviewStatus.VERIFIED

    fun hasAdminEditsOrTicks(c: WhatsAppImportCandidateEntity): Boolean =
        c.availabilityConfirmed ||
            c.detailsConfirmed ||
            c.permissionConfirmed ||
            c.adminConfirmationNote.isNotBlank() ||
            c.auditTrail.contains("[ADMIN_EDITED]", ignoreCase = true)

    fun isProtectedFromCleanup(c: WhatsAppImportCandidateEntity): Boolean =
        isPublished(c) || hasAdminEditsOrTicks(c)

    fun groupImportsByFile(candidates: List<WhatsAppImportCandidateEntity>): List<FileImportGroup> {
        return candidates
            .groupBy { it.sourceFileName.ifBlank { "Manual / Pasted" } }
            .map { (fileName, rows) ->
                val protected = rows.count { isProtectedFromCleanup(it) }
                val dates = rows.mapNotNull { it.originalMessageDate.takeIf(String::isNotBlank) }.distinct()
                val dateLabel = when {
                    dates.isEmpty() -> "No date"
                    dates.size == 1 -> dates.first()
                    else -> "${dates.first()} – ${dates.last()}"
                }
                FileImportGroup(
                    fileName = fileName,
                    dateRangeLabel = dateLabel,
                    latestTimestampMs = rows.maxOfOrNull { it.updatedAt } ?: 0L,
                    totalRows = rows.size,
                    protectedRows = protected,
                    removableRows = rows.size - protected,
                    candidates = rows
                )
            }
            .sortedByDescending { it.latestTimestampMs }
    }

    fun previewCleanup(
        allCandidates: List<WhatsAppImportCandidateEntity>,
        keepFileName: String,
        removeFileName: String
    ): CleanupPreviewSummary {
        val targetRows = allCandidates.filter {
            it.sourceFileName.ifBlank { "Manual / Pasted" } == removeFileName
        }
        val protected = targetRows.filter { isProtectedFromCleanup(it) }
        val removable = targetRows.filterNot { isProtectedFromCleanup(it) }
        val examples = removable.take(5).map { row ->
            val label = row.extractedTitle.ifBlank { row.rawMessageText.lineSequence().firstOrNull().orEmpty() }.take(48)
            val loc = row.locality.ifBlank { "Unknown area" }
            val rent = if (row.monthlyRentInr > 0L) "₹${row.monthlyRentInr}" else "Rent not stated"
            "$label • $loc • $rent"
        }
        return CleanupPreviewSummary(
            keepFileName = keepFileName,
            removeFileName = removeFileName,
            removableRows = removable,
            protectedRows = protected,
            examples = examples
        )
    }

    fun buildCleanupBackupCsv(rows: List<WhatsAppImportCandidateEntity>): String = "\uFEFF" + buildString {
        appendLine("source_reference,source_file,source_group,original_date,title,class,bhk,city,locality,rent_inr,deposit_inr,area_sqft,furnishing,phone,raw_message")
        rows.forEach { r ->
            appendLine(
                listOf(
                    r.sourceReference,
                    r.sourceFileName,
                    r.sourceGroupName,
                    r.originalMessageDate,
                    r.extractedTitle,
                    r.messageClass.name,
                    r.bhkType.label,
                    r.city,
                    r.locality,
                    r.monthlyRentInr.toString(),
                    r.securityDepositInr.toString(),
                    r.carpetAreaSqFt.toString(),
                    r.furnishingStatus.label,
                    r.rawContactPhone,
                    r.rawMessageText
                ).joinToString(",") { csvEscape(it) }
            )
        }
    }

    private fun csvEscape(value: String): String {
        val safe = value.replace("\"", "\"\"").replace("\r", " ").replace("\n", " ")
        return "\"$safe\""
    }

    private fun normalizeBasic(raw: String): String =
        raw.trim().lowercase(Locale.ROOT).replace(Regex("""\s+"""), " ")

    private fun normalizeLocality(raw: String): String =
        raw.substringBefore(',').substringBefore(';').trim().lowercase(Locale.ROOT)
            .replace(Regex("""[^a-z0-9 ]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

    private fun tokenJaccard(a: String, b: String): Double {
        fun tokens(s: String): Set<String> =
            s.lowercase(Locale.ROOT)
                .replace(Regex("""\b[6-9]\d{4}[\s\-]?\d{5}\b"""), " ")
                .replace(Regex("""[^a-z0-9 ]"""), " ")
                .split(Regex("""\s+"""))
                .filter { it.length >= 3 && it !in STOP_WORDS }
                .toSet()
        val sa = tokens(a)
        val sb = tokens(b)
        if (sa.isEmpty() || sb.isEmpty()) return 0.0
        val inter = sa.intersect(sb).size.toDouble()
        val union = sa.union(sb).size.toDouble()
        return if (union == 0.0) 0.0 else inter / union
    }
}
