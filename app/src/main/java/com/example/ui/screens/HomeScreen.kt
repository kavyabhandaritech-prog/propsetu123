package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddHome
import androidx.compose.material.icons.outlined.Bed
import androidx.compose.material.icons.outlined.BusinessCenter
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BhkType
import com.example.data.model.FlatmateIntent
import com.example.data.model.FlatmateListingEntity
import com.example.data.model.HistoricalDataStatus
import com.example.data.model.IndiaFormatting
import com.example.data.model.IndiaGeoData
import com.example.data.model.ListingStatus
import com.example.data.model.OccupancyType
import com.example.data.model.PropertyCategory
import com.example.data.model.PropertyEntity
import com.example.data.model.RoomSharingType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PropertyCardSkeleton
import com.example.ui.components.PropertyCompactRowCard
import com.example.ui.components.PropertyGridCard
import com.example.ui.components.PropertyPhoto
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalAppStrings

private enum class HomeQuickFilter(val label: String) {
    ALL("All"),
    BHK_1("1 BHK"),
    BHK_2("2 BHK"),
    BHK_3("3 BHK"),
    UNDER_25K("≤ ₹25k"),
    UNDER_40K("≤ ₹40k"),
    ZERO_BROKERAGE("Zero Brokerage"),
    PG_HOSTEL("PG / Hostel"),
    IMMEDIATE("Immediate")
}

private enum class FlatmateHomeQuickFilter(val label: String) {
    ALL("All"),
    UNDER_15K("≤ ₹15k"),
    UNDER_22K("≤ ₹22k"),
    UNDER_30K("≤ ₹30k"),
    IMMEDIATE("Immediate"),
    PRIVATE_ROOM("Private Room"),
    SHARED_ROOM("Shared"),
    WOMEN_ONLY("Women Only")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    properties: List<PropertyEntity>,
    flatmates: List<FlatmateListingEntity>,
    savedIds: List<String>,
    compareIds: List<String>,
    recentlyViewedIds: List<String> = emptyList(),
    showSqMeters: Boolean,
    selectedCity: String = "",
    selectedLocality: String = "",
    discoveryMode: String = "HOME",
    isLoadingFeed: Boolean = false,
    onDiscoveryModeChange: (String) -> Unit = {},
    onSelectLocation: (city: String, locality: String) -> Unit = { _, _ -> },
    onSearchSubmit: (city: String, category: PropertyCategory?, maxBudgetInr: Long?, bhk: BhkType?) -> Unit,
    onQuickNaturalSearch: (IndiaFormatting.QuickSearchParams) -> Unit = { params ->
        onSearchSubmit(params.city, params.category, params.maxRentInr, params.bhk)
    },
    onOpenProperty: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onToggleCompare: (String) -> Unit,
    onNavigateExploreResidential: () -> Unit,
    onNavigateExploreCategory: (PropertyCategory) -> Unit = { onNavigateExploreResidential() },
    onNavigateExploreCommercial: () -> Unit,
    onNavigateFlatmates: () -> Unit,
    onOpenFlatmateWithIntent: (FlatmateIntent?) -> Unit = { onNavigateFlatmates() },
    onPostFlatmateNeed: () -> Unit = onNavigateFlatmates,
    onNavigatePostRequirement: () -> Unit,
    onNavigatePostListing: () -> Unit,
    onNavigateManageRental: () -> Unit = {},
    onNavigateInfoPage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val isFlatmateMode = discoveryMode.equals("FLATMATE", ignoreCase = true)

    var searchQuery by remember { mutableStateOf("") }
    var showLocationDialog by remember { mutableStateOf(false) }
    var homeQuickFilter by remember { mutableStateOf(HomeQuickFilter.ALL) }
    var flatmateQuickFilter by remember { mutableStateOf(FlatmateHomeQuickFilter.ALL) }
    var flatmateIntentFilter by remember { mutableStateOf<FlatmateIntent?>(null) }

