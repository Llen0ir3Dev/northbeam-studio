package dev.northbeam.model

import kotlinx.serialization.Serializable

@Serializable
enum class DestinationType { YOUTUBE, CUSTOM_RTMP }

@Serializable
data class Destination(
    val id: String,
    val label: String,
    val type: DestinationType,
    val rtmpUrl: String = "",
    /** Reference into encrypted credential store; raw stream keys never live in Room/DataStore. */
    val credentialId: String? = null,
    val username: String? = null,
    val authCredentialId: String? = null,
    val enabled: Boolean = true,
    val channelId: String? = null,
)

@Serializable
data class QualityProfile(
    val width: Int = 1280,
    val height: Int = 720,
    val fps: Int = 30,
    val videoBitrateKbps: Int = 3000,
    val keyframeIntervalSec: Int = 2,
    val avcProfile: String = "Main",
    val adaptiveBitrate: Boolean = false,
    val hardwareEncoderPreferred: Boolean = true,
) {
    val label: String get() = "${height}p${fps}"
}

@Serializable
data class AudioConfig(
    val sampleRate: Int = 48000,
    val bitrateKbps: Int = 128,
    val channels: Int = 2,
    val micGain: Float = 1f,
    val appAudioGain: Float = 1f,
    val mediaGain: Float = 1f,
    val micMuted: Boolean = false,
    val monitorEnabled: Boolean = false,
    val noiseGateEnabled: Boolean = false,
)

@Serializable
data class RecordingConfig(
    val recordWhileLive: Boolean = false,
    val fixedQuality: Boolean = true,
    val autoSaveAfterStream: Boolean = true,
)

@Serializable
data class StreamSetup(
    val title: String = "",
    val description: String = "",
    val privacy: String = "PUBLIC",
    val madeForKids: Boolean = false,
    val selectedDestinationIds: Set<String> = emptySet(),
    val quality: QualityProfile = QualityProfile(),
    val audio: AudioConfig = AudioConfig(),
    val recording: RecordingConfig = RecordingConfig(),
)

@Serializable
data class Transform(
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val alpha: Float = 1f,
    val visible: Boolean = true,
    val locked: Boolean = false,
)

@Serializable
enum class LayerAnimation { NONE, FADE_IN, SLIDE_IN, TICKER, AUTO_HIDE }

@Serializable
sealed interface Layer {
    val id: String
    val name: String
    val transform: Transform
    val animation: LayerAnimation

    @Serializable
    data class Camera(
        override val id: String,
        override val name: String = "Camera",
        override val transform: Transform = Transform(),
        override val animation: LayerAnimation = LayerAnimation.NONE,
        val cameraId: String? = null,
        val mirror: Boolean = false,
    ) : Layer

    @Serializable
    data class Screen(
        override val id: String,
        override val name: String = "Screen",
        override val transform: Transform = Transform(),
        override val animation: LayerAnimation = LayerAnimation.NONE,
    ) : Layer

    @Serializable
    data class Image(
        override val id: String,
        override val name: String,
        override val transform: Transform = Transform(),
        override val animation: LayerAnimation = LayerAnimation.NONE,
        val uri: String,
    ) : Layer

    @Serializable
    data class Text(
        override val id: String,
        override val name: String,
        override val transform: Transform = Transform(),
        override val animation: LayerAnimation = LayerAnimation.NONE,
        val content: String = "Text Here",
        val fontFamily: String = "Sans",
        val fontSizeSp: Float = 32f,
        val colorArgb: Int = -1,
        val outlineWidth: Float = 0f,
        val template: String = "TITLE",
    ) : Layer

    @Serializable
    data class Color(
        override val id: String,
        override val name: String = "Background",
        override val transform: Transform = Transform(),
        override val animation: LayerAnimation = LayerAnimation.NONE,
        val colorArgb: Int = -16777216,
    ) : Layer
}

@Serializable
data class Scene(
    val id: String,
    val name: String,
    val order: Int = 0,
    val layers: List<Layer> = emptyList(),
    val qualityOverride: QualityProfile? = null,
)

@Serializable
enum class PreviewFit { FIT, FILL }

@Serializable
data class AppSettings(
    val darkTheme: Boolean = true,
    val previewFit: PreviewFit = PreviewFit.FILL,
    val autoRotate: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val showHealthHud: Boolean = true,
    val thermalAutoDegrade: Boolean = true,
    val allowExperimental60Fps: Boolean = false,
    val autoSaveTitle: Boolean = true,
    val lastTitle: String = "",
    val defaultQuality: QualityProfile = QualityProfile(),
    val defaultAudio: AudioConfig = AudioConfig(),
    val defaultRecording: RecordingConfig = RecordingConfig(),
)

enum class StreamState { IDLE, PREVIEW, REHEARSAL, CONNECTING, LIVE, RECONNECTING, ERROR }

data class StreamStats(
    val state: StreamState = StreamState.IDLE,
    val fps: Float = 0f,
    val videoBitrateKbps: Int = 0,
    val audioBitrateKbps: Int = 0,
    val droppedFrames: Int = 0,
    val reconnects: Int = 0,
    val elapsedMs: Long = 0L,
    val thermalStatus: Int = 0,
    val activeDestinations: Int = 0,
    val lastError: String? = null,
)

sealed class StudioError(val message: String) {
    class Permission(message: String) : StudioError(message)
    class Hardware(message: String) : StudioError(message)
    class Network(message: String) : StudioError(message)
    class Configuration(message: String) : StudioError(message)
}
