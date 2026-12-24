package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Restore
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AuthorizationStatus
import com.example.data.model.BhkType
import com.example.data.model.FurnishingStatus
import com.example.data.model.HistoricalDataStatus
import com.example.data.model.IndiaFormatting
import com.example.data.model.IndiaGeoData
import com.example.data.model.ListingDraftData
import com.example.data.model.ListingStatus
import com.example.data.model.OccupancyType
import com.example.data.model.PropertyCategory
import com.example.data.model.PropertyEntity
import com.example.data.model.RoomSharingType
import com.example.data.model.UserProfileEntity
import com.example.data.model.UserRole
import com.example.data.model.VerificationStatus
import com.example.data.remote.AiUiState
import com.example.data.remote.safeEnumValue
import com.example.ui.components.InfoNoticeBanner
import com.example.ui.components.PropertyPhoto
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalAppStrings
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private fun saveCapturedBitmapToCache(context: Context, bitmap: Bitmap): String? {
    return try {
        val file = File(context.cacheDir, "capture_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
        }
        Uri.fromFile(file).toString()
    } catch (_: Exception) {
        null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostListingScreen(
    activeUser: UserProfileEntity?,
    existingProperty: PropertyEntity? = null,
    prefillTemplate: PropertyEntity? = null,
    savedDraft: ListingDraftData? = null,
    aiDescriptionState: AiUiState<String> = AiUiState.Idle,
    onBack: () -> Unit,
    onAutosaveDraft: (ListingDraftData) -> Unit = {},
    onDiscardDraft: () -> Unit = {},
    onGenerateAiDescription: (
        title: String,
        category: PropertyCategory,
        city: String,
        locality: String,
        carpetAreaSqFt: Int,
        monthlyRentInr: Long,
        furnishingLabel: String,
        floorLabel: String,
        parkingSpaces: Int,
        possessionDate: String,
        amenities: String,
        extraSpecs: String,
        bhkType: BhkType,
        bathrooms: Int,
        hasAc: Boolean,
        hasKitchen: Boolean,
        occupancyType: OccupancyType
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onResetAiDescription: () -> Unit = {},
    onSaveListing: (PropertyEntity) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val seed = existingProperty ?: prefillTemplate
    val isNewBlankListing = existingProperty == null && prefillTemplate == null

    val stepTitles = listOf(
        "1. Home Type",
        "2. Location",
        "3. Specs & Rent",
        "4. Photos",
        "5. Review & Publish"
    )
    var currentStep by remember { mutableIntStateOf(0) }
    var draftPromptDismissed by remember { mutableStateOf(false) }

    val defaultCat = seed?.category ?: if (activeUser?.role == UserRole.PG_HOSTEL_OPERATOR) {
        PropertyCategory.PG_COLIVING
    } else {
        PropertyCategory.RESIDENTIAL_FLAT
    }

    var isCommercialVertical by remember { mutableStateOf(defaultCat.isCommercial) }
    var title by remember { mutableStateOf(seed?.title ?: "") }
    var category by remember { mutableStateOf(defaultCat) }
    var bhkType by remember { mutableStateOf(seed?.bhkType ?: BhkType.BHK_2) }
    var bathroomsText by remember { mutableStateOf((seed?.bathrooms ?: 2).toString()) }
    var occupancyType by remember { mutableStateOf(seed?.occupancyType ?: OccupancyType.ANY) }
    var roomSharingType by remember { mutableStateOf(seed?.roomSharingType ?: RoomSharingType.ENTIRE_HOME) }
    var hasAc by remember { mutableStateOf(seed?.hasAc ?: true) }
    var hasKitchen by remember { mutableStateOf(seed?.hasKitchen ?: true) }
    var tenantPreference by remember { mutableStateOf(seed?.tenantPreference ?: "") }
    var description by remember { mutableStateOf(seed?.description ?: "") }
    var city by remember { mutableStateOf(seed?.city ?: activeUser?.city?.ifBlank { "Bengaluru" } ?: "Bengaluru") }
    var state by remember { mutableStateOf(seed?.state ?: activeUser?.state?.ifBlank { "Karnataka" } ?: "Karnataka") }
    var locality by remember { mutableStateOf(seed?.locality ?: "") }
    var address by remember { mutableStateOf(seed?.address ?: "") }
    var pinCode by remember { mutableStateOf(seed?.pinCode ?: "560038") }
    var latText by remember { mutableStateOf((seed?.latitude ?: 12.9716).toString()) }
    var lonText by remember { mutableStateOf((seed?.longitude ?: 77.5946).toString()) }
    var showAdvancedCoords by remember { mutableStateOf(false) }
    var carpetArea by remember { mutableStateOf(seed?.carpetAreaSqFt?.toString() ?: "") }
    var builtUpArea by remember { mutableStateOf(seed?.builtUpAreaSqFt?.toString() ?: "") }
    var monthlyRent by remember { mutableStateOf(seed?.monthlyRentInr?.toString() ?: "") }
    var deposit by remember { mutableStateOf(seed?.securityDepositInr?.toString() ?: "") }
    var maintenance by remember { mutableStateOf(seed?.maintenanceInr?.toString() ?: "0") }
    var floorLabel by remember { mutableStateOf(seed?.floorLabel ?: "2nd Floor") }
    var furnishing by remember { mutableStateOf(seed?.furnishingStatus ?: FurnishingStatus.SEMI_FURNISHED) }
    var parking by remember { mutableStateOf(seed?.parkingSpaces?.toString() ?: "1") }
    var possession by remember { mutableStateOf(seed?.possessionDate ?: "Immediate") }
    var brokerageTerms by remember {
        mutableStateOf(
            seed?.brokerageTerms ?: if (activeUser?.role == UserRole.OWNER || activeUser?.role == UserRole.PG_HOSTEL_OPERATOR) {
                "Zero Brokerage"
            } else {
                "1 Month Rent"
            }
        )
    }
    var amenities by remember { mutableStateOf(seed?.amenitiesCsv ?: "Power Backup,24/7 Water,CCTV Security,Wi-Fi") }
    var videoUrl by remember { mutableStateOf(seed?.videoUrl ?: "") }
    var authStatus by remember {
        mutableStateOf(
            seed?.authorizationStatus ?: if (activeUser?.role == UserRole.OWNER) {
                AuthorizationStatus.OWNER_AUTHORIZED
            } else {
                AuthorizationStatus.DIRECT_BROKER
            }
        )
    }
    var pickedPhotoUris by remember {
        mutableStateOf(
            seed?.photoRefsCsv?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }
                ?: emptyList()
        )
    }

    // Commercial optional category-specific attributes
    var clearHeight by remember { mutableStateOf(seed?.clearHeightFt?.takeIf { it > 0 }?.toString() ?: "30") }
    var loadingDocks by remember { mutableStateOf(seed?.loadingDocks?.takeIf { it > 0 }?.toString() ?: "4") }
    var truckAccess by remember { mutableStateOf(seed?.truckAccess ?: "40-ft Container") }
    var powerLoad by remember { mutableStateOf(seed?.powerLoadKw?.takeIf { it > 0 }?.toString() ?: "100") }
    var zoning by remember { mutableStateOf(seed?.industrialZoning ?: "MIDC / KIADB Industrial") }
    var water by remember { mutableStateOf(seed?.waterAvailability ?: "24x7 Supply") }
    var liftAvailable by remember { mutableStateOf(seed?.liftAvailable ?: true) }
    var powerBackup by remember { mutableStateOf(seed?.powerBackup ?: "DG Power Backup") }
    var frontageFt by remember { mutableStateOf(seed?.frontageFt?.takeIf { it > 0 }?.toString() ?: "25") }
    var roadWidthFt by remember { mutableStateOf(seed?.roadWidthFt?.takeIf { it > 0 }?.toString() ?: "60") }
    var signagePermitted by remember { mutableStateOf(seed?.signagePermitted ?: true) }

    var errorMsg by remember { mutableStateOf<String?>(null) }

    val voiceDescLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                description = if (description.isBlank()) spoken else "${description.trim()}\n$spoken"
            }
        }
    }

    BackHandler(enabled = currentStep > 0) {
        currentStep -= 1
        errorMsg = null
    }

    LaunchedEffect(
        currentStep, title, category, bhkType, bathroomsText, occupancyType, roomSharingType,
        hasAc, hasKitchen, liftAvailable, tenantPreference, description, city, state, locality,
        address, pinCode, carpetArea, builtUpArea, monthlyRent, deposit, maintenance, floorLabel,
        furnishing, parking, possession, brokerageTerms, amenities, videoUrl, authStatus, pickedPhotoUris
    ) {
        if (isNewBlankListing && (title.isNotBlank() || locality.isNotBlank() || carpetArea.isNotBlank() || monthlyRent.isNotBlank())) {
            onAutosaveDraft(
                ListingDraftData(
                    stepIndex = currentStep,
                    title = title,
                    categoryName = category.name,
                    bhkTypeName = bhkType.name,
                    bathrooms = bathroomsText,
                    occupancyTypeName = occupancyType.name,
                    roomSharingTypeName = roomSharingType.name,
                    hasAc = hasAc,
                    hasKitchen = hasKitchen,
                    liftAvailable = liftAvailable,
                    tenantPreference = tenantPreference,
                    description = description,
                    city = city,
                    state = state,
                    locality = locality,
                    address = address,
                    pinCode = pinCode,
                    latText = latText,
                    lonText = lonText,
                    carpetArea = carpetArea,
                    builtUpArea = builtUpArea,
                    monthlyRent = monthlyRent,
                    deposit = deposit,
                    maintenance = maintenance,
                    floorLabel = floorLabel,
                    furnishingName = furnishing.name,
                    parking = parking,
                    possession = possession,
                    brokerageTerms = brokerageTerms,
                    amenities = amenities,
                    videoUrl = videoUrl,
                    authStatusName = authStatus.name,
                    photoUrisCsv = pickedPhotoUris.joinToString(",")
                )
            )
        }
    }

    LaunchedEffect(aiDescriptionState) {
        when (aiDescriptionState) {
            is AiUiState.Streaming -> if (aiDescriptionState.partialText.isNotBlank()) {
                description = aiDescriptionState.partialText
            }
            is AiUiState.Success -> {
                description = aiDescriptionState.data
                onResetAiDescription()
            }
            else -> Unit
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isNotEmpty()) {
            pickedPhotoUris = (pickedPhotoUris + uris.map { it.toString() }).distinct().take(5)
        }
    }

    val cameraPreviewLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            saveCapturedBitmapToCache(context, bitmap)?.let { uriStr ->
                pickedPhotoUris = (pickedPhotoUris + uriStr).distinct().take(5)
            }
        }
    }

    fun validateCurrentStep(): Boolean {
        errorMsg = when (currentStep) {
            0 -> if (title.trim().length < 5) "Please enter a clear title (at least 5 characters)." else null
            1 -> when {
                locality.isBlank() || address.isBlank() -> "Locality and street address are required."
                !IndiaFormatting.isValidIndianPinCode(pinCode) -> "Enter a valid 6-digit Indian PIN code."
                else -> null
            }
            2 -> when {
                (carpetArea.toIntOrNull() ?: 0) <= 0 -> "Enter a valid carpet area in sq.ft."
                (monthlyRent.toLongOrNull() ?: 0L) <= 0L -> "Enter a valid monthly rent in INR."
                else -> null
            }
            else -> null
        }
        return errorMsg == null
    }

    fun buildEntity(status: ListingStatus): PropertyEntity? {
        val carpet = carpetArea.toIntOrNull()
        val builtUp = builtUpArea.toIntOrNull() ?: carpet
        val rent = monthlyRent.toLongOrNull()
        val dep = deposit.toLongOrNull() ?: ((rent ?: 0L) * if (category.isResidential) 2L else 6L)
        val maint = maintenance.toLongOrNull() ?: 0L
        val park = parking.toIntOrNull() ?: 0
        when {
            title.trim().length < 5 -> { errorMsg = "Enter a descriptive listing title (min 5 characters)."; return null }
            locality.isBlank() || address.isBlank() -> { errorMsg = "Locality and street address are required."; return null }
            !IndiaFormatting.isValidIndianPinCode(pinCode) -> { errorMsg = "Enter a valid 6-digit Indian PIN code."; return null }
            carpet == null || carpet <= 0 -> { errorMsg = "Enter a valid carpet area in sq.ft."; return null }
            rent == null || rent <= 0 -> { errorMsg = "Enter a valid monthly rent in INR."; return null }
        }
        errorMsg = null
        val user = activeUser
        val maskedPhone = if (user != null && user.phone.length >= 5) {
            "+91 ${user.phone.take(5)} •••••"
        } else {
            "+91 98200 •••••"
        }
        val finalPhotos = if (pickedPhotoUris.isNotEmpty()) {
            pickedPhotoUris.joinToString(",")
        } else {
            when (category) {
                PropertyCategory.RESIDENTIAL_FLAT, PropertyCategory.STUDIO_APARTMENT -> "drawable:img_residential_flat"
                PropertyCategory.INDEPENDENT_HOUSE -> "drawable:img_independent_house"
                PropertyCategory.PG_COLIVING, PropertyCategory.HOSTEL, PropertyCategory.SINGLE_ROOM -> "drawable:img_pg_hostel"
                PropertyCategory.SHARED_ROOM, PropertyCategory.FLATMATE_SHARE, PropertyCategory.COLIVING -> "drawable:img_flatmate_coliving"
                PropertyCategory.WAREHOUSE, PropertyCategory.INDUSTRIAL_SHED, PropertyCategory.FACTORY -> "drawable:img_warehouse_logistics"
                PropertyCategory.RETAIL_SHOP, PropertyCategory.SHOWROOM, PropertyCategory.HOSPITALITY -> "drawable:img_retail_showroom"
                else -> "drawable:img_office_space"
            }
        }
        return PropertyEntity(
            id = existingProperty?.id ?: "prop_${UUID.randomUUID().toString().take(8)}",
            ownerUserId = existingProperty?.ownerUserId ?: user?.id ?: "owner_1",
            agencyId = existingProperty?.agencyId ?: user?.agencyId ?: "",
            title = title.trim(),
            category = category,
            description = description.ifBlank { "$title located in $locality, $city." }.trim(),
            state = state.trim(),
            city = city.trim(),
            locality = locality.trim(),
            address = address.trim(),
            pinCode = pinCode.trim(),
            latitude = latText.toDoubleOrNull() ?: 12.9716,
            longitude = lonText.toDoubleOrNull() ?: 77.5946,
            carpetAreaSqFt = carpet!!,
            builtUpAreaSqFt = builtUp ?: carpet,
            monthlyRentInr = rent!!,
            securityDepositInr = dep,
            maintenanceInr = maint,
            floorLabel = floorLabel.trim(),
            furnishingStatus = furnishing,
            parkingSpaces = park,
            possessionDate = possession.trim(),
            brokerageTerms = brokerageTerms.trim(),
            amenitiesCsv = amenities.trim(),
            photoRefsCsv = finalPhotos,
            videoUrl = videoUrl.trim(),
            brokerName = existingProperty?.brokerName ?: user?.fullName ?: "Property Host",
            brokerPhoneMasked = existingProperty?.brokerPhoneMasked ?: maskedPhone,
            authorizationStatus = authStatus,
            listingStatus = status,
            availabilityConfirmedAt = System.currentTimeMillis(),
            isVerifiedBroker = user?.verificationStatus == VerificationStatus.VERIFIED,
            bhkType = if (category.isResidential) bhkType else BhkType.NOT_APPLICABLE,
            bathrooms = (bathroomsText.toIntOrNull() ?: 1).coerceIn(1, 10),
            occupancyType = occupancyType,
            roomSharingType = roomSharingType,
            hasAc = hasAc,
            hasKitchen = hasKitchen,
            tenantPreference = tenantPreference.trim(),
            historicalStatus = HistoricalDataStatus.FRESH_CONFIRMED,
            clearHeightFt = clearHeight.toIntOrNull() ?: 0,
            loadingDocks = loadingDocks.toIntOrNull() ?: 0,
            truckAccess = truckAccess,
            powerLoadKw = powerLoad.toIntOrNull() ?: 0,
            industrialZoning = zoning,
            waterAvailability = water,
            liftAvailable = liftAvailable,
            powerBackup = powerBackup,
            frontageFt = frontageFt.toIntOrNull() ?: 0,
            roadWidthFt = roadWidthFt.toIntOrNull() ?: 0,
            signagePermitted = signagePermitted,
            createdAt = existingProperty?.createdAt ?: System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (existingProperty == null) "List Property (${currentStep + 1}/5)" else "Edit Listing (${currentStep + 1}/5)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = stepTitles[currentStep],
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (currentStep > 0) {
                            currentStep -= 1
                            errorMsg = null
                        } else {
                            onBack()
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LinearProgressIndicator(
                progress = { (currentStep + 1) / 5f },
                modifier = Modifier.fillMaxWidth()
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(stepTitles.indices.toList()) { idx ->
                    FilterChip(
                        selected = currentStep == idx,
                        onClick = {
                            if (idx <= currentStep || validateCurrentStep()) {
                                currentStep = idx
                            }
                        },
                        label = { Text(stepTitles[idx]) },
                        modifier = Modifier.testTag("wizard_step_$idx")
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Draft Recovery Banner
                if (isNewBlankListing && !draftPromptDismissed && savedDraft != null && title.isBlank()) {
                    item {
                        Card(
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.Restore, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Resume Unfinished Draft", style = MaterialTheme.typography.titleSmall)
                                }
                                Text(
                                    text = "${savedDraft.title.ifBlank { "Untitled Listing" }} • ${savedDraft.city} (saved ${IndiaFormatting.formatIstDateTime(savedDraft.savedAtMillis)})",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            title = savedDraft.title
                                            val restoredCat = safeEnumValue(savedDraft.categoryName, PropertyCategory.RESIDENTIAL_FLAT)
                                            category = restoredCat
                                            isCommercialVertical = restoredCat.isCommercial
                                            bhkType = safeEnumValue(savedDraft.bhkTypeName, BhkType.BHK_2)
                                            bathroomsText = savedDraft.bathrooms
                                            occupancyType = safeEnumValue(savedDraft.occupancyTypeName, OccupancyType.ANY)
                                            roomSharingType = safeEnumValue(savedDraft.roomSharingTypeName, RoomSharingType.ENTIRE_HOME)
                                            hasAc = savedDraft.hasAc
                                            hasKitchen = savedDraft.hasKitchen
                                            liftAvailable = savedDraft.liftAvailable
                                            tenantPreference = savedDraft.tenantPreference
                                            description = savedDraft.description
                                            city = savedDraft.city
                                            state = savedDraft.state
                                            locality = savedDraft.locality
                                            address = savedDraft.address
                                            pinCode = savedDraft.pinCode
                                            latText = savedDraft.latText
                                            lonText = savedDraft.lonText
                                            carpetArea = savedDraft.carpetArea
                                            builtUpArea = savedDraft.builtUpArea
                                            monthlyRent = savedDraft.monthlyRent
                                            deposit = savedDraft.deposit
                                            maintenance = savedDraft.maintenance
                                            floorLabel = savedDraft.floorLabel
                                            furnishing = safeEnumValue(savedDraft.furnishingName, FurnishingStatus.SEMI_FURNISHED)
                                            parking = savedDraft.parking
                                            possession = savedDraft.possession
                                            brokerageTerms = savedDraft.brokerageTerms
                                            amenities = savedDraft.amenities
                                            videoUrl = savedDraft.videoUrl
                                            authStatus = safeEnumValue(savedDraft.authStatusName, AuthorizationStatus.OWNER_AUTHORIZED)
                                            pickedPhotoUris = savedDraft.photoUrisCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                                            currentStep = savedDraft.stepIndex.coerceIn(0, 4)
                                            draftPromptDismissed = true
                                        },
                                        modifier = Modifier.testTag("restore_draft_button")
                                    ) { Text("Restore Draft") }
                                    TextButton(onClick = {
                                        onDiscardDraft()
                                        draftPromptDismissed = true
                                    }) { Text("Discard") }
                                }
                            }
                        }
                    }
                }

                when (currentStep) {
                    // STEP 1: PROPERTY TYPE & CONFIGURATION
                    0 -> {
                        item {
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                SegmentedButton(
                                    selected = !isCommercialVertical,
                                    onClick = {
                                        isCommercialVertical = false
                                        if (category.isCommercial) category = PropertyCategory.RESIDENTIAL_FLAT
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                                ) { Text("Residential Home / PG") }
                                SegmentedButton(
                                    selected = isCommercialVertical,
                                    onClick = {
                                        isCommercialVertical = true
                                        if (category.isResidential) {
                                            category = PropertyCategory.OFFICE_SPACE
                                            bhkType = BhkType.NOT_APPLICABLE
                                        }
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                                ) { Text("Commercial Space") }
                            }
                        }
                        item {
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = { Text("Listing Headline *") },
                                placeholder = {
                                    Text(if (!isCommercialVertical) "e.g. Sunlit 2BHK Flat near Indiranagar Metro" else "e.g. Grade-A Office in Lower Parel")
                                },
                                modifier = Modifier.fillMaxWidth().testTag("listing_title_input"),
                                singleLine = true
                            )
                        }
                        item {
                            val categories = if (isCommercialVertical) {
                                PropertyCategory.commercialCategories
                            } else {
                                PropertyCategory.residentialCategories
                            }
                            Text("Category *", style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(categories) { cat ->
                                    FilterChip(
                                        selected = category == cat,
                                        onClick = { category = cat },
                                        label = { Text(cat.label) }
                                    )
                                }
                            }
                        }
                        if (!isCommercialVertical) {
                            item {
                                Text("BHK / Unit Configuration", style = MaterialTheme.typography.labelLarge)
                                Spacer(Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(BhkType.entries) { bhk ->
                                        FilterChip(
                                            selected = bhkType == bhk,
                                            onClick = { bhkType = bhk },
                                            label = { Text(bhk.label) }
                                        )
                                    }
                                }
                            }
                            item {
                                Text("Sharing & Resident Preference", style = MaterialTheme.typography.labelLarge)
                                Spacer(Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(RoomSharingType.entries) { rt ->
                                        FilterChip(
                                            selected = roomSharingType == rt,
                                            onClick = { roomSharingType = rt },
                                            label = { Text(rt.shortLabel) }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(OccupancyType.entries) { occ ->
                                        FilterChip(
                                            selected = occupancyType == occ,
                                            onClick = { occupancyType = occ },
                                            label = { Text(occ.shortLabel) }
                                        )
                                    }
                                }
                            }
                        }
                        item {
                            Text("Authorization / Ownership Status *", style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(AuthorizationStatus.entries) { st ->
                                    FilterChip(
                                        selected = authStatus == st,
                                        onClick = { authStatus = st },
                                        label = { Text(st.label) }
                                    )
                                }
                            }
                        }
                    }

                    // STEP 2: LOCATION
                    1 -> {
                        item {
                            Text("City & Micro-Market *", style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(IndiaGeoData.majorCities) { c ->
                                    FilterChip(
                                        selected = city.equals(c, true),
                                        onClick = {
                                            city = c
                                            state = IndiaGeoData.cityToState[c] ?: state
                                        },
                                        label = { Text(c) }
                                    )
                                }
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = locality,
                                    onValueChange = { locality = it },
                                    label = { Text("Locality / Area *") },
                                    placeholder = { Text("e.g. Indiranagar, Powai") },
                                    modifier = Modifier.weight(1f).testTag("listing_locality_input"),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = pinCode,
                                    onValueChange = { pinCode = it.filter(Char::isDigit).take(6) },
                                    label = { Text("PIN Code *") },
                                    modifier = Modifier.weight(0.7f),
                                    singleLine = true
                                )
                            }
                        }
                        item {
                            OutlinedTextField(
                                value = address,
                                onValueChange = { address = it },
                                label = { Text("Street / Society / Building Address *") },
                                modifier = Modifier.fillMaxWidth().testTag("listing_address_input"),
                                singleLine = true
                            )
                        }
                        item {
                            TextButton(onClick = { showAdvancedCoords = !showAdvancedCoords }) {
                                Text("Optional Map Coordinates")
                                Icon(
                                    if (showAdvancedCoords) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    contentDescription = null
                                )
                            }
                            if (showAdvancedCoords) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = latText,
                                        onValueChange = { latText = it },
                                        label = { Text("Latitude") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = lonText,
                                        onValueChange = { lonText = it },
                                        label = { Text("Longitude") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                }
                            }
                        }
                    }

                    // STEP 3: RENT, SPECS & AI DESCRIPTION
                    2 -> {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = carpetArea,
                                    onValueChange = { carpetArea = it.filter(Char::isDigit) },
                                    label = { Text("Carpet Area (sq.ft.) *") },
                                    modifier = Modifier.weight(1f).testTag("listing_area_input"),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = builtUpArea,
                                    onValueChange = { builtUpArea = it.filter(Char::isDigit) },
                                    label = { Text("Built-up (sq.ft.)") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = monthlyRent,
                                    onValueChange = { monthlyRent = it.filter(Char::isDigit) },
                                    label = { Text("Monthly Rent (₹) *") },
                                    supportingText = {
                                        val amt = monthlyRent.toLongOrNull() ?: 0L
                                        if (amt > 0L) Text(IndiaFormatting.formatInr(amt))
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f).testTag("listing_rent_input"),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = deposit,
                                    onValueChange = { deposit = it.filter(Char::isDigit) },
                                    label = { Text("Security Deposit (₹)") },
                                    supportingText = {
                                        val amt = deposit.toLongOrNull() ?: 0L
                                        if (amt > 0L) Text(IndiaFormatting.formatInr(amt))
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = maintenance,
                                    onValueChange = { maintenance = it.filter(Char::isDigit) },
                                    label = { Text("Maintenance (₹/mo)") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = bathroomsText,
                                    onValueChange = { bathroomsText = it.filter(Char::isDigit) },
                                    label = { Text("Bathrooms") },
                                    modifier = Modifier.weight(0.7f),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = parking,
                                    onValueChange = { parking = it.filter(Char::isDigit) },
                                    label = { Text("Parking") },
                                    modifier = Modifier.weight(0.7f),
                                    singleLine = true
                                )
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = floorLabel,
                                    onValueChange = { floorLabel = it },
                                    label = { Text("Floor") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = possession,
                                    onValueChange = { possession = it },
                                    label = { Text("Available From") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("Furnishing Status", style = MaterialTheme.typography.labelLarge)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(FurnishingStatus.entries) { f ->
                                    FilterChip(
                                        selected = furnishing == f,
                                        onClick = { furnishing = f },
                                        label = { Text(f.label) }
                                    )
                                }
                            }
                        }
                        item {
                            Text("Brokerage Terms", style = MaterialTheme.typography.labelLarge)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(listOf("Zero Brokerage", "15 Days Rent", "1 Month Rent")) { term ->
                                    FilterChip(
                                        selected = brokerageTerms.equals(term, true),
                                        onClick = { brokerageTerms = term },
                                        label = { Text(term) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = brokerageTerms,
                                onValueChange = { brokerageTerms = it },
                                label = { Text("Brokerage Terms") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                        }
                        if (!isCommercialVertical) {
                            item {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = hasAc, onCheckedChange = { hasAc = it })
                                    Text("Air Conditioning (AC)")
                                    Spacer(Modifier.width(12.dp))
                                    Checkbox(checked = hasKitchen, onCheckedChange = { hasKitchen = it })
                                    Text("Kitchen Access")
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = liftAvailable, onCheckedChange = { liftAvailable = it })
                                    Text("Passenger Lift Available")
                                }
                                OutlinedTextField(
                                    value = tenantPreference,
                                    onValueChange = { tenantPreference = it },
                                    label = { Text("Tenant Preferences (optional)") },
                                    placeholder = { Text("e.g. Families or working professionals, pets allowed") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                            }
                        } else if (category in listOf(PropertyCategory.WAREHOUSE, PropertyCategory.INDUSTRIAL_SHED, PropertyCategory.FACTORY)) {
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(value = clearHeight, onValueChange = { clearHeight = it.filter(Char::isDigit) }, label = { Text("Clear Height (ft)") }, modifier = Modifier.weight(1f), singleLine = true)
                                    OutlinedTextField(value = loadingDocks, onValueChange = { loadingDocks = it.filter(Char::isDigit) }, label = { Text("Loading Docks") }, modifier = Modifier.weight(1f), singleLine = true)
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(value = powerLoad, onValueChange = { powerLoad = it.filter(Char::isDigit) }, label = { Text("Power Load (kW)") }, modifier = Modifier.weight(1f), singleLine = true)
                                    OutlinedTextField(value = truckAccess, onValueChange = { truckAccess = it }, label = { Text("Truck Access") }, modifier = Modifier.weight(1f), singleLine = true)
                                }
                            }
                        } else if (category in listOf(PropertyCategory.RETAIL_SHOP, PropertyCategory.SHOWROOM, PropertyCategory.HOSPITALITY)) {
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(value = frontageFt, onValueChange = { frontageFt = it.filter(Char::isDigit) }, label = { Text("Frontage (ft)") }, modifier = Modifier.weight(1f), singleLine = true)
                                    OutlinedTextField(value = roadWidthFt, onValueChange = { roadWidthFt = it.filter(Char::isDigit) }, label = { Text("Road Width (ft)") }, modifier = Modifier.weight(1f), singleLine = true)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = signagePermitted, onCheckedChange = { signagePermitted = it })
                                    Text("Fascia / illuminated signage permitted")
                                }
                            }
                        } else {
                            item {
                                OutlinedTextField(value = powerBackup, onValueChange = { powerBackup = it }, label = { Text("Power Backup") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = liftAvailable, onCheckedChange = { liftAvailable = it })
                                    Text("Passenger / Service Lift Available")
                                }
                            }
                        }

                        item {
                            OutlinedTextField(
                                value = amenities,
                                onValueChange = { amenities = it },
                                label = { Text("Amenities (comma-separated)") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                        }

                        item {
                            val isGenerating = aiDescriptionState is AiUiState.Loading || aiDescriptionState is AiUiState.Streaming
                            Card(
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.25f))
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(strings.aiHelperTitle, style = MaterialTheme.typography.titleSmall)
                                        OutlinedButton(
                                            enabled = !isGenerating && (carpetArea.toIntOrNull() ?: 0) > 0 && (monthlyRent.toLongOrNull() ?: 0L) > 0L,
                                            onClick = {
                                                val extra = when (category) {
                                                    PropertyCategory.WAREHOUSE, PropertyCategory.INDUSTRIAL_SHED, PropertyCategory.FACTORY ->
                                                        "Clear height ${clearHeight}ft, $loadingDocks docks, $powerLoad kW, $truckAccess"
                                                    PropertyCategory.RETAIL_SHOP, PropertyCategory.SHOWROOM, PropertyCategory.HOSPITALITY ->
                                                        "Frontage ${frontageFt}ft, road width ${roadWidthFt}ft"
                                                    else -> "Lift: ${if (liftAvailable) "Yes" else "No"}, Brokerage: $brokerageTerms"
                                                }
                                                onGenerateAiDescription(
                                                    title.ifBlank { "${category.label} in $locality" },
                                                    category,
                                                    city,
                                                    locality,
                                                    carpetArea.toIntOrNull() ?: 900,
                                                    monthlyRent.toLongOrNull() ?: 25000L,
                                                    furnishing.label,
                                                    floorLabel,
                                                    parking.toIntOrNull() ?: 0,
                                                    possession,
                                                    amenities,
                                                    extra,
                                                    if (category.isResidential) bhkType else BhkType.NOT_APPLICABLE,
                                                    bathroomsText.toIntOrNull() ?: 1,
                                                    hasAc,
                                                    hasKitchen,
                                                    occupancyType
                                                )
                                            },
                                            modifier = Modifier.testTag("ai_generate_description_btn")
                                        ) {
                                            if (isGenerating) {
                                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                                Spacer(Modifier.width(6.dp))
                                                Text("Drafting...")
                                            } else {
                                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Draft with Gemini AI")
                                            }
                                        }
                                    }
                                    Text(
                                        text = strings.reviewNotice,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (aiDescriptionState is AiUiState.Error) {
                                        Text(aiDescriptionState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Type or dictate in English / Hindi / Hinglish",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    onClick = {
                                        val launched = runCatching {
                                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Describe rooms, rent, deposit, locality & rules")
                                            }
                                            voiceDescLauncher.launch(intent)
                                        }.isSuccess
                                        if (!launched) {
                                            errorMsg = "Voice input is not available on this device. Please type your description."
                                        }
                                    },
                                    modifier = Modifier.testTag("listing_voice_desc_button")
                                ) {
                                    Icon(Icons.Outlined.Mic, contentDescription = "Dictate description", modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.speakLabel)
                                }
                            }
                            OutlinedTextField(
                                value = description,
                                onValueChange = { description = it },
                                label = { Text("Property Description (Editable) *") },
                                minLines = 4,
                                modifier = Modifier.fillMaxWidth().testTag("listing_description_input")
                            )
                        }
                    }

                    // STEP 4: PHOTOGRAPHS & VIDEO
                    3 -> {
                        item {
                            Text("Add real photographs of the home, room, or building using Gallery or Camera.", style = MaterialTheme.typography.bodyMedium)
                        }
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.weight(1f).testTag("pick_gallery_photo_btn")
                                ) {
                                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Gallery")
                                }
                                OutlinedButton(
                                    onClick = { cameraPreviewLauncher.launch(null) },
                                    modifier = Modifier.weight(1f).testTag("capture_camera_photo_btn")
                                ) {
                                    Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Camera")
                                }
                            }
                        }
                        if (pickedPhotoUris.isNotEmpty()) {
                            item {
                                Text("${pickedPhotoUris.size} photograph(s) selected", style = MaterialTheme.typography.labelMedium)
                                Spacer(Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(pickedPhotoUris) { uri ->
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            PropertyPhoto(
                                                photoRef = uri,
                                                category = category,
                                                contentDescription = "Selected property photo",
                                                modifier = Modifier.size(104.dp).clip(MaterialTheme.shapes.small)
                                            )
                                            TextButton(onClick = { pickedPhotoUris = pickedPhotoUris - uri }) {
                                                Text("Remove")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            OutlinedTextField(
                                value = videoUrl,
                                onValueChange = { videoUrl = it },
                                label = { Text("Walkthrough Video Link (optional)") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                        }
                        item {
                            val checks = listOf(
                                "3+ real photos recommended (${pickedPhotoUris.size}/3)" to (pickedPhotoUris.size >= 3),
                                "At least 1 photo added" to pickedPhotoUris.isNotEmpty(),
                                "Valid 6-digit Indian PIN code" to IndiaFormatting.isValidIndianPinCode(pinCode),
                                "Rent & deposit specified" to ((monthlyRent.toLongOrNull() ?: 0L) > 0L && (deposit.toLongOrNull() ?: -1L) >= 0L),
                                "Brokerage terms clearly stated" to brokerageTerms.isNotBlank(),
                                "Clear description (30+ chars)" to (description.trim().length >= 30)
                            )
                            val passedCount = checks.count { it.second }
                            Card(
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth().testTag("listing_completeness_card")
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Listing Completeness Check ($passedCount/${checks.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Note: Local device photos preview locally; cloud image hosting is needed for other users to view uploaded photos.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    checks.forEach { (label, done) ->
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Icon(
                                                imageVector = if (done) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                                contentDescription = null,
                                                tint = if (done) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(label, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // STEP 5: REVIEW & PUBLISH
                    4 -> {
                        item {
                            InfoNoticeBanner("Duplicate check runs automatically on city, locality, category, area, and rent before publishing.")
                        }
                        item {
                            Card(
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        StatusPill(category.label, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                        if (!isCommercialVertical && bhkType != BhkType.NOT_APPLICABLE) {
                                            StatusPill(bhkType.label, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                                        }
                                    }
                                    Text(title.ifBlank { "Untitled Listing" }, style = MaterialTheme.typography.titleLarge)
                                    Text("$locality, $city ($pinCode)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    HorizontalDivider()
                                    val rentLong = monthlyRent.toLongOrNull() ?: 0L
                                    val areaInt = carpetArea.toIntOrNull() ?: 0
                                    Text("Rent: ${IndiaFormatting.formatInr(rentLong)} / month", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("Carpet Area: $areaInt sq.ft. • Furnishing: ${furnishing.label} • Bathrooms: $bathroomsText", style = MaterialTheme.typography.bodySmall)
                                    Text("Brokerage: $brokerageTerms • Sharing: ${roomSharingType.label} • ${occupancyType.shortLabel}", style = MaterialTheme.typography.bodySmall)
                                    if (description.isNotBlank()) {
                                        HorizontalDivider()
                                        Text(description, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }

                if (errorMsg != null) {
                    item {
                        Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Surface(
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (currentStep > 0) {
                        OutlinedButton(
                            onClick = { currentStep -= 1; errorMsg = null },
                            modifier = Modifier.weight(1f)
                        ) { Text("Back") }
                    } else {
                        OutlinedButton(
                            onClick = { buildEntity(ListingStatus.DRAFT)?.let(onSaveListing) },
                            modifier = Modifier.weight(1f).testTag("save_draft_button")
                        ) { Text("Save Draft") }
                    }

                    if (currentStep < 4) {
                        Button(
                            onClick = {
                                if (validateCurrentStep()) {
                                    currentStep += 1
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("wizard_next_button")
                        ) { Text("Next") }
                    } else {
                        OutlinedButton(
                            onClick = { buildEntity(ListingStatus.DRAFT)?.let(onSaveListing) },
                            modifier = Modifier.weight(1f).testTag("save_draft_button")
                        ) { Text("Save Draft") }
                        Button(
                            onClick = { buildEntity(ListingStatus.ACTIVE)?.let(onSaveListing) },
                            modifier = Modifier.weight(1f).testTag("publish_listing_button")
                        ) { Text("Publish") }
                    }
                }
            }
        }
    }
}
