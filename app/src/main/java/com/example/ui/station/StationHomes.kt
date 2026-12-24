package com.example.ui.station

import com.example.data.model.BhkType
import com.example.data.model.FlatmateIntent
import com.example.data.model.FlatmateListingEntity
import com.example.data.model.FurnishingStatus
import com.example.data.model.HistoricalDataStatus
import com.example.data.model.ListingStatus
import com.example.data.model.OccupancyType
import com.example.data.model.PropertyCategory
import com.example.data.model.PropertyEntity
import com.example.data.model.RoomSharingType

/*
 * Turns public listings into simple homes grouped by railway station.
 * No screen code here, so it can be tested alone. It never invents a fact: unknown values stay null.
 */

enum class HomeKind { FLAT, ROOM, SHARING, PG }
enum class RentPer { PERSON, ROOM, FLAT, TOTAL }
enum class HomeFor { WOMEN, MEN }

data class Place(val name: String, val hindi: String, val order: Int, val isStation: Boolean, val alias: String = "") {
    val key: String get() = name.lowercase()
}

/** Distance to the station. Minutes are kept when the post gives walking time instead of metres. */
data class StationDistance(val metres: Int, val minutes: Int? = null)

data class StationHome(
    val id: String,
    val isFlatmatePost: Boolean,
    val code: String,
    val kind: HomeKind,
    val about: String,
    val size: String?,
    val who: HomeFor?,
    val rent: Long,
    val deposit: Long,
    val per: RentPer?,
    val people: Int?,
    val furnishing: FurnishingStatus?,
    val areaSqFt: Int?,
    val brokerage: Boolean?,
    val photos: List<String>,
    val place: Place,
    val locality: String,
    val freeFrom: String?,
    val distance: StationDistance?
)

data class PlaceGroup(val place: Place, val homes: List<StationHome>) {
    val count: Int get() = homes.size
    val lowestRent: Long? = homes.map { it.rent }.filter { it > 0 }.minOrNull()
}

data class HomeFilter(val kind: HomeKind? = null, val maxRent: Long = 0L, val who: HomeFor? = null) {
    fun matches(h: StationHome): Boolean =
        (kind == null || h.kind == kind) &&
            (maxRent <= 0L || h.rent in 1..maxRent) &&
            (who == null || h.who == null || h.who == who)
}

object StationHomes {
    /** Railway stations from north to south. "Dadar" is on both lines and is kept on the Western one. */
    val stations: List<Place> = listOf(
        "Virar|विरार", "Nalasopara|नालासोपारा|Nallasopara", "Vasai Road|वसई रोड|Vasai",
        "Naigaon|नायगांव", "Bhayandar|भायंदर|Bhayander", "Mira Road|मीरा रोड",
        "Dahisar|दहिसर", "Borivali|बोरीवली|Borivli", "Kandivali|कांदिवली|Kandivli",
        "Malad|मालाड", "Goregaon|गोरेगांव", "Ram Mandir|राम मंदिर",
        "Jogeshwari|जोगेश्वरी", "Andheri|अंधेरी", "Vile Parle|विले पार्ले|Parle",
        "Santacruz|सांताक्रूज़|Santa Cruz", "Khar Road|खार रोड|Khar", "Bandra|बांद्रा",
        "Mahim|माहिम", "Matunga Road|माटुंगा रोड", "Dadar|दादर", "Prabhadevi|प्रभादेवी",
        "Lower Parel|लोअर परेल", "Mahalaxmi|महालक्ष्मी", "Mumbai Central|मुंबई सेंट्रल",
        "Grant Road|ग्रांट रोड", "Charni Road|चर्नी रोड|Girgaon", "Marine Lines|मरीन लाइन्स",
        "Churchgate|चर्चगेट",
        "Mulund|मुलुंड", "Bhandup|भांडुप", "Kanjurmarg|कांजुरमार्ग", "Vikhroli|विक्रोली",
        "Ghatkopar|घाटकोपर", "Vidyavihar|विद्याविहार", "Kurla|कुर्ला", "Sion|सायन",
        "Byculla|भायखला"
    ).mapIndexed { i, line ->
        val p = line.split("|")
        Place(name = p[0], hindi = p[1], order = i, isStation = true, alias = p.getOrElse(2) { "" })
    }

