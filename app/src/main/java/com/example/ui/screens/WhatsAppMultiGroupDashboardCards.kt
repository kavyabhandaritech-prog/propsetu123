package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CallSplit
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.MergeType
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CandidateReviewStatus
import com.example.data.model.FileIntakeStatus
import com.example.data.model.MultiGroupBatchReport
import com.example.data.model.MultiGroupWhatsAppImportEngine
import com.example.data.model.WhatsAppImportCandidateEntity
import com.example.data.model.WhatsAppReviewQueue
import com.example.ui.components.MetricStatTile
import com.example.ui.components.StatusPill

@Composable
fun MultiGroupUploadCard(
    isProcessing: Boolean,
    onPickMultipleExports: (allowDuplicateFiles: Boolean) -> Unit,
    onDownloadCsvTemplate: (() -> Unit)? = null
) {
    var allowDuplicateFiles by remember { mutableStateOf(false) }

    Card(
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.14f)
        ),
        modifier = Modifier.testTag("wa_multi_group_upload_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.FolderZip,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Multi-Group WhatsApp Export Upload",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Upload all group exports together (.txt, .zip with media, or .csv)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = "One centralized batch ID is assigned across every selected file. Original filenames, group labels, media refs, multiline & emoji messages (English + Hindi), and system placeholders are preserved privately. Duplicate files are detected by SHA-256 and never reprocessed accidentally.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = allowDuplicateFiles,
                    onCheckedChange = { allowDuplicateFiles = it },
                    modifier = Modifier.testTag("wa_allow_dup_files_checkbox")
                )
                Text(
                    text = "Allow re-parsing previously uploaded files",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Button(
                onClick = { onPickMultipleExports(allowDuplicateFiles) },
                enabled = !isProcessing,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wa_upload_multiple_exports_btn")
            ) {
                Icon(
                    imageVector = Icons.Outlined.UploadFile,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Select Multiple Exports (TXT / ZIP / CSV)")
            }
            if (onDownloadCsvTemplate != null) {
                OutlinedButton(
                    onClick = onDownloadCsvTemplate,
                    enabled = !isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wa_download_csv_template_btn")
                ) {
                    Text("Download CSV Template (17 Columns)")
                }
            }
        }
    }
}

