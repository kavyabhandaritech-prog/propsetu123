package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.BuildConfig
import com.example.config.AppDataEnvironment
import com.example.config.BuildEnvironmentBridge
import com.example.data.model.AccessControlPolicy
import com.example.data.model.CandidateReviewStatus
import com.example.data.model.WorkspaceMode
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GuidedOnboardingDialog
import com.example.ui.components.PropSetuBrandLogo
import com.example.ui.components.StatusPill
import com.example.ui.screens.AccountAndRoleScreen
import com.example.ui.screens.AdminAccessGateScreen
import com.example.ui.screens.DebugSandboxControlsCard
import com.example.ui.screens.AdminCheckQueueScreen
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AgencyDashboardScreen
import com.example.ui.screens.AgencyDirectoryScreen
import com.example.ui.screens.BrokerAssistantScreen
import com.example.ui.screens.BrokerDashboardScreen
import com.example.ui.screens.BrokerDirectoryScreen
import com.example.ui.screens.DuplicateCleanupScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.FlatmateDiscoveryScreen
import com.example.ui.screens.GuestAuthPromptSheet
import com.example.ui.screens.InfoPageScreen
import com.example.ui.screens.LeaseIntelligenceScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PostListingScreen
import com.example.ui.screens.PostRequirementScreen
import com.example.ui.screens.PropertyDetailScreen
import com.example.ui.screens.PropertyImportScreen
import com.example.ui.screens.PublishConflictDialog
import com.example.ui.screens.TenantDashboardScreen
import com.example.ui.screens.UnifiedAdminImportScreen
import com.example.ui.screens.WhatsAppCandidateImportScreen
import com.example.ui.screens.signOutUser
import com.example.ui.state.MarketplaceViewModel
import com.example.ui.state.PendingAuthAction
import com.example.ui.state.PendingAuthActionStore
import com.example.ui.station.StationBar
import com.example.ui.station.StationRoute
import com.example.ui.station.StationTab
import com.example.ui.theme.LocalAppStrings
import kotlinx.coroutines.launch

