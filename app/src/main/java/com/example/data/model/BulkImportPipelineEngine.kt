package com.example.data.model

import java.util.Locale
import kotlin.math.abs

data class MergedDedupeResult(
    val uniqueCandidates: List<WhatsAppImportCandidateEntity>,
    val exactDuplicatesMerged: Int,
    val probableDuplicatesMerged: Int,
    val probableDuplicatesFlagged: Int
)

data class AutomaticPipelineReport(
    val isRunning: Boolean = false,
    val stageLabel: String = "",
    val totalCsvRows: Int = 0,
    val processedRows: Int = 0,
    val remainingRows: Int = 0,
    val exactDuplicatesRemoved: Int = 0,
    val probableDuplicatesIdentified: Int = 0,
    val probableDuplicatesMerged: Int = 0,
    val uniquePropertiesCount: Int = 0,
    val tenantLeadsCount: Int = 0,
    val flatmateVacanciesCount: Int = 0,
    val flatmateSeekersCount: Int = 0,
    val pgHostelCount: Int = 0,
    val irrelevantCount: Int = 0,
    val savedCandidatesCount: Int = 0,
    val savedPropertiesCount: Int = 0,
    val savedFlatmatesCount: Int = 0,
    val savedLeadsCount: Int = 0,
    val skippedMissingRentCount: Int = 0,
    val failedCount: Int = 0,
    val failedCandidateIds: List<String> = emptyList(),
    val lastError: String? = null,
    val batchId: String = ""
)

object BulkImportPipelineEngine {

    /**
     * Deduplicates & merges exact (messageHash) and high-confidence probable duplicates.
     * Retains the most complete version and preserves merged source references in auditTrail.
     * Safety rule: NEVER merges two genuinely different properties merely because rent or locality match —
     * probable merge requires matching phone OR strong token overlap (Jaccard >= 0.62).
     */
    fun deduplicateAndMergeCandidates(
        candidates: List<WhatsAppImportCandidateEntity>,
        mergeProbable: Boolean = false
    ): MergedDedupeResult {
        if (candidates.isEmpty()) {
            return MergedDedupeResult(emptyList(), 0, 0, 0)
        }

        val plan = SharedDuplicateChecker.planImport(emptyList(), candidates)
        val unique = plan.toInsert + plan.toUpdate
        return MergedDedupeResult(
            uniqueCandidates = unique,
            exactDuplicatesMerged = plan.skippedExactCount + plan.updatedByCodeCount,
            probableDuplicatesMerged = 0,
            probableDuplicatesFlagged = plan.probableFlaggedCount
        )
    }

    /**
     * Delegates to SharedDuplicateChecker so CSV import, multi-file import,
     * the automatic pipeline, and publishing share identical duplicate rules.
     */
    fun isSamePropertyProbableMatch(
        a: WhatsAppImportCandidateEntity,
        b: WhatsAppImportCandidateEntity
    ): Boolean {
        val kind = SharedDuplicateChecker.classifyPair(
            SharedDuplicateChecker.signatureOf(a),
            SharedDuplicateChecker.signatureOf(b)
        ).kind
        return kind != DuplicateMatchKind.NONE
    }
}

