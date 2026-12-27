package dev.northbeam.studio

import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.northbeam.model.AppSettings
import dev.northbeam.model.Destination
import dev.northbeam.model.DestinationType
import dev.northbeam.model.Layer
import dev.northbeam.model.RtmpValidation
import dev.northbeam.model.Scene
import dev.northbeam.model.StreamSetup
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class StudioViewModel(application: android.app.Application) : AndroidViewModel(application) {
    private val store = (application as NorthbeamApplication).container.localStore
    private val secrets = (application as NorthbeamApplication).container.secrets

    val settings: StateFlow<AppSettings> = store.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val streamSetup: StateFlow<StreamSetup> = store.streamSetup.stateIn(viewModelScope, SharingStarted.Eagerly, StreamSetup())
    val destinations: StateFlow<List<Destination>> = store.destinations.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val scenes: StateFlow<List<Scene>> = store.scenes.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun updateSettings(transform: (AppSettings) -> AppSettings) = viewModelScope.launch {
        store.updateSettings(transform)
    }

    fun updateTitle(title: String) = viewModelScope.launch {
        store.updateStreamSetup { it.copy(title = title) }
        if (settings.value.autoSaveTitle) {
            store.updateSettings { it.copy(lastTitle = title) }
        }
    }

    fun updateDescription(description: String) = viewModelScope.launch {
        store.updateStreamSetup { it.copy(description = description) }
    }

    fun addDestination(label: String, rtmpUrl: String, streamKey: String, username: String? = null): Result<Unit> {
        RtmpValidation.validate(label, rtmpUrl, streamKey)?.let {
            return Result.failure(IllegalArgumentException(it))
        }
        val trimmedUrl = rtmpUrl.trim()
        val trimmedKey = streamKey.trim()
        val id = "dest-${UUID.randomUUID()}"
        val credentialId = "key-$id"
        val authId = username?.takeIf { it.isNotBlank() }?.let { "auth-$id" }
        secrets.put(credentialId, trimmedKey)
        if (authId != null) secrets.put(authId, username!!)
        viewModelScope.launch {
            store.updateDestinations { list ->
                list + Destination(
                    id = id,
                    label = label.trim(),
                    type = DestinationType.CUSTOM_RTMP,
                    rtmpUrl = trimmedUrl,
                    credentialId = credentialId,
                    username = username?.takeIf { it.isNotBlank() },
                    authCredentialId = authId,
                )
            }
            store.updateStreamSetup { it.copy(selectedDestinationIds = it.selectedDestinationIds + id) }
        }
        return Result.success(Unit)
    }

    fun toggleDestination(id: String) = viewModelScope.launch {
        store.updateDestinations { list -> list.map { if (it.id == id) it.copy(enabled = !it.enabled) else it } }
    }

    fun selectDestination(id: String) = viewModelScope.launch {
        store.updateStreamSetup { setup ->
            val selected = setup.selectedDestinationIds
            setup.copy(
                selectedDestinationIds = if (id in selected) selected - id else selected + id,
            )
        }
    }

    fun deleteDestination(id: String) = viewModelScope.launch {
        val dest = destinations.value.find { it.id == id }
        dest?.credentialId?.let { secrets.delete(it) }
        dest?.authCredentialId?.let { secrets.delete(it) }
        store.updateDestinations { list -> list.filterNot { it.id == id } }
        store.updateStreamSetup { it.copy(selectedDestinationIds = it.selectedDestinationIds - id) }
    }

    fun addScene(name: String) = viewModelScope.launch {
        val id = "scene-${UUID.randomUUID()}"
        store.updateScenes { list ->
            list + Scene(
                id = id,
                name = name.ifBlank { "Scene ${list.size + 1}" },
                order = list.size,
                layers = listOf(Layer.Color(id = "bg-$id", name = "Background")),
            )
        }
    }

    fun renameScene(id: String, name: String) = viewModelScope.launch {
        store.updateScenes { list -> list.map { if (it.id == id) it.copy(name = name) else it } }
    }

    fun deleteScene(id: String) = viewModelScope.launch {
        store.updateScenes { list -> if (list.size <= 1) list else list.filterNot { it.id == id } }
    }

    fun addTextLayer(sceneId: String, text: String) = viewModelScope.launch {
        val id = "text-${UUID.randomUUID()}"
        store.updateScenes { list ->
            list.map { scene ->
                if (scene.id != sceneId) scene
                else scene.copy(layers = scene.layers + Layer.Text(id = id, name = "Text ${scene.layers.size + 1}", content = text))
            }
        }
    }

    fun deleteLayer(sceneId: String, layerId: String) = viewModelScope.launch {
        store.updateScenes { list ->
            list.map { scene ->
                if (scene.id != sceneId || scene.layers.size <= 1) scene
                else scene.copy(layers = scene.layers.filterNot { it.id == layerId })
            }
        }
    }
}
