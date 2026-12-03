package com.example.ui.components

import android.graphics.Color
import android.os.Bundle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.LocationEntry
import com.example.data.preferences.MapStyleOption
import com.example.data.remote.NavigationRoute
import com.example.ui.viewmodel.GpsPosition
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.PropertyFactory.textAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.PropertyFactory.textField
import org.maplibre.android.style.layers.PropertyFactory.textHaloColor
import org.maplibre.android.style.layers.PropertyFactory.textHaloWidth
import org.maplibre.android.style.layers.PropertyFactory.textOffset
import org.maplibre.android.style.layers.PropertyFactory.textSize
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

private const val LOCATIONS_SOURCE_ID = "pahad-locations-source"
private const val LOCATIONS_CIRCLE_LAYER_ID = "pahad-locations-circle"
private const val LOCATIONS_LABEL_LAYER_ID = "pahad-locations-label"

private const val USER_SOURCE_ID = "pahad-user-source"
private const val USER_HALO_LAYER_ID = "pahad-user-halo"
private const val USER_DOT_LAYER_ID = "pahad-user-dot"

private const val PICKED_SOURCE_ID = "pahad-picked-source"
private const val PICKED_LAYER_ID = "pahad-picked-layer"

private const val ROUTE_SOURCE_ID = "pahad-route-source"
private const val ROUTE_LAYER_ID = "pahad-route-layer"

