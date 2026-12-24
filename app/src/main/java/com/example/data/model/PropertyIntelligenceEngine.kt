package com.example.data.model

import java.util.Locale
import kotlin.math.roundToInt

data class CityExpansionTarget(
    val city: String,
    val localities: String = "",
    val minAreaSqFt: Int = 1000,
    val maxAreaSqFt: Int = 5000,
    val maxBudgetInr: Long = 300_000L
)

object CityExpansionPlanCodec {
    private fun sanitizePart(raw: String): String =
        raw.replace("|", " ").replace(";;", " ").replace("\n", " ").trim()

    fun encode(targets: List<CityExpansionTarget>): String {
        if (targets.isEmpty()) return ""
        return targets.joinToString(";;") { t ->
            listOf(
                sanitizePart(t.city),
                sanitizePart(t.localities),
                t.minAreaSqFt.coerceAtLeast(100).toString(),
                t.maxAreaSqFt.coerceAtLeast(t.minAreaSqFt.coerceAtLeast(100)).toString(),
                t.maxBudgetInr.coerceAtLeast(5_000L).toString()
            ).joinToString("|")
        }
    }

    fun decode(encoded: String): List<CityExpansionTarget> {
        if (encoded.isBlank()) return emptyList()
        return encoded.split(";;")
            .mapNotNull { entry ->
                val parts = entry.split("|")
                val city = parts.getOrNull(0)?.trim().orEmpty()
                if (city.isBlank()) return@mapNotNull null
                val localities = parts.getOrNull(1)?.trim().orEmpty()
                val minArea = parts.getOrNull(2)?.toIntOrNull()?.coerceAtLeast(100) ?: 1000
                val maxArea = parts.getOrNull(3)?.toIntOrNull()?.coerceAtLeast(minArea) ?: (minArea * 2)
                val maxBudget = parts.getOrNull(4)?.toLongOrNull()?.coerceAtLeast(5_000L) ?: 300_000L
                CityExpansionTarget(
                    city = city,
                    localities = localities,
                    minAreaSqFt = minArea,
                    maxAreaSqFt = maxArea,
                    maxBudgetInr = maxBudget
                )
            }
    }
}

data class OccupancyCostBreakdown(
    val baseMonthlyRentInr: Long,
    val monthlyMaintenanceInr: Long,
    val totalMonthlyOccupancyInr: Long,
    val securityDepositInr: Long,
    val moveInCashOutlayInr: Long,
    val rentPerCarpetSqFt: Int,
    val rentPerBuiltUpSqFt: Int,
    val occupancyPerCarpetSqFt: Int,
    val depositMultipleMonths: Double
)

data class AskingRentBenchmark(
    val city: String,
    val categoryLabel: String,
    val sampleSize: Int,
    val minPerSqFt: Int,
    val medianPerSqFt: Int,
    val maxPerSqFt: Int,
    val subjectPerSqFt: Int,
    val medianMonthlyRentInr: Long,
    val medianDepositMonths: Double,
    val positionLabel: String,
    val asOfDateIst: String,
    val sourceLabel: String
)

data class CompletedTransactionBenchmark(
    val sampleSize: Int,
    val medianPerSqFt: Int,
    val asOfDateIst: String,
    val sourceLabel: String,
    val honestDisclosure: String
)

data class SuitabilityAssessment(
    val businessType: String,
    val score: Int,
    val fitLabel: String,
    val positiveSignals: List<String>,
    val gapsOrLimitations: List<String>
)

data class LocationIntelligenceSummary(
    val localitySummary: String,
    val verifiedAmenityTags: List<String>,
    val suitabilityAssessments: List<SuitabilityAssessment>,
    val methodologyNote: String,
    val limitationsNote: String
)

data class EnquiryQualityAssessment(
    val tierLabel: String,
    val score: Int,
    val signals: List<String>
)

object PropertyIntelligenceEngine {

