package com.example.data.model

enum class UserRole(val label: String, val shortLabel: String) {
    TENANT("Renter / Tenant", "Tenant"),
    OWNER("Property Owner", "Owner"),
    BROKER("Individual Broker", "Broker"),
    AGENCY("Brokerage Agency", "Agency"),
    FLATMATE_SEEKER("Flatmate Seeker", "Flatmate"),
    PG_HOSTEL_OPERATOR("PG & Hostel Operator", "PG Operator"),
    ADMIN("Platform Admin", "Admin")
}

enum class VerificationStatus(val label: String) {
    PENDING("Pending Review"),
    VERIFIED("Verified"),
    REJECTED("Needs Revision")
}

enum class PropertyCategory(val label: String, val shortLabel: String, val group: String) {
    // Residential-first launch categories
    RESIDENTIAL_FLAT("Apartment / Flat", "Flat / Apt", "Residential"),
    INDEPENDENT_HOUSE("Independent House / Villa", "House", "Residential"),
    STUDIO_APARTMENT("Studio Apartment", "Studio", "Residential"),
    SINGLE_ROOM("Single Private Room", "Single Room", "Residential"),
    SHARED_ROOM("Shared Room", "Shared Room", "Residential"),
    FLATMATE_SHARE("Flatmate Room Share", "Flatmate", "Residential"),
    PG_COLIVING("Paying Guest (PG)", "PG", "Residential"),
    HOSTEL("Hostel Accommodation", "Hostel", "Residential"),
    COLIVING("Co-Living Residence", "Co-Living", "Residential"),

    // Commercial vertical (preserved as a separate vertical)
    RETAIL_SHOP("Retail Shop", "Retail", "Retail"),
    SHOWROOM("Showroom", "Showroom", "Retail"),
    OFFICE_SPACE("Office Space", "Office", "Office"),
    COMMERCIAL_BUILDING("Commercial Building", "Building", "Office"),
    WAREHOUSE("Warehouse", "Warehouse", "Industrial"),
    INDUSTRIAL_SHED("Industrial Shed", "Ind. Shed", "Industrial"),
    FACTORY("Factory", "Factory", "Industrial"),
    COWORKING("Coworking Space", "Coworking", "Office"),
    HOSPITALITY("Restaurant & Hospitality", "Hospitality", "Specialty"),
    HEALTHCARE("Clinic & Healthcare", "Healthcare", "Specialty"),
    INSTITUTIONAL("Institutional Commercial", "Institutional", "Specialty");

    val isResidential: Boolean
        get() = group == "Residential"

    val isCommercial: Boolean
        get() = group != "Residential"

    companion object {
        val residentialCategories: List<PropertyCategory> = entries.filter { it.isResidential }
        val homeDiscoveryCategories: List<PropertyCategory> = listOf(
            RESIDENTIAL_FLAT,
            INDEPENDENT_HOUSE,
            STUDIO_APARTMENT,
            SINGLE_ROOM,
            SHARED_ROOM,
            PG_COLIVING,
            HOSTEL,
            COLIVING
        )
        val commercialCategories: List<PropertyCategory> = entries.filter { it.isCommercial }
    }
}

enum class BhkType(val label: String, val shortLabel: String) {
    NOT_APPLICABLE("N/A", "N/A"),
    RK_1("1 RK", "1RK"),
    BHK_1("1 BHK", "1BHK"),
    BHK_2("2 BHK", "2BHK"),
    BHK_3("3 BHK", "3BHK"),
    BHK_4_PLUS("4 BHK+", "4BHK+")
}

enum class OccupancyType(val label: String, val shortLabel: String) {
    ANY("All Residents Welcome", "All Welcome"),
    FAMILY("Families Preferred", "Family"),
    WORKING_PROFESSIONALS("Working Professionals", "Professionals"),
    STUDENTS("Students", "Students"),
    WOMEN_ONLY("Women Residents", "Women"),
    MEN_ONLY("Men Residents", "Men")
}

enum class RoomSharingType(val label: String, val shortLabel: String) {
    ENTIRE_HOME("Entire Home / Unit", "Entire Home"),
    PRIVATE_ROOM("Private Room", "Private Room"),
    TWIN_SHARING("Twin Sharing", "2-Sharing"),
    TRIPLE_SHARING("Triple+ Sharing", "3+ Sharing"),
    NOT_STATED("Not stated", "Not stated")
}

enum class FlatmateIntent(val label: String, val shortLabel: String) {
    LOOKING_FOR_FLATMATE("Looking for a Flatmate", "Need Flatmate"),
    LOOKING_FOR_ROOM("Looking for a Room", "Need Room"),
    REPLACEMENT_TENANT("Looking for a Replacement Tenant", "Replacement"),
    SHARING_PARTNER("Looking for a Sharing Partner", "Sharing Partner")
}

