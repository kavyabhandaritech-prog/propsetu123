package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.data.model.BhkType
import com.example.data.model.HistoricalDataStatus
import com.example.data.model.IndiaFormatting
import com.example.data.model.PropertyCategory
import com.example.data.model.PropertyEntity
import com.example.data.model.SharedDuplicateChecker
import com.example.data.model.PropertyIntelligenceEngine
import com.example.data.model.PropertyPassportEventEntity
import com.example.data.model.UserProfileEntity
import com.example.data.model.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FreshnessBadge
import com.example.ui.components.InfoNoticeBanner
import com.example.ui.components.PropertyMapCanvas
import com.example.ui.components.PropertyPhoto
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifiedBrokerBadge
import com.example.ui.components.sharePropertyViaWhatsAppOrChooser
import com.example.ui.state.PendingAuthAction

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PropertyDetailScreen(
    property: PropertyEntity?,
    activeUser: UserProfileEntity?,
    allProperties: List<PropertyEntity> = emptyList(),
    passportEvents: List<PropertyPassportEventEntity> = emptyList(),
    isSaved: Boolean,
    isCompared: Boolean,
    showSqMeters: Boolean,
    isGuest: Boolean = false,
    onRequireAuth: (PendingAuthAction) -> Unit = {},
    onBack: () -> Unit,
    onRecordView: (String) -> Unit,
    onToggleSave: () -> Unit,
    onToggleCompare: () -> Unit,
    onToggleSqMeters: () -> Unit,
    onSubmitEnquiry: (PropertyEntity, String) -> Unit,
    onScheduleVisit: (PropertyEntity, String, String, String) -> Unit,
    onProposeCollaboration: (PropertyEntity, String, String, String) -> Unit,
    onReportListing: (PropertyEntity, String, String) -> Unit,
    onOpenLeaseIntelligence: () -> Unit = {},
    onOpenProperty: (String) -> Unit = {}
) {
    val context = LocalContext.current

    if (property == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Listing Details") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { innerPadding ->
            Box(Modifier.padding(innerPadding).padding(16.dp)) {
                EmptyStateCard(
                    title = "Listing Not Found",
                    description = "This rental listing may have been archived or removed."
                )
            }
        }
        return
    }

    LaunchedEffect(property.id) {
        onRecordView(property.id)
    }

    var showEnquiryDialog by remember { mutableStateOf(false) }
    var showVisitDialog by remember { mutableStateOf(false) }
    var showCollabDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }

    val photos = remember(property.photoRefsCsv) {
        property.photoRefsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            .ifEmpty { listOf("") }
    }
    val isZeroBrokerage = property.brokerageTerms.contains("zero", ignoreCase = true) ||
        property.brokerageTerms.contains("no brokerage", ignoreCase = true)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (property.bhkType != BhkType.NOT_APPLICABLE) {
                            "${property.bhkType.shortLabel} • ${property.category.shortLabel}"
                        } else property.category.shortLabel,
                        maxLines = 1
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { sharePropertyViaWhatsAppOrChooser(context, property) }) {
                        Icon(Icons.Outlined.Share, contentDescription = "Share property")
                    }
                    IconButton(onClick = onToggleCompare) {
                        Icon(
                            Icons.Outlined.CompareArrows,
                            contentDescription = "Compare",
                            tint = if (isCompared) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = {
                            if (isGuest) onRequireAuth(PendingAuthAction.SaveProperty(property.id))
                            else onToggleSave()
                        }
                    ) {
                        Icon(
                            if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = if (isSaved) "Saved" else "Save",
                            tint = if (isSaved) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = {
                            if (isGuest) onRequireAuth(PendingAuthAction.ReportListing(property.id))
                            else showReportDialog = true
                        }
                    ) {
                        Icon(Icons.Outlined.Flag, contentDescription = "Report listing")
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = {
                            if (isGuest) onRequireAuth(PendingAuthAction.EnquireProperty(property.id))
                            else showEnquiryDialog = true
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("detail_enquire_button")
                    ) {
                        Icon(Icons.Outlined.MailOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Contact")
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Box(modifier = Modifier.fillMaxWidth()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(photos) { ref ->
                            PropertyPhoto(
                                photoRef = ref,
                                category = property.category,
                                contentDescription = "${property.title} photograph",
                                targetWidthPx = 1080,
                                targetHeightPx = 675,
                                modifier = Modifier
                                    .width(320.dp)
                                    .height(220.dp)
                                    .clip(MaterialTheme.shapes.medium)
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 26.dp, bottom = 10.dp)
                    ) {
                        Text(
                            text = if (photos.size > 1) "${photos.size} Photos" else "1 Photo",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            if (property.id.startsWith("test_") || property.title.contains("[TEST DATA]")) {
                item {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        InfoNoticeBanner(
                            "[TEST DATA] Fictional sample listing for PropSetu search, filter, and UI testing. Phone numbers are synthetic and never synced to live production."
                        )
                    }
                }
            }

            if (property.historicalStatus == HistoricalDataStatus.HISTORICAL) {
                item {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        InfoNoticeBanner(
                            "Historical Archive Notice: Originally shared ${property.originalMessageDate.ifBlank { "over 30 days ago" }} (${property.sourceGroup.ifBlank { "Archive" }}). Hidden from public search until live availability is re-confirmed."
                        )
                    }
                }
            }

            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill(
                            text = property.category.label,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        if (property.bhkType != BhkType.NOT_APPLICABLE) {
                            StatusPill(
                                text = property.bhkType.label,
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            )
                        }
                        if (isZeroBrokerage) {
                            StatusPill(
                                text = "Zero Brokerage",
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        StatusPill(
                            text = property.listingStatus.label,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        FreshnessBadge(availabilityConfirmedAt = property.availabilityConfirmedAt)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(property.title, style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isGuest || property.pinCode.isBlank()) {
                                "${property.locality}, ${property.city}, ${property.state}"
                            } else {
                                "${property.locality}, ${property.city}, ${property.state} • PIN ${property.pinCode}"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(12.dp))

                    // At-a-Glance Highlights Grid (2 rows x 3 columns)
                    Card(
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                        modifier = Modifier.testTag("detail_highlights_grid")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SpecCell(
                                    label = "Configuration",
                                    value = if (property.bhkType != BhkType.NOT_APPLICABLE) property.bhkType.label else property.roomSharingType.shortLabel,
                                    modifier = Modifier.weight(1f)
                                )
                                SpecCell(
                                    label = "Carpet Area",
                                    value = if (property.carpetAreaSqFt > 0) IndiaFormatting.formatArea(property.carpetAreaSqFt, showSqMeters) else "Area not stated",
                                    modifier = Modifier.weight(1f)
                                )
                                SpecCell(
                                    label = "Furnishing",
                                    value = property.furnishingStatus.label.substringBefore("-"),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SpecCell(
                                    label = "Available",
                                    value = property.possessionDate.ifBlank { "Not stated" },
                                    modifier = Modifier.weight(1f)
                                )
                                SpecCell(
                                    label = "Parking",
                                    value = if (property.parkingSpaces > 0) "${property.parkingSpaces} Bay(s)" else "Not stated",
                                    modifier = Modifier.weight(1f)
                                )
                                SpecCell(
                                    label = "Brokerage",
                                    value = if (isZeroBrokerage) "Zero" else property.brokerageTerms.ifBlank { "Not stated" },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Card(
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            val rentBasis = SharedDuplicateChecker.detectRentBasis(property.description, property.title, property.category)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        if (rentBasis.shortLabel.isNotBlank()) "Monthly Rent (${rentBasis.shortLabel})" else "Monthly Rent",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = IndiaFormatting.formatInr(property.monthlyRentInr),
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (property.carpetAreaSqFt > 0) {
                                        Text(
                                            text = "≈ ₹${IndiaFormatting.rentPerSqFt(property.monthlyRentInr, property.carpetAreaSqFt)} / sq.ft.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (property.carpetAreaSqFt > 0) {
                                    TextButton(onClick = onToggleSqMeters) {
                                        Text(if (showSqMeters) "Show sq.ft." else "Show sq.m.")
                                    }
                                }
                            }
                            if (property.carpetAreaSqFt > 0 || property.builtUpAreaSqFt > 0) {
                                HorizontalDivider(Modifier.padding(vertical = 10.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    SpecCell(
                                        "Carpet Area",
                                        if (property.carpetAreaSqFt > 0) IndiaFormatting.formatArea(property.carpetAreaSqFt, showSqMeters) else "Area not stated",
                                        Modifier.weight(1f)
                                    )
                                    if (property.builtUpAreaSqFt > 0) {
                                        SpecCell("Built-up Area", IndiaFormatting.formatArea(property.builtUpAreaSqFt, showSqMeters), Modifier.weight(1f))
                                    }
                                }
                            }
                            HorizontalDivider(Modifier.padding(vertical = 10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                SpecCell(
                                    "Security Deposit",
                                    if (property.securityDepositInr > 0L) IndiaFormatting.formatInr(property.securityDepositInr) else "Not stated",
                                    Modifier.weight(1f)
                                )
                                SpecCell("Maintenance", if (property.maintenanceInr > 0) "${IndiaFormatting.formatInr(property.maintenanceInr)}/mo" else "Not stated", Modifier.weight(1f))
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))

                    val moveIn = remember(property) { IndiaFormatting.computeMoveInBreakdown(property) }
                    val freshness = remember(property.availabilityConfirmedAt) {
                        IndiaFormatting.evaluateFreshness(property.availabilityConfirmedAt)
                    }
                    Card(
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("move_in_cost_breakdown_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Estimated Move-In Cost",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                StatusPill(
                                    text = freshness.label,
                                    containerColor = when (freshness) {
                                        IndiaFormatting.FreshnessTier.FRESH -> MaterialTheme.colorScheme.tertiaryContainer
                                        IndiaFormatting.FreshnessTier.CONFIRMED -> MaterialTheme.colorScheme.secondaryContainer
                                        IndiaFormatting.FreshnessTier.NEEDS_RECONFIRM -> MaterialTheme.colorScheme.errorContainer
                                    },
                                    contentColor = when (freshness) {
                                        IndiaFormatting.FreshnessTier.FRESH -> MaterialTheme.colorScheme.onTertiaryContainer
                                        IndiaFormatting.FreshnessTier.CONFIRMED -> MaterialTheme.colorScheme.onSecondaryContainer
                                        IndiaFormatting.FreshnessTier.NEEDS_RECONFIRM -> MaterialTheme.colorScheme.onErrorContainer
                                    }
                                )
                            }
                            SpecRow("First Month Rent", IndiaFormatting.formatInr(moveIn.firstMonthRentInr))
                            SpecRow(
                                "Security Deposit (Refundable)",
                                IndiaFormatting.formatInr(moveIn.refundableDepositInr)
                            )
                            SpecRow(
                                "Maintenance (1st Month)",
                                if (moveIn.firstMonthMaintenanceInr > 0L) IndiaFormatting.formatInr(moveIn.firstMonthMaintenanceInr) else "Included"
                            )
                            SpecRow(
                                "Brokerage (Non-refundable)",
                                moveIn.brokerageSummary
                            )
                            HorizontalDivider(Modifier.padding(vertical = 4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Estimated Total Outflow",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = IndiaFormatting.formatInr(moveIn.totalEstimatedMoveInInr),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "Refundable: ${IndiaFormatting.formatInr(moveIn.totalRefundableInr)} • Confirm any society, painting, or agreement fees with the owner before paying.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if ((activeUser?.role == UserRole.BROKER || activeUser?.role == UserRole.AGENCY) && property.ownerUserId != activeUser.id) {
                item {
                    OutlinedButton(
                        onClick = { showCollabDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("detail_collaborate_button")
                    ) {
                        Icon(Icons.Outlined.Handshake, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Propose Broker Co-Broke Collaboration")
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(if (property.category.isResidential) "Home & Rental Overview" else "Space Overview", style = MaterialTheme.typography.titleMedium)
                        Text(property.description, style = MaterialTheme.typography.bodyMedium)
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        if (property.category.isResidential) {
                            if (property.bhkType != BhkType.NOT_APPLICABLE) {
                                SpecRow("Configuration", property.bhkType.label)
                            }
                            SpecRow("Bathrooms", "${property.bathrooms}")
                            SpecRow("Sharing Format", property.roomSharingType.label)
                            SpecRow("Resident Preference", property.occupancyType.label)
                            SpecRow("Air Conditioning (AC)", if (property.hasAc) "Included" else "Not included")
                            SpecRow("Kitchen Access", if (property.hasKitchen) "Available" else "Not included")
                            if (property.tenantPreference.isNotBlank()) {
                                SpecRow("Host Notes", property.tenantPreference)
                            }
                        }
                        SpecRow("Floor", property.floorLabel)
                        SpecRow("Lift", if (property.liftAvailable) "Available" else "No lift listed")
                        SpecRow("Furnishing", property.furnishingStatus.label)
                        SpecRow("Parking", "${property.parkingSpaces} bays")
                        SpecRow("Available From", property.possessionDate)
                        SpecRow("Brokerage Terms", property.brokerageTerms)
                        SpecRow("Last Updated (IST)", IndiaFormatting.formatIstDate(property.updatedAt))
                        if (property.videoUrl.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.PlayCircleOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Video Tour: ${property.videoUrl}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            if (property.category.isCommercial) {
                item {
                    val hasCategorySpecs = property.clearHeightFt > 0 || property.loadingDocks > 0 ||
                        property.powerLoadKw > 0 || property.frontageFt > 0 || property.powerBackup.isNotBlank()
                    if (hasCategorySpecs) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("${property.category.label} Specifications", style = MaterialTheme.typography.titleMedium)
                                if (property.category in listOf(PropertyCategory.WAREHOUSE, PropertyCategory.INDUSTRIAL_SHED, PropertyCategory.FACTORY)) {
                                    if (property.clearHeightFt > 0) SpecRow("Clear Eaves Height", "${property.clearHeightFt} ft")
                                    if (property.loadingDocks > 0) SpecRow("Loading Docks", "${property.loadingDocks} bays")
                                    if (property.truckAccess.isNotBlank()) SpecRow("Truck Access", property.truckAccess)
                                    if (property.powerLoadKw > 0) SpecRow("Sanctioned Power", "${property.powerLoadKw} kW")
                                }
                                if (property.category in listOf(PropertyCategory.RETAIL_SHOP, PropertyCategory.SHOWROOM, PropertyCategory.HOSPITALITY)) {
                                    if (property.frontageFt > 0) SpecRow("Shop Frontage", "${property.frontageFt} ft")
                                    if (property.roadWidthFt > 0) SpecRow("Abutting Road Width", "${property.roadWidthFt} ft")
                                    SpecRow("Signage Permission", if (property.signagePermitted) "Permitted" else "Subject to norms")
                                }
                                if (property.powerBackup.isNotBlank()) SpecRow("Power Backup", property.powerBackup)
                            }
                        }
                    }
                }
            }

            item {
                val amenities = property.amenitiesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                if (amenities.isNotEmpty()) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text("Amenities & Infrastructure", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            amenities.forEach { amenity ->
                                AssistChip(onClick = {}, label = { Text(amenity) })
                            }
                        }
                    }
                }
            }

            // Trust & Host Breakdown
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Card(
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (property.isVerifiedBroker) "Listed by Verified PropSetu Host" else "Listed by PropSetu Host",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Phone number kept private. Tap Contact to enquire.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (property.isVerifiedBroker) VerifiedBrokerBadge() else Icon(Icons.Outlined.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            HorizontalDivider()
                            SpecRow("Host Identity Check", if (property.isVerifiedBroker) "Verified Identity" else "Identity Pending Review")
                            SpecRow("Listing Mandate", property.authorizationStatus.label)
                            SpecRow("Availability Confirmed", IndiaFormatting.formatIstDate(property.availabilityConfirmedAt))
                        }
                    }
                    InfoNoticeBanner(
                        "Private owner phone numbers and source details are protected. Send an enquiry or request a visit after signing in to connect safely."
                    )
                }
            }

            // Property Intelligence & Asking Benchmark
            item {
                val occupancy = remember(property) { PropertyIntelligenceEngine.calculateOccupancyCost(property) }
                val askingBench = remember(property, allProperties) {
                    PropertyIntelligenceEngine.compareAskingRents(property, allProperties.ifEmpty { listOf(property) })
                }
                val closedBench = remember(property, allProperties) {
                    PropertyIntelligenceEngine.evaluateCompletedTransactions(property, allProperties)
                }
                var expandedIntel by remember { mutableStateOf(true) }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedIntel = !expandedIntel }
                                .testTag("detail_property_intel_toggle"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Analytics, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Rent Cost & Asking Benchmark", style = MaterialTheme.typography.titleMedium)
                            }
                            Icon(
                                if (expandedIntel) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = if (expandedIntel) "Collapse" else "Expand"
                            )
                        }
                        AnimatedVisibility(visible = expandedIntel) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SpecRow("Base Rent / Carpet sq.ft.", "₹${occupancy.rentPerCarpetSqFt} / sq.ft.")
                                SpecRow("Total Monthly Cost (Rent + Maint.)", "${IndiaFormatting.formatInr(occupancy.totalMonthlyOccupancyInr)}")
                                SpecRow("Move-in Outlay (Deposit + 1st Mo)", IndiaFormatting.formatInr(occupancy.moveInCashOutlayInr))
                                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                                Text("Live Asking Rents (${askingBench.city} • ${askingBench.categoryLabel})", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    "${askingBench.positionLabel} • Median ₹${askingBench.medianPerSqFt}/sq.ft. (Range ₹${askingBench.minPerSqFt}–₹${askingBench.maxPerSqFt}/sq.ft.)",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    "Sample n = ${askingBench.sampleSize} • Source: ${askingBench.sourceLabel} • As of ${askingBench.asOfDateIst}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = if (closedBench.sampleSize > 0) {
                                                "Completed Transactions (n = ${closedBench.sampleSize}): Median ₹${closedBench.medianPerSqFt}/sq.ft."
                                            } else {
                                                "Completed Transactions: Sample size n = 0"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            closedBench.honestDisclosure,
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

            // Location Intelligence & Fit
            item {
                val locIntel = remember(property) { PropertyIntelligenceEngine.evaluateLocationIntelligence(property) }
                var expandedLocation by remember { mutableStateOf(false) }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedLocation = !expandedLocation }
                                .testTag("detail_location_intel_toggle"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Map, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Location Intelligence & Fit", style = MaterialTheme.typography.titleMedium)
                            }
                            Icon(
                                if (expandedLocation) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = if (expandedLocation) "Collapse" else "Expand"
                            )
                        }
                        Text(locIntel.localitySummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                        AnimatedVisibility(visible = expandedLocation) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                PropertyMapCanvas(
                                    properties = listOf(property),
                                    showSqMeters = showSqMeters,
                                    onOpenProperty = {}
                                )
                                Text("Suitability Breakdown", style = MaterialTheme.typography.labelLarge)
                                locIntel.suitabilityAssessments.forEach { fit ->
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("${fit.businessType} • ${fit.fitLabel}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                            Text("${fit.score}/100", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                        }
                                        LinearProgressIndicator(
                                            progress = { fit.score / 100f },
                                            modifier = Modifier.fillMaxWidth().height(6.dp)
                                        )
                                        if (fit.positiveSignals.isNotEmpty()) {
                                            Text("+ ${fit.positiveSignals.joinToString(" • ")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                                        }
                                        if (fit.gapsOrLimitations.isNotEmpty()) {
                                            Text("Verify: ${fit.gapsOrLimitations.joinToString(" • ")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                                HorizontalDivider()
                                Text(locIntel.methodologyNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(locIntel.limitationsNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            // Property Passport
            item {
                var expandedPassport by remember { mutableStateOf(false) }
                val effectiveEvents = remember(property, passportEvents) {
                    if (passportEvents.isNotEmpty()) {
                        passportEvents
                    } else {
                        listOf(
                            PropertyPassportEventEntity(
                                id = "seed_avail_${property.id}",
                                propertyId = property.id,
                                eventType = "AVAILABILITY_CONFIRMED",
                                title = "Availability Last Confirmed",
                                detail = "Status ${property.listingStatus.label} • Mandate: ${property.authorizationStatus.label}.",
                                actorName = "PropSetu Team",
                                createdAt = property.availabilityConfirmedAt
                            ),
                            PropertyPassportEventEntity(
                                id = "seed_create_${property.id}",
                                propertyId = property.id,
                                eventType = "CREATED",
                                title = "Registered in PropSetu",
                                detail = if (property.carpetAreaSqFt > 0) {
                                    "${property.carpetAreaSqFt} sq.ft. carpet at ${property.locality}, ${property.city}."
                                } else {
                                    "Area not stated • ${property.locality}, ${property.city}."
                                },
                                actorName = "PropSetu",
                                createdAt = property.createdAt
                            )
                        )
                    }
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedPassport = !expandedPassport }
                                .testTag("detail_passport_toggle"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Property Passport (${effectiveEvents.size} events)", style = MaterialTheme.typography.titleMedium)
                            }
                            Icon(
                                if (expandedPassport) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = if (expandedPassport) "Collapse" else "Expand"
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill(
                                text = if (property.isDuplicateFlagged) "Duplicate Flagged" else "No Active Duplicates",
                                containerColor = if (property.isDuplicateFlagged) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = if (property.isDuplicateFlagged) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            StatusPill(
                                text = property.authorizationStatus.label,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }

                        AnimatedVisibility(visible = expandedPassport) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SpecRow("Passport ID", property.id)
                                if (!isGuest && property.sourceGroup.isNotBlank()) {
                                    SpecRow("Import Origin", "${property.sourceGroup} (${property.originalMessageDate})")
                                }
                                HorizontalDivider()
                                effectiveEvents.forEach { evt ->
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(evt.title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                            Text(IndiaFormatting.formatIstDate(evt.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Text("${evt.detail} (by ${evt.actorName})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                if (activeUser?.role in listOf(UserRole.BROKER, UserRole.AGENCY, UserRole.ADMIN, UserRole.OWNER)) {
                                    OutlinedButton(
                                        onClick = onOpenLeaseIntelligence,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Outlined.FactCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Inspect or Link Agreement in Lease Vault")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Similar Nearby Listings Carousel
            item {
                val similarListings = remember(property, allProperties) {
                    allProperties
                        .filter { other ->
                            other.id != property.id &&
                                other.historicalStatus != HistoricalDataStatus.HISTORICAL &&
                                (other.city.equals(property.city, ignoreCase = true) || other.category == property.category)
                        }
                        .sortedByDescending {
                            (if (it.locality.equals(property.locality, ignoreCase = true)) 4 else 0) +
                                (if (it.city.equals(property.city, ignoreCase = true)) 2 else 0) +
                                (if (it.category == property.category) 1 else 0)
                        }
                        .take(5)
                }
                if (similarListings.isNotEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Similar Homes Nearby",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(similarListings, key = { "sim_${it.id}" }) { sim ->
                                Card(
                                    onClick = { onOpenProperty(sim.id) },
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    modifier = Modifier
                                        .width(230.dp)
                                        .testTag("similar_property_card_${sim.id}")
                                ) {
                                    Column {
                                        PropertyPhoto(
                                            photoRef = sim.photoRefsCsv,
                                            category = sim.category,
                                            contentDescription = sim.title,
                                            targetWidthPx = 460,
                                            targetHeightPx = 280,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(112.dp)
                                        )
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "${IndiaFormatting.formatInrCompact(sim.monthlyRentInr)}/mo",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = sim.title,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = "${sim.locality}, ${sim.city}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEnquiryDialog) {
        var msg by remember {
            mutableStateOf("Hi, I am interested in renting ${property.title} in ${property.locality}. Could you confirm availability and visit timings?")
        }
        AlertDialog(
            onDismissRequest = { showEnquiryDialog = false },
            title = { Text("Send Rental Enquiry") },
            text = {
                OutlinedTextField(
                    value = msg,
                    onValueChange = { msg = it },
                    label = { Text("Your Message") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (msg.isNotBlank()) {
                            onSubmitEnquiry(property, msg)
                            showEnquiryDialog = false
                        }
                    }
                ) { Text("Send Enquiry") }
            },
            dismissButton = {
                TextButton(onClick = { showEnquiryDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showVisitDialog) {
        var visitDate by remember { mutableStateOf("Tomorrow") }
        var visitSlot by remember { mutableStateOf("11:30 AM IST") }
        var notes by remember { mutableStateOf("Checking home condition, water supply, and society terms.") }
        AlertDialog(
            onDismissRequest = { showVisitDialog = false },
            title = { Text("Request Site Visit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Quick Date", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Tomorrow", "This Saturday", "Next Monday")) { d ->
                            FilterChip(selected = visitDate == d, onClick = { visitDate = d }, label = { Text(d) })
                        }
                    }
                    OutlinedTextField(
                        value = visitDate,
                        onValueChange = { visitDate = it },
                        label = { Text("Preferred Date") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Preferred Time (IST)", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("11:30 AM IST", "3:00 PM IST", "5:00 PM IST")) { slot ->
                            FilterChip(selected = visitSlot == slot, onClick = { visitSlot = slot }, label = { Text(slot) })
                        }
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Visit Notes") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (visitDate.isNotBlank()) {
                        onScheduleVisit(property, visitDate, visitSlot, notes)
                        showVisitDialog = false
                    }
                }) { Text("Request Visit") }
            },
            dismissButton = {
                TextButton(onClick = { showVisitDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showCollabDialog) {
        var reqSummary by remember { mutableStateOf("") }
        var privateClient by remember { mutableStateOf("") }
        var splitTerms by remember { mutableStateOf("50:50 Co-Broke on 1 Month Rent") }
        AlertDialog(
            onDismissRequest = { showCollabDialog = false },
            title = { Text("Propose Co-Broke Collaboration") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Private client details remain hidden until both brokers agree and explicit consent is granted.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = reqSummary,
                        onValueChange = { reqSummary = it },
                        label = { Text("Client Space Brief (Non-PII)") },
                        placeholder = { Text("e.g. Working family seeking 2BHK in Indiranagar") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = privateClient,
                        onValueChange = { privateClient = it },
                        label = { Text("Protected Client Details (Gated)") },
                        placeholder = { Text("Client name & phone") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = splitTerms,
                        onValueChange = { splitTerms = it },
                        label = { Text("Agreed Commission Split") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (reqSummary.isNotBlank() && splitTerms.isNotBlank()) {
                        onProposeCollaboration(property, reqSummary, privateClient, splitTerms)
                        showCollabDialog = false
                    }
                }) { Text("Send Proposal") }
            },
            dismissButton = {
                TextButton(onClick = { showCollabDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showReportDialog) {
        var reason by remember { mutableStateOf("Already rented / Outdated availability") }
        var details by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("Report Listing") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it },
                        label = { Text("Additional Details") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (reason.isNotBlank()) {
                        onReportListing(property, reason, details)
                        showReportDialog = false
                    }
                }) { Text("Submit Report") }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SpecCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
    }
}
