package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Publish
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AuthorizationStatus
import com.example.data.model.BhkType
import com.example.data.model.CandidateReviewStatus
import com.example.data.model.FurnishingStatus
import com.example.data.model.HistoricalDataStatus
import com.example.data.model.IndiaFormatting
import com.example.data.model.PropertyCategory
import com.example.data.model.UserProfileEntity
import com.example.data.model.UserRole
import androidx.compose.material.icons.outlined.Edit
import com.example.data.model.WhatsAppCandidateClass
import com.example.data.model.WhatsAppCandidateCsvEngine
import com.example.data.model.WhatsAppCsvPreviewResult
import com.example.data.model.WhatsAppImportCandidateEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InfoNoticeBanner
import com.example.ui.components.MetricStatTile
import com.example.ui.components.StatusPill
import com.example.data.model.AiBatchItemStatus
import com.example.data.model.AiBatchProcessingSummary
import com.example.data.model.AutomaticPipelineReport
import com.example.data.model.BulkEditRequest
import com.example.data.model.CandidateFilterState
import com.example.data.model.LeadIntelligenceEngine
import com.example.data.model.ListingSourceType
import com.example.ui.state.ImportProgressState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WhatsAppCandidateImportScreen(
    activeUser: UserProfileEntity?,
    isVerifiedAdmin: Boolean = false,
    initialSection: Int = 0,
    candidates: List<WhatsAppImportCandidateEntity>,
    previewResult: WhatsAppCsvPreviewResult?,
    progress: ImportProgressState,
    onBack: () -> Unit,
    onPickCsvFile: (Uri) -> Unit,
    onParsePastedCsv: (String) -> Unit,
    onFetchCsvFromUrl: (String) -> Unit = {},
    onDiscardPreview: () -> Unit,
    onConfirmImportPreview: (skipDuplicates: Boolean) -> Unit,
    onClearError: () -> Unit,
    onUpdateCandidateReview: (WhatsAppImportCandidateEntity, WhatsAppCandidateClass?, CandidateReviewStatus, String) -> Unit,
    onUpdateCandidateDetails: (
        candidate: WhatsAppImportCandidateEntity,
        title: String,
        messageClass: WhatsAppCandidateClass,
        category: PropertyCategory,
        bhkType: BhkType,
        city: String,
        locality: String,
        monthlyRentInr: Long,
        securityDepositInr: Long,
        carpetAreaSqFt: Int,
        furnishingStatus: FurnishingStatus,
        brokerageTerms: String,
        availabilityDate: String,
        adminNote: String
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onBatchRejectIrrelevant: () -> Unit,
    onBatchDeleteDuplicates: () -> Unit = {},
    onBulkConvertFlats: (
        publishAsActive: Boolean,
        useAiEnrichment: Boolean,
        authorizationStatus: AuthorizationStatus,
        availabilityConfirmed: Boolean,
        detailsConfirmed: Boolean,
        permissionConfirmed: Boolean
    ) -> Unit = { _, _, _, _, _, _ -> },
    onBulkConvertRequirementsToLeads: () -> Unit = {},
    aiBatchState: AiBatchProcessingSummary = AiBatchProcessingSummary(),
    onRunAiBatch: (onlyFailed: Boolean) -> Unit = {},
    onPauseAiBatch: () -> Unit = {},
    onResumeAiBatch: () -> Unit = {},
    onToggleAiAutoResume: (Boolean) -> Unit = {},
    onClearAiCheckpoint: () -> Unit = {},
    onOverrideCandidateSource: (WhatsAppImportCandidateEntity, ListingSourceType) -> Unit = { _, _ -> },
    onBulkUpdateCandidateStatus: (Set<String>, CandidateReviewStatus, String) -> Unit = { _, _, _ -> },
    onBulkEditCandidates: (Set<String>, BulkEditRequest) -> Unit = { _, _ -> },
    onBulkDeleteSelectedCandidates: (Set<String>) -> Unit = {},
    autoPipelineReport: AutomaticPipelineReport = AutomaticPipelineReport(),
    onRunAutoPipeline: () -> Unit = {},
    onRetryFailedPipeline: () -> Unit = {},
    onConvertCandidateToListing: (
        candidate: WhatsAppImportCandidateEntity,
        title: String,
        category: PropertyCategory,
        bhkType: BhkType,
        city: String,
        locality: String,
        pinCode: String,
        monthlyRentInr: Long,
        securityDepositInr: Long,
        carpetAreaSqFt: Int,
        furnishingStatus: FurnishingStatus,
        availabilityDate: String,
        brokerageTerms: String,
        authorizationStatus: AuthorizationStatus,
        availabilityConfirmed: Boolean,
        detailsConfirmed: Boolean,
        permissionConfirmed: Boolean,
        onSuccess: (String) -> Unit
    ) -> Unit,
    onOpenLiveProperty: (String) -> Unit,
    multiGroupBatchReport: com.example.data.model.MultiGroupBatchReport? = null,
    onPickMultipleExports: (List<Uri>, allowDuplicateFiles: Boolean) -> Unit = { _, _ -> },
    onMergeDuplicateCandidate: (WhatsAppImportCandidateEntity) -> Unit = {},
    onSeparateDuplicateCandidate: (WhatsAppImportCandidateEntity) -> Unit = {},
    onUpdateCandidateGovernance: (
        candidate: WhatsAppImportCandidateEntity,
        availabilityConfirmed: Boolean,
        detailsConfirmed: Boolean,
        permissionConfirmed: Boolean
    ) -> Unit = { _, _, _, _ -> }
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var selectedSection by remember(initialSection) { mutableStateOf(initialSection.coerceIn(0, 3)) }
    var selectedBatchFilter by remember { mutableStateOf<String?>(null) }
    var showPasteCsvDialog by remember { mutableStateOf(false) }
    var inlineCsvText by remember { mutableStateOf("") }
    var csvUrlInput by remember { mutableStateOf("") }
    val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedClassFilter by remember { mutableStateOf<WhatsAppCandidateClass?>(null) }
    var selectedStatusFilter by remember { mutableStateOf<CandidateReviewStatus?>(null) }
    var previewClassFilter by remember { mutableStateOf<WhatsAppCandidateClass?>(null) }
    var showAllPreviewRows by remember { mutableStateOf(false) }

    val revealedPhoneIds = remember { mutableStateMapOf<String, Boolean>() }
    val expandedMessageIds = remember { mutableStateMapOf<String, Boolean>() }
    var convertingCandidate by remember { mutableStateOf<WhatsAppImportCandidateEntity?>(null) }
    var editingCandidate by remember { mutableStateOf<WhatsAppImportCandidateEntity?>(null) }
    var showInvalidRows by remember { mutableStateOf(false) }
    var skipDuplicatesOnImport by remember { mutableStateOf(true) }
    var showDeleteDuplicatesConfirm by remember { mutableStateOf(false) }
    var showBulkConvertDialog by remember { mutableStateOf(false) }
    var advancedFilter by remember { mutableStateOf(CandidateFilterState()) }
    var filtersExpanded by remember { mutableStateOf(false) }
    var selectedCandidateIds by remember { mutableStateOf(setOf<String>()) }
    var showBulkEditDialog by remember { mutableStateOf(false) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }

    var selectedReviewQueue by remember { mutableStateOf(com.example.data.model.WhatsAppReviewQueue.ALL) }
    var pendingAllowDupFiles by remember { mutableStateOf(false) }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onPickCsvFile(uri)
        }
    }
    val multiExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            onPickMultipleExports(uris, pendingAllowDupFiles)
        }
    }
    val csvTemplateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(com.example.data.model.MultiGroupWhatsAppImportEngine.CSV_TEMPLATE_CONTENT.toByteArray(Charsets.UTF_8))
                }
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "WhatsApp Listing Intelligence",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "Admin-only multi-group staging & verified publication",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("wa_csv_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        },
        bottomBar = {
            if (isVerifiedAdmin && selectedSection == 1 && selectedCandidateIds.isNotEmpty()) {
                val filteredIdsNow = remember(candidates, searchQuery, selectedClassFilter, selectedStatusFilter, selectedBatchFilter, advancedFilter) {
                    LeadIntelligenceEngine.filterCandidates(
                        candidates = candidates,
                        filter = advancedFilter.copy(
                            searchQuery = searchQuery,
                            batchId = selectedBatchFilter,
                            messageClass = selectedClassFilter,
                            reviewStatus = selectedStatusFilter
                        )
                    ).map { it.id }.toSet()
                }
                BulkSelectionActionBar(
                    selectedCount = selectedCandidateIds.size,
                    filteredCount = filteredIdsNow.size,
                    currentBatchLabel = selectedBatchFilter,
                    onSelectAllFiltered = { selectedCandidateIds = filteredIdsNow },
                    onSelectAllInBatch = {
                        selectedBatchFilter?.let { bId ->
                            selectedCandidateIds = candidates.filter { it.batchId == bId }.map { it.id }.toSet()
                        }
                    },
                    onClearSelection = { selectedCandidateIds = emptySet() },
                    onBulkApprovePending = {
                        onBulkUpdateCandidateStatus(
                            selectedCandidateIds,
                            CandidateReviewStatus.PENDING,
                            "Bulk approved for verification review"
                        )
                        selectedCandidateIds = emptySet()
                    },
                    onBulkRequestConfirmation = {
                        onBulkUpdateCandidateStatus(
                            selectedCandidateIds,
                            CandidateReviewStatus.NEEDS_CONFIRMATION,
                            "Bulk requested owner/broker confirmation"
                        )
                        selectedCandidateIds = emptySet()
                    },
                    onBulkReject = {
                        onBulkUpdateCandidateStatus(
                            selectedCandidateIds,
                            CandidateReviewStatus.REJECTED,
                            "Bulk rejected by admin"
                        )
                        selectedCandidateIds = emptySet()
                    },
                    onOpenBulkEdit = { showBulkEditDialog = true },
                    onRequestBulkDelete = { showBulkDeleteConfirm = true }
                )
            }
        }
    ) { innerPadding ->
        if (!isVerifiedAdmin) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp)
            ) {
                EmptyStateCard(
                    title = "Admin Access Required",
                    description = "WhatsApp CSV candidate imports and personal contact details in whatsapp_import_candidates are strictly restricted to verified administrators in Firestore /admins/{uid}.",
                    icon = Icons.Outlined.Lock,
                    actionLabel = "Go Back",
                    onAction = onBack
                )
            }
            return@Scaffold
        }

        val importReport = remember(candidates) {
            WhatsAppCandidateCsvEngine.buildImportReport(candidates)
        }
        val pendingIrrelevantCount = remember(candidates) {
            candidates.count {
                it.messageClass == WhatsAppCandidateClass.OTHER_IRRELEVANT &&
                    (it.reviewStatus == CandidateReviewStatus.PENDING ||
                        it.reviewStatus == CandidateReviewStatus.NEEDS_CONFIRMATION)
            }
        }
        val removableDuplicateCount = remember(candidates) {
            candidates.count {
                it.reviewStatus == CandidateReviewStatus.DUPLICATE &&
                    it.convertedPropertyId.isBlank()
            }
        }
        val convertibleFlatsCount = remember(candidates) {
            candidates.count {
                WhatsAppCandidateCsvEngine.isEligibleForPropertyConversion(it.messageClass) &&
                    it.reviewStatus != CandidateReviewStatus.DUPLICATE &&
                    it.reviewStatus != CandidateReviewStatus.REJECTED &&
                    it.convertedPropertyId.isBlank()
            }
        }
        val convertibleRequirementsCount = remember(candidates) {
            candidates.count {
                (it.messageClass == WhatsAppCandidateClass.TENANT_REQUIREMENTS ||
                    it.messageClass == WhatsAppCandidateClass.LOOKING_FOR_FLATMATES) &&
                    it.reviewStatus != CandidateReviewStatus.DUPLICATE &&
                    it.reviewStatus != CandidateReviewStatus.REJECTED &&
                    !it.adminConfirmationNote.contains("CRM lead", ignoreCase = true)
            }
        }

        val filteredCandidates = remember(
            candidates,
            searchQuery,
            selectedClassFilter,
            selectedStatusFilter,
            selectedBatchFilter,
            advancedFilter,
            selectedReviewQueue
        ) {
            val baseFiltered = LeadIntelligenceEngine.filterCandidates(
                candidates = candidates,
                filter = advancedFilter.copy(
                    searchQuery = searchQuery,
                    batchId = selectedBatchFilter,
                    messageClass = selectedClassFilter,
                    reviewStatus = selectedStatusFilter
                )
            )
            com.example.data.model.MultiGroupWhatsAppImportEngine.filterByReviewQueue(
                candidates = baseFiltered,
                queue = selectedReviewQueue
            )
        }
        val availableCities = remember(candidates) {
            candidates.map { it.city.trim() }.filter { it.isNotBlank() }.distinct().sorted()
        }
        val draftMatches = remember(candidates) {
            LeadIntelligenceEngine.matchDraftCandidates(candidates)
        }
        val eligibleAiPool = remember(candidates) {
            candidates.filter {
                it.reviewStatus != CandidateReviewStatus.DUPLICATE &&
                    it.convertedPropertyId.isBlank()
            }
        }
        val aiUnprocessedCount = remember(eligibleAiPool) {
            eligibleAiPool.count {
                LeadIntelligenceEngine.getAiBatchStatus(it) == AiBatchItemStatus.NOT_PROCESSED
            }
        }
        val aiEnrichedCount = remember(eligibleAiPool) {
            eligibleAiPool.count {
                LeadIntelligenceEngine.getAiBatchStatus(it) == AiBatchItemStatus.ENRICHED
            }
        }
        val aiRetryCount = remember(eligibleAiPool) {
            eligibleAiPool.count {
                val st = LeadIntelligenceEngine.getAiBatchStatus(it)
                st == AiBatchItemStatus.FAILED || st == AiBatchItemStatus.RATE_LIMITED
            }
        }

        val batchSummaries = remember(candidates) {
            candidates.groupBy { it.batchId }
                .entries
                .map { (batchId, rows) ->
                    val latest = rows.maxByOrNull { it.createdAt } ?: rows.first()
                    Triple(batchId, latest, rows)
                }
                .sortedByDescending { it.second.createdAt }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Section Navigation Tabs: CSV Upload | Review Candidates | Import History
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val sectionTabs = listOf(
                        "CSV Upload",
                        "Review Candidates (${candidates.size})",
                        "Import History (${batchSummaries.size})",
                        "Smart Matches (${draftMatches.size})"
                    )
                    items(sectionTabs.indices.toList()) { idx ->
                        FilterChip(
                            selected = selectedSection == idx,
                            onClick = { selectedSection = idx },
                            label = { Text(sectionTabs[idx]) },
                            modifier = Modifier.testTag("wa_csv_section_tab_$idx")
                        )
                    }
                }
            }

            // Privacy & non-auto-publish guarantee notice
            item {
                InfoNoticeBanner(
                    text = "Imported CSV rows are stored privately in whatsapp_import_candidates with original dates & source refs. Historical messages are never auto-published; personal phone numbers remain hidden from public listings."
                )
            }

            // Progress / Status / Error Card
            if (progress.isProcessing || !progress.errorMessage.isNullOrBlank() || progress.statusLabel.isNotBlank()) {
                item {
                    Card(
                        border = BorderStroke(
                            1.dp,
                            if (!progress.errorMessage.isNullOrBlank()) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary
                        ),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.testTag("wa_csv_progress_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (progress.isProcessing) {
                                Text(
                                    progress.statusLabel.ifBlank { "Processing CSV…" },
                                    style = MaterialTheme.typography.titleSmall
                                )
                                if (progress.total > 0) {
                                    LinearProgressIndicator(
                                        progress = { (progress.processed.toFloat() / progress.total).coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                }
                            } else if (progress.statusLabel.isNotBlank() && progress.errorMessage.isNullOrBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = progress.statusLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (previewResult == null && candidates.isNotEmpty() && selectedSection == 0) {
                                        Row {
                                            if (convertibleFlatsCount > 0) {
                                                TextButton(onClick = { showBulkConvertDialog = true }) {
                                                    Text("Publish Flats")
                                                }
                                            }
                                            TextButton(onClick = { selectedSection = 1 }) {
                                                Text("Review")
                                            }
                                        }
                                    }
                                }
                            }
                            if (!progress.errorMessage.isNullOrBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = progress.errorMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = onClearError) {
                                        Icon(Icons.Outlined.Close, contentDescription = "Dismiss error")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (selectedSection == 0) {
                item {
                    MultiGroupUploadCard(
                        isProcessing = progress.isProcessing,
                        onPickMultipleExports = { allowDups ->
                            pendingAllowDupFiles = allowDups
                            multiExportLauncher.launch(
                                arrayOf(
                                    "text/*",
                                    "text/plain",
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "application/csv",
                                    "application/vnd.ms-excel",
                                    "application/zip",
                                    "application/x-zip-compressed",
                                    "*/*"
                                )
                            )
                        },
                        onDownloadCsvTemplate = {
                            csvTemplateLauncher.launch("propsetu_listings_template.csv")
                        }
                    )
                }
                if (multiGroupBatchReport != null) {
                    item {
                        MultiGroupBatchReportCard(report = multiGroupBatchReport)
                    }
                }
                item {
                    AutomaticBulkPipelineCard(
                        report = autoPipelineReport,
                        hasInputRows = (previewResult?.candidates?.isNotEmpty() == true) || candidates.isNotEmpty(),
                        removableDuplicateCount = removableDuplicateCount,
                        onRunFullPipeline = onRunAutoPipeline,
                        onRemoveDuplicates = { showDeleteDuplicatesConfirm = true },
                        onViewResults = { selectedSection = 1 },
                        onRetryFailed = onRetryFailedPipeline
                    )
                }

                // Upload / Paste Controls Card
                item {
                Card(
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Import WhatsApp Candidate CSV", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Select a CSV file (such as your 543-message WhatsApp export) to preview classifications, duplicates, and dates before importing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    csvLauncher.launch(
                                        arrayOf(
                                            "text/csv",
                                            "text/comma-separated-values",
                                            "application/csv",
                                            "text/plain",
                                            "*/*"
                                        )
                                    )
                                },
                                enabled = !progress.isProcessing,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("wa_csv_upload_btn")
                            ) {
                                Icon(
                                    Icons.Outlined.UploadFile,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Upload CSV")
                            }
                            OutlinedButton(
                                onClick = { showPasteCsvDialog = true },
                                enabled = !progress.isProcessing,
                                modifier = Modifier.testTag("wa_csv_paste_btn")
                            ) {
                                Icon(
                                    Icons.Outlined.ContentPaste,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Paste CSV")
                            }
                        }
                    }
                }
            }

                // Inline Large CSV Text Area + Clipboard Helper
                item {
                    Card(
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Inline CSV Text Area", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "Paste CSV header + rows below. If your streaming emulator does not share clipboard, use the HTTPS CSV Link option below or the standalone desktop-csv-importer.html helper.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = inlineCsvText,
                                onValueChange = { inlineCsvText = it },
                                placeholder = { Text("posted_at,category,area_mentions,raw_message_text,...") },
                                minLines = 7,
                                maxLines = 16,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("wa_csv_inline_textarea")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val clip = clipboardManager.getText()?.text.orEmpty()
                                        if (clip.isNotBlank()) inlineCsvText = clip
                                    },
                                    enabled = !progress.isProcessing,
                                    modifier = Modifier.testTag("wa_csv_load_clipboard_btn")
                                ) {
                                    Text("Load Clipboard")
                                }
                                if (inlineCsvText.isNotBlank()) {
                                    TextButton(onClick = { inlineCsvText = "" }) {
                                        Text("Clear")
                                    }
                                }
                                Spacer(Modifier.weight(1f))
                                Button(
                                    onClick = { onParsePastedCsv(inlineCsvText) },
                                    enabled = !progress.isProcessing && inlineCsvText.isNotBlank(),
                                    modifier = Modifier.testTag("wa_csv_inline_preview_btn")
                                ) {
                                    Text("Preview Text")
                                }
                            }
                        }
                    }
                }

                // HTTPS CSV URL Import Card (easy to type when emulator clipboard is unavailable)
                item {
                    Card(
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Import from HTTPS CSV Link", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "When your computer clipboard is blocked by the emulator, type a direct temporary HTTPS raw CSV URL below to fetch, preview, and validate safely.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = csvUrlInput,
                                onValueChange = { csvUrlInput = it },
                                placeholder = { Text("https://example.com/candidates.csv") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("wa_csv_url_input")
                            )
                            Button(
                                onClick = { onFetchCsvFromUrl(csvUrlInput) },
                                enabled = !progress.isProcessing && csvUrlInput.trim().startsWith("https://", ignoreCase = true),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("wa_csv_url_fetch_btn")
                            ) {
                                Text("Fetch & Preview CSV")
                            }
                        }
                    }
                }

            // Preview Before Importing Section
            if (previewResult != null) {
                item {
                    val previewFiltered = remember(previewResult, previewClassFilter) {
                        if (previewClassFilter == null) previewResult.candidates
                        else previewResult.candidates.filter { it.messageClass == previewClassFilter }
                    }
                    val displayRows = if (showAllPreviewRows) previewFiltered else previewFiltered.take(25)

                    Card(
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Preview Before Importing",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "${previewResult.fileName} • ${previewResult.totalRowsParsed} rows parsed",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(
                                    text = "Staging Only",
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MetricStatTile("Valid", "${previewResult.validRowCount}", Modifier.weight(1f))
                                MetricStatTile("Invalid", "${previewResult.invalidRowCount}", Modifier.weight(1f))
                                MetricStatTile("Dupes", "${previewResult.duplicateCount}", Modifier.weight(1f))
                                MetricStatTile("Existing", "${previewResult.alreadyImportedCount}", Modifier.weight(1f))
                            }

                            if (previewResult.detectedColumns.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Detected CSV Columns", style = MaterialTheme.typography.labelLarge)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        previewResult.detectedColumns.forEach { (field, header) ->
                                            StatusPill(
                                                text = "$field ← $header",
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            if (previewResult.invalidRows.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(
                                        onClick = { showInvalidRows = !showInvalidRows },
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Text(
                                            if (showInvalidRows) "Hide validation notes (${previewResult.invalidRows.size})"
                                            else "Show validation notes / invalid rows (${previewResult.invalidRows.size})"
                                        )
                                    }
                                    if (showInvalidRows) {
                                        previewResult.invalidRows.take(20).forEach { inv ->
                                            Text(
                                                text = "Row #${inv.rowNumber}: ${inv.reason}${if (inv.skipped) " [skipped]" else ""}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                        if (previewResult.invalidRows.size > 20) {
                                            Text(
                                                text = "+ ${previewResult.invalidRows.size - 20} more validation entries",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            if (previewResult.warnings.isNotEmpty()) {
                                previewResult.warnings.forEach { warn ->
                                    Text(
                                        text = "• $warn",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }

                            Text("Classification Breakdown (Tap to filter preview)", style = MaterialTheme.typography.labelLarge)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = previewClassFilter == null,
                                    onClick = { previewClassFilter = null },
                                    label = { Text("All (${previewResult.totalRowsParsed})") }
                                )
                                WhatsAppCandidateClass.entries.forEach { cls ->
                                    val count = previewResult.classCounts[cls] ?: 0
                                    FilterChip(
                                        selected = previewClassFilter == cls,
                                        onClick = {
                                            previewClassFilter = if (previewClassFilter == cls) null else cls
                                        },
                                        label = { Text("${cls.shortLabel} ($count)") }
                                    )
                                }
                            }

                            HorizontalDivider()

                            if (displayRows.isEmpty()) {
                                Text(
                                    "No preview rows match this class filter.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    displayRows.forEach { row ->
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        "Row #${row.sourceRowNumber} • ${row.originalMessageDate.ifBlank { "No Date" }}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        StatusPill(
                                                            text = row.messageClass.shortLabel,
                                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                                        )
                                                        StatusPill(
                                                            text = row.reviewStatus.label,
                                                            containerColor = statusContainerColor(row.reviewStatus),
                                                            contentColor = statusContentColor(row.reviewStatus)
                                                        )
                                                    }
                                                }
                                                Text(
                                                    row.sourceReference,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    row.rawMessageText,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (row.duplicateScore >= 65) {
                                                    Text(
                                                        "Duplicate alert (${row.duplicateScore}%): ${row.duplicateReason}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.error
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (previewFiltered.size > 25) {
                                TextButton(onClick = { showAllPreviewRows = !showAllPreviewRows }) {
                                    Text(
                                        if (showAllPreviewRows) "Show compact preview (25 rows)"
                                        else "Show all ${previewFiltered.size} preview rows"
                                    )
                                }
                            }

                            if (previewResult.duplicateCount > 0) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { skipDuplicatesOnImport = !skipDuplicatesOnImport },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = skipDuplicatesOnImport,
                                        onCheckedChange = { skipDuplicatesOnImport = it },
                                        modifier = Modifier.testTag("wa_csv_skip_duplicates_checkbox")
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "Skip flagged duplicates (${previewResult.duplicateCount})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            "Keep only the first copy of each repeated WhatsApp message.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onDiscardPreview,
                                    enabled = !progress.isProcessing,
                                    modifier = Modifier.testTag("wa_csv_discard_preview_btn")
                                ) {
                                    Text("Discard")
                                }
                                val previewPoolCount = if (skipDuplicatesOnImport) {
                                    previewResult.candidates.count { it.reviewStatus != CandidateReviewStatus.DUPLICATE }
                                } else {
                                    previewResult.candidates.size
                                }
                                val newImportableCount = (previewPoolCount - previewResult.alreadyImportedCount).coerceAtLeast(0)
                                Button(
                                    onClick = { onConfirmImportPreview(skipDuplicatesOnImport) },
                                    enabled = !progress.isProcessing && previewPoolCount > 0,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("wa_csv_confirm_import_btn")
                                ) {
                                    Icon(
                                        Icons.Outlined.CheckCircleOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        when {
                                            previewResult.alreadyImportedCount > 0 -> "Confirm & Import ($newImportableCount New)"
                                            skipDuplicatesOnImport && previewResult.duplicateCount > 0 -> "Import Unique ($previewPoolCount)"
                                            else -> "Confirm & Import ($previewPoolCount)"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            }

            if (selectedSection == 2) {
                if (batchSummaries.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "No Import Batches Yet",
                            description = "After you upload and confirm a WhatsApp CSV file, each import batch and its review breakdown will appear here.",
                            icon = Icons.Outlined.UploadFile,
                            actionLabel = "Go to CSV Upload",
                            onAction = { selectedSection = 0 }
                        )
                    }
                } else {
                    items(batchSummaries, key = { it.first }) { (batchId, latest, rows) ->
                        val dupCount = rows.count { it.reviewStatus == CandidateReviewStatus.DUPLICATE }
                        val awaitingCount = rows.count {
                            it.reviewStatus == CandidateReviewStatus.PENDING ||
                                it.reviewStatus == CandidateReviewStatus.NEEDS_CONFIRMATION
                        }
                        val publishedCount = rows.count {
                            it.reviewStatus == CandidateReviewStatus.VERIFIED && it.convertedPropertyId.isNotBlank()
                        }
                        Card(
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.testTag("wa_import_history_card_$batchId")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    latest.sourceFileName.ifBlank { batchId },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Batch $batchId • ${latest.sourceGroupName.ifBlank { "WhatsApp Group" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "Imported by ${latest.importedByName.ifBlank { "Admin" }} • ${IndiaFormatting.formatIstDateTime(latest.createdAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MetricStatTile("Rows", "${rows.size}", Modifier.weight(1f))
                                    MetricStatTile("Dupes", "$dupCount", Modifier.weight(1f))
                                    MetricStatTile("Awaiting", "$awaitingCount", Modifier.weight(1f))
                                    MetricStatTile("Published", "$publishedCount", Modifier.weight(1f))
                                }
                                OutlinedButton(
                                    onClick = {
                                        selectedBatchFilter = batchId
                                        selectedSection = 1
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Review Batch Candidates")
                                }
                            }
                        }
                    }
                }
            }

            if (selectedSection == 1) {
                if (selectedBatchFilter != null) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Filtered to batch: $selectedBatchFilter",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            TextButton(onClick = { selectedBatchFilter = null }) {
                                Text("Show All Batches")
                            }
                        }
                    }
                }

                // Complete 9-Metric Admin Import Report
                item {
                Card(
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.testTag("wa_import_report_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Import Report",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricStatTile("Total Imported", "${importReport.totalImported}", Modifier.weight(1f))
                            MetricStatTile("Properties", "${importReport.availableProperties}", Modifier.weight(1f))
                            MetricStatTile("Tenant Req.", "${importReport.tenantRequirements}", Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricStatTile("Flatmates", "${importReport.flatmateTotal}", Modifier.weight(1f))
                            MetricStatTile("PG / Hostel", "${importReport.pgAndHostel}", Modifier.weight(1f))
                            MetricStatTile("Duplicates", "${importReport.duplicates}", Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricStatTile("Rejected", "${importReport.rejected}", Modifier.weight(1f))
                            MetricStatTile("Awaiting Conf.", "${importReport.awaitingConfirmation}", Modifier.weight(1f))
                            MetricStatTile("Published", "${importReport.verifiedAndPublished}", Modifier.weight(1f))
                        }
                        Text(
                            "Flatmate breakdown: ${importReport.flatmateVacancies} vacancies • ${importReport.lookingForFlatmates} seekers • ${importReport.otherIrrelevant} irrelevant chats",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                AiBatchProcessingPanel(
                    aiBatchState = aiBatchState,
                    totalCandidates = candidates.size,
                    unprocessedCount = aiUnprocessedCount,
                    enrichedCount = aiEnrichedCount,
                    failedOrRateLimitedCount = aiRetryCount,
                    onRunAiBatch = onRunAiBatch,
                    onPauseAiBatch = onPauseAiBatch,
                    onResumeAiBatch = onResumeAiBatch,
                    onToggleAutoResume = onToggleAiAutoResume,
                    onClearCheckpoint = onClearAiCheckpoint
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Candidate Queue (${filteredCandidates.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (filteredCandidates.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    val ids = filteredCandidates.map { it.id }.toSet()
                                    selectedCandidateIds = if (ids.all { it in selectedCandidateIds }) {
                                        selectedCandidateIds - ids
                                    } else {
                                        selectedCandidateIds + ids
                                    }
                                },
                                modifier = Modifier.testTag("wa_queue_select_all_filtered_btn")
                            ) {
                                Text(
                                    if (filteredCandidates.all { it.id in selectedCandidateIds }) "Unselect All"
                                    else "Select Filtered (${filteredCandidates.size})"
                                )
                            }
                        }
                    }
                    if (convertibleFlatsCount > 0 || convertibleRequirementsCount > 0 || pendingIrrelevantCount > 0 || removableDuplicateCount > 0) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (convertibleFlatsCount > 0) {
                                Button(
                                    onClick = { showBulkConvertDialog = true },
                                    enabled = !progress.isProcessing,
                                    modifier = Modifier.testTag("wa_csv_bulk_convert_flats_btn")
                                ) {
                                    Icon(
                                        Icons.Outlined.CheckCircleOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Bulk Convert Flats ($convertibleFlatsCount)")
                                }
                            }
                            if (convertibleRequirementsCount > 0) {
                                OutlinedButton(
                                    onClick = onBulkConvertRequirementsToLeads,
                                    enabled = !progress.isProcessing,
                                    modifier = Modifier.testTag("wa_csv_bulk_convert_reqs_btn")
                                ) {
                                    Text("Req → Leads ($convertibleRequirementsCount)")
                                }
                            }
                            if (removableDuplicateCount > 0) {
                                OutlinedButton(
                                    onClick = { showDeleteDuplicatesConfirm = true },
                                    enabled = !progress.isProcessing,
                                    modifier = Modifier.testTag("wa_csv_remove_duplicates_btn")
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteSweep,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Remove Duplicates ($removableDuplicateCount)")
                                }
                            }
                            if (pendingIrrelevantCount > 0) {
                                OutlinedButton(
                                    onClick = onBatchRejectIrrelevant,
                                    enabled = !progress.isProcessing,
                                    modifier = Modifier.testTag("wa_csv_batch_reject_irrelevant_btn")
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteSweep,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Reject Irrelevant ($pendingIrrelevantCount)")
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search message, locality, sender, or date") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wa_csv_search_input")
                    )

                    ReviewQueueSelectorBar(
                        candidates = candidates,
                        selectedQueue = selectedReviewQueue,
                        onSelectQueue = { selectedReviewQueue = it }
                    )

                    Text("Category Filter", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedClassFilter == null,
                                onClick = { selectedClassFilter = null },
                                label = { Text("All Classes (${candidates.size})") }
                            )
                        }
                        items(WhatsAppCandidateClass.entries) { cls ->
                            val count = candidates.count { it.messageClass == cls }
                            FilterChip(
                                selected = selectedClassFilter == cls,
                                onClick = {
                                    selectedClassFilter = if (selectedClassFilter == cls) null else cls
                                },
                                label = { Text("${cls.shortLabel} ($count)") }
                            )
                        }
                    }

                    Text("Review Status", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedStatusFilter == null,
                                onClick = { selectedStatusFilter = null },
                                label = { Text("All Statuses") }
                            )
                        }
                        items(CandidateReviewStatus.entries) { st ->
                            val count = candidates.count { it.reviewStatus == st }
                            FilterChip(
                                selected = selectedStatusFilter == st,
                                onClick = {
                                    selectedStatusFilter = if (selectedStatusFilter == st) null else st
                                },
                                label = { Text("${st.label} ($count)") }
                            )
                        }
                    }

                    AdvancedCandidateFiltersCard(
                        filter = advancedFilter.copy(
                            batchId = selectedBatchFilter,
                            messageClass = selectedClassFilter,
                            reviewStatus = selectedStatusFilter
                        ),
                        availableCities = availableCities,
                        expanded = filtersExpanded,
                        onToggleExpand = { filtersExpanded = !filtersExpanded },
                        onChangeFilter = { next ->
                            selectedBatchFilter = next.batchId
                            selectedClassFilter = next.messageClass
                            selectedStatusFilter = next.reviewStatus
                            advancedFilter = next
                        },
                        onResetFilters = {
                            selectedBatchFilter = null
                            selectedClassFilter = null
                            selectedStatusFilter = null
                            searchQuery = ""
                            advancedFilter = CandidateFilterState()
                        }
                    )
                }
            }

            if (filteredCandidates.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = if (candidates.isEmpty()) "No CSV Candidates Imported Yet" else "No Matching Candidates",
                        description = if (candidates.isEmpty()) {
                            "Upload your 543-row WhatsApp CSV above to preview classifications, check duplicates, and selectively confirm real listings."
                        } else {
                            "Adjust your search query or category/status filters to view other candidates."
                        },
                        icon = Icons.Outlined.UploadFile
                    )
                }
            } else {
                items(filteredCandidates, key = { it.id }) { candidate ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        WhatsAppCandidateCard(
                            candidate = candidate,
                            isPhoneRevealed = revealedPhoneIds[candidate.id] == true,
                            isExpanded = expandedMessageIds[candidate.id] == true,
                            onToggleRevealPhone = {
                                revealedPhoneIds[candidate.id] = !(revealedPhoneIds[candidate.id] ?: false)
                            },
                            onToggleExpand = {
                                expandedMessageIds[candidate.id] = !(expandedMessageIds[candidate.id] ?: false)
                            },
                            onChangeClass = { newCls ->
                                onUpdateCandidateReview(
                                    candidate,
                                    newCls,
                                    if (candidate.reviewStatus == CandidateReviewStatus.VERIFIED) {
                                        CandidateReviewStatus.VERIFIED
                                    } else {
                                        candidate.reviewStatus
                                    },
                                    "Reclassified to ${newCls.label}"
                                )
                            },
                            onChangeStatus = { newStatus ->
                                onUpdateCandidateReview(candidate, null, newStatus, "")
                            },
                            onOpenEditModal = { editingCandidate = candidate },
                            onOpenConvertModal = { convertingCandidate = candidate },
                            onOpenLiveProperty = onOpenLiveProperty,
                            isSelected = candidate.id in selectedCandidateIds,
                            onToggleSelect = {
                                selectedCandidateIds = if (candidate.id in selectedCandidateIds) {
                                    selectedCandidateIds - candidate.id
                                } else {
                                    selectedCandidateIds + candidate.id
                                }
                            },
                            onOverrideSource = { src -> onOverrideCandidateSource(candidate, src) }
                        )
                        CandidateIntelligenceFooter(
                            candidate = candidate,
                            onMergeDuplicate = onMergeDuplicateCandidate,
                            onSeparateDuplicate = onSeparateDuplicateCandidate,
                            onUpdateGovernance = onUpdateCandidateGovernance
                        )
                    }
                }
            }
            }

            if (selectedSection == 3) {
                if (draftMatches.isEmpty()) {
                    item {
                        EmptyDraftMatchesCard(onGoToReview = { selectedSection = 1 })
                    }
                } else {
                    items(draftMatches, key = { it.id }) { match ->
                        DraftSmartMatchCard(match = match)
                    }
                }
            }
        }
    }

    if (showPasteCsvDialog) {
        PasteCsvDialog(
            onDismiss = { showPasteCsvDialog = false },
            onSubmit = { pasted ->
                showPasteCsvDialog = false
                onParsePastedCsv(pasted)
            }
        )
    }

    if (showDeleteDuplicatesConfirm) {
        val dupCount = candidates.count {
            it.reviewStatus == CandidateReviewStatus.DUPLICATE && it.convertedPropertyId.isBlank()
        }
        AlertDialog(
            onDismissRequest = { showDeleteDuplicatesConfirm = false },
            title = { Text("Remove Flagged Duplicates?") },
            text = {
                Text(
                    "This will permanently delete $dupCount flagged duplicate candidate(s) from your local queue and private Firestore whatsapp_import_candidates. First copies and verified/converted listings will be kept safe."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDuplicatesConfirm = false
                        onBatchDeleteDuplicates()
                    },
                    modifier = Modifier.testTag("wa_csv_confirm_delete_duplicates_btn")
                ) {
                    Text("Remove $dupCount")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDuplicatesConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showBulkConvertDialog) {
        val eligibleTargets = remember(candidates) {
            candidates.filter {
                WhatsAppCandidateCsvEngine.isEligibleForPropertyConversion(it.messageClass) &&
                    it.reviewStatus != CandidateReviewStatus.DUPLICATE &&
                    it.reviewStatus != CandidateReviewStatus.REJECTED &&
                    it.convertedPropertyId.isBlank()
            }
        }
        BulkConvertFlatsDialog(
            eligibleCandidates = eligibleTargets,
            onDismiss = { showBulkConvertDialog = false },
            onConfirm = { publishAsActive, useAi, c1, c2, c3 ->
                showBulkConvertDialog = false
                onBulkConvertFlats(
                    publishAsActive,
                    useAi,
                    AuthorizationStatus.DIRECT_BROKER,
                    c1,
                    c2,
                    c3
                )
            }
        )
    }

    if (showBulkEditDialog) {
        BulkEditCandidatesDialog(
            selectedCount = selectedCandidateIds.size,
            onDismiss = { showBulkEditDialog = false },
            onApply = { request ->
                val ids = selectedCandidateIds
                showBulkEditDialog = false
                onBulkEditCandidates(ids, request)
                selectedCandidateIds = emptySet()
            }
        )
    }

    if (showBulkDeleteConfirm) {
        val deletableCount = candidates.count { it.id in selectedCandidateIds && it.convertedPropertyId.isBlank() }
        AlertDialog(
            onDismissRequest = { showBulkDeleteConfirm = false },
            title = { Text("Delete Selected Candidates?") },
            text = {
                Text("This permanently deletes $deletableCount selected unconverted candidate(s) from local storage and private Firestore. Any converted live listings stay protected.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val ids = selectedCandidateIds
                        showBulkDeleteConfirm = false
                        onBulkDeleteSelectedCandidates(ids)
                        selectedCandidateIds = emptySet()
                    },
                    modifier = Modifier.testTag("wa_bulk_delete_confirm_btn")
                ) {
                    Text("Delete $deletableCount")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    convertingCandidate?.let { candidate ->
        ControlledConversionDialog(
            candidate = candidate,
            onDismiss = { convertingCandidate = null },
            onConfirmConvert = { title, category, bhk, city, locality, pin, rent, deposit, area, furnishing, availDate, brokerage, authStatus, c1, c2, c3 ->
                onConvertCandidateToListing(
                    candidate,
                    title,
                    category,
                    bhk,
                    city,
                    locality,
                    pin,
                    rent,
                    deposit,
                    area,
                    furnishing,
                    availDate,
                    brokerage,
                    authStatus,
                    c1,
                    c2,
                    c3
                ) {
                    convertingCandidate = null
                }
            }
        )
    }

    editingCandidate?.let { candidate ->
        EditCandidateDialog(
            candidate = candidate,
            onDismiss = { editingCandidate = null },
            onSave = { title, cls, category, bhk, city, locality, rent, deposit, area, furnishing, brokerage, availDate, note ->
                onUpdateCandidateDetails(
                    candidate,
                    title,
                    cls,
                    category,
                    bhk,
                    city,
                    locality,
                    rent,
                    deposit,
                    area,
                    furnishing,
                    brokerage,
                    availDate,
                    note
                )
                editingCandidate = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WhatsAppCandidateCard(
    candidate: WhatsAppImportCandidateEntity,
    isPhoneRevealed: Boolean,
    isExpanded: Boolean,
    onToggleRevealPhone: () -> Unit,
    onToggleExpand: () -> Unit,
    onChangeClass: (WhatsAppCandidateClass) -> Unit,
    onChangeStatus: (CandidateReviewStatus) -> Unit,
    onOpenEditModal: () -> Unit,
    onOpenConvertModal: () -> Unit,
    onOpenLiveProperty: (String) -> Unit,
    isSelected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onOverrideSource: (ListingSourceType) -> Unit = {}
) {
    var showClassMenu by remember { mutableStateOf(false) }
    val convertible = WhatsAppCandidateCsvEngine.isEligibleForPropertyConversion(candidate.messageClass)

    Card(
        border = BorderStroke(
            if (isSelected) 2.dp else 1.dp,
            when {
                isSelected -> MaterialTheme.colorScheme.primary
                candidate.reviewStatus == CandidateReviewStatus.VERIFIED -> MaterialTheme.colorScheme.tertiary
                candidate.reviewStatus == CandidateReviewStatus.DUPLICATE -> MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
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
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelect() },
                    modifier = Modifier.testTag("wa_cand_select_${candidate.id}")
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = candidate.extractedTitle.ifBlank { "Candidate Row #${candidate.sourceRowNumber}" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Row #${candidate.sourceRowNumber} • ${candidate.originalMessageDate.ifBlank { "Date preserved N/A" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(
                    text = candidate.reviewStatus.label,
                    containerColor = statusContainerColor(candidate.reviewStatus),
                    contentColor = statusContentColor(candidate.reviewStatus)
                )
            }

            CandidateDataQualityBadges(
                candidate = candidate,
                onOverrideSource = onOverrideSource
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box {
                    StatusPill(
                        text = "${candidate.messageClass.label} ▾",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .clickable { showClassMenu = true }
                            .testTag("wa_cand_class_pill_${candidate.id}")
                    )
                    DropdownMenu(
                        expanded = showClassMenu,
                        onDismissRequest = { showClassMenu = false }
                    ) {
                        WhatsAppCandidateClass.entries.forEach { cls ->
                            DropdownMenuItem(
                                text = { Text(cls.label) },
                                onClick = {
                                    showClassMenu = false
                                    onChangeClass(cls)
                                }
                            )
                        }
                    }
                }

                if (candidate.historicalStatus == HistoricalDataStatus.HISTORICAL) {
                    StatusPill(
                        text = "Historical Archive",
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        icon = Icons.Outlined.History
                    )
                }

                if (candidate.bhkType != BhkType.NOT_APPLICABLE) {
                    StatusPill(
                        text = candidate.bhkType.shortLabel,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = "Source: ${candidate.sourceReference}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val locationSummary = listOfNotNull(
                candidate.locality.takeIf { it.isNotBlank() },
                candidate.city.takeIf { it.isNotBlank() }
            ).joinToString(", ").ifBlank { "Location not extracted" }
            val rentSummary = if (candidate.monthlyRentInr > 0L) {
                "${IndiaFormatting.formatInrCompact(candidate.monthlyRentInr)}/mo"
            } else {
                "Rent unconfirmed"
            }
            Text(
                text = "$locationSummary • $rentSummary" +
                    if (candidate.carpetAreaSqFt > 0) " • ${candidate.carpetAreaSqFt} sq.ft." else "",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium
            )

            // Admin-only Personal Contact Protection Row
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Outlined.Shield,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (isPhoneRevealed) {
                                "Admin Contact: ${candidate.rawContactPhone.ifBlank { "No phone found" }}"
                            } else {
                                "Protected Contact: ${candidate.maskedContactHint.ifBlank { "None" }}"
                            },
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    if (candidate.rawContactPhone.isNotBlank()) {
                        IconButton(
                            onClick = onToggleRevealPhone,
                            modifier = Modifier.testTag("wa_cand_reveal_phone_${candidate.id}")
                        ) {
                            Icon(
                                imageVector = if (isPhoneRevealed) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (isPhoneRevealed) "Hide phone number" else "Reveal phone number to admin"
                            )
                        }
                    }
                }
            }

            if (candidate.duplicateScore >= 65 && candidate.duplicateReason.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Potential Duplicate (${candidate.duplicateScore}%): ${candidate.duplicateReason}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Text(
                text = candidate.rawMessageText,
                style = MaterialTheme.typography.bodySmall,
                maxLines = if (isExpanded) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable { onToggleExpand() }
            )
            if (isExpanded && candidate.auditTrail.isNotBlank()) {
                Text(
                    text = "Audit Trail:\n${candidate.auditTrail}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider()

            if (candidate.adminConfirmationNote.isNotBlank()) {
                Text(
                    text = "Admin Note: ${candidate.adminConfirmationNote}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (candidate.reviewStatus != CandidateReviewStatus.VERIFIED) {
                    OutlinedButton(
                        onClick = onOpenEditModal,
                        modifier = Modifier.testTag("wa_cand_edit_btn_${candidate.id}")
                    ) {
                        Icon(
                            Icons.Outlined.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Edit / Note")
                    }
                    if (candidate.reviewStatus != CandidateReviewStatus.PENDING) {
                        OutlinedButton(
                            onClick = { onChangeStatus(CandidateReviewStatus.PENDING) }
                        ) {
                            Text("Pending")
                        }
                    }
                    OutlinedButton(
                        onClick = { onChangeStatus(CandidateReviewStatus.NEEDS_CONFIRMATION) },
                        enabled = candidate.reviewStatus != CandidateReviewStatus.NEEDS_CONFIRMATION
                    ) {
                        Text("Needs Confirm")
                    }
                    OutlinedButton(
                        onClick = { onChangeStatus(CandidateReviewStatus.DUPLICATE) },
                        enabled = candidate.reviewStatus != CandidateReviewStatus.DUPLICATE
                    ) {
                        Text("Mark Duplicate")
                    }
                    OutlinedButton(
                        onClick = { onChangeStatus(CandidateReviewStatus.REJECTED) },
                        enabled = candidate.reviewStatus != CandidateReviewStatus.REJECTED
                    ) {
                        Text("Reject")
                    }
                    if (convertible) {
                        Button(
                            onClick = onOpenConvertModal,
                            modifier = Modifier.testTag("wa_cand_convert_btn_${candidate.id}")
                        ) {
                            Icon(
                                Icons.Outlined.Publish,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Verify & Convert")
                        }
                    } else {
                        StatusPill(
                            text = "Not a property ad",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (candidate.convertedPropertyId.isNotBlank()) {
                    Button(
                        onClick = { onOpenLiveProperty(candidate.convertedPropertyId) },
                        modifier = Modifier.testTag("wa_cand_open_live_btn_${candidate.id}")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Open Live Listing")
                    }
                }
            }
        }
    }
}

@Composable
private fun PasteCsvDialog(
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var csvText by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Paste WhatsApp CSV Content") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Paste CSV header + rows (e.g. date,sender,group,message) to preview before importing.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = csvText,
                    onValueChange = { csvText = it },
                    placeholder = { Text("date,sender,group,message\n2025-09-12,Rahul,Indiranagar Rentals,\"2 BHK flat available...\"") },
                    minLines = 6,
                    maxLines = 10,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wa_csv_paste_textfield")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(csvText) },
                enabled = csvText.isNotBlank(),
                modifier = Modifier.testTag("wa_csv_paste_submit_btn")
            ) {
                Text("Preview Rows")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ControlledConversionDialog(
    candidate: WhatsAppImportCandidateEntity,
    onDismiss: () -> Unit,
    onConfirmConvert: (
        title: String,
        category: PropertyCategory,
        bhkType: BhkType,
        city: String,
        locality: String,
        pinCode: String,
        monthlyRentInr: Long,
        securityDepositInr: Long,
        carpetAreaSqFt: Int,
        furnishingStatus: FurnishingStatus,
        availabilityDate: String,
        brokerageTerms: String,
        authorizationStatus: AuthorizationStatus,
        availabilityConfirmed: Boolean,
        detailsConfirmed: Boolean,
        permissionConfirmed: Boolean
    ) -> Unit
) {
    var title by remember {
        mutableStateOf(
            candidate.extractedTitle.ifBlank {
                "${candidate.category.shortLabel} in ${candidate.locality.ifBlank { candidate.city.ifBlank { "Bengaluru" } }}"
            }
        )
    }
    var category by remember { mutableStateOf(candidate.category) }
    var bhkType by remember { mutableStateOf(candidate.bhkType) }
    var city by remember { mutableStateOf(candidate.city.ifBlank { "Bengaluru" }) }
    var locality by remember { mutableStateOf(candidate.locality) }
    var pinCode by remember { mutableStateOf("") }
    var rentStr by remember { mutableStateOf(if (candidate.monthlyRentInr > 0L) candidate.monthlyRentInr.toString() else "") }
    var depositStr by remember { mutableStateOf(if (candidate.securityDepositInr > 0L) candidate.securityDepositInr.toString() else "") }
    var areaStr by remember { mutableStateOf(if (candidate.carpetAreaSqFt > 0) candidate.carpetAreaSqFt.toString() else "") }
    var furnishing by remember { mutableStateOf(candidate.furnishingStatus) }
    var availabilityDate by remember { mutableStateOf(candidate.availabilityDate.ifBlank { "Immediate" }) }
    var brokerageTerms by remember { mutableStateOf(candidate.brokerageTerms.ifBlank { "Zero Brokerage" }) }
    var authStatus by remember { mutableStateOf(AuthorizationStatus.OWNER_AUTHORIZED) }

    // Mandatory 3-point confirmation gate (never pre-checked)
    var availabilityConfirmed by remember { mutableStateOf(false) }
    var detailsConfirmed by remember { mutableStateOf(false) }
    var permissionConfirmed by remember { mutableStateOf(false) }

    val rentVal = rentStr.toLongOrNull() ?: 0L
    val depositVal = depositStr.toLongOrNull() ?: 0L
    val areaVal = areaStr.toIntOrNull() ?: 0
    val pinValid = pinCode.filter(Char::isDigit).length == 6
    val canConvert = title.isNotBlank() &&
        city.isNotBlank() &&
        locality.isNotBlank() &&
        pinValid &&
        rentVal > 0L &&
        availabilityConfirmed &&
        detailsConfirmed &&
        permissionConfirmed

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Verify & Convert to Live Listing") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InfoNoticeBanner(
                    text = "Original date: ${candidate.originalMessageDate.ifBlank { "Archive" }}. Complete all fields and 3 confirmation checks before publishing."
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Listing Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Category", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PropertyCategory.residentialCategories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.shortLabel) }
                        )
                    }
                }

                Text("BHK Configuration", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BhkType.entries.forEach { bhk ->
                        FilterChip(
                            selected = bhkType == bhk,
                            onClick = { bhkType = bhk },
                            label = { Text(bhk.shortLabel) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        label = { Text("City *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = locality,
                        onValueChange = { locality = it },
                        label = { Text("Locality *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pinCode,
                        onValueChange = { pinCode = it.filter(Char::isDigit).take(6) },
                        label = { Text("6-digit PIN *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = areaStr,
                        onValueChange = { areaStr = it.filter(Char::isDigit) },
                        label = { Text("Area (sq.ft.)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rentStr,
                        onValueChange = { rentStr = it.filter(Char::isDigit) },
                        label = { Text("Monthly Rent (₹) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = depositStr,
                        onValueChange = { depositStr = it.filter(Char::isDigit) },
                        label = { Text("Deposit (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = availabilityDate,
                        onValueChange = { availabilityDate = it },
                        label = { Text("Available From *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = brokerageTerms,
                        onValueChange = { brokerageTerms = it },
                        label = { Text("Brokerage Terms") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Furnishing", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FurnishingStatus.entries.forEach { furn ->
                        FilterChip(
                            selected = furnishing == furn,
                            onClick = { furnishing = furn },
                            label = { Text(furn.label) }
                        )
                    }
                }

                Text("Authorization Mandate", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AuthorizationStatus.entries.forEach { st ->
                        FilterChip(
                            selected = authStatus == st,
                            onClick = { authStatus = st },
                            label = { Text(st.label) }
                        )
                    }
                }

                HorizontalDivider()
                Text(
                    "Mandatory Verification Checklist",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )

                ChecklistCheckboxRow(
                    checked = availabilityConfirmed,
                    onCheckedChange = { availabilityConfirmed = it },
                    text = "I confirmed the home/room is currently available today.",
                    testTag = "wa_conv_chk_availability"
                )
                ChecklistCheckboxRow(
                    checked = detailsConfirmed,
                    onCheckedChange = { detailsConfirmed = it },
                    text = "I verified rent, deposit, BHK/category, and locality details.",
                    testTag = "wa_conv_chk_details"
                )
                ChecklistCheckboxRow(
                    checked = permissionConfirmed,
                    onCheckedChange = { permissionConfirmed = it },
                    text = "Owner/broker granted publishing permission (raw phone stays masked publicly).",
                    testTag = "wa_conv_chk_permission"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmConvert(
                        title,
                        category,
                        bhkType,
                        city,
                        locality,
                        pinCode,
                        rentVal,
                        depositVal,
                        areaVal,
                        furnishing,
                        availabilityDate,
                        brokerageTerms,
                        authStatus,
                        availabilityConfirmed,
                        detailsConfirmed,
                        permissionConfirmed
                    )
                },
                enabled = canConvert,
                modifier = Modifier.testTag("wa_conv_publish_btn")
            ) {
                Text("Verify & Publish")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ChecklistCheckboxRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    text: String,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
        Text(text = text, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun statusContainerColor(status: CandidateReviewStatus) = when (status) {
    CandidateReviewStatus.VERIFIED -> MaterialTheme.colorScheme.tertiaryContainer
    CandidateReviewStatus.DUPLICATE -> MaterialTheme.colorScheme.errorContainer
    CandidateReviewStatus.REJECTED -> MaterialTheme.colorScheme.surfaceVariant
    CandidateReviewStatus.NEEDS_CONFIRMATION -> MaterialTheme.colorScheme.secondaryContainer
    CandidateReviewStatus.PENDING -> MaterialTheme.colorScheme.primaryContainer
}

@Composable
private fun statusContentColor(status: CandidateReviewStatus) = when (status) {
    CandidateReviewStatus.VERIFIED -> MaterialTheme.colorScheme.onTertiaryContainer
    CandidateReviewStatus.DUPLICATE -> MaterialTheme.colorScheme.onErrorContainer
    CandidateReviewStatus.REJECTED -> MaterialTheme.colorScheme.onSurfaceVariant
    CandidateReviewStatus.NEEDS_CONFIRMATION -> MaterialTheme.colorScheme.onSecondaryContainer
    CandidateReviewStatus.PENDING -> MaterialTheme.colorScheme.onPrimaryContainer
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditCandidateDialog(
    candidate: WhatsAppImportCandidateEntity,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        messageClass: WhatsAppCandidateClass,
        category: PropertyCategory,
        bhkType: BhkType,
        city: String,
        locality: String,
        monthlyRentInr: Long,
        securityDepositInr: Long,
        carpetAreaSqFt: Int,
        furnishingStatus: FurnishingStatus,
        brokerageTerms: String,
        availabilityDate: String,
        adminNote: String
    ) -> Unit
) {
    var title by remember { mutableStateOf(candidate.extractedTitle) }
    var messageClass by remember { mutableStateOf(candidate.messageClass) }
    var category by remember { mutableStateOf(candidate.category) }
    var bhkType by remember { mutableStateOf(candidate.bhkType) }
    var city by remember { mutableStateOf(candidate.city) }
    var locality by remember { mutableStateOf(candidate.locality) }
    var rentStr by remember { mutableStateOf(if (candidate.monthlyRentInr > 0L) candidate.monthlyRentInr.toString() else "") }
    var depositStr by remember { mutableStateOf(if (candidate.securityDepositInr > 0L) candidate.securityDepositInr.toString() else "") }
    var areaStr by remember { mutableStateOf(if (candidate.carpetAreaSqFt > 0) candidate.carpetAreaSqFt.toString() else "") }
    var furnishing by remember { mutableStateOf(candidate.furnishingStatus) }
    var brokerageTerms by remember { mutableStateOf(candidate.brokerageTerms) }
    var availabilityDate by remember { mutableStateOf(candidate.availabilityDate) }
    var adminNote by remember { mutableStateOf(candidate.adminConfirmationNote) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Extracted Details & Note") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Classification", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WhatsAppCandidateClass.entries.forEach { cls ->
                        FilterChip(
                            selected = messageClass == cls,
                            onClick = { messageClass = cls },
                            label = { Text(cls.shortLabel) }
                        )
                    }
                }
                Text("Category", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PropertyCategory.residentialCategories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.shortLabel) }
                        )
                    }
                }
                Text("BHK", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BhkType.entries.forEach { bhk ->
                        FilterChip(
                            selected = bhkType == bhk,
                            onClick = { bhkType = bhk },
                            label = { Text(bhk.shortLabel) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        label = { Text("City") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = locality,
                        onValueChange = { locality = it },
                        label = { Text("Locality") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rentStr,
                        onValueChange = { rentStr = it.filter(Char::isDigit) },
                        label = { Text("Rent (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = depositStr,
                        onValueChange = { depositStr = it.filter(Char::isDigit) },
                        label = { Text("Deposit (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = areaStr,
                        onValueChange = { areaStr = it.filter(Char::isDigit) },
                        label = { Text("Area (sq.ft.)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = availabilityDate,
                        onValueChange = { availabilityDate = it },
                        label = { Text("Available From") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = brokerageTerms,
                    onValueChange = { brokerageTerms = it },
                    label = { Text("Brokerage Terms") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Furnishing", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FurnishingStatus.entries.forEach { furn ->
                        FilterChip(
                            selected = furnishing == furn,
                            onClick = { furnishing = furn },
                            label = { Text(furn.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = adminNote,
                    onValueChange = { adminNote = it },
                    label = { Text("Admin Review Note") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wa_edit_admin_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        title,
                        messageClass,
                        category,
                        bhkType,
                        city,
                        locality,
                        rentStr.toLongOrNull() ?: 0L,
                        depositStr.toLongOrNull() ?: 0L,
                        areaStr.toIntOrNull() ?: 0,
                        furnishing,
                        brokerageTerms,
                        availabilityDate,
                        adminNote
                    )
                },
                modifier = Modifier.testTag("wa_edit_save_btn")
            ) {
                Text("Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun BulkConvertFlatsDialog(
    eligibleCandidates: List<WhatsAppImportCandidateEntity>,
    onDismiss: () -> Unit,
    onConfirm: (publishAsActive: Boolean, useAi: Boolean, c1: Boolean, c2: Boolean, c3: Boolean) -> Unit
) {
    val withRentCount = eligibleCandidates.count { it.monthlyRentInr > 0L }
    val missingRentCount = eligibleCandidates.size - withRentCount
    val flatCount = eligibleCandidates.count { it.messageClass == WhatsAppCandidateClass.AVAILABLE_PROPERTIES }
    val fmVacancyCount = eligibleCandidates.count { it.messageClass == WhatsAppCandidateClass.FLATMATE_VACANCIES }
    val pgCount = eligibleCandidates.count { it.messageClass == WhatsAppCandidateClass.PG_AND_HOSTEL }

    var publishAsActive by remember { mutableStateOf(true) }
    var useAiEnrichment by remember { mutableStateOf(false) }
    var confirmAvail by remember { mutableStateOf(false) }
    var confirmDetails by remember { mutableStateOf(false) }
    var confirmPermission by remember { mutableStateOf(false) }
    val allChecked = confirmAvail && confirmDetails && confirmPermission

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bulk Convert Eligible Flats") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Convert ${eligibleCandidates.size} unique property listing(s) in one shot ($flatCount flats • $fmVacancyCount flatmate vacancies • $pgCount PG/hostel). $withRentCount ready with rent, $missingRentCount missing rent (skipped unless Gemini AI extracts it).",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "Tenant requirements, flatmate seekers, duplicates, and rejected messages are NEVER published as property listings. Raw WhatsApp phone numbers are stripped from public descriptions.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = publishAsActive,
                        onClick = { publishAsActive = true },
                        label = { Text("Public Live") }
                    )
                    FilterChip(
                        selected = !publishAsActive,
                        onClick = { publishAsActive = false },
                        label = { Text("Draft Only") }
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { useAiEnrichment = !useAiEnrichment },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = useAiEnrichment,
                        onCheckedChange = { useAiEnrichment = it },
                        modifier = Modifier.testTag("wa_bulk_use_ai_checkbox")
                    )
                    Text(
                        "Use Gemini AI to polish titles & fill missing rent/locality (up to 100 rows; raw phones stripped first)",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { confirmAvail = !confirmAvail },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = confirmAvail,
                        onCheckedChange = { confirmAvail = it },
                        modifier = Modifier.testTag("wa_bulk_confirm_avail")
                    )
                    Text("I confirm current availability for this batch.", style = MaterialTheme.typography.bodySmall)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { confirmDetails = !confirmDetails },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = confirmDetails,
                        onCheckedChange = { confirmDetails = it },
                        modifier = Modifier.testTag("wa_bulk_confirm_details")
                    )
                    Text("I reviewed the extracted flat details & rent values.", style = MaterialTheme.typography.bodySmall)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { confirmPermission = !confirmPermission },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = confirmPermission,
                        onCheckedChange = { confirmPermission = it },
                        modifier = Modifier.testTag("wa_bulk_confirm_permission")
                    )
                    Text("I confirm publishing permission from owners/brokers.", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(publishAsActive, useAiEnrichment, confirmAvail, confirmDetails, confirmPermission) },
                enabled = allChecked && (withRentCount > 0 || useAiEnrichment),
                modifier = Modifier.testTag("wa_bulk_confirm_submit_btn")
            ) {
                Text(if (publishAsActive) "Publish All Live" else "Create All Drafts")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

