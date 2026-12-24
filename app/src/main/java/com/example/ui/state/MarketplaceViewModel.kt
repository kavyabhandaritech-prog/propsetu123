package com.example.ui.state

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.SessionPreferences
import com.example.data.model.AccessControlPolicy
import com.example.data.model.AdminAccessState
import com.example.data.model.AdminImportEngine
import com.example.data.model.AdminImportReviewRow
import com.example.data.model.AdminImportRowFailure
import com.example.data.model.AdminImportSummary
import com.example.data.model.AdminImportedRequirementRow
import com.example.data.model.AgencyEntity
import com.example.data.model.AuditLogEntity
import com.example.data.model.AuthorizationStatus
import com.example.data.model.BhkType
import com.example.data.model.BrokerCollaborationEntity
import com.example.data.model.CandidateReviewStatus
import com.example.data.model.CollaborationStatus
import com.example.data.model.CsvColumnMapping
import com.example.data.model.DuplicateResolutionAction
import com.example.data.model.EnquiryEntity
import com.example.data.model.EnquiryStage
import com.example.data.model.ExploreViewMode
import com.example.data.model.FlatmateCompatibilityResult
import com.example.data.model.FlatmateIntent
import com.example.data.model.FlatmateListingEntity
import com.example.data.model.FurnishingStatus
import com.example.data.model.HistoricalDataStatus
import com.example.data.model.ImportBatchEntity
import com.example.data.model.ImportMessageClass
import com.example.data.model.ImportParserAndValidator
import com.example.data.model.ImportRecordStatus
import com.example.data.model.ImportSourceType
import com.example.data.model.IndiaFormatting
import com.example.data.model.IndiaGeoData
import com.example.data.model.LeaseRecordEntity
import com.example.data.model.ListingDraftData
import com.example.data.model.ListingPrivateEntity
import com.example.data.model.ListingStatus
import com.example.data.model.MatchingEngine
import com.example.data.model.NotificationEntity
import com.example.data.model.OccupancyType
import com.example.data.model.ParsedCsvDocument
import com.example.data.model.ParsedImportInput
import com.example.data.model.PropertyCategory
import com.example.data.model.PropertyEntity
import com.example.data.model.PropertyImportRecordEntity
import com.example.data.model.PropertyIntelligenceEngine
import com.example.data.model.PropertyMatchResult
import com.example.data.model.PropertyMediaEntity
import com.example.data.model.PropertyPassportEventEntity
import com.example.data.model.PropertySort
import com.example.data.model.PublishingPermissionStatus
import com.example.data.model.ReportEntity
import com.example.data.model.ReportStatus
import com.example.data.model.RoomSharingType
import com.example.data.model.SavedSearchEntity
import com.example.data.model.SiteVisitEntity
import com.example.data.model.SiteVisitStatus
import com.example.data.model.TenantRequirementEntity
import com.example.data.model.UserCapability
import com.example.data.model.UserProfileEntity
import com.example.data.model.UserRole
import com.example.data.model.VerificationRecordEntity
import com.example.data.model.VerificationStatus
import com.example.data.model.WorkspaceMode
import com.example.data.model.CleanupExecutionResult
import com.example.data.model.PublishConflict
import com.example.data.model.SharedDuplicateChecker
import com.example.data.model.WhatsAppCandidateClass
import com.example.data.model.WhatsAppCandidateCsvEngine
import com.example.data.model.WhatsAppCsvPreviewResult
import com.example.data.model.WhatsAppImportCandidateEntity
import com.example.data.remote.AdminWhatsAppSourceMessage
import com.example.data.remote.AiUiState
import com.example.data.remote.BrokerAssistantReply
import com.example.data.remote.ExtractedLeaseTerms
import com.example.data.remote.ExtractedListingDraft
import com.example.data.remote.FirestoreSyncRepository
import com.example.data.remote.FollowUpSuggestionResult
import com.example.data.remote.InterpretedRequirement
import com.example.data.remote.OperationType
import com.example.data.remote.VyaparAiRepository
import com.example.data.remote.handleFirestoreError
import com.example.data.repository.MarketplaceRepository
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

enum class MarketplaceVertical(val label: String) {
    RESIDENTIAL("Residential Homes"),
    COMMERCIAL("Commercial Spaces"),
    ALL("All Properties")
}

data class PropertySearchFilter(
    val vertical: MarketplaceVertical = MarketplaceVertical.RESIDENTIAL,
    val query: String = "",
    val state: String = "",
    val city: String = "",
    val locality: String = "",
    val category: PropertyCategory? = null,
    val selectedBhk: BhkType? = null,
    val minRentInr: Long? = null,
    val maxRentInr: Long? = null,
    val maxDepositInr: Long? = null,
    val minAreaSqFt: Int? = null,
    val maxAreaSqFt: Int? = null,
    val furnishing: FurnishingStatus? = null,
    val selectedOccupancy: OccupancyType? = null,
    val selectedRoomSharing: RoomSharingType? = null,
    val zeroBrokerageOnly: Boolean = false,
    val acRequired: Boolean = false,
    val kitchenRequired: Boolean = false,
    val floorContains: String = "",
    val minParking: Int? = null,
    val immediatePossessionOnly: Boolean = false,
    val verifiedBrokerOnly: Boolean = false,
    val availableOnly: Boolean = true,
    val sort: PropertySort = PropertySort.NEWEST,
    val viewMode: ExploreViewMode = ExploreViewMode.GRID
)

data class FlatmateFilter(
    val query: String = "",
    val intent: FlatmateIntent? = null,
    val city: String = "",
    val locality: String = "",
    val maxBudgetInr: Long? = null,
    val roomType: RoomSharingType? = null,
    val occupancyType: OccupancyType? = null,
    val bhk: BhkType? = null,
    val moveInDate: String = "",
    val lifestyleKeywords: String = ""
)

data class PublicFeedState<T>(
    val items: List<T> = emptyList(),
    val lastSnapshot: DocumentSnapshot? = null,
    val isLoadingInitial: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val errorMessage: String? = null,
    val lastLoadedEpochMs: Long = 0L
)

private const val PUBLIC_FEED_TTL_MS = 5 * 60 * 1000L

object GuestRedaction {
    fun sanitizeProperty(property: PropertyEntity): PropertyEntity = property.copy(
        ownerUserId = "",
        brokerName = if (property.isVerifiedBroker) "Verified Host" else "PropSetu Host",
        brokerPhoneMasked = "Sign in to contact",
        address = "${property.locality}, ${property.city}",
        pinCode = "",
        sourceGroup = "",
        originalMessageDate = "",
        lastAvailabilityConfirmationNote = ""
    )

    fun sanitizeFlatmate(listing: FlatmateListingEntity): FlatmateListingEntity = listing.copy(
        posterUserId = "",
        posterName = listing.posterRoleLabel.ifBlank { "Member" },
        contactMasked = "Sign in to connect",
        hideContactUntilConnected = true
    )
}

data class ImportProgressState(
    val isProcessing: Boolean = false,
    val processed: Int = 0,
    val total: Int = 0,
    val statusLabel: String = "",
    val errorMessage: String? = null,
    val activeBatchId: String? = null
)

