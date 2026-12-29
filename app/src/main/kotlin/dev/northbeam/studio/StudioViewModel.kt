package dev.northbeam.studio

import android.content.ContentValues
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.northbeam.camera2.CameraState
import dev.northbeam.camera2.FlashMode
import dev.northbeam.datastore.LocalStore
import dev.northbeam.model.AppSettings
import dev.northbeam.model.Destination
import dev.northbeam.model.DestinationType
import dev.northbeam.model.Layer
import dev.northbeam.model.RtmpValidation
import dev.northbeam.model.Scene
import dev.northbeam.model.StreamSetup
import dev.northbeam.model.StreamStats
import dev.northbeam.model.Transform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class StudioViewModel(application: android.app.Application) : AndroidViewModel(application) {
    private val container = (application as NorthbeamApplication).container
    private val store = container.localStore
    private val secrets = container.secrets
    val engine = container.engine

    val settings: StateFlow<AppSettings> = store.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val streamSetup: StateFlow<StreamSetup> = store.streamSetup.stateIn(viewModelScope, SharingStarted.Eagerly, StreamSetup())
    val destinations: StateFlow<List<Destination>> = store.destinations.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val scenes: StateFlow<List<Scene>> = store.scenes.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val stats: StateFlow<StreamStats> = engine.stats
    val cameraState: StateFlow<CameraState> = engine.cameraState
    val maxZoom: StateFlow<Float> = engine.maxZoom
    val activeSceneId = MutableStateFlow(LocalStore.DEFAULT_SCENE.id)
    val activeScene: StateFlow<Scene> = combine(scenes, activeSceneId) { list, id ->
        list.firstOrNull { it.id == id } ?: LocalStore.DEFAULT_SCENE
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LocalStore.DEFAULT_SCENE)
    val mirror = MutableStateFlow(false)
    val flashMode = MutableStateFlow(FlashMode.OFF)
    val torch = MutableStateFlow(false)
    val micMuted = MutableStateFlow(false)
    val cameraEnabled = MutableStateFlow(true)
    val localRecording = MutableStateFlow(false)
    val localMedia = MutableStateFlow<List<File>>(emptyList())

    init {
        viewModelScope.launch {
            settings.collect {
                engine.setQuality(it.defaultQuality)
                engine.setPreviewFit(it.previewFit)
            }
        }
        viewModelScope.launch {
            scenes.collect { list ->
                engine.setScene(list.firstOrNull { it.id == activeSceneId.value } ?: LocalStore.DEFAULT_SCENE)
            }
        }
        refreshLocalMedia()
    }

    fun selectScene(id: String) {
        activeSceneId.value = id
        engine.setScene(scenes.value.firstOrNull { it.id == id } ?: LocalStore.DEFAULT_SCENE)
    }

    fun startBroadcast(record: Boolean): Result<Unit> {
        localRecording.value = record
        val setup = streamSetup.value
        val selectedIds = setup.selectedDestinationIds
        val selected = destinations.value.filter { it.enabled && it.id in selectedIds }
        val recordFile = if (record) newRecordingFile("northbeam-live") else null
        val result = engine.startBroadcast(selected, setup.quality, setup.audio, recordFile)
        if (result.isSuccess && record) refreshLocalMedia()
        return result
    }

    /** VIDEO mode: local-only MP4 recording through the same hardware encode pass. */
    fun startLocalRecording(): Result<Unit> {
        localRecording.value = true
        val setup = streamSetup.value
        val result = engine.startBroadcast(emptyList(), setup.quality, setup.audio, newRecordingFile("northbeam-video"))
        if (result.isSuccess) refreshLocalMedia()
        return result
    }

    fun stopBroadcast() {
        engine.stopBroadcast()
        refreshLocalMedia()
    }

    fun switchCamera() = engine.switchCamera(streamSetup.value.quality)

    fun setZoom(factor: Float) = engine.setZoom(factor)

    fun tapFocus(x: Float, y: Float) = engine.tapToFocus(x, y)

    fun setFlashMode(mode: FlashMode) {
        flashMode.value = mode
        engine.setFlashMode(mode)
    }

    fun setTorch(enabled: Boolean) {
        torch.value = enabled
        engine.setTorch(enabled)
    }

    fun setMirror(enabled: Boolean) {
        mirror.value = enabled
        engine.setMirror(enabled)
    }

    fun setMicMuted(enabled: Boolean) {
        micMuted.value = enabled
        engine.setMicMuted(enabled)
        updateStreamSetup { it.copy(audio = it.audio.copy(micMuted = enabled)) }
    }

    fun setCameraEnabled(enabled: Boolean) {
        cameraEnabled.value = enabled
        engine.setCameraEnabled(enabled)
    }

    /** PHOTO mode: capture the composited preview (including overlays) to device Pictures. */
    fun capturePhoto(bitmap: Bitmap): Result<File> = runCatching {
        val dir = File(getApplication<android.app.Application>().getExternalFilesDir(Environment.DIRECTORY_PICTURES), "northbeam")
        dir.mkdirs()
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val file = File(dir, "northbeam-photo-$stamp.jpg")
        FileOutputStream(file).use { out ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)) { "JPEG encode failed" }
        }
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Northbeam")
        }
        runCatching {
            getApplication<android.app.Application>().contentResolver.insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values,
            )
        }
        refreshLocalMedia()
        file
    }

    fun refreshLocalMedia() = viewModelScope.launch(Dispatchers.IO) {
        val movies = File(getApplication<android.app.Application>().getExternalFilesDir(Environment.DIRECTORY_MOVIES), "northbeam")
        val pictures = File(getApplication<android.app.Application>().getExternalFilesDir(Environment.DIRECTORY_PICTURES), "northbeam")
        val files = (movies.listFiles()?.asList().orEmpty() + pictures.listFiles()?.asList().orEmpty())
            .filter { it.isFile && (it.extension.equals("mp4", true) || it.extension.equals("jpg", true)) }
            .sortedByDescending { it.lastModified() }
        withContext(Dispatchers.Main) { localMedia.value = files }
    }

    private fun newRecordingFile(prefix: String): File {
        val dir = File(getApplication<android.app.Application>().getExternalFilesDir(Environment.DIRECTORY_MOVIES), "northbeam")
        dir.mkdirs()
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        return File(dir, "$prefix-$stamp.mp4")
    }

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

    fun updateStreamSetup(transform: (StreamSetup) -> StreamSetup) = viewModelScope.launch {
        store.updateStreamSetup(transform)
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
        if (activeSceneId.value == id) {
            scenes.value.firstOrNull()?.let { selectScene(it.id) }
        }
    }

    fun addTextLayer(sceneId: String, text: String, template: String = "TITLE") = viewModelScope.launch {
        val id = "text-${UUID.randomUUID()}"
        store.updateScenes { list ->
            list.map { scene ->
                if (scene.id != sceneId) scene
                else scene.copy(layers = scene.layers + Layer.Text(
                    id = id,
                    name = "Text ${scene.layers.size + 1}",
                    content = text,
                    template = template,
                    transform = Transform(x = 0.5f, y = 0.22f),
                ))
            }
        }
    }

    fun addImageLayer(sceneId: String, uri: Uri, displayName: String) = viewModelScope.launch {
        val id = "image-${UUID.randomUUID()}"
        store.updateScenes { list ->
            list.map { scene ->
                if (scene.id != sceneId) scene
                else scene.copy(layers = scene.layers + Layer.Image(
                    id = id,
                    name = displayName.ifBlank { "Image ${scene.layers.size + 1}" },
                    uri = uri.toString(),
                    transform = Transform(x = 0.5f, y = 0.5f, scale = 0.5f),
                ))
            }
        }
    }

    fun updateLayer(sceneId: String, layerId: String, transform: (Layer) -> Layer) = viewModelScope.launch {
        store.updateScenes { list ->
            list.map { scene ->
                if (scene.id != sceneId) scene
                else scene.copy(layers = scene.layers.map { if (it.id == layerId) transform(it) else it })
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
