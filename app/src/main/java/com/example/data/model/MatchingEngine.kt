package com.example.data.model

data class PropertyMatchResult(
    val property: PropertyEntity,
    val requirement: TenantRequirementEntity,
    val matchPercentage: Int,
    val criteriaBreakdown: List<MatchCriterion>,
    val matchedCityTarget: String = ""
)

data class MatchCriterion(
    val label: String,
    val matched: Boolean,
    val pointsEarned: Int,
    val maxPoints: Int,
    val detail: String
)

data class FlatmateCompatibilityResult(
    val listing: FlatmateListingEntity,
    val compatibilityPercentage: Int,
    val highlights: List<String>,
    val cautionNotes: List<String>
)

object MatchingEngine {
    fun scorePropertyAgainstRequirement(
        property: PropertyEntity,
        req: TenantRequirementEntity,
        nowMs: Long = System.currentTimeMillis()
    ): PropertyMatchResult {
        val expansionTargets = if (req.expansionMode && req.multiCityPlanJson.isNotBlank()) {
            CityExpansionPlanCodec.decode(req.multiCityPlanJson)
        } else {
            emptyList()
        }

        if (expansionTargets.isNotEmpty()) {
            val matchingTarget = expansionTargets.firstOrNull {
                it.city.equals(property.city, ignoreCase = true)
            }
            if (matchingTarget != null) {
                return scoreAgainstSpec(
                    property = property,
                    req = req,
                    targetCity = matchingTarget.city,
                    targetLocalities = matchingTarget.localities,
                    minBudget = req.minBudgetInr.coerceAtMost(matchingTarget.maxBudgetInr),
                    maxBudget = matchingTarget.maxBudgetInr,
                    minArea = matchingTarget.minAreaSqFt,
                    maxArea = matchingTarget.maxAreaSqFt,
                    matchedCityTarget = matchingTarget.city,
                    nowMs = nowMs
                )
            }
        }

        return scoreAgainstSpec(
            property = property,
            req = req,
            targetCity = req.city,
            targetLocalities = req.preferredLocalities,
            minBudget = req.minBudgetInr,
            maxBudget = req.maxBudgetInr,
            minArea = req.minAreaSqFt,
            maxArea = req.maxAreaSqFt,
            matchedCityTarget = if (req.expansionMode) "${req.city} (Primary)" else "",
            nowMs = nowMs
        )
    }

