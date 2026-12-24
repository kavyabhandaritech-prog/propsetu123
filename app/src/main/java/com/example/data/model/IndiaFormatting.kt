package com.example.data.model

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object IndiaGeoData {
    val statesAndUTs: List<String> = listOf(
        "Maharashtra", "Karnataka", "Delhi NCT", "Haryana", "Telangana",
        "Tamil Nadu", "Gujarat", "Uttar Pradesh", "West Bengal", "Rajasthan",
        "Kerala", "Madhya Pradesh", "Punjab", "Odisha", "Andhra Pradesh",
        "Assam", "Bihar", "Chhattisgarh", "Goa", "Himachal Pradesh",
        "Jharkhand", "Uttarakhand", "Chandigarh", "Puducherry",
        "Jammu & Kashmir", "Ladakh", "Andaman & Nicobar", "Dadra & Nagar Haveli and Daman & Diu",
        "Lakshadweep", "Arunachal Pradesh", "Manipur", "Meghalaya",
        "Mizoram", "Nagaland", "Sikkim", "Tripura"
    )

    val majorCities: List<String> = listOf(
        "Mumbai", "Bengaluru", "New Delhi", "Gurugram", "Noida",
        "Pune", "Hyderabad", "Chennai", "Ahmedabad", "Kolkata",
        "Jaipur", "Surat", "Kochi", "Chandigarh", "Indore"
    )

    val cityToState: Map<String, String> = mapOf(
        "Mumbai" to "Maharashtra",
        "Pune" to "Maharashtra",
        "Bengaluru" to "Karnataka",
        "New Delhi" to "Delhi NCT",
        "Gurugram" to "Haryana",
        "Noida" to "Uttar Pradesh",
        "Hyderabad" to "Telangana",
        "Chennai" to "Tamil Nadu",
        "Ahmedabad" to "Gujarat",
        "Surat" to "Gujarat",
        "Kolkata" to "West Bengal",
        "Jaipur" to "Rajasthan",
        "Kochi" to "Kerala",
        "Chandigarh" to "Chandigarh",
        "Indore" to "Madhya Pradesh"
    )
}

object IndiaFormatting {
    private val indianLocale = Locale.Builder().setLanguage("en").setRegion("IN").build()
    private val istZone = TimeZone.getTimeZone("Asia/Kolkata")
    private val numberFormatterLocal = ThreadLocal.withInitial {
        NumberFormat.getNumberInstance(indianLocale)
    }
    private val istDateFormatterLocal = ThreadLocal.withInitial {
        SimpleDateFormat("dd MMM yyyy", indianLocale).apply { timeZone = istZone }
    }
    private val istDateTimeFormatterLocal = ThreadLocal.withInitial {
        SimpleDateFormat("dd MMM, hh:mm a 'IST'", indianLocale).apply { timeZone = istZone }
    }

    fun formatInr(amount: Long): String {
        val formatter = numberFormatterLocal.get() ?: NumberFormat.getNumberInstance(indianLocale)
        return "₹${formatter.format(amount)}"
    }

    fun formatInrCompact(amount: Long): String {
        return when {
            amount >= 10_000_000L -> {
                val cr = amount / 10_000_000.0
                if (cr % 1.0 == 0.0) "₹${cr.toInt()} Cr" else String.format(indianLocale, "₹%.2f Cr", cr)
            }
            amount >= 100_000L -> {
                val lk = amount / 100_000.0
                if (lk % 1.0 == 0.0) "₹${lk.toInt()} L" else String.format(indianLocale, "₹%.2f L", lk)
            }
            amount >= 1_000L -> {
                val k = amount / 1_000.0
                if (k % 1.0 == 0.0) "₹${k.toInt()}K" else String.format(indianLocale, "₹%.1fK", k)
            }
            else -> formatInr(amount)
        }
    }

    fun formatArea(sqFt: Int, showSqMeters: Boolean = false): String {
        val formatter = numberFormatterLocal.get() ?: NumberFormat.getNumberInstance(indianLocale)
        val formattedSqFt = formatter.format(sqFt)
        return if (showSqMeters) {
            val sqM = (sqFt * 0.092903).toInt()
            "$formattedSqFt sq.ft. ($sqM sq.m.)"
        } else {
            "$formattedSqFt sq.ft."
        }
    }

    fun formatIstDate(millis: Long): String {
        val sdf = istDateFormatterLocal.get() ?: SimpleDateFormat("dd MMM yyyy", indianLocale).apply {
            timeZone = istZone
        }
        return sdf.format(Date(millis))
    }

    fun formatIstDateTime(millis: Long): String {
        val sdf = istDateTimeFormatterLocal.get() ?: SimpleDateFormat("dd MMM, hh:mm a 'IST'", indianLocale).apply {
            timeZone = istZone
        }
        return sdf.format(Date(millis))
    }

