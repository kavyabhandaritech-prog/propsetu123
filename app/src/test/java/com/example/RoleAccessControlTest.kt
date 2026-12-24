package com.example

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.VyaparDatabase
import com.example.data.model.AccessControlPolicy
import com.example.data.model.AdminAccessState
import com.example.data.model.AgencyEntity
import com.example.data.model.CapabilityApprovalStatus
import com.example.data.model.EnquiryEntity
import com.example.data.model.FlatmateListingEntity
import com.example.data.model.FurnishingStatus
import com.example.data.model.PropertyCategory
import com.example.data.model.PropertyEntity
import com.example.data.model.UserCapability
import com.example.data.model.UserProfileEntity
import com.example.data.model.UserRole
import com.example.data.model.WorkspaceMode
import com.example.data.remote.FirestoreUserProfile
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoleAccessControlTest {

    private fun sampleProperty(id: String, ownerUid: String, agencyId: String = "") = PropertyEntity(
        id = id,
        ownerUserId = ownerUid,
        agencyId = agencyId,
        title = "2 BHK in Indiranagar",
        category = PropertyCategory.RESIDENTIAL_FLAT,
        description = "Spacious sunlit flat near metro.",
        state = "Karnataka",
        city = "Bengaluru",
        locality = "Indiranagar",
        address = "12th Main Road",
        pinCode = "560038",
        latitude = 12.9716,
        longitude = 77.6412,
        carpetAreaSqFt = 980,
        builtUpAreaSqFt = 1150,
        monthlyRentInr = 42000L,
        securityDepositInr = 150000L,
        maintenanceInr = 3500L,
        floorLabel = "3rd Floor",
        furnishingStatus = FurnishingStatus.SEMI_FURNISHED,
        parkingSpaces = 1,
        possessionDate = "Immediate",
        brokerageTerms = "Zero Brokerage",
        amenitiesCsv = "Lift,Parking,Security",
        photoRefsCsv = "drawable:img_res_indiranagar",
        brokerName = "Owner",
        brokerPhoneMasked = "+91 98****4321"
    )

    private fun sampleFlatmate(id: String, posterUid: String) = FlatmateListingEntity(
        id = id,
        posterUserId = posterUid,
        posterName = "Aarav",
        title = "Private room in 3 BHK HSR",
        city = "Bengaluru",
        state = "Karnataka",
        locality = "HSR Layout",
        rentPerPersonInr = 18000L,
        depositPerPersonInr = 40000L
    )

    private fun sampleAgency(id: String, ownerUid: String) = AgencyEntity(
        id = id,
        name = "MetroNest Realty",
        ownerUserId = ownerUid,
        city = "Bengaluru",
        state = "Karnataka",
        reraRegistration = "PRM/KA/RERA/1251/446",
        description = "Residential leasing specialists.",
        contactPhone = "9876500000",
        contactEmail = "desk@metronest.example",
        specialtiesCsv = "Residential,PG",
        teamSize = 6
    )

    private fun sampleEnquiry(id: String, tenantUid: String, brokerUid: String, agencyId: String) = EnquiryEntity(
        id = id,
        propertyId = "prop-1",
        propertyTitle = "2 BHK Indiranagar",
        propertyCity = "Bengaluru",
        tenantUserId = tenantUid,
        tenantName = "Riya",
        businessName = "",
        tenantPhone = "9876511111",
        brokerUserId = brokerUid,
        assignedBrokerName = "Karthik",
        agencyId = agencyId,
        message = "Interested in a visit this weekend."
    )

    @Test
    fun verifiedAdmin_getsAdminWorkspaceEvenWhenLegacyRoleIsTenant() {
        val adminUid = "gkow9EfO5cOR4uv9zSvJXY05CYk1"
        val user = UserProfileEntity(
            id = adminUid,
            fullName = "Kavya Bhandari",
            email = "kavyabhandaritech@gmail.com",
            phone = "",
            role = UserRole.TENANT,
            approvedCapabilitiesCsv = "TENANT_SEEKER"
        )

        val allowed = AccessControlPolicy.allowedWorkspaces(user, isVerifiedAdmin = true)
        assertTrue(WorkspaceMode.ADMIN in allowed)
        assertTrue(AccessControlPolicy.canAccessAdminDashboard(isVerifiedAdmin = true))
        assertTrue(AccessControlPolicy.canManageWhatsAppImports(isVerifiedAdmin = true))
        assertTrue(AccessControlPolicy.canModerateUsersOrListings(isVerifiedAdmin = true))
        assertEquals(
            WorkspaceMode.ADMIN,
            AccessControlPolicy.resolveWorkspace(user, isVerifiedAdmin = true, requestedWorkspaceRaw = "ADMIN")
        )
    }

    @Test
    fun tenant_cannotAccessAdminOrWhatsAppImportsOrModeration() {
        val tenant = UserProfileEntity(
            id = "tenant-1",
            fullName = "Neha",
            email = "neha@example.com",
            phone = "9876543210",
            role = UserRole.TENANT
        )

        val allowed = AccessControlPolicy.allowedWorkspaces(tenant, isVerifiedAdmin = false)
        assertFalse(WorkspaceMode.ADMIN in allowed)
        assertFalse(WorkspaceMode.AGENCY in allowed)
        assertFalse(WorkspaceMode.OWNER in allowed)
        assertFalse(AccessControlPolicy.canAccessAdminDashboard(false))
        assertFalse(AccessControlPolicy.canManageWhatsAppImports(false))
        assertFalse(AccessControlPolicy.canModerateUsersOrListings(false))
        assertFalse(AccessControlPolicy.canCreatePropertyListing(tenant, isVerifiedAdmin = false))
    }

    @Test
    fun propertyOwner_editsOwnListing_cannotEditAnotherOwnersListing() {
        val ownerA = UserProfileEntity(
            id = "owner-a",
            fullName = "Rajesh",
            email = "rajesh@example.com",
            phone = "",
            role = UserRole.OWNER
        )
        val ownProp = sampleProperty("prop-a", ownerUid = "owner-a")
        val otherProp = sampleProperty("prop-b", ownerUid = "owner-b")

        assertTrue(AccessControlPolicy.canCreatePropertyListing(ownerA, isVerifiedAdmin = false))
        assertTrue(AccessControlPolicy.canEditProperty(ownerA, ownProp, isVerifiedAdmin = false))
        assertFalse(AccessControlPolicy.canEditProperty(ownerA, otherProp, isVerifiedAdmin = false))
        assertFalse(WorkspaceMode.AGENCY in AccessControlPolicy.allowedWorkspaces(ownerA, isVerifiedAdmin = false))
        assertFalse(WorkspaceMode.ADMIN in AccessControlPolicy.allowedWorkspaces(ownerA, isVerifiedAdmin = false))
    }

    @Test
    fun flatmatePoster_managesOwnPostOnly() {
        val poster = UserProfileEntity(
            id = "poster-1",
            fullName = "Aarav",
            email = "aarav@example.com",
            phone = "",
            role = UserRole.FLATMATE_SEEKER,
            approvedCapabilitiesCsv = "FLATMATE_POSTER,FLATMATE_SEEKER"
        )
        assertTrue(AccessControlPolicy.canManageFlatmateListing(poster, sampleFlatmate("fm-1", "poster-1"), false))
        assertFalse(AccessControlPolicy.canManageFlatmateListing(poster, sampleFlatmate("fm-2", "poster-2"), false))
    }

    @Test
    fun flatmateSeeker_getsFlatmateSeekerWorkspace_cannotEditOtherListings() {
        val seeker = UserProfileEntity(
            id = "seeker-1",
            fullName = "Priya",
            email = "priya@example.com",
            phone = "",
            role = UserRole.FLATMATE_SEEKER,
            approvedCapabilitiesCsv = "FLATMATE_SEEKER"
        )
        val allowed = AccessControlPolicy.allowedWorkspaces(seeker, isVerifiedAdmin = false)
        assertTrue(WorkspaceMode.FLATMATE_SEEKER in allowed)
        assertFalse(WorkspaceMode.OWNER in allowed)
        assertFalse(AccessControlPolicy.canEditProperty(seeker, sampleProperty("prop-1", "owner-x"), false))
        assertFalse(AccessControlPolicy.canManageFlatmateListing(seeker, sampleFlatmate("fm-1", "poster-x"), false))
    }

    @Test
    fun pgOperatorOnboarding_marksCapabilityPendingVerification() {
        val (active, pending) = AccessControlPolicy.partitionOnboardingSelection(
            listOf(UserCapability.TENANT_SEEKER, UserCapability.PG_HOSTEL_OPERATOR)
        )
        assertTrue(UserCapability.TENANT_SEEKER in active)
        assertTrue(UserCapability.PG_HOSTEL_OPERATOR in pending)
        assertFalse(UserCapability.PG_HOSTEL_OPERATOR in active)

        val approvedPgOperator = UserProfileEntity(
            id = "pg-1",
            fullName = "Meera Stay",
            email = "meera@example.com",
            phone = "",
            role = UserRole.PG_HOSTEL_OPERATOR,
            approvedCapabilitiesCsv = "PG_HOSTEL_OPERATOR"
        )
        assertTrue(WorkspaceMode.PG_OPERATOR in AccessControlPolicy.allowedWorkspaces(approvedPgOperator, false))
        assertTrue(AccessControlPolicy.canCreatePropertyListing(approvedPgOperator, false))
    }

    @Test
    fun brokerAndAgency_strictlyScopedToOwnAgency() {
        val agencyManagerA = UserProfileEntity(
            id = "mgr-a",
            fullName = "Vikram",
            email = "vikram@agencya.example",
            phone = "",
            role = UserRole.AGENCY,
            agencyId = "agency-a",
            approvedCapabilitiesCsv = "BROKER_AGENCY"
        )
        val agencyA = sampleAgency("agency-a", "mgr-a")
        val agencyB = sampleAgency("agency-b", "mgr-b")
        val leadA = sampleEnquiry("lead-a", "tenant-1", "broker-1", agencyId = "agency-a")
        val leadB = sampleEnquiry("lead-b", "tenant-2", "broker-2", agencyId = "agency-b")

        assertTrue(AccessControlPolicy.canManageAgency(agencyManagerA, agencyA, isVerifiedAdmin = false))
        assertFalse(AccessControlPolicy.canManageAgency(agencyManagerA, agencyB, isVerifiedAdmin = false))
        assertTrue(AccessControlPolicy.canAssignAgencyEnquiry(agencyManagerA, leadA, agencyA, isVerifiedAdmin = false))
        assertFalse(AccessControlPolicy.canAssignAgencyEnquiry(agencyManagerA, leadB, agencyA, isVerifiedAdmin = false))
        assertFalse(AccessControlPolicy.canAssignAgencyEnquiry(agencyManagerA, leadB, agencyB, isVerifiedAdmin = false))
        assertTrue(AccessControlPolicy.canEditProperty(agencyManagerA, sampleProperty("p-a", "broker-1", "agency-a"), false))
        assertFalse(AccessControlPolicy.canEditProperty(agencyManagerA, sampleProperty("p-b", "broker-2", "agency-b"), false))
    }

    @Test
    fun ordinaryUsersAndNormalAdmin_cannotAccessDeveloperConfig() {
        assertFalse(AccessControlPolicy.canAccessDeveloperConfig(isSuperAdmin = false))
        // Normal marketplace admin still has isSuperAdmin = false
        assertTrue(AccessControlPolicy.canAccessAdminDashboard(isVerifiedAdmin = true))
        assertFalse(AccessControlPolicy.canAccessDeveloperConfig(isSuperAdmin = false))
        // Only server-verified super admin gets developer config access
        assertTrue(AccessControlPolicy.canAccessDeveloperConfig(isSuperAdmin = true))
    }

    @Test
    fun multiCapabilityUser_switchesBetweenAllApprovedWorkspacesWithoutRelogin() {
        val user = UserProfileEntity(
            id = "multi-1",
            fullName = "Ananya",
            email = "ananya@example.com",
            phone = "",
            role = UserRole.OWNER,
            approvedCapabilitiesCsv = "TENANT_SEEKER,PROPERTY_OWNER,FLATMATE_POSTER"
        )
        val allowed = AccessControlPolicy.allowedWorkspaces(user, isVerifiedAdmin = false)
        assertTrue(WorkspaceMode.TENANT in allowed)
        assertTrue(WorkspaceMode.OWNER in allowed)
        assertTrue(WorkspaceMode.FLATMATE_POSTER in allowed)
        assertFalse(WorkspaceMode.ADMIN in allowed)

        assertEquals(WorkspaceMode.TENANT, AccessControlPolicy.resolveWorkspace(user, false, "TENANT"))
        assertEquals(WorkspaceMode.OWNER, AccessControlPolicy.resolveWorkspace(user, false, "OWNER"))
        assertEquals(WorkspaceMode.FLATMATE_POSTER, AccessControlPolicy.resolveWorkspace(user, false, "FLATMATE_POSTER"))
        assertFalse(AccessControlPolicy.resolveWorkspace(user, false, "ADMIN") == WorkspaceMode.ADMIN)
    }

    @Test
    fun selfGrantingPrivilegedRoles_isStrippedEverywhere() {
        assertFalse(UserCapability.ADMINISTRATOR in UserCapability.selfSelectable)
        assertFalse(UserCapability.SUPER_ADMIN in UserCapability.selfSelectable)
        assertEquals(6, UserCapability.selfSelectable.size)

        val sanitized = AccessControlPolicy.sanitizeSelfSelectedCapabilities(
            listOf(UserCapability.ADMINISTRATOR, UserCapability.SUPER_ADMIN)
        )
        assertEquals(setOf(UserCapability.TENANT_SEEKER), sanitized)
        assertEquals(UserRole.TENANT, AccessControlPolicy.sanitizeSelfSelectedRole(UserRole.ADMIN))

        val spoofedUser = UserProfileEntity(
            id = "attacker-1",
            fullName = "Spoofer",
            email = "spoofer@example.com",
            phone = "",
            role = UserRole.ADMIN,
            approvedCapabilitiesCsv = "ADMINISTRATOR,SUPER_ADMIN,TENANT_SEEKER",
            pendingCapabilitiesCsv = "ADMINISTRATOR,SUPER_ADMIN",
            activeWorkspace = "ADMIN"
        )
        val effective = AccessControlPolicy.effectiveApprovedCapabilities(spoofedUser, isVerifiedAdmin = false, isSuperAdmin = false)
        assertFalse(UserCapability.ADMINISTRATOR in effective)
        assertFalse(UserCapability.SUPER_ADMIN in effective)
        assertTrue(AccessControlPolicy.pendingCapabilities(spoofedUser).isEmpty())
        assertEquals(WorkspaceMode.TENANT, AccessControlPolicy.resolveWorkspace(spoofedUser, false, "ADMIN"))

        // Firestore read model must also strip privileged roles if injected remotely on a user profile
        val remote = FirestoreUserProfile(
            userId = "attacker-2",
            fullName = "Remote Spoof",
            role = "ADMIN",
            approvedCapabilities = listOf("ADMINISTRATOR", "SUPER_ADMIN", "PROPERTY_OWNER"),
            pendingCapabilities = listOf("SUPER_ADMIN"),
            activeWorkspace = "ADMIN",
            capabilityStatus = "ACTIVE"
        )
        val local = remote.toLocalEntity()
        assertEquals(UserRole.TENANT, local.role)
        assertFalse(local.approvedCapabilitiesCsv.contains("ADMINISTRATOR"))
        assertFalse(local.approvedCapabilitiesCsv.contains("SUPER_ADMIN"))
        assertTrue(local.approvedCapabilitiesCsv.contains("PROPERTY_OWNER"))
        assertTrue(local.pendingCapabilitiesCsv.isEmpty())
        assertEquals("", local.activeWorkspace)
    }

    @Test
    fun suspendedOrRevokedCapabilityStatus_blocksProfessionalActions() {
        val suspended = UserProfileEntity(
            id = "broker-s",
            fullName = "Suspended Broker",
            email = "s@example.com",
            phone = "",
            role = UserRole.BROKER,
            approvedCapabilitiesCsv = "BROKER_AGENCY",
            capabilityStatus = CapabilityApprovalStatus.SUSPENDED.name
        )
        assertFalse(AccessControlPolicy.canCreatePropertyListing(suspended, false))
        assertFalse(AccessControlPolicy.canAccessLeaseVault(suspended, false))
    }

    @Test
    fun adminAccessState_explicitlyReportsDetachedOfflineAndPermissionDenied() {
        assertFalse(AdminAccessState.DetachedOffline("Local test fixture mode").isVerified)
        assertFalse(AdminAccessState.PermissionDenied("uid-1", "PERMISSION_DENIED").isVerified)
        assertFalse(AdminAccessState.Error("uid-1", "UNAVAILABLE", "Network offline").isVerified)
        assertFalse(AdminAccessState.NotAdmin("uid-2").isVerified)
        assertEquals("Missing doc", AdminAccessState.NotAdmin("uid-2", "Missing doc").detail)
        assertFalse(AdminAccessState.Checking.isVerified)
        assertTrue(AdminAccessState.Verified("gkow9EfO5cOR4uv9zSvJXY05CYk1").isVerified)
    }

    @Test
    fun dataEnvironment_defaultsToLiveFirebaseAndLabelsOfflinePreviewClearly() {
        assertEquals(
            com.example.config.AppDataEnvironment.LIVE_FIREBASE,
            com.example.config.AppDataEnvironment.fromStored(null)
        )
        assertEquals(
            com.example.config.AppDataEnvironment.LIVE_FIREBASE,
            com.example.config.AppDataEnvironment.fromStored("")
        )
        assertEquals(
            com.example.config.AppDataEnvironment.LIVE_FIREBASE,
            com.example.config.AppDataEnvironment.fromStored("UNKNOWN_VALUE")
        )
        assertEquals(
            "Offline preview",
            com.example.config.AppDataEnvironment.LOCAL_TEST_FIXTURES.badge
        )

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        assertEquals(
            null,
            com.example.config.BuildEnvironmentBridge.createFirestoreForEnvironment(
                context = context,
                environment = com.example.config.AppDataEnvironment.LIVE_FIREBASE,
                liveDatabaseId = ""
            )
        )
        assertEquals(
            null,
            com.example.config.BuildEnvironmentBridge.createFirestoreForEnvironment(
                context = context,
                environment = com.example.config.AppDataEnvironment.FIRESTORE_EMULATOR,
                liveDatabaseId = "   "
            )
        )
    }

    @Test
    fun sessionPreferences_clearsSavedOfflineOrDemoSessionOnce() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs = com.example.data.local.SessionPreferences(context)
        prefs.resetLiveFirebaseMigrationFlagForTest()
        prefs.setDebugEnvironmentMode("LOCAL_TEST_FIXTURES")
        prefs.setActiveUserId("tenant_1")

        val clearedFirst = prefs.clearSavedOfflineOrDemoSessionOnce()
        assertTrue(clearedFirst)
        assertEquals("LIVE_FIREBASE", prefs.debugEnvironmentMode.first())
        assertEquals("", prefs.activeUserId.first())

        // Subsequent manual opt-in to offline preview must be preserved.
        prefs.setDebugEnvironmentMode("LOCAL_TEST_FIXTURES")
        val clearedSecond = prefs.clearSavedOfflineOrDemoSessionOnce()
        assertFalse(clearedSecond)
        assertEquals("LOCAL_TEST_FIXTURES", prefs.debugEnvironmentMode.first())
    }

    @Test
    fun marketplaceViewModel_signedInInit_initializesAdminStateWithoutNpe() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, VyaparDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val vm = com.example.ui.state.MarketplaceViewModel(
                repository = com.example.data.repository.MarketplaceRepository(db.dao()),
                sessionPrefs = com.example.data.local.SessionPreferences(context),
                firestoreSync = null,
                authUid = "signed-in-test-uid",
                authEmail = "test@example.com",
                dataEnvironment = com.example.config.AppDataEnvironment.LOCAL_TEST_FIXTURES
            )
            assertTrue(vm.adminAccessState.value is AdminAccessState.DetachedOffline)
            assertFalse(vm.isVerifiedAdmin.value)
        } finally {
            db.close()
        }
    }

    @Test
    fun roomMigration6To7_preservesExistingUsersWithSafeDefaults() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dbName = "rbac_migration_test.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(6) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `user_profiles` (
                                `id` TEXT NOT NULL,
                                `fullName` TEXT NOT NULL,
                                `email` TEXT NOT NULL,
                                `phone` TEXT NOT NULL,
                                `role` TEXT NOT NULL,
                                `companyOrAgencyName` TEXT NOT NULL,
                                `agencyId` TEXT NOT NULL,
                                `city` TEXT NOT NULL,
                                `state` TEXT NOT NULL,
                                `reraNumber` TEXT NOT NULL,
                                `bio` TEXT NOT NULL,
                                `specialtiesCsv` TEXT NOT NULL,
                                `verificationStatus` TEXT NOT NULL,
                                `subscriptionTier` TEXT NOT NULL,
                                `isActive` INTEGER NOT NULL,
                                `createdAt` INTEGER NOT NULL,
                                PRIMARY KEY(`id`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO `user_profiles`
                            (`id`,`fullName`,`email`,`phone`,`role`,`companyOrAgencyName`,`agencyId`,`city`,`state`,`reraNumber`,`bio`,`specialtiesCsv`,`verificationStatus`,`subscriptionTier`,`isActive`,`createdAt`)
                            VALUES ('legacy-1','Kavya','kavyabhandaritech@gmail.com','','TENANT','','','Bengaluru','Karnataka','','','','PENDING','Free',1,1000)
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )

        val db = helper.writableDatabase
        VyaparDatabase.MIGRATION_6_7.migrate(db)

        val cursor = db.query(
            "SELECT id, fullName, approvedCapabilitiesCsv, pendingCapabilitiesCsv, activeWorkspace, capabilityStatus FROM user_profiles WHERE id = 'legacy-1'"
        )
        assertTrue(cursor.moveToFirst())
        assertEquals("legacy-1", cursor.getString(0))
        assertEquals("Kavya", cursor.getString(1))
        assertEquals("", cursor.getString(2))
        assertEquals("", cursor.getString(3))
        assertEquals("", cursor.getString(4))
        assertEquals("ACTIVE", cursor.getString(5))
        cursor.close()
        helper.close()
        context.deleteDatabase(dbName)
    }
}