    private fun scoreAgainstSpec(
        property: PropertyEntity,
        req: TenantRequirementEntity,
        targetCity: String,
        targetLocalities: String,
        minBudget: Long,
        maxBudget: Long,
        minArea: Int,
        maxArea: Int,
        matchedCityTarget: String,
        nowMs: Long
    ): PropertyMatchResult {
        val criteria = mutableListOf<MatchCriterion>()

        // 1. Category / BHK (25 pts)
        val catMatched = property.category == req.category
        val catSimilar = !catMatched && property.category.group == req.category.group
        val bhkMatched = !property.category.isResidential ||
            req.bhkPreference == BhkType.NOT_APPLICABLE ||
            property.bhkType == req.bhkPreference
        val catPts = when {
            catMatched && bhkMatched -> 25
            catMatched -> 19
            catSimilar && bhkMatched -> 15
            catSimilar -> 10
            else -> 0
        }
        criteria.add(
            MatchCriterion(
                label = if (req.category.isResidential) "Home Type & BHK" else "Space Category",
                matched = catMatched && bhkMatched,
                pointsEarned = catPts,
                maxPoints = 25,
                detail = if (property.category.isResidential && property.bhkType != BhkType.NOT_APPLICABLE) {
                    "${property.bhkType.shortLabel} ${property.category.shortLabel}"
                } else if (catMatched) {
                    "Exact match (${property.category.label})"
                } else if (catSimilar) {
                    "Same segment (${property.category.label})"
                } else {
                    "Different category (${property.category.label})"
                }
            )
        )

        // 2. City & Locality (25 pts)
        val cityMatch = property.city.equals(targetCity, ignoreCase = true)
        val locTokens = targetLocalities.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val localityMatch = cityMatch && (locTokens.isEmpty() || locTokens.any {
            property.locality.contains(it, ignoreCase = true)
        })
        val geoPts = when {
            localityMatch -> 25
            cityMatch -> 18
            else -> 0
        }
        criteria.add(
            MatchCriterion(
                label = "Location",
                matched = cityMatch,
                pointsEarned = geoPts,
                maxPoints = 25,
                detail = when {
                    localityMatch -> "City & preferred locality (${property.locality}, ${property.city})"
                    cityMatch -> "City match (${property.city})"
                    else -> "Outside $targetCity (${property.city})"
                }
            )
        )

        // 3. Monthly Rent Budget & Brokerage (20 pts)
        val rent = property.monthlyRentInr
        val effectiveMinB = minBudget.coerceAtLeast(1L)
        val effectiveMaxB = maxBudget.coerceAtLeast(effectiveMinB)
        val withinBudget = rent in effectiveMinB..effectiveMaxB
        val nearBudget = !withinBudget && rent <= (effectiveMaxB * 1.15).toLong() && rent >= (effectiveMinB * 0.85).toLong()
        val zeroBrokOk = !req.zeroBrokerageOnly || property.brokerageTerms.contains("zero", ignoreCase = true) ||
            property.brokerageTerms.contains("no brokerage", ignoreCase = true)
        val budgetPts = when {
            withinBudget && zeroBrokOk -> 20
            withinBudget -> 15
            nearBudget -> 10
            else -> 0
        }
        criteria.add(
            MatchCriterion(
                label = "Rent & Brokerage",
                matched = withinBudget && zeroBrokOk,
                pointsEarned = budgetPts,
                maxPoints = 20,
                detail = when {
                    withinBudget && zeroBrokOk -> "Within ${IndiaFormatting.formatInrCompact(effectiveMinB)}–${IndiaFormatting.formatInrCompact(effectiveMaxB)} • ${property.brokerageTerms.ifBlank { "Standard" }}"
                    withinBudget -> "Within budget, check brokerage (${property.brokerageTerms})"
                    nearBudget -> "Within ±15% of budget (${IndiaFormatting.formatInrCompact(rent)})"
                    else -> "Outside budget (${IndiaFormatting.formatInrCompact(rent)})"
                }
            )
        )

        // 4. Carpet Area (15 pts)
        val area = property.carpetAreaSqFt
        val effectiveMinA = minArea.coerceAtLeast(1)
        val effectiveMaxA = maxArea.coerceAtLeast(effectiveMinA)
        val withinArea = area in effectiveMinA..effectiveMaxA
        val nearArea = !withinArea && area <= (effectiveMaxA * 1.15).toInt() && area >= (effectiveMinA * 0.85).toInt()
        val areaPts = when {
            withinArea -> 15
            nearArea -> 8
            else -> 0
        }
        criteria.add(
            MatchCriterion(
                label = "Carpet Area",
                matched = withinArea,
                pointsEarned = areaPts,
                maxPoints = 15,
                detail = when {
                    withinArea -> "Fits $effectiveMinA–$effectiveMaxA sq.ft. ($area sq.ft.)"
                    nearArea -> "Within ±15% of required area ($area sq.ft.)"
                    else -> "Outside area range ($area sq.ft.)"
                }
            )
        )

        // 5. Availability & Freshness (15 pts)
        val freshness = IndiaFormatting.evaluateFreshness(property.availabilityConfirmedAt, nowMs)
        val isActive = property.listingStatus == ListingStatus.ACTIVE &&
            property.historicalStatus != HistoricalDataStatus.HISTORICAL
        val immediateOk = !req.possessionTimeline.contains("Immediate", ignoreCase = true) ||
            property.possessionDate.contains("Immediate", ignoreCase = true)
        val availMatched = isActive && freshness == IndiaFormatting.FreshnessTier.FRESH && immediateOk
        val availPts = when {
            availMatched -> 15
            isActive && freshness != IndiaFormatting.FreshnessTier.NEEDS_RECONFIRM -> 10
            isActive -> 5
            else -> 0
        }
        criteria.add(
            MatchCriterion(
                label = "Availability",
                matched = availPts >= 10,
                pointsEarned = availPts,
                maxPoints = 15,
                detail = "${freshness.label} • Move-in: ${property.possessionDate}"
            )
        )

        val total = criteria.sumOf { it.pointsEarned }.coerceIn(0, 100)
        return PropertyMatchResult(
            property = property,
            requirement = req,
            matchPercentage = total,
            criteriaBreakdown = criteria,
            matchedCityTarget = matchedCityTarget
        )
    }