    fun calculateOccupancyCost(property: PropertyEntity): OccupancyCostBreakdown {
        val base = property.monthlyRentInr.coerceAtLeast(0L)
        val maint = property.maintenanceInr.coerceAtLeast(0L)
        val totalMonthly = base + maint
        val deposit = property.securityDepositInr.coerceAtLeast(0L)
        val moveIn = deposit + totalMonthly
        val carpet = property.carpetAreaSqFt.coerceAtLeast(1)
        val builtUp = property.builtUpAreaSqFt.coerceAtLeast(carpet)
        val depositMultiple = if (base > 0L) ((deposit.toDouble() / base.toDouble()) * 10.0).roundToInt() / 10.0 else 0.0
        return OccupancyCostBreakdown(
            baseMonthlyRentInr = base,
            monthlyMaintenanceInr = maint,
            totalMonthlyOccupancyInr = totalMonthly,
            securityDepositInr = deposit,
            moveInCashOutlayInr = moveIn,
            rentPerCarpetSqFt = (base / carpet).toInt(),
            rentPerBuiltUpSqFt = (base / builtUp).toInt(),
            occupancyPerCarpetSqFt = (totalMonthly / carpet).toInt(),
            depositMultipleMonths = depositMultiple
        )
    }

    fun compareAskingRents(
        target: PropertyEntity,
        allProperties: List<PropertyEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): AskingRentBenchmark {
        val comparables = allProperties.filter { p ->
            p.listingStatus == ListingStatus.ACTIVE &&
                p.historicalStatus != HistoricalDataStatus.HISTORICAL &&
                p.city.equals(target.city, ignoreCase = true) &&
                (p.category == target.category || (target.category.isResidential && p.category.isResidential && p.bhkType == target.bhkType)) &&
                p.carpetAreaSqFt > 0 &&
                p.monthlyRentInr > 0L
        }
        val subjectRate = IndiaFormatting.rentPerSqFt(target.monthlyRentInr, target.carpetAreaSqFt)
        val rates = comparables
            .map { IndiaFormatting.rentPerSqFt(it.monthlyRentInr, it.carpetAreaSqFt) }
            .filter { it > 0 }
            .sorted()
        val monthlyRents = comparables.map { it.monthlyRentInr }.sorted()
        val depositMonths = comparables
            .filter { it.monthlyRentInr > 0L }
            .map { it.securityDepositInr.toDouble() / it.monthlyRentInr.toDouble() }
            .sorted()

        val asOf = IndiaFormatting.formatIstDate(nowMs)
        val labelSuffix = if (target.category.isResidential && target.bhkType != BhkType.NOT_APPLICABLE) {
            "${target.bhkType.shortLabel} ${target.category.shortLabel}"
        } else target.category.label

        if (rates.isEmpty()) {
            val subMonths = if (target.monthlyRentInr > 0) ((target.securityDepositInr.toDouble() / target.monthlyRentInr) * 10.0).roundToInt() / 10.0 else 0.0
            return AskingRentBenchmark(
                city = target.city,
                categoryLabel = labelSuffix,
                sampleSize = 0,
                minPerSqFt = subjectRate,
                medianPerSqFt = subjectRate,
                maxPerSqFt = subjectRate,
                subjectPerSqFt = subjectRate,
                medianMonthlyRentInr = target.monthlyRentInr,
                medianDepositMonths = subMonths,
                positionLabel = "No active comparables in ${target.city}",
                asOfDateIst = asOf,
                sourceLabel = "Active Asking Rents (PropSetu live listings)"
            )
        }

        val minRate = rates.first()
        val maxRate = rates.last()
        val medianRate = if (rates.size % 2 == 1) rates[rates.size / 2] else (rates[rates.size / 2 - 1] + rates[rates.size / 2]) / 2
        val medianMonthly = monthlyRents[monthlyRents.size / 2]
        val medianDep = if (depositMonths.isNotEmpty()) {
            (depositMonths[depositMonths.size / 2] * 10.0).roundToInt() / 10.0
        } else 0.0

        val position = when {
            rates.size == 1 -> "Only active comparable in ${target.city}"
            target.category.isResidential && medianMonthly > 0L -> {
                when {
                    target.monthlyRentInr <= (medianMonthly * 0.90).toLong() ->
                        "Below city asking median (-${(((medianMonthly - target.monthlyRentInr) * 100.0) / medianMonthly).roundToInt()}%)"
                    target.monthlyRentInr >= (medianMonthly * 1.10).toLong() ->
                        "Above city asking median (+${(((target.monthlyRentInr - medianMonthly) * 100.0) / medianMonthly).roundToInt()}%)"
                    else -> "Aligned with ${target.city} asking median"
                }
            }
            subjectRate <= (medianRate * 0.92).roundToInt() ->
                "Below median asking rent (-${(((medianRate - subjectRate) * 100.0) / medianRate).roundToInt()}%)"
            subjectRate >= (medianRate * 1.08).roundToInt() ->
                "Above median asking rent (+${(((subjectRate - medianRate) * 100.0) / medianRate).roundToInt()}%)"
            else -> "Near city asking median"
        }

        return AskingRentBenchmark(
            city = target.city,
            categoryLabel = labelSuffix,
            sampleSize = rates.size,
            minPerSqFt = minRate,
            medianPerSqFt = medianRate,
            maxPerSqFt = maxRate,
            subjectPerSqFt = subjectRate,
            medianMonthlyRentInr = medianMonthly,
            medianDepositMonths = medianDep,
            positionLabel = position,
            asOfDateIst = asOf,
            sourceLabel = "Active Asking Rents ONLY — Not Completed Deals"
        )
    }