    fun isValidIndianMobile(raw: String): Boolean {
        val digits = raw.filter { it.isDigit() }
        val normalized = if (digits.length == 12 && digits.startsWith("91")) digits.drop(2) else digits
        return normalized.length == 10 && normalized.first() in '6'..'9'
    }

    fun isValidIndianPinCode(raw: String): Boolean {
        val trimmed = raw.trim()
        return trimmed.length == 6 && trimmed.all { it.isDigit() } && trimmed.first() in '1'..'9'
    }

    enum class FreshnessTier(val label: String) {
        FRESH("Fresh"),
        CONFIRMED("Confirmed"),
        NEEDS_RECONFIRM("Needs Re-confirm")
    }

    fun evaluateFreshness(availabilityConfirmedAt: Long, nowMillis: Long = System.currentTimeMillis()): FreshnessTier {
        val ageDays = ((nowMillis - availabilityConfirmedAt).coerceAtLeast(0L)) / 86_400_000L
        return when {
            ageDays <= 7L -> FreshnessTier.FRESH
            ageDays < 30L -> FreshnessTier.CONFIRMED
            else -> FreshnessTier.NEEDS_RECONFIRM
        }
    }

    fun rentPerSqFt(monthlyRentInr: Long, carpetAreaSqFt: Int): Int {
        if (carpetAreaSqFt <= 0 || monthlyRentInr <= 0L) return 0
        return (monthlyRentInr / carpetAreaSqFt).toInt()
    }

    data class MoveInCostBreakdown(
        val firstMonthRentInr: Long,
        val refundableDepositInr: Long,
        val firstMonthMaintenanceInr: Long,
        val estimatedBrokerageInr: Long?,
        val brokerageSummary: String,
        val isZeroBrokerage: Boolean,
        val totalEstimatedMoveInInr: Long,
        val totalRefundableInr: Long,
        val totalNonRefundableInr: Long
    )

    fun computeMoveInBreakdown(property: PropertyEntity): MoveInCostBreakdown {
        val terms = property.brokerageTerms.trim()
        val lower = terms.lowercase(indianLocale)
        val isZero = lower.contains("zero") || lower.contains("no brokerage") || lower.contains("0 brokerage") || lower.contains("direct owner")
        val estimatedBrokerage: Long? = when {
            isZero -> 0L
            lower.contains("half") || lower.contains("0.5 month") || lower.contains("15 days") -> property.monthlyRentInr / 2L
            lower.contains("1 month") || lower.contains("one month") -> property.monthlyRentInr
            lower.contains("2 month") || lower.contains("two month") -> property.monthlyRentInr * 2L
            else -> {
                val digits = Regex("₹\\s*([0-9,]+)").find(terms)?.groupValues?.getOrNull(1)?.replace(",", "")?.toLongOrNull()
                digits
            }
        }
        val brokerageValue = estimatedBrokerage ?: 0L
        val summary = when {
            isZero -> "Zero Brokerage"
            estimatedBrokerage != null -> "${terms.ifBlank { "Brokerage" }} (est. ${formatInr(estimatedBrokerage)})"
            terms.isNotBlank() -> "$terms (confirm amount)"
            else -> "Confirm with owner / broker"
        }
        val totalNonRefundable = property.monthlyRentInr + property.maintenanceInr + brokerageValue
        return MoveInCostBreakdown(
            firstMonthRentInr = property.monthlyRentInr,
            refundableDepositInr = property.securityDepositInr,
            firstMonthMaintenanceInr = property.maintenanceInr,
            estimatedBrokerageInr = estimatedBrokerage,
            brokerageSummary = summary,
            isZeroBrokerage = isZero,
            totalEstimatedMoveInInr = totalNonRefundable + property.securityDepositInr,
            totalRefundableInr = property.securityDepositInr,
            totalNonRefundableInr = totalNonRefundable
        )
    }

    data class QuickSearchParams(
        val rawQuery: String,
        val city: String = "",
        val pinCode: String = "",
        val category: PropertyCategory? = null,
        val bhk: BhkType? = null,
        val maxRentInr: Long? = null,
        val zeroBrokerageOnly: Boolean = false
    )

