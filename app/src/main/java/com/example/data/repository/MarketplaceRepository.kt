package com.example.data.repository

import com.example.data.local.VyaparDao
import com.example.data.model.AgencyEntity
import com.example.data.model.AuditLogEntity
import com.example.data.model.BrokerCollaborationEntity
import com.example.data.model.CollaborationStatus
import com.example.data.model.EnquiryEntity
import com.example.data.model.EnquiryStage
import com.example.data.model.FlatmateListingEntity
import com.example.data.model.HistoricalDataStatus
import com.example.data.model.ImportBatchEntity
import com.example.data.model.ImportRecordStatus
import com.example.data.model.IndiaFormatting
import com.example.data.model.LeaseRecordEntity
import com.example.data.model.ListingStatus
import com.example.data.model.MatchingEngine
import com.example.data.model.NotificationEntity
import com.example.data.model.PropertyEntity
import com.example.data.model.PropertyImportRecordEntity
import com.example.data.model.PropertyMediaEntity
import com.example.data.model.PropertyPassportEventEntity
import com.example.data.model.RecentlyViewedEntity
import com.example.data.model.ReportEntity
import com.example.data.model.ReportStatus
import com.example.data.model.SavedPropertyEntity
import com.example.data.model.SavedSearchEntity
import com.example.data.model.SiteVisitEntity
import com.example.data.model.SiteVisitStatus
import com.example.data.model.TenantRequirementEntity
import com.example.data.model.UserProfileEntity
import com.example.data.model.VerificationRecordEntity
import com.example.data.model.VerificationStatus
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import kotlin.math.abs

class MarketplaceRepository(private val dao: VyaparDao) {
    val allUsers: Flow<List<UserProfileEntity>> = dao.observeAllUsers()
    val allAgencies: Flow<List<AgencyEntity>> = dao.observeAllAgencies()
    val allProperties: Flow<List<PropertyEntity>> = dao.observeAllProperties()
    val allFlatmates: Flow<List<FlatmateListingEntity>> = dao.observeAllFlatmates()
    val allRequirements: Flow<List<TenantRequirementEntity>> = dao.observeAllRequirements()
    val allEnquiries: Flow<List<EnquiryEntity>> = dao.observeAllEnquiries()
    val allSiteVisits: Flow<List<SiteVisitEntity>> = dao.observeAllSiteVisits()
    val allCollaborations: Flow<List<BrokerCollaborationEntity>> = dao.observeAllCollaborations()
    val allReports: Flow<List<ReportEntity>> = dao.observeAllReports()
    val allImportBatches: Flow<List<ImportBatchEntity>> = dao.observeAllImportBatches()
    val allImportRecords: Flow<List<PropertyImportRecordEntity>> = dao.observeAllImportRecords()
    val allPassportEvents: Flow<List<PropertyPassportEventEntity>> = dao.observeAllPassportEvents()
    val allLeaseRecords: Flow<List<LeaseRecordEntity>> = dao.observeAllLeaseRecords()
    val allPropertyMedia: Flow<List<PropertyMediaEntity>> = dao.observeAllPropertyMedia()
    val allVerificationRecords: Flow<List<VerificationRecordEntity>> = dao.observeAllVerificationRecords()
    val allAuditLogs: Flow<List<AuditLogEntity>> = dao.observeAllAuditLogs()

    fun observeUser(userId: String): Flow<UserProfileEntity?> = dao.observeUser(userId)
    fun observeProperty(propertyId: String): Flow<PropertyEntity?> = dao.observeProperty(propertyId)
    fun observeFlatmate(flatmateId: String): Flow<FlatmateListingEntity?> = dao.observeFlatmate(flatmateId)
    fun observePassportEventsForProperty(propertyId: String): Flow<List<PropertyPassportEventEntity>> =
        dao.observePassportEventsForProperty(propertyId)
    fun observeSavedPropertyIds(userId: String): Flow<List<String>> = dao.observeSavedPropertyIds(userId)
    fun observeSavedSearches(userId: String): Flow<List<SavedSearchEntity>> = dao.observeSavedSearches(userId)
    fun observeRecentlyViewedIds(userId: String): Flow<List<String>> = dao.observeRecentlyViewedIds(userId)
    fun observeNotifications(userId: String): Flow<List<NotificationEntity>> = dao.observeNotificationsForUser(userId)

    suspend fun getAllImportRecordsOnce(): List<PropertyImportRecordEntity> = dao.getAllImportRecordsOnce()

    suspend fun registerOrUpdateUser(user: UserProfileEntity) {
        dao.upsertUser(user)
    }

