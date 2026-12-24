package com.example.data.model

/**
 * PropSetu Multi-Role Capability Model.
 *
 * Ordinary users may hold one primary workspace plus additional approved capabilities
 * (for example, a Property Owner who is also a Tenant Seeker and Flatmate Poster).
 *
 * Privileged capabilities ([ADMINISTRATOR], [SUPER_ADMIN]) are NEVER self-selectable
 * and are verified strictly against server-controlled Firestore collections:
 * - /admins/{uid}       -> Marketplace Operations Administrator
 * - /super_admins/{uid} -> Infrastructure / Developer Controls
 */
enum class UserCapability(
    val label: String,
    val shortLabel: String,
    val description: String,
    val requiresApproval: Boolean,
    val isPrivileged: Boolean
) {
    TENANT_SEEKER(
        label = "Tenant / Home Seeker",
        shortLabel = "Tenant",
        description = "Browse homes, save listings, send enquiries, schedule visits & track searches.",
        requiresApproval = false,
        isPrivileged = false
    ),
    FLATMATE_SEEKER(
        label = "Flatmate Seeker",
        shortLabel = "Flatmate Seeker",
        description = "Search compatible flatmates, rooms, save posts & send safe intros.",
        requiresApproval = false,
        isPrivileged = false
    ),
    PROPERTY_OWNER(
        label = "Property Owner",
        shortLabel = "Owner",
        description = "Create and manage your own property listings, pricing, photos & enquiries.",
        requiresApproval = false,
        isPrivileged = false
    ),
    FLATMATE_POSTER(
        label = "Flatmate / Room Poster",
        shortLabel = "Room Poster",
        description = "Advertise vacant rooms, set rent splits, house rules & manage room enquiries.",
        requiresApproval = false,
        isPrivileged = false
    ),
    PG_HOSTEL_OPERATOR(
        label = "PG / Hostel Operator",
        shortLabel = "PG Operator",
        description = "Manage PG/hostel units, room sharing types, amenities, vacancies & enquiries.",
        requiresApproval = true,
        isPrivileged = false
    ),
    BROKER_AGENCY(
        label = "Broker / Agency",
        shortLabel = "Broker / Agency",
        description = "Manage client inventory, agency team leads, co-broke deals & RERA verification.",
        requiresApproval = true,
        isPrivileged = false
    ),
    ADMINISTRATOR(
        label = "Marketplace Administrator",
        shortLabel = "Admin",
        description = "Moderate listings, verify accounts, review reports & manage WhatsApp imports.",
        requiresApproval = true,
        isPrivileged = true
    ),
    SUPER_ADMIN(
        label = "Super Admin / Developer",
        shortLabel = "Super Admin",
        description = "Infrastructure, database, deployment & developer environment controls.",
        requiresApproval = true,
        isPrivileged = true
    );

    companion object {
        val selfSelectable: List<UserCapability> = entries.filterNot { it.isPrivileged }

        fun fromRaw(raw: String?): UserCapability? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }

        fun legacyDefaultFor(role: UserRole): Set<UserCapability> = when (role) {
            UserRole.TENANT -> setOf(TENANT_SEEKER)
            UserRole.FLATMATE_SEEKER -> setOf(FLATMATE_SEEKER, FLATMATE_POSTER)
            UserRole.OWNER -> setOf(PROPERTY_OWNER, TENANT_SEEKER)
            UserRole.PG_HOSTEL_OPERATOR -> setOf(PG_HOSTEL_OPERATOR, PROPERTY_OWNER)
            UserRole.BROKER -> setOf(BROKER_AGENCY)
            UserRole.AGENCY -> setOf(BROKER_AGENCY)
            UserRole.ADMIN -> setOf(TENANT_SEEKER)
        }
    }
}

enum class CapabilityApprovalStatus(val label: String) {
    ACTIVE("Active"),
    PENDING_APPROVAL("Pending Approval"),
    SUSPENDED("Suspended"),
    REVOKED("Revoked");

    companion object {
        fun fromRaw(raw: String?): CapabilityApprovalStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: ACTIVE
    }
}

