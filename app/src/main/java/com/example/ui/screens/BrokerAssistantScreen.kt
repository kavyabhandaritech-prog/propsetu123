package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.EnquiryEntity
import com.example.data.model.IndiaFormatting
import com.example.data.model.PropertyEntity
import com.example.data.model.UserProfileEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InfoNoticeBanner
import com.example.ui.state.BrokerAssistantMessage

private val SUGGESTED_BROKER_PROMPTS = listOf(
    "Show my new enquiries",
    "Which properties need availability confirmation?",
    "Find tenants looking for warehouses",
    "Show tomorrow's visits",
    "Which leads need follow-up?",
    "Find properties matching a tenant requirement"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrokerAssistantScreen(
    activeUser: UserProfileEntity?,
    messages: List<BrokerAssistantMessage>,
    isLoading: Boolean,
    errorMessage: String?,
    allProperties: List<PropertyEntity>,
    allEnquiries: List<EnquiryEntity>,
    onBack: () -> Unit,
    onAskQuestion: (String) -> Unit,
    onClearHistory: () -> Unit,
    onOpenProperty: (String) -> Unit
) {
    var inputQuery by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Broker Business Assistant") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("assistant_back_btn")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (messages.isNotEmpty()) {
                        IconButton(onClick = onClearHistory) {
                            Icon(Icons.Outlined.DeleteSweep, contentDescription = "Clear conversation")
                        }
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
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    InfoNoticeBanner(
                        "Answers are grounded strictly in ${activeUser?.fullName ?: "your"}'s authorized listings, enquiries, visits, leases, and open tenant requirements."
                    )
                }

                item {
                    Text("Quick Business Questions", style = MaterialTheme.typography.labelLarge)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 6.dp)
                    ) {
                        items(SUGGESTED_BROKER_PROMPTS) { prompt ->
                            AssistChip(
                                onClick = { if (!isLoading) onAskQuestion(prompt) },
                                label = { Text(prompt) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            )
                        }
                    }
                }

                if (messages.isEmpty() && !isLoading) {
                    item {
                        EmptyStateCard(
                            title = "Ask about your pipeline",
                            description = "Tap a quick question above or type your own to inspect leads, stale listings, warehouse requirements, and visits."
                        )
                    }
                } else {
                    items(messages, key = { it.id }) { msg ->
                        if (msg.isFromUser) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.fillMaxWidth(0.85f)
                                ) {
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        } else {
                            Card(
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(msg.text, style = MaterialTheme.typography.bodyMedium)
                                    if (msg.highlights.isNotEmpty()) {
                                        msg.highlights.forEach { bullet ->
                                            Text(
                                                "• $bullet",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    val linkedProps = msg.referencedPropertyIds.mapNotNull { pid ->
                                        allProperties.firstOrNull { it.id == pid }
                                    }
                                    if (linkedProps.isNotEmpty()) {
                                        linkedProps.forEach { prop ->
                                            Surface(
                                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                                                shape = MaterialTheme.shapes.small,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { onOpenProperty(prop.id) }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(Icons.Outlined.Apartment, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                                    Spacer(Modifier.width(8.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(prop.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                                        Text("${prop.locality}, ${prop.city} • ${IndiaFormatting.formatInrCompact(prop.monthlyRentInr)}/mo", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    val linkedEnqs = msg.referencedEnquiryIds.mapNotNull { eid ->
                                        allEnquiries.firstOrNull { it.id == eid }
                                    }
                                    if (linkedEnqs.isNotEmpty()) {
                                        linkedEnqs.forEach { enq ->
                                            Text(
                                                "Lead: ${enq.tenantName} (${enq.stage.label}) — ${enq.propertyTitle}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (isLoading) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Checking your authorized workspace records…", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                if (errorMessage != null) {
                    item {
                        Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Surface(
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = inputQuery,
                        onValueChange = { inputQuery = it },
                        placeholder = { Text("Ask about enquiries, visits, leads…") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("assistant_query_input")
                    )
                    Spacer(Modifier.width(6.dp))
                    IconButton(
                        enabled = inputQuery.isNotBlank() && !isLoading,
                        onClick = {
                            val q = inputQuery.trim()
                            inputQuery = ""
                            onAskQuestion(q)
                        },
                        modifier = Modifier.testTag("assistant_send_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send question")
                    }
                }
            }
        }
    }
}
