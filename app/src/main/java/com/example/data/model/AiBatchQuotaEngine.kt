package com.example.data.model

import java.util.Locale
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

enum class AiQuotaErrorKind(val label: String) {
    NONE("Healthy"),
    TEMPORARY_RATE_LIMIT("Temporary Rate Limit"),
    QUOTA_EXHAUSTED("Quota Exhausted"),
    AUTH_OR_CONFIG("Auth / App Check Error"),
    TRANSIENT_SERVER("Temporary Server Error"),
    ITEM_ERROR("Extraction Error")
}

enum class AiBatchPauseKind(val label: String) {
    NONE("Active"),
    QUOTA_EXHAUSTED("Paused — API Quota Exhausted"),
    RATE_LIMITED("Paused — Rate Limit Cooldown"),
    MANUAL_PAUSED("Paused by Admin"),
    AUTH_OR_CONFIG_ERROR("Paused — Configuration Error")
}

data class AiQuotaErrorClassification(
    val kind: AiQuotaErrorKind,
    val retryAfterMs: Long? = null,
    val userMessage: String,
    val shouldPauseBatchImmediately: Boolean
)

data class AiQuotaBackoffPolicy(
    val baseDelayMs: Long = 2_000L,
    val multiplier: Double = 2.0,
    val maxDelayMs: Long = 60_000L,
    val maxRateLimitRetries: Int = 3,
    val maxServerRetries: Int = 2,
    val maxConsecutiveRateLimitItems: Int = 2,
    val quotaCooldownMs: Long = 15 * 60_000L,
    val rateLimitPauseCooldownMs: Long = 60_000L,
    val interItemDelayMs: Long = 350L,
    val maxServerRetryHintMs: Long = 30 * 60_000L,
    val jitterRatio: Double = 0.2
) {
    fun computeDelayMs(attempt: Int, serverRetryAfterMs: Long? = null, randomValue: Double = Random.nextDouble()): Long {
        val safeAttempt = attempt.coerceAtLeast(1)
        val rawExp = (baseDelayMs.toDouble() * multiplier.pow((safeAttempt - 1).toDouble()))
            .toLong()
            .coerceAtMost(maxDelayMs)
        val jittered = if (jitterRatio > 0.0) {
            val spread = (rawExp * jitterRatio).toLong()
            val delta = ((randomValue * 2.0 - 1.0) * spread).toLong()
            (rawExp + delta).coerceAtLeast(baseDelayMs.coerceAtMost(rawExp))
        } else {
            rawExp
        }
        return if (serverRetryAfterMs != null && serverRetryAfterMs > 0L) {
            maxOf(jittered, serverRetryAfterMs).coerceAtMost(maxServerRetryHintMs)
        } else {
            jittered.coerceAtMost(maxDelayMs)
        }
    }
}