data class BrokerAssistantMessage(
    val id: String = UUID.randomUUID().toString().take(8),
    val isFromUser: Boolean,
    val text: String,
    val highlights: List<String> = emptyList(),
    val referencedPropertyIds: List<String> = emptyList(),
    val referencedEnquiryIds: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

enum class PublishConflictResolution {
    UPDATE_EXISTING,
    KEEP_BOTH,
    CANCEL
}

data class PendingPublishConflict(
    val conflict: PublishConflict,
    val title: String,
    val category: PropertyCategory,
    val bhkType: BhkType,
    val city: String,
    val locality: String,
    val pinCode: String,
    val monthlyRentInr: Long,
    val securityDepositInr: Long,
    val carpetAreaSqFt: Int,
    val furnishingStatus: FurnishingStatus,
    val availabilityDate: String,
    val brokerageTerms: String,
    val authorizationStatus: AuthorizationStatus,
    val availabilityConfirmed: Boolean,
    val detailsConfirmed: Boolean,
    val permissionConfirmed: Boolean,
    val onSuccess: (String) -> Unit = {}
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class MarketplaceViewModel(
    private val repository: MarketplaceRepository,
    private val sessionPrefs: SessionPreferences,
    private val firestoreSync: FirestoreSyncRepository? = null,
    private val aiRepository: VyaparAiRepository = VyaparAiRepository(),
    private val authUid: String = "",
    private val authDisplayName: String = "",
    private val authEmail: String = "",
    val dataEnvironment: com.example.config.AppDataEnvironment = com.example.config.AppDataEnvironment.LIVE_FIREBASE,
    val firestoreDatabaseId: String = ""
) : ViewModel() {

    private var aiDescriptionJob: Job? = null
    private var aiRequirementJob: Job? = null
    private var aiFollowUpJob: Job? = null
    private var aiImportJob: Job? = null
    private var aiLeaseJob: Job? = null
    private var aiAssistantJob: Job? = null
    private var cloudDraftJob: Job? = null
    private var aiBatchJob: Job? = null
    private var aiBatchAutoResumeJob: Job? = null
    private var adminCheckJob: Job? = null
    private var adminListenerJob: Job? = null
    @Volatile private var aiBatchPauseRequested: Boolean = false
    private var cachedAiCheckpoint: com.example.data.model.AiBatchCheckpoint? = null
    private val _cloudWhatsAppLoaded = MutableStateFlow(false)
    private val _adminAccessState = MutableStateFlow<AdminAccessState>(
        when {
            authUid.isBlank() -> AdminAccessState.NotAdmin("")
            firestoreSync == null -> AdminAccessState.DetachedOffline(
                reason = "Cloud connection is paused (${dataEnvironment.label}). Switch to Live Firebase to verify /admins/$authUid."
            )
            else -> AdminAccessState.Checking
        }
    )
    val adminAccessState: StateFlow<AdminAccessState> = _adminAccessState.asStateFlow()

    val isVerifiedAdmin: StateFlow<Boolean> = adminAccessState
        .map { it.isVerified }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _isImportInProgress = MutableStateFlow(false)
    val isImportInProgress: StateFlow<Boolean> = _isImportInProgress.asStateFlow()

    private val publishInFlightIds = mutableSetOf<String>()

    private val _publishConflict = MutableStateFlow<PendingPublishConflict?>(null)
    val publishConflict: StateFlow<PendingPublishConflict?> = _publishConflict.asStateFlow()

    private val _isCleanupRunning = MutableStateFlow(false)
    val isCleanupRunning: StateFlow<Boolean> = _isCleanupRunning.asStateFlow()

    private val _cleanupResult = MutableStateFlow<CleanupExecutionResult?>(null)
    val cleanupResult: StateFlow<CleanupExecutionResult?> = _cleanupResult.asStateFlow()

    private fun <T> Flow<T>.safeCloudStream(
        fallbackValue: T,
        op: OperationType,
        path: String
    ): Flow<T> = catch { e ->
        val fsEx = generateSequence(e) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (e is CancellationException && fsEx == null) {
            throw e
        }
        handleFirestoreError(fsEx ?: e, op, path)
        emit(fallbackValue)
    }

    init {
        if (authUid.isNotBlank()) {
            viewModelScope.launch {
                val existingLocal = repository.observeUser(authUid).first()
                if (existingLocal == null) {
                    val starter = UserProfileEntity(
                        id = authUid,
                        fullName = authDisplayName.ifBlank { "PropSetu Member" },
                        email = authEmail,
                        phone = "",
                        role = UserRole.TENANT,
                        city = "",
                        state = "",
                        verificationStatus = VerificationStatus.PENDING
                    )
                    repository.registerOrUpdateUser(starter)
                }
                sessionPrefs.setActiveUserId(authUid)

                firestoreSync?.observeUserProfile(authUid)
                    ?.safeCloudStream(null, OperationType.GET, "users/$authUid")
                    ?.collect { remoteProfile ->
                        if (remoteProfile != null) {
                            repository.registerOrUpdateUser(remoteProfile.toLocalEntity())
                            sessionPrefs.setPreferredLanguage(remoteProfile.preferredLanguage)
                            sessionPrefs.setOnboardingCompleted(authUid, remoteProfile.onboardingCompleted)
                        }
                    }
            }
            checkAdminAccess(forceTokenRefresh = false)
        } else {
            viewModelScope.launch {
                val savedCity = sessionPrefs.preferredCity.first()
                val savedLocality = sessionPrefs.preferredLocality.first()
                if (savedCity.isNotBlank() || savedLocality.isNotBlank()) {
                    _searchFilter.update { it.copy(city = savedCity, locality = savedLocality) }
                    _flatmateFilter.update { it.copy(city = savedCity, locality = savedLocality) }
                }
                loadPublicPropertiesPage(reset = true, city = savedCity)
                loadPublicFlatmatesPage(reset = true, city = savedCity)
            }
        }
        viewModelScope.launch {
            val rawCheckpoint = sessionPrefs.aiBatchCheckpointRaw.first()
            val restored = com.example.data.model.AiBatchCheckpoint.decode(rawCheckpoint)
            if (restored != null && restored.hasPendingWork) {
                cachedAiCheckpoint = restored
                val nowMs = System.currentTimeMillis()
                val waitSec = if (restored.retryAfterEpochMs > nowMs) {
                    ((restored.retryAfterEpochMs - nowMs + 999L) / 1000L).toInt()
                } else 0
                _aiBatchState.value = com.example.data.model.AiBatchProcessingSummary(
                    isRunning = false,
                    isPaused = true,
                    pauseKind = restored.pauseKind,
                    processed = restored.completedInRun,
                    total = restored.totalInRun,
                    remainingCount = restored.remainingCount,
                    skippedAlreadyEnriched = restored.skippedAlreadyEnriched,
                    backoffAttempt = restored.backoffAttempt,
                    retryAfterEpochMs = restored.retryAfterEpochMs,
                    retryAvailableInSec = waitSec,
                    autoResumeEnabled = restored.autoResumeEnabled,
                    currentBatchNumber = restored.currentBatchNumber,
                    totalBatchesEstimated = restored.totalBatchesEstimated,
                    lastProcessedRowNumber = restored.lastProcessedRowNumber,
                    nextResumeRowNumber = restored.nextResumeRowNumber,
                    hasCheckpoint = true,
                    checkpointSavedAtMs = restored.savedAtEpochMs,
                    statusMessage = "Restored saved checkpoint at Row #${restored.nextResumeRowNumber} (${restored.remainingCount} remaining).",
                    lastError = restored.lastError.ifBlank { null }
                )
                if (restored.autoResumeEnabled &&
                    (restored.pauseKind == com.example.data.model.AiBatchPauseKind.RATE_LIMITED ||
                        restored.pauseKind == com.example.data.model.AiBatchPauseKind.QUOTA_EXHAUSTED) &&
                    restored.retryAfterEpochMs > 0L
                ) {
                    scheduleAiBatchCountdownAndAutoResume(restored)
                }
            }
        }
    }

    val signedInAuthUid: String get() = authUid
    val signedInAuthEmail: String get() = authEmail
    val isSignedIn: Boolean get() = authUid.isNotBlank()

    val welcomeCompleted: StateFlow<Boolean> = sessionPrefs.welcomeCompleted
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val preferredCity: StateFlow<String> = sessionPrefs.preferredCity
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val preferredLocality: StateFlow<String> = sessionPrefs.preferredLocality
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val preferredDiscoveryMode: StateFlow<String> = sessionPrefs.preferredDiscoveryMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "HOME")

    private val _publicPropertiesFeed = MutableStateFlow(PublicFeedState<PropertyEntity>())
    val publicPropertiesFeed: StateFlow<PublicFeedState<PropertyEntity>> = _publicPropertiesFeed.asStateFlow()

    private val _publicFlatmatesFeed = MutableStateFlow(PublicFeedState<FlatmateListingEntity>())
    val publicFlatmatesFeed: StateFlow<PublicFeedState<FlatmateListingEntity>> = _publicFlatmatesFeed.asStateFlow()

    /**
     * Re-checks /admins/{uid} against the Firestore server after ensuring Firebase Auth
     * has the user and a valid ID token, then attaches the real-time listener.
     */
    fun checkAdminAccess(forceTokenRefresh: Boolean = true) {
        if (authUid.isBlank()) {
            adminCheckJob?.cancel()
            adminListenerJob?.cancel()
            _adminAccessState.value = AdminAccessState.NotAdmin("")
            return
        }
        val sync = firestoreSync
        if (sync == null) {
            adminCheckJob?.cancel()
            adminListenerJob?.cancel()
            _adminAccessState.value = AdminAccessState.DetachedOffline(
                reason = "Cloud connection is paused (${dataEnvironment.label}). Switch to Live Firebase to verify /admins/$authUid."
            )
            return
        }
        adminCheckJob?.cancel()
        adminListenerJob?.cancel()
        _adminAccessState.value = AdminAccessState.Checking
        adminCheckJob = viewModelScope.launch {
            val serverResult = sync.checkAdminAccessFromServer(
                uid = authUid,
                forceTokenRefresh = forceTokenRefresh
            )
            _adminAccessState.value = serverResult
            adminListenerJob = viewModelScope.launch {
                sync.observeAdminAccessState(authUid)
                    .catch { e ->
                        if (e is CancellationException) throw e
                        val fsEx = generateSequence(e) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        val code = fsEx?.code?.name ?: e::class.simpleName ?: "ERROR"
                        val detail = "${code}: ${fsEx?.message ?: e.localizedMessage ?: "Unable to verify /admins/$authUid."}"
                        emit(
                            if (fsEx?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                                AdminAccessState.PermissionDenied(uid = authUid, message = detail)
                            } else {
                                AdminAccessState.Error(uid = authUid, code = code, message = detail)
                            }
                        )
                    }
                    .collect { state ->
                        _adminAccessState.value = state
                    }
            }
        }
    }

    val isSuperAdmin: StateFlow<Boolean> = (
        if (firestoreSync != null && authUid.isNotBlank()) {
            firestoreSync.observeIsSuperAdmin(authUid)
                .catch { emit(false) }
        } else {
            flowOf(false)
        }
        ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val activeUserId: StateFlow<String> = sessionPrefs.activeUserId.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), authUid
    )

    val showSqMeters: StateFlow<Boolean> = sessionPrefs.showSqMeters.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), false
    )

    val preferredLanguage: StateFlow<String> = sessionPrefs.preferredLanguage.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), "en"
    )

    val onboardingCompleted: StateFlow<Boolean> = if (authUid.isNotBlank()) {
        sessionPrefs.observeOnboardingCompleted(authUid)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
    } else {
        MutableStateFlow(true)
    }

    val savedDraft: StateFlow<ListingDraftData?> = combine(
        sessionPrefs.listingDraftJson,
        if (firestoreSync != null && authUid.isNotBlank()) {
            firestoreSync.observeLatestListingDraft(authUid)
                .safeCloudStream(null, OperationType.LIST, "users/$authUid/listing_drafts")
        } else {
            flowOf(null)
        }
    ) { localJson, cloudDraft ->
        val local = ListingDraftData.fromJson(localJson)
        val cloud = cloudDraft?.payloadJson?.let { ListingDraftData.fromJson(it) }
        when {
            local != null && cloud != null -> if (local.savedAtMillis >= cloud.savedAtMillis) local else cloud
            else -> local ?: cloud
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allUsers: StateFlow<List<UserProfileEntity>> = repository.allUsers.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val activeUser: StateFlow<UserProfileEntity?> = activeUserId
        .flatMapLatest { uid ->
            if (authUid.isBlank()) flowOf(null) else repository.observeUser(uid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val storedActiveWorkspace: Flow<String> = if (authUid.isNotBlank()) {
        sessionPrefs.observeActiveWorkspace(authUid)
    } else {
        flowOf("")
    }

    val allowedWorkspaces: StateFlow<List<WorkspaceMode>> = combine(
        activeUser,
        isVerifiedAdmin
    ) { user, verifiedAdmin ->
        AccessControlPolicy.allowedWorkspaces(user, verifiedAdmin)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeWorkspace: StateFlow<WorkspaceMode> = combine(
        activeUser,
        isVerifiedAdmin,
        storedActiveWorkspace
    ) { user, verifiedAdmin, stored ->
        AccessControlPolicy.resolveWorkspace(
            user = user,
            isVerifiedAdmin = verifiedAdmin,
            requestedWorkspaceRaw = stored.ifBlank { user?.activeWorkspace }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WorkspaceMode.TENANT)

    val allAgencies: StateFlow<List<AgencyEntity>> = repository.allAgencies.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    private val cloudActiveProperties: Flow<List<PropertyEntity>> =
        if (firestoreSync != null && authUid.isNotBlank()) {
            firestoreSync.observeActiveProperties(80L)
                .safeCloudStream(emptyList(), OperationType.LIST, "properties")
        } else {
            flowOf(emptyList())
        }

    private val cloudMyProperties: Flow<List<PropertyEntity>> =
        if (firestoreSync != null && authUid.isNotBlank()) {
            firestoreSync.observeMyProperties(authUid)
                .safeCloudStream(emptyList(), OperationType.LIST, "properties")
        } else {
            flowOf(emptyList())
        }

    private val cloudAdminProperties: Flow<List<PropertyEntity>> =
        isVerifiedAdmin.flatMapLatest { verified ->
            if (verified && firestoreSync != null && authUid.isNotBlank()) {
                firestoreSync.observeAllAdminProperties(300L)
                    .safeCloudStream(emptyList(), OperationType.LIST, "properties")
            } else {
                flowOf(emptyList())
            }
        }

    private val cloudListingPrivate: Flow<List<ListingPrivateEntity>> =
        isVerifiedAdmin.flatMapLatest { verified ->
            if (verified && firestoreSync != null && authUid.isNotBlank()) {
                firestoreSync.observeAllListingPrivate()
                    .safeCloudStream(emptyList(), OperationType.LIST, "listingPrivate")
            } else {
                flowOf(emptyList())
            }
        }

    /**
     * Strictly Admin-only private map (ownerName, ownerPhone, sourceMessage, notes).
     * Always empty for non-admin sessions.
     */
    val listingPrivateMap: StateFlow<Map<String, ListingPrivateEntity>> = combine(
        isVerifiedAdmin,
        repository.allListingPrivate,
        cloudListingPrivate
    ) { verified, local, cloud ->
        if (!verified) {
            emptyMap()
        } else {
            (cloud + local)
                .distinctBy { it.listingId }
                .associateBy { it.listingId }
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val allProperties: StateFlow<List<PropertyEntity>> = combine(
        repository.allProperties,
        cloudActiveProperties,
        cloudMyProperties,
        cloudAdminProperties,
        _publicPropertiesFeed,
        isVerifiedAdmin
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val local = arr[0] as List<PropertyEntity>
        @Suppress("UNCHECKED_CAST")
        val cloudActive = arr[1] as List<PropertyEntity>
        @Suppress("UNCHECKED_CAST")
        val cloudMine = arr[2] as List<PropertyEntity>
        @Suppress("UNCHECKED_CAST")
        val cloudAdmin = arr[3] as List<PropertyEntity>
        @Suppress("UNCHECKED_CAST")
        val publicFeed = arr[4] as PublicFeedState<PropertyEntity>
        val verifiedAdmin = arr[5] as Boolean

        if (authUid.isBlank()) {
            (publicFeed.items + local)
                .filter {
                    it.listingStatus == ListingStatus.ACTIVE &&
                        it.historicalStatus != HistoricalDataStatus.HISTORICAL
                }
                .distinctBy { it.id }
                .map { GuestRedaction.sanitizeProperty(it) }
                .sortedByDescending { it.updatedAt }
        } else if (verifiedAdmin) {
            (cloudAdmin + cloudActive + cloudMine + local)
                .distinctBy { it.id }
                .sortedByDescending { it.updatedAt }
        } else {
            (cloudMine + cloudActive + publicFeed.items + local)
                .distinctBy { it.id }
                .sortedByDescending { it.updatedAt }
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val cloudActiveFlatmates: Flow<List<FlatmateListingEntity>> =
        if (firestoreSync != null && authUid.isNotBlank()) {
            firestoreSync.observeActiveFlatmates(80L)
                .safeCloudStream(emptyList(), OperationType.LIST, "flatmate_listings")
        } else {
            flowOf(emptyList())
        }

    private val cloudMyFlatmates: Flow<List<FlatmateListingEntity>> =
        if (firestoreSync != null && authUid.isNotBlank()) {
            firestoreSync.observeMyFlatmates(authUid)
                .safeCloudStream(emptyList(), OperationType.LIST, "flatmate_listings")
        } else {
            flowOf(emptyList())
        }

    val allFlatmates: StateFlow<List<FlatmateListingEntity>> = combine(
        repository.allFlatmates,
        cloudActiveFlatmates,
        cloudMyFlatmates,
        _publicFlatmatesFeed
    ) { local, cloudActive, cloudMine, publicFeed ->
        if (authUid.isBlank()) {
            (publicFeed.items + local)
                .filter {
                    it.status == ListingStatus.ACTIVE &&
                        it.historicalStatus != HistoricalDataStatus.HISTORICAL
                }
                .distinctBy { it.id }
                .map { GuestRedaction.sanitizeFlatmate(it) }
                .sortedByDescending { it.updatedAt }
        } else {
            (cloudMine + cloudActive + local).distinctBy { it.id }
                .sortedByDescending { it.updatedAt }
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAuditLogs: StateFlow<List<AuditLogEntity>> = repository.allAuditLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allVerificationRecords: StateFlow<List<VerificationRecordEntity>> = repository.allVerificationRecords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPropertyMedia: StateFlow<List<PropertyMediaEntity>> = repository.allPropertyMedia
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val cloudRequirements: Flow<List<TenantRequirementEntity>> =
        if (firestoreSync != null && authUid.isNotBlank()) {
            firestoreSync.observeUserRequirements(authUid)
                .safeCloudStream(emptyList(), OperationType.LIST, "users/$authUid/requirements")
        } else {
            flowOf(emptyList())
        }

    val allRequirements: StateFlow<List<TenantRequirementEntity>> = combine(
        repository.allRequirements,
        cloudRequirements
    ) { local, cloud ->
        (cloud + local).distinctBy { it.id }.sortedByDescending { it.createdAt }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val cloudEnquiries: Flow<List<EnquiryEntity>> =
        if (firestoreSync != null && authUid.isNotBlank()) {
            firestoreSync.observeUserEnquiries(authUid)
                .safeCloudStream(emptyList(), OperationType.LIST, "users/$authUid/enquiries")
        } else {
            flowOf(emptyList())
        }

    val allEnquiries: StateFlow<List<EnquiryEntity>> = combine(
        repository.allEnquiries,
        cloudEnquiries
    ) { local, cloud ->
        (cloud + local).distinctBy { it.id }.sortedByDescending { it.updatedAt }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val cloudSiteVisits: Flow<List<SiteVisitEntity>> =
        if (firestoreSync != null && authUid.isNotBlank()) {
            firestoreSync.observeUserSiteVisits(authUid)
                .safeCloudStream(emptyList(), OperationType.LIST, "users/$authUid/site_visits")
        } else {
            flowOf(emptyList())
        }

    val allSiteVisits: StateFlow<List<SiteVisitEntity>> = combine(
        repository.allSiteVisits,
        cloudSiteVisits
    ) { local, cloud ->
        (cloud + local).distinctBy { it.id }.sortedByDescending { it.createdAt }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val cloudCollaborations: Flow<List<BrokerCollaborationEntity>> =
        if (firestoreSync != null && authUid.isNotBlank()) {
            firestoreSync.observeMyCollaborations(authUid)
                .safeCloudStream(emptyList(), OperationType.LIST, "collaborations")
        } else {
            flowOf(emptyList())
        }

    val allCollaborations: StateFlow<List<BrokerCollaborationEntity>> = combine(
        repository.allCollaborations,
        cloudCollaborations
    ) { local, cloud ->
        (cloud + local).distinctBy { it.id }.sortedByDescending { it.updatedAt }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allReports: StateFlow<List<ReportEntity>> = repository.allReports.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    private val cloudImportBatches: Flow<List<ImportBatchEntity>> =
        if (firestoreSync != null && authUid.isNotBlank()) {
            firestoreSync.observeUserImportBatches(authUid)
                .safeCloudStream(emptyList(), OperationType.LIST, "users/$authUid/import_batches")
        } else {
            flowOf(emptyList())
        }

    val allImportBatches: StateFlow<List<ImportBatchEntity>> = combine(
        repository.allImportBatches,
        cloudImportBatches
    ) { local, cloud ->
        (cloud + local).distinctBy { it.id }.sortedByDescending { it.updatedAt }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val cloudImportRecords: Flow<List<PropertyImportRecordEntity>> =
        if (firestoreSync != null && authUid.isNotBlank()) {
            firestoreSync.observeUserImportRecords(authUid)
                .safeCloudStream(emptyList(), OperationType.LIST, "users/$authUid/property_import_records")
        } else {
            flowOf(emptyList())
        }

    val allImportRecords: StateFlow<List<PropertyImportRecordEntity>> = combine(
        repository.allImportRecords,
        cloudImportRecords
    ) { local, cloud ->
        (cloud + local).distinctBy { it.id }.sortedByDescending { it.updatedAt }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPassportEvents: StateFlow<List<PropertyPassportEventEntity>> =
        repository.allPassportEvents.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedPassportPropertyId = MutableStateFlow("")

    val selectedPropertyPassportEvents: StateFlow<List<PropertyPassportEventEntity>> = combine(
        _selectedPassportPropertyId.flatMapLatest { propId ->
            if (propId.isNotBlank() && firestoreSync != null && authUid.isNotBlank()) {
                firestoreSync.observePropertyPassportEvents(propId)
                    .safeCloudStream(emptyList(), OperationType.LIST, "properties/$propId/passport_events")
            } else {
                flowOf(emptyList())
            }
        },
        allPassportEvents,
        _selectedPassportPropertyId
    ) { cloud, local, propId ->
        if (propId.isBlank()) {
            emptyList()
        } else {
            (cloud + local.filter { it.propertyId == propId })
                .distinctBy { it.id }
                .sortedByDescending { it.createdAt }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val cloudLeaseRecords: Flow<List<LeaseRecordEntity>> =
        if (firestoreSync != null && authUid.isNotBlank()) {
            firestoreSync.observeUserLeaseRecords(authUid)
                .safeCloudStream(emptyList(), OperationType.LIST, "users/$authUid/lease_records")
        } else {
            flowOf(emptyList())
        }

    val allLeaseRecords: StateFlow<List<LeaseRecordEntity>> = combine(
        repository.allLeaseRecords,
        cloudLeaseRecords
    ) { local, cloud ->
        (cloud + local).distinctBy { it.id }.sortedByDescending { it.updatedAt }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _importProgress = MutableStateFlow(ImportProgressState())
    val importProgress: StateFlow<ImportProgressState> = _importProgress.asStateFlow()

    private val _whatsAppCsvPreview = MutableStateFlow<WhatsAppCsvPreviewResult?>(null)
    val whatsAppCsvPreview: StateFlow<WhatsAppCsvPreviewResult?> = _whatsAppCsvPreview.asStateFlow()

    private val _whatsAppCsvProgress = MutableStateFlow(ImportProgressState())
    val whatsAppCsvProgress: StateFlow<ImportProgressState> = _whatsAppCsvProgress.asStateFlow()

    private val _aiBatchState = MutableStateFlow(com.example.data.model.AiBatchProcessingSummary())
    val aiBatchState: StateFlow<com.example.data.model.AiBatchProcessingSummary> = _aiBatchState.asStateFlow()

    private val _autoPipelineReport = MutableStateFlow(com.example.data.model.AutomaticPipelineReport())
    val autoPipelineReport: StateFlow<com.example.data.model.AutomaticPipelineReport> = _autoPipelineReport.asStateFlow()

    private val _multiGroupBatchReport = MutableStateFlow<com.example.data.model.MultiGroupBatchReport?>(null)
    val multiGroupBatchReport: StateFlow<com.example.data.model.MultiGroupBatchReport?> = _multiGroupBatchReport.asStateFlow()

    private var pendingAcceptedFileHashes: Set<String> = emptySet()

    private val cloudWhatsAppCandidates: Flow<List<WhatsAppImportCandidateEntity>> =
        isVerifiedAdmin.flatMapLatest { verified ->
            if (verified && firestoreSync != null && authUid.isNotBlank()) {
                firestoreSync.observeWhatsAppCandidates()
                    .combine(flowOf(Unit)) { list, _ ->
                        _cloudWhatsAppLoaded.value = true
                        list
                    }
                    .safeCloudStream(emptyList(), OperationType.LIST, "whatsapp_import_candidates")
            } else {
                _cloudWhatsAppLoaded.value = false
                flowOf(emptyList())
            }
        }

    val allWhatsAppCandidates: StateFlow<List<WhatsAppImportCandidateEntity>> = combine(
        repository.allWhatsAppCandidates,
        cloudWhatsAppCandidates,
        _cloudWhatsAppLoaded
    ) { local, cloud, cloudLoaded ->
        // Once the authoritative Firestore admin snapshot arrives, trust it so deleted cloud rows
        // never linger as stale Room ghosts and inflate Admin Dashboard counts.
        val source = if (cloudLoaded && firestoreSync != null && authUid.isNotBlank()) {
            cloud
        } else {
            (cloud + local).distinctBy { it.id }
        }
        source.sortedWith(
            compareByDescending<WhatsAppImportCandidateEntity> { it.createdAt }
                .thenBy { it.sourceRowNumber }
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val cloudSavedIds: Flow<List<String>> =
        if (firestoreSync != null && authUid.isNotBlank()) {
            firestoreSync.observeSavedPropertyIds(authUid)
                .safeCloudStream(emptyList(), OperationType.LIST, "users/$authUid/saved_properties")
        } else {
            flowOf(emptyList())
        }

    val savedPropertyIds: StateFlow<List<String>> = combine(
        activeUserId.flatMapLatest { uid -> repository.observeSavedPropertyIds(uid) },
        cloudSavedIds
    ) { local, cloud ->
        (cloud + local).distinct()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedSearches: StateFlow<List<SavedSearchEntity>> = activeUserId
        .flatMapLatest { uid -> repository.observeSavedSearches(uid) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyViewedIds: StateFlow<List<String>> = activeUserId
        .flatMapLatest { uid -> repository.observeRecentlyViewedIds(uid) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notifications: StateFlow<List<NotificationEntity>> = activeUserId
        .flatMapLatest { uid -> repository.observeNotifications(uid) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchFilter = MutableStateFlow(PropertySearchFilter())
    val searchFilter: StateFlow<PropertySearchFilter> = _searchFilter.asStateFlow()

    private val _flatmateFilter = MutableStateFlow(FlatmateFilter())
    val flatmateFilter: StateFlow<FlatmateFilter> = _flatmateFilter.asStateFlow()

    private val _comparePropertyIds = MutableStateFlow<List<String>>(emptyList())
    val comparePropertyIds: StateFlow<List<String>> = _comparePropertyIds.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _duplicateTemplate = MutableStateFlow<PropertyEntity?>(null)
    val duplicateTemplate: StateFlow<PropertyEntity?> = _duplicateTemplate.asStateFlow()

    private val _aiDescriptionState = MutableStateFlow<AiUiState<String>>(AiUiState.Idle)
    val aiDescriptionState: StateFlow<AiUiState<String>> = _aiDescriptionState.asStateFlow()

    private val _aiRequirementState = MutableStateFlow<AiUiState<InterpretedRequirement>>(AiUiState.Idle)
    val aiRequirementState: StateFlow<AiUiState<InterpretedRequirement>> = _aiRequirementState.asStateFlow()

    private val _aiFollowUpState = MutableStateFlow<AiUiState<FollowUpSuggestionResult>>(AiUiState.Idle)
    val aiFollowUpState: StateFlow<AiUiState<FollowUpSuggestionResult>> = _aiFollowUpState.asStateFlow()

    private val _aiFlatmateExplainState = MutableStateFlow<AiUiState<String>>(AiUiState.Idle)
    val aiFlatmateExplainState: StateFlow<AiUiState<String>> = _aiFlatmateExplainState.asStateFlow()

    private val _leaseExtractionState = MutableStateFlow<AiUiState<ExtractedLeaseTerms>>(AiUiState.Idle)
    val leaseExtractionState: StateFlow<AiUiState<ExtractedLeaseTerms>> = _leaseExtractionState.asStateFlow()

    private val _brokerAssistantMessages = MutableStateFlow<List<BrokerAssistantMessage>>(emptyList())
    val brokerAssistantMessages: StateFlow<List<BrokerAssistantMessage>> = _brokerAssistantMessages.asStateFlow()

    private val _brokerAssistantLoading = MutableStateFlow(false)
    val brokerAssistantLoading: StateFlow<Boolean> = _brokerAssistantLoading.asStateFlow()

    private val _brokerAssistantError = MutableStateFlow<String?>(null)
    val brokerAssistantError: StateFlow<String?> = _brokerAssistantError.asStateFlow()

    private val debouncedSearchQuery: Flow<String> = _searchFilter
        .map { it.query }
        .distinctUntilChanged()
        .debounce(250L)

    private val structuralSearchFilter: Flow<PropertySearchFilter> = _searchFilter
        .map { it.copy(query = "") }
        .distinctUntilChanged()

    val filteredProperties: StateFlow<List<PropertyEntity>> = combine(
        allProperties,
        structuralSearchFilter,
        debouncedSearchQuery
    ) { properties, baseFilter, debouncedQuery ->
        val filter = baseFilter.copy(query = debouncedQuery)
        val filtered = properties.filter { p ->
            // CRITICAL: Historical listings are strictly excluded from active public discovery
            val notHistorical = p.historicalStatus != HistoricalDataStatus.HISTORICAL
            val statusOk = if (filter.availableOnly) {
                p.listingStatus == ListingStatus.ACTIVE && notHistorical
            } else {
                p.listingStatus != ListingStatus.ARCHIVED && p.listingStatus != ListingStatus.DRAFT && notHistorical
            }
            val verticalOk = when (filter.vertical) {
                MarketplaceVertical.RESIDENTIAL -> p.category.isResidential
                MarketplaceVertical.COMMERCIAL -> p.category.isCommercial
                MarketplaceVertical.ALL -> true
            }
            val queryOk = matchesPropertyQuery(p, filter.query)
            val stateOk = filter.state.isBlank() || p.state.equals(filter.state, ignoreCase = true)
            val cityOk = filter.city.isBlank() || p.city.equals(filter.city, ignoreCase = true)
            val localityOk = filter.locality.isBlank() || p.locality.contains(filter.locality.trim(), ignoreCase = true)
            val categoryOk = filter.category == null || p.category == filter.category
            val bhkOk = filter.selectedBhk == null || p.bhkType == filter.selectedBhk
            val minRentOk = filter.minRentInr == null || p.monthlyRentInr >= filter.minRentInr
            val maxRentOk = filter.maxRentInr == null || p.monthlyRentInr <= filter.maxRentInr
            val maxDepOk = filter.maxDepositInr == null || p.securityDepositInr <= filter.maxDepositInr
            val minAreaOk = filter.minAreaSqFt == null || p.carpetAreaSqFt >= filter.minAreaSqFt
            val maxAreaOk = filter.maxAreaSqFt == null || p.carpetAreaSqFt <= filter.maxAreaSqFt
            val furnishingOk = filter.furnishing == null || p.furnishingStatus == filter.furnishing
            val occupancyOk = filter.selectedOccupancy == null || p.occupancyType == OccupancyType.ANY || p.occupancyType == filter.selectedOccupancy
            val sharingOk = filter.selectedRoomSharing == null || p.roomSharingType == filter.selectedRoomSharing
            val zeroBrokOk = !filter.zeroBrokerageOnly || p.brokerageTerms.contains("zero", ignoreCase = true) ||
                p.brokerageTerms.contains("no brokerage", ignoreCase = true)
            val acOk = !filter.acRequired || p.hasAc || p.amenitiesCsv.contains("AC", ignoreCase = true)
            val kitchenOk = !filter.kitchenRequired || p.hasKitchen
            val floorOk = filter.floorContains.isBlank() || p.floorLabel.contains(filter.floorContains.trim(), ignoreCase = true)
            val parkingOk = filter.minParking == null || p.parkingSpaces >= filter.minParking
            val possessionOk = !filter.immediatePossessionOnly || p.possessionDate.equals("Immediate", ignoreCase = true)
            val verifiedOk = !filter.verifiedBrokerOnly || p.isVerifiedBroker

            statusOk && verticalOk && queryOk && stateOk && cityOk && localityOk && categoryOk && bhkOk &&
                minRentOk && maxRentOk && maxDepOk && minAreaOk && maxAreaOk && furnishingOk &&
                occupancyOk && sharingOk && zeroBrokOk && acOk && kitchenOk &&
                floorOk && parkingOk && possessionOk && verifiedOk
        }

        when (filter.sort) {
            PropertySort.NEWEST -> filtered.sortedByDescending { it.updatedAt }
            PropertySort.RENT_LOW_HIGH -> filtered.sortedBy { it.monthlyRentInr }
            PropertySort.RENT_HIGH_LOW -> filtered.sortedByDescending { it.monthlyRentInr }
            PropertySort.AREA_HIGH_LOW -> filtered.sortedByDescending { it.carpetAreaSqFt }
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val debouncedFlatmateQuery: Flow<String> = _flatmateFilter
        .map { it.query }
        .distinctUntilChanged()
        .debounce(250L)

    private val structuralFlatmateFilter: Flow<FlatmateFilter> = _flatmateFilter
        .map { it.copy(query = "") }
        .distinctUntilChanged()

    val filteredFlatmates: StateFlow<List<FlatmateCompatibilityResult>> = combine(
        allFlatmates,
        structuralFlatmateFilter,
        debouncedFlatmateQuery
    ) { flatmates, baseFilter, debouncedQuery ->
        val filter = baseFilter.copy(query = debouncedQuery)
        flatmates.filter { item ->
            item.status == ListingStatus.ACTIVE &&
                item.historicalStatus != HistoricalDataStatus.HISTORICAL &&
                (filter.intent == null || item.listingIntent == filter.intent) &&
                (filter.city.isBlank() || item.city.equals(filter.city, ignoreCase = true)) &&
                (filter.locality.isBlank() || item.locality.contains(filter.locality.trim(), ignoreCase = true)) &&
                (filter.maxBudgetInr == null || item.rentPerPersonInr <= filter.maxBudgetInr) &&
                (filter.roomType == null || item.roomType == filter.roomType) &&
                (filter.occupancyType == null || filter.occupancyType == OccupancyType.ANY ||
                    item.occupancyType == OccupancyType.ANY || item.occupancyType == filter.occupancyType) &&
                (filter.bhk == null || item.bhkConfiguration == filter.bhk) &&
                (filter.moveInDate.isBlank() || item.moveInDate.contains(filter.moveInDate.trim(), ignoreCase = true)) &&
                matchesFlatmateQuery(item, filter.query)
        }.map { candidate ->
            MatchingEngine.scoreFlatmateCompatibility(
                candidate = candidate,
                targetCity = filter.city.ifBlank { "All Cities" },
                targetLocality = filter.locality,
                maxBudgetInr = filter.maxBudgetInr ?: 0L,
                preferredRoomType = filter.roomType,
                preferredOccupancy = filter.occupancyType,
                lifestyleKeywords = filter.lifestyleKeywords
            )
        }.sortedByDescending { it.compatibilityPercentage }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tenantRecommendedMatches: StateFlow<List<PropertyMatchResult>> = combine(
        allProperties,
        allRequirements,
        activeUserId
    ) { props, reqs, uid ->
        val myReqs = reqs.filter { it.tenantUserId == uid && it.status == "OPEN" }
        myReqs.flatMap { req -> MatchingEngine.matchPropertiesForRequirement(props, req) }
            .distinctBy { it.property.id to it.requirement.id }
            .sortedByDescending { it.matchPercentage }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun showMessage(msg: String) {
        _bannerMessage.value = msg
    }

    fun completeWelcome(city: String, locality: String = "", discoveryMode: String = "HOME") {
        viewModelScope.launch {
            val cleanCity = city.trim()
            val cleanLocality = locality.trim()
            sessionPrefs.setPreferredLocation(cleanCity, cleanLocality)
            sessionPrefs.setPreferredDiscoveryMode(discoveryMode)
            sessionPrefs.setWelcomeCompleted(true)
            _searchFilter.update { it.copy(city = cleanCity, locality = cleanLocality) }
            _flatmateFilter.update { it.copy(city = cleanCity, locality = cleanLocality) }
            loadPublicPropertiesPage(reset = true, city = cleanCity)
            loadPublicFlatmatesPage(reset = true, city = cleanCity)
        }
    }

    fun setPreferredDiscoveryMode(mode: String) {
        viewModelScope.launch {
            sessionPrefs.setPreferredDiscoveryMode(mode)
        }
    }

    fun updatePreferredLocation(city: String, locality: String = "") {
        viewModelScope.launch {
            val cleanCity = city.trim()
            val cleanLocality = locality.trim()
            sessionPrefs.setPreferredLocation(cleanCity, cleanLocality)
            _searchFilter.update { it.copy(city = cleanCity, locality = cleanLocality) }
            _flatmateFilter.update { it.copy(city = cleanCity, locality = cleanLocality) }
            if (authUid.isBlank()) {
                loadPublicPropertiesPage(reset = true, city = cleanCity)
                loadPublicFlatmatesPage(reset = true, city = cleanCity)
            }
        }
    }

    fun loadPublicPropertiesPage(
        reset: Boolean = false,
        city: String = _searchFilter.value.city
    ) {
        if (dataEnvironment == com.example.config.AppDataEnvironment.LOCAL_TEST_FIXTURES) return
        val sync = firestoreSync ?: return
        val current = _publicPropertiesFeed.value
        val nowMs = System.currentTimeMillis()
        val isStale = nowMs - current.lastLoadedEpochMs > PUBLIC_FEED_TTL_MS
        if (!reset && !current.hasMore) return
        if (current.isLoadingInitial || current.isLoadingMore) return
        if (!reset && !isStale && current.lastSnapshot == null) return

        viewModelScope.launch {
            _publicPropertiesFeed.update {
                it.copy(
                    isLoadingInitial = reset || it.items.isEmpty(),
                    isLoadingMore = !reset && it.items.isNotEmpty(),
                    errorMessage = null
                )
            }
            val cursor = if (reset) null else _publicPropertiesFeed.value.lastSnapshot
            val res = sync.fetchPublicPropertiesPage(
                city = city,
                pageSize = 20,
                startAfter = cursor
            )
            res.onSuccess { page ->
                _publicPropertiesFeed.update { prev ->
                    val merged = if (reset) page.items else (prev.items + page.items).distinctBy { it.id }
                    prev.copy(
                        items = merged,
                        lastSnapshot = page.lastSnapshot,
                        isLoadingInitial = false,
                        isLoadingMore = false,
                        hasMore = page.hasMore,
                        errorMessage = null,
                        lastLoadedEpochMs = System.currentTimeMillis()
                    )
                }
            }.onFailure { err ->
                val fsErr = generateSequence(err) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                val friendlyErr = if (fsErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    null // Gracefully fall back to curated local active preview until public rules are approved & deployed
                } else {
                    err.localizedMessage ?: "Unable to refresh cloud listings."
                }
                _publicPropertiesFeed.update {
                    it.copy(
                        isLoadingInitial = false,
                        isLoadingMore = false,
                        hasMore = false,
                        errorMessage = friendlyErr,
                        lastLoadedEpochMs = System.currentTimeMillis()
                    )
                }
            }
        }
    }

    fun loadPublicFlatmatesPage(
        reset: Boolean = false,
        city: String = _flatmateFilter.value.city
    ) {
        if (dataEnvironment == com.example.config.AppDataEnvironment.LOCAL_TEST_FIXTURES) return
        val sync = firestoreSync ?: return
        val current = _publicFlatmatesFeed.value
        val nowMs = System.currentTimeMillis()
        val isStale = nowMs - current.lastLoadedEpochMs > PUBLIC_FEED_TTL_MS
        if (!reset && !current.hasMore) return
        if (current.isLoadingInitial || current.isLoadingMore) return
        if (!reset && !isStale && current.lastSnapshot == null) return

        viewModelScope.launch {
            _publicFlatmatesFeed.update {
                it.copy(
                    isLoadingInitial = reset || it.items.isEmpty(),
                    isLoadingMore = !reset && it.items.isNotEmpty(),
                    errorMessage = null
                )
            }
            val cursor = if (reset) null else _publicFlatmatesFeed.value.lastSnapshot
            val res = sync.fetchPublicFlatmatesPage(
                city = city,
                pageSize = 20,
                startAfter = cursor
            )
            res.onSuccess { page ->
                _publicFlatmatesFeed.update { prev ->
                    val merged = if (reset) page.items else (prev.items + page.items).distinctBy { it.id }
                    prev.copy(
                        items = merged,
                        lastSnapshot = page.lastSnapshot,
                        isLoadingInitial = false,
                        isLoadingMore = false,
                        hasMore = page.hasMore,
                        errorMessage = null,
                        lastLoadedEpochMs = System.currentTimeMillis()
                    )
                }
            }.onFailure { err ->
                val fsErr = generateSequence(err) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                val friendlyErr = if (fsErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    null
                } else {
                    err.localizedMessage ?: "Unable to refresh flatmate listings."
                }
                _publicFlatmatesFeed.update {
                    it.copy(
                        isLoadingInitial = false,
                        isLoadingMore = false,
                        hasMore = false,
                        errorMessage = friendlyErr,
                        lastLoadedEpochMs = System.currentTimeMillis()
                    )
                }
            }
        }
    }

    fun updateFilter(transform: (PropertySearchFilter) -> PropertySearchFilter) {
        _searchFilter.update(transform)
    }

    fun resetFilters() {
        _searchFilter.value = PropertySearchFilter(
            vertical = _searchFilter.value.vertical,
            viewMode = _searchFilter.value.viewMode
        )
    }

    fun updateFlatmateFilter(transform: (FlatmateFilter) -> FlatmateFilter) {
        _flatmateFilter.update(transform)
    }

    fun resetFlatmateFilters() {
        _flatmateFilter.value = FlatmateFilter()
    }

    fun switchDataEnvironment(env: com.example.config.AppDataEnvironment) {
        if (!com.example.config.BuildEnvironmentBridge.isDebugFixtureBuild) return
        viewModelScope.launch {
            val resolved = com.example.config.BuildEnvironmentBridge.resolveEnvironment(env)
            repository.syncEnvironmentFixtures(resolved)
            sessionPrefs.setDebugEnvironmentMode(resolved.name)
            _bannerMessage.value = when (resolved) {
                com.example.config.AppDataEnvironment.LOCAL_TEST_FIXTURES ->
                    "Switched to Local Test Data Sandbox (40 [TEST DATA] listings, offline)."
                com.example.config.AppDataEnvironment.FIRESTORE_EMULATOR ->
                    "Switched to Demo Emulator (demo-propsetu-local)."
                com.example.config.AppDataEnvironment.LIVE_FIREBASE ->
                    "Switched to Live Firebase. Local [TEST DATA] fixtures purged."
            }
        }
    }

    fun reloadLocalTestFixtures() {
        if (!com.example.config.BuildEnvironmentBridge.isDebugFixtureBuild) return
        if (dataEnvironment == com.example.config.AppDataEnvironment.LIVE_FIREBASE) {
            _bannerMessage.value = "Switch to Local Test Data or Demo Emulator before loading fixtures."
            return
        }
        viewModelScope.launch {
            repository.syncEnvironmentFixtures(dataEnvironment)
            _bannerMessage.value = "Reloaded 40 [TEST DATA] Indian rental listings locally."
        }
    }

    fun purgeLocalTestFixtures() {
        if (!com.example.config.BuildEnvironmentBridge.isDebugFixtureBuild) return
        viewModelScope.launch {
            repository.purgeLocalTestFixtures()
            _bannerMessage.value = "Purged all [TEST DATA] fixture rows from local cache."
        }
    }

    private fun matchesPropertyQuery(p: PropertyEntity, rawQuery: String): Boolean {
        val trimmed = rawQuery.trim()
        if (trimmed.isBlank()) return true
        val tokens = tokenizeSearchQuery(trimmed)
        if (tokens.isEmpty()) return true
        val aliases = buildList {
            add(p.title)
            add(p.city)
            add(p.locality)
            add(p.state)
            add(p.pinCode)
            add(p.category.label)
            add(p.category.shortLabel)
            add(p.bhkType.label)
            add(p.bhkType.shortLabel)
            add(p.furnishingStatus.label)
            add(p.occupancyType.label)
            add(p.occupancyType.shortLabel)
            add(p.roomSharingType.label)
            add(p.roomSharingType.shortLabel)
            add(p.possessionDate)
            add(p.brokerageTerms)
            add(p.description)
            add(p.amenitiesCsv)
            when (p.category) {
                PropertyCategory.PG_COLIVING, PropertyCategory.HOSTEL, PropertyCategory.COLIVING ->
                    add("pg paying guest hostel coliving co-living")
                PropertyCategory.INDEPENDENT_HOUSE ->
                    add("independent house villa bungalow duplex")
                PropertyCategory.RESIDENTIAL_FLAT ->
                    add("flat apartment residential")
                PropertyCategory.STUDIO_APARTMENT ->
                    add("studio 1rk 1 rk")
                else -> Unit
            }
            if (p.brokerageTerms.contains("zero", ignoreCase = true) ||
                p.brokerageTerms.contains("no brokerage", ignoreCase = true)
            ) {
                add("zero brokerage no brokerage direct owner")
            }
        }
        val haystack = aliases.joinToString(" ").lowercase(java.util.Locale.ROOT)
        val compactHaystack = haystack.replace(" ", "")
        return tokens.all { token ->
            haystack.contains(token) || compactHaystack.contains(token)
        }
    }

    private fun matchesFlatmateQuery(item: FlatmateListingEntity, rawQuery: String): Boolean {
        val trimmed = rawQuery.trim()
        if (trimmed.isBlank()) return true
        val tokens = tokenizeSearchQuery(trimmed)
        if (tokens.isEmpty()) return true
        val haystack = listOf(
            item.title,
            item.locality,
            item.city,
            item.state,
            item.lifestylePreferences,
            item.houseRules,
            item.posterName,
            item.bhkConfiguration.label,
            item.bhkConfiguration.shortLabel,
            item.roomType.label,
            item.roomType.shortLabel,
            item.occupancyType.label,
            item.occupancyType.shortLabel,
            item.furnishingStatus.label,
            item.moveInDate,
            item.listingIntent.label,
            item.listingIntent.shortLabel
        ).joinToString(" ").lowercase(java.util.Locale.ROOT)
        val compactHaystack = haystack.replace(" ", "")
        return tokens.all { token ->
            haystack.contains(token) || compactHaystack.contains(token)
        }
    }

    private fun tokenizeSearchQuery(rawQuery: String): List<String> {
        val fillers = setOf("in", "at", "for", "with", "the", "a", "an", "and", "of", "near")
        val rawTokens = rawQuery.lowercase(java.util.Locale.ROOT)
            .split(Regex("""[\s,/|]+"""))
            .map { it.trim() }
            .filter { it.isNotBlank() }
        val significant = rawTokens.filterNot { it in fillers }
        return significant.ifEmpty { rawTokens }
    }

    fun switchUser(userId: String) {
        // Security: signed-in sessions may never switch into another user's identity profile.
        if (authUid.isNotBlank() && userId != authUid) {
            _bannerMessage.value = "Account switching is disabled. Use Workspace Switcher for your approved roles."
            return
        }
        viewModelScope.launch {
            sessionPrefs.setActiveUserId(userId)
        }
    }

    fun switchWorkspace(mode: WorkspaceMode) {
        val user = activeUser.value ?: return
        val allowed = AccessControlPolicy.allowedWorkspaces(user, isVerifiedAdmin.value)
        if (mode !in allowed) {
            _bannerMessage.value = "Your account does not have access to the ${mode.label} workspace."
            return
        }
        viewModelScope.launch {
            val uid = authUid.ifBlank { user.id }
            sessionPrefs.setActiveWorkspace(uid, mode.name)
            repository.registerOrUpdateUser(user.copy(activeWorkspace = mode.name))
            _bannerMessage.value = "Switched to ${mode.label}."
        }
    }

    fun toggleSqMeters() {
        viewModelScope.launch {
            sessionPrefs.setShowSqMeters(!showSqMeters.value)
        }
    }

    fun setPreferredLanguage(langCode: String) {
        viewModelScope.launch {
            sessionPrefs.setPreferredLanguage(langCode)
            val current = activeUser.value
            if (authUid.isNotBlank() && firestoreSync != null && current != null) {
                firestoreSync.upsertUserProfile(
                    uid = authUid,
                    profile = current,
                    preferredLanguage = langCode,
                    onboardingCompleted = onboardingCompleted.value
                )
            }
        }
    }

    fun completeOnboarding(
        fullName: String,
        phone: String,
        role: UserRole,
        companyName: String,
        city: String,
        state: String,
        reraNumber: String,
        languageCode: String
    ) {
        val legacyCaps = UserCapability.legacyDefaultFor(AccessControlPolicy.sanitizeSelfSelectedRole(role))
        completeMultiRoleOnboarding(
            fullName = fullName,
            phone = phone,
            selectedCapabilities = legacyCaps,
            companyName = companyName,
            city = city,
            state = state,
            reraNumber = reraNumber,
            languageCode = languageCode,
            preferredLegacyRole = role
        )
    }

    fun completeMultiRoleOnboarding(
        fullName: String,
        phone: String,
        selectedCapabilities: Set<UserCapability>,
        companyName: String,
        city: String,
        state: String,
        reraNumber: String,
        languageCode: String,
        preferredLegacyRole: UserRole? = null
    ) {
        viewModelScope.launch {
            val uid = authUid.ifBlank { activeUserId.value }
            val current = activeUser.value
            val safeSelection = AccessControlPolicy.sanitizeSelfSelectedCapabilities(selectedCapabilities)
            val (activeCaps, pendingCaps) = AccessControlPolicy.partitionOnboardingSelection(safeSelection)
            // Keep existing already-verified capabilities, never auto-grant privileged admin roles
            val existingApproved = AccessControlPolicy.parseCapabilitiesCsv(current?.approvedCapabilitiesCsv.orEmpty())
                .filterNot { it.isPrivileged }
                .toSet()
            val mergedApproved = (existingApproved + activeCaps).ifEmpty { setOf(UserCapability.TENANT_SEEKER) }
            val safeRole = AccessControlPolicy.sanitizeSelfSelectedRole(
                preferredLegacyRole ?: AccessControlPolicy.primaryLegacyRoleFor(safeSelection, current?.role ?: UserRole.TENANT)
            )
            val defaultWorkspace = AccessControlPolicy.resolveWorkspace(
                user = (current ?: UserProfileEntity(
                    id = uid, fullName = fullName, email = authEmail, phone = phone, role = safeRole
                )).copy(
                    role = safeRole,
                    approvedCapabilitiesCsv = AccessControlPolicy.encodeCapabilitiesCsv(mergedApproved),
                    pendingCapabilitiesCsv = AccessControlPolicy.encodeCapabilitiesCsv(pendingCaps)
                ),
                isVerifiedAdmin = isVerifiedAdmin.value
            )
            val profile = UserProfileEntity(
                id = uid,
                fullName = fullName.trim().ifBlank { authDisplayName.ifBlank { "PropSetu Member" } },
                email = current?.email?.ifBlank { authEmail } ?: authEmail,
                phone = phone.trim(),
                role = safeRole,
                companyOrAgencyName = companyName.trim(),
                agencyId = current?.agencyId ?: "",
                city = city.trim().ifBlank { "Bengaluru" },
                state = state.trim().ifBlank { "Karnataka" },
                reraNumber = reraNumber.trim(),
                bio = current?.bio ?: "",
                verificationStatus = current?.verificationStatus ?: VerificationStatus.PENDING,
                approvedCapabilitiesCsv = AccessControlPolicy.encodeCapabilitiesCsv(mergedApproved),
                pendingCapabilitiesCsv = AccessControlPolicy.encodeCapabilitiesCsv(pendingCaps),
                activeWorkspace = defaultWorkspace.name,
                capabilityStatus = current?.capabilityStatus?.ifBlank { "ACTIVE" } ?: "ACTIVE"
            )
            repository.registerOrUpdateUser(profile)
            sessionPrefs.setActiveUserId(uid)
            sessionPrefs.setActiveWorkspace(uid, defaultWorkspace.name)
            sessionPrefs.setPreferredLanguage(languageCode)
            sessionPrefs.setOnboardingCompleted(uid, true)
            firestoreSync?.upsertUserProfile(
                uid = uid,
                profile = profile,
                preferredLanguage = languageCode,
                onboardingCompleted = true
            )
            val pendingNotice = if (pendingCaps.isNotEmpty()) {
                " (${pendingCaps.joinToString { it.shortLabel }} pending verification)"
            } else ""
            _bannerMessage.value = "Welcome ${profile.fullName}! Your ${defaultWorkspace.shortLabel} workspace is ready.$pendingNotice"
        }
    }

    fun reopenOnboarding() {
        if (authUid.isBlank()) return
        viewModelScope.launch {
            sessionPrefs.setOnboardingCompleted(authUid, false)
        }
    }

    fun registerUser(
        fullName: String,
        email: String,
        phone: String,
        role: UserRole,
        companyOrAgencyName: String,
        city: String,
        state: String,
        reraNumber: String,
        bio: String
    ) {
        if (authUid.isNotBlank()) {
            _bannerMessage.value = "Additional account profiles are disabled while signed in. Update your workspace roles in Account."
            return
        }
        val safeRole = AccessControlPolicy.sanitizeSelfSelectedRole(role)
        viewModelScope.launch {
            val userId = "user_${UUID.randomUUID().toString().take(8)}"
            var createdAgencyId = ""
            if (safeRole == UserRole.AGENCY && companyOrAgencyName.isNotBlank()) {
                createdAgencyId = "agency_${UUID.randomUUID().toString().take(8)}"
                repository.upsertAgency(
                    AgencyEntity(
                        id = createdAgencyId,
                        name = companyOrAgencyName.trim(),
                        ownerUserId = userId,
                        city = city,
                        state = state,
                        reraRegistration = reraNumber.trim(),
                        description = bio.ifBlank { "Brokerage agency operating in $city, $state." },
                        contactPhone = phone.trim(),
                        contactEmail = email.trim(),
                        specialtiesCsv = "Residential & Commercial Leasing",
                        teamSize = 1,
                        verificationStatus = VerificationStatus.PENDING
                    )
                )
            }
            val newUser = UserProfileEntity(
                id = userId,
                fullName = fullName.trim(),
                email = email.trim(),
                phone = phone.trim(),
                role = safeRole,
                companyOrAgencyName = companyOrAgencyName.trim(),
                agencyId = createdAgencyId,
                city = city,
                state = state,
                reraNumber = reraNumber.trim(),
                bio = bio.trim(),
                verificationStatus = if (safeRole == UserRole.TENANT) VerificationStatus.VERIFIED else VerificationStatus.PENDING
            )
            repository.registerOrUpdateUser(newUser)
            sessionPrefs.setActiveUserId(userId)
            _bannerMessage.value = "Account created for ${newUser.fullName} (${safeRole.shortLabel})."
        }
    }

    fun updateActiveProfile(
        fullName: String,
        phone: String,
        companyName: String,
        city: String,
        state: String,
        reraNumber: String,
        bio: String
    ) {
        val current = activeUser.value ?: return
        viewModelScope.launch {
            val updated = current.copy(
                fullName = fullName.trim(),
                phone = phone.trim(),
                companyOrAgencyName = companyName.trim(),
                city = city,
                state = state,
                reraNumber = reraNumber.trim(),
                bio = bio.trim()
            )
            repository.registerOrUpdateUser(updated)
            if (authUid.isNotBlank() && current.id == authUid && firestoreSync != null) {
                firestoreSync.upsertUserProfile(
                    uid = authUid,
                    profile = updated,
                    preferredLanguage = preferredLanguage.value,
                    onboardingCompleted = onboardingCompleted.value
                )
            }
            _bannerMessage.value = "Profile updated."
        }
    }

    fun recordPropertyView(propertyId: String) {
        viewModelScope.launch {
            repository.recordPropertyView(activeUserId.value, propertyId)
        }
    }

    fun toggleSaveProperty(propertyId: String) {
        if (authUid.isBlank()) {
            _bannerMessage.value = "Please sign in to save listings."
            return
        }
        val uid = activeUserId.value
        val isSaved = savedPropertyIds.value.contains(propertyId)
        viewModelScope.launch {
            repository.toggleSaveProperty(uid, propertyId, isSaved)
            firestoreSync?.setSavedProperty(authUid, propertyId, !isSaved)
            _bannerMessage.value = if (isSaved) "Removed from saved properties." else "Property saved to your dashboard."
        }
    }

    fun ensurePropertySavedAfterAuth(propertyId: String) {
        if (authUid.isBlank()) return
        val uid = activeUserId.value
        viewModelScope.launch {
            if (!savedPropertyIds.value.contains(propertyId)) {
                repository.toggleSaveProperty(uid, propertyId, currentlySaved = false)
                firestoreSync?.setSavedProperty(authUid, propertyId, true)
            }
            _bannerMessage.value = "Property saved to your dashboard."
        }
    }

    fun toggleCompareProperty(propertyId: String) {
        _comparePropertyIds.update { current ->
            when {
                current.contains(propertyId) -> current - propertyId
                current.size >= 3 -> {
                    _bannerMessage.value = "You can compare up to 3 properties at once."
                    current
                }
                else -> current + propertyId
            }
        }
    }

    fun clearCompare() {
        _comparePropertyIds.value = emptyList()
    }

    fun saveCurrentSearch(title: String) {
        val filter = _searchFilter.value
        viewModelScope.launch {
            repository.saveSearch(
                SavedSearchEntity(
                    id = "search_${UUID.randomUUID().toString().take(8)}",
                    userId = activeUserId.value,
                    title = title.ifBlank {
                        listOfNotNull(
                            filter.category?.shortLabel,
                            filter.city.takeIf { it.isNotBlank() } ?: "All India"
                        ).joinToString(" • ").ifBlank { "Custom Property Search" }
                    },
                    city = filter.city,
                    categoryName = filter.category?.name ?: "",
                    maxBudgetInr = filter.maxRentInr ?: 0L,
                    minAreaSqFt = filter.minAreaSqFt ?: 0
                )
            )
            _bannerMessage.value = "Search saved."
        }
    }

    fun applySavedSearch(saved: SavedSearchEntity) {
        val cat = enumValues<PropertyCategory>().firstOrNull { it.name == saved.categoryName }
        _searchFilter.value = PropertySearchFilter(
            city = saved.city,
            category = cat,
            maxRentInr = saved.maxBudgetInr.takeIf { it > 0L },
            minAreaSqFt = saved.minAreaSqFt.takeIf { it > 0 }
        )
    }

    fun deleteSavedSearch(searchId: String) {
        viewModelScope.launch { repository.deleteSavedSearch(searchId) }
    }

    fun autosaveDraft(draft: ListingDraftData) {
        viewModelScope.launch {
            val json = draft.toJson()
            sessionPrefs.saveListingDraftJson(json)
            if (authUid.isNotBlank() && firestoreSync != null) {
                cloudDraftJob?.cancel()
                cloudDraftJob = launch {
                    firestoreSync.saveListingDraft(
                        uid = authUid,
                        draftId = "current_wizard_draft",
                        title = draft.title,
                        categoryName = draft.categoryName,
                        city = draft.city,
                        locality = draft.locality,
                        stepIndex = draft.stepIndex,
                        payloadJson = json
                    )
                }
            }
        }
    }

    fun discardDraft() {
        viewModelScope.launch {
            sessionPrefs.clearListingDraftJson()
            if (authUid.isNotBlank() && firestoreSync != null) {
                firestoreSync.deleteListingDraft(authUid, "current_wizard_draft")
            }
        }
    }

    fun prepareDuplicateListing(source: PropertyEntity) {
        _duplicateTemplate.value = source.copy(
            id = "prop_${UUID.randomUUID().toString().take(8)}",
            title = "${source.title} (Copy)",
            listingStatus = ListingStatus.DRAFT,
            viewCount = 0,
            isDuplicateFlagged = false,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
    }

    fun clearDuplicateTemplate() {
        _duplicateTemplate.value = null
    }

    fun savePropertyListing(property: PropertyEntity, onDone: (Boolean) -> Unit = {}) {
        val currentUser = activeUser.value
        val existingMatch = allProperties.value.firstOrNull { it.id == property.id }
        if (existingMatch != null && !AccessControlPolicy.canEditProperty(currentUser, existingMatch, isVerifiedAdmin.value)) {
            _bannerMessage.value = "Permission denied: you can only edit listings you own or manage."
            return
        }
        if (existingMatch == null && !AccessControlPolicy.canCreatePropertyListing(currentUser, isVerifiedAdmin.value)) {
            _bannerMessage.value = "Enable Property Owner, PG Operator, or Broker role in Account before posting listings."
            return
        }
        val enforcedProperty = if (existingMatch == null && currentUser != null) {
            property.copy(ownerUserId = currentUser.id)
        } else {
            property
        }
        viewModelScope.launch {
            val duplicateDetected = repository.savePropertyListing(enforcedProperty)
            var cloudStatusSuffix = " (saved on device — sign in to sync to cloud)"
            var cloudConfirmed = false
            if (authUid.isNotBlank() && firestoreSync != null) {
                val res = firestoreSync.upsertProperty(
                    uid = authUid,
                    property = enforcedProperty.copy(isDuplicateFlagged = duplicateDetected),
                    allowAdminOverride = isVerifiedAdmin.value
                )
                if (res.isSuccess) {
                    cloudConfirmed = true
                    cloudStatusSuffix = " (confirmed in cloud)"
                    firestoreSync.addPropertyPassportEvent(
                        authUid,
                        PropertyPassportEventEntity(
                            id = "pp_${UUID.randomUUID().toString().take(8)}",
                            propertyId = enforcedProperty.id,
                            eventType = if (duplicateDetected) "DUPLICATE_CHECK" else "CREATED",
                            title = "Listing Saved (${enforcedProperty.listingStatus.label})",
                            detail = "Rent ${IndiaFormatting.formatInrCompact(enforcedProperty.monthlyRentInr)}/mo • Area ${enforcedProperty.carpetAreaSqFt} sq.ft. • Mandate: ${enforcedProperty.authorizationStatus.label}.",
                            actorName = enforcedProperty.brokerName.ifBlank { "Owner" }
                        )
                    )
                } else {
                    val errText = res.exceptionOrNull()?.localizedMessage ?: "offline or permission denied"
                    cloudStatusSuffix = if (errText.contains("unavailable", true) || errText.contains("offline", true) || errText.contains("network", true)) {
                        " — Waiting for internet (not confirmed in cloud)"
                    } else {
                        " — Saved on device ONLY (cloud failed: $errText)"
                    }
                }
            }
            if (cloudConfirmed || authUid.isBlank()) {
                sessionPrefs.clearListingDraftJson()
                if (authUid.isNotBlank()) {
                    firestoreSync?.deleteListingDraft(authUid, "current_wizard_draft")
                }
            }
            _duplicateTemplate.value = null
            _bannerMessage.value = when {
                duplicateDetected -> "Listing flagged for duplicate review$cloudStatusSuffix."
                enforcedProperty.listingStatus == ListingStatus.DRAFT -> "Draft updated$cloudStatusSuffix."
                !cloudConfirmed && authUid.isNotBlank() -> "Not yet published to cloud$cloudStatusSuffix."
                else -> "Property listing ${enforcedProperty.listingStatus.label}$cloudStatusSuffix."
            }
            onDone(duplicateDetected)
        }
    }

    fun updateListingStatus(property: PropertyEntity, status: ListingStatus) {
        if (!AccessControlPolicy.canEditProperty(activeUser.value, property, isVerifiedAdmin.value)) {
            _bannerMessage.value = "Permission denied: only the listing owner or verified admin can update status."
            return
        }
        viewModelScope.launch {
            val updatedProp = property.copy(
                listingStatus = status,
                historicalStatus = if (status == ListingStatus.ACTIVE) HistoricalDataStatus.FRESH_CONFIRMED else property.historicalStatus,
                updatedAt = System.currentTimeMillis()
            )
            if (authUid.isNotBlank() && firestoreSync != null && (property.ownerUserId == authUid || isVerifiedAdmin.value)) {
                val res = firestoreSync.upsertProperty(
                    uid = authUid,
                    property = updatedProp,
                    allowAdminOverride = isVerifiedAdmin.value
                )
                if (res.isFailure) {
                    val err = res.exceptionOrNull()?.localizedMessage ?: "offline or permission denied"
                    _bannerMessage.value = if (err.contains("unavailable", true) || err.contains("offline", true) || err.contains("network", true)) {
                        "Error: Waiting for internet — '${property.title}' is NOT updated in Firestore."
                    } else {
                        "Failed to update '${property.title}': $err"
                    }
                    return@launch
                }
                repository.savePropertyListing(updatedProp)
                firestoreSync.addPropertyPassportEvent(
                    authUid,
                    PropertyPassportEventEntity(
                        id = "pp_${UUID.randomUUID().toString().take(8)}",
                        propertyId = property.id,
                        eventType = "STATUS_CHANGE",
                        title = "Status Changed to ${status.label}",
                        detail = "Listing transitioned from ${property.listingStatus.label} to ${status.label}.",
                        actorName = "PropSetu Admin"
                    )
                )
                _bannerMessage.value = "'${property.title}' updated to ${status.label} in Firestore."
            } else {
                repository.updateListingStatus(property, status)
                _bannerMessage.value = "${property.title} marked as ${status.label} on device only (sign in to sync)."
            }
        }
    }

    fun bulkUpdateListingStatus(properties: List<PropertyEntity>, status: ListingStatus) {
        if (properties.isEmpty()) return
        val allowedProps = properties.filter {
            AccessControlPolicy.canEditProperty(activeUser.value, it, isVerifiedAdmin.value)
        }
        if (allowedProps.isEmpty()) {
            _bannerMessage.value = "Permission denied: you can only update listings you own or manage."
            return
        }
        viewModelScope.launch {
            var confirmed = 0
            var failed = 0
            var lastError = ""
            for (prop in allowedProps) {
                val nextProp = if (prop.historicalStatus == HistoricalDataStatus.HISTORICAL && status == ListingStatus.ACTIVE && !isVerifiedAdmin.value) {
                    prop.copy(listingStatus = ListingStatus.PENDING_APPROVAL, updatedAt = System.currentTimeMillis())
                } else {
                    prop.copy(
                        listingStatus = status,
                        historicalStatus = if (status == ListingStatus.ACTIVE) HistoricalDataStatus.FRESH_CONFIRMED else prop.historicalStatus,
                        updatedAt = System.currentTimeMillis()
                    )
                }
                if (authUid.isNotBlank() && firestoreSync != null && (prop.ownerUserId == authUid || isVerifiedAdmin.value)) {
                    val res = firestoreSync.upsertProperty(authUid, nextProp, allowAdminOverride = isVerifiedAdmin.value)
                    if (res.isSuccess) {
                        repository.savePropertyListing(nextProp)
                        confirmed++
                    } else {
                        failed++
                        lastError = res.exceptionOrNull()?.localizedMessage ?: "cloud error"
                    }
                } else {
                    repository.savePropertyListing(nextProp)
                    confirmed++
                }
            }
            _bannerMessage.value = when {
                failed > 0 -> "Bulk ${status.label}: $confirmed updated, $failed failed ($lastError)."
                authUid.isNotBlank() && firestoreSync != null -> "Bulk ${status.label}: $confirmed listing(s) confirmed in Firestore."
                else -> "Bulk ${status.label}: $confirmed listing(s) updated on device only."
            }
        }
    }

    fun deletePropertyListing(property: PropertyEntity) {
        if (!AccessControlPolicy.canEditProperty(activeUser.value, property, isVerifiedAdmin.value)) {
            _bannerMessage.value = "Permission denied: only the listing owner or verified admin can delete this listing."
            return
        }
        viewModelScope.launch {
            if (authUid.isNotBlank() && firestoreSync != null) {
                val cloudRes = firestoreSync.deleteProperty(property.id, isAdmin = isVerifiedAdmin.value)
                if (cloudRes.isFailure) {
                    val err = cloudRes.exceptionOrNull()?.localizedMessage ?: "cloud error"
                    if (!err.contains("NOT_FOUND", ignoreCase = true)) {
                        _bannerMessage.value = "Failed to delete '${property.title}' in Firestore: $err"
                        return@launch
                    }
                }
            }
            repository.deleteProperty(property.id)
            repository.deleteListingPrivate(property.id)
            _bannerMessage.value = "Deleted '${property.title}'."
        }
    }

    fun saveAdminListing(
        property: PropertyEntity,
        privateInfo: ListingPrivateEntity,
        onResult: (Result<Unit>) -> Unit = {}
    ) {
        if (!isVerifiedAdmin.value || authUid.isBlank()) {
            val err = IllegalStateException("Restricted to verified Admin (${AccessControlPolicy.AUTHORIZED_ADMIN_EMAIL}).")
            _bannerMessage.value = err.message
            onResult(Result.failure(err))
            return
        }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val cleanTitle = AdminImportEngine.stripPhoneNumbersForPublicText(property.title).trim().take(150)
            val cleanDesc = AdminImportEngine.stripPhoneNumbersForPublicText(property.description).trim().take(2000)
            val safePurpose = if (property.purpose.equals("sale", ignoreCase = true)) "sale" else "rent"
            val cleanProperty = property.copy(
                ownerUserId = property.ownerUserId.ifBlank { authUid },
                listingCode = property.listingCode.trim().take(64),
                purpose = safePurpose,
                title = cleanTitle,
                description = cleanDesc,
                brokerName = "PropSetu Desk",
                brokerPhoneMasked = "Enquire on PropSetu",
                historicalStatus = if (property.listingStatus == ListingStatus.ACTIVE) {
                    HistoricalDataStatus.FRESH_CONFIRMED
                } else {
                    property.historicalStatus
                },
                updatedAt = now
            )
            val cleanPrivate = privateInfo.copy(
                listingId = cleanProperty.id,
                ownerName = privateInfo.ownerName.trim(),
                ownerPhone = privateInfo.ownerPhone.trim(),
                sourceMessage = privateInfo.sourceMessage.trim(),
                notes = privateInfo.notes.trim(),
                updatedAt = now
            )

            if (firestoreSync != null) {
                val propRes = firestoreSync.upsertProperty(
                    uid = authUid,
                    property = cleanProperty,
                    allowAdminOverride = true
                )
                if (propRes.isFailure) {
                    val err = propRes.exceptionOrNull() ?: IllegalStateException("Failed to write property to Firestore.")
                    _bannerMessage.value = "Failed to save '${cleanProperty.title}': ${err.localizedMessage}"
                    onResult(Result.failure(err))
                    return@launch
                }
                val privRes = firestoreSync.upsertListingPrivate(cleanPrivate)
                if (privRes.isFailure) {
                    val err = privRes.exceptionOrNull() ?: IllegalStateException("Failed to write private contact to Firestore.")
                    _bannerMessage.value = "Listing saved, but private contact failed: ${err.localizedMessage}"
                    onResult(Result.failure(err))
                    return@launch
                }
            }

            repository.savePropertyListing(cleanProperty)
            repository.saveListingPrivate(cleanPrivate)
            _bannerMessage.value = "Saved '${cleanProperty.title}' (${cleanProperty.listingStatus.label}) to Firestore."
            onResult(Result.success(Unit))
        }
    }

    fun syncLocalListingsToCloudAsDraft() {
        if (!isVerifiedAdmin.value || authUid.isBlank() || firestoreSync == null) {
            _bannerMessage.value = "Sign in as verified admin to upload local listings to cloud."
            return
        }
        viewModelScope.launch {
            val locals = allProperties.value
            if (locals.isEmpty()) {
                _bannerMessage.value = "No local listings found to upload."
                return@launch
            }
            var uploaded = 0
            var failed = 0
            for (prop in locals) {
                val draftCopy = prop.copy(
                    listingStatus = ListingStatus.DRAFT,
                    updatedAt = System.currentTimeMillis()
                )
                val res = firestoreSync.upsertProperty(authUid, draftCopy, allowAdminOverride = true)
                if (res.isSuccess) uploaded++ else failed++
            }
            _bannerMessage.value = if (failed == 0) {
                "Uploaded $uploaded local listing(s) to cloud as DRAFT."
            } else {
                "Draft sync complete: $uploaded uploaded, $failed failed."
            }
        }
    }

    fun confirmAvailability(property: PropertyEntity) {
        confirmAvailabilityWithAudit(
            property = property,
            note = "Owner/Broker confirmed live availability."
        )
    }

    fun confirmAvailabilityWithAudit(property: PropertyEntity, note: String) {
        if (!AccessControlPolicy.canEditProperty(activeUser.value, property, isVerifiedAdmin.value)) {
            _bannerMessage.value = "Permission denied: only the listing owner or verified admin can confirm availability."
            return
        }
        val actor = activeUser.value?.fullName ?: property.brokerName.ifBlank { "Owner / Broker" }
        viewModelScope.launch {
            repository.confirmAvailabilityWithAudit(property, actor, note)
            if (authUid.isNotBlank() && (property.ownerUserId == authUid || isVerifiedAdmin.value)) {
                val now = System.currentTimeMillis()
                val nextStatus = when (property.listingStatus) {
                    ListingStatus.EXPIRED, ListingStatus.ARCHIVED, ListingStatus.PENDING_APPROVAL -> ListingStatus.ACTIVE
                    else -> property.listingStatus
                }
                firestoreSync?.upsertProperty(
                    authUid,
                    property.copy(
                        listingStatus = nextStatus,
                        historicalStatus = HistoricalDataStatus.FRESH_CONFIRMED,
                        availabilityConfirmedAt = now,
                        lastAvailabilityConfirmationNote = note,
                        updatedAt = now
                    )
                )
                firestoreSync?.addPropertyPassportEvent(
                    authUid,
                    PropertyPassportEventEntity(
                        id = "pp_${UUID.randomUUID().toString().take(8)}",
                        propertyId = property.id,
                        eventType = "AVAILABILITY_CONFIRMED",
                        title = "Fresh Availability Confirmed",
                        detail = note.ifBlank { "Confirmed active availability; freshness timer reset." },
                        actorName = actor
                    )
                )
            }
            _bannerMessage.value = "Availability confirmed and freshness timer reset."
        }
    }

    fun saveFlatmateListing(flatmate: FlatmateListingEntity, onDone: () -> Unit = {}) {
        val currentUser = activeUser.value
        val existingMatch = allFlatmates.value.firstOrNull { it.id == flatmate.id }
        if (existingMatch != null && !AccessControlPolicy.canManageFlatmateListing(currentUser, existingMatch, isVerifiedAdmin.value)) {
            _bannerMessage.value = "Permission denied: you can only edit your own flatmate posts."
            return
        }
        viewModelScope.launch {
            val uid = activeUserId.value
            val clean = flatmate.copy(
                posterUserId = if (existingMatch == null) uid else existingMatch.posterUserId,
                posterName = flatmate.posterName.ifBlank { currentUser?.fullName ?: "Member" },
                isVerifiedPoster = currentUser?.verificationStatus == VerificationStatus.VERIFIED,
                updatedAt = System.currentTimeMillis()
            )
            repository.saveFlatmateListing(clean)
            if (authUid.isNotBlank()) {
                firestoreSync?.upsertFlatmateListing(authUid, clean)
            }
            _bannerMessage.value = "Flatmate post '${clean.title}' published!"
            onDone()
        }
    }

    fun updateFlatmateStatus(flatmate: FlatmateListingEntity, status: ListingStatus) {
        if (!AccessControlPolicy.canManageFlatmateListing(activeUser.value, flatmate, isVerifiedAdmin.value)) {
            _bannerMessage.value = "Permission denied: only the poster or verified admin can update this flatmate post."
            return
        }
        viewModelScope.launch {
            repository.updateFlatmateStatus(flatmate, status)
            if (authUid.isNotBlank() && flatmate.posterUserId == authUid) {
                firestoreSync?.upsertFlatmateListing(authUid, flatmate.copy(status = status))
            }
            _bannerMessage.value = "Flatmate post marked ${status.label}."
        }
    }

    fun submitFlatmateConnectEnquiry(flatmate: FlatmateListingEntity, message: String) {
        val user = activeUser.value ?: return
        viewModelScope.launch {
            val enq = EnquiryEntity(
                id = "enq_${UUID.randomUUID().toString().take(8)}",
                propertyId = flatmate.id,
                propertyTitle = "[Flatmate] ${flatmate.title}",
                propertyCity = flatmate.city,
                tenantUserId = user.id,
                tenantName = user.fullName,
                businessName = user.role.shortLabel,
                tenantPhone = user.phone,
                brokerUserId = flatmate.posterUserId,
                assignedBrokerName = flatmate.posterName,
                message = message.trim()
            )
            repository.submitEnquiry(enq)
            if (authUid.isNotBlank()) {
                firestoreSync?.upsertEnquiry(authUid, enq)
            }
            _bannerMessage.value = "Intro message sent to ${flatmate.posterName}."
        }
    }


    fun bulkConfirmAvailability(properties: List<PropertyEntity>) {
        if (properties.isEmpty()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            properties.forEach { prop ->
                repository.confirmListingAvailability(prop)
                if (authUid.isNotBlank() && prop.ownerUserId == authUid) {
                    val nextStatus = if (prop.listingStatus == ListingStatus.EXPIRED) ListingStatus.ACTIVE else prop.listingStatus
                    firestoreSync?.upsertProperty(
                        authUid,
                        prop.copy(listingStatus = nextStatus, availabilityConfirmedAt = now, updatedAt = now)
                    )
                }
            }
            _bannerMessage.value = "Confirmed availability for ${properties.size} properties."
        }
    }

    fun postRequirement(req: TenantRequirementEntity, onDone: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val matchCount = repository.postTenantRequirement(req)
            if (authUid.isNotBlank()) {
                firestoreSync?.upsertRequirement(authUid, req)
            }
            _bannerMessage.value = "Requirement posted! Found $matchCount matching spaces."
            onDone(matchCount)
        }
    }

    fun submitEnquiry(property: PropertyEntity, message: String) {
        val user = activeUser.value ?: return
        viewModelScope.launch {
            val enq = EnquiryEntity(
                id = "enq_${UUID.randomUUID().toString().take(8)}",
                propertyId = property.id,
                propertyTitle = property.title,
                propertyCity = property.city,
                tenantUserId = user.id,
                tenantName = user.fullName,
                businessName = user.companyOrAgencyName.ifBlank { user.fullName },
                tenantPhone = user.phone,
                brokerUserId = property.ownerUserId,
                assignedBrokerName = property.brokerName,
                agencyId = property.agencyId,
                message = message.trim()
            )
            repository.submitEnquiry(enq)
            if (authUid.isNotBlank()) {
                firestoreSync?.upsertEnquiry(authUid, enq)
            }
            _bannerMessage.value = "Enquiry sent to ${property.brokerName}."
        }
    }

    fun updateEnquiryCrm(
        enquiry: EnquiryEntity,
        stage: EnquiryStage,
        followUpDate: String,
        internalNotes: String
    ) {
        if (!AccessControlPolicy.canUpdateEnquiryCrm(activeUser.value, enquiry, isVerifiedAdmin.value)) {
            _bannerMessage.value = "Permission denied: you cannot modify another member's enquiry."
            return
        }
        viewModelScope.launch {
            repository.updateEnquiryCrm(enquiry, stage, followUpDate, internalNotes)
            if (authUid.isNotBlank() && enquiry.tenantUserId == authUid) {
                firestoreSync?.upsertEnquiry(
                    authUid,
                    enquiry.copy(stage = stage, followUpDate = followUpDate, internalNotes = internalNotes)
                )
            }
            _bannerMessage.value = "Lead updated to ${stage.label}."
        }
    }

    fun assignEnquiryToBroker(enquiry: EnquiryEntity, broker: UserProfileEntity) {
        val agency = allAgencies.value.firstOrNull { it.id == enquiry.agencyId }
        if (!AccessControlPolicy.canAssignAgencyEnquiry(activeUser.value, enquiry, agency, isVerifiedAdmin.value)) {
            _bannerMessage.value = "Permission denied: only the managing agency or verified admin can reassign this lead."
            return
        }
        viewModelScope.launch {
            repository.assignEnquiryToBroker(enquiry, broker.id, broker.fullName)
            _bannerMessage.value = "Assigned enquiry to ${broker.fullName}."
        }
    }

    fun scheduleSiteVisit(property: PropertyEntity, date: String, slot: String, notes: String) {
        val user = activeUser.value ?: return
        viewModelScope.launch {
            val visit = SiteVisitEntity(
                id = "visit_${UUID.randomUUID().toString().take(8)}",
                propertyId = property.id,
                propertyTitle = property.title,
                tenantUserId = user.id,
                tenantName = user.fullName,
                brokerUserId = property.ownerUserId,
                brokerName = property.brokerName,
                scheduledDate = date.trim(),
                scheduledSlot = slot,
                notes = notes.trim()
            )
            repository.scheduleSiteVisit(visit)
            if (authUid.isNotBlank()) {
                firestoreSync?.upsertSiteVisit(authUid, visit)
            }
            _bannerMessage.value = "Site visit requested for $date ($slot)."
        }
    }

    fun updateSiteVisitStatus(visit: SiteVisitEntity, status: SiteVisitStatus) {
        viewModelScope.launch {
            repository.updateSiteVisitStatus(visit, status)
            if (authUid.isNotBlank() && visit.tenantUserId == authUid) {
                firestoreSync?.upsertSiteVisit(authUid, visit.copy(status = status))
            }
            _bannerMessage.value = "Site visit marked ${status.label}."
        }
    }

    fun createCollaborationRequest(
        property: PropertyEntity,
        requirementSummary: String,
        privateClientDetails: String,
        agreedSplit: String
    ) {
        val current = activeUser.value ?: return
        viewModelScope.launch {
            val collab = BrokerCollaborationEntity(
                id = "collab_${UUID.randomUUID().toString().take(8)}",
                propertyId = property.id,
                propertyTitle = property.title,
                listingBrokerId = property.ownerUserId,
                listingBrokerName = property.brokerName,
                partnerBrokerId = current.id,
                partnerBrokerName = current.fullName,
                requirementSummary = requirementSummary.trim(),
                privateClientDetails = privateClientDetails.trim(),
                clientInfoShared = false,
                agreedBrokerageSplit = agreedSplit.trim(),
                status = CollaborationStatus.PENDING,
                auditHistory = "Collaboration proposed by ${current.fullName}. Client details remain protected until explicit approval."
            )
            repository.createCollaborationRequest(collab)
            if (authUid.isNotBlank()) {
                firestoreSync?.upsertCollaboration(authUid, collab)
            }
            _bannerMessage.value = "Collaboration request sent to ${property.brokerName}."
        }
    }

    fun respondCollaboration(
        collab: BrokerCollaborationEntity,
        status: CollaborationStatus,
        shareClientInfo: Boolean,
        actionLabel: String
    ) {
        val actor = activeUser.value?.fullName ?: "Broker"
        viewModelScope.launch {
            repository.updateCollaboration(collab, status, shareClientInfo, actor, actionLabel)
            if (authUid.isNotBlank()) {
                firestoreSync?.upsertCollaboration(
                    authUid,
                    collab.copy(
                        status = status,
                        clientInfoShared = shareClientInfo,
                        auditHistory = "${collab.auditHistory}\n$actionLabel by $actor"
                    )
                )
            }
            _bannerMessage.value = "Collaboration updated: ${status.label}."
        }
    }

    fun submitReport(targetType: String, targetId: String, targetTitle: String, reason: String, details: String) {
        viewModelScope.launch {
            val report = ReportEntity(
                id = "rep_${UUID.randomUUID().toString().take(8)}",
                targetType = targetType,
                targetId = targetId,
                targetTitle = targetTitle,
                reporterUserId = activeUserId.value,
                reason = reason.trim(),
                details = details.trim()
            )
            repository.submitReport(report)
            if (authUid.isNotBlank()) {
                firestoreSync?.createReport(authUid, report)
            }
            _bannerMessage.value = "Report submitted for moderation review."
        }
    }

    fun updateReportStatus(report: ReportEntity, status: ReportStatus, adminNotes: String) {
        if (!AccessControlPolicy.canModerateUsersOrListings(isVerifiedAdmin.value)) {
            _bannerMessage.value = "Restricted to verified Platform Admins (/admins/{uid})."
            return
        }
        viewModelScope.launch {
            repository.updateReportStatus(report, status, adminNotes)
            _bannerMessage.value = "Report updated to ${status.label}."
        }
    }

    fun verifyUser(user: UserProfileEntity, status: VerificationStatus) {
        if (!AccessControlPolicy.canModerateUsersOrListings(isVerifiedAdmin.value)) {
            _bannerMessage.value = "Restricted to verified Platform Admins (/admins/{uid})."
            return
        }
        viewModelScope.launch {
            repository.verifyUser(user, status)
            _bannerMessage.value = "${user.fullName} verification: ${status.label}."
        }
    }

    fun verifyAgency(agency: AgencyEntity, status: VerificationStatus) {
        if (!AccessControlPolicy.canModerateUsersOrListings(isVerifiedAdmin.value)) {
            _bannerMessage.value = "Restricted to verified Platform Admins (/admins/{uid})."
            return
        }
        viewModelScope.launch {
            repository.verifyAgency(agency, status)
            _bannerMessage.value = "${agency.name} verification: ${status.label}."
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { repository.markNotificationRead(id) }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch { repository.markAllNotificationsRead(activeUserId.value) }
    }

    // --- Gemini AI Assisted Features (Firebase AI Logic) ---

    fun generateAiDescription(
        title: String,
        category: PropertyCategory,
        city: String,
        locality: String,
        carpetAreaSqFt: Int,
        monthlyRentInr: Long,
        furnishingLabel: String,
        floorLabel: String,
        parkingSpaces: Int,
        possessionDate: String,
        amenities: String,
        extraSpecs: String,
        bhkType: BhkType = BhkType.NOT_APPLICABLE,
        bathrooms: Int = 1,
        hasAc: Boolean = false,
        hasKitchen: Boolean = true,
        occupancyType: OccupancyType = OccupancyType.ANY
    ) {
        aiDescriptionJob?.cancel()
        aiDescriptionJob = viewModelScope.launch {
            _aiDescriptionState.value = AiUiState.Loading
            try {
                val result = aiRepository.generatePropertyDescriptionStream(
                    title = title,
                    category = category,
                    city = city,
                    locality = locality,
                    carpetAreaSqFt = carpetAreaSqFt,
                    monthlyRentInr = monthlyRentInr,
                    furnishingLabel = furnishingLabel,
                    floorLabel = floorLabel,
                    parkingSpaces = parkingSpaces,
                    possessionDate = possessionDate,
                    amenities = amenities,
                    extraSpecs = extraSpecs,
                    bhkType = bhkType,
                    bathrooms = bathrooms,
                    hasAc = hasAc,
                    hasKitchen = hasKitchen,
                    occupancyType = occupancyType,
                    onChunk = { partial ->
                        _aiDescriptionState.value = AiUiState.Streaming(partial)
                    }
                )
                _aiDescriptionState.value = AiUiState.Success(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiDescriptionState.value = AiUiState.Error(
                    e.localizedMessage ?: "Could not generate description right now. Please write or retry."
                )
            }
        }
    }

    fun explainFlatmateMatchWithAi(candidate: FlatmateListingEntity, seekerBrief: String) {
        viewModelScope.launch {
            _aiFlatmateExplainState.value = AiUiState.Loading
            try {
                val explanation = aiRepository.explainFlatmateCompatibility(seekerBrief, candidate)
                _aiFlatmateExplainState.value = AiUiState.Success(explanation)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiFlatmateExplainState.value = AiUiState.Error(
                    e.localizedMessage ?: "Unable to explain match right now."
                )
            }
        }
    }

    fun resetFlatmateMatchAi() {
        _aiFlatmateExplainState.value = AiUiState.Idle
    }

    fun resetAiDescription() {
        aiDescriptionJob?.cancel()
        _aiDescriptionState.value = AiUiState.Idle
    }

    fun interpretRequirementWithAi(naturalQuery: String, defaultCity: String) {
        if (naturalQuery.isBlank()) return
        aiRequirementJob?.cancel()
        aiRequirementJob = viewModelScope.launch {
            _aiRequirementState.value = AiUiState.Loading
            try {
                val parsed = aiRepository.interpretRequirement(naturalQuery.trim(), defaultCity)
                _aiRequirementState.value = AiUiState.Success(parsed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiRequirementState.value = AiUiState.Error(
                    e.localizedMessage ?: "Unable to interpret request. Please adjust filters manually."
                )
            }
        }
    }

    fun resetAiRequirement() {
        aiRequirementJob?.cancel()
        _aiRequirementState.value = AiUiState.Idle
    }

    fun suggestFollowUpWithAi(enquiry: EnquiryEntity, property: PropertyEntity?) {
        aiFollowUpJob?.cancel()
        aiFollowUpJob = viewModelScope.launch {
            _aiFollowUpState.value = AiUiState.Loading
            try {
                val suggestion = aiRepository.suggestEnquiryFollowUps(enquiry, property)
                _aiFollowUpState.value = AiUiState.Success(suggestion)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiFollowUpState.value = AiUiState.Error(
                    e.localizedMessage ?: "Unable to generate follow-up suggestions right now."
                )
            }
        }
    }

    fun resetAiFollowUp() {
        aiFollowUpJob?.cancel()
        _aiFollowUpState.value = AiUiState.Idle
    }

    fun setPassportPropertyId(propertyId: String) {
        _selectedPassportPropertyId.value = propertyId
    }

    // --- Module 6: Lease Intelligence ---

    fun extractLeaseFromText(rawText: String, documentName: String) {
        if (rawText.isBlank()) {
            _leaseExtractionState.value = AiUiState.Error("Paste agreement text or upload a document first.")
            return
        }
        aiLeaseJob?.cancel()
        aiLeaseJob = viewModelScope.launch {
            _leaseExtractionState.value = AiUiState.Loading
            try {
                val extracted = aiRepository.extractLeaseFromText(rawText.trim(), documentName.ifBlank { "Pasted Agreement" })
                _leaseExtractionState.value = AiUiState.Success(extracted)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _leaseExtractionState.value = AiUiState.Error(
                    e.localizedMessage ?: "Unable to extract lease clauses. Please verify or enter fields manually."
                )
            }
        }
    }

    fun extractLeaseFromPdfBytes(pdfBytes: ByteArray, documentName: String) {
        if (pdfBytes.isEmpty()) {
            _leaseExtractionState.value = AiUiState.Error("Selected PDF appears empty or unreadable.")
            return
        }
        aiLeaseJob?.cancel()
        aiLeaseJob = viewModelScope.launch {
            _leaseExtractionState.value = AiUiState.Loading
            try {
                val extracted = aiRepository.extractLeaseFromPdfBytes(pdfBytes, documentName)
                _leaseExtractionState.value = AiUiState.Success(extracted)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _leaseExtractionState.value = AiUiState.Error(
                    e.localizedMessage ?: "Could not inspect PDF document. Try pasting text or uploading clear page images."
                )
            }
        }
    }

    fun extractLeaseFromImages(bitmaps: List<Bitmap>, documentName: String) {
        if (bitmaps.isEmpty()) {
            _leaseExtractionState.value = AiUiState.Error("Select at least one lease agreement page photo.")
            return
        }
        aiLeaseJob?.cancel()
        aiLeaseJob = viewModelScope.launch {
            _leaseExtractionState.value = AiUiState.Loading
            try {
                val extracted = aiRepository.extractLeaseFromImages(bitmaps, documentName)
                _leaseExtractionState.value = AiUiState.Success(extracted)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _leaseExtractionState.value = AiUiState.Error(
                    e.localizedMessage ?: "Unable to read lease pages cleanly. Please review manually."
                )
            }
        }
    }

    fun resetLeaseExtraction() {
        aiLeaseJob?.cancel()
        _leaseExtractionState.value = AiUiState.Idle
    }

    fun saveReviewedLeaseRecord(record: LeaseRecordEntity, onSaved: () -> Unit = {}) {
        if (record.reminderEnabled && !record.humanReviewedConfirmed) {
            _bannerMessage.value = "Confirm human legal review before enabling renewal or escalation reminders."
            return
        }
        viewModelScope.launch {
            val uid = authUid.ifBlank { activeUserId.value }
            val now = System.currentTimeMillis()
            val finalRecord = record.copy(
                ownerUserId = uid,
                updatedAt = now
            )
            repository.saveLeaseRecord(finalRecord, createReminderNotification = finalRecord.reminderEnabled)
            if (authUid.isNotBlank()) {
                firestoreSync?.upsertLeaseRecord(authUid, finalRecord)
            }
            if (finalRecord.propertyId.isNotBlank()) {
                val evt = PropertyPassportEventEntity(
                    id = "pp_${UUID.randomUUID().toString().take(8)}",
                    propertyId = finalRecord.propertyId,
                    eventType = "DOCUMENT_REVIEW",
                    title = if (finalRecord.humanReviewedConfirmed) "Lease Reviewed & Linked" else "Lease Draft Logged",
                    detail = "${finalRecord.documentName} • Escalation: ${finalRecord.escalationClause.ifBlank { "Not specified" }} • Renewal: ${finalRecord.renewalDate.ifBlank { "Not specified" }}.",
                    actorName = activeUser.value?.fullName ?: "Broker",
                    createdAt = now
                )
                repository.recordPassportEvent(evt)
                if (authUid.isNotBlank()) {
                    firestoreSync?.addPropertyPassportEvent(authUid, evt)
                }
            }
            _bannerMessage.value = if (finalRecord.reminderEnabled && finalRecord.reminderDate.isNotBlank()) {
                "Verified lease saved and reminder set for ${finalRecord.reminderDate}."
            } else {
                "Lease intelligence record saved."
            }
            onSaved()
        }
    }

    fun deleteLeaseRecord(leaseId: String) {
        viewModelScope.launch {
            repository.deleteLeaseRecord(leaseId)
            if (authUid.isNotBlank()) {
                firestoreSync?.deleteLeaseRecord(authUid, leaseId)
            }
            _bannerMessage.value = "Lease record removed."
        }
    }

    // --- Module 7: Broker Business Assistant ---

    fun askBrokerAssistant(question: String) {
        val trimmed = question.trim()
        if (trimmed.isBlank()) return
        val user = activeUser.value
        val uid = activeUserId.value
        val userMsg = BrokerAssistantMessage(isFromUser = true, text = trimmed)
        _brokerAssistantMessages.update { it + userMsg }
        _brokerAssistantError.value = null

        aiAssistantJob?.cancel()
        aiAssistantJob = viewModelScope.launch {
            _brokerAssistantLoading.value = true
            try {
                val myProps = allProperties.value.filter { it.ownerUserId == uid || (authUid.isNotBlank() && it.ownerUserId == authUid) }
                val myEnquiries = allEnquiries.value.filter { it.brokerUserId == uid || (authUid.isNotBlank() && it.brokerUserId == authUid) }
                val myVisits = allSiteVisits.value.filter { it.brokerUserId == uid || (authUid.isNotBlank() && it.brokerUserId == authUid) }
                val openReqs = allRequirements.value.filter { it.status == "OPEN" }
                val myLeases = allLeaseRecords.value.filter { it.ownerUserId == uid || (authUid.isNotBlank() && it.ownerUserId == authUid) }

                val context = buildString {
                    appendLine("Current Time (IST): ${IndiaFormatting.formatIstDateTime(System.currentTimeMillis())}")
                    appendLine("Logged-in Broker: ${user?.fullName ?: "Broker"} (ID=$uid, Role=${user?.role?.name ?: "BROKER"}, City=${user?.city ?: "Mumbai"}, Verified=${user?.verificationStatus?.name ?: "PENDING"})")
                    appendLine()
                    appendLine("=== MY PROPERTIES (${myProps.size}) ===")
                    if (myProps.isEmpty()) {
                        appendLine("(None)")
                    } else {
                        myProps.forEach { p ->
                            val staleDays = ((System.currentTimeMillis() - p.availabilityConfirmedAt).coerceAtLeast(0L) / 86_400_000L).toInt()
                            appendLine("- propertyId=${p.id} | title=${p.title} | category=${p.category.label} | city=${p.city} | locality=${p.locality} | area=${p.carpetAreaSqFt}sqft | rent=${IndiaFormatting.formatInrCompact(p.monthlyRentInr)} | status=${p.listingStatus.name} | availabilityConfirmedDaysAgo=$staleDays | needsAvailabilityConfirmation=${staleDays >= 14}")
                        }
                    }
                    appendLine()
                    appendLine("=== MY ENQUIRIES (${myEnquiries.size}) ===")
                    if (myEnquiries.isEmpty()) {
                        appendLine("(None)")
                    } else {
                        myEnquiries.forEach { e ->
                            val quality = PropertyIntelligenceEngine.evaluateEnquiryQuality(e)
                            appendLine("- enquiryId=${e.id} | propertyId=${e.propertyId} | property=${e.propertyTitle} (${e.propertyCity}) | tenant=${e.tenantName} | business=${e.businessName} | stage=${e.stage.name} | followUpDate=${e.followUpDate.ifBlank { "None" }} | quality=${quality.tierLabel} | msg=${e.message.take(120)}")
                        }
                    }
                    appendLine()
                    appendLine("=== MY SITE VISITS (${myVisits.size}) ===")
                    if (myVisits.isEmpty()) {
                        appendLine("(None)")
                    } else {
                        myVisits.forEach { v ->
                            appendLine("- visitId=${v.id} | propertyId=${v.propertyId} | property=${v.propertyTitle} | tenant=${v.tenantName} | date=${v.scheduledDate} | slot=${v.scheduledSlot} | status=${v.status.name}")
                        }
                    }
                    appendLine()
                    appendLine("=== OPEN TENANT REQUIREMENTS (${openReqs.size}) ===")
                    if (openReqs.isEmpty()) {
                        appendLine("(None)")
                    } else {
                        openReqs.forEach { r ->
                            val biz = if (r.showBusinessPublicly) r.businessName else "Verified Business Prospect (Identity Protected)"
                            val planCities = com.example.data.model.CityExpansionPlanCodec.decode(r.multiCityPlanJson)
                                .joinToString("; ") { "${it.city}(${it.localities}, maxRent=${it.maxBudgetInr})" }
                            appendLine("- reqId=${r.id} | business=$biz | category=${r.category.label} | city=${r.city} | localities=${r.preferredLocalities} | area=${r.minAreaSqFt}-${r.maxAreaSqFt}sqft | maxBudget=${IndiaFormatting.formatInrCompact(r.maxBudgetInr)} | expansionMode=${r.expansionMode} branches=${r.branchCount} targets=[$planCities]")
                        }
                    }
                    appendLine()
                    appendLine("=== MY LEASE RECORDS (${myLeases.size}) ===")
                    if (myLeases.isEmpty()) {
                        appendLine("(None)")
                    } else {
                        myLeases.forEach { l ->
                            appendLine("- leaseId=${l.id} | doc=${l.documentName} | property=${l.propertyTitle} (${l.propertyId}) | rent=${IndiaFormatting.formatInrCompact(l.monthlyRentInr)} | escalation=${l.escalationClause} | renewalDate=${l.renewalDate} | reminder=${if (l.reminderEnabled) l.reminderDate else "Off"} | humanReviewed=${l.humanReviewedConfirmed}")
                        }
                    }
                }

                val reply: BrokerAssistantReply = aiRepository.answerBrokerQuestion(trimmed, context)
                val botMsg = BrokerAssistantMessage(
                    isFromUser = false,
                    text = reply.answerSummary,
                    highlights = reply.actionableHighlights,
                    referencedPropertyIds = reply.referencedPropertyIds,
                    referencedEnquiryIds = reply.referencedEnquiryIds
                )
                _brokerAssistantMessages.update { it + botMsg }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _brokerAssistantError.value = e.localizedMessage ?: "Assistant could not respond right now. Please try again."
            } finally {
                _brokerAssistantLoading.value = false
            }
        }
    }

    fun clearBrokerAssistantHistory() {
        aiAssistantJob?.cancel()
        _brokerAssistantMessages.value = emptyList()
        _brokerAssistantError.value = null
    }

    // --- Admin-Only AI WhatsApp & Bulk Import Centre ---

    private fun requireAdminForImport(): UserProfileEntity? {
        val user = activeUser.value
        if (user == null || !isVerifiedAdmin.value) {
            _importProgress.update {
                it.copy(errorMessage = "Bulk WhatsApp & spreadsheet imports are strictly restricted to verified Platform Admins (/admins/{uid}).")
            }
            return null
        }
        return user
    }

    fun clearImportError() {
        _importProgress.update { it.copy(errorMessage = null) }
    }

    fun selectImportBatch(batchId: String?) {
        _importProgress.update { it.copy(activeBatchId = batchId) }
    }

    fun importFromPastedText(rawText: String, sourceLabel: String = "Copied WhatsApp Ad", sourceGroupName: String = "WhatsApp Group") {
        if (requireAdminForImport() == null) return
        val inputs = ImportParserAndValidator.splitPastedAds(rawText).map {
            it.copy(sourceGroupName = sourceGroupName.ifBlank { "Copied WhatsApp Ad" })
        }
        if (inputs.isEmpty()) {
            _importProgress.update { it.copy(errorMessage = "Please paste at least one property advertisement to extract.") }
            return
        }
        importTextBatchWithAi(inputs, ImportSourceType.PASTED_TEXT, sourceLabel, sourceGroupName)
    }

    fun importFromWhatsAppText(rawText: String, fileLabel: String, sourceGroupName: String = "") {
        if (requireAdminForImport() == null) return
        val inputs = ImportParserAndValidator.parseWhatsAppExportText(
            rawText = rawText,
            fileLabel = fileLabel,
            includeIrrelevantForAudit = true
        )
        if (inputs.isEmpty()) {
            _importProgress.update { it.copy(errorMessage = "No property advertisements were found in the selected chat export.") }
            return
        }
        val resolvedGroup = sourceGroupName.ifBlank { inputs.firstOrNull()?.sourceGroupName.orEmpty().ifBlank { fileLabel } }
        importTextBatchWithAi(inputs, ImportSourceType.WHATSAPP_EXPORT, fileLabel, resolvedGroup)
    }

    fun importWhatsAppArchiveFromUri(context: Context, uri: Uri, sourceGroupOverride: String = "") {
        val user = requireAdminForImport() ?: return
        aiImportJob?.cancel()
        aiImportJob = viewModelScope.launch {
            val fileName = resolveDisplayName(context, uri)
            val isZip = fileName.endsWith(".zip", ignoreCase = true)
            val batchId = "batch_${UUID.randomUUID().toString().take(8)}"
            _importProgress.value = ImportProgressState(
                isProcessing = true,
                processed = 0,
                total = 1,
                statusLabel = if (isZip) "Unpacking WhatsApp .zip archive & photos…" else "Parsing WhatsApp .txt export…",
                activeBatchId = batchId
            )

            try {
                val (inputs, resolvedGroup, extractedPhotos) = withContext(Dispatchers.IO) {
                    if (isZip) {
                        val outDir = File(context.cacheDir, "wa_import/$batchId")
                        val zipResult = context.contentResolver.openInputStream(uri)?.use { stream ->
                            ImportParserAndValidator.parseWhatsAppZipStream(stream, outDir, fileName)
                        } ?: throw IllegalStateException("Unable to open selected .zip file.")
                        Triple(
                            zipResult.messages,
                            sourceGroupOverride.ifBlank { zipResult.groupName },
                            zipResult.extractedPhotoCount
                        )
                    } else {
                        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            ?: throw IllegalStateException("Unable to read selected chat file.")
                        val msgs = ImportParserAndValidator.parseWhatsAppExportText(
                            rawText = text,
                            fileLabel = fileName,
                            includeIrrelevantForAudit = true
                        )
                        Triple(
                            msgs,
                            sourceGroupOverride.ifBlank { msgs.firstOrNull()?.sourceGroupName ?: fileName.removeSuffix(".txt") },
                            0
                        )
                    }
                }

                if (inputs.isEmpty()) {
                    _importProgress.value = ImportProgressState(
                        isProcessing = false,
                        errorMessage = "No WhatsApp chat messages found inside $fileName."
                    )
                    return@launch
                }

                val now = System.currentTimeMillis()
                val sourceType = if (isZip) ImportSourceType.WHATSAPP_ZIP else ImportSourceType.WHATSAPP_EXPORT
                val batch = ImportBatchEntity(
                    id = batchId,
                    sourceType = sourceType,
                    sourceLabel = fileName,
                    sourceGroupName = resolvedGroup,
                    batchKind = "ADMIN_WHATSAPP",
                    submittedByUserId = user.id,
                    submittedByName = user.fullName,
                    totalItems = inputs.size,
                    processedItems = 0,
                    status = "PROCESSING",
                    auditNote = "Admin WhatsApp import ($resolvedGroup): ${inputs.size} messages, $extractedPhotos attached media file(s) kept private until consent.",
                    createdAt = now,
                    updatedAt = now
                )
                repository.saveImportBatch(batch)
                if (authUid.isNotBlank()) firestoreSync?.upsertImportBatch(authUid, batch)

                _importProgress.value = ImportProgressState(
                    isProcessing = true,
                    processed = 0,
                    total = inputs.size,
                    statusLabel = "Classifying & checking historical status (${inputs.size} messages)…",
                    activeBatchId = batchId
                )

                val existingProps = allProperties.value
                val existingImports = repository.getAllImportRecordsOnce().toMutableList()
                val createdRecords = mutableListOf<PropertyImportRecordEntity>()
                var aiEnrichedCount = 0

                for ((idx, input) in inputs.withIndex()) {
                    _importProgress.update {
                        it.copy(
                            processed = idx,
                            statusLabel = "Processing ${idx + 1} of ${inputs.size} (${input.suggestedMessageClass.shortLabel})…"
                        )
                    }

                    val isActionable = input.suggestedMessageClass != ImportMessageClass.IRRELEVANT
                    // AI-enrich first 6 actionable listings with Gemini; classify remaining bulk messages instantly via local parser + re-extract option
                    val baseRecord = if (isActionable && aiEnrichedCount < 6) {
                        aiEnrichedCount++
                        try {
                            val draft = aiRepository.extractListingFromText(
                                rawAdvertisement = input.rawText,
                                defaultCity = user.city.ifBlank { "Bengaluru" }
                            )
                            buildRecordFromDraft(
                                batchId = batchId,
                                sourceType = sourceType,
                                sourceReference = input.sourceReference,
                                rawAdvertisement = input.rawText,
                                draft = draft,
                                submittedByUserId = user.id,
                                submittedByName = user.fullName,
                                photoRefsCsv = "",
                                parsedInput = input.copy(sourceGroupName = resolvedGroup)
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            buildHeuristicImportRecord(batchId, sourceType, input.copy(sourceGroupName = resolvedGroup), user)
                        }
                    } else {
                        buildHeuristicImportRecord(batchId, sourceType, input.copy(sourceGroupName = resolvedGroup), user)
                    }

                    val enriched = ImportParserAndValidator.enrichWithValidationAndDuplicates(
                        record = baseRecord,
                        existingProperties = existingProps,
                        existingImports = existingImports
                    )
                    createdRecords.add(enriched)
                    existingImports.add(enriched)
                    repository.saveImportRecord(enriched)
                    if (authUid.isNotBlank()) firestoreSync?.upsertImportRecord(authUid, enriched)
                    _importProgress.update { it.copy(processed = idx + 1) }
                }

                val historicalCount = createdRecords.count { it.historicalStatus == HistoricalDataStatus.HISTORICAL }
                val finalBatch = batch.copy(
                    processedItems = createdRecords.size,
                    status = "READY_FOR_REVIEW",
                    auditNote = "Classified ${createdRecords.size} messages from $resolvedGroup ($historicalCount marked Historical Archive).",
                    updatedAt = System.currentTimeMillis()
                )
                repository.saveImportBatch(finalBatch)
                if (authUid.isNotBlank()) firestoreSync?.upsertImportBatch(authUid, finalBatch)

                val audit = AuditLogEntity(
                    id = "audit_${UUID.randomUUID().toString().take(8)}",
                    actorUserId = user.id,
                    actorName = user.fullName,
                    actorRole = user.role.name,
                    action = "WHATSAPP_BATCH_IMPORT",
                    targetType = "IMPORT_BATCH",
                    targetId = batchId,
                    detail = "Imported ${createdRecords.size} WhatsApp messages from $resolvedGroup ($historicalCount historical, $extractedPhotos chat photos quarantined)."
                )
                repository.recordAuditLog(audit)
                if (authUid.isNotBlank()) firestoreSync?.addAuditLog(authUid, audit)

                _importProgress.value = ImportProgressState(
                    isProcessing = false,
                    processed = createdRecords.size,
                    total = createdRecords.size,
                    statusLabel = "Ready: ${createdRecords.size} classified ($historicalCount historical)",
                    activeBatchId = batchId
                )
                _bannerMessage.value = "Imported ${createdRecords.size} WhatsApp messages ($historicalCount locked in Historical Archive until re-confirmed)."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _importProgress.value = ImportProgressState(
                    isProcessing = false,
                    errorMessage = e.localizedMessage ?: "Unable to read WhatsApp archive."
                )
            }
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        return try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) {
                    return cursor.getString(idx).orEmpty().ifBlank { "WhatsApp_Export" }
                }
            }
            uri.lastPathSegment?.substringAfterLast('/') ?: "WhatsApp_Export"
        } catch (_: Exception) {
            uri.lastPathSegment?.substringAfterLast('/') ?: "WhatsApp_Export"
        }
    }

    private fun buildHeuristicImportRecord(
        batchId: String,
        sourceType: ImportSourceType,
        input: ParsedImportInput,
        user: UserProfileEntity
    ): PropertyImportRecordEntity {
        val raw = input.rawText
        val msgClass = input.suggestedMessageClass
        val category = ImportParserAndValidator.inferCategory(raw)
        val bhk = ImportParserAndValidator.inferBhkType(raw)
        val city = ImportParserAndValidator.inferCity(raw, user.city.ifBlank { "Bengaluru" })
        val locality = extractLocalityHint(raw)
        val rent = extractLabeledInr(raw, listOf("rent", "kiraya", "kiraye", "budget", "price", "/mo"))
        val deposit = extractLabeledInr(raw, listOf("deposit", "security", "jama"))
        val area = Regex("""(\d{3,5})\s*(?:sq\.?\s*ft|sqft|sft)""", RegexOption.IGNORE_CASE)
            .find(raw)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val historical = ImportParserAndValidator.evaluateHistoricalStatus(
            originalTimestampMs = input.originalTimestampMs,
            rawText = raw
        )
        val redactedContact = ImportParserAndValidator.redactPhoneHints(raw)
        val status = if (msgClass == ImportMessageClass.IRRELEVANT) ImportRecordStatus.REJECTED else ImportRecordStatus.EXTRACTED

        val title = if (msgClass == ImportMessageClass.IRRELEVANT) {
            "Non-listing chat (${input.senderName.ifBlank { "Member" }})"
        } else {
            val bhkTag = if (bhk != BhkType.NOT_APPLICABLE) "${bhk.shortLabel} " else ""
            "$bhkTag${category.shortLabel} in ${locality.ifBlank { city }}"
        }

        return PropertyImportRecordEntity(
            id = "imp_${UUID.randomUUID().toString().take(8)}",
            batchId = batchId,
            sourceType = sourceType,
            sourceReference = input.sourceReference,
            rawAdvertisementText = raw,
            submittedByUserId = user.id,
            submittedByName = user.fullName,
            title = title,
            category = category,
            bhkType = bhk,
            hasAc = raw.contains("ac", true) || raw.contains("air condition", true),
            hasKitchen = raw.contains("kitchen", true) || category in listOf(PropertyCategory.RESIDENTIAL_FLAT, PropertyCategory.INDEPENDENT_HOUSE),
            roomSharingType = ImportParserAndValidator.inferRoomSharingType(raw, category),
            messageClass = msgClass,
            sourceGroupName = input.sourceGroupName,
            originalMessageTimestampMs = input.originalTimestampMs,
            originalMessageDate = input.originalDateLabel,
            extractionConfidence = if (msgClass == ImportMessageClass.IRRELEVANT) 90 else 72,
            historicalStatus = historical,
            publishingPermissionStatus = PublishingPermissionStatus.PRIVATE_REDACTED,
            whatsappMediaAttachedCsv = input.attachedImageUris.joinToString(","),
            duplicateMessageHash = input.messageHash,
            city = city,
            locality = locality,
            carpetAreaSqFt = area,
            monthlyRentInr = rent,
            securityDepositInr = deposit,
            furnishingStatus = when {
                raw.contains("fully", true) -> FurnishingStatus.FULLY_FURNISHED
                raw.contains("semi", true) -> FurnishingStatus.SEMI_FURNISHED
                raw.contains("unfurn", true) -> FurnishingStatus.UNFURNISHED
                else -> FurnishingStatus.NOT_STATED
            },
            brokerageTerms = when {
                raw.contains("zero brok", true) || raw.contains("no brok", true) || raw.contains("direct owner", true) -> "Zero Brokerage"
                raw.contains("1 month", true) -> "1 Month Rent"
                else -> ""
            },
            availabilityDate = if (raw.contains("immediate", true)) "Immediate" else "",
            extractedContactHint = listOfNotNull(
                input.senderName.takeIf { it.isNotBlank() },
                redactedContact.takeIf { it.isNotBlank() }
            ).joinToString(" • "),
            status = status,
            auditHistory = "${IndiaFormatting.formatIstDateTime(System.currentTimeMillis())}: Classified as ${msgClass.label} (${historical.label}) from ${input.sourceGroupName}."
        )
    }

    private fun extractLabeledInr(raw: String, labels: List<String>): Long {
        val pattern = labels.joinToString("|")
        val match = Regex("""(?:$pattern)[^0-9]{0,16}(?:rs\.?|₹|inr)?\s*(\d+(?:\.\d+)?\s*(?:cr|crore|lac|lakh|l|k)?)""", RegexOption.IGNORE_CASE)
            .find(raw)
        if (match != null) {
            return ImportParserAndValidator.parseInrAmount(match.groupValues[1])
        }
        if (labels.contains("rent")) {
            val fallback = Regex("""(?:₹|rs\.?)\s*(\d+(?:\.\d+)?\s*(?:lac|lakh|l|k))""", RegexOption.IGNORE_CASE).find(raw)
            if (fallback != null) return ImportParserAndValidator.parseInrAmount(fallback.groupValues[1])
        }
        return 0L
    }

    private fun extractLocalityHint(raw: String): String {
        val knownLocalities = listOf(
            "Indiranagar", "HSR Layout", "Koramangala", "Whitefield", "BTM Layout", "Bellandur", "Marathahalli", "Jayanagar",
            "Andheri West", "Andheri East", "Bandra West", "Powai", "Lower Parel", "Malad", "Thane West",
            "Kharadi", "Baner", "Viman Nagar", "Hinjewadi", "Kothrud", "Wakad",
            "Gachibowli", "Madhapur", "Kondapur", "Jubilee Hills", "Banjara Hills",
            "Saket", "Hauz Khas", "Lajpat Nagar", "Dwarka", "Cyber City", "Sector 56", "Sector 62",
            "Velachery", "Adyar", "OMR", "T Nagar", "Navrangpura", "Satellite", "Salt Lake", "New Town"
        )
        return knownLocalities.firstOrNull { raw.contains(it, ignoreCase = true) }.orEmpty()
    }

    fun reExtractImportRecordWithAi(record: PropertyImportRecordEntity) {
        val user = requireAdminForImport() ?: return
        viewModelScope.launch {
            _importProgress.update { it.copy(isProcessing = true, statusLabel = "Re-extracting with AI…") }
            try {
                val draft = aiRepository.extractListingFromText(
                    rawAdvertisement = record.rawAdvertisementText,
                    defaultCity = user.city.ifBlank { "Bengaluru" }
                )
                val updated = ImportParserAndValidator.enrichWithValidationAndDuplicates(
                    record.copy(
                        title = draft.title.ifBlank { record.title },
                        category = draft.category,
                        bhkType = draft.bhkType,
                        bathrooms = draft.bathrooms,
                        hasAc = draft.hasAc,
                        hasKitchen = draft.hasKitchen,
                        roomSharingType = draft.roomSharingType,
                        messageClass = draft.messageClass,
                        extractionConfidence = draft.extractionConfidence,
                        city = draft.city.ifBlank { record.city },
                        locality = draft.locality.ifBlank { record.locality },
                        carpetAreaSqFt = draft.carpetAreaSqFt.takeIf { it > 0 } ?: record.carpetAreaSqFt,
                        monthlyRentInr = draft.monthlyRentInr.takeIf { it > 0L } ?: record.monthlyRentInr,
                        securityDepositInr = draft.securityDepositInr.takeIf { it > 0L } ?: record.securityDepositInr,
                        maintenanceInr = draft.maintenanceInr,
                        floorLabel = draft.floorLabel.ifBlank { record.floorLabel },
                        furnishingStatus = draft.furnishingStatus,
                        amenitiesCsv = draft.amenitiesCsv.ifBlank { record.amenitiesCsv },
                        brokerageTerms = draft.brokerageTerms.ifBlank { record.brokerageTerms },
                        availabilityDate = draft.availabilityDate.ifBlank { record.availabilityDate },
                        updatedAt = System.currentTimeMillis(),
                        auditHistory = "${record.auditHistory}\n${IndiaFormatting.formatIstDateTime(System.currentTimeMillis())}: Re-extracted via Gemini AI."
                    ),
                    allProperties.value
                )
                repository.saveImportRecord(updated)
                if (authUid.isNotBlank()) firestoreSync?.upsertImportRecord(authUid, updated)
                _bannerMessage.value = "AI re-extraction complete (${updated.messageClass.shortLabel})."
            } catch (e: Exception) {
                _bannerMessage.value = e.localizedMessage ?: "AI extraction failed."
            } finally {
                _importProgress.update { it.copy(isProcessing = false, statusLabel = "") }
            }
        }
    }

    fun importFromSpreadsheetRows(
        inputs: List<ParsedImportInput>,
        sourceType: ImportSourceType,
        fileLabel: String
    ) {
        val user = requireAdminForImport() ?: return
        if (inputs.isEmpty()) {
            _importProgress.update { it.copy(errorMessage = "No data rows found in $fileLabel.") }
            return
        }
        aiImportJob?.cancel()
        aiImportJob = viewModelScope.launch {
            val batchId = "batch_${UUID.randomUUID().toString().take(8)}"
            val now = System.currentTimeMillis()
            val batch = ImportBatchEntity(
                id = batchId,
                sourceType = sourceType,
                sourceLabel = fileLabel,
                sourceGroupName = fileLabel,
                batchKind = "ADMIN_SPREADSHEET",
                submittedByUserId = user.id,
                submittedByName = user.fullName,
                totalItems = inputs.size,
                processedItems = 0,
                status = "PROCESSING",
                auditNote = "Structured import from $fileLabel (${inputs.size} rows)",
                createdAt = now,
                updatedAt = now
            )
            repository.saveImportBatch(batch)
            if (authUid.isNotBlank()) firestoreSync?.upsertImportBatch(authUid, batch)
            _importProgress.value = ImportProgressState(
                isProcessing = true,
                processed = 0,
                total = inputs.size,
                statusLabel = "Validating spreadsheet rows…",
                activeBatchId = batchId
            )

            val existing = allProperties.value
            val records = inputs.mapIndexed { idx, input ->
                val rawRecord = ImportParserAndValidator.buildRecordFromStructuredRow(
                    batchId = batchId,
                    sourceType = sourceType,
                    input = input,
                    submittedByUserId = user.id,
                    submittedByName = user.fullName,
                    defaultCity = user.city.ifBlank { "Bengaluru" }
                )
                val enriched = ImportParserAndValidator.enrichWithValidationAndDuplicates(rawRecord, existing)
                _importProgress.update { it.copy(processed = idx + 1) }
                enriched
            }

            repository.saveImportRecords(records)
            if (authUid.isNotBlank()) {
                records.forEach { firestoreSync?.upsertImportRecord(authUid, it) }
            }
            val doneBatch = batch.copy(
                processedItems = records.size,
                status = "READY_FOR_REVIEW",
                updatedAt = System.currentTimeMillis()
            )
            repository.saveImportBatch(doneBatch)
            if (authUid.isNotBlank()) firestoreSync?.upsertImportBatch(authUid, doneBatch)
            _importProgress.value = ImportProgressState(
                isProcessing = false,
                processed = records.size,
                total = records.size,
                statusLabel = "Ready for review (${records.size} rows)",
                activeBatchId = batchId
            )
            _bannerMessage.value = "Imported ${records.size} rows as private drafts for review."
        }
    }

    private fun importTextBatchWithAi(
        inputs: List<ParsedImportInput>,
        sourceType: ImportSourceType,
        sourceLabel: String,
        sourceGroupName: String = sourceLabel
    ) {
        val user = requireAdminForImport() ?: return
        aiImportJob?.cancel()
        aiImportJob = viewModelScope.launch {
            val batchId = "batch_${UUID.randomUUID().toString().take(8)}"
            val now = System.currentTimeMillis()
            val batch = ImportBatchEntity(
                id = batchId,
                sourceType = sourceType,
                sourceLabel = sourceLabel,
                submittedByUserId = user.id,
                submittedByName = user.fullName,
                totalItems = inputs.size,
                processedItems = 0,
                status = "PROCESSING",
                auditNote = "AI extraction from $sourceLabel (${inputs.size} items)",
                createdAt = now,
                updatedAt = now
            )
            repository.saveImportBatch(batch)
            if (authUid.isNotBlank()) firestoreSync?.upsertImportBatch(authUid, batch)
            _importProgress.value = ImportProgressState(
                isProcessing = true,
                processed = 0,
                total = inputs.size,
                statusLabel = "Extracting structured details with AI…",
                activeBatchId = batchId
            )

            val existing = allProperties.value
            val createdRecords = mutableListOf<PropertyImportRecordEntity>()
            var failureCount = 0
            var lastErrorMsg: String? = null

            for ((idx, input) in inputs.withIndex()) {
                _importProgress.update {
                    it.copy(
                        processed = idx,
                        statusLabel = "Extracting ${idx + 1} of ${inputs.size}: ${input.sourceReference}"
                    )
                }
                val record = try {
                    val draft = aiRepository.extractListingFromText(
                        rawAdvertisement = input.rawText,
                        defaultCity = user.city.ifBlank { "Mumbai" }
                    )
                    buildRecordFromDraft(
                        batchId = batchId,
                        sourceType = sourceType,
                        sourceReference = input.sourceReference,
                        rawAdvertisement = input.rawText,
                        draft = draft,
                        submittedByUserId = user.id,
                        submittedByName = user.fullName,
                        photoRefsCsv = ""
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failureCount++
                    lastErrorMsg = e.localizedMessage ?: "AI extraction failed"
                    PropertyImportRecordEntity(
                        id = "imp_${UUID.randomUUID().toString().take(8)}",
                        batchId = batchId,
                        sourceType = sourceType,
                        sourceReference = input.sourceReference,
                        rawAdvertisementText = input.rawText,
                        submittedByUserId = user.id,
                        submittedByName = user.fullName,
                        city = user.city.ifBlank { "Mumbai" },
                        validationWarningsCsv = "AI extraction error: $lastErrorMsg — review raw ad & complete manually.",
                        auditHistory = "${IndiaFormatting.formatIstDateTime(System.currentTimeMillis())}: AI extraction failed; raw ad preserved for manual review."
                    )
                }

                val enriched = ImportParserAndValidator.enrichWithValidationAndDuplicates(record, existing)
                createdRecords.add(enriched)
                repository.saveImportRecord(enriched)
                if (authUid.isNotBlank()) firestoreSync?.upsertImportRecord(authUid, enriched)

                val progressBatch = batch.copy(
                    processedItems = idx + 1,
                    updatedAt = System.currentTimeMillis()
                )
                repository.saveImportBatch(progressBatch)
                _importProgress.update { it.copy(processed = idx + 1) }
            }

            if (inputs.size == 1 && failureCount == 1) {
                val doneBatch = batch.copy(
                    processedItems = 1,
                    status = "READY_FOR_REVIEW",
                    auditNote = "AI extraction failed; preserved raw text for manual editing.",
                    updatedAt = System.currentTimeMillis()
                )
                repository.saveImportBatch(doneBatch)
                if (authUid.isNotBlank()) firestoreSync?.upsertImportBatch(authUid, doneBatch)
                _importProgress.value = ImportProgressState(
                    isProcessing = false,
                    processed = 1,
                    total = 1,
                    statusLabel = "Needs manual review",
                    errorMessage = "AI extraction encountered an issue ($lastErrorMsg). Raw text is preserved below so you can edit or retry.",
                    activeBatchId = batchId
                )
                return@launch
            }

            val finalBatch = batch.copy(
                processedItems = createdRecords.size,
                status = "READY_FOR_REVIEW",
                auditNote = if (failureCount > 0) "Processed ${createdRecords.size} items ($failureCount needed manual entry)." else "All ${createdRecords.size} items extracted for review.",
                updatedAt = System.currentTimeMillis()
            )
            repository.saveImportBatch(finalBatch)
            if (authUid.isNotBlank()) firestoreSync?.upsertImportBatch(authUid, finalBatch)
            _importProgress.value = ImportProgressState(
                isProcessing = false,
                processed = createdRecords.size,
                total = createdRecords.size,
                statusLabel = "Extraction complete",
                errorMessage = if (failureCount > 0) "$failureCount item(s) could not be auto-extracted and are saved with raw text for manual edit." else null,
                activeBatchId = batchId
            )
            _bannerMessage.value = "${createdRecords.size} imported candidate(s) ready for review as private drafts."
        }
    }

    fun importFromImages(
        images: List<Triple<String, String, Bitmap>>,
        sourceLabel: String = "Authorized Brochures & Photos"
    ) {
        val user = requireAdminForImport() ?: return
        if (images.isEmpty()) {
            _importProgress.update { it.copy(errorMessage = "Please select at least one permitted photo or brochure.") }
            return
        }
        aiImportJob?.cancel()
        aiImportJob = viewModelScope.launch {
            val batchId = "batch_${UUID.randomUUID().toString().take(8)}"
            val now = System.currentTimeMillis()
            val batch = ImportBatchEntity(
                id = batchId,
                sourceType = ImportSourceType.IMAGE_BROCHURE,
                sourceLabel = sourceLabel,
                sourceGroupName = sourceLabel,
                batchKind = "ADMIN_IMAGE",
                submittedByUserId = user.id,
                submittedByName = user.fullName,
                totalItems = images.size,
                processedItems = 0,
                status = "PROCESSING",
                auditNote = "Multimodal brochure/photo extraction (${images.size} images)",
                createdAt = now,
                updatedAt = now
            )
            repository.saveImportBatch(batch)
            if (authUid.isNotBlank()) firestoreSync?.upsertImportBatch(authUid, batch)
            _importProgress.value = ImportProgressState(
                isProcessing = true,
                processed = 0,
                total = images.size,
                statusLabel = "Reading visible property details from image…",
                activeBatchId = batchId
            )

            val existing = allProperties.value
            val createdRecords = mutableListOf<PropertyImportRecordEntity>()
            var failureCount = 0
            var lastErrorMsg: String? = null

            for ((idx, entry) in images.withIndex()) {
                val (refName, photoRef, bitmap) = entry
                _importProgress.update {
                    it.copy(processed = idx, statusLabel = "Analyzing image ${idx + 1} of ${images.size}…")
                }
                val record = try {
                    val draft = aiRepository.extractListingFromImage(
                        bitmap = bitmap,
                        sourceLabel = refName,
                        defaultCity = user.city.ifBlank { "Bengaluru" }
                    )
                    buildRecordFromDraft(
                        batchId = batchId,
                        sourceType = ImportSourceType.IMAGE_BROCHURE,
                        sourceReference = refName,
                        rawAdvertisement = "Visible brochure/photo details extracted from $refName (${draft.title.ifBlank { draft.locality }})",
                        draft = draft,
                        submittedByUserId = user.id,
                        submittedByName = user.fullName,
                        photoRefsCsv = photoRef
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failureCount++
                    lastErrorMsg = e.localizedMessage ?: "Image extraction failed"
                    PropertyImportRecordEntity(
                        id = "imp_${UUID.randomUUID().toString().take(8)}",
                        batchId = batchId,
                        sourceType = ImportSourceType.IMAGE_BROCHURE,
                        sourceReference = refName,
                        rawAdvertisementText = "Uploaded authorized image: $refName",
                        submittedByUserId = user.id,
                        submittedByName = user.fullName,
                        city = user.city.ifBlank { "Bengaluru" },
                        photoRefsCsv = photoRef,
                        validationWarningsCsv = "Image extraction error: $lastErrorMsg — enter visible facts manually.",
                        auditHistory = "${IndiaFormatting.formatIstDateTime(System.currentTimeMillis())}: Image upload preserved; manual completion needed."
                    )
                }

                val enriched = ImportParserAndValidator.enrichWithValidationAndDuplicates(record, existing)
                createdRecords.add(enriched)
                repository.saveImportRecord(enriched)
                if (authUid.isNotBlank()) firestoreSync?.upsertImportRecord(authUid, enriched)
                _importProgress.update { it.copy(processed = idx + 1) }
            }

            val finalBatch = batch.copy(
                processedItems = createdRecords.size,
                status = "READY_FOR_REVIEW",
                auditNote = if (failureCount > 0) "Processed ${createdRecords.size} images ($failureCount failed auto-read)." else "Extracted ${createdRecords.size} image(s) for review.",
                updatedAt = System.currentTimeMillis()
            )
            repository.saveImportBatch(finalBatch)
            if (authUid.isNotBlank()) firestoreSync?.upsertImportBatch(authUid, finalBatch)
            _importProgress.value = ImportProgressState(
                isProcessing = false,
                processed = createdRecords.size,
                total = createdRecords.size,
                statusLabel = "Image extraction complete",
                errorMessage = if (failureCount > 0) "$failureCount image(s) could not be read automatically ($lastErrorMsg). Please verify fields manually." else null,
                activeBatchId = batchId
            )
            _bannerMessage.value = "Processed ${createdRecords.size} image candidate(s). Confirm mandate & availability before publishing."
        }
    }

    private fun buildRecordFromDraft(
        batchId: String,
        sourceType: ImportSourceType,
        sourceReference: String,
        rawAdvertisement: String,
        draft: ExtractedListingDraft,
        submittedByUserId: String,
        submittedByName: String,
        photoRefsCsv: String,
        parsedInput: ParsedImportInput? = null
    ): PropertyImportRecordEntity {
        val nowLabel = IndiaFormatting.formatIstDateTime(System.currentTimeMillis())
        val originalTs = parsedInput?.originalTimestampMs ?: 0L
        val historical = ImportParserAndValidator.evaluateHistoricalStatus(
            originalTimestampMs = originalTs,
            rawText = rawAdvertisement,
            availabilityDate = draft.availabilityDate
        )
        return PropertyImportRecordEntity(
            id = "imp_${UUID.randomUUID().toString().take(8)}",
            batchId = batchId,
            sourceType = sourceType,
            sourceReference = sourceReference,
            rawAdvertisementText = rawAdvertisement,
            submittedByUserId = submittedByUserId,
            submittedByName = submittedByName,
            title = draft.title,
            category = draft.category,
            bhkType = draft.bhkType,
            bathrooms = draft.bathrooms,
            roomSharingType = draft.roomSharingType,
            hasAc = draft.hasAc,
            hasKitchen = draft.hasKitchen,
            messageClass = draft.messageClass,
            sourceGroupName = parsedInput?.sourceGroupName ?: sourceType.label,
            originalMessageTimestampMs = originalTs,
            originalMessageDate = parsedInput?.originalDateLabel ?: "",
            extractionConfidence = draft.extractionConfidence,
            historicalStatus = historical,
            publishingPermissionStatus = PublishingPermissionStatus.PRIVATE_REDACTED,
            whatsappMediaAttachedCsv = parsedInput?.attachedImageUris?.joinToString(",") ?: "",
            duplicateMessageHash = parsedInput?.messageHash ?: ImportParserAndValidator.computeMessageHash(rawAdvertisement),
            city = draft.city,
            locality = draft.locality,
            address = draft.address,
            pinCode = draft.pinCode,
            carpetAreaSqFt = draft.carpetAreaSqFt,
            builtUpAreaSqFt = draft.builtUpAreaSqFt,
            monthlyRentInr = draft.monthlyRentInr,
            securityDepositInr = draft.securityDepositInr,
            maintenanceInr = draft.maintenanceInr,
            floorLabel = draft.floorLabel,
            furnishingStatus = draft.furnishingStatus,
            amenitiesCsv = draft.amenitiesCsv,
            brokerageTerms = draft.brokerageTerms,
            availabilityDate = draft.availabilityDate,
            photoRefsCsv = photoRefsCsv,
            extractedContactHint = draft.extractedContactHint,
            missingFieldsCsv = draft.missingFields.joinToString(", "),
            auditHistory = "$nowLabel: Extracted from $sourceReference by $submittedByName (kept private until approved)."
        )
    }

    fun updateImportRecord(record: PropertyImportRecordEntity) {
        viewModelScope.launch {
            val nowLabel = IndiaFormatting.formatIstDateTime(System.currentTimeMillis())
            val enriched = ImportParserAndValidator.enrichWithValidationAndDuplicates(
                record.copy(
                    updatedAt = System.currentTimeMillis(),
                    auditHistory = "${record.auditHistory}\n$nowLabel: Edited & re-validated."
                ),
                allProperties.value
            )
            repository.saveImportRecord(enriched)
            if (authUid.isNotBlank()) firestoreSync?.upsertImportRecord(authUid, enriched)
            _bannerMessage.value = "Import record updated and re-validated."
        }
    }

    fun saveImportedRecordAsPrivateDraft(record: PropertyImportRecordEntity) {
        val user = requireAdminForImport() ?: return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val nowLabel = IndiaFormatting.formatIstDateTime(now)
            val propertyId = record.linkedPropertyId.ifBlank { "prop_${UUID.randomUUID().toString().take(8)}" }
            val prop = buildPropertyFromImportRecord(record, user, propertyId, ListingStatus.DRAFT)
            repository.savePropertyListing(prop)
            if (authUid.isNotBlank()) {
                firestoreSync?.upsertProperty(authUid, prop)
                firestoreSync?.addPropertyPassportEvent(
                    authUid,
                    PropertyPassportEventEntity(
                        id = "pp_${UUID.randomUUID().toString().take(8)}",
                        propertyId = prop.id,
                        eventType = "IMPORT_DRAFT",
                        title = "Imported as Private Draft",
                        detail = "Source: ${record.sourceReference} • Mandate: ${record.authorizationStatus.label}.",
                        actorName = user.fullName
                    )
                )
            }

            val updatedRecord = ImportParserAndValidator.enrichWithValidationAndDuplicates(
                record.copy(
                    status = ImportRecordStatus.PRIVATE_DRAFT,
                    linkedPropertyId = propertyId,
                    updatedAt = now,
                    auditHistory = "${record.auditHistory}\n$nowLabel: Saved as Private Draft ($propertyId) by ${user.fullName}."
                ),
                allProperties.value
            )
            repository.saveImportRecord(updatedRecord)
            if (authUid.isNotBlank()) firestoreSync?.upsertImportRecord(authUid, updatedRecord)
            _bannerMessage.value = "Saved '${prop.title}' as a private draft."
        }
    }

    fun reconfirmHistoricalAndPublish(record: PropertyImportRecordEntity, confirmationNote: String) {
        val updated = record.copy(
            historicalStatus = HistoricalDataStatus.FRESH_CONFIRMED,
            availabilityDate = record.availabilityDate.ifBlank { "Re-confirmed Live" },
            adminReviewNotes = confirmationNote.ifBlank { "Owner/broker confirmed still available." }
        )
        publishImportedRecord(updated)
    }

    fun publishImportedRecord(record: PropertyImportRecordEntity) {
        val user = requireAdminForImport() ?: return
        if (record.historicalStatus == HistoricalDataStatus.HISTORICAL) {
            _bannerMessage.value = "Historical WhatsApp records cannot go live until owner/broker re-confirms availability."
            return
        }
        if (!record.authorizationConfirmed || !record.contactPhotoConsentConfirmed || !record.brokerFactsConfirmed) {
            _bannerMessage.value = "Confirm owner authorization, contact/photo consent, and verified facts before publishing."
            return
        }
        if (record.title.trim().length < 5 || record.city.isBlank() || record.locality.isBlank() ||
            record.monthlyRentInr <= 0L
        ) {
            _bannerMessage.value = "Complete required fields (Title, City, Locality, Monthly Rent) before publishing."
            return
        }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val nowLabel = IndiaFormatting.formatIstDateTime(now)

            // Route FLATMATE_WANTED to separate Flatmate Discovery module!
            if (record.messageClass == ImportMessageClass.FLATMATE_WANTED) {
                val flatmate = FlatmateListingEntity(
                    id = "fm_${UUID.randomUUID().toString().take(8)}",
                    posterUserId = user.id,
                    posterName = record.extractedContactHint.substringBefore("•").trim().ifBlank { "Verified Member" },
                    posterRoleLabel = "WhatsApp Group Import (Verified)",
                    listingIntent = FlatmateIntent.LOOKING_FOR_FLATMATE,
                    title = record.title.trim(),
                    city = record.city.trim(),
                    state = IndiaGeoData.cityToState[record.city.trim()] ?: "Karnataka",
                    locality = record.locality.trim(),
                    bhkConfiguration = if (record.bhkType == BhkType.NOT_APPLICABLE) BhkType.BHK_2 else record.bhkType,
                    roomType = record.roomSharingType,
                    occupancyType = OccupancyType.WORKING_PROFESSIONALS,
                    furnishingStatus = record.furnishingStatus,
                    rentPerPersonInr = record.monthlyRentInr.coerceAtLeast(1L),
                    depositPerPersonInr = record.securityDepositInr,
                    maintenancePerPersonInr = record.maintenanceInr,
                    brokerageNote = record.brokerageTerms.ifBlank { "Zero Brokerage" },
                    moveInDate = record.availabilityDate.ifBlank { "Immediate" },
                    amenitiesCsv = record.amenitiesCsv.ifBlank { "Wi-Fi,Kitchen" },
                    photoRefsCsv = if (record.contactPhotoConsentConfirmed && record.whatsappMediaAttachedCsv.isNotBlank()) {
                        record.whatsappMediaAttachedCsv
                    } else {
                        "drawable:img_flatmate_coliving"
                    },
                    contactMasked = record.extractedContactHint,
                    hideContactUntilConnected = true,
                    status = ListingStatus.ACTIVE,
                    isVerifiedPoster = true,
                    historicalStatus = HistoricalDataStatus.FRESH_CONFIRMED
                )
                repository.saveFlatmateListing(flatmate)
                if (authUid.isNotBlank()) firestoreSync?.upsertFlatmateListing(authUid, flatmate)
                val updatedRecord = record.copy(
                    status = ImportRecordStatus.PUBLISHED,
                    linkedPropertyId = flatmate.id,
                    publishingPermissionStatus = PublishingPermissionStatus.OWNER_OR_BROKER_CONSENT,
                    updatedAt = now,
                    auditHistory = "${record.auditHistory}\n$nowLabel: Published to Find a Flatmate (${flatmate.id}) by ${user.fullName}."
                )
                repository.saveImportRecord(updatedRecord)
                if (authUid.isNotBlank()) firestoreSync?.upsertImportRecord(authUid, updatedRecord)
                _bannerMessage.value = "Published to Find a Flatmate!"
                return@launch
            }

            val propertyId = record.linkedPropertyId.ifBlank { "prop_${UUID.randomUUID().toString().take(8)}" }
            val hasCrossBrokerDup = record.potentialDuplicatePropertyId.isNotBlank() &&
                record.potentialDuplicateOwnerId.isNotBlank() &&
                record.potentialDuplicateOwnerId != user.id &&
                !record.adminReviewNotes.contains("Keep Separate", ignoreCase = true)

            val targetStatus = if (hasCrossBrokerDup) ListingStatus.PENDING_APPROVAL else ListingStatus.ACTIVE
            val prop = buildPropertyFromImportRecord(record, user, propertyId, targetStatus)
                .copy(isDuplicateFlagged = record.potentialDuplicateScore >= 60)

            repository.savePropertyListing(prop)
            if (authUid.isNotBlank()) {
                firestoreSync?.upsertProperty(authUid, prop)
                firestoreSync?.addPropertyPassportEvent(
                    authUid,
                    PropertyPassportEventEntity(
                        id = "pp_${UUID.randomUUID().toString().take(8)}",
                        propertyId = prop.id,
                        eventType = if (hasCrossBrokerDup) "DUPLICATE_CHECK" else "IMPORT_PUBLISHED",
                        title = "Imported Listing Approved (${targetStatus.label})",
                        detail = "Source: ${record.sourceReference} • Consent & fresh availability confirmed by ${user.fullName}.",
                        actorName = user.fullName
                    )
                )
            }

            val updatedRecord = ImportParserAndValidator.enrichWithValidationAndDuplicates(
                record.copy(
                    status = ImportRecordStatus.PUBLISHED,
                    linkedPropertyId = propertyId,
                    publishingPermissionStatus = PublishingPermissionStatus.OWNER_OR_BROKER_CONSENT,
                    updatedAt = now,
                    auditHistory = "${record.auditHistory}\n$nowLabel: Approved & published as ${targetStatus.label} ($propertyId) by ${user.fullName}."
                ),
                allProperties.value
            )
            repository.saveImportRecord(updatedRecord)
            if (authUid.isNotBlank()) firestoreSync?.upsertImportRecord(authUid, updatedRecord)

            val audit = AuditLogEntity(
                id = "audit_${UUID.randomUUID().toString().take(8)}",
                actorUserId = user.id,
                actorName = user.fullName,
                actorRole = user.role.name,
                action = "IMPORT_PUBLISHED",
                targetType = "PROPERTY",
                targetId = propertyId,
                detail = "Published WhatsApp import '${prop.title}' (${record.sourceGroupName})."
            )
            repository.recordAuditLog(audit)
            if (authUid.isNotBlank()) firestoreSync?.addAuditLog(authUid, audit)

            allImportBatches.value.firstOrNull { it.id == record.batchId }?.let { batch ->
                val newApproved = batch.approvedCount + 1
                val updatedBatch = batch.copy(
                    approvedCount = newApproved,
                    status = if (newApproved >= batch.totalItems) "COMPLETED" else "READY_FOR_REVIEW",
                    updatedAt = now
                )
                repository.saveImportBatch(updatedBatch)
                if (authUid.isNotBlank()) firestoreSync?.upsertImportBatch(authUid, updatedBatch)
            }

            _bannerMessage.value = if (hasCrossBrokerDup) {
                "Published for Admin duplicate review (cross-broker listing kept separate)."
            } else {
                "Imported listing published live to PropSetu!"
            }
        }
    }

    fun reviewOrDiscardImportRecord(
        record: PropertyImportRecordEntity,
        newStatus: ImportRecordStatus,
        adminNote: String
    ) {
        val actor = activeUser.value?.fullName ?: "Admin Reviewer"
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val nowLabel = IndiaFormatting.formatIstDateTime(now)
            val updated = record.copy(
                status = newStatus,
                adminReviewNotes = adminNote.ifBlank { record.adminReviewNotes },
                updatedAt = now,
                auditHistory = "${record.auditHistory}\n$nowLabel: ${newStatus.label} by $actor${if (adminNote.isNotBlank()) " — $adminNote" else ""}."
            )
            repository.saveImportRecord(updated)
            if (authUid.isNotBlank() && record.submittedByUserId == authUid) {
                firestoreSync?.upsertImportRecord(authUid, updated)
            }
            _bannerMessage.value = "Record updated (${newStatus.label})."
        }
    }

    private fun buildPropertyFromImportRecord(
        record: PropertyImportRecordEntity,
        user: UserProfileEntity,
        propertyId: String,
        listingStatus: ListingStatus
    ): PropertyEntity {
        val city = record.city.trim().ifBlank { user.city.ifBlank { "Bengaluru" } }
        val state = IndiaGeoData.cityToState[city] ?: user.state.ifBlank { "Karnataka" }
        val (lat, lng) = when (city.lowercase()) {
            "bengaluru" -> 12.9716 to 77.5946
            "new delhi" -> 28.6139 to 77.2090
            "gurugram" -> 28.4595 to 77.0266
            "noida" -> 28.5355 to 77.3910
            "pune" -> 18.5204 to 73.8567
            "hyderabad" -> 17.3850 to 78.4867
            "chennai" -> 13.0827 to 80.2707
            "ahmedabad" -> 23.0225 to 72.5714
            "kolkata" -> 22.5726 to 88.3639
            else -> 19.0760 to 72.8777
        }
        val effectiveCarpet = record.carpetAreaSqFt.coerceAtLeast(0)
        val builtUp = record.builtUpAreaSqFt.coerceAtLeast(0)
        val defaultPhoto = when (record.category) {
            PropertyCategory.RESIDENTIAL_FLAT, PropertyCategory.STUDIO_APARTMENT -> "drawable:img_residential_flat"
            PropertyCategory.INDEPENDENT_HOUSE -> "drawable:img_independent_house"
            PropertyCategory.PG_COLIVING, PropertyCategory.HOSTEL, PropertyCategory.SINGLE_ROOM -> "drawable:img_pg_hostel"
            PropertyCategory.SHARED_ROOM, PropertyCategory.FLATMATE_SHARE, PropertyCategory.COLIVING -> "drawable:img_flatmate_coliving"
            PropertyCategory.WAREHOUSE, PropertyCategory.INDUSTRIAL_SHED, PropertyCategory.FACTORY ->
                "drawable:img_warehouse_logistics"
            PropertyCategory.RETAIL_SHOP, PropertyCategory.SHOWROOM, PropertyCategory.HOSPITALITY ->
                "drawable:img_retail_showroom"
            else -> "drawable:img_office_space"
        }
        val consentedChatPhotos = if (record.contactPhotoConsentConfirmed) record.whatsappMediaAttachedCsv else ""
        val finalPhotoCsv = record.photoRefsCsv.ifBlank { consentedChatPhotos }.ifBlank { defaultPhoto }
        val cleanPin = record.pinCode.filter(Char::isDigit).let { if (it.length == 6) it else "560038" }
        val phoneDigits = user.phone.filter(Char::isDigit)
        val maskedPhone = record.extractedContactHint.ifBlank {
            if (phoneDigits.length >= 5) "+91 ${phoneDigits.take(5)} •••••" else "+91 98200 •••••"
        }
        return PropertyEntity(
            id = propertyId,
            ownerUserId = user.id,
            agencyId = user.agencyId,
            title = record.title.trim().ifBlank { "${record.category.shortLabel} in ${record.locality.ifBlank { city }}" },
            category = record.category,
            description = buildString {
                append("${record.title.ifBlank { record.category.label }} available in ${record.locality.ifBlank { city }}, $city.")
                if (record.floorLabel.isNotBlank()) append(" Located on ${record.floorLabel}.")
                if (record.amenitiesCsv.isNotBlank()) append(" Amenities: ${record.amenitiesCsv}.")
                if (record.brokerageTerms.isNotBlank()) append(" Brokerage: ${record.brokerageTerms}.")
            },
            state = state,
            city = city,
            locality = record.locality.trim().ifBlank { "Central" },
            address = record.address.trim().ifBlank { "${record.locality.ifBlank { "Residential Sector" }}, $city" },
            pinCode = cleanPin,
            latitude = lat,
            longitude = lng,
            carpetAreaSqFt = effectiveCarpet,
            builtUpAreaSqFt = builtUp,
            monthlyRentInr = record.monthlyRentInr.coerceAtLeast(1L),
            securityDepositInr = record.securityDepositInr.coerceAtLeast(0L),
            maintenanceInr = record.maintenanceInr.coerceAtLeast(0L),
            floorLabel = record.floorLabel.ifBlank { "2nd Floor" },
            furnishingStatus = record.furnishingStatus,
            parkingSpaces = 1,
            possessionDate = record.availabilityDate.ifBlank { "Immediate" },
            brokerageTerms = record.brokerageTerms.ifBlank { "Zero Brokerage" },
            amenitiesCsv = record.amenitiesCsv,
            photoRefsCsv = finalPhotoCsv,
            bhkType = record.bhkType,
            bathrooms = record.bathrooms.coerceAtLeast(1),
            roomSharingType = record.roomSharingType,
            hasAc = record.hasAc,
            hasKitchen = record.hasKitchen,
            historicalStatus = record.historicalStatus,
            sourceGroup = record.sourceGroupName,
            originalMessageDate = record.originalMessageDate,
            brokerName = user.fullName,
            brokerPhoneMasked = maskedPhone,
            authorizationStatus = record.authorizationStatus,
            listingStatus = listingStatus,
            availabilityConfirmedAt = System.currentTimeMillis(),
            isVerifiedBroker = user.verificationStatus == VerificationStatus.VERIFIED,
            isDuplicateFlagged = record.potentialDuplicateScore >= 60,
            updatedAt = System.currentTimeMillis()
        )
    }

    // --- Admin-Only WhatsApp CSV Candidate Import & Controlled Conversion ---

    private fun requireAdminForWhatsAppCsv(): UserProfileEntity? {
        val user = activeUser.value
        if (user == null || !isVerifiedAdmin.value) {
            _whatsAppCsvProgress.update {
                it.copy(errorMessage = "WhatsApp CSV candidate archive and personal contact details are strictly restricted to verified Platform Admins (/admins/{uid}).")
            }
            return null
        }
        return user
    }

    fun clearWhatsAppCsvError() {
        _whatsAppCsvProgress.update { it.copy(errorMessage = null) }
    }

    fun clearWhatsAppCsvPreview() {
        _whatsAppCsvPreview.value = null
        pendingAcceptedFileHashes = emptySet()
        _whatsAppCsvProgress.update { it.copy(errorMessage = null, statusLabel = "") }
    }

    fun parseMultipleWhatsAppExportsForPreview(
        context: Context,
        uris: List<Uri>,
        allowDuplicateFiles: Boolean = false
    ) {
        val user = requireAdminForWhatsAppCsv() ?: return
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val cappedUris = uris.take(20)
            _whatsAppCsvProgress.value = ImportProgressState(
                isProcessing = true,
                processed = 0,
                total = cappedUris.size,
                statusLabel = "Reading ${cappedUris.size} selected export file(s)…"
            )
            try {
                val maxFileBytes = 15L * 1024L * 1024L
                val rawInputs = withContext(Dispatchers.IO) {
                    cappedUris.mapIndexed { idx, uri ->
                        val name = resolveDisplayName(context, uri).ifBlank { "export_${idx + 1}" }
                        val bytes = try {
                            context.contentResolver.openInputStream(uri)?.use { stream ->
                                val out = java.io.ByteArrayOutputStream()
                                val buf = ByteArray(8192)
                                var total = 0L
                                while (true) {
                                    val n = stream.read(buf)
                                    if (n <= 0) break
                                    total += n
                                    if (total > maxFileBytes) {
                                        throw IllegalArgumentException("'$name' exceeds the 15 MB per-file limit.")
                                    }
                                    out.write(buf, 0, n)
                                }
                                out.toByteArray()
                            } ?: ByteArray(0)
                        } catch (_: Exception) {
                            ByteArray(0)
                        }
                        com.example.data.model.RawImportFileInput(
                            fileName = name,
                            bytes = bytes
                        )
                    }
                }
                val priorHashes = withContext(Dispatchers.IO) {
                    sessionPrefs.importedFileFingerprints.first()
                }
                val mediaDir = java.io.File(context.filesDir, "wa_private_media")
                val parseResult = withContext(Dispatchers.Default) {
                    com.example.data.model.MultiGroupWhatsAppImportEngine.parseMixedExportsBatch(
                        files = rawInputs,
                        importedByUserId = user.id,
                        importedByName = user.fullName,
                        defaultCity = user.city.ifBlank { "Bengaluru" },
                        previouslyUploadedFileHashes = priorHashes,
                        existingProperties = allProperties.value,
                        existingFlatmates = allFlatmates.value,
                        existingCandidates = allWhatsAppCandidates.value,
                        attachmentOutputDir = mediaDir,
                        allowDuplicateFiles = allowDuplicateFiles
                    )
                }

                pendingAcceptedFileHashes = parseResult.acceptedFileHashes
                _multiGroupBatchReport.value = parseResult.report

                val previewLabel = if (rawInputs.size == 1) rawInputs.first().fileName
                else "${rawInputs.size} files (${parseResult.report.acceptedFiles} processed)"
                val classCounts = WhatsAppCandidateClass.entries.associateWith { cls ->
                    parseResult.candidates.count { it.messageClass == cls }
                }
                val existingIds = allWhatsAppCandidates.value.map { it.id }.toSet()
                val preview = WhatsAppCsvPreviewResult(
                    batchId = parseResult.batchId,
                    fileName = previewLabel,
                    totalRowsParsed = parseResult.report.messagesParsed,
                    candidates = parseResult.candidates,
                    classCounts = classCounts,
                    duplicateCount = parseResult.report.exactDuplicates + parseResult.report.probableDuplicates,
                    historicalCount = parseResult.report.historicalCount,
                    needsConfirmationCount = parseResult.candidates.count { it.reviewStatus == CandidateReviewStatus.NEEDS_CONFIRMATION },
                    warnings = parseResult.report.warnings,
                    validRowCount = parseResult.candidates.size,
                    invalidRowCount = parseResult.report.systemOrInvalidMessages,
                    alreadyImportedCount = parseResult.candidates.count { it.id in existingIds }
                )
                _whatsAppCsvPreview.value = preview
                _whatsAppCsvProgress.value = ImportProgressState(
                    isProcessing = false,
                    processed = parseResult.candidates.size,
                    total = parseResult.report.messagesParsed.coerceAtLeast(parseResult.candidates.size),
                    statusLabel = "Ready: ${parseResult.report.acceptedFiles}/${parseResult.report.filesReceived} file(s) parsed • ${parseResult.report.uniqueCandidates} unique, ${parseResult.report.exactDuplicates} exact dupes, ${parseResult.report.probableDuplicates} probable dupes (local preview — not yet stored).",
                    activeBatchId = parseResult.batchId
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _whatsAppCsvProgress.value = ImportProgressState(
                    errorMessage = e.localizedMessage ?: "Could not parse selected WhatsApp export files."
                )
            }
        }
    }

    fun mergeDuplicateWhatsAppCandidate(duplicate: WhatsAppImportCandidateEntity) {
        val user = requireAdminForWhatsAppCsv() ?: return
        val targetId = duplicate.duplicateCandidateId
        if (targetId.isBlank()) {
            _bannerMessage.value = "No linked target candidate found to merge into."
            return
        }
        val target = allWhatsAppCandidates.value.firstOrNull { it.id == targetId }
        if (target == null) {
            _bannerMessage.value = "Linked candidate ($targetId) was not found in the current queue."
            return
        }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val label = IndiaFormatting.formatIstDateTime(now)
            val merged = com.example.data.model.MultiGroupWhatsAppImportEngine.mergeCandidateIntoTarget(
                target = target,
                duplicate = duplicate,
                actorName = user.fullName,
                timestampLabel = label
            ).copy(updatedAt = now)
            repository.saveWhatsAppCandidate(merged)
            repository.deleteWhatsAppCandidate(duplicate.id)
            if (authUid.isNotBlank() && firestoreSync != null) {
                firestoreSync.upsertWhatsAppCandidate(authUid, merged)
                firestoreSync.deleteWhatsAppCandidatesBatch(listOf(duplicate.id))
            }
            val audit = AuditLogEntity(
                id = "audit_${UUID.randomUUID().toString().take(8)}",
                actorUserId = user.id,
                actorName = user.fullName,
                actorRole = user.role.name,
                action = "WHATSAPP_CANDIDATE_MERGED",
                targetType = "WHATSAPP_IMPORT_CANDIDATE",
                targetId = target.id,
                detail = "Merged duplicate ${duplicate.sourceGroupName} (#${duplicate.sourceRowNumber}) into ${target.sourceGroupName} (#${target.sourceRowNumber})."
            )
            repository.recordAuditLog(audit)
            if (authUid.isNotBlank()) firestoreSync?.addAuditLog(authUid, audit)
            _bannerMessage.value = "Merged duplicate into '${target.extractedTitle.ifBlank { target.id }}'."
        }
    }

    fun separateDuplicateWhatsAppCandidate(candidate: WhatsAppImportCandidateEntity) {
        val user = requireAdminForWhatsAppCsv() ?: return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val label = IndiaFormatting.formatIstDateTime(now)
            val separated = com.example.data.model.MultiGroupWhatsAppImportEngine.separateDuplicateCandidate(
                candidate = candidate,
                actorName = user.fullName,
                timestampLabel = label
            ).copy(updatedAt = now)
            repository.saveWhatsAppCandidate(separated)
            if (authUid.isNotBlank() && firestoreSync != null) {
                firestoreSync.upsertWhatsAppCandidate(authUid, separated)
            }
            val audit = AuditLogEntity(
                id = "audit_${UUID.randomUUID().toString().take(8)}",
                actorUserId = user.id,
                actorName = user.fullName,
                actorRole = user.role.name,
                action = "WHATSAPP_DUPLICATE_SEPARATED",
                targetType = "WHATSAPP_IMPORT_CANDIDATE",
                targetId = candidate.id,
                detail = "Marked candidate '${candidate.sourceGroupName}' (#${candidate.sourceRowNumber}) as separate for independent review."
            )
            repository.recordAuditLog(audit)
            if (authUid.isNotBlank()) firestoreSync?.addAuditLog(authUid, audit)
            _bannerMessage.value = "Marked as separate candidate for independent review."
        }
    }

    fun recordWhatsAppCandidateGovernance(
        candidate: WhatsAppImportCandidateEntity,
        availabilityConfirmed: Boolean,
        detailsConfirmed: Boolean,
        permissionConfirmed: Boolean,
        note: String = ""
    ) {
        val user = requireAdminForWhatsAppCsv() ?: return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val label = IndiaFormatting.formatIstDateTime(now)
            val nextHistorical = if (availabilityConfirmed) HistoricalDataStatus.FRESH_CONFIRMED else candidate.historicalStatus
            val updated = candidate.copy(
                availabilityConfirmed = availabilityConfirmed,
                detailsConfirmed = detailsConfirmed,
                permissionConfirmed = permissionConfirmed,
                historicalStatus = nextHistorical,
                adminConfirmationNote = note.trim().ifBlank { candidate.adminConfirmationNote },
                auditTrail = "${candidate.auditTrail}\n$label: Governance updated (avail=$availabilityConfirmed, details=$detailsConfirmed, perm=$permissionConfirmed) by ${user.fullName}".takeLast(3800),
                updatedAt = now
            )
            repository.saveWhatsAppCandidate(updated)
            if (authUid.isNotBlank() && firestoreSync != null) {
                firestoreSync.upsertWhatsAppCandidate(authUid, updated)
            }
            _bannerMessage.value = "Saved verification & permission status for review."
        }
    }

    fun parseWhatsAppCsvForPreview(context: Context, uri: Uri) {
        val user = requireAdminForWhatsAppCsv() ?: return
        viewModelScope.launch {
            _whatsAppCsvProgress.value = ImportProgressState(
                isProcessing = true,
                statusLabel = "Reading CSV file for preview…"
            )
            try {
                val fileName = resolveDisplayName(context, uri).ifBlank { "whatsapp_candidates.csv" }
                val lowerName = fileName.lowercase(java.util.Locale.ROOT)
                val unsupportedExt = listOf(".xlsx", ".xls", ".pdf", ".zip", ".png", ".jpg", ".jpeg", ".doc", ".docx")
                    .firstOrNull { lowerName.endsWith(it) }
                if (unsupportedExt != null) {
                    _whatsAppCsvProgress.value = ImportProgressState(
                        errorMessage = "Unsupported file format ($unsupportedExt). Please select a UTF-8 .csv file."
                    )
                    return@launch
                }
                val maxBytes = 15L * 1024L * 1024L
                val rawBytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val buffer = java.io.ByteArrayOutputStream()
                        val temp = ByteArray(8192)
                        var totalRead = 0L
                        while (true) {
                            val read = stream.read(temp)
                            if (read <= 0) break
                            totalRead += read
                            if (totalRead > maxBytes) {
                                throw IllegalArgumentException("CSV file exceeds the 15 MB limit. Split the file into smaller batches.")
                            }
                            buffer.write(temp, 0, read)
                        }
                        buffer.toByteArray()
                    } ?: ByteArray(0)
                }
                if (rawBytes.isEmpty()) {
                    _whatsAppCsvProgress.value = ImportProgressState(
                        errorMessage = "Selected CSV file is empty or unreadable."
                    )
                    return@launch
                }
                if (rawBytes.take(2048).any { it == 0.toByte() }) {
                    _whatsAppCsvProgress.value = ImportProgressState(
                        errorMessage = "Selected file appears to be binary rather than a text CSV file."
                    )
                    return@launch
                }
                val rawText = rawBytes.toString(Charsets.UTF_8)
                if (rawText.isBlank()) {
                    _whatsAppCsvProgress.value = ImportProgressState(
                        errorMessage = "Selected CSV file is empty or unreadable."
                    )
                    return@launch
                }
                val preview = withContext(Dispatchers.Default) {
                    WhatsAppCandidateCsvEngine.parseAndPreviewCsv(
                        csvText = rawText,
                        fileName = fileName,
                        importedByUserId = user.id,
                        importedByName = user.fullName,
                        defaultCity = user.city.ifBlank { "Bengaluru" },
                        existingProperties = allProperties.value,
                        existingFlatmates = allFlatmates.value,
                        existingCandidates = allWhatsAppCandidates.value
                    )
                }
                _whatsAppCsvPreview.value = preview
                _whatsAppCsvProgress.value = ImportProgressState(
                    isProcessing = false,
                    processed = preview.validRowCount,
                    total = preview.totalRowsParsed,
                    statusLabel = "Preview ready: ${preview.validRowCount} valid, ${preview.invalidRowCount} validation note(s), ${preview.duplicateCount} duplicate(s)",
                    activeBatchId = preview.batchId
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _whatsAppCsvProgress.value = ImportProgressState(
                    errorMessage = e.localizedMessage ?: "Could not parse the selected CSV file."
                )
            }
        }
    }

    fun parsePastedWhatsAppCsvForPreview(csvText: String, fileName: String = "pasted_whatsapp_candidates.csv") {
        val user = requireAdminForWhatsAppCsv() ?: return
        if (csvText.isBlank()) {
            _whatsAppCsvProgress.update { it.copy(errorMessage = "Paste CSV content first to generate a preview.") }
            return
        }
        viewModelScope.launch {
            _whatsAppCsvProgress.value = ImportProgressState(
                isProcessing = true,
                statusLabel = "Parsing pasted CSV rows…"
            )
            try {
                val preview = withContext(Dispatchers.Default) {
                    WhatsAppCandidateCsvEngine.parseAndPreviewCsv(
                        csvText = csvText,
                        fileName = fileName,
                        importedByUserId = user.id,
                        importedByName = user.fullName,
                        defaultCity = user.city.ifBlank { "Bengaluru" },
                        existingProperties = allProperties.value,
                        existingFlatmates = allFlatmates.value,
                        existingCandidates = allWhatsAppCandidates.value
                    )
                }
                _whatsAppCsvPreview.value = preview
                _whatsAppCsvProgress.value = ImportProgressState(
                    isProcessing = false,
                    processed = preview.totalRowsParsed,
                    total = preview.totalRowsParsed,
                    statusLabel = "Preview ready: ${preview.totalRowsParsed} rows parsed",
                    activeBatchId = preview.batchId
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _whatsAppCsvProgress.value = ImportProgressState(
                    errorMessage = e.localizedMessage ?: "Could not parse pasted CSV content."
                )
            }
        }
    }

    fun parseWhatsAppCsvFromHttpsUrl(urlInput: String) {
        val user = requireAdminForWhatsAppCsv() ?: return
        val trimmed = urlInput.trim()
        if (!trimmed.startsWith("https://", ignoreCase = true)) {
            _whatsAppCsvProgress.update {
                it.copy(errorMessage = "Enter a valid HTTPS CSV link (must start with https://).")
            }
            return
        }
        viewModelScope.launch {
            _whatsAppCsvProgress.value = ImportProgressState(
                isProcessing = true,
                statusLabel = "Fetching CSV over HTTPS for preview…"
            )
            try {
                val maxBytes = 15L * 1024L * 1024L
                val (fileName, rawBytes) = withContext(Dispatchers.IO) {
                    val parsedUrl = java.net.URL(trimmed)
                    if (!parsedUrl.protocol.equals("https", ignoreCase = true)) {
                        throw IllegalArgumentException("Only HTTPS CSV URLs are allowed.")
                    }
                    val host = parsedUrl.host.orEmpty()
                    if (host.isBlank() || host.equals("localhost", ignoreCase = true)) {
                        throw IllegalArgumentException("Localhost and empty hosts are not permitted.")
                    }
                    val addresses = java.net.InetAddress.getAllByName(host)
                    if (addresses.any { addr ->
                            addr.isLoopbackAddress || addr.isAnyLocalAddress ||
                                addr.isLinkLocalAddress || addr.isSiteLocalAddress || addr.isMulticastAddress
                        }
                    ) {
                        throw IllegalArgumentException("Private or local network URLs are blocked for security.")
                    }

                    val conn = (parsedUrl.openConnection() as javax.net.ssl.HttpsURLConnection).apply {
                        connectTimeout = 12_000
                        readTimeout = 20_000
                        instanceFollowRedirects = false
                        requestMethod = "GET"
                    }
                    try {
                        val code = conn.responseCode
                        if (code !in 200..299) {
                            throw IllegalStateException("Server returned HTTP $code. Use a direct HTTPS raw CSV link.")
                        }
                        val bytes = conn.inputStream.use { stream ->
                            val buffer = java.io.ByteArrayOutputStream()
                            val temp = ByteArray(8192)
                            var totalRead = 0L
                            while (true) {
                                val read = stream.read(temp)
                                if (read <= 0) break
                                totalRead += read
                                if (totalRead > maxBytes) {
                                    throw IllegalArgumentException("CSV exceeds the 15 MB limit.")
                                }
                                buffer.write(temp, 0, read)
                            }
                            buffer.toByteArray()
                        }
                        val inferredName = parsedUrl.path.substringAfterLast('/')
                            .takeIf { it.isNotBlank() && it.contains('.') }
                            ?: "remote_whatsapp_candidates.csv"
                        inferredName to bytes
                    } finally {
                        conn.disconnect()
                    }
                }
                if (rawBytes.isEmpty()) {
                    _whatsAppCsvProgress.value = ImportProgressState(
                        errorMessage = "Downloaded CSV file is empty."
                    )
                    return@launch
                }
                if (rawBytes.take(2048).any { it == 0.toByte() }) {
                    _whatsAppCsvProgress.value = ImportProgressState(
                        errorMessage = "Downloaded content appears to be binary, not a text CSV."
                    )
                    return@launch
                }
                val rawText = rawBytes.toString(Charsets.UTF_8)
                val preview = withContext(Dispatchers.Default) {
                    WhatsAppCandidateCsvEngine.parseAndPreviewCsv(
                        csvText = rawText,
                        fileName = fileName,
                        importedByUserId = user.id,
                        importedByName = user.fullName,
                        defaultCity = user.city.ifBlank { "Bengaluru" },
                        existingProperties = allProperties.value,
                        existingFlatmates = allFlatmates.value,
                        existingCandidates = allWhatsAppCandidates.value
                    )
                }
                _whatsAppCsvPreview.value = preview
                _whatsAppCsvProgress.value = ImportProgressState(
                    isProcessing = false,
                    processed = preview.validRowCount,
                    total = preview.totalRowsParsed,
                    statusLabel = "Preview ready from HTTPS: ${preview.validRowCount} valid, ${preview.duplicateCount} duplicate(s)",
                    activeBatchId = preview.batchId
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _whatsAppCsvProgress.value = ImportProgressState(
                    errorMessage = e.localizedMessage ?: "Failed to fetch CSV from HTTPS URL."
                )
            }
        }
    }

    fun confirmAndImportWhatsAppCsvCandidates(skipDuplicates: Boolean = true) {
        val user = requireAdminForWhatsAppCsv() ?: return
        if (_isImportInProgress.value) return
        val preview = _whatsAppCsvPreview.value ?: return
        val candidatesToProcess = if (skipDuplicates) {
            preview.candidates.filter { it.reviewStatus != CandidateReviewStatus.DUPLICATE }
        } else {
            preview.candidates
        }
        val skippedFlaggedDuplicates = preview.candidates.size - candidatesToProcess.size
        if (candidatesToProcess.isEmpty()) {
            _whatsAppCsvProgress.update { it.copy(errorMessage = "All preview rows are already saved as duplicates.") }
            return
        }
        _isImportInProgress.value = true
        viewModelScope.launch {
            val total = candidatesToProcess.size
            _whatsAppCsvProgress.value = ImportProgressState(
                isProcessing = true,
                processed = 0,
                total = total,
                statusLabel = "Checking existing flats for duplicates…",
                activeBatchId = preview.batchId
            )
            try {
                val existingLocal = withContext(Dispatchers.IO) {
                    repository.getAllWhatsAppCandidatesOnce()
                }
                val plan = withContext(Dispatchers.Default) {
                    SharedDuplicateChecker.planImport(existingLocal, candidatesToProcess)
                }
                val newLocalCandidates = plan.toInsert
                val updatedLocalCandidates = plan.toUpdate
                val skippedLocal = plan.skippedExactCount

                withContext(Dispatchers.IO) {
                    if (newLocalCandidates.isNotEmpty()) {
                        newLocalCandidates.chunked(200).forEachIndexed { chunkIdx, chunk ->
                            repository.saveWhatsAppCandidates(chunk)
                            val done = ((chunkIdx + 1) * 200).coerceAtMost(newLocalCandidates.size)
                            _whatsAppCsvProgress.update {
                                it.copy(
                                    processed = done + skippedLocal,
                                    statusLabel = "Saved ${newLocalCandidates.size} new (${skippedLocal} already there)…"
                                )
                            }
                        }
                    }
                    if (updatedLocalCandidates.isNotEmpty()) {
                        updatedLocalCandidates.chunked(200).forEach { chunk ->
                            repository.saveWhatsAppCandidates(chunk)
                        }
                    }
                }

                var cloudSummaryText = ""
                var cloudError: String? = null
                var cloudImportedCount = 0
                if (authUid.isNotBlank() && firestoreSync != null) {
                    _whatsAppCsvProgress.update {
                        it.copy(statusLabel = "Syncing to cloud…")
                    }
                    val cloudResult = firestoreSync.insertWhatsAppCandidatesBatchSkipExisting(
                        uid = authUid,
                        candidates = newLocalCandidates,
                        onProgress = { committed, cloudTotal ->
                            _whatsAppCsvProgress.update {
                                it.copy(
                                    processed = committed,
                                    total = cloudTotal.coerceAtLeast(1),
                                    statusLabel = "Saving to cloud: $committed / $cloudTotal…"
                                )
                            }
                        }
                    )
                    if (updatedLocalCandidates.isNotEmpty()) {
                        firestoreSync.updateWhatsAppCandidatesBatch(updatedLocalCandidates)
                    }
                    cloudResult.onSuccess { summary ->
                        cloudImportedCount = summary.importedCount
                        val updNote = if (updatedLocalCandidates.isNotEmpty()) ", ${updatedLocalCandidates.size} updated" else ""
                        cloudSummaryText = " Cloud: ${summary.importedCount} added$updNote, ${summary.skippedExistingCount + skippedLocal} already there."
                    }.onFailure { err ->
                        cloudError = "Saved on phone only — cloud sync failed: ${err.localizedMessage ?: "Check admin access."}"
                    }
                } else {
                    cloudSummaryText = " Saved on phone only."
                }

                if (pendingAcceptedFileHashes.isNotEmpty()) {
                    sessionPrefs.addImportedFileFingerprints(pendingAcceptedFileHashes)
                    pendingAcceptedFileHashes = emptySet()
                }
                _multiGroupBatchReport.update { prev ->
                    prev?.copy(
                        stagedLocally = newLocalCandidates.size + updatedLocalCandidates.size,
                        syncedToCloud = cloudImportedCount,
                        failedRecords = if (cloudError != null) newLocalCandidates.size else 0
                    )
                }

                val totalSkipped = skippedLocal + skippedFlaggedDuplicates
                val dupNote = if (totalSkipped > 0) ", $totalSkipped already there" else ""
                val maybeNote = if (plan.probableFlaggedCount > 0) ", ${plan.probableFlaggedCount} need a look" else ""
                val audit = AuditLogEntity(
                    id = "audit_${UUID.randomUUID().toString().take(8)}",
                    actorUserId = user.id,
                    actorName = user.fullName,
                    actorRole = user.role.name,
                    action = "WHATSAPP_CSV_IMPORTED",
                    targetType = "WHATSAPP_IMPORT_CANDIDATES",
                    targetId = preview.batchId,
                    detail = "Added ${newLocalCandidates.size} new, ${updatedLocalCandidates.size} updated$dupNote$maybeNote from ${preview.fileName}.$cloudSummaryText"
                )
                repository.recordAuditLog(audit)
                if (authUid.isNotBlank()) firestoreSync?.addAuditLog(authUid, audit)

                _whatsAppCsvPreview.value = null
                val summaryMsg = "Added ${newLocalCandidates.size} new$dupNote$maybeNote.$cloudSummaryText"
                _whatsAppCsvProgress.value = ImportProgressState(
                    isProcessing = false,
                    processed = total,
                    total = total,
                    statusLabel = summaryMsg,
                    errorMessage = cloudError
                )
                _bannerMessage.value = cloudError ?: summaryMsg
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _whatsAppCsvProgress.value = ImportProgressState(
                    errorMessage = e.localizedMessage ?: "Failed while importing file."
                )
            } finally {
                _isImportInProgress.value = false
            }
        }
    }

    fun updateWhatsAppCandidateReview(
        candidate: WhatsAppImportCandidateEntity,
        newClass: WhatsAppCandidateClass? = null,
        newStatus: CandidateReviewStatus,
        note: String = ""
    ) {
        val user = requireAdminForWhatsAppCsv() ?: return
        // Cannot bypass the controlled conversion checklist to mark VERIFIED directly without a converted property
        if (newStatus == CandidateReviewStatus.VERIFIED && candidate.convertedPropertyId.isBlank()) {
            _bannerMessage.value = "Use 'Convert to Live Listing' and complete the 3 confirmation checks to verify and publish."
            return
        }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val nowLabel = IndiaFormatting.formatIstDateTime(now)
            val resolvedClass = newClass ?: candidate.messageClass
            val noteSuffix = if (note.isNotBlank()) " — $note" else ""
            val updated = candidate.copy(
                messageClass = resolvedClass,
                reviewStatus = newStatus,
                adminConfirmationNote = note.ifBlank { candidate.adminConfirmationNote },
                updatedAt = now,
                auditTrail = "${candidate.auditTrail}\n$nowLabel: Status -> ${newStatus.label} (${resolvedClass.label}) by ${user.fullName}$noteSuffix"
            )
            repository.saveWhatsAppCandidate(updated)
            val cloudErr = if (authUid.isNotBlank() && firestoreSync != null) {
                firestoreSync.upsertWhatsAppCandidate(authUid, updated).exceptionOrNull()?.localizedMessage
            } else null
            _bannerMessage.value = if (cloudErr != null) {
                "Updated locally, but cloud sync failed: $cloudErr"
            } else {
                "Row #${candidate.sourceRowNumber} updated to ${newStatus.label}."
            }
        }
    }

    fun updateWhatsAppCandidateDetails(
        candidate: WhatsAppImportCandidateEntity,
        title: String,
        messageClass: WhatsAppCandidateClass,
        category: PropertyCategory,
        bhkType: BhkType,
        city: String,
        locality: String,
        monthlyRentInr: Long,
        securityDepositInr: Long,
        carpetAreaSqFt: Int,
        furnishingStatus: FurnishingStatus,
        brokerageTerms: String,
        availabilityDate: String,
        adminNote: String
    ) {
        val user = requireAdminForWhatsAppCsv() ?: return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val nowLabel = IndiaFormatting.formatIstDateTime(now)
            val updated = candidate.copy(
                extractedTitle = title.trim(),
                messageClass = messageClass,
                category = category,
                bhkType = bhkType,
                city = city.trim(),
                locality = locality.trim(),
                monthlyRentInr = monthlyRentInr.coerceAtLeast(0L),
                securityDepositInr = securityDepositInr.coerceAtLeast(0L),
                carpetAreaSqFt = carpetAreaSqFt.coerceAtLeast(0),
                furnishingStatus = furnishingStatus,
                brokerageTerms = brokerageTerms.trim(),
                availabilityDate = availabilityDate.trim(),
                adminConfirmationNote = adminNote.trim(),
                updatedAt = now,
                auditTrail = "${candidate.auditTrail}\n$nowLabel: Details/notes edited by ${user.fullName}"
            )
            repository.saveWhatsAppCandidate(updated)
            val cloudErr = if (authUid.isNotBlank() && firestoreSync != null) {
                firestoreSync.upsertWhatsAppCandidate(authUid, updated).exceptionOrNull()?.localizedMessage
            } else null
            _bannerMessage.value = if (cloudErr != null) {
                "Saved edits locally, but cloud sync failed: $cloudErr"
            } else {
                "Saved extracted details & notes for Row #${candidate.sourceRowNumber}."
            }
        }
    }

    fun batchRejectIrrelevantWhatsAppCandidates() {
        val user = requireAdminForWhatsAppCsv() ?: return
        val targets = allWhatsAppCandidates.value.filter {
            it.messageClass == WhatsAppCandidateClass.OTHER_IRRELEVANT &&
                (it.reviewStatus == CandidateReviewStatus.PENDING ||
                    it.reviewStatus == CandidateReviewStatus.NEEDS_CONFIRMATION)
        }
        if (targets.isEmpty()) {
            _bannerMessage.value = "No pending irrelevant messages to reject."
            return
        }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val nowLabel = IndiaFormatting.formatIstDateTime(now)
            val updatedList = targets.map { cand ->
                cand.copy(
                    reviewStatus = CandidateReviewStatus.REJECTED,
                    adminConfirmationNote = "Bulk rejected non-listing message",
                    updatedAt = now,
                    auditTrail = "${cand.auditTrail}\n$nowLabel: Bulk Rejected (Other/Irrelevant) by ${user.fullName}"
                )
            }
            repository.saveWhatsAppCandidates(updatedList)
            val cloudErr = if (authUid.isNotBlank() && firestoreSync != null) {
                firestoreSync.updateWhatsAppCandidatesBatch(updatedList).exceptionOrNull()?.localizedMessage
            } else null
            _bannerMessage.value = if (cloudErr != null) {
                "Rejected ${updatedList.size} locally, but cloud sync failed: $cloudErr"
            } else {
                "Rejected ${updatedList.size} irrelevant chat candidates."
            }
        }
    }

    fun batchDeleteDuplicateWhatsAppCandidates() {
        val user = requireAdminForWhatsAppCsv() ?: return
        val targets = allWhatsAppCandidates.value.filter {
            it.reviewStatus == CandidateReviewStatus.DUPLICATE &&
                it.convertedPropertyId.isBlank()
        }
        if (targets.isEmpty()) {
            _bannerMessage.value = "No removable duplicate candidates found."
            return
        }
        val targetIds = targets.map { it.id }.distinct()
        viewModelScope.launch {
            _whatsAppCsvProgress.value = ImportProgressState(
                isProcessing = true,
                processed = 0,
                total = targetIds.size,
                statusLabel = "Removing ${targetIds.size} flagged duplicate candidates…"
            )
            try {
                withContext(Dispatchers.IO) {
                    targetIds.forEach { id ->
                        repository.deleteWhatsAppCandidate(id)
                    }
                }
                var cloudErr: String? = null
                var cloudDeleted = 0
                if (authUid.isNotBlank() && firestoreSync != null) {
                    val cloudResult = firestoreSync.deleteWhatsAppCandidatesBatch(
                        candidateIds = targetIds,
                        onProgress = { deleted, total ->
                            _whatsAppCsvProgress.update {
                                it.copy(
                                    processed = deleted,
                                    total = total.coerceAtLeast(1),
                                    statusLabel = "Removing duplicates from Firestore: $deleted / $total…"
                                )
                            }
                        }
                    )
                    cloudResult.onSuccess { count -> cloudDeleted = count }
                        .onFailure { err -> cloudErr = err.localizedMessage ?: "Cloud delete failed." }
                }
                val audit = AuditLogEntity(
                    id = "audit_${UUID.randomUUID().toString().take(8)}",
                    actorUserId = user.id,
                    actorName = user.fullName,
                    actorRole = user.role.name,
                    action = "WHATSAPP_DUPLICATES_DELETED",
                    targetType = "WHATSAPP_IMPORT_CANDIDATES",
                    targetId = "bulk_duplicates",
                    detail = "Removed ${targetIds.size} flagged duplicate candidates (cloud deleted: $cloudDeleted). Verified/converted listings were preserved."
                )
                repository.recordAuditLog(audit)
                if (authUid.isNotBlank()) firestoreSync?.addAuditLog(authUid, audit)
                _whatsAppCsvProgress.value = ImportProgressState(
                    isProcessing = false,
                    processed = targetIds.size,
                    total = targetIds.size,
                    statusLabel = if (cloudErr != null) "" else "Removed ${targetIds.size} flagged duplicate candidates.",
                    errorMessage = cloudErr?.let { "Removed locally, but Firestore delete failed: $it" }
                )
                _bannerMessage.value = if (cloudErr != null) {
                    "Removed ${targetIds.size} duplicates locally, but Firestore delete failed: $cloudErr"
                } else {
                    "Removed ${targetIds.size} flagged duplicate candidates. First copy and verified listings kept safe."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _whatsAppCsvProgress.value = ImportProgressState(
                    errorMessage = e.localizedMessage ?: "Failed to remove duplicate candidates."
                )
            }
        }
    }

    fun resolvePublishConflict(resolution: PublishConflictResolution) {
        val pending = _publishConflict.value ?: return
        _publishConflict.value = null
        when (resolution) {
            PublishConflictResolution.CANCEL -> Unit
            PublishConflictResolution.UPDATE_EXISTING -> convertWhatsAppCandidateToProperty(
                candidate = pending.conflict.candidate,
                title = pending.title,
                category = pending.category,
                bhkType = pending.bhkType,
                city = pending.city,
                locality = pending.locality,
                pinCode = pending.pinCode,
                monthlyRentInr = pending.monthlyRentInr,
                securityDepositInr = pending.securityDepositInr,
                carpetAreaSqFt = pending.carpetAreaSqFt,
                furnishingStatus = pending.furnishingStatus,
                availabilityDate = pending.availabilityDate,
                brokerageTerms = pending.brokerageTerms,
                authorizationStatus = pending.authorizationStatus,
                availabilityConfirmed = pending.availabilityConfirmed,
                detailsConfirmed = pending.detailsConfirmed,
                permissionConfirmed = pending.permissionConfirmed,
                bypassConflictCheck = true,
                overridePropertyId = pending.conflict.existingProperty.id,
                onSuccess = pending.onSuccess
            )
            PublishConflictResolution.KEEP_BOTH -> convertWhatsAppCandidateToProperty(
                candidate = pending.conflict.candidate,
                title = pending.title,
                category = pending.category,
                bhkType = pending.bhkType,
                city = pending.city,
                locality = pending.locality,
                pinCode = pending.pinCode,
                monthlyRentInr = pending.monthlyRentInr,
                securityDepositInr = pending.securityDepositInr,
                carpetAreaSqFt = pending.carpetAreaSqFt,
                furnishingStatus = pending.furnishingStatus,
                availabilityDate = pending.availabilityDate,
                brokerageTerms = pending.brokerageTerms,
                authorizationStatus = pending.authorizationStatus,
                availabilityConfirmed = pending.availabilityConfirmed,
                detailsConfirmed = pending.detailsConfirmed,
                permissionConfirmed = pending.permissionConfirmed,
                bypassConflictCheck = true,
                overridePropertyId = null,
                onSuccess = pending.onSuccess
            )
        }
    }

    fun clearCleanupResult() {
        _cleanupResult.value = null
    }

    fun executeFileCleanup(keepFileName: String, removeFileName: String) {
        val user = requireAdminForWhatsAppCsv() ?: return
        if (_isCleanupRunning.value) return
        _isCleanupRunning.value = true
        viewModelScope.launch {
            try {
                val allLocal = withContext(Dispatchers.IO) { repository.getAllWhatsAppCandidatesOnce() }
                val preview = SharedDuplicateChecker.previewCleanup(allLocal, keepFileName, removeFileName)
                val toDeleteIds = preview.removableRows.map { it.id }
                val protectedCount = preview.protectedRows.size
                if (toDeleteIds.isEmpty()) {
                    _cleanupResult.value = CleanupExecutionResult(
                        removedCount = 0,
                        keptCount = protectedCount,
                        failedCount = 0,
                        message = "Nothing removed. $protectedCount checked or public flat(s) were kept safe."
                    )
                    return@launch
                }

                var failedCount = 0
                var cloudRemainingIds: Set<String>? = null
                if (authUid.isNotBlank() && firestoreSync != null) {
                    val delRes = firestoreSync.deleteWhatsAppCandidatesBatch(toDeleteIds)
                    if (delRes.isFailure) {
                        val err = delRes.exceptionOrNull()?.localizedMessage ?: "Cloud delete failed"
                        _cleanupResult.value = CleanupExecutionResult(
                            removedCount = 0,
                            keptCount = allLocal.size,
                            failedCount = toDeleteIds.size,
                            message = "Could not delete from cloud: $err"
                        )
                        return@launch
                    }
                    // Read back real server IDs so displayed counts reflect Firestore truth
                    cloudRemainingIds = firestoreSync.fetchWhatsAppCandidateIdsFromServer().getOrNull()
                }

                val actuallyRemovedIds = if (cloudRemainingIds != null) {
                    toDeleteIds.filter { it !in cloudRemainingIds }
                } else {
                    toDeleteIds
                }
                failedCount = toDeleteIds.size - actuallyRemovedIds.size

                withContext(Dispatchers.IO) {
                    repository.deleteWhatsAppCandidates(actuallyRemovedIds)
                }

                val audit = AuditLogEntity(
                    id = "audit_${UUID.randomUUID().toString().take(8)}",
                    actorUserId = user.id,
                    actorName = user.fullName,
                    actorRole = user.role.name,
                    action = "DUPLICATE_FILE_CLEANUP",
                    targetType = "WHATSAPP_IMPORT_CANDIDATES",
                    targetId = removeFileName.take(64),
                    detail = "Kept '$keepFileName', removed ${actuallyRemovedIds.size} duplicate rows from '$removeFileName', kept $protectedCount checked/public rows, failed $failedCount."
                )
                repository.recordAuditLog(audit)
                if (authUid.isNotBlank()) firestoreSync?.addAuditLog(authUid, audit)

                val totalLeft = cloudRemainingIds?.size ?: (allLocal.size - actuallyRemovedIds.size)
                _cleanupResult.value = CleanupExecutionResult(
                    removedCount = actuallyRemovedIds.size,
                    keptCount = protectedCount,
                    failedCount = failedCount,
                    message = "Removed ${actuallyRemovedIds.size}, kept $protectedCount checked/public rows" +
                        (if (failedCount > 0) ", $failedCount failed" else "") +
                        ". Total left: $totalLeft."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _cleanupResult.value = CleanupExecutionResult(
                    removedCount = 0,
                    keptCount = 0,
                    failedCount = 1,
                    message = e.localizedMessage ?: "Cleanup failed."
                )
            } finally {
                _isCleanupRunning.value = false
            }
        }
    }

    fun convertWhatsAppCandidateToProperty(
        candidate: WhatsAppImportCandidateEntity,
        title: String,
        category: PropertyCategory,
        bhkType: BhkType,
        city: String,
        locality: String,
        pinCode: String,
        monthlyRentInr: Long,
        securityDepositInr: Long,
        carpetAreaSqFt: Int,
        furnishingStatus: FurnishingStatus,
        availabilityDate: String,
        brokerageTerms: String,
        authorizationStatus: AuthorizationStatus,
        availabilityConfirmed: Boolean,
        detailsConfirmed: Boolean,
        permissionConfirmed: Boolean,
        bypassConflictCheck: Boolean = false,
        overridePropertyId: String? = null,
        onSuccess: (String) -> Unit = {}
    ) {
        val user = requireAdminForWhatsAppCsv() ?: return
        if (!WhatsAppCandidateCsvEngine.isEligibleForPropertyConversion(candidate.messageClass)) {
            _bannerMessage.value = "${candidate.messageClass.label} cannot be converted into a public property listing. Only Available Properties, Flatmate Vacancies, and PG/Hostel records can be published."
            return
        }
        if (!availabilityConfirmed || !detailsConfirmed || !permissionConfirmed) {
            _bannerMessage.value = "All 3 confirmation checks (live availability, verified details, owner/broker permission) are mandatory before converting."
            return
        }
        val cleanTitle = title.trim()
        val cleanCity = city.trim()
        val cleanLocality = locality.trim()
        val cleanPin = pinCode.filter(Char::isDigit)
        if (cleanTitle.isBlank() || cleanCity.isBlank() || cleanLocality.isBlank() || monthlyRentInr <= 0L) {
            _bannerMessage.value = "Title, City, Locality, and Monthly Rent (> ₹0) are required."
            return
        }
        if (cleanPin.length != 6) {
            _bannerMessage.value = "Enter a valid 6-digit Indian PIN code."
            return
        }

        // Double-tap guard
        if (!publishInFlightIds.add(candidate.id)) return

        // Check for duplicate against already-public listings BEFORE creating a new one
        if (!bypassConflictCheck && candidate.convertedPropertyId.isBlank()) {
            val conflict = SharedDuplicateChecker.findPublicListingConflict(candidate, allProperties.value)
            if (conflict != null) {
                publishInFlightIds.remove(candidate.id)
                _publishConflict.value = PendingPublishConflict(
                    conflict = conflict,
                    title = cleanTitle,
                    category = category,
                    bhkType = bhkType,
                    city = cleanCity,
                    locality = cleanLocality,
                    pinCode = cleanPin,
                    monthlyRentInr = monthlyRentInr,
                    securityDepositInr = securityDepositInr,
                    carpetAreaSqFt = carpetAreaSqFt,
                    furnishingStatus = furnishingStatus,
                    availabilityDate = availabilityDate,
                    brokerageTerms = brokerageTerms,
                    authorizationStatus = authorizationStatus,
                    availabilityConfirmed = availabilityConfirmed,
                    detailsConfirmed = detailsConfirmed,
                    permissionConfirmed = permissionConfirmed,
                    onSuccess = onSuccess
                )
                return
            }
        }

        viewModelScope.launch {
            try {
            val now = System.currentTimeMillis()
            val nowLabel = IndiaFormatting.formatIstDateTime(now)
            val propertyId = overridePropertyId?.takeIf { it.isNotBlank() }
                ?: candidate.convertedPropertyId.ifBlank {
                    "prop_${UUID.randomUUID().toString().take(8)}"
                }
            val state = IndiaGeoData.cityToState[cleanCity] ?: user.state.ifBlank { "Karnataka" }
            val (lat, lng) = when (cleanCity.lowercase()) {
                "bengaluru" -> 12.9716 to 77.5946
                "new delhi" -> 28.6139 to 77.2090
                "gurugram" -> 28.4595 to 77.0266
                "noida" -> 28.5355 to 77.3910
                "pune" -> 18.5204 to 73.8567
                "hyderabad" -> 17.3850 to 78.4867
                "chennai" -> 13.0827 to 80.2707
                "ahmedabad" -> 23.0225 to 72.5714
                "kolkata" -> 22.5726 to 88.3639
                else -> 19.0760 to 72.8777
            }
            val effectiveCarpet = carpetAreaSqFt.coerceAtLeast(0)
            val defaultPhoto = when (category) {
                PropertyCategory.RESIDENTIAL_FLAT, PropertyCategory.STUDIO_APARTMENT -> "drawable:img_residential_flat"
                PropertyCategory.INDEPENDENT_HOUSE -> "drawable:img_independent_house"
                PropertyCategory.PG_COLIVING, PropertyCategory.HOSTEL, PropertyCategory.SINGLE_ROOM -> "drawable:img_pg_hostel"
                PropertyCategory.SHARED_ROOM, PropertyCategory.FLATMATE_SHARE, PropertyCategory.COLIVING -> "drawable:img_flatmate_coliving"
                PropertyCategory.WAREHOUSE, PropertyCategory.INDUSTRIAL_SHED, PropertyCategory.FACTORY -> "drawable:img_warehouse_logistics"
                PropertyCategory.RETAIL_SHOP, PropertyCategory.SHOWROOM, PropertyCategory.HOSPITALITY -> "drawable:img_retail_showroom"
                else -> "drawable:img_office_space"
            }
            // Strip any raw Indian mobile numbers before exposing any description publicly
            val sanitizedSummary = WhatsAppCandidateCsvEngine.sanitizeTextForPublicListing(candidate.rawMessageText)
                .take(260)
            val safeDescription = buildString {
                append("$cleanTitle in $cleanLocality, $cleanCity.")
                if (sanitizedSummary.isNotBlank()) {
                    append(" Verified notes: $sanitizedSummary")
                }
            }
            val safeMaskedContact = candidate.maskedContactHint.ifBlank { "Protected" }

            val newProperty = PropertyEntity(
                id = propertyId,
                ownerUserId = user.id,
                agencyId = user.agencyId,
                title = cleanTitle,
                category = category,
                description = safeDescription,
                state = state,
                city = cleanCity,
                locality = cleanLocality,
                address = "$cleanLocality, $cleanCity",
                pinCode = cleanPin,
                latitude = lat,
                longitude = lng,
                carpetAreaSqFt = effectiveCarpet,
                builtUpAreaSqFt = 0,
                monthlyRentInr = monthlyRentInr,
                securityDepositInr = securityDepositInr.coerceAtLeast(0L),
                maintenanceInr = 0L,
                floorLabel = "",
                furnishingStatus = furnishingStatus,
                parkingSpaces = 0,
                possessionDate = availabilityDate.ifBlank { "Immediate" },
                brokerageTerms = brokerageTerms.ifBlank { "Standard Brokerage" },
                amenitiesCsv = candidate.amenitiesCsv,
                photoRefsCsv = defaultPhoto,
                bhkType = bhkType,
                bathrooms = if (bhkType == BhkType.BHK_3 || bhkType == BhkType.BHK_4_PLUS) 2 else 1,
                roomSharingType = SharedDuplicateChecker.detectSharingType(
                    candidate.rawMessageText,
                    cleanTitle,
                    category
                ) ?: RoomSharingType.NOT_STATED,
                hasAc = candidate.amenitiesCsv.contains("AC", ignoreCase = true),
                hasKitchen = category == PropertyCategory.RESIDENTIAL_FLAT || category == PropertyCategory.INDEPENDENT_HOUSE,
                historicalStatus = HistoricalDataStatus.FRESH_CONFIRMED,
                sourceGroup = candidate.sourceGroupName.ifBlank { candidate.sourceFileName },
                originalMessageDate = candidate.originalMessageDate,
                lastAvailabilityConfirmationNote = "Converted from verified WhatsApp CSV Row #${candidate.sourceRowNumber} by ${user.fullName}",
                brokerName = user.fullName,
                brokerPhoneMasked = safeMaskedContact,
                authorizationStatus = authorizationStatus,
                listingStatus = ListingStatus.ACTIVE,
                availabilityConfirmedAt = now,
                isVerifiedBroker = availabilityConfirmed && detailsConfirmed && permissionConfirmed,
                isDuplicateFlagged = candidate.duplicateScore >= 65,
                updatedAt = now
            )

            if (authUid.isNotBlank() && firestoreSync != null) {
                val propRes = firestoreSync.upsertProperty(authUid, newProperty)
                if (propRes.isFailure) {
                    val msg = propRes.exceptionOrNull()?.localizedMessage ?: "Permission denied by Firestore rules."
                    _bannerMessage.value = "Could not publish listing to cloud: $msg"
                    return@launch
                }
                firestoreSync.addPropertyPassportEvent(
                    authUid,
                    PropertyPassportEventEntity(
                        id = "pp_${UUID.randomUUID().toString().take(8)}",
                        propertyId = propertyId,
                        eventType = "WHATSAPP_CANDIDATE_CONVERTED",
                        title = "Verified Listing Converted from WhatsApp Archive",
                        detail = "Source: ${candidate.sourceReference} • Original date: ${candidate.originalMessageDate.ifBlank { "N/A" }} • Availability, details & permission confirmed by ${user.fullName}.",
                        actorName = user.fullName,
                        createdAt = now
                    )
                )
            }
            repository.savePropertyListing(newProperty)

            val verifiedCandidate = candidate.copy(
                extractedTitle = cleanTitle,
                category = category,
                bhkType = bhkType,
                city = cleanCity,
                locality = cleanLocality,
                monthlyRentInr = monthlyRentInr,
                securityDepositInr = securityDepositInr,
                carpetAreaSqFt = effectiveCarpet,
                furnishingStatus = furnishingStatus,
                availabilityDate = availabilityDate.ifBlank { "Immediate" },
                brokerageTerms = brokerageTerms.ifBlank { "Standard Brokerage" },
                reviewStatus = CandidateReviewStatus.VERIFIED,
                availabilityConfirmed = true,
                detailsConfirmed = true,
                permissionConfirmed = true,
                adminConfirmationNote = "Verified & converted to live property $propertyId",
                convertedPropertyId = propertyId,
                updatedAt = now,
                auditTrail = "${candidate.auditTrail}\n$nowLabel: Verified & Converted to live Property ($propertyId) by ${user.fullName}."
            )
            repository.saveWhatsAppCandidate(verifiedCandidate)
            if (authUid.isNotBlank()) firestoreSync?.upsertWhatsAppCandidate(authUid, verifiedCandidate)

            val audit = AuditLogEntity(
                id = "audit_${UUID.randomUUID().toString().take(8)}",
                actorUserId = user.id,
                actorName = user.fullName,
                actorRole = user.role.name,
                action = "WHATSAPP_CANDIDATE_CONVERTED",
                targetType = "PROPERTY",
                targetId = propertyId,
                detail = "Converted CSV Row #${candidate.sourceRowNumber} (${candidate.sourceReference}) to live listing '$cleanTitle'."
            )
            repository.recordAuditLog(audit)
            if (authUid.isNotBlank()) firestoreSync?.addAuditLog(authUid, audit)

            _bannerMessage.value = "Verified & published '$cleanTitle' as a live listing!"
            onSuccess(propertyId)
            } finally {
                publishInFlightIds.remove(candidate.id)
            }
        }
    }

    private fun defaultPinCodeForCity(city: String): String = when (city.trim().lowercase(java.util.Locale.ROOT)) {
        "bengaluru", "bangalore" -> "560001"
        "pune" -> "411001"
        "hyderabad" -> "500001"
        "chennai" -> "600001"
        "new delhi", "delhi" -> "110001"
        "gurugram", "gurgaon" -> "122001"
        "noida" -> "201301"
        "ahmedabad" -> "380001"
        "kolkata" -> "700001"
        else -> "400050"
    }

    fun bulkConvertEligibleWhatsAppFlats(
        publishAsActive: Boolean,
        useAiEnrichment: Boolean,
        authorizationStatus: AuthorizationStatus = AuthorizationStatus.DIRECT_BROKER,
        availabilityConfirmed: Boolean,
        detailsConfirmed: Boolean,
        permissionConfirmed: Boolean
    ) {
        val user = requireAdminForWhatsAppCsv() ?: return
        if (!availabilityConfirmed || !detailsConfirmed || !permissionConfirmed) {
            _bannerMessage.value = "Please confirm all 3 checklist items before bulk converting flats."
            return
        }
        val targets = allWhatsAppCandidates.value.filter {
            WhatsAppCandidateCsvEngine.isEligibleForPropertyConversion(it.messageClass) &&
                it.reviewStatus != CandidateReviewStatus.DUPLICATE &&
                it.reviewStatus != CandidateReviewStatus.REJECTED &&
                it.convertedPropertyId.isBlank() &&
                it.availabilityConfirmed &&
                it.detailsConfirmed &&
                it.permissionConfirmed
        }
        if (targets.isEmpty()) {
            _bannerMessage.value = "No fully checked flats ready to publish. Please check rows one by one first."
            return
        }

        viewModelScope.launch {
            val total = targets.size
            var convertedCount = 0
            var skippedNoRent = 0
            var cloudFailures = 0
            var aiPolishedCount = 0
            var aiAttempted = 0
            var aiAvailable = useAiEnrichment

            _whatsAppCsvProgress.value = ImportProgressState(
                isProcessing = true,
                processed = 0,
                total = total,
                statusLabel = "Bulk converting $total eligible properties…"
            )

            try {
                targets.forEachIndexed { idx, candidate ->
                    val now = System.currentTimeMillis()
                    val nowLabel = IndiaFormatting.formatIstDateTime(now)
                    val sanitizedRaw = WhatsAppCandidateCsvEngine.sanitizeTextForPublicListing(candidate.rawMessageText)

                    var resolvedTitle = candidate.extractedTitle.trim()
                    var resolvedCity = candidate.city.trim().ifBlank { "Mumbai" }
                    var resolvedLocality = candidate.locality.trim().ifBlank { resolvedCity }
                    var resolvedRent = candidate.monthlyRentInr
                    var resolvedDeposit = candidate.securityDepositInr
                    var resolvedCarpet = candidate.carpetAreaSqFt
                    var resolvedBhk = candidate.bhkType
                    var resolvedFurnishing = candidate.furnishingStatus
                    var resolvedPin = ""
                    var resolvedAmenities = candidate.amenitiesCsv
                    var resolvedBrokerage = candidate.brokerageTerms
                    var resolvedAvail = candidate.availabilityDate

                    // Optional Gemini AI refinement on phone-stripped text (capped safely at 100 rows per run)
                    if (aiAvailable && aiAttempted < 100 && sanitizedRaw.length >= 15 &&
                        (resolvedRent <= 0L || resolvedLocality == resolvedCity || resolvedTitle.startsWith("AVAILABLE PROPERTIES", true))
                    ) {
                        aiAttempted++
                        try {
                            val draft = aiRepository.extractListingFromText(
                                rawAdvertisement = sanitizedRaw,
                                defaultCity = resolvedCity
                            )
                            if (draft.title.trim().length >= 6) resolvedTitle = draft.title.trim()
                            if (draft.city.isNotBlank()) resolvedCity = draft.city.trim()
                            if (draft.locality.isNotBlank()) resolvedLocality = draft.locality.trim()
                            if (resolvedRent <= 0L && draft.monthlyRentInr > 0L) resolvedRent = draft.monthlyRentInr
                            if (resolvedDeposit <= 0L && draft.securityDepositInr > 0L) resolvedDeposit = draft.securityDepositInr
                            if (resolvedCarpet <= 0 && draft.carpetAreaSqFt > 0) resolvedCarpet = draft.carpetAreaSqFt
                            if (draft.bhkType != BhkType.NOT_APPLICABLE) resolvedBhk = draft.bhkType
                            if (draft.pinCode.filter(Char::isDigit).length == 6) resolvedPin = draft.pinCode.filter(Char::isDigit)
                            if (draft.amenitiesCsv.isNotBlank() && resolvedAmenities.isBlank()) resolvedAmenities = draft.amenitiesCsv
                            if (draft.brokerageTerms.isNotBlank() && resolvedBrokerage.isBlank()) resolvedBrokerage = draft.brokerageTerms
                            if (draft.availabilityDate.isNotBlank() && resolvedAvail.isBlank()) resolvedAvail = draft.availabilityDate
                            resolvedFurnishing = draft.furnishingStatus
                            aiPolishedCount++
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            // Keep local extracted fields and avoid stalling remaining rows if AI is rate-limited
                            if (aiAttempted - aiPolishedCount >= 3) {
                                aiAvailable = false
                            }
                        }
                    }

                    if (resolvedRent <= 0L) {
                        skippedNoRent++
                        _whatsAppCsvProgress.update {
                            it.copy(
                                processed = idx + 1,
                                total = total,
                                statusLabel = "Bulk converting ${idx + 1} / $total ($convertedCount published, $skippedNoRent skipped missing rent)…"
                            )
                        }
                        return@forEachIndexed
                    }

                    val category = when (candidate.messageClass) {
                        WhatsAppCandidateClass.PG_AND_HOSTEL -> PropertyCategory.PG_COLIVING
                        WhatsAppCandidateClass.FLATMATE_VACANCIES -> PropertyCategory.FLATMATE_SHARE
                        else -> candidate.category.takeIf { it.isResidential } ?: PropertyCategory.RESIDENTIAL_FLAT
                    }
                    val cleanTitle = resolvedTitle
                        .replace("_", " ")
                        .trim()
                        .let { raw ->
                            if (raw.length < 5 || raw.equals("AVAILABLE PROPERTIES", true)) {
                                "${resolvedBhk.label} ${category.label} in $resolvedLocality"
                            } else raw
                        }
                        .take(150)

                    val propertyId = "prop_${candidate.id.removePrefix("wac_").take(16)}"
                    val state = IndiaGeoData.cityToState[resolvedCity] ?: user.state.ifBlank { "Maharashtra" }
                    val (lat, lng) = when (resolvedCity.lowercase(java.util.Locale.ROOT)) {
                        "bengaluru", "bangalore" -> 12.9716 to 77.5946
                        "new delhi", "delhi" -> 28.6139 to 77.2090
                        "gurugram", "gurgaon" -> 28.4595 to 77.0266
                        "noida" -> 28.5355 to 77.3910
                        "pune" -> 18.5204 to 73.8567
                        "hyderabad" -> 17.3850 to 78.4867
                        "chennai" -> 13.0827 to 80.2707
                        "ahmedabad" -> 23.0225 to 72.5714
                        "kolkata" -> 22.5726 to 88.3639
                        else -> 19.0760 to 72.8777
                    }
                    val effectiveCarpet = resolvedCarpet.coerceAtLeast(0)
                    val defaultPhoto = when (category) {
                        PropertyCategory.RESIDENTIAL_FLAT, PropertyCategory.STUDIO_APARTMENT -> "drawable:img_residential_flat"
                        PropertyCategory.INDEPENDENT_HOUSE -> "drawable:img_independent_house"
                        PropertyCategory.PG_COLIVING, PropertyCategory.HOSTEL, PropertyCategory.SINGLE_ROOM -> "drawable:img_pg_hostel"
                        PropertyCategory.SHARED_ROOM, PropertyCategory.FLATMATE_SHARE, PropertyCategory.COLIVING -> "drawable:img_flatmate_coliving"
                        else -> "drawable:img_residential_flat"
                    }
                    val safeSummary = sanitizedRaw.take(260)
                    val safeDesc = buildString {
                        append("$cleanTitle in $resolvedLocality, $resolvedCity.")
                        if (safeSummary.isNotBlank()) {
                            append(" Verified notes: $safeSummary")
                        }
                    }.take(2000)

                    val newProperty = PropertyEntity(
                        id = propertyId,
                        ownerUserId = user.id,
                        agencyId = user.agencyId,
                        title = cleanTitle,
                        category = category,
                        description = safeDesc,
                        state = state,
                        city = resolvedCity,
                        locality = resolvedLocality,
                        address = "$resolvedLocality, $resolvedCity",
                        pinCode = resolvedPin.ifBlank { defaultPinCodeForCity(resolvedCity) },
                        latitude = lat,
                        longitude = lng,
                        carpetAreaSqFt = effectiveCarpet,
                        builtUpAreaSqFt = 0,
                        monthlyRentInr = resolvedRent,
                        securityDepositInr = resolvedDeposit.coerceAtLeast(0L),
                        maintenanceInr = 0L,
                        floorLabel = "",
                        furnishingStatus = resolvedFurnishing,
                        parkingSpaces = 0,
                        possessionDate = resolvedAvail.ifBlank { "Immediate" },
                        brokerageTerms = resolvedBrokerage.ifBlank { "Standard Brokerage" },
                        amenitiesCsv = resolvedAmenities,
                        photoRefsCsv = defaultPhoto,
                        bhkType = resolvedBhk,
                        bathrooms = if (resolvedBhk == BhkType.BHK_3 || resolvedBhk == BhkType.BHK_4_PLUS) 2 else 1,
                        roomSharingType = SharedDuplicateChecker.detectSharingType(
                            candidate.rawMessageText,
                            cleanTitle,
                            category
                        ) ?: RoomSharingType.NOT_STATED,
                        hasAc = resolvedAmenities.contains("AC", ignoreCase = true),
                        hasKitchen = category == PropertyCategory.RESIDENTIAL_FLAT || category == PropertyCategory.INDEPENDENT_HOUSE,
                        historicalStatus = if (publishAsActive) HistoricalDataStatus.FRESH_CONFIRMED else HistoricalDataStatus.NEEDS_RECONFIRMATION,
                        sourceGroup = candidate.sourceGroupName.ifBlank { candidate.sourceFileName },
                        originalMessageDate = candidate.originalMessageDate,
                        lastAvailabilityConfirmationNote = "Bulk converted from WhatsApp CSV Row #${candidate.sourceRowNumber} by ${user.fullName}",
                        brokerName = user.fullName,
                        brokerPhoneMasked = candidate.maskedContactHint.ifBlank { "Protected" },
                        authorizationStatus = authorizationStatus,
                        listingStatus = if (publishAsActive) ListingStatus.ACTIVE else ListingStatus.DRAFT,
                        availabilityConfirmedAt = now,
                        isVerifiedBroker = candidate.availabilityConfirmed && candidate.detailsConfirmed && candidate.permissionConfirmed,
                        isDuplicateFlagged = false,
                        updatedAt = now
                    )

                    if (authUid.isNotBlank() && firestoreSync != null) {
                        val propRes = firestoreSync.upsertProperty(authUid, newProperty)
                        if (propRes.isFailure) {
                            cloudFailures++
                            _whatsAppCsvProgress.update {
                                it.copy(
                                    processed = idx + 1,
                                    total = total,
                                    statusLabel = "Bulk converting ${idx + 1} / $total ($convertedCount published, $cloudFailures cloud errors)…"
                                )
                            }
                            return@forEachIndexed
                        }
                    }

                    repository.savePropertyListing(newProperty)
                    val verifiedCandidate = candidate.copy(
                        extractedTitle = cleanTitle,
                        category = category,
                        bhkType = resolvedBhk,
                        city = resolvedCity,
                        locality = resolvedLocality,
                        monthlyRentInr = resolvedRent,
                        securityDepositInr = resolvedDeposit,
                        carpetAreaSqFt = effectiveCarpet,
                        furnishingStatus = resolvedFurnishing,
                        availabilityDate = resolvedAvail.ifBlank { "Immediate" },
                        brokerageTerms = resolvedBrokerage.ifBlank { "Standard Brokerage" },
                        reviewStatus = CandidateReviewStatus.VERIFIED,
                        availabilityConfirmed = true,
                        detailsConfirmed = true,
                        permissionConfirmed = true,
                        adminConfirmationNote = "Bulk verified & converted to ${if (publishAsActive) "live listing" else "draft"} $propertyId",
                        convertedPropertyId = propertyId,
                        updatedAt = now,
                        auditTrail = "${candidate.auditTrail}\n$nowLabel: Bulk verified & converted to Property ($propertyId) by ${user.fullName}."
                    )
                    repository.saveWhatsAppCandidate(verifiedCandidate)
                    if (authUid.isNotBlank()) firestoreSync?.upsertWhatsAppCandidate(authUid, verifiedCandidate)
                    convertedCount++

                    _whatsAppCsvProgress.update {
                        it.copy(
                            processed = idx + 1,
                            total = total,
                            statusLabel = "Bulk converting ${idx + 1} / $total ($convertedCount ${if (publishAsActive) "published" else "drafted"})…"
                        )
                    }
                }

                val audit = AuditLogEntity(
                    id = "audit_${UUID.randomUUID().toString().take(8)}",
                    actorUserId = user.id,
                    actorName = user.fullName,
                    actorRole = user.role.name,
                    action = "WHATSAPP_BULK_CONVERTED",
                    targetType = "PROPERTY",
                    targetId = "bulk_flats",
                    detail = "Bulk converted $convertedCount eligible flats (${if (publishAsActive) "ACTIVE public" else "DRAFT"}). AI polished: $aiPolishedCount. Skipped missing rent: $skippedNoRent. Cloud errors: $cloudFailures."
                )
                repository.recordAuditLog(audit)
                if (authUid.isNotBlank()) firestoreSync?.addAuditLog(authUid, audit)

                val summary = buildString {
                    append("Converted $convertedCount ${if (publishAsActive) "live listing(s) visible to everyone" else "draft listing(s)"}!")
                    if (aiPolishedCount > 0) append(" AI refined $aiPolishedCount.")
                    if (skippedNoRent > 0) append(" $skippedNoRent skipped (missing rent).")
                    if (cloudFailures > 0) append(" $cloudFailures failed cloud write.")
                }
                _whatsAppCsvProgress.value = ImportProgressState(
                    isProcessing = false,
                    processed = total,
                    total = total,
                    statusLabel = summary,
                    errorMessage = if (cloudFailures > 0 && convertedCount == 0) "Cloud write failed for all selected listings. Check your /admins/{uid} access." else null
                )
                _bannerMessage.value = summary
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _whatsAppCsvProgress.value = ImportProgressState(
                    errorMessage = e.localizedMessage ?: "Bulk conversion failed."
                )
            }
        }
    }

    fun bulkConvertRequirementsToLeads() {
        val user = requireAdminForWhatsAppCsv() ?: return
        val targets = allWhatsAppCandidates.value.filter {
            (it.messageClass == WhatsAppCandidateClass.TENANT_REQUIREMENTS ||
                it.messageClass == WhatsAppCandidateClass.LOOKING_FOR_FLATMATES) &&
                it.reviewStatus != CandidateReviewStatus.DUPLICATE &&
                it.reviewStatus != CandidateReviewStatus.REJECTED &&
                !it.adminConfirmationNote.contains("CRM lead", ignoreCase = true)
        }
        if (targets.isEmpty()) {
            _bannerMessage.value = "No unconverted tenant requirement or flatmate seeker records found."
            return
        }
        viewModelScope.launch {
            val total = targets.size
            var createdCount = 0
            _whatsAppCsvProgress.value = ImportProgressState(
                isProcessing = true,
                processed = 0,
                total = total,
                statusLabel = "Converting $total requirement(s) to private CRM leads…"
            )
            try {
                targets.forEachIndexed { idx, candidate ->
                    val now = System.currentTimeMillis()
                    val nowLabel = IndiaFormatting.formatIstDateTime(now)
                    val reqId = "req_${candidate.id.removePrefix("wac_").take(16)}"
                    val city = candidate.city.trim().ifBlank { "Mumbai" }
                    val state = IndiaGeoData.cityToState[city] ?: user.state.ifBlank { "Maharashtra" }
                    val maxBudget = candidate.monthlyRentInr.coerceAtLeast(15000L)
                    val minBudget = (maxBudget * 0.7).toLong().coerceAtLeast(1000L)
                    val req = TenantRequirementEntity(
                        id = reqId,
                        tenantUserId = user.id,
                        businessName = if (candidate.messageClass == WhatsAppCandidateClass.LOOKING_FOR_FLATMATES) {
                            "Flatmate Seeker Lead"
                        } else {
                            "WhatsApp Tenant Lead"
                        },
                        showBusinessPublicly = false,
                        contactName = candidate.senderName.ifBlank { "WhatsApp Lead #${candidate.sourceRowNumber}" },
                        contactPhone = candidate.maskedContactHint.ifBlank { "Protected" },
                        contactEmail = "",
                        category = if (candidate.messageClass == WhatsAppCandidateClass.LOOKING_FOR_FLATMATES) {
                            PropertyCategory.FLATMATE_SHARE
                        } else {
                            PropertyCategory.RESIDENTIAL_FLAT
                        },
                        city = city,
                        state = state,
                        preferredLocalities = candidate.locality.ifBlank { city },
                        minAreaSqFt = 300,
                        maxAreaSqFt = 2000,
                        minBudgetInr = minBudget,
                        maxBudgetInr = maxBudget,
                        businessCategory = candidate.messageClass.shortLabel,
                        possessionTimeline = candidate.availabilityDate.ifBlank { "Flexible" },
                        specialRequirements = WhatsAppCandidateCsvEngine.sanitizeTextForPublicListing(candidate.rawMessageText).take(450),
                        bhkPreference = candidate.bhkType,
                        status = "OPEN",
                        createdAt = now
                    )
                    repository.postTenantRequirement(req)
                    if (authUid.isNotBlank() && firestoreSync != null) {
                        firestoreSync.upsertRequirement(authUid, req)
                    }
                    val updatedCand = candidate.copy(
                        adminConfirmationNote = "Converted to private CRM lead $reqId",
                        updatedAt = now,
                        auditTrail = "${candidate.auditTrail}\n$nowLabel: Converted to private CRM lead ($reqId) by ${user.fullName}."
                    )
                    repository.saveWhatsAppCandidate(updatedCand)
                    if (authUid.isNotBlank()) firestoreSync?.upsertWhatsAppCandidate(authUid, updatedCand)
                    createdCount++
                    _whatsAppCsvProgress.update {
                        it.copy(
                            processed = idx + 1,
                            total = total,
                            statusLabel = "Converting requirements to CRM leads: ${idx + 1} / $total…"
                        )
                    }
                }
                val summary = "Converted $createdCount requirement/seeker message(s) into private CRM leads (never published as property ads)."
                _whatsAppCsvProgress.value = ImportProgressState(
                    isProcessing = false,
                    processed = total,
                    total = total,
                    statusLabel = summary
                )
                _bannerMessage.value = summary
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _whatsAppCsvProgress.value = ImportProgressState(
                    errorMessage = e.localizedMessage ?: "Failed converting requirements to CRM leads."
                )
            }
        }
    }

    fun runAiBatchProcessing(onlyFailed: Boolean = false, resumeFromCheckpoint: Boolean = false) {
        val user = requireAdminForWhatsAppCsv() ?: return
        if (_aiBatchState.value.isRunning) return
        aiBatchAutoResumeJob?.cancel()
        aiBatchPauseRequested = false

        val activeCheckpoint = if (resumeFromCheckpoint) {
            cachedAiCheckpoint
        } else {
            cachedAiCheckpoint?.takeIf { it.onlyFailed == onlyFailed && it.hasPendingWork }
        }
        val effectiveOnlyFailed = if (resumeFromCheckpoint && activeCheckpoint != null) {
            activeCheckpoint.onlyFailed
        } else {
            onlyFailed
        }
        val autoResumePref = _aiBatchState.value.autoResumeEnabled

        aiBatchJob = viewModelScope.launch {
            try {
                val outcome = com.example.data.model.AiBatchQuotaEngine.runResumableBatch(
                    candidates = allWhatsAppCandidates.value,
                    existingCheckpoint = activeCheckpoint,
                    onlyFailed = effectiveOnlyFailed,
                    batchScope = "ALL",
                    batchWindowSize = 25,
                    autoResumeEnabled = autoResumePref,
                    policy = com.example.data.model.AiQuotaBackoffPolicy(),
                    actorName = user.fullName,
                    formatTimestamp = { ts -> IndiaFormatting.formatIstDateTime(ts) },
                    nowProvider = { System.currentTimeMillis() },
                    delayFn = { ms -> kotlinx.coroutines.delay(ms) },
                    isPauseRequested = { aiBatchPauseRequested },
                    extractFn = { candidate ->
                        // Always strip Indian phone numbers before calling cloud AI
                        val safeText = WhatsAppCandidateCsvEngine.sanitizeTextForPublicListing(candidate.rawMessageText)
                        val draft = aiRepository.extractListingFromText(
                            rawAdvertisement = safeText.ifBlank { candidate.rawMessageText.take(2000) },
                            defaultCity = candidate.city.ifBlank { "Mumbai" },
                            allowQuotaFallback = false
                        )
                        val mappedClass = when (draft.messageClass) {
                            ImportMessageClass.TENANT_LOOKING -> WhatsAppCandidateClass.TENANT_REQUIREMENTS
                            ImportMessageClass.FLATMATE_WANTED -> WhatsAppCandidateClass.LOOKING_FOR_FLATMATES
                            ImportMessageClass.ROOM_AVAILABLE -> WhatsAppCandidateClass.FLATMATE_VACANCIES
                            ImportMessageClass.PG_HOSTEL_LISTING -> WhatsAppCandidateClass.PG_AND_HOSTEL
                            ImportMessageClass.IRRELEVANT -> WhatsAppCandidateClass.OTHER_IRRELEVANT
                            ImportMessageClass.PROPERTY_AVAILABLE, ImportMessageClass.BROKER_INVENTORY -> WhatsAppCandidateClass.AVAILABLE_PROPERTIES
                        }
                        com.example.data.model.ExtractedBatchEnrichment(
                            title = draft.title,
                            messageClass = mappedClass,
                            confidence = draft.extractionConfidence,
                            category = draft.category,
                            bhkType = draft.bhkType,
                            city = draft.city,
                            locality = draft.locality,
                            monthlyRentInr = draft.monthlyRentInr,
                            securityDepositInr = draft.securityDepositInr,
                            carpetAreaSqFt = draft.carpetAreaSqFt,
                            furnishingStatus = draft.furnishingStatus,
                            brokerageTerms = draft.brokerageTerms,
                            availabilityDate = draft.availabilityDate,
                            amenitiesCsv = draft.amenitiesCsv
                        )
                    },
                    onPersistCandidate = { updated ->
                        repository.saveWhatsAppCandidate(updated)
                        if (authUid.isNotBlank()) firestoreSync?.upsertWhatsAppCandidate(authUid, updated)
                    },
                    onProgress = { checkpoint, summary ->
                        cachedAiCheckpoint = if (checkpoint.hasPendingWork) checkpoint else null
                        _aiBatchState.value = summary
                        if (checkpoint.hasPendingWork) {
                            sessionPrefs.saveAiBatchCheckpointRaw(checkpoint.encode())
                        } else if (!summary.isRunning && !summary.isPaused) {
                            sessionPrefs.clearAiBatchCheckpointRaw()
                        }
                    }
                )
                _bannerMessage.value = outcome.summary.statusMessage
                if (outcome.checkpoint.hasPendingWork &&
                    outcome.checkpoint.autoResumeEnabled &&
                    (outcome.checkpoint.pauseKind == com.example.data.model.AiBatchPauseKind.RATE_LIMITED ||
                        outcome.checkpoint.pauseKind == com.example.data.model.AiBatchPauseKind.QUOTA_EXHAUSTED) &&
                    outcome.checkpoint.retryAfterEpochMs > 0L
                ) {
                    scheduleAiBatchCountdownAndAutoResume(outcome.checkpoint)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiBatchState.value = _aiBatchState.value.copy(
                    isRunning = false,
                    lastError = e.localizedMessage ?: "AI batch failed."
                )
            }
        }
    }

    fun pauseAiBatchProcessing() {
        if (!_aiBatchState.value.isRunning) return
        aiBatchPauseRequested = true
        _aiBatchState.value = _aiBatchState.value.copy(
            statusMessage = "Pausing safely after current item and saving checkpoint…"
        )
    }

    fun resumeAiBatchProcessing() {
        aiBatchAutoResumeJob?.cancel()
        runAiBatchProcessing(
            onlyFailed = cachedAiCheckpoint?.onlyFailed ?: false,
            resumeFromCheckpoint = true
        )
    }

    fun setAiBatchAutoResumeEnabled(enabled: Boolean) {
        val updatedState = _aiBatchState.value.copy(autoResumeEnabled = enabled)
        _aiBatchState.value = updatedState
        val cp = cachedAiCheckpoint?.copy(autoResumeEnabled = enabled)
        if (cp != null) {
            cachedAiCheckpoint = cp
            viewModelScope.launch {
                sessionPrefs.saveAiBatchCheckpointRaw(cp.encode())
            }
            if (enabled && cp.hasPendingWork && !updatedState.isRunning &&
                (cp.pauseKind == com.example.data.model.AiBatchPauseKind.RATE_LIMITED ||
                    cp.pauseKind == com.example.data.model.AiBatchPauseKind.QUOTA_EXHAUSTED) &&
                cp.retryAfterEpochMs > 0L
            ) {
                scheduleAiBatchCountdownAndAutoResume(cp)
            } else if (!enabled) {
                aiBatchAutoResumeJob?.cancel()
            }
        } else if (!enabled) {
            aiBatchAutoResumeJob?.cancel()
        }
    }

    fun clearAiBatchCheckpoint() {
        aiBatchAutoResumeJob?.cancel()
        if (_aiBatchState.value.isRunning) return
        cachedAiCheckpoint = null
        viewModelScope.launch {
            sessionPrefs.clearAiBatchCheckpointRaw()
        }
        _aiBatchState.value = com.example.data.model.AiBatchProcessingSummary(
            autoResumeEnabled = _aiBatchState.value.autoResumeEnabled,
            statusMessage = "Saved checkpoint cleared. Already-enriched candidates remain protected from re-processing."
        )
    }

    private fun scheduleAiBatchCountdownAndAutoResume(checkpoint: com.example.data.model.AiBatchCheckpoint) {
        aiBatchAutoResumeJob?.cancel()
        aiBatchAutoResumeJob = viewModelScope.launch {
            while (true) {
                val nowMs = System.currentTimeMillis()
                val remainingSec = ((checkpoint.retryAfterEpochMs - nowMs + 999L) / 1000L).toInt()
                if (remainingSec <= 0) {
                    _aiBatchState.value = _aiBatchState.value.copy(
                        retryAvailableInSec = 0,
                        statusMessage = if (_aiBatchState.value.autoResumeEnabled) {
                            "Quota cooldown finished — resuming remaining ${checkpoint.remainingCount} records automatically…"
                        } else {
                            "Quota cooldown finished — tap Resume Processing to continue (${checkpoint.remainingCount} remaining)."
                        }
                    )
                    if (_aiBatchState.value.autoResumeEnabled && !_aiBatchState.value.isRunning && cachedAiCheckpoint?.hasPendingWork == true) {
                        // On cold startup, wait for admin verification and the authoritative Firestore snapshot
                        // before resuming so auto-resume never fails prematurely or clears the checkpoint.
                        val adminReady = isVerifiedAdmin.value ||
                            (kotlinx.coroutines.withTimeoutOrNull(15_000L) { isVerifiedAdmin.first { it } } == true)
                        if (!adminReady) {
                            _aiBatchState.value = _aiBatchState.value.copy(
                                statusMessage = "Waiting for admin verification before auto-resuming checkpoint at Row #${checkpoint.nextResumeRowNumber}."
                            )
                            break
                        }
                        if (allWhatsAppCandidates.value.isEmpty() && !_cloudWhatsAppLoaded.value) {
                            kotlinx.coroutines.withTimeoutOrNull(15_000L) {
                                combine(allWhatsAppCandidates, _cloudWhatsAppLoaded) { list, loaded ->
                                    list.isNotEmpty() || loaded
                                }.first { it }
                            }
                        }
                        if (!_aiBatchState.value.isRunning && cachedAiCheckpoint?.hasPendingWork == true) {
                            runAiBatchProcessing(
                                onlyFailed = checkpoint.onlyFailed,
                                resumeFromCheckpoint = true
                            )
                        }
                    }
                    break
                }
                _aiBatchState.value = _aiBatchState.value.copy(retryAvailableInSec = remainingSec)
                kotlinx.coroutines.delay(1_000L)
            }
        }
    }

    fun overrideWhatsAppCandidateSource(
        candidate: WhatsAppImportCandidateEntity,
        sourceType: com.example.data.model.ListingSourceType
    ) {
        val user = requireAdminForWhatsAppCsv() ?: return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val updated = com.example.data.model.LeadIntelligenceEngine.withSourceOverride(
                candidate = candidate.copy(updatedAt = now),
                sourceType = sourceType,
                actorName = user.fullName,
                timestampLabel = IndiaFormatting.formatIstDateTime(now)
            )
            repository.saveWhatsAppCandidate(updated)
            if (authUid.isNotBlank()) firestoreSync?.upsertWhatsAppCandidate(authUid, updated)
            _bannerMessage.value = "Row #${candidate.sourceRowNumber} source set to ${sourceType.label}."
        }
    }

    fun bulkUpdateWhatsAppCandidateStatus(
        candidateIds: Set<String>,
        newStatus: CandidateReviewStatus,
        note: String
    ) {
        val user = requireAdminForWhatsAppCsv() ?: return
        if (candidateIds.isEmpty()) return
        // Never allow bulk actions to mark VERIFIED directly or publish historical records
        val safeStatus = if (newStatus == CandidateReviewStatus.VERIFIED) {
            CandidateReviewStatus.NEEDS_CONFIRMATION
        } else newStatus
        val targets = allWhatsAppCandidates.value.filter { it.id in candidateIds }
        if (targets.isEmpty()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val nowLabel = IndiaFormatting.formatIstDateTime(now)
            val updatedList = targets.map { cand ->
                cand.copy(
                    reviewStatus = safeStatus,
                    adminConfirmationNote = note.ifBlank { cand.adminConfirmationNote }.take(500),
                    updatedAt = now,
                    auditTrail = "${cand.auditTrail}\n$nowLabel: Bulk status -> ${safeStatus.label} by ${user.fullName}".takeLast(3800)
                )
            }
            repository.saveWhatsAppCandidates(updatedList)
            if (authUid.isNotBlank() && firestoreSync != null) {
                firestoreSync.updateWhatsAppCandidatesBatch(updatedList)
            }
            _bannerMessage.value = "Updated ${updatedList.size} candidate(s) to ${safeStatus.label}. Nothing auto-published."
        }
    }

    fun bulkEditWhatsAppCandidates(
        candidateIds: Set<String>,
        request: com.example.data.model.BulkEditRequest
    ) {
        val user = requireAdminForWhatsAppCsv() ?: return
        if (candidateIds.isEmpty()) return
        val targets = allWhatsAppCandidates.value.filter { it.id in candidateIds }
        if (targets.isEmpty()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val nowLabel = IndiaFormatting.formatIstDateTime(now)
            val updatedList = targets.map { cand ->
                com.example.data.model.LeadIntelligenceEngine.applyBulkEdit(
                    candidate = cand,
                    request = request,
                    actorName = user.fullName,
                    timestampMs = now,
                    timestampLabel = nowLabel
                )
            }
            repository.saveWhatsAppCandidates(updatedList)
            if (authUid.isNotBlank() && firestoreSync != null) {
                firestoreSync.updateWhatsAppCandidatesBatch(updatedList)
            }
            _bannerMessage.value = "Bulk edited ${updatedList.size} candidate(s). Historical source messages stayed protected."
        }
    }

    fun bulkDeleteSelectedWhatsAppCandidates(candidateIds: Set<String>) {
        val user = requireAdminForWhatsAppCsv() ?: return
        val targets = allWhatsAppCandidates.value.filter {
            it.id in candidateIds && it.convertedPropertyId.isBlank()
        }
        if (targets.isEmpty()) {
            _bannerMessage.value = "No unconverted selected candidates to delete (converted live listings are protected)."
            return
        }
        val ids = targets.map { it.id }.distinct()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                ids.forEach { repository.deleteWhatsAppCandidate(it) }
            }
            val cloudErr = if (authUid.isNotBlank() && firestoreSync != null) {
                firestoreSync.deleteWhatsAppCandidatesBatch(ids).exceptionOrNull()?.localizedMessage
            } else null
            val audit = AuditLogEntity(
                id = "audit_${UUID.randomUUID().toString().take(8)}",
                actorUserId = user.id,
                actorName = user.fullName,
                actorRole = user.role.name,
                action = "WHATSAPP_BULK_DELETED",
                targetType = "WHATSAPP_IMPORT_CANDIDATES",
                targetId = "bulk_selected",
                detail = "Deleted ${ids.size} selected unconverted WhatsApp candidates."
            )
            repository.recordAuditLog(audit)
            if (authUid.isNotBlank()) firestoreSync?.addAuditLog(authUid, audit)
            _bannerMessage.value = if (cloudErr != null) {
                "Deleted ${ids.size} locally, but cloud delete failed: $cloudErr"
            } else {
                "Deleted ${ids.size} selected candidate(s). Converted live listings were preserved."
            }
        }
    }

    fun retryFailedPipelineRecords() {
        val failedIds = _autoPipelineReport.value.failedCandidateIds.toSet()
        if (failedIds.isEmpty()) return
        runAutomaticBulkImportPipeline(retryIds = failedIds)
    }

    /**
     * Automatic idempotent Bulk Import Pipeline:
     * 1) Processes ALL valid CSV rows from preview (or already-imported candidates).
     * 2) Deduplicates & merges exact (messageHash) and conservative probable duplicates.
     * 3) Routes every unique useful record into its existing Firebase collection:
     *    - AVAILABLE_PROPERTIES & PG_AND_HOSTEL (with rent > 0) -> properties (DRAFT / HISTORICAL — never falsely live!)
     *    - FLATMATE_VACANCIES (with rent > 0) -> flatmate_listings (DRAFT, hideContactUntilConnected = true)
     *    - TENANT_REQUIREMENTS & LOOKING_FOR_FLATMATES -> private users/{uid}/requirements
     *    - ALL unique rows (incl. missing-rent & irrelevant) -> restricted admin whatsapp_import_candidates
     */
    fun runAutomaticBulkImportPipeline(retryIds: Set<String>? = null) {
        val user = requireAdminForWhatsAppCsv() ?: return
        if (_autoPipelineReport.value.isRunning) return

        val preview = _whatsAppCsvPreview.value
        val sourceList = when {
            !retryIds.isNullOrEmpty() -> allWhatsAppCandidates.value.filter { it.id in retryIds }
            preview != null && preview.candidates.isNotEmpty() -> preview.candidates
            else -> allWhatsAppCandidates.value
        }
        val batchId = preview?.batchId ?: sourceList.firstOrNull()?.batchId.orEmpty()
        if (sourceList.isEmpty()) {
            _autoPipelineReport.value = com.example.data.model.AutomaticPipelineReport(
                lastError = "Upload or paste a CSV file first, then run the Automatic Bulk Import Pipeline."
            )
            return
        }

        viewModelScope.launch {
            val totalInput = if (!retryIds.isNullOrEmpty()) sourceList.size else (preview?.totalRowsParsed ?: sourceList.size)
            _autoPipelineReport.value = com.example.data.model.AutomaticPipelineReport(
                isRunning = true,
                stageLabel = "Deduplicating & merging exact and probable duplicates…",
                totalCsvRows = totalInput,
                processedRows = 0,
                remainingRows = sourceList.size,
                batchId = batchId
            )

            try {
                val deduped = withContext(Dispatchers.Default) {
                    if (!retryIds.isNullOrEmpty()) {
                        com.example.data.model.MergedDedupeResult(sourceList, 0, 0, 0)
                    } else {
                        com.example.data.model.BulkImportPipelineEngine.deduplicateAndMergeCandidates(
                            candidates = sourceList,
                            mergeProbable = false
                        )
                    }
                }
                val unique = deduped.uniqueCandidates
                val availCount = unique.count { it.messageClass == WhatsAppCandidateClass.AVAILABLE_PROPERTIES }
                val tenantCount = unique.count { it.messageClass == WhatsAppCandidateClass.TENANT_REQUIREMENTS }
                val fmVacCount = unique.count { it.messageClass == WhatsAppCandidateClass.FLATMATE_VACANCIES }
                val fmSeekCount = unique.count { it.messageClass == WhatsAppCandidateClass.LOOKING_FOR_FLATMATES }
                val pgCount = unique.count { it.messageClass == WhatsAppCandidateClass.PG_AND_HOSTEL }
                val irrelCount = unique.count { it.messageClass == WhatsAppCandidateClass.OTHER_IRRELEVANT }

                var savedCandidates = 0
                var savedProps = 0
                var savedFlatmates = 0
                var savedLeads = 0
                var skippedNoRent = 0
                val failedIds = mutableListOf<String>()
                var lastErr: String? = null

                val failedStagingIds = mutableSetOf<String>()

                // Step 1: Save all unique records into admin-only whatsapp_import_candidates in safe resumable chunks
                unique.chunked(200).forEach { chunk ->
                    withContext(Dispatchers.IO) {
                        repository.saveWhatsAppCandidates(chunk)
                    }
                    if (authUid.isNotBlank() && firestoreSync != null) {
                        val cloudRes = firestoreSync.insertWhatsAppCandidatesBatchSkipExisting(authUid, chunk)
                        val summary = cloudRes.getOrNull()
                        if (cloudRes.isFailure || summary == null) {
                            lastErr = cloudRes.exceptionOrNull()?.localizedMessage ?: "Staging cloud batch failed"
                            val ids = chunk.map { it.id }
                            failedIds.addAll(ids)
                            failedStagingIds.addAll(ids)
                        } else {
                            // Count only genuinely newly created Firestore documents
                            savedCandidates += summary.importedCount
                        }
                    } else {
                        savedCandidates += chunk.size
                    }
                }

                val effectiveOwnerUid = authUid.ifBlank { user.id }

                // Step 2: Route each unique record whose staging write succeeded into its appropriate existing collection
                unique.forEachIndexed { idx, candidate ->
                    if (candidate.id in failedStagingIds) {
                        return@forEachIndexed
                    }
                    val now = System.currentTimeMillis()
                    val city = candidate.city.trim().ifBlank { "Mumbai" }
                    val locality = candidate.locality.trim().ifBlank { city }
                    val state = IndiaGeoData.cityToState[city] ?: user.state.ifBlank { "Maharashtra" }
                    val safeSummary = WhatsAppCandidateCsvEngine.sanitizeTextForPublicListing(candidate.rawMessageText).take(260)

                    when (candidate.messageClass) {
                        WhatsAppCandidateClass.AVAILABLE_PROPERTIES, WhatsAppCandidateClass.PG_AND_HOSTEL -> {
                            if (candidate.monthlyRentInr <= 0L) {
                                skippedNoRent++
                            } else {
                                val propId = "prop_${candidate.id.removePrefix("wac_")}"
                                val cat = if (candidate.messageClass == WhatsAppCandidateClass.PG_AND_HOSTEL) {
                                    PropertyCategory.PG_COLIVING
                                } else {
                                    candidate.category.takeIf { it.isResidential } ?: PropertyCategory.RESIDENTIAL_FLAT
                                }
                                val title = candidate.extractedTitle.replace("_", " ").trim().let {
                                    if (it.length < 5) "${candidate.bhkType.label} ${cat.label} in $locality" else it
                                }.take(150)
                                val carpet = candidate.carpetAreaSqFt.coerceAtLeast(0)
                                val prop = PropertyEntity(
                                    id = propId,
                                    ownerUserId = effectiveOwnerUid,
                                    agencyId = user.agencyId,
                                    title = title,
                                    category = cat,
                                    description = "[UNCONFIRMED HISTORICAL IMPORT] $title in $locality, $city. $safeSummary".take(2000),
                                    state = state,
                                    city = city,
                                    locality = locality,
                                    address = "$locality, $city",
                                    pinCode = defaultPinCodeForCity(city),
                                    latitude = if (city.equals("Bengaluru", true)) 12.9716 else 19.0760,
                                    longitude = if (city.equals("Bengaluru", true)) 77.5946 else 72.8777,
                                    carpetAreaSqFt = carpet,
                                    builtUpAreaSqFt = 0,
                                    monthlyRentInr = candidate.monthlyRentInr,
                                    securityDepositInr = candidate.securityDepositInr.coerceAtLeast(0L),
                                    maintenanceInr = 0L,
                                    floorLabel = "",
                                    furnishingStatus = candidate.furnishingStatus,
                                    parkingSpaces = 0,
                                    possessionDate = candidate.availabilityDate.ifBlank { "Unconfirmed" },
                                    brokerageTerms = candidate.brokerageTerms.ifBlank { "Unconfirmed" },
                                    amenitiesCsv = candidate.amenitiesCsv,
                                    photoRefsCsv = if (cat == PropertyCategory.PG_COLIVING) "drawable:img_pg_hostel" else "drawable:img_residential_flat",
                                    bhkType = candidate.bhkType,
                                    bathrooms = if (candidate.bhkType == BhkType.BHK_3 || candidate.bhkType == BhkType.BHK_4_PLUS) 2 else 1,
                                    roomSharingType = SharedDuplicateChecker.detectSharingType(
                                        candidate.rawMessageText,
                                        title,
                                        cat
                                    ) ?: RoomSharingType.NOT_STATED,
                                    hasAc = candidate.amenitiesCsv.contains("AC", ignoreCase = true),
                                    hasKitchen = cat == PropertyCategory.RESIDENTIAL_FLAT,
                                    historicalStatus = HistoricalDataStatus.HISTORICAL,
                                    sourceGroup = candidate.sourceGroupName.ifBlank { candidate.sourceFileName },
                                    originalMessageDate = candidate.originalMessageDate,
                                    lastAvailabilityConfirmationNote = "Auto-ingested as UNCONFIRMED DRAFT from Row #${candidate.sourceRowNumber}",
                                    brokerName = user.fullName,
                                    brokerPhoneMasked = candidate.maskedContactHint.ifBlank { "Protected" },
                                    authorizationStatus = AuthorizationStatus.DIRECT_BROKER,
                                    listingStatus = ListingStatus.DRAFT,
                                    availabilityConfirmedAt = now,
                                    isVerifiedBroker = false,
                                    isDuplicateFlagged = false,
                                    updatedAt = now
                                )
                                val cloudOk = if (authUid.isNotBlank() && firestoreSync != null) {
                                    val r = firestoreSync.upsertProperty(authUid, prop)
                                    if (r.isFailure) {
                                        lastErr = r.exceptionOrNull()?.localizedMessage
                                        failedIds.add(candidate.id)
                                        false
                                    } else true
                                } else true
                                if (cloudOk) {
                                    repository.savePropertyListing(prop)
                                    savedProps++
                                }
                            }
                        }

                        WhatsAppCandidateClass.FLATMATE_VACANCIES -> {
                            if (candidate.monthlyRentInr <= 0L) {
                                skippedNoRent++
                            } else {
                                val fmId = "fm_${candidate.id.removePrefix("wac_")}"
                                val title = candidate.extractedTitle.replace("_", " ").trim().let {
                                    if (it.length < 5) "Flatmate Vacancy in $locality" else it
                                }.take(150)
                                val fm = FlatmateListingEntity(
                                    id = fmId,
                                    posterUserId = effectiveOwnerUid,
                                    posterName = user.fullName,
                                    posterRoleLabel = "WhatsApp Import (Unconfirmed)",
                                    listingIntent = FlatmateIntent.LOOKING_FOR_FLATMATE,
                                    title = title,
                                    city = city,
                                    state = state,
                                    locality = locality,
                                    bhkConfiguration = candidate.bhkType,
                                    roomType = RoomSharingType.PRIVATE_ROOM,
                                    occupancyType = OccupancyType.ANY,
                                    furnishingStatus = candidate.furnishingStatus,
                                    rentPerPersonInr = candidate.monthlyRentInr,
                                    depositPerPersonInr = candidate.securityDepositInr.coerceAtLeast(0L),
                                    brokerageNote = candidate.brokerageTerms.ifBlank { "Unconfirmed" }.take(120),
                                    moveInDate = candidate.availabilityDate.ifBlank { "Unconfirmed" }.take(80),
                                    amenitiesCsv = candidate.amenitiesCsv.take(500),
                                    preferredCompatibilityNotes = safeSummary.take(500),
                                    contactMasked = candidate.maskedContactHint.ifBlank { "Protected" },
                                    hideContactUntilConnected = true,
                                    status = ListingStatus.DRAFT
                                )
                                val cloudOk = if (authUid.isNotBlank() && firestoreSync != null) {
                                    val r = firestoreSync.upsertFlatmateListing(authUid, fm)
                                    if (r.isFailure) {
                                        lastErr = r.exceptionOrNull()?.localizedMessage
                                        failedIds.add(candidate.id)
                                        false
                                    } else true
                                } else true
                                if (cloudOk) {
                                    repository.saveFlatmateListing(fm)
                                    savedFlatmates++
                                }
                            }
                        }

                        WhatsAppCandidateClass.TENANT_REQUIREMENTS, WhatsAppCandidateClass.LOOKING_FOR_FLATMATES -> {
                            val reqId = "req_${candidate.id.removePrefix("wac_")}"
                            val maxBudget = candidate.monthlyRentInr.coerceAtLeast(15000L)
                            val req = TenantRequirementEntity(
                                id = reqId,
                                tenantUserId = effectiveOwnerUid,
                                businessName = if (candidate.messageClass == WhatsAppCandidateClass.LOOKING_FOR_FLATMATES) {
                                    "Flatmate Seeker Lead"
                                } else "WhatsApp Tenant Lead",
                                showBusinessPublicly = false,
                                contactName = candidate.senderName.ifBlank { "WhatsApp Lead #${candidate.sourceRowNumber}" },
                                contactPhone = candidate.maskedContactHint.ifBlank { "Protected" },
                                contactEmail = "",
                                category = if (candidate.messageClass == WhatsAppCandidateClass.LOOKING_FOR_FLATMATES) {
                                    PropertyCategory.FLATMATE_SHARE
                                } else PropertyCategory.RESIDENTIAL_FLAT,
                                city = city,
                                state = state,
                                preferredLocalities = locality,
                                minAreaSqFt = 300,
                                maxAreaSqFt = 2000,
                                minBudgetInr = (maxBudget * 0.7).toLong().coerceAtLeast(1000L),
                                maxBudgetInr = maxBudget,
                                businessCategory = candidate.messageClass.shortLabel,
                                possessionTimeline = candidate.availabilityDate.ifBlank { "Unconfirmed" },
                                specialRequirements = safeSummary.take(450),
                                bhkPreference = candidate.bhkType,
                                status = "OPEN",
                                createdAt = now
                            )
                            val cloudOk = if (authUid.isNotBlank() && firestoreSync != null) {
                                val r = firestoreSync.upsertRequirement(authUid, req)
                                if (r.isFailure) {
                                    lastErr = r.exceptionOrNull()?.localizedMessage
                                    failedIds.add(candidate.id)
                                    false
                                } else true
                            } else true
                            if (cloudOk) {
                                repository.postTenantRequirement(req)
                                savedLeads++
                            }
                        }

                        WhatsAppCandidateClass.OTHER_IRRELEVANT -> Unit
                    }

                    if ((idx + 1) % 5 == 0 || idx == unique.lastIndex) {
                        _autoPipelineReport.value = com.example.data.model.AutomaticPipelineReport(
                            isRunning = true,
                            stageLabel = "Ingesting unique record ${idx + 1} / ${unique.size} into existing collections…",
                            totalCsvRows = totalInput,
                            processedRows = idx + 1,
                            remainingRows = (unique.size - (idx + 1)).coerceAtLeast(0),
                            exactDuplicatesRemoved = deduped.exactDuplicatesMerged,
                            probableDuplicatesIdentified = deduped.probableDuplicatesFlagged,
                            probableDuplicatesMerged = deduped.probableDuplicatesMerged,
                            uniquePropertiesCount = availCount,
                            tenantLeadsCount = tenantCount,
                            flatmateVacanciesCount = fmVacCount,
                            flatmateSeekersCount = fmSeekCount,
                            pgHostelCount = pgCount,
                            irrelevantCount = irrelCount,
                            savedCandidatesCount = savedCandidates,
                            savedPropertiesCount = savedProps,
                            savedFlatmatesCount = savedFlatmates,
                            savedLeadsCount = savedLeads,
                            skippedMissingRentCount = skippedNoRent,
                            failedCount = failedIds.distinct().size,
                            failedCandidateIds = failedIds.distinct(),
                            lastError = lastErr,
                            batchId = batchId
                        )
                    }
                }

                val distinctFailed = failedIds.distinct()
                val audit = AuditLogEntity(
                    id = "audit_${UUID.randomUUID().toString().take(8)}",
                    actorUserId = user.id,
                    actorName = user.fullName,
                    actorRole = user.role.name,
                    action = "AUTO_BULK_PIPELINE_RUN",
                    targetType = "WHATSAPP_IMPORT_CANDIDATES",
                    targetId = batchId.ifBlank { "auto_pipeline" },
                    detail = "Total=$totalInput, Unique=${unique.size}, ExactDupMerged=${deduped.exactDuplicatesMerged}, ProbDupMerged=${deduped.probableDuplicatesMerged}, SavedProps=$savedProps (DRAFT), SavedFM=$savedFlatmates (DRAFT), SavedLeads=$savedLeads, SkippedNoRent=$skippedNoRent, Failed=${distinctFailed.size}."
                )
                repository.recordAuditLog(audit)
                if (authUid.isNotBlank()) firestoreSync?.addAuditLog(authUid, audit)

                if (retryIds.isNullOrEmpty()) {
                    _whatsAppCsvPreview.value = null
                }

                _autoPipelineReport.value = com.example.data.model.AutomaticPipelineReport(
                    isRunning = false,
                    stageLabel = "Complete: $savedProps draft properties, $savedFlatmates draft flatmates, $savedLeads private leads saved. Historical records kept unconfirmed (DRAFT).",
                    totalCsvRows = totalInput,
                    processedRows = unique.size,
                    remainingRows = 0,
                    exactDuplicatesRemoved = deduped.exactDuplicatesMerged,
                    probableDuplicatesIdentified = deduped.probableDuplicatesFlagged,
                    probableDuplicatesMerged = deduped.probableDuplicatesMerged,
                    uniquePropertiesCount = availCount,
                    tenantLeadsCount = tenantCount,
                    flatmateVacanciesCount = fmVacCount,
                    flatmateSeekersCount = fmSeekCount,
                    pgHostelCount = pgCount,
                    irrelevantCount = irrelCount,
                    savedCandidatesCount = savedCandidates,
                    savedPropertiesCount = savedProps,
                    savedFlatmatesCount = savedFlatmates,
                    savedLeadsCount = savedLeads,
                    skippedMissingRentCount = skippedNoRent,
                    failedCount = distinctFailed.size,
                    failedCandidateIds = distinctFailed,
                    lastError = lastErr,
                    batchId = batchId
                )
                _bannerMessage.value = "Pipeline done: $savedProps draft properties, $savedFlatmates flatmate drafts, $savedLeads private leads saved (${deduped.exactDuplicatesMerged + deduped.probableDuplicatesMerged} dupes merged, ${distinctFailed.size} failed)."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _autoPipelineReport.value = _autoPipelineReport.value.copy(
                    isRunning = false,
                    lastError = e.localizedMessage ?: "Automatic bulk pipeline failed."
                )
            }
        }
    }

    // --- Unified Admin CSV & WhatsApp Import -> Shared Review Screen ---

    private val _adminCsvDoc = MutableStateFlow<ParsedCsvDocument?>(null)
    val adminCsvDoc: StateFlow<ParsedCsvDocument?> = _adminCsvDoc.asStateFlow()

    private val _adminImportReviewRows = MutableStateFlow<List<AdminImportReviewRow>>(emptyList())
    val adminImportReviewRows: StateFlow<List<AdminImportReviewRow>> = _adminImportReviewRows.asStateFlow()

    private val _adminImportedRequirements = MutableStateFlow<List<AdminImportedRequirementRow>>(emptyList())
    val adminImportedRequirements: StateFlow<List<AdminImportedRequirementRow>> = _adminImportedRequirements.asStateFlow()

    private val _adminImportStatus = MutableStateFlow(ImportProgressState())
    val adminImportStatus: StateFlow<ImportProgressState> = _adminImportStatus.asStateFlow()

    private val _adminImportSummary = MutableStateFlow<AdminImportSummary?>(null)
    val adminImportSummary: StateFlow<AdminImportSummary?> = _adminImportSummary.asStateFlow()

    fun clearAdminImportSession() {
        _adminCsvDoc.value = null
        _adminImportReviewRows.value = emptyList()
        _adminImportedRequirements.value = emptyList()
        _adminImportStatus.value = ImportProgressState()
        _adminImportSummary.value = null
    }

    fun writeAdminCsvTemplateToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(AdminImportEngine.generateTemplateCsv().toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("Could not open selected destination.")
                }
            }
            _bannerMessage.value = if (result.isSuccess) {
                "Saved PropSetu CSV template."
            } else {
                "Failed to save template: ${result.exceptionOrNull()?.localizedMessage ?: "unknown error"}"
            }
        }
    }

    fun loadAdminCsvText(csvText: String, sourceName: String = "pasted.csv") {
        if (!isVerifiedAdmin.value) {
            _adminImportStatus.value = ImportProgressState(errorMessage = "Restricted to verified Admin (${AccessControlPolicy.AUTHORIZED_ADMIN_EMAIL}).")
            return
        }
        if (csvText.isBlank()) {
            _adminImportStatus.value = ImportProgressState(errorMessage = "Paste CSV text first.")
            return
        }
        viewModelScope.launch {
            parseAndStageAdminCsv(fileName = sourceName, csvText = csvText)
        }
    }

    fun loadAdminCsvFile(context: Context, uri: Uri) {
        if (!isVerifiedAdmin.value) {
            _adminImportStatus.value = ImportProgressState(errorMessage = "Restricted to verified Admin (${AccessControlPolicy.AUTHORIZED_ADMIN_EMAIL}).")
            return
        }
        viewModelScope.launch {
            _adminImportSummary.value = null
            _adminImportStatus.value = ImportProgressState(
                isProcessing = true,
                statusLabel = "Reading CSV file…"
            )
            try {
                val fileName = resolveDisplayName(context, uri).ifBlank { "import.csv" }
                val rawBytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                }
                if (rawBytes.isEmpty()) {
                    _adminImportStatus.value = ImportProgressState(errorMessage = "Selected CSV file is empty or unreadable.")
                    return@launch
                }
                parseAndStageAdminCsv(fileName = fileName, csvText = rawBytes.toString(Charsets.UTF_8))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _adminImportStatus.value = ImportProgressState(
                    errorMessage = e.localizedMessage ?: "Failed to parse CSV file."
                )
            }
        }
    }

    private suspend fun parseAndStageAdminCsv(fileName: String, csvText: String) {
        _adminImportSummary.value = null
        _adminImportStatus.value = ImportProgressState(
            isProcessing = true,
            statusLabel = "Parsing CSV rows…"
        )
        try {
            val doc = withContext(Dispatchers.Default) {
                AdminImportEngine.parseCsvDocument(fileName, csvText)
            }
            if (doc.headers.isEmpty() || doc.rows.isEmpty()) {
                _adminImportStatus.value = ImportProgressState(errorMessage = "CSV has no data rows to import.")
                return
            }
            _adminCsvDoc.value = doc
            if (!doc.needsManualMapping) {
                val rows = withContext(Dispatchers.Default) {
                    AdminImportEngine.buildReviewRowsFromCsv(
                        doc = doc,
                        mapping = doc.mapping,
                        existingProperties = allProperties.value,
                        existingPrivates = listingPrivateMap.value
                    )
                }
                val redCount = rows.count { it.hasRedFlag }
                val readyCount = rows.size - redCount
                _adminImportReviewRows.value = rows
                _adminImportStatus.value = ImportProgressState(
                    isProcessing = false,
                    processed = rows.size,
                    total = rows.size,
                    statusLabel = "Loaded ${rows.size} row(s) from $fileName: $readyCount ready, $redCount need attention (not saved yet)."
                )
            } else {
                _adminImportStatus.value = ImportProgressState(
                    isProcessing = false,
                    processed = 0,
                    total = doc.rows.size,
                    statusLabel = "Map columns for $fileName (${doc.rows.size} rows found)."
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _adminImportStatus.value = ImportProgressState(
                errorMessage = e.localizedMessage ?: "Failed to parse CSV."
            )
        }
    }

    fun applyAdminCsvColumnMapping(mapping: CsvColumnMapping) {
        val doc = _adminCsvDoc.value ?: return
        viewModelScope.launch {
            val updatedDoc = doc.copy(mapping = mapping, needsManualMapping = false)
            _adminCsvDoc.value = updatedDoc
            val rows = withContext(Dispatchers.Default) {
                AdminImportEngine.buildReviewRowsFromCsv(
                    doc = updatedDoc,
                    mapping = mapping,
                    existingProperties = allProperties.value,
                    existingPrivates = listingPrivateMap.value
                )
            }
            _adminImportReviewRows.value = rows
            _adminImportSummary.value = null
            _adminImportStatus.value = ImportProgressState(
                isProcessing = false,
                processed = rows.size,
                total = rows.size,
                statusLabel = "Mapped & loaded ${rows.size} row(s) for review."
            )
        }
    }

    fun processAdminWhatsAppImport(
        context: Context,
        pastedText: String,
        uris: List<Uri>
    ) {
        if (!isVerifiedAdmin.value) {
            _adminImportStatus.value = ImportProgressState(errorMessage = "Restricted to verified Admin (${AccessControlPolicy.AUTHORIZED_ADMIN_EMAIL}).")
            return
        }
        viewModelScope.launch {
            _adminImportSummary.value = null
            _adminImportStatus.value = ImportProgressState(
                isProcessing = true,
                statusLabel = "Cleaning WhatsApp messages…"
            )
            try {
                val allMessages = mutableListOf<AdminWhatsAppSourceMessage>()
                withContext(Dispatchers.IO) {
                    if (pastedText.isNotBlank()) {
                        allMessages.addAll(AdminImportEngine.parseWhatsAppTextToMessages(pastedText))
                    }
                    uris.take(10).forEachIndexed { idx, uri ->
                        val name = resolveDisplayName(context, uri).ifBlank { "chat_${idx + 1}.txt" }
                        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                        if (bytes.isNotEmpty()) {
                            allMessages.addAll(AdminImportEngine.extractSourceMessagesFromWhatsAppBytes(name, bytes))
                        }
                    }
                }

                // Re-index cleanly so batch responses match exact indices
                val indexedMessages = allMessages.mapIndexed { idx, m -> m.copy(sourceIndex = idx) }
                if (indexedMessages.isEmpty()) {
                    _adminImportStatus.value = ImportProgressState(
                        errorMessage = "No property or requirement messages found (system lines, greetings & <Media omitted> skipped)."
                    )
                    return@launch
                }

                val messageByIndex = indexedMessages.associateBy { it.sourceIndex }
                val collectedRows = mutableListOf<AdminImportReviewRow>()
                val collectedReqs = mutableListOf<AdminImportedRequirementRow>()
                val batchSize = 5
                var processed = 0
                var batchFailures = 0
                var lastBatchError: String? = null

                indexedMessages.chunked(batchSize).forEach { chunk ->
                    _adminImportStatus.value = ImportProgressState(
                        isProcessing = true,
                        processed = processed,
                        total = indexedMessages.size,
                        statusLabel = "Extracting with Gemini AI (${processed}/${indexedMessages.size} messages)…"
                    )
                    try {
                        val batchResult = aiRepository.extractAdminWhatsAppBatch(chunk)
                        val rows = AdminImportEngine.buildReviewRowsFromAi(
                            listings = batchResult.listings,
                            sourceMessagesByIndex = messageByIndex,
                            existingProperties = allProperties.value,
                            existingPrivates = listingPrivateMap.value
                        )
                        val reqs = AdminImportEngine.buildRequirementsFromAi(
                            requirements = batchResult.requirements,
                            sourceMessagesByIndex = messageByIndex
                        )
                        collectedRows.addAll(rows)
                        collectedReqs.addAll(reqs)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        batchFailures++
                        lastBatchError = e.localizedMessage ?: "AI extraction failed"
                    }
                    processed += chunk.size
                }

                _adminImportReviewRows.value = collectedRows.mapIndexed { i, r ->
                    r.copy(rowLabel = "WA #${i + 1}")
                }
                _adminImportedRequirements.value = (_adminImportedRequirements.value + collectedReqs)
                    .distinctBy { it.summary + "|" + it.seekerPhone }

                _adminImportStatus.value = ImportProgressState(
                    isProcessing = false,
                    processed = indexedMessages.size,
                    total = indexedMessages.size,
                    statusLabel = "Extracted ${collectedRows.size} flat(s) and ${collectedReqs.size} requirement(s) for review (not saved yet).",
                    errorMessage = if (batchFailures > 0 && collectedRows.isEmpty()) {
                        "Gemini extraction failed: $lastBatchError"
                    } else if (batchFailures > 0) {
                        "$batchFailures batch(es) encountered an error ($lastBatchError)."
                    } else null
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _adminImportStatus.value = ImportProgressState(
                    errorMessage = e.localizedMessage ?: "WhatsApp import failed."
                )
            }
        }
    }

    fun updateAdminImportReviewRow(updatedRow: AdminImportReviewRow) {
        val evaluated = AdminImportEngine.evaluateReviewRow(
            row = updatedRow,
            existingProperties = allProperties.value,
            existingPrivates = listingPrivateMap.value
        )
        _adminImportReviewRows.update { list ->
            list.map { if (it.rowId == evaluated.rowId) evaluated else it }
        }
    }

    fun toggleAdminImportSelectAll(selected: Boolean) {
        _adminImportReviewRows.update { list ->
            list.map { it.copy(selected = selected) }
        }
    }

    fun removeAdminImportReviewRow(rowId: String) {
        _adminImportReviewRows.update { list ->
            list.filterNot { it.rowId == rowId }
        }
    }

    fun importSelectedAdminReviewRows() {
        if (!isVerifiedAdmin.value || authUid.isBlank()) {
            _bannerMessage.value = "Restricted to verified Admin (${AccessControlPolicy.AUTHORIZED_ADMIN_EMAIL})."
            return
        }
        val rows = _adminImportReviewRows.value
        val selectedRows = rows.filter { it.selected }
        if (selectedRows.isEmpty()) {
            _bannerMessage.value = "Select at least one row to import."
            return
        }
        viewModelScope.launch {
            _adminImportStatus.value = ImportProgressState(
                isProcessing = true,
                processed = 0,
                total = selectedRows.size,
                statusLabel = "Importing ${selectedRows.size} selected draft(s)…"
            )

            var added = 0
            var updated = 0
            var skipped = 0
            var failed = 0
            val failures = mutableListOf<AdminImportRowFailure>()
            val completedIds = mutableSetOf<String>()

            val existingPropsById = allProperties.value.associateBy { it.id }
            val existingPrivates = listingPrivateMap.value

            selectedRows.forEachIndexed { idx, rawRow ->
                val row = AdminImportEngine.evaluateReviewRow(
                    row = rawRow,
                    existingProperties = allProperties.value,
                    existingPrivates = existingPrivates
                )
                when {
                    row.hasRedFlag -> {
                        failed++
                        failures.add(
                            AdminImportRowFailure(
                                rowLabel = row.rowLabel,
                                reason = "Missing required: ${row.missingRequiredFields.joinToString(", ")}"
                            )
                        )
                    }
                    row.isDuplicate && row.duplicateAction == DuplicateResolutionAction.SKIP -> {
                        skipped++
                        completedIds.add(row.rowId)
                    }
                    else -> {
                        val isUpdate = row.isDuplicate &&
                            row.duplicateAction == DuplicateResolutionAction.UPDATE_EXISTING &&
                            !row.matchedDuplicatePropertyId.isNullOrBlank()
                        val targetId = if (isUpdate) {
                            row.matchedDuplicatePropertyId!!
                        } else {
                            "prop_${UUID.randomUUID().toString().take(10)}"
                        }
                        val (prop, priv) = AdminImportEngine.buildPropertyAndPrivatePair(
                            row = row,
                            adminUid = authUid,
                            targetPropertyId = targetId,
                            existingProperty = if (isUpdate) existingPropsById[targetId] else null,
                            existingPrivate = if (isUpdate) existingPrivates[targetId] else null
                        )
                        val writeRes = if (firestoreSync != null) {
                            val pRes = firestoreSync.upsertProperty(authUid, prop, allowAdminOverride = true)
                            if (pRes.isFailure) {
                                pRes
                            } else {
                                firestoreSync.upsertListingPrivate(priv)
                            }
                        } else {
                            Result.success(Unit)
                        }

                        if (writeRes.isSuccess) {
                            repository.savePropertyListing(prop)
                            repository.saveListingPrivate(priv)
                            completedIds.add(row.rowId)
                            if (isUpdate) updated++ else added++
                        } else {
                            failed++
                            failures.add(
                                AdminImportRowFailure(
                                    rowLabel = row.rowLabel,
                                    reason = writeRes.exceptionOrNull()?.localizedMessage ?: "Firestore write failed"
                                )
                            )
                        }
                    }
                }
                _adminImportStatus.value = ImportProgressState(
                    isProcessing = true,
                    processed = idx + 1,
                    total = selectedRows.size,
                    statusLabel = "Saving drafts (${idx + 1}/${selectedRows.size})…"
                )
            }

            _adminImportReviewRows.update { list ->
                list.filterNot { it.rowId in completedIds }
            }
            val summary = AdminImportSummary(
                added = added,
                updated = updated,
                skipped = skipped,
                failed = failed,
                failures = failures
            )
            _adminImportSummary.value = summary
            _adminImportStatus.value = ImportProgressState(
                isProcessing = false,
                processed = selectedRows.size,
                total = selectedRows.size,
                statusLabel = "Import finished: $added added, $updated updated, $skipped skipped, $failed failed."
            )
            _bannerMessage.value = "Draft import: $added added, $updated updated, $skipped skipped, $failed failed."
        }
    }
}

