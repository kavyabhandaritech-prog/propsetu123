package com.example.data.model

import java.util.Locale
import kotlin.math.abs

enum class ListingSourceType(val label: String, val shortLabel: String) {
    DIRECT_OWNER("Direct Owner", "Owner"),
    INDIVIDUAL_BROKER("Individual Broker", "Broker"),
    BROKERAGE_AGENCY("Brokerage Agency", "Agency"),
    PG_OPERATOR("PG / Hostel Operator", "PG Op"),
    UNKNOWN_SOURCE("Unknown Source", "Unknown")
}

data class SourceClassificationResult(
    val sourceType: ListingSourceType,
    val confidence: Int,
    val reason: String,
    val isManualOverride: Boolean = false
)

enum class AiBatchItemStatus(val label: String) {
    NOT_PROCESSED("Not Processed"),
    ENRICHED("AI Enriched"),
    FAILED("AI Failed"),
    RATE_LIMITED("Rate Limited")
}

data class AiBatchProcessingSummary(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val pauseKind: AiBatchPauseKind = AiBatchPauseKind.NONE,
    val processed: Int = 0,
    val total: Int = 0,
    val remainingCount: Int = 0,
    val skippedAlreadyEnriched: Int = 0,
    val enrichedCount: Int = 0,
    val failedCount: Int = 0,
    val rateLimitedCount: Int = 0,
    val backoffAttempt: Int = 0,
    val retryAfterEpochMs: Long = 0L,
    val retryAvailableInSec: Int = 0,
    val autoResumeEnabled: Boolean = true,
    val currentBatchNumber: Int = 0,
    val totalBatchesEstimated: Int = 0,
    val lastProcessedRowNumber: Int = 0,
    val nextResumeRowNumber: Int = 0,
    val hasCheckpoint: Boolean = false,
    val checkpointSavedAtMs: Long = 0L,
    val statusMessage: String = "",
    val lastError: String? = null
)

data class CandidateMissingInfo(
    val missingFields: List<String>,
    val completenessScore: Int
)

enum class DuplicateFilterOption(val label: String) {
    ALL("All"),
    UNIQUE_ONLY("Unique Only"),
    DUPLICATES_ONLY("Duplicates Only")
}

enum class DepositFilterOption(val label: String) {
    ALL("Any Deposit"),
    HAS_DEPOSIT("Deposit Listed"),
    MISSING_DEPOSIT("Missing Deposit")
}

data class CandidateFilterState(
    val searchQuery: String = "",
    val batchId: String? = null,
    val city: String? = null,
    val localityQuery: String = "",
    val propertyCategory: PropertyCategory? = null,
    val bhkType: BhkType? = null,
    val minRentInr: Long? = null,
    val maxRentInr: Long? = null,
    val depositFilter: DepositFilterOption = DepositFilterOption.ALL,
    val furnishingStatus: FurnishingStatus? = null,
    val sourceType: ListingSourceType? = null,
    val messageClass: WhatsAppCandidateClass? = null,
    val reviewStatus: CandidateReviewStatus? = null,
    val missingInfoOnly: Boolean = false,
    val duplicateFilter: DuplicateFilterOption = DuplicateFilterOption.ALL
) {
    val activeFilterCount: Int
        get() = listOf(
            city != null,
            localityQuery.isNotBlank(),
            propertyCategory != null,
            bhkType != null,
            minRentInr != null || maxRentInr != null,
            depositFilter != DepositFilterOption.ALL,
            furnishingStatus != null,
            sourceType != null,
            messageClass != null,
            reviewStatus != null,
            missingInfoOnly,
            duplicateFilter != DuplicateFilterOption.ALL,
            batchId != null
        ).count { it }
}

enum class DraftMatchKind(val label: String) {
    REQUIREMENT_TO_PROPERTY("Tenant Req ↔ Property"),
    FLATMATE_SEEKER_TO_VACANCY("Seeker ↔ Flatmate Vacancy"),
    PROPERTY_TO_SIMILAR_REQUIREMENTS("Property ↔ Requirement")
}

