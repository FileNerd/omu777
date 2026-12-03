package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class RoutePoint(val latitude: Double, val longitude: Double)

data class RouteManeuverStep(
    val instruction: String,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val roadName: String
)

data class NavigationRoute(
    val points: List<RoutePoint>,
    val totalDistanceMeters: Double,
    val totalDurationSeconds: Double,
    val steps: List<RouteManeuverStep>,
    val mode: TravelMode
)

enum class TravelMode(val osrmProfile: String, val label: String) {
    DRIVING("driving", "Drive"),
    WALKING("foot", "Trek / Walk")
}

data class GeocodedPlace(
    val displayName: String,
    val latitude: Double,
    val longitude: Double,
    val state: String,
    val district: String,
    val villageOrTown: String
)

class RoutingService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun fetchRoute(
        startLat: Double,
        startLon: Double,
        endLat: Double,
        endLon: Double,
        mode: TravelMode
    ): Result<NavigationRoute> = withContext(Dispatchers.IO) {
        try {
            val url = "https://router.project-osrm.org/route/v1/${mode.osrmProfile}/" +
                "$startLon,$startLat;$endLon,$endLat?overview=full&geometries=geojson&steps=true"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "TalesOfPahad-Android/1.0")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Routing service returned ${response.code}"))
                }
                val body = response.body?.string().orEmpty()
                val json = JSONObject(body)
                if (json.optString("code") != "Ok") {
                    return@withContext Result.failure(IllegalStateException(json.optString("message", "No route found")))
                }
                val routes = json.getJSONArray("routes")
                if (routes.length() == 0) {
                    return@withContext Result.failure(IllegalStateException("No drivable/walkable OSM route found"))
                }
                val routeObj = routes.getJSONObject(0)
                val geometry = routeObj.getJSONObject("geometry")
                val coords = geometry.getJSONArray("coordinates")
                val points = buildList {
                    for (i in 0 until coords.length()) {
                        val pt = coords.getJSONArray(i)
                        add(RoutePoint(latitude = pt.getDouble(1), longitude = pt.getDouble(0)))
                    }
                }
                val legs = routeObj.optJSONArray("legs")
                val stepsList = mutableListOf<RouteManeuverStep>()
                if (legs != null && legs.length() > 0) {
                    val stepsArr = legs.getJSONObject(0).optJSONArray("steps")
                    if (stepsArr != null) {
                        for (i in 0 until stepsArr.length()) {
                            val step = stepsArr.getJSONObject(i)
                            val maneuver = step.optJSONObject("maneuver")
                            val type = maneuver?.optString("type").orEmpty()
                            val modifier = maneuver?.optString("modifier").orEmpty()
                            val road = step.optString("name", "").ifBlank { "Mountain road / trail" }
                            val instruction = formatManeuver(type, modifier, road)
                            stepsList.add(
                                RouteManeuverStep(
                                    instruction = instruction,
                                    distanceMeters = step.optDouble("distance", 0.0),
                                    durationSeconds = step.optDouble("duration", 0.0),
                                    roadName = road
                                )
                            )
                        }
                    }
                }
                Result.success(
                    NavigationRoute(
                        points = points,
                        totalDistanceMeters = routeObj.optDouble("distance", 0.0),
                        totalDurationSeconds = routeObj.optDouble("duration", 0.0),
                        steps = stepsList,
                        mode = mode
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun reverseGeocode(lat: Double, lon: Double): Result<GeocodedPlace> = withContext(Dispatchers.IO) {
        try {
            val url = "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=$lat&lon=$lon&addressdetails=1"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "TalesOfPahad-Android/1.0 (Himalayan Archive)")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Nominatim HTTP ${response.code}"))
                }
                val json = JSONObject(response.body?.string().orEmpty())
                val addr = json.optJSONObject("address")
                val state = addr?.optString("state").orEmpty()
                val district = addr?.optString("state_district")
                    ?.ifBlank { addr.optString("county") }
                    .orEmpty()
                val village = addr?.optString("village")
                    ?.ifBlank { addr.optString("town") }
                    ?.ifBlank { addr.optString("city") }
                    ?.ifBlank { addr.optString("hamlet") }
                    .orEmpty()
                Result.success(
                    GeocodedPlace(
                        displayName = json.optString("display_name", ""),
                        latitude = lat,
                        longitude = lon,
                        state = state,
                        district = district,
                        villageOrTown = village
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun searchOsmPlaces(query: String): Result<List<GeocodedPlace>> = withContext(Dispatchers.IO) {
        try {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val url = "https://nominatim.openstreetmap.org/search?format=jsonv2&q=$encoded&countrycodes=in&addressdetails=1&limit=6"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "TalesOfPahad-Android/1.0 (Himalayan Archive)")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Nominatim HTTP ${response.code}"))
                }
                val arr = JSONArray(response.body?.string().orEmpty())
                val results = buildList {
                    for (i in 0 until arr.length()) {
                        val item = arr.getJSONObject(i)
                        val addr = item.optJSONObject("address")
                        add(
                            GeocodedPlace(
                                displayName = item.optString("display_name", ""),
                                latitude = item.optDouble("lat", 0.0),
                                longitude = item.optDouble("lon", 0.0),
                                state = addr?.optString("state").orEmpty(),
                                district = addr?.optString("state_district")
                                    ?.ifBlank { addr.optString("county") }
                                    .orEmpty(),
                                villageOrTown = addr?.optString("village")
                                    ?.ifBlank { addr.optString("town") }
                                    ?.ifBlank { addr.optString("city") }
                                    .orEmpty()
                            )
                        )
                    }
                }
                Result.success(results)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun formatManeuver(type: String, modifier: String, road: String): String {
        return when (type) {
            "depart" -> "Start toward $road"
            "arrive" -> "Arrive near destination ($road)"
            "turn" -> "Turn ${modifier.replace('_', ' ')} onto $road"
            "fork" -> "Keep ${modifier.replace('_', ' ')} at fork onto $road"
            "roundabout" -> "Enter roundabout toward $road"
            "continue", "new name" -> "Continue on $road"
            else -> "${type.replaceFirstChar { it.uppercase() }} ${modifier.replace('_', ' ')} on $road".trim()
        }
    }
}
