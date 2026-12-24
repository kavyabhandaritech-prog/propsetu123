package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.IndiaFormatting
import com.example.data.model.LeaseRecordEntity
import com.example.data.model.PropertyEntity
import com.example.data.model.UserProfileEntity
import com.example.data.remote.AiUiState
import com.example.data.remote.ExtractedLeaseTerms
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InfoNoticeBanner
import com.example.ui.components.StatusPill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID

private enum class LeaseInputMode(val label: String) {
    PASTE("Paste Clauses"),
    PDF_TXT("PDF / TXT File"),
    PHOTOS("Page Photos")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LeaseIntelligenceScreen(
    activeUser: UserProfileEntity?,
    myProperties: List<PropertyEntity>,
    leaseRecords: List<LeaseRecordEntity>,
    extractionState: AiUiState<ExtractedLeaseTerms>,
    onBack: () -> Unit,
    onExtractFromText: (rawText: String, documentName: String) -> Unit,
    onExtractFromPdfBytes: (bytes: ByteArray, documentName: String) -> Unit,
    onExtractFromImages: (bitmaps: List<Bitmap>, documentName: String) -> Unit,
    onResetExtraction: () -> Unit,
    onSaveLeaseRecord: (LeaseRecordEntity, () -> Unit) -> Unit,
    onDeleteLeaseRecord: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var inputMode by remember { mutableStateOf(LeaseInputMode.PASTE) }
    var docName by remember { mutableStateOf("") }
    var rawText by remember { mutableStateOf("") }
    var activeSourceType by remember { mutableStateOf("PASTED_TEXT") }
    var fileError by remember { mutableStateOf<String?>(null) }

    // Reviewable / editable extracted fields
    var showReviewForm by remember { mutableStateOf(false) }
    var selectedPropertyId by remember { mutableStateOf("") }
    var landlordName by remember { mutableStateOf("") }
    var tenantName by remember { mutableStateOf("") }
    var monthlyRentText by remember { mutableStateOf("") }
    var depositText by remember { mutableStateOf("") }
    var leaseStartDate by remember { mutableStateOf("") }
    var leaseEndDate by remember { mutableStateOf("") }
    var lockInPeriod by remember { mutableStateOf("") }
    var noticePeriod by remember { mutableStateOf("") }
    var escalationClause by remember { mutableStateOf("") }
    var escalationQuote by remember { mutableStateOf("") }
    var lockInQuote by remember { mutableStateOf("") }
    var noticeQuote by remember { mutableStateOf("") }
    var renewalDate by remember { mutableStateOf("") }
    var renewalQuote by remember { mutableStateOf("") }
    var maintenanceTerms by remember { mutableStateOf("") }
    var maintenanceQuote by remember { mutableStateOf("") }
    var rawExcerpt by remember { mutableStateOf("") }
    var reminderDate by remember { mutableStateOf("") }
    var reminderEnabled by remember { mutableStateOf(false) }
    var humanReviewedConfirmed by remember { mutableStateOf(false) }
    var reviewNotes by remember { mutableStateOf("") }

    LaunchedEffect(extractionState) {
        if (extractionState is AiUiState.Success) {
            val data = extractionState.data
            landlordName = data.landlordName
            tenantName = data.tenantName
            monthlyRentText = if (data.monthlyRentInr > 0L) data.monthlyRentInr.toString() else ""
            depositText = if (data.securityDepositInr > 0L) data.securityDepositInr.toString() else ""
            leaseStartDate = data.leaseStartDate
            leaseEndDate = data.leaseEndDate
            lockInPeriod = data.lockInPeriod
            noticePeriod = data.noticePeriod
            escalationClause = data.escalationClause
            escalationQuote = data.escalationQuote
            lockInQuote = data.lockInQuote
            noticeQuote = data.noticeQuote
            renewalDate = data.renewalDate
            renewalQuote = data.renewalQuote
            maintenanceTerms = data.maintenanceTerms
            maintenanceQuote = data.maintenanceQuote
            reminderDate = data.suggestedReminderDate.ifBlank { data.renewalDate }
            rawExcerpt = data.rawDocumentExcerpt.ifBlank { rawText.take(2000) }
            humanReviewedConfirmed = false
            reminderEnabled = false
            showReviewForm = true
        }
    }

    val pdfOrTxtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        fileError = null
        scope.launch {
            val fileName = uri.lastPathSegment?.substringAfterLast('/')?.take(120) ?: "Lease_Agreement"
            val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
            docName = docName.ifBlank { fileName }
            if (mime.contains("text") || fileName.endsWith(".txt", ignoreCase = true)) {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                }
                if (text.isBlank()) {
                    fileError = "Selected text document is empty."
                } else {
                    rawText = text.take(16_000)
                    activeSourceType = "TEXT_FILE"
                    onExtractFromText(rawText, docName)
                }
            } else {
                val bytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val out = ByteArrayOutputStream()
                        input.copyTo(out)
                        out.toByteArray()
                    } ?: ByteArray(0)
                }
                if (bytes.isEmpty()) {
                    fileError = "Could not read selected PDF file."
                } else if (bytes.size > 15 * 1024 * 1024) {
                    fileError = "PDF exceeds 15 MB limit. Split or paste key clauses."
                } else {
                    activeSourceType = "PDF_DOCUMENT"
                    rawText = "PDF Document uploaded: $fileName (${bytes.size / 1024} KB)"
                    onExtractFromPdfBytes(bytes, docName)
                }
            }
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        fileError = null
        scope.launch {
            val bitmaps = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    runCatching {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                        } else {
                            @Suppress("DEPRECATION")
                            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                        }
                    }.getOrNull()
                }
            }
            if (bitmaps.isEmpty()) {
                fileError = "Could not decode selected page images."
            } else {
                val label = docName.ifBlank { "Lease_${bitmaps.size}_Pages" }
                docName = label
                activeSourceType = "IMAGE_PAGES"
                rawText = "Uploaded ${bitmaps.size} lease page image(s)."
                onExtractFromImages(bitmaps, label)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Lease Intelligence") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("lease_back_btn")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                InfoNoticeBanner(
                    "Manage My Rental — AI highlights rent escalations, lock-in, notice periods, renewal dates, and maintenance clauses with document quotes. Human legal review is required before relying on extracted terms. Online rent payments are not enabled yet."
                )
            }

            item {
                val totalDepositsTracked = leaseRecords.sumOf { it.securityDepositInr }
                val totalMonthlyRentTracked = leaseRecords.sumOf { it.monthlyRentInr }
                val activeReminders = leaseRecords.count { it.reminderEnabled }
                val lifecycleItems = listOf(
                    "Move-in Inspection & Condition Photos" to (leaseRecords.isNotEmpty()),
                    "Security Deposit & Receipt Record" to (totalDepositsTracked > 0L),
                    "Rent Due / Renewal Reminders" to (activeReminders > 0),
                    "Maintenance & Repair Terms Logged" to leaseRecords.any { it.maintenanceTerms.isNotBlank() },
                    "Notice Period & Move-Out Dates" to leaseRecords.any { it.noticePeriod.isNotBlank() }
                )
                Card(
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().testTag("rental_lifecycle_summary_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Rental Lifecycle Overview", style = MaterialTheme.typography.titleMedium)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Tracked Leases", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${leaseRecords.size}", style = MaterialTheme.typography.titleMedium)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Deposits Tracked", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(IndiaFormatting.formatInrCompact(totalDepositsTracked), style = MaterialTheme.typography.titleMedium)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Monthly Rent", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(IndiaFormatting.formatInrCompact(totalMonthlyRentTracked), style = MaterialTheme.typography.titleMedium)
                            }
                        }
                        HorizontalDivider(Modifier.padding(vertical = 2.dp))
                        lifecycleItems.forEach { (label, completed) ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    imageVector = if (completed) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (completed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(label, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Text(
                            text = "Note: Deposit & rent totals come strictly from your saved lease records. Online payment collection is disabled.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Card(
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Inspect Lease / Leave & License", style = MaterialTheme.typography.titleMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LeaseInputMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = inputMode == mode,
                                    onClick = { inputMode = mode },
                                    label = { Text(mode.label) },
                                    modifier = Modifier.testTag("lease_mode_${mode.name}")
                                )
                            }
                        }
                        OutlinedTextField(
                            value = docName,
                            onValueChange = { docName = it },
                            label = { Text("Agreement Label") },
                            placeholder = { Text("e.g. Indiranagar Retail Leave & License 2025") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("lease_doc_name_input")
                        )

                        when (inputMode) {
                            LeaseInputMode.PASTE -> {
                                OutlinedTextField(
                                    value = rawText,
                                    onValueChange = { rawText = it },
                                    label = { Text("Paste Lease Text or Clauses") },
                                    placeholder = { Text("Paste agreement clauses mentioning rent, escalation %, lock-in period, notice period, renewal date, and CAM obligations...") },
                                    minLines = 5,
                                    modifier = Modifier.fillMaxWidth().testTag("lease_paste_input")
                                )
                                Button(
                                    onClick = {
                                        activeSourceType = "PASTED_TEXT"
                                        onExtractFromText(rawText, docName.ifBlank { "Pasted Commercial Lease" })
                                    },
                                    enabled = rawText.isNotBlank() && extractionState !is AiUiState.Loading,
                                    modifier = Modifier.fillMaxWidth().testTag("lease_extract_text_btn")
                                ) {
                                    if (extractionState is AiUiState.Loading) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Extracting Clauses…")
                                    } else {
                                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Extract Terms & Clause Quotes")
                                    }
                                }
                            }
                            LeaseInputMode.PDF_TXT -> {
                                OutlinedButton(
                                    onClick = { pdfOrTxtLauncher.launch(arrayOf("application/pdf", "text/plain")) },
                                    enabled = extractionState !is AiUiState.Loading,
                                    modifier = Modifier.fillMaxWidth().testTag("lease_pick_pdf_btn")
                                ) {
                                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (extractionState is AiUiState.Loading) "Inspecting Document…" else "Choose PDF or TXT Agreement")
                                }
                            }
                            LeaseInputMode.PHOTOS -> {
                                OutlinedButton(
                                    onClick = {
                                        imagePickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    enabled = extractionState !is AiUiState.Loading,
                                    modifier = Modifier.fillMaxWidth().testTag("lease_pick_photos_btn")
                                ) {
                                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (extractionState is AiUiState.Loading) "Reading Lease Pages…" else "Select Up to 5 Agreement Photos")
                                }
                            }
                        }

                        if (fileError != null) {
                            Text(fileError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        if (extractionState is AiUiState.Error) {
                            Text(extractionState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            if (showReviewForm) {
                item {
                    Card(
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Review Extracted Lease Terms", style = MaterialTheme.typography.titleMedium)
                                StatusPill(
                                    text = if (humanReviewedConfirmed) "Human Reviewed" else "Needs Review",
                                    containerColor = if (humanReviewedConfirmed) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = if (humanReviewedConfirmed) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }

                            if (myProperties.isNotEmpty()) {
                                Text("Link to Property (Optional — updates Property Passport)", style = MaterialTheme.typography.labelLarge)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item {
                                        FilterChip(
                                            selected = selectedPropertyId.isBlank(),
                                            onClick = { selectedPropertyId = "" },
                                            label = { Text("General / Unlinked") }
                                        )
                                    }
                                    items(myProperties, key = { it.id }) { prop ->
                                        FilterChip(
                                            selected = selectedPropertyId == prop.id,
                                            onClick = { selectedPropertyId = prop.id },
                                            label = { Text(prop.title.take(24)) }
                                        )
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = landlordName,
                                    onValueChange = { landlordName = it },
                                    label = { Text("Lessor / Landlord") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = tenantName,
                                    onValueChange = { tenantName = it },
                                    label = { Text("Lessee / Tenant") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = monthlyRentText,
                                    onValueChange = { monthlyRentText = it.filter(Char::isDigit) },
                                    label = { Text("Monthly Rent (₹)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = depositText,
                                    onValueChange = { depositText = it.filter(Char::isDigit) },
                                    label = { Text("Deposit (₹)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = leaseStartDate,
                                    onValueChange = { leaseStartDate = it },
                                    label = { Text("Start Date") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = leaseEndDate,
                                    onValueChange = { leaseEndDate = it },
                                    label = { Text("End Date") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            ClauseFieldWithReference(
                                label = "Rent Escalation Clause",
                                value = escalationClause,
                                onValueChange = { escalationClause = it },
                                quote = escalationQuote
                            )
                            ClauseFieldWithReference(
                                label = "Lock-in Period",
                                value = lockInPeriod,
                                onValueChange = { lockInPeriod = it },
                                quote = lockInQuote
                            )
                            ClauseFieldWithReference(
                                label = "Notice Period",
                                value = noticePeriod,
                                onValueChange = { noticePeriod = it },
                                quote = noticeQuote
                            )
                            ClauseFieldWithReference(
                                label = "Renewal Window / Expiry Date",
                                value = renewalDate,
                                onValueChange = { renewalDate = it },
                                quote = renewalQuote
                            )
                            ClauseFieldWithReference(
                                label = "Maintenance & CAM Obligations",
                                value = maintenanceTerms,
                                onValueChange = { maintenanceTerms = it },
                                quote = maintenanceQuote
                            )

                            HorizontalDivider()

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Create Renewal / Escalation Reminder", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Requires human review confirmation below before activation.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = reminderEnabled,
                                    enabled = humanReviewedConfirmed,
                                    onCheckedChange = { reminderEnabled = it }
                                )
                            }
                            if (reminderEnabled || reminderDate.isNotBlank()) {
                                OutlinedTextField(
                                    value = reminderDate,
                                    onValueChange = { reminderDate = it },
                                    label = { Text("Reminder Date (e.g. 01 Feb 2028)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            OutlinedTextField(
                                value = reviewNotes,
                                onValueChange = { reviewNotes = it },
                                label = { Text("Reviewer Legal / Commercial Notes") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = humanReviewedConfirmed,
                                        onCheckedChange = { checked ->
                                            humanReviewedConfirmed = checked
                                            if (!checked) reminderEnabled = false
                                        },
                                        modifier = Modifier.testTag("lease_human_review_checkbox")
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "I have checked the verbatim document quotes above against the original signed/draft agreement and take human responsibility before relying on these terms.",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        showReviewForm = false
                                        onResetExtraction()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Discard") }

                                Button(
                                    onClick = {
                                        val linkedProp = myProperties.firstOrNull { it.id == selectedPropertyId }
                                        val record = LeaseRecordEntity(
                                            id = "lease_${UUID.randomUUID().toString().take(8)}",
                                            ownerUserId = activeUser?.id ?: "broker_1",
                                            propertyId = linkedProp?.id ?: "",
                                            propertyTitle = linkedProp?.title ?: "",
                                            documentName = docName.ifBlank { "Commercial Lease Agreement" },
                                            sourceType = activeSourceType,
                                            rawDocumentExcerpt = rawExcerpt.ifBlank { rawText.take(2000) }.ifBlank { "Lease inspected" },
                                            landlordName = landlordName.trim(),
                                            tenantName = tenantName.trim(),
                                            monthlyRentInr = monthlyRentText.toLongOrNull() ?: 0L,
                                            securityDepositInr = depositText.toLongOrNull() ?: 0L,
                                            leaseStartDate = leaseStartDate.trim(),
                                            leaseEndDate = leaseEndDate.trim(),
                                            lockInPeriod = lockInPeriod.trim(),
                                            noticePeriod = noticePeriod.trim(),
                                            escalationClause = escalationClause.trim(),
                                            escalationQuote = escalationQuote.trim(),
                                            lockInQuote = lockInQuote.trim(),
                                            noticeQuote = noticeQuote.trim(),
                                            renewalDate = renewalDate.trim(),
                                            renewalQuote = renewalQuote.trim(),
                                            maintenanceTerms = maintenanceTerms.trim(),
                                            maintenanceQuote = maintenanceQuote.trim(),
                                            reminderDate = reminderDate.trim(),
                                            reminderEnabled = reminderEnabled && humanReviewedConfirmed,
                                            humanReviewedConfirmed = humanReviewedConfirmed,
                                            reviewNotes = reviewNotes.trim()
                                        )
                                        onSaveLeaseRecord(record) {
                                            showReviewForm = false
                                            onResetExtraction()
                                        }
                                    },
                                    modifier = Modifier.weight(1f).testTag("lease_save_btn")
                                ) {
                                    Icon(Icons.Outlined.FactCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (humanReviewedConfirmed) "Save Verified" else "Save Draft")
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                Text("Saved Lease Vault (${leaseRecords.size})", style = MaterialTheme.typography.titleMedium)
            }

            if (leaseRecords.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No saved lease records yet",
                        description = "Paste an agreement, upload a PDF, or scan pages above to track lock-in dates, escalations, and reminders."
                    )
                }
            } else {
                items(leaseRecords, key = { it.id }) { lease ->
                    SavedLeaseCard(lease = lease, onDelete = { onDeleteLeaseRecord(lease.id) })
                }
            }
        }
    }
}

@Composable
private fun ClauseFieldWithReference(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    quote: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            singleLine = false,
            modifier = Modifier.fillMaxWidth()
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            shape = MaterialTheme.shapes.extraSmall,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.Top) {
                Icon(
                    Icons.Outlined.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (quote.isNotBlank()) "Source ref: \"$quote\"" else "Source ref: Not explicitly quoted in document — verify manually.",
                    style = MaterialTheme.typography.labelSmall,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SavedLeaseCard(
    lease: LeaseRecordEntity,
    onDelete: () -> Unit
) {
    Card(
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(lease.documentName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    if (lease.propertyTitle.isNotBlank()) {
                        Text("Property: ${lease.propertyTitle}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete lease record")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(
                    text = if (lease.humanReviewedConfirmed) "Human Verified" else "Draft Unverified",
                    containerColor = if (lease.humanReviewedConfirmed) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = if (lease.humanReviewedConfirmed) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer
                )
                if (lease.reminderEnabled && lease.reminderDate.isNotBlank()) {
                    StatusPill(
                        text = "Reminder: ${lease.reminderDate}",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        icon = Icons.Outlined.NotificationsActive
                    )
                }
            }
            if (lease.monthlyRentInr > 0L) {
                Text(
                    "Rent: ${IndiaFormatting.formatInrCompact(lease.monthlyRentInr)}/mo • Deposit: ${IndiaFormatting.formatInrCompact(lease.securityDepositInr)}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (lease.escalationClause.isNotBlank()) {
                Text("Escalation: ${lease.escalationClause}", style = MaterialTheme.typography.bodySmall)
                if (lease.escalationQuote.isNotBlank()) {
                    Text("Ref: \"${lease.escalationQuote}\"", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (lease.lockInPeriod.isNotBlank() || lease.noticePeriod.isNotBlank()) {
                Text("Lock-in: ${lease.lockInPeriod.ifBlank { "—" }} • Notice: ${lease.noticePeriod.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
            }
            if (lease.renewalDate.isNotBlank()) {
                Text("Renewal Window: ${lease.renewalDate}", style = MaterialTheme.typography.bodySmall)
            }
            if (lease.maintenanceTerms.isNotBlank()) {
                Text("Maintenance: ${lease.maintenanceTerms}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