data class CandidateDraftMatch(
    val id: String,
    val matchKind: DraftMatchKind,
    val primary: WhatsAppImportCandidateEntity,
    val matched: WhatsAppImportCandidateEntity,
    val matchPercentage: Int,
    val reasons: List<String>
)

data class BulkEditRequest(
    val city: String? = null,
    val locality: String? = null,
    val furnishingStatus: FurnishingStatus? = null,
    val brokerageTerms: String? = null,
    val adminNote: String? = null,
    val sourceOverride: ListingSourceType? = null
)

object LeadIntelligenceEngine {
    private const val TAG_SOURCE_PREFIX = "[SRC:"
    private const val TAG_AI_PREFIX = "[AI:"
    private const val MAX_AUDIT_LENGTH = 3800

    private val AGENCY_KEYWORDS = listOf(
        "pvt ltd", "llp", "realty", "realtors", "properties", "estates", "estate agency",
        "consultancy", "consultants", "associates", "ventures", "group", "homes india",
        "rera registered", "rera no", "rera:", "brokerage firm", "housing solutions"
    )
    private val BROKER_KEYWORDS = listOf(
        "side by side", "side-by-side", "s/s", "sbs", "brokerage applicable", "1 month brokerage",
        "one month brokerage", "half month brokerage", "15 days brokerage", "brokerage:",
        "commission", "agent", "broker", "deal", "multiple options", "more options available",
        "call for options", "we have", "inventory", "direct tie up", "brokerage half",
        "ब्रोकरेज", "दलाल", "एजेंट"
    )
    private val OWNER_HINT_KEYWORDS = listOf(
        "direct owner", "no broker", "no brokerage", "zero brokerage", "owner flat",
        "my flat", "our flat", "i am owner", "i'm owner", "owner posting", "brokers excuse",
        "brokers please excuse", "no agents", "direct from owner", "मकान मालिक"
    )
    private val PG_OPERATOR_KEYWORDS = listOf(
        "girls pg", "boys pg", "ladies pg", "gents pg", "hostel", "co-living", "coliving",
        "pg available", "paying guest", "meals included", "food included", "twin sharing",
        "double sharing", "triple sharing", "bed available", "occupancy available", "पीजी", "हॉस्टल"
    )

    fun extractTag(auditTrail: String, prefix: String): String? {
        val idx = auditTrail.lastIndexOf(prefix)
        if (idx < 0) return null
        val end = auditTrail.indexOf(']', startIndex = idx)
        if (end <= idx + prefix.length) return null
        return auditTrail.substring(idx + prefix.length, end).trim()
    }

    fun upsertAuditTag(existingTrail: String, prefix: String, value: String, noteLine: String? = null): String {
        val regex = Regex("""\Q$prefix\E[^\]]*\]""")
        val cleaned = existingTrail.replace(regex, "").replace(Regex("""\n{3,}"""), "\n\n").trim()
        val appended = buildString {
            if (cleaned.isNotBlank()) append(cleaned)
            if (!noteLine.isNullOrBlank()) {
                if (isNotEmpty()) append('\n')
                append(noteLine.trim())
            }
            if (isNotEmpty()) append(' ')
            append("$prefix$value]")
        }
        return if (appended.length > MAX_AUDIT_LENGTH) {
            appended.takeLast(MAX_AUDIT_LENGTH)
        } else {
            appended
        }
    }

    fun getAiBatchStatus(candidate: WhatsAppImportCandidateEntity): AiBatchItemStatus {
        val raw = extractTag(candidate.auditTrail, TAG_AI_PREFIX) ?: return AiBatchItemStatus.NOT_PROCESSED
        return enumValues<AiBatchItemStatus>().firstOrNull { it.name == raw } ?: AiBatchItemStatus.NOT_PROCESSED
    }

    fun withAiBatchStatus(
        candidate: WhatsAppImportCandidateEntity,
        status: AiBatchItemStatus,
        noteLine: String
    ): WhatsAppImportCandidateEntity = candidate.copy(
        auditTrail = upsertAuditTag(candidate.auditTrail, TAG_AI_PREFIX, status.name, noteLine)
    )