    fun parseQuickNaturalSearch(rawQuery: String): QuickSearchParams {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return QuickSearchParams(rawQuery = "")
        val lower = trimmed.lowercase(indianLocale)

        val matchedCity = IndiaGeoData.majorCities.firstOrNull { city ->
            lower.contains(city.lowercase(indianLocale))
        } ?: when {
            "बेंगलुरु" in trimmed || "बैंगलोर" in trimmed || "bangalore" in lower || "blr" in lower -> "Bengaluru"
            "मुंबई" in trimmed || "bombay" in lower -> "Mumbai"
            "पुणे" in trimmed || "poona" in lower -> "Pune"
            "दिल्ली" in trimmed || "delhi" in lower -> "New Delhi"
            "गुड़गांव" in trimmed || "गुरुग्राम" in trimmed || "gurgaon" in lower -> "Gurugram"
            "नोएडा" in trimmed -> "Noida"
            "हैदराबाद" in trimmed -> "Hyderabad"
            "चेन्नई" in trimmed -> "Chennai"
            "अहमदाबाद" in trimmed -> "Ahmedabad"
            "कोलकाता" in trimmed -> "Kolkata"
            "जयपुर" in trimmed -> "Jaipur"
            else -> ""
        }

        val pinCode = Regex("\\b([1-9][0-9]{5})\\b").find(trimmed)?.groupValues?.getOrNull(1).orEmpty()

        val bhk = when {
            Regex("\\b1\\s*rk\\b", RegexOption.IGNORE_CASE).containsMatchIn(lower) -> BhkType.RK_1
            Regex("\\b1\\s*bhk\\b", RegexOption.IGNORE_CASE).containsMatchIn(lower) -> BhkType.BHK_1
            Regex("\\b2\\s*bhk\\b", RegexOption.IGNORE_CASE).containsMatchIn(lower) -> BhkType.BHK_2
            Regex("\\b3\\s*bhk\\b", RegexOption.IGNORE_CASE).containsMatchIn(lower) -> BhkType.BHK_3
            Regex("\\b4\\s*bhk", RegexOption.IGNORE_CASE).containsMatchIn(lower) -> BhkType.BHK_4_PLUS
            else -> null
        }

        val category = when {
            "hostel" in lower || "हॉस्टल" in trimmed -> PropertyCategory.HOSTEL
            Regex("\\bpg\\b").containsMatchIn(lower) || "paying guest" in lower || "पीजी" in trimmed -> PropertyCategory.PG_COLIVING
            "co-living" in lower || "coliving" in lower -> PropertyCategory.COLIVING
            "studio" in lower || "स्टूडियो" in trimmed -> PropertyCategory.STUDIO_APARTMENT
            "independent" in lower || "villa" in lower || "house" in lower || "घर" in trimmed -> PropertyCategory.INDEPENDENT_HOUSE
            "shared room" in lower -> PropertyCategory.SHARED_ROOM
            "single room" in lower || "कमरा" in trimmed || "room" in lower -> PropertyCategory.SINGLE_ROOM
            "office" in lower || "ऑफिस" in trimmed -> PropertyCategory.OFFICE_SPACE
            "shop" in lower || "retail" in lower || "दुकान" in trimmed -> PropertyCategory.RETAIL_SHOP
            "warehouse" in lower || "godown" in lower || "गोदाम" in trimmed -> PropertyCategory.WAREHOUSE
            "flat" in lower || "apartment" in lower || "फ्लैट" in trimmed || bhk != null -> PropertyCategory.RESIDENTIAL_FLAT
            else -> null
        }

        val maxRentInr = run {
            val lakhMatch = Regex("(\\d+(?:\\.\\d+)?)\\s*(?:l|lakh|lakhs|lac|लाख)\\b", RegexOption.IGNORE_CASE).find(lower)
            val kMatch = Regex("(\\d+(?:\\.\\d+)?)\\s*(?:k|thousand|हज़ार|हजार)\\b", RegexOption.IGNORE_CASE).find(lower)
            val numMatch = Regex("(?:under|below|max|upto|up to|₹|rs\\.?|inr)?\\s*(\\d{4,7})\\b", RegexOption.IGNORE_CASE)
                .findAll(lower)
                .mapNotNull { it.groupValues.getOrNull(1)?.toLongOrNull() }
                .firstOrNull { it.toString() != pinCode && it >= 2_000L }
            when {
                lakhMatch != null -> ((lakhMatch.groupValues[1].toDoubleOrNull() ?: 0.0) * 100_000.0).toLong().takeIf { it >= 2_000L }
                kMatch != null -> ((kMatch.groupValues[1].toDoubleOrNull() ?: 0.0) * 1_000.0).toLong().takeIf { it >= 2_000L }
                else -> numMatch
            }
        }

        val zeroBrokerage = "zero brokerage" in lower ||
            "no brokerage" in lower ||
            "0 brokerage" in lower ||
            "direct owner" in lower ||
            "बिना ब्रोकरेज" in trimmed

        return QuickSearchParams(
            rawQuery = trimmed,
            city = matchedCity,
            pinCode = pinCode,
            category = category,
            bhk = bhk,
            maxRentInr = maxRentInr,
            zeroBrokerageOnly = zeroBrokerage
        )
    }
}

