package com.example

import com.example.data.model.AiBatchCheckpoint
import com.example.data.model.AiBatchItemStatus
import com.example.data.model.AiBatchPauseKind
import com.example.data.model.AiBatchQuotaEngine
import com.example.data.model.AiQuotaBackoffPolicy
import com.example.data.model.AiQuotaErrorKind
import com.example.data.model.BulkImportPipelineEngine
import com.example.data.model.ExtractedBatchEnrichment
import com.example.data.model.LeadIntelligenceEngine
import com.example.data.model.WhatsAppCandidateCsvEngine
import com.example.data.model.WhatsAppImportCandidateEntity
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiBatchQuotaUnitTest {

    private fun sampleCandidate(id: String, row: Int, text: String = "2BHK HSR Layout 35k rent"): WhatsAppImportCandidateEntity =
        WhatsAppImportCandidateEntity(
            id = id,
            batchId = "batch_q",
            sourceFileName = "test.csv",
            sourceRowNumber = row,
            sourceReference = "test.csv • Row #$row",
            originalMessageDate = "2026-10-15",
            rawMessageText = text,
            city = "Bengaluru",
            locality = "HSR Layout"
        )

    @Test
    fun classifyError_distinguishesDailyQuotaFromRateLimitAuthAndServerErrors() {
        val dailyQuota = AiBatchQuotaEngine.classifyError(
            RuntimeException("RESOURCE_EXHAUSTED: You exceeded your current quota, check your billing plan.")
        )
        assertEquals(AiQuotaErrorKind.QUOTA_EXHAUSTED, dailyQuota.kind)
        assertTrue(dailyQuota.shouldPauseBatchImmediately)

        val temp429 = AiBatchQuotaEngine.classifyError(
            RuntimeException("HTTP 429 Too Many Requests. Please retry in 12s.")
        )
        assertEquals(AiQuotaErrorKind.TEMPORARY_RATE_LIMIT, temp429.kind)
        assertEquals(12_000L, temp429.retryAfterMs)
        assertFalse(temp429.shouldPauseBatchImmediately)

        val authErr = AiBatchQuotaEngine.classifyError(
            RuntimeException("403 App Check token rejected")
        )
        assertEquals(AiQuotaErrorKind.AUTH_OR_CONFIG, authErr.kind)
        assertTrue(authErr.shouldPauseBatchImmediately)

        val serverErr = AiBatchQuotaEngine.classifyError(
            RuntimeException("503 Service Unavailable: model overloaded")
        )
        assertEquals(AiQuotaErrorKind.TRANSIENT_SERVER, serverErr.kind)
        assertFalse(serverErr.shouldPauseBatchImmediately)

        val itemErr = AiBatchQuotaEngine.classifyError(
            IllegalStateException("Malformed JSON field")
        )
        assertEquals(AiQuotaErrorKind.ITEM_ERROR, itemErr.kind)
    }

    @Test
    fun exponentialBackoff_scalesCorrectlyRespectsRetryAfterAndCaps() {
        val policy = AiQuotaBackoffPolicy(
            baseDelayMs = 2_000L,
            multiplier = 2.0,
            maxDelayMs = 10_000L,
            jitterRatio = 0.0
        )
        assertEquals(2_000L, policy.computeDelayMs(1))
        assertEquals(4_000L, policy.computeDelayMs(2))
        assertEquals(8_000L, policy.computeDelayMs(3))
        assertEquals(10_000L, policy.computeDelayMs(4))
        assertEquals(15_000L, policy.computeDelayMs(1, serverRetryAfterMs = 15_000L))
    }

    @Test
    fun checkpointEncodeDecode_roundTripsExactStateAndEscapedErrors() {
        val original = AiBatchCheckpoint(
            batchScope = "ALL",
            onlyFailed = false,
            isPaused = true,
            pauseKind = AiBatchPauseKind.QUOTA_EXHAUSTED,
            lastProcessedCandidateId = "cand_55",
            lastProcessedRowNumber = 140,
            nextCandidateId = "cand_56",
            nextResumeRowNumber = 142,
            totalInRun = 206,
            completedInRun = 55,
            remainingCount = 151,
            skippedAlreadyEnriched = 10,
            enrichedIds = setOf("c1", "c2", "c3"),
            rateLimitedIds = setOf("cand_56"),
            retryAfterEpochMs = 1799999999000L,
            backoffAttempt = 2,
            currentBatchNumber = 3,
            totalBatchesEstimated = 9,
            autoResumeEnabled = true,
            lastError = "Quota=exhausted\nretry tomorrow\\later",
            savedAtEpochMs = 1799999000000L
        )
        val decoded = AiBatchCheckpoint.decode(original.encode())
        assertNotNull(decoded)
        assertEquals(original, decoded)
        assertTrue(decoded!!.hasPendingWork)
    }

    @Test
    fun dailyQuotaExhaustion_pausesImmediatelyWithoutRetryStorm() = runBlocking {
        val items = (1..10).map { sampleCandidate("id_$it", it) }
        var aiCalls = 0
        val store = items.associateBy { it.id }.toMutableMap()

        val outcome = AiBatchQuotaEngine.runResumableBatch(
            candidates = store.values.toList(),
            existingCheckpoint = null,
            onlyFailed = false,
            policy = AiQuotaBackoffPolicy(interItemDelayMs = 0L, jitterRatio = 0.0),
            actorName = "Admin",
            formatTimestamp = { "19 Dec" },
            nowProvider = { 1_000_000L },
            delayFn = {},
            extractFn = {
                aiCalls++
                throw RuntimeException("RESOURCE_EXHAUSTED: exceeded your current quota per day")
            },
            onPersistCandidate = { store[it.id] = it },
            onProgress = { _, _ -> }
        )

        assertEquals("Must stop immediately on first quota exhaustion", 1, aiCalls)
        assertTrue(outcome.checkpoint.isPaused)
        assertEquals(AiBatchPauseKind.QUOTA_EXHAUSTED, outcome.checkpoint.pauseKind)
        assertEquals("id_1", outcome.checkpoint.nextCandidateId)
        assertEquals(10, outcome.checkpoint.remainingCount)
        assertTrue(outcome.checkpoint.retryAfterEpochMs > 1_000_000L)
    }

    @Test
    fun persistentRateLimit_backsOffExponentiallyThenPauses() = runBlocking {
        val items = (1..5).map { sampleCandidate("rl_$it", it) }
        val delays = mutableListOf<Long>()
        var attempts = 0
        val store = items.associateBy { it.id }.toMutableMap()

        val outcome = AiBatchQuotaEngine.runResumableBatch(
            candidates = store.values.toList(),
            existingCheckpoint = null,
            onlyFailed = false,
            policy = AiQuotaBackoffPolicy(
                baseDelayMs = 1_000L,
                multiplier = 2.0,
                maxDelayMs = 8_000L,
                maxRateLimitRetries = 3,
                maxConsecutiveRateLimitItems = 1,
                interItemDelayMs = 0L,
                jitterRatio = 0.0
            ),
            actorName = "Admin",
            formatTimestamp = { "19 Dec" },
            nowProvider = { 2_000_000L },
            delayFn = { delays.add(it) },
            extractFn = {
                attempts++
                throw RuntimeException("429 Too Many Requests: rate limit exceeded")
            },
            onPersistCandidate = { store[it.id] = it },
            onProgress = { _, _ -> }
        )

        assertEquals(listOf(1_000L, 2_000L, 4_000L), delays)
        assertEquals(4, attempts) // 1 initial + 3 backoff retries
        assertEquals(AiBatchPauseKind.RATE_LIMITED, outcome.checkpoint.pauseKind)
        assertEquals("rl_1", outcome.checkpoint.nextCandidateId)
        assertEquals(5, outcome.checkpoint.remainingCount)
    }

    @Test
    fun real543RowCsv_interruptionBackoffCheckpointAndFullResumption_zeroDuplicatesOrLostRows() = runBlocking {
        val csvFile = listOf(
            File("../public/assets/aistudio/residential_whatsapp_review_candidates_sep-dec_2026__1__66251fed.csv"),
            File("public/assets/aistudio/residential_whatsapp_review_candidates_sep-dec_2026__1__66251fed.csv")
        ).firstOrNull { it.exists() } ?: return@runBlocking

        val preview = WhatsAppCandidateCsvEngine.parseAndPreviewCsv(
            csvText = csvFile.readText(),
            fileName = csvFile.name,
            importedByUserId = "admin_uid",
            importedByName = "Kavya",
            defaultCity = "Bengaluru"
        )
        val deduped = BulkImportPipelineEngine.deduplicateAndMergeCandidates(preview.candidates, mergeProbable = true)
        val store = deduped.uniqueCandidates.associateBy { it.id }.toMutableMap()
        val totalUnique = store.size
        assertTrue("Expected ~206 unique records from 543-row CSV", totalUnique > 150)

        val orderedIds = store.values
            .sortedWith(compareBy<WhatsAppImportCandidateEntity> { it.sourceRowNumber }.thenBy { it.id })
            .map { it.id }

        val callCountPerId = mutableMapOf<String, Int>()
        val enrichedWriteCountPerId = mutableMapOf<String, Int>()
        val recordedDelays = mutableListOf<Long>()
        var simulatedNow = 1_790_000_000_000L
        var injected429CountOnRow31 = 0
        var injectedQuotaOnRow56 = true
        var manualPauseAfterCount = Int.MAX_VALUE
        var run2Processed = 0

        val policy = AiQuotaBackoffPolicy(
            baseDelayMs = 2_000L,
            multiplier = 2.0,
            maxDelayMs = 16_000L,
            maxRateLimitRetries = 3,
            maxConsecutiveRateLimitItems = 2,
            interItemDelayMs = 0L,
            jitterRatio = 0.0
        )

        // RUN 1: Temporary 429 on #31 (recovers via backoff), daily quota hit on #56 (pauses cleanly)
        val run1 = AiBatchQuotaEngine.runResumableBatch(
            candidates = store.values.toList(),
            existingCheckpoint = null,
            onlyFailed = false,
            batchWindowSize = 25,
            policy = policy,
            actorName = "Kavya",
            formatTimestamp = { "19 Dec" },
            nowProvider = { simulatedNow },
            delayFn = { ms ->
                recordedDelays.add(ms)
                simulatedNow += ms
            },
            extractFn = { cand ->
                callCountPerId[cand.id] = (callCountPerId[cand.id] ?: 0) + 1
                if (cand.id == orderedIds[30] && injected429CountOnRow31 < 2) {
                    injected429CountOnRow31++
                    throw RuntimeException("429 Too Many Requests. Retry in 2s.")
                }
                if (cand.id == orderedIds[55] && injectedQuotaOnRow56) {
                    injectedQuotaOnRow56 = false
                    throw RuntimeException("RESOURCE_EXHAUSTED: exceeded your current quota per day")
                }
                ExtractedBatchEnrichment(confidence = 88)
            },
            onPersistCandidate = { updated ->
                store[updated.id] = updated
                if (LeadIntelligenceEngine.getAiBatchStatus(updated) == AiBatchItemStatus.ENRICHED) {
                    enrichedWriteCountPerId[updated.id] = (enrichedWriteCountPerId[updated.id] ?: 0) + 1
                }
            },
            onProgress = { _, _ -> }
        )

        assertTrue(run1.checkpoint.isPaused)
        assertEquals(AiBatchPauseKind.QUOTA_EXHAUSTED, run1.checkpoint.pauseKind)
        assertEquals(55, run1.newlyEnrichedCount)
        assertEquals(orderedIds[55], run1.checkpoint.nextCandidateId)
        assertEquals(totalUnique - 55, run1.checkpoint.remainingCount)
        assertEquals("Backoff delays must grow exponentially (2s -> 4s)", listOf(2_000L, 4_000L), recordedDelays)

        // Simulate app restart via encode/decode persistence
        val restoredCp1 = AiBatchCheckpoint.decode(run1.checkpoint.encode())!!
        assertEquals(orderedIds[55], restoredCp1.nextCandidateId)

        // RUN 2: Resume from restored checkpoint, simulate admin manual pause after 65 more items
        manualPauseAfterCount = 65
        val run2 = AiBatchQuotaEngine.runResumableBatch(
            candidates = store.values.toList(),
            existingCheckpoint = restoredCp1,
            onlyFailed = false,
            batchWindowSize = 25,
            policy = policy,
            actorName = "Kavya",
            formatTimestamp = { "19 Dec" },
            nowProvider = { simulatedNow },
            delayFn = { simulatedNow += it },
            isPauseRequested = { run2Processed >= manualPauseAfterCount },
            extractFn = { cand ->
                callCountPerId[cand.id] = (callCountPerId[cand.id] ?: 0) + 1
                run2Processed++
                ExtractedBatchEnrichment(confidence = 90)
            },
            onPersistCandidate = { updated ->
                store[updated.id] = updated
                if (LeadIntelligenceEngine.getAiBatchStatus(updated) == AiBatchItemStatus.ENRICHED) {
                    enrichedWriteCountPerId[updated.id] = (enrichedWriteCountPerId[updated.id] ?: 0) + 1
                }
            },
            onProgress = { _, _ -> }
        )

        assertTrue(run2.checkpoint.isPaused)
        assertEquals(AiBatchPauseKind.MANUAL_PAUSED, run2.checkpoint.pauseKind)
        assertEquals(65, run2.newlyEnrichedCount)
        assertEquals(55 + 65, run2.checkpoint.completedInRun)
        assertEquals(orderedIds[120], run2.checkpoint.nextCandidateId)

        // RUN 3: Final resume completes all remaining records
        val restoredCp2 = AiBatchCheckpoint.decode(run2.checkpoint.encode())!!
        val run3 = AiBatchQuotaEngine.runResumableBatch(
            candidates = store.values.toList(),
            existingCheckpoint = restoredCp2,
            onlyFailed = false,
            batchWindowSize = 25,
            policy = policy,
            actorName = "Kavya",
            formatTimestamp = { "19 Dec" },
            nowProvider = { simulatedNow },
            delayFn = { simulatedNow += it },
            extractFn = { cand ->
                callCountPerId[cand.id] = (callCountPerId[cand.id] ?: 0) + 1
                ExtractedBatchEnrichment(confidence = 92)
            },
            onPersistCandidate = { updated ->
                store[updated.id] = updated
                if (LeadIntelligenceEngine.getAiBatchStatus(updated) == AiBatchItemStatus.ENRICHED) {
                    enrichedWriteCountPerId[updated.id] = (enrichedWriteCountPerId[updated.id] ?: 0) + 1
                }
            },
            onProgress = { _, _ -> }
        )

        assertFalse(run3.checkpoint.isPaused)
        assertEquals(0, run3.checkpoint.remainingCount)
        assertEquals(totalUnique - 120, run3.newlyEnrichedCount)
        assertEquals(totalUnique, store.values.count { LeadIntelligenceEngine.getAiBatchStatus(it) == AiBatchItemStatus.ENRICHED })

        // Every enriched record was written EXACTLY once (zero duplicate writes!)
        assertEquals(totalUnique, enrichedWriteCountPerId.size)
        assertTrue(enrichedWriteCountPerId.values.all { it == 1 })

        // RUN 4: Re-running after completion makes ZERO AI calls & skips all already-enriched records
        var run4Calls = 0
        var run4Writes = 0
        val run4 = AiBatchQuotaEngine.runResumableBatch(
            candidates = store.values.toList(),
            existingCheckpoint = null,
            onlyFailed = false,
            policy = policy,
            actorName = "Kavya",
            formatTimestamp = { "19 Dec" },
            nowProvider = { simulatedNow },
            delayFn = {},
            extractFn = {
                run4Calls++
                ExtractedBatchEnrichment(confidence = 95)
            },
            onPersistCandidate = { run4Writes++ },
            onProgress = { _, _ -> }
        )
        assertEquals(0, run4Calls)
        assertEquals(0, run4Writes)
        assertEquals(totalUnique, run4.summary.skippedAlreadyEnriched)

        println(
            "QUOTA_543_TEST totalCsvRows=${preview.totalRowsParsed} unique=$totalUnique " +
                "run1Enriched=${run1.newlyEnrichedCount} run1Pause=${run1.checkpoint.pauseKind.name} " +
                "run1BackoffDelaysMs=$recordedDelays " +
                "run2Enriched=${run2.newlyEnrichedCount} run2Pause=${run2.checkpoint.pauseKind.name} " +
                "run3Enriched=${run3.newlyEnrichedCount} " +
                "run4CallsAfterComplete=$run4Calls run4Skipped=$totalUnique " +
                "duplicateEnrichedWrites=${enrichedWriteCountPerId.values.count { it > 1 }}"
        )
    }

    @Test
    fun emptyCandidates_preservesPendingCheckpointInsteadOfClearingIt() = runBlocking {
        val pendingCheckpoint = AiBatchCheckpoint(
            batchScope = "ALL",
            onlyFailed = false,
            isPaused = true,
            pauseKind = AiBatchPauseKind.QUOTA_EXHAUSTED,
            lastProcessedCandidateId = "cand_20",
            lastProcessedRowNumber = 50,
            nextCandidateId = "cand_21",
            nextResumeRowNumber = 52,
            totalInRun = 206,
            completedInRun = 20,
            remainingCount = 186,
            enrichedIds = (1..20).map { "cand_$it" }.toSet(),
            retryAfterEpochMs = 1_790_000_900_000L,
            savedAtEpochMs = 1_790_000_000_000L
        )
        var latestSavedCp: AiBatchCheckpoint? = null
        val outcome = AiBatchQuotaEngine.runResumableBatch(
            candidates = emptyList(),
            existingCheckpoint = pendingCheckpoint,
            onlyFailed = false,
            actorName = "Admin",
            formatTimestamp = { "19 Dec" },
            nowProvider = { 1_790_000_100_000L },
            delayFn = {},
            extractFn = { ExtractedBatchEnrichment() },
            onPersistCandidate = {},
            onProgress = { cp, _ -> latestSavedCp = cp }
        )
        assertTrue("Checkpoint must stay paused when candidates haven't loaded yet", outcome.checkpoint.isPaused)
        assertTrue("hasPendingWork must stay true", outcome.checkpoint.hasPendingWork)
        assertEquals("cand_21", outcome.checkpoint.nextCandidateId)
        assertEquals(186, outcome.checkpoint.remainingCount)
        assertEquals(pendingCheckpoint, latestSavedCp)
    }
}