    fun withSourceOverride(
        candidate: WhatsAppImportCandidateEntity,
        sourceType: ListingSourceType,
        actorName: String,
        timestampLabel: String
    ): WhatsAppImportCandidateEntity = candidate.copy(
        auditTrail = upsertAuditTag(
            existingTrail = candidate.auditTrail,
            prefix = TAG_SOURCE_PREFIX,
            value = sourceType.name,
            noteLine = "$timestampLabel: Source manually set to ${sourceType.label} by $actorName"
        )
    )

    /**
     * Conservative Owner vs Broker source classifier.
     * Never infers verified owner status solely from wording — caps wording-only
     * DIRECT_OWNER confidence at 62% so admins must still confirm ownership.
     */
    fun classifySource(candidate: WhatsAppImportCandidateEntity): SourceClassificationResult {
        val manualRaw = extractTag(candidate.auditTrail, TAG_SOURCE_PREFIX)
        if (!manualRaw.isNullOrBlank()) {
            val manualEnum = enumValues<ListingSourceType>().firstOrNull { it.name == manualRaw }
            if (manualEnum != null) {
                return SourceClassificationResult(
                    sourceType = manualEnum,
                    confidence = 100,
                    reason = "Manually set by admin",
                    isManualOverride = true
                )
            }
        }

        val combined = "${candidate.senderName} ${candidate.brokerageTerms} ${candidate.rawMessageText}"
            .lowercase(Locale.ROOT)
        val isPg = candidate.messageClass == WhatsAppCandidateClass.PG_AND_HOSTEL ||
            PG_OPERATOR_KEYWORDS.any { combined.contains(it) }
        val isAgency = AGENCY_KEYWORDS.any { combined.contains(it) }
        val hasOwnerHint = OWNER_HINT_KEYWORDS.any { combined.contains(it) }
        val sanitizedForBrokerCheck = OWNER_HINT_KEYWORDS.fold(combined) { acc, phrase ->
            acc.replace(phrase, " ")
        }.replace("brokers excuse", " ")
        val isBroker = BROKER_KEYWORDS.any { sanitizedForBrokerCheck.contains(it) }

        return when {
            isPg && (isAgency || combined.contains("managed") || combined.contains("meals included") || combined.contains("food included")) ->
                SourceClassificationResult(
                    sourceType = ListingSourceType.PG_OPERATOR,
                    confidence = 82,
                    reason = "PG/hostel operational cues (verify operator)"
                )
            isAgency && !hasOwnerHint ->
                SourceClassificationResult(
                    sourceType = ListingSourceType.BROKERAGE_AGENCY,
                    confidence = 80,
                    reason = "Agency / firm / RERA cues detected"
                )
            isBroker ->
                SourceClassificationResult(
                    sourceType = ListingSourceType.INDIVIDUAL_BROKER,
                    confidence = 78,
                    reason = "Brokerage / side-by-side terms detected"
                )
            hasOwnerHint ->
                // Deliberately conservative: never treat wording alone as confirmed ownership
                SourceClassificationResult(
                    sourceType = ListingSourceType.DIRECT_OWNER,
                    confidence = 58,
                    reason = "Wording hints owner — requires manual verification"
                )
            isPg ->
                SourceClassificationResult(
                    sourceType = ListingSourceType.PG_OPERATOR,
                    confidence = 65,
                    reason = "Classified as PG / Hostel"
                )
            else ->
                SourceClassificationResult(
                    sourceType = ListingSourceType.UNKNOWN_SOURCE,
                    confidence = 30,
                    reason = "Source type unclear — confirm owner vs broker"
                )
        }
    }

