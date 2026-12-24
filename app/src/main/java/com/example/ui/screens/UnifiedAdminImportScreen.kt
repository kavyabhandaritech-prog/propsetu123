package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AdminImportEngine
import com.example.ui.components.EmptyStateCard
import com.example.ui.state.MarketplaceViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnifiedAdminImportScreen(
    viewModel: MarketplaceViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val csvDoc by viewModel.adminCsvDoc.collectAsStateWithLifecycle()
    val reviewRows by viewModel.adminImportReviewRows.collectAsStateWithLifecycle()
    val importedRequirements by viewModel.adminImportedRequirements.collectAsStateWithLifecycle()
    val status by viewModel.adminImportStatus.collectAsStateWithLifecycle()
    val summary by viewModel.adminImportSummary.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0=CSV, 1=WhatsApp, 2=Requirements
    var pastedCsvText by remember { mutableStateOf("") }
    var pastedWhatsAppText by remember { mutableStateOf("") }
    var pickedWhatsAppUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var reviewFilter by remember { mutableIntStateOf(0) } // 0=All, 1=Ready, 2=Red, 3=Yellow

    val templateCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            viewModel.writeAdminCsvTemplateToUri(context, uri)
        }
    }

    val csvOpenLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.loadAdminCsvFile(context, uri)
        }
    }

    val whatsAppFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            pickedWhatsAppUris = uris
        }
    }

    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Import Listings", fontWeight = FontWeight.Bold)
                        Text(
                            text = "Review before saving • Saved as Draft",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("admin_import_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (
                        reviewRows.isNotEmpty() ||
                        importedRequirements.isNotEmpty() ||
                        csvDoc != null ||
                        pastedCsvText.isNotBlank() ||
                        pastedWhatsAppText.isNotBlank()
                    ) {
                        TextButton(
                            onClick = {
                                viewModel.clearAdminImportSession()
                                pastedCsvText = ""
                                pastedWhatsAppText = ""
                                pickedWhatsAppUris = emptyList()
                                reviewFilter = 0
                            },
                            modifier = Modifier.testTag("admin_import_reset_btn")
                        ) {
                            Text("Clear")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        val redCount = remember(reviewRows) { reviewRows.count { it.hasRedFlag } }
        val yellowCount = remember(reviewRows) { reviewRows.count { it.hasYellowFlag } }
        val readyCount = remember(reviewRows) { reviewRows.count { !it.hasRedFlag } }
        val selectedCount = remember(reviewRows) { reviewRows.count { it.selected } }
        val allSelected = remember(reviewRows) { reviewRows.isNotEmpty() && reviewRows.all { it.selected } }
        val filteredReviewRows = remember(reviewRows, reviewFilter) {
            when (reviewFilter) {
                1 -> reviewRows.filter { !it.hasRedFlag }
                2 -> reviewRows.filter { it.hasRedFlag }
                3 -> reviewRows.filter { it.hasYellowFlag }
                else -> reviewRows
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Source Tabs: CSV | WhatsApp | Requirements
            item {
                val tabs = listOf(
                    "CSV",
                    "WhatsApp",
                    "Requirements (${importedRequirements.size})"
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    tabs.forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            shape = SegmentedButtonDefaults.itemShape(idx, tabs.size),
                            modifier = Modifier.testTag("admin_import_tab_$idx")
                        ) {
                            Text(label, maxLines = 1)
                        }
                    }
                }
            }

            // 2. Progress / Errors / Final Summary Banner
            if (status.isProcessing || status.statusLabel.isNotBlank() || !status.errorMessage.isNullOrBlank()) {
                item {
                    Card(
                        border = BorderStroke(
                            1.dp,
                            if (!status.errorMessage.isNullOrBlank()) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        colors = CardDefaults.cardColors(
                            containerColor = if (!status.errorMessage.isNullOrBlank()) {
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (status.statusLabel.isNotBlank()) {
                                Text(status.statusLabel, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            }
                            if (status.isProcessing) {
                                if (status.total > 0) {
                                    LinearProgressIndicator(
                                        progress = { status.processed.toFloat() / status.total.coerceAtLeast(1) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else {
                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                }
                            }
                            if (!status.errorMessage.isNullOrBlank()) {
                                Text(
                                    text = status.errorMessage!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            if (summary != null) {
                val sum = summary!!
                item {
                    Card(
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("admin_import_summary_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Import Summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Added: ${sum.added}  •  Updated: ${sum.updated}  •  Skipped: ${sum.skipped}  •  Failed: ${sum.failed}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (sum.failures.isNotEmpty()) {
                                Text("Failure reasons:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                                sum.failures.forEach { fail ->
                                    Text(
                                        text = "• ${fail.rowLabel}: ${fail.reason}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Active Tab Input Section
            when (selectedTab) {
                0 -> {
                    item {
                        Card(
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("CSV Spreadsheet Import", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Columns: ${AdminImportEngine.TEMPLATE_HEADER}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { templateCreateLauncher.launch("propsetu_listings_template.csv") },
                                        enabled = !status.isProcessing,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("admin_csv_download_template_btn")
                                    ) {
                                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Template", maxLines = 1)
                                    }
                                    Button(
                                        onClick = {
                                            csvOpenLauncher.launch(
                                                arrayOf("text/csv", "text/comma-separated-values", "application/csv", "text/plain", "*/*")
                                            )
                                        },
                                        enabled = !status.isProcessing,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("admin_csv_upload_btn")
                                    ) {
                                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Upload .csv", maxLines = 1)
                                    }
                                }
                                OutlinedTextField(
                                    value = pastedCsvText,
                                    onValueChange = { pastedCsvText = it },
                                    label = { Text("Or paste CSV text") },
                                    placeholder = { Text("Paste CSV header + rows here…") },
                                    minLines = 3,
                                    maxLines = 5,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_csv_paste_input")
                                )
                                Button(
                                    onClick = {
                                        reviewFilter = 0
                                        viewModel.loadAdminCsvText(pastedCsvText, "pasted.csv")
                                    },
                                    enabled = !status.isProcessing && pastedCsvText.isNotBlank(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("admin_csv_parse_pasted_btn")
                                ) {
                                    Text("Parse pasted CSV", maxLines = 1)
                                }
                            }
                        }
                    }

                    val doc = csvDoc
                    if (doc != null && doc.needsManualMapping) {
                        item {
                            CsvColumnMappingCard(
                                doc = doc,
                                onApplyMapping = viewModel::applyAdminCsvColumnMapping
                            )
                        }
                    }
                }

                1 -> {
                    item {
                        Card(
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("WhatsApp Chat Extraction", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Automatically skips system notices, greetings, and <Media omitted>. Multi-flat messages split 1 row per flat; seeker messages route to Requirements.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = pastedWhatsAppText,
                                    onValueChange = { pastedWhatsAppText = it },
                                    label = { Text("Paste WhatsApp chat messages") },
                                    placeholder = { Text("Paste exported chat lines or individual messages here…") },
                                    minLines = 4,
                                    maxLines = 8,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_wa_paste_input")
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            whatsAppFilesLauncher.launch(
                                                arrayOf("text/plain", "application/zip", "application/x-zip-compressed", "*/*")
                                            )
                                        },
                                        enabled = !status.isProcessing,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("admin_wa_upload_files_btn")
                                    ) {
                                        Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            if (pickedWhatsAppUris.isEmpty()) ".txt / .zip"
                                            else "${pickedWhatsAppUris.size} file(s)",
                                            maxLines = 1
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            viewModel.processAdminWhatsAppImport(
                                                context = context,
                                                pastedText = pastedWhatsAppText,
                                                uris = pickedWhatsAppUris
                                            )
                                        },
                                        enabled = !status.isProcessing && (pastedWhatsAppText.isNotBlank() || pickedWhatsAppUris.isNotEmpty()),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("admin_wa_extract_btn")
                                    ) {
                                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Extract AI", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (importedRequirements.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No tenant/flatmate requirements extracted yet",
                                description = "Messages where a sender is looking for a flat or room/flatmate will be routed here automatically."
                            )
                        }
                    } else {
                        items(importedRequirements, key = { it.id }) { req ->
                            AdminImportedRequirementCard(req = req)
                        }
                    }
                }
            }

            // 4. Shared Review Screen (shown for both CSV and WhatsApp before any save)
            if (selectedTab != 2 && reviewRows.isNotEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_shared_review_header")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Shared Review (${reviewRows.size} rows)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                TextButton(
                                    onClick = { viewModel.toggleAdminImportSelectAll(!allSelected) },
                                    modifier = Modifier.testTag("admin_import_toggle_all_btn")
                                ) {
                                    Text(if (allSelected) "Deselect all" else "Select all")
                                }
                            }
                            Text(
                                text = "Ready: $readyCount  •  Red: $redCount missing required  •  Yellow: $yellowCount unsure price / duplicate",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val filterOptions = listOf(
                                    0 to "All (${reviewRows.size})",
                                    1 to "Ready ($readyCount)",
                                    2 to "Missing Fix ($redCount)",
                                    3 to "Check/Dup ($yellowCount)"
                                )
                                items(filterOptions, key = { it.first }) { (idx, label) ->
                                    FilterChip(
                                        selected = reviewFilter == idx,
                                        onClick = { reviewFilter = idx },
                                        label = { Text(label, maxLines = 1) },
                                        modifier = Modifier.testTag("admin_review_filter_$idx")
                                    )
                                }
                            }
                            Button(
                                onClick = { viewModel.importSelectedAdminReviewRows() },
                                enabled = !status.isProcessing && selectedCount > 0,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("admin_import_selected_btn")
                            ) {
                                Text("Import selected ($selectedCount) as Draft")
                            }
                        }
                    }
                }

                items(filteredReviewRows, key = { it.rowId }) { row ->
                    AdminImportReviewRowCard(
                        row = row,
                        onUpdate = viewModel::updateAdminImportReviewRow,
                        onRemove = {
                            viewModel.removeAdminImportReviewRow(row.rowId)
                        }
                    )
                }
            }
        }
    }
}
