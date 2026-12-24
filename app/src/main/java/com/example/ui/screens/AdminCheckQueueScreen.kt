package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AuthorizationStatus
import com.example.data.model.CandidateReviewStatus
import com.example.data.model.SharedDuplicateChecker
import com.example.data.model.WhatsAppCandidateCsvEngine
import com.example.data.model.WhatsAppImportCandidateEntity
import com.example.ui.components.AppSpacing
import com.example.ui.components.PriceWithBasisText
import com.example.ui.components.SimpleEmptyState
import com.example.ui.components.SimpleStatusLabel
import com.example.ui.state.MarketplaceViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminCheckQueueScreen(
    viewModel: MarketplaceViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val allCandidates by viewModel.allWhatsAppCandidates.collectAsStateWithLifecycle()

    // Order: "1 priority" first, then newest
    val queue = remember(allCandidates) {
        allCandidates
            .filter {
                WhatsAppCandidateCsvEngine.isEligibleForPropertyConversion(it.messageClass) &&
                    it.convertedPropertyId.isBlank() &&
                    it.reviewStatus != CandidateReviewStatus.REJECTED &&
                    it.reviewStatus != CandidateReviewStatus.DUPLICATE &&
                    it.reviewStatus != CandidateReviewStatus.VERIFIED
            }
            .sortedWith(
                compareByDescending<WhatsAppImportCandidateEntity> {
                    it.auditTrail.contains("1 priority", ignoreCase = true) ||
                        it.rawMessageText.contains("1 priority", ignoreCase = true)
                }.thenByDescending { maxOf(it.originalMessageTimestampMs, it.updatedAt) }
            )
    }

    var skippedIds by remember { mutableStateOf(setOf<String>()) }
    val current = queue.firstOrNull { it.id !in skippedIds } ?: queue.firstOrNull()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (queue.isNotEmpty()) "Check flat (${queue.size} left)" else "Check flats",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("check_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (current == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(AppSpacing.lg)
            ) {
                SimpleEmptyState(
                    icon = Icons.Outlined.CheckCircle,
                    title = "All caught up",
                    subtitle = "There are no flats waiting to be checked right now.",
                    actionLabel = "Back to admin",
                    onAction = onBack
                )
            }
            return@Scaffold
        }

        var showMessage by remember(current.id) { mutableStateOf(false) }
        var availTick by remember(current.id) { mutableStateOf(current.availabilityConfirmed) }
        var detailsTick by remember(current.id) { mutableStateOf(current.detailsConfirmed) }
        var permTick by remember(current.id) { mutableStateOf(current.permissionConfirmed) }
        var rentInput by remember(current.id) {
            mutableStateOf(if (current.monthlyRentInr > 0L) current.monthlyRentInr.toString() else "")
        }
        var pinInput by remember(current.id) { mutableStateOf("") }
        var privateNote by remember(current.id) { mutableStateOf(current.adminConfirmationNote) }
        var copiedHint by remember(current.id) { mutableStateOf(false) }

        val rentValue = rentInput.filter(Char::isDigit).toLongOrNull() ?: 0L
        val pinDigits = pinInput.filter(Char::isDigit)
        val phone = SharedDuplicateChecker.extractPhones(current.rawContactPhone, current.rawMessageText).firstOrNull()
        val rentBasis = SharedDuplicateChecker.detectRentBasis(current.rawMessageText, current.extractedTitle, current.category)
        val sharing = SharedDuplicateChecker.detectSharingType(current.rawMessageText, current.extractedTitle, current.category)
        val isPriority = current.auditTrail.contains("1 priority", ignoreCase = true) ||
            current.rawMessageText.contains("1 priority", ignoreCase = true)
        val canMakePublic = availTick && detailsTick && permTick && rentValue > 0L && pinDigits.length == 6

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(AppSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
        ) {
            if (isPriority) {
                SimpleStatusLabel(
                    text = "Priority",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            if (current.duplicateReason.startsWith("Maybe duplicate")) {
                SimpleStatusLabel(
                    text = current.duplicateReason,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }

            Card(
                shape = AppSpacing.cardShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(AppSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                ) {
                    PriceWithBasisText(monthlyRentInr = rentValue, rentBasis = rentBasis)
                    Text(
                        text = current.extractedTitle.ifBlank { "Untitled flat" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = listOf(current.locality, current.city).filter { it.isNotBlank() }.joinToString(", ")
                            .ifBlank { "Location not stated" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                        SimpleStatusLabel(text = if (current.bhkType.shortLabel.isNotBlank()) current.bhkType.shortLabel else "Not stated")
                        SimpleStatusLabel(text = sharing?.shortLabel ?: "Sharing not stated")
                        SimpleStatusLabel(text = current.furnishingStatus.label)
                    }
                    if (current.sourceFileName.isNotBlank() || current.originalMessageDate.isNotBlank()) {
                        Text(
                            text = "From ${current.sourceFileName.ifBlank { "file" }}" +
                                (if (current.originalMessageDate.isNotBlank()) " • ${current.originalMessageDate}" else ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Contact section: Call / WhatsApp ONLY when a real phone number exists
            Card(
                shape = AppSpacing.cardShape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(AppSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                ) {
                    if (phone != null) {
                        Text(
                            text = "Phone: +91 $phone",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:+91$phone")))
                                    }
                                },
                                shape = AppSpacing.cardShape,
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Outlined.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Call")
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/91$phone")))
                                    }
                                },
                                shape = AppSpacing.cardShape,
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("WhatsApp")
                            }
                        }
                    } else {
                        val firstWords = current.rawMessageText.trim().split(Regex("""\s+""")).take(8).joinToString(" ")
                        Text(
                            text = "No number. Find it in the group",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = listOf(current.originalMessageDate, firstWords).filter { it.isNotBlank() }.joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Group message", firstWords))
                                copiedHint = true
                            },
                            shape = AppSpacing.cardShape,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (copiedHint) "Copied" else "Copy first words")
                        }
                    }
                }
            }

            // "Show message" toggle (hidden by default so checking stays calm)
            TextButton(
                onClick = { showMessage = !showMessage },
                modifier = Modifier.testTag("check_toggle_message_button")
            ) {
                Icon(
                    if (showMessage) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (showMessage) "Hide message" else "Show message")
            }
            if (showMessage) {
                Surface(
                    shape = AppSpacing.cardShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = current.rawMessageText.ifBlank { "No message text saved." },
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(AppSpacing.md)
                    )
                }
            }

            HorizontalDivider()

            Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                OutlinedTextField(
                    value = rentInput,
                    onValueChange = { rentInput = it.filter(Char::isDigit).take(8) },
                    label = { Text("Rent (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = AppSpacing.cardShape,
                    modifier = Modifier.weight(1f).testTag("check_rent_input")
                )
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { pinInput = it.filter(Char::isDigit).take(6) },
                    label = { Text("6-digit PIN") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = AppSpacing.cardShape,
                    modifier = Modifier.weight(1f).testTag("check_pin_input")
                )
            }

            OutlinedTextField(
                value = privateNote,
                onValueChange = { privateNote = it },
                label = { Text("Private note (admin only)") },
                shape = AppSpacing.cardShape,
                modifier = Modifier.fillMaxWidth().testTag("check_private_note")
            )

            // 3 mandatory ticks
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TickRow("1. Available now", availTick) {
                    availTick = it
                    viewModel.recordWhatsAppCandidateGovernance(current, availTick, detailsTick, permTick)
                }
                TickRow("2. Details are right", detailsTick) {
                    detailsTick = it
                    viewModel.recordWhatsAppCandidateGovernance(current, availTick, detailsTick, permTick)
                }
                TickRow("3. Allowed to post", permTick) {
                    permTick = it
                    viewModel.recordWhatsAppCandidateGovernance(current, availTick, detailsTick, permTick)
                }
            }

            Button(
                onClick = {
                    viewModel.convertWhatsAppCandidateToProperty(
                        candidate = current.copy(adminConfirmationNote = privateNote),
                        title = current.extractedTitle.ifBlank { "${current.bhkType.shortLabel} in ${current.locality}" },
                        category = current.category,
                        bhkType = current.bhkType,
                        city = current.city.ifBlank { "Mumbai" },
                        locality = current.locality.ifBlank { current.city.ifBlank { "Mumbai" } },
                        pinCode = pinDigits,
                        monthlyRentInr = rentValue,
                        securityDepositInr = current.securityDepositInr,
                        carpetAreaSqFt = current.carpetAreaSqFt,
                        furnishingStatus = current.furnishingStatus,
                        availabilityDate = current.availabilityDate,
                        brokerageTerms = current.brokerageTerms,
                        authorizationStatus = AuthorizationStatus.DIRECT_BROKER,
                        availabilityConfirmed = availTick,
                        detailsConfirmed = detailsTick,
                        permissionConfirmed = permTick
                    )
                },
                enabled = canMakePublic,
                shape = AppSpacing.cardShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("check_make_public_button")
            ) {
                Text("Make public")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                OutlinedButton(
                    onClick = {
                        viewModel.updateWhatsAppCandidateReview(
                            candidate = current,
                            newStatus = CandidateReviewStatus.REJECTED,
                            note = privateNote.ifBlank { "Marked not available" }
                        )
                    },
                    shape = AppSpacing.cardShape,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("check_not_available_button")
                ) {
                    Text("Not available")
                }
                TextButton(
                    onClick = { skippedIds = skippedIds + current.id },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("check_skip_button")
                ) {
                    Text("Skip for now")
                }
            }
            Spacer(Modifier.height(AppSpacing.md))
        }
    }
}

@Composable
private fun TickRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}