    fun evaluateCompletedTransactions(
        target: PropertyEntity,
        allProperties: List<PropertyEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): CompletedTransactionBenchmark {
        val closed = allProperties.filter { p ->
            p.listingStatus == ListingStatus.RENTED &&
                p.city.equals(target.city, ignoreCase = true) &&
                p.category == target.category &&
                p.carpetAreaSqFt > 0 &&
                p.monthlyRentInr > 0L
        }
        val asOf = IndiaFormatting.formatIstDate(nowMs)
        if (closed.isEmpty()) {
            return CompletedTransactionBenchmark(
                sampleSize = 0,
                medianPerSqFt = 0,
                asOfDateIst = asOf,
                sourceLabel = "Completed Deals Registry",
                honestDisclosure = "No verified completed rental records are available yet for ${target.category.label} in ${target.city}. Asking rents & deposits above reflect live owner/broker quotes, not closed agreements."
            )
        }
        val rates = closed.map { IndiaFormatting.rentPerSqFt(it.monthlyRentInr, it.carpetAreaSqFt) }.sorted()
        val median = rates[rates.size / 2]
        return CompletedTransactionBenchmark(
            sampleSize = rates.size,
            medianPerSqFt = median,
            asOfDateIst = asOf,
            sourceLabel = "Closed Listings Marked Rented on PropSetu",
            honestDisclosure = "Based strictly on ${rates.size} closed listing(s) in ${target.city}. Final rent & deposit depend on furnishing and lock-in."
        )
    }

    fun evaluateLocationIntelligence(property: PropertyEntity): LocationIntelligenceSummary {
        val amenities = property.amenitiesCsv.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val lowerText = buildString {
            append(property.amenitiesCsv).append(" ")
            append(property.floorLabel).append(" ")
            append(property.powerBackup).append(" ")
            append(property.truckAccess).append(" ")
            append(property.visibilityRating).append(" ")
            append(property.brokerageTerms)
        }.lowercase(Locale.ROOT)

        val isGroundOrLow = property.floorLabel.contains("ground", true) ||
            property.floorLabel.contains("1st", true) ||
            property.floorLabel.contains("mezzanine", true)

        val assessments = if (property.category.isResidential) {
            listOf(
                scoreFamilyLivability(property, lowerText),
                scoreWorkingProfessionalFit(property, lowerText),
                scoreStudentCoLivingFit(property, lowerText)
            ).sortedByDescending { it.score }
        } else {
            listOf(
                scoreOfficeSuitability(property, lowerText),
                scoreRetailSuitability(property, lowerText, isGroundOrLow),
                scoreWarehouseSuitability(property, lowerText, isGroundOrLow),
                scoreClinicSuitability(property, lowerText, isGroundOrLow)
            ).sortedByDescending { it.score }
        }

        val localityFacts = buildString {
            append("${property.locality}, ${property.city} (${property.state}, PIN ${property.pinCode})")
            if (property.floorLabel.isNotBlank()) append(" • Floor: ${property.floorLabel}")
            if (property.category.isResidential && property.bhkType != BhkType.NOT_APPLICABLE) {
                append(" • ${property.bhkType.shortLabel}, ${property.bathrooms} Bath")
            }
            if (property.visibilityRating.isNotBlank()) append(" • Corridor: ${property.visibilityRating}")
            if (property.industrialZoning.isNotBlank()) append(" • Zoning: ${property.industrialZoning}")
        }

        return LocationIntelligenceSummary(
            localitySummary = localityFacts,
            verifiedAmenityTags = amenities,
            suitabilityAssessments = assessments,
            methodologyNote = if (property.category.isResidential) {
                "Residential suitability scores (0–100) are calculated transparently from listed home specs: BHK layout, kitchen, AC, lift access, furnishing, parking, brokerage transparency, and verified amenities."
            } else {
                "Commercial suitability scores (0–100) are computed transparently from stated building attributes: floor access, elevator availability, power backup/kW load, parking bays, road width/frontage, truck docks, and listed amenities."
            },
            limitationsNote = "Limitations: Reflects verified listing specs & declared locality metadata only. PropSetu never fabricates metro distances, crime indices, pedestrian footfall, or demographic estimates."
        )
    }

