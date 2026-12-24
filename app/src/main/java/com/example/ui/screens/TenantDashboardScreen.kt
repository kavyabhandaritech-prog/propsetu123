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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BhkType
import com.example.data.model.EnquiryEntity
import com.example.data.model.FlatmateListingEntity
import com.example.data.model.IndiaFormatting
import com.example.data.model.ListingStatus
import com.example.data.model.PropertyEntity
import com.example.data.model.PropertyMatchResult
import com.example.data.model.SavedSearchEntity
import com.example.data.model.SiteVisitEntity
import com.example.data.model.TenantRequirementEntity
import com.example.data.model.UserProfileEntity
import com.example.data.model.UserRole
import com.example.data.model.WorkspaceMode
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricStatTile
import com.example.ui.components.PropertyCompactRowCard
import com.example.ui.components.StatusPill

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TenantDashboardScreen(
    activeUser: UserProfileEntity?,
    allProperties: List<PropertyEntity>,
    allFlatmates: List<FlatmateListingEntity> = emptyList(),
    savedIds: List<String>,
    compareIds: List<String>,
    savedSearches: List<SavedSearchEntity>,
    myRequirements: List<TenantRequirementEntity>,
    recommendedMatches: List<PropertyMatchResult>,
    myEnquiries: List<EnquiryEntity>,
    myVisits: List<SiteVisitEntity>,
    showSqMeters: Boolean,
    onOpenProperty: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onToggleCompare: (String) -> Unit = {},
    onApplySavedSearch: (SavedSearchEntity) -> Unit,
    onDeleteSavedSearch: (String) -> Unit,
    onNavigatePostRequirement: () -> Unit,
    onNavigateExplore: () -> Unit,
    onNavigateFlatmates: () -> Unit = {},
    onUpdateFlatmateStatus: (FlatmateListingEntity, ListingStatus) -> Unit = { _, _ -> },
    workspaceMode: WorkspaceMode? = null
) {
    val isFlatmatePoster = workspaceMode == WorkspaceMode.FLATMATE_POSTER
    val isFlatmateRole = isFlatmatePoster ||
        workspaceMode == WorkspaceMode.FLATMATE_SEEKER ||
        (workspaceMode == null && activeUser?.role == UserRole.FLATMATE_SEEKER)
    var selectedTab by remember(activeUser?.id, workspaceMode) {
        mutableIntStateOf(if (isFlatmatePoster || isFlatmateRole) 3 else 0)
    }
    val tabs = listOf("Matches", "Saved", "Requirements", "Flatmate Posts", "Enquiries & Visits")
    val savedProperties = remember(allProperties, savedIds) {
        allProperties.filter { savedIds.contains(it.id) }
    }
    val myFlatmatePosts = remember(allFlatmates, activeUser) {
        allFlatmates.filter { it.posterUserId == activeUser?.id }
    }
    var showCompareDialog by remember { mutableStateOf(false) }
    val comparedProperties = remember(allProperties, compareIds) {
        compareIds.mapNotNull { id -> allProperties.firstOrNull { it.id == id } }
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
                    modifier = Modifier.testTag("tenant_tab_$idx")
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = when {
                            isFlatmatePoster -> "${activeUser?.fullName ?: "Member"} • Vacant Room & Flatmate Posts"
                            isFlatmateRole -> "${activeUser?.fullName ?: "Member"} • Flatmate & Room Search"
                            else -> "${activeUser?.fullName ?: "Renter"} • Rental Workspace"
                        },
                        style = MaterialTheme.typography.titleLarge
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricStatTile("Matches", "${recommendedMatches.size}", Modifier.weight(1f))
                        MetricStatTile("Saved", "${savedProperties.size}", Modifier.weight(1f))
                        MetricStatTile(
                            label = if (isFlatmateRole) "Flatmate Posts" else "Enquiries",
                            value = if (isFlatmateRole) "${myFlatmatePosts.size}" else "${myEnquiries.size}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onNavigatePostRequirement,
                            modifier = Modifier.weight(1f).testTag("tenant_post_req_btn")
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(" Post Need")
                        }
                        if (isFlatmateRole) {
                            OutlinedButton(
                                onClick = onNavigateFlatmates,
                                modifier = Modifier.weight(1f).testTag("tenant_open_flatmates_btn")
                            ) {
                                Icon(Icons.Outlined.PeopleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(" Find Flatmate")
                            }
                        } else if (comparedProperties.size >= 2) {
                            OutlinedButton(
                                onClick = { showCompareDialog = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Compare (${comparedProperties.size})")
                            }
                        }
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    if (recommendedMatches.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No matched homes yet",
                                description = "Post your home, room, or PG requirement to see transparent rule-based property matches.",
                                actionLabel = "Post Need",
                                onAction = onNavigatePostRequirement
                            )
                        }
                    } else {
                        items(recommendedMatches, key = { "${it.property.id}_${it.requirement.id}" }) { match ->
                            val isCompared = compareIds.contains(match.property.id)
                            val isZeroBrokerage = match.property.brokerageTerms.contains("zero", true) ||
                                match.property.brokerageTerms.contains("no brok", true)
                            Card(
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenProperty(match.property.id) }
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            StatusPill(
                                                text = "${match.matchPercentage}% Match",
                                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                                icon = Icons.Outlined.CheckCircle
                                            )
                                            if (match.property.bhkType != BhkType.NOT_APPLICABLE) {
                                                StatusPill(
                                                    text = match.property.bhkType.shortLabel,
                                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                            if (isZeroBrokerage) {
                                                StatusPill(
                                                    text = "Zero Brokerage",
                                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                                )
                                            }
                                            if (match.matchedCityTarget.isNotBlank() && match.requirement.expansionMode) {
                                                StatusPill(
                                                    text = match.matchedCityTarget,
                                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${IndiaFormatting.formatInrCompact(match.property.monthlyRentInr)}/mo",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(match.property.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${match.property.locality}, ${match.property.city} • ${IndiaFormatting.formatArea(match.property.carpetAreaSqFt, showSqMeters)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    HorizontalDivider()
                                    match.criteriaBreakdown.forEach { criterion ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                "${criterion.label}: ${criterion.detail}",
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                "${criterion.pointsEarned}/${criterion.maxPoints}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (criterion.matched) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { onToggleCompare(match.property.id) },
                                        modifier = Modifier.fillMaxWidth().testTag("tenant_match_compare_${match.property.id}")
                                    ) {
                                        Text(if (isCompared) "Added to Compare (Tap to Remove)" else "Add to Compare (Up to 3)")
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    if (savedSearches.isNotEmpty()) {
                        item {
                            Text("Saved Searches", style = MaterialTheme.typography.titleMedium)
                        }
                        items(savedSearches, key = { it.id }) { search ->
                            Card(
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onApplySavedSearch(search) }
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(search.title, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${search.city.ifBlank { "All India" }} • ${if (search.maxBudgetInr > 0) "Max ${IndiaFormatting.formatInrCompact(search.maxBudgetInr)}" else "Any budget"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onDeleteSavedSearch(search.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete saved search")
                                    }
                                }
                            }
                        }
                    }
                    item { Text("Saved Homes & PGs (${savedProperties.size})", style = MaterialTheme.typography.titleMedium) }
                    if (savedProperties.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No saved properties",
                                description = "Bookmark flats, houses, rooms, PGs, or commercial spaces while browsing to compare them here.",
                                actionLabel = "Find a Home",
                                onAction = onNavigateExplore
                            )
                        }
                    } else {
                        items(savedProperties, key = { it.id }) { prop ->
                            PropertyCompactRowCard(
                                property = prop,
                                showSqMeters = showSqMeters,
                                isSaved = true,
                                onClick = { onOpenProperty(prop.id) },
                                onToggleSave = { onToggleSave(prop.id) }
                            )
                        }
                    }
                }
                2 -> {
                    if (myRequirements.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No posted requirements",
                                description = "Tell owners and brokers what flat, independent house, room, or PG you need.",
                                actionLabel = "Post Need",
                                onAction = onNavigatePostRequirement
                            )
                        }
                    } else {
                        items(myRequirements, key = { it.id }) { req ->
                            Card(
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            StatusPill(
                                                text = req.category.label,
                                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            if (req.bhkPreference != BhkType.NOT_APPLICABLE) {
                                                StatusPill(
                                                    text = req.bhkPreference.shortLabel,
                                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                        }
                                        Text(req.status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text("${req.city} (${req.preferredLocalities})", style = MaterialTheme.typography.titleSmall)
                                    if (req.expansionMode) {
                                        val planCities = com.example.data.model.CityExpansionPlanCodec.decode(req.multiCityPlanJson)
                                            .joinToString(", ") { it.city }
                                        Text(
                                            "Multi-City Expansion (${req.branchCount} branches): ${planCities.ifBlank { req.city }}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        "Budget: ${IndiaFormatting.formatInrCompact(req.minBudgetInr)}–${IndiaFormatting.formatInrCompact(req.maxBudgetInr)} • Preferred: ${req.occupancyPreference.label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "Timeline: ${req.possessionTimeline}${if (req.zeroBrokerageOnly) " • Zero Brokerage Only" else ""}",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }
                3 -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Your Flatmate Posts (${myFlatmatePosts.size})", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = onNavigateFlatmates) {
                                Text("Browse Flatmates")
                            }
                        }
                    }
                    if (myFlatmatePosts.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No flatmate posts yet",
                                description = "Looking for a flatmate for a spare room or looking to join a shared flat? Post in the dedicated Find a Flatmate feed.",
                                actionLabel = "Open Find a Flatmate",
                                onAction = onNavigateFlatmates,
                                icon = Icons.Outlined.PeopleOutline
                            )
                        }
                    } else {
                        items(myFlatmatePosts, key = { it.id }) { fm ->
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
                                        StatusPill(
                                            text = fm.listingIntent.shortLabel,
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        StatusPill(
                                            text = fm.status.label,
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Text(fm.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${fm.locality}, ${fm.city} • ${IndiaFormatting.formatInrCompact(fm.rentPerPersonInr)}/person • ${fm.roomType.label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (fm.status != ListingStatus.ACTIVE) {
                                            Button(onClick = { onUpdateFlatmateStatus(fm, ListingStatus.ACTIVE) }) {
                                                Text("Reactivate")
                                            }
                                        } else {
                                            OutlinedButton(onClick = { onUpdateFlatmateStatus(fm, ListingStatus.PAUSED) }) {
                                                Text("Pause")
                                            }
                                            OutlinedButton(onClick = { onUpdateFlatmateStatus(fm, ListingStatus.RENTED) }) {
                                                Text("Mark Filled")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                4 -> {
                    item { Text("My Enquiries & Intros (${myEnquiries.size})", style = MaterialTheme.typography.titleMedium) }
                    if (myEnquiries.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No enquiries sent",
                                description = "Open any home, PG, or flatmate post to send an enquiry or schedule a visit."
                            )
                        }
                    } else {
                        items(myEnquiries, key = { it.id }) { enq ->
                            Card(
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(enq.propertyTitle, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                        StatusPill(
                                            text = enq.stage.label,
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                    Text("Contact: ${enq.assignedBrokerName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(enq.message, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    item {
                        Spacer(Modifier.height(6.dp))
                        Text("Scheduled Visits (${myVisits.size})", style = MaterialTheme.typography.titleMedium)
                    }
                    items(myVisits, key = { it.id }) { visit ->
                        Card(
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(visit.propertyTitle, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    StatusPill(
                                        text = visit.status.label,
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                                Text("${visit.scheduledDate} • ${visit.scheduledSlot}", style = MaterialTheme.typography.bodySmall)
                                Text("With ${visit.brokerName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCompareDialog && comparedProperties.size >= 2) {
        ComparePropertiesDialog(
            properties = comparedProperties,
            showSqMeters = showSqMeters,
            onDismiss = { showCompareDialog = false }
        )
    }
}
