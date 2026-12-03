package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.LocationAccessibility
import com.example.data.model.LocationCondition
import com.example.data.model.LocationEntry
import com.example.data.model.MediaType
import com.example.data.model.PahadCatalog
import com.example.data.remote.ImageCompressionUtil
import com.example.ui.components.EncodedPhotoImage
import com.example.ui.components.PahadMapLibreView
import com.example.ui.components.formatCoordinates
import com.example.ui.theme.CoordinateTextStyle
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubmitLocationScreen(
    viewModel: MainViewModel,
    editingLocation: LocationEntry? = null,
    onSavedOrSubmitted: () -> Unit,
    onCancel: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mapStyle by viewModel.mapStyle.collectAsStateWithLifecycle()
    val customCategories by viewModel.customCategories.collectAsStateWithLifecycle()

    var currentStep by remember { mutableIntStateOf(0) }
    val stepTitles = listOf(
        "A. Basic Information",
        "B. Geographic Pin & GPS",
        "C. Classification & Tags",
        "D. History & Folklore",
        "E. Access & Safety",
        "F. Field Photographs",
        "G. Preview & Verification"
    )

    // Section A
    var name by remember { mutableStateOf(editingLocation?.name.orEmpty()) }
    var altName by remember { mutableStateOf(editingLocation?.alternativeName.orEmpty()) }
    var state by remember { mutableStateOf(editingLocation?.state?.ifBlank { "Uttarakhand" } ?: "Uttarakhand") }
    var district by remember { mutableStateOf(editingLocation?.district?.ifBlank { "Dehradun" } ?: "Dehradun") }
    var tehsil by remember { mutableStateOf(editingLocation?.tehsil.orEmpty()) }
    var village by remember { mutableStateOf(editingLocation?.village.orEmpty()) }
    var landmark by remember { mutableStateOf(editingLocation?.landmark.orEmpty()) }
    var shortDesc by remember { mutableStateOf(editingLocation?.description.orEmpty()) }

    // Section B
    var latText by remember { mutableStateOf((editingLocation?.latitude?.takeIf { it != 0.0 } ?: 30.3165).toString()) }
    var lonText by remember { mutableStateOf((editingLocation?.longitude?.takeIf { it != 0.0 } ?: 78.0322).toString()) }
    var elevationText by remember { mutableStateOf(editingLocation?.elevationMeters?.toInt()?.toString().orEmpty()) }
    var coordinatesProtected by remember { mutableStateOf(editingLocation?.coordinatesProtected ?: false) }
    var cameraTarget by remember { mutableStateOf<Triple<Double, Double, Double>?>(null) }

    // Section C
    var category by remember { mutableStateOf(editingLocation?.category?.ifBlank { PahadCatalog.CATEGORIES.first() } ?: PahadCatalog.CATEGORIES.first()) }
    var tagInput by remember { mutableStateOf("") }
    val tags = remember { mutableStateListOf<String>().apply { addAll(editingLocation?.tags.orEmpty()) } }

    // Section D
    var historicalBg by remember { mutableStateOf(editingLocation?.historicalBackground.orEmpty()) }
    var knownHistory by remember { mutableStateOf(editingLocation?.knownHistory.orEmpty()) }
    var localLegends by remember { mutableStateOf(editingLocation?.localLegends.orEmpty()) }
    var paranormalClaims by remember { mutableStateOf(editingLocation?.paranormalClaims.orEmpty()) }
    var reportedIncidents by remember { mutableStateOf(editingLocation?.reportedIncidents.orEmpty()) }
    var architecturalInfo by remember { mutableStateOf(editingLocation?.architecturalInfo.orEmpty()) }
    var whyInteresting by remember { mutableStateOf(editingLocation?.whyInteresting.orEmpty()) }
    var sources by remember { mutableStateOf(editingLocation?.informationSources.orEmpty()) }
    var additionalNotes by remember { mutableStateOf(editingLocation?.additionalNotes.orEmpty()) }

    // Section E
    var accessibility by remember { mutableStateOf(editingLocation?.accessibility ?: LocationAccessibility.PUBLIC_ACCESS.wireValue) }
    var condition by remember { mutableStateOf(editingLocation?.condition ?: LocationCondition.PARTIALLY_ABANDONED.wireValue) }
    val hazards = remember { mutableStateListOf<String>().apply { addAll(editingLocation?.safetyHazards.orEmpty()) } }

    // Section F
    var selectedMediaType by remember { mutableStateOf(MediaType.LOCATION_PHOTO) }
    val uploadedPhotos = remember { mutableStateListOf<Pair<String, String>>() }
    var mediaRightsConfirmed by remember { mutableStateOf(false) }

    // Section G
    var accuracyConfirmed by remember { mutableStateOf(false) }
    var safetyRulesConfirmed by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var isGeocoding by remember { mutableStateOf(false) }

    val parsedLat = latText.toDoubleOrNull()?.coerceIn(-90.0, 90.0) ?: 30.3165
    val parsedLon = lonText.toDoubleOrNull()?.coerceIn(-180.0, 180.0) ?: 78.0322

    val gpsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            viewModel.fetchSingleGpsPosition(context) { pos ->
                latText = String.format("%.6f", pos.latitude)
                lonText = String.format("%.6f", pos.longitude)
                pos.altitudeMeters?.let { elevationText = it.toInt().toString() }
                cameraTarget = Triple(pos.latitude, pos.longitude, 14.0)
            }
        } else {
            viewModel.emitMessage("GPS permission denied; tap on the map or enter coordinates manually.")
        }
    }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                uris.forEach { uri ->
                    if (uploadedPhotos.size < 4) {
                        ImageCompressionUtil.compressUriToDataUri(context, uri)
                            .onSuccess { dataUri -> uploadedPhotos.add(dataUri to selectedMediaType.wireValue) }
                            .onFailure { viewModel.emitMessage("Skipped unreadable photo") }
                    }
                }
            }
        }
    }

    fun buildEntryDraft(): LocationEntry = LocationEntry(
        id = editingLocation?.id.orEmpty(),
        name = name,
        alternativeName = altName,
        description = shortDesc,
        state = state,
        district = district,
        tehsil = tehsil,
        village = village,
        landmark = landmark,
        latitude = parsedLat,
        longitude = parsedLon,
        elevationMeters = elevationText.toDoubleOrNull(),
        coordinatesProtected = coordinatesProtected,
        category = category,
        tags = tags.toList(),
        historicalBackground = historicalBg,
        knownHistory = knownHistory,
        localLegends = localLegends,
        paranormalClaims = paranormalClaims,
        reportedIncidents = reportedIncidents,
        architecturalInfo = architecturalInfo,
        whyInteresting = whyInteresting,
        additionalNotes = additionalNotes,
        condition = condition,
        accessibility = accessibility,
        safetyHazards = hazards.toList(),
        informationSources = sources,
        status = editingLocation?.status ?: "draft",
        mediaCount = editingLocation?.mediaCount ?: 0L,
        primaryImageData = editingLocation?.primaryImageData.orEmpty()
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (editingLocation != null) "Edit Field Entry" else "Document a Location") },
                navigationIcon = {
                    if (onCancel != null) {
                        IconButton(onClick = onCancel) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Section ${currentStep + 1} of ${stepTitles.size}: ${stepTitles[currentStep]}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (currentStep + 1).toFloat() / stepTitles.size.toFloat() },
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                )
                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (currentStep) {
                        0 -> {
                            // Section A: Basic Information
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text("Location Name * (min 2 chars)") },
                                modifier = Modifier.fillMaxWidth().testTag("submit_name_input"),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = altName,
                                onValueChange = { altName = it },
                                label = { Text("Alternative / Local Name") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            StateAndDistrictSelectors(
                                selectedState = state,
                                onStateSelected = { newState ->
                                    state = newState
                                    district = PahadCatalog.STATES_AND_DISTRICTS[newState]?.firstOrNull().orEmpty()
                                },
                                selectedDistrict = district,
                                onDistrictSelected = { district = it }
                            )
                            OutlinedTextField(
                                value = tehsil,
                                onValueChange = { tehsil = it },
                                label = { Text("Tehsil / Block") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = village,
                                onValueChange = { village = it },
                                label = { Text("Village or Town") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = landmark,
                                onValueChange = { landmark = it },
                                label = { Text("Nearby Landmark") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = shortDesc,
                                onValueChange = { shortDesc = it },
                                label = { Text("Short Description * (10–600 chars)") },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth().testTag("submit_description_input")
                            )
                        }

                        1 -> {
                            // Section B: Geographic Information (MapLibre + GPS + Nominatim)
                            Text(
                                "Tap anywhere on the OpenStreetMap canvas below to place the location pin, or acquire your GPS position.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(250.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            ) {
                                PahadMapLibreView(
                                    locations = emptyList(),
                                    mapStyleOption = mapStyle,
                                    pickedCoordinate = parsedLat to parsedLon,
                                    cameraTarget = cameraTarget,
                                    onMapClicked = { lat, lon ->
                                        latText = String.format("%.6f", lat)
                                        lonText = String.format("%.6f", lon)
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                        if (fine || coarse) {
                                            viewModel.fetchSingleGpsPosition(context) { pos ->
                                                latText = String.format("%.6f", pos.latitude)
                                                lonText = String.format("%.6f", pos.longitude)
                                                pos.altitudeMeters?.let { elevationText = it.toInt().toString() }
                                                cameraTarget = Triple(pos.latitude, pos.longitude, 14.0)
                                            }
                                        } else {
                                            gpsPermissionLauncher.launch(
                                                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(1f).testTag("submit_use_gps_button")
                                ) {
                                    Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Use GPS")
                                }
                                OutlinedButton(
                                    onClick = {
                                        isGeocoding = true
                                        scope.launch {
                                            viewModel.reverseGeocodeCoordinates(parsedLat, parsedLon)
                                                .onSuccess { place ->
                                                    if (place.state.isNotBlank()) state = place.state
                                                    if (place.district.isNotBlank()) district = place.district
                                                    if (place.villageOrTown.isNotBlank()) village = place.villageOrTown
                                                    viewModel.emitMessage("Matched OSM: ${place.district}, ${place.state}")
                                                }
                                                .onFailure {
                                                    viewModel.emitMessage("Reverse geocoding unavailable offline")
                                                }
                                            isGeocoding = false
                                        }
                                    },
                                    enabled = !isGeocoding,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (isGeocoding) "Looking up..." else "OSM Fill")
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = latText,
                                    onValueChange = { latText = it },
                                    label = { Text("Latitude") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = lonText,
                                    onValueChange = { lonText = it },
                                    label = { Text("Longitude") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                            }
                            OutlinedTextField(
                                value = elevationText,
                                onValueChange = { elevationText = it },
                                label = { Text("Elevation in meters (optional)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Protect Exact Coordinates", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Enable for private property, fragile ruins, or sensitive sites to prevent trespassing.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = coordinatesProtected,
                                    onCheckedChange = { coordinatesProtected = it }
                                )
                            }
                        }

                        2 -> {
                            // Section C: Classification & Tags
                            val categories = (PahadCatalog.CATEGORIES + customCategories.map { it.name }).distinct()
                            Text("Primary Classification", style = MaterialTheme.typography.titleSmall)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                categories.forEach { cat ->
                                    FilterChip(
                                        selected = category == cat,
                                        onClick = { category = cat },
                                        label = { Text(cat) }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Additional Tags (max 10)", style = MaterialTheme.typography.titleSmall)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = tagInput,
                                    onValueChange = { tagInput = it },
                                    label = { Text("Add tag (e.g. british-raj, pine-ridge)") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        val clean = tagInput.trim().lowercase()
                                        if (clean.isNotBlank() && !tags.contains(clean) && tags.size < 10) {
                                            tags.add(clean)
                                            tagInput = ""
                                        }
                                    }
                                ) {
                                    Text("Add")
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                tags.forEach { tag ->
                                    AssistChip(
                                        onClick = { tags.remove(tag) },
                                        label = { Text("#$tag ×") }
                                    )
                                }
                            }
                        }

                        3 -> {
                            // Section D: History vs Folklore
                            Text(
                                "Keep documented historical facts strictly separate from unverified local legends or paranormal accounts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            OutlinedTextField(
                                value = historicalBg,
                                onValueChange = { historicalBg = it },
                                label = { Text("Historical Background") },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = knownHistory,
                                onValueChange = { knownHistory = it },
                                label = { Text("Known History & Timeline") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = architecturalInfo,
                                onValueChange = { architecturalInfo = it },
                                label = { Text("Architectural Details") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = whyInteresting,
                                onValueChange = { whyInteresting = it },
                                label = { Text("Why This Location Is Significant") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = sources,
                                onValueChange = { sources = it },
                                label = { Text("Information Sources & Gazetteers") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = localLegends,
                                onValueChange = { localLegends = it },
                                label = { Text("Local Legends & Oral Folklore") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = paranormalClaims,
                                onValueChange = { paranormalClaims = it },
                                label = { Text("Paranormal Claims (Unverified)") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = reportedIncidents,
                                onValueChange = { reportedIncidents = it },
                                label = { Text("Reported Incidents") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = additionalNotes,
                                onValueChange = { additionalNotes = it },
                                label = { Text("Additional Field Notes") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        4 -> {
                            // Section E: Accessibility, Condition & Safety
                            Text("Accessibility", style = MaterialTheme.typography.titleSmall)
                            LocationAccessibility.entries.forEach { acc ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(selected = accessibility == acc.wireValue, onClick = { accessibility = acc.wireValue })
                                    Text(acc.label, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Structural Condition", style = MaterialTheme.typography.titleSmall)
                            LocationCondition.entries.forEach { cond ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(selected = condition == cond.wireValue, onClick = { condition = cond.wireValue })
                                    Text(cond.label, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Safety Hazards (select all that apply)", style = MaterialTheme.typography.titleSmall)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PahadCatalog.SAFETY_HAZARDS.forEach { hz ->
                                    val selected = hazards.contains(hz)
                                    FilterChip(
                                        selected = selected,
                                        onClick = { if (selected) hazards.remove(hz) else hazards.add(hz) },
                                        label = { Text(hz) }
                                    )
                                }
                            }
                        }

                        5 -> {
                            // Section F: Photographs via Android Photo Picker
                            Text("Photo Category", style = MaterialTheme.typography.titleSmall)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MediaType.entries.forEach { mt ->
                                    FilterChip(
                                        selected = selectedMediaType == mt,
                                        onClick = { selectedMediaType = mt },
                                        label = { Text(mt.label) }
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    multiPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.fillMaxWidth().testTag("submit_pick_photos_button")
                            ) {
                                Icon(Icons.Filled.AddAPhoto, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Select Photographs (${uploadedPhotos.size}/4)")
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                uploadedPhotos.forEachIndexed { idx, (dataUri, type) ->
                                    Box(modifier = Modifier.size(130.dp)) {
                                        EncodedPhotoImage(
                                            dataOrUrl = dataUri,
                                            contentDescription = "Selected field photograph",
                                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)),
                                            contentScale = ContentScale.Crop
                                        )
                                        IconButton(
                                            onClick = { uploadedPhotos.removeAt(idx) },
                                            modifier = Modifier.align(Alignment.TopEnd)
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = "Remove photo")
                                        }
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = mediaRightsConfirmed, onCheckedChange = { mediaRightsConfirmed = it })
                                Text(
                                    "I confirm these photographs are my own or properly licensed, with no unauthorized copyrighted material.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }

                        6 -> {
                            // Section G: Preview & Verification
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Submission Preview", style = MaterialTheme.typography.titleLarge)
                                    Text(name.ifBlank { "(Missing Name)" }, style = MaterialTheme.typography.headlineSmall)
                                    Text("$category · $district, $state", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                                    Text(
                                        if (coordinatesProtected) "Coordinates: Protected" else "Coordinates: ${formatCoordinates(parsedLat, parsedLon)}",
                                        style = CoordinateTextStyle
                                    )
                                    Text(shortDesc.ifBlank { "(Missing short description)" }, style = MaterialTheme.typography.bodyMedium)
                                    Text("Condition: ${LocationCondition.fromWire(condition).label} · Access: ${LocationAccessibility.fromWire(accessibility).label}", style = MaterialTheme.typography.bodySmall)
                                    Text("Photos attached: ${uploadedPhotos.size}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = accuracyConfirmed, onCheckedChange = { accuracyConfirmed = it })
                                Text(
                                    "I confirm this documentation is accurate to the best of my knowledge and distinguishes fact from folklore.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = safetyRulesConfirmed, onCheckedChange = { safetyRulesConfirmed = it })
                                Text(
                                    "I acknowledge property access boundaries, local laws, and Himalayan terrain safety guidelines.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Bottom Wizard Controls
                val canSubmitFields = name.trim().length >= 2 && shortDesc.trim().length >= 10 && district.trim().length >= 2
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (currentStep > 0) {
                        OutlinedButton(
                            onClick = { currentStep-- },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Previous")
                        }
                    }
                    if (currentStep < stepTitles.lastIndex) {
                        Button(
                            onClick = { currentStep++ },
                            modifier = Modifier.weight(1f).testTag("submit_next_step_button")
                        ) {
                            Text("Next")
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                isSaving = true
                                viewModel.saveOrSubmitLocation(
                                    existingId = editingLocation?.id,
                                    draft = buildEntryDraft(),
                                    photoDataList = uploadedPhotos.toList(),
                                    submitForReview = false
                                ) { res ->
                                    isSaving = false
                                    if (res.isSuccess) onSavedOrSubmitted()
                                }
                            },
                            enabled = !isSaving && canSubmitFields,
                            modifier = Modifier.weight(1f).testTag("save_draft_button")
                        ) {
                            Text("Save Draft")
                        }
                        Button(
                            onClick = {
                                isSaving = true
                                viewModel.saveOrSubmitLocation(
                                    existingId = editingLocation?.id,
                                    draft = buildEntryDraft(),
                                    photoDataList = uploadedPhotos.toList(),
                                    submitForReview = true
                                ) { res ->
                                    isSaving = false
                                    if (res.isSuccess) onSavedOrSubmitted()
                                }
                            },
                            enabled = !isSaving && canSubmitFields && accuracyConfirmed && safetyRulesConfirmed && (uploadedPhotos.isEmpty() || mediaRightsConfirmed),
                            modifier = Modifier.weight(1f).testTag("submit_for_review_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            } else {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Submit")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StateAndDistrictSelectors(
    selectedState: String,
    onStateSelected: (String) -> Unit,
    selectedDistrict: String,
    onDistrictSelected: (String) -> Unit
) {
    var stateExpanded by remember { mutableStateOf(false) }
    var districtExpanded by remember { mutableStateOf(false) }
    val districts = PahadCatalog.STATES_AND_DISTRICTS[selectedState].orEmpty()

    ExposedDropdownMenuBox(
        expanded = stateExpanded,
        onExpandedChange = { stateExpanded = !stateExpanded }
    ) {
        OutlinedTextField(
            value = selectedState,
            onValueChange = onStateSelected,
            label = { Text("State *") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = stateExpanded) },
            modifier = Modifier.menuAnchor().fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = stateExpanded,
            onDismissRequest = { stateExpanded = false }
        ) {
            PahadCatalog.STATES_AND_DISTRICTS.keys.forEach { st ->
                DropdownMenuItem(
                    text = { Text(st) },
                    onClick = {
                        onStateSelected(st)
                        stateExpanded = false
                    }
                )
            }
        }
    }

    ExposedDropdownMenuBox(
        expanded = districtExpanded,
        onExpandedChange = { districtExpanded = !districtExpanded }
    ) {
        OutlinedTextField(
            value = selectedDistrict,
            onValueChange = onDistrictSelected,
            label = { Text("District *") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = districtExpanded) },
            modifier = Modifier.menuAnchor().fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = districtExpanded,
            onDismissRequest = { districtExpanded = false }
        ) {
            districts.forEach { d ->
                DropdownMenuItem(
                    text = { Text(d) },
                    onClick = {
                        onDistrictSelected(d)
                        districtExpanded = false
                    }
                )
            }
        }
    }
}
