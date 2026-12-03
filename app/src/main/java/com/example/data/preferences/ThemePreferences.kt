package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "pahad_settings")

enum class ThemePreference(val label: String) {
    LIGHT("Broadsheet Light (Default)"),
    DARK("Evening Monochrome (Dark)"),
    SYSTEM("Follow Device Setting")
}

enum class MapStyleOption(val label: String, val attribution: String) {
    LIBERTY_VECTOR("OpenFreeMap Liberty", "© OpenFreeMap · © OpenStreetMap contributors"),
    OSM_STANDARD("OpenStreetMap Standard", "© OpenStreetMap contributors (ODbL)"),
    HIMALAYAN_TOPO("OpenTopoMap Contours", "© OpenTopoMap (CC-BY-SA) · © OpenStreetMap")
}

class ThemePreferences(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val mapStyleKey = stringPreferencesKey("map_style")

    val themeMode: Flow<ThemePreference> = context.dataStore.data.map { prefs ->
        val raw = prefs[themeKey]
        ThemePreference.entries.firstOrNull { it.name == raw } ?: ThemePreference.LIGHT
    }

    val mapStyle: Flow<MapStyleOption> = context.dataStore.data.map { prefs ->
        val raw = prefs[mapStyleKey]
        MapStyleOption.entries.firstOrNull { it.name == raw } ?: MapStyleOption.LIBERTY_VECTOR
    }

    suspend fun setThemeMode(mode: ThemePreference) {
        context.dataStore.edit { it[themeKey] = mode.name }
    }

    suspend fun setMapStyle(style: MapStyleOption) {
        context.dataStore.edit { it[mapStyleKey] = style.name }
    }
}