    /**
     * Explicit missing-information checklist for Phase 6 Data Quality UI.
     */
    fun computeMissingInfo(candidate: WhatsAppImportCandidateEntity): CandidateMissingInfo {
        val missing = mutableListOf<String>()
        val src = classifySource(candidate)

        if (candidate.monthlyRentInr <= 0L) missing.add("Rent missing")
        if (candidate.securityDepositInr <= 0L && candidate.messageClass != WhatsAppCandidateClass.TENANT_REQUIREMENTS) {
            missing.add("Deposit missing")
        }
        if (candidate.locality.isBlank() || candidate.locality.equals(candidate.city, ignoreCase = true)) {
            missing.add("Exact locality missing")
        }
        if (candidate.availabilityDate.isBlank()) {
            missing.add("Availability date missing")
        }
        val furnishingExplicit = candidate.rawMessageText.lowercase(Locale.ROOT).let { t ->
            t.contains("furnished") || t.contains("semi-furn") || t.contains("semi furn") ||
                t.contains("unfurn") || t.contains("ff") || t.contains("sf")
        } || candidate.furnishingStatus != FurnishingStatus.SEMI_FURNISHED
        if (!furnishingExplicit) {
            missing.add("Furnishing unknown")
        }
        if (src.sourceType == ListingSourceType.UNKNOWN_SOURCE || (src.sourceType == ListingSourceType.DIRECT_OWNER && !src.isManualOverride)) {
            missing.add("Owner/broker status unverified")
        }
        if (!candidate.permissionConfirmed) {
            missing.add("Permission not confirmed")
        }

        val totalChecks = 7
        val score = (((totalChecks - missing.size).coerceAtLeast(0).toFloat() / totalChecks) * 100f).toInt()
        return CandidateMissingInfo(missingFields = missing, completenessScore = score)
    }

    fun filterCandidates(
        candidates: List<WhatsAppImportCandidateEntity>,
        filter: CandidateFilterState
    ): List<WhatsAppImportCandidateEntity> {
        val q = filter.searchQuery.trim().lowercase(Locale.ROOT)
        val locQ = filter.localityQuery.trim().lowercase(Locale.ROOT)
        return candidates.filter { cand ->
            val matchesBatch = filter.batchId == null || cand.batchId == filter.batchId
            val matchesCity = filter.city == null || cand.city.equals(filter.city, ignoreCase = true)
            val matchesLoc = locQ.isBlank() ||
                cand.locality.lowercase(Locale.ROOT).contains(locQ) ||
                cand.rawMessageText.lowercase(Locale.ROOT).contains(locQ)
            val matchesCategory = filter.propertyCategory == null || cand.category == filter.propertyCategory
            val matchesBhk = filter.bhkType == null || cand.bhkType == filter.bhkType
            val matchesMinRent = filter.minRentInr == null || (cand.monthlyRentInr > 0L && cand.monthlyRentInr >= filter.minRentInr)
            val matchesMaxRent = filter.maxRentInr == null || (cand.monthlyRentInr > 0L && cand.monthlyRentInr <= filter.maxRentInr)
            val matchesDeposit = when (filter.depositFilter) {
                DepositFilterOption.ALL -> true
                DepositFilterOption.HAS_DEPOSIT -> cand.securityDepositInr > 0L
                DepositFilterOption.MISSING_DEPOSIT -> cand.securityDepositInr <= 0L
            }
            val matchesFurnishing = filter.furnishingStatus == null || cand.furnishingStatus == filter.furnishingStatus
            val matchesSource = filter.sourceType == null || classifySource(cand).sourceType == filter.sourceType
            val matchesClass = filter.messageClass == null || cand.messageClass == filter.messageClass
            val matchesStatus = filter.reviewStatus == null || cand.reviewStatus == filter.reviewStatus
            val matchesMissing = !filter.missingInfoOnly || computeMissingInfo(cand).missingFields.isNotEmpty()
            val matchesDuplicate = when (filter.duplicateFilter) {
                DuplicateFilterOption.ALL -> true
                DuplicateFilterOption.UNIQUE_ONLY -> cand.reviewStatus != CandidateReviewStatus.DUPLICATE && cand.duplicateScore < 65
                DuplicateFilterOption.DUPLICATES_ONLY -> cand.reviewStatus == CandidateReviewStatus.DUPLICATE || cand.duplicateScore >= 65
            }
            val matchesQuery = q.isBlank() ||
                cand.rawMessageText.lowercase(Locale.ROOT).contains(q) ||
                cand.locality.lowercase(Locale.ROOT).contains(q) ||
                cand.city.lowercase(Locale.ROOT).contains(q) ||
                cand.senderName.lowercase(Locale.ROOT).contains(q) ||
                cand.sourceReference.lowercase(Locale.ROOT).contains(q) ||
                cand.extractedTitle.lowercase(Locale.ROOT).contains(q)

            matchesBatch && matchesCity && matchesLoc && matchesCategory && matchesBhk &&
                matchesMinRent && matchesMaxRent && matchesDeposit && matchesFurnishing &&
                matchesSource && matchesClass && matchesStatus && matchesMissing &&
                matchesDuplicate && matchesQuery
        }
    }

