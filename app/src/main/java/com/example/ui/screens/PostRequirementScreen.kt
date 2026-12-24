package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.BhkType
import com.example.data.model.CityExpansionPlanCodec
import com.example.data.model.CityExpansionTarget
import com.example.data.model.IndiaFormatting
import com.example.data.model.IndiaGeoData
import com.example.data.model.OccupancyType
import com.example.data.model.PropertyCategory
import com.example.data.model.TenantRequirementEntity
import com.example.data.model.UserProfileEntity
import com.example.data.remote.AiUiState
import com.example.data.remote.InterpretedRequirement
import com.example.ui.theme.LocalAppStrings
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostRequirementScreen(
    activeUser: UserProfileEntity?,
    aiRequirementState: AiUiState<InterpretedRequirement> = AiUiState.Idle,
    onInterpretWithAi: (query: String, defaultCity: String) -> Unit = { _, _ -> },
    onResetAiRequirement: () -> Unit = {},
    onBack: () -> Unit,
    onSubmitRequirement: (TenantRequirementEntity) -> Unit
) {
    val strings = LocalAppStrings.current
    var naturalPrompt by remember { mutableStateOf("") }

    var businessName by remember { mutableStateOf(activeUser?.companyOrAgencyName ?: "") }
    var showPublicly by remember { mutableStateOf(false) }
    var contactName by remember { mutableStateOf(activeUser?.fullName ?: "") }
    var contactPhone by remember { mutableStateOf(activeUser?.phone ?: "") }
    var contactEmail by remember { mutableStateOf(activeUser?.email ?: "") }
    var category by remember { mutableStateOf(PropertyCategory.RESIDENTIAL_FLAT) }
    var bhkPreference by remember { mutableStateOf(BhkType.BHK_2) }
    var occupancyPreference by remember { mutableStateOf(OccupancyType.ANY) }
    var zeroBrokerageOnly by remember { mutableStateOf(false) }
    var city by remember { mutableStateOf(activeUser?.city?.ifBlank { "Bengaluru" } ?: "Bengaluru") }
    var state by remember { mutableStateOf(activeUser?.state?.ifBlank { "Karnataka" } ?: "Karnataka") }
    var localities by remember { mutableStateOf("Indiranagar, Koramangala") }
    var minArea by remember { mutableStateOf("750") }
    var maxArea by remember { mutableStateOf("1400") }
    var minBudget by remember { mutableStateOf("20000") }
    var maxBudget by remember { mutableStateOf("40000") }
    var businessCategory by remember { mutableStateOf("Family / Working Professional") }
    var possessionTimeline by remember { mutableStateOf("Immediate") }
    var specialNotes by remember { mutableStateOf("") }
    var expansionMode by remember { mutableStateOf(false) }
    var branchCountText by remember { mutableStateOf("3") }
    var extraCityTargets by remember { mutableStateOf<List<CityExpansionTarget>>(emptyList()) }
    var newTargetCity by remember { mutableStateOf("Pune") }
    var newTargetLocalities by remember { mutableStateOf("Baner, Hinjawadi") }
    var newTargetBudget by remember { mutableStateOf("40000") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Post Home / Space Need") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Gemini AI Quick Fill
            item {
                Card(
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.22f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Quick Fill with Gemini AI", style = MaterialTheme.typography.titleSmall)
                        }
                        Text(
                            "Describe your home, PG, or commercial requirement in English or Hinglish, then review below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = naturalPrompt,
                            onValueChange = { naturalPrompt = it },
                            placeholder = { Text("e.g. Need 2BHK furnished flat in Indiranagar Bengaluru under 38k zero brokerage") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth().testTag("ai_requirement_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                enabled = naturalPrompt.isNotBlank() && aiRequirementState !is AiUiState.Loading,
                                onClick = { onInterpretWithAi(naturalPrompt, city) },
                                modifier = Modifier.testTag("ai_interpret_req_btn")
                            ) {
                                if (aiRequirementState is AiUiState.Loading) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Reading...")
                                } else {
                                    Text("Auto-Fill Form")
                                }
                            }
                        }

                        when (aiRequirementState) {
                            is AiUiState.Success -> {
                                val parsed = aiRequirementState.data
                                Text(parsed.summaryNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                Text(strings.reviewNotice, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Button(
                                    onClick = {
                                        category = parsed.category
                                        if (parsed.bhkPreference != BhkType.NOT_APPLICABLE) {
                                            bhkPreference = parsed.bhkPreference
                                        }
                                        zeroBrokerageOnly = parsed.zeroBrokerageOnly
                                        city = parsed.city
                                        state = IndiaGeoData.cityToState[parsed.city] ?: state
                                        if (parsed.preferredLocalities.isNotBlank()) {
                                            localities = parsed.preferredLocalities
                                        }
                                        minArea = parsed.minAreaSqFt.toString()
                                        maxArea = parsed.maxAreaSqFt.toString()
                                        minBudget = parsed.minBudgetInr.toString()
                                        maxBudget = parsed.maxBudgetInr.toString()
                                        possessionTimeline = parsed.possessionTimeline
                                        if (parsed.specialRequirements.isNotBlank()) {
                                            specialNotes = parsed.specialRequirements
                                        }
                                        onResetAiRequirement()
                                    },
                                    modifier = Modifier.testTag("apply_ai_req_btn")
                                ) {
                                    Text("Apply to Form & Review")
                                }
                            }
                            is AiUiState.Error -> {
                                Text(aiRequirementState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                            else -> Unit
                        }
                    }
                }
            }

            item {
                Card(
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Contact & Privacy", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = businessName,
                            onValueChange = { businessName = it },
                            label = { Text("Household / Organization Name") },
                            modifier = Modifier.fillMaxWidth().testTag("req_business_input"),
                            singleLine = true
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Show name publicly to verified hosts", style = MaterialTheme.typography.bodySmall)
                            Switch(checked = showPublicly, onCheckedChange = { showPublicly = it })
                        }
                        OutlinedTextField(
                            value = contactName,
                            onValueChange = { contactName = it },
                            label = { Text("Contact Person *") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = contactPhone,
                                onValueChange = { contactPhone = it.filter { ch -> ch.isDigit() || ch == '+' } },
                                label = { Text("Indian Mobile *") },
                                placeholder = { Text("98XXXXXXXX") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = contactEmail,
                                onValueChange = { contactEmail = it },
                                label = { Text("Email") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                        }
                    }
                }
            }

            item {
                Text("Required Property Type", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PropertyCategory.entries) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.shortLabel) }
                        )
                    }
                }
            }

            if (category.isResidential) {
                item {
                    Text("Preferred BHK & Resident Profile", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(BhkType.entries) { bhk ->
                            FilterChip(
                                selected = bhkPreference == bhk,
                                onClick = { bhkPreference = bhk },
                                label = { Text(bhk.label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(OccupancyType.entries) { occ ->
                            FilterChip(
                                selected = occupancyPreference == occ,
                                onClick = { occupancyPreference = occ },
                                label = { Text(occ.shortLabel) }
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = zeroBrokerageOnly, onCheckedChange = { zeroBrokerageOnly = it })
                        Text("Prefer Zero / No Brokerage Only")
                    }
                }
            }

            item {
                Text("Target City", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = localities,
                    onValueChange = { localities = it },
                    label = { Text("Preferred Localities (comma-separated)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = minArea,
                        onValueChange = { minArea = it.filter(Char::isDigit) },
                        label = { Text("Min Area (sq.ft.) *") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = maxArea,
                        onValueChange = { maxArea = it.filter(Char::isDigit) },
                        label = { Text("Max Area (sq.ft.) *") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = minBudget,
                        onValueChange = { minBudget = it.filter(Char::isDigit) },
                        label = { Text("Min Monthly Budget (₹) *") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = maxBudget,
                        onValueChange = { maxBudget = it.filter(Char::isDigit) },
                        label = { Text("Max Monthly Budget (₹) *") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = businessCategory,
                        onValueChange = { businessCategory = it },
                        label = { Text("Resident / Use Case") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = possessionTimeline,
                        onValueChange = { possessionTimeline = it },
                        label = { Text("Move-in Timeline") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = specialNotes,
                    onValueChange = { specialNotes = it },
                    label = { Text("Special Requirements (AC, kitchen, pets, metro, meals, etc.)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Card(
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Multi-City Expansion / Relocation Mode", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Match listings across multiple target Indian cities.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = expansionMode,
                                onCheckedChange = { expansionMode = it },
                                modifier = Modifier.testTag("req_expansion_switch")
                            )
                        }

                        if (expansionMode) {
                            OutlinedTextField(
                                value = branchCountText,
                                onValueChange = { branchCountText = it.filter(Char::isDigit) },
                                label = { Text("Planned Units / Branches") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(IndiaGeoData.majorCities.filter { !it.equals(city, ignoreCase = true) }) { candidateCity ->
                                    FilterChip(
                                        selected = newTargetCity == candidateCity,
                                        onClick = { newTargetCity = candidateCity },
                                        label = { Text(candidateCity) }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = newTargetLocalities,
                                    onValueChange = { newTargetLocalities = it },
                                    label = { Text("$newTargetCity Localities") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = newTargetBudget,
                                    onValueChange = { newTargetBudget = it.filter(Char::isDigit) },
                                    label = { Text("Max Rent (₹)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.8f)
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    val minA = minArea.toIntOrNull() ?: 600
                                    val maxA = maxArea.toIntOrNull() ?: 1800
                                    val maxB = newTargetBudget.toLongOrNull() ?: maxBudget.toLongOrNull() ?: 45_000L
                                    extraCityTargets = (extraCityTargets.filterNot { it.city.equals(newTargetCity, ignoreCase = true) } +
                                        CityExpansionTarget(
                                            city = newTargetCity,
                                            localities = newTargetLocalities.trim(),
                                            minAreaSqFt = minA,
                                            maxAreaSqFt = maxA,
                                            maxBudgetInr = maxB
                                        ))
                                },
                                modifier = Modifier.fillMaxWidth().testTag("req_add_expansion_city_btn")
                            ) {
                                Text("Add / Update $newTargetCity in Plan")
                            }
                            extraCityTargets.forEach { target ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "${target.city}: ${target.localities.ifBlank { "Any locality" }} • ≤ ${IndiaFormatting.formatInrCompact(target.maxBudgetInr)}/mo",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = { extraCityTargets = extraCityTargets.filterNot { it.city == target.city } }
                                    ) { Text("Remove") }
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

            item {
                Button(
                    onClick = {
                        val minA = minArea.toIntOrNull()
                        val maxA = maxArea.toIntOrNull()
                        val minB = minBudget.toLongOrNull()
                        val maxB = maxBudget.toLongOrNull()
                        when {
                            contactName.isBlank() -> errorMsg = "Please enter a contact person name."
                            !IndiaFormatting.isValidIndianMobile(contactPhone) -> errorMsg = "Enter a valid 10-digit Indian mobile number."
                            minA == null || maxA == null || minA <= 0 || maxA < minA -> errorMsg = "Check your minimum and maximum carpet area."
                            minB == null || maxB == null || minB <= 0 || maxB < minB -> errorMsg = "Check your minimum and maximum monthly budget in INR."
                            else -> {
                                errorMsg = null
                                val allTargets = if (expansionMode) {
                                    listOf(
                                        CityExpansionTarget(
                                            city = city.trim(),
                                            localities = localities.trim(),
                                            minAreaSqFt = minA,
                                            maxAreaSqFt = maxA,
                                            maxBudgetInr = maxB
                                        )
                                    ) + extraCityTargets
                                } else emptyList()
                                onSubmitRequirement(
                                    TenantRequirementEntity(
                                        id = "req_${UUID.randomUUID().toString().take(8)}",
                                        tenantUserId = activeUser?.id ?: "tenant_1",
                                        businessName = businessName.ifBlank { contactName }.trim(),
                                        showBusinessPublicly = showPublicly,
                                        contactName = contactName.trim(),
                                        contactPhone = contactPhone.trim(),
                                        contactEmail = contactEmail.trim(),
                                        category = category,
                                        city = city.trim(),
                                        state = state.trim(),
                                        preferredLocalities = localities.trim(),
                                        minAreaSqFt = minA,
                                        maxAreaSqFt = maxA,
                                        minBudgetInr = minB,
                                        maxBudgetInr = maxB,
                                        businessCategory = businessCategory.trim(),
                                        possessionTimeline = possessionTimeline.trim(),
                                        specialRequirements = specialNotes.trim(),
                                        bhkPreference = if (category.isResidential) bhkPreference else BhkType.NOT_APPLICABLE,
                                        occupancyPreference = occupancyPreference,
                                        zeroBrokerageOnly = zeroBrokerageOnly,
                                        expansionMode = expansionMode,
                                        branchCount = if (expansionMode) (branchCountText.toIntOrNull()?.coerceAtLeast(1) ?: 1) else 1,
                                        multiCityPlanJson = CityExpansionPlanCodec.encode(allTargets)
                                    )
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("submit_requirement_button")
                ) {
                    Text("Publish Requirement & Match Rentals")
                }
            }
        }
    }
}