    fun matchPropertiesForRequirement(
        properties: List<PropertyEntity>,
        req: TenantRequirementEntity
    ): List<PropertyMatchResult> {
        return properties
            .filter {
                it.listingStatus == ListingStatus.ACTIVE &&
                    it.historicalStatus != HistoricalDataStatus.HISTORICAL
            }
            .map { scorePropertyAgainstRequirement(it, req) }
            .filter { it.matchPercentage >= 40 }
            .sortedByDescending { it.matchPercentage }
    }

    fun matchRequirementsForProperty(
        property: PropertyEntity,
        requirements: List<TenantRequirementEntity>
    ): List<PropertyMatchResult> {
        return requirements
            .filter { it.status == "OPEN" }
            .map { scorePropertyAgainstRequirement(property, it) }
            .filter { it.matchPercentage >= 45 }
            .sortedByDescending { it.matchPercentage }
    }

    fun scoreFlatmateCompatibility(
        candidate: FlatmateListingEntity,
        targetCity: String,
        targetLocality: String,
        maxBudgetInr: Long,
        preferredRoomType: RoomSharingType?,
        preferredOccupancy: OccupancyType?,
        lifestyleKeywords: String
    ): FlatmateCompatibilityResult {
        var score = 0
        val highlights = mutableListOf<String>()
        val cautions = mutableListOf<String>()

        if (candidate.city.equals(targetCity, ignoreCase = true) || targetCity.equals("All Cities", ignoreCase = true)) {
            score += 25
            val locMatched = targetLocality.isBlank() || candidate.locality.contains(targetLocality.trim(), ignoreCase = true)
            if (locMatched && targetLocality.isNotBlank()) {
                score += 15
                highlights.add("Same preferred locality (${candidate.locality})")
            } else {
                highlights.add("Located in ${candidate.city} (${candidate.locality})")
            }
        } else {
            cautions.add("In ${candidate.city}, outside target $targetCity")
        }

        if (maxBudgetInr <= 0L || candidate.rentPerPersonInr <= maxBudgetInr) {
            score += 25
            highlights.add("Within budget (${IndiaFormatting.formatInrCompact(candidate.rentPerPersonInr)}/person)")
        } else if (candidate.rentPerPersonInr <= (maxBudgetInr * 1.15).toLong()) {
            score += 12
            cautions.add("Slightly above target budget (${IndiaFormatting.formatInrCompact(candidate.rentPerPersonInr)})")
        } else {
            cautions.add("Above target budget (${IndiaFormatting.formatInrCompact(candidate.rentPerPersonInr)})")
        }

        if (preferredRoomType == null || candidate.roomType == preferredRoomType) {
            score += 15
            highlights.add("${candidate.roomType.label} (${candidate.bhkConfiguration.shortLabel})")
        } else {
            cautions.add("Room format is ${candidate.roomType.label}")
        }

        if (preferredOccupancy == null || preferredOccupancy == OccupancyType.ANY ||
            candidate.occupancyType == OccupancyType.ANY || candidate.occupancyType == preferredOccupancy
        ) {
            score += 10
            highlights.add("Fit: ${candidate.occupancyType.shortLabel}")
        } else {
            cautions.add("Listed for: ${candidate.occupancyType.shortLabel}")
        }

        val tokens = lifestyleKeywords.split(",", " ").map { it.trim().lowercase() }.filter { it.length >= 3 }
        val haystack = "${candidate.lifestylePreferences} ${candidate.houseRules} ${candidate.amenitiesCsv}".lowercase()
        val matchedTraits = tokens.filter { it in haystack }
        if (matchedTraits.isNotEmpty()) {
            score += 10
            highlights.add("Routine match: ${matchedTraits.take(3).joinToString(", ")}")
        } else {
            score += 5
        }

        return FlatmateCompatibilityResult(
            listing = candidate,
            compatibilityPercentage = score.coerceIn(0, 100),
            highlights = highlights,
            cautionNotes = cautions
        )
    }
}
