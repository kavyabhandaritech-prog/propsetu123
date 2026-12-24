package com.example

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SeedData
import com.example.data.local.SessionPreferences
import com.example.data.local.VyaparDatabase
import com.example.data.model.HistoricalDataStatus
import com.example.data.model.ListingStatus
import com.example.data.remote.AppsScriptEmailOtpAuthService
import com.example.data.remote.EmailOtpSendResult
import com.example.data.remote.EmailOtpVerifyResult
import com.example.data.repository.MarketplaceRepository
import com.example.ui.state.GuestRedaction
import com.example.ui.state.MarketplaceViewModel
import com.example.ui.state.PendingAuthAction
import com.example.ui.state.PendingAuthActionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GuestDiscoveryAndAuthTest {

    private fun pumpMainUntil(timeoutMs: Long = 5_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!predicate() && System.currentTimeMillis() < deadline) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(25)
        }
        ShadowLooper.idleMainLooper()
    }

    @Test
    fun `guest redaction strips private owner contact address and WhatsApp origin from property`() {
        val raw = SeedData.properties.first().copy(
            id = "prop_raw_1",
            ownerUserId = "owner_uid_999",
            title = "Sunlit 2BHK near Metro",
            city = "Bengaluru",
            locality = "Indiranagar",
            address = "100 Feet Road, 12th Main Door 44B",
            pinCode = "560038",
            monthlyRentInr = 38000L,
            brokerName = "Ramesh Sharma",
            brokerPhoneMasked = "+91 9845011223",
            isVerifiedBroker = true,
            sourceGroup = "Indiranagar Brokers Sep-Dec",
            originalMessageDate = "2026-10-12",
            lastAvailabilityConfirmationNote = "Owner called on private line"
        )

        val safe = GuestRedaction.sanitizeProperty(raw)
        assertEquals("", safe.ownerUserId)
        assertEquals("Sign in to contact", safe.brokerPhoneMasked)
        assertEquals("Verified Host", safe.brokerName)
        assertEquals("Indiranagar, Bengaluru", safe.address)
        assertEquals("", safe.pinCode)
        assertEquals("", safe.sourceGroup)
        assertEquals("", safe.originalMessageDate)
        assertEquals("", safe.lastAvailabilityConfirmationNote)
        assertEquals(38000L, safe.monthlyRentInr)
        assertEquals("Sunlit 2BHK near Metro", safe.title)
        assertTrue(safe.isVerifiedBroker)
    }

    @Test
    fun `guest redaction hides flatmate poster user id and contact hint`() {
        val raw = SeedData.flatmateListings.first().copy(
            id = "fm_raw_1",
            posterUserId = "uid_secret_12",
            posterName = "Aarav Mehta",
            posterRoleLabel = "Resident",
            title = "Master Bedroom in 3BHK Koramangala",
            city = "Bengaluru",
            locality = "Koramangala",
            rentPerPersonInr = 19500L,
            contactMasked = "+91 9900112233",
            hideContactUntilConnected = false
        )

        val safe = GuestRedaction.sanitizeFlatmate(raw)
        assertEquals("", safe.posterUserId)
        assertEquals("Resident", safe.posterName)
        assertEquals("Sign in to connect", safe.contactMasked)
        assertTrue(safe.hideContactUntilConnected)
    }

    @Test
    fun `pending auth action store preserves and consumes action once across login`() {
        PendingAuthActionStore.clear()
        PendingAuthActionStore.set(PendingAuthAction.SaveProperty("prop_42"))
        val consumed = PendingAuthActionStore.consume()
        assertEquals(PendingAuthAction.SaveProperty("prop_42"), consumed)
        assertNull(PendingAuthActionStore.consume())
    }

    @Test
    fun `email otp auth service without configured URL fails closed and never simulates OTP success`() = runBlocking {
        val service = AppsScriptEmailOtpAuthService(endpointUrl = "")
        assertFalse(service.isConfigured)
        val sendResult = service.requestOtp("tenant@example.com", "device_1")
        assertTrue(sendResult is EmailOtpSendResult.NotConfigured)
        val verifyResult = service.verifyOtpAndSignIn("tenant@example.com", "123456", "device_1")
        assertTrue(verifyResult is EmailOtpVerifyResult.NotConfigured)
    }

    @Test
    fun `guest viewmodel excludes historical and draft listings and blocks unauthenticated save`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, VyaparDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = SessionPreferences(context)
        val store = ViewModelStore()
        val collectJob: Job
        try {
            val dao = db.dao()
            val template = SeedData.properties.first()
            runBlocking(Dispatchers.IO) {
                dao.insertProperties(
                    listOf(
                        template.copy(
                            id = "p_active",
                            ownerUserId = "secret_owner",
                            title = "Active 2BHK Koramangala",
                            city = "Bengaluru",
                            locality = "Koramangala",
                            monthlyRentInr = 32000L,
                            listingStatus = ListingStatus.ACTIVE,
                            historicalStatus = HistoricalDataStatus.FRESH_CONFIRMED,
                            brokerPhoneMasked = "+91 9988776655",
                            sourceGroup = "Private WA Group"
                        ),
                        template.copy(
                            id = "p_historical",
                            ownerUserId = "secret_owner",
                            title = "Old Historical Listing",
                            city = "Bengaluru",
                            locality = "HSR",
                            monthlyRentInr = 25000L,
                            listingStatus = ListingStatus.ACTIVE,
                            historicalStatus = HistoricalDataStatus.HISTORICAL
                        ),
                        template.copy(
                            id = "p_draft",
                            ownerUserId = "secret_owner",
                            title = "Private Draft Listing",
                            city = "Bengaluru",
                            locality = "Indiranagar",
                            monthlyRentInr = 40000L,
                            listingStatus = ListingStatus.DRAFT,
                            historicalStatus = HistoricalDataStatus.FRESH_CONFIRMED
                        )
                    )
                )
            }

            val repo = MarketplaceRepository(dao)
            val factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MarketplaceViewModel(
                        repository = repo,
                        sessionPrefs = prefs,
                        firestoreSync = null,
                        authUid = ""
                    ) as T
                }
            }
            val vm = ViewModelProvider(store, factory)[MarketplaceViewModel::class.java]

            val collectorScope = CoroutineScope(Dispatchers.Unconfined)
            collectJob = collectorScope.launch {
                launch { vm.allProperties.collectLatest {} }
                launch { vm.welcomeCompleted.collectLatest {} }
                launch { vm.preferredCity.collectLatest {} }
                launch { vm.preferredLocality.collectLatest {} }
                launch { vm.preferredDiscoveryMode.collectLatest {} }
            }

            pumpMainUntil { vm.allProperties.value.isNotEmpty() }
            val visible = vm.allProperties.value
            assertEquals(listOf("p_active"), visible.map { it.id })
            assertEquals("", visible.first().ownerUserId)
            assertEquals("Sign in to contact", visible.first().brokerPhoneMasked)
            assertEquals("", visible.first().sourceGroup)

            vm.toggleSaveProperty("p_active")
            assertEquals("Please sign in to save listings.", vm.bannerMessage.value)

            vm.completeWelcome("Bengaluru", "Indiranagar", "FLATMATE")
            pumpMainUntil {
                vm.welcomeCompleted.value &&
                    vm.preferredDiscoveryMode.value == "FLATMATE" &&
                    vm.preferredCity.value == "Bengaluru" &&
                    vm.searchFilter.value.city == "Bengaluru" &&
                    vm.flatmateFilter.value.locality == "Indiranagar"
            }
            assertTrue(vm.welcomeCompleted.value)
            assertEquals("Bengaluru", vm.preferredCity.value)
            assertEquals("Indiranagar", vm.preferredLocality.value)
            assertEquals("FLATMATE", vm.preferredDiscoveryMode.value)
            assertEquals("Bengaluru", vm.searchFilter.value.city)
            assertEquals("Indiranagar", vm.flatmateFilter.value.locality)

            collectJob.cancel()
        } finally {
            store.clear()
            db.close()
        }
    }
}