    private fun scoreFamilyLivability(p: PropertyEntity, lower: String): SuitabilityAssessment {
        var score = 20
        val positives = mutableListOf<String>()
        val gaps = mutableListOf<String>()

        if (p.category in listOf(PropertyCategory.RESIDENTIAL_FLAT, PropertyCategory.INDEPENDENT_HOUSE, PropertyCategory.STUDIO_APARTMENT)) {
            score += 25; positives.add("Full residential home (${p.category.shortLabel})")
        } else {
            gaps.add("Shared room/hostel layout (${p.category.shortLabel})")
        }
        if (p.hasKitchen || "kitchen" in lower) {
            score += 15; positives.add("Dedicated kitchen available")
        } else {
            gaps.add("Full kitchen not confirmed")
        }
        if (p.liftAvailable || p.floorLabel.contains("ground", true) || "lift" in lower) {
            score += 15; positives.add("Senior & family-friendly access")
        } else {
            gaps.add("Upper floor without confirmed lift")
        }
        if (p.parkingSpaces >= 1) {
            score += 15; positives.add("${p.parkingSpaces} parking slot(s)")
        } else {
            gaps.add("Dedicated parking not listed")
        }
        if (p.bathrooms >= 2 || p.bhkType in listOf(BhkType.BHK_2, BhkType.BHK_3, BhkType.BHK_4_PLUS)) {
            score += 10; positives.add("${p.bhkType.shortLabel} • ${p.bathrooms} Bath")
        }
        return SuitabilityAssessment("Family Home Living", score.coerceIn(0, 100), fitLabelFor(score), positives, gaps)
    }

    private fun scoreWorkingProfessionalFit(p: PropertyEntity, lower: String): SuitabilityAssessment {
        var score = 20
        val positives = mutableListOf<String>()
        val gaps = mutableListOf<String>()

        if (p.furnishingStatus in listOf(FurnishingStatus.FULLY_FURNISHED, FurnishingStatus.SEMI_FURNISHED)) {
            score += 20; positives.add("Move-in ready (${p.furnishingStatus.label})")
        } else {
            gaps.add("Unfurnished — setup cost needed")
        }
        if (p.hasAc || "ac" in lower) {
            score += 15; positives.add("Air conditioning included")
        }
        if (p.powerBackup.isNotBlank() || "backup" in lower || "wi-fi" in lower || "wifi" in lower) {
            score += 20; positives.add("WFH essentials (power backup / Wi-Fi ready)")
        } else {
            gaps.add("Power backup / Wi-Fi readiness not stated")
        }
        if ("zero" in lower || "no brokerage" in lower || "direct" in lower) {
            score += 15; positives.add("Low / zero brokerage move-in")
        }
        if (p.possessionDate.contains("immediate", true)) {
            score += 10; positives.add("Immediate move-in")
        }
        return SuitabilityAssessment("Working Professionals / WFH", score.coerceIn(0, 100), fitLabelFor(score), positives, gaps)
    }

