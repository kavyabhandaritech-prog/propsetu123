package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import com.example.data.model.AdminImportEngine
import com.example.data.model.AuthorizationStatus
import com.example.data.model.BhkType
import com.example.data.model.FurnishingStatus
import com.example.data.model.HistoricalDataStatus
import com.example.data.model.IndiaGeoData
import com.example.data.model.ListingPrivateEntity
import com.example.data.model.ListingStatus
import com.example.data.model.PropertyCategory
import com.example.data.model.PropertyEntity
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminAddEditListingDialog(
    existingProperty: PropertyEntity?,
    existingPrivate: ListingPrivateEntity?,
    adminUid: String,
    onSave: (PropertyEntity, ListingPrivateEntity, (Result<Unit>) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val isEdit = existingProperty != null
    var listingCode by remember(existingProperty?.id) { mutableStateOf(existingProperty?.listingCode.orEmpty()) }
    var purpose by remember(existingProperty?.id) {
        mutableStateOf(existingProperty?.purpose?.takeIf { it == "rent" || it == "sale" } ?: "rent")
    }
    var category by remember(existingProperty?.id) {
        mutableStateOf(existingProperty?.category ?: PropertyCategory.RESIDENTIAL_FLAT)
    }
    var bhk by remember(existingProperty?.id) {
        mutableStateOf(existingProperty?.bhkType ?: BhkType.BHK_2)
    }
    var title by remember(existingProperty?.id) { mutableStateOf(existingProperty?.title.orEmpty()) }
    var priceText by remember(existingProperty?.id) {
        mutableStateOf(existingProperty?.monthlyRentInr?.takeIf { it > 0L }?.toString().orEmpty())
    }
    var depositText by remember(existingProperty?.id) {
        mutableStateOf(existingProperty?.securityDepositInr?.takeIf { it > 0L }?.toString().orEmpty())
    }
    var areaText by remember(existingProperty?.id) {
        mutableStateOf(existingProperty?.carpetAreaSqFt?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var furnishing by remember(existingProperty?.id) {
        mutableStateOf(existingProperty?.furnishingStatus ?: FurnishingStatus.SEMI_FURNISHED)
    }
    var floor by remember(existingProperty?.id) { mutableStateOf(existingProperty?.floorLabel.orEmpty()) }
    var locality by remember(existingProperty?.id) { mutableStateOf(existingProperty?.locality.orEmpty()) }
    var city by remember(existingProperty?.id) { mutableStateOf(existingProperty?.city.orEmpty()) }
    var availableFrom by remember(existingProperty?.id) {
        mutableStateOf(existingProperty?.possessionDate?.ifBlank { "Immediate" } ?: "Immediate")
    }
    var description by remember(existingProperty?.id) { mutableStateOf(existingProperty?.description.orEmpty()) }
    var photoUrls by remember(existingProperty?.id) { mutableStateOf(existingProperty?.photoRefsCsv.orEmpty()) }
    var listingStatus by remember(existingProperty?.id) {
        mutableStateOf(
            when (existingProperty?.listingStatus) {
                ListingStatus.ACTIVE -> ListingStatus.ACTIVE
                ListingStatus.ARCHIVED, ListingStatus.RENTED, ListingStatus.EXPIRED -> ListingStatus.ARCHIVED
                else -> ListingStatus.DRAFT
            }
        )
    }

    // Strictly Admin-only private fields (saved to listingPrivate/{id})
    var ownerName by remember(existingProperty?.id, existingPrivate?.listingId) {
        mutableStateOf(existingPrivate?.ownerName.orEmpty())
    }
    var ownerPhone by remember(existingProperty?.id, existingPrivate?.listingId) {
        mutableStateOf(existingPrivate?.ownerPhone.orEmpty())
    }
    var privateNotes by remember(existingProperty?.id, existingPrivate?.listingId) {
        mutableStateOf(existingPrivate?.notes.orEmpty())
    }

    var categoryMenuOpen by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = {
            Text(
                text = if (isEdit) "Edit Listing" else "Add Listing",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!saveError.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_dialog_error_banner")
                    ) {
                        Text(
                            text = saveError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Text("Public Listing Details", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = listingCode,
                        onValueChange = { listingCode = it },
                        label = { Text("Listing Code") },
                        singleLine = true,
                        modifier = Modifier.weight(0.45f)
                    )
                    OutlinedTextField(
                        value = availableFrom,
                        onValueChange = { availableFrom = it },
                        label = { Text("Available From") },
                        singleLine = true,
                        modifier = Modifier.weight(0.55f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Purpose *:", style = MaterialTheme.typography.labelMedium)
                    FilterChip(
                        selected = purpose == "rent",
                        onClick = { purpose = "rent" },
                        label = { Text("Rent") },
                        modifier = Modifier.testTag("admin_edit_purpose_rent")
                    )
                    FilterChip(
                        selected = purpose == "sale",
                        onClick = { purpose = "sale" },
                        label = { Text("Sale") },
                        modifier = Modifier.testTag("admin_edit_purpose_sale")
                    )
                }

                Box {
                    OutlinedButton(
                        onClick = { categoryMenuOpen = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_edit_category_btn")
                    ) {
                        Text("Property Type *: ${category.label}", modifier = Modifier.weight(1f))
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
                                    category = cat
                                    categoryMenuOpen = false
                                }
                            )
                        }
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        BhkType.RK_1, BhkType.BHK_1, BhkType.BHK_2,
                        BhkType.BHK_3, BhkType.BHK_4_PLUS, BhkType.NOT_APPLICABLE
                    ).forEach { b ->
                        FilterChip(
                            selected = bhk == b,
                            onClick = { bhk = b },
                            label = { Text(if (b == BhkType.NOT_APPLICABLE) "N/A" else b.shortLabel) }
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title (auto-generated if blank)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_edit_title_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it.filter(Char::isDigit) },
                        label = { Text(if (purpose == "sale") "Price (₹) *" else "Rent (₹/mo) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_edit_price_input")
                    )
                    OutlinedTextField(
                        value = depositText,
                        onValueChange = { depositText = it.filter(Char::isDigit) },
                        label = { Text("Deposit (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = areaText,
                        onValueChange = { areaText = it.filter(Char::isDigit) },
                        label = { Text("Area (sq.ft.)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = floor,
                        onValueChange = { floor = it },
                        label = { Text("Floor") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = locality,
                        onValueChange = { locality = it },
                        label = { Text("Locality *") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_edit_locality_input")
                    )
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        label = { Text("City *") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_edit_city_input")
                    )
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FurnishingStatus.entries.forEach { f ->
                        FilterChip(
                            selected = furnishing == f,
                            onClick = { furnishing = f },
                            label = { Text(f.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Public Description") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = photoUrls,
                    onValueChange = { photoUrls = it },
                    label = { Text("Photo URLs (, or | separated)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Status:", style = MaterialTheme.typography.labelMedium)
                    FilterChip(
                        selected = listingStatus == ListingStatus.DRAFT,
                        onClick = { listingStatus = ListingStatus.DRAFT },
                        label = { Text("Draft") }
                    )
                    FilterChip(
                        selected = listingStatus == ListingStatus.ACTIVE,
                        onClick = { listingStatus = ListingStatus.ACTIVE },
                        label = { Text("Published") }
                    )
                    FilterChip(
                        selected = listingStatus == ListingStatus.ARCHIVED,
                        onClick = { listingStatus = ListingStatus.ARCHIVED },
                        label = { Text("Closed") }
                    )
                }

                HorizontalDivider()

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
                                text = "Private (Admin Only — never visible publicly)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedTextField(
                            value = ownerName,
                            onValueChange = { ownerName = it },
                            label = { Text("Owner Name") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_edit_owner_name_input")
                        )
                        OutlinedTextField(
                            value = ownerPhone,
                            onValueChange = { ownerPhone = it },
                            label = { Text("Owner Phone") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_edit_owner_phone_input")
                        )
                        OutlinedTextField(
                            value = privateNotes,
                            onValueChange = { privateNotes = it },
                            label = { Text("Private Notes") },
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                onClick = {
                    val price = priceText.toLongOrNull() ?: 0L
                    val cleanLocality = locality.trim()
                    val cleanCity = city.trim()
                    when {
                        purpose != "rent" && purpose != "sale" -> saveError = "Purpose (Rent or Sale) is required."
                        price <= 0L -> saveError = "Enter a valid price greater than 0."
                        cleanLocality.isBlank() -> saveError = "Locality is required."
                        cleanCity.isBlank() -> saveError = "City is required."
                        else -> {
                            saveError = null
                            isSaving = true
                            val now = System.currentTimeMillis()
                            val propId = existingProperty?.id ?: "prop_${UUID.randomUUID().toString().take(10)}"
                            val safeTitle = AdminImportEngine.stripPhoneNumbersForPublicText(title).ifBlank {
                                listOfNotNull(
                                    bhk.takeIf { it != BhkType.NOT_APPLICABLE }?.shortLabel,
                                    category.shortLabel,
                                    "in $cleanLocality"
                                ).joinToString(" ")
                            }.take(150)
                            val safeDesc = AdminImportEngine.stripPhoneNumbersForPublicText(description).ifBlank {
                                "$safeTitle in $cleanLocality, $cleanCity."
                            }.take(2000)
                            val cleanPhotos = photoUrls
                                .split("|", ",")
                                .map { it.trim() }
                                .filter { it.startsWith("https://") || it.startsWith("http://") || it.startsWith("drawable:") }
                                .joinToString(",")
                                .ifBlank { existingProperty?.photoRefsCsv ?: "drawable:img_residential_flat" }
                            val state = IndiaGeoData.cityToState[cleanCity] ?: existingProperty?.state ?: "Karnataka"

                            val prop = (existingProperty ?: PropertyEntity(
                                id = propId,
                                ownerUserId = adminUid,
                                title = safeTitle,
                                category = category,
                                description = safeDesc,
                                state = state,
                                city = cleanCity,
                                locality = cleanLocality,
                                address = "$cleanLocality, $cleanCity",
                                pinCode = "",
                                latitude = existingProperty?.latitude ?: 12.9716,
                                longitude = existingProperty?.longitude ?: 77.6412,
                                carpetAreaSqFt = areaText.toIntOrNull() ?: 0,
                                builtUpAreaSqFt = 0,
                                monthlyRentInr = price,
                                securityDepositInr = depositText.toLongOrNull() ?: 0L,
                                maintenanceInr = 0L,
                                floorLabel = floor.trim(),
                                furnishingStatus = furnishing,
                                parkingSpaces = 0,
                                possessionDate = availableFrom.trim().ifBlank { "Immediate" },
                                brokerageTerms = "Zero Brokerage",
                                amenitiesCsv = "",
                                photoRefsCsv = cleanPhotos,
                                brokerName = "PropSetu Desk",
                                brokerPhoneMasked = "Enquire on PropSetu",
                                authorizationStatus = AuthorizationStatus.OWNER_AUTHORIZED,
                                listingStatus = listingStatus,
                                bhkType = bhk,
                                historicalStatus = HistoricalDataStatus.FRESH_CONFIRMED,
                                listingCode = listingCode.trim(),
                                purpose = purpose,
                                createdAt = now,
                                updatedAt = now
                            )).copy(
                                id = propId,
                                listingCode = listingCode.trim(),
                                purpose = purpose,
                                title = safeTitle,
                                category = category,
                                description = safeDesc,
                                state = state,
                                city = cleanCity,
                                locality = cleanLocality,
                                address = "$cleanLocality, $cleanCity",
                                carpetAreaSqFt = areaText.toIntOrNull() ?: 0,
                                monthlyRentInr = price,
                                securityDepositInr = depositText.toLongOrNull() ?: 0L,
                                floorLabel = floor.trim(),
                                furnishingStatus = furnishing,
                                possessionDate = availableFrom.trim().ifBlank { "Immediate" },
                                photoRefsCsv = cleanPhotos,
                                bhkType = bhk,
                                brokerName = "PropSetu Desk",
                                brokerPhoneMasked = "Enquire on PropSetu",
                                listingStatus = listingStatus,
                                historicalStatus = if (listingStatus == ListingStatus.ACTIVE) HistoricalDataStatus.FRESH_CONFIRMED else existingProperty?.historicalStatus ?: HistoricalDataStatus.FRESH_CONFIRMED,
                                updatedAt = now
                            )

                            val priv = ListingPrivateEntity(
                                listingId = propId,
                                ownerName = ownerName.trim(),
                                ownerPhone = ownerPhone.trim(),
                                sourceMessage = existingPrivate?.sourceMessage.orEmpty(),
                                notes = privateNotes.trim(),
                                createdAt = existingPrivate?.createdAt ?: now,
                                updatedAt = now
                            )

                            onSave(prop, priv) { result ->
                                isSaving = false
                                if (result.isSuccess) {
                                    onDismiss()
                                } else {
                                    saveError = result.exceptionOrNull()?.localizedMessage
                                        ?: "Failed to save to Firestore. Check your connection and admin permissions."
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.testTag("admin_edit_save_btn")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("Saving…")
                } else {
                    Text(if (isEdit) "Save Changes" else "Save Listing")
                }
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isSaving,
                onClick = onDismiss
            ) { Text("Cancel") }
        }
    )
}
