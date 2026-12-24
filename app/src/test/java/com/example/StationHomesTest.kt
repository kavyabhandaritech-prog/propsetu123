package com.example

import com.example.data.model.BhkType
import com.example.data.model.FurnishingStatus
import com.example.data.model.ListingStatus
import com.example.data.model.PropertyCategory
import com.example.data.model.PropertyEntity
import com.example.data.model.RoomSharingType
import com.example.ui.station.HomeFilter
import com.example.ui.station.HomeFor
import com.example.ui.station.HomeKind
import com.example.ui.station.RentPer
import com.example.ui.station.StationDistance
import com.example.ui.station.StationHomes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StationHomesTest {
    private fun property(
        title: String = "Double sharing in 2 BHK for women, Andheri East",
        description: String = "₹14,500 a month, per person. 10 min walk to Andheri station. For women. Ref PS-003.",
        category: PropertyCategory = PropertyCategory.FLATMATE_SHARE,
        locality: String = "Andheri East",
        rent: Long = 14500L,
        photos: String = "drawable:img_flat"
    ) = PropertyEntity(
        id = "x", ownerUserId = "", title = title, category = category, description = description,
        state = "Maharashtra", city = "Mumbai", locality = locality, address = "", pinCode = "",
        latitude = 0.0, longitude = 0.0, carpetAreaSqFt = 0, builtUpAreaSqFt = 0, monthlyRentInr = rent,
        securityDepositInr = 45000L, maintenanceInr = 0L, floorLabel = "",
        furnishingStatus = FurnishingStatus.NOT_STATED, parkingSpaces = 0, possessionDate = "2027-01-01",
        brokerageTerms = "Zero Brokerage", amenitiesCsv = "", photoRefsCsv = photos,
        brokerName = "", brokerPhoneMasked = "", bhkType = BhkType.BHK_2,
        roomSharingType = RoomSharingType.NOT_STATED
    )

    @Test
    fun `reads a shared room without inventing facts`() {
        val h = StationHomes.from(property())!!
        assertEquals("PS-003", h.code)
        assertFalse(h.about.contains("PS-003"))
        assertEquals("AB-9", StationHomes.from(property().copy(listingCode = "AB-9"))!!.code)
        assertEquals("Andheri", h.place.name)
        assertEquals(HomeKind.SHARING, h.kind)
        assertEquals(HomeFor.WOMEN, h.who)
        assertEquals(RentPer.PERSON, h.per)
        assertEquals(2, h.people)
        assertEquals(StationDistance(800, 10), h.distance)
        assertEquals(59500L, StationHomes.toMoveIn(h))
        assertEquals(false, h.brokerage)
        assertNull(h.furnishing)
        assertNull(h.areaSqFt)
        assertTrue(h.photos.isEmpty())
    }

    @Test
    fun `phone numbers never reach the screen`() {
        val h = StationHomes.from(property(description = "Call +91 98765 43210 or 9876543210. Near metro."))!!
        assertFalse(h.about.contains(Regex("\\d{5}")))
    }

    @Test
    fun `hidden and commercial listings are left out`() {
        assertNull(StationHomes.from(property().copy(listingStatus = ListingStatus.DRAFT)))
        assertNull(StationHomes.from(property(category = PropertyCategory.RETAIL_SHOP)))
        assertNull(StationHomes.from(property().copy(purpose = "sale")))
    }

    @Test
    fun `total rent is never added to a deposit and missing rent never matches a budget`() {
        val total = StationHomes.from(property(description = "₹46,000 a month, total for the flat, shared by the flatmates."))!!
        assertEquals(RentPer.TOTAL, total.per)
        assertNull(StationHomes.toMoveIn(total))
        val none = StationHomes.from(property(rent = 0L))!!
        assertFalse(HomeFilter(maxRent = 20000L).matches(none))
        assertTrue(HomeFilter().matches(none))
    }

    @Test
    fun `places follow the railway line and unknown areas stay at the end`() {
        val names = listOf("Powai", "Vile Parle West", "Andheri East", "Malad East", "Khar West")
            .map { StationHomes.from(property(locality = it))!! }
        assertEquals(
            listOf("Malad", "Andheri", "Vile Parle", "Khar Road", "Powai"),
            StationHomes.groups(names).map { it.place.name }
        )
        assertEquals(listOf("Andheri"), StationHomes.search(StationHomes.groups(names), "andh").map { it.place.name })
    }

    @Test
    fun `rupees use Indian commas and only web photos are shown`() {
        assertEquals("₹1,25,000", StationHomes.rupees(125000L))
        assertEquals("₹500", StationHomes.rupees(500L))
        val h = StationHomes.from(property(photos = "drawable:img_a,https://x.test/1.jpg"))!!
        assertEquals(listOf("https://x.test/1.jpg"), h.photos)
    }

    @Test
    fun `a shared bed imported as a flat is not shown as a whole flat`() {
        val h = StationHomes.from(property(category = PropertyCategory.RESIDENTIAL_FLAT, description = "Near metro."))!!
        assertEquals(HomeKind.SHARING, h.kind)
        assertNull(h.per)
        val flat = StationHomes.from(property(title = "2 BHK for rent, Andheri East", category = PropertyCategory.RESIDENTIAL_FLAT, description = "Lift."))!!
        assertEquals(RentPer.FLAT, flat.per)
    }
}