@Composable
fun PahadMapLibreView(
    locations: List<LocationEntry>,
    mapStyleOption: MapStyleOption,
    userPosition: GpsPosition? = null,
    pickedCoordinate: Pair<Double, Double>? = null,
    activeRoute: NavigationRoute? = null,
    cameraTarget: Triple<Double, Double, Double>? = null,
    onLocationClicked: ((LocationEntry) -> Unit)? = null,
    onMapClicked: ((Double, Double) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    remember(context) { MapLibre.getInstance(context.applicationContext) }

    val mapView = remember {
        MapView(context).apply { onCreate(Bundle()) }
    }

    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleReady by remember { mutableStateOf(false) }

    val latestLocations by rememberUpdatedState(locations)
    val latestOnLocationClicked by rememberUpdatedState(onLocationClicked)
    val latestOnMapClicked by rememberUpdatedState(onMapClicked)

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Load or reload map style when style option changes
    LaunchedEffect(mapLibreMap, mapStyleOption) {
        val map = mapLibreMap ?: return@LaunchedEffect
        styleReady = false
        val styleBuilder = when (mapStyleOption) {
            MapStyleOption.LIBERTY_VECTOR ->
                Style.Builder().fromUri("https://tiles.openfreemap.org/styles/liberty")
            MapStyleOption.OSM_STANDARD ->
                Style.Builder().fromJson(osmRasterStyleJson(
                    tilesUrl = "https://tile.openstreetmap.org/{z}/{x}/{y}.png",
                    attribution = "© OpenStreetMap contributors"
                ))
            MapStyleOption.HIMALAYAN_TOPO ->
                Style.Builder().fromJson(osmRasterStyleJson(
                    tilesUrl = "https://a.tile.opentopomap.org/{z}/{x}/{y}.png",
                    attribution = "© OpenTopoMap (CC-BY-SA) · © OpenStreetMap"
                ))
        }
        map.setStyle(styleBuilder) { style ->
            ensureOverlayLayers(style)
            syncLocationFeatures(style, latestLocations)
            syncUserPosition(style, userPosition)
            syncPickedCoordinate(style, pickedCoordinate)
            syncRouteGeometry(style, activeRoute)
            styleReady = true
        }
    }

    // Sync GeoJSON sources whenever data changes
    LaunchedEffect(styleReady, locations) {
        if (!styleReady) return@LaunchedEffect
        mapLibreMap?.getStyle { style -> syncLocationFeatures(style, locations) }
    }

    LaunchedEffect(styleReady, userPosition) {
        if (!styleReady) return@LaunchedEffect
        mapLibreMap?.getStyle { style -> syncUserPosition(style, userPosition) }
    }

    LaunchedEffect(styleReady, pickedCoordinate) {
        if (!styleReady) return@LaunchedEffect
        mapLibreMap?.getStyle { style -> syncPickedCoordinate(style, pickedCoordinate) }
    }

    LaunchedEffect(styleReady, activeRoute) {
        if (!styleReady) return@LaunchedEffect
        val map = mapLibreMap ?: return@LaunchedEffect
        map.getStyle { style -> syncRouteGeometry(style, activeRoute) }
        if (activeRoute != null && activeRoute.points.size >= 2) {
            val builder = LatLngBounds.Builder()
            activeRoute.points.forEach { builder.include(LatLng(it.latitude, it.longitude)) }
            runCatching {
                map.animateCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), 120), 900)
            }
        }
    }

    LaunchedEffect(mapLibreMap, cameraTarget) {
        val map = mapLibreMap ?: return@LaunchedEffect
        val target = cameraTarget ?: return@LaunchedEffect
        map.animateCamera(
            CameraUpdateFactory.newCameraPosition(
                CameraPosition.Builder()
                    .target(LatLng(target.first, target.second))
                    .zoom(target.third)
                    .build()
            ),
            700
        )
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = {
                mapView.apply {
                    getMapAsync { map ->
                        mapLibreMap = map
                        map.uiSettings.isAttributionEnabled = false
                        map.uiSettings.isLogoEnabled = false
                        map.uiSettings.isCompassEnabled = true
                        map.uiSettings.isRotateGesturesEnabled = true
                        map.uiSettings.isTiltGesturesEnabled = true
                        // Initial focus on Uttarakhand & Himachal Pradesh, India
                        map.cameraPosition = CameraPosition.Builder()
                            .target(LatLng(30.65, 78.25))
                            .zoom(6.6)
                            .build()

                        map.addOnMapClickListener { latLng ->
                            val screenPt = map.projection.toScreenLocation(latLng)
                            val hitFeatures = map.queryRenderedFeatures(screenPt, LOCATIONS_CIRCLE_LAYER_ID, LOCATIONS_LABEL_LAYER_ID)
                            val clickedId = hitFeatures.firstOrNull()?.getStringProperty("id")
                            if (!clickedId.isNullOrBlank()) {
                                val matched = latestLocations.firstOrNull { it.id == clickedId }
                                if (matched != null && latestOnLocationClicked != null) {
                                    latestOnLocationClicked?.invoke(matched)
                                    return@addOnMapClickListener true
                                }
                            }
                            latestOnMapClicked?.invoke(latLng.latitude, latLng.longitude)
                            true
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // OpenStreetMap & Tile Provider Attribution Pill
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
        ) {
            Text(
                text = mapStyleOption.attribution,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

private fun ensureOverlayLayers(style: Style) {
    if (style.getSource(ROUTE_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(ROUTE_SOURCE_ID))
        style.addLayer(
            LineLayer(ROUTE_LAYER_ID, ROUTE_SOURCE_ID).withProperties(
                lineColor(Color.parseColor("#0A0A0A")),
                lineWidth(5.5f),
                lineCap(Property.LINE_CAP_ROUND),
                lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }

    if (style.getSource(LOCATIONS_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(LOCATIONS_SOURCE_ID))
        style.addLayer(
            CircleLayer(LOCATIONS_CIRCLE_LAYER_ID, LOCATIONS_SOURCE_ID).withProperties(
                circleRadius(9f),
                circleColor(get("colorHex")),
                circleStrokeWidth(2.5f),
                circleStrokeColor(Color.parseColor("#FFFFFF"))
            )
        )
        style.addLayer(
            SymbolLayer(LOCATIONS_LABEL_LAYER_ID, LOCATIONS_SOURCE_ID).withProperties(
                textField(get("name")),
                textSize(12f),
                textColor(Color.parseColor("#0A0A0A")),
                textHaloColor(Color.parseColor("#FFFFFF")),
                textHaloWidth(1.5f),
                textOffset(arrayOf(0f, 1.5f)),
                textAllowOverlap(false)
            )
        )
    }

    if (style.getSource(PICKED_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(PICKED_SOURCE_ID))
        style.addLayer(
            CircleLayer(PICKED_LAYER_ID, PICKED_SOURCE_ID).withProperties(
                circleRadius(10f),
                circleColor(Color.parseColor("#0A0A0A")),
                circleStrokeWidth(3f),
                circleStrokeColor(Color.parseColor("#FFFFFF"))
            )
        )
    }

    if (style.getSource(USER_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(USER_SOURCE_ID))
        style.addLayer(
            CircleLayer(USER_HALO_LAYER_ID, USER_SOURCE_ID).withProperties(
                circleRadius(16f),
                circleColor(Color.parseColor("#330A0A0A"))
            )
        )
        style.addLayer(
            CircleLayer(USER_DOT_LAYER_ID, USER_SOURCE_ID).withProperties(
                circleRadius(7.5f),
                circleColor(Color.parseColor("#111111")),
                circleStrokeWidth(2.5f),
                circleStrokeColor(Color.WHITE)
            )
        )
    }
}

private fun syncLocationFeatures(style: Style, locations: List<LocationEntry>) {
    val source = style.getSourceAs<GeoJsonSource>(LOCATIONS_SOURCE_ID) ?: return
    val features = locations
        .filter { !it.coordinatesProtected }
        .map { loc ->
            val feature = Feature.fromGeometry(Point.fromLngLat(loc.longitude, loc.latitude))
            feature.addStringProperty("id", loc.id)
            feature.addStringProperty("name", loc.name)
            feature.addStringProperty("category", loc.category)
            feature.addStringProperty("colorHex", categoryColorHex(loc.category))
            feature
        }
    source.setGeoJson(FeatureCollection.fromFeatures(features))
}

private fun syncUserPosition(style: Style, pos: GpsPosition?) {
    val source = style.getSourceAs<GeoJsonSource>(USER_SOURCE_ID) ?: return
    if (pos == null) {
        source.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
    } else {
        source.setGeoJson(
            FeatureCollection.fromFeature(
                Feature.fromGeometry(Point.fromLngLat(pos.longitude, pos.latitude))
            )
        )
    }
}

private fun syncPickedCoordinate(style: Style, picked: Pair<Double, Double>?) {
    val source = style.getSourceAs<GeoJsonSource>(PICKED_SOURCE_ID) ?: return
    if (picked == null) {
        source.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
    } else {
        source.setGeoJson(
            FeatureCollection.fromFeature(
                Feature.fromGeometry(Point.fromLngLat(picked.second, picked.first))
            )
        )
    }
}

private fun syncRouteGeometry(style: Style, route: NavigationRoute?) {
    val source = style.getSourceAs<GeoJsonSource>(ROUTE_SOURCE_ID) ?: return
    if (route == null || route.points.size < 2) {
        source.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
    } else {
        val lineString = LineString.fromLngLats(
            route.points.map { Point.fromLngLat(it.longitude, it.latitude) }
        )
        source.setGeoJson(FeatureCollection.fromFeature(Feature.fromGeometry(lineString)))
    }
}

private fun categoryColorHex(category: String): String = when {
    category.contains("Haunted", ignoreCase = true) || category.contains("folklore", ignoreCase = true) -> "#0A0A0A"
    category.contains("Colonial", ignoreCase = true) || category.contains("Historical", ignoreCase = true) || category.contains("monument", ignoreCase = true) -> "#2E2E2E"
    category.contains("forest", ignoreCase = true) || category.contains("Cave", ignoreCase = true) || category.contains("natural", ignoreCase = true) -> "#4A4A4A"
    else -> "#1C1C1C"
}

private fun osmRasterStyleJson(tilesUrl: String, attribution: String): String = """
    {
      "version": 8,
      "sources": {
        "osm-raster": {
          "type": "raster",
          "tiles": ["$tilesUrl"],
          "tileSize": 256,
          "attribution": "$attribution"
        }
      },
      "layers": [
        {
          "id": "osm-raster-layer",
          "type": "raster",
          "source": "osm-raster",
          "minzoom": 0,
          "maxzoom": 19
        }
      ]
    }
""".trimIndent()
