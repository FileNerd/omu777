package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.LocationAccessibility
import com.example.data.model.LocationCondition
import com.example.data.model.MediaType
import com.example.data.model.PahadCatalog
import com.example.data.model.ReportType
import com.example.data.model.UiState
import com.example.data.remote.TravelMode
import com.example.ui.components.EncodedPhotoImage
import com.example.ui.components.PahadMapLibreView
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCoordinates
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.CoordinateTextStyle
import com.example.ui.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LocationDetailScreen(
    locationId: String,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onNavigateToMap: () -> Unit
) {
    val context = LocalContext.current
    val locationFlow = remember(locationId) { viewModel.observeLocationDetail(locationId) }
    val mediaFlow = remember(locationId) { viewModel.observeLocationMedia(locationId) }
    val historyFlow = remember(locationId) { viewModel.observeLocationHistory(locationId) }

    val location by locationFlow.collectAsStateWithLifecycle(initialValue = null)
    val mediaList by mediaFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val historyList by historyFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val savedState by viewModel.savedLocations.collectAsStateWithLifecycle()
    val mapStyle by viewModel.mapStyle.collectAsStateWithLifecycle()

    var showReportDialog by remember { mutableStateOf(false) }
    var showEditSuggestionDialog by remember { mutableStateOf(false) }
    var showSaveCollectionDialog by remember { mutableStateOf(false) }
    var fullScreenPhotoData by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val loc = location ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            viewModel.uploadExtraPhoto(
                context = context,
                location = loc,
                uri = uri,
                mediaType = MediaType.LOCATION_PHOTO.wireValue,
                caption = "${loc.name} field photograph"
            )
        }
    }

    val isSaved = (savedState as? UiState.Success)?.data?.any { it.locationId == locationId } == true

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(location?.name ?: "Location Dossier", maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    val loc = location
                    if (loc != null) {
                        IconButton(
                            onClick = {
                                if (isSaved) {
                                    viewModel.toggleSaveLocation(loc)
                                } else {
                                    showSaveCollectionDialog = true
                                }
                            },
                            modifier = Modifier.testTag("detail_save_button")
                        ) {
                            Icon(
                                imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = if (isSaved) "Remove from saved" else "Save location"
                            )
                        }
                        IconButton(
                            onClick = {
                                val coordPart = if (loc.coordinatesProtected) "Protected coordinates"
                                else formatCoordinates(loc.latitude, loc.longitude)
                                val shareText = "${loc.name} (${loc.district}, ${loc.state})\nCategory: ${loc.category}\n$coordPart\n\n${loc.description}\n— Discovered on The TaLeS of Pahad"
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share Location Story"))
                            },
                            modifier = Modifier.testTag("detail_share_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "Share location")
                        }
                    }
                }
            )
        }
    ) { padding ->
        val loc = location
        if (loc == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header Metadata
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = loc.category,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            StatusPill(loc.status)
                        }

                        Text(loc.name, style = MaterialTheme.typography.displaySmall)
                        if (loc.alternativeName.isNotBlank()) {
                            Text(
                                text = "Also known as: ${loc.alternativeName}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Text(
                            text = listOfNotNull(
                                loc.village.takeIf { it.isNotBlank() },
                                loc.tehsil.takeIf { it.isNotBlank() },
                                loc.district,
                                loc.state
                            ).joinToString(", "),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Documented by ${loc.submittedByName} · Submitted ${formatTimestamp(loc.createdAt)} · Updated ${formatTimestamp(loc.updatedAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Photo Gallery
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Archival Photographs (${mediaList.size})", style = MaterialTheme.typography.titleLarge)
                            TextButton(
                                onClick = {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.testTag("detail_add_photo_button")
                            ) {
                                Icon(Icons.Filled.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Photo")
                            }
                        }

                        if (mediaList.isEmpty() && loc.primaryImageData.isBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No photographs uploaded yet. Explorers visiting this site can contribute field photographs.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (mediaList.isEmpty() && loc.primaryImageData.isNotBlank()) {
                                    Card(
                                        onClick = { fullScreenPhotoData = loc.primaryImageData },
                                        modifier = Modifier.size(width = 260.dp, height = 180.dp)
                                    ) {
                                        EncodedPhotoImage(
                                            dataOrUrl = loc.primaryImageData,
                                            contentDescription = loc.name,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                } else {
                                    mediaList.forEach { media ->
                                        Card(
                                            onClick = { fullScreenPhotoData = media.mediaData },
                                            modifier = Modifier.size(width = 260.dp, height = 195.dp),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                        ) {
                                            Column {
                                                EncodedPhotoImage(
                                                    dataOrUrl = media.mediaData,
                                                    contentDescription = media.caption.ifBlank { loc.name },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .weight(1f),
                                                    contentScale = ContentScale.Crop
                                                )
                                                Text(
                                                    text = "${MediaType.fromWire(media.mediaType).label} · ${media.uploadedByName}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(8.dp),
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Overview & Tags
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Field Summary", style = MaterialTheme.typography.titleLarge)
                            Text(loc.description, style = MaterialTheme.typography.bodyLarge)
                            if (loc.whyInteresting.isNotBlank()) {
                                Text("Why This Site Matters", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                                Text(loc.whyInteresting, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (loc.tags.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    loc.tags.forEach { tag ->
                                        AssistChip(onClick = {}, label = { Text("#$tag") })
                                    }
                                }
                            }
                        }
                    }
                }

                // Coordinates & MapLibre Preview + Navigation
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Geographic Position & Navigation", style = MaterialTheme.typography.titleLarge)
                            if (loc.coordinatesProtected) {
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = "Exact coordinates are hidden to protect this sensitive, restricted, or private property site.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = formatCoordinates(loc.latitude, loc.longitude) +
                                        (loc.elevationMeters?.let { " · Elevation ${it.toInt()} m" } ?: ""),
                                    style = CoordinateTextStyle,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                if (loc.landmark.isNotBlank()) {
                                    Text("Nearest Landmark: ${loc.landmark}", style = MaterialTheme.typography.bodySmall)
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(200.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                ) {
                                    PahadMapLibreView(
                                        locations = listOf(loc),
                                        mapStyleOption = mapStyle,
                                        cameraTarget = Triple(loc.latitude, loc.longitude, 13.0),
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            viewModel.startNavigationRoute(context, loc, TravelMode.DRIVING)
                                            onNavigateToMap()
                                        },
                                        modifier = Modifier.weight(1f).testTag("detail_navigate_osm_button"),
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                                    ) {
                                        Icon(Icons.Filled.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("OSM Route")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val uri = Uri.parse("geo:${loc.latitude},${loc.longitude}?q=${loc.latitude},${loc.longitude}(${Uri.encode(loc.name)})")
                                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                        },
                                        modifier = Modifier.weight(1f).testTag("detail_external_nav_button")
                                    ) {
                                        Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("External App")
                                    }
                                }
                            }
                        }
                    }
                }

                // Verified History vs Unverified Folklore (Strict Separation)
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.HistoryEdu, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Historical Record & Architecture", style = MaterialTheme.typography.titleLarge)
                            }
                            if (loc.historicalBackground.isNotBlank()) {
                                Text("Historical Background", style = MaterialTheme.typography.titleSmall)
                                Text(loc.historicalBackground, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (loc.knownHistory.isNotBlank()) {
                                Text("Documented History", style = MaterialTheme.typography.titleSmall)
                                Text(loc.knownHistory, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (loc.architecturalInfo.isNotBlank()) {
                                Text("Architectural Notes", style = MaterialTheme.typography.titleSmall)
                                Text(loc.architecturalInfo, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (loc.informationSources.isNotBlank()) {
                                Text("Sources & References", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                                Text(loc.informationSources, style = MaterialTheme.typography.bodySmall)
                            }
                            if (loc.historicalBackground.isBlank() && loc.knownHistory.isBlank() && loc.architecturalInfo.isBlank()) {
                                Text(
                                    "No historical archive notes documented yet. Use Suggest an Edit to contribute verifiable historical citations.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (loc.localLegends.isNotBlank() || loc.paranormalClaims.isNotBlank() || loc.reportedIncidents.isNotBlank()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text("Folklore & Unverified Accounts", style = MaterialTheme.typography.titleLarge)
                                        Text(
                                            "Oral legends and paranormal claims are recorded as cultural folklore, not verified historical facts.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                }
                                if (loc.localLegends.isNotBlank()) {
                                    Text("Local Legends", style = MaterialTheme.typography.titleSmall)
                                    Text(loc.localLegends, style = MaterialTheme.typography.bodyMedium)
                                }
                                if (loc.paranormalClaims.isNotBlank()) {
                                    Text("Paranormal Claims", style = MaterialTheme.typography.titleSmall)
                                    Text(loc.paranormalClaims, style = MaterialTheme.typography.bodyMedium)
                                }
                                if (loc.reportedIncidents.isNotBlank()) {
                                    Text("Reported Incidents", style = MaterialTheme.typography.titleSmall)
                                    Text(loc.reportedIncidents, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }

                // Safety & Accessibility
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Condition, Access & Safety", style = MaterialTheme.typography.titleLarge)
                            }
                            Text("Condition: ${LocationCondition.fromWire(loc.condition).label}", style = MaterialTheme.typography.bodyMedium)
                            Text("Accessibility: ${LocationAccessibility.fromWire(loc.accessibility).label}", style = MaterialTheme.typography.bodyMedium)
                            if (loc.safetyHazards.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    loc.safetyHazards.forEach { hazard ->
                                        AssistChip(onClick = {}, label = { Text(hazard) })
                                    }
                                }
                            }
                            if (loc.additionalNotes.isNotBlank()) {
                                Text(loc.additionalNotes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                // Community Actions
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showEditSuggestionDialog = true },
                            modifier = Modifier.weight(1f).testTag("detail_suggest_edit_button")
                        ) {
                            Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Suggest Edit")
                        }
                        OutlinedButton(
                            onClick = { showReportDialog = true },
                            modifier = Modifier.weight(1f).testTag("detail_report_button")
                        ) {
                            Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Report Issue")
                        }
                    }
                }

                // Edit & Moderation History
                if (historyList.isNotEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Revision & Review Trail", style = MaterialTheme.typography.titleLarge)
                                }
                                historyList.forEach { entry ->
                                    Text(
                                        text = "${formatTimestamp(entry.createdAt)} · ${entry.changedByName}: ${entry.changeDescription}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSaveCollectionDialog && location != null) {
        var chosenCollection by remember { mutableStateOf(PahadCatalog.COLLECTION_FOLDERS.first()) }
        AlertDialog(
            onDismissRequest = { showSaveCollectionDialog = false },
            title = { Text("Save to Collection") },
            text = {
                Column {
                    PahadCatalog.COLLECTION_FOLDERS.forEach { folder ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            RadioButton(
                                selected = chosenCollection == folder,
                                onClick = { chosenCollection = folder }
                            )
                            Text(folder, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.toggleSaveLocation(location!!, chosenCollection)
                    showSaveCollectionDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveCollectionDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showReportDialog && location != null) {
        var selectedReportType by remember { mutableStateOf(ReportType.INACCURATE_INFO) }
        var reasonText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("Report Location Entry") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportType.entries.forEach { rt ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = selectedReportType == rt, onClick = { selectedReportType = rt })
                            Text(rt.label, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    OutlinedTextField(
                        value = reasonText,
                        onValueChange = { reasonText = it },
                        label = { Text("Describe issue (min 5 chars)") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.submitReport(location!!, selectedReportType.wireValue, reasonText) {
                            showReportDialog = false
                        }
                    },
                    enabled = reasonText.trim().length >= 5
                ) {
                    Text("Submit Report")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showEditSuggestionDialog && location != null) {
        var fieldSummary by remember { mutableStateOf("") }
        var proposedHistory by remember { mutableStateOf(location!!.historicalBackground) }
        var proposedLegends by remember { mutableStateOf(location!!.localLegends) }
        var proposedSafety by remember { mutableStateOf("") }
        var rationale by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showEditSuggestionDialog = false },
            title = { Text("Suggest Correction") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = fieldSummary,
                        onValueChange = { fieldSummary = it },
                        label = { Text("Summary of proposed edit") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = proposedHistory,
                        onValueChange = { proposedHistory = it },
                        label = { Text("Updated Historical Background") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = proposedLegends,
                        onValueChange = { proposedLegends = it },
                        label = { Text("Updated Local Legends") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = proposedSafety,
                        onValueChange = { proposedSafety = it },
                        label = { Text("Safety / Access Note") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = rationale,
                        onValueChange = { rationale = it },
                        label = { Text("Source / Rationale (required)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.submitEditSuggestion(
                            location!!,
                            fieldSummary,
                            proposedHistory,
                            proposedLegends,
                            proposedSafety,
                            rationale
                        ) { showEditSuggestionDialog = false }
                    },
                    enabled = rationale.trim().length >= 5
                ) {
                    Text("Send for Review")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditSuggestionDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (fullScreenPhotoData != null) {
        AlertDialog(
            onDismissRequest = { fullScreenPhotoData = null },
            confirmButton = {
                TextButton(onClick = { fullScreenPhotoData = null }) { Text("Close") }
            },
            text = {
                EncodedPhotoImage(
                    dataOrUrl = fullScreenPhotoData!!,
                    contentDescription = "Enlarged field photograph",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Fit
                )
            }
        )
    }
}