    private val metroCities = setOf("", "mumbai", "navi mumbai", "thane", "mira bhayandar", "mumbai suburban")

    // Longest names first, so "Vile Parle" is found before "Parle".
    private val stationNames: List<Pair<Regex, Place>> = stations
        .flatMap { s -> listOf(s.name, s.alias).filter { it.isNotBlank() }.map { it to s } }
        .sortedByDescending { it.first.length }
        .map { (name, s) ->
            Regex("(^|[^a-z])" + name.replace(" ", "\\s+") + "($|[^a-z])", RegexOption.IGNORE_CASE) to s
        }

    private val phone = Regex("(?:\\+?91[\\s-]*)?(?<!\\d)[6-9]\\d{4}[\\s-]?\\d{5}(?!\\d)")
    private val spaces = Regex("[ \\t]{2,}")
    private val refCode = Regex("\\s*Ref (PS-\\d+)\\.?", RegexOption.IGNORE_CASE)
    private val sizeText = Regex("(?<![\\d.])(\\d(?:\\.5)?)\\s?(BHK|RK)\\b", RegexOption.IGNORE_CASE)
    private val womenText = Regex("\\bfor (?:women|girls|females?)\\b", RegexOption.IGNORE_CASE)
    private val menText = Regex("\\bfor (?:men|boys|males?)\\b", RegexOption.IGNORE_CASE)
    private val perPersonText = Regex("\\bper person\\b", RegexOption.IGNORE_CASE)
    private val totalText = Regex("total for the flat|shared by the flatmates", RegexOption.IGNORE_CASE)
    private val wholeRoomText = Regex("for the whole room", RegexOption.IGNORE_CASE)
    private val singleRoomText = Regex("\\bsingle room\\b", RegexOption.IGNORE_CASE)
    private val pgTitle = Regex("^\\s*PG\\b", RegexOption.IGNORE_CASE)
    private val sharedTitle = Regex("\\bsharing\\b|\\bshared (?:flat|room)\\b", RegexOption.IGNORE_CASE)
    private val doubleText = Regex("\\bdouble sharing\\b", RegexOption.IGNORE_CASE)
    private val tripleText = Regex("\\btriple sharing\\b", RegexOption.IGNORE_CASE)
    private val noBrokerage = Regex("zero|no brokerage", RegexOption.IGNORE_CASE)
    private val yesBrokerage = Regex("applies|month|day|%", RegexOption.IGNORE_CASE)
    private val isoDate = Regex("\\d{4}-\\d{2}-\\d{2}")

    fun hidePhones(s: String): String = s.replace(phone, "").replace(spaces, " ")

    fun placeOf(locality: String, city: String): Place {
        val loc = locality.trim()
        val inMetro = city.trim().lowercase() in metroCities
        if (inMetro) {
            stationNames.firstOrNull { it.first.containsMatchIn(loc) }?.let { return it.second }
        }
        val name = loc.ifBlank { "Other" } + if (inMetro) "" else ", " + city.trim()
        return Place(name = name, hindi = name, order = 1000, isStation = false)
    }

    /** Only used when the post itself gives the distance to this railway station. */
    fun distanceOf(text: String, place: Place): StationDistance? {
        if (!place.isStation) return null
        val station = "(?:the\\s+)?(?:" + place.name.replace(" ", "\\s+") + "\\s+)?(?:railway\\s+)?station\\b(?!\\s+road)"
        Regex("(\\d+(?:\\.\\d+)?)\\s*(km|m)\\s+from\\s+$station", RegexOption.IGNORE_CASE).find(text)?.let { m ->
            val n = m.groupValues[1].toDoubleOrNull() ?: 0.0
            val metres = if (m.groupValues[2].equals("km", ignoreCase = true)) n * 1000 else n
            if (metres > 0 && metres <= 20000) return StationDistance(metres.toInt())
        }
        return Regex("(\\d{1,3})\\s*min(?:ute)?s?\\s+(?:walk\\s+)?(?:to|from)\\s+$station", RegexOption.IGNORE_CASE)
            .find(text)?.let { m ->
                val minutes = m.groupValues[1].toInt()
                StationDistance(metres = minutes * 80, minutes = minutes)
            }
    }

