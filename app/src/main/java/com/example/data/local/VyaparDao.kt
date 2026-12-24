package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.AgencyEntity
import com.example.data.model.AuditLogEntity
import com.example.data.model.BrokerCollaborationEntity
import com.example.data.model.EnquiryEntity
import com.example.data.model.FlatmateListingEntity
import com.example.data.model.ImportBatchEntity
import com.example.data.model.LeaseRecordEntity
import com.example.data.model.NotificationEntity
import com.example.data.model.PropertyEntity
import com.example.data.model.PropertyImportRecordEntity
import com.example.data.model.PropertyMediaEntity
import com.example.data.model.PropertyPassportEventEntity
import com.example.data.model.RecentlyViewedEntity
import com.example.data.model.ReportEntity
import com.example.data.model.SavedPropertyEntity
import com.example.data.model.SavedSearchEntity
import com.example.data.model.SiteVisitEntity
import com.example.data.model.TenantRequirementEntity
import com.example.data.model.UserProfileEntity
import com.example.data.model.VerificationRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VyaparDao {
    // Users
    @Query("SELECT * FROM user_profiles ORDER BY createdAt DESC")
    fun observeAllUsers(): Flow<List<UserProfileEntity>>

    @Query("SELECT * FROM user_profiles WHERE id = :userId")
    fun observeUser(userId: String): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profiles WHERE id = :userId")
    suspend fun getUserById(userId: String): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUser(user: UserProfileEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUsers(users: List<UserProfileEntity>)

    // Agencies
    @Query("SELECT * FROM agencies ORDER BY createdAt DESC")
    fun observeAllAgencies(): Flow<List<AgencyEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAgency(agency: AgencyEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAgencies(agencies: List<AgencyEntity>)

    // Properties
    @Query("SELECT * FROM properties ORDER BY updatedAt DESC")
    fun observeAllProperties(): Flow<List<PropertyEntity>>

    @Query("SELECT * FROM properties WHERE id = :propertyId")
    fun observeProperty(propertyId: String): Flow<PropertyEntity?>

    @Query("SELECT * FROM properties")
    suspend fun getAllPropertiesOnce(): List<PropertyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProperty(property: PropertyEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertProperties(properties: List<PropertyEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProperties(properties: List<PropertyEntity>)

    @Query("DELETE FROM properties WHERE id LIKE :idPrefix")
    suspend fun deletePropertiesWithIdPrefix(idPrefix: String)

    @Query("DELETE FROM properties WHERE id = :propertyId")
    suspend fun deletePropertyById(propertyId: String)

    @Query("UPDATE properties SET viewCount = viewCount + 1 WHERE id = :propertyId")
    suspend fun incrementPropertyViews(propertyId: String)

    // Flatmate Listings (Separate Discovery Module)
    @Query("SELECT * FROM flatmate_listings ORDER BY updatedAt DESC")
    fun observeAllFlatmates(): Flow<List<FlatmateListingEntity>>

    @Query("SELECT * FROM flatmate_listings WHERE id = :flatmateId")
    fun observeFlatmate(flatmateId: String): Flow<FlatmateListingEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFlatmate(flatmate: FlatmateListingEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFlatmates(flatmates: List<FlatmateListingEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFlatmates(flatmates: List<FlatmateListingEntity>)

    @Query("DELETE FROM flatmate_listings WHERE id LIKE :idPrefix")
    suspend fun deleteFlatmatesWithIdPrefix(idPrefix: String)

    // Tenant Requirements
    @Query("SELECT * FROM tenant_requirements ORDER BY createdAt DESC")
    fun observeAllRequirements(): Flow<List<TenantRequirementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRequirement(req: TenantRequirementEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRequirements(reqs: List<TenantRequirementEntity>)

    // Enquiries
    @Query("SELECT * FROM enquiries ORDER BY updatedAt DESC")
    fun observeAllEnquiries(): Flow<List<EnquiryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEnquiry(enquiry: EnquiryEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEnquiries(enquiries: List<EnquiryEntity>)

    // Site Visits
    @Query("SELECT * FROM site_visits ORDER BY createdAt DESC")
    fun observeAllSiteVisits(): Flow<List<SiteVisitEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSiteVisit(visit: SiteVisitEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSiteVisits(visits: List<SiteVisitEntity>)

    // Saved Properties
    @Query("SELECT propertyId FROM saved_properties WHERE userId = :userId ORDER BY savedAt DESC")
    fun observeSavedPropertyIds(userId: String): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveProperty(saved: SavedPropertyEntity)

    @Query("DELETE FROM saved_properties WHERE userId = :userId AND propertyId = :propertyId")
    suspend fun unsaveProperty(userId: String, propertyId: String)

    // Saved Searches
    @Query("SELECT * FROM saved_searches WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeSavedSearches(userId: String): Flow<List<SavedSearchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedSearch(search: SavedSearchEntity)

    @Query("DELETE FROM saved_searches WHERE id = :searchId")
    suspend fun deleteSavedSearch(searchId: String)

    // Recently Viewed
    @Query("SELECT propertyId FROM recently_viewed WHERE userId = :userId ORDER BY viewedAt DESC LIMIT 12")
    fun observeRecentlyViewedIds(userId: String): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun recordRecentlyViewed(viewed: RecentlyViewedEntity)

    // Broker Collaborations
    @Query("SELECT * FROM broker_collaborations ORDER BY updatedAt DESC")
    fun observeAllCollaborations(): Flow<List<BrokerCollaborationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCollaboration(collab: BrokerCollaborationEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCollaborations(collabs: List<BrokerCollaborationEntity>)

    // Notifications
    @Query("SELECT * FROM notifications WHERE userId = :userId OR userId = 'ALL' ORDER BY createdAt DESC")
    fun observeNotificationsForUser(userId: String): Flow<List<NotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: NotificationEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNotifications(notifications: List<NotificationEntity>)

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :notificationId")
    suspend fun markNotificationRead(notificationId: String)

    @Query("UPDATE notifications SET isRead = 1 WHERE userId = :userId OR userId = 'ALL'")
    suspend fun markAllNotificationsRead(userId: String)

    // Reports & Complaints
    @Query("SELECT * FROM reports ORDER BY createdAt DESC")
    fun observeAllReports(): Flow<List<ReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReport(report: ReportEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertReports(reports: List<ReportEntity>)

    // Property Import Batches & Records
    @Query("SELECT * FROM import_batches ORDER BY createdAt DESC")
    fun observeAllImportBatches(): Flow<List<ImportBatchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertImportBatch(batch: ImportBatchEntity)

    @Query("SELECT * FROM property_import_records ORDER BY updatedAt DESC")
    fun observeAllImportRecords(): Flow<List<PropertyImportRecordEntity>>

    @Query("SELECT * FROM property_import_records")
    suspend fun getAllImportRecordsOnce(): List<PropertyImportRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertImportRecord(record: PropertyImportRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertImportRecords(records: List<PropertyImportRecordEntity>)

    // Property Passport Events
    @Query("SELECT * FROM property_passport_events ORDER BY createdAt DESC")
    fun observeAllPassportEvents(): Flow<List<PropertyPassportEventEntity>>

    @Query("SELECT * FROM property_passport_events WHERE propertyId = :propertyId ORDER BY createdAt DESC")
    fun observePassportEventsForProperty(propertyId: String): Flow<List<PropertyPassportEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPassportEvent(event: PropertyPassportEventEntity)

    // Lease Intelligence Records
    @Query("SELECT * FROM lease_records ORDER BY updatedAt DESC")
    fun observeAllLeaseRecords(): Flow<List<LeaseRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLeaseRecord(record: LeaseRecordEntity)

    @Query("DELETE FROM lease_records WHERE id = :leaseId")
    suspend fun deleteLeaseRecord(leaseId: String)

    // Property Media, Verification & Audit Logs
    @Query("SELECT * FROM property_media ORDER BY createdAt DESC")
    fun observeAllPropertyMedia(): Flow<List<PropertyMediaEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPropertyMedia(media: List<PropertyMediaEntity>)

    @Query("SELECT * FROM verification_records ORDER BY createdAt DESC")
    fun observeAllVerificationRecords(): Flow<List<VerificationRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVerificationRecord(record: VerificationRecordEntity)

    @Query("SELECT * FROM audit_logs ORDER BY createdAt DESC")
    fun observeAllAuditLogs(): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAuditLogs(logs: List<AuditLogEntity>)

    // Admin-only WhatsApp CSV Import Candidates (whatsapp_import_candidates)
    @Query("SELECT * FROM whatsapp_import_candidates ORDER BY sourceRowNumber ASC, updatedAt DESC")
    fun observeAllWhatsAppCandidates(): Flow<List<com.example.data.model.WhatsAppImportCandidateEntity>>

    @Query("SELECT * FROM whatsapp_import_candidates")
    suspend fun getAllWhatsAppCandidatesOnce(): List<com.example.data.model.WhatsAppImportCandidateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWhatsAppCandidate(candidate: com.example.data.model.WhatsAppImportCandidateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWhatsAppCandidates(candidates: List<com.example.data.model.WhatsAppImportCandidateEntity>)

    @Query("DELETE FROM whatsapp_import_candidates WHERE id = :candidateId")
    suspend fun deleteWhatsAppCandidate(candidateId: String)

    @Query("DELETE FROM whatsapp_import_candidates WHERE id IN (:candidateIds)")
    suspend fun deleteWhatsAppCandidates(candidateIds: List<String>)

    // Admin-only Private Listing Details (listing_private)
    @Query("SELECT * FROM listing_private ORDER BY updatedAt DESC")
    fun observeAllListingPrivate(): Flow<List<com.example.data.model.ListingPrivateEntity>>

    @Query("SELECT * FROM listing_private WHERE listingId = :listingId LIMIT 1")
    suspend fun getListingPrivateById(listingId: String): com.example.data.model.ListingPrivateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertListingPrivate(item: com.example.data.model.ListingPrivateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertListingPrivates(items: List<com.example.data.model.ListingPrivateEntity>)

    @Query("DELETE FROM listing_private WHERE listingId = :listingId")
    suspend fun deleteListingPrivateById(listingId: String)
}
