package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AiBatchItemStatus
import com.example.data.model.AiBatchPauseKind
import com.example.data.model.AiBatchProcessingSummary
import com.example.data.model.AiBatchQuotaEngine
import com.example.data.model.BhkType
import com.example.data.model.BulkEditRequest
import com.example.data.model.CandidateDraftMatch
import com.example.data.model.CandidateFilterState
import com.example.data.model.CandidateReviewStatus
import com.example.data.model.DepositFilterOption
import com.example.data.model.DraftMatchKind
import com.example.data.model.DuplicateFilterOption
import com.example.data.model.FurnishingStatus
import com.example.data.model.IndiaFormatting
import com.example.data.model.LeadIntelligenceEngine
import com.example.data.model.ListingSourceType
import com.example.data.model.PropertyCategory
import com.example.data.model.WhatsAppCandidateClass
import com.example.data.model.WhatsAppImportCandidateEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricStatTile
import com.example.ui.components.StatusPill

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AiBatchProcessingPanel(
    aiBatchState: AiBatchProcessingSummary,
    totalCandidates: Int,
    unprocessedCount: Int,
    enrichedCount: Int,
    failedOrRateLimitedCount: Int,
    onRunAiBatch: (onlyFailed: Boolean) -> Unit,
    onPauseAiBatch: () -> Unit = {},
    onResumeAiBatch: () -> Unit = {},
    onToggleAutoResume: (Boolean) -> Unit = {},
    onClearCheckpoint: () -> Unit = {}
) {
    val isQuotaOrRatePaused = aiBatchState.isPaused && (
        aiBatchState.pauseKind == AiBatchPauseKind.QUOTA_EXHAUSTED ||
            aiBatchState.pauseKind == AiBatchPauseKind.RATE_LIMITED ||
            aiBatchState.pauseKind == AiBatchPauseKind.AUTH_OR_CONFIG_ERROR
        )
    val borderColor = when {
        isQuotaOrRatePaused -> MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
        aiBatchState.isPaused -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
    }
    val containerColor = when {
        isQuotaOrRatePaused -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.22f)
        aiBatchState.isPaused -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.25f)
        else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
    }

    Card(
        border = BorderStroke(1.dp, borderColor),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isQuotaOrRatePaused) Icons.Outlined.WarningAmber else Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = if (isQuotaOrRatePaused) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            "AI Batch Processing (Quota-Safe Staging)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Resumable batches with auto-pause on quota limits, exponential backoff & exact checkpoints. Never auto-publishes.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (aiBatchState.isPaused && aiBatchState.pauseKind != AiBatchPauseKind.NONE) {
                    StatusPill(
                        text = when (aiBatchState.pauseKind) {
                            AiBatchPauseKind.QUOTA_EXHAUSTED -> "Quota Paused"
                            AiBatchPauseKind.RATE_LIMITED -> "Cooldown"
                            AiBatchPauseKind.MANUAL_PAUSED -> "Paused"
                            AiBatchPauseKind.AUTH_OR_CONFIG_ERROR -> "Config Error"
                            AiBatchPauseKind.NONE -> "Active"
                        },
                        containerColor = if (isQuotaOrRatePaused) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = if (isQuotaOrRatePaused) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricStatTile("Pending AI", "$unprocessedCount", Modifier.weight(1f))
                MetricStatTile("Enriched", "$enrichedCount", Modifier.weight(1f))
                MetricStatTile("Retry Queue", "$failedOrRateLimitedCount", Modifier.weight(1f))
            }

            if (aiBatchState.isPaused && aiBatchState.hasCheckpoint) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (isQuotaOrRatePaused) {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isQuotaOrRatePaused) MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wa_ai_quota_status_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            aiBatchState.pauseKind.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isQuotaOrRatePaused) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
                        )
                        val checkpointLine = buildString {
                            if (aiBatchState.lastProcessedRowNumber > 0) {
                                append("Saved at Row #${aiBatchState.lastProcessedRowNumber} • ")
                            }
                            if (aiBatchState.nextResumeRowNumber > 0) {
                                append("Resumes at Row #${aiBatchState.nextResumeRowNumber} • ")
                            }
                            append("${aiBatchState.remainingCount} remaining")
                            if (aiBatchState.totalBatchesEstimated > 0) {
                                append(" (Batch ${aiBatchState.currentBatchNumber.coerceAtLeast(1)}/${aiBatchState.totalBatchesEstimated})")
                            }
                        }
                        Text(
                            checkpointLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isQuotaOrRatePaused) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (aiBatchState.retryAvailableInSec > 0) {
                            val timeLabel = if (aiBatchState.retryAfterEpochMs > 0L) {
                                " (${IndiaFormatting.formatIstDateTime(aiBatchState.retryAfterEpochMs)})"
                            } else ""
                            Text(
                                "Retry available in ${AiBatchQuotaEngine.formatCountdown(aiBatchState.retryAvailableInSec)}$timeLabel",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error
                            )
                        } else if (aiBatchState.pauseKind != AiBatchPauseKind.AUTH_OR_CONFIG_ERROR) {
                            Text(
                                "Ready to resume from checkpoint — enriched records will be skipped.",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (aiBatchState.isRunning) {
                Text(
                    aiBatchState.statusMessage.ifBlank { "Running quota-safe Gemini AI batch extraction…" },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                LinearProgressIndicator(
                    progress = {
                        if (aiBatchState.total > 0) {
                            (aiBatchState.processed.toFloat() / aiBatchState.total).coerceIn(0f, 1f)
                        } else 0f
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                if (aiBatchState.backoffAttempt > 0) {
                    Text(
                        "Exponential backoff active (attempt ${aiBatchState.backoffAttempt})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            } else if (aiBatchState.statusMessage.isNotBlank()) {
                Text(
                    aiBatchState.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (aiBatchState.skippedAlreadyEnriched > 0) {
                Text(
                    "${aiBatchState.skippedAlreadyEnriched} already-enriched record(s) protected from re-processing.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!aiBatchState.lastError.isNullOrBlank()) {
                Text(
                    aiBatchState.lastError,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Auto-resume when quota cooldown ends",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Switch(
                    checked = aiBatchState.autoResumeEnabled,
                    onCheckedChange = onToggleAutoResume,
                    modifier = Modifier.testTag("wa_ai_auto_resume_switch")
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (aiBatchState.isRunning) {
                    OutlinedButton(
                        onClick = onPauseAiBatch,
                        modifier = Modifier.testTag("wa_ai_pause_btn")
                    ) {
                        Icon(Icons.Outlined.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pause & Save Checkpoint")
                    }
                } else if (aiBatchState.hasCheckpoint && aiBatchState.remainingCount > 0) {
                    Button(
                        onClick = onResumeAiBatch,
                        modifier = Modifier.testTag("wa_ai_resume_btn")
                    ) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Resume Processing (${aiBatchState.remainingCount} left)")
                    }
                    TextButton(
                        onClick = onClearCheckpoint,
                        modifier = Modifier.testTag("wa_ai_clear_checkpoint_btn")
                    ) {
                        Text("Clear Checkpoint")
                    }
                } else {
                    Button(
                        onClick = { onRunAiBatch(false) },
                        enabled = totalCandidates > 0,
                        modifier = Modifier.testTag("wa_ai_process_batch_btn")
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (unprocessedCount > 0) "AI Process Batch ($unprocessedCount)" else "AI Process Batch")
                    }
                }
                if (!aiBatchState.isRunning && failedOrRateLimitedCount > 0) {
                    OutlinedButton(
                        onClick = { onRunAiBatch(true) },
                        modifier = Modifier.testTag("wa_ai_retry_failed_btn")
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Retry ($failedOrRateLimitedCount)")
                    }
                }
            }
        }
    }
}

@Composable
internal fun BulkSelectionActionBar(
    selectedCount: Int,
    filteredCount: Int,
    currentBatchLabel: String?,
    onSelectAllFiltered: () -> Unit,
    onSelectAllInBatch: () -> Unit,
    onClearSelection: () -> Unit,
    onBulkApprovePending: () -> Unit,
    onBulkRequestConfirmation: () -> Unit,
    onBulkReject: () -> Unit,
    onOpenBulkEdit: () -> Unit,
    onRequestBulkDelete: () -> Unit
) {
    Surface(
        tonalElevation = 6.dp,
        shadowElevation = 4.dp,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "$selectedCount selected (never auto-publishes)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Row {
                    TextButton(
                        onClick = onSelectAllFiltered,
                        modifier = Modifier.testTag("wa_bulk_select_filtered_btn")
                    ) {
                        Icon(Icons.Outlined.SelectAll, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("All ($filteredCount)")
                    }
                    if (!currentBatchLabel.isNullOrBlank()) {
                        TextButton(
                            onClick = onSelectAllInBatch,
                            modifier = Modifier.testTag("wa_bulk_select_batch_btn")
                        ) {
                            Text("Batch")
                        }
                    }
                    TextButton(
                        onClick = onClearSelection,
                        modifier = Modifier.testTag("wa_bulk_clear_selection_btn")
                    ) {
                        Text("Clear")
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onBulkApprovePending,
                    modifier = Modifier.testTag("wa_bulk_approve_btn")
                ) {
                    Icon(Icons.Outlined.CheckCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Approve Review")
                }
                OutlinedButton(
                    onClick = onBulkRequestConfirmation,
                    modifier = Modifier.testTag("wa_bulk_req_confirm_btn")
                ) {
                    Text("Req. Confirm")
                }
                OutlinedButton(
                    onClick = onOpenBulkEdit,
                    modifier = Modifier.testTag("wa_bulk_edit_btn")
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Bulk Edit")
                }
                OutlinedButton(
                    onClick = onBulkReject,
                    modifier = Modifier.testTag("wa_bulk_reject_btn")
                ) {
                    Text("Reject")
                }
                OutlinedButton(
                    onClick = onRequestBulkDelete,
                    modifier = Modifier.testTag("wa_bulk_delete_btn")
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Delete")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BulkEditCandidatesDialog(
    selectedCount: Int,
    onDismiss: () -> Unit,
    onApply: (BulkEditRequest) -> Unit
) {
    var city by remember { mutableStateOf("") }
    var locality by remember { mutableStateOf("") }
    var brokerage by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var furnishing by remember { mutableStateOf<FurnishingStatus?>(null) }
    var sourceOverride by remember { mutableStateOf<ListingSourceType?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bulk Edit $selectedCount Candidate(s)") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Only fields you fill or select below will be updated. Original WhatsApp text, dates, and phone numbers stay untouched.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    label = { Text("City (leave blank to keep)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("wa_bulk_edit_city")
                )
                OutlinedTextField(
                    value = locality,
                    onValueChange = { locality = it },
                    label = { Text("Locality (leave blank to keep)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("wa_bulk_edit_locality")
                )
                OutlinedTextField(
                    value = brokerage,
                    onValueChange = { brokerage = it },
                    label = { Text("Brokerage Terms") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("wa_bulk_edit_brokerage")
                )
                Text("Furnishing (optional)", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FurnishingStatus.entries.forEach { f ->
                        FilterChip(
                            selected = furnishing == f,
                            onClick = { furnishing = if (furnishing == f) null else f },
                            label = { Text(f.label) }
                        )
                    }
                }
                Text("Owner / Broker Source (optional)", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ListingSourceType.entries.forEach { s ->
                        FilterChip(
                            selected = sourceOverride == s,
                            onClick = { sourceOverride = if (sourceOverride == s) null else s },
                            label = { Text(s.shortLabel) }
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Append Admin Note") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("wa_bulk_edit_note")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onApply(
                        BulkEditRequest(
                            city = city.takeIf { it.isNotBlank() },
                            locality = locality.takeIf { it.isNotBlank() },
                            furnishingStatus = furnishing,
                            brokerageTerms = brokerage.takeIf { it.isNotBlank() },
                            adminNote = note.takeIf { it.isNotBlank() },
                            sourceOverride = sourceOverride
                        )
                    )
                },
                enabled = city.isNotBlank() || locality.isNotBlank() || furnishing != null ||
                    brokerage.isNotBlank() || note.isNotBlank() || sourceOverride != null,
                modifier = Modifier.testTag("wa_bulk_edit_apply_btn")
            ) {
                Text("Apply to $selectedCount")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdvancedCandidateFiltersCard(
    filter: CandidateFilterState,
    availableCities: List<String>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onChangeFilter: (CandidateFilterState) -> Unit,
    onResetFilters: () -> Unit
) {
    var minRentText by remember(filter.minRentInr) { mutableStateOf(filter.minRentInr?.toString().orEmpty()) }
    var maxRentText by remember(filter.maxRentInr) { mutableStateOf(filter.maxRentInr?.toString().orEmpty()) }

    Card(
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Outlined.FilterList, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        text = if (filter.activeFilterCount > 0) {
                            "Advanced Filters (${filter.activeFilterCount} active)"
                        } else {
                            "Advanced Filters"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Row {
                    if (filter.activeFilterCount > 0) {
                        TextButton(onClick = onResetFilters) { Text("Reset") }
                    }
                    TextButton(
                        onClick = onToggleExpand,
                        modifier = Modifier.testTag("wa_adv_filters_toggle_btn")
                    ) {
                        Text(if (expanded) "Hide" else "Show")
                    }
                }
            }

            if (expanded) {
                if (availableCities.isNotEmpty()) {
                    Text("City", style = MaterialTheme.typography.labelSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(
                            selected = filter.city == null,
                            onClick = { onChangeFilter(filter.copy(city = null)) },
                            label = { Text("All Cities") }
                        )
                        availableCities.take(8).forEach { city ->
                            FilterChip(
                                selected = filter.city.equals(city, ignoreCase = true),
                                onClick = {
                                    onChangeFilter(filter.copy(city = if (filter.city.equals(city, ignoreCase = true)) null else city))
                                },
                                label = { Text(city) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = filter.localityQuery,
                    onValueChange = { onChangeFilter(filter.copy(localityQuery = it)) },
                    label = { Text("Locality filter (e.g. Andheri, Bandra, HSR)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("wa_filter_locality_input")
                )

                Text("BHK Configuration", style = MaterialTheme.typography.labelSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = filter.bhkType == null,
                        onClick = { onChangeFilter(filter.copy(bhkType = null)) },
                        label = { Text("Any BHK") }
                    )
                    listOf(BhkType.RK_1, BhkType.BHK_1, BhkType.BHK_2, BhkType.BHK_3, BhkType.BHK_4_PLUS).forEach { bhk ->
                        FilterChip(
                            selected = filter.bhkType == bhk,
                            onClick = { onChangeFilter(filter.copy(bhkType = if (filter.bhkType == bhk) null else bhk)) },
                            label = { Text(bhk.shortLabel) }
                        )
                    }
                }

                Text("Property Type", style = MaterialTheme.typography.labelSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = filter.propertyCategory == null,
                        onClick = { onChangeFilter(filter.copy(propertyCategory = null)) },
                        label = { Text("All Types") }
                    )
                    listOf(
                        PropertyCategory.RESIDENTIAL_FLAT,
                        PropertyCategory.INDEPENDENT_HOUSE,
                        PropertyCategory.PG_COLIVING,
                        PropertyCategory.FLATMATE_SHARE,
                        PropertyCategory.STUDIO_APARTMENT
                    ).forEach { cat ->
                        FilterChip(
                            selected = filter.propertyCategory == cat,
                            onClick = { onChangeFilter(filter.copy(propertyCategory = if (filter.propertyCategory == cat) null else cat)) },
                            label = { Text(cat.shortLabel) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minRentText,
                        onValueChange = {
                            minRentText = it.filter(Char::isDigit)
                            onChangeFilter(filter.copy(minRentInr = minRentText.toLongOrNull()))
                        },
                        label = { Text("Min Rent ₹") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).testTag("wa_filter_min_rent")
                    )
                    OutlinedTextField(
                        value = maxRentText,
                        onValueChange = {
                            maxRentText = it.filter(Char::isDigit)
                            onChangeFilter(filter.copy(maxRentInr = maxRentText.toLongOrNull()))
                        },
                        label = { Text("Max Rent ₹") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).testTag("wa_filter_max_rent")
                    )
                }

                Text("Deposit", style = MaterialTheme.typography.labelSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DepositFilterOption.entries.forEach { opt ->
                        FilterChip(
                            selected = filter.depositFilter == opt,
                            onClick = { onChangeFilter(filter.copy(depositFilter = opt)) },
                            label = { Text(opt.label) }
                        )
                    }
                }

                Text("Furnishing", style = MaterialTheme.typography.labelSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = filter.furnishingStatus == null,
                        onClick = { onChangeFilter(filter.copy(furnishingStatus = null)) },
                        label = { Text("Any") }
                    )
                    FurnishingStatus.entries.forEach { f ->
                        FilterChip(
                            selected = filter.furnishingStatus == f,
                            onClick = { onChangeFilter(filter.copy(furnishingStatus = if (filter.furnishingStatus == f) null else f)) },
                            label = { Text(f.label) }
                        )
                    }
                }

                Text("Owner / Broker Source", style = MaterialTheme.typography.labelSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = filter.sourceType == null,
                        onClick = { onChangeFilter(filter.copy(sourceType = null)) },
                        label = { Text("All Sources") }
                    )
                    ListingSourceType.entries.forEach { src ->
                        FilterChip(
                            selected = filter.sourceType == src,
                            onClick = { onChangeFilter(filter.copy(sourceType = if (filter.sourceType == src) null else src)) },
                            label = { Text(src.shortLabel) }
                        )
                    }
                }

                Text("Duplicate Status", style = MaterialTheme.typography.labelSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DuplicateFilterOption.entries.forEach { dup ->
                        FilterChip(
                            selected = filter.duplicateFilter == dup,
                            onClick = { onChangeFilter(filter.copy(duplicateFilter = dup)) },
                            label = { Text(dup.label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Missing Information Only", style = MaterialTheme.typography.bodySmall)
                    Switch(
                        checked = filter.missingInfoOnly,
                        onCheckedChange = { onChangeFilter(filter.copy(missingInfoOnly = it)) },
                        modifier = Modifier.testTag("wa_filter_missing_info_switch")
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CandidateDataQualityBadges(
    candidate: WhatsAppImportCandidateEntity,
    onOverrideSource: (ListingSourceType) -> Unit
) {
    val src = remember(candidate.auditTrail, candidate.senderName, candidate.brokerageTerms, candidate.messageClass) {
        LeadIntelligenceEngine.classifySource(candidate)
    }
    val aiStatus = remember(candidate.auditTrail) {
        LeadIntelligenceEngine.getAiBatchStatus(candidate)
    }
    val quality = remember(candidate) {
        LeadIntelligenceEngine.computeMissingInfo(candidate)
    }
    var showSourceMenu by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box {
                StatusPill(
                    text = "${src.sourceType.shortLabel} (${src.confidence}%) ▾",
                    containerColor = if (src.sourceType == ListingSourceType.UNKNOWN_SOURCE || (src.sourceType == ListingSourceType.DIRECT_OWNER && !src.isManualOverride)) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clickable { showSourceMenu = true }
                        .testTag("wa_cand_source_pill_${candidate.id}")
                )
                DropdownMenu(expanded = showSourceMenu, onDismissRequest = { showSourceMenu = false }) {
                    ListingSourceType.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = {
                                showSourceMenu = false
                                onOverrideSource(option)
                            }
                        )
                    }
                }
            }

            if (aiStatus != AiBatchItemStatus.NOT_PROCESSED) {
                StatusPill(
                    text = aiStatus.label,
                    containerColor = when (aiStatus) {
                        AiBatchItemStatus.ENRICHED -> MaterialTheme.colorScheme.tertiaryContainer
                        AiBatchItemStatus.FAILED, AiBatchItemStatus.RATE_LIMITED -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    contentColor = when (aiStatus) {
                        AiBatchItemStatus.ENRICHED -> MaterialTheme.colorScheme.onTertiaryContainer
                        AiBatchItemStatus.FAILED, AiBatchItemStatus.RATE_LIMITED -> MaterialTheme.colorScheme.onErrorContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            StatusPill(
                text = "Quality ${quality.completenessScore}%",
                containerColor = if (quality.completenessScore >= 75) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (quality.missingFields.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                quality.missingFields.forEach { field ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                field,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DraftSmartMatchCard(match: CandidateDraftMatch) {
    Card(
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = match.matchKind.label,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                StatusPill(
                    text = "${match.matchPercentage}% Match",
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
            Text(
                "Need: Row #${match.primary.sourceRowNumber} — ${match.primary.extractedTitle.ifBlank { match.primary.rawMessageText.take(60) }}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "Option: Row #${match.matched.sourceRowNumber} — ${match.matched.extractedTitle.ifBlank { match.matched.rawMessageText.take(60) }}",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val primaryRent = if (match.primary.monthlyRentInr > 0L) IndiaFormatting.formatInrCompact(match.primary.monthlyRentInr) else "Unstated"
            val matchedRent = if (match.matched.monthlyRentInr > 0L) IndiaFormatting.formatInrCompact(match.matched.monthlyRentInr) else "Unstated"
            Text(
                "${match.primary.locality.ifBlank { match.primary.city }} ($primaryRent) ↔ ${match.matched.locality.ifBlank { match.matched.city }} ($matchedRent)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                match.reasons.forEach { reason ->
                    StatusPill(
                        text = reason,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        icon = Icons.Outlined.Info
                    )
                }
            }
            Text(
                "Admin preview only — no messages sent and nothing auto-published.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun EmptyDraftMatchesCard(onGoToReview: () -> Unit) {
    EmptyStateCard(
        title = "No Draft Matches Yet",
        description = "Once you import both tenant requirements / flatmate seekers and available properties / vacancies, PropSetu automatically pairs compatible drafts here with match percentages and reasons.",
        icon = Icons.Outlined.AutoAwesome,
        actionLabel = "Go to Review Candidates",
        onAction = onGoToReview
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AutomaticBulkPipelineCard(
    report: com.example.data.model.AutomaticPipelineReport,
    hasInputRows: Boolean,
    removableDuplicateCount: Int,
    onRunFullPipeline: () -> Unit,
    onRemoveDuplicates: () -> Unit,
    onViewResults: () -> Unit,
    onRetryFailed: () -> Unit
) {
    Card(
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "Automatic Bulk Import Pipeline",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Processes every valid row, merges exact & probable duplicates (keeping the most complete record and source refs), and saves unique records into existing collections. Unconfirmed historical records are stored as DRAFT — never falsely shown as live inventory.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (report.isRunning) {
                Text(
                    report.stageLabel.ifBlank { "Running automatic pipeline…" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                LinearProgressIndicator(
                    progress = {
                        val denom = (report.processedRows + report.remainingRows).coerceAtLeast(1)
                        (report.processedRows.toFloat() / denom).coerceIn(0f, 1f)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            } else if (report.stageLabel.isNotBlank()) {
                Text(
                    report.stageLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (!report.lastError.isNullOrBlank()) {
                Text(
                    report.lastError,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (report.totalCsvRows > 0 || report.processedRows > 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetricStatTile("Total Rows", "${report.totalCsvRows}", Modifier.weight(1f))
                    MetricStatTile("Processed", "${report.processedRows}", Modifier.weight(1f))
                    MetricStatTile("Remaining", "${report.remainingRows}", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetricStatTile("Exact Dupes", "${report.exactDuplicatesRemoved}", Modifier.weight(1f))
                    MetricStatTile("Prob. Dupes", "${report.probableDuplicatesIdentified}", Modifier.weight(1f))
                    MetricStatTile("Failed", "${report.failedCount}", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetricStatTile("Props Saved", "${report.savedPropertiesCount}", Modifier.weight(1f))
                    MetricStatTile("FM Saved", "${report.savedFlatmatesCount}", Modifier.weight(1f))
                    MetricStatTile("Leads Saved", "${report.savedLeadsCount}", Modifier.weight(1f))
                }
                Text(
                    "Classified: ${report.uniquePropertiesCount} properties • ${report.tenantLeadsCount} tenant reqs • ${report.flatmateVacanciesCount + report.flatmateSeekersCount} flatmate • ${report.pgHostelCount} PG/hostel • ${report.irrelevantCount} irrelevant • ${report.skippedMissingRentCount} skipped (no rent, kept in admin staging).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onRunFullPipeline,
                    enabled = !report.isRunning && hasInputRows,
                    modifier = Modifier.testTag("wa_auto_pipeline_run_btn")
                ) {
                    Text("Process & Import All Unique")
                }
                if (removableDuplicateCount > 0) {
                    OutlinedButton(
                        onClick = onRemoveDuplicates,
                        enabled = !report.isRunning,
                        modifier = Modifier.testTag("wa_auto_pipeline_dedupe_btn")
                    ) {
                        Text("Remove Duplicates ($removableDuplicateCount)")
                    }
                }
                OutlinedButton(
                    onClick = onViewResults,
                    enabled = !report.isRunning,
                    modifier = Modifier.testTag("wa_auto_pipeline_results_btn")
                ) {
                    Text("View Import Results")
                }
                if (report.failedCount > 0) {
                    OutlinedButton(
                        onClick = onRetryFailed,
                        enabled = !report.isRunning,
                        modifier = Modifier.testTag("wa_auto_pipeline_retry_btn")
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Retry Failed (${report.failedCount})")
                    }
                }
            }
        }
    }
}
