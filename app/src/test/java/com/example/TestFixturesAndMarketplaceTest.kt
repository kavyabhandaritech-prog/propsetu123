package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.config.AppDataEnvironment
import com.example.config.BuildEnvironmentBridge
import com.example.data.local.SessionPreferences
import com.example.data.local.VyaparDatabase
import com.example.data.model.BhkType
import com.example.data.model.CandidateReviewStatus
import com.example.data.model.FlatmateListingEntity
import com.example.data.model.FurnishingStatus
import com.example.data.model.HistoricalDataStatus
import com.example.data.model.OccupancyType
import com.example.data.model.PropertyCategory
import com.example.data.model.PropertySort
import com.example.data.model.RoomSharingType
import com.example.data.model.WhatsAppCandidateClass
import com.example.data.model.WhatsAppCandidateCsvEngine
import com.example.data.repository.MarketplaceRepository
import com.example.debug.DebugTestFixtures
import com.example.ui.state.MarketplaceVertical
import com.example.ui.state.MarketplaceViewModel
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TestFixturesAndMarketplaceTest {

    private fun pumpMainUntil(timeoutMs: Long = 5_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!predicate() && System.currentTimeMillis() < deadline) {
            ShadowLooper.idleMainLooper(50L, TimeUnit.MILLISECONDS)
            Thread.sleep(10)
        }
        ShadowLooper.idleMainLooper()
    }

    private fun locateAuditedCsv(): File {
        val candidates = listOf(
            File("public/assets/aistudio/residential_whatsapp_review_candidates_sep-dec_2026__1__66251fed.csv"),
            File("../public/assets/aistudio/residential_whatsapp_review_candidates_sep-dec_2026__1__66251fed.csv")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Audited WhatsApp CSV not found in workspace")
    }

    @Test
    fun `debug test fixtures contain 40 synthetic records with strict TEST DATA markers and no false claims`() {
        val residential = DebugTestFixtures.buildResidentialProperties()
        val pgHostel = DebugTestFixtures.buildPgAndHostelProperties()
        val properties = DebugTestFixtures.allPropertyFixtures()
        val flatmates = DebugTestFixtures.allFlatmateFixtures()

        assertEquals(22, residential.size)
        assertEquals(8, pgHostel.size)
        assertEquals(30, properties.size)
        assertEquals(10, flatmates.size)
        assertEquals(40, properties.size + flatmates.size)

        properties.forEach { p ->
            assertTrue("Expected test_ prefix on ${p.id}", p.id.startsWith("test_"))
            assertTrue("Expected [TEST DATA] in title: ${p.title}", p.title.contains(DebugTestFixtures.TEST_DATA_MARKER))
            assertTrue("Expected [TEST DATA] in description", p.description.contains(DebugTestFixtures.TEST_DATA_MARKER))
            assertEquals("+91 90000 •••••", p.brokerPhoneMasked)
            assertFalse("Synthetic fixture must not claim verified broker", p.isVerifiedBroker)
            assertFalse(p.historicalStatus == HistoricalDataStatus.HISTORICAL)
        }

        flatmates.forEach { fm ->
            assertTrue("Expected test_ prefix on ${fm.id}", fm.id.startsWith("test_"))
            assertTrue("Expected [TEST DATA] in title: ${fm.title}", fm.title.contains(DebugTestFixtures.TEST_DATA_MARKER))
            assertEquals("+91 90000 •••••", fm.contactMasked)
            assertFalse("Synthetic fixture must not claim verified poster", fm.isVerifiedPoster)
            assertTrue(fm.hideContactUntilConnected)
        }

        // Cover diversity across BHKs, furnishing, categories, and cities
        assertTrue(properties.any { it.bhkType == BhkType.BHK_1 })
        assertTrue(properties.any { it.bhkType == BhkType.BHK_2 })
        assertTrue(properties.any { it.bhkType == BhkType.BHK_3 })
        assertTrue(properties.any { it.category == PropertyCategory.INDEPENDENT_HOUSE })
        assertTrue(properties.any { it.category == PropertyCategory.PG_COLIVING })
        assertTrue(properties.any { it.category == PropertyCategory.HOSTEL })
        assertTrue(properties.any { it.furnishingStatus == FurnishingStatus.FULLY_FURNISHED })
        assertTrue(properties.any { it.furnishingStatus == FurnishingStatus.SEMI_FURNISHED })
        assertTrue(properties.any { it.furnishingStatus == FurnishingStatus.UNFURNISHED })
        assertTrue(properties.map { it.city }.toSet().size >= 5)
    }

    @Test
    fun `environment isolation detaches firestore in local test mode and uses demo project in emulator mode`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(BuildEnvironmentBridge.isDebugFixtureBuild)

        // 1. LOCAL_TEST_FIXTURES returns null FirebaseFirestore (zero cloud connections)
        val localFs = BuildEnvironmentBridge.createFirestoreForEnvironment(
            context = context,
            environment = AppDataEnvironment.LOCAL_TEST_FIXTURES,
            liveDatabaseId = "ai-studio-android-propsetu-43dfcb64-c823-48ae-95e1-22f1ecea34ce"
        )
        assertNull(localFs)

        // 2. FIRESTORE_EMULATOR uses separate demo FirebaseApp with demo-propsetu-local
        val emuFs = BuildEnvironmentBridge.createFirestoreForEnvironment(
            context = context,
            environment = AppDataEnvironment.FIRESTORE_EMULATOR,
            liveDatabaseId = "ai-studio-android-propsetu-43dfcb64-c823-48ae-95e1-22f1ecea34ce"
        )
        assertNotNull(emuFs)
        val demoApp = FirebaseApp.getApps(context).firstOrNull { it.name == "propsetu-demo-emulator" }
        assertNotNull(demoApp)
        assertEquals("demo-propsetu-local", demoApp!!.options.projectId)

        // 3. LIVE_FIREBASE purges all test_% rows from Room DB
        val db = Room.inMemoryDatabaseBuilder(context, VyaparDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.dao()
            BuildEnvironmentBridge.syncTestFixturesForEnvironment(dao, AppDataEnvironment.LOCAL_TEST_FIXTURES)
            val afterLocalSync = dao.getAllPropertiesOnce()
            assertTrue(afterLocalSync.any { it.id.startsWith("test_") })
            assertEquals(30, afterLocalSync.count { it.id.startsWith("test_") })

            BuildEnvironmentBridge.syncTestFixturesForEnvironment(dao, AppDataEnvironment.LIVE_FIREBASE)
            val afterLiveSwitch = dao.getAllPropertiesOnce()
            assertEquals(0, afterLiveSwitch.count { it.id.startsWith("test_") })
        } finally {
            db.close()
        }
    }

    @Test
    fun `populated marketplace validates multi-token search, filters, sorting, and pagination`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, VyaparDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        var collectJob: Job? = null
        try {
            val dao = db.dao()
            BuildEnvironmentBridge.syncTestFixturesForEnvironment(dao, AppDataEnvironment.LOCAL_TEST_FIXTURES)
            val repo = MarketplaceRepository(dao)
            val prefs = SessionPreferences(context)
            prefs.setPreferredLocation("", "")
            val vm = MarketplaceViewModel(
                repository = repo,
                sessionPrefs = prefs,
                firestoreSync = null,
                authUid = "",
                dataEnvironment = AppDataEnvironment.LOCAL_TEST_FIXTURES
            )
            vm.resetFilters()
            collectJob = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined).launch {
                launch { vm.allProperties.collectLatest {} }
                launch { vm.filteredProperties.collectLatest {} }
                launch { vm.allFlatmates.collectLatest {} }
                launch { vm.filteredFlatmates.collectLatest {} }
            }

            pumpMainUntil(timeoutMs = 8_000L) { vm.filteredProperties.value.size == 30 && vm.filteredFlatmates.value.size == 10 }
            assertEquals(
                "allProps=${vm.allProperties.value.size}, allFm=${vm.allFlatmates.value.size}, filter=${vm.searchFilter.value}",
                30,
                vm.filteredProperties.value.size
            )
            assertEquals(10, vm.filteredFlatmates.value.size)

            // Pagination check: > 20 properties available so UI shows page 1 (20) + 10 remaining
            assertTrue(vm.filteredProperties.value.size > 20)

            // Multi-token search ("2bhk indiranagar")
            vm.updateFilter { it.copy(vertical = MarketplaceVertical.RESIDENTIAL, query = "2bhk indiranagar") }
            pumpMainUntil { vm.filteredProperties.value.any { it.id == "test_prop_01" } && vm.filteredProperties.value.size == 1 }
            assertEquals("test_prop_01", vm.filteredProperties.value.first().id)

            // Multi-token PG search ("pg koramangala")
            vm.updateFilter { it.copy(query = "pg koramangala") }
            pumpMainUntil { vm.filteredProperties.value.any { it.id == "test_pg_01" } }
            assertTrue(vm.filteredProperties.value.all { it.locality.contains("Koramangala", true) })

            // City + BHK + Zero Brokerage + Rent sort
            vm.resetFilters()
            vm.updateFilter {
                it.copy(
                    city = "Bengaluru",
                    maxRentInr = 35_000L,
                    zeroBrokerageOnly = true,
                    sort = PropertySort.RENT_LOW_HIGH
                )
            }
            pumpMainUntil {
                val list = vm.filteredProperties.value
                list.isNotEmpty() && list.all { p -> p.city == "Bengaluru" && p.monthlyRentInr <= 35_000L }
            }
            val sortedRents = vm.filteredProperties.value.map { it.monthlyRentInr }
            assertEquals(sortedRents.sorted(), sortedRents)

            // Empty result handling
            vm.updateFilter { it.copy(query = "nonexistent_xyzz_locality_999") }
            pumpMainUntil { vm.filteredProperties.value.isEmpty() }
            assertTrue(vm.filteredProperties.value.isEmpty())

            // Flatmate filters (Women Only + Private Room + maxBudget <= 22000)
            vm.updateFlatmateFilter {
                it.copy(
                    occupancyType = OccupancyType.WOMEN_ONLY,
                    roomType = RoomSharingType.PRIVATE_ROOM,
                    maxBudgetInr = 22_000L
                )
            }
            pumpMainUntil {
                vm.filteredFlatmates.value.isNotEmpty() &&
                    vm.filteredFlatmates.value.all { res ->
                        res.listing.rentPerPersonInr <= 22_000L &&
                            res.listing.roomType == RoomSharingType.PRIVATE_ROOM &&
                            (res.listing.occupancyType == OccupancyType.WOMEN_ONLY || res.listing.occupancyType == OccupancyType.ANY)
                    }
            }
            assertTrue(vm.filteredFlatmates.value.any { it.listing.city == "Bengaluru" || it.listing.city == "Mumbai" })
        } finally {
            collectJob?.cancel()
            db.close()
        }
    }

    @Test
    fun `audited 543-row WhatsApp CSV parses with explicit ambiguity tagging and near-duplicate detection`() {
        val csvFile = locateAuditedCsv()
        val csvText = csvFile.readText()
        val preview = WhatsAppCandidateCsvEngine.parseAndPreviewCsv(
            csvText = csvText,
            fileName = csvFile.name,
            importedByUserId = "admin_audit",
            importedByName = "PropSetu Admin",
            defaultCity = "Mumbai"
        )

        assertEquals(543, preview.validRowCount)
        assertEquals(543, preview.candidates.size)
        // Strict safety: all CSV rows remain historical & never auto-published
        assertEquals(543, preview.historicalCount)
        assertTrue(preview.candidates.all { it.historicalStatus == HistoricalDataStatus.HISTORICAL })
        assertTrue(preview.candidates.none { it.convertedPropertyId.isNotBlank() })

        // Verify all 6 buckets work cleanly + explicit [AMBIGUOUS] tags exist on missing-field / review rows
        val report = WhatsAppCandidateCsvEngine.buildImportReport(preview.candidates)
        assertEquals(543, report.totalImported)
        assertEquals(0, report.verifiedAndPublished)
        assertTrue(report.availableProperties > 0)
        assertTrue(report.flatmateTotal > 0)
        assertTrue(report.pgAndHostel > 0)
        assertTrue(report.tenantRequirements > 0)
        val ambiguousCount = preview.candidates.count { WhatsAppCandidateCsvEngine.isAmbiguousCandidate(it) }
        assertTrue("Expected ambiguous candidates tagged for confirmation", ambiguousCount > 0)
        assertTrue(
            preview.candidates.filter { WhatsAppCandidateCsvEngine.isAmbiguousCandidate(it) }
                .all { it.reviewStatus == CandidateReviewStatus.NEEDS_CONFIRMATION || it.reviewStatus == CandidateReviewStatus.DUPLICATE }
        )

        // Personal phones masked on all extracted contact numbers
        val withPhones = preview.candidates.filter { it.rawContactPhone.isNotBlank() }
        assertTrue(withPhones.isNotEmpty())
        assertTrue(withPhones.all { it.maskedContactHint.contains("•••••") })

        // Verify Jaccard >= 0.82 probable near-duplicate detection works conservatively
        val nearDupCsv = """
            posted_at,category,area_mentions,bhk_mentioned,rent_amount_inr_candidate,source_group,raw_message_text
            2026-10-15 10:00,Property availability,Andheri West,2BHK,45000,Mumbai Rentals,"2BHK spacious semi furnished flat available for rent near Lokhandwala Andheri West immediate possession covered parking lift security rent 45000"
            2026-10-16 11:00,Property availability,Andheri West,2BHK,45000,Mumbai Rentals,"2BHK spacious semi furnished flat available for rent near Lokhandwala Andheri West immediate possession covered parking lift security rent 45000 call now"
        """.trimIndent()
        val nearDupPreview = WhatsAppCandidateCsvEngine.parseAndPreviewCsv(
            csvText = nearDupCsv,
            fileName = "near_dup_check.csv",
            importedByUserId = "admin_audit",
            importedByName = "PropSetu Admin",
            defaultCity = "Mumbai"
        )
        assertEquals(2, nearDupPreview.candidates.size)
        assertEquals(CandidateReviewStatus.NEEDS_CONFIRMATION, nearDupPreview.candidates[1].reviewStatus)
        assertTrue(nearDupPreview.candidates[1].duplicateScore >= 65)
        assertTrue(nearDupPreview.candidates[1].duplicateReason.startsWith("Maybe duplicate"))
    }
}
