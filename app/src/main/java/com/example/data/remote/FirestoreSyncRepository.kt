package com.example.data.remote

import com.example.data.model.AccessControlPolicy
import com.example.data.model.AdminAccessState
import com.example.data.model.AuditLogEntity
import com.example.data.model.AuthorizationStatus
import com.example.data.model.BrokerCollaborationEntity
import com.example.data.model.CollaborationStatus
import com.example.data.model.EnquiryEntity
import com.example.data.model.FlatmateListingEntity
import com.example.data.model.HistoricalDataStatus
import com.example.data.model.ImportBatchEntity
import com.example.data.model.ImportRecordStatus
import com.example.data.model.LeaseRecordEntity
import com.example.data.model.ListingPrivateEntity
import com.example.data.model.ListingStatus
import com.example.data.model.PropertyEntity
import com.example.data.model.PropertyImportRecordEntity
import com.example.data.model.PropertyPassportEventEntity
import com.example.data.model.ReportEntity
import com.example.data.model.SiteVisitEntity
import com.example.data.model.TenantRequirementEntity
import com.example.data.model.UserProfileEntity
import com.example.data.model.UserRole
import com.example.data.model.VerificationStatus
import com.example.data.model.WhatsAppCandidateCsvEngine
import com.example.data.model.WhatsAppImportCandidateEntity
import com.example.data.model.CandidateReviewStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")

data class PublicCatalogPage<T>(
    val items: List<T> = emptyList(),
    val lastSnapshot: DocumentSnapshot? = null,
    val hasMore: Boolean = false
)

