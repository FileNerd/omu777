package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class UserRole(val wireValue: String, val label: String) {
    EXPLORER("explorer", "Explorer"),
    MODERATOR("moderator", "Moderator"),
    ADMIN("admin", "Administrator");

    companion object {
        fun fromWire(value: String?): UserRole =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: EXPLORER
    }
}

enum class LocationStatus(val wireValue: String, val label: String) {
    DRAFT("draft", "Draft"),
    PENDING_REVIEW("pending_review", "Pending Review"),
    APPROVED("approved", "Approved"),
    REJECTED("rejected", "Rejected"),
    REQUIRES_CORRECTION("requires_correction", "Requires Correction");

    companion object {
        fun fromWire(value: String?): LocationStatus =
            entries.firstOrNull { it.wireValue == value } ?: PENDING_REVIEW
    }
}

enum class LocationCondition(val wireValue: String, val label: String) {
    MAINTAINED("maintained", "Maintained"),
    PARTIALLY_ABANDONED("partially_abandoned", "Partially Abandoned"),
    FULLY_ABANDONED("fully_abandoned", "Fully Abandoned"),
    RUINED("ruined", "Ruined"),
    UNKNOWN("unknown", "Unknown");

    companion object {
        fun fromWire(value: String?): LocationCondition =
            entries.firstOrNull { it.wireValue == value } ?: UNKNOWN
    }
}

enum class LocationAccessibility(val wireValue: String, val label: String) {
    PUBLIC_ACCESS("public_access", "Public Access"),
    PRIVATE_PROPERTY("private_property", "Private Property"),
    RESTRICTED_ACCESS("restricted_access", "Restricted Access"),
    REQUIRES_PERMISSION("requires_permission", "Requires Permission"),
    UNKNOWN("unknown", "Unknown");

    companion object {
        fun fromWire(value: String?): LocationAccessibility =
            entries.firstOrNull { it.wireValue == value } ?: UNKNOWN
    }
}

enum class MediaType(val wireValue: String, val label: String) {
    LOCATION_PHOTO("location_photo", "Location Photograph"),
    HISTORICAL_PHOTO("historical_photo", "Historical Photograph"),
    ARCHITECTURAL_PHOTO("architectural_photo", "Architectural Photograph"),
    LANDSCAPE_PHOTO("landscape_photo", "Surrounding Landscape");

    companion object {
        fun fromWire(value: String?): MediaType =
            entries.firstOrNull { it.wireValue == value } ?: LOCATION_PHOTO
    }
}

enum class ReportType(val wireValue: String, val label: String) {
    INACCURATE_INFO("inaccurate_info", "Inaccurate Information"),
    UNSAFE_LOCATION("unsafe_location", "Unsafe or Hazardous Terrain"),
    PRIVATE_TRESPASS("private_trespass", "Private Property / Trespass Risk"),
    INAPPROPRIATE_MEDIA("inappropriate_media", "Inappropriate Content or Media"),
    DUPLICATE("duplicate", "Duplicate Submission");

    companion object {
        fun fromWire(value: String?): ReportType =
            entries.firstOrNull { it.wireValue == value } ?: INACCURATE_INFO
    }
}

