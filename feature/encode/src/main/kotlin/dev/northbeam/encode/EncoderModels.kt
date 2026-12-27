package dev.northbeam.encode

import android.media.MediaCodecInfo

data class EncoderConfig(
    val width: Int = 1280,
    val height: Int = 720,
    val fps: Int = 30,
    val videoBitrate: Int = 2_500_000,
    val audioBitrate: Int = 128_000,
    val sampleRate: Int = 48_000,
    val channelCount: Int = 2,
    val keyframeIntervalSec: Int = 2,
    val avcProfile: Int = MediaCodecInfo.CodecProfileLevel.AVCProfileMain,
    val avcLevel: Int = MediaCodecInfo.CodecProfileLevel.AVCLevel31,
)

/** One encoded AVC (AVCC) or AAC-LC (raw) access unit. */
data class EncodedPacket(
    val isVideo: Boolean,
    val data: ByteArray,
    val presentationTimeUs: Long,
    val flags: Int = 0,
    val isConfig: Boolean = false,
)

interface PacketSink {
    /** Codec-specific configuration (AVC SPS/PPS or AAC AudioSpecificConfig). */
    fun onConfig(isVideo: Boolean, data: ByteArray)

    /** Encoded media data. [data] is safe to retain until the call returns. */
    fun onPacket(packet: EncodedPacket)
}

data class EncoderStats(
    val videoFrames: Long = 0,
    val audioFrames: Long = 0,
    val droppedFrames: Long = 0,
    val lastVideoBitrateKbps: Int = 0,
)