    /**
     * Pure bulk-edit helper — never alters immutable source text, raw phone, messageHash, or publishes historical records.
     */
    fun applyBulkEdit(
        candidate: WhatsAppImportCandidateEntity,
        request: BulkEditRequest,
        actorName: String,
        timestampMs: Long,
        timestampLabel: String
    ): WhatsAppImportCandidateEntity {
        val editedFields = mutableListOf<String>()
        var updated = candidate
        if (!request.city.isNullOrBlank()) {
            updated = updated.copy(city = request.city.trim())
            editedFields.add("city")
        }
        if (!request.locality.isNullOrBlank()) {
            updated = updated.copy(locality = request.locality.trim())
            editedFields.add("locality")
        }
        if (request.furnishingStatus != null) {
            updated = updated.copy(furnishingStatus = request.furnishingStatus)
            editedFields.add("furnishing")
        }
        if (!request.brokerageTerms.isNullOrBlank()) {
            updated = updated.copy(brokerageTerms = request.brokerageTerms.trim())
            editedFields.add("brokerage")
        }
        if (!request.adminNote.isNullOrBlank()) {
            val combinedNote = if (updated.adminConfirmationNote.isBlank()) {
                request.adminNote.trim()
            } else {
                "${updated.adminConfirmationNote} | ${request.adminNote.trim()}"
            }.take(500)
            updated = updated.copy(adminConfirmationNote = combinedNote)
            editedFields.add("note")
        }
        if (request.sourceOverride != null) {
            updated = withSourceOverride(updated, request.sourceOverride, actorName, timestampLabel)
            editedFields.add("source=${request.sourceOverride.shortLabel}")
        }
        val summary = if (editedFields.isNotEmpty()) editedFields.joinToString(", ") else "no changes"
        val trail = if (request.sourceOverride != null) {
            updated.auditTrail
        } else {
            val base = "${updated.auditTrail}\n$timestampLabel: Bulk edited ($summary) by $actorName"
            if (base.length > MAX_AUDIT_LENGTH) base.takeLast(MAX_AUDIT_LENGTH) else base
        }
        return updated.copy(updatedAt = timestampMs, auditTrail = trail)
    }

