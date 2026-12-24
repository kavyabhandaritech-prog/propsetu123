package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminImportReviewRow
import com.example.data.model.AdminImportedRequirementRow
import com.example.data.model.AdminTemplateField
import com.example.data.model.BhkType
import com.example.data.model.CsvColumnMapping
import com.example.data.model.DuplicateResolutionAction
import com.example.data.model.FurnishingStatus
import com.example.data.model.IndiaFormatting
import com.example.data.model.ParsedCsvDocument
import com.example.data.model.PropertyCategory
import com.example.ui.components.StatusPill

@Composable
fun CsvColumnMappingCard(
    doc: ParsedCsvDocument,
    onApplyMapping: (CsvColumnMapping) -> Unit
) {
    var workingMap by remember(doc.fileName, doc.headers) {
        mutableStateOf(doc.mapping.columnIndexByField)
    }

    Card(
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.24f)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.testTag("admin_csv_mapping_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Map CSV Columns (${doc.fileName})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Your headers differ from the PropSetu template. Map at least Purpose, Property Type, Price, Locality, and City below.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            AdminTemplateField.entries.forEach { field ->
                val selectedIdx = workingMap[field]
                var expanded by remember { mutableStateOf(false) }
                val samplePreview = selectedIdx?.let { idx -> doc.rows.firstOrNull()?.getOrNull(idx) }.orEmpty()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (field.required) "${field.label} *" else field.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (samplePreview.isNotBlank()) {
                            Text(
                                text = "Sample: ${samplePreview.take(40)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Box {
                        OutlinedButton(
                            onClick = { expanded = true },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(
                                text = selectedIdx?.let { doc.headers.getOrNull(it) } ?: "Skip",
                                maxLines = 1
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Outlined.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("(Skip / Leave blank)") },
                                onClick = {
                                    workingMap = workingMap + (field to null)
                                    expanded = false
                                }
                            )
                            doc.headers.forEachIndexed { colIdx, header ->
                                DropdownMenuItem(
                                    text = { Text("${colIdx + 1}. $header") },
                                    onClick = {
                                        workingMap = workingMap + (field to colIdx)
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = { onApplyMapping(CsvColumnMapping(workingMap)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("admin_apply_csv_mapping_btn")
            ) {
                Text("Apply Column Mapping & Review")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminImportReviewRowCard(
    row: AdminImportReviewRow,
    onUpdate: (AdminImportReviewRow) -> Unit,
    onRemove: () -> Unit
) {
    val borderColor = when {
        row.hasRedFlag -> MaterialTheme.colorScheme.error
        row.hasYellowFlag -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val containerColor = when {
        row.hasRedFlag -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f)
        row.hasYellowFlag -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.24f)
        else -> MaterialTheme.colorScheme.surface
    }

    var categoryMenuOpen by remember { mutableStateOf(false) }

    Card(
        border = BorderStroke(if (row.hasRedFlag || row.hasYellowFlag) 1.5.dp else 1.dp, borderColor),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_review_row_${row.rowId}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header row with Checkbox, Label & Flag pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Checkbox(
                        checked = row.selected,
                        onCheckedChange = { checked -> onUpdate(row.copy(selected = checked)) },
                        modifier = Modifier.testTag("admin_review_checkbox_${row.rowId}")
                    )
                    Column {
                        Text(
                            text = "${row.rowLabel} • ${row.sourceKind.label}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (row.hasRedFlag) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(14.dp))
                                Text(
                                    text = "Missing: ${row.missingRequiredFields.joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else if (row.hasYellowFlag) {
                            val notes = buildList {
                                if (row.unsurePrice) add("Unsure price")
                                if (row.isDuplicate) add("Possible duplicate")
                                if (row.extractionNote.isNotBlank() && !row.unsurePrice) add(row.extractionNote)
                            }.joinToString(" • ")
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(14.dp))
                                Text(
                                    text = notes,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                Text(
                                    text = "Ready to save as Draft",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
                TextButton(onClick = onRemove) {
                    Text("Dismiss", color = MaterialTheme.colorScheme.error)
                }
            }

            // Duplicate action bar
            if (row.isDuplicate) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Duplicate match: ${row.matchedDuplicateTitle.orEmpty()} (${row.duplicateReason.orEmpty()})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            DuplicateResolutionAction.entries.forEach { action ->
                                FilterChip(
                                    selected = row.duplicateAction == action,
                                    onClick = { onUpdate(row.copy(duplicateAction = action)) },
                                    label = { Text(action.label) },
                                    modifier = Modifier.testTag("admin_dup_action_${row.rowId}_${action.name}")
                                )
                            }
                        }
                    }
                }
            }

            // Read-only Original Source Message
            if (row.sourceMessage.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Original Source Message (Read-only)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = row.sourceMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Public Fields (phone numbers stripped before saving)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = row.listingCode,
                    onValueChange = { onUpdate(row.copy(listingCode = it)) },
                    label = { Text("Listing Code") },
                    singleLine = true,
                    modifier = Modifier.weight(0.4f)
                )
                OutlinedTextField(
                    value = row.title,
                    onValueChange = { onUpdate(row.copy(title = it)) },
                    label = { Text("Public Title") },
                    singleLine = true,
                    modifier = Modifier.weight(0.6f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Purpose *:", style = MaterialTheme.typography.labelMedium)
                FilterChip(
                    selected = row.purpose.equals("rent", ignoreCase = true),
                    onClick = { onUpdate(row.copy(purpose = "rent")) },
                    label = { Text("Rent") }
                )
                FilterChip(
                    selected = row.purpose.equals("sale", ignoreCase = true),
                    onClick = { onUpdate(row.copy(purpose = "sale")) },
                    label = { Text("Sale") }
                )
                Spacer(Modifier.weight(1f))
                Box {
                    OutlinedButton(
                        onClick = { categoryMenuOpen = true },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(row.category.shortLabel)
                        Icon(Icons.Outlined.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(
                        expanded = categoryMenuOpen,
                        onDismissRequest = { categoryMenuOpen = false }
                    ) {
                        PropertyCategory.entries.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.label) },
                                onClick = {
                                    onUpdate(row.copy(category = cat, propertyTypeInput = cat.label))
                                    categoryMenuOpen = false
                                }
                            )
                        }
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    BhkType.RK_1, BhkType.BHK_1, BhkType.BHK_2,
                    BhkType.BHK_3, BhkType.BHK_4_PLUS, BhkType.NOT_APPLICABLE
                ).forEach { bhk ->
                    FilterChip(
                        selected = row.bhk == bhk,
                        onClick = { onUpdate(row.copy(bhk = bhk)) },
                        label = { Text(if (bhk == BhkType.NOT_APPLICABLE) "No BHK" else bhk.shortLabel) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = if (row.priceInr > 0L) row.priceInr.toString() else "",
                    onValueChange = { txt ->
                        val v = txt.filter(Char::isDigit).toLongOrNull() ?: 0L
                        onUpdate(row.copy(priceInr = v, unsurePrice = false))
                    },
                    label = { Text("Price (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = "price" in row.missingRequiredFields,
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = if (row.depositInr > 0L) row.depositInr.toString() else "",
                    onValueChange = { txt ->
                        val v = txt.filter(Char::isDigit).toLongOrNull() ?: 0L
                        onUpdate(row.copy(depositInr = v))
                    },
                    label = { Text("Deposit (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = if (row.areaSqFt > 0) row.areaSqFt.toString() else "",
                    onValueChange = { txt ->
                        val v = txt.filter(Char::isDigit).toIntOrNull() ?: 0
                        onUpdate(row.copy(areaSqFt = v))
                    },
                    label = { Text("Sq.ft.") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.8f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = row.locality,
                    onValueChange = { onUpdate(row.copy(locality = it)) },
                    label = { Text("Locality *") },
                    isError = "locality" in row.missingRequiredFields,
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = row.city,
                    onValueChange = { onUpdate(row.copy(city = it)) },
                    label = { Text("City *") },
                    isError = "city" in row.missingRequiredFields,
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FurnishingStatus.entries.forEach { furn ->
                    FilterChip(
                        selected = row.furnishing == furn,
                        onClick = { onUpdate(row.copy(furnishing = furn)) },
                        label = { Text(furn.label) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = row.floor,
                    onValueChange = { onUpdate(row.copy(floor = it)) },
                    label = { Text("Floor") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = row.availableFrom,
                    onValueChange = { onUpdate(row.copy(availableFrom = it)) },
                    label = { Text("Available From") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = row.description,
                onValueChange = { onUpdate(row.copy(description = it)) },
                label = { Text("Public Description (phones stripped on save)") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider()

            // Admin-only Private Contact Section
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Private (Admin Only — stored in listingPrivate)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = row.ownerName,
                            onValueChange = { onUpdate(row.copy(ownerName = it)) },
                            label = { Text("Owner Name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = row.ownerPhone,
                            onValueChange = { onUpdate(row.copy(ownerPhone = it)) },
                            label = { Text("Owner Phone") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = row.notes,
                        onValueChange = { onUpdate(row.copy(notes = it)) },
                        label = { Text("Admin Notes") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
fun AdminImportedRequirementCard(req: AdminImportedRequirementRow) {
    Card(
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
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
                    text = listOfNotNull(
                        req.bhkPreference.takeIf { it.isNotBlank() },
                        req.purpose.replaceFirstChar { it.uppercase() },
                        "Requirement"
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (req.budgetInr > 0L) {
                    StatusPill(
                        text = "Budget ${IndiaFormatting.formatInrCompact(req.budgetInr)}",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Text(
                text = listOf(req.locality, req.city).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "Location not specified" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
            if (req.summary.isNotBlank()) {
                Text(req.summary, style = MaterialTheme.typography.bodySmall)
            }
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                    Text(
                        text = "Private: ${req.seekerName.ifBlank { "Seeker" }} • ${req.seekerPhone.ifBlank { "No phone" }}",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            if (req.sourceMessage.isNotBlank()) {
                Text(
                    text = "Source: ${req.sourceMessage}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
