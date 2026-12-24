package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Drafts
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Publish
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AuthorizationStatus
import com.example.data.model.BhkType
import com.example.data.model.FurnishingStatus
import com.example.data.model.HistoricalDataStatus
import com.example.data.model.ImportBatchEntity
import com.example.data.model.ImportMessageClass
import com.example.data.model.ImportParserAndValidator
import com.example.data.model.ImportRecordStatus
import com.example.data.model.ImportSourceType
import com.example.data.model.IndiaFormatting
import com.example.data.model.ParsedImportInput
import com.example.data.model.PropertyCategory
import com.example.data.model.PropertyImportRecordEntity
import com.example.data.model.UserProfileEntity
import com.example.data.model.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InfoNoticeBanner
import com.example.ui.components.StatusPill
import com.example.ui.state.ImportProgressState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale

private enum class ImportInputMode(val label: String) {
    WHATSAPP_ARCHIVE("WhatsApp .zip / .txt"),
    PASTE_TEXT("Paste Ad(s)"),
    SPREADSHEET("CSV / Excel"),
    IMAGES("Brochures / Photos")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PropertyImportScreen(
    activeUser: UserProfileEntity?,
    isVerifiedAdmin: Boolean = false,
    batches: List<ImportBatchEntity>,
    records: List<PropertyImportRecordEntity>,
    progress: ImportProgressState,
    onBack: () -> Unit,
    onImportWhatsAppArchive: (Context, Uri, String) -> Unit,
    onImportPastedText: (String, String, String) -> Unit,
    onImportSpreadsheetRows: (List<ParsedImportInput>, ImportSourceType, String) -> Unit,
    onImportImages: (List<Triple<String, String, Bitmap>>, String) -> Unit,
    onReExtractWithAi: (PropertyImportRecordEntity) -> Unit,
    onSelectBatch: (String?) -> Unit,
    onClearError: () -> Unit,
    onUpdateRecord: (PropertyImportRecordEntity) -> Unit,
    onSavePrivateDraft: (PropertyImportRecordEntity) -> Unit,
    onPublishRecord: (PropertyImportRecordEntity) -> Unit,
    onReconfirmHistoricalAndPublish: (PropertyImportRecordEntity, String) -> Unit,
    onDiscardRecord: (PropertyImportRecordEntity, ImportRecordStatus, String) -> Unit,
    onOpenLinkedProperty: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeSectionTab by remember { mutableIntStateOf(0) } // 0 = Import & Review, 1 = Batch History
    var inputMode by remember { mutableStateOf(ImportInputMode.WHATSAPP_ARCHIVE) }
    var pastedText by remember { mutableStateOf("") }
    var sourceLabelInput by remember { mutableStateOf("") }
    var sourceGroupName by remember { mutableStateOf("") }
    var fileReadError by remember { mutableStateOf<String?>(null) }

    var statusFilter by remember { mutableStateOf<ImportRecordStatus?>(null) }
    var classFilter by remember { mutableStateOf<ImportMessageClass?>(null) }
    var historicalOnlyFilter by remember { mutableStateOf(false) }

    var editingRecord by remember { mutableStateOf<PropertyImportRecordEntity?>(null) }
    var reconfirmingRecord by remember { mutableStateOf<PropertyImportRecordEntity?>(null) }

    val whatsappArchiveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        fileReadError = null
        onImportWhatsAppArchive(context, uri, sourceGroupName.trim())
    }

