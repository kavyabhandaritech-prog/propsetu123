package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBusiness
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BhkType
import com.example.data.model.BrokerCollaborationEntity
import com.example.data.model.CollaborationStatus
import com.example.data.model.EnquiryEntity
import com.example.data.model.EnquiryStage
import com.example.data.model.HistoricalDataStatus
import com.example.data.model.IndiaFormatting
import com.example.data.model.ListingStatus
import com.example.data.model.MatchingEngine
import com.example.data.model.PropertyEntity
import com.example.data.model.PropertyIntelligenceEngine
import com.example.data.model.RoomSharingType
import com.example.data.model.SiteVisitEntity
import com.example.data.model.SiteVisitStatus
import com.example.data.model.TenantRequirementEntity
import com.example.data.model.UserProfileEntity
import com.example.data.model.UserRole
import com.example.data.model.WorkspaceMode
import com.example.data.remote.AiUiState
import com.example.data.remote.FollowUpSuggestionResult
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FreshnessBadge
import com.example.ui.components.InfoNoticeBanner
import com.example.ui.components.MetricStatTile
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalAppStrings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BrokerDashboardScreen(
    activeUser: UserProfileEntity?,
    myProperties: List<PropertyEntity>,
    myEnquiries: List<EnquiryEntity>,
    allRequirements: List<TenantRequirementEntity>,
    myVisits: List<SiteVisitEntity>,
    myCollaborations: List<BrokerCollaborationEntity>,
    aiFollowUpState: AiUiState<FollowUpSuggestionResult> = AiUiState.Idle,
    onRequestAiFollowUp: (EnquiryEntity, PropertyEntity?) -> Unit = { _, _ -> },
    onResetAiFollowUp: () -> Unit = {},
    onAddProperty: () -> Unit,
    onOpenBrokerAssistant: () -> Unit = {},
    onOpenLeaseIntelligence: () -> Unit = {},
    onEditProperty: (String) -> Unit,
    onDuplicateProperty: (PropertyEntity) -> Unit = {},
    onOpenProperty: (String) -> Unit,
    onUpdateListingStatus: (PropertyEntity, ListingStatus) -> Unit,
    onConfirmAvailabilityWithAudit: (PropertyEntity, String) -> Unit,
    onBulkUpdateListingStatus: (List<PropertyEntity>, ListingStatus) -> Unit = { _, _ -> },
    onBulkConfirmAvailability: (List<PropertyEntity>) -> Unit = {},
    onUpdateEnquiryCrm: (EnquiryEntity, EnquiryStage, String, String) -> Unit,
    onUpdateSiteVisit: (SiteVisitEntity, SiteVisitStatus) -> Unit,
    onUpdateCollaboration: (BrokerCollaborationEntity, CollaborationStatus, Boolean, String) -> Unit,
    workspaceMode: WorkspaceMode? = null
) {
    val strings = LocalAppStrings.current
    val effectiveMode = workspaceMode ?: when (activeUser?.role) {
        UserRole.OWNER -> WorkspaceMode.OWNER
        UserRole.PG_HOSTEL_OPERATOR -> WorkspaceMode.PG_OPERATOR
        else -> WorkspaceMode.BROKER
    }
    val isOwner = effectiveMode == WorkspaceMode.OWNER
    val isPgOperator = effectiveMode == WorkspaceMode.PG_OPERATOR
    val isBroker = effectiveMode == WorkspaceMode.BROKER

    var selectedTab by remember(activeUser?.id, effectiveMode) { mutableIntStateOf(0) }
    val tabs = remember(effectiveMode) {
        when {
            isBroker -> listOf("Listings", "Enquiries", "Find Renters", "Visits", "Co-Broke")
            isPgOperator -> listOf("PG / Hostel Rooms", "Enquiries", "Renter Needs", "Visits")
            else -> listOf("My Homes", "Enquiries", "Renter Needs", "Visits")
        }
    }

    var editingEnquiry by remember { mutableStateOf<EnquiryEntity?>(null) }
    var confirmingProperty by remember { mutableStateOf<PropertyEntity?>(null) }
    var bulkSelectMode by remember { mutableStateOf(false) }
    var selectedPropertyIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val activeCount = myProperties.count { it.listingStatus == ListingStatus.ACTIVE && it.historicalStatus != HistoricalDataStatus.HISTORICAL }
    val openEnqCount = myEnquiries.count { it.stage != EnquiryStage.CLOSED && it.stage != EnquiryStage.LOST }
    val upcomingVisitCount = myVisits.count { it.status == SiteVisitStatus.REQUESTED || it.status == SiteVisitStatus.CONFIRMED }
    val now = System.currentTimeMillis()
    val staleThresholdMs = 30L * 86_400_000L

    val matchedReqs = remember(myProperties, allRequirements) {
        allRequirements.filter { it.status == "OPEN" }.map { req ->
            val bestMatch = myProperties
                .filter { it.listingStatus == ListingStatus.ACTIVE && it.historicalStatus != HistoricalDataStatus.HISTORICAL }
                .map { prop -> MatchingEngine.scorePropertyAgainstRequirement(prop, req) }
                .maxByOrNull { it.matchPercentage }
            req to bestMatch
        }
    }

    val hubTitle = when {
        isOwner -> "Property Owner Hub"
        isPgOperator -> "PG & Hostel Hub"
        else -> "Broker Workspace"
    }
    val hubSubtitle = when {
        isOwner -> "${activeUser?.fullName ?: "Homeowner"} • Manage your own properties & direct enquiries"
        isPgOperator -> "${activeUser?.companyOrAgencyName?.ifBlank { activeUser.fullName } ?: "PG Operator"} • Manage beds, sharing types & vacancies"
        else -> "${activeUser?.fullName ?: "Broker"} • Identity: ${activeUser?.verificationStatus?.label ?: "Pending"}"
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(tabs.indices.toList()) { idx ->
                FilterChip(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    label = { Text(tabs[idx]) },
                    modifier = Modifier.testTag("broker_tab_$idx")
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column {
                        Text(hubTitle, style = MaterialTheme.typography.titleLarge)
                        Text(
                            hubSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricStatTile(
                            label = if (isPgOperator) "Active Units" else "Live Listings",
                            value = "$activeCount",
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatTile("Open Enquiries", "$openEnqCount", Modifier.weight(1f))
                        MetricStatTile("Visits", "$upcomingVisitCount", Modifier.weight(1f))
                    }

                    // 4 Primary Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BrokerPrimaryActionCard(
                            icon = Icons.Outlined.AddBusiness,
                            title = if (isPgOperator) "Add PG / Room" else strings.addProperty,
                            subtitle = "5-step guided form",
                            highlighted = true,
                            onClick = onAddProperty,
                            modifier = Modifier.weight(1f).testTag("broker_add_property_btn")
                        )
                        BrokerPrimaryActionCard(
                            icon = Icons.Outlined.Apartment,
                            title = if (isOwner) "Manage Homes" else strings.manageProperties,
                            subtitle = "${myProperties.size} total",
                            highlighted = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            modifier = Modifier.weight(1f).testTag("broker_manage_props_btn")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BrokerPrimaryActionCard(
                            icon = Icons.Outlined.PersonSearch,
                            title = strings.findTenants,
                            subtitle = "${matchedReqs.size} open needs",
                            highlighted = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            modifier = Modifier.weight(1f).testTag("broker_find_tenants_btn")
                        )
                        BrokerPrimaryActionCard(
                            icon = Icons.Outlined.MailOutline,
                            title = strings.manageEnquiries,
                            subtitle = "${myEnquiries.size} leads",
                            highlighted = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            modifier = Modifier.weight(1f).testTag("broker_manage_enquiries_btn")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isBroker) {
                            OutlinedButton(
                                onClick = onOpenBrokerAssistant,
                                modifier = Modifier.weight(1f).testTag("broker_open_assistant_btn")
                            ) {
                                Text("AI Deal Assistant")
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenLeaseIntelligence,
                            modifier = Modifier.weight(1f).testTag("broker_open_lease_btn")
                        ) {
                            Text("Rent Agreement Vault")
                        }
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    if (myProperties.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        if (isPgOperator) "Your PG / Hostel Units (${myProperties.size})"
                                        else if (isOwner) "Your Homes (${myProperties.size})"
                                        else "Your Listings (${myProperties.size})",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            bulkSelectMode = !bulkSelectMode
                                            if (!bulkSelectMode) selectedPropertyIds = emptySet()
                                        },
                                        modifier = Modifier.testTag("broker_bulk_toggle_btn")
                                    ) {
                                        Icon(Icons.Outlined.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (bulkSelectMode) "Exit Bulk" else "Bulk Select")
                                    }
                                }

                                if (bulkSelectMode && selectedPropertyIds.isNotEmpty()) {
                                    val selectedList = myProperties.filter { it.id in selectedPropertyIds }
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text("${selectedList.size} selected for bulk update", style = MaterialTheme.typography.labelLarge)
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                item {
                                                    Button(onClick = {
                                                        onBulkConfirmAvailability(selectedList)
                                                        bulkSelectMode = false
                                                        selectedPropertyIds = emptySet()
                                                    }) { Text("Confirm Available") }
                                                }
                                                item {
                                                    OutlinedButton(onClick = {
                                                        onBulkUpdateListingStatus(selectedList, ListingStatus.ACTIVE)
                                                        bulkSelectMode = false
                                                        selectedPropertyIds = emptySet()
                                                    }) { Text("Publish") }
                                                }
                                                item {
                                                    OutlinedButton(onClick = {
                                                        onBulkUpdateListingStatus(selectedList, ListingStatus.PAUSED)
                                                        bulkSelectMode = false
                                                        selectedPropertyIds = emptySet()
                                                    }) { Text("Pause") }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (myProperties.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No listings added yet",
                                description = if (isPgOperator) {
                                    "Add your PG rooms, beds, food/Wi-Fi inclusions, and occupancy rules in 5 quick steps."
                                } else {
                                    "Add your flat, independent house, room, or commercial property in 5 simple steps."
                                },
                                actionLabel = strings.addProperty,
                                onAction = onAddProperty
                            )
                        }
                    } else {
                        items(myProperties, key = { it.id }) { prop ->
                            val needsFreshnessConfirm = (now - prop.availabilityConfirmedAt) >= staleThresholdMs
                            val isHistorical = prop.historicalStatus == HistoricalDataStatus.HISTORICAL
                            val isSelected = prop.id in selectedPropertyIds
                            val isZeroBrok = prop.brokerageTerms.contains("zero", true) ||
                                prop.brokerageTerms.contains("no brok", true)

                            Card(
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary
                                    else if (isHistorical) MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                                    else MaterialTheme.colorScheme.outlineVariant
                                ),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            if (bulkSelectMode) {
                                                Checkbox(
                                                    checked = isSelected,
                                                    onCheckedChange = { checked ->
                                                        selectedPropertyIds = if (checked) selectedPropertyIds + prop.id else selectedPropertyIds - prop.id
                                                    }
                                                )
                                            }
                                            StatusPill(
                                                text = prop.listingStatus.label,
                                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            if (prop.bhkType != BhkType.NOT_APPLICABLE) {
                                                StatusPill(
                                                    text = prop.bhkType.shortLabel,
                                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                            if (prop.roomSharingType != RoomSharingType.ENTIRE_HOME) {
                                                StatusPill(
                                                    text = prop.roomSharingType.label,
                                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                            if (isZeroBrok) {
                                                StatusPill(
                                                    text = "Zero Brokerage",
                                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                                )
                                            }
                                            FreshnessBadge(availabilityConfirmedAt = prop.availabilityConfirmedAt)
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            "${IndiaFormatting.formatInrCompact(prop.monthlyRentInr)}/mo",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(prop.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${prop.locality}, ${prop.city} • ${prop.carpetAreaSqFt} sq.ft. • ${prop.occupancyType.label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (prop.isDuplicateFlagged) {
                                        StatusPill(
                                            text = "Duplicate Review Flagged",
                                            containerColor = MaterialTheme.colorScheme.errorContainer,
                                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                    if (isHistorical) {
                                        InfoNoticeBanner("Historical listing — hidden from public search until you confirm fresh live availability.")
                                    } else if (needsFreshnessConfirm) {
                                        InfoNoticeBanner("Confirm live availability to keep this listing prioritized.")
                                    }
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        item {
                                            Button(
                                                onClick = { confirmingProperty = prop },
                                                modifier = Modifier.testTag("confirm_avail_btn_${prop.id}")
                                            ) {
                                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(if (isHistorical) "Re-confirm Live" else "Confirm Available")
                                            }
                                        }
                                        item {
                                            OutlinedButton(onClick = { onEditProperty(prop.id) }) {
                                                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Edit")
                                            }
                                        }
                                        item {
                                            OutlinedButton(
                                                onClick = { onDuplicateProperty(prop) },
                                                modifier = Modifier.testTag("duplicate_btn_${prop.id}")
                                            ) {
                                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Duplicate")
                                            }
                                        }
                                        item {
                                            TextButton(onClick = { onOpenProperty(prop.id) }) { Text("View") }
                                        }
                                        if (prop.listingStatus != ListingStatus.ACTIVE && !isHistorical) {
                                            item {
                                                TextButton(onClick = { onUpdateListingStatus(prop, ListingStatus.ACTIVE) }) { Text("Publish") }
                                            }
                                        } else if (prop.listingStatus == ListingStatus.ACTIVE) {
                                            item {
                                                TextButton(onClick = { onUpdateListingStatus(prop, ListingStatus.PAUSED) }) { Text("Pause") }
                                            }
                                            item {
                                                TextButton(onClick = { onUpdateListingStatus(prop, ListingStatus.RENTED) }) { Text("Rented") }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // TAB 1: MANAGE ENQUIRIES
                1 -> {
                    if (myEnquiries.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No enquiries yet",
                                description = "Enquiries from renters and flatmate seekers appear here with stage tracking and AI follow-ups."
                            )
                        }
                    } else {
                        items(myEnquiries, key = { it.id }) { enq ->
                            val quality = remember(enq) { PropertyIntelligenceEngine.evaluateEnquiryQuality(enq) }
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
                                        Text(enq.tenantName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            StatusPill(
                                                text = quality.tierLabel,
                                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                            )
                                            StatusPill(
                                                text = enq.stage.label,
                                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }
                                    Text("${enq.businessName} • ${enq.propertyTitle}", style = MaterialTheme.typography.bodySmall)
                                    Text(enq.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (enq.followUpDate.isNotBlank()) {
                                        StatusPill(
                                            text = "Reminder: ${enq.followUpDate}",
                                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                            icon = Icons.Outlined.CheckCircleOutline
                                        )
                                    }
                                    if (enq.internalNotes.isNotBlank()) {
                                        Text("Note: ${enq.internalNotes}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    OutlinedButton(onClick = {
                                        onResetAiFollowUp()
                                        editingEnquiry = enq
                                    }) {
                                        Text("Update Stage & Follow-Up")
                                    }
                                }
                            }
                        }
                    }
                }

                // TAB 2: FIND RENTERS
                2 -> {
                    if (matchedReqs.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No open renter needs",
                                description = "Active home, PG, or commercial requirements from seekers appear here with match scores."
                            )
                        }
                    } else {
                        items(matchedReqs, key = { it.first.id }) { (req, bestMatch) ->
                            Card(
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = if (req.showBusinessPublicly) req.businessName else "Verified Renter Prospect",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        if (bestMatch != null) {
                                            StatusPill(
                                                text = "Best Fit: ${bestMatch.matchPercentage}%",
                                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                            )
                                        }
                                    }
                                    Text(
                                        "${req.category.label}${if (req.bhkPreference != BhkType.NOT_APPLICABLE) " (${req.bhkPreference.shortLabel})" else ""} in ${req.city} (${req.preferredLocalities})",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        "Budget: ${IndiaFormatting.formatInrCompact(req.minBudgetInr)}–${IndiaFormatting.formatInrCompact(req.maxBudgetInr)} • Preferred: ${req.occupancyPreference.label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (bestMatch != null) {
                                        Text(
                                            "Your matching listing: ${bestMatch.property.title}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // TAB 3: SITE VISITS
                3 -> {
                    if (myVisits.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No visits scheduled",
                                description = "Home tour and site visit requests from prospective tenants appear here."
                            )
                        }
                    } else {
                        items(myVisits, key = { it.id }) { visit ->
                            Card(
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(visit.propertyTitle, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                        StatusPill(
                                            text = visit.status.label,
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Text("Visitor: ${visit.tenantName} • ${visit.scheduledDate} (${visit.scheduledSlot})", style = MaterialTheme.typography.bodySmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (visit.status == SiteVisitStatus.REQUESTED) {
                                            Button(onClick = { onUpdateSiteVisit(visit, SiteVisitStatus.CONFIRMED) }) { Text("Confirm") }
                                        }
                                        if (visit.status == SiteVisitStatus.CONFIRMED) {
                                            Button(onClick = { onUpdateSiteVisit(visit, SiteVisitStatus.COMPLETED) }) { Text("Mark Completed") }
                                        }
                                        if (visit.status != SiteVisitStatus.CANCELLED && visit.status != SiteVisitStatus.COMPLETED) {
                                            TextButton(onClick = { onUpdateSiteVisit(visit, SiteVisitStatus.CANCELLED) }) { Text("Cancel") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // TAB 4: PERMISSION-GATED CO-BROKE (BROKER ONLY)
                4 -> {
                    item {
                        InfoNoticeBanner("Client details stay locked until both brokers agree and explicit sharing consent is granted.")
                    }
                    if (myCollaborations.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No broker collaborations yet",
                                description = "Open any property listed by another broker to propose a co-broke commission split."
                            )
                        }
                    } else {
                        items(myCollaborations, key = { it.id }) { collab ->
                            val isPartner = collab.partnerBrokerId == activeUser?.id
                            Card(
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        StatusPill(
                                            text = collab.status.label,
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Text(collab.agreedBrokerageSplit, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Text(collab.propertyTitle, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Listing Broker: ${collab.listingBrokerName} • Partner: ${collab.partnerBrokerName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text("Brief: ${collab.requirementSummary}", style = MaterialTheme.typography.bodySmall)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (collab.clientInfoShared) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                                            contentDescription = null,
                                            tint = if (collab.clientInfoShared) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (collab.clientInfoShared || isPartner) " ${collab.privateClientDetails}" else " Client details locked pending explicit partner consent",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    HorizontalDivider()
                                    Text("Audit Record:", style = MaterialTheme.typography.labelSmall)
                                    Text(collab.auditHistory, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (!isPartner && collab.status == CollaborationStatus.PENDING) {
                                            Button(onClick = {
                                                onUpdateCollaboration(collab, CollaborationStatus.ACCEPTED, collab.clientInfoShared, "Co-broke accepted")
                                            }) { Text("Accept") }
                                            TextButton(onClick = {
                                                onUpdateCollaboration(collab, CollaborationStatus.DECLINED, false, "Co-broke declined")
                                            }) { Text("Decline") }
                                        }
                                        if (isPartner && collab.status == CollaborationStatus.ACCEPTED && !collab.clientInfoShared) {
                                            Button(onClick = {
                                                onUpdateCollaboration(collab, CollaborationStatus.ACCEPTED, true, "Explicit client info sharing granted")
                                            }) { Text("Share Client Info") }
                                        }
                                        if (collab.status == CollaborationStatus.ACCEPTED) {
                                            OutlinedButton(onClick = {
                                                onUpdateCollaboration(collab, CollaborationStatus.COMPLETED, collab.clientInfoShared, "Referral deal marked completed")
                                            }) { Text("Complete Deal") }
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

    confirmingProperty?.let { prop ->
        var note by remember(prop.id) { mutableStateOf("Owner/broker verified rent & immediate live availability today.") }
        AlertDialog(
            onDismissRequest = { confirmingProperty = null },
            title = { Text("Confirm Live Availability") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Confirming '${prop.title}' resets the freshness timer and marks it verified live.")
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Confirmation Note (logged in Passport & Audit)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onConfirmAvailabilityWithAudit(prop, note)
                    confirmingProperty = null
                }) { Text("Confirm Live") }
            },
            dismissButton = {
                TextButton(onClick = { confirmingProperty = null }) { Text("Cancel") }
            }
        )
    }

    editingEnquiry?.let { enq ->
        var stage by remember(enq.id) { mutableStateOf(enq.stage) }
        var followUp by remember(enq.id) { mutableStateOf(enq.followUpDate) }
        var notes by remember(enq.id) { mutableStateOf(enq.internalNotes) }
        val linkedProp = remember(myProperties, enq.propertyId) {
            myProperties.firstOrNull { it.id == enq.propertyId }
        }

        AlertDialog(
            onDismissRequest = {
                onResetAiFollowUp()
                editingEnquiry = null
            },
            title = { Text("Update Enquiry & Follow-Up") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Stage", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(EnquiryStage.entries) { st ->
                            FilterChip(
                                selected = stage == st,
                                onClick = { stage = st },
                                label = { Text(st.label) }
                            )
                        }
                    }
                    Text("Quick Reminder", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("Today 5:00 PM IST", "Tomorrow 11:00 AM IST", "In 3 Days")) { slot ->
                            FilterChip(
                                selected = followUp == slot,
                                onClick = { followUp = slot },
                                label = { Text(slot) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = followUp,
                        onValueChange = { followUp = it },
                        label = { Text("Follow-up Reminder (IST)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedButton(
                        enabled = aiFollowUpState !is AiUiState.Loading,
                        onClick = { onRequestAiFollowUp(enq, linkedProp) },
                        modifier = Modifier.fillMaxWidth().testTag("ai_suggest_followup_btn")
                    ) {
                        if (aiFollowUpState is AiUiState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                            Text("Thinking...")
                        } else {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Suggest Follow-Up with AI")
                        }
                    }

                    when (aiFollowUpState) {
                        is AiUiState.Success -> {
                            val res = aiFollowUpState.data
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.25f))
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Next step: ${res.recommendedNextStep}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                    TextButton(onClick = { followUp = res.suggestedFollowUpWhen }) {
                                        Text("Use Timing: ${res.suggestedFollowUpWhen}")
                                    }
                                    res.draftMessages.forEach { msg ->
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.fillMaxWidth().clickable { notes = msg }
                                        ) {
                                            Text(
                                                text = "Tap to use draft: $msg",
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.padding(8.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        is AiUiState.Error -> {
                            Text(aiFollowUpState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        else -> Unit
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes / Follow-up Draft") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateEnquiryCrm(enq, stage, followUp, notes)
                    onResetAiFollowUp()
                    editingEnquiry = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = {
                    onResetAiFollowUp()
                    editingEnquiry = null
                }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun BrokerPrimaryActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        border = BorderStroke(
            width = if (highlighted) 2.dp else 1.dp,
            color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        colors = CardDefaults.cardColors(
            containerColor = if (highlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
            else MaterialTheme.colorScheme.surface
        ),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(2.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
