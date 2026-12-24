package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.BusinessCenter
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.model.ExploreViewMode
import com.example.data.model.FurnishingStatus
import com.example.data.model.IndiaFormatting
import com.example.data.model.IndiaGeoData
import com.example.data.model.OccupancyType
import com.example.data.model.PropertyCategory
import com.example.data.model.PropertyEntity
import com.example.data.model.PropertySort
import com.example.data.model.RoomSharingType
import com.example.data.model.SavedSearchEntity
import com.example.data.remote.AiUiState
import com.example.data.remote.InterpretedRequirement
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PropertyCardSkeleton
import com.example.ui.components.PropertyCompactRowCard
import com.example.ui.components.PropertyGridCard
import com.example.ui.components.PropertyMapCanvas
import com.example.ui.state.MarketplaceVertical
import com.example.ui.state.PropertySearchFilter
import com.example.ui.theme.LocalAppStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    filter: PropertySearchFilter,
    filteredProperties: List<PropertyEntity>,
    allProperties: List<PropertyEntity>,
    savedIds: List<String>,
    compareIds: List<String>,
    savedSearches: List<SavedSearchEntity>,
    recentlyViewedIds: List<String>,
    showSqMeters: Boolean,
    isLoadingFeed: Boolean = false,
    isLoadingMore: Boolean = false,
    hasMoreCloudPages: Boolean = false,
    feedErrorMessage: String? = null,
    onLoadMore: () -> Unit = {},
    onRetryFeed: () -> Unit = {},
    aiRequirementState: AiUiState<InterpretedRequirement> = AiUiState.Idle,
    onInterpretWithAi: (query: String, defaultCity: String) -> Unit = { _, _ -> },
    onResetAiRequirement: () -> Unit = {},
    onUpdateFilter: ((PropertySearchFilter) -> PropertySearchFilter) -> Unit,
    onResetFilters: () -> Unit,
    onSaveSearch: (String) -> Unit,
    onApplySavedSearch: (SavedSearchEntity) -> Unit,
    onOpenProperty: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onToggleCompare: (String) -> Unit,
    onClearCompare: () -> Unit,
    onToggleSqMeters: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var showFilterSheet by remember { mutableStateOf(false) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var showSaveSearchDialog by remember { mutableStateOf(false) }
    var showCompareDialog by remember { mutableStateOf(false) }
    var visibleLimit by remember { mutableIntStateOf(20) }

    LaunchedEffect(filter) {
        visibleLimit = 20
    }

    val pagedProperties = remember(filteredProperties, visibleLimit) {
        filteredProperties.take(visibleLimit)
    }

    val comparedProperties = remember(allProperties, compareIds) {
        compareIds.mapNotNull { id -> allProperties.firstOrNull { it.id == id } }
    }
    val recentlyViewedProperties = remember(allProperties, recentlyViewedIds) {
        recentlyViewedIds.mapNotNull { id -> allProperties.firstOrNull { it.id == id } }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Vertical Toggle: Residential Homes (default) vs Commercial Spaces
            val verticals = listOf(MarketplaceVertical.RESIDENTIAL, MarketplaceVertical.COMMERCIAL)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                verticals.forEachIndexed { index, vert ->
                    SegmentedButton(
                        selected = filter.vertical == vert,
                        onClick = {
                            onUpdateFilter {
                                it.copy(
                                    vertical = vert,
                                    category = null,
                                    selectedBhk = if (vert == MarketplaceVertical.COMMERCIAL) null else it.selectedBhk
                                )
                            }
                        },
                        shape = SegmentedButtonDefaults.itemShape(index, verticals.size),
                        icon = {
                            Icon(
                                imageVector = if (vert == MarketplaceVertical.RESIDENTIAL) Icons.Outlined.Home else Icons.Outlined.BusinessCenter,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("vertical_tab_${vert.name}")
                    ) {
                        Text(vert.label)
                    }
                }
            }

            OutlinedTextField(
                value = filter.query,
                onValueChange = { q -> onUpdateFilter { it.copy(query = q) } },
                placeholder = {
                    Text(
                        if (filter.vertical == MarketplaceVertical.COMMERCIAL) {
                            "Search city, locality, e.g. 'Office in Pune under 2L'"
                        } else {
                            "Search e.g. '2BHK Indiranagar under 35k zero brokerage'"
                        }
                    )
                },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (filter.query.length >= 6) {
                            IconButton(
                                onClick = {
                                    onInterpretWithAi(filter.query, filter.city.ifBlank { "Bengaluru" })
                                },
                                modifier = Modifier.testTag("explore_ai_interpret_btn")
                            ) {
                                if (aiRequirementState is AiUiState.Loading) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(
                                        Icons.Outlined.AutoAwesome,
                                        contentDescription = "Understand search with Gemini AI",
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                        if (filter.query.isNotBlank()) {
                            IconButton(onClick = {
                                onUpdateFilter { it.copy(query = "") }
                                onResetAiRequirement()
                            }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                            }
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("explore_search_input")
            )

            // Reviewable AI Interpretation Banner
            if (aiRequirementState is AiUiState.Success) {
                val parsed = aiRequirementState.data
                Card(
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(parsed.summaryNote, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Text(strings.reviewNotice, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                onUpdateFilter {
                                    it.copy(
                                        vertical = if (parsed.category.isCommercial) MarketplaceVertical.COMMERCIAL else MarketplaceVertical.RESIDENTIAL,
                                        query = "",
                                        city = parsed.city,
                                        locality = parsed.preferredLocalities.substringBefore(",").trim(),
                                        category = parsed.category,
                                        selectedBhk = parsed.bhkPreference.takeIf { b -> b != BhkType.NOT_APPLICABLE },
                                        zeroBrokerageOnly = parsed.zeroBrokerageOnly,
                                        maxRentInr = parsed.maxBudgetInr.takeIf { m -> m > 0 },
                                        minAreaSqFt = parsed.minAreaSqFt.takeIf { a -> a > 0 }
                                    )
                                }
                                onResetAiRequirement()
                            }) { Text("Apply AI Filters") }
                            TextButton(onClick = onResetAiRequirement) { Text("Dismiss") }
                        }
                    }
                }
            } else if (aiRequirementState is AiUiState.Error) {
                Text(aiRequirementState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showFilterSheet = true },
                        modifier = Modifier.testTag("explore_filters_button")
                    ) {
                        Icon(Icons.Outlined.FilterList, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Filters")
                    }
                    Box {
                        OutlinedButton(
                            onClick = { sortMenuOpen = true },
                            modifier = Modifier.testTag("explore_sort_button")
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(filter.sort.label.substringBefore(":"))
                        }
                        DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                            PropertySort.entries.forEach { sortOption ->
                                DropdownMenuItem(
                                    text = { Text(sortOption.label) },
                                    onClick = {
                                        onUpdateFilter { it.copy(sort = sortOption) }
                                        sortMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showSaveSearchDialog = true },
                        modifier = Modifier.testTag("save_search_button")
                    ) {
                        Icon(Icons.Outlined.BookmarkAdd, contentDescription = "Save current search")
                    }
                    FilterChip(
                        selected = showSqMeters,
                        onClick = onToggleSqMeters,
                        label = { Text(if (showSqMeters) "sq.m." else "sq.ft.") }
                    )
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ExploreViewMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = filter.viewMode == mode,
                        onClick = { onUpdateFilter { it.copy(viewMode = mode) } },
                        shape = SegmentedButtonDefaults.itemShape(index, ExploreViewMode.entries.size),
                        icon = {
                            val icon = when (mode) {
                                ExploreViewMode.GRID -> Icons.Outlined.GridView
                                ExploreViewMode.LIST -> Icons.AutoMirrored.Outlined.ViewList
                                ExploreViewMode.MAP -> Icons.Outlined.Map
                            }
                            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    ) {
                        Text(mode.label)
                    }
                }
            }
        }

        if (comparedProperties.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = MaterialTheme.shapes.small
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Compare (${comparedProperties.size}/3 selected)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Row {
                        TextButton(onClick = onClearCompare) { Text("Clear") }
                        Button(
                            onClick = { showCompareDialog = true },
                            enabled = comparedProperties.size >= 2,
                            modifier = Modifier.testTag("open_compare_button")
                        ) {
                            Icon(Icons.Outlined.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Compare")
                        }
                    }
                }
            }
        }

        // Quick Residential + City Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val hasActiveFilters = filter.city.isNotBlank() || filter.state.isNotBlank() ||
                filter.category != null || filter.selectedBhk != null ||
                filter.maxRentInr != null || filter.maxDepositInr != null ||
                filter.minAreaSqFt != null || filter.verifiedBrokerOnly ||
                filter.zeroBrokerageOnly || filter.acRequired || filter.selectedOccupancy != null ||
                filter.furnishing != null || filter.immediatePossessionOnly

            if (hasActiveFilters) {
                item {
                    FilterChip(
                        selected = true,
                        onClick = onResetFilters,
                        label = { Text("Reset") },
                        trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(14.dp)) }
                    )
                }
            }

            if (filter.vertical == MarketplaceVertical.RESIDENTIAL) {
                items(listOf(20000L to "≤ ₹20k", 35000L to "≤ ₹35k", 50000L to "≤ ₹50k")) { (cap, label) ->
                    FilterChip(
                        selected = filter.maxRentInr == cap,
                        onClick = {
                            onUpdateFilter { it.copy(maxRentInr = if (it.maxRentInr == cap) null else cap) }
                        },
                        label = { Text(label) }
                    )
                }
                items(BhkType.entries.filter { it != BhkType.NOT_APPLICABLE }) { bhk ->
                    FilterChip(
                        selected = filter.selectedBhk == bhk,
                        onClick = {
                            onUpdateFilter { it.copy(selectedBhk = if (it.selectedBhk == bhk) null else bhk) }
                        },
                        label = { Text(bhk.shortLabel) }
                    )
                }
                items(
                    listOf(
                        PropertyCategory.RESIDENTIAL_FLAT to "Flats",
                        PropertyCategory.PG_COLIVING to "PG",
                        PropertyCategory.HOSTEL to "Hostel",
                        PropertyCategory.INDEPENDENT_HOUSE to "Houses",
                        PropertyCategory.STUDIO_APARTMENT to "1RK / Studio"
                    )
                ) { (cat, label) ->
                    FilterChip(
                        selected = filter.category == cat,
                        onClick = {
                            onUpdateFilter { it.copy(category = if (it.category == cat) null else cat) }
                        },
                        label = { Text(label) }
                    )
                }
                items(
                    listOf(
                        OccupancyType.WOMEN_ONLY to "Women",
                        OccupancyType.MEN_ONLY to "Men",
                        OccupancyType.FAMILY to "Family"
                    )
                ) { (occ, label) ->
                    FilterChip(
                        selected = filter.selectedOccupancy == occ,
                        onClick = {
                            onUpdateFilter { it.copy(selectedOccupancy = if (it.selectedOccupancy == occ) null else occ) }
                        },
                        label = { Text(label) }
                    )
                }
                items(listOf(FurnishingStatus.FULLY_FURNISHED to "Furnished", FurnishingStatus.SEMI_FURNISHED to "Semi-Furnished")) { (f, label) ->
                    FilterChip(
                        selected = filter.furnishing == f,
                        onClick = {
                            onUpdateFilter { it.copy(furnishing = if (it.furnishing == f) null else f) }
                        },
                        label = { Text(label) }
                    )
                }
                item {
                    FilterChip(
                        selected = filter.immediatePossessionOnly,
                        onClick = { onUpdateFilter { it.copy(immediatePossessionOnly = !it.immediatePossessionOnly) } },
                        label = { Text("Immediate") }
                    )
                }
                item {
                    FilterChip(
                        selected = filter.zeroBrokerageOnly,
                        onClick = { onUpdateFilter { it.copy(zeroBrokerageOnly = !it.zeroBrokerageOnly) } },
                        label = { Text("Zero Brokerage") }
                    )
                }
            }

            items(savedSearches) { saved ->
                FilterChip(
                    selected = false,
                    onClick = { onApplySavedSearch(saved) },
                    label = { Text("Saved: ${saved.title}") }
                )
            }
            items(listOf("Bengaluru", "Mumbai", "Pune", "Hyderabad", "New Delhi", "Gurugram", "Noida")) { city ->
                FilterChip(
                    selected = filter.city.equals(city, ignoreCase = true),
                    onClick = {
                        onUpdateFilter {
                            it.copy(city = if (it.city.equals(city, true)) "" else city)
                        }
                    },
                    label = { Text(city) }
                )
            }
        }

        // Removable Active Filters Summary Strip
        val activeFilterTags = buildList {
            if (filter.city.isNotBlank()) add("City: ${filter.city}" to { onUpdateFilter { it.copy(city = "") } })
            if (filter.locality.isNotBlank()) add("Area: ${filter.locality}" to { onUpdateFilter { it.copy(locality = "") } })
            filter.category?.let { c -> add(c.shortLabel to { onUpdateFilter { it.copy(category = null) } }) }
            filter.selectedBhk?.let { b -> add(b.shortLabel to { onUpdateFilter { it.copy(selectedBhk = null) } }) }
            filter.maxRentInr?.let { r -> add("≤ ${IndiaFormatting.formatInrCompact(r)}" to { onUpdateFilter { it.copy(maxRentInr = null) } }) }
            filter.furnishing?.let { f -> add(f.label to { onUpdateFilter { it.copy(furnishing = null) } }) }
            filter.selectedOccupancy?.let { o -> add(o.shortLabel to { onUpdateFilter { it.copy(selectedOccupancy = null) } }) }
            if (filter.zeroBrokerageOnly) add("Zero Brokerage" to { onUpdateFilter { it.copy(zeroBrokerageOnly = false) } })
            if (filter.immediatePossessionOnly) add("Immediate" to { onUpdateFilter { it.copy(immediatePossessionOnly = false) } })
            if (filter.verifiedBrokerOnly) add("Verified Only" to { onUpdateFilter { it.copy(verifiedBrokerOnly = false) } })
        }
        if (activeFilterTags.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(activeFilterTags) { (label, onClear) ->
                    FilterChip(
                        selected = true,
                        onClick = onClear,
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                        trailingIcon = {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear $label", modifier = Modifier.size(14.dp))
                        }
                    )
                }
            }
        }

        if (!feedErrorMessage.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = feedErrorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onRetryFeed) {
                        Text("Retry")
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                val showingText = if (filteredProperties.size > pagedProperties.size) {
                    "Showing ${pagedProperties.size} of ${filteredProperties.size} ${if (filter.vertical == MarketplaceVertical.RESIDENTIAL) "homes" else "spaces"}"
                } else {
                    "${filteredProperties.size} ${if (filter.vertical == MarketplaceVertical.RESIDENTIAL) "homes" else "spaces"} found"
                }
                Text(
                    text = showingText,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isLoadingFeed && filteredProperties.isEmpty()) {
                items(3) {
                    PropertyCardSkeleton()
                }
            } else if (filteredProperties.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No matching listings",
                        description = "Try widening your rent/deposit budget, BHK, or switching city filters.",
                        actionLabel = "Reset All Filters",
                        onAction = onResetFilters
                    )
                }
            } else {
                when (filter.viewMode) {
                    ExploreViewMode.MAP -> {
                        item {
                            PropertyMapCanvas(
                                properties = pagedProperties,
                                showSqMeters = showSqMeters,
                                onOpenProperty = onOpenProperty
                            )
                        }
                    }
                    ExploreViewMode.LIST -> {
                        items(pagedProperties, key = { it.id }) { prop ->
                            PropertyCompactRowCard(
                                property = prop,
                                showSqMeters = showSqMeters,
                                isSaved = savedIds.contains(prop.id),
                                onClick = { onOpenProperty(prop.id) },
                                onToggleSave = { onToggleSave(prop.id) }
                            )
                        }
                    }
                    ExploreViewMode.GRID -> {
                        items(pagedProperties, key = { it.id }) { prop ->
                            PropertyGridCard(
                                property = prop,
                                showSqMeters = showSqMeters,
                                isSaved = savedIds.contains(prop.id),
                                isCompared = compareIds.contains(prop.id),
                                onClick = { onOpenProperty(prop.id) },
                                onToggleSave = { onToggleSave(prop.id) },
                                onToggleCompare = { onToggleCompare(prop.id) }
                            )
                        }
                    }
                }

                if (filteredProperties.size > visibleLimit || hasMoreCloudPages) {
                    item {
                        OutlinedButton(
                            onClick = {
                                if (filteredProperties.size > visibleLimit) {
                                    visibleLimit += 20
                                } else {
                                    onLoadMore()
                                }
                            },
                            enabled = !isLoadingMore,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("explore_load_more_btn")
                        ) {
                            if (isLoadingMore) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Loading more...")
                            } else if (filteredProperties.size > visibleLimit) {
                                Text("Show more (${filteredProperties.size - visibleLimit} remaining)")
                            } else {
                                Text("Load more listings")
                            }
                        }
                    }
                }
            }

            if (recentlyViewedProperties.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Recently Viewed",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(recentlyViewedProperties, key = { "rv_${it.id}" }) { prop ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .width(220.dp)
                                    .clickable { onOpenProperty(prop.id) }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(prop.title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                    Text(
                                        "${prop.locality}, ${prop.city}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    Text(
                                        "${IndiaFormatting.formatInrCompact(prop.monthlyRentInr)}/mo",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        FilterModalSheet(
            filter = filter,
            onApply = { newFilter ->
                onUpdateFilter { newFilter }
                showFilterSheet = false
            },
            onReset = {
                onResetFilters()
                showFilterSheet = false
            },
            onDismiss = { showFilterSheet = false }
        )
    }

    if (showSaveSearchDialog) {
        var title by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveSearchDialog = false },
            title = { Text("Save Home Search") },
            text = {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Search Label") },
                    placeholder = { Text("e.g. Bengaluru 2BHK < ₹35k") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onSaveSearch(title)
                    showSaveSearchDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveSearchDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showCompareDialog && comparedProperties.size >= 2) {
        ComparePropertiesDialog(
            properties = comparedProperties,
            showSqMeters = showSqMeters,
            onDismiss = { showCompareDialog = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterModalSheet(
    filter: PropertySearchFilter,
    onApply: (PropertySearchFilter) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var state by remember { mutableStateOf(filter.state) }
    var city by remember { mutableStateOf(filter.city) }
    var locality by remember { mutableStateOf(filter.locality) }
    var category by remember { mutableStateOf(filter.category) }
    var selectedBhk by remember { mutableStateOf(filter.selectedBhk) }
    var minRent by remember { mutableStateOf(filter.minRentInr?.toString() ?: "") }
    var maxRent by remember { mutableStateOf(filter.maxRentInr?.toString() ?: "") }
    var maxDeposit by remember { mutableStateOf(filter.maxDepositInr?.toString() ?: "") }
    var minArea by remember { mutableStateOf(filter.minAreaSqFt?.toString() ?: "") }
    var maxArea by remember { mutableStateOf(filter.maxAreaSqFt?.toString() ?: "") }
    var furnishing by remember { mutableStateOf(filter.furnishing) }
    var selectedOccupancy by remember { mutableStateOf(filter.selectedOccupancy) }
    var selectedSharing by remember { mutableStateOf(filter.selectedRoomSharing) }
    var zeroBrokerageOnly by remember { mutableStateOf(filter.zeroBrokerageOnly) }
    var acRequired by remember { mutableStateOf(filter.acRequired) }
    var kitchenRequired by remember { mutableStateOf(filter.kitchenRequired) }
    var floor by remember { mutableStateOf(filter.floorContains) }
    var minParking by remember { mutableStateOf(filter.minParking?.toString() ?: "") }
    var immediateOnly by remember { mutableStateOf(filter.immediatePossessionOnly) }
    var verifiedOnly by remember { mutableStateOf(filter.verifiedBrokerOnly) }
    var availableOnly by remember { mutableStateOf(filter.availableOnly) }
    var showAdvanced by remember { mutableStateOf(false) }

    val availableCategories = when (filter.vertical) {
        MarketplaceVertical.RESIDENTIAL -> PropertyCategory.homeDiscoveryCategories
        MarketplaceVertical.COMMERCIAL -> PropertyCategory.commercialCategories
        MarketplaceVertical.ALL -> PropertyCategory.entries
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Filter ${filter.vertical.label}", style = MaterialTheme.typography.titleLarge)
                        Text(strings.quickFiltersTitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = onReset) { Text("Reset") }
                }
            }
            item {
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    label = { Text("1. City / Location") },
                    placeholder = { Text("e.g. Bengaluru, Mumbai, Pune") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
            item {
                Text("2. Category", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(availableCategories) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = if (category == cat) null else cat },
                            label = { Text(cat.shortLabel) }
                        )
                    }
                }
            }
            if (filter.vertical != MarketplaceVertical.COMMERCIAL) {
                item {
                    Text("3. BHK Configuration", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(4.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(BhkType.entries.filter { it != BhkType.NOT_APPLICABLE }) { bhk ->
                            FilterChip(
                                selected = selectedBhk == bhk,
                                onClick = { selectedBhk = if (selectedBhk == bhk) null else bhk },
                                label = { Text(bhk.label) }
                            )
                        }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = maxRent,
                        onValueChange = { maxRent = it.filter(Char::isDigit) },
                        label = { Text("Max Rent (₹/mo)") },
                        placeholder = { Text(if (filter.vertical == MarketplaceVertical.COMMERCIAL) "e.g. 250000" else "e.g. 35000") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = maxDeposit,
                        onValueChange = { maxDeposit = it.filter(Char::isDigit) },
                        label = { Text("Max Deposit (₹)") },
                        placeholder = { Text("e.g. 100000") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
            }
            item {
                OutlinedButton(
                    onClick = { showAdvanced = !showAdvanced },
                    modifier = Modifier.fillMaxWidth().testTag("toggle_advanced_filters_btn")
                ) {
                    Text(strings.moreFilters)
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        if (showAdvanced) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = null
                    )
                }
            }

            if (showAdvanced) {
                item {
                    OutlinedTextField(
                        value = locality,
                        onValueChange = { locality = it },
                        label = { Text("Locality / Micro-Market") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
                if (filter.vertical != MarketplaceVertical.COMMERCIAL) {
                    item {
                        Text("Resident / Occupancy Preference", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(OccupancyType.entries) { occ ->
                                FilterChip(
                                    selected = selectedOccupancy == occ,
                                    onClick = { selectedOccupancy = if (selectedOccupancy == occ) null else occ },
                                    label = { Text(occ.shortLabel) }
                                )
                            }
                        }
                    }
                    item {
                        Text("Room / Unit Sharing", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(RoomSharingType.entries) { rt ->
                                FilterChip(
                                    selected = selectedSharing == rt,
                                    onClick = { selectedSharing = if (selectedSharing == rt) null else rt },
                                    label = { Text(rt.shortLabel) }
                                )
                            }
                        }
                    }
                }
                item {
                    Text("State / UT", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(IndiaGeoData.statesAndUTs.take(10)) { st ->
                            FilterChip(
                                selected = state.equals(st, true),
                                onClick = { state = if (state.equals(st, true)) "" else st },
                                label = { Text(st) }
                            )
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = minRent,
                            onValueChange = { minRent = it.filter(Char::isDigit) },
                            label = { Text("Min Rent (₹)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = minArea,
                            onValueChange = { minArea = it.filter(Char::isDigit) },
                            label = { Text("Min Area (sq.ft.)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                }
                item {
                    Text("Furnishing Status", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(FurnishingStatus.entries) { f ->
                            FilterChip(
                                selected = furnishing == f,
                                onClick = { furnishing = if (furnishing == f) null else f },
                                label = { Text(f.label) }
                            )
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = floor,
                            onValueChange = { floor = it },
                            label = { Text("Floor (e.g. 2nd)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = minParking,
                            onValueChange = { minParking = it.filter(Char::isDigit) },
                            label = { Text("Min Parking") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                }
                item {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = zeroBrokerageOnly, onCheckedChange = { zeroBrokerageOnly = it })
                            Text("Zero / No Brokerage Only")
                        }
                        if (filter.vertical != MarketplaceVertical.COMMERCIAL) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = acRequired, onCheckedChange = { acRequired = it })
                                Text("Air Conditioning (AC) Included")
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = kitchenRequired, onCheckedChange = { kitchenRequired = it })
                                Text("Kitchen Access Required")
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = immediateOnly, onCheckedChange = { immediateOnly = it })
                            Text("Immediate Move-In Only")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = verifiedOnly, onCheckedChange = { verifiedOnly = it })
                            Text("Verified Owner / Broker Only")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = availableOnly, onCheckedChange = { availableOnly = it })
                            Text("Active & Live Availability Only")
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        onApply(
                            filter.copy(
                                state = state.trim(),
                                city = city.trim(),
                                locality = locality.trim(),
                                category = category,
                                selectedBhk = selectedBhk,
                                minRentInr = minRent.toLongOrNull(),
                                maxRentInr = maxRent.toLongOrNull(),
                                maxDepositInr = maxDeposit.toLongOrNull(),
                                minAreaSqFt = minArea.toIntOrNull(),
                                maxAreaSqFt = maxArea.toIntOrNull(),
                                furnishing = furnishing,
                                selectedOccupancy = selectedOccupancy,
                                selectedRoomSharing = selectedSharing,
                                zeroBrokerageOnly = zeroBrokerageOnly,
                                acRequired = acRequired,
                                kitchenRequired = kitchenRequired,
                                floorContains = floor.trim(),
                                minParking = minParking.toIntOrNull(),
                                immediatePossessionOnly = immediateOnly,
                                verifiedBrokerOnly = verifiedOnly,
                                availableOnly = availableOnly
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Apply Filters")
                }
            }
        }
    }
}

@Composable
fun ComparePropertiesDialog(
    properties: List<PropertyEntity>,
    showSqMeters: Boolean,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Compare Rentals (${properties.size}/3)") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    CompareRow("Listing", properties.map { it.title })
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    CompareRow("City & Locality", properties.map { "${it.locality}, ${it.city}" })
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    CompareRow("Type & BHK", properties.map {
                        if (it.bhkType != BhkType.NOT_APPLICABLE) "${it.bhkType.label} • ${it.category.shortLabel}"
                        else it.category.label
                    })
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    CompareRow("Monthly Rent", properties.map { IndiaFormatting.formatInr(it.monthlyRentInr) })
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    CompareRow("Security Deposit", properties.map { IndiaFormatting.formatInr(it.securityDepositInr) })
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    CompareRow("Brokerage", properties.map { it.brokerageTerms.ifBlank { "Standard" } })
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    CompareRow("Move-in Outlay (Rent + Deposit)", properties.map { IndiaFormatting.formatInrCompact(it.monthlyRentInr + it.securityDepositInr) })
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    CompareRow("Carpet Area", properties.map { IndiaFormatting.formatArea(it.carpetAreaSqFt, showSqMeters) })
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    CompareRow("Furnishing", properties.map { it.furnishingStatus.label })
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    CompareRow("Occupancy & Extras", properties.map { "${it.occupancyType.shortLabel} • AC: ${if (it.hasAc) "Yes" else "No"}" })
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    CompareRow("Freshness", properties.map { "${IndiaFormatting.evaluateFreshness(it.availabilityConfirmedAt).label} (${IndiaFormatting.formatIstDate(it.availabilityConfirmedAt)})" })
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
private fun CompareRow(label: String, values: List<String>) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(2.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            values.forEach { v ->
                Text(
                    text = v,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
