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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.config.AppDataEnvironment
import com.example.config.BuildEnvironmentBridge
import com.example.data.model.AccessControlPolicy
import com.example.data.model.AdminAccessState
import com.example.data.model.AgencyEntity
import com.example.data.model.IndiaFormatting
import com.example.data.model.IndiaGeoData
import com.example.data.model.NotificationEntity
import com.example.data.model.UserCapability
import com.example.data.model.UserProfileEntity
import com.example.data.model.UserRole
import com.example.data.model.VerificationStatus
import com.example.data.model.WorkspaceMode
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InfoNoticeBanner
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifiedBrokerBadge
import com.example.ui.theme.LocalAppStrings
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.text.font.FontWeight

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AccountAndRoleScreen(
    activeUser: UserProfileEntity?,
    allUsers: List<UserProfileEntity>,
    isVerifiedAdmin: Boolean = false,
    adminAccessState: AdminAccessState = AdminAccessState.NotAdmin(""),
    allowedWorkspaces: List<WorkspaceMode> = emptyList(),
    activeWorkspace: WorkspaceMode = WorkspaceMode.TENANT,
    onSwitchWorkspace: (WorkspaceMode) -> Unit = {},
    authUid: String = "",
    authEmail: String = "",
    firestoreDatabaseId: String = "",
    onCheckAdminAccess: () -> Unit = {},
    preferredLanguage: String = "en",
    onLanguageChange: (String) -> Unit = {},
    onReopenOnboarding: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onSwitchUser: (String) -> Unit,
    onRegisterUser: (
        fullName: String, email: String, phone: String, role: UserRole,
        companyOrAgencyName: String, city: String, state: String, reraNumber: String, bio: String
    ) -> Unit,
    onUpdateProfile: (String, String, String, String, String, String, String) -> Unit,
    onOpenAdminPortal: () -> Unit,
    onOpenBrokersDirectory: () -> Unit,
    onOpenAgenciesDirectory: () -> Unit,
    onOpenInfoPage: (String) -> Unit,
    dataEnvironment: AppDataEnvironment = AppDataEnvironment.LIVE_FIREBASE,
    onSwitchEnvironment: (AppDataEnvironment) -> Unit = {},
    onReloadTestFixtures: () -> Unit = {},
    onPurgeTestFixtures: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    var versionTapCount by remember { mutableStateOf(0) }
    var showInternalDebugMenu by remember { mutableStateOf(false) }

    val pendingCaps = remember(activeUser) { AccessControlPolicy.pendingCapabilities(activeUser) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (activeUser != null) {
            item {
                Card(
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Active Profile", style = MaterialTheme.typography.titleMedium)
                            StatusPill(
                                text = activeWorkspace.shortLabel,
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Text(activeUser.fullName, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "${activeUser.companyOrAgencyName.ifBlank { "Individual Member" }} • ${activeUser.city}, ${activeUser.state}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Mobile: ${if (activeUser.phone.isNotBlank()) "+91 ${activeUser.phone}" else "Not added"} • ${activeUser.email}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (activeUser.reraNumber.isNotBlank()) {
                            Text(
                                "RERA ID: ${activeUser.reraNumber}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            }
        }

        // My Approved Workspaces Switcher (never shows unauthorized or impersonated accounts)
        if (allowedWorkspaces.isNotEmpty()) {
            item {
                Card(
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.testTag("account_workspace_switcher_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("My Workspaces & Roles", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Switch seamlessly between your enabled PropSetu capabilities using one account.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            allowedWorkspaces.forEach { mode ->
                                FilterChip(
                                    selected = activeWorkspace == mode,
                                    onClick = { onSwitchWorkspace(mode) },
                                    label = { Text(mode.label) },
                                    modifier = Modifier.testTag("workspace_chip_${mode.name}")
                                )
                            }
                        }
                        if (pendingCaps.isNotEmpty()) {
                            HorizontalDivider()
                            Text(
                                "Pending Verification: ${pendingCaps.joinToString { it.label }}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            Text(
                                "Verified badges and agency privileges activate after administrator review.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = onReopenOnboarding,
                            modifier = Modifier.testTag("manage_roles_onboarding_btn")
                        ) {
                            Icon(Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Update My Goals & Roles")
                        }
                    }
                }
            }
        }

        // Technical Admin Access Diagnostics (shown only when already verified or in debug sandbox builds)
        if (isVerifiedAdmin || BuildEnvironmentBridge.isDebugFixtureBuild) {
            item {
                val isPreviewMode = dataEnvironment != AppDataEnvironment.LIVE_FIREBASE
            val displayEmail = authEmail.ifBlank { activeUser?.email.orEmpty() }.ifBlank { "Not available" }
            val displayUid = authUid.ifBlank { "Not signed in" }
            val modeText = when (dataEnvironment) {
                AppDataEnvironment.LIVE_FIREBASE ->
                    if (firestoreDatabaseId.isNotBlank()) "Live Firebase ($firestoreDatabaseId)" else "Live Firebase"
                AppDataEnvironment.LOCAL_TEST_FIXTURES -> "Offline preview (Local Test Data)"
                AppDataEnvironment.FIRESTORE_EMULATOR -> "Emulator preview (demo-propsetu-local)"
            }
            val adminPillText = when (adminAccessState) {
                AdminAccessState.Checking -> "Checking…"
                is AdminAccessState.Verified -> "Admin (${adminAccessState.roleLabel})"
                is AdminAccessState.NotAdmin -> "Not admin"
                is AdminAccessState.DetachedOffline -> "Offline preview"
                is AdminAccessState.PermissionDenied -> "Read failed"
                is AdminAccessState.Error -> "Read failed"
            }
            val adminPillContainer = when (adminAccessState) {
                is AdminAccessState.Verified -> MaterialTheme.colorScheme.primary
                is AdminAccessState.PermissionDenied, is AdminAccessState.Error -> MaterialTheme.colorScheme.error
                is AdminAccessState.DetachedOffline -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.secondaryContainer
            }
            val adminPillContent = when (adminAccessState) {
                is AdminAccessState.Verified -> MaterialTheme.colorScheme.onPrimary
                is AdminAccessState.PermissionDenied, is AdminAccessState.Error -> MaterialTheme.colorScheme.onError
                is AdminAccessState.DetachedOffline -> MaterialTheme.colorScheme.onErrorContainer
                else -> MaterialTheme.colorScheme.onSecondaryContainer
            }

            val connectionStatusText = when {
                isPreviewMode -> "Offline preview active (${dataEnvironment.label})"
                adminAccessState is AdminAccessState.Checking -> "Live Firebase: connecting…"
                adminAccessState is AdminAccessState.Verified || adminAccessState is AdminAccessState.NotAdmin ->
                    "Live Firebase: connected"
                adminAccessState is AdminAccessState.DetachedOffline ->
                    "Live Firebase error: ${adminAccessState.reason}"
                adminAccessState is AdminAccessState.PermissionDenied ->
                    "Live Firebase error (PERMISSION_DENIED): ${adminAccessState.message}"
                adminAccessState is AdminAccessState.Error ->
                    "Live Firebase error (${adminAccessState.code}): ${adminAccessState.message}"
                else -> "Live Firebase: connecting…"
            }
            val connectionIsError = isPreviewMode ||
                adminAccessState is AdminAccessState.DetachedOffline ||
                adminAccessState is AdminAccessState.PermissionDenied ||
                adminAccessState is AdminAccessState.Error
            val connectionIsConnected = !isPreviewMode &&
                (adminAccessState is AdminAccessState.Verified || adminAccessState is AdminAccessState.NotAdmin)

            Card(
                border = BorderStroke(
                    1.dp,
                    if (connectionIsError) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                ),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.testTag("account_admin_status_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Account & Admin Access", style = MaterialTheme.typography.titleMedium)
                        StatusPill(
                            text = adminPillText,
                            containerColor = adminPillContainer,
                            contentColor = adminPillContent
                        )
                    }
                    Text(
                        text = connectionStatusText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = when {
                            connectionIsError -> MaterialTheme.colorScheme.error
                            connectionIsConnected -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.testTag("account_firebase_connection_status")
                    )
                    Text(
                        text = "Email: $displayEmail",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "UID: $displayUid",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Mode: $modeText",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isPreviewMode) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    )

                    when (val state = adminAccessState) {
                        AdminAccessState.Checking -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = "Checking /admins/$displayUid on server…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        is AdminAccessState.Verified -> {
                            Text(
                                text = "Verified in /admins/${state.uid} (role: ${state.roleLabel}).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        is AdminAccessState.NotAdmin -> {
                            Text(
                                text = state.detail.ifBlank { "No admin access found at /admins/${state.uid}." },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        is AdminAccessState.DetachedOffline -> {
                            Text(
                                text = "Offline preview is active: ${state.reason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            if (BuildEnvironmentBridge.isDebugFixtureBuild) {
                                Button(
                                    onClick = { onSwitchEnvironment(AppDataEnvironment.LIVE_FIREBASE) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("account_switch_live_firebase_btn")
                                ) {
                                    Text("Switch to Live Firebase")
                                }
                            }
                        }
                        is AdminAccessState.PermissionDenied -> {
                            Text(
                                text = "Admin read error (PERMISSION_DENIED) on /admins/${state.uid}: ${state.message}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.testTag("account_admin_error_text")
                            )
                        }
                        is AdminAccessState.Error -> {
                            Text(
                                text = "Admin read error (${state.code}) on /admins/${state.uid}: ${state.message}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.testTag("account_admin_error_text")
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onCheckAdminAccess,
                        enabled = adminAccessState !is AdminAccessState.Checking,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("check_admin_access_btn")
                    ) {
                        Icon(Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Check admin access")
                    }
                }
            }
            }
        }

        // Verified Admin Access (Strictly backed by server /admins/{uid}; zero infrastructure controls)
        if (isVerifiedAdmin) {
            item {
                Card(
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
                    modifier = Modifier.testTag("account_verified_admin_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Administrator Operations", style = MaterialTheme.typography.titleMedium)
                            StatusPill(
                                text = "Verified Admin",
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Text(
                            "Marketplace moderation, verifications, reports, and WhatsApp import review are enabled for your verified admin account.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onOpenAdminPortal,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("account_open_admin_dashboard_btn")
                        ) {
                            Text("Open Admin Dashboard")
                        }
                    }
                }
            }
        }

        // Language & Sign Out
        item {
            Card(
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.languageLabel, style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = preferredLanguage == "en",
                            onClick = { onLanguageChange("en") },
                            label = { Text("English") },
                            modifier = Modifier.testTag("lang_en_chip")
                        )
                        FilterChip(
                            selected = preferredLanguage == "hi",
                            onClick = { onLanguageChange("hi") },
                            label = { Text("हिन्दी (Hindi)") },
                            modifier = Modifier.testTag("lang_hi_chip")
                        )
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.signOut)
                    }
                }
            }
        }

        if (activeUser != null) {
            item {
                ProfileQuickEditCard(activeUser = activeUser, onSave = onUpdateProfile)
            }
        }

        item {
            Text("Directories & Platform Information", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenBrokersDirectory, modifier = Modifier.fillMaxWidth()) {
                    Text("Broker Directory")
                }
                OutlinedButton(onClick = onOpenAgenciesDirectory, modifier = Modifier.fillMaxWidth()) {
                    Text("Brokerage Agencies Directory")
                }
                if (!isVerifiedAdmin) {
                    OutlinedButton(
                        onClick = onOpenAdminPortal,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_admin_portal_btn")
                    ) {
                        Text("Admin Portal")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onOpenInfoPage("about") }) { Text("About Us") }
                    TextButton(onClick = { onOpenInfoPage("how_it_works") }) { Text("How It Works") }
                    TextButton(onClick = { onOpenInfoPage("contact") }) { Text("Contact") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onOpenInfoPage("privacy") }) { Text("Privacy Policy") }
                    TextButton(onClick = { onOpenInfoPage("terms") }) { Text("Terms & Conditions") }
                }
            }
        }

        // Hidden debug-only environment switcher (never visible in consumer UI or release builds;
        // requires 5 taps on version footer inside a debug APK).
        item {
            Text(
                text = "PropSetu v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = BuildEnvironmentBridge.isDebugFixtureBuild) {
                        val next = versionTapCount + 1
                        versionTapCount = next
                        if (next >= 5) {
                            showInternalDebugMenu = !showInternalDebugMenu
                            versionTapCount = 0
                        }
                    }
                    .padding(vertical = 8.dp)
            )
        }

        if (BuildEnvironmentBridge.isDebugFixtureBuild && showInternalDebugMenu) {
            item {
                DebugSandboxControlsCard(
                    dataEnvironment = dataEnvironment,
                    onSwitchEnvironment = onSwitchEnvironment,
                    onReloadTestFixtures = onReloadTestFixtures,
                    onPurgeTestFixtures = onPurgeTestFixtures
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DebugSandboxControlsCard(
    dataEnvironment: AppDataEnvironment,
    onSwitchEnvironment: (AppDataEnvironment) -> Unit,
    onReloadTestFixtures: () -> Unit,
    onPurgeTestFixtures: () -> Unit
) {
    if (!BuildEnvironmentBridge.isDebugFixtureBuild) return
    Card(
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.28f)),
        modifier = Modifier.testTag("debug_sandbox_controls_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Developer Sandbox & Test Data",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                StatusPill(
                    text = dataEnvironment.badge,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
            Text(
                text = BuildEnvironmentBridge.getEnvironmentDiagnosticSummary(dataEnvironment),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AppDataEnvironment.entries.forEach { env ->
                    FilterChip(
                        selected = dataEnvironment == env,
                        onClick = { onSwitchEnvironment(env) },
                        label = {
                            Text(
                                when (env) {
                                    AppDataEnvironment.LOCAL_TEST_FIXTURES -> "Local Test Data (40)"
                                    AppDataEnvironment.FIRESTORE_EMULATOR -> "Demo Emulator"
                                    AppDataEnvironment.LIVE_FIREBASE -> "Live Firebase"
                                }
                            )
                        },
                        modifier = Modifier.testTag("debug_env_chip_${env.name}")
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onReloadTestFixtures,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("debug_reload_fixtures_btn")
                ) {
                    Text("Reload 40 Fixtures")
                }
                OutlinedButton(
                    onClick = onPurgeTestFixtures,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("debug_purge_fixtures_btn")
                ) {
                    Text("Purge Test Data")
                }
            }
        }
    }
}

@Composable
private fun RegistrationCard(
    onRegister: (String, String, String, UserRole, String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(UserRole.BROKER) }
    var company by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("Mumbai") }
    var state by remember { mutableStateOf("Maharashtra") }
    var rera by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    Card(
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Create Local Team Profile", style = MaterialTheme.typography.titleMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(UserRole.entries.filter { it != UserRole.ADMIN }) { r ->
                    FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.shortLabel) })
                }
            }
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email *") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it.filter(Char::isDigit).take(10) },
                label = { Text("10-Digit Indian Mobile *") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Business / Agency Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(IndiaGeoData.majorCities.take(8)) { c ->
                    FilterChip(
                        selected = city == c,
                        onClick = { city = c; state = IndiaGeoData.cityToState[c] ?: state },
                        label = { Text(c) }
                    )
                }
            }
            if (role == UserRole.BROKER || role == UserRole.AGENCY) {
                OutlinedTextField(value = rera, onValueChange = { rera = it }, label = { Text("RERA Registration No.") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            }
            OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Profile Bio") }, modifier = Modifier.fillMaxWidth())
            if (err != null) {
                Text(err!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Button(
                onClick = {
                    when {
                        name.isBlank() || email.isBlank() -> err = "Name and email are required."
                        !IndiaFormatting.isValidIndianMobile(phone) -> err = "Enter a valid 10-digit Indian mobile number."
                        else -> {
                            err = null
                            onRegister(name, email, phone, role, company, city, state, rera, bio)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Create & Switch")
            }
        }
    }
}

@Composable
private fun ProfileQuickEditCard(
    activeUser: UserProfileEntity,
    onSave: (String, String, String, String, String, String, String) -> Unit
) {
    var name by remember(activeUser.id) { mutableStateOf(activeUser.fullName) }
    var phone by remember(activeUser.id) { mutableStateOf(activeUser.phone) }
    var company by remember(activeUser.id) { mutableStateOf(activeUser.companyOrAgencyName) }
    var rera by remember(activeUser.id) { mutableStateOf(activeUser.reraNumber) }
    var bio by remember(activeUser.id) { mutableStateOf(activeUser.bio) }

    Card(
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Edit Profile Settings", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = phone, onValueChange = { phone = it.filter(Char::isDigit).take(10) }, label = { Text("Mobile") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Organization") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = rera, onValueChange = { rera = it }, label = { Text("RERA ID") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Bio") }, modifier = Modifier.fillMaxWidth())
            Button(onClick = {
                if (name.isNotBlank() && (phone.isBlank() || IndiaFormatting.isValidIndianMobile(phone))) {
                    onSave(name, phone, company, activeUser.city, activeUser.state, rera, bio)
                }
            }) {
                Text("Save Profile Changes")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrokerDirectoryScreen(
    users: List<UserProfileEntity>,
    onBack: () -> Unit
) {
    val brokers = remember(users) { users.filter { it.role == UserRole.BROKER } }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Broker Directory") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(brokers, key = { it.id }) { broker ->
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
                            Text(broker.fullName, style = MaterialTheme.typography.titleMedium)
                            if (broker.verificationStatus == VerificationStatus.VERIFIED) {
                                VerifiedBrokerBadge()
                            } else {
                                StatusPill(
                                    text = broker.verificationStatus.label,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                        Text("${broker.companyOrAgencyName} • ${broker.city}, ${broker.state}", style = MaterialTheme.typography.bodySmall)
                        if (broker.reraNumber.isNotBlank()) {
                            Text("RERA: ${broker.reraNumber}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(broker.bio, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgencyDirectoryScreen(
    agencies: List<AgencyEntity>,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Brokerage Agencies") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(agencies, key = { it.id }) { agency ->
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Apartment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(" ${agency.name}", style = MaterialTheme.typography.titleMedium)
                            }
                            StatusPill(
                                text = agency.verificationStatus.label,
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        Text("${agency.city}, ${agency.state} • Team of ${agency.teamSize}", style = MaterialTheme.typography.bodySmall)
                        Text("RERA: ${agency.reraRegistration} • Focus: ${agency.specialtiesCsv}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(agency.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    notifications: List<NotificationEntity>,
    onBack: () -> Unit,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Notification Centre") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onMarkAllRead) {
                        Icon(Icons.Outlined.MarkEmailRead, contentDescription = "Mark all read")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                InfoNoticeBanner("In-app alerts are active for enquiries, matches, site visits, collaborations, and freshness reminders.")
            }
            if (notifications.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "All caught up",
                        description = "Notifications for enquiries, requirement matches, visits, and co-broke requests will appear here.",
                        icon = Icons.Outlined.NotificationsNone
                    )
                }
            } else {
                items(notifications, key = { it.id }) { notif ->
                    Card(
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (notif.isRead) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.primary
                        ),
                        colors = CardDefaults.cardColors(
                            containerColor = if (notif.isRead) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onMarkRead(notif.id) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(notif.title, style = MaterialTheme.typography.titleSmall)
                                Text(IndiaFormatting.formatIstDateTime(notif.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(notif.message, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoPageScreen(
    pageKey: String,
    onBack: () -> Unit
) {
    val (title, sections) = when (pageKey) {
        "about" -> "About PropSetu" to listOf(
            "Residential-First Rental Network" to "PropSetu helps renters, homeowners, flatmates, PG/hostel operators, and verified brokers across India find and manage flats, independent houses, studios, single/shared rooms, PGs, and commercial spaces.",
            "Built for Indian Cities" to "Supports INR monthly rent, security deposit, brokerage terms (including Zero Brokerage), BHK & occupancy rules, carpet/built-up sq.ft. & sq.m., PIN codes, and Asia/Kolkata IST timestamps."
        )
        "how_it_works" -> "How It Works" to listOf(
            "1. Find a Home or Find a Flatmate" to "Two separate discovery experiences keep complete flats/PGs distinct from flatmate/roommate sharing posts.",
            "2. Owners, PG Operators & Brokers" to "Guided 5-step listing form with autosave, duplicate review, freshness confirmation, and Rent Agreement Vault.",
            "3. Admin-Gated Historical Protection" to "Archived WhatsApp group data stays locked from public search unless an owner or broker explicitly confirms live availability."
        )
        "contact" -> "Contact PropSetu" to listOf(
            "Marketplace Operations Desk" to "Email: desk@propsetu.in\nHours: Mon–Sat, 9:30 AM – 6:30 PM IST",
            "Trust & Compliance" to "Report stale, duplicate, or misleading listings directly from any property detail screen for Admin moderation."
        )
        "privacy" -> "Privacy Policy" to listOf(
            "Flatmate & Contact Shield" to "Phone numbers stay masked until users connect, and WhatsApp-imported media remains quarantined without explicit contact & photo consent.",
            "Indian Regulatory Readiness" to "Aligned with India's Digital Personal Data Protection (DPDP) principles for consent, audit logs, and minimal personal exposure."
        )
        else -> "Terms & Conditions" to listOf(
            "Marketplace Intermediary Scope" to "PropSetu facilitates residential & commercial rental discovery, requirement matching, enquiry tracking, and transparent verification.",
            "Mandate & Freshness Policy" to "Brokers and owners must confirm live availability and hold permission before publishing. Payments remain disabled until commercial rollout."
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(sections) { (heading, body) ->
                Card(
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(heading, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        HorizontalDivider()
                        Text(body, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
