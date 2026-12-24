package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Bed
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.example.data.model.AccessControlPolicy
import com.example.data.model.IndiaGeoData
import com.example.data.model.UserCapability
import com.example.data.model.UserProfileEntity

private data class OnboardingActivityOption(
    val capability: UserCapability,
    val icon: ImageVector,
    val titleEn: String,
    val titleHi: String,
    val summaryEn: String,
    val summaryHi: String
)

private val onboardingActivityOptions = listOf(
    OnboardingActivityOption(
        capability = UserCapability.TENANT_SEEKER,
        icon = Icons.Outlined.Home,
        titleEn = "Find a home",
        titleHi = "घर खोजें",
        summaryEn = "Browse verified flats, houses & rooms, save listings and send enquiries.",
        summaryHi = "सत्यापित फ्लैट, घर और कमरे खोजें, सेव करें और पूछताछ भेजें।"
    ),
    OnboardingActivityOption(
        capability = UserCapability.FLATMATE_SEEKER,
        icon = Icons.Outlined.PeopleOutline,
        titleEn = "Find a flatmate",
        titleHi = "फ्लैटमेट खोजें",
        summaryEn = "Discover compatible flatmates and shared rooms safely.",
        summaryHi = "सुरक्षित रूप से उपयुक्त फ्लैटमेट और शेयरिंग रूम खोजें।"
    ),
    OnboardingActivityOption(
        capability = UserCapability.PROPERTY_OWNER,
        icon = Icons.Outlined.Key,
        titleEn = "List my property",
        titleHi = "अपनी प्रॉपर्टी लिस्ट करें",
        summaryEn = "Publish and manage your own flats or houses and track enquiries.",
        summaryHi = "अपने घर या फ्लैट लिस्ट करें और किरायेदारों की पूछताछ प्रबंधित करें।"
    ),
    OnboardingActivityOption(
        capability = UserCapability.FLATMATE_POSTER,
        icon = Icons.Outlined.MeetingRoom,
        titleEn = "Advertise a vacant room",
        titleHi = "खाली कमरा साझा करें",
        summaryEn = "Post a vacant room or replacement tenant listing with rent split.",
        summaryHi = "किराया विभाजन और नियमों के साथ खाली कमरे की जानकारी पोस्ट करें।"
    ),
    OnboardingActivityOption(
        capability = UserCapability.PG_HOSTEL_OPERATOR,
        icon = Icons.Outlined.Bed,
        titleEn = "Manage PG/hostel accommodation",
        titleHi = "PG / हॉस्टल प्रबंधित करें",
        summaryEn = "List PG/hostel beds, sharing options, food/AC and vacancies.",
        summaryHi = "PG/हॉस्टल बेड, शेयरिंग विकल्प और उपलब्धता प्रबंधित करें।"
    ),
    OnboardingActivityOption(
        capability = UserCapability.BROKER_AGENCY,
        icon = Icons.Outlined.Apartment,
        titleEn = "I'm a broker or agency",
        titleHi = "मैं ब्रोकर या एजेंसी हूँ",
        summaryEn = "Manage client listings, agency team leads & RERA-verified inventory.",
        summaryHi = "क्लाइंट लिस्टिंग, टीम लीड और RERA सत्यापित इन्वेंट्री प्रबंधित करें।"
    )
)