data class AiBatchCheckpoint(
    val batchScope: String = "ALL",
    val onlyFailed: Boolean = false,
    val isPaused: Boolean = false,
    val pauseKind: AiBatchPauseKind = AiBatchPauseKind.NONE,
    val lastProcessedCandidateId: String = "",
    val lastProcessedRowNumber: Int = 0,
    val nextCandidateId: String = "",
    val nextResumeRowNumber: Int = 0,
    val totalInRun: Int = 0,
    val completedInRun: Int = 0,
    val remainingCount: Int = 0,
    val skippedAlreadyEnriched: Int = 0,
    val enrichedIds: Set<String> = emptySet(),
    val failedIds: Set<String> = emptySet(),
    val rateLimitedIds: Set<String> = emptySet(),
    val retryAfterEpochMs: Long = 0L,
    val backoffAttempt: Int = 0,
    val consecutiveRateLimitHits: Int = 0,
    val currentBatchNumber: Int = 0,
    val totalBatchesEstimated: Int = 0,
    val autoResumeEnabled: Boolean = true,
    val lastError: String = "",
    val savedAtEpochMs: Long = 0L
) {
    val hasPendingWork: Boolean
        get() = remainingCount > 0 && (isPaused || nextCandidateId.isNotBlank())

    fun encode(): String {
        fun esc(s: String): String = s
            .replace("\\", "\\\\")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("=", "\\e")

        return buildString {
            appendLine("v=1")
            appendLine("batchScope=${esc(batchScope)}")
            appendLine("onlyFailed=$onlyFailed")
            appendLine("isPaused=$isPaused")
            appendLine("pauseKind=${pauseKind.name}")
            appendLine("lastProcessedCandidateId=${esc(lastProcessedCandidateId)}")
            appendLine("lastProcessedRowNumber=$lastProcessedRowNumber")
            appendLine("nextCandidateId=${esc(nextCandidateId)}")
            appendLine("nextResumeRowNumber=$nextResumeRowNumber")
            appendLine("totalInRun=$totalInRun")
            appendLine("completedInRun=$completedInRun")
            appendLine("remainingCount=$remainingCount")
            appendLine("skippedAlreadyEnriched=$skippedAlreadyEnriched")
            appendLine("enrichedIds=${esc(enrichedIds.joinToString(","))}")
            appendLine("failedIds=${esc(failedIds.joinToString(","))}")
            appendLine("rateLimitedIds=${esc(rateLimitedIds.joinToString(","))}")
            appendLine("retryAfterEpochMs=$retryAfterEpochMs")
            appendLine("backoffAttempt=$backoffAttempt")
            appendLine("consecutiveRateLimitHits=$consecutiveRateLimitHits")
            appendLine("currentBatchNumber=$currentBatchNumber")
            appendLine("totalBatchesEstimated=$totalBatchesEstimated")
            appendLine("autoResumeEnabled=$autoResumeEnabled")
            appendLine("lastError=${esc(lastError.take(500))}")
            appendLine("savedAtEpochMs=$savedAtEpochMs")
        }
    }

    companion object {
        fun decode(raw: String): AiBatchCheckpoint? {
            if (raw.isBlank()) return null
            fun unesc(s: String): String {
                val out = StringBuilder(s.length)
                var i = 0
                while (i < s.length) {
                    val ch = s[i]
                    if (ch == '\\' && i + 1 < s.length) {
                        when (val next = s[i + 1]) {
                            'n' -> out.append('\n')
                            'r' -> out.append('\r')
                            'e' -> out.append('=')
                            '\\' -> out.append('\\')
                            else -> out.append(next)
                        }
                        i += 2
                    } else {
                        out.append(ch)
                        i++
                    }
                }
                return out.toString()
            }

            val map = mutableMapOf<String, String>()
            raw.lineSequence().forEach { line ->
                val sep = line.indexOf('=')
                if (sep > 0) {
                    map[line.substring(0, sep)] = unesc(line.substring(sep + 1))
                }
            }
            if (map["v"] != "1") return null
            fun parseSet(key: String): Set<String> =
                map[key].orEmpty().split(',').map { it.trim() }.filter { it.isNotBlank() }.toSet()

            return AiBatchCheckpoint(
                batchScope = map["batchScope"] ?: "ALL",
                onlyFailed = map["onlyFailed"].toBoolean(),
                isPaused = map["isPaused"].toBoolean(),
                pauseKind = enumValues<AiBatchPauseKind>().firstOrNull { it.name == map["pauseKind"] }
                    ?: AiBatchPauseKind.NONE,
                lastProcessedCandidateId = map["lastProcessedCandidateId"].orEmpty(),
                lastProcessedRowNumber = map["lastProcessedRowNumber"]?.toIntOrNull() ?: 0,
                nextCandidateId = map["nextCandidateId"].orEmpty(),
                nextResumeRowNumber = map["nextResumeRowNumber"]?.toIntOrNull() ?: 0,
                totalInRun = map["totalInRun"]?.toIntOrNull() ?: 0,
                completedInRun = map["completedInRun"]?.toIntOrNull() ?: 0,
                remainingCount = map["remainingCount"]?.toIntOrNull() ?: 0,
                skippedAlreadyEnriched = map["skippedAlreadyEnriched"]?.toIntOrNull() ?: 0,
                enrichedIds = parseSet("enrichedIds"),
                failedIds = parseSet("failedIds"),
                rateLimitedIds = parseSet("rateLimitedIds"),
                retryAfterEpochMs = map["retryAfterEpochMs"]?.toLongOrNull() ?: 0L,
                backoffAttempt = map["backoffAttempt"]?.toIntOrNull() ?: 0,
                consecutiveRateLimitHits = map["consecutiveRateLimitHits"]?.toIntOrNull() ?: 0,
                currentBatchNumber = map["currentBatchNumber"]?.toIntOrNull() ?: 0,
                totalBatchesEstimated = map["totalBatchesEstimated"]?.toIntOrNull() ?: 0,
                autoResumeEnabled = map["autoResumeEnabled"]?.toBooleanStrictOrNull() ?: true,
                lastError = map["lastError"].orEmpty(),
                savedAtEpochMs = map["savedAtEpochMs"]?.toLongOrNull() ?: 0L
            )
        }
    }
}

/**
 * Pure structured extraction payload returned by Gemini (or test harness) for a batch item.
 */
data class ExtractedBatchEnrichment(
    val title: String = "",
    val messageClass: WhatsAppCandidateClass? = null,
    val confidence: Int = 80,
    val category: PropertyCategory? = null,
    val bhkType: BhkType? = null,
    val city: String = "",
    val locality: String = "",
    val monthlyRentInr: Long = 0L,
    val securityDepositInr: Long = 0L,
    val carpetAreaSqFt: Int = 0,
    val furnishingStatus: FurnishingStatus? = null,
    val brokerageTerms: String = "",
    val availabilityDate: String = "",
    val amenitiesCsv: String = ""
)

data class AiBatchRunOutcome(
    val checkpoint: AiBatchCheckpoint,
    val summary: AiBatchProcessingSummary,
    val newlyEnrichedCount: Int,
    val newlyFailedCount: Int,
    val newlyRateLimitedCount: Int,
    val duplicateWritesPrevented: Int
)