enum class FurnishingStatus(val label: String) {
    NOT_STATED("Not stated"),
    BARE_SHELL("Bare Shell"),
    UNFURNISHED("Unfurnished"),
    SEMI_FURNISHED("Semi-Furnished"),
    FULLY_FURNISHED("Fully Furnished")
}

enum class ListingStatus(val label: String) {
    DRAFT("Draft"),
    PENDING_APPROVAL("Pending Review"),
    ACTIVE("Active"),
    PAUSED("Paused"),
    RENTED("Rented"),
    ARCHIVED("Archived"),
    EXPIRED("Expired")
}

enum class AuthorizationStatus(val label: String) {
    OWNER_AUTHORIZED("Owner Authorized"),
    EXCLUSIVE_MANDATE("Exclusive Mandate"),
    DIRECT_BROKER("Direct Broker Mandate")
}

enum class EnquiryStage(val label: String) {
    NEW("New"),
    CONTACTED("Contacted"),
    INTERESTED("Interested"),
    SITE_VISIT_SCHEDULED("Visit Scheduled"),
    NEGOTIATION("Negotiation"),
    CLOSED("Closed"),
    LOST("Lost")
}

enum class SiteVisitStatus(val label: String) {
    REQUESTED("Requested"),
    CONFIRMED("Confirmed"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled")
}

enum class CollaborationStatus(val label: String) {
    PENDING("Pending"),
    ACCEPTED("Accepted"),
    DECLINED("Declined"),
    COMPLETED("Completed")
}

enum class ReportStatus(val label: String) {
    OPEN("Open"),
    UNDER_REVIEW("Under Review"),
    RESOLVED("Resolved"),
    DISMISSED("Dismissed")
}

enum class PropertySort(val label: String) {
    NEWEST("Newest First"),
    RENT_LOW_HIGH("Rent: Low to High"),
    RENT_HIGH_LOW("Rent: High to Low"),
    AREA_HIGH_LOW("Area: Large to Small")
}

enum class ExploreViewMode(val label: String) {
    GRID("Cards"),
    LIST("List"),
    MAP("Map")
}

enum class ImportSourceType(val label: String) {
    PASTED_TEXT("Copied Ad Text"),
    WHATSAPP_EXPORT("WhatsApp Chat (.txt)"),
    WHATSAPP_ZIP("WhatsApp Export (.zip)"),
    CSV_SPREADSHEET("CSV Spreadsheet (.csv)"),
    EXCEL_SPREADSHEET("Excel Sheet (.xlsx)"),
    IMAGE_BROCHURE("Property Photo / Brochure")
}

enum class ImportRecordStatus(val label: String) {
    EXTRACTED("Needs Review"),
    PRIVATE_DRAFT("Private Draft"),
    PUBLISHED("Published"),
    REJECTED("Discarded")
}

enum class ImportMessageClass(val label: String, val shortLabel: String) {
    PROPERTY_AVAILABLE("Property Available", "Property"),
    TENANT_LOOKING("Tenant Looking", "Tenant Req"),
    FLATMATE_WANTED("Flatmate Wanted", "Flatmate"),
    ROOM_AVAILABLE("Room Available", "Room"),
    PG_HOSTEL_LISTING("PG / Hostel Listing", "PG / Hostel"),
    BROKER_INVENTORY("Broker Inventory", "Broker Inv."),
    IRRELEVANT("Irrelevant Chat", "Irrelevant")
}

enum class HistoricalDataStatus(val label: String) {
    FRESH_CONFIRMED("Confirmed Live"),
    NEEDS_RECONFIRMATION("Needs Re-confirmation"),
    HISTORICAL("Historical Archive")
}

enum class PublishingPermissionStatus(val label: String) {
    UNVERIFIED("Unverified Source"),
    OWNER_OR_BROKER_CONSENT("Authorized & Consented"),
    PRIVATE_REDACTED("Redacted Private Draft")
}

enum class WhatsAppCandidateClass(val label: String, val shortLabel: String) {
    AVAILABLE_PROPERTIES("Available properties", "Available"),
    TENANT_REQUIREMENTS("Tenant requirements", "Tenant Req."),
    FLATMATE_VACANCIES("Flatmate vacancies", "Vacancy"),
    LOOKING_FOR_FLATMATES("Looking for flatmates", "Seeker"),
    PG_AND_HOSTEL("PG and hostel", "PG / Hostel"),
    OTHER_IRRELEVANT("Other / irrelevant", "Irrelevant")
}

enum class CandidateReviewStatus(val label: String) {
    PENDING("Pending"),
    DUPLICATE("Duplicate"),
    REJECTED("Rejected"),
    NEEDS_CONFIRMATION("Needs Confirmation"),
    VERIFIED("Verified")
}