    val spreadsheetLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        fileReadError = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val fileName = resolveDisplayName(context, uri, "properties_import.csv")
                    val lower = fileName.lowercase(Locale.ROOT)
                    if (lower.endsWith(".xlsx")) {
                        val rows = context.contentResolver.openInputStream(uri)?.use { stream ->
                            ImportParserAndValidator.parseXlsxStream(stream, fileName)
                        }.orEmpty()
                        Triple(fileName, ImportSourceType.EXCEL_SPREADSHEET, rows)
                    } else if (lower.endsWith(".xls")) {
                        throw IllegalArgumentException("Legacy binary .xls is unsupported. Please save as .xlsx or .csv.")
                    } else {
                        val csvText = context.contentResolver.openInputStream(uri)?.use { stream ->
                            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
                        }.orEmpty()
                        val rows = ImportParserAndValidator.parseCsvText(csvText, fileName)
                        Triple(fileName, ImportSourceType.CSV_SPREADSHEET, rows)
                    }
                }
            }
            result.onSuccess { (fileName, sourceType, rows) ->
                if (rows.isEmpty()) {
                    fileReadError = "No valid rows found in '$fileName'. Ensure header row and data rows exist."
                } else {
                    onImportSpreadsheetRows(rows, sourceType, fileName)
                }
            }.onFailure { err ->
                fileReadError = err.localizedMessage ?: "Failed to parse spreadsheet."
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        fileReadError = null
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                uris.mapIndexedNotNull { idx, uri ->
                    runCatching {
                        val name = resolveDisplayName(context, uri, "Brochure_${idx + 1}.jpg")
                        val bitmap = decodeSampledBitmap(context, uri, maxDimension = 1280)
                        if (bitmap != null) Triple(name, uri.toString(), bitmap) else null
                    }.getOrNull()
                }
            }
            if (loaded.isEmpty()) {
                fileReadError = "Could not decode selected images."
            } else {
                onImportImages(loaded, "${loaded.size} Permitted Brochure/Photo(s)")
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.import_assistant_title)) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("import_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        // Strict Admin-Only Guard backed by Firestore /admins/{uid}
        if (activeUser == null || !isVerifiedAdmin) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp)
            ) {
                EmptyStateCard(
                    title = "Platform Admin-Only Feature",
                    description = "Bulk WhatsApp chat exports (.zip / .txt), spreadsheet imports, and archival extraction are strictly restricted to verified Platform Admins (/admins/{uid}).",
                    actionLabel = "Go Back",
                    onAction = onBack
                )
            }
            return@Scaffold
        }

        val visibleRecords = remember(records, progress.activeBatchId, statusFilter, classFilter, historicalOnlyFilter) {
            records.filter { rec ->
                val batchOk = progress.activeBatchId == null || rec.batchId == progress.activeBatchId
                val statusOk = statusFilter == null || rec.status == statusFilter
                val classOk = classFilter == null || rec.messageClass == classFilter
                val histOk = !historicalOnlyFilter || rec.historicalStatus == HistoricalDataStatus.HISTORICAL
                batchOk && statusOk && classOk && histOk
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = activeSectionTab == 0,
                    onClick = { activeSectionTab = 0 },
                    label = { Text("Import & Review (${visibleRecords.size})") },
                    leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("import_tab_review")
                )
                FilterChip(
                    selected = activeSectionTab == 1,
                    onClick = { activeSectionTab = 1 },
                    label = { Text("Batch Audit (${batches.size})") },
                    leadingIcon = { Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("import_tab_batches")
                )
            }

            if (activeSectionTab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            InfoNoticeBanner(stringResource(R.string.import_compliance_notice))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "1. Upload .zip / Paste",
                                    "2. 7-Class AI Extract",
                                    "3. Historical Gate",
                                    "4. Consent & Publish"
                                ).forEach { stepLabel ->
                                    StatusPill(
                                        text = stepLabel,
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }

                    // Input Source Card
                    item {
                        Card(
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text("Admin Data Import Source", style = MaterialTheme.typography.titleMedium)

                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(ImportInputMode.entries) { mode ->
                                        FilterChip(
                                            selected = inputMode == mode,
                                            onClick = { inputMode = mode },
                                            label = { Text(mode.label) },
                                            modifier = Modifier.testTag("import_mode_${mode.name}")
                                        )
                                    }
                                }

                                when (inputMode) {
                                    ImportInputMode.WHATSAPP_ARCHIVE -> {
                                        Text(
                                            "Upload a WhatsApp group export (.zip with chat + photos or .txt). Messages older than 30 days are automatically tagged as Historical Archive and stay hidden from public feeds until availability is re-confirmed.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        OutlinedTextField(
                                            value = sourceGroupName,
                                            onValueChange = { sourceGroupName = it },
                                            label = { Text("Source Group Name (optional override)") },
                                            placeholder = { Text("e.g. Bengaluru Flats Direct Sept 2024") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth().testTag("import_source_group_input")
                                        )
                                        Button(
                                            onClick = {
                                                whatsappArchiveLauncher.launch(
                                                    arrayOf(
                                                        "application/zip",
                                                        "application/x-zip-compressed",
                                                        "text/plain",
                                                        "*/*"
                                                    )
                                                )
                                            },
                                            enabled = !progress.isProcessing,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("import_whatsapp_btn")
                                        ) {
                                            Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Select WhatsApp .zip or .txt Export")
                                        }
                                    }

                                    ImportInputMode.PASTE_TEXT -> {
                                        OutlinedTextField(
                                            value = sourceGroupName,
                                            onValueChange = { sourceGroupName = it },
                                            label = { Text("Source Group / Sender Name") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = sourceLabelInput,
                                            onValueChange = { sourceLabelInput = it },
                                            label = { Text("Batch Label (e.g. Indiranagar Owner Broadcast)") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = pastedText,
                                            onValueChange = { pastedText = it },
                                            label = { Text("Paste Property / Flatmate / PG Ad(s)") },
                                            placeholder = {
                                                Text("English, हिन्दी, or Hinglish supported (separate multiple ads with ---). Phone numbers are auto-redacted until explicit consent.")
                                            },
                                            minLines = 4,
                                            maxLines = 8,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("import_paste_input")
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    onImportPastedText(
                                                        pastedText,
                                                        sourceLabelInput.ifBlank { "Copied WhatsApp Ad" },
                                                        sourceGroupName.ifBlank { "WhatsApp Group" }
                                                    )
                                                },
                                                enabled = !progress.isProcessing && pastedText.isNotBlank(),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("import_extract_text_btn")
                                            ) {
                                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Classify & Extract")
                                            }
                                            if (pastedText.isNotBlank()) {
                                                OutlinedButton(onClick = { pastedText = "" }) {
                                                    Text("Clear")
                                                }
                                            }
                                        }
                                    }

                                    ImportInputMode.SPREADSHEET -> {
                                        Text(
                                            "Upload a .csv or .xlsx inventory sheet (up to 30 rows per batch). Recommended columns: Title, Category, City, Locality, Carpet Area, Monthly Rent, Deposit, Brokerage, Availability.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Button(
                                            onClick = {
                                                spreadsheetLauncher.launch(
                                                    arrayOf(
                                                        "text/csv",
                                                        "text/comma-separated-values",
                                                        "application/csv",
                                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                                                    )
                                                )
                                            },
                                            enabled = !progress.isProcessing,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("import_spreadsheet_btn")
                                        ) {
                                            Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Select CSV or Excel (.xlsx)")
                                        }
                                    }

                                    ImportInputMode.IMAGES -> {
                                        Text(
                                            "Select up to 5 authorized brochures or signboard photos. AI reads visible text only — photos never prove ownership or live availability.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Button(
                                            onClick = {
                                                photoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            enabled = !progress.isProcessing,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("import_images_btn")
                                        ) {
                                            Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Select Permitted Photos / Brochures")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Progress & Error Banners
                    if (progress.isProcessing || progress.total > 0) {
                        item {
                            Card(
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f))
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
                                            progress.statusLabel.ifBlank { "Processing import…" },
                                            style = MaterialTheme.typography.labelLarge,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            "${progress.processed}/${progress.total}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    val fraction = if (progress.total > 0) progress.processed.toFloat() / progress.total.toFloat() else 0f
                                    if (progress.isProcessing && progress.processed == 0) {
                                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    } else {
                                        LinearProgressIndicator(
                                            progress = { fraction.coerceIn(0f, 1f) },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val activeError = fileReadError ?: progress.errorMessage
                    if (!activeError.isNullOrBlank()) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            Icons.Outlined.WarningAmber,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            activeError,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            fileReadError = null
                                            onClearError()
                                        }
                                    ) {
                                        Icon(Icons.Outlined.Close, contentDescription = "Dismiss error")
                                    }
                                }
                            }
                        }
                    }

                    // Review Filter Bars (Status + 7 Message Classes + Historical)
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (progress.activeBatchId != null) "Batch Records (${visibleRecords.size})" else "Classified Queue (${visibleRecords.size})",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                if (progress.activeBatchId != null) {
                                    TextButton(onClick = { onSelectBatch(null) }) {
                                        Text("All Batches")
                                    }
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = statusFilter == null && !historicalOnlyFilter,
                                        onClick = {
                                            statusFilter = null
                                            historicalOnlyFilter = false
                                        },
                                        label = { Text("All") }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = historicalOnlyFilter,
                                        onClick = { historicalOnlyFilter = !historicalOnlyFilter },
                                        label = { Text("Historical Archive") },
                                        modifier = Modifier.testTag("import_filter_historical")
                                    )
                                }
                                items(ImportRecordStatus.entries) { st ->
                                    FilterChip(
                                        selected = statusFilter == st,
                                        onClick = { statusFilter = if (statusFilter == st) null else st },
                                        label = { Text(st.label) }
                                    )
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = classFilter == null,
                                        onClick = { classFilter = null },
                                        label = { Text("All 7 Classes") }
                                    )
                                }
                                items(ImportMessageClass.entries) { mc ->
                                    FilterChip(
                                        selected = classFilter == mc,
                                        onClick = { classFilter = if (classFilter == mc) null else mc },
                                        label = { Text(mc.shortLabel) },
                                        modifier = Modifier.testTag("import_class_${mc.name}")
                                    )
                                }
                            }
                        }
                    }

                    if (visibleRecords.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No matching import records",
                                description = "Upload a WhatsApp .zip/.txt chat export, paste advertisements, or adjust class/status filters above.",
                                icon = Icons.Outlined.ContentPaste
                            )
                        }
                    } else {
                        items(visibleRecords, key = { it.id }) { rec ->
                            ImportRecordReviewCard(
                                record = rec,
                                currentUserId = activeUser.id,
                                isProcessing = progress.isProcessing,
                                onEdit = { editingRecord = rec },
                                onReExtract = { onReExtractWithAi(rec) },
                                onToggleConsent = { auth, contactPhoto, facts ->
                                    onUpdateRecord(
                                        rec.copy(
                                            authorizationConfirmed = auth,
                                            contactPhotoConsentConfirmed = contactPhoto,
                                            brokerFactsConfirmed = facts
                                        )
                                    )
                                },
                                onSavePrivateDraft = { onSavePrivateDraft(rec) },
                                onPublish = { onPublishRecord(rec) },
                                onRequestReconfirmHistorical = { reconfirmingRecord = rec },
                                onDiscard = {
                                    onDiscardRecord(rec, ImportRecordStatus.REJECTED, "Discarded by Admin reviewer")
                                },
                                onOpenLinkedProperty = onOpenLinkedProperty
                            )
                        }
                    }
                }
            } else {
                // TAB 1: Batch Audit History
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (batches.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No import batches recorded",
                                description = "Every WhatsApp .zip/.txt export, pasted ad, spreadsheet, and brochure creates an audit batch with traceability.",
                                icon = Icons.Outlined.History
                            )
                        }
                    } else {
                        items(batches, key = { it.id }) { batch ->
                            Card(
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            batch.sourceLabel,
                                            style = MaterialTheme.typography.titleSmall,
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatusPill(
                                            text = batch.sourceType.label,
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                    if (batch.sourceGroupName.isNotBlank()) {
                                        Text(
                                            "Group: ${batch.sourceGroupName} • ${batch.batchKind}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        "Submitted by: ${batch.submittedByName} • ${IndiaFormatting.formatIstDateTime(batch.createdAt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "Processed: ${batch.processedItems}/${batch.totalItems} • Published: ${batch.approvedCount} • Status: ${batch.status}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (batch.auditNote.isNotBlank()) {
                                        Text(batch.auditNote, style = MaterialTheme.typography.bodySmall)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            onSelectBatch(batch.id)
                                            activeSectionTab = 0
                                        }
                                    ) {
                                        Text("Open Records in This Batch")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingRecord?.let { rec ->
        EditImportRecordDialog(
            record = rec,
            onDismiss = { editingRecord = null },
            onSave = { updated ->
                onUpdateRecord(updated)
                editingRecord = null
            }
        )
    }

    reconfirmingRecord?.let { rec ->
        var note by remember(rec.id) {
            mutableStateOf("Called owner/broker on verified record and confirmed unit is still available with current rent.")
        }
        AlertDialog(
            onDismissRequest = { reconfirmingRecord = null },
            title = { Text("Re-confirm Historical Data") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "This record came from ${rec.sourceGroupName.ifBlank { "archived group" }} (${rec.originalMessageDate.ifBlank { "older than 30 days" }}). Confirm fresh availability before publishing live:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Owner / Broker Confirmation Note *") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = note.isNotBlank(),
                    onClick = {
                        onReconfirmHistoricalAndPublish(rec, note.trim())
                        reconfirmingRecord = null
                    }
                ) { Text("Confirm Live & Publish") }
            },
            dismissButton = {
                TextButton(onClick = { reconfirmingRecord = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImportRecordReviewCard(
    record: PropertyImportRecordEntity,
    currentUserId: String,
    isProcessing: Boolean,
    onEdit: () -> Unit,
    onReExtract: () -> Unit,
    onToggleConsent: (Boolean, Boolean, Boolean) -> Unit,
    onSavePrivateDraft: () -> Unit,
    onPublish: () -> Unit,
    onRequestReconfirmHistorical: () -> Unit,
    onDiscard: () -> Unit,
    onOpenLinkedProperty: (String) -> Unit
) {
    var showRawAudit by remember { mutableStateOf(false) }

    val statusColors = when (record.status) {
        ImportRecordStatus.PUBLISHED -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        ImportRecordStatus.PRIVATE_DRAFT -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        ImportRecordStatus.REJECTED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        ImportRecordStatus.EXTRACTED -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    }

    val isHistorical = record.historicalStatus == HistoricalDataStatus.HISTORICAL
    val missingList = remember(record.missingFieldsCsv) {
        record.missingFieldsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    }
    val warningList = remember(record.validationWarningsCsv) {
        record.validationWarningsCsv.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
    }

    val allConsentsChecked = record.authorizationConfirmed &&
        record.contactPhotoConsentConfirmed &&
        record.brokerFactsConfirmed
    val hasCoreFields = record.title.trim().length >= 5 &&
        record.city.isNotBlank() &&
        record.locality.isNotBlank() &&
        record.monthlyRentInr > 0L

    Card(
        border = BorderStroke(
            width = 1.dp,
            color = if (record.potentialDuplicateScore >= 60 || isHistorical) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        record.title.ifBlank { "Untitled ${record.category.shortLabel} Draft" },
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        "${record.category.label} • ${record.locality.ifBlank { "Locality missing" }}, ${record.city.ifBlank { "City missing" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Group: ${record.sourceGroupName.ifBlank { record.sourceReference }} • ${record.originalMessageDate.ifBlank { record.sourceReference }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                StatusPill(
                    text = record.status.label,
                    containerColor = statusColors.first,
                    contentColor = statusColors.second
                )
            }

            // Classification, Confidence, Historical Archive & BHK Pills
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusPill(
                    text = record.messageClass.shortLabel,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                StatusPill(
                    text = "${record.extractionConfidence}% AI confidence",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
                StatusPill(
                    text = record.historicalStatus.label,
                    containerColor = if (isHistorical) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = if (isHistorical) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
                )
                if (record.bhkType != BhkType.NOT_APPLICABLE) {
                    StatusPill(
                        text = record.bhkType.shortLabel,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            if (isHistorical) {
                InfoNoticeBanner("Historical Archive (>30 days / old chat date): Blocked from public feeds until owner/broker explicitly confirms it is still vacant.")
            }

            // Key Extracted Figures
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(Modifier.padding(10.dp)) {
                        Text("Monthly Rent", style = MaterialTheme.typography.labelSmall)
                        Text(
                            if (record.monthlyRentInr > 0L) IndiaFormatting.formatInrCompact(record.monthlyRentInr) else "Missing",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(Modifier.padding(10.dp)) {
                        Text("Area / Sharing", style = MaterialTheme.typography.labelSmall)
                        Text(
                            if (record.carpetAreaSqFt > 0) "${record.carpetAreaSqFt} sq.ft." else record.roomSharingType.label,
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(Modifier.padding(10.dp)) {
                        Text("Deposit", style = MaterialTheme.typography.labelSmall)
                        Text(
                            if (record.securityDepositInr > 0L) IndiaFormatting.formatInrCompact(record.securityDepositInr) else "Missing",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
            }

            Text(
                "Furnishing: ${record.furnishingStatus.label} • Brokerage: ${record.brokerageTerms.ifBlank { "—" }} • AC: ${if (record.hasAc) "Yes" else "No"} • Kitchen: ${if (record.hasKitchen) "Yes" else "No"}",
                style = MaterialTheme.typography.bodySmall
            )
            if (record.amenitiesCsv.isNotBlank()) {
                Text("Amenities: ${record.amenitiesCsv}", style = MaterialTheme.typography.bodySmall)
            }
            if (record.extractedContactHint.isNotBlank()) {
                Text(
                    "Redacted Sender / Contact Hint: ${record.extractedContactHint}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // WhatsApp Media Privacy Quarantine Check
            if (record.whatsappMediaAttachedCsv.isNotBlank()) {
                val photoCount = record.whatsappMediaAttachedCsv.split(",").count { it.isNotBlank() }
                Surface(
                    color = if (record.contactPhotoConsentConfirmed) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (record.contactPhotoConsentConfirmed) {
                                "$photoCount WhatsApp image(s) unlocked with explicit photo consent."
                            } else {
                                "$photoCount chat image(s) quarantined (private) until contact & photo consent is confirmed."
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            if (missingList.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Missing Fields (${missingList.size}):",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        missingList.forEach { field ->
                            StatusPill(
                                text = field,
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            if (warningList.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.WarningAmber, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Validation Checks", style = MaterialTheme.typography.labelMedium)
                        }
                        warningList.forEach { w ->
                            Text("• $w", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            if (record.potentialDuplicateScore >= 60 && record.potentialDuplicatePropertyId.isNotBlank()) {
                val crossBroker = record.potentialDuplicateOwnerId.isNotBlank() &&
                    record.potentialDuplicateOwnerId != currentUserId
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            if (crossBroker) {
                                "Potential Duplicate (${record.potentialDuplicateScore}% match) — Cross-Broker Listings Never Auto-Merged"
                            } else {
                                "Potential Duplicate (${record.potentialDuplicateScore}% match)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            "Matched: ${record.potentialDuplicateTitle} — ${record.duplicateMatchReason}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = { showRawAudit = !showRawAudit },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (showRawAudit) "Hide Raw Chat Ad & Audit Trail" else "View Raw Chat Ad & Audit Trail")
            }

            if (showRawAudit) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Preserved Original Message", style = MaterialTheme.typography.labelMedium)
                        Text(record.rawAdvertisementText, style = MaterialTheme.typography.bodySmall)
                        if (record.auditHistory.isNotBlank()) {
                            HorizontalDivider()
                            Text("Audit Trail", style = MaterialTheme.typography.labelMedium)
                            Text(record.auditHistory, style = MaterialTheme.typography.bodySmall)
                        }
                        if (record.adminReviewNotes.isNotBlank()) {
                            HorizontalDivider()
                            Text("Review Note: ${record.adminReviewNotes}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            if (record.status != ImportRecordStatus.PUBLISHED && record.status != ImportRecordStatus.REJECTED) {
                HorizontalDivider()
                Text("Permission & Availability Confirmation (Required)", style = MaterialTheme.typography.labelLarge)

                ConsentCheckboxRow(
                    checked = record.authorizationConfirmed,
                    label = "Verified owner/broker authorization or flatmate permission (${record.authorizationStatus.label}).",
                    onCheckedChange = { checked ->
                        onToggleConsent(checked, record.contactPhotoConsentConfirmed, record.brokerFactsConfirmed)
                    },
                    testTag = "consent_auth_${record.id}"
                )
                ConsentCheckboxRow(
                    checked = record.contactPhotoConsentConfirmed,
                    label = "Consent granted to publish contact handle and any attached WhatsApp media.",
                    onCheckedChange = { checked ->
                        onToggleConsent(record.authorizationConfirmed, checked, record.brokerFactsConfirmed)
                    },
                    testTag = "consent_contact_${record.id}"
                )
                ConsentCheckboxRow(
                    checked = record.brokerFactsConfirmed,
                    label = "Verified rent, deposit, BHK/room type, and current availability.",
                    onCheckedChange = { checked ->
                        onToggleConsent(record.authorizationConfirmed, record.contactPhotoConsentConfirmed, checked)
                    },
                    testTag = "consent_facts_${record.id}"
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (record.status != ImportRecordStatus.PUBLISHED && record.status != ImportRecordStatus.REJECTED) {
                    OutlinedButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_import_${record.id}")
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Edit")
                    }
                    OutlinedButton(
                        onClick = onReExtract,
                        enabled = !isProcessing,
                        modifier = Modifier.testTag("reextract_import_${record.id}")
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("AI Re-Extract")
                    }
                    OutlinedButton(
                        onClick = onSavePrivateDraft,
                        modifier = Modifier.testTag("draft_import_${record.id}")
                    ) {
                        Icon(Icons.Outlined.Drafts, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Private Draft")
                    }
                    if (isHistorical) {
                        Button(
                            onClick = onRequestReconfirmHistorical,
                            enabled = allConsentsChecked && hasCoreFields,
                            modifier = Modifier.testTag("reconfirm_publish_${record.id}")
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Re-confirm Live & Publish")
                        }
                    } else {
                        Button(
                            onClick = onPublish,
                            enabled = allConsentsChecked && hasCoreFields,
                            modifier = Modifier.testTag("publish_import_${record.id}")
                        ) {
                            Icon(Icons.Outlined.Publish, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (record.messageClass == ImportMessageClass.FLATMATE_WANTED) "Publish to Flatmates" else "Publish Home")
                        }
                    }
                    TextButton(onClick = onDiscard) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Discard")
                    }
                } else if (record.linkedPropertyId.isNotBlank() && record.messageClass != ImportMessageClass.FLATMATE_WANTED) {
                    Button(onClick = { onOpenLinkedProperty(record.linkedPropertyId) }) {
                        Icon(Icons.Outlined.CheckCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Open Live Listing")
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsentCheckboxRow(
    checked: Boolean,
    label: String,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditImportRecordDialog(
    record: PropertyImportRecordEntity,
    onDismiss: () -> Unit,
    onSave: (PropertyImportRecordEntity) -> Unit
) {
    var title by remember { mutableStateOf(record.title) }
    var category by remember { mutableStateOf(record.category) }
    var bhkType by remember { mutableStateOf(record.bhkType) }
    var messageClass by remember { mutableStateOf(record.messageClass) }
    var city by remember { mutableStateOf(record.city) }
    var locality by remember { mutableStateOf(record.locality) }
    var address by remember { mutableStateOf(record.address) }
    var pinCode by remember { mutableStateOf(record.pinCode) }
    var carpetAreaText by remember { mutableStateOf(record.carpetAreaSqFt.takeIf { it > 0 }?.toString() ?: "") }
    var rentText by remember { mutableStateOf(record.monthlyRentInr.takeIf { it > 0L }?.toString() ?: "") }
    var depositText by remember { mutableStateOf(record.securityDepositInr.takeIf { it > 0L }?.toString() ?: "") }
    var floorLabel by remember { mutableStateOf(record.floorLabel) }
    var furnishing by remember { mutableStateOf(record.furnishingStatus) }
    var amenities by remember { mutableStateOf(record.amenitiesCsv) }
    var brokerageTerms by remember { mutableStateOf(record.brokerageTerms) }
    var availabilityDate by remember { mutableStateOf(record.availabilityDate) }
    var authStatus by remember { mutableStateOf(record.authorizationStatus) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Review & Complete Record") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Listing Title *") }, modifier = Modifier.fillMaxWidth())
                Text("Classification (7 Classes)", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ImportMessageClass.entries.forEach { mc ->
                        FilterChip(
                            selected = messageClass == mc,
                            onClick = { messageClass = mc },
                            label = { Text(mc.shortLabel) }
                        )
                    }
                }
                Text("Property Category", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PropertyCategory.entries.filter { it.isResidential }.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.shortLabel) }
                        )
                    }
                }
                Text("BHK Configuration", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BhkType.entries.forEach { bhk ->
                        FilterChip(
                            selected = bhkType == bhk,
                            onClick = { bhkType = bhk },
                            label = { Text(bhk.shortLabel) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City *") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = locality, onValueChange = { locality = it }, label = { Text("Locality *") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address / Society") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pinCode,
                        onValueChange = { pinCode = it.filter(Char::isDigit).take(6) },
                        label = { Text("6-digit PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(value = floorLabel, onValueChange = { floorLabel = it }, label = { Text("Floor") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rentText,
                        onValueChange = { rentText = it.filter(Char::isDigit) },
                        label = { Text("Monthly Rent (₹) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = depositText,
                        onValueChange = { depositText = it.filter(Char::isDigit) },
                        label = { Text("Deposit (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = carpetAreaText,
                    onValueChange = { carpetAreaText = it.filter(Char::isDigit) },
                    label = { Text("Carpet Area (sq.ft.)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Furnishing", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FurnishingStatus.entries.forEach { f ->
                        FilterChip(selected = furnishing == f, onClick = { furnishing = f }, label = { Text(f.label) })
                    }
                }
                OutlinedTextField(value = amenities, onValueChange = { amenities = it }, label = { Text("Amenities (comma separated)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = brokerageTerms, onValueChange = { brokerageTerms = it }, label = { Text("Brokerage Terms") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = availabilityDate, onValueChange = { availabilityDate = it }, label = { Text("Availability Date") }, modifier = Modifier.fillMaxWidth())
                Text("Authorization Status", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AuthorizationStatus.entries.forEach { auth ->
                        FilterChip(selected = authStatus == auth, onClick = { authStatus = auth }, label = { Text(auth.label) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        record.copy(
                            title = title.trim(),
                            category = category,
                            bhkType = bhkType,
                            messageClass = messageClass,
                            city = city.trim(),
                            locality = locality.trim(),
                            address = address.trim(),
                            pinCode = pinCode.trim(),
                            carpetAreaSqFt = carpetAreaText.toIntOrNull() ?: 0,
                            monthlyRentInr = rentText.toLongOrNull() ?: 0L,
                            securityDepositInr = depositText.toLongOrNull() ?: 0L,
                            floorLabel = floorLabel.trim(),
                            furnishingStatus = furnishing,
                            amenitiesCsv = amenities.trim(),
                            brokerageTerms = brokerageTerms.trim(),
                            availabilityDate = availabilityDate.trim(),
                            authorizationStatus = authStatus
                        )
                    )
                }
            ) {
                Text("Save & Re-validate")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun resolveDisplayName(context: Context, uri: Uri, fallback: String): String {
    val cursor = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
    }.getOrNull()
    cursor?.use {
        if (it.moveToFirst()) {
            val idx = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) {
                val name = it.getString(idx)
                if (!name.isNullOrBlank()) return name
            }
        }
    }
    return fallback
}

private fun decodeSampledBitmap(context: Context, uri: Uri, maxDimension: Int): Bitmap? {
    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, boundsOpts)
    }
    var sampleSize = 1
    while (boundsOpts.outWidth / sampleSize > maxDimension * 2 ||
        boundsOpts.outHeight / sampleSize > maxDimension * 2
    ) {
        sampleSize *= 2
    }
    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    return context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, decodeOpts)
    }
}
