package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.CategoryItem
import com.example.data.model.CommunityPost
import com.example.data.model.CommunityReply
import com.example.data.model.ExplorerProfile
import com.example.data.model.LocationEditSuggestion
import com.example.data.model.LocationEntry
import com.example.data.model.LocationHistory
import com.example.data.model.LocationMedia
import com.example.data.model.LocationReport
import com.example.data.model.LocationStatus
import com.example.data.model.PlatformConfig
import com.example.data.model.SavedLocation
import com.example.data.model.UserActivity
import com.example.data.model.UserRole
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class PahadRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Google Sign-In required before Firestore access.")

    private fun isBootstrapAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true)
    }

    // --- ROLE & PROFILE ---

    fun observeEffectiveRole(uid: String): Flow<UserRole> {
        val adminFlow = db.collection("admins").document(uid).snapshots()
            .map { it.exists() }
            .catch { err ->
                if (err is CancellationException && !hasFirestoreCause(err)) throw err
                emit(false)
            }
        val modFlow = db.collection("moderators").document(uid).snapshots()
            .map { it.exists() }
            .catch { err ->
                if (err is CancellationException && !hasFirestoreCause(err)) throw err
                emit(false)
            }
        return combine(adminFlow, modFlow) { isAdminDoc, isModDoc ->
            when {
                isBootstrapAdmin() || isAdminDoc -> UserRole.ADMIN
                isModDoc -> UserRole.MODERATOR
                else -> UserRole.EXPLORER
            }
        }
    }

    fun observeMyProfile(uid: String): Flow<ExplorerProfile?> = flow {
        val path = "profiles/$uid"
        emitAll(
            db.collection("profiles").document(uid).snapshots()
                .map { snap -> snap.toObject(ExplorerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowErrorAndRethrow(error, OperationType.GET, path, uid) }
        )
    }

    fun observeAllProfiles(): Flow<List<ExplorerProfile>> = flow {
        val uid = requireUserId()
        val path = "profiles"
        emitAll(
            db.collection(path).snapshots()
                .map { snap -> snap.toObjects(ExplorerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowErrorAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    suspend fun ensureDefaultProfile(uid: String, displayName: String?): Result<Unit> {
        val path = "profiles/$uid"
        return try {
            val docRef = db.collection("profiles").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) return Result.success(Unit)

            val cleanName = displayName?.trim()?.takeIf { it.isNotBlank() } ?: "Himalayan Explorer"
            val baseHandle = cleanName.lowercase(Locale.US)
                .replace(Regex("[^a-z0-9_]"), "_")
                .replace(Regex("_+"), "_")
                .trim('_')
                .ifBlank { "explorer" }
                .take(18)
            val candidateHandle = "${baseHandle}_${uid.take(5).lowercase(Locale.US)}"
            val claimRef = db.collection("usernames").document(candidateHandle)
            val claimSnap = claimRef.get().await()
            val finalHandle = if (!claimSnap.exists()) {
                claimRef.set(
                    mapOf(
                        "userId" to uid,
                        "username" to candidateHandle,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                candidateHandle
            } else {
                "pahad_${uid.take(10).lowercase(Locale.US)}"
            }

            val payload = mapOf(
                "userId" to uid,
                "username" to finalHandle,
                "fullName" to cleanName.take(80),
                "biography" to "",
                "state" to "Uttarakhand",
                "role" to UserRole.EXPLORER.wireValue,
                "suspended" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        uid: String,
        fullName: String,
        username: String,
        state: String,
        biography: String,
        avatarData: String?
    ): Result<Unit> {
        val path = "profiles/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Cannot update another explorer's profile." }
            val trimmedName = fullName.trim()
            val cleanHandle = username.trim().lowercase(Locale.US)
            require(trimmedName.length in 1..80) { "Full name must be 1–80 characters." }
            require(cleanHandle.matches(Regex("^[a-z0-9_]{3,30}$"))) {
                "Username must be 3–30 lowercase letters, numbers, or underscores."
            }
            val currentDoc = db.collection("profiles").document(uid).get().await()
            val currentUsername = currentDoc.getString("username").orEmpty().lowercase(Locale.US)
            if (currentUsername != cleanHandle) {
                val claimRef = db.collection("usernames").document(cleanHandle)
                val claimSnap = claimRef.get().await()
                if (claimSnap.exists() && claimSnap.getString("userId") != uid) {
                    return Result.failure(IllegalStateException("Username @$cleanHandle is already claimed."))
                }
                claimRef.set(
                    mapOf(
                        "userId" to uid,
                        "username" to cleanHandle,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                if (currentUsername.isNotBlank() && currentUsername.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
                    runCatching { db.collection("usernames").document(currentUsername).delete().await() }
                }
            }

            val updatePayload = mutableMapOf<String, Any?>(
                "username" to cleanHandle,
                "fullName" to trimmedName,
                "state" to state.trim().take(60),
                "biography" to biography.trim().take(500),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (avatarData != null) {
                updatePayload["avatarData"] = avatarData.take(220_000)
            }
            @Suppress("UNCHECKED_CAST")
            db.collection("profiles").document(uid)
                .update(updatePayload.filterValues { it != null } as Map<String, Any>)
                .await()
            recordActivity(uid, "profile_updated", "Updated explorer journal profile", null)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteOwnAccountData(uid: String): Result<Unit> {
        val path = "profiles/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val savedSnaps = db.collection("users").document(uid).collection("saved_locations").get().await()
            for (doc in savedSnaps.documents) {
                doc.reference.delete().await()
            }
            val profileSnap = db.collection("profiles").document(uid).get().await()
            val handle = profileSnap.getString("username").orEmpty().lowercase(Locale.US)
            if (handle.isNotBlank()) {
                runCatching { db.collection("usernames").document(handle).delete().await() }
            }
            db.collection("profiles").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- LOCATIONS ---

    fun observeApprovedLocations(): Flow<List<LocationEntry>> = flow {
        val uid = requireUserId()
        val path = "locations"
        emitAll(
            db.collection(path)
                .whereEqualTo("status", LocationStatus.APPROVED.wireValue)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LocationEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.approvedAt ?: it.updatedAt ?: it.createdAt }
                }
                .catch { error -> logFlowErrorAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeMyLocations(uid: String): Flow<List<LocationEntry>> = flow {
        val path = "locations"
        emitAll(
            db.collection(path)
                .whereEqualTo("submittedBy", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LocationEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt }
                }
                .catch { error -> logFlowErrorAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeAllLocationsForModeration(): Flow<List<LocationEntry>> = flow {
        val uid = requireUserId()
        val path = "locations"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LocationEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt }
                }
                .catch { error -> logFlowErrorAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeLocation(locationId: String): Flow<LocationEntry?> = flow {
        val uid = requireUserId()
        val path = "locations/$locationId"
        emitAll(
            db.collection("locations").document(locationId).snapshots()
                .map { it.toObject(LocationEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowErrorAndRethrow(error, OperationType.GET, path, uid) }
        )
    }

    fun observeLocationMedia(locationId: String): Flow<List<LocationMedia>> = flow {
        val uid = requireUserId()
        val path = "location_media"
        emitAll(
            db.collection(path)
                .whereEqualTo("locationId", locationId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LocationMedia::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .catch { error -> logFlowErrorAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeLocationHistory(locationId: String): Flow<List<LocationHistory>> = flow {
        val uid = requireUserId()
        val path = "location_history"
        emitAll(
            db.collection(path)
                .whereEqualTo("locationId", locationId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LocationHistory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .catch { error -> logFlowErrorAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    suspend fun saveOrSubmitLocation(
        existingId: String?,
        draft: LocationEntry,
        newPhotos: List<Pair<String, String>>, // Pair(mediaData, mediaType)
        submitForReview: Boolean,
        submittedByName: String
    ): Result<String> {
        val path = if (existingId.isNullOrBlank()) "locations" else "locations/$existingId"
        return try {
            val uid = requireUserId()
            require(draft.name.trim().length in 2..120) { "Location name must be 2–120 characters." }
            require(draft.description.trim().length in 10..600) { "Short description must be 10–600 characters." }
            require(draft.state.trim().length in 2..60) { "State is required." }
            require(draft.district.trim().length in 2..60) { "District is required." }
            require(draft.latitude in -90.0..90.0 && draft.longitude in -180.0..180.0) {
                "Coordinates must be valid latitude/longitude."
            }

            val status = if (submitForReview) LocationStatus.PENDING_REVIEW.wireValue else LocationStatus.DRAFT.wireValue
            val slug = draft.name.trim().lowercase(Locale.US)
                .replace(Regex("[^a-z0-9]+"), "-")
                .trim('-')
                .ifBlank { "pahad-site" }
                .take(120)

            val docRef = if (existingId.isNullOrBlank()) {
                db.collection("locations").document()
            } else {
                db.collection("locations").document(existingId)
            }
            val locationId = docRef.id
            val primaryImg = newPhotos.firstOrNull()?.first ?: draft.primaryImageData.takeIf { it.isNotBlank() }

            if (existingId.isNullOrBlank()) {
                val payload = mapOf(
                    "name" to draft.name.trim(),
                    "alternativeName" to draft.alternativeName.trim().takeIf { it.isNotBlank() },
                    "slug" to slug,
                    "description" to draft.description.trim(),
                    "state" to draft.state.trim(),
                    "district" to draft.district.trim(),
                    "tehsil" to draft.tehsil.trim().takeIf { it.isNotBlank() },
                    "village" to draft.village.trim().takeIf { it.isNotBlank() },
                    "landmark" to draft.landmark.trim().takeIf { it.isNotBlank() },
                    "latitude" to draft.latitude,
                    "longitude" to draft.longitude,
                    "elevationMeters" to draft.elevationMeters,
                    "coordinatesProtected" to draft.coordinatesProtected,
                    "category" to draft.category.ifBlank { "Other" },
                    "tags" to draft.tags.take(10),
                    "historicalBackground" to draft.historicalBackground.trim().takeIf { it.isNotBlank() },
                    "knownHistory" to draft.knownHistory.trim().takeIf { it.isNotBlank() },
                    "localLegends" to draft.localLegends.trim().takeIf { it.isNotBlank() },
                    "paranormalClaims" to draft.paranormalClaims.trim().takeIf { it.isNotBlank() },
                    "reportedIncidents" to draft.reportedIncidents.trim().takeIf { it.isNotBlank() },
                    "architecturalInfo" to draft.architecturalInfo.trim().takeIf { it.isNotBlank() },
                    "whyInteresting" to draft.whyInteresting.trim().takeIf { it.isNotBlank() },
                    "additionalNotes" to draft.additionalNotes.trim().takeIf { it.isNotBlank() },
                    "condition" to draft.condition,
                    "accessibility" to draft.accessibility,
                    "safetyHazards" to draft.safetyHazards.take(12),
                    "informationSources" to draft.informationSources.trim().takeIf { it.isNotBlank() },
                    "submittedBy" to uid,
                    "submittedByName" to submittedByName.take(80),
                    "status" to status,
                    "mediaCount" to newPhotos.size.toLong(),
                    "primaryImageData" to primaryImg,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                @Suppress("UNCHECKED_CAST")
                docRef.set(payload as Map<String, Any>).await()
            } else {
                val updateMap = mapOf(
                    "name" to draft.name.trim(),
                    "alternativeName" to draft.alternativeName.trim(),
                    "slug" to slug,
                    "description" to draft.description.trim(),
                    "state" to draft.state.trim(),
                    "district" to draft.district.trim(),
                    "tehsil" to draft.tehsil.trim(),
                    "village" to draft.village.trim(),
                    "landmark" to draft.landmark.trim(),
                    "latitude" to draft.latitude,
                    "longitude" to draft.longitude,
                    "elevationMeters" to draft.elevationMeters,
                    "coordinatesProtected" to draft.coordinatesProtected,
                    "category" to draft.category.ifBlank { "Other" },
                    "tags" to draft.tags.take(10),
                    "historicalBackground" to draft.historicalBackground.trim(),
                    "knownHistory" to draft.knownHistory.trim(),
                    "localLegends" to draft.localLegends.trim(),
                    "paranormalClaims" to draft.paranormalClaims.trim(),
                    "reportedIncidents" to draft.reportedIncidents.trim(),
                    "architecturalInfo" to draft.architecturalInfo.trim(),
                    "whyInteresting" to draft.whyInteresting.trim(),
                    "additionalNotes" to draft.additionalNotes.trim(),
                    "condition" to draft.condition,
                    "accessibility" to draft.accessibility,
                    "safetyHazards" to draft.safetyHazards.take(12),
                    "informationSources" to draft.informationSources.trim(),
                    "status" to status,
                    "mediaCount" to (draft.mediaCount + newPhotos.size),
                    "primaryImageData" to primaryImg,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                @Suppress("UNCHECKED_CAST")
                docRef.update(updateMap as Map<String, Any>).await()
            }

            // Upload newly picked photographs into location_media
            for ((mediaData, mediaType) in newPhotos) {
                val mediaPayload = mapOf(
                    "locationId" to locationId,
                    "uploadedBy" to uid,
                    "uploadedByName" to submittedByName.take(80),
                    "mediaData" to mediaData,
                    "mediaType" to mediaType,
                    "caption" to draft.name.trim().take(120),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                db.collection("location_media").document().set(mediaPayload).await()
            }

            recordLocationHistory(
                locationId = locationId,
                locationName = draft.name.trim(),
                changedBy = uid,
                changedByName = submittedByName,
                description = if (submitForReview) "Submitted location for verification" else "Saved draft entry",
                previousStatus = draft.status,
                newStatus = status
            )
            recordActivity(
                uid,
                if (submitForReview) "location_submitted" else "draft_saved",
                "${if (submitForReview) "Submitted" else "Saved draft"} ${draft.name.trim()}",
                locationId
            )
            Result.success(locationId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDraftLocation(locationId: String): Result<Unit> {
        val path = "locations/$locationId"
        return try {
            requireUserId()
            db.collection("locations").document(locationId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun uploadLocationPhoto(
        location: LocationEntry,
        mediaData: String,
        mediaType: String,
        caption: String,
        uploaderName: String
    ): Result<Unit> {
        val path = "location_media"
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "locationId" to location.id,
                "uploadedBy" to uid,
                "uploadedByName" to uploaderName.take(80),
                "mediaData" to mediaData,
                "mediaType" to mediaType,
                "caption" to caption.trim().take(300),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("location_media").document().set(payload).await()
            if (location.submittedBy == uid) {
                val updates = mutableMapOf<String, Any>(
                    "mediaCount" to (location.mediaCount + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (location.primaryImageData.isBlank()) {
                    updates["primaryImageData"] = mediaData
                }
                db.collection("locations").document(location.id).update(updates).await()
            }
            recordActivity(uid, "photo_uploaded", "Added photograph to ${location.name}", location.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun moderateLocation(
        location: LocationEntry,
        newStatus: LocationStatus,
        notes: String,
        moderatorName: String
    ): Result<Unit> {
        val path = "locations/${location.id}"
        return try {
            val uid = requireUserId()
            val payload = mutableMapOf<String, Any>(
                "status" to newStatus.wireValue,
                "moderationNotes" to notes.trim().take(1000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (newStatus == LocationStatus.APPROVED) {
                payload["approvedAt"] = FieldValue.serverTimestamp()
            }
            db.collection("locations").document(location.id).update(payload).await()
            recordLocationHistory(
                locationId = location.id,
                locationName = location.name,
                changedBy = uid,
                changedByName = moderatorName,
                description = "Moderation status changed to ${newStatus.label}: ${notes.ifBlank { "No notes" }}",
                previousStatus = location.status,
                newStatus = newStatus.wireValue
            )
            recordActivity(uid, "moderation_${newStatus.wireValue}", "${newStatus.label}: ${location.name}", location.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- SAVED COLLECTIONS ---

    fun observeSavedLocations(uid: String): Flow<List<SavedLocation>> = flow {
        val path = "users/$uid/saved_locations"
        emitAll(
            db.collection("users").document(uid).collection("saved_locations")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SavedLocation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .catch { error -> logFlowErrorAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    suspend fun toggleSaveLocation(
        uid: String,
        location: LocationEntry,
        collectionName: String,
        currentlySaved: Boolean
    ): Result<Unit> {
        val path = "users/$uid/saved_locations/${location.id}"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            val docRef = db.collection("users").document(uid).collection("saved_locations").document(location.id)
            if (currentlySaved) {
                docRef.delete().await()
            } else {
                docRef.set(
                    mapOf(
                        "locationId" to location.id,
                        "locationName" to location.name.take(120),
                        "collectionName" to collectionName.take(60),
                        "state" to location.state.take(60),
                        "category" to location.category.take(60),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun moveSavedToCollection(uid: String, locationId: String, collectionName: String): Result<Unit> {
        val path = "users/$uid/saved_locations/$locationId"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)
            db.collection("users").document(uid).collection("saved_locations").document(locationId)
                .update("collectionName", collectionName.take(60))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- REPORTS & EDIT SUGGESTIONS ---

    suspend fun submitReport(
        location: LocationEntry,
        reportType: String,
        description: String
    ): Result<Unit> {
        val path = "location_reports"
        return try {
            val uid = requireUserId()
            require(description.trim().length in 5..1000) { "Please provide at least 5 characters." }
            db.collection(path).document().set(
                mapOf(
                    "locationId" to location.id,
                    "locationName" to location.name.take(120),
                    "reportedBy" to uid,
                    "reportType" to reportType,
                    "description" to description.trim().take(1000),
                    "status" to "open",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeAllReportsForModeration(): Flow<List<LocationReport>> = flow {
        val uid = requireUserId()
        val path = "location_reports"
        emitAll(
            db.collection(path).snapshots()
                .map { snap ->
                    snap.toObjects(LocationReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .catch { error -> logFlowErrorAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    suspend fun resolveReport(reportId: String, newStatus: String, resolutionNotes: String): Result<Unit> {
        val path = "location_reports/$reportId"
        return try {
            requireUserId()
            db.collection("location_reports").document(reportId).update(
                mapOf(
                    "status" to newStatus,
                    "resolutionNotes" to resolutionNotes.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitEditSuggestion(
        location: LocationEntry,
        suggesterName: String,
        fieldSummary: String,
        proposedHistory: String,
        proposedLegends: String,
        proposedSafetyNote: String,
        rationale: String
    ): Result<Unit> {
        val path = "location_edit_suggestions"
        return try {
            val uid = requireUserId()
            require(rationale.trim().length in 5..1000) { "Rationale must be at least 5 characters." }
            val payload = mapOf(
                "locationId" to location.id,
                "locationName" to location.name.take(120),
                "suggestedBy" to uid,
                "suggestedByName" to suggesterName.take(80),
                "fieldSummary" to fieldSummary.trim().take(200).ifBlank { "Historical / Safety Update" },
                "proposedHistoricalBackground" to proposedHistory.trim().takeIf { it.isNotBlank() },
                "proposedLocalLegends" to proposedLegends.trim().takeIf { it.isNotBlank() },
                "proposedSafetyNote" to proposedSafetyNote.trim().takeIf { it.isNotBlank() },
                "rationale" to rationale.trim().take(1000),
                "status" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            @Suppress("UNCHECKED_CAST")
            db.collection(path).document().set(payload as Map<String, Any>).await()
            recordActivity(uid, "edit_suggested", "Suggested edit for ${location.name}", location.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeMyEditSuggestions(uid: String): Flow<List<LocationEditSuggestion>> = flow {
        val path = "location_edit_suggestions"
        emitAll(
            db.collection(path).whereEqualTo("suggestedBy", uid).snapshots()
                .map { snap ->
                    snap.toObjects(LocationEditSuggestion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .catch { error -> logFlowErrorAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeAllEditSuggestionsForModeration(): Flow<List<LocationEditSuggestion>> = flow {
        val uid = requireUserId()
        val path = "location_edit_suggestions"
        emitAll(
            db.collection(path).snapshots()
                .map { snap ->
                    snap.toObjects(LocationEditSuggestion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .catch { error -> logFlowErrorAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    suspend fun reviewEditSuggestion(
        suggestion: LocationEditSuggestion,
        approve: Boolean,
        reviewerName: String
    ): Result<Unit> {
        val path = "location_edit_suggestions/${suggestion.id}"
        return try {
            val uid = requireUserId()
            val status = if (approve) "approved" else "rejected"
            db.collection("location_edit_suggestions").document(suggestion.id).update(
                mapOf(
                    "status" to status,
                    "reviewedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (approve) {
                val locUpdates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
                if (suggestion.proposedHistoricalBackground.isNotBlank()) {
                    locUpdates["historicalBackground"] = suggestion.proposedHistoricalBackground
                }
                if (suggestion.proposedLocalLegends.isNotBlank()) {
                    locUpdates["localLegends"] = suggestion.proposedLocalLegends
                }
                if (suggestion.proposedSafetyNote.isNotBlank()) {
                    locUpdates["additionalNotes"] = suggestion.proposedSafetyNote
                }
                db.collection("locations").document(suggestion.locationId).update(locUpdates).await()
                recordLocationHistory(
                    locationId = suggestion.locationId,
                    locationName = suggestion.locationName,
                    changedBy = uid,
                    changedByName = reviewerName,
                    description = "Applied community correction by ${suggestion.suggestedByName}: ${suggestion.fieldSummary}",
                    previousStatus = "approved",
                    newStatus = "approved"
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- COMMUNITY FORUM ---

    fun observeCommunityPosts(): Flow<List<CommunityPost>> = flow {
        val uid = requireUserId()
        val path = "community_posts"
        emitAll(
            db.collection(path)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CommunityPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logFlowErrorAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    fun observePostReplies(postId: String): Flow<List<CommunityReply>> = flow {
        val uid = requireUserId()
        val path = "community_posts/$postId/replies"
        emitAll(
            db.collection("community_posts").document(postId).collection("replies")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CommunityReply::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logFlowErrorAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    suspend fun createCommunityPost(
        title: String,
        body: String,
        topic: String,
        authorName: String,
        relatedLocation: LocationEntry?
    ): Result<Unit> {
        val path = "community_posts"
        return try {
            val uid = requireUserId()
            require(title.trim().length in 3..120) { "Title must be 3–120 characters." }
            require(body.trim().length in 5..3000) { "Post body must be 5–3000 characters." }
            val payload = mapOf(
                "authorId" to uid,
                "authorName" to authorName.take(80),
                "title" to title.trim(),
                "body" to body.trim(),
                "topic" to topic,
                "relatedLocationId" to relatedLocation?.id?.takeIf { it.isNotBlank() },
                "relatedLocationName" to relatedLocation?.name?.takeIf { it.isNotBlank() },
                "replyCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            @Suppress("UNCHECKED_CAST")
            db.collection(path).document().set(payload as Map<String, Any>).await()
            recordActivity(uid, "forum_post", "Started discussion: ${title.trim()}", relatedLocation?.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addCommunityReply(post: CommunityPost, body: String, authorName: String): Result<Unit> {
        val path = "community_posts/${post.id}/replies"
        return try {
            val uid = requireUserId()
            require(body.trim().isNotEmpty() && body.trim().length <= 1500) { "Reply must be 1–1500 characters." }
            val postRef = db.collection("community_posts").document(post.id)
            val replyRef = postRef.collection("replies").document()
            replyRef.set(
                mapOf(
                    "postId" to post.id,
                    "authorId" to uid,
                    "authorName" to authorName.take(80),
                    "body" to body.trim(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            postRef.update(
                mapOf(
                    "replyCount" to (post.replyCount + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- ADMIN / CATEGORIES / AUDIT ---

    fun observeCategories(): Flow<List<CategoryItem>> = flow {
        val uid = requireUserId()
        val path = "categories"
        emitAll(
            db.collection(path).snapshots()
                .map { snap -> snap.toObjects(CategoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowErrorAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    suspend fun addCategory(name: String, description: String): Result<Unit> {
        val path = "categories"
        return try {
            val uid = requireUserId()
            require(name.trim().length in 2..60) { "Category name must be 2–60 characters." }
            db.collection(path).document().set(
                mapOf(
                    "name" to name.trim(),
                    "description" to description.trim().take(300),
                    "iconKey" to "terrain",
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCategory(categoryId: String): Result<Unit> {
        val path = "categories/$categoryId"
        return try {
            requireUserId()
            db.collection("categories").document(categoryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun setUserRole(targetUid: String, newRole: UserRole): Result<Unit> {
        val path = "profiles/$targetUid"
        return try {
            val adminUid = requireUserId()
            when (newRole) {
                UserRole.ADMIN -> {
                    db.collection("admins").document(targetUid).set(
                        mapOf("userId" to targetUid, "grantedBy" to adminUid, "createdAt" to FieldValue.serverTimestamp())
                    ).await()
                    runCatching { db.collection("moderators").document(targetUid).delete().await() }
                }
                UserRole.MODERATOR -> {
                    db.collection("moderators").document(targetUid).set(
                        mapOf("userId" to targetUid, "grantedBy" to adminUid, "createdAt" to FieldValue.serverTimestamp())
                    ).await()
                    runCatching { db.collection("admins").document(targetUid).delete().await() }
                }
                UserRole.EXPLORER -> {
                    runCatching { db.collection("admins").document(targetUid).delete().await() }
                    runCatching { db.collection("moderators").document(targetUid).delete().await() }
                }
            }
            db.collection("profiles").document(targetUid).update(
                mapOf("role" to newRole.wireValue, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            recordActivity(adminUid, "role_changed", "Set role of $targetUid to ${newRole.label}", null)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleUserSuspension(targetUid: String, suspend: Boolean): Result<Unit> {
        val path = "profiles/$targetUid"
        return try {
            val adminUid = requireUserId()
            if (suspend) {
                db.collection("suspended_users").document(targetUid).set(
                    mapOf("userId" to targetUid, "grantedBy" to adminUid, "createdAt" to FieldValue.serverTimestamp())
                ).await()
            } else {
                runCatching { db.collection("suspended_users").document(targetUid).delete().await() }
            }
            db.collection("profiles").document(targetUid).update(
                mapOf("suspended" to suspend, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            recordActivity(adminUid, "account_status", "${if (suspend) "Suspended" else "Reinstated"} account $targetUid", null)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeMyActivity(uid: String): Flow<List<UserActivity>> = flow {
        val path = "user_activity"
        emitAll(
            db.collection(path).whereEqualTo("userId", uid).snapshots()
                .map { snap ->
                    snap.toObjects(UserActivity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .catch { error -> logFlowErrorAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeAllAuditLogs(): Flow<List<UserActivity>> = flow {
        val uid = requireUserId()
        val path = "user_activity"
        emitAll(
            db.collection(path).snapshots()
                .map { snap ->
                    snap.toObjects(UserActivity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .catch { error -> logFlowErrorAndRethrow(error, OperationType.LIST, path, uid) }
        )
    }

    fun observePlatformConfig(): Flow<PlatformConfig?> = flow {
        val uid = requireUserId()
        val path = "platform_config/settings"
        emitAll(
            db.collection("platform_config").document("settings").snapshots()
                .map { it.toObject(PlatformConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowErrorAndRethrow(error, OperationType.GET, path, uid) }
        )
    }

    suspend fun updatePlatformConfig(
        banner: String,
        submissionsOpen: Boolean,
        requireModeration: Boolean
    ): Result<Unit> {
        val path = "platform_config/settings"
        return try {
            val uid = requireUserId()
            db.collection("platform_config").document("settings").set(
                mapOf(
                    "maintenanceBanner" to banner.trim().take(300),
                    "submissionsOpen" to submissionsOpen,
                    "requireModeration" to requireModeration,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun recordLocationHistory(
        locationId: String,
        locationName: String,
        changedBy: String,
        changedByName: String,
        description: String,
        previousStatus: String,
        newStatus: String
    ) {
        runCatching {
            db.collection("location_history").document().set(
                mapOf(
                    "locationId" to locationId,
                    "locationName" to locationName.take(120),
                    "changedBy" to changedBy,
                    "changedByName" to changedByName.take(80),
                    "changeDescription" to description.take(500),
                    "previousStatus" to previousStatus.take(40),
                    "newStatus" to newStatus.take(40),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    private suspend fun recordActivity(uid: String, type: String, description: String, locationId: String?) {
        runCatching {
            val payload = mapOf(
                "userId" to uid,
                "activityType" to type.take(60),
                "description" to description.take(300),
                "relatedLocationId" to locationId?.takeIf { it.isNotBlank() },
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            @Suppress("UNCHECKED_CAST")
            db.collection("user_activity").document().set(payload as Map<String, Any>).await()
        }
    }

    private fun hasFirestoreCause(error: Throwable): Boolean =
        generateSequence(error) { it.cause }.any { it is FirebaseFirestoreException }

    private fun logFlowErrorAndRethrow(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    companion object {
        const val BOOTSTRAP_ADMIN_EMAIL = "mr1513spy@gmail.com"
    }
}
