package com.example.data.local

import androidx.room.TypeConverter
import com.example.data.model.AuthorizationStatus
import com.example.data.model.BhkType
import com.example.data.model.CollaborationStatus
import com.example.data.model.EnquiryStage
import com.example.data.model.FlatmateIntent
import com.example.data.model.FurnishingStatus
import com.example.data.model.HistoricalDataStatus
import com.example.data.model.ImportMessageClass
import com.example.data.model.ImportRecordStatus
import com.example.data.model.ImportSourceType
import com.example.data.model.ListingStatus
import com.example.data.model.OccupancyType
import com.example.data.model.PropertyCategory
import com.example.data.model.PublishingPermissionStatus
import com.example.data.model.ReportStatus
import com.example.data.model.RoomSharingType
import com.example.data.model.SiteVisitStatus
import com.example.data.model.UserRole
import com.example.data.model.VerificationStatus

class VyaparConverters {
    @TypeConverter fun fromUserRole(v: UserRole): String = v.name
    @TypeConverter fun toUserRole(v: String): UserRole =
        enumValues<UserRole>().firstOrNull { it.name == v } ?: UserRole.TENANT

    @TypeConverter fun fromVerification(v: VerificationStatus): String = v.name
    @TypeConverter fun toVerification(v: String): VerificationStatus =
        enumValues<VerificationStatus>().firstOrNull { it.name == v } ?: VerificationStatus.PENDING

    @TypeConverter fun fromCategory(v: PropertyCategory): String = v.name
    @TypeConverter fun toCategory(v: String): PropertyCategory =
        enumValues<PropertyCategory>().firstOrNull { it.name == v } ?: PropertyCategory.RESIDENTIAL_FLAT

    @TypeConverter fun fromBhkType(v: BhkType): String = v.name
    @TypeConverter fun toBhkType(v: String): BhkType =
        enumValues<BhkType>().firstOrNull { it.name == v } ?: BhkType.NOT_APPLICABLE

    @TypeConverter fun fromOccupancyType(v: OccupancyType): String = v.name
    @TypeConverter fun toOccupancyType(v: String): OccupancyType =
        enumValues<OccupancyType>().firstOrNull { it.name == v } ?: OccupancyType.ANY

    @TypeConverter fun fromRoomSharingType(v: RoomSharingType): String = v.name
    @TypeConverter fun toRoomSharingType(v: String): RoomSharingType =
        enumValues<RoomSharingType>().firstOrNull { it.name == v } ?: RoomSharingType.ENTIRE_HOME

    @TypeConverter fun fromFlatmateIntent(v: FlatmateIntent): String = v.name
    @TypeConverter fun toFlatmateIntent(v: String): FlatmateIntent =
        enumValues<FlatmateIntent>().firstOrNull { it.name == v } ?: FlatmateIntent.LOOKING_FOR_FLATMATE

    @TypeConverter fun fromFurnishing(v: FurnishingStatus): String = v.name
    @TypeConverter fun toFurnishing(v: String): FurnishingStatus =
        enumValues<FurnishingStatus>().firstOrNull { it.name == v } ?: FurnishingStatus.UNFURNISHED

    @TypeConverter fun fromListingStatus(v: ListingStatus): String = v.name
    @TypeConverter fun toListingStatus(v: String): ListingStatus =
        enumValues<ListingStatus>().firstOrNull { it.name == v } ?: ListingStatus.ACTIVE

    @TypeConverter fun fromAuthorization(v: AuthorizationStatus): String = v.name
    @TypeConverter fun toAuthorization(v: String): AuthorizationStatus =
        enumValues<AuthorizationStatus>().firstOrNull { it.name == v } ?: AuthorizationStatus.OWNER_AUTHORIZED

    @TypeConverter fun fromEnquiryStage(v: EnquiryStage): String = v.name
    @TypeConverter fun toEnquiryStage(v: String): EnquiryStage =
        enumValues<EnquiryStage>().firstOrNull { it.name == v } ?: EnquiryStage.NEW

    @TypeConverter fun fromVisitStatus(v: SiteVisitStatus): String = v.name
    @TypeConverter fun toVisitStatus(v: String): SiteVisitStatus =
        enumValues<SiteVisitStatus>().firstOrNull { it.name == v } ?: SiteVisitStatus.REQUESTED

    @TypeConverter fun fromCollabStatus(v: CollaborationStatus): String = v.name
    @TypeConverter fun toCollabStatus(v: String): CollaborationStatus =
        enumValues<CollaborationStatus>().firstOrNull { it.name == v } ?: CollaborationStatus.PENDING

    @TypeConverter fun fromReportStatus(v: ReportStatus): String = v.name
    @TypeConverter fun toReportStatus(v: String): ReportStatus =
        enumValues<ReportStatus>().firstOrNull { it.name == v } ?: ReportStatus.OPEN

    @TypeConverter fun fromImportSourceType(v: ImportSourceType): String = v.name
    @TypeConverter fun toImportSourceType(v: String): ImportSourceType =
        enumValues<ImportSourceType>().firstOrNull { it.name == v } ?: ImportSourceType.PASTED_TEXT

    @TypeConverter fun fromImportRecordStatus(v: ImportRecordStatus): String = v.name
    @TypeConverter fun toImportRecordStatus(v: String): ImportRecordStatus =
        enumValues<ImportRecordStatus>().firstOrNull { it.name == v } ?: ImportRecordStatus.EXTRACTED

    @TypeConverter fun fromImportMessageClass(v: ImportMessageClass): String = v.name
    @TypeConverter fun toImportMessageClass(v: String): ImportMessageClass =
        enumValues<ImportMessageClass>().firstOrNull { it.name == v } ?: ImportMessageClass.PROPERTY_AVAILABLE

    @TypeConverter fun fromHistoricalStatus(v: HistoricalDataStatus): String = v.name
    @TypeConverter fun toHistoricalStatus(v: String): HistoricalDataStatus =
        enumValues<HistoricalDataStatus>().firstOrNull { it.name == v } ?: HistoricalDataStatus.FRESH_CONFIRMED

    @TypeConverter fun fromPublishingPermission(v: PublishingPermissionStatus): String = v.name
    @TypeConverter fun toPublishingPermission(v: String): PublishingPermissionStatus =
        enumValues<PublishingPermissionStatus>().firstOrNull { it.name == v } ?: PublishingPermissionStatus.UNVERIFIED

    @TypeConverter fun fromWhatsAppCandidateClass(v: com.example.data.model.WhatsAppCandidateClass): String = v.name
    @TypeConverter fun toWhatsAppCandidateClass(v: String): com.example.data.model.WhatsAppCandidateClass =
        enumValues<com.example.data.model.WhatsAppCandidateClass>().firstOrNull { it.name == v }
            ?: com.example.data.model.WhatsAppCandidateClass.OTHER_IRRELEVANT

    @TypeConverter fun fromCandidateReviewStatus(v: com.example.data.model.CandidateReviewStatus): String = v.name
    @TypeConverter fun toCandidateReviewStatus(v: String): com.example.data.model.CandidateReviewStatus =
        enumValues<com.example.data.model.CandidateReviewStatus>().firstOrNull { it.name == v }
            ?: com.example.data.model.CandidateReviewStatus.PENDING
}