    fun from(p: PropertyEntity): StationHome? {
        if (p.listingStatus != ListingStatus.ACTIVE || p.historicalStatus == HistoricalDataStatus.HISTORICAL) return null
        if (p.purpose.equals("sale", ignoreCase = true)) return null // these screens are for renting
        val kind = when (p.category) {
            PropertyCategory.RESIDENTIAL_FLAT, PropertyCategory.INDEPENDENT_HOUSE, PropertyCategory.STUDIO_APARTMENT -> HomeKind.FLAT
            PropertyCategory.SINGLE_ROOM -> HomeKind.ROOM
            PropertyCategory.SHARED_ROOM, PropertyCategory.FLATMATE_SHARE -> HomeKind.SHARING
            PropertyCategory.PG_COLIVING, PropertyCategory.HOSTEL, PropertyCategory.COLIVING -> HomeKind.PG
            else -> return null // shops, offices and warehouses are not homes
        }
        return build(
            id = p.id, listingCode = p.listingCode, isFlatmatePost = false, baseKind = kind, title = p.title, description = p.description,
            sharing = p.roomSharingType, occupancy = p.occupancyType, bhk = p.bhkType,
            rent = p.monthlyRentInr, deposit = p.securityDepositInr, furnishing = p.furnishingStatus,
            area = p.carpetAreaSqFt, terms = p.brokerageTerms, moveIn = p.possessionDate,
            photosCsv = p.photoRefsCsv, locality = p.locality, city = p.city
        )
    }

    fun from(f: FlatmateListingEntity): StationHome? {
        if (f.status != ListingStatus.ACTIVE || f.historicalStatus == HistoricalDataStatus.HISTORICAL) return null
        if (f.listingIntent == FlatmateIntent.LOOKING_FOR_ROOM) return null // this person needs a room, it is not a home
        return build(
            id = f.id, listingCode = "", isFlatmatePost = true, baseKind = HomeKind.SHARING, title = f.title,
            description = listOf(f.houseRules, f.preferredCompatibilityNotes).filter { it.isNotBlank() }.joinToString(" "),
            sharing = f.roomType, occupancy = f.occupancyType, bhk = f.bhkConfiguration,
            rent = f.rentPerPersonInr, deposit = f.depositPerPersonInr, furnishing = f.furnishingStatus,
            area = 0, terms = f.brokerageNote, moveIn = f.moveInDate,
            photosCsv = f.photoRefsCsv, locality = f.locality, city = f.city
        )
    }