@Composable
fun MultiGroupBatchReportCard(report: MultiGroupBatchReport) {
    Card(
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.testTag("wa_multi_group_report_card")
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Batch Report",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Batch ${report.batchId} • ${report.filesReceived} file(s) received",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(
                    text = if (report.syncedToCloud > 0) "Cloud Synced"
                    else if (report.stagedLocally > 0) "Local Only"
                    else "Preview Only",
                    containerColor = if (report.syncedToCloud > 0) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    contentColor = if (report.syncedToCloud > 0) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    }
                )
            }

            // Intake & Parsing counts
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricStatTile("Parsed", "${report.messagesParsed}", Modifier.weight(1f))
                MetricStatTile("Invalid/Sys", "${report.systemOrInvalidMessages}", Modifier.weight(1f))
                MetricStatTile("Exact Dup", "${report.exactDuplicates}", Modifier.weight(1f))
                MetricStatTile("Prob. Dup", "${report.probableDuplicates}", Modifier.weight(1f))
            }

            // Classification counts
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricStatTile("Unique", "${report.uniqueCandidates}", Modifier.weight(1f))
                MetricStatTile("Properties", "${report.propertyCandidates}", Modifier.weight(1f))
                MetricStatTile("PG/Hostel", "${report.pgHostelCandidates}", Modifier.weight(1f))
                MetricStatTile("Room Vac.", "${report.flatmateVacancies}", Modifier.weight(1f))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricStatTile("Tenant Req", "${report.tenantRequirements}", Modifier.weight(1f))
                MetricStatTile("Seekers", "${report.flatmateSeekers}", Modifier.weight(1f))
                MetricStatTile("Ambiguous", "${report.ambiguousMessages}", Modifier.weight(1f))
                MetricStatTile("Missing Info", "${report.missingFieldsCount}", Modifier.weight(1f))
            }

            // Governance & Pipeline stage counts
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricStatTile("Perm. Pend.", "${report.permissionPendingCount}", Modifier.weight(1f))
                MetricStatTile("Historical", "${report.historicalCount}", Modifier.weight(1f))
                MetricStatTile("Approved", "${report.approvedCount}", Modifier.weight(1f))
                MetricStatTile("Published", "${report.publishedCount}", Modifier.weight(1f))
            }

            Text(
                text = "Files: ${report.acceptedFiles} processed • ${report.duplicateFilesSkipped} duplicate • ${report.unsupportedFilesRejected} unsupported • ${report.corruptedFiles} unreadable | Local staged: ${report.stagedLocally} • Cloud synced: ${report.syncedToCloud} • Failed: ${report.failedRecords}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (report.fileStatuses.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    text = "File Status",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                report.fileStatuses.forEach { fs ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = when (fs.status) {
                            FileIntakeStatus.ACCEPTED -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            FileIntakeStatus.DUPLICATE_FILE -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                            FileIntakeStatus.UNSUPPORTED, FileIntakeStatus.CORRUPTED_OR_EMPTY ->
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = fs.fileName,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = fs.status.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when (fs.status) {
                                        FileIntakeStatus.ACCEPTED -> MaterialTheme.colorScheme.primary
                                        FileIntakeStatus.DUPLICATE_FILE -> MaterialTheme.colorScheme.secondary
                                        else -> MaterialTheme.colorScheme.error
                                    }
                                )
                            }
                            Text(
                                text = "Group: ${fs.groupLabel} • ${fs.format.label}" +
                                    (if (fs.sha256Short.isNotBlank()) " • #${fs.sha256Short}" else "") +
                                    (if (fs.mediaAttachmentsFound > 0) " • ${fs.mediaAttachmentsFound} media ref(s)" else ""),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (fs.reason.isNotBlank()) {
                                Text(
                                    text = fs.reason,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReviewQueueSelectorBar(
    candidates: List<WhatsAppImportCandidateEntity>,
    selectedQueue: WhatsAppReviewQueue,
    onSelectQueue: (WhatsAppReviewQueue) -> Unit
) {
    val queueCounts = remember(candidates) {
        WhatsAppReviewQueue.entries.associateWith { q ->
            MultiGroupWhatsAppImportEngine.filterByReviewQueue(candidates, q).size
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "Review Queues",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(WhatsAppReviewQueue.entries) { queue ->
                val count = queueCounts[queue] ?: 0
                FilterChip(
                    selected = selectedQueue == queue,
                    onClick = { onSelectQueue(queue) },
                    label = { Text("${queue.shortLabel} ($count)") },
                    modifier = Modifier.testTag("wa_queue_chip_${queue.name}")
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CandidateIntelligenceFooter(
    candidate: WhatsAppImportCandidateEntity,
    onMergeDuplicate: (WhatsAppImportCandidateEntity) -> Unit,
    onSeparateDuplicate: (WhatsAppImportCandidateEntity) -> Unit,
    onUpdateGovernance: (
        candidate: WhatsAppImportCandidateEntity,
        availabilityConfirmed: Boolean,
        detailsConfirmed: Boolean,
        permissionConfirmed: Boolean
    ) -> Unit
) {
    val gender = MultiGroupWhatsAppImportEngine.extractMetaTag(candidate.auditTrail, "[GENDER:")
    val occupancy = MultiGroupWhatsAppImportEngine.extractMetaTag(candidate.auditTrail, "[OCC:")
    val pgType = MultiGroupWhatsAppImportEngine.extractMetaTag(candidate.auditTrail, "[PG_TYPE:")
    val mediaRaw = MultiGroupWhatsAppImportEngine.extractMetaTag(candidate.auditTrail, "[MEDIA:")
    val dupKind = MultiGroupWhatsAppImportEngine.extractMetaTag(candidate.auditTrail, "[DUP_KIND:")
    val missing = MultiGroupWhatsAppImportEngine.computeMissingFields(candidate)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (gender.isNotBlank() || occupancy.isNotBlank() || pgType.isNotBlank() || mediaRaw.isNotBlank() || dupKind.isNotBlank()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (dupKind.isNotBlank()) {
                    StatusPill(
                        text = if (dupKind == "EXACT") "Exact Duplicate" else "Probable Duplicate",
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
                if (pgType.isNotBlank()) {
                    StatusPill(
                        text = pgType,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                if (gender.isNotBlank()) {
                    StatusPill(
                        text = gender,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
                if (occupancy.isNotBlank()) {
                    StatusPill(
                        text = occupancy,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (mediaRaw.isNotBlank()) {
                    val count = mediaRaw.split('|').count { it.isNotBlank() }
                    StatusPill(
                        text = "$count private media ref(s)",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
        if (missing.isNotEmpty()) {
            Text(
                text = "Missing: ${missing.joinToString(", ")}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        // Governance quick toggles (permission & availability reconfirmation)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FilterChip(
                selected = candidate.availabilityConfirmed,
                onClick = {
                    onUpdateGovernance(
                        candidate,
                        !candidate.availabilityConfirmed,
                        candidate.detailsConfirmed,
                        candidate.permissionConfirmed
                    )
                },
                leadingIcon = if (candidate.availabilityConfirmed) {
                    { Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                } else null,
                label = { Text("Avail Confirmed") }
            )
            FilterChip(
                selected = candidate.permissionConfirmed,
                onClick = {
                    onUpdateGovernance(
                        candidate,
                        candidate.availabilityConfirmed,
                        candidate.detailsConfirmed,
                        !candidate.permissionConfirmed
                    )
                },
                leadingIcon = if (candidate.permissionConfirmed) {
                    { Icon(Icons.Outlined.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp)) }
                } else null,
                label = { Text("Permission OK") }
            )
        }

        if (candidate.reviewStatus == CandidateReviewStatus.DUPLICATE && candidate.duplicateCandidateId.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onMergeDuplicate(candidate) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("wa_dup_merge_${candidate.id}")
                ) {
                    Icon(Icons.Outlined.MergeType, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Merge")
                }
                OutlinedButton(
                    onClick = { onSeparateDuplicate(candidate) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("wa_dup_separate_${candidate.id}")
                ) {
                    Icon(Icons.Outlined.CallSplit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Keep Separate")
                }
            }
        }
    }
}