    val voiceSearchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                searchQuery = spoken
                onQuickNaturalSearch(IndiaFormatting.parseQuickNaturalSearch(spoken))
            }
        }
    }

    val cityResidentialActive = remember(properties, selectedCity, selectedLocality) {
        val allActive = properties.filter {
            it.listingStatus == ListingStatus.ACTIVE &&
                it.historicalStatus != HistoricalDataStatus.HISTORICAL &&
                it.category.isResidential
        }.ifEmpty {
            properties.filter {
                it.listingStatus == ListingStatus.ACTIVE &&
                    it.historicalStatus != HistoricalDataStatus.HISTORICAL
            }
        }
        val cityFiltered = if (selectedCity.isBlank()) {
            allActive
        } else {
            allActive.filter { it.city.equals(selectedCity, ignoreCase = true) }.ifEmpty { allActive }
        }
        if (selectedLocality.isBlank()) {
            cityFiltered
        } else {
            cityFiltered.filter {
                it.locality.contains(selectedLocality, ignoreCase = true) ||
                    it.address.contains(selectedLocality, ignoreCase = true)
            }.ifEmpty { cityFiltered }
        }
    }

    val filteredHomeProperties = remember(cityResidentialActive, homeQuickFilter, searchQuery) {
        val tokens = searchQuery.trim().lowercase().split(Regex("""[\s,/|]+""")).filter { it.isNotBlank() }
        cityResidentialActive.filter { prop ->
            val corpus = listOf(
                prop.title,
                prop.locality,
                prop.city,
                prop.category.label,
                prop.category.shortLabel,
                prop.bhkType.label,
                prop.bhkType.shortLabel,
                prop.furnishingStatus.label,
                prop.brokerageTerms,
                prop.possessionDate
            ).joinToString(" ").lowercase()
            val compactCorpus = corpus.replace(" ", "")
            val matchesQuery = tokens.isEmpty() || tokens.all { t -> corpus.contains(t) || compactCorpus.contains(t) }
            val matchesChip = when (homeQuickFilter) {
                HomeQuickFilter.ALL -> true
                HomeQuickFilter.BHK_1 -> prop.bhkType == BhkType.BHK_1
                HomeQuickFilter.BHK_2 -> prop.bhkType == BhkType.BHK_2
                HomeQuickFilter.BHK_3 -> prop.bhkType == BhkType.BHK_3
                HomeQuickFilter.UNDER_25K -> prop.monthlyRentInr <= 25_000L
                HomeQuickFilter.UNDER_40K -> prop.monthlyRentInr <= 40_000L
                HomeQuickFilter.ZERO_BROKERAGE -> prop.brokerageTerms.contains("zero", ignoreCase = true) ||
                    prop.brokerageTerms.contains("no brokerage", ignoreCase = true)
                HomeQuickFilter.PG_HOSTEL -> prop.category in listOf(
                    PropertyCategory.PG_COLIVING,
                    PropertyCategory.HOSTEL,
                    PropertyCategory.COLIVING
                )
                HomeQuickFilter.IMMEDIATE -> prop.possessionDate.contains("Immediate", ignoreCase = true)
            }
            matchesQuery && matchesChip
        }
    }

    val cityShowcaseCounts = remember(properties) {
        val activeRes = properties.filter {
            it.listingStatus == ListingStatus.ACTIVE &&
                it.historicalStatus != HistoricalDataStatus.HISTORICAL &&
                it.category.isResidential
        }
        val featuredCities = listOf("Bengaluru", "Mumbai", "Pune", "Hyderabad", "New Delhi", "Gurugram", "Noida")
        featuredCities.mapNotNull { c ->
            val count = activeRes.count { it.city.equals(c, ignoreCase = true) }
            if (count > 0) c to count else null
        } to activeRes.size
    }

    val pgShowcaseHomes = remember(cityResidentialActive) {
        cityResidentialActive.filter {
            it.category in listOf(
                PropertyCategory.PG_COLIVING,
                PropertyCategory.HOSTEL,
                PropertyCategory.COLIVING
            )
        }.take(6)
    }

    val featuredHomes = remember(filteredHomeProperties) {
        filteredHomeProperties.filter { it.isFeatured }.ifEmpty { filteredHomeProperties }.take(6)
    }

    val recentlyViewedProperties = remember(properties, recentlyViewedIds) {
        recentlyViewedIds.mapNotNull { id ->
            properties.firstOrNull {
                it.id == id &&
                    it.listingStatus == ListingStatus.ACTIVE &&
                    it.historicalStatus != HistoricalDataStatus.HISTORICAL
            }
        }.take(4)
    }

    val cityFlatmatesActive = remember(flatmates, selectedCity, selectedLocality) {
        val allActive = flatmates.filter {
            it.status == ListingStatus.ACTIVE &&
                it.historicalStatus != HistoricalDataStatus.HISTORICAL
        }
        val cityFiltered = if (selectedCity.isBlank()) {
            allActive
        } else {
            allActive.filter { it.city.equals(selectedCity, ignoreCase = true) }.ifEmpty { allActive }
        }
        if (selectedLocality.isBlank()) {
            cityFiltered
        } else {
            cityFiltered.filter { it.locality.contains(selectedLocality, ignoreCase = true) }
                .ifEmpty { cityFiltered }
        }
    }

    val filteredFlatmates = remember(
        cityFlatmatesActive,
        flatmateIntentFilter,
        flatmateQuickFilter,
        searchQuery
    ) {
        val q = searchQuery.trim()
        cityFlatmatesActive.filter { mate ->
            val matchesQuery = q.isBlank() || listOf(
                mate.title, mate.locality, mate.city, mate.lifestylePreferences
            ).any { it.contains(q, ignoreCase = true) }
            val matchesIntent = flatmateIntentFilter == null || mate.listingIntent == flatmateIntentFilter
            val matchesChip = when (flatmateQuickFilter) {
                FlatmateHomeQuickFilter.ALL -> true
                FlatmateHomeQuickFilter.UNDER_15K -> mate.rentPerPersonInr <= 15_000L
                FlatmateHomeQuickFilter.UNDER_22K -> mate.rentPerPersonInr <= 22_000L
                FlatmateHomeQuickFilter.UNDER_30K -> mate.rentPerPersonInr <= 30_000L
                FlatmateHomeQuickFilter.IMMEDIATE -> mate.moveInDate.contains("Immediate", ignoreCase = true)
                FlatmateHomeQuickFilter.PRIVATE_ROOM -> mate.roomType == RoomSharingType.PRIVATE_ROOM
                FlatmateHomeQuickFilter.SHARED_ROOM -> mate.roomType != RoomSharingType.PRIVATE_ROOM
                FlatmateHomeQuickFilter.WOMEN_ONLY -> mate.occupancyType == OccupancyType.WOMEN_ONLY
            }
            matchesQuery && matchesIntent && matchesChip
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Clean Location Header + Homes / Flatmates Mode Switcher
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { showLocationDialog = true },
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .testTag("home_location_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocationOn,
                            contentDescription = "Change city or locality",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = when {
                                selectedLocality.isNotBlank() && selectedCity.isNotBlank() -> "$selectedLocality, $selectedCity"
                                selectedCity.isNotBlank() -> selectedCity
                                else -> "All India"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(Modifier.width(10.dp))

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        Surface(
                            onClick = { onDiscoveryModeChange("HOME") },
                            color = if (!isFlatmateMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(17.dp),
                            modifier = Modifier.testTag("home_mode_homes")
                        ) {
                            Text(
                                text = "Homes",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (!isFlatmateMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                        Surface(
                            onClick = { onDiscoveryModeChange("FLATMATE") },
                            color = if (isFlatmateMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(17.dp),
                            modifier = Modifier.testTag("home_mode_flatmates")
                        ) {
                            Text(
                                text = "Flatmates",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isFlatmateMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. Editorial Headline & Prominent Locality Search
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isFlatmateMode) {
                        "Find your next room or housemate"
                    } else {
                        "Homes ready to move into"
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = if (isFlatmateMode) {
                                "Search locality, budget or lifestyle..."
                            } else {
                                "Search locality, 2BHK, or budget (e.g. Indiranagar 35k)"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!isFlatmateMode) {
                                IconButton(
                                    onClick = {
                                        runCatching {
                                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                                putExtra(RecognizerIntent.EXTRA_PROMPT, strings.quickNaturalSearchHint)
                                            }
                                            voiceSearchLauncher.launch(intent)
                                        }
                                    },
                                    modifier = Modifier.testTag("hero_voice_search_button")
                                ) {
                                    Icon(Icons.Outlined.Mic, contentDescription = "Voice search")
                                }
                            }
                            TextButton(
                                onClick = {
                                    if (isFlatmateMode) {
                                        onNavigateFlatmates()
                                    } else if (searchQuery.isNotBlank()) {
                                        onQuickNaturalSearch(IndiaFormatting.parseQuickNaturalSearch(searchQuery))
                                    } else {
                                        onSearchSubmit(selectedCity, null, null, null)
                                    }
                                },
                                modifier = Modifier.testTag("hero_search_button")
                            ) {
                                Text("Search", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hero_natural_search_input")
                )
            }
        }

        if (!isFlatmateMode) {
            // ================= FIND A HOME HOMEPAGE =================

            // 4 Clear Choices: Flats / Rooms / Flatmates / PG
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val choices = listOf(
                        Triple("Flats", "home_choice_flats") { onNavigateExploreCategory(PropertyCategory.RESIDENTIAL_FLAT) },
                        Triple("Rooms", "home_choice_rooms") { onNavigateExploreCategory(PropertyCategory.SINGLE_ROOM) },
                        Triple("Flatmates", "home_choice_flatmates") { onNavigateFlatmates() },
                        Triple("PG", "home_choice_pg") { onNavigateExploreCategory(PropertyCategory.PG_COLIVING) }
                    )
                    choices.forEach { (label, tag, action) ->
                        Surface(
                            onClick = action,
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag(tag)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Conditional "New today" row (only when real listings exist from the last 24h)
            val oneDayAgo = System.currentTimeMillis() - 86_400_000L
            val newToday = cityResidentialActive.filter { it.updatedAt >= oneDayAgo || it.availabilityConfirmedAt >= oneDayAgo }.take(6)
            if (newToday.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "New today",
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(newToday, key = { "today_${it.id}" }) { prop ->
                            PropertyCompactRowCard(
                                property = prop,
                                isSaved = prop.id in savedIds,
                                showSqMeters = showSqMeters,
                                onClick = { onOpenProperty(prop.id) },
                                onToggleSave = { onToggleSave(prop.id) }
                            )
                        }
                    }
                }
            }

            // Conditional "Near metro" row (only when real listings mention metro)
            val nearMetro = cityResidentialActive.filter {
                it.title.contains("metro", ignoreCase = true) ||
                    it.description.contains("metro", ignoreCase = true) ||
                    it.amenitiesCsv.contains("metro", ignoreCase = true)
            }.take(6)
            if (nearMetro.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Near metro",
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(nearMetro, key = { "metro_${it.id}" }) { prop ->
                            PropertyCompactRowCard(
                                property = prop,
                                isSaved = prop.id in savedIds,
                                showSqMeters = showSqMeters,
                                onClick = { onOpenProperty(prop.id) },
                                onToggleSave = { onToggleSave(prop.id) }
                            )
                        }
                    }
                }
            }

            // Quick Filter Chips
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(HomeQuickFilter.entries) { chip ->
                        FilterChip(
                            selected = homeQuickFilter == chip,
                            onClick = {
                                homeQuickFilter = if (homeQuickFilter == chip) HomeQuickFilter.ALL else chip
                            },
                            label = { Text(chip.label, maxLines = 1) },
                            modifier = Modifier.testTag("home_chip_${chip.name}")
                        )
                    }
                }
            }

            // Explore by City Strip
            if (cityShowcaseCounts.first.isNotEmpty()) {
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = selectedCity.isBlank(),
                                onClick = { onSelectLocation("", "") },
                                label = { Text("All India (${cityShowcaseCounts.second})") },
                                modifier = Modifier.testTag("home_city_all")
                            )
                        }
                        items(cityShowcaseCounts.first) { (city, count) ->
                            val isSelected = selectedCity.equals(city, ignoreCase = true)
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    if (isSelected) onSelectLocation("", "") else onSelectLocation(city, "")
                                },
                                label = { Text("$city ($count)") },
                                modifier = Modifier.testTag("home_city_${city.lowercase().replace(" ", "_")}")
                            )
                        }
                    }
                }
            }

            // Featured Homes Carousel
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    SectionHeader(
                        title = if (selectedCity.isBlank()) "Featured Homes" else "Featured in $selectedCity",
                        subtitle = "Clear rent & availability timestamps",
                        actionLabel = "See all",
                        onAction = onNavigateExploreResidential
                    )
                }
                Spacer(Modifier.height(10.dp))
                when {
                    isLoadingFeed && featuredHomes.isEmpty() -> {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(2) { PropertyCardSkeleton(modifier = Modifier.width(296.dp)) }
                        }
                    }
                    featuredHomes.isEmpty() -> {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            EmptyStateCard(
                                title = "No matching homes",
                                description = "Reset the quick filter or browse all cities.",
                                actionLabel = "Reset filters",
                                onAction = {
                                    homeQuickFilter = HomeQuickFilter.ALL
                                    searchQuery = ""
                                }
                            )
                        }
                    }
                    else -> {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(featuredHomes, key = { it.id }) { prop ->
                                PropertyGridCard(
                                    property = prop,
                                    showSqMeters = showSqMeters,
                                    isSaved = savedIds.contains(prop.id),
                                    isCompared = compareIds.contains(prop.id),
                                    onClick = { onOpenProperty(prop.id) },
                                    onToggleSave = { onToggleSave(prop.id) },
                                    onToggleCompare = { onToggleCompare(prop.id) },
                                    modifier = Modifier.width(296.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Recently Viewed Strip (if user opened listings)
            if (recentlyViewedProperties.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        SectionHeader(title = "Recently Viewed")
                        Spacer(Modifier.height(8.dp))
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(recentlyViewedProperties, key = { "home_rv_${it.id}" }) { prop ->
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .width(220.dp)
                                    .clickable { onOpenProperty(prop.id) }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        prop.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${prop.locality}, ${prop.city}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "${IndiaFormatting.formatInrCompact(prop.monthlyRentInr)} / mo",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // PG, Hostels & Co-Living Showcase Strip
            if (pgShowcaseHomes.isNotEmpty() && homeQuickFilter != HomeQuickFilter.PG_HOSTEL) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        SectionHeader(
                            title = if (selectedCity.isBlank()) "PGs, Hostels & Co-Living" else "PGs & Hostels in $selectedCity",
                            subtitle = "Private & twin-sharing beds with clear rules",
                            actionLabel = "See all",
                            onAction = { onNavigateExploreCategory(PropertyCategory.PG_COLIVING) }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(pgShowcaseHomes, key = { "pg_${it.id}" }) { pg ->
                            PropertyGridCard(
                                property = pg,
                                showSqMeters = showSqMeters,
                                isSaved = savedIds.contains(pg.id),
                                isCompared = compareIds.contains(pg.id),
                                onClick = { onOpenProperty(pg.id) },
                                onToggleSave = { onToggleSave(pg.id) },
                                onToggleCompare = { onToggleCompare(pg.id) },
                                modifier = Modifier.width(284.dp)
                            )
                        }
                    }
                }
            }

            // Filtered Homes List (true lazy items so off-screen rows do not compose on frame 1)
            if (filteredHomeProperties.isNotEmpty()) {
                item(key = "home_available_header") {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        SectionHeader(
                            title = "Available Homes (${filteredHomeProperties.size})",
                            subtitle = "Verified availability & transparent deposits",
                            actionLabel = "Filter all",
                            onAction = onNavigateExploreResidential
                        )
                    }
                }
                items(
                    items = filteredHomeProperties.take(12),
                    key = { "home_compact_${it.id}" }
                ) { prop ->
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        PropertyCompactRowCard(
                            property = prop,
                            showSqMeters = showSqMeters,
                            isSaved = savedIds.contains(prop.id),
                            onClick = { onOpenProperty(prop.id) },
                            onToggleSave = { onToggleSave(prop.id) }
                        )
                    }
                }
                if (filteredHomeProperties.size > 6) {
                    item(key = "home_explore_all_btn") {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            OutlinedButton(
                                onClick = onNavigateExploreResidential,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("home_explore_all_homes_btn")
                            ) {
                                Text("Explore all ${filteredHomeProperties.size} homes")
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        } else {
            // ================= FIND A FLATMATE HOMEPAGE =================

            // Two Focused Flatmate Journeys: Find a Room | Find a Flatmate
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val isRoomSelected = flatmateIntentFilter == FlatmateIntent.LOOKING_FOR_FLATMATE
                    val isMateSelected = flatmateIntentFilter == FlatmateIntent.LOOKING_FOR_ROOM

                    Card(
                        onClick = {
                            flatmateIntentFilter = if (isRoomSelected) null else FlatmateIntent.LOOKING_FOR_FLATMATE
                        },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isRoomSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (isRoomSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_flatmate_find_room")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Bed,
                                contentDescription = null,
                                tint = if (isRoomSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "Find a Room",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isRoomSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Vacant rooms in shared flats",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isRoomSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                    }

                    Card(
                        onClick = {
                            flatmateIntentFilter = if (isMateSelected) null else FlatmateIntent.LOOKING_FOR_ROOM
                        },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isMateSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (isMateSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_flatmate_find_mate")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PeopleOutline,
                                contentDescription = null,
                                tint = if (isMateSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "Find a Flatmate",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isMateSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Renters seeking co-residents",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isMateSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                    }
                }
            }

            // Simple Budget & Move-in Filter Chips
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(FlatmateHomeQuickFilter.entries) { chip ->
                        FilterChip(
                            selected = flatmateQuickFilter == chip,
                            onClick = {
                                flatmateQuickFilter = if (flatmateQuickFilter == chip) {
                                    FlatmateHomeQuickFilter.ALL
                                } else {
                                    chip
                                }
                            },
                            label = { Text(chip.label, maxLines = 1) },
                            modifier = Modifier.testTag("home_fm_chip_${chip.name}")
                        )
                    }
                }
            }

            // Active Vacancies Section (true lazy items so off-screen cards do not compose on frame 1)
            item(key = "home_flatmate_header") {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    SectionHeader(
                        title = "Active Vacancies (${filteredFlatmates.size})",
                        subtitle = if (selectedCity.isBlank()) "Shared flats across India" else "In $selectedCity",
                        actionLabel = "See all",
                        onAction = { onOpenFlatmateWithIntent(flatmateIntentFilter) }
                    )
                }
            }
            if (filteredFlatmates.isEmpty()) {
                item(key = "home_flatmate_empty") {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        EmptyStateCard(
                            title = "No matching vacancies",
                            description = "Try clearing budget or city filters, or post your room need.",
                            actionLabel = "Reset filters",
                            onAction = {
                                flatmateQuickFilter = FlatmateHomeQuickFilter.ALL
                                flatmateIntentFilter = null
                                searchQuery = ""
                            }
                        )
                    }
                }
            } else {
                items(
                    items = filteredFlatmates.take(8),
                    key = { "home_fm_${it.id}" }
                ) { mate ->
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        FlatmateHomeCard(
                            mate = mate,
                            onOpenFlatmates = { onOpenFlatmateWithIntent(mate.listingIntent) }
                        )
                    }
                }
            }
            item(key = "home_post_flatmate_footer") {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    OutlinedButton(
                        onClick = onPostFlatmateNeed,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("home_post_flatmate_btn")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Post a Vacant Room or Flatmate Need")
                    }
                }
            }
        }

        // 3. Restrained Footer Actions (Owner / Commercial / Privacy)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onNavigatePostListing,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("home_cta_list_property")
                    ) {
                        Icon(Icons.Outlined.AddHome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("List Property", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onNavigateExploreCommercial,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("home_commercial_vertical_cta")
                    ) {
                        Icon(Icons.Outlined.BusinessCenter, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Commercial", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = onNavigatePostRequirement) { Text(strings.postNeed) }
                    TextButton(onClick = onNavigateManageRental) { Text(strings.manageMyRental) }
                    TextButton(onClick = { onNavigateInfoPage("privacy") }) { Text("Privacy") }
                }
            }
        }
    }

    if (showLocationDialog) {
        var dialogCity by remember(selectedCity) { mutableStateOf(selectedCity) }
        var dialogLocality by remember(selectedLocality) { mutableStateOf(selectedLocality) }
        AlertDialog(
            onDismissRequest = { showLocationDialog = false },
            title = { Text("Choose City & Locality") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = dialogCity.isBlank(),
                            onClick = { dialogCity = "" },
                            label = { Text("All Cities") }
                        )
                        IndiaGeoData.majorCities.take(8).forEach { city ->
                            FilterChip(
                                selected = dialogCity.equals(city, ignoreCase = true),
                                onClick = { dialogCity = city },
                                label = { Text(city) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = dialogLocality,
                        onValueChange = { dialogLocality = it },
                        label = { Text("Locality (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSelectLocation(dialogCity, dialogLocality)
                    showLocationDialog = false
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showLocationDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun FlatmateHomeCard(
    mate: FlatmateListingEntity,
    onOpenFlatmates: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenFlatmates() }
            .testTag("home_flatmate_card_${mate.id}"),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                PropertyPhoto(
                    photoRef = mate.photoRefsCsv,
                    category = PropertyCategory.FLATMATE_SHARE,
                    contentDescription = mate.title,
                    targetWidthPx = 720,
                    targetHeightPx = 405,
                    modifier = Modifier.matchParentSize()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    StatusPill(
                        text = mate.listingIntent.shortLabel,
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                    StatusPill(
                        text = mate.moveInDate,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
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
                        text = "${IndiaFormatting.formatInrCompact(mate.rentPerPersonInr)} / mo per person",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    StatusPill(
                        text = "${mate.bhkConfiguration.shortLabel} • ${mate.roomType.shortLabel}",
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = mate.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${mate.locality}, ${mate.city} • ${mate.occupancyType.shortLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Connect",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}
