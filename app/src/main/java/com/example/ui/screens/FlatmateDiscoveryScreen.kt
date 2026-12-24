package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BhkType
import com.example.data.model.FlatmateCompatibilityResult
import com.example.data.model.FlatmateIntent
import com.example.data.model.FlatmateListingEntity
import com.example.data.model.FurnishingStatus
import com.example.data.model.IndiaFormatting
import com.example.data.model.IndiaGeoData
import com.example.data.model.ListingStatus
import com.example.data.model.OccupancyType
import com.example.data.model.PropertyCategory
import com.example.data.model.RoomSharingType
import com.example.data.model.UserProfileEntity
import com.example.data.remote.AiUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InfoNoticeBanner
import com.example.ui.components.PropertyCardSkeleton
import com.example.ui.components.PropertyPhoto
import com.example.ui.components.StatusPill
import com.example.ui.state.FlatmateFilter
import com.example.ui.state.PendingAuthAction
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FlatmateDiscoveryScreen(
    activeUser: UserProfileEntity?,
    filter: FlatmateFilter,
    filteredResults: List<FlatmateCompatibilityResult>,
    allFlatmates: List<FlatmateListingEntity>,
    aiExplainState: AiUiState<String>,
    isGuest: Boolean = false,
    isLoadingFeed: Boolean = false,
    isLoadingMore: Boolean = false,
    hasMoreCloudPages: Boolean = false,
    feedErrorMessage: String? = null,
    onLoadMore: () -> Unit = {},
    onRetryFeed: () -> Unit = {},
    onRequireAuth: (PendingAuthAction) -> Unit = {},
    onUpdateFilter: ((FlatmateFilter) -> FlatmateFilter) -> Unit,
    onResetFilters: () -> Unit,
    onExplainMatchWithAi: (candidate: FlatmateListingEntity, seekerBrief: String) -> Unit,
    onResetExplainAi: () -> Unit,
    onSubmitConnectEnquiry: (candidate: FlatmateListingEntity, message: String) -> Unit,
    onSaveFlatmateListing: (FlatmateListingEntity, () -> Unit) -> Unit,
    onUpdateFlatmateStatus: (FlatmateListingEntity, ListingStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showCreateSheet by remember { mutableStateOf(false) }
    var connectTarget by remember { mutableStateOf<FlatmateListingEntity?>(null) }
    var explainTargetId by remember { mutableStateOf<String?>(null) }
    var visibleLimit by remember { mutableIntStateOf(20) }

    LaunchedEffect(filter) {
        visibleLimit = 20
    }

    val pagedResults = remember(filteredResults, visibleLimit) {
        filteredResults.take(visibleLimit)
    }

    val myPosts = remember(allFlatmates, activeUser, isGuest) {
        if (isGuest || activeUser == null) emptyList()
        else allFlatmates.filter { it.posterUserId == activeUser.id }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + Post Flatmate Need CTA
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Find a Flatmate",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Separate discovery for shared flats, replacement roommates, and private rooms.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (isGuest) onRequireAuth(PendingAuthAction.PostFlatmateNeed)
                                else showCreateSheet = true
                            },
                            modifier = Modifier.testTag("post_flatmate_btn")
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Post Need")
                        }
                    }
                    InfoNoticeBanner(
                        text = "Privacy & Honesty Notice: Phone numbers stay hidden until you connect. Preferences are self-reported — PropSetu and AI cannot guarantee personal compatibility; always meet or video-call first."
                    )
                }
            }
        }

        // Search & Lifestyle Filters
        item {
            OutlinedTextField(
                value = filter.query,
                onValueChange = { q -> onUpdateFilter { it.copy(query = q) } },
                placeholder = { Text("Search Indiranagar, Koramangala, non-smoking, veg...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (filter.query.isNotBlank()) {
                        IconButton(onClick = { onUpdateFilter { it.copy(query = "") } }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("flatmate_search_input")
            )
        }

        // Intent Filter Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filter.intent == null,
                        onClick = { onUpdateFilter { it.copy(intent = null) } },
                        label = { Text("All Intents") }
                    )
                }
                items(FlatmateIntent.entries) { intent ->
                    FilterChip(
                        selected = filter.intent == intent,
                        onClick = {
                            onUpdateFilter { it.copy(intent = if (it.intent == intent) null else intent) }
                        },
                        label = { Text(intent.shortLabel) },
                        modifier = Modifier.testTag("flatmate_intent_${intent.name}")
                    )
                }
            }
        }

        // City, Room Sharing & Budget Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val hasFilters = filter.city.isNotBlank() || filter.intent != null ||
                    filter.roomType != null || filter.occupancyType != null ||
                    filter.maxBudgetInr != null || filter.query.isNotBlank() ||
                    filter.moveInDate.isNotBlank() || filter.locality.isNotBlank()
                if (hasFilters) {
                    item {
                        FilterChip(
                            selected = true,
                            onClick = onResetFilters,
                            label = { Text("Reset") },
                            trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        )
                    }
                }
                items(listOf("Immediate" to "Immediate", "Next Month" to "1")) { (label, token) ->
                    FilterChip(
                        selected = filter.moveInDate == token,
                        onClick = {
                            onUpdateFilter { it.copy(moveInDate = if (it.moveInDate == token) "" else token) }
                        },
                        label = { Text("Move-in: $label") }
                    )
                }
                items(listOf("Bengaluru", "Mumbai", "Pune", "New Delhi", "Gurugram", "Hyderabad")) { city ->
                    FilterChip(
                        selected = filter.city.equals(city, ignoreCase = true),
                        onClick = {
                            onUpdateFilter { it.copy(city = if (it.city.equals(city, true)) "" else city) }
                        },
                        label = { Text(city) }
                    )
                }
                items(listOf(RoomSharingType.PRIVATE_ROOM, RoomSharingType.TWIN_SHARING)) { rt ->
                    FilterChip(
                        selected = filter.roomType == rt,
                        onClick = {
                            onUpdateFilter { it.copy(roomType = if (it.roomType == rt) null else rt) }
                        },
                        label = { Text(rt.shortLabel) }
                    )
                }
                items(
                    listOf(
                        OccupancyType.WOMEN_ONLY to "Women Only",
                        OccupancyType.MEN_ONLY to "Men Only"
                    )
                ) { (occ, label) ->
                    FilterChip(
                        selected = filter.occupancyType == occ,
                        onClick = {
                            onUpdateFilter { it.copy(occupancyType = if (it.occupancyType == occ) null else occ) }
                        },
                        label = { Text(label) }
                    )
                }
                items(listOf(15000L, 22000L, 30000L)) { cap ->
                    FilterChip(
                        selected = filter.maxBudgetInr == cap,
                        onClick = {
                            onUpdateFilter { it.copy(maxBudgetInr = if (it.maxBudgetInr == cap) null else cap) }
                        },
                        label = { Text("≤ ${IndiaFormatting.formatInrCompact(cap)}/mo") }
                    )
                }
            }
        }

        // Optional Lifestyle Compatibility Preference Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val lifestyleOptions = listOf(
                    "Non-smoking" to "non-smoking",
                    "Vegetarian" to "veg",
                    "Quiet Hours" to "quiet",
                    "WFH Friendly" to "wfh",
                    "Students" to "student",
                    "Tidy Kitchen" to "tidy"
                )
                items(lifestyleOptions) { (label, token) ->
                    val selected = filter.query.equals(token, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = {
                            onUpdateFilter { it.copy(query = if (selected) "" else token) }
                        },
                        label = { Text(label) },
                        modifier = Modifier.testTag("flatmate_lifestyle_${token.replace("-", "_")}")
                    )
                }
            }
        }

        // User's Own Flatmate Posts Strip
        if (myPosts.isNotEmpty()) {
            item {
                Card(
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Your Flatmate Posts (${myPosts.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        myPosts.forEach { mine ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mine.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${mine.locality}, ${mine.city} • ${mine.status.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = {
                                    val next = if (mine.status == ListingStatus.ACTIVE) ListingStatus.PAUSED else ListingStatus.ACTIVE
                                    onUpdateFlatmateStatus(mine, next)
                                }) {
                                    Text(if (mine.status == ListingStatus.ACTIVE) "Pause" else "Activate")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!feedErrorMessage.isNullOrBlank()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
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
                        TextButton(onClick = onRetryFeed) { Text("Retry") }
                    }
                }
            }
        }

        // Results Count
        item {
            Text(
                text = "${filteredResults.size} compatible flatmate & room share posts",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (isLoadingFeed && filteredResults.isEmpty()) {
            items(2) { PropertyCardSkeleton() }
        } else if (filteredResults.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No flatmate posts match right now",
                    description = "Try clearing city or budget filters, or post your own room / flatmate requirement.",
                    icon = Icons.Outlined.PeopleOutline,
                    actionLabel = "Post Flatmate Need",
                    onAction = {
                        if (isGuest) onRequireAuth(PendingAuthAction.PostFlatmateNeed)
                        else showCreateSheet = true
                    }
                )
            }
        } else {
            items(pagedResults, key = { it.listing.id }) { result ->
                val mate = result.listing
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("flatmate_card_${mate.id}"),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(152.dp)
                        ) {
                            PropertyPhoto(
                                photoRef = mate.photoRefsCsv,
                                category = PropertyCategory.FLATMATE_SHARE,
                                contentDescription = mate.title,
                                modifier = Modifier.matchParentSize()
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPill(
                                        text = mate.listingIntent.shortLabel,
                                        containerColor = MaterialTheme.colorScheme.secondary,
                                        contentColor = MaterialTheme.colorScheme.onSecondary
                                    )
                                    StatusPill(
                                        text = "${result.compatibilityPercentage}% Match",
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    if (mate.id.startsWith("test_") || mate.title.contains("[TEST DATA]")) {
                                        StatusPill(
                                            text = "TEST DATA",
                                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                            contentColor = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    IconButton(
                                        onClick = {
                                            val text = buildString {
                                                append("Flatmate Post on PropSetu:\n${mate.title}\n")
                                                append("${mate.locality}, ${mate.city} • ${mate.bhkConfiguration.label} (${mate.roomType.label})\n")
                                                append("Rent/person: ${IndiaFormatting.formatInr(mate.rentPerPersonInr)}/mo | Deposit: ${IndiaFormatting.formatInr(mate.depositPerPersonInr)}\n")
                                                append("Preferences: ${mate.occupancyType.label} • ${mate.brokerageNote}")
                                            }
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, text)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "Share flatmate post"))
                                        }
                                    ) {
                                        Icon(Icons.Outlined.Share, contentDescription = "Share flatmate post", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "${IndiaFormatting.formatInrCompact(mate.rentPerPersonInr)} / mo per person",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Deposit ${IndiaFormatting.formatInrCompact(mate.depositPerPersonInr)} • ${mate.brokerageNote}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (mate.isVerifiedPoster) {
                                    StatusPill(
                                        text = "Verified",
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                        icon = Icons.Outlined.Verified
                                    )
                                }
                            }

                            Text(mate.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Posted by ${mate.posterName} (${mate.posterRoleLabel}) • ${mate.locality}, ${mate.city}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusPill(
                                    text = mate.bhkConfiguration.label,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                StatusPill(
                                    text = mate.roomType.label,
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                StatusPill(
                                    text = mate.occupancyType.shortLabel,
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                StatusPill(
                                    text = "Move-in: ${mate.moveInDate}",
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Text(
                                text = "Lifestyle: ${mate.lifestylePreferences}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "House Rules: ${mate.houseRules}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (result.highlights.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    result.highlights.forEach { hl ->
                                        Text(
                                            text = "• $hl",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                }
                            }

                            // Privacy protection line
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (mate.hideContactUntilConnected) {
                                            "Contact hidden until intro accepted (${mate.contactMasked.ifBlank { "+91 ••••• •••••" }})"
                                        } else {
                                            "Contact hint: ${mate.contactMasked}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            // Inline Gemini AI Explanation for active card
                            if (explainTargetId == mate.id) {
                                when (aiExplainState) {
                                    is AiUiState.Loading -> {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                            Spacer(Modifier.width(8.dp))
                                            Text("Evaluating compatibility with Gemini AI...", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    is AiUiState.Success -> {
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                            shape = MaterialTheme.shapes.small,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Text("AI Compatibility Note", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                                Spacer(Modifier.height(4.dp))
                                                Text(aiExplainState.data, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                    is AiUiState.Error -> {
                                        Text(aiExplainState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                    }
                                    else -> {}
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        explainTargetId = mate.id
                                        val seekerBrief = buildString {
                                            append("City: ${filter.city.ifBlank { activeUser?.city ?: "Any" }}; ")
                                            append("Max Budget: ${filter.maxBudgetInr ?: 25000}; ")
                                            append("Occupancy: ${filter.occupancyType?.label ?: "Flexible"}; ")
                                            append("Keywords: ${filter.lifestyleKeywords.ifBlank { filter.query.ifBlank { "Tidy, working professional/student" } }}")
                                        }
                                        onResetExplainAi()
                                        onExplainMatchWithAi(mate, seekerBrief)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Why It Fits")
                                }
                                Button(
                                    onClick = {
                                        if (isGuest) onRequireAuth(PendingAuthAction.ConnectFlatmate(mate.id))
                                        else connectTarget = mate
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("flatmate_connect_btn_${mate.id}")
                                ) {
                                    Text("Connect")
                                }
                            }
                        }
                    }
                }
            }

            if (filteredResults.size > visibleLimit || hasMoreCloudPages) {
                item {
                    OutlinedButton(
                        onClick = {
                            if (filteredResults.size > visibleLimit) visibleLimit += 20
                            else onLoadMore()
                        },
                        enabled = !isLoadingMore,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("flatmate_load_more_btn")
                    ) {
                        if (isLoadingMore) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Loading more...")
                        } else if (filteredResults.size > visibleLimit) {
                            Text("Show more (${filteredResults.size - visibleLimit} remaining)")
                        } else {
                            Text("Load more posts")
                        }
                    }
                }
            }
        }
    }

    // Connect / Intro Message Dialog
    val target = connectTarget
    if (target != null) {
        var introMsg by remember(target.id) {
            mutableStateOf("Hi ${target.posterName}, I saw your flatmate post in ${target.locality}. I'm looking to move in ${target.moveInDate}. Would love to connect!")
        }
        AlertDialog(
            onDismissRequest = { connectTarget = null },
            title = { Text("Connect with ${target.posterName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${target.title} (${IndiaFormatting.formatInrCompact(target.rentPerPersonInr)}/mo)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = introMsg,
                        onValueChange = { introMsg = it },
                        label = { Text("Intro Message") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSubmitConnectEnquiry(target, introMsg)
                        connectTarget = null
                    },
                    enabled = introMsg.isNotBlank()
                ) { Text("Send Intro") }
            },
            dismissButton = {
                TextButton(onClick = { connectTarget = null }) { Text("Cancel") }
            }
        )
    }

    if (showCreateSheet) {
        CreateFlatmateSheet(
            activeUser = activeUser,
            onDismiss = { showCreateSheet = false },
            onSave = { entity ->
                onSaveFlatmateListing(entity) {
                    showCreateSheet = false
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateFlatmateSheet(
    activeUser: UserProfileEntity?,
    onDismiss: () -> Unit,
    onSave: (FlatmateListingEntity) -> Unit
) {
    var intent by remember { mutableStateOf(FlatmateIntent.LOOKING_FOR_FLATMATE) }
    var title by remember { mutableStateOf("") }
    var city by remember { mutableStateOf(activeUser?.city?.ifBlank { "Bengaluru" } ?: "Bengaluru") }
    var locality by remember { mutableStateOf("") }
    var bhk by remember { mutableStateOf(BhkType.BHK_2) }
    var roomType by remember { mutableStateOf(RoomSharingType.PRIVATE_ROOM) }
    var occupancy by remember { mutableStateOf(OccupancyType.WORKING_PROFESSIONALS) }
    var furnishing by remember { mutableStateOf(FurnishingStatus.FULLY_FURNISHED) }
    var rent by remember { mutableStateOf("") }
    var deposit by remember { mutableStateOf("") }
    var moveIn by remember { mutableStateOf("Immediate") }
    var lifestyle by remember { mutableStateOf("Non-smoking, tidy kitchen, chill") }
    var rules by remember { mutableStateOf("Respect quiet hours after 11 PM") }
    var hideContact by remember { mutableStateOf(true) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text("Post Flatmate Need or Room Share", style = MaterialTheme.typography.titleLarge)
                Text("Zero Brokerage flatmate posts go live immediately with contact privacy enabled.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                Text("Intent", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(FlatmateIntent.entries) { item ->
                        FilterChip(
                            selected = intent == item,
                            onClick = { intent = item },
                            label = { Text(item.shortLabel) }
                        )
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Headline *") },
                    placeholder = { Text("e.g. Need 1 flatmate for master bedroom in 2BHK Indiranagar") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        label = { Text("City *") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = locality,
                        onValueChange = { locality = it },
                        label = { Text("Locality *") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
            }
            item {
                Text("BHK & Room Type", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BhkType.entries.filter { it != BhkType.NOT_APPLICABLE }) { b ->
                        FilterChip(selected = bhk == b, onClick = { bhk = b }, label = { Text(b.shortLabel) })
                    }
                    items(RoomSharingType.entries.filter { it != RoomSharingType.ENTIRE_HOME }) { r ->
                        FilterChip(selected = roomType == r, onClick = { roomType = r }, label = { Text(r.shortLabel) })
                    }
                }
            }
            item {
                Text("Resident Preference", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(OccupancyType.entries) { occ ->
                        FilterChip(selected = occupancy == occ, onClick = { occupancy = occ }, label = { Text(occ.shortLabel) })
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rent,
                        onValueChange = { rent = it.filter(Char::isDigit) },
                        label = { Text("Rent / Person (₹) *") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = deposit,
                        onValueChange = { deposit = it.filter(Char::isDigit) },
                        label = { Text("Deposit / Person (₹)") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
            }
            item {
                OutlinedTextField(
                    value = moveIn,
                    onValueChange = { moveIn = it },
                    label = { Text("Move-in Date") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
            item {
                OutlinedTextField(
                    value = lifestyle,
                    onValueChange = { lifestyle = it },
                    label = { Text("Lifestyle Preferences") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                OutlinedTextField(
                    value = rules,
                    onValueChange = { rules = it },
                    label = { Text("House Rules") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = hideContact, onCheckedChange = { hideContact = it })
                    Text("Hide phone number until intro accepted")
                }
            }
            item {
                Button(
                    onClick = {
                        val rentVal = rent.toLongOrNull() ?: 15000L
                        val depVal = deposit.toLongOrNull() ?: (rentVal * 2)
                        val phoneDigits = (activeUser?.phone ?: "").filter(Char::isDigit)
                        val masked = if (phoneDigits.length >= 4) "+91 ${phoneDigits.take(4)}• •••••" else "+91 98••• •••••"
                        onSave(
                            FlatmateListingEntity(
                                id = "mate_${UUID.randomUUID().toString().take(8)}",
                                posterUserId = activeUser?.id ?: "",
                                posterName = activeUser?.fullName ?: "Flatmate Member",
                                posterRoleLabel = activeUser?.role?.shortLabel ?: "Flatmate",
                                listingIntent = intent,
                                title = title.trim().ifBlank { "${intent.shortLabel} in ${locality.ifBlank { city }}" },
                                city = city.trim().ifBlank { "Bengaluru" },
                                state = IndiaGeoData.cityToState[city.trim()] ?: "Karnataka",
                                locality = locality.trim().ifBlank { "Central" },
                                bhkConfiguration = bhk,
                                roomType = roomType,
                                occupancyType = occupancy,
                                furnishingStatus = furnishing,
                                rentPerPersonInr = rentVal,
                                depositPerPersonInr = depVal,
                                moveInDate = moveIn.trim().ifBlank { "Immediate" },
                                lifestylePreferences = lifestyle.trim(),
                                houseRules = rules.trim(),
                                contactMasked = masked,
                                hideContactUntilConnected = hideContact
                            )
                        )
                    },
                    enabled = title.isNotBlank() && locality.isNotBlank() && (rent.toLongOrNull() ?: 0L) > 0L,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Publish Flatmate Post")
                }
            }
        }
    }
}