    suspend fun syncEnvironmentFixtures(environment: com.example.config.AppDataEnvironment) {
        com.example.config.BuildEnvironmentBridge.syncTestFixturesForEnvironment(dao, environment)
    }

    suspend fun purgeLocalTestFixtures() {
        dao.deletePropertiesWithIdPrefix("test_%")
        dao.deleteFlatmatesWithIdPrefix("test_%")
    }

    suspend fun upsertAgency(agency: AgencyEntity) {
        dao.upsertAgency(agency)
    }

    suspend fun findPotentialDuplicates(candidate: PropertyEntity): List<PropertyEntity> {
        val existing = dao.getAllPropertiesOnce()
        return existing.filter { other ->
            other.id != candidate.id &&
                other.listingStatus != ListingStatus.ARCHIVED &&
                other.city.equals(candidate.city, ignoreCase = true) &&
                other.locality.equals(candidate.locality, ignoreCase = true) &&
                other.category == candidate.category &&
                abs(other.carpetAreaSqFt - candidate.carpetAreaSqFt) <= (candidate.carpetAreaSqFt * 0.10).toInt().coerceAtLeast(60) &&
                abs(other.monthlyRentInr - candidate.monthlyRentInr) <= (candidate.monthlyRentInr * 0.10).toLong().coerceAtLeast(2500L)
        }
    }

