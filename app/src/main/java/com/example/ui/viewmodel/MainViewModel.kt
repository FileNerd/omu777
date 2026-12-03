package com.example.ui.viewmodel

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.net.Uri
import android.os.Looper
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import com.example.data.model.UiState
import com.example.data.model.UserActivity
import com.example.data.model.UserRole
import com.example.data.preferences.MapStyleOption
import com.example.data.preferences.ThemePreference
import com.example.data.preferences.ThemePreferences
import com.example.data.remote.GeocodedPlace
import com.example.data.remote.ImageCompressionUtil
import com.example.data.remote.NavigationRoute
import com.example.data.remote.RoutingService
import com.example.data.remote.TravelMode
import com.example.data.repository.PahadRepository
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class DiscoverSort(val label: String) {
    RECENTLY_APPROVED("Recently Approved"),
    RECENTLY_UPDATED("Recently Updated"),
    ALPHABETICAL("Alphabetical"),
    MOST_DOCUMENTED("Most Documented")
}

data class GpsPosition(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val altitudeMeters: Double? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: PahadRepository,
    private val themePreferences: ThemePreferences,
    private val routingService: RoutingService,
    private val currentUserId: String,
    private val initialDisplayName: String?
) : ViewModel() {

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    val themePreference: StateFlow<ThemePreference> = themePreferences.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ThemePreference.LIGHT)

    val mapStyle: StateFlow<MapStyleOption> = themePreferences.mapStyle
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), MapStyleOption.LIBERTY_VECTOR)

    val effectiveRole: StateFlow<UserRole> = repository.observeEffectiveRole(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UserRole.EXPLORER)

    val myProfile: StateFlow<ExplorerProfile?> = repository.observeMyProfile(currentUserId)
        .catch { err -> if (err is CancellationException) throw err }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val approvedLocations: StateFlow<UiState<List<LocationEntry>>> =
        repository.observeApprovedLocations().toUiStateFlow("locations")

    val myLocations: StateFlow<UiState<List<LocationEntry>>> =
        repository.observeMyLocations(currentUserId).toUiStateFlow("my locations")

    val savedLocations: StateFlow<UiState<List<SavedLocation>>> =
        repository.observeSavedLocations(currentUserId).toUiStateFlow("saved locations")

    val myEditSuggestions: StateFlow<List<LocationEditSuggestion>> =
        repository.observeMyEditSuggestions(currentUserId)
            .catch { err -> if (err is CancellationException) throw err }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val myActivity: StateFlow<List<UserActivity>> =
        repository.observeMyActivity(currentUserId)
            .catch { err -> if (err is CancellationException) throw err }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val communityPosts: StateFlow<UiState<List<CommunityPost>>> =
        repository.observeCommunityPosts().toUiStateFlow("community posts")

    val customCategories: StateFlow<List<CategoryItem>> =
        repository.observeCategories()
            .catch { err -> if (err is CancellationException) throw err }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val platformConfig: StateFlow<PlatformConfig?> =
        repository.observePlatformConfig()
            .catch { err -> if (err is CancellationException) throw err }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    // Moderator & Admin gated streams (only attach queries when role permits)
    val moderationLocations: StateFlow<List<LocationEntry>> = effectiveRole
        .flatMapLatest { role ->
            if (role == UserRole.MODERATOR || role == UserRole.ADMIN) {
                repository.observeAllLocationsForModeration().catch { emit(emptyList()) }
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val moderationReports: StateFlow<List<LocationReport>> = effectiveRole
        .flatMapLatest { role ->
            if (role == UserRole.MODERATOR || role == UserRole.ADMIN) {
                repository.observeAllReportsForModeration().catch { emit(emptyList()) }
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val moderationEditSuggestions: StateFlow<List<LocationEditSuggestion>> = effectiveRole
        .flatMapLatest { role ->
            if (role == UserRole.MODERATOR || role == UserRole.ADMIN) {
                repository.observeAllEditSuggestionsForModeration().catch { emit(emptyList()) }
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val allProfiles: StateFlow<List<ExplorerProfile>> = effectiveRole
        .flatMapLatest { role ->
            if (role == UserRole.ADMIN || role == UserRole.MODERATOR) {
                repository.observeAllProfiles().catch { emit(emptyList()) }
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val adminAuditLogs: StateFlow<List<UserActivity>> = effectiveRole
        .flatMapLatest { role ->
            if (role == UserRole.ADMIN) {
                repository.observeAllAuditLogs().catch { emit(emptyList()) }
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    // Search & Filter State
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    private val _selectedState = MutableStateFlow<String?>(null)
    val selectedState: StateFlow<String?> = _selectedState.asStateFlow()

    private val _selectedDistrict = MutableStateFlow<String?>(null)
    val selectedDistrict: StateFlow<String?> = _selectedDistrict.asStateFlow()

    private val _sortOption = MutableStateFlow(DiscoverSort.RECENTLY_APPROVED)
    val sortOption: StateFlow<DiscoverSort> = _sortOption.asStateFlow()

    // GPS & Map Navigation State
    private val _gpsPosition = MutableStateFlow<GpsPosition?>(null)
    val gpsPosition: StateFlow<GpsPosition?> = _gpsPosition.asStateFlow()

    private val _isGpsTracking = MutableStateFlow(false)
    val isGpsTracking: StateFlow<Boolean> = _isGpsTracking.asStateFlow()

    private val _activeRoute = MutableStateFlow<NavigationRoute?>(null)
    val activeRoute: StateFlow<NavigationRoute?> = _activeRoute.asStateFlow()

    private val _routingDestination = MutableStateFlow<LocationEntry?>(null)
    val routingDestination: StateFlow<LocationEntry?> = _routingDestination.asStateFlow()

    private val _isRoutingLoading = MutableStateFlow(false)
    val isRoutingLoading: StateFlow<Boolean> = _isRoutingLoading.asStateFlow()

    private val _osmSearchResults = MutableStateFlow<List<GeocodedPlace>>(emptyList())
    val osmSearchResults: StateFlow<List<GeocodedPlace>> = _osmSearchResults.asStateFlow()

    private var fusedLocationClient: FusedLocationProviderClient? = null
    private var locationCallback: LocationCallback? = null

    init {
        viewModelScope.launch {
            repository.ensureDefaultProfile(currentUserId, initialDisplayName)
        }
    }

    fun emitMessage(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    fun updateSearch(query: String) { _searchQuery.value = query }
    fun selectCategory(category: String?) { _selectedCategory.value = category }
    fun selectState(state: String?) {
        _selectedState.value = state
        _selectedDistrict.value = null
    }
    fun selectDistrict(district: String?) { _selectedDistrict.value = district }
    fun selectSort(sort: DiscoverSort) { _sortOption.value = sort }
    fun clearFilters() {
        _searchQuery.value = ""
        _selectedCategory.value = null
        _selectedState.value = null
        _selectedDistrict.value = null
    }

    fun setThemeMode(mode: ThemePreference) {
        viewModelScope.launch { themePreferences.setThemeMode(mode) }
    }

    fun setMapStyle(style: MapStyleOption) {
        viewModelScope.launch { themePreferences.setMapStyle(style) }
    }

    // --- GPS & ROUTING ---

    @SuppressLint("MissingPermission")
    fun fetchSingleGpsPosition(context: Context, onLocated: ((GpsPosition) -> Unit)? = null) {
        val client = fusedLocationClient ?: LocationServices.getFusedLocationProviderClient(context.applicationContext)
            .also { fusedLocationClient = it }
        client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { loc: Location? ->
                if (loc != null) {
                    val pos = GpsPosition(
                        latitude = loc.latitude,
                        longitude = loc.longitude,
                        accuracyMeters = loc.accuracy,
                        altitudeMeters = if (loc.hasAltitude()) loc.altitude else null
                    )
                    _gpsPosition.value = pos
                    onLocated?.invoke(pos)
                } else {
                    client.lastLocation.addOnSuccessListener { lastLoc ->
                        if (lastLoc != null) {
                            val pos = GpsPosition(
                                latitude = lastLoc.latitude,
                                longitude = lastLoc.longitude,
                                accuracyMeters = lastLoc.accuracy,
                                altitudeMeters = if (lastLoc.hasAltitude()) lastLoc.altitude else null
                            )
                            _gpsPosition.value = pos
                            onLocated?.invoke(pos)
                        } else {
                            emitMessage("Unable to acquire GPS fix yet. Try stepping outdoors or placing a pin manually.")
                        }
                    }
                }
            }
            .addOnFailureListener {
                emitMessage("GPS unavailable: ${it.localizedMessage ?: "Check location services"}")
            }
    }

    @SuppressLint("MissingPermission")
    fun toggleLiveGpsTracking(context: Context, enable: Boolean) {
        val client = fusedLocationClient ?: LocationServices.getFusedLocationProviderClient(context.applicationContext)
            .also { fusedLocationClient = it }
        if (!enable) {
            locationCallback?.let { client.removeLocationUpdates(it) }
            locationCallback = null
            _isGpsTracking.value = false
            return
        }
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 4000L)
            .setMinUpdateIntervalMillis(2000L)
            .build()
        val cb = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                val pos = GpsPosition(
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    accuracyMeters = loc.accuracy,
                    altitudeMeters = if (loc.hasAltitude()) loc.altitude else null
                )
                _gpsPosition.value = pos
                val dest = _routingDestination.value
                if (dest != null && _activeRoute.value != null) {
                    // Keep route synced if user travels significantly
                }
            }
        }
        locationCallback?.let { client.removeLocationUpdates(it) }
        locationCallback = cb
        client.requestLocationUpdates(request, cb, Looper.getMainLooper())
        _isGpsTracking.value = true
    }

    fun startNavigationRoute(context: Context, destination: LocationEntry, mode: TravelMode = TravelMode.DRIVING) {
        if (destination.coordinatesProtected) {
            emitMessage("Exact coordinates for ${destination.name} are protected for site safety and privacy.")
            return
        }
        _routingDestination.value = destination
        _isRoutingLoading.value = true
        val existingGps = _gpsPosition.value
        if (existingGps != null) {
            computeRouteFrom(existingGps, destination, mode)
        } else {
            fetchSingleGpsPosition(context) { pos ->
                computeRouteFrom(pos, destination, mode)
            }
        }
    }

    private fun computeRouteFrom(origin: GpsPosition, destination: LocationEntry, mode: TravelMode) {
        viewModelScope.launch {
            _isRoutingLoading.value = true
            val result = routingService.fetchRoute(
                startLat = origin.latitude,
                startLon = origin.longitude,
                endLat = destination.latitude,
                endLon = destination.longitude,
                mode = mode
            )
            _isRoutingLoading.value = false
            result.onSuccess { route ->
                _activeRoute.value = route
            }.onFailure { err ->
                emitMessage("Route lookup failed: ${err.localizedMessage ?: "Check internet connectivity"}")
            }
        }
    }

    fun clearNavigationRoute() {
        _activeRoute.value = null
        _routingDestination.value = null
    }

    fun searchOsmPlaces(query: String) {
        if (query.trim().length < 2) {
            _osmSearchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            routingService.searchOsmPlaces(query)
                .onSuccess { _osmSearchResults.value = it }
                .onFailure { _osmSearchResults.value = emptyList() }
        }
    }

    fun clearOsmSearchResults() {
        _osmSearchResults.value = emptyList()
    }

    suspend fun reverseGeocodeCoordinates(lat: Double, lon: Double): Result<GeocodedPlace> =
        routingService.reverseGeocode(lat, lon)

    // --- DETAIL STREAMS ---

    fun observeLocationDetail(locationId: String): Flow<LocationEntry?> = repository.observeLocation(locationId)
    fun observeLocationMedia(locationId: String): Flow<List<LocationMedia>> = repository.observeLocationMedia(locationId)
    fun observeLocationHistory(locationId: String): Flow<List<LocationHistory>> = repository.observeLocationHistory(locationId)
    fun observePostReplies(postId: String): Flow<List<CommunityReply>> = repository.observePostReplies(postId)

    // --- MUTATIONS ---

    fun saveOrSubmitLocation(
        existingId: String?,
        draft: LocationEntry,
        photoDataList: List<Pair<String, String>>,
        submitForReview: Boolean,
        onComplete: (Result<String>) -> Unit
    ) {
        val submitterName = myProfile.value?.fullName?.ifBlank { initialDisplayName ?: "Explorer" } ?: "Explorer"
        viewModelScope.launch {
            val res = repository.saveOrSubmitLocation(existingId, draft, photoDataList, submitForReview, submitterName)
            res.onSuccess {
                emitMessage(if (submitForReview) "Location submitted for verification!" else "Draft saved to your journal.")
            }.onFailure {
                emitMessage(it.localizedMessage ?: "Failed to save location")
            }
            onComplete(res)
        }
    }

    fun deleteDraft(locationId: String) {
        viewModelScope.launch {
            repository.deleteDraftLocation(locationId)
                .onSuccess { emitMessage("Draft removed") }
                .onFailure { emitMessage(it.localizedMessage ?: "Could not delete draft") }
        }
    }

    fun uploadExtraPhoto(context: Context, location: LocationEntry, uri: Uri, mediaType: String, caption: String) {
        val uploaderName = myProfile.value?.fullName?.ifBlank { "Explorer" } ?: "Explorer"
        viewModelScope.launch {
            val compressed = ImageCompressionUtil.compressUriToDataUri(context, uri)
            compressed.onSuccess { dataUri ->
                repository.uploadLocationPhoto(location, dataUri, mediaType, caption, uploaderName)
                    .onSuccess { emitMessage("Photograph uploaded to archive") }
                    .onFailure { emitMessage(it.localizedMessage ?: "Upload failed") }
            }.onFailure {
                emitMessage("Could not process image: ${it.localizedMessage}")
            }
        }
    }

    fun toggleSaveLocation(location: LocationEntry, collectionName: String = "Favorites") {
        val currentlySaved = (savedLocations.value as? UiState.Success)?.data?.any { it.locationId == location.id } == true
        viewModelScope.launch {
            repository.toggleSaveLocation(currentUserId, location, collectionName, currentlySaved)
                .onSuccess {
                    emitMessage(if (currentlySaved) "Removed from saved discoveries" else "Saved to $collectionName")
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Could not update saved locations") }
        }
    }

    fun moveSavedToCollection(locationId: String, collectionName: String) {
        viewModelScope.launch {
            repository.moveSavedToCollection(currentUserId, locationId, collectionName)
                .onSuccess { emitMessage("Moved to $collectionName") }
                .onFailure { emitMessage(it.localizedMessage ?: "Could not move item") }
        }
    }

    fun submitReport(location: LocationEntry, reportType: String, description: String, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.submitReport(location, reportType, description)
                .onSuccess {
                    emitMessage("Report logged for moderator review")
                    onDone()
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Failed to send report") }
        }
    }

    fun submitEditSuggestion(
        location: LocationEntry,
        fieldSummary: String,
        proposedHistory: String,
        proposedLegends: String,
        proposedSafetyNote: String,
        rationale: String,
        onDone: () -> Unit
    ) {
        val suggesterName = myProfile.value?.fullName?.ifBlank { "Explorer" } ?: "Explorer"
        viewModelScope.launch {
            repository.submitEditSuggestion(
                location, suggesterName, fieldSummary, proposedHistory, proposedLegends, proposedSafetyNote, rationale
            ).onSuccess {
                emitMessage("Correction submitted for moderator review")
                onDone()
            }.onFailure {
                emitMessage(it.localizedMessage ?: "Failed to submit correction")
            }
        }
    }

    fun createCommunityPost(
        title: String,
        body: String,
        topic: String,
        relatedLocation: LocationEntry?,
        onDone: () -> Unit
    ) {
        val authorName = myProfile.value?.fullName?.ifBlank { "Explorer" } ?: "Explorer"
        viewModelScope.launch {
            repository.createCommunityPost(title, body, topic, authorName, relatedLocation)
                .onSuccess {
                    emitMessage("Discussion published")
                    onDone()
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Could not publish post") }
        }
    }

    fun addCommunityReply(post: CommunityPost, body: String, onDone: () -> Unit) {
        val authorName = myProfile.value?.fullName?.ifBlank { "Explorer" } ?: "Explorer"
        viewModelScope.launch {
            repository.addCommunityReply(post, body, authorName)
                .onSuccess {
                    emitMessage("Reply posted")
                    onDone()
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Could not post reply") }
        }
    }

    fun updateProfile(
        fullName: String,
        username: String,
        state: String,
        biography: String,
        avatarData: String?,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            repository.updateProfile(currentUserId, fullName, username, state, biography, avatarData)
                .onSuccess {
                    emitMessage("Explorer profile saved")
                    onDone()
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Failed to update profile") }
        }
    }

    fun deleteAccount(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteOwnAccountData(currentUserId)
                .onSuccess { onDeleted() }
                .onFailure { emitMessage(it.localizedMessage ?: "Could not delete account data") }
        }
    }

    // --- MODERATION & ADMIN ACTIONS ---

    fun moderateLocation(location: LocationEntry, newStatus: LocationStatus, notes: String) {
        val modName = myProfile.value?.fullName?.ifBlank { "Moderator" } ?: "Moderator"
        viewModelScope.launch {
            repository.moderateLocation(location, newStatus, notes, modName)
                .onSuccess { emitMessage("${location.name} marked as ${newStatus.label}") }
                .onFailure { emitMessage(it.localizedMessage ?: "Moderation action failed") }
        }
    }

    fun resolveReport(reportId: String, status: String, notes: String) {
        viewModelScope.launch {
            repository.resolveReport(reportId, status, notes)
                .onSuccess { emitMessage("Report updated to $status") }
                .onFailure { emitMessage(it.localizedMessage ?: "Failed to update report") }
        }
    }

    fun reviewEditSuggestion(suggestion: LocationEditSuggestion, approve: Boolean) {
        val modName = myProfile.value?.fullName?.ifBlank { "Moderator" } ?: "Moderator"
        viewModelScope.launch {
            repository.reviewEditSuggestion(suggestion, approve, modName)
                .onSuccess { emitMessage(if (approve) "Correction applied to entry" else "Correction rejected") }
                .onFailure { emitMessage(it.localizedMessage ?: "Failed to review edit") }
        }
    }

    fun setUserRole(targetUid: String, role: UserRole) {
        viewModelScope.launch {
            repository.setUserRole(targetUid, role)
                .onSuccess { emitMessage("Updated role to ${role.label}") }
                .onFailure { emitMessage(it.localizedMessage ?: "Role update failed") }
        }
    }

    fun toggleSuspendUser(targetUid: String, suspend: Boolean) {
        viewModelScope.launch {
            repository.toggleUserSuspension(targetUid, suspend)
                .onSuccess { emitMessage(if (suspend) "Account suspended" else "Account reinstated") }
                .onFailure { emitMessage(it.localizedMessage ?: "Failed to update suspension") }
        }
    }

    fun addCategory(name: String, description: String) {
        viewModelScope.launch {
            repository.addCategory(name, description)
                .onSuccess { emitMessage("Added category: $name") }
                .onFailure { emitMessage(it.localizedMessage ?: "Could not add category") }
        }
    }

    fun deleteCategory(categoryId: String) {
        viewModelScope.launch {
            repository.deleteCategory(categoryId)
                .onSuccess { emitMessage("Category removed") }
                .onFailure { emitMessage(it.localizedMessage ?: "Could not delete category") }
        }
    }

    fun updatePlatformConfig(banner: String, submissionsOpen: Boolean, requireModeration: Boolean) {
        viewModelScope.launch {
            repository.updatePlatformConfig(banner, submissionsOpen, requireModeration)
                .onSuccess { emitMessage("Platform configuration saved") }
                .onFailure { emitMessage(it.localizedMessage ?: "Could not save platform config") }
        }
    }

    override fun onCleared() {
        super.onCleared()
        locationCallback?.let { cb -> fusedLocationClient?.removeLocationUpdates(cb) }
    }

    private fun <T> Flow<T>.toUiStateFlow(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    private companion object {
        const val TAG = "MainViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