    private fun scoreStudentCoLivingFit(p: PropertyEntity, lower: String): SuitabilityAssessment {
        var score = 20
        val positives = mutableListOf<String>()
        val gaps = mutableListOf<String>()

        if (p.category in listOf(PropertyCategory.PG_COLIVING, PropertyCategory.HOSTEL, PropertyCategory.COLIVING, PropertyCategory.SINGLE_ROOM, PropertyCategory.SHARED_ROOM, PropertyCategory.STUDIO_APARTMENT)) {
            score += 30; positives.add("Flexible single/shared stay (${p.category.shortLabel})")
        } else {
            gaps.add("Whole-home lease commitment")
        }
        if ("meals" in lower || "laundry" in lower || "housekeeping" in lower) {
            score += 20; positives.add("Meals / housekeeping / laundry included")
        }
        if (p.securityDepositInr <= p.monthlyRentInr * 3L) {
            score += 20; positives.add("Pocket-friendly security deposit")
        } else {
            gaps.add("Higher security deposit (${IndiaFormatting.formatInrCompact(p.securityDepositInr)})")
        }
        if ("wi-fi" in lower || "wifi" in lower || "security" in lower) {
            score += 10; positives.add("Wi-Fi & resident security")
        }
        return SuitabilityAssessment("Students & Solo Renters", score.coerceIn(0, 100), fitLabelFor(score), positives, gaps)
    }

    private fun scoreOfficeSuitability(p: PropertyEntity, lower: String): SuitabilityAssessment {
        var score = 20
        val positives = mutableListOf<String>()
        val gaps = mutableListOf<String>()

        if (p.category in listOf(PropertyCategory.OFFICE_SPACE, PropertyCategory.COWORKING, PropertyCategory.COMMERCIAL_BUILDING)) {
            score += 25; positives.add("Commercial office-zoned category (${p.category.shortLabel})")
        } else {
            gaps.add("Category is ${p.category.shortLabel}, verify commercial occupancy permit")
        }
        if (p.liftAvailable || "lift" in lower || "elevator" in lower) {
            score += 15; positives.add("Lift access confirmed")
        } else {
            gaps.add("Lift availability not specified")
        }
        if (p.powerBackup.isNotBlank() || "dg" in lower || "ups" in lower || "backup" in lower) {
            score += 15; positives.add("Power backup (${p.powerBackup.ifBlank { "Listed" }})")
        } else {
            gaps.add("Power backup capacity unconfirmed")
        }
        if (p.parkingSpaces >= 2) {
            score += 15; positives.add("${p.parkingSpaces} parking bays")
        } else {
            gaps.add("Limited parking (${p.parkingSpaces} bays)")
        }
        if (p.furnishingStatus != FurnishingStatus.BARE_SHELL) {
            score += 10; positives.add(p.furnishingStatus.label)
        }
        return SuitabilityAssessment("IT / Corporate Office", score.coerceIn(0, 100), fitLabelFor(score), positives, gaps)
    }

    private fun scoreRetailSuitability(p: PropertyEntity, lower: String, isGround: Boolean): SuitabilityAssessment {
        var score = 15
        val positives = mutableListOf<String>()
        val gaps = mutableListOf<String>()

        if (p.category in listOf(PropertyCategory.RETAIL_SHOP, PropertyCategory.SHOWROOM, PropertyCategory.HOSPITALITY)) {
            score += 25; positives.add("Customer-facing category (${p.category.shortLabel})")
        }
        if (isGround) {
            score += 20; positives.add("Ground/mezzanine walk-in access")
        } else {
            gaps.add("Upper floor (${p.floorLabel}) limits walk-in retail visibility")
        }
        if (p.frontageFt >= 15) {
            score += 20; positives.add("${p.frontageFt} ft stated frontage")
        } else {
            gaps.add("Frontage width not measured or under 15 ft")
        }
        if (p.signagePermitted || "signage" in lower) {
            score += 10; positives.add("Fascia signage permitted")
        }
        if (p.roadWidthFt >= 40 || p.parkingSpaces >= 2) {
            score += 10; positives.add("Customer parking / wide road (${p.roadWidthFt} ft)")
        }
        return SuitabilityAssessment("Retail / Showroom", score.coerceIn(0, 100), fitLabelFor(score), positives, gaps)
    }