    /**
     * Phase 5: Match unconverted draft candidates against each other (never publishes or contacts anyone).
     */
    fun matchDraftCandidates(
        candidates: List<WhatsAppImportCandidateEntity>,
        maxMatchesPerPrimary: Int = 3,
        maxTotalMatches: Int = 60
    ): List<CandidateDraftMatch> {
        val activeDrafts = candidates.filter {
            it.reviewStatus != CandidateReviewStatus.DUPLICATE &&
                it.reviewStatus != CandidateReviewStatus.REJECTED &&
                it.convertedPropertyId.isBlank()
        }
        val availProps = activeDrafts.filter { it.messageClass == WhatsAppCandidateClass.AVAILABLE_PROPERTIES }
        val tenantReqs = activeDrafts.filter { it.messageClass == WhatsAppCandidateClass.TENANT_REQUIREMENTS }
        val fmVacancies = activeDrafts.filter { it.messageClass == WhatsAppCandidateClass.FLATMATE_VACANCIES }
        val fmSeekers = activeDrafts.filter { it.messageClass == WhatsAppCandidateClass.LOOKING_FOR_FLATMATES }

        val matches = mutableListOf<CandidateDraftMatch>()
        val seenPairs = mutableSetOf<String>()

        fun scorePair(
            a: WhatsAppImportCandidateEntity,
            b: WhatsAppImportCandidateEntity,
            kind: DraftMatchKind
        ): CandidateDraftMatch? {
            var score = 0
            val reasons = mutableListOf<String>()

            if (a.city.isNotBlank() && b.city.isNotBlank()) {
                if (!a.city.equals(b.city, ignoreCase = true)) return null
                score += 20
                reasons.add("Same city (${a.city})")
            }

            if (a.locality.isNotBlank() && b.locality.isNotBlank()) {
                val aLocs = a.locality.split(",", ";").map { it.trim().lowercase(Locale.ROOT) }.filter { it.length >= 3 }
                val bLocs = b.locality.split(",", ";").map { it.trim().lowercase(Locale.ROOT) }.filter { it.length >= 3 }
                val sharedLoc = aLocs.firstOrNull { al -> bLocs.any { bl -> al.contains(bl) || bl.contains(al) } }
                if (sharedLoc != null) {
                    score += 30
                    reasons.add("Locality overlap ($sharedLoc)")
                }
            }

            if (a.bhkType != BhkType.NOT_APPLICABLE && b.bhkType != BhkType.NOT_APPLICABLE) {
                if (a.bhkType == b.bhkType) {
                    score += 25
                    reasons.add("Exact ${a.bhkType.shortLabel}")
                }
            }

            if (a.monthlyRentInr > 0L && b.monthlyRentInr > 0L) {
                val diff = abs(a.monthlyRentInr - b.monthlyRentInr)
                val maxR = maxOf(a.monthlyRentInr, b.monthlyRentInr)
                if (diff <= (maxR * 0.15).toLong().coerceAtLeast(3000L)) {
                    score += 20
                    reasons.add("Rent/budget aligned (${IndiaFormatting.formatInrCompact(b.monthlyRentInr)})")
                } else if (diff <= (maxR * 0.30).toLong()) {
                    score += 10
                    reasons.add("Rent/budget near (${IndiaFormatting.formatInrCompact(b.monthlyRentInr)})")
                }
            }

            if (a.furnishingStatus == b.furnishingStatus) {
                score += 5
                reasons.add("Same furnishing (${a.furnishingStatus.label})")
            }

            if (score < 50 || reasons.size < 2) return null
            val pairKey = listOf(a.id, b.id).sorted().joinToString("|") + "|" + kind.name
            if (!seenPairs.add(pairKey)) return null
            return CandidateDraftMatch(
                id = "dm_${shaKey(pairKey)}",
                matchKind = kind,
                primary = a,
                matched = b,
                matchPercentage = score.coerceIn(0, 100),
                reasons = reasons
            )
        }

        tenantReqs.forEach { req ->
            availProps
                .mapNotNull { prop -> scorePair(req, prop, DraftMatchKind.REQUIREMENT_TO_PROPERTY) }
                .sortedByDescending { it.matchPercentage }
                .take(maxMatchesPerPrimary)
                .let { matches.addAll(it) }
        }

        fmSeekers.forEach { seeker ->
            fmVacancies
                .mapNotNull { vac -> scorePair(seeker, vac, DraftMatchKind.FLATMATE_SEEKER_TO_VACANCY) }
                .sortedByDescending { it.matchPercentage }
                .take(maxMatchesPerPrimary)
                .let { matches.addAll(it) }
        }

        return matches
            .sortedByDescending { it.matchPercentage }
            .take(maxTotalMatches)
    }

    private fun shaKey(input: String): String =
        input.hashCode().toUInt().toString(16).padStart(8, '0')
}