object AiBatchQuotaEngine {
    private val RETRY_SECONDS_REGEX = Regex(
        """(?:retry(?:\s+after|\s+in)?|please retry in)\s*[:=]?\s*(\d+(?:\.\d+)?)\s*(ms|s|sec|seconds|m|min|minutes)?""",
        RegexOption.IGNORE_CASE
    )
    private val DAILY_QUOTA_PHRASES = listOf(
        "exceeded your current quota",
        "quota exceeded",
        "daily quota",
        "per day",
        "per_day",
        "generate_content_free_tier",
        "billing",
        "resource_exhausted",
        "resource exhausted"
    )
    private val RATE_LIMIT_PHRASES = listOf(
        "429",
        "too many requests",
        "rate limit",
        "rate_limit",
        "ratelimit",
        "requests per minute",
        "tokens per minute",
        "rpm",
        "tpm",
        "per minute",
        "per_minute"
    )
    private val AUTH_PHRASES = listOf(
        "app check",
        "unauthenticated",
        "permission denied",
        "api key",
        "invalid_api_key",
        "401",
        "403"
    )
    private val TRANSIENT_SERVER_PHRASES = listOf(
        "503",
        "504",
        "unavailable",
        "overloaded",
        "high demand",
        "deadline exceeded",
        "timeout",
        "timed out",
        "connection reset",
        "socket"
    )

    fun classifyError(error: Throwable, messageOverride: String? = null): AiQuotaErrorClassification {
        val className = error::class.simpleName.orEmpty().lowercase(Locale.ROOT)
        val rawMsg = (messageOverride ?: error.message ?: error.localizedMessage.orEmpty()).trim()
        val lower = rawMsg.lowercase(Locale.ROOT)
        val retryAfterMs = parseRetryAfterMs(rawMsg)

        // 1. Auth / App Check / config errors — never retry
        if (AUTH_PHRASES.any { it in lower }) {
            return AiQuotaErrorClassification(
                kind = AiQuotaErrorKind.AUTH_OR_CONFIG,
                retryAfterMs = null,
                userMessage = "Gemini access/App Check error — verify Firebase AI Logic configuration before resuming.",
                shouldPauseBatchImmediately = true
            )
        }

        // 2. Hard quota exhaustion vs temporary per-minute rate limit
        val isQuotaClass = className.contains("quotaexceeded")
        val hasDailyQuotaPhrase = DAILY_QUOTA_PHRASES.any { it in lower }
        val hasRatePhrase = RATE_LIMIT_PHRASES.any { it in lower }

        if (isQuotaClass || hasDailyQuotaPhrase) {
            // If explicitly a short per-minute/second retry hint AND not a daily/billing exhaustion, treat as temporary rate limit
            val isExplicitDaily = lower.contains("per day") || lower.contains("per_day") ||
                lower.contains("daily") || lower.contains("billing") || lower.contains("current quota")
            val isShortRetry = retryAfterMs != null && retryAfterMs in 1_000L..120_000L
            if (!isExplicitDaily && (hasRatePhrase || isShortRetry)) {
                return AiQuotaErrorClassification(
                    kind = AiQuotaErrorKind.TEMPORARY_RATE_LIMIT,
                    retryAfterMs = retryAfterMs,
                    userMessage = "Gemini rate limit reached (429). Waiting with exponential backoff before resuming.",
                    shouldPauseBatchImmediately = false
                )
            }
            return AiQuotaErrorClassification(
                kind = AiQuotaErrorKind.QUOTA_EXHAUSTED,
                retryAfterMs = retryAfterMs,
                userMessage = "Gemini API quota exhausted. Batch paused cleanly at checkpoint — resume once quota resets.",
                shouldPauseBatchImmediately = true
            )
        }

        // 3. Temporary rate limit (429 / RPM / TPM)
        if (hasRatePhrase) {
            return AiQuotaErrorClassification(
                kind = AiQuotaErrorKind.TEMPORARY_RATE_LIMIT,
                retryAfterMs = retryAfterMs,
                userMessage = "Temporary Gemini rate limit (429). Applying exponential backoff.",
                shouldPauseBatchImmediately = false
            )
        }

        // 4. Transient timeout / 503 / 504 / overloaded
        if (className.contains("timeout") || TRANSIENT_SERVER_PHRASES.any { it in lower }) {
            return AiQuotaErrorClassification(
                kind = AiQuotaErrorKind.TRANSIENT_SERVER,
                retryAfterMs = retryAfterMs,
                userMessage = "Temporary Gemini service delay. Retrying with backoff.",
                shouldPauseBatchImmediately = false
            )
        }

        // 5. Item-level error (e.g., malformed JSON / single row issue)
        return AiQuotaErrorClassification(
            kind = AiQuotaErrorKind.ITEM_ERROR,
            retryAfterMs = null,
            userMessage = rawMsg.ifBlank { "AI extraction error" },
            shouldPauseBatchImmediately = false
        )
    }