class FirestoreSyncRepository(
    private val firestore: FirebaseFirestore
) {
    private fun sanitizeId(raw: String, fallbackPrefix: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        return if (VALID_ID_REGEX.matches(cleaned)) cleaned else "${fallbackPrefix}_${System.currentTimeMillis()}"
    }

    private fun extractRootCause(err: Throwable): FirebaseFirestoreException? =
        generateSequence(err) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    fun observeUserProfile(uid: String): Flow<FirestoreUserProfile?> = callbackFlow {
        val path = "users/$uid"
        val registration = firestore.collection("users").document(uid)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.GET, path)
                    close(err)
                    return@addSnapshotListener
                }
                val profile = if (snap != null && snap.exists()) {
                    snap.toObject(FirestoreUserProfile::class.java)
                } else {
                    null
                }
                trySend(profile)
            }
        awaitClose { registration.remove() }
    }

    /**
     * Waits briefly for Firebase Auth to expose the signed-in user and ID token,
     * then reads /admins/{uid} directly from the Firestore server (never cache).
     * Never masks read failures as NotAdmin.
     */
    suspend fun checkAdminAccessFromServer(
        uid: String,
        forceTokenRefresh: Boolean = false
    ): AdminAccessState {
        val safeUid = uid.trim()
        if (safeUid.isBlank() || !VALID_ID_REGEX.matches(safeUid)) {
            return AdminAccessState.NotAdmin(safeUid, "Invalid or empty user ID.")
        }
        val path = "admins/$safeUid"
        return try {
            // Wait up to ~3s right after Google sign-in for Firebase Auth to finish setting currentUser.
            var authUser = Firebase.auth.currentUser
            var attempts = 0
            while ((authUser == null || authUser.uid != safeUid) && attempts < 15) {
                delay(200L)
                authUser = Firebase.auth.currentUser
                attempts++
            }
            if (authUser == null) {
                return AdminAccessState.Error(
                    uid = safeUid,
                    code = "UNAUTHENTICATED",
                    message = "Firebase Auth has no signed-in user yet. Please sign in again and retry."
                )
            }
            if (authUser.uid != safeUid) {
                return AdminAccessState.Error(
                    uid = safeUid,
                    code = "UID_MISMATCH",
                    message = "Signed-in Auth UID (${authUser.uid}) does not match expected UID ($safeUid)."
                )
            }

            // Ensure Firebase Auth ID token is ready before Firestore evaluates security rules.
            authUser.getIdToken(forceTokenRefresh).await()

            if (AccessControlPolicy.isAuthorizedAdminEmail(authUser.email, authUser.isEmailVerified)) {
                return AdminAccessState.Verified(
                    uid = safeUid,
                    roleLabel = "admin"
                )
            }

            val snap = firestore.collection("admins").document(safeUid)
                .get(Source.SERVER)
                .await()
            if (snap.exists()) {
                val role = snap.getString("role")?.trim()?.lowercase()
                val isAdmin = role.isNullOrBlank() || role == "admin"
                if (isAdmin) {
                    AdminAccessState.Verified(
                        uid = safeUid,
                        roleLabel = role?.ifBlank { "admin" } ?: "admin"
                    )
                } else {
                    AdminAccessState.NotAdmin(
                        uid = safeUid,
                        detail = "Document /$path exists, but role is '${snap.getString("role")}' (expected 'admin')."
                    )
                }
            } else {
                AdminAccessState.NotAdmin(
                    uid = safeUid,
                    detail = "No document found at /$path."
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            handleFirestoreError(e, OperationType.GET, path)
            val detail = "${e.code.name}: ${e.message ?: e.localizedMessage ?: "Failed to read /$path"}"
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                AdminAccessState.PermissionDenied(uid = safeUid, message = detail)
            } else {
                AdminAccessState.Error(uid = safeUid, code = e.code.name, message = detail)
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            AdminAccessState.Error(
                uid = safeUid,
                code = e::class.simpleName ?: "ERROR",
                message = e.message ?: e.localizedMessage ?: "Failed to read /$path"
            )
        }
    }

    fun observeAdminAccessState(uid: String): Flow<AdminAccessState> = callbackFlow {
        val safeUid = uid.trim()
        if (safeUid.isBlank() || !VALID_ID_REGEX.matches(safeUid)) {
            trySend(AdminAccessState.NotAdmin(safeUid, "Invalid or empty user ID."))
            close()
            return@callbackFlow
        }
        val activeUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        if (activeUser == null || activeUser.uid != safeUid) {
            trySend(
                AdminAccessState.Error(
                    uid = safeUid,
                    code = "UNAUTHENTICATED",
                    message = "Firebase Auth session is not active for $safeUid. Please sign in with Google."
                )
            )
            close()
            return@callbackFlow
        }
        if (AccessControlPolicy.isAuthorizedAdminEmail(activeUser.email, activeUser.isEmailVerified)) {
            trySend(AdminAccessState.Verified(uid = safeUid, roleLabel = "admin"))
            awaitClose { }
            return@callbackFlow
        }
        val path = "admins/$safeUid"
        val registration = firestore.collection("admins").document(safeUid)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    val code = err.code
                    // Ignore transient denial fired while Firebase Auth is signing out.
                    if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED &&
                        runCatching { Firebase.auth.currentUser?.uid }.getOrNull() != safeUid
                    ) {
                        close()
                        return@addSnapshotListener
                    }
                    handleFirestoreError(err, OperationType.GET, path)
                    val detail = "${code.name}: ${err.message ?: err.localizedMessage ?: "Failed to read /$path"}"
                    if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        trySend(AdminAccessState.PermissionDenied(uid = safeUid, message = detail))
                    } else {
                        trySend(AdminAccessState.Error(uid = safeUid, code = code.name, message = detail))
                    }
                    return@addSnapshotListener
                }
                if (snap == null) return@addSnapshotListener
                if (snap.exists()) {
                    val role = snap.getString("role")?.trim()?.lowercase()
                    val isAdmin = role.isNullOrBlank() || role == "admin"
                    if (isAdmin) {
                        trySend(AdminAccessState.Verified(uid = safeUid, roleLabel = role?.ifBlank { "admin" } ?: "admin"))
                    } else {
                        trySend(
                            AdminAccessState.NotAdmin(
                                uid = safeUid,
                                detail = "Document /$path exists, but role is '${snap.getString("role")}' (expected 'admin')."
                            )
                        )
                    }
                } else if (!snap.metadata.isFromCache) {
                    // Only report NotAdmin once the server confirms the document does not exist.
                    trySend(AdminAccessState.NotAdmin(uid = safeUid, detail = "No document found at /$path."))
                }
            }
        awaitClose { registration.remove() }
    }

    fun observeIsVerifiedAdmin(uid: String): Flow<Boolean> = callbackFlow {
        val safeUid = uid.trim()
        if (safeUid.isBlank() || !VALID_ID_REGEX.matches(safeUid)) {
            trySend(false)
            close()
            return@callbackFlow
        }
        val activeUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        if (activeUser != null &&
            activeUser.uid == safeUid &&
            AccessControlPolicy.isAuthorizedAdminEmail(activeUser.email, activeUser.isEmailVerified)
        ) {
            trySend(true)
            awaitClose { }
            return@callbackFlow
        }
        val path = "admins/$safeUid"
        val registration = firestore.collection("admins").document(safeUid)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    // Fail closed if rules reject or network errors occur
                    handleFirestoreError(err, OperationType.GET, path)
                    trySend(false)
                    return@addSnapshotListener
                }
                val isAdmin = if (snap != null && snap.exists()) {
                    val role = snap.getString("role")?.trim()?.lowercase()
                    role.isNullOrBlank() || role == "admin"
                } else {
                    false
                }
                trySend(isAdmin)
            }
        awaitClose { registration.remove() }
    }

    /**
     * Infrastructure / Developer access check against server-controlled /super_admins/{uid}.
     * Always fails closed to false if missing or denied by rules.
     */
    fun observeIsSuperAdmin(uid: String): Flow<Boolean> = callbackFlow {
        val safeUid = uid.trim()
        if (safeUid.isBlank() || !VALID_ID_REGEX.matches(safeUid)) {
            trySend(false)
            close()
            return@callbackFlow
        }
        val registration = firestore.collection("super_admins").document(safeUid)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    trySend(false)
                    return@addSnapshotListener
                }
                trySend(snap != null && snap.exists())
            }
        awaitClose { registration.remove() }
    }

    fun observeSavedPropertyIds(uid: String): Flow<List<String>> = callbackFlow {
        if (uid.isBlank() || runCatching { Firebase.auth.currentUser?.uid }.getOrNull() != uid) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val path = "users/$uid/saved_properties"
        val registration = firestore.collection("users").document(uid)
            .collection("saved_properties")
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    if (err.code == FirebaseFirestoreException.Code.PERMISSION_DENIED &&
                        runCatching { Firebase.auth.currentUser?.uid }.getOrNull() != uid
                    ) {
                        close()
                        return@addSnapshotListener
                    }
                    handleFirestoreError(err, OperationType.LIST, path)
                    close(err)
                    return@addSnapshotListener
                }
                val ids = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(FirestoreSavedProperty::class.java)?.propertyId?.ifBlank { doc.id } ?: doc.id
                }.orEmpty()
                trySend(ids)
            }
        awaitClose { registration.remove() }
    }

    fun observeLatestListingDraft(uid: String): Flow<FirestoreListingDraft?> = callbackFlow {
        val path = "users/$uid/listing_drafts"
        val registration = firestore.collection("users").document(uid)
            .collection("listing_drafts")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(1)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, path)
                    close(err)
                    return@addSnapshotListener
                }
                val draft = snap?.documents?.firstOrNull()?.toObject(FirestoreListingDraft::class.java)
                trySend(draft)
            }
        awaitClose { registration.remove() }
    }

    fun observeActiveProperties(maxItems: Long = 80L): Flow<List<PropertyEntity>> = callbackFlow {
        if (runCatching { Firebase.auth.currentUser }.getOrNull() == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val path = "properties"
        val registration = firestore.collection("properties")
            .whereEqualTo("listingStatus", "ACTIVE")
            .limit(maxItems.coerceIn(10L, 150L))
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    if (err.code == FirebaseFirestoreException.Code.PERMISSION_DENIED &&
                        runCatching { Firebase.auth.currentUser }.getOrNull() == null
                    ) {
                        close()
                        return@addSnapshotListener
                    }
                    handleFirestoreError(err, OperationType.LIST, path)
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(FirestoreProperty::class.java)?.toLocalEntity()
                }.orEmpty()
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    fun observeAllAdminProperties(maxItems: Long = 300L): Flow<List<PropertyEntity>> = callbackFlow {
        if (runCatching { Firebase.auth.currentUser }.getOrNull() == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val path = "properties"
        val registration = firestore.collection("properties")
            .limit(maxItems.coerceIn(10L, 500L))
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    if (err.code == FirebaseFirestoreException.Code.PERMISSION_DENIED &&
                        runCatching { Firebase.auth.currentUser }.getOrNull() == null
                    ) {
                        close()
                        return@addSnapshotListener
                    }
                    handleFirestoreError(err, OperationType.LIST, path)
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(FirestoreProperty::class.java)?.toLocalEntity()
                }.orEmpty().sortedByDescending { it.updatedAt }
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    fun observeAllListingPrivate(): Flow<List<ListingPrivateEntity>> = callbackFlow {
        if (runCatching { Firebase.auth.currentUser }.getOrNull() == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val path = "listingPrivate"
        val registration = firestore.collection("listingPrivate")
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    if (err.code == FirebaseFirestoreException.Code.PERMISSION_DENIED &&
                        runCatching { Firebase.auth.currentUser }.getOrNull() == null
                    ) {
                        close()
                        return@addSnapshotListener
                    }
                    handleFirestoreError(err, OperationType.LIST, path)
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(FirestoreListingPrivate::class.java)?.toLocalEntity()
                }.orEmpty()
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    suspend fun upsertListingPrivate(item: ListingPrivateEntity): Result<Unit> {
        val safeId = sanitizeId(item.listingId, "prop")
        val path = "listingPrivate/$safeId"
        return runFirestoreWrite(OperationType.WRITE, path) {
            val docRef = firestore.collection("listingPrivate").document(safeId)
            val snap = docRef.get().await()
            val ownerName = item.ownerName.trim().take(150)
            val ownerPhone = item.ownerPhone.trim().take(40)
            val sourceMessage = item.sourceMessage.trim().take(10000)
            val notes = item.notes.trim().take(4000)
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "listingId" to safeId,
                        "ownerName" to ownerName,
                        "ownerPhone" to ownerPhone,
                        "sourceMessage" to sourceMessage,
                        "notes" to notes,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "ownerName" to ownerName,
                        "ownerPhone" to ownerPhone,
                        "sourceMessage" to sourceMessage,
                        "notes" to notes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    suspend fun deleteListingPrivate(listingId: String): Result<Unit> {
        val safeId = sanitizeId(listingId, "prop")
        val path = "listingPrivate/$safeId"
        return runFirestoreWrite(OperationType.DELETE, path) {
            firestore.collection("listingPrivate").document(safeId).delete().await()
        }
    }

    suspend fun fetchPublicPropertiesPage(
        city: String = "",
        pageSize: Int = 20,
        startAfter: DocumentSnapshot? = null
    ): Result<PublicCatalogPage<PropertyEntity>> {
        val safePageSize = pageSize.coerceIn(5, 40)
        return try {
            var query: Query = firestore.collection("public_properties")
                .whereEqualTo("listingStatus", "ACTIVE")
            val cleanCity = city.trim()
            query = if (cleanCity.isNotBlank()) {
                query.whereEqualTo("city", cleanCity).orderBy("updatedAt", Query.Direction.DESCENDING)
            } else {
                // All cities: page by document ID, which needs no extra Firestore index.
                query.orderBy(FieldPath.documentId())
            }
            if (startAfter != null) {
                query = query.startAfter(startAfter)
            }
            val snap = query.limit((safePageSize + 1).toLong()).get().await()
            val docs = snap.documents
            val hasMore = docs.size > safePageSize
            val pageDocs = if (hasMore) docs.take(safePageSize) else docs
            val items = pageDocs.mapNotNull { doc ->
                doc.toObject(FirestorePublicProperty::class.java)?.toLocalEntity()
            }
            Result.success(
                PublicCatalogPage(
                    items = items,
                    lastSnapshot = pageDocs.lastOrNull(),
                    hasMore = hasMore
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchPublicFlatmatesPage(
        city: String = "",
        pageSize: Int = 20,
        startAfter: DocumentSnapshot? = null
    ): Result<PublicCatalogPage<FlatmateListingEntity>> {
        val safePageSize = pageSize.coerceIn(5, 40)
        return try {
            var query: Query = firestore.collection("public_flatmate_listings")
                .whereEqualTo("status", "ACTIVE")
            val cleanCity = city.trim()
            query = if (cleanCity.isNotBlank()) {
                query.whereEqualTo("city", cleanCity).orderBy("updatedAt", Query.Direction.DESCENDING)
            } else {
                // All cities: page by document ID, which needs no extra Firestore index.
                query.orderBy(FieldPath.documentId())
            }
            if (startAfter != null) {
                query = query.startAfter(startAfter)
            }
            val snap = query.limit((safePageSize + 1).toLong()).get().await()
            val docs = snap.documents
            val hasMore = docs.size > safePageSize
            val pageDocs = if (hasMore) docs.take(safePageSize) else docs
            val items = pageDocs.mapNotNull { doc ->
                doc.toObject(FirestorePublicFlatmateListing::class.java)?.toLocalEntity()
            }
            Result.success(
                PublicCatalogPage(
                    items = items,
                    lastSnapshot = pageDocs.lastOrNull(),
                    hasMore = hasMore
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeMyProperties(uid: String): Flow<List<PropertyEntity>> = callbackFlow {
        if (uid.isBlank() || runCatching { Firebase.auth.currentUser?.uid }.getOrNull() != uid) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val path = "properties"
        val registration = firestore.collection("properties")
            .whereEqualTo("ownerUid", uid)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    if (err.code == FirebaseFirestoreException.Code.PERMISSION_DENIED &&
                        runCatching { Firebase.auth.currentUser?.uid }.getOrNull() != uid
                    ) {
                        close()
                        return@addSnapshotListener
                    }
                    handleFirestoreError(err, OperationType.LIST, path)
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(FirestoreProperty::class.java)?.toLocalEntity()
                }.orEmpty()
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    fun observeActiveFlatmates(maxItems: Long = 80L): Flow<List<FlatmateListingEntity>> = callbackFlow {
        if (runCatching { Firebase.auth.currentUser }.getOrNull() == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val path = "flatmate_listings"
        val registration = firestore.collection("flatmate_listings")
            .whereEqualTo("status", "ACTIVE")
            .limit(maxItems.coerceIn(10L, 150L))
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    if (err.code == FirebaseFirestoreException.Code.PERMISSION_DENIED &&
                        runCatching { Firebase.auth.currentUser }.getOrNull() == null
                    ) {
                        close()
                        return@addSnapshotListener
                    }
                    handleFirestoreError(err, OperationType.LIST, path)
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(FirestoreFlatmateListing::class.java)?.toLocalEntity()
                }.orEmpty()
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    fun observeMyFlatmates(uid: String): Flow<List<FlatmateListingEntity>> = callbackFlow {
        if (uid.isBlank() || runCatching { Firebase.auth.currentUser?.uid }.getOrNull() != uid) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val path = "flatmate_listings"
        val registration = firestore.collection("flatmate_listings")
            .whereEqualTo("posterUid", uid)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    if (err.code == FirebaseFirestoreException.Code.PERMISSION_DENIED &&
                        runCatching { Firebase.auth.currentUser?.uid }.getOrNull() != uid
                    ) {
                        close()
                        return@addSnapshotListener
                    }
                    handleFirestoreError(err, OperationType.LIST, path)
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(FirestoreFlatmateListing::class.java)?.toLocalEntity()
                }.orEmpty()
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    fun observeUserRequirements(uid: String): Flow<List<TenantRequirementEntity>> = callbackFlow {
        val path = "users/$uid/requirements"
        val registration = firestore.collection("users").document(uid)
            .collection("requirements")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, path)
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(FirestoreRequirement::class.java)?.toLocalEntity()
                }.orEmpty()
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    fun observeUserEnquiries(uid: String): Flow<List<EnquiryEntity>> = callbackFlow {
        val path = "users/$uid/enquiries"
        val registration = firestore.collection("users").document(uid)
            .collection("enquiries")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, path)
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(FirestoreEnquiry::class.java)?.toLocalEntity()
                }.orEmpty()
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    fun observeUserSiteVisits(uid: String): Flow<List<SiteVisitEntity>> = callbackFlow {
        val path = "users/$uid/site_visits"
        val registration = firestore.collection("users").document(uid)
            .collection("site_visits")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, path)
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(FirestoreSiteVisit::class.java)?.toLocalEntity()
                }.orEmpty()
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    fun observeMyCollaborations(uid: String): Flow<List<BrokerCollaborationEntity>> = callbackFlow {
        val path = "collaborations"
        val registration = firestore.collection("collaborations")
            .whereArrayContains("participantUids", uid)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, path)
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    val fc = doc.toObject(FirestoreCollaboration::class.java) ?: return@mapNotNull null
                    BrokerCollaborationEntity(
                        id = fc.id,
                        propertyId = fc.propertyId,
                        propertyTitle = fc.propertyTitle,
                        listingBrokerId = fc.listingBrokerUid,
                        listingBrokerName = fc.listingBrokerName,
                        partnerBrokerId = fc.partnerBrokerUid,
                        partnerBrokerName = fc.partnerBrokerName,
                        requirementSummary = fc.requirementSummary,
                        privateClientDetails = if (fc.clientInfoShared) "Shared via mutual consent" else "",
                        clientInfoShared = fc.clientInfoShared,
                        agreedBrokerageSplit = fc.agreedBrokerageSplit,
                        status = safeEnumValue(fc.status, CollaborationStatus.PENDING),
                        auditHistory = fc.auditHistory,
                        createdAt = fc.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                        updatedAt = fc.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                }.orEmpty()
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    fun observeUserImportBatches(uid: String): Flow<List<ImportBatchEntity>> = callbackFlow {
        val path = "users/$uid/import_batches"
        val registration = firestore.collection("users").document(uid)
            .collection("import_batches")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, path)
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(FirestoreImportBatch::class.java)?.toLocalEntity()
                }.orEmpty()
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    fun observeUserImportRecords(uid: String): Flow<List<PropertyImportRecordEntity>> = callbackFlow {
        val path = "users/$uid/property_import_records"
        val registration = firestore.collection("users").document(uid)
            .collection("property_import_records")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, path)
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(FirestoreImportRecord::class.java)?.toLocalEntity()
                }.orEmpty()
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    fun observeUserLeaseRecords(uid: String): Flow<List<LeaseRecordEntity>> = callbackFlow {
        val path = "users/$uid/lease_records"
        val registration = firestore.collection("users").document(uid)
            .collection("lease_records")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, path)
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(FirestoreLeaseRecord::class.java)?.toLocalEntity()
                }.orEmpty()
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    fun observePropertyPassportEvents(propertyId: String): Flow<List<PropertyPassportEventEntity>> = callbackFlow {
        val safePropId = sanitizeId(propertyId, "prop")
        val path = "properties/$safePropId/passport_events"
        val registration = firestore.collection("properties").document(safePropId)
            .collection("passport_events")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, path)
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(FirestorePassportEvent::class.java)?.toLocalEntity()
                }.orEmpty()
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    suspend fun upsertUserProfile(
        uid: String,
        profile: UserProfileEntity,
        preferredLanguage: String,
        onboardingCompleted: Boolean
    ): Result<Unit> = runFirestoreWrite(OperationType.WRITE, "users/$uid") {
        val safeRole = when (profile.role) {
            UserRole.ADMIN -> UserRole.TENANT.name
            else -> profile.role.name
        }
        val safeConsumerApprovedCaps = com.example.data.model.AccessControlPolicy
            .parseCapabilitiesCsv(profile.approvedCapabilitiesCsv)
            .filterNot { it.isPrivileged || it.requiresApproval }
            .map { it.name }
        val safePendingCaps = com.example.data.model.AccessControlPolicy
            .parseCapabilitiesCsv(profile.pendingCapabilitiesCsv)
            .filterNot { it.isPrivileged }
            .map { it.name }
        val safeWorkspace = com.example.data.model.WorkspaceMode
            .fromRaw(profile.activeWorkspace)
            ?.takeUnless { it == com.example.data.model.WorkspaceMode.ADMIN }
            ?.name
        val docRef = firestore.collection("users").document(uid)
        val snap = docRef.get().await()
        val safeName = profile.fullName.trim().ifBlank { "PropSetu Member" }.take(100)
        val safeCity = profile.city.trim().ifBlank { "Bengaluru" }.take(80)
        val safeState = profile.state.trim().ifBlank { "Karnataka" }.take(80)
        val safeLang = if (preferredLanguage == "hi") "hi" else "en"

        if (!snap.exists()) {
            val createPayload = mutableMapOf<String, Any>(
                "userId" to uid,
                "fullName" to safeName,
                "email" to profile.email.trim().take(150),
                "phone" to profile.phone.trim().take(20),
                "role" to safeRole,
                "companyOrAgencyName" to profile.companyOrAgencyName.trim().take(120),
                "city" to safeCity,
                "state" to safeState,
                "reraNumber" to profile.reraNumber.trim().take(80),
                "bio" to profile.bio.trim().take(500),
                "verificationStatus" to VerificationStatus.PENDING.name,
                "preferredLanguage" to safeLang,
                "onboardingCompleted" to onboardingCompleted,
                "approvedCapabilities" to safeConsumerApprovedCaps,
                "pendingCapabilities" to safePendingCaps,
                "capabilityStatus" to if (safePendingCaps.isNotEmpty()) "PENDING_APPROVAL" else "ACTIVE",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (safeWorkspace != null) {
                createPayload["activeWorkspace"] = safeWorkspace
            }
            docRef.set(createPayload).await()
        } else {
            val updatePayload = mutableMapOf<String, Any>(
                "fullName" to safeName,
                "email" to profile.email.trim().take(150),
                "phone" to profile.phone.trim().take(20),
                "role" to safeRole,
                "companyOrAgencyName" to profile.companyOrAgencyName.trim().take(120),
                "city" to safeCity,
                "state" to safeState,
                "reraNumber" to profile.reraNumber.trim().take(80),
                "bio" to profile.bio.trim().take(500),
                "preferredLanguage" to safeLang,
                "onboardingCompleted" to onboardingCompleted,
                "pendingCapabilities" to safePendingCaps,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (safeWorkspace != null) {
                updatePayload["activeWorkspace"] = safeWorkspace
            }
            docRef.update(updatePayload).await()
        }
    }

    suspend fun setSavedProperty(uid: String, propertyId: String, saved: Boolean): Result<Unit> {
        val safePropId = sanitizeId(propertyId, "prop")
        val path = "users/$uid/saved_properties/$safePropId"
        return runFirestoreWrite(if (saved) OperationType.WRITE else OperationType.DELETE, path) {
            val docRef = firestore.collection("users").document(uid)
                .collection("saved_properties").document(safePropId)
            if (saved) {
                docRef.set(
                    mapOf(
                        "propertyId" to safePropId,
                        "savedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.delete().await()
            }
        }
    }

    suspend fun saveListingDraft(
        uid: String,
        draftId: String,
        title: String,
        categoryName: String,
        city: String,
        locality: String,
        stepIndex: Int,
        payloadJson: String
    ): Result<Unit> {
        val safeDraftId = sanitizeId(draftId, "draft")
        val path = "users/$uid/listing_drafts/$safeDraftId"
        return runFirestoreWrite(OperationType.WRITE, path) {
            val docRef = firestore.collection("users").document(uid)
                .collection("listing_drafts").document(safeDraftId)
            val snap = docRef.get().await()
            val safeStep = stepIndex.coerceIn(0, 4).toLong()
            val safeCategory = categoryName.ifBlank { "RESIDENTIAL_FLAT" }.take(60)
            val safePayload = payloadJson.take(20000)

            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "title" to title.take(150),
                        "category" to safeCategory,
                        "city" to city.take(80),
                        "locality" to locality.take(120),
                        "stepIndex" to safeStep,
                        "payloadJson" to safePayload,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "title" to title.take(150),
                        "category" to safeCategory,
                        "city" to city.take(80),
                        "locality" to locality.take(120),
                        "stepIndex" to safeStep,
                        "payloadJson" to safePayload,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    suspend fun deleteListingDraft(uid: String, draftId: String): Result<Unit> {
        val safeDraftId = sanitizeId(draftId, "draft")
        val path = "users/$uid/listing_drafts/$safeDraftId"
        return runFirestoreWrite(OperationType.DELETE, path) {
            firestore.collection("users").document(uid)
                .collection("listing_drafts").document(safeDraftId)
                .delete()
                .await()
        }
    }

    suspend fun upsertProperty(
        uid: String,
        property: PropertyEntity,
        allowAdminOverride: Boolean = false
    ): Result<Unit> {
        val safePropId = sanitizeId(property.id, "prop")
        val path = "properties/$safePropId"
        return runFirestoreWrite(OperationType.WRITE, path) {
            val docRef = firestore.collection("properties").document(safePropId)
            val snap = docRef.get().await()
            val safeTitle = property.title.trim().let { if (it.length < 5) "$it Home" else it }.take(150)
            val safeDesc = property.description.trim().ifBlank { "$safeTitle in ${property.locality}, ${property.city}." }.take(2000)
            val safePin = property.pinCode.filter { it.isDigit() }.let {
                if (it.length == 6) it else ""
            }
            val safeCarpet = property.carpetAreaSqFt.coerceIn(0, 10_000_000).toLong()
            val safeBuiltUp = property.builtUpAreaSqFt.coerceIn(0, 10_000_000).toLong()
            val safeListingStatus = if (property.historicalStatus == HistoricalDataStatus.HISTORICAL && property.listingStatus == ListingStatus.ACTIVE) {
                ListingStatus.ARCHIVED.name
            } else {
                property.listingStatus.name
            }
            val safeRent = if (safeListingStatus == ListingStatus.ACTIVE.name) {
                property.monthlyRentInr.coerceIn(1L, 1_000_000_000L)
            } else {
                property.monthlyRentInr.coerceIn(0L, 1_000_000_000L)
            }
            val safeDeposit = property.securityDepositInr.coerceIn(0L, 5_000_000_000L)
            val safeMaint = property.maintenanceInr.coerceIn(0L, 100_000_000L)
            val safeParking = property.parkingSpaces.coerceIn(0, 10_000).toLong()
            val safeBrokerName = property.brokerName.trim().ifBlank { "PropSetu Desk" }.take(100)
            val safeBrokerPhone = property.brokerPhoneMasked.trim().ifBlank { "Enquire on PropSetu" }.take(40)
            val safeListingCode = property.listingCode.trim().take(64)
            val safePurpose = if (property.purpose.equals("sale", ignoreCase = true)) "sale" else "rent"

            val safeAuthStatus = if (property.authorizationStatus == AuthorizationStatus.EXCLUSIVE_MANDATE && !property.isVerifiedBroker) {
                AuthorizationStatus.DIRECT_BROKER.name
            } else {
                property.authorizationStatus.name
            }
            val safeLat = property.latitude.takeIf { it.isFinite() && it in -90.0..90.0 } ?: 12.9716
            val safeLng = property.longitude.takeIf { it.isFinite() && it in -180.0..180.0 } ?: 77.6412
            val shareablePhotos = property.photoRefsCsv
                .split(",")
                .map { it.trim() }
                .filter { it.startsWith("drawable:") || it.startsWith("https://") || it.startsWith("http://") }
                .joinToString(",")
                .take(2000)

            if (!snap.exists()) {
                val createMap = mapOf<String, Any?>(
                    "ownerUid" to uid,
                    "localProfileId" to property.ownerUserId.take(128),
                    "agencyId" to property.agencyId.trim().take(128),
                    "listingCode" to safeListingCode,
                    "purpose" to safePurpose,
                    "title" to safeTitle,
                    "category" to property.category.name,
                    "description" to safeDesc,
                    "state" to property.state.trim().ifBlank { "Karnataka" }.take(80),
                    "city" to property.city.trim().ifBlank { "Bengaluru" }.take(80),
                    "locality" to property.locality.trim().ifBlank { "Central" }.take(120),
                    "address" to property.address.trim().take(300),
                    "pinCode" to safePin,
                    "latitude" to safeLat,
                    "longitude" to safeLng,
                    "carpetAreaSqFt" to safeCarpet,
                    "builtUpAreaSqFt" to safeBuiltUp,
                    "monthlyRentInr" to safeRent,
                    "securityDepositInr" to safeDeposit,
                    "maintenanceInr" to safeMaint,
                    "floorLabel" to property.floorLabel.trim().take(80),
                    "furnishingStatus" to property.furnishingStatus.name,
                    "parkingSpaces" to safeParking,
                    "possessionDate" to property.possessionDate.trim().take(80),
                    "brokerageTerms" to property.brokerageTerms.trim().take(200),
                    "amenitiesCsv" to property.amenitiesCsv.trim().take(500),
                    "photoRefsCsv" to shareablePhotos,
                    "videoUrl" to property.videoUrl.trim().take(300),
                    "bhkType" to property.bhkType.name,
                    "bathrooms" to property.bathrooms.coerceIn(0, 50).toLong(),
                    "occupancyType" to property.occupancyType.name,
                    "roomSharingType" to property.roomSharingType.name,
                    "hasAc" to property.hasAc,
                    "hasKitchen" to property.hasKitchen,
                    "tenantPreference" to property.tenantPreference.trim().take(300),
                    "historicalStatus" to property.historicalStatus.name,
                    "sourceGroup" to property.sourceGroup.trim().take(150),
                    "originalMessageDate" to property.originalMessageDate.trim().take(80),
                    "brokerName" to safeBrokerName,
                    "brokerPhoneMasked" to safeBrokerPhone,
                    "authorizationStatus" to safeAuthStatus,
                    "listingStatus" to safeListingStatus,
                    "duplicateFlagged" to property.isDuplicateFlagged,
                    "verifiedBroker" to false,
                    "availabilityConfirmedAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(createMap).await()
            } else if (snap.getString("ownerUid") == uid || allowAdminOverride) {
                val existingAuth = snap.getString("authorizationStatus") ?: safeAuthStatus
                val effectiveAuth = if (existingAuth == AuthorizationStatus.EXCLUSIVE_MANDATE.name) {
                    existingAuth
                } else {
                    safeAuthStatus
                }
                val updateMap = mapOf<String, Any?>(
                    "localProfileId" to property.ownerUserId.take(128),
                    "agencyId" to property.agencyId.trim().take(128),
                    "listingCode" to safeListingCode,
                    "purpose" to safePurpose,
                    "title" to safeTitle,
                    "category" to property.category.name,
                    "description" to safeDesc,
                    "state" to property.state.trim().ifBlank { "Karnataka" }.take(80),
                    "city" to property.city.trim().ifBlank { "Bengaluru" }.take(80),
                    "locality" to property.locality.trim().ifBlank { "Central" }.take(120),
                    "address" to property.address.trim().take(300),
                    "pinCode" to safePin,
                    "latitude" to safeLat,
                    "longitude" to safeLng,
                    "carpetAreaSqFt" to safeCarpet,
                    "builtUpAreaSqFt" to safeBuiltUp,
                    "monthlyRentInr" to safeRent,
                    "securityDepositInr" to safeDeposit,
                    "maintenanceInr" to safeMaint,
                    "floorLabel" to property.floorLabel.trim().take(80),
                    "furnishingStatus" to property.furnishingStatus.name,
                    "parkingSpaces" to safeParking,
                    "possessionDate" to property.possessionDate.trim().take(80),
                    "brokerageTerms" to property.brokerageTerms.trim().take(200),
                    "amenitiesCsv" to property.amenitiesCsv.trim().take(500),
                    "photoRefsCsv" to shareablePhotos,
                    "videoUrl" to property.videoUrl.trim().take(300),
                    "bhkType" to property.bhkType.name,
                    "bathrooms" to property.bathrooms.coerceIn(0, 50).toLong(),
                    "occupancyType" to property.occupancyType.name,
                    "roomSharingType" to property.roomSharingType.name,
                    "hasAc" to property.hasAc,
                    "hasKitchen" to property.hasKitchen,
                    "tenantPreference" to property.tenantPreference.trim().take(300),
                    "historicalStatus" to property.historicalStatus.name,
                    "brokerName" to safeBrokerName,
                    "brokerPhoneMasked" to safeBrokerPhone,
                    "authorizationStatus" to effectiveAuth,
                    "listingStatus" to safeListingStatus,
                    "duplicateFlagged" to property.isDuplicateFlagged,
                    "availabilityConfirmedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updateMap).await()
            } else {
                throw IllegalStateException("Property document $safePropId already exists under a different owner account.")
            }
            val publicRes = syncPublicPropertyProjection(safePropId, property, safeListingCode, safePurpose, safeTitle, safeDesc, safePin, safeCarpet, safeBuiltUp, safeRent, safeDeposit, safeMaint, safeParking, shareablePhotos, safeListingStatus, safeAuthStatus, requireSuccess = allowAdminOverride)
            publicRes.getOrThrow()
        }
    }

    suspend fun deleteProperty(
        propertyId: String,
        isAdmin: Boolean = false
    ): Result<Unit> {
        val safePropId = sanitizeId(propertyId, "prop")
        val path = "properties/$safePropId"
        return runFirestoreWrite(OperationType.DELETE, path) {
            firestore.collection("properties").document(safePropId).delete().await()
            if (isAdmin) {
                firestore.collection("public_properties").document(safePropId).delete().await()
                firestore.collection("listingPrivate").document(safePropId).delete().await()
            }
        }
    }

    private suspend fun syncPublicPropertyProjection(
        safePropId: String,
        property: PropertyEntity,
        safeListingCode: String,
        safePurpose: String,
        safeTitle: String,
        safeDesc: String,
        safePin: String,
        safeCarpet: Long,
        safeBuiltUp: Long,
        safeRent: Long,
        safeDeposit: Long,
        safeMaint: Long,
        safeParking: Long,
        shareablePhotos: String,
        safeListingStatus: String,
        safeAuthStatus: String,
        requireSuccess: Boolean = false
    ): Result<Unit> {
        val pubRef = firestore.collection("public_properties").document(safePropId)
        val result = runCatching {
            if (safeListingStatus == ListingStatus.ACTIVE.name &&
                property.historicalStatus != HistoricalDataStatus.HISTORICAL
            ) {
                pubRef.set(
                    mapOf(
                        "listingCode" to safeListingCode,
                        "purpose" to safePurpose,
                        "title" to safeTitle,
                        "category" to property.category.name,
                        "description" to safeDesc,
                        "state" to property.state.trim().ifBlank { "Karnataka" }.take(80),
                        "city" to property.city.trim().ifBlank { "Bengaluru" }.take(80),
                        "locality" to property.locality.trim().ifBlank { "Central" }.take(120),
                        "pinCode" to safePin,
                        "carpetAreaSqFt" to safeCarpet,
                        "builtUpAreaSqFt" to safeBuiltUp,
                        "monthlyRentInr" to safeRent,
                        "securityDepositInr" to safeDeposit,
                        "maintenanceInr" to safeMaint,
                        "floorLabel" to property.floorLabel.trim().take(80),
                        "furnishingStatus" to property.furnishingStatus.name,
                        "parkingSpaces" to safeParking,
                        "possessionDate" to property.possessionDate.trim().take(80),
                        "brokerageTerms" to property.brokerageTerms.trim().take(200),
                        "amenitiesCsv" to property.amenitiesCsv.trim().take(500),
                        "photoRefsCsv" to shareablePhotos,
                        "bhkType" to property.bhkType.name,
                        "bathrooms" to property.bathrooms.coerceIn(0, 50).toLong(),
                        "occupancyType" to property.occupancyType.name,
                        "roomSharingType" to property.roomSharingType.name,
                        "hasAc" to property.hasAc,
                        "hasKitchen" to property.hasKitchen,
                        "tenantPreference" to property.tenantPreference.trim().take(300),
                        "authorizationStatus" to safeAuthStatus,
                        "verifiedBroker" to property.isVerifiedBroker,
                        "listingStatus" to ListingStatus.ACTIVE.name,
                        "availabilityConfirmedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                pubRef.delete().await()
            }
        }
        return if (requireSuccess) result.map { } else Result.success(Unit)
    }

    suspend fun upsertFlatmateListing(uid: String, item: FlatmateListingEntity): Result<Unit> {
        val safeId = sanitizeId(item.id, "fm")
        val path = "flatmate_listings/$safeId"
        return runFirestoreWrite(OperationType.WRITE, path) {
            val docRef = firestore.collection("flatmate_listings").document(safeId)
            val snap = docRef.get().await()
            val safeTitle = item.title.trim().let { if (it.length < 5) "$it Room Share" else it }.take(150)
            val safeRent = item.rentPerPersonInr.coerceIn(1L, 10_000_000L)
            val safeDep = item.depositPerPersonInr.coerceIn(0L, 100_000_000L)
            val safeMaint = item.maintenancePerPersonInr.coerceIn(0L, 1_000_000L)

            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "posterUid" to uid,
                        "posterName" to item.posterName.trim().ifBlank { "Member" }.take(100),
                        "posterRoleLabel" to item.posterRoleLabel.trim().take(120),
                        "listingIntent" to item.listingIntent.name,
                        "title" to safeTitle,
                        "city" to item.city.trim().ifBlank { "Bengaluru" }.take(80),
                        "state" to item.state.trim().ifBlank { "Karnataka" }.take(80),
                        "locality" to item.locality.trim().ifBlank { "Central" }.take(120),
                        "bhkConfiguration" to item.bhkConfiguration.name,
                        "roomType" to item.roomType.name,
                        "occupancyType" to item.occupancyType.name,
                        "furnishingStatus" to item.furnishingStatus.name,
                        "rentPerPersonInr" to safeRent,
                        "depositPerPersonInr" to safeDep,
                        "maintenancePerPersonInr" to safeMaint,
                        "brokerageNote" to item.brokerageNote.trim().take(120),
                        "moveInDate" to item.moveInDate.trim().take(80),
                        "existingOccupantsCount" to item.existingOccupantsCount.coerceIn(0, 20).toLong(),
                        "amenitiesCsv" to item.amenitiesCsv.trim().take(500),
                        "houseRules" to item.houseRules.trim().take(500),
                        "lifestylePreferences" to item.lifestylePreferences.trim().take(400),
                        "preferredCompatibilityNotes" to item.preferredCompatibilityNotes.trim().take(600),
                        "hideContactUntilConnected" to item.hideContactUntilConnected,
                        "status" to item.status.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else if (snap.getString("posterUid") == uid) {
                docRef.update(
                    mapOf(
                        "posterName" to item.posterName.trim().ifBlank { "Member" }.take(100),
                        "posterRoleLabel" to item.posterRoleLabel.trim().take(120),
                        "listingIntent" to item.listingIntent.name,
                        "title" to safeTitle,
                        "city" to item.city.trim().ifBlank { "Bengaluru" }.take(80),
                        "state" to item.state.trim().ifBlank { "Karnataka" }.take(80),
                        "locality" to item.locality.trim().ifBlank { "Central" }.take(120),
                        "bhkConfiguration" to item.bhkConfiguration.name,
                        "roomType" to item.roomType.name,
                        "occupancyType" to item.occupancyType.name,
                        "furnishingStatus" to item.furnishingStatus.name,
                        "rentPerPersonInr" to safeRent,
                        "depositPerPersonInr" to safeDep,
                        "maintenancePerPersonInr" to safeMaint,
                        "brokerageNote" to item.brokerageNote.trim().take(120),
                        "moveInDate" to item.moveInDate.trim().take(80),
                        "existingOccupantsCount" to item.existingOccupantsCount.coerceIn(0, 20).toLong(),
                        "amenitiesCsv" to item.amenitiesCsv.trim().take(500),
                        "houseRules" to item.houseRules.trim().take(500),
                        "lifestylePreferences" to item.lifestylePreferences.trim().take(400),
                        "preferredCompatibilityNotes" to item.preferredCompatibilityNotes.trim().take(600),
                        "hideContactUntilConnected" to item.hideContactUntilConnected,
                        "status" to item.status.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                throw IllegalStateException("Flatmate listing $safeId already exists under a different user account.")
            }
            val pubRef = firestore.collection("public_flatmate_listings").document(safeId)
            runCatching {
                if (item.status == ListingStatus.ACTIVE &&
                    item.historicalStatus != HistoricalDataStatus.HISTORICAL
                ) {
                    pubRef.set(
                        mapOf(
                            "posterRoleLabel" to item.posterRoleLabel.trim().take(120),
                            "listingIntent" to item.listingIntent.name,
                            "title" to safeTitle,
                            "city" to item.city.trim().ifBlank { "Bengaluru" }.take(80),
                            "state" to item.state.trim().ifBlank { "Karnataka" }.take(80),
                            "locality" to item.locality.trim().ifBlank { "Central" }.take(120),
                            "bhkConfiguration" to item.bhkConfiguration.name,
                            "roomType" to item.roomType.name,
                            "occupancyType" to item.occupancyType.name,
                            "furnishingStatus" to item.furnishingStatus.name,
                            "rentPerPersonInr" to safeRent,
                            "depositPerPersonInr" to safeDep,
                            "maintenancePerPersonInr" to safeMaint,
                            "brokerageNote" to item.brokerageNote.trim().take(120),
                            "moveInDate" to item.moveInDate.trim().take(80),
                            "existingOccupantsCount" to item.existingOccupantsCount.coerceIn(0, 20).toLong(),
                            "amenitiesCsv" to item.amenitiesCsv.trim().take(500),
                            "houseRules" to item.houseRules.trim().take(500),
                            "lifestylePreferences" to item.lifestylePreferences.trim().take(400),
                            "preferredCompatibilityNotes" to item.preferredCompatibilityNotes.trim().take(600),
                            "status" to ListingStatus.ACTIVE.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    pubRef.delete().await()
                }
            }
        }
    }

    suspend fun upsertRequirement(uid: String, req: TenantRequirementEntity): Result<Unit> {
        val safeId = sanitizeId(req.id, "req")
        val path = "users/$uid/requirements/$safeId"
        return runFirestoreWrite(OperationType.WRITE, path) {
            val docRef = firestore.collection("users").document(uid)
                .collection("requirements").document(safeId)
            val snap = docRef.get().await()
            val minA = req.minAreaSqFt.coerceIn(1, 10_000_000).toLong()
            val maxA = req.maxAreaSqFt.coerceIn(minA.toInt(), 10_000_000).toLong()
            val minB = req.minBudgetInr.coerceIn(1L, 1_000_000_000L)
            val maxB = req.maxBudgetInr.coerceIn(minB, 1_000_000_000L)
            val safeStatus = if (req.status in listOf("OPEN", "FULFILLED", "CLOSED")) req.status else "OPEN"

            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "businessName" to req.businessName.trim().ifBlank { "Home Seeker" }.take(120),
                        "showBusinessPublicly" to req.showBusinessPublicly,
                        "category" to req.category.name,
                        "city" to req.city.trim().ifBlank { "Bengaluru" }.take(80),
                        "state" to req.state.trim().ifBlank { "Karnataka" }.take(80),
                        "preferredLocalities" to req.preferredLocalities.trim().take(300),
                        "minAreaSqFt" to minA,
                        "maxAreaSqFt" to maxA,
                        "minBudgetInr" to minB,
                        "maxBudgetInr" to maxB,
                        "possessionTimeline" to req.possessionTimeline.trim().take(100),
                        "specialRequirements" to req.specialRequirements.trim().take(1000),
                        "bhkPreference" to req.bhkPreference.name,
                        "occupancyPreference" to req.occupancyPreference.name,
                        "zeroBrokerageOnly" to req.zeroBrokerageOnly,
                        "furnishingPreference" to req.furnishingPreference.trim().take(80),
                        "expansionMode" to req.expansionMode,
                        "branchCount" to req.branchCount.coerceIn(1, 500).toLong(),
                        "multiCityPlanJson" to req.multiCityPlanJson.trim().take(5000),
                        "status" to safeStatus,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "businessName" to req.businessName.trim().ifBlank { "Home Seeker" }.take(120),
                        "showBusinessPublicly" to req.showBusinessPublicly,
                        "category" to req.category.name,
                        "city" to req.city.trim().ifBlank { "Bengaluru" }.take(80),
                        "state" to req.state.trim().ifBlank { "Karnataka" }.take(80),
                        "preferredLocalities" to req.preferredLocalities.trim().take(300),
                        "minAreaSqFt" to minA,
                        "maxAreaSqFt" to maxA,
                        "minBudgetInr" to minB,
                        "maxBudgetInr" to maxB,
                        "possessionTimeline" to req.possessionTimeline.trim().take(100),
                        "specialRequirements" to req.specialRequirements.trim().take(1000),
                        "bhkPreference" to req.bhkPreference.name,
                        "occupancyPreference" to req.occupancyPreference.name,
                        "zeroBrokerageOnly" to req.zeroBrokerageOnly,
                        "furnishingPreference" to req.furnishingPreference.trim().take(80),
                        "expansionMode" to req.expansionMode,
                        "branchCount" to req.branchCount.coerceIn(1, 500).toLong(),
                        "multiCityPlanJson" to req.multiCityPlanJson.trim().take(5000),
                        "status" to safeStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    suspend fun upsertEnquiry(uid: String, enquiry: EnquiryEntity): Result<Unit> {
        val safeId = sanitizeId(enquiry.id, "enq")
        val path = "users/$uid/enquiries/$safeId"
        return runFirestoreWrite(OperationType.WRITE, path) {
            val docRef = firestore.collection("users").document(uid)
                .collection("enquiries").document(safeId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "propertyId" to sanitizeId(enquiry.propertyId, "prop"),
                        "propertyTitle" to enquiry.propertyTitle.trim().ifBlank { "Property" }.take(150),
                        "propertyCity" to enquiry.propertyCity.trim().ifBlank { "Bengaluru" }.take(80),
                        "tenantName" to enquiry.tenantName.trim().ifBlank { "Renter" }.take(100),
                        "businessName" to enquiry.businessName.trim().take(120),
                        "brokerUserId" to enquiry.brokerUserId.trim().ifBlank { "broker_1" }.take(128),
                        "assignedBrokerName" to enquiry.assignedBrokerName.trim().ifBlank { "Owner / Broker" }.take(100),
                        "message" to enquiry.message.trim().ifBlank { "Interested in this listing." }.take(1000),
                        "stage" to enquiry.stage.name,
                        "followUpDate" to enquiry.followUpDate.trim().take(80),
                        "internalNotes" to enquiry.internalNotes.trim().take(1000),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "stage" to enquiry.stage.name,
                        "followUpDate" to enquiry.followUpDate.trim().take(80),
                        "internalNotes" to enquiry.internalNotes.trim().take(1000),
                        "brokerUserId" to enquiry.brokerUserId.trim().ifBlank { "broker_1" }.take(128),
                        "assignedBrokerName" to enquiry.assignedBrokerName.trim().ifBlank { "Owner / Broker" }.take(100),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    suspend fun upsertSiteVisit(uid: String, visit: SiteVisitEntity): Result<Unit> {
        val safeId = sanitizeId(visit.id, "visit")
        val path = "users/$uid/site_visits/$safeId"
        return runFirestoreWrite(OperationType.WRITE, path) {
            val docRef = firestore.collection("users").document(uid)
                .collection("site_visits").document(safeId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "propertyId" to sanitizeId(visit.propertyId, "prop"),
                        "propertyTitle" to visit.propertyTitle.trim().ifBlank { "Property" }.take(150),
                        "tenantName" to visit.tenantName.trim().ifBlank { "Visitor" }.take(100),
                        "brokerUserId" to visit.brokerUserId.trim().ifBlank { "broker_1" }.take(128),
                        "brokerName" to visit.brokerName.trim().ifBlank { "Owner / Broker" }.take(100),
                        "scheduledDate" to visit.scheduledDate.trim().ifBlank { "Tomorrow" }.take(60),
                        "scheduledSlot" to visit.scheduledSlot.trim().ifBlank { "11:00 AM IST" }.take(60),
                        "status" to visit.status.name,
                        "notes" to visit.notes.trim().take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "status" to visit.status.name,
                        "scheduledDate" to visit.scheduledDate.trim().ifBlank { "Tomorrow" }.take(60),
                        "scheduledSlot" to visit.scheduledSlot.trim().ifBlank { "11:00 AM IST" }.take(60),
                        "notes" to visit.notes.trim().take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    suspend fun createReport(uid: String, report: ReportEntity): Result<Unit> {
        val safeId = sanitizeId(report.id, "rep")
        val path = "users/$uid/reports/$safeId"
        return runFirestoreWrite(OperationType.CREATE, path) {
            val safeTargetType = if (report.targetType in listOf("LISTING", "BROKER", "FLATMATE", "COMPLAINT")) report.targetType else "LISTING"
            firestore.collection("users").document(uid)
                .collection("reports").document(safeId)
                .set(
                    mapOf(
                        "userId" to uid,
                        "targetType" to safeTargetType,
                        "targetId" to report.targetId.trim().ifBlank { "unknown" }.take(128),
                        "targetTitle" to report.targetTitle.trim().ifBlank { "Listing" }.take(150),
                        "reason" to report.reason.trim().ifBlank { "Reported listing" }.take(200),
                        "details" to report.details.trim().take(1000),
                        "status" to "OPEN",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }
    }

    suspend fun upsertCollaboration(uid: String, collab: BrokerCollaborationEntity): Result<Unit> {
        val safeId = sanitizeId(collab.id, "collab")
        val path = "collaborations/$safeId"
        return runFirestoreWrite(OperationType.WRITE, path) {
            val docRef = firestore.collection("collaborations").document(safeId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val listingBrokerUid = collab.listingBrokerId.trim().ifBlank { "broker_1" }.take(128)
                docRef.set(
                    mapOf(
                        "propertyId" to sanitizeId(collab.propertyId, "prop"),
                        "propertyTitle" to collab.propertyTitle.trim().ifBlank { "Property" }.take(150),
                        "listingBrokerUid" to listingBrokerUid,
                        "listingBrokerName" to collab.listingBrokerName.trim().ifBlank { "Listing Broker" }.take(100),
                        "partnerBrokerUid" to uid,
                        "partnerBrokerName" to collab.partnerBrokerName.trim().ifBlank { "Partner Broker" }.take(100),
                        "participantUids" to listOf(listingBrokerUid, uid),
                        "requirementSummary" to collab.requirementSummary.trim().ifBlank { "Client space requirement" }.take(500),
                        "clientInfoShared" to false,
                        "agreedBrokerageSplit" to collab.agreedBrokerageSplit.trim().ifBlank { "50:50 Co-Broke" }.take(120),
                        "status" to CollaborationStatus.PENDING.name,
                        "auditHistory" to collab.auditHistory.take(4000),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val currentStatus = snap.getString("status")
                if (currentStatus != CollaborationStatus.COMPLETED.name && currentStatus != CollaborationStatus.DECLINED.name) {
                    docRef.update(
                        mapOf(
                            "status" to collab.status.name,
                            "clientInfoShared" to collab.clientInfoShared,
                            "auditHistory" to collab.auditHistory.take(4000),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
        }
    }

    suspend fun upsertImportBatch(uid: String, batch: ImportBatchEntity): Result<Unit> {
        val safeId = sanitizeId(batch.id, "batch")
        val path = "users/$uid/import_batches/$safeId"
        return runFirestoreWrite(OperationType.WRITE, path) {
            val docRef = firestore.collection("users").document(uid)
                .collection("import_batches").document(safeId)
            val snap = docRef.get().await()
            val safeStatus = if (batch.status in listOf("PROCESSING", "READY_FOR_REVIEW", "COMPLETED")) batch.status else "READY_FOR_REVIEW"
            if (!snap.exists()) {
                docRef.set(
                    mapOf<String, Any?>(
                        "sourceType" to batch.sourceType.name,
                        "sourceLabel" to batch.sourceLabel.trim().ifBlank { "Import Batch" }.take(150),
                        "sourceGroupName" to batch.sourceGroupName.trim().take(150),
                        "batchKind" to batch.batchKind.trim().ifBlank { "ADMIN_WHATSAPP" }.take(60),
                        "submittedByUserId" to uid,
                        "submittedByName" to batch.submittedByName.trim().ifBlank { "Admin" }.take(100),
                        "totalItems" to batch.totalItems.coerceIn(0, 1000).toLong(),
                        "processedItems" to batch.processedItems.coerceIn(0, 1000).toLong(),
                        "approvedCount" to batch.approvedCount.coerceIn(0, 1000).toLong(),
                        "status" to safeStatus,
                        "auditNote" to batch.auditNote.trim().take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                ).await()
            } else {
                docRef.update(
                    mapOf<String, Any?>(
                        "processedItems" to batch.processedItems.coerceIn(0, 1000).toLong(),
                        "approvedCount" to batch.approvedCount.coerceIn(0, 1000).toLong(),
                        "status" to safeStatus,
                        "auditNote" to batch.auditNote.trim().take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                ).await()
            }
        }
    }

    suspend fun upsertImportRecord(uid: String, record: PropertyImportRecordEntity): Result<Unit> {
        val safeId = sanitizeId(record.id, "imp")
        val path = "users/$uid/property_import_records/$safeId"
        return runFirestoreWrite(OperationType.WRITE, path) {
            val docRef = firestore.collection("users").document(uid)
                .collection("property_import_records").document(safeId)
            val snap = docRef.get().await()
            val safeBatchId = sanitizeId(record.batchId, "batch")
            val safeRaw = record.rawAdvertisementText.trim().ifBlank { "Imported property ad" }.take(8000)
            val safeCarpet = record.carpetAreaSqFt.coerceIn(0, 10_000_000).toLong()
            val safeBuiltUp = record.builtUpAreaSqFt.coerceIn(0, 10_000_000).toLong()
            val safeRent = record.monthlyRentInr.coerceIn(0L, 1_000_000_000L)
            val safeDeposit = record.securityDepositInr.coerceIn(0L, 5_000_000_000L)
            val safeMaint = record.maintenanceInr.coerceIn(0L, 100_000_000L)
            val safeDupScore = record.potentialDuplicateScore.coerceIn(0, 100).toLong()
            val allConsents = record.authorizationConfirmed &&
                record.contactPhotoConsentConfirmed &&
                record.brokerFactsConfirmed &&
                record.historicalStatus != HistoricalDataStatus.HISTORICAL
            val safeStatus = if (record.status == ImportRecordStatus.PUBLISHED && !allConsents) {
                ImportRecordStatus.PRIVATE_DRAFT.name
            } else {
                record.status.name
            }

            if (!snap.exists()) {
                val createStatus = if (safeStatus in listOf("EXTRACTED", "PRIVATE_DRAFT")) safeStatus else ImportRecordStatus.EXTRACTED.name
                docRef.set(
                    mapOf<String, Any?>(
                        "batchId" to safeBatchId,
                        "sourceType" to record.sourceType.name,
                        "sourceReference" to record.sourceReference.trim().ifBlank { "Imported Source" }.take(200),
                        "rawAdvertisementText" to safeRaw,
                        "submittedByUserId" to uid,
                        "submittedByName" to record.submittedByName.trim().ifBlank { "Admin" }.take(100),
                        "title" to record.title.trim().take(150),
                        "category" to record.category.name,
                        "bhkType" to record.bhkType.name,
                        "bathrooms" to record.bathrooms.coerceIn(0, 50).toLong(),
                        "maintenanceInr" to safeMaint,
                        "hasAc" to record.hasAc,
                        "hasKitchen" to record.hasKitchen,
                        "roomSharingType" to record.roomSharingType.name,
                        "messageClass" to record.messageClass.name,
                        "sourceGroupName" to record.sourceGroupName.trim().take(150),
                        "originalMessageTimestampMs" to record.originalMessageTimestampMs.coerceAtLeast(0L),
                        "originalMessageDate" to record.originalMessageDate.trim().take(80),
                        "extractionConfidence" to record.extractionConfidence.coerceIn(0, 100).toLong(),
                        "historicalStatus" to record.historicalStatus.name,
                        "publishingPermissionStatus" to record.publishingPermissionStatus.name,
                        "whatsappMediaAttachedCsv" to record.whatsappMediaAttachedCsv.trim().take(1500),
                        "duplicateMessageHash" to record.duplicateMessageHash.trim().take(128),
                        "city" to record.city.trim().take(80),
                        "locality" to record.locality.trim().take(120),
                        "address" to record.address.trim().take(300),
                        "pinCode" to record.pinCode.trim().take(10),
                        "carpetAreaSqFt" to safeCarpet,
                        "builtUpAreaSqFt" to safeBuiltUp,
                        "monthlyRentInr" to safeRent,
                        "securityDepositInr" to safeDeposit,
                        "floorLabel" to record.floorLabel.trim().take(80),
                        "furnishingStatus" to record.furnishingStatus.name,
                        "amenitiesCsv" to record.amenitiesCsv.trim().take(500),
                        "brokerageTerms" to record.brokerageTerms.trim().take(200),
                        "availabilityDate" to record.availabilityDate.trim().take(80),
                        "photoRefsCsv" to record.photoRefsCsv.trim().take(1000),
                        "extractedContactHint" to record.extractedContactHint.trim().take(200),
                        "missingFieldsCsv" to record.missingFieldsCsv.trim().take(500),
                        "validationWarningsCsv" to record.validationWarningsCsv.trim().take(1500),
                        "potentialDuplicatePropertyId" to record.potentialDuplicatePropertyId.trim().take(128),
                        "potentialDuplicateTitle" to record.potentialDuplicateTitle.trim().take(150),
                        "potentialDuplicateOwnerId" to record.potentialDuplicateOwnerId.trim().take(128),
                        "potentialDuplicateScore" to safeDupScore,
                        "duplicateMatchReason" to record.duplicateMatchReason.trim().take(500),
                        "authorizationStatus" to record.authorizationStatus.name,
                        "authorizationConfirmed" to record.authorizationConfirmed,
                        "contactPhotoConsentConfirmed" to record.contactPhotoConsentConfirmed,
                        "brokerFactsConfirmed" to record.brokerFactsConfirmed,
                        "status" to createStatus,
                        "linkedPropertyId" to record.linkedPropertyId.trim().take(128),
                        "adminReviewNotes" to record.adminReviewNotes.trim().take(500),
                        "auditHistory" to record.auditHistory.trim().take(4000),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                ).await()
            } else {
                docRef.update(
                    mapOf<String, Any?>(
                        "title" to record.title.trim().take(150),
                        "category" to record.category.name,
                        "bhkType" to record.bhkType.name,
                        "bathrooms" to record.bathrooms.coerceIn(0, 50).toLong(),
                        "maintenanceInr" to safeMaint,
                        "hasAc" to record.hasAc,
                        "hasKitchen" to record.hasKitchen,
                        "roomSharingType" to record.roomSharingType.name,
                        "messageClass" to record.messageClass.name,
                        "historicalStatus" to record.historicalStatus.name,
                        "publishingPermissionStatus" to record.publishingPermissionStatus.name,
                        "city" to record.city.trim().take(80),
                        "locality" to record.locality.trim().take(120),
                        "address" to record.address.trim().take(300),
                        "pinCode" to record.pinCode.trim().take(10),
                        "carpetAreaSqFt" to safeCarpet,
                        "builtUpAreaSqFt" to safeBuiltUp,
                        "monthlyRentInr" to safeRent,
                        "securityDepositInr" to safeDeposit,
                        "floorLabel" to record.floorLabel.trim().take(80),
                        "furnishingStatus" to record.furnishingStatus.name,
                        "amenitiesCsv" to record.amenitiesCsv.trim().take(500),
                        "brokerageTerms" to record.brokerageTerms.trim().take(200),
                        "availabilityDate" to record.availabilityDate.trim().take(80),
                        "photoRefsCsv" to record.photoRefsCsv.trim().take(1000),
                        "extractedContactHint" to record.extractedContactHint.trim().take(200),
                        "missingFieldsCsv" to record.missingFieldsCsv.trim().take(500),
                        "validationWarningsCsv" to record.validationWarningsCsv.trim().take(1500),
                        "potentialDuplicatePropertyId" to record.potentialDuplicatePropertyId.trim().take(128),
                        "potentialDuplicateTitle" to record.potentialDuplicateTitle.trim().take(150),
                        "potentialDuplicateOwnerId" to record.potentialDuplicateOwnerId.trim().take(128),
                        "potentialDuplicateScore" to safeDupScore,
                        "duplicateMatchReason" to record.duplicateMatchReason.trim().take(500),
                        "authorizationStatus" to record.authorizationStatus.name,
                        "authorizationConfirmed" to record.authorizationConfirmed,
                        "contactPhotoConsentConfirmed" to record.contactPhotoConsentConfirmed,
                        "brokerFactsConfirmed" to record.brokerFactsConfirmed,
                        "status" to safeStatus,
                        "linkedPropertyId" to record.linkedPropertyId.trim().take(128),
                        "adminReviewNotes" to record.adminReviewNotes.trim().take(500),
                        "auditHistory" to record.auditHistory.trim().take(4000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                ).await()
            }
        }
    }

    suspend fun addPropertyPassportEvent(uid: String, event: PropertyPassportEventEntity): Result<Unit> {
        val safePropId = sanitizeId(event.propertyId, "prop")
        val safeEventId = sanitizeId(event.id, "evt")
        val path = "properties/$safePropId/passport_events/$safeEventId"
        return runFirestoreWrite(OperationType.CREATE, path) {
            val propSnap = firestore.collection("properties").document(safePropId).get().await()
            if (propSnap.exists() && propSnap.getString("ownerUid") == uid) {
                firestore.collection("properties").document(safePropId)
                    .collection("passport_events").document(safeEventId)
                    .set(
                        mapOf(
                            "propertyId" to safePropId,
                            "eventType" to event.eventType.trim().ifBlank { "UPDATED" }.take(60),
                            "title" to event.title.trim().ifBlank { "Passport Updated" }.take(150),
                            "detail" to event.detail.trim().ifBlank { "Property status or record updated." }.take(1000),
                            "actorName" to event.actorName.trim().ifBlank { "Owner / Broker" }.take(100),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }
        }
    }

    suspend fun upsertLeaseRecord(uid: String, lease: LeaseRecordEntity): Result<Unit> {
        val safeId = sanitizeId(lease.id, "lease")
        val path = "users/$uid/lease_records/$safeId"
        return runFirestoreWrite(OperationType.WRITE, path) {
            val docRef = firestore.collection("users").document(uid)
                .collection("lease_records").document(safeId)
            val snap = docRef.get().await()
            val safeSourceType = if (lease.sourceType in listOf("PASTED_TEXT", "PDF_DOCUMENT", "TEXT_FILE", "IMAGE_PAGES")) lease.sourceType else "PASTED_TEXT"
            val safeReminder = lease.reminderEnabled && lease.humanReviewedConfirmed
            val safeRent = lease.monthlyRentInr.coerceIn(0L, 1_000_000_000L)
            val safeDeposit = lease.securityDepositInr.coerceIn(0L, 5_000_000_000L)

            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "ownerUserId" to uid,
                        "propertyId" to lease.propertyId.trim().take(128),
                        "propertyTitle" to lease.propertyTitle.trim().take(150),
                        "documentName" to lease.documentName.trim().ifBlank { "Rental Agreement" }.take(150),
                        "sourceType" to safeSourceType,
                        "rawDocumentExcerpt" to lease.rawDocumentExcerpt.trim().ifBlank { "Lease excerpt" }.take(8000),
                        "landlordName" to lease.landlordName.trim().take(120),
                        "tenantName" to lease.tenantName.trim().take(120),
                        "monthlyRentInr" to safeRent,
                        "securityDepositInr" to safeDeposit,
                        "leaseStartDate" to lease.leaseStartDate.trim().take(80),
                        "leaseEndDate" to lease.leaseEndDate.trim().take(80),
                        "lockInPeriod" to lease.lockInPeriod.trim().take(120),
                        "noticePeriod" to lease.noticePeriod.trim().take(120),
                        "escalationClause" to lease.escalationClause.trim().take(300),
                        "escalationQuote" to lease.escalationQuote.trim().take(600),
                        "lockInQuote" to lease.lockInQuote.trim().take(600),
                        "noticeQuote" to lease.noticeQuote.trim().take(600),
                        "renewalDate" to lease.renewalDate.trim().take(80),
                        "renewalQuote" to lease.renewalQuote.trim().take(600),
                        "maintenanceTerms" to lease.maintenanceTerms.trim().take(400),
                        "maintenanceQuote" to lease.maintenanceQuote.trim().take(600),
                        "reminderDate" to lease.reminderDate.trim().take(80),
                        "reminderEnabled" to safeReminder,
                        "humanReviewedConfirmed" to lease.humanReviewedConfirmed,
                        "reviewNotes" to lease.reviewNotes.trim().take(1000),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "propertyId" to lease.propertyId.trim().take(128),
                        "propertyTitle" to lease.propertyTitle.trim().take(150),
                        "documentName" to lease.documentName.trim().ifBlank { "Rental Agreement" }.take(150),
                        "landlordName" to lease.landlordName.trim().take(120),
                        "tenantName" to lease.tenantName.trim().take(120),
                        "monthlyRentInr" to safeRent,
                        "securityDepositInr" to safeDeposit,
                        "leaseStartDate" to lease.leaseStartDate.trim().take(80),
                        "leaseEndDate" to lease.leaseEndDate.trim().take(80),
                        "lockInPeriod" to lease.lockInPeriod.trim().take(120),
                        "noticePeriod" to lease.noticePeriod.trim().take(120),
                        "escalationClause" to lease.escalationClause.trim().take(300),
                        "escalationQuote" to lease.escalationQuote.trim().take(600),
                        "lockInQuote" to lease.lockInQuote.trim().take(600),
                        "noticeQuote" to lease.noticeQuote.trim().take(600),
                        "renewalDate" to lease.renewalDate.trim().take(80),
                        "renewalQuote" to lease.renewalQuote.trim().take(600),
                        "maintenanceTerms" to lease.maintenanceTerms.trim().take(400),
                        "maintenanceQuote" to lease.maintenanceQuote.trim().take(600),
                        "reminderDate" to lease.reminderDate.trim().take(80),
                        "reminderEnabled" to safeReminder,
                        "humanReviewedConfirmed" to lease.humanReviewedConfirmed,
                        "reviewNotes" to lease.reviewNotes.trim().take(1000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    suspend fun deleteLeaseRecord(uid: String, leaseId: String): Result<Unit> {
        val safeId = sanitizeId(leaseId, "lease")
        val path = "users/$uid/lease_records/$safeId"
        return runFirestoreWrite(OperationType.DELETE, path) {
            firestore.collection("users").document(uid)
                .collection("lease_records").document(safeId)
                .delete()
                .await()
        }
    }

    suspend fun addAuditLog(uid: String, log: AuditLogEntity): Result<Unit> {
        val safeId = sanitizeId(log.id, "audit")
        val path = "users/$uid/audit_logs/$safeId"
        return runFirestoreWrite(OperationType.CREATE, path) {
            firestore.collection("users").document(uid)
                .collection("audit_logs").document(safeId)
                .set(
                    mapOf(
                        "actorUserId" to uid,
                        "actorName" to log.actorName.trim().ifBlank { "Member" }.take(100),
                        "actorRole" to log.actorRole.trim().ifBlank { "USER" }.take(60),
                        "action" to log.action.trim().ifBlank { "ACTION" }.take(80),
                        "targetType" to log.targetType.trim().ifBlank { "RECORD" }.take(60),
                        "targetId" to log.targetId.trim().ifBlank { "unknown" }.take(128),
                        "detail" to log.detail.trim().ifBlank { "Recorded action" }.take(1000),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }
    }

    fun observeWhatsAppCandidates(): Flow<List<WhatsAppImportCandidateEntity>> = callbackFlow {
        val path = "whatsapp_import_candidates"
        val registration = firestore.collection("whatsapp_import_candidates")
            .orderBy("sourceRowNumber", Query.Direction.ASCENDING)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, path)
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    doc.toObject(FirestoreWhatsAppCandidate::class.java)?.toLocalEntity()
                }.orEmpty()
                trySend(list)
            }
        awaitClose { registration.remove() }
    }

    data class WhatsAppBatchImportSummary(
        val importedCount: Int,
        val skippedExistingCount: Int
    )

    suspend fun upsertWhatsAppCandidate(uid: String, candidate: WhatsAppImportCandidateEntity): Result<Unit> {
        val safeId = sanitizeId(candidate.id, "wac")
        val path = "whatsapp_import_candidates/$safeId"
        return runFirestoreWrite(OperationType.WRITE, path) {
            val docRef = firestore.collection("whatsapp_import_candidates").document(safeId)
            val snap = docRef.get().await()
            val canBeVerified = candidate.availabilityConfirmed &&
                candidate.detailsConfirmed &&
                candidate.permissionConfirmed &&
                WhatsAppCandidateCsvEngine.isEligibleForPropertyConversion(candidate.messageClass)
            val safeStatus = if (candidate.reviewStatus == CandidateReviewStatus.VERIFIED &&
                (candidate.convertedPropertyId.isBlank() || !canBeVerified)
            ) {
                CandidateReviewStatus.NEEDS_CONFIRMATION.name
            } else {
                candidate.reviewStatus.name
            }

            if (!snap.exists()) {
                val createStatus = if (safeStatus == CandidateReviewStatus.VERIFIED.name) {
                    CandidateReviewStatus.NEEDS_CONFIRMATION.name
                } else {
                    safeStatus
                }
                docRef.set(buildWhatsAppCandidatePayload(uid, candidate, createStatus, isCreate = true)).await()
            } else {
                docRef.update(buildWhatsAppCandidateUpdatePayload(candidate, safeStatus)).await()
            }
        }
    }

    suspend fun insertWhatsAppCandidatesBatchSkipExisting(
        uid: String,
        candidates: List<WhatsAppImportCandidateEntity>,
        onProgress: (processed: Int, total: Int) -> Unit = { _, _ -> }
    ): Result<WhatsAppBatchImportSummary> {
        if (Firebase.auth.currentUser == null) {
            return Result.failure(IllegalStateException("Sign in with Google as an authorized admin to sync candidates."))
        }
        val path = "whatsapp_import_candidates"
        return try {
            val existingIds = firestore.collection("whatsapp_import_candidates")
                .get()
                .await()
                .documents
                .map { it.id }
                .toSet()

            val uniqueIncoming = candidates.distinctBy { sanitizeId(it.id, "wac") }
            val toInsert = uniqueIncoming.filter { sanitizeId(it.id, "wac") !in existingIds }
            val skippedCount = candidates.size - toInsert.size
            var committed = 0

            toInsert.chunked(400).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { candidate ->
                    val safeId = sanitizeId(candidate.id, "wac")
                    val docRef = firestore.collection("whatsapp_import_candidates").document(safeId)
                    val initialStatus = if (candidate.reviewStatus == CandidateReviewStatus.VERIFIED) {
                        CandidateReviewStatus.NEEDS_CONFIRMATION.name
                    } else {
                        candidate.reviewStatus.name
                    }
                    batch.set(docRef, buildWhatsAppCandidatePayload(uid, candidate, initialStatus, isCreate = true))
                }
                batch.commit().await()
                committed += chunk.size
                onProgress(committed, toInsert.size)
            }
            Result.success(WhatsAppBatchImportSummary(importedCount = toInsert.size, skippedExistingCount = skippedCount))
        } catch (e: CancellationException) {
            val fsEx = extractRootCause(e)
            if (fsEx != null) {
                handleFirestoreError(fsEx, OperationType.WRITE, path)
                Result.failure(fsEx)
            } else {
                throw e
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWhatsAppCandidatesBatch(candidates: List<WhatsAppImportCandidateEntity>): Result<Unit> {
        val path = "whatsapp_import_candidates"
        return runFirestoreWrite(OperationType.UPDATE, path) {
            candidates.chunked(400).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { candidate ->
                    val safeId = sanitizeId(candidate.id, "wac")
                    val docRef = firestore.collection("whatsapp_import_candidates").document(safeId)
                    val canBeVerified = candidate.availabilityConfirmed &&
                        candidate.detailsConfirmed &&
                        candidate.permissionConfirmed &&
                        WhatsAppCandidateCsvEngine.isEligibleForPropertyConversion(candidate.messageClass)
                    val safeStatus = if (candidate.reviewStatus == CandidateReviewStatus.VERIFIED &&
                        (candidate.convertedPropertyId.isBlank() || !canBeVerified)
                    ) {
                        CandidateReviewStatus.NEEDS_CONFIRMATION.name
                    } else {
                        candidate.reviewStatus.name
                    }
                    batch.update(docRef, buildWhatsAppCandidateUpdatePayload(candidate, safeStatus))
                }
                batch.commit().await()
            }
        }
    }

    suspend fun upsertWhatsAppCandidatesBatch(uid: String, candidates: List<WhatsAppImportCandidateEntity>): Result<Unit> {
        return insertWhatsAppCandidatesBatchSkipExisting(uid, candidates).map { Unit }
    }

    suspend fun deleteWhatsAppCandidatesBatch(
        candidateIds: List<String>,
        onProgress: (deleted: Int, total: Int) -> Unit = { _, _ -> }
    ): Result<Int> {
        val path = "whatsapp_import_candidates"
        val cleanIds = candidateIds
            .map { sanitizeId(it, "wac") }
            .distinct()
            .filter { it.isNotBlank() }
        if (cleanIds.isEmpty()) return Result.success(0)
        return try {
            var deleted = 0
            cleanIds.chunked(400).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { safeId ->
                    batch.delete(firestore.collection("whatsapp_import_candidates").document(safeId))
                }
                batch.commit().await()
                deleted += chunk.size
                onProgress(deleted, cleanIds.size)
            }
            Result.success(deleted)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchWhatsAppCandidateIdsFromServer(): Result<Set<String>> {
        if (Firebase.auth.currentUser == null) {
            return Result.failure(IllegalStateException("Sign in to verify cloud counts."))
        }
        return try {
            val snap = firestore.collection("whatsapp_import_candidates")
                .get(Source.SERVER)
                .await()
            Result.success(snap.documents.map { it.id }.toSet())
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "whatsapp_import_candidates")
            Result.failure(e)
        }
    }

    private fun buildWhatsAppCandidatePayload(
        uid: String,
        c: WhatsAppImportCandidateEntity,
        statusName: String,
        isCreate: Boolean
    ): Map<String, Any> = buildMap {
        put("batchId", sanitizeId(c.batchId, "wacsv"))
        put("sourceFileName", c.sourceFileName.trim().ifBlank { "whatsapp_import.csv" }.take(150))
        put("sourceRowNumber", c.sourceRowNumber.coerceAtLeast(0).toLong())
        put("sourceReference", c.sourceReference.trim().ifBlank { "CSV Row" }.take(200))
        put("sourceGroupName", c.sourceGroupName.trim().take(150))
        put("senderName", c.senderName.trim().take(120))
        put("originalMessageDate", c.originalMessageDate.trim().take(80))
        put("originalMessageTimestampMs", c.originalMessageTimestampMs.coerceAtLeast(0L))
        put("rawMessageText", c.rawMessageText.trim().ifBlank { "Imported WhatsApp message" }.take(8000))
        put("rawContactPhone", c.rawContactPhone.trim().take(60))
        put("maskedContactHint", c.maskedContactHint.trim().take(80))
        put("messageClass", c.messageClass.name)
        put("classificationConfidence", c.classificationConfidence.coerceIn(0, 100).toLong())
        put("extractedTitle", c.extractedTitle.trim().take(160))
        put("category", c.category.name)
        put("bhkType", c.bhkType.name)
        put("city", c.city.trim().take(80))
        put("locality", c.locality.trim().take(120))
        put("monthlyRentInr", c.monthlyRentInr.coerceIn(0L, 1_000_000_000L))
        put("securityDepositInr", c.securityDepositInr.coerceIn(0L, 5_000_000_000L))
        put("carpetAreaSqFt", c.carpetAreaSqFt.coerceIn(0, 10_000_000).toLong())
        put("furnishingStatus", c.furnishingStatus.name)
        put("brokerageTerms", c.brokerageTerms.trim().take(200))
        put("availabilityDate", c.availabilityDate.trim().take(80))
        put("amenitiesCsv", c.amenitiesCsv.trim().take(500))
        put("historicalStatus", c.historicalStatus.name)
        put("reviewStatus", statusName)
        put("duplicateScore", c.duplicateScore.coerceIn(0, 100).toLong())
        put("duplicateCandidateId", c.duplicateCandidateId.trim().take(128))
        put("duplicatePropertyId", c.duplicatePropertyId.trim().take(128))
        put("duplicateReason", c.duplicateReason.trim().take(500))
        put("messageHash", c.messageHash.trim().take(128))
        put("availabilityConfirmed", if (isCreate) false else c.availabilityConfirmed)
        put("detailsConfirmed", if (isCreate) false else c.detailsConfirmed)
        put("permissionConfirmed", if (isCreate) false else c.permissionConfirmed)
        put("adminConfirmationNote", c.adminConfirmationNote.trim().take(500))
        put("convertedPropertyId", if (isCreate) "" else c.convertedPropertyId.trim().take(128))
        put("auditTrail", c.auditTrail.trim().take(4000))
        put("importedByUserId", uid)
        put("importedByName", c.importedByName.trim().ifBlank { "Admin" }.take(100))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    private fun buildWhatsAppCandidateUpdatePayload(
        c: WhatsAppImportCandidateEntity,
        statusName: String
    ): Map<String, Any> = mapOf(
        "messageClass" to c.messageClass.name,
        "classificationConfidence" to c.classificationConfidence.coerceIn(0, 100).toLong(),
        "extractedTitle" to c.extractedTitle.trim().take(160),
        "category" to c.category.name,
        "bhkType" to c.bhkType.name,
        "city" to c.city.trim().take(80),
        "locality" to c.locality.trim().take(120),
        "monthlyRentInr" to c.monthlyRentInr.coerceIn(0L, 1_000_000_000L),
        "securityDepositInr" to c.securityDepositInr.coerceIn(0L, 5_000_000_000L),
        "carpetAreaSqFt" to c.carpetAreaSqFt.coerceIn(0, 10_000_000).toLong(),
        "furnishingStatus" to c.furnishingStatus.name,
        "brokerageTerms" to c.brokerageTerms.trim().take(200),
        "availabilityDate" to c.availabilityDate.trim().take(80),
        "amenitiesCsv" to c.amenitiesCsv.trim().take(500),
        "historicalStatus" to c.historicalStatus.name,
        "reviewStatus" to statusName,
        "duplicateScore" to c.duplicateScore.coerceIn(0, 100).toLong(),
        "duplicateCandidateId" to c.duplicateCandidateId.trim().take(128),
        "duplicatePropertyId" to c.duplicatePropertyId.trim().take(128),
        "duplicateReason" to c.duplicateReason.trim().take(500),
        "availabilityConfirmed" to c.availabilityConfirmed,
        "detailsConfirmed" to c.detailsConfirmed,
        "permissionConfirmed" to c.permissionConfirmed,
        "adminConfirmationNote" to c.adminConfirmationNote.trim().take(500),
        "convertedPropertyId" to c.convertedPropertyId.trim().take(128),
        "auditTrail" to c.auditTrail.trim().take(4000),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private suspend inline fun runFirestoreWrite(
        op: OperationType,
        path: String,
        crossinline block: suspend () -> Unit
    ): Result<Unit> {
        if (Firebase.auth.currentUser == null) {
            return Result.failure(IllegalStateException("User must be signed in for cloud sync."))
        }
        return try {
            block()
            Result.success(Unit)
        } catch (e: CancellationException) {
            val fsEx = extractRootCause(e)
            if (fsEx != null) {
                handleFirestoreError(fsEx, op, path)
                Result.failure(fsEx)
            } else {
                throw e
            }
        } catch (e: Exception) {
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }
}