    suspend fun savePropertyListing(property: PropertyEntity): Boolean {
        val duplicates = findPotentialDuplicates(property)
        // Strict historical guardrail: HISTORICAL properties can NEVER silently go ACTIVE
        val safeStatus = if (property.historicalStatus == HistoricalDataStatus.HISTORICAL &&
            property.listingStatus == ListingStatus.ACTIVE
        ) {
            ListingStatus.ARCHIVED
        } else {
            property.listingStatus
        }
        val finalProperty = property.copy(
            listingStatus = safeStatus,
            isDuplicateFlagged = duplicates.isNotEmpty(),
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertProperty(finalProperty)
        dao.insertPassportEvent(
            PropertyPassportEventEntity(
                id = "pp_${UUID.randomUUID().toString().take(8)}",
                propertyId = finalProperty.id,
                eventType = if (duplicates.isNotEmpty()) "DUPLICATE_CHECK" else "CREATED",
                title = "Listing Saved (${finalProperty.listingStatus.label})",
                detail = if (duplicates.isNotEmpty()) {
                    "Flagged for duplicate review against ${duplicates.size} nearby listing(s). Mandate: ${finalProperty.authorizationStatus.label}."
                } else {
                    "Rent ${IndiaFormatting.formatInrCompact(finalProperty.monthlyRentInr)}/mo • Area ${finalProperty.carpetAreaSqFt} sq.ft. • Mandate: ${finalProperty.authorizationStatus.label}."
                },
                actorName = finalProperty.brokerName.ifBlank { "Owner / Broker" }
            )
        )
        if (finalProperty.listingStatus == ListingStatus.ACTIVE &&
            finalProperty.historicalStatus != HistoricalDataStatus.HISTORICAL
        ) {
            dao.insertNotification(
                NotificationEntity(
                    id = "notif_${UUID.randomUUID()}",
                    userId = "ALL",
                    title = "New Rental Listing",
                    message = "${finalProperty.title} in ${finalProperty.locality}, ${finalProperty.city} is now live.",
                    category = "LISTING",
                    relatedId = finalProperty.id
                )
            )
        }
        return duplicates.isNotEmpty()
    }

    suspend fun updateListingStatus(property: PropertyEntity, status: ListingStatus) {
        val now = System.currentTimeMillis()
        val nextHistorical = if (status == ListingStatus.ACTIVE &&
            property.historicalStatus == HistoricalDataStatus.HISTORICAL
        ) {
            property.historicalStatus
        } else {
            property.historicalStatus
        }
        val safeStatus = if (nextHistorical == HistoricalDataStatus.HISTORICAL && status == ListingStatus.ACTIVE) {
            ListingStatus.PENDING_APPROVAL
        } else {
            status
        }
        dao.upsertProperty(
            property.copy(
                listingStatus = safeStatus,
                availabilityConfirmedAt = if (safeStatus == ListingStatus.ACTIVE) now else property.availabilityConfirmedAt,
                updatedAt = now
            )
        )
        dao.insertPassportEvent(
            PropertyPassportEventEntity(
                id = "pp_${UUID.randomUUID().toString().take(8)}",
                propertyId = property.id,
                eventType = "STATUS_CHANGE",
                title = "Status Changed to ${safeStatus.label}",
                detail = "Listing transitioned from ${property.listingStatus.label} to ${safeStatus.label}.",
                actorName = property.brokerName.ifBlank { "Owner / Broker" },
                createdAt = now
            )
        )
    }

    suspend fun deleteProperty(propertyId: String) {
        dao.deletePropertyById(propertyId)
    }

    suspend fun confirmListingAvailability(property: PropertyEntity) {
        confirmAvailabilityWithAudit(
            property = property,
            actorName = property.brokerName.ifBlank { "Owner / Broker" },
            note = "Owner/Broker confirmed live availability; freshness timer reset."
        )
    }

    suspend fun confirmAvailabilityWithAudit(
        property: PropertyEntity,
        actorName: String,
        note: String
    ) {
        val now = System.currentTimeMillis()
        val nextStatus = when (property.listingStatus) {
            ListingStatus.EXPIRED, ListingStatus.ARCHIVED, ListingStatus.PENDING_APPROVAL -> ListingStatus.ACTIVE
            else -> property.listingStatus
        }
        dao.upsertProperty(
            property.copy(
                listingStatus = nextStatus,
                historicalStatus = HistoricalDataStatus.FRESH_CONFIRMED,
                availabilityConfirmedAt = now,
                lastAvailabilityConfirmationNote = note.ifBlank { "Confirmed live by $actorName" },
                updatedAt = now
            )
        )
        dao.insertPassportEvent(
            PropertyPassportEventEntity(
                id = "pp_${UUID.randomUUID().toString().take(8)}",
                propertyId = property.id,
                eventType = "AVAILABILITY_CONFIRMED",
                title = "Fresh Availability Confirmed",
                detail = note.ifBlank { "Confirmed active rental availability by $actorName; freshness timer reset." },
                actorName = actorName,
                createdAt = now
            )
        )
        dao.insertAuditLog(
            AuditLogEntity(
                id = "audit_${UUID.randomUUID().toString().take(8)}",
                actorUserId = property.ownerUserId,
                actorName = actorName,
                actorRole = "OWNER_BROKER",
                action = "AVAILABILITY_RECONFIRMED",
                targetType = "PROPERTY",
                targetId = property.id,
                detail = "Confirmed availability for ${property.title}: $note",
                createdAt = now
            )
        )
    }

    suspend fun saveFlatmateListing(flatmate: FlatmateListingEntity) {
        dao.upsertFlatmate(flatmate.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateFlatmateStatus(flatmate: FlatmateListingEntity, status: ListingStatus) {
        dao.upsertFlatmate(flatmate.copy(status = status, updatedAt = System.currentTimeMillis()))
    }

    suspend fun savePropertyMedia(media: List<PropertyMediaEntity>) {
        if (media.isNotEmpty()) dao.insertPropertyMedia(media)
    }

    suspend fun saveVerificationRecord(record: VerificationRecordEntity) {
        dao.insertVerificationRecord(record)
    }

    suspend fun recordAuditLog(log: AuditLogEntity) {
        dao.insertAuditLog(log)
    }

    suspend fun recordPropertyView(userId: String, propertyId: String) {
        dao.incrementPropertyViews(propertyId)
        dao.recordRecentlyViewed(RecentlyViewedEntity(userId = userId, propertyId = propertyId))
    }

    suspend fun toggleSaveProperty(userId: String, propertyId: String, currentlySaved: Boolean) {
        if (currentlySaved) {
            dao.unsaveProperty(userId, propertyId)
        } else {
            dao.saveProperty(SavedPropertyEntity(userId = userId, propertyId = propertyId))
        }
    }

    suspend fun saveSearch(search: SavedSearchEntity) {
        dao.upsertSavedSearch(search)
    }

    suspend fun deleteSavedSearch(searchId: String) {
        dao.deleteSavedSearch(searchId)
    }

    suspend fun postTenantRequirement(req: TenantRequirementEntity): Int {
        dao.upsertRequirement(req)
        val props = dao.getAllPropertiesOnce()
        val matches = MatchingEngine.matchPropertiesForRequirement(props, req)
        if (matches.isNotEmpty()) {
            dao.insertNotification(
                NotificationEntity(
                    id = "notif_${UUID.randomUUID()}",
                    userId = req.tenantUserId,
                    title = "${matches.size} Matching Properties Found",
                    message = "Top match: ${matches.first().property.title} (${matches.first().matchPercentage}% match).",
                    category = "MATCH",
                    relatedId = matches.first().property.id
                )
            )
            matches.take(5).forEach { match ->
                val cityContext = match.matchedCityTarget.ifBlank { req.city }
                dao.insertNotification(
                    NotificationEntity(
                        id = "notif_${UUID.randomUUID()}",
                        userId = match.property.ownerUserId,
                        title = "New Tenant Requirement Match (${match.matchPercentage}%)",
                        message = "${req.category.label} needed in $cityContext (${match.property.locality}).",
                        category = "REQUIREMENT",
                        relatedId = req.id
                    )
                )
            }
        }
        return matches.size
    }

    suspend fun submitEnquiry(enquiry: EnquiryEntity) {
        dao.upsertEnquiry(enquiry)
        dao.insertNotification(
            NotificationEntity(
                id = "notif_${UUID.randomUUID()}",
                userId = enquiry.brokerUserId,
                title = "New Property Enquiry",
                message = "${enquiry.tenantName} enquired about ${enquiry.propertyTitle}.",
                category = "ENQUIRY",
                relatedId = enquiry.id
            )
        )
    }

    suspend fun updateEnquiryCrm(
        enquiry: EnquiryEntity,
        stage: EnquiryStage,
        followUpDate: String,
        internalNotes: String
    ) {
        dao.upsertEnquiry(
            enquiry.copy(
                stage = stage,
                followUpDate = followUpDate,
                internalNotes = internalNotes,
                updatedAt = System.currentTimeMillis()
            )
        )
        dao.insertNotification(
            NotificationEntity(
                id = "notif_${UUID.randomUUID()}",
                userId = enquiry.tenantUserId,
                title = "Enquiry Status Updated",
                message = "${enquiry.propertyTitle} moved to stage: ${stage.label}.",
                category = "ENQUIRY",
                relatedId = enquiry.id
            )
        )
    }

    suspend fun assignEnquiryToBroker(enquiry: EnquiryEntity, brokerId: String, brokerName: String) {
        dao.upsertEnquiry(
            enquiry.copy(
                brokerUserId = brokerId,
                assignedBrokerName = brokerName,
                updatedAt = System.currentTimeMillis()
            )
        )
        dao.insertNotification(
            NotificationEntity(
                id = "notif_${UUID.randomUUID()}",
                userId = brokerId,
                title = "Agency Lead Assigned",
                message = "${enquiry.propertyTitle} (${enquiry.tenantName}) was assigned to you.",
                category = "ENQUIRY",
                relatedId = enquiry.id
            )
        )
    }

    suspend fun scheduleSiteVisit(visit: SiteVisitEntity) {
        dao.upsertSiteVisit(visit)
        dao.insertNotification(
            NotificationEntity(
                id = "notif_${UUID.randomUUID()}",
                userId = visit.brokerUserId,
                title = "New Site Visit Request",
                message = "${visit.tenantName} requested a visit for ${visit.propertyTitle} on ${visit.scheduledDate} (${visit.scheduledSlot}).",
                category = "SITE_VISIT",
                relatedId = visit.id
            )
        )
    }

    suspend fun updateSiteVisitStatus(visit: SiteVisitEntity, status: SiteVisitStatus) {
        dao.upsertSiteVisit(visit.copy(status = status))
        dao.insertNotification(
            NotificationEntity(
                id = "notif_${UUID.randomUUID()}",
                userId = visit.tenantUserId,
                title = "Site Visit ${status.label}",
                message = "Visit for ${visit.propertyTitle} (${visit.scheduledDate}) is now ${status.label}.",
                category = "SITE_VISIT",
                relatedId = visit.id
            )
        )
    }

    suspend fun createCollaborationRequest(collab: BrokerCollaborationEntity) {
        dao.upsertCollaboration(collab)
        dao.insertNotification(
            NotificationEntity(
                id = "notif_${UUID.randomUUID()}",
                userId = collab.listingBrokerId,
                title = "Broker Collaboration Request",
                message = "${collab.partnerBrokerName} proposed ${collab.agreedBrokerageSplit} on ${collab.propertyTitle}.",
                category = "COLLABORATION",
                relatedId = collab.id
            )
        )
    }

    suspend fun updateCollaboration(
        collab: BrokerCollaborationEntity,
        newStatus: CollaborationStatus,
        shareClientInfo: Boolean,
        actorName: String,
        actionLabel: String
    ) {
        val nowLabel = IndiaFormatting.formatIstDateTime(System.currentTimeMillis())
        val updatedHistory = "${collab.auditHistory}\n$nowLabel: $actionLabel by $actorName"
        dao.upsertCollaboration(
            collab.copy(
                status = newStatus,
                clientInfoShared = shareClientInfo,
                auditHistory = updatedHistory,
                updatedAt = System.currentTimeMillis()
            )
        )
        dao.insertNotification(
            NotificationEntity(
                id = "notif_${UUID.randomUUID()}",
                userId = collab.partnerBrokerId,
                title = "Collaboration ${newStatus.label}",
                message = "${collab.propertyTitle}: $actionLabel",
                category = "COLLABORATION",
                relatedId = collab.id
            )
        )
    }

    suspend fun submitReport(report: ReportEntity) {
        dao.upsertReport(report)
    }

    suspend fun updateReportStatus(report: ReportEntity, status: ReportStatus, adminNotes: String) {
        dao.upsertReport(report.copy(status = status, adminNotes = adminNotes))
    }

    suspend fun verifyUser(user: UserProfileEntity, status: VerificationStatus) {
        dao.upsertUser(user.copy(verificationStatus = status))
    }

    suspend fun verifyAgency(agency: AgencyEntity, status: VerificationStatus) {
        dao.upsertAgency(agency.copy(verificationStatus = status))
    }

    suspend fun markNotificationRead(id: String) = dao.markNotificationRead(id)
    suspend fun markAllNotificationsRead(userId: String) = dao.markAllNotificationsRead(userId)

    suspend fun saveImportBatch(batch: ImportBatchEntity) {
        dao.upsertImportBatch(batch)
    }

    suspend fun saveImportRecord(record: PropertyImportRecordEntity) {
        dao.upsertImportRecord(record)
    }

    suspend fun saveImportRecords(records: List<PropertyImportRecordEntity>) {
        dao.upsertImportRecords(records)
    }

    suspend fun recordPassportEvent(event: PropertyPassportEventEntity) {
        dao.insertPassportEvent(event)
    }

    suspend fun saveLeaseRecord(record: LeaseRecordEntity, createReminderNotification: Boolean = false) {
        dao.upsertLeaseRecord(record)
        if (createReminderNotification && record.humanReviewedConfirmed && record.reminderEnabled && record.reminderDate.isNotBlank()) {
            dao.insertNotification(
                NotificationEntity(
                    id = "notif_${UUID.randomUUID()}",
                    userId = record.ownerUserId,
                    title = "Lease Renewal Reminder Scheduled",
                    message = "${record.documentName}: Renewal/escalation reminder set for ${record.reminderDate}.",
                    category = "LEASE",
                    relatedId = record.id
                )
            )
        }
    }

    suspend fun deleteLeaseRecord(leaseId: String) {
        dao.deleteLeaseRecord(leaseId)
    }

    val allWhatsAppCandidates: Flow<List<com.example.data.model.WhatsAppImportCandidateEntity>> =
        dao.observeAllWhatsAppCandidates()

    suspend fun getAllWhatsAppCandidatesOnce(): List<com.example.data.model.WhatsAppImportCandidateEntity> =
        dao.getAllWhatsAppCandidatesOnce()

    suspend fun saveWhatsAppCandidate(candidate: com.example.data.model.WhatsAppImportCandidateEntity) {
        dao.upsertWhatsAppCandidate(candidate)
    }

    suspend fun saveWhatsAppCandidates(candidates: List<com.example.data.model.WhatsAppImportCandidateEntity>) {
        if (candidates.isNotEmpty()) {
            dao.upsertWhatsAppCandidates(candidates)
        }
    }

    suspend fun deleteWhatsAppCandidate(candidateId: String) {
        dao.deleteWhatsAppCandidate(candidateId)
    }

    suspend fun deleteWhatsAppCandidates(candidateIds: List<String>) {
        candidateIds.chunked(400).forEach { chunk ->
            if (chunk.isNotEmpty()) dao.deleteWhatsAppCandidates(chunk)
        }
    }

    val allListingPrivate: Flow<List<com.example.data.model.ListingPrivateEntity>> =
        dao.observeAllListingPrivate()

    suspend fun getListingPrivateById(listingId: String): com.example.data.model.ListingPrivateEntity? =
        dao.getListingPrivateById(listingId)

    suspend fun saveListingPrivate(item: com.example.data.model.ListingPrivateEntity) {
        dao.upsertListingPrivate(item)
    }

    suspend fun saveListingPrivates(items: List<com.example.data.model.ListingPrivateEntity>) {
        if (items.isNotEmpty()) {
            dao.upsertListingPrivates(items)
        }
    }

    suspend fun deleteListingPrivate(listingId: String) {
        dao.deleteListingPrivateById(listingId)
    }
}