@Keep
@IgnoreExtraProperties
data class ExplorerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val fullName: String = "",
    val avatarData: String = "",
    val biography: String = "",
    val state: String = "",
    val role: String = UserRole.EXPLORER.wireValue,
    val suspended: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LocationEntry(
    @DocumentId val id: String = "",
    val name: String = "",
    val alternativeName: String = "",
    val slug: String = "",
    val description: String = "",
    val state: String = "",
    val district: String = "",
    val tehsil: String = "",
    val village: String = "",
    val landmark: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val elevationMeters: Double? = null,
    val coordinatesProtected: Boolean = false,
    val category: String = "",
    val tags: List<String> = emptyList(),
    val historicalBackground: String = "",
    val knownHistory: String = "",
    val localLegends: String = "",
    val paranormalClaims: String = "",
    val reportedIncidents: String = "",
    val architecturalInfo: String = "",
    val whyInteresting: String = "",
    val additionalNotes: String = "",
    val condition: String = LocationCondition.UNKNOWN.wireValue,
    val accessibility: String = LocationAccessibility.UNKNOWN.wireValue,
    val safetyHazards: List<String> = emptyList(),
    val informationSources: String = "",
    val submittedBy: String = "",
    val submittedByName: String = "",
    val status: String = LocationStatus.PENDING_REVIEW.wireValue,
    val moderationNotes: String = "",
    val mediaCount: Long = 0L,
    val primaryImageData: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val approvedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LocationMedia(
    @DocumentId val id: String = "",
    val locationId: String = "",
    val uploadedBy: String = "",
    val uploadedByName: String = "",
    val mediaData: String = "",
    val mediaType: String = MediaType.LOCATION_PHOTO.wireValue,
    val caption: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedLocation(
    @DocumentId val id: String = "",
    val locationId: String = "",
    val locationName: String = "",
    val collectionName: String = "Favorites",
    val state: String = "",
    val category: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LocationReport(
    @DocumentId val id: String = "",
    val locationId: String = "",
    val locationName: String = "",
    val reportedBy: String = "",
    val reportType: String = ReportType.INACCURATE_INFO.wireValue,
    val description: String = "",
    val status: String = "open",
    val resolutionNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LocationEditSuggestion(
    @DocumentId val id: String = "",
    val locationId: String = "",
    val locationName: String = "",
    val suggestedBy: String = "",
    val suggestedByName: String = "",
    val fieldSummary: String = "",
    val proposedHistoricalBackground: String = "",
    val proposedLocalLegends: String = "",
    val proposedCondition: String = "",
    val proposedAccessibility: String = "",
    val proposedSafetyNote: String = "",
    val rationale: String = "",
    val status: String = "pending",
    val reviewedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LocationHistory(
    @DocumentId val id: String = "",
    val locationId: String = "",
    val locationName: String = "",
    val changedBy: String = "",
    val changedByName: String = "",
    val changeDescription: String = "",
    val previousStatus: String = "",
    val newStatus: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunityPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val title: String = "",
    val body: String = "",
    val topic: String = "History",
    val relatedLocationId: String = "",
    val relatedLocationName: String = "",
    val replyCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunityReply(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val body: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserActivity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val activityType: String = "",
    val description: String = "",
    val relatedLocationId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CategoryItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val iconKey: String = "terrain",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlatformConfig(
    @DocumentId val id: String = "",
    val maintenanceBanner: String = "",
    val submissionsOpen: Boolean = true,
    val requireModeration: Boolean = true,
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object PahadCatalog {
    val CATEGORIES = listOf(
        "Haunted locations",
        "Abandoned houses",
        "Abandoned villages",
        "Abandoned hotels",
        "Abandoned factories",
        "Abandoned schools",
        "Abandoned hospitals",
        "Colonial-era buildings",
        "Historical ruins",
        "Forgotten monuments",
        "Mysterious forests",
        "Mysterious roads",
        "Caves",
        "Historical tunnels",
        "Abandoned railway structures",
        "Local folklore locations",
        "Unusual natural formations",
        "Other"
    )

    val STATES_AND_DISTRICTS: Map<String, List<String>> = mapOf(
        "Uttarakhand" to listOf(
            "Almora", "Bageshwar", "Chamoli", "Champawat", "Dehradun",
            "Haridwar", "Nainital", "Pauri Garhwal", "Pithoragarh",
            "Rudraprayag", "Tehri Garhwal", "Udham Singh Nagar", "Uttarkashi"
        ),
        "Himachal Pradesh" to listOf(
            "Bilaspur", "Chamba", "Hamirpur", "Kangra", "Kinnaur",
            "Kullu", "Lahaul and Spiti", "Mandi", "Shimla",
            "Sirmaur", "Solan", "Una"
        ),
        "Jammu & Kashmir" to listOf("Anantnag", "Baramulla", "Jammu", "Srinagar", "Udhampur"),
        "Ladakh" to listOf("Kargil", "Leh"),
        "Sikkim" to listOf("Gangtok", "Gyalshing", "Mangan", "Namchi"),
        "Arunachal Pradesh" to listOf("Bomdila", "Tawang", "Ziro")
    )

    val SAFETY_HAZARDS = listOf(
        "Generally accessible",
        "Slippery terrain",
        "Steep slopes",
        "Structural instability",
        "Wildlife risk",
        "Difficult terrain",
        "Remote location",
        "Poor mobile network",
        "Other hazards"
    )

    val FORUM_TOPICS = listOf(
        "History",
        "Folklore",
        "Field Report",
        "Route Safety",
        "Architecture"
    )

    val COLLECTION_FOLDERS = listOf(
        "Favorites",
        "Weekend Expeditions",
        "Historical Research",
        "Folklore & Mystery"
    )
}