    private fun scoreWarehouseSuitability(p: PropertyEntity, lower: String, isGround: Boolean): SuitabilityAssessment {
        var score = 10
        val positives = mutableListOf<String>()
        val gaps = mutableListOf<String>()

        if (p.category in listOf(PropertyCategory.WAREHOUSE, PropertyCategory.INDUSTRIAL_SHED, PropertyCategory.FACTORY)) {
            score += 30; positives.add("Logistics / industrial property type")
        } else {
            gaps.add("Non-industrial category (${p.category.shortLabel})")
        }
        if (p.clearHeightFt >= 18) {
            score += 20; positives.add("${p.clearHeightFt} ft clear eaves height")
        } else {
            gaps.add("Clear height under 18 ft or unstated")
        }
        if (p.loadingDocks > 0 || p.truckAccess.isNotBlank() || "truck" in lower) {
            score += 20; positives.add(p.truckAccess.ifBlank { "${p.loadingDocks} loading docks" })
        } else {
            gaps.add("Truck turning / loading dock details missing")
        }
        if (p.powerLoadKw >= 50 || "hp" in lower) {
            score += 10; positives.add("Industrial power (${p.powerLoadKw} kW)")
        }
        if (isGround || p.carpetAreaSqFt >= 4000) {
            score += 10; positives.add("${p.carpetAreaSqFt} sq.ft. span")
        }
        return SuitabilityAssessment("Warehouse / Logistics", score.coerceIn(0, 100), fitLabelFor(score), positives, gaps)
    }

    private fun scoreClinicSuitability(p: PropertyEntity, lower: String, isGround: Boolean): SuitabilityAssessment {
        var score = 20
        val positives = mutableListOf<String>()
        val gaps = mutableListOf<String>()

        if (p.category == PropertyCategory.HEALTHCARE || isGround || p.liftAvailable) {
            score += 30; positives.add(if (isGround) "Ground access for patients" else "Lift access for patients")
        } else {
            gaps.add("Needs lift or ground-floor patient access")
        }
        if (p.powerBackup.isNotBlank() || "dg" in lower || "transformer" in lower) {
            score += 20; positives.add("Uninterrupted power backup stated")
        } else {
            gaps.add("Backup power details unconfirmed")
        }
        if ("water" in lower || p.waterAvailability.isNotBlank()) {
            score += 15; positives.add("Dedicated water supply")
        }
        if (p.parkingSpaces >= 2 || "ramp" in lower || "ambulance" in lower) {
            score += 15; positives.add("Patient parking / access bays (${p.parkingSpaces})")
        }
        return SuitabilityAssessment("Clinic / Healthcare", score.coerceIn(0, 100), fitLabelFor(score), positives, gaps)
    }

    private fun fitLabelFor(score: Int): String = when {
        score >= 75 -> "Strong Technical Fit"
        score >= 50 -> "Moderate Fit"
        else -> "Limited Fit"
    }

    fun evaluateEnquiryQuality(enquiry: EnquiryEntity): EnquiryQualityAssessment {
        var score = 30
        val signals = mutableListOf<String>()
        if (enquiry.businessName.isNotBlank()) {
            score += 20
            signals.add("Profile / entity named (${enquiry.businessName})")
        }
        if (enquiry.tenantPhone.isNotBlank()) {
            score += 15
            signals.add("Phone shared")
        }
        if (enquiry.message.trim().length >= 35) {
            score += 20
            signals.add("Specific requirement brief")
        }
        if (enquiry.followUpDate.isNotBlank() || enquiry.stage != EnquiryStage.NEW) {
            score += 15
            signals.add("Active follow-up progression")
        }
        val tier = when {
            score >= 75 -> "High Clarity Lead"
            score >= 50 -> "Standard Lead"
            else -> "Needs Qualification"
        }
        return EnquiryQualityAssessment(tierLabel = tier, score = score.coerceIn(0, 100), signals = signals)
    }
}
