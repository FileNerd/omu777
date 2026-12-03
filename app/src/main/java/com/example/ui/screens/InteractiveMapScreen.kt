package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.LocationEntry
import com.example.data.model.PahadCatalog
import com.example.data.model.UiState
import com.example.data.preferences.MapStyleOption
import com.example.data.remote.TravelMode
import com.example.ui.components.PahadMapLibreView
import com.example.ui.components.formatCoordinates
import com.example.ui.components.formatDistance
import com.example.ui.components.formatDuration
import com.example.ui.theme.CoordinateTextStyle
import com.example.ui.viewmodel.MainViewModel

@Composable
fun InteractiveMapScreen(
    viewModel: MainViewModel,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onOpenLocation: (String) -> Unit
) {
    val context = LocalContext.current
    val approvedState by viewModel.approvedLocations.collectAsStateWithLifecycle()
    val mapStyle by viewModel.mapStyle.collectAsStateWithLifecycle()
    val gpsPosition by viewModel.gpsPosition.collectAsStateWithLifecycle()
    val isTracking by viewModel.isGpsTracking.collectAsStateWithLifecycle()
    val activeRoute by viewModel.activeRoute.collectAsStateWithLifecycle()
    val routingDestination by viewModel.routingDestination.collectAsStateWithLifecycle()
    val isRoutingLoading by viewModel.isRoutingLoading.collectAsStateWithLifecycle()
    val osmResults by viewModel.osmSearchResults.collectAsStateWithLifecycle()

    var searchText by remember { mutableStateOf("") }
    var stateFilter by remember { mutableStateOf<String?>(null) }
    var categoryFilter by remember { mutableStateOf<String?>(null) }
    var selectedLocation by remember { mutableStateOf<LocationEntry?>(null) }
    var cameraTarget by remember { mutableStateOf<Triple<Double, Double, Double>?>(null) }
    var showStyleMenu by remember { mutableStateOf(false) }
    var showStepsSheet by remember { mutableStateOf(false) }
    var pendingActionAfterPerm by remember { mutableStateOf<(() -> Unit)?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            pendingActionAfterPerm?.invoke()
        } else {
            viewModel.emitMessage("Location permission denied. Enable location access to use GPS features.")
        }
        pendingActionAfterPerm = null
    }

    fun withLocationPermission(action: () -> Unit) {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fine || coarse) {
            action()
        } else {
            pendingActionAfterPerm = action
            permissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    val approvedLocations = (approvedState as? UiState.Success)?.data.orEmpty()
    val filteredLocations = remember(approvedLocations, searchText, stateFilter, categoryFilter) {
        val q = searchText.trim().lowercase()
        approvedLocations.filter { loc ->
            val matchQ = q.isEmpty() || loc.name.lowercase().contains(q) || loc.district.lowercase().contains(q)
            val matchS = stateFilter == null || loc.state.equals(stateFilter, ignoreCase = true)
            val matchC = categoryFilter == null || loc.category.equals(categoryFilter, ignoreCase = true)
            matchQ && matchS && matchC
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        PahadMapLibreView(
            locations = filteredLocations,
            mapStyleOption = mapStyle,
            userPosition = gpsPosition,
            activeRoute = activeRoute,
            cameraTarget = cameraTarget,
            onLocationClicked = { loc ->
                selectedLocation = loc
                cameraTarget = Triple(loc.latitude, loc.longitude, 12.5)
            },
            onMapClicked = { _, _ ->
                selectedLocation = null
                viewModel.clearOsmSearchResults()
            },
            modifier = Modifier.fillMaxSize()
        )

        // Top Search & Filter Overlay
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                shape = RoundedCornerShape(16.dp),
                shadowElevation = 4.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = searchText,
                            onValueChange = {
                                searchText = it
                                viewModel.searchOsmPlaces(it)
                            },
                            placeholder = { Text("Search locations or OSM places...") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchText.isNotEmpty()) {
                                    IconButton(onClick = {
                                        searchText = ""
                                        viewModel.clearOsmSearchResults()
                                    }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear")
                                    }
                                }
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("map_search_input")
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = onToggleFullscreen,
                            modifier = Modifier.testTag("map_fullscreen_button")
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                contentDescription = if (isFullscreen) "Exit full-screen map" else "Full-screen map"
                            )
                        }
                    }

                    if (!isFullscreen) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = stateFilter == null,
                                onClick = { stateFilter = null },
                                label = { Text("All States") }
                            )
                            listOf("Uttarakhand", "Himachal Pradesh").forEach { st ->
                                FilterChip(
                                    selected = stateFilter == st,
                                    onClick = { stateFilter = if (stateFilter == st) null else st },
                                    label = { Text(st) }
                                )
                            }
                            PahadCatalog.CATEGORIES.take(6).forEach { cat ->
                                FilterChip(
                                    selected = categoryFilter == cat,
                                    onClick = { categoryFilter = if (categoryFilter == cat) null else cat },
                                    label = { Text(cat) }
                                )
                            }
                        }
                    }
                }
            }

            // OSM Place Search Suggestions
            AnimatedVisibility(visible = osmResults.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        osmResults.take(4).forEach { place ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        cameraTarget = Triple(place.latitude, place.longitude, 12.2)
                                        viewModel.clearOsmSearchResults()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.MyLocation,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = place.displayName,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Live GPS Telemetry Pill
            if (gpsPosition != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.GpsFixed,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = formatCoordinates(gpsPosition!!.latitude, gpsPosition!!.longitude) +
                                (gpsPosition!!.altitudeMeters?.let { " · ${it.toInt()}m" } ?: ""),
                            style = CoordinateTextStyle,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // Right-side Map Controls (Layer Switcher, Live GPS Tracking, Locate Me)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.End
        ) {
            Box {
                SmallFloatingActionButton(
                    onClick = { showStyleMenu = true },
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("map_style_button")
                ) {
                    Icon(Icons.Filled.Layers, contentDescription = "Switch map style")
                }
                DropdownMenu(
                    expanded = showStyleMenu,
                    onDismissRequest = { showStyleMenu = false }
                ) {
                    MapStyleOption.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = {
                                viewModel.setMapStyle(option)
                                showStyleMenu = false
                            }
                        )
                    }
                }
            }

            SmallFloatingActionButton(
                onClick = {
                    withLocationPermission {
                        viewModel.toggleLiveGpsTracking(context, !isTracking)
                    }
                },
                containerColor = if (isTracking) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surface,
                contentColor = if (isTracking) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("map_live_tracking_button")
            ) {
                Icon(Icons.Filled.GpsFixed, contentDescription = "Toggle live GPS tracking")
            }

            FloatingActionButton(
                onClick = {
                    withLocationPermission {
                        viewModel.fetchSingleGpsPosition(context) { pos ->
                            cameraTarget = Triple(pos.latitude, pos.longitude, 13.5)
                        }
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("map_locate_me_button")
            ) {
                Icon(Icons.Filled.MyLocation, contentDescription = "Locate Me")
            }
        }

        // Active Navigation Route Card
        if (activeRoute != null && routingDestination != null) {
            val route = activeRoute!!
            val dest = routingDestination!!
            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 34.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Route to ${dest.name}",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${formatDistance(route.totalDistanceMeters)} · ${formatDuration(route.totalDurationSeconds)} (${route.mode.label})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        IconButton(onClick = viewModel::clearNavigationRoute) {
                            Icon(Icons.Filled.Close, contentDescription = "Stop route")
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = route.mode == TravelMode.DRIVING,
                            onClick = { withLocationPermission { viewModel.startNavigationRoute(context, dest, TravelMode.DRIVING) } },
                            leadingIcon = { Icon(Icons.Filled.DirectionsCar, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Drive") }
                        )
                        FilterChip(
                            selected = route.mode == TravelMode.WALKING,
                            onClick = { withLocationPermission { viewModel.startNavigationRoute(context, dest, TravelMode.WALKING) } },
                            leadingIcon = { Icon(Icons.Filled.DirectionsWalk, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Trek") }
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        TextButton(onClick = { showStepsSheet = !showStepsSheet }) {
                            Text(if (showStepsSheet) "Hide Steps" else "Steps (${route.steps.size})")
                        }
                        IconButton(onClick = {
                            val geoUri = Uri.parse("geo:${dest.latitude},${dest.longitude}?q=${dest.latitude},${dest.longitude}(${Uri.encode(dest.name)})")
                            context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
                        }) {
                            Icon(Icons.Filled.OpenInNew, contentDescription = "Open external navigation")
                        }
                    }

                    AnimatedVisibility(visible = showStepsSheet && route.steps.isNotEmpty()) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 170.dp)
                                .padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            itemsIndexed(route.steps) { index, step ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${index + 1}. ${step.instruction}",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = formatDistance(step.distanceMeters),
                                        style = CoordinateTextStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else if (selectedLocation != null) {
            // Location Marker Preview Card
            val loc = selectedLocation!!
            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 34.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(loc.category, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            Text(loc.name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${loc.district}, ${loc.state}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { selectedLocation = null }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close preview")
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(loc.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onOpenLocation(loc.id) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Text("View Dossier")
                        }
                        if (!loc.coordinatesProtected) {
                            OutlinedButton(
                                onClick = {
                                    withLocationPermission {
                                        viewModel.startNavigationRoute(context, loc, TravelMode.DRIVING)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                if (isRoutingLoading) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Filled.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Route Here")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