enum class WorkspaceMode(
    val label: String,
    val shortLabel: String,
    val requiredCapability: UserCapability
) {
    TENANT("Renter Workspace", "Tenant", UserCapability.TENANT_SEEKER),
    FLATMATE_SEEKER("Flatmate Search", "Flatmate", UserCapability.FLATMATE_SEEKER),
    FLATMATE_POSTER("My Room Posts", "Room Posts", UserCapability.FLATMATE_POSTER),
    OWNER("Owner Hub", "Owner", UserCapability.PROPERTY_OWNER),
    PG_OPERATOR("PG & Hostel Hub", "PG Hub", UserCapability.PG_HOSTEL_OPERATOR),
    BROKER("Broker Workspace", "Broker", UserCapability.BROKER_AGENCY),
    AGENCY("Agency Hub", "Agency", UserCapability.BROKER_AGENCY),
    ADMIN("Admin Operations", "Admin", UserCapability.ADMINISTRATOR);

    companion object {
        fun fromRaw(raw: String?): WorkspaceMode? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

/**
 * Explicit diagnostic state for Firestore /admins/{uid} verification so
 * the app never silently hides why an administrator dashboard is unavailable.
 */
sealed interface AdminAccessState {
    data object Checking : AdminAccessState
    data class Verified(val uid: String, val roleLabel: String = "admin") : AdminAccessState
    data class NotAdmin(val uid: String, val detail: String = "") : AdminAccessState
    data class DetachedOffline(val reason: String) : AdminAccessState
    data class PermissionDenied(val uid: String, val message: String) : AdminAccessState
    data class Error(val uid: String, val code: String, val message: String) : AdminAccessState

    val isVerified: Boolean get() = this is Verified
}

object AccessControlPolicy {

    const val AUTHORIZED_ADMIN_EMAIL = "kavyabhandaritech@gmail.com"

    fun isAuthorizedAdminEmail(email: String?, emailVerified: Boolean): Boolean =
        emailVerified && email?.trim()?.equals(AUTHORIZED_ADMIN_EMAIL, ignoreCase = true) == true

    fun parseCapabilitiesCsv(csv: String): Set<UserCapability> =
        csv.split(",")
            .mapNotNull { UserCapability.fromRaw(it) }
            .toSet()

    fun encodeCapabilitiesCsv(capabilities: Collection<UserCapability>): String =
        capabilities.distinct().sortedBy { it.ordinal }.joinToString(",") { it.name }

    /**
     * Strips privileged capabilities from any client-originated selection or onboarding flow.
     */
    fun sanitizeSelfSelectedCapabilities(requested: Collection<UserCapability>): Set<UserCapability> {
        val safe = requested.filterNot { it.isPrivileged }.toSet()
        return safe.ifEmpty { setOf(UserCapability.TENANT_SEEKER) }
    }

    /**
     * Ensures no client profile mutation can escalate legacy [UserRole] to [UserRole.ADMIN].
     */
    fun sanitizeSelfSelectedRole(role: UserRole): UserRole =
        if (role == UserRole.ADMIN) UserRole.TENANT else role

    /**
     * Splits self-selected capabilities into immediately active consumer capabilities
     * and professional capabilities that await administrator approval for full badges/verification.
     */
    fun partitionOnboardingSelection(
        requested: Collection<UserCapability>
    ): Pair<Set<UserCapability>, Set<UserCapability>> {
        val safe = sanitizeSelfSelectedCapabilities(requested)
        val pending = safe.filter { it.requiresApproval }.toSet()
        val active = safe.filterNot { it.requiresApproval }.toSet()
        return active to pending
    }

    /**
     * Maps a set of selected onboarding capabilities to the legacy primary [UserRole]
     * for backward compatibility with existing Firestore rules and older screens.
     */
    fun primaryLegacyRoleFor(capabilities: Set<UserCapability>, existingRole: UserRole = UserRole.TENANT): UserRole {
        val safe = sanitizeSelfSelectedCapabilities(capabilities)
        return when {
            existingRole == UserRole.AGENCY && UserCapability.BROKER_AGENCY in safe -> UserRole.AGENCY
            UserCapability.BROKER_AGENCY in safe -> UserRole.BROKER
            UserCapability.PG_HOSTEL_OPERATOR in safe -> UserRole.PG_HOSTEL_OPERATOR
            UserCapability.PROPERTY_OWNER in safe -> UserRole.OWNER
            UserCapability.FLATMATE_SEEKER in safe || UserCapability.FLATMATE_POSTER in safe ->
                if (UserCapability.TENANT_SEEKER in safe) UserRole.TENANT else UserRole.FLATMATE_SEEKER
            else -> UserRole.TENANT
        }
    }

    /**
     * Computes effective active capabilities for a user.
     * Note: [UserCapability.ADMINISTRATOR] and [UserCapability.SUPER_ADMIN] are granted ONLY
     * when backed by server verification flags, never from local/profile CSV or legacy role.
     */
    fun effectiveApprovedCapabilities(
        user: UserProfileEntity?,
        isVerifiedAdmin: Boolean,
        isSuperAdmin: Boolean = false
    ): Set<UserCapability> {
        if (user == null) return emptySet()
        val parsed = parseCapabilitiesCsv(user.approvedCapabilitiesCsv)
            .filterNot { it.isPrivileged }
            .toSet()
        val base = if (parsed.isNotEmpty()) {
            parsed
        } else {
            UserCapability.legacyDefaultFor(user.role)
        }
        val status = CapabilityApprovalStatus.fromRaw(user.capabilityStatus)
        val activeBase = if (status == CapabilityApprovalStatus.SUSPENDED || status == CapabilityApprovalStatus.REVOKED) {
            emptySet()
        } else {
            base
        }
        return buildSet {
            addAll(activeBase)
            if (isVerifiedAdmin) add(UserCapability.ADMINISTRATOR)
            if (isSuperAdmin) add(UserCapability.SUPER_ADMIN)
        }
    }

    /**
     * Returns capabilities currently pending approval (never includes privileged admin roles).
     */
    fun pendingCapabilities(user: UserProfileEntity?): Set<UserCapability> {
        if (user == null) return emptySet()
        return parseCapabilitiesCsv(user.pendingCapabilitiesCsv)
            .filterNot { it.isPrivileged }
            .toSet()
    }

    /**
     * Computes every workspace mode this user is legally permitted to open and switch between.
     */
    fun allowedWorkspaces(
        user: UserProfileEntity?,
        isVerifiedAdmin: Boolean
    ): List<WorkspaceMode> {
        if (user == null) return emptyList()
        val caps = effectiveApprovedCapabilities(user, isVerifiedAdmin)
        val pending = pendingCapabilities(user)
        return buildList {
            if (isVerifiedAdmin) add(WorkspaceMode.ADMIN)
            if (UserCapability.AGENCY_LEGACY_CHECK(user, caps)) {
                add(WorkspaceMode.AGENCY)
            }
            if (UserCapability.BROKER_AGENCY in caps) {
                add(WorkspaceMode.BROKER)
            }
            if (UserCapability.PG_HOSTEL_OPERATOR in caps) {
                add(WorkspaceMode.PG_OPERATOR)
            }
            if (UserCapability.PROPERTY_OWNER in caps) {
                add(WorkspaceMode.OWNER)
            }
            if (UserCapability.FLATMATE_POSTER in caps) {
                add(WorkspaceMode.FLATMATE_POSTER)
            }
            if (UserCapability.FLATMATE_SEEKER in caps) {
                add(WorkspaceMode.FLATMATE_SEEKER)
            }
            if (UserCapability.TENANT_SEEKER in caps || isEmpty()) {
                if (WorkspaceMode.TENANT !in this) add(WorkspaceMode.TENANT)
            }
            // Allow users with pending Broker/PG onboarding requests to keep Tenant access
            // while never silently activating unapproved professional agency/admin privileges.
            if (pending.isNotEmpty() && WorkspaceMode.TENANT !in this) {
                add(WorkspaceMode.TENANT)
            }
        }.distinct()
    }

    private fun UserCapability.Companion.AGENCY_LEGACY_CHECK(
        user: UserProfileEntity,
        caps: Set<UserCapability>
    ): Boolean = UserCapability.BROKER_AGENCY in caps &&
        (user.role == UserRole.AGENCY || user.agencyId.isNotBlank())

    /**
     * Resolves the active workspace, ensuring unauthorized modes always fall back safely.
     */
    fun resolveWorkspace(
        user: UserProfileEntity?,
        isVerifiedAdmin: Boolean,
        requestedWorkspaceRaw: String? = null
    ): WorkspaceMode {
        val allowed = allowedWorkspaces(user, isVerifiedAdmin)
        if (allowed.isEmpty()) return WorkspaceMode.TENANT

        val requested = WorkspaceMode.fromRaw(requestedWorkspaceRaw)
            ?: WorkspaceMode.fromRaw(user?.activeWorkspace)
        if (requested != null && requested in allowed) {
            return requested
        }
        // Always prioritize verified Admin Operations when no explicit consumer workspace was chosen
        if (isVerifiedAdmin && requested == WorkspaceMode.ADMIN) {
            return WorkspaceMode.ADMIN
        }
        return when {
            user?.role == UserRole.AGENCY && WorkspaceMode.AGENCY in allowed -> WorkspaceMode.AGENCY
            user?.role == UserRole.BROKER && WorkspaceMode.BROKER in allowed -> WorkspaceMode.BROKER
            user?.role == UserRole.PG_HOSTEL_OPERATOR && WorkspaceMode.PG_OPERATOR in allowed -> WorkspaceMode.PG_OPERATOR
            user?.role == UserRole.OWNER && WorkspaceMode.OWNER in allowed -> WorkspaceMode.OWNER
            user?.role == UserRole.FLATMATE_SEEKER && WorkspaceMode.FLATMATE_SEEKER in allowed -> WorkspaceMode.FLATMATE_SEEKER
            WorkspaceMode.TENANT in allowed -> WorkspaceMode.TENANT
            else -> allowed.first()
        }
    }

    fun canAccessAdminDashboard(isVerifiedAdmin: Boolean): Boolean = isVerifiedAdmin

    fun canManageWhatsAppImports(isVerifiedAdmin: Boolean): Boolean = isVerifiedAdmin

    fun canModerateUsersOrListings(isVerifiedAdmin: Boolean): Boolean = isVerifiedAdmin

    /**
     * Infrastructure & developer controls (Firebase config, API keys, DB selectors, rules,
     * test fixtures, debug console) are STRICTLY hidden from all ordinary users and normal
     * marketplace administrators. Only a server-verified Super Admin / Developer may access them.
     */
    fun canAccessDeveloperConfig(isSuperAdmin: Boolean): Boolean = isSuperAdmin

    fun canCreatePropertyListing(user: UserProfileEntity?, isVerifiedAdmin: Boolean): Boolean {
        if (user == null) return false
        if (isVerifiedAdmin) return true
        val caps = effectiveApprovedCapabilities(user, isVerifiedAdmin = false)
        return UserCapability.PROPERTY_OWNER in caps ||
            UserCapability.PG_HOSTEL_OPERATOR in caps ||
            UserCapability.BROKER_AGENCY in caps
    }

    fun canEditProperty(
        user: UserProfileEntity?,
        property: PropertyEntity,
        isVerifiedAdmin: Boolean
    ): Boolean {
        if (user == null) return false
        if (isVerifiedAdmin) return true
        if (property.ownerUserId.isNotBlank() && property.ownerUserId == user.id) return true
        // Agency manager may manage properties explicitly tagged with their own agencyId
        if (user.role == UserRole.AGENCY &&
            user.agencyId.isNotBlank() &&
            property.agencyId == user.agencyId
        ) {
            return true
        }
        return false
    }

    fun canManageFlatmateListing(
        user: UserProfileEntity?,
        listing: FlatmateListingEntity,
        isVerifiedAdmin: Boolean
    ): Boolean {
        if (user == null) return false
        if (isVerifiedAdmin) return true
        return listing.posterUserId.isNotBlank() && listing.posterUserId == user.id
    }

    fun canManageAgency(
        user: UserProfileEntity?,
        agency: AgencyEntity,
        isVerifiedAdmin: Boolean
    ): Boolean {
        if (user == null) return false
        if (isVerifiedAdmin) return true
        return agency.ownerUserId == user.id ||
            (user.role == UserRole.AGENCY && user.agencyId.isNotBlank() && user.agencyId == agency.id)
    }

    fun canAccessLeaseVault(user: UserProfileEntity?, isVerifiedAdmin: Boolean): Boolean {
        if (user == null) return false
        if (isVerifiedAdmin) return true
        val caps = effectiveApprovedCapabilities(user, isVerifiedAdmin = false)
        return UserCapability.PROPERTY_OWNER in caps ||
            UserCapability.PG_HOSTEL_OPERATOR in caps ||
            UserCapability.BROKER_AGENCY in caps
    }

    fun canUpdateEnquiryCrm(
        user: UserProfileEntity?,
        enquiry: EnquiryEntity,
        isVerifiedAdmin: Boolean
    ): Boolean {
        if (user == null) return false
        if (isVerifiedAdmin) return true
        if (enquiry.brokerUserId == user.id || enquiry.tenantUserId == user.id) return true
        if (user.role == UserRole.AGENCY &&
            user.agencyId.isNotBlank() &&
            enquiry.agencyId == user.agencyId
        ) {
            return true
        }
        return false
    }

    fun canAssignAgencyEnquiry(
        user: UserProfileEntity?,
        enquiry: EnquiryEntity,
        agency: AgencyEntity?,
        isVerifiedAdmin: Boolean
    ): Boolean {
        if (user == null) return false
        if (isVerifiedAdmin) return true
        if (agency == null) return false
        return canManageAgency(user, agency, isVerifiedAdmin = false) &&
            enquiry.agencyId.isNotBlank() &&
            enquiry.agencyId == agency.id
    }
}
