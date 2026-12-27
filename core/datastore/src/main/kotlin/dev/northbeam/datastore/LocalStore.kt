package dev.northbeam.datastore

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.northbeam.model.AppSettings
import dev.northbeam.model.Destination
import dev.northbeam.model.Scene
import dev.northbeam.model.StreamSetup
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore(name = "northbeam_prefs")

private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

private object Keys {
    val SETTINGS = stringPreferencesKey("settings_json")
    val STREAM_SETUP = stringPreferencesKey("stream_setup_json")
    val DESTINATIONS = stringPreferencesKey("destinations_json")
    val SCENES = stringPreferencesKey("scenes_json")
}

/** Persistent local configuration; no cloud sync, no account required. */
class LocalStore(private val context: Context) {
    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        prefs[Keys.SETTINGS]?.let { runCatching { json.decodeFromString<AppSettings>(it) }.getOrNull() }
            ?: AppSettings()
    }

    val streamSetup: Flow<StreamSetup> = context.dataStore.data.map { prefs ->
        prefs[Keys.STREAM_SETUP]?.let { runCatching { json.decodeFromString<StreamSetup>(it) }.getOrNull() }
            ?: StreamSetup()
    }

    val destinations: Flow<List<Destination>> = context.dataStore.data.map { prefs ->
        prefs[Keys.DESTINATIONS]?.let { runCatching { json.decodeFromString<List<Destination>>(it) }.getOrNull() }
            ?: emptyList()
    }

    val scenes: Flow<List<Scene>> = context.dataStore.data.map { prefs ->
        prefs[Keys.SCENES]?.let { runCatching { json.decodeFromString<List<Scene>>(it) }.getOrNull() }
            ?: listOf(DEFAULT_SCENE)
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.SETTINGS]?.let { runCatching { json.decodeFromString<AppSettings>(it) }.getOrNull() }
                ?: AppSettings()
            prefs[Keys.SETTINGS] = json.encodeToString(transform(current))
        }
    }

    suspend fun updateStreamSetup(transform: (StreamSetup) -> StreamSetup) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.STREAM_SETUP]?.let { runCatching { json.decodeFromString<StreamSetup>(it) }.getOrNull() }
                ?: StreamSetup()
            prefs[Keys.STREAM_SETUP] = json.encodeToString(transform(current))
        }
    }

    suspend fun updateDestinations(transform: (List<Destination>) -> List<Destination>) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.DESTINATIONS]?.let { runCatching { json.decodeFromString<List<Destination>>(it) }.getOrNull() }
                ?: emptyList()
            prefs[Keys.DESTINATIONS] = json.encodeToString(transform(current))
        }
    }

    suspend fun updateScenes(transform: (List<Scene>) -> List<Scene>) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.SCENES]?.let { runCatching { json.decodeFromString<List<Scene>>(it) }.getOrNull() }
                ?: listOf(DEFAULT_SCENE)
            prefs[Keys.SCENES] = json.encodeToString(transform(current))
        }
    }

    companion object {
        val DEFAULT_SCENE = Scene(
            id = "scene-default",
            name = "Main Scene",
            order = 0,
            layers = listOf(dev.northbeam.model.Layer.Color(id = "bg-default", name = "Background")),
        )
    }
}
