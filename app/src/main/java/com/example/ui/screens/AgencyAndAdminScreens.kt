package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AgencyEntity
import com.example.data.model.AuditLogEntity
import com.example.data.model.BhkType
import com.example.data.model.EnquiryEntity
import com.example.data.model.EnquiryStage
import com.example.data.model.HistoricalDataStatus
import com.example.data.model.ImportRecordStatus
import com.example.data.model.IndiaFormatting
import com.example.data.model.ListingPrivateEntity
import com.example.data.model.ListingStatus
import com.example.data.model.PropertyEntity
import com.example.data.model.PropertyImportRecordEntity
import com.example.data.model.ReportEntity
import com.example.data.model.ReportStatus
import com.example.data.model.UserProfileEntity
import com.example.data.model.UserRole
import com.example.data.model.VerificationStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InfoNoticeBanner
import com.example.ui.components.MetricStatTile
import com.example.ui.components.StatusPill

@Composable
fun AgencyDashboardScreen(
    activeUser: UserProfileEntity?,
    agencies: List<AgencyEntity>,
    allUsers: List<UserProfileEntity>,
    allProperties: List<PropertyEntity>,
    allEnquiries: List<EnquiryEntity>,
    onOpenProperty: (String) -> Unit,
    onAssignEnquiry: (EnquiryEntity, UserProfileEntity) -> Unit,
    onOpenLeaseIntelligence: () -> Unit = {}
) {
    val myAgency = remember(agencies, activeUser) {
        val uid = activeUser?.id.orEmpty()
        val aid = activeUser?.agencyId.orEmpty()
        agencies.firstOrNull {
            (aid.isNotBlank() && it.id == aid) || (uid.isNotBlank() && it.ownerUserId == uid)
        }
    }
    if (myAgency == null) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            EmptyStateCard(
                title = "Agency Profile Pending Setup",
                description = "Your agency workspace is strictly isolated to your organization's team, listings, and leads. Once your brokerage agency is created or approved by an administrator, your agency tools will appear here."
            )
        }
        return
    }
    val teamBrokers = remember(allUsers, myAgency) {
        allUsers.filter {
            (it.role == UserRole.BROKER || it.role == UserRole.AGENCY) &&
                it.agencyId == myAgency.id
        }
    }
    val agencyProperties = remember(allProperties, myAgency) {
        allProperties.filter { it.agencyId == myAgency.id }
    }
    val agencyEnquiries = remember(allEnquiries, myAgency) {
        allEnquiries.filter { it.agencyId == myAgency.id }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Overview", "Team", "Agency Inventory", "Lead Assignment")
    var assigningEnquiry by remember { mutableStateOf<EnquiryEntity?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(tabs.indices.toList()) { idx ->
                FilterChip(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    label = { Text(tabs[idx]) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(myAgency?.name ?: "Brokerage Agency", style = MaterialTheme.typography.titleLarge)
                            StatusPill(
                                text = myAgency?.verificationStatus?.label ?: "Pending",
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        Text(
                            "${myAgency?.city ?: ""}, ${myAgency?.state ?: ""} • RERA: ${myAgency?.reraRegistration?.ifBlank { "Unregistered" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(myAgency?.description ?: "", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = onOpenLeaseIntelligence,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("agency_open_lease_btn")
                        ) {
                            Text("Rent Agreement & Escalation Vault")
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricStatTile("Brokers", "${teamBrokers.size}", Modifier.weight(1f))
                    MetricStatTile("Inventory", "${agencyProperties.size}", Modifier.weight(1f))
                    MetricStatTile("Enquiries", "${agencyEnquiries.size}", Modifier.weight(1f))
                    MetricStatTile("Closed", "${agencyEnquiries.count { it.stage == EnquiryStage.CLOSED }}", Modifier.weight(1f))
                }
            }

            when (selectedTab) {
                0 -> {
                    item {
                        InfoNoticeBanner("Agency Plan: ${myAgency?.subscriptionTier ?: "Trial"}. ${stringResource(R.string.payments_disabled_notice)}")
                    }
                    item {
                        Text("Recent Agency Enquiries", style = MaterialTheme.typography.titleMedium)
                    }
                    items(agencyEnquiries.take(5), key = { it.id }) { enq ->
                        Card(
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(enq.propertyTitle, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Assigned: ${enq.assignedBrokerName} • Stage: ${enq.stage.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                1 -> {
                    items(teamBrokers, key = { it.id }) { broker ->
                        val brokerProps = agencyProperties.count { it.ownerUserId == broker.id }
                        val brokerLeads = agencyEnquiries.count { it.brokerUserId == broker.id }
                        Card(
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(broker.fullName, style = MaterialTheme.typography.titleSmall)
                                    StatusPill(
                                        text = broker.verificationStatus.label,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Text("${broker.city} • RERA: ${broker.reraNumber.ifBlank { "Pending" }}", style = MaterialTheme.typography.bodySmall)
                                Text("Listings: $brokerProps • Active Leads: $brokerLeads", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                2 -> {
                    items(agencyProperties, key = { it.id }) { prop ->
                        Card(
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(prop.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${prop.locality}, ${prop.city} • Broker: ${prop.brokerName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "${IndiaFormatting.formatInrCompact(prop.monthlyRentInr)}/mo • ${prop.listingStatus.label}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                OutlinedButton(onClick = { onOpenProperty(prop.id) }) { Text("Open") }
                            }
                        }
                    }
                }
                3 -> {
                    if (agencyEnquiries.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No agency enquiries",
                                description = "Enquiries received on agency properties can be reassigned to team brokers here."
                            )
                        }
                    } else {
                        items(agencyEnquiries, key = { it.id }) { enq ->
                            Card(
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(enq.propertyTitle, style = MaterialTheme.typography.titleSmall)
                                    Text("Prospect: ${enq.tenantName} (${enq.businessName})", style = MaterialTheme.typography.bodySmall)
                                    Text("Assigned Broker: ${enq.assignedBrokerName}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    OutlinedButton(onClick = { assigningEnquiry = enq }) {
                                        Text("Assign / Reassign Broker")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    assigningEnquiry?.let { enq ->
        AlertDialog(
            onDismissRequest = { assigningEnquiry = null },
            title = { Text("Assign Lead to Broker") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    teamBrokers.forEach { broker ->
                        OutlinedButton(
                            onClick = {
                                onAssignEnquiry(enq, broker)
                                assigningEnquiry = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("${broker.fullName} (${broker.city})")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { assigningEnquiry = null }) { Text("Close") }
            }
        )
    }
}

@Composable
fun AdminDashboardScreen(
    activeUser: UserProfileEntity?,
    isVerifiedAdmin: Boolean = false,
    allUsers: List<UserProfileEntity>,
    allAgencies: List<AgencyEntity>,
    allProperties: List<PropertyEntity>,
    listingPrivateMap: Map<String, ListingPrivateEntity> = emptyMap(),
    allEnquiries: List<EnquiryEntity>,
    allReports: List<ReportEntity>,
    allImportRecords: List<PropertyImportRecordEntity> = emptyList(),
    allAuditLogs: List<AuditLogEntity> = emptyList(),
    whatsAppCandidatesCount: Int = 0,
    whatsAppBatchCount: Int = 0,
    whatsAppAwaitingReviewCount: Int = 0,
    onVerifyUser: (UserProfileEntity, VerificationStatus) -> Unit,
    onVerifyAgency: (AgencyEntity, VerificationStatus) -> Unit,
    onModerateProperty: (PropertyEntity, ListingStatus) -> Unit,
    onBulkModerateProperties: (List<PropertyEntity>, ListingStatus) -> Unit = { list, status -> list.forEach { onModerateProperty(it, status) } },
    onSaveAdminListing: (PropertyEntity, ListingPrivateEntity, (Result<Unit>) -> Unit) -> Unit = { _, _, cb -> cb(Result.success(Unit)) },
    onEditProperty: (PropertyEntity) -> Unit = {},
    onDeleteProperty: (PropertyEntity) -> Unit = {},
    onSyncLocalDraftsToCloud: () -> Unit = {},
    onReconfirmHistoricalProperty: (PropertyEntity, String) -> Unit = { _, _ -> },
    onUpdateReport: (ReportEntity, ReportStatus, String) -> Unit,
    onReviewImportRecord: (PropertyImportRecordEntity, ImportRecordStatus, String) -> Unit = { _, _, _ -> },
    onOpenImportAssistant: () -> Unit = {},
    onOpenUnifiedImport: () -> Unit = {},
    onOpenWhatsAppCsvImport: () -> Unit = {},
    onOpenWhatsAppSection: (Int) -> Unit = { _ -> onOpenWhatsAppCsvImport() },
    onOpenStartChecking: () -> Unit = { onOpenWhatsAppSection(1) },
    onOpenDuplicateCleanup: () -> Unit = {},
    onBack: () -> Unit = {}
) {
    if (!isVerifiedAdmin) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            EmptyStateCard(
                title = "You do not have access",
                description = "Admin controls are restricted strictly to the authorized administrator account.",
                actionLabel = "Go Back",
                onAction = onBack
            )
        }
        return
    }

    var selectedTab by remember { mutableIntStateOf(2) } // 2 = Listings (primary default)
    var showMoreTools by remember { mutableStateOf(false) }
    val tabs = listOf(2 to "Listings", 1 to "Members", 3 to "Reports", 4 to "History", 0 to "Overview", 5 to "Plans")
    var reconfirmTarget by remember { mutableStateOf<PropertyEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<PropertyEntity?>(null) }
    var showAddEditDialog by remember { mutableStateOf(false) }
    var editingTarget by remember { mutableStateOf<PropertyEntity?>(null) }

    var listingSearch by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var purposeFilter by remember { mutableStateOf("ALL") }
    var bhkFilter by remember { mutableStateOf<BhkType?>(null) }
    var localityFilter by remember { mutableStateOf("") }
    var selectedListingIds by remember { mutableStateOf(setOf<String>()) }

    val historicalProps = remember(allProperties) {
        allProperties.filter { it.historicalStatus == HistoricalDataStatus.HISTORICAL }
    }
    val publishedCount = remember(allProperties) {
        allProperties.count { it.listingStatus == ListingStatus.ACTIVE && it.historicalStatus != HistoricalDataStatus.HISTORICAL }
    }
    val draftCount = remember(allProperties) {
        allProperties.count { it.listingStatus == ListingStatus.DRAFT }
    }
    val closedCount = remember(allProperties) {
        allProperties.count {
            it.listingStatus == ListingStatus.RENTED ||
                it.listingStatus == ListingStatus.ARCHIVED ||
                it.listingStatus == ListingStatus.EXPIRED ||
                it.listingStatus == ListingStatus.PAUSED
        }
    }
    val topLocalities = remember(allProperties) {
        allProperties.map { it.locality.trim() }
            .filter { it.isNotBlank() }
            .groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }
            .take(8)
            .map { it.key }
    }
    val filteredAdminProperties = remember(
        allProperties, listingPrivateMap, listingSearch, statusFilter, purposeFilter, bhkFilter, localityFilter
    ) {
        val q = listingSearch.trim().lowercase()
        allProperties.filter { prop ->
            val priv = listingPrivateMap[prop.id]
            val matchesQuery = q.isBlank() ||
                prop.title.lowercase().contains(q) ||
                prop.listingCode.lowercase().contains(q) ||
                prop.locality.lowercase().contains(q) ||
                prop.city.lowercase().contains(q) ||
                priv?.ownerName.orEmpty().lowercase().contains(q) ||
                priv?.ownerPhone.orEmpty().lowercase().contains(q)
            val matchesStatus = when (statusFilter) {
                "PUBLISHED" -> prop.listingStatus == ListingStatus.ACTIVE && prop.historicalStatus != HistoricalDataStatus.HISTORICAL
                "DRAFT" -> prop.listingStatus == ListingStatus.DRAFT
                "PENDING" -> prop.listingStatus == ListingStatus.PENDING_APPROVAL
                "CLOSED" -> prop.listingStatus in listOf(ListingStatus.RENTED, ListingStatus.ARCHIVED, ListingStatus.EXPIRED, ListingStatus.PAUSED)
                else -> true
            }
            val matchesPurpose = when (purposeFilter) {
                "RENT" -> !prop.purpose.equals("sale", ignoreCase = true)
                "SALE" -> prop.purpose.equals("sale", ignoreCase = true)
                else -> true
            }
            val matchesBhk = bhkFilter == null || prop.bhkType == bhkFilter
            val matchesLoc = localityFilter.isBlank() || prop.locality.equals(localityFilter, ignoreCase = true)
            matchesQuery && matchesStatus && matchesPurpose && matchesBhk && matchesLoc
        }
    }

    BackHandler(onBack = onBack)

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("admin_dashboard_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back"
                    )
                }
                Text(
                    "Admin Dashboard",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            StatusPill(
                text = "Verified Admin",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        if (showMoreTools) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(tabs) { (tabId, label) ->
                    FilterChip(
                        selected = selectedTab == tabId,
                        onClick = { selectedTab = tabId },
                        label = { Text(label) },
                        modifier = Modifier.testTag("admin_tab_$tabId")
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricStatTile("Published", "$publishedCount", Modifier.weight(1f))
                    MetricStatTile("Draft", "$draftCount", Modifier.weight(1f))
                    MetricStatTile("Closed", "$closedCount", Modifier.weight(1f))
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            editingTarget = null
                            showAddEditDialog = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_add_listing_btn")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add listing", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onOpenUnifiedImport,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_open_unified_import_btn")
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import CSV/WA", maxLines = 1)
                    }
                }
            }
            item {
                OutlinedButton(
                    onClick = { showMoreTools = !showMoreTools },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_more_tools_btn")
                ) {
                    Text(if (showMoreTools) "Hide moderation & legacy tools" else "Moderation, members, reports & legacy tools")
                }
            }
            if (showMoreTools) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenStartChecking,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("admin_start_checking_btn")
                        ) {
                            Text("Review queue ($whatsAppAwaitingReviewCount)", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onOpenDuplicateCleanup,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("admin_open_cleanup_btn")
                        ) {
                            Text("Duplicates", maxLines = 1)
                        }
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onOpenWhatsAppSection(0) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("admin_open_wa_upload_btn")
                        ) {
                            Text("Legacy WA ($whatsAppCandidatesCount)", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onOpenImportAssistant,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("admin_open_import_btn")
                        ) {
                            Text("AI Assistant", maxLines = 1)
                        }
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    item {
                        val cityDistribution = remember(allProperties) {
                            allProperties.groupingBy { it.city }.eachCount()
                                .entries.sortedByDescending { it.value }.take(6)
                        }
                        val maxCount = (cityDistribution.maxOfOrNull { it.value } ?: 1).coerceAtLeast(1)
                        val barColor = MaterialTheme.colorScheme.primary
                        val trackColor = MaterialTheme.colorScheme.surfaceVariant
                        Card(
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Marketplace Inventory by City", style = MaterialTheme.typography.titleMedium)
                                cityDistribution.forEach { (city, count) ->
                                    Column {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(city, style = MaterialTheme.typography.bodySmall)
                                            Text("$count spaces", style = MaterialTheme.typography.labelSmall)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Canvas(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(10.dp)
                                        ) {
                                            drawRect(trackColor, Offset.Zero, size)
                                            drawRect(
                                                color = barColor,
                                                topLeft = Offset.Zero,
                                                size = Size(size.width * (count.toFloat() / maxCount), size.height)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        val flaggedDuplicates = allProperties.count { it.isDuplicateFlagged }
                        val pendingApprovals = allProperties.count { it.listingStatus == ListingStatus.PENDING_APPROVAL }
                        Card(
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Compliance & Quality Summary", style = MaterialTheme.typography.titleMedium)
                                Text("Historical Archive Locked (hidden from public): ${historicalProps.size}", style = MaterialTheme.typography.bodySmall)
                                Text("Pending Listing Reviews: $pendingApprovals", style = MaterialTheme.typography.bodySmall)
                                Text("Duplicate Flagged Listings: $flaggedDuplicates", style = MaterialTheme.typography.bodySmall)
                                Text("Pending User Verifications: ${allUsers.count { it.verificationStatus == VerificationStatus.PENDING }}", style = MaterialTheme.typography.bodySmall)
                                Text("Recorded Audit Events: ${allAuditLogs.size}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                1 -> {
                    item { Text("Member Accounts", style = MaterialTheme.typography.titleMedium) }
                    items(allUsers.filter { it.role != UserRole.ADMIN }, key = { it.id }) { user ->
                        Card(
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${user.fullName} (${user.role.shortLabel})", style = MaterialTheme.typography.titleSmall)
                                    StatusPill(
                                        text = user.verificationStatus.label,
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                Text("${user.city} • RERA: ${user.reraNumber.ifBlank { "N/A" }}", style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onVerifyUser(user, VerificationStatus.VERIFIED) }) { Text("Verify") }
                                    OutlinedButton(onClick = { onVerifyUser(user, VerificationStatus.REJECTED) }) { Text("Reject") }
                                }
                            }
                        }
                    }
                    item { Text("Brokerage Agencies", style = MaterialTheme.typography.titleMedium) }
                    items(allAgencies, key = { it.id }) { agency ->
                        Card(
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(agency.name, style = MaterialTheme.typography.titleSmall)
                                    StatusPill(
                                        text = agency.verificationStatus.label,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Text("${agency.city} • RERA: ${agency.reraRegistration}", style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onVerifyAgency(agency, VerificationStatus.VERIFIED) }) { Text("Approve") }
                                    OutlinedButton(onClick = { onVerifyAgency(agency, VerificationStatus.REJECTED) }) { Text("Flag") }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    if (historicalProps.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Historical Archive Queue (${historicalProps.size})", style = MaterialTheme.typography.titleMedium)
                                InfoNoticeBanner("Historical records (e.g. >30 days or old WhatsApp groups) remain blocked from public discovery until owner/broker re-confirms availability.")
                            }
                        }
                        items(historicalProps, key = { "hist_${it.id}" }) { prop ->
                            Card(
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(prop.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                        StatusPill(
                                            text = "Historical Archive",
                                            containerColor = MaterialTheme.colorScheme.errorContainer,
                                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                    Text(
                                        "${prop.locality}, ${prop.city} • ${IndiaFormatting.formatInrCompact(prop.monthlyRentInr)}/mo",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    if (prop.sourceGroup.isNotBlank() || prop.originalMessageDate.isNotBlank()) {
                                        Text(
                                            "Source: ${prop.sourceGroup.ifBlank { "Group Archive" }} (${prop.originalMessageDate.ifBlank { "Archive Date" }})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Button(
                                        onClick = { reconfirmTarget = prop },
                                        modifier = Modifier.testTag("admin_reconfirm_${prop.id}")
                                    ) {
                                        Text("Re-confirm Fresh Availability & Publish")
                                    }
                                }
                            }
                        }
                    }

                    val importDuplicateCandidates = allImportRecords.filter { it.potentialDuplicateScore >= 60 }
                    if (importDuplicateCandidates.isNotEmpty()) {
                        item {
                            Text(
                                "Imported Duplicate Candidates (${importDuplicateCandidates.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        items(importDuplicateCandidates, key = { "imp_dup_${it.id}" }) { rec ->
                            Card(
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            rec.title.ifBlank { "Untitled Import (${rec.sourceReference})" },
                                            style = MaterialTheme.typography.titleSmall,
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatusPill(
                                            text = "${rec.potentialDuplicateScore}% match",
                                            containerColor = MaterialTheme.colorScheme.errorContainer,
                                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                    Text(
                                        "Submitted by: ${rec.submittedByName} • Matched: ${rec.potentialDuplicateTitle}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        rec.duplicateMatchReason,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "Policy: Cross-broker listings are never auto-merged.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                onReviewImportRecord(
                                                    rec,
                                                    rec.status,
                                                    "Keep Separate - Verified Distinct by Admin"
                                                )
                                            }
                                        ) {
                                            Text("Keep Separate")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                onReviewImportRecord(
                                                    rec,
                                                    ImportRecordStatus.REJECTED,
                                                    "Flagged as Duplicate by Admin"
                                                )
                                            }
                                        ) {
                                            Text("Flag Duplicate")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Card(
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "All Marketplace Listings (${filteredAdminProperties.size} / ${allProperties.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = onSyncLocalDraftsToCloud,
                                        modifier = Modifier.testTag("admin_sync_local_drafts_btn")
                                    ) {
                                        Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Sync Drafts")
                                    }
                                }
                                OutlinedTextField(
                                    value = listingSearch,
                                    onValueChange = { listingSearch = it },
                                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                                    placeholder = { Text("Search title, code, locality, city, owner, or phone…") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("admin_listings_search_input")
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    val statusOptions = listOf(
                                        "ALL" to "All (${allProperties.size})",
                                        "PUBLISHED" to "Published ($publishedCount)",
                                        "DRAFT" to "Draft ($draftCount)",
                                        "CLOSED" to "Closed ($closedCount)"
                                    )
                                    items(statusOptions) { (key, label) ->
                                        FilterChip(
                                            selected = statusFilter == key,
                                            onClick = { statusFilter = key },
                                            label = { Text(label) },
                                            modifier = Modifier.testTag("admin_status_filter_$key")
                                        )
                                    }
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    val purposeOptions = listOf("ALL" to "All Purposes", "RENT" to "Rent", "SALE" to "Sale")
                                    items(purposeOptions) { (key, label) ->
                                        FilterChip(
                                            selected = purposeFilter == key,
                                            onClick = { purposeFilter = key },
                                            label = { Text(label) },
                                            modifier = Modifier.testTag("admin_purpose_filter_$key")
                                        )
                                    }
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    item {
                                        FilterChip(
                                            selected = bhkFilter == null,
                                            onClick = { bhkFilter = null },
                                            label = { Text("All BHK") }
                                        )
                                    }
                                    items(listOf(BhkType.RK_1, BhkType.BHK_1, BhkType.BHK_2, BhkType.BHK_3, BhkType.BHK_4_PLUS)) { bhk ->
                                        FilterChip(
                                            selected = bhkFilter == bhk,
                                            onClick = { bhkFilter = if (bhkFilter == bhk) null else bhk },
                                            label = { Text(bhk.shortLabel) }
                                        )
                                    }
                                }
                                if (topLocalities.isNotEmpty()) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        item {
                                            FilterChip(
                                                selected = localityFilter.isBlank(),
                                                onClick = { localityFilter = "" },
                                                label = { Text("All Localities") }
                                            )
                                        }
                                        items(topLocalities) { loc ->
                                            FilterChip(
                                                selected = localityFilter.equals(loc, ignoreCase = true),
                                                onClick = { localityFilter = if (localityFilter.equals(loc, ignoreCase = true)) "" else loc },
                                                label = { Text(loc) }
                                            )
                                        }
                                    }
                                }
                                if (selectedListingIds.isNotEmpty()) {
                                    val chosen = allProperties.filter { it.id in selectedListingIds }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${chosen.size} selected", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        Button(
                                            onClick = {
                                                onBulkModerateProperties(chosen, ListingStatus.ACTIVE)
                                                selectedListingIds = emptySet()
                                            },
                                            modifier = Modifier.testTag("admin_bulk_publish_btn")
                                        ) { Text("Publish") }
                                        OutlinedButton(
                                            onClick = {
                                                onBulkModerateProperties(chosen, ListingStatus.ARCHIVED)
                                                selectedListingIds = emptySet()
                                            },
                                            modifier = Modifier.testTag("admin_bulk_close_btn")
                                        ) { Text("Close") }
                                        TextButton(onClick = { selectedListingIds = emptySet() }) { Text("Clear") }
                                    }
                                }
                            }
                        }
                    }
                    if (filteredAdminProperties.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No listings match filters",
                                description = "Try clearing filters, or use Add listing / Import CSV/WA to add properties."
                            )
                        }
                    } else {
                        items(filteredAdminProperties, key = { it.id }) { prop ->
                            val isSelected = prop.id in selectedListingIds
                            val priv = listingPrivateMap[prop.id]
                            val priceSuffix = if (prop.purpose.equals("sale", ignoreCase = true)) "" else "/mo"
                            @OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
                            Card(
                                border = BorderStroke(
                                    if (isSelected) 2.dp else 1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface
                                ),
                                modifier = Modifier
                                    .combinedClickable(
                                        onClick = {
                                            if (selectedListingIds.isNotEmpty()) {
                                                selectedListingIds = if (isSelected) selectedListingIds - prop.id else selectedListingIds + prop.id
                                            }
                                        },
                                        onLongClick = {
                                            selectedListingIds = if (isSelected) selectedListingIds - prop.id else selectedListingIds + prop.id
                                        }
                                    )
                                    .testTag("admin_listing_card_${prop.id}")
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = isSelected,
                                            onCheckedChange = { checked ->
                                                selectedListingIds = if (checked) selectedListingIds + prop.id else selectedListingIds - prop.id
                                            },
                                            modifier = Modifier.testTag("admin_select_checkbox_${prop.id}")
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                if (prop.listingCode.isNotBlank()) {
                                                    StatusPill(
                                                        text = prop.listingCode,
                                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                                    )
                                                }
                                                StatusPill(
                                                    text = if (prop.purpose.equals("sale", ignoreCase = true)) "Sale" else "Rent",
                                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                                )
                                            }
                                            Spacer(Modifier.height(2.dp))
                                            Text(prop.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        }
                                        StatusPill(
                                            text = prop.listingStatus.label,
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Text(
                                        text = "${prop.locality}, ${prop.city} • ${IndiaFormatting.formatInr(prop.monthlyRentInr)}$priceSuffix • ${prop.bhkType.shortLabel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Lock,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = "Private: ${priv?.ownerName?.ifBlank { "Not added" } ?: "Not added"} • ${priv?.ownerPhone?.ifBlank { "No phone" } ?: "No phone"}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            if (!priv?.notes.isNullOrBlank()) {
                                                Text(
                                                    text = "Notes: ${priv?.notes}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    if (prop.isDuplicateFlagged) {
                                        StatusPill(
                                            text = "Duplicate Candidate",
                                            containerColor = MaterialTheme.colorScheme.errorContainer,
                                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                editingTarget = prop
                                                showAddEditDialog = true
                                            },
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("admin_edit_${prop.id}")
                                        ) {
                                            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Edit")
                                        }
                                        if (prop.listingStatus != ListingStatus.ACTIVE) {
                                            Button(
                                                onClick = {
                                                    if (prop.historicalStatus == HistoricalDataStatus.HISTORICAL) {
                                                        reconfirmTarget = prop
                                                    } else {
                                                        onModerateProperty(prop, ListingStatus.ACTIVE)
                                                    }
                                                },
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("admin_publish_${prop.id}")
                                            ) { Text("Publish") }
                                        } else {
                                            OutlinedButton(
                                                onClick = { onModerateProperty(prop, ListingStatus.DRAFT) },
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("admin_unpublish_${prop.id}")
                                            ) {
                                                Text("Unpublish")
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = { onModerateProperty(prop, ListingStatus.ARCHIVED) },
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("admin_close_${prop.id}")
                                        ) {
                                            Text("Mark Closed")
                                        }
                                        TextButton(
                                            onClick = { deleteTarget = prop },
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("admin_delete_${prop.id}")
                                        ) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(2.dp))
                                            Text("Delete", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                3 -> {
                    if (allReports.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No active reports or complaints",
                                description = "User-submitted listing flags and compliance complaints appear here."
                            )
                        }
                    } else {
                        items(allReports, key = { it.id }) { rep ->
                            Card(
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("${rep.targetType}: ${rep.targetTitle}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                        StatusPill(
                                            text = rep.status.label,
                                            containerColor = MaterialTheme.colorScheme.errorContainer,
                                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                    Text("Reason: ${rep.reason}", style = MaterialTheme.typography.bodySmall)
                                    if (rep.details.isNotBlank()) {
                                        Text(rep.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { onUpdateReport(rep, ReportStatus.RESOLVED, "Reviewed and resolved by Admin") }) { Text("Resolve") }
                                        OutlinedButton(onClick = { onUpdateReport(rep, ReportStatus.DISMISSED, "Dismissed after check") }) { Text("Dismiss") }
                                    }
                                }
                            }
                        }
                    }
                }
                4 -> {
                    item {
                        Text("Compliance & Admin Audit Logs (${allAuditLogs.size})", style = MaterialTheme.typography.titleMedium)
                    }
                    if (allAuditLogs.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No audit events recorded yet",
                                description = "WhatsApp batch imports, historical availability confirmations, and compliance actions are logged here."
                            )
                        }
                    } else {
                        items(allAuditLogs, key = { it.id }) { log ->
                            Card(
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        StatusPill(
                                            text = log.action,
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Text(
                                            IndiaFormatting.formatIstDateTime(log.createdAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text("${log.actorName} (${log.actorRole}) -> ${log.targetType}:${log.targetId}", style = MaterialTheme.typography.labelMedium)
                                    Text(log.detail, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
                5 -> {
                    item {
                        InfoNoticeBanner(stringResource(R.string.payments_disabled_notice))
                    }
                    val plans = listOf(
                        Triple("Direct Owner / Flatmate", "₹0 / month", "Free residential home, room, and flatmate listings with zero brokerage badge."),
                        Triple("PG & Hostel Operator", "₹0 Trial", "Room-sharing & bed inventory management, occupancy rules, and enquiry tracking."),
                        Triple("Pro Broker & Agency", "Pricing TBD", "Multi-city residential & commercial inventory, CRM, and co-broke workflow.")
                    )
                    items(plans) { (name, price, desc) ->
                        Card(
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(name, style = MaterialTheme.typography.titleMedium)
                                    Text(price, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                }
                                HorizontalDivider()
                                Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                OutlinedButton(onClick = {}, enabled = false) {
                                    Text("Billing Disabled Until Launch")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    reconfirmTarget?.let { prop ->
        var confirmationNote by remember(prop.id) {
            mutableStateOf("Confirmed directly with owner/broker that unit is currently vacant and rent is accurate.")
        }
        AlertDialog(
            onDismissRequest = { reconfirmTarget = null },
            title = { Text("Re-confirm Historical Listing") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("'${prop.title}' is flagged as Historical Archive (${prop.originalMessageDate.ifBlank { "old group data" }}). Enter confirmation notes before making it visible.")
                    OutlinedTextField(
                        value = confirmationNote,
                        onValueChange = { confirmationNote = it },
                        label = { Text("Verification / Callback Note *") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = confirmationNote.isNotBlank(),
                    onClick = {
                        onReconfirmHistoricalProperty(prop, confirmationNote.trim())
                        reconfirmTarget = null
                    }
                ) { Text("Confirm & Publish Live") }
            },
            dismissButton = {
                TextButton(onClick = { reconfirmTarget = null }) { Text("Cancel") }
            }
        )
    }

    deleteTarget?.let { prop ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Listing?") },
            text = {
                Text("Are you sure you want to permanently delete '${prop.title}'? This removes it from both the admin list and public listings.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProperty(prop)
                        selectedListingIds = selectedListingIds - prop.id
                        deleteTarget = null
                    },
                    modifier = Modifier.testTag("admin_confirm_delete_btn")
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }

    if (showAddEditDialog) {
        val editProp = editingTarget
        AdminAddEditListingDialog(
            existingProperty = editProp,
            existingPrivate = editProp?.let { listingPrivateMap[it.id] },
            adminUid = activeUser?.id.orEmpty(),
            onSave = onSaveAdminListing,
            onDismiss = {
                showAddEditDialog = false
                editingTarget = null
            }
        )
    }
}