    private fun build(
        id: String, listingCode: String, isFlatmatePost: Boolean, baseKind: HomeKind, title: String, description: String,
        sharing: RoomSharingType, occupancy: OccupancyType, bhk: BhkType, rent: Long, deposit: Long,
        furnishing: FurnishingStatus, area: Int, terms: String, moveIn: String, photosCsv: String,
        locality: String, city: String
    ): StationHome {
        val about = hidePhones(description).trim()
        val text = hidePhones(title).trim() + " . " + about
        val isSingle = sharing == RoomSharingType.PRIVATE_ROOM || singleRoomText.containsMatchIn(text) || wholeRoomText.containsMatchIn(text)
        // Some imports call every row a flat, so the title decides when it clearly says a bed, a room or a PG.
        val named = when {
            baseKind != HomeKind.FLAT -> baseKind
            pgTitle.containsMatchIn(title) -> HomeKind.PG
            singleRoomText.containsMatchIn(title) -> HomeKind.ROOM
            sharedTitle.containsMatchIn(title) -> HomeKind.SHARING
            else -> HomeKind.FLAT
        }
        val kind = if (named == HomeKind.SHARING && isSingle) HomeKind.ROOM else named

        val women = occupancy == OccupancyType.WOMEN_ONLY || womenText.containsMatchIn(text)
        val men = occupancy == OccupancyType.MEN_ONLY || menText.containsMatchIn(text)
        val per = when {
            isFlatmatePost || perPersonText.containsMatchIn(text) -> RentPer.PERSON
            totalText.containsMatchIn(text) -> RentPer.TOTAL
            wholeRoomText.containsMatchIn(text) -> RentPer.ROOM
            kind == HomeKind.FLAT -> RentPer.FLAT
            else -> null
        }
        val people = when {
            kind == HomeKind.ROOM || kind == HomeKind.FLAT -> null
            tripleText.containsMatchIn(text) -> 3
            doubleText.containsMatchIn(text) || (sharing == RoomSharingType.TWIN_SHARING && kind != HomeKind.PG) -> 2
            else -> null
        }
        val place = placeOf(locality, city)
        val date = moveIn.trim()
        return StationHome(
            id = id,
            isFlatmatePost = isFlatmatePost,
            code = listingCode.trim().ifBlank { refCode.find(about)?.groupValues?.get(1).orEmpty() },
            kind = kind,
            about = about.replace(refCode, "").trim(),
            size = sizeText.find(text)?.let { it.groupValues[1] + "\u00A0" + it.groupValues[2].uppercase() }
                ?: if (bhk == BhkType.NOT_APPLICABLE) null else bhk.label.replace(" ", "\u00A0"),
            who = if (women && !men) HomeFor.WOMEN else if (men && !women) HomeFor.MEN else null,
            rent = maxOf(0L, rent),
            deposit = maxOf(0L, deposit),
            per = per,
            people = people,
            furnishing = if (furnishing == FurnishingStatus.NOT_STATED) null else furnishing,
            areaSqFt = if (area > 0) area else null,
            brokerage = if (noBrokerage.containsMatchIn(terms)) false else if (yesBrokerage.containsMatchIn(terms)) true else null,
            // Only real uploaded photos. The app's built-in sample pictures are not photos of this home.
            photos = photosCsv.split(",").map { it.trim() }.filter { it.startsWith("https://") },
            place = place,
            locality = locality.trim(),
            freeFrom = if (isoDate.matches(date)) date else null,
            distance = distanceOf(text, place)
        )
    }

    fun all(properties: List<PropertyEntity>, flatmates: List<FlatmateListingEntity>): List<StationHome> =
        (properties.distinctBy { it.id }.mapNotNull { from(it) } + flatmates.distinctBy { it.id }.mapNotNull { from(it) })

    /** Nearest first. Homes without a stated distance come after, lowest rent first. */
    fun sorted(homes: List<StationHome>): List<StationHome> = homes.sortedWith(
        compareBy({ it.distance?.metres ?: Int.MAX_VALUE }, { if (it.rent > 0) it.rent else Long.MAX_VALUE })
    )

    fun groups(homes: List<StationHome>): List<PlaceGroup> = homes.groupBy { it.place.key }.values
        .map { PlaceGroup(it.first().place, it) }
        .sortedWith(compareBy({ it.place.order }, { -it.count }, { it.place.name }))

    fun search(groups: List<PlaceGroup>, query: String): List<PlaceGroup> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return groups
        return groups.filter { g ->
            (listOf(g.place.name, g.place.hindi, g.place.alias) + g.homes.map { it.locality })
                .any { it.lowercase().contains(q) }
        }
    }

    /** Rent plus deposit, only when both are known and for the same person, room or flat. */
    fun toMoveIn(h: StationHome): Long? =
        if (h.rent > 0 && h.deposit > 0 && h.per != null && h.per != RentPer.TOTAL) h.rent + h.deposit else null

    fun rupees(n: Long): String = "₹" + indian(n)

    fun indian(n: Long): String {
        val s = n.toString()
        if (s.length <= 3) return s
        return s.dropLast(3).reversed().chunked(2).joinToString(",").reversed() + "," + s.takeLast(3)
    }
}