private object Routes {
    const val HOME = "home"
    const val EXPLORE = "explore"
    const val SAVED = "saved"
    const val FLATMATES = "flatmates"
    const val WORKSPACE = "workspace"
    const val ACCOUNT = "account"
    const val DETAIL = "property/{propertyId}"
    const val POST_REQUIREMENT = "post_requirement"
    const val POST_LISTING = "post_listing"
    const val EDIT_LISTING = "edit_listing/{propertyId}"
    const val IMPORT_ASSISTANT = "import_assistant"
    const val WHATSAPP_CSV_IMPORT = "whatsapp_csv_import/{section}"
    const val LEASE_INTELLIGENCE = "lease_intelligence"
    const val BROKER_ASSISTANT = "broker_assistant"
    const val BROKERS = "brokers"
    const val AGENCIES = "agencies"
    const val NOTIFICATIONS = "notifications"
    const val ADMIN = "admin"
    const val UNIFIED_ADMIN_IMPORT = "unified_admin_import"
    const val ADMIN_CHECK = "admin_check"
    const val ADMIN_CLEANUP = "admin_cleanup"
    const val INFO = "info/{pageKey}"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VyaparApp(viewModel: MarketplaceViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.HOME

    val isGuest = !viewModel.isSignedIn
    val activeUser by viewModel.activeUser.collectAsStateWithLifecycle()
    val isVerifiedAdmin by viewModel.isVerifiedAdmin.collectAsStateWithLifecycle()
    val adminAccessState by viewModel.adminAccessState.collectAsStateWithLifecycle()
    val allowedWorkspaces by viewModel.allowedWorkspaces.collectAsStateWithLifecycle()
    val activeWorkspace by viewModel.activeWorkspace.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val publishConflict by viewModel.publishConflict.collectAsStateWithLifecycle()
    val preferredLanguage by viewModel.preferredLanguage.collectAsStateWithLifecycle()
    val onboardingCompleted by viewModel.onboardingCompleted.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val strings = LocalAppStrings.current

    // Re-verify /admins/{uid} whenever the app returns to foreground.
    DisposableEffect(lifecycleOwner, isGuest, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && !isGuest) {
                viewModel.checkAdminAccess(forceTokenRefresh = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var showAuthSheet by remember { mutableStateOf(false) }
    var pendingActionPrompt by remember { mutableStateOf<PendingAuthAction?>(null) }

    fun requireAuth(action: PendingAuthAction?) {
        if (action != null) {
            PendingAuthActionStore.set(action)
        }
        pendingActionPrompt = action
        showAuthSheet = true
    }

    LaunchedEffect(isGuest) {
        if (!isGuest) {
            showAuthSheet = false
            pendingActionPrompt = null
            when (val pending = PendingAuthActionStore.consume()) {
                is PendingAuthAction.SaveProperty -> viewModel.ensurePropertySavedAfterAuth(pending.propertyId)
                is PendingAuthAction.EnquireProperty -> navController.navigate("property/${pending.propertyId}")
                is PendingAuthAction.ScheduleVisit -> navController.navigate("property/${pending.propertyId}")
                is PendingAuthAction.ReportListing -> navController.navigate("property/${pending.propertyId}")
                is PendingAuthAction.ConnectFlatmate, PendingAuthAction.PostFlatmateNeed ->
                    navController.navigate(Routes.FLATMATES) { launchSingleTop = true }
                PendingAuthAction.PostListing -> navController.navigate(Routes.POST_LISTING)
                PendingAuthAction.PostRequirement -> navController.navigate(Routes.POST_REQUIREMENT)
                PendingAuthAction.OpenWorkspace -> navController.navigate(Routes.WORKSPACE) { launchSingleTop = true }
                null -> Unit
            }
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    if (showAuthSheet) {
        GuestAuthPromptSheet(
            pendingActionLabel = pendingActionPrompt?.label,
            languageCode = preferredLanguage,
            onLanguageChange = viewModel::setPreferredLanguage,
            onDismiss = {
                showAuthSheet = false
                pendingActionPrompt = null
                PendingAuthActionStore.clear()
            },
            onSignedIn = {
                showAuthSheet = false
                pendingActionPrompt = null
            }
        )
    }

    if (!isGuest && !onboardingCompleted) {
        GuidedOnboardingDialog(
            initialUser = activeUser,
            initialLanguage = preferredLanguage,
            onCompleteMultiRole = { fullName, phone, caps, companyName, city, state, reraNumber, languageCode ->
                viewModel.completeMultiRoleOnboarding(
                    fullName = fullName,
                    phone = phone,
                    selectedCapabilities = caps,
                    companyName = companyName,
                    city = city,
                    state = state,
                    reraNumber = reraNumber,
                    languageCode = languageCode
                )
            }
        )
    }

    val unreadCount = remember(notifications, isGuest) {
        if (isGuest) 0 else notifications.count { !it.isRead }
    }
    // Home and Saved are the station screens. They draw edge to edge with their own bottom bar.
    val showTopLevelChrome = currentRoute in listOf(
        Routes.EXPLORE,
        Routes.FLATMATES,
        Routes.WORKSPACE,
        Routes.ACCOUNT
    )

    val workspaceLabel = when {
        isGuest -> "Dashboard"
        activeWorkspace == WorkspaceMode.OWNER -> strings.ownerLabel
        activeWorkspace == WorkspaceMode.PG_OPERATOR -> strings.pgOperatorLabel
        activeWorkspace == WorkspaceMode.FLATMATE_SEEKER || activeWorkspace == WorkspaceMode.FLATMATE_POSTER -> strings.flatmateLabel
        activeWorkspace == WorkspaceMode.BROKER -> strings.brokerLabel
        activeWorkspace == WorkspaceMode.AGENCY -> strings.agencyLabel
        activeWorkspace == WorkspaceMode.ADMIN -> strings.adminLabel
        else -> strings.tenantLabel
    }

    fun openTab(tab: StationTab) {
        val route = when (tab) {
            StationTab.FIND -> Routes.HOME
            StationTab.SAVED -> Routes.SAVED
            StationTab.ACCOUNT -> Routes.ACCOUNT
        }
        navController.navigate(route) {
            popUpTo(Routes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (showTopLevelChrome) {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                PropSetuBrandLogo(badgeSize = 30.dp)
                                if (viewModel.dataEnvironment != AppDataEnvironment.LIVE_FIREBASE) {
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        onClick = { navController.navigate(Routes.ACCOUNT) { launchSingleTop = true } },
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.testTag("topbar_offline_preview_badge")
                                    ) {
                                        StatusPill(
                                            text = viewModel.dataEnvironment.badge,
                                            containerColor = MaterialTheme.colorScheme.errorContainer,
                                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                } else if (!isGuest) {
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        onClick = { navController.navigate(Routes.ACCOUNT) { launchSingleTop = true } },
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.testTag("topbar_workspace_pill")
                                    ) {
                                        StatusPill(
                                            text = workspaceLabel,
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }
                        },
                        actions = {
                            if (isGuest) {
                                TextButton(
                                    onClick = { requireAuth(null) },
                                    modifier = Modifier.testTag("topbar_sign_in_btn")
                                ) {
                                    Text(if (preferredLanguage == "hi") "साइन इन" else "Sign in")
                                }
                            } else {
                                if (isVerifiedAdmin) {
                                    IconButton(
                                        onClick = { navController.navigate(Routes.ADMIN) { launchSingleTop = true } },
                                        modifier = Modifier.testTag("topbar_admin_btn")
                                    ) {
                                        Icon(
                                            Icons.Outlined.AdminPanelSettings,
                                            contentDescription = "Admin Dashboard",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { navController.navigate(Routes.NOTIFICATIONS) },
                                    modifier = Modifier.testTag("topbar_notifications_btn")
                                ) {
                                    BadgedBox(
                                        badge = {
                                            if (unreadCount > 0) {
                                                Badge { Text(unreadCount.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            Icons.Outlined.Notifications,
                                            contentDescription = "Notifications",
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }
                    )
                }
            },
            bottomBar = {
                if (showTopLevelChrome) {
                    StationBar(
                        selected = if (currentRoute == Routes.EXPLORE) StationTab.FIND else StationTab.ACCOUNT,
                        isHindi = preferredLanguage == "hi",
                        onSelect = { openTab(it) }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 960.dp)
                ) {
                    composable(Routes.HOME) {
                        StationRoute(viewModel, StationTab.FIND, isGuest, onTab = { openTab(it) })
                    }

                    composable(Routes.EXPLORE) {
                        val filter by viewModel.searchFilter.collectAsStateWithLifecycle()
                        val filteredProperties by viewModel.filteredProperties.collectAsStateWithLifecycle()
                        val allProperties by viewModel.allProperties.collectAsStateWithLifecycle()
                        val savedIds by viewModel.savedPropertyIds.collectAsStateWithLifecycle()
                        val compareIds by viewModel.comparePropertyIds.collectAsStateWithLifecycle()
                        val savedSearches by viewModel.savedSearches.collectAsStateWithLifecycle()
                        val recentlyViewedIds by viewModel.recentlyViewedIds.collectAsStateWithLifecycle()
                        val showSqMeters by viewModel.showSqMeters.collectAsStateWithLifecycle()
                        val aiRequirementState by viewModel.aiRequirementState.collectAsStateWithLifecycle()
                        val publicPropsFeed by viewModel.publicPropertiesFeed.collectAsStateWithLifecycle()

                        ExploreScreen(
                            filter = filter,
                            filteredProperties = filteredProperties,
                            allProperties = allProperties,
                            savedIds = savedIds,
                            compareIds = compareIds,
                            savedSearches = savedSearches,
                            recentlyViewedIds = recentlyViewedIds,
                            showSqMeters = showSqMeters,
                            isLoadingFeed = publicPropsFeed.isLoadingInitial,
                            isLoadingMore = publicPropsFeed.isLoadingMore,
                            hasMoreCloudPages = publicPropsFeed.hasMore,
                            feedErrorMessage = publicPropsFeed.errorMessage,
                            onLoadMore = { viewModel.loadPublicPropertiesPage(reset = false) },
                            onRetryFeed = { viewModel.loadPublicPropertiesPage(reset = true) },
                            aiRequirementState = aiRequirementState,
                            onInterpretWithAi = viewModel::interpretRequirementWithAi,
                            onResetAiRequirement = viewModel::resetAiRequirement,
                            onUpdateFilter = viewModel::updateFilter,
                            onResetFilters = viewModel::resetFilters,
                            onSaveSearch = viewModel::saveCurrentSearch,
                            onApplySavedSearch = viewModel::applySavedSearch,
                            onOpenProperty = { id -> navController.navigate("property/$id") },
                            onToggleSave = { id ->
                                if (isGuest) requireAuth(PendingAuthAction.SaveProperty(id))
                                else viewModel.toggleSaveProperty(id)
                            },
                            onToggleCompare = viewModel::toggleCompareProperty,
                            onClearCompare = viewModel::clearCompare,
                            onToggleSqMeters = viewModel::toggleSqMeters
                        )
                    }

                    composable(Routes.SAVED) {
                        StationRoute(viewModel, StationTab.SAVED, isGuest, onTab = { openTab(it) })
                    }

                    composable(Routes.FLATMATES) {
                        val flatmateFilter by viewModel.flatmateFilter.collectAsStateWithLifecycle()
                        val filteredFlatmates by viewModel.filteredFlatmates.collectAsStateWithLifecycle()
                        val allFlatmates by viewModel.allFlatmates.collectAsStateWithLifecycle()
                        val aiFlatmateExplainState by viewModel.aiFlatmateExplainState.collectAsStateWithLifecycle()
                        val publicFlatmatesFeed by viewModel.publicFlatmatesFeed.collectAsStateWithLifecycle()

                        FlatmateDiscoveryScreen(
                            activeUser = activeUser,
                            filter = flatmateFilter,
                            filteredResults = filteredFlatmates,
                            allFlatmates = allFlatmates,
                            aiExplainState = aiFlatmateExplainState,
                            isGuest = isGuest,
                            isLoadingFeed = publicFlatmatesFeed.isLoadingInitial,
                            isLoadingMore = publicFlatmatesFeed.isLoadingMore,
                            hasMoreCloudPages = publicFlatmatesFeed.hasMore,
                            feedErrorMessage = publicFlatmatesFeed.errorMessage,
                            onLoadMore = { viewModel.loadPublicFlatmatesPage(reset = false) },
                            onRetryFeed = { viewModel.loadPublicFlatmatesPage(reset = true) },
                            onRequireAuth = { action -> requireAuth(action) },
                            onUpdateFilter = viewModel::updateFlatmateFilter,
                            onResetFilters = viewModel::resetFlatmateFilters,
                            onExplainMatchWithAi = viewModel::explainFlatmateMatchWithAi,
                            onResetExplainAi = viewModel::resetFlatmateMatchAi,
                            onSubmitConnectEnquiry = viewModel::submitFlatmateConnectEnquiry,
                            onSaveFlatmateListing = viewModel::saveFlatmateListing,
                            onUpdateFlatmateStatus = viewModel::updateFlatmateStatus
                        )
                    }

                    composable(Routes.WORKSPACE) {
                        if (isGuest) {
                            GuestWorkspaceGateScreen(
                                preferredLanguage = preferredLanguage,
                                onSignInClick = { requireAuth(PendingAuthAction.OpenWorkspace) },
                                onBrowseHomes = { navController.navigate(Routes.EXPLORE) { launchSingleTop = true } }
                            )
                        } else {
                            val uid = activeUser?.id ?: ""
                            val allUsers by viewModel.allUsers.collectAsStateWithLifecycle()
                            val allAgencies by viewModel.allAgencies.collectAsStateWithLifecycle()
                            val allProperties by viewModel.allProperties.collectAsStateWithLifecycle()
                            val allFlatmates by viewModel.allFlatmates.collectAsStateWithLifecycle()
                            val savedIds by viewModel.savedPropertyIds.collectAsStateWithLifecycle()
                            val compareIds by viewModel.comparePropertyIds.collectAsStateWithLifecycle()
                            val savedSearches by viewModel.savedSearches.collectAsStateWithLifecycle()
                            val allRequirements by viewModel.allRequirements.collectAsStateWithLifecycle()
                            val allEnquiries by viewModel.allEnquiries.collectAsStateWithLifecycle()
                            val allVisits by viewModel.allSiteVisits.collectAsStateWithLifecycle()
                            val allCollaborations by viewModel.allCollaborations.collectAsStateWithLifecycle()
                            val allReports by viewModel.allReports.collectAsStateWithLifecycle()
                            val allImportRecords by viewModel.allImportRecords.collectAsStateWithLifecycle()
                            val allAuditLogs by viewModel.allAuditLogs.collectAsStateWithLifecycle()
                            val recommendedMatches by viewModel.tenantRecommendedMatches.collectAsStateWithLifecycle()
                            val showSqMeters by viewModel.showSqMeters.collectAsStateWithLifecycle()
                            val aiFollowUpState by viewModel.aiFollowUpState.collectAsStateWithLifecycle()

                            Column(modifier = Modifier.fillMaxSize()) {
                                if (allowedWorkspaces.size > 1) {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.testTag("workspace_switcher_bar")
                                    ) {
                                        items(allowedWorkspaces, key = { it.name }) { mode ->
                                            FilterChip(
                                                selected = activeWorkspace == mode,
                                                onClick = { viewModel.switchWorkspace(mode) },
                                                label = { Text(mode.shortLabel) },
                                                modifier = Modifier.testTag("workspace_bar_chip_${mode.name}")
                                            )
                                        }
                                    }
                                }

                                Box(modifier = Modifier.weight(1f)) {
                                    when (activeWorkspace) {
                                        WorkspaceMode.OWNER, WorkspaceMode.PG_OPERATOR, WorkspaceMode.BROKER -> {
                                            BrokerDashboardScreen(
                                                activeUser = activeUser,
                                                myProperties = allProperties.filter { it.ownerUserId == uid },
                                                myEnquiries = allEnquiries.filter { it.brokerUserId == uid },
                                                allRequirements = allRequirements,
                                                myVisits = allVisits.filter { it.brokerUserId == uid },
                                                myCollaborations = allCollaborations.filter {
                                                    it.listingBrokerId == uid || it.partnerBrokerId == uid
                                                },
                                                aiFollowUpState = aiFollowUpState,
                                                onRequestAiFollowUp = viewModel::suggestFollowUpWithAi,
                                                onResetAiFollowUp = viewModel::resetAiFollowUp,
                                                onAddProperty = {
                                                    viewModel.clearDuplicateTemplate()
                                                    navController.navigate(Routes.POST_LISTING)
                                                },
                                                onOpenBrokerAssistant = { navController.navigate(Routes.BROKER_ASSISTANT) },
                                                onOpenLeaseIntelligence = { navController.navigate(Routes.LEASE_INTELLIGENCE) },
                                                onEditProperty = { id -> navController.navigate("edit_listing/$id") },
                                                onDuplicateProperty = { prop ->
                                                    viewModel.prepareDuplicateListing(prop)
                                                    navController.navigate(Routes.POST_LISTING)
                                                },
                                                onOpenProperty = { id -> navController.navigate("property/$id") },
                                                onUpdateListingStatus = viewModel::updateListingStatus,
                                                onConfirmAvailabilityWithAudit = viewModel::confirmAvailabilityWithAudit,
                                                onBulkUpdateListingStatus = viewModel::bulkUpdateListingStatus,
                                                onBulkConfirmAvailability = viewModel::bulkConfirmAvailability,
                                                onUpdateEnquiryCrm = viewModel::updateEnquiryCrm,
                                                onUpdateSiteVisit = viewModel::updateSiteVisitStatus,
                                                onUpdateCollaboration = viewModel::respondCollaboration,
                                                workspaceMode = activeWorkspace
                                            )
                                        }
                                        WorkspaceMode.AGENCY -> {
                                            AgencyDashboardScreen(
                                                activeUser = activeUser,
                                                agencies = allAgencies,
                                                allUsers = allUsers,
                                                allProperties = allProperties,
                                                allEnquiries = allEnquiries,
                                                onOpenProperty = { id -> navController.navigate("property/$id") },
                                                onAssignEnquiry = viewModel::assignEnquiryToBroker,
                                                onOpenLeaseIntelligence = { navController.navigate(Routes.LEASE_INTELLIGENCE) }
                                            )
                                        }
                                        WorkspaceMode.ADMIN -> {
                                            val allWhatsAppCandidates by viewModel.allWhatsAppCandidates.collectAsStateWithLifecycle()
                                            val listingPrivateMap by viewModel.listingPrivateMap.collectAsStateWithLifecycle()
                                            AdminAccessGateScreen(
                                                isSignedIn = !isGuest,
                                                isVerifiedAdmin = isVerifiedAdmin,
                                                adminAccessState = adminAccessState,
                                                onBack = { viewModel.switchWorkspace(WorkspaceMode.TENANT) }
                                            ) {
                                                AdminDashboardScreen(
                                                    activeUser = activeUser,
                                                    isVerifiedAdmin = isVerifiedAdmin,
                                                    allUsers = allUsers,
                                                    allAgencies = allAgencies,
                                                    allProperties = allProperties,
                                                    listingPrivateMap = listingPrivateMap,
                                                    allEnquiries = allEnquiries,
                                                    allReports = allReports,
                                                    allImportRecords = allImportRecords,
                                                    allAuditLogs = allAuditLogs,
                                                    whatsAppCandidatesCount = allWhatsAppCandidates.size,
                                                    whatsAppBatchCount = allWhatsAppCandidates.map { it.batchId }.distinct().size,
                                                    whatsAppAwaitingReviewCount = allWhatsAppCandidates.count {
                                                        it.reviewStatus == CandidateReviewStatus.PENDING ||
                                                            it.reviewStatus == CandidateReviewStatus.NEEDS_CONFIRMATION
                                                    },
                                                    onVerifyUser = viewModel::verifyUser,
                                                    onVerifyAgency = viewModel::verifyAgency,
                                                    onModerateProperty = viewModel::updateListingStatus,
                                                    onBulkModerateProperties = viewModel::bulkUpdateListingStatus,
                                                    onSaveAdminListing = viewModel::saveAdminListing,
                                                    onEditProperty = { prop -> navController.navigate("edit_listing/${prop.id}") },
                                                    onDeleteProperty = viewModel::deletePropertyListing,
                                                    onSyncLocalDraftsToCloud = viewModel::syncLocalListingsToCloudAsDraft,
                                                    onReconfirmHistoricalProperty = viewModel::confirmAvailabilityWithAudit,
                                                    onUpdateReport = viewModel::updateReportStatus,
                                                    onReviewImportRecord = viewModel::reviewOrDiscardImportRecord,
                                                    onOpenImportAssistant = { navController.navigate(Routes.IMPORT_ASSISTANT) },
                                                    onOpenUnifiedImport = { navController.navigate(Routes.UNIFIED_ADMIN_IMPORT) },
                                                    onOpenWhatsAppCsvImport = { navController.navigate("whatsapp_csv_import/1") },
                                                    onOpenWhatsAppSection = { section -> navController.navigate("whatsapp_csv_import/$section") },
                                                    onOpenStartChecking = { navController.navigate(Routes.ADMIN_CHECK) },
                                                    onOpenDuplicateCleanup = { navController.navigate(Routes.ADMIN_CLEANUP) },
                                                    onBack = { navController.navigate(Routes.HOME) }
                                                )
                                            }
                                        }
                                        else -> {
                                            TenantDashboardScreen(
                                                activeUser = activeUser,
                                                allProperties = allProperties,
                                                allFlatmates = allFlatmates,
                                                savedIds = savedIds,
                                                compareIds = compareIds,
                                                savedSearches = savedSearches,
                                                myRequirements = allRequirements.filter { it.tenantUserId == uid },
                                                recommendedMatches = recommendedMatches,
                                                myEnquiries = allEnquiries.filter { it.tenantUserId == uid },
                                                myVisits = allVisits.filter { it.tenantUserId == uid },
                                                showSqMeters = showSqMeters,
                                                onOpenProperty = { id -> navController.navigate("property/$id") },
                                                onToggleSave = viewModel::toggleSaveProperty,
                                                onToggleCompare = viewModel::toggleCompareProperty,
                                                onApplySavedSearch = { saved ->
                                                    viewModel.applySavedSearch(saved)
                                                    navController.navigate(Routes.EXPLORE)
                                                },
                                                onDeleteSavedSearch = viewModel::deleteSavedSearch,
                                                onNavigatePostRequirement = { navController.navigate(Routes.POST_REQUIREMENT) },
                                                onNavigateExplore = { navController.navigate(Routes.EXPLORE) },
                                                onNavigateFlatmates = { navController.navigate(Routes.FLATMATES) },
                                                onUpdateFlatmateStatus = viewModel::updateFlatmateStatus,
                                                workspaceMode = activeWorkspace
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    composable(Routes.ACCOUNT) {
                        if (isGuest) {
                            GuestAccountScreen(
                                preferredLanguage = preferredLanguage,
                                onLanguageChange = viewModel::setPreferredLanguage,
                                onSignInClick = { requireAuth(null) },
                                onOpenAdminPortal = { navController.navigate(Routes.ADMIN) },
                                onOpenBrokersDirectory = { navController.navigate(Routes.BROKERS) },
                                onOpenAgenciesDirectory = { navController.navigate(Routes.AGENCIES) },
                                onOpenInfoPage = { key -> navController.navigate("info/$key") },
                                dataEnvironment = viewModel.dataEnvironment,
                                onSwitchEnvironment = viewModel::switchDataEnvironment,
                                onReloadTestFixtures = viewModel::reloadLocalTestFixtures,
                                onPurgeTestFixtures = viewModel::purgeLocalTestFixtures
                            )
                        } else {
                            val allUsers by viewModel.allUsers.collectAsStateWithLifecycle()
                            AccountAndRoleScreen(
                                activeUser = activeUser,
                                allUsers = allUsers,
                                isVerifiedAdmin = isVerifiedAdmin,
                                adminAccessState = adminAccessState,
                                allowedWorkspaces = allowedWorkspaces,
                                activeWorkspace = activeWorkspace,
                                onSwitchWorkspace = viewModel::switchWorkspace,
                                authUid = viewModel.signedInAuthUid,
                                authEmail = viewModel.signedInAuthEmail,
                                firestoreDatabaseId = viewModel.firestoreDatabaseId,
                                onCheckAdminAccess = { viewModel.checkAdminAccess(forceTokenRefresh = true) },
                                preferredLanguage = preferredLanguage,
                                onLanguageChange = viewModel::setPreferredLanguage,
                                onReopenOnboarding = viewModel::reopenOnboarding,
                                onSignOut = {
                                    scope.launch { signOutUser(context) }
                                },
                                onSwitchUser = viewModel::switchUser,
                                onRegisterUser = viewModel::registerUser,
                                onUpdateProfile = viewModel::updateActiveProfile,
                                onOpenAdminPortal = { navController.navigate(Routes.ADMIN) },
                                onOpenBrokersDirectory = { navController.navigate(Routes.BROKERS) },
                                onOpenAgenciesDirectory = { navController.navigate(Routes.AGENCIES) },
                                onOpenInfoPage = { key -> navController.navigate("info/$key") },
                                dataEnvironment = viewModel.dataEnvironment,
                                onSwitchEnvironment = viewModel::switchDataEnvironment,
                                onReloadTestFixtures = viewModel::reloadLocalTestFixtures,
                                onPurgeTestFixtures = viewModel::purgeLocalTestFixtures
                            )
                        }
                    }

                    composable(
                        route = Routes.DETAIL,
                        arguments = listOf(navArgument("propertyId") { type = NavType.StringType })
                    ) { entry ->
                        val propId = entry.arguments?.getString("propertyId") ?: ""
                        val allProperties by viewModel.allProperties.collectAsStateWithLifecycle()
                        val passportEvents by viewModel.selectedPropertyPassportEvents.collectAsStateWithLifecycle()
                        val savedIds by viewModel.savedPropertyIds.collectAsStateWithLifecycle()
                        val compareIds by viewModel.comparePropertyIds.collectAsStateWithLifecycle()
                        val showSqMeters by viewModel.showSqMeters.collectAsStateWithLifecycle()
                        val prop = allProperties.firstOrNull { it.id == propId }
                        LaunchedEffect(propId) {
                            viewModel.setPassportPropertyId(propId)
                        }
                        PropertyDetailScreen(
                            property = prop,
                            activeUser = activeUser,
                            allProperties = allProperties,
                            passportEvents = passportEvents,
                            isSaved = savedIds.contains(propId),
                            isCompared = compareIds.contains(propId),
                            showSqMeters = showSqMeters,
                            isGuest = isGuest,
                            onRequireAuth = { action -> requireAuth(action) },
                            onBack = { navController.popBackStack() },
                            onRecordView = viewModel::recordPropertyView,
                            onToggleSave = { viewModel.toggleSaveProperty(propId) },
                            onToggleCompare = { viewModel.toggleCompareProperty(propId) },
                            onToggleSqMeters = viewModel::toggleSqMeters,
                            onSubmitEnquiry = viewModel::submitEnquiry,
                            onScheduleVisit = viewModel::scheduleSiteVisit,
                            onProposeCollaboration = viewModel::createCollaborationRequest,
                            onReportListing = { p, reason, details ->
                                viewModel.submitReport("LISTING", p.id, p.title, reason, details)
                            },
                            onOpenLeaseIntelligence = {
                                if (isGuest) requireAuth(PendingAuthAction.OpenWorkspace)
                                else navController.navigate(Routes.LEASE_INTELLIGENCE)
                            },
                            onOpenProperty = { targetId ->
                                navController.navigate("property/$targetId")
                            }
                        )
                    }

                    composable(Routes.POST_REQUIREMENT) {
                        val aiRequirementState by viewModel.aiRequirementState.collectAsStateWithLifecycle()
                        PostRequirementScreen(
                            activeUser = activeUser,
                            aiRequirementState = aiRequirementState,
                            onInterpretWithAi = viewModel::interpretRequirementWithAi,
                            onResetAiRequirement = viewModel::resetAiRequirement,
                            onBack = {
                                viewModel.resetAiRequirement()
                                navController.popBackStack()
                            },
                            onSubmitRequirement = { req ->
                                viewModel.postRequirement(req) {
                                    viewModel.resetAiRequirement()
                                    navController.popBackStack()
                                    navController.navigate(Routes.WORKSPACE)
                                }
                            }
                        )
                    }

                    composable(Routes.POST_LISTING) {
                        val duplicateTemplate by viewModel.duplicateTemplate.collectAsStateWithLifecycle()
                        val savedDraft by viewModel.savedDraft.collectAsStateWithLifecycle()
                        val aiDescriptionState by viewModel.aiDescriptionState.collectAsStateWithLifecycle()
                        PostListingScreen(
                            activeUser = activeUser,
                            prefillTemplate = duplicateTemplate,
                            savedDraft = savedDraft,
                            aiDescriptionState = aiDescriptionState,
                            onBack = {
                                viewModel.clearDuplicateTemplate()
                                viewModel.resetAiDescription()
                                navController.popBackStack()
                            },
                            onAutosaveDraft = viewModel::autosaveDraft,
                            onDiscardDraft = viewModel::discardDraft,
                            onGenerateAiDescription = viewModel::generateAiDescription,
                            onResetAiDescription = viewModel::resetAiDescription,
                            onSaveListing = { prop ->
                                viewModel.savePropertyListing(prop) {
                                    viewModel.resetAiDescription()
                                    navController.popBackStack()
                                }
                            }
                        )
                    }

                    composable(
                        route = Routes.EDIT_LISTING,
                        arguments = listOf(navArgument("propertyId") { type = NavType.StringType })
                    ) { entry ->
                        val propId = entry.arguments?.getString("propertyId") ?: ""
                        val allProperties by viewModel.allProperties.collectAsStateWithLifecycle()
                        val aiDescriptionState by viewModel.aiDescriptionState.collectAsStateWithLifecycle()
                        val existing = allProperties.firstOrNull { it.id == propId }
                        val canEdit = existing != null &&
                            AccessControlPolicy.canEditProperty(activeUser, existing, isVerifiedAdmin)
                        if (!canEdit) {
                            Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                                EmptyStateCard(
                                    title = "Edit Access Restricted",
                                    description = "You can only edit property listings that belong to your account or agency.",
                                    actionLabel = "Go Back",
                                    onAction = { navController.popBackStack() }
                                )
                            }
                        } else {
                            PostListingScreen(
                                activeUser = activeUser,
                                existingProperty = existing,
                                aiDescriptionState = aiDescriptionState,
                                onBack = {
                                    viewModel.resetAiDescription()
                                    navController.popBackStack()
                                },
                                onGenerateAiDescription = viewModel::generateAiDescription,
                                onResetAiDescription = viewModel::resetAiDescription,
                                onSaveListing = { prop ->
                                    viewModel.savePropertyListing(prop) {
                                        viewModel.resetAiDescription()
                                        navController.popBackStack()
                                    }
                                }
                            )
                        }
                    }

                    composable(Routes.BROKERS) {
                        val allUsers by viewModel.allUsers.collectAsStateWithLifecycle()
                        BrokerDirectoryScreen(
                            users = allUsers,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.AGENCIES) {
                        val allAgencies by viewModel.allAgencies.collectAsStateWithLifecycle()
                        AgencyDirectoryScreen(
                            agencies = allAgencies,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.NOTIFICATIONS) {
                        NotificationsScreen(
                            notifications = notifications,
                            onBack = { navController.popBackStack() },
                            onMarkRead = viewModel::markNotificationRead,
                            onMarkAllRead = viewModel::markAllNotificationsRead
                        )
                    }

                    composable(Routes.IMPORT_ASSISTANT) {
                        AdminAccessGateScreen(
                            isSignedIn = !isGuest,
                            isVerifiedAdmin = isVerifiedAdmin,
                            adminAccessState = adminAccessState,
                            onBack = { navController.popBackStack() }
                        ) {
                            val allImportBatches by viewModel.allImportBatches.collectAsStateWithLifecycle()
                            val allImportRecords by viewModel.allImportRecords.collectAsStateWithLifecycle()
                            val importProgress by viewModel.importProgress.collectAsStateWithLifecycle()
                            PropertyImportScreen(
                                activeUser = activeUser,
                                isVerifiedAdmin = isVerifiedAdmin,
                                batches = allImportBatches,
                                records = allImportRecords,
                                progress = importProgress,
                                onBack = { navController.popBackStack() },
                                onImportWhatsAppArchive = viewModel::importWhatsAppArchiveFromUri,
                                onImportPastedText = viewModel::importFromPastedText,
                                onImportSpreadsheetRows = viewModel::importFromSpreadsheetRows,
                                onImportImages = viewModel::importFromImages,
                                onReExtractWithAi = viewModel::reExtractImportRecordWithAi,
                                onSelectBatch = viewModel::selectImportBatch,
                                onClearError = viewModel::clearImportError,
                                onUpdateRecord = viewModel::updateImportRecord,
                                onSavePrivateDraft = viewModel::saveImportedRecordAsPrivateDraft,
                                onPublishRecord = viewModel::publishImportedRecord,
                                onReconfirmHistoricalAndPublish = viewModel::reconfirmHistoricalAndPublish,
                                onDiscardRecord = viewModel::reviewOrDiscardImportRecord,
                                onOpenLinkedProperty = { propId -> navController.navigate("property/$propId") }
                            )
                        }
                    }

                    composable(
                        route = Routes.WHATSAPP_CSV_IMPORT,
                        arguments = listOf(navArgument("section") { type = NavType.IntType; defaultValue = 0 })
                    ) { entry ->
                        AdminAccessGateScreen(
                            isSignedIn = !isGuest,
                            isVerifiedAdmin = isVerifiedAdmin,
                            adminAccessState = adminAccessState,
                            onBack = { navController.popBackStack() }
                        ) {
                            val initialSection = entry.arguments?.getInt("section") ?: 0
                            val allWhatsAppCandidates by viewModel.allWhatsAppCandidates.collectAsStateWithLifecycle()
                            val whatsAppCsvPreview by viewModel.whatsAppCsvPreview.collectAsStateWithLifecycle()
                            val whatsAppCsvProgress by viewModel.whatsAppCsvProgress.collectAsStateWithLifecycle()
                            val aiBatchState by viewModel.aiBatchState.collectAsStateWithLifecycle()
                            val autoPipelineReport by viewModel.autoPipelineReport.collectAsStateWithLifecycle()
                            val multiGroupBatchReport by viewModel.multiGroupBatchReport.collectAsStateWithLifecycle()

                            WhatsAppCandidateImportScreen(
                                activeUser = activeUser,
                                isVerifiedAdmin = isVerifiedAdmin,
                                initialSection = initialSection,
                                candidates = allWhatsAppCandidates,
                                previewResult = whatsAppCsvPreview,
                                progress = whatsAppCsvProgress,
                                onBack = { navController.popBackStack() },
                                onPickCsvFile = { uri -> viewModel.parseWhatsAppCsvForPreview(context, uri) },
                                onParsePastedCsv = { text -> viewModel.parsePastedWhatsAppCsvForPreview(text) },
                                onFetchCsvFromUrl = { url -> viewModel.parseWhatsAppCsvFromHttpsUrl(url) },
                                onDiscardPreview = viewModel::clearWhatsAppCsvPreview,
                                onConfirmImportPreview = viewModel::confirmAndImportWhatsAppCsvCandidates,
                                onClearError = viewModel::clearWhatsAppCsvError,
                                onUpdateCandidateReview = viewModel::updateWhatsAppCandidateReview,
                                onUpdateCandidateDetails = viewModel::updateWhatsAppCandidateDetails,
                                onBatchRejectIrrelevant = viewModel::batchRejectIrrelevantWhatsAppCandidates,
                                onBatchDeleteDuplicates = viewModel::batchDeleteDuplicateWhatsAppCandidates,
                                onBulkConvertFlats = viewModel::bulkConvertEligibleWhatsAppFlats,
                                onBulkConvertRequirementsToLeads = viewModel::bulkConvertRequirementsToLeads,
                                aiBatchState = aiBatchState,
                                onRunAiBatch = { onlyFailed -> viewModel.runAiBatchProcessing(onlyFailed = onlyFailed) },
                                onPauseAiBatch = viewModel::pauseAiBatchProcessing,
                                onResumeAiBatch = viewModel::resumeAiBatchProcessing,
                                onToggleAiAutoResume = viewModel::setAiBatchAutoResumeEnabled,
                                onClearAiCheckpoint = viewModel::clearAiBatchCheckpoint,
                                onOverrideCandidateSource = viewModel::overrideWhatsAppCandidateSource,
                                onBulkUpdateCandidateStatus = viewModel::bulkUpdateWhatsAppCandidateStatus,
                                onBulkEditCandidates = viewModel::bulkEditWhatsAppCandidates,
                                onBulkDeleteSelectedCandidates = viewModel::bulkDeleteSelectedWhatsAppCandidates,
                                autoPipelineReport = autoPipelineReport,
                                onRunAutoPipeline = { viewModel.runAutomaticBulkImportPipeline() },
                                onRetryFailedPipeline = viewModel::retryFailedPipelineRecords,
                                onConvertCandidateToListing = { cand, title, cat, bhk, city, loc, pin, rent, dep, area, furn, avail, brok, auth, c1, c2, c3, onOk ->
                                    viewModel.convertWhatsAppCandidateToProperty(
                                        candidate = cand,
                                        title = title,
                                        category = cat,
                                        bhkType = bhk,
                                        city = city,
                                        locality = loc,
                                        pinCode = pin,
                                        monthlyRentInr = rent,
                                        securityDepositInr = dep,
                                        carpetAreaSqFt = area,
                                        furnishingStatus = furn,
                                        availabilityDate = avail,
                                        brokerageTerms = brok,
                                        authorizationStatus = auth,
                                        availabilityConfirmed = c1,
                                        detailsConfirmed = c2,
                                        permissionConfirmed = c3,
                                        onSuccess = onOk
                                    )
                                },
                                onOpenLiveProperty = { propId -> navController.navigate("property/$propId") },
                                multiGroupBatchReport = multiGroupBatchReport,
                                onPickMultipleExports = { uris, allowDups ->
                                    viewModel.parseMultipleWhatsAppExportsForPreview(context, uris, allowDups)
                                },
                                onMergeDuplicateCandidate = viewModel::mergeDuplicateWhatsAppCandidate,
                                onSeparateDuplicateCandidate = viewModel::separateDuplicateWhatsAppCandidate,
                                onUpdateCandidateGovernance = { cand, avail, details, perm ->
                                    viewModel.recordWhatsAppCandidateGovernance(cand, avail, details, perm)
                                }
                            )
                        }
                    }

                    composable(Routes.LEASE_INTELLIGENCE) {
                        val uid = activeUser?.id ?: ""
                        val allProperties by viewModel.allProperties.collectAsStateWithLifecycle()
                        val allLeaseRecords by viewModel.allLeaseRecords.collectAsStateWithLifecycle()
                        val leaseExtractionState by viewModel.leaseExtractionState.collectAsStateWithLifecycle()
                        LeaseIntelligenceScreen(
                            activeUser = activeUser,
                            myProperties = allProperties.filter { it.ownerUserId == uid },
                            leaseRecords = allLeaseRecords,
                            extractionState = leaseExtractionState,
                            onBack = {
                                viewModel.resetLeaseExtraction()
                                navController.popBackStack()
                            },
                            onExtractFromText = viewModel::extractLeaseFromText,
                            onExtractFromPdfBytes = viewModel::extractLeaseFromPdfBytes,
                            onExtractFromImages = viewModel::extractLeaseFromImages,
                            onResetExtraction = viewModel::resetLeaseExtraction,
                            onSaveLeaseRecord = viewModel::saveReviewedLeaseRecord,
                            onDeleteLeaseRecord = viewModel::deleteLeaseRecord
                        )
                    }

                    composable(Routes.BROKER_ASSISTANT) {
                        val brokerAssistantMessages by viewModel.brokerAssistantMessages.collectAsStateWithLifecycle()
                        val brokerAssistantLoading by viewModel.brokerAssistantLoading.collectAsStateWithLifecycle()
                        val brokerAssistantError by viewModel.brokerAssistantError.collectAsStateWithLifecycle()
                        val allProperties by viewModel.allProperties.collectAsStateWithLifecycle()
                        val allEnquiries by viewModel.allEnquiries.collectAsStateWithLifecycle()
                        BrokerAssistantScreen(
                            activeUser = activeUser,
                            messages = brokerAssistantMessages,
                            isLoading = brokerAssistantLoading,
                            errorMessage = brokerAssistantError,
                            allProperties = allProperties,
                            allEnquiries = allEnquiries,
                            onBack = { navController.popBackStack() },
                            onAskQuestion = viewModel::askBrokerAssistant,
                            onClearHistory = viewModel::clearBrokerAssistantHistory,
                            onOpenProperty = { propId -> navController.navigate("property/$propId") }
                        )
                    }

                    composable(Routes.ADMIN) {
                        AdminAccessGateScreen(
                            isSignedIn = !isGuest,
                            isVerifiedAdmin = isVerifiedAdmin,
                            adminAccessState = adminAccessState,
                            onBack = { navController.popBackStack() }
                        ) {
                            val allUsers by viewModel.allUsers.collectAsStateWithLifecycle()
                            val allAgencies by viewModel.allAgencies.collectAsStateWithLifecycle()
                            val allProperties by viewModel.allProperties.collectAsStateWithLifecycle()
                            val listingPrivateMap by viewModel.listingPrivateMap.collectAsStateWithLifecycle()
                            val allEnquiries by viewModel.allEnquiries.collectAsStateWithLifecycle()
                            val allReports by viewModel.allReports.collectAsStateWithLifecycle()
                            val allImportRecords by viewModel.allImportRecords.collectAsStateWithLifecycle()
                            val allAuditLogs by viewModel.allAuditLogs.collectAsStateWithLifecycle()
                            val allWhatsAppCandidates by viewModel.allWhatsAppCandidates.collectAsStateWithLifecycle()
                            AdminDashboardScreen(
                                activeUser = activeUser,
                                isVerifiedAdmin = isVerifiedAdmin,
                                allUsers = allUsers,
                                allAgencies = allAgencies,
                                allProperties = allProperties,
                                listingPrivateMap = listingPrivateMap,
                                allEnquiries = allEnquiries,
                                allReports = allReports,
                                allImportRecords = allImportRecords,
                                allAuditLogs = allAuditLogs,
                                whatsAppCandidatesCount = allWhatsAppCandidates.size,
                                whatsAppBatchCount = allWhatsAppCandidates.map { it.batchId }.distinct().size,
                                whatsAppAwaitingReviewCount = allWhatsAppCandidates.count {
                                    it.reviewStatus == CandidateReviewStatus.PENDING ||
                                        it.reviewStatus == CandidateReviewStatus.NEEDS_CONFIRMATION
                                },
                                onVerifyUser = viewModel::verifyUser,
                                onVerifyAgency = viewModel::verifyAgency,
                                onModerateProperty = viewModel::updateListingStatus,
                                onBulkModerateProperties = viewModel::bulkUpdateListingStatus,
                                onSaveAdminListing = viewModel::saveAdminListing,
                                onEditProperty = { prop -> navController.navigate("edit_listing/${prop.id}") },
                                onDeleteProperty = viewModel::deletePropertyListing,
                                onSyncLocalDraftsToCloud = viewModel::syncLocalListingsToCloudAsDraft,
                                onReconfirmHistoricalProperty = viewModel::confirmAvailabilityWithAudit,
                                onUpdateReport = viewModel::updateReportStatus,
                                onReviewImportRecord = viewModel::reviewOrDiscardImportRecord,
                                onOpenImportAssistant = { navController.navigate(Routes.IMPORT_ASSISTANT) },
                                onOpenUnifiedImport = { navController.navigate(Routes.UNIFIED_ADMIN_IMPORT) },
                                onOpenWhatsAppCsvImport = { navController.navigate("whatsapp_csv_import/1") },
                                onOpenWhatsAppSection = { section -> navController.navigate("whatsapp_csv_import/$section") },
                                onOpenStartChecking = { navController.navigate(Routes.ADMIN_CHECK) },
                                onOpenDuplicateCleanup = { navController.navigate(Routes.ADMIN_CLEANUP) },
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    composable(Routes.UNIFIED_ADMIN_IMPORT) {
                        AdminAccessGateScreen(
                            isSignedIn = !isGuest,
                            isVerifiedAdmin = isVerifiedAdmin,
                            adminAccessState = adminAccessState,
                            onBack = { navController.popBackStack() }
                        ) {
                            UnifiedAdminImportScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    composable(Routes.ADMIN_CHECK) {
                        AdminAccessGateScreen(
                            isSignedIn = !isGuest,
                            isVerifiedAdmin = isVerifiedAdmin,
                            adminAccessState = adminAccessState,
                            onBack = { navController.popBackStack() }
                        ) {
                            AdminCheckQueueScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    composable(Routes.ADMIN_CLEANUP) {
                        AdminAccessGateScreen(
                            isSignedIn = !isGuest,
                            isVerifiedAdmin = isVerifiedAdmin,
                            adminAccessState = adminAccessState,
                            onBack = { navController.popBackStack() }
                        ) {
                            DuplicateCleanupScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    composable(
                        route = Routes.INFO,
                        arguments = listOf(navArgument("pageKey") { type = NavType.StringType })
                    ) { entry ->
                        val key = entry.arguments?.getString("pageKey") ?: "about"
                        InfoPageScreen(
                            pageKey = key,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }

    publishConflict?.let { pending ->
        PublishConflictDialog(
            pending = pending,
            onResolve = viewModel::resolvePublishConflict
        )
    }
}

@Composable
private fun GuestWorkspaceGateScreen(
    preferredLanguage: String,
    onSignInClick: () -> Unit,
    onBrowseHomes: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.widthIn(max = 460.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.LockOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    text = if (preferredLanguage == "hi") "आपका डैशबोर्ड साइन इन के बाद खुलेगा" else "Sign in to access your Dashboard",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (preferredLanguage == "hi") {
                        "सेव किए गए घर, विज़िट शेड्यूल, रूममेट चैट और प्रॉपर्टी पोस्ट करने के लिए Google से साइन इन करें।"
                    } else {
                        "Sign in with Google to save homes, track enquiries, post listings, or manage your workspace."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onSignInClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("guest_workspace_sign_in_btn")
                ) {
                    Text(if (preferredLanguage == "hi") "साइन इन करें" else "Sign in")
                }
                OutlinedButton(
                    onClick = onBrowseHomes,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(if (preferredLanguage == "hi") "घर खोजना जारी रखें" else "Continue Browsing Homes")
                }
            }
        }
    }
}

@Composable
private fun GuestAccountScreen(
    preferredLanguage: String,
    onLanguageChange: (String) -> Unit,
    onSignInClick: () -> Unit,
    onOpenAdminPortal: () -> Unit = {},
    onOpenBrokersDirectory: () -> Unit,
    onOpenAgenciesDirectory: () -> Unit,
    onOpenInfoPage: (String) -> Unit,
    dataEnvironment: AppDataEnvironment = AppDataEnvironment.LIVE_FIREBASE,
    onSwitchEnvironment: (AppDataEnvironment) -> Unit = {},
    onReloadTestFixtures: () -> Unit = {},
    onPurgeTestFixtures: () -> Unit = {}
) {
    var versionTapCount by remember { mutableStateOf(0) }
    var showInternalDebugMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (dataEnvironment != AppDataEnvironment.LIVE_FIREBASE) {
            Card(
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.testTag("guest_offline_preview_banner")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = dataEnvironment.badge,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = BuildEnvironmentBridge.getEnvironmentDiagnosticSummary(dataEnvironment),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    if (BuildEnvironmentBridge.isDebugFixtureBuild) {
                        Button(
                            onClick = { onSwitchEnvironment(AppDataEnvironment.LIVE_FIREBASE) },
                            modifier = Modifier.testTag("guest_switch_live_firebase_btn")
                        ) {
                            Text("Switch to Live Firebase")
                        }
                    }
                }
            }
        }
        Card(
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (preferredLanguage == "hi") "गेस्ट मोड सक्रिय है" else "Browsing as Guest",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (preferredLanguage == "hi") {
                        "आप बिना लॉगिन सक्रिय प्रॉपर्टी और रूममेट लिस्टिंग देख सकते हैं। सेव, पूछताछ या पोस्ट करने के लिए साइन इन करें।"
                    } else {
                        "You can browse active properties and flatmate posts freely. Sign in when you want to save, enquire, connect, or post."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onSignInClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("guest_account_sign_in_btn")
                ) {
                    Text(if (preferredLanguage == "hi") "Google से साइन इन करें" else "Sign in with Google")
                }
            }
        }

        Card(
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Language / भाषा", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = preferredLanguage == "en",
                        onClick = { onLanguageChange("en") },
                        label = { Text("English") }
                    )
                    FilterChip(
                        selected = preferredLanguage == "hi",
                        onClick = { onLanguageChange("hi") },
                        label = { Text("हिन्दी (Hindi)") }
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onOpenBrokersDirectory, modifier = Modifier.fillMaxWidth()) {
                Text("Broker Directory")
            }
            OutlinedButton(onClick = onOpenAgenciesDirectory, modifier = Modifier.fillMaxWidth()) {
                Text("Brokerage Agencies Directory")
            }
            OutlinedButton(
                onClick = onOpenAdminPortal,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("guest_admin_portal_btn")
            ) {
                Text("Admin Portal")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onOpenInfoPage("about") }) { Text("About Us") }
                TextButton(onClick = { onOpenInfoPage("how_it_works") }) { Text("How It Works") }
                TextButton(onClick = { onOpenInfoPage("privacy") }) { Text("Privacy Policy") }
                TextButton(onClick = { onOpenInfoPage("terms") }) { Text("Terms") }
            }
        }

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

        if (BuildEnvironmentBridge.isDebugFixtureBuild && showInternalDebugMenu) {
            DebugSandboxControlsCard(
                dataEnvironment = dataEnvironment,
                onSwitchEnvironment = onSwitchEnvironment,
                onReloadTestFixtures = onReloadTestFixtures,
                onPurgeTestFixtures = onPurgeTestFixtures
            )
        }
    }
}