    fun parseRetryAfterMs(message: String): Long? {
        val match = RETRY_SECONDS_REGEX.find(message) ?: return null
        val value = match.groupValues[1].toDoubleOrNull() ?: return null
        val unit = match.groupValues[2].lowercase(Locale.ROOT)
        val ms = when {
            unit == "ms" -> value.toLong()
            unit.startsWith("m") -> (value * 60_000.0).toLong()
            else -> (value * 1_000.0).toLong()
        }
        return ms.coerceIn(500L, 60 * 60_000L)
    }

    fun formatCountdown(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val m = safe / 60
        val s = safe % 60
        return if (m > 0) "${m}m ${s.toString().padStart(2, '0')}s" else "${s}s"
    }

    /**
     * Executes resumable, quota-aware AI enrichment across eligible candidates.
     * - Skips already-enriched records (both audit tag and checkpoint enrichedIds)
     * - Resumes strictly from checkpoint.nextCandidateId when present
     * - Uses deterministic candidate IDs for writes (zero duplicate Firestore writes)
     * - Immediately pauses on QUOTA_EXHAUSTED or AUTH_OR_CONFIG without hammering Gemini
     * - Uses bounded exponential backoff for temporary rate limits and transient errors
     */
    suspend fun runResumableBatch(
        candidates: List<WhatsAppImportCandidateEntity>,
        existingCheckpoint: AiBatchCheckpoint?,
        onlyFailed: Boolean,
        batchScope: String = "ALL",
        batchWindowSize: Int = 25,
        autoResumeEnabled: Boolean = true,
        policy: AiQuotaBackoffPolicy = AiQuotaBackoffPolicy(),
        actorName: String,
        formatTimestamp: (Long) -> String,
        nowProvider: () -> Long,
        delayFn: suspend (Long) -> Unit,
        isPauseRequested: () -> Boolean = { false },
        extractFn: suspend (WhatsAppImportCandidateEntity) -> ExtractedBatchEnrichment,
        onPersistCandidate: suspend (WhatsAppImportCandidateEntity) -> Unit,
        onProgress: suspend (AiBatchCheckpoint, AiBatchProcessingSummary) -> Unit
    ): AiBatchRunOutcome {
        val knownEnrichedIds = mutableSetOf<String>()
        val knownFailedIds = mutableSetOf<String>()
        val knownRateLimitedIds = mutableSetOf<String>()

        if (existingCheckpoint != null &&
            existingCheckpoint.batchScope == batchScope &&
            existingCheckpoint.onlyFailed == onlyFailed
        ) {
            knownEnrichedIds.addAll(existingCheckpoint.enrichedIds)
            knownFailedIds.addAll(existingCheckpoint.failedIds)
            knownRateLimitedIds.addAll(existingCheckpoint.rateLimitedIds)
        }

        // Track already-enriched records across both persisted tags and checkpoint IDs
        var skippedAlreadyEnriched = 0
        val nonDuplicatePool = candidates
            .filter { it.reviewStatus != CandidateReviewStatus.DUPLICATE && it.convertedPropertyId.isBlank() }
            .sortedWith(compareBy<WhatsAppImportCandidateEntity> { it.sourceRowNumber }.thenBy { it.id })

        val eligibleUnordered = nonDuplicatePool.filter { cand ->
            val st = LeadIntelligenceEngine.getAiBatchStatus(cand)
            val alreadyEnriched = st == AiBatchItemStatus.ENRICHED || cand.id in knownEnrichedIds
            if (alreadyEnriched) {
                knownEnrichedIds.add(cand.id)
                skippedAlreadyEnriched++
                false
            } else if (onlyFailed) {
                st == AiBatchItemStatus.FAILED ||
                    st == AiBatchItemStatus.RATE_LIMITED ||
                    cand.id in knownFailedIds ||
                    cand.id in knownRateLimitedIds
            } else {
                true
            }
        }

        // Order strictly starting from exact checkpoint cursor if still present
        val resumeCursorId = existingCheckpoint
            ?.takeIf { it.batchScope == batchScope && it.onlyFailed == onlyFailed && it.nextCandidateId.isNotBlank() }
            ?.nextCandidateId
            .orEmpty()

        val orderedTargets = if (resumeCursorId.isNotBlank()) {
            val idx = eligibleUnordered.indexOfFirst { it.id == resumeCursorId }
            if (idx > 0) {
                eligibleUnordered.drop(idx) + eligibleUnordered.take(idx)
            } else {
                eligibleUnordered
            }
        } else {
            eligibleUnordered
        }

        val totalPoolCount = orderedTargets.size
        val nowStart = nowProvider()

        if (totalPoolCount == 0) {
            if (existingCheckpoint != null && existingCheckpoint.hasPendingWork && candidates.isEmpty()) {
                val waitSummary = AiBatchProcessingSummary(
                    isRunning = false,
                    isPaused = true,
                    pauseKind = existingCheckpoint.pauseKind,
                    processed = existingCheckpoint.completedInRun,
                    total = existingCheckpoint.totalInRun,
                    remainingCount = existingCheckpoint.remainingCount,
                    skippedAlreadyEnriched = existingCheckpoint.skippedAlreadyEnriched,
                    backoffAttempt = existingCheckpoint.backoffAttempt,
                    retryAfterEpochMs = existingCheckpoint.retryAfterEpochMs,
                    autoResumeEnabled = autoResumeEnabled,
                    currentBatchNumber = existingCheckpoint.currentBatchNumber,
                    totalBatchesEstimated = existingCheckpoint.totalBatchesEstimated,
                    lastProcessedRowNumber = existingCheckpoint.lastProcessedRowNumber,
                    nextResumeRowNumber = existingCheckpoint.nextResumeRowNumber,
                    hasCheckpoint = true,
                    checkpointSavedAtMs = existingCheckpoint.savedAtEpochMs,
                    statusMessage = "Waiting for Firestore candidates to load — checkpoint at Row #${existingCheckpoint.nextResumeRowNumber} preserved.",
                    lastError = existingCheckpoint.lastError.ifBlank { null }
                )
                onProgress(existingCheckpoint, waitSummary)
                return AiBatchRunOutcome(existingCheckpoint, waitSummary, 0, 0, 0, 0)
            }
            val cleared = AiBatchCheckpoint(
                batchScope = batchScope,
                onlyFailed = onlyFailed,
                isPaused = false,
                pauseKind = AiBatchPauseKind.NONE,
                totalInRun = 0,
                completedInRun = 0,
                remainingCount = 0,
                skippedAlreadyEnriched = skippedAlreadyEnriched,
                enrichedIds = knownEnrichedIds.toSet(),
                autoResumeEnabled = autoResumeEnabled,
                savedAtEpochMs = nowStart
            )
            val doneMsg = if (onlyFailed) {
                "No failed or rate-limited candidates left to retry."
            } else {
                "All $skippedAlreadyEnriched non-duplicate candidates are already AI-enriched. Nothing re-processed."
            }
            val summary = AiBatchProcessingSummary(
                isRunning = false,
                isPaused = false,
                processed = skippedAlreadyEnriched,
                total = skippedAlreadyEnriched,
                remainingCount = 0,
                skippedAlreadyEnriched = skippedAlreadyEnriched,
                enrichedCount = knownEnrichedIds.size,
                autoResumeEnabled = autoResumeEnabled,
                hasCheckpoint = false,
                checkpointSavedAtMs = nowStart,
                statusMessage = doneMsg
            )
            onProgress(cleared, summary)
            return AiBatchRunOutcome(cleared, summary, 0, 0, 0, skippedAlreadyEnriched)
        }

        val safeWindow = batchWindowSize.coerceAtLeast(1)
        val totalBatches = (totalPoolCount + safeWindow - 1) / safeWindow
        val baselineCompleted = existingCheckpoint
            ?.takeIf { it.batchScope == batchScope && it.onlyFailed == onlyFailed && it.isPaused }
            ?.completedInRun ?: 0
        val effectiveTotal = (baselineCompleted + totalPoolCount).coerceAtLeast(totalPoolCount)

        var newlyEnriched = 0
        var newlyFailed = 0
        var newlyRateLimited = 0
        var consecutiveRateLimitItems = 0
        var lastProcessedId = existingCheckpoint?.lastProcessedCandidateId.orEmpty()
        var lastProcessedRow = existingCheckpoint?.lastProcessedRowNumber ?: 0
        var latestBackoffAttempt = 0
        var persistedIds = mutableSetOf<String>()
        var duplicateWritesPrevented = 0

        var pauseKind = AiBatchPauseKind.NONE
        var pauseRetryAtMs = 0L
        var pauseErrorMsg = ""
        var resumeFromIndex = orderedTargets.size

        fun buildCheckpoint(idxNext: Int, paused: Boolean, pKind: AiBatchPauseKind, retryAt: Long, err: String): AiBatchCheckpoint {
            val remaining = (orderedTargets.size - idxNext).coerceAtLeast(0)
            val nextCand = if (idxNext in orderedTargets.indices) orderedTargets[idxNext] else null
            val batchNum = if (totalPoolCount == 0) 0 else min(totalBatches, (idxNext / safeWindow) + 1)
            return AiBatchCheckpoint(
                batchScope = batchScope,
                onlyFailed = onlyFailed,
                isPaused = paused,
                pauseKind = pKind,
                lastProcessedCandidateId = lastProcessedId,
                lastProcessedRowNumber = lastProcessedRow,
                nextCandidateId = nextCand?.id.orEmpty(),
                nextResumeRowNumber = nextCand?.sourceRowNumber ?: 0,
                totalInRun = effectiveTotal,
                completedInRun = baselineCompleted + idxNext,
                remainingCount = remaining,
                skippedAlreadyEnriched = skippedAlreadyEnriched,
                enrichedIds = knownEnrichedIds.toSet(),
                failedIds = knownFailedIds.toSet(),
                rateLimitedIds = knownRateLimitedIds.toSet(),
                retryAfterEpochMs = retryAt,
                backoffAttempt = latestBackoffAttempt,
                consecutiveRateLimitHits = consecutiveRateLimitItems,
                currentBatchNumber = batchNum,
                totalBatchesEstimated = totalBatches,
                autoResumeEnabled = autoResumeEnabled,
                lastError = err.take(500),
                savedAtEpochMs = nowProvider()
            )
        }

        fun buildSummary(cp: AiBatchCheckpoint, running: Boolean, msg: String, err: String?): AiBatchProcessingSummary {
            val nowMs = nowProvider()
            val waitSec = if (cp.retryAfterEpochMs > nowMs) ((cp.retryAfterEpochMs - nowMs + 999L) / 1000L).toInt() else 0
            return AiBatchProcessingSummary(
                isRunning = running,
                isPaused = cp.isPaused,
                pauseKind = cp.pauseKind,
                processed = cp.completedInRun,
                total = cp.totalInRun,
                remainingCount = cp.remainingCount,
                skippedAlreadyEnriched = skippedAlreadyEnriched,
                enrichedCount = newlyEnriched,
                failedCount = newlyFailed,
                rateLimitedCount = newlyRateLimited,
                backoffAttempt = cp.backoffAttempt,
                retryAfterEpochMs = cp.retryAfterEpochMs,
                retryAvailableInSec = waitSec,
                autoResumeEnabled = autoResumeEnabled,
                currentBatchNumber = cp.currentBatchNumber,
                totalBatchesEstimated = cp.totalBatchesEstimated,
                lastProcessedRowNumber = cp.lastProcessedRowNumber,
                nextResumeRowNumber = cp.nextResumeRowNumber,
                hasCheckpoint = cp.hasPendingWork,
                checkpointSavedAtMs = cp.savedAtEpochMs,
                statusMessage = msg,
                lastError = err
            )
        }

        val initialCp = buildCheckpoint(0, paused = false, pKind = AiBatchPauseKind.NONE, retryAt = 0L, err = "")
        onProgress(
            initialCp,
            buildSummary(
                initialCp,
                running = true,
                msg = "Starting batch 1/$totalBatches ($totalPoolCount pending, $skippedAlreadyEnriched already enriched skipped)…",
                err = null
            )
        )

        var idx = 0
        while (idx < orderedTargets.size) {
            if (isPauseRequested()) {
                pauseKind = AiBatchPauseKind.MANUAL_PAUSED
                pauseErrorMsg = "Paused by admin. Resume continues from Row #${orderedTargets[idx].sourceRowNumber}."
                resumeFromIndex = idx
                break
            }

            val candidate = orderedTargets[idx]
            // Final safety guard: never re-process an already enriched record
            if (candidate.id in knownEnrichedIds || LeadIntelligenceEngine.getAiBatchStatus(candidate) == AiBatchItemStatus.ENRICHED) {
                knownEnrichedIds.add(candidate.id)
                skippedAlreadyEnriched++
                idx++
                continue
            }

            var itemDone = false
            var rateLimitAttempts = 0
            var serverAttempts = 0

            while (!itemDone) {
                if (isPauseRequested()) {
                    pauseKind = AiBatchPauseKind.MANUAL_PAUSED
                    pauseErrorMsg = "Paused by admin. Resume continues from Row #${candidate.sourceRowNumber}."
                    resumeFromIndex = idx
                    break
                }

                try {
                    val draft = extractFn(candidate)
                    val now = nowProvider()
                    val nowLabel = formatTimestamp(now)
                    val updatedBase = candidate.copy(
                        extractedTitle = draft.title.trim().takeIf { it.length >= 6 } ?: candidate.extractedTitle,
                        messageClass = draft.messageClass ?: candidate.messageClass,
                        classificationConfidence = draft.confidence.coerceIn(40, 99),
                        category = draft.category?.takeIf { it.isResidential } ?: candidate.category,
                        bhkType = draft.bhkType?.takeIf { it != BhkType.NOT_APPLICABLE } ?: candidate.bhkType,
                        city = draft.city.trim().ifBlank { candidate.city },
                        locality = draft.locality.trim().ifBlank { candidate.locality },
                        monthlyRentInr = if (draft.monthlyRentInr > 0L) draft.monthlyRentInr else candidate.monthlyRentInr,
                        securityDepositInr = if (draft.securityDepositInr > 0L) draft.securityDepositInr else candidate.securityDepositInr,
                        carpetAreaSqFt = if (draft.carpetAreaSqFt > 0) draft.carpetAreaSqFt else candidate.carpetAreaSqFt,
                        furnishingStatus = draft.furnishingStatus ?: candidate.furnishingStatus,
                        brokerageTerms = draft.brokerageTerms.trim().ifBlank { candidate.brokerageTerms },
                        availabilityDate = draft.availabilityDate.trim().ifBlank { candidate.availabilityDate },
                        amenitiesCsv = draft.amenitiesCsv.trim().ifBlank { candidate.amenitiesCsv },
                        updatedAt = now
                    )
                    val tagged = LeadIntelligenceEngine.withAiBatchStatus(
                        candidate = updatedBase,
                        status = AiBatchItemStatus.ENRICHED,
                        noteLine = "$nowLabel: AI enriched (${draft.confidence}% conf) by $actorName"
                    )
                    if (persistedIds.add(tagged.id)) {
                        onPersistCandidate(tagged)
                    } else {
                        duplicateWritesPrevented++
                    }
                    knownEnrichedIds.add(candidate.id)
                    knownFailedIds.remove(candidate.id)
                    knownRateLimitedIds.remove(candidate.id)
                    newlyEnriched++
                    consecutiveRateLimitItems = 0
                    latestBackoffAttempt = 0
                    lastProcessedId = candidate.id
                    lastProcessedRow = candidate.sourceRowNumber
                    itemDone = true
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val classified = classifyError(e)
                    when (classified.kind) {
                        AiQuotaErrorKind.QUOTA_EXHAUSTED -> {
                            val now = nowProvider()
                            val cooldown = classified.retryAfterMs ?: policy.quotaCooldownMs
                            pauseKind = AiBatchPauseKind.QUOTA_EXHAUSTED
                            pauseRetryAtMs = now + cooldown
                            pauseErrorMsg = classified.userMessage
                            resumeFromIndex = idx // exact checkpoint: retry THIS row when quota resets
                            knownRateLimitedIds.add(candidate.id)
                            newlyRateLimited++
                            val tagged = LeadIntelligenceEngine.withAiBatchStatus(
                                candidate = candidate.copy(updatedAt = now),
                                status = AiBatchItemStatus.RATE_LIMITED,
                                noteLine = "${formatTimestamp(now)}: AI paused (quota exhausted)"
                            )
                            if (persistedIds.add(tagged.id)) {
                                onPersistCandidate(tagged)
                            }
                            break
                        }

                        AiQuotaErrorKind.AUTH_OR_CONFIG -> {
                            pauseKind = AiBatchPauseKind.AUTH_OR_CONFIG_ERROR
                            pauseRetryAtMs = 0L
                            pauseErrorMsg = classified.userMessage
                            resumeFromIndex = idx
                            break
                        }

                        AiQuotaErrorKind.TEMPORARY_RATE_LIMIT -> {
                            rateLimitAttempts++
                            latestBackoffAttempt = rateLimitAttempts
                            if (rateLimitAttempts <= policy.maxRateLimitRetries) {
                                val waitMs = policy.computeDelayMs(rateLimitAttempts, classified.retryAfterMs)
                                val cpWait = buildCheckpoint(
                                    idxNext = idx,
                                    paused = false,
                                    pKind = AiBatchPauseKind.NONE,
                                    retryAt = nowProvider() + waitMs,
                                    err = classified.userMessage
                                )
                                onProgress(
                                    cpWait,
                                    buildSummary(
                                        cpWait,
                                        running = true,
                                        msg = "Rate limited on Row #${candidate.sourceRowNumber} — backoff retry $rateLimitAttempts/${policy.maxRateLimitRetries} in ${(waitMs + 999L) / 1000L}s…",
                                        err = classified.userMessage
                                    )
                                )
                                delayFn(waitMs)
                            } else {
                                val now = nowProvider()
                                consecutiveRateLimitItems++
                                knownRateLimitedIds.add(candidate.id)
                                newlyRateLimited++
                                val tagged = LeadIntelligenceEngine.withAiBatchStatus(
                                    candidate = candidate.copy(updatedAt = now),
                                    status = AiBatchItemStatus.RATE_LIMITED,
                                    noteLine = "${formatTimestamp(now)}: AI Rate Limited after $rateLimitAttempts backoff retries"
                                )
                                if (persistedIds.add(tagged.id)) {
                                    onPersistCandidate(tagged)
                                }
                                lastProcessedId = candidate.id
                                lastProcessedRow = candidate.sourceRowNumber

                                val cooldown = classified.retryAfterMs ?: policy.computeDelayMs(
                                    attempt = policy.maxRateLimitRetries + consecutiveRateLimitItems,
                                    serverRetryAfterMs = policy.rateLimitPauseCooldownMs
                                )
                                // Pause cleanly instead of repeatedly hammering remaining rows
                                if (consecutiveRateLimitItems >= policy.maxConsecutiveRateLimitItems || classified.retryAfterMs != null) {
                                    pauseKind = AiBatchPauseKind.RATE_LIMITED
                                    pauseRetryAtMs = now + cooldown
                                    pauseErrorMsg = "Rate limit persisted after backoff retries. Paused at checkpoint — resume in ${formatCountdown(((cooldown + 999L) / 1000L).toInt())}."
                                    resumeFromIndex = idx // exact record stays pending in retry queue
                                    break
                                } else {
                                    itemDone = true
                                }
                            }
                        }

                        AiQuotaErrorKind.TRANSIENT_SERVER -> {
                            serverAttempts++
                            latestBackoffAttempt = serverAttempts
                            if (serverAttempts <= policy.maxServerRetries) {
                                val waitMs = policy.computeDelayMs(serverAttempts, classified.retryAfterMs)
                                val cpWait = buildCheckpoint(
                                    idxNext = idx,
                                    paused = false,
                                    pKind = AiBatchPauseKind.NONE,
                                    retryAt = nowProvider() + waitMs,
                                    err = classified.userMessage
                                )
                                onProgress(
                                    cpWait,
                                    buildSummary(
                                        cpWait,
                                        running = true,
                                        msg = "Temporary server delay on Row #${candidate.sourceRowNumber} — retry $serverAttempts/${policy.maxServerRetries} in ${(waitMs + 999L) / 1000L}s…",
                                        err = classified.userMessage
                                    )
                                )
                                delayFn(waitMs)
                            } else {
                                val now = nowProvider()
                                knownFailedIds.add(candidate.id)
                                newlyFailed++
                                val tagged = LeadIntelligenceEngine.withAiBatchStatus(
                                    candidate = candidate.copy(updatedAt = now),
                                    status = AiBatchItemStatus.FAILED,
                                    noteLine = "${formatTimestamp(now)}: AI Failed (${classified.userMessage.take(60)})"
                                )
                                if (persistedIds.add(tagged.id)) {
                                    onPersistCandidate(tagged)
                                }
                                lastProcessedId = candidate.id
                                lastProcessedRow = candidate.sourceRowNumber
                                itemDone = true
                            }
                        }

                        AiQuotaErrorKind.ITEM_ERROR, AiQuotaErrorKind.NONE -> {
                            val now = nowProvider()
                            knownFailedIds.add(candidate.id)
                            newlyFailed++
                            val tagged = LeadIntelligenceEngine.withAiBatchStatus(
                                candidate = candidate.copy(updatedAt = now),
                                status = AiBatchItemStatus.FAILED,
                                noteLine = "${formatTimestamp(now)}: AI Failed (${classified.userMessage.take(60)})"
                            )
                            if (persistedIds.add(tagged.id)) {
                                onPersistCandidate(tagged)
                            }
                            lastProcessedId = candidate.id
                            lastProcessedRow = candidate.sourceRowNumber
                            itemDone = true
                        }
                    }
                }
            }

            if (pauseKind != AiBatchPauseKind.NONE) {
                break
            }

            idx++
            val cpProgress = buildCheckpoint(idx, paused = false, pKind = AiBatchPauseKind.NONE, retryAt = 0L, err = "")
            val batchTag = "Batch ${cpProgress.currentBatchNumber}/$totalBatches"
            onProgress(
                cpProgress,
                buildSummary(
                    cpProgress,
                    running = true,
                    msg = "$batchTag • ${cpProgress.completedInRun}/${cpProgress.totalInRun} processed ($newlyEnriched enriched, ${cpProgress.remainingCount} remaining)…",
                    err = null
                )
            )
            if (idx < orderedTargets.size && policy.interItemDelayMs > 0L) {
                delayFn(policy.interItemDelayMs)
            }
        }

        val isPaused = pauseKind != AiBatchPauseKind.NONE
        val finalCheckpoint = buildCheckpoint(
            idxNext = if (isPaused) resumeFromIndex else orderedTargets.size,
            paused = isPaused,
            pKind = pauseKind,
            retryAt = if (isPaused) pauseRetryAtMs else 0L,
            err = if (isPaused) pauseErrorMsg else ""
        )
        val finalMsg = when (pauseKind) {
            AiBatchPauseKind.QUOTA_EXHAUSTED ->
                "Paused for API quota at Row #${finalCheckpoint.nextResumeRowNumber}. $newlyEnriched enriched, ${finalCheckpoint.remainingCount} remaining. Checkpoint saved."
            AiBatchPauseKind.RATE_LIMITED ->
                "Paused for rate-limit cooldown at Row #${finalCheckpoint.nextResumeRowNumber}. $newlyEnriched enriched, ${finalCheckpoint.remainingCount} remaining."
            AiBatchPauseKind.MANUAL_PAUSED ->
                "Paused at Row #${finalCheckpoint.nextResumeRowNumber}. $newlyEnriched enriched, ${finalCheckpoint.remainingCount} remaining. Tap Resume Processing to continue."
            AiBatchPauseKind.AUTH_OR_CONFIG_ERROR ->
                "Paused due to access/config error at Row #${finalCheckpoint.nextResumeRowNumber}. ${finalCheckpoint.remainingCount} remaining."
            AiBatchPauseKind.NONE -> buildString {
                append("AI completed: $newlyEnriched enriched")
                if (newlyFailed > 0) append(", $newlyFailed failed")
                if (newlyRateLimited > 0) append(", $newlyRateLimited rate-limited")
                if (skippedAlreadyEnriched > 0) append(", $skippedAlreadyEnriched already enriched skipped")
                append(". Nothing was auto-published.")
            }
        }
        val finalSummary = buildSummary(
            cp = finalCheckpoint,
            running = false,
            msg = finalMsg,
            err = if (isPaused || newlyFailed > 0 || newlyRateLimited > 0) pauseErrorMsg.ifBlank { null } else null
        )
        onProgress(finalCheckpoint, finalSummary)
        return AiBatchRunOutcome(
            checkpoint = finalCheckpoint,
            summary = finalSummary,
            newlyEnrichedCount = newlyEnriched,
            newlyFailedCount = newlyFailed,
            newlyRateLimitedCount = newlyRateLimited,
            duplicateWritesPrevented = duplicateWritesPrevented
        )
    }
}