@Composable
fun GuidedOnboardingDialog(
    initialUser: UserProfileEntity?,
    initialLanguage: String,
    onCompleteMultiRole: (
        fullName: String,
        phone: String,
        selectedCapabilities: Set<UserCapability>,
        companyName: String,
        city: String,
        state: String,
        reraNumber: String,
        languageCode: String
    ) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    var selectedCapabilities by remember {
        val existingApproved = initialUser?.let {
            AccessControlPolicy.parseCapabilitiesCsv(it.approvedCapabilitiesCsv)
        }.orEmpty()
        val existingPending = initialUser?.let {
            AccessControlPolicy.parseCapabilitiesCsv(it.pendingCapabilitiesCsv)
        }.orEmpty()
        val seed = (existingApproved + existingPending)
            .filterNot { it.isPrivileged }
            .toSet()
            .ifEmpty {
                initialUser?.role?.let { UserCapability.legacyDefaultFor(it) }
                    ?.filterNot { it.isPrivileged }
                    ?.toSet()
                    ?: setOf(UserCapability.TENANT_SEEKER)
            }
        mutableStateOf(seed)
    }
    var selectedCity by remember { mutableStateOf(initialUser?.city?.ifBlank { "Bengaluru" } ?: "Bengaluru") }
    var selectedState by remember { mutableStateOf(IndiaGeoData.cityToState[selectedCity] ?: "Karnataka") }
    var fullName by remember { mutableStateOf(initialUser?.fullName ?: "") }
    var phone by remember { mutableStateOf(initialUser?.phone ?: "") }
    var companyName by remember { mutableStateOf(initialUser?.companyOrAgencyName ?: "") }
    var reraNumber by remember { mutableStateOf(initialUser?.reraNumber ?: "") }
    var languageCode by remember { mutableStateOf(initialLanguage) }

    val isHindi = languageCode == "hi"
    val needsBrokerFields = UserCapability.BROKER_AGENCY in selectedCapabilities
    val needsPgFields = UserCapability.PG_HOSTEL_OPERATOR in selectedCapabilities
    val needsOwnerFields = UserCapability.PROPERTY_OWNER in selectedCapabilities
    val hasPendingApprovalSelection = selectedCapabilities.any { it.requiresApproval }

    // Guarantee privileged roles can never be injected into onboarding state
    fun sanitizedSelection(): Set<UserCapability> =
        AccessControlPolicy.sanitizeSelfSelectedCapabilities(selectedCapabilities)

    AlertDialog(
        onDismissRequest = {},
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (step == 0) {
                        if (isHindi) "आप PropSetu पर क्या करना चाहते हैं?" else "What would you like to do on PropSetu?"
                    } else {
                        if (isHindi) "प्रोफ़ाइल और शहर जोड़ें (2/2)" else "Finish your profile (2/2)"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (step == 0) {
                        if (isHindi) "एक या अधिक विकल्प चुनें — आप बाद में भी बदल सकते हैं"
                        else "Select all that apply — switch workspaces anytime without another account"
                    } else {
                        if (isHindi) "आपका शहर और संपर्क विवरण जोड़ें" else "Add your city & basic details"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (step == 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = languageCode == "en",
                            onClick = { languageCode = "en" },
                            label = { Text("English") },
                            modifier = Modifier.testTag("onboarding_lang_en")
                        )
                        FilterChip(
                            selected = languageCode == "hi",
                            onClick = { languageCode = "hi" },
                            label = { Text("हिन्दी") },
                            modifier = Modifier.testTag("onboarding_lang_hi")
                        )
                    }

                    onboardingActivityOptions.forEach { option ->
                        val isSelected = option.capability in selectedCapabilities
                        Card(
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    val updated = if (isSelected) {
                                        selectedCapabilities - option.capability
                                    } else {
                                        selectedCapabilities + option.capability
                                    }
                                    selectedCapabilities = updated.ifEmpty { setOf(option.capability) }
                                }
                                .testTag("onboarding_capability_${option.capability.name}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { checked ->
                                        val updated = if (checked) {
                                            selectedCapabilities + option.capability
                                        } else {
                                            selectedCapabilities - option.capability
                                        }
                                        selectedCapabilities = updated.ifEmpty { setOf(option.capability) }
                                    }
                                )
                                Icon(
                                    imageVector = option.icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = if (isHindi) option.titleHi else option.titleEn,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = if (isHindi) option.summaryHi else option.summaryEn,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (option.capability.requiresApproval) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.VerifiedUser,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = if (isHindi) "सत्यापन आवश्यक" else "Verification required",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (hasPendingApprovalSelection) {
                        Text(
                            text = if (isHindi) {
                                "PG/हॉस्टल और ब्रोकर/एजेंसी भूमिकाएँ एडमिन सत्यापन के बाद पूर्ण रूप से सक्रिय होंगी। आप तुरंत ब्राउज़ और खोज जारी रख सकते हैं।"
                            } else {
                                "PG/hostel and broker/agency capabilities require quick verification before full activation. You can continue browsing right away."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text(if (isHindi) "आपका नाम *" else "Your Name *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_name_input")
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.filter(Char::isDigit).take(10) },
                        label = { Text(if (isHindi) "10 अंकों का मोबाइल नंबर (वैकल्पिक)" else "10-Digit Mobile Number (optional)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_phone_input")
                    )
                    OutlinedTextField(
                        value = companyName,
                        onValueChange = { companyName = it },
                        label = {
                            Text(
                                when {
                                    needsBrokerFields -> if (isHindi) "एजेंसी / फर्म का नाम" else "Agency / Firm Name"
                                    needsPgFields -> if (isHindi) "PG / हॉस्टल ब्रांड का नाम" else "PG / Hostel Brand Name"
                                    needsOwnerFields -> if (isHindi) "प्रॉपर्टी / सोसाइटी का नाम (वैकल्पिक)" else "Property / Society Name (optional)"
                                    else -> if (isHindi) "ऑफिस / कॉलेज (वैकल्पिक)" else "Workplace / College (optional)"
                                }
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_company_input")
                    )
                    if (needsBrokerFields) {
                        OutlinedTextField(
                            value = reraNumber,
                            onValueChange = { reraNumber = it },
                            label = { Text(if (isHindi) "RERA नंबर (सत्यापन हेतु, वैकल्पिक)" else "RERA No. (for verification, optional)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_rera_input")
                        )
                    }
                    Text(
                        text = if (isHindi) "मुख्य शहर" else "Primary City",
                        style = MaterialTheme.typography.labelLarge
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(IndiaGeoData.majorCities.take(10)) { c ->
                            FilterChip(
                                selected = selectedCity == c,
                                onClick = {
                                    selectedCity = c
                                    selectedState = IndiaGeoData.cityToState[c] ?: selectedState
                                },
                                label = { Text(c) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (step == 0) {
                Button(
                    onClick = { step = 1 },
                    modifier = Modifier.testTag("onboarding_next_button")
                ) {
                    Text(if (isHindi) "आगे बढ़ें" else "Next")
                }
            } else {
                Button(
                    onClick = {
                        onCompleteMultiRole(
                            fullName,
                            phone,
                            sanitizedSelection(),
                            companyName,
                            selectedCity,
                            selectedState,
                            reraNumber,
                            languageCode
                        )
                    },
                    modifier = Modifier.testTag("onboarding_finish_button")
                ) {
                    Text(if (isHindi) "शुरू करें" else "Start Using PropSetu")
                }
            }
        },
        dismissButton = {
            if (step == 1) {
                TextButton(
                    onClick = { step = 0 },
                    modifier = Modifier.testTag("onboarding_back_button")
                ) {
                    Text(if (isHindi) "पीछे" else "Back")
                }
            } else {
                TextButton(
                    onClick = {
                        onCompleteMultiRole(
                            fullName,
                            phone,
                            sanitizedSelection(),
                            companyName,
                            selectedCity,
                            selectedState,
                            reraNumber,
                            languageCode
                        )
                    },
                    modifier = Modifier.testTag("onboarding_skip_button")
                ) {
                    Text(if (isHindi) "स्किप करें" else "Skip")
                }
            }
        }
    )
}
