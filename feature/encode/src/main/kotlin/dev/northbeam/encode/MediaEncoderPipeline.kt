package dev.northbeam.encode

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Bundle
import android.view.Surface
import java.nio.ByteBuffer
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Hardware AVC + AAC-LC encoding from a single Surface input and microphone PCM.
 * Encoded packets are fanned out to registered [PacketSink]s (RTMP/RTMPS publishers)
 * and an optional [Mp4Recorder], so preview, stream and local recording share one encode pass.
 */
class MediaEncoderPipeline(
    private val config: EncoderConfig,
    private val audioCapture: AudioCapture = AudioCapture(config.sampleRate, config.channelCount),
) {
    private var videoCodec: MediaCodec? = null
    private var audioCodec: MediaCodec? = null
    private var recorder: Mp4Recorder? = null
    private val sinks = CopyOnWriteArrayList<PacketSink>()
    private val running = AtomicBoolean(false)
    private val stopping = AtomicBoolean(false)
    private var worker: Thread? = null
    private var startUs = 0L

    @Volatile
    var videoSurface: Surface? = null
        private set

    var micMuted: Boolean
        get() = audioCapture.muted
        set(value) { audioCapture.muted = value }

    @Volatile
    var error: String? = null
        private set

    @Volatile
    var videoFrames: Long = 0
        private set

    @Volatile
    var audioFrames: Long = 0
        private set

    @Volatile
    var videoBytes: Long = 0
        private set

    @Volatile
    var audioBytes: Long = 0
        private set

    fun nowUs(): Long = System.nanoTime() / 1000L - startUs

    fun addSink(sink: PacketSink) {
        if (sink !in sinks) sinks.add(sink)
    }

    fun removeSink(sink: PacketSink) {
        sinks.remove(sink)
    }

    fun setRecorder(recorder: Mp4Recorder?) {
        this.recorder = recorder
    }

    fun start(recorder: Mp4Recorder? = null): Result<Surface> {
        if (running.get()) return Result.success(requireNotNull(videoSurface))
        return runCatching {
            startUs = System.nanoTime() / 1000L
            stopping.set(false)
            error = null
            this.recorder = recorder

            val vFormat = buildVideoFormat(config)
            val vCodec = createCodec(vFormat)
            vCodec.configure(vFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val surface = vCodec.createInputSurface()
            vCodec.start()
            vCodec.setParameters(Bundle().apply { putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0) })
            videoCodec = vCodec
            videoSurface = surface

            val aFormat = buildAudioFormat(config)
            val aCodec = createCodec(aFormat)
            aCodec.configure(aFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            aCodec.start()
            audioCodec = aCodec
            check(audioCapture.start()) { "Microphone unavailable or RECORD_AUDIO permission denied" }

            videoFrames = 0
            audioFrames = 0
            videoBytes = 0
            audioBytes = 0
            running.set(true)
            val t = Thread({ drainLoop(vCodec, aCodec) }, "northbeam-encoder")
            t.priority = Thread.MAX_PRIORITY - 1
            worker = t
            t.start()
            surface
        }.onFailure {
            error = it.message ?: "Encoder start failed"
            releaseCodecs()
            running.set(false)
        }
    }

    fun setVideoBitrate(bitrate: Int) {
        val codec = videoCodec ?: return
        runCatching {
            codec.setParameters(Bundle().apply { putInt(MediaCodec.PARAMETER_KEY_VIDEO_BITRATE, bitrate) })
        }
    }

    fun requestKeyframe() {
        val codec = videoCodec ?: return
        runCatching {
            codec.setParameters(Bundle().apply { putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0) })
        }
    }

    fun stop() {
        if (!running.get()) return
        stopping.set(true)
        worker?.join(3000)
        running.set(false)
        releaseCodecs()
        audioCapture.stop()
        recorder?.stop()
        recorder = null
        videoSurface?.release()
        videoSurface = null
    }

    private fun releaseCodecs() {
        runCatching { videoCodec?.stop() }
        runCatching { videoCodec?.release() }
        runCatching { audioCodec?.stop() }
        runCatching { audioCodec?.release() }
        videoCodec = null
        audioCodec = null
    }

    private fun drainLoop(vCodec: MediaCodec, aCodec: MediaCodec) {
        val vInfo = MediaCodec.BufferInfo()
        val aInfo = MediaCodec.BufferInfo()
        // 10 ms PCM chunks keep the audio read from blocking the 30 fps video drain.
        val pcm = ByteBuffer.allocateDirect(config.sampleRate / 100 * config.channelCount * 2)
        var audioEos = false

        while (running.get() && !stopping.get()) {
            drainCodec(vCodec, vInfo, true)
            if (!audioEos) {
                pcm.clear()
                val bytes = audioCapture.read(pcm)
                if (bytes > 0) {
                    pcm.flip()
                    val pts = System.nanoTime() / 1000L - startUs
                    val idx = runCatching { aCodec.dequeueInputBuffer(0) }.getOrDefault(-1)
                    if (idx >= 0) {
                        val input = aCodec.getInputBuffer(idx) ?: ByteBuffer.allocate(0)
                        input.clear()
                        input.put(pcm)
                        runCatching { aCodec.queueInputBuffer(idx, 0, bytes, pts, 0) }
                    }
                }
            }
            drainCodec(aCodec, aInfo, false)
        }
        if (!audioEos) {
            runCatching {
                val idx = aCodec.dequeueInputBuffer(10_000)
                if (idx >= 0) aCodec.queueInputBuffer(idx, 0, 0, System.nanoTime() / 1000L - startUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            }
        }
        runCatching { vCodec.signalEndOfInputStream() }
        // Final drain of queued frames.
        repeat(60) {
            val vDone = drainCodec(vCodec, vInfo, true)
            val aDone = drainCodec(aCodec, aInfo, false)
            if (vDone && aDone) return
        }
    }

    /** Returns true if the codec signaled EOS. */
    private fun drainCodec(codec: MediaCodec, info: MediaCodec.BufferInfo, isVideo: Boolean): Boolean {
        val index = runCatching { codec.dequeueOutputBuffer(info, 1_000) }.getOrDefault(MediaCodec.INFO_TRY_AGAIN_LATER)
        when (index) {
            MediaCodec.INFO_TRY_AGAIN_LATER -> return false
            MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                val format = codec.outputFormat
                if (isVideo) recorder?.addVideoFormat(format) else recorder?.addAudioFormat(format)
                val configBytes = readCsd(format, isVideo)
                if (configBytes != null) {
                    sinks.forEach { runCatching { it.onConfig(isVideo, configBytes) } }
                }
                return false
            }
            MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED -> return false
        }
        if (index < 0) return false
        val buffer = codec.getOutputBuffer(index) ?: return false
        val isConfig = (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
        val isEos = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
        if (info.size > 0) {
            val data = ByteArray(info.size)
            buffer.position(info.offset)
            buffer.get(data)
            val packet = EncodedPacket(isVideo, data, info.presentationTimeUs, info.flags, isConfig)
            recorder?.write(packet)
            if (isVideo) videoBytes += info.size else audioBytes += info.size
            if (!isConfig) {
                if (isVideo) videoFrames++ else audioFrames++
                sinks.forEach { runCatching { it.onPacket(packet) } }
            }
        }
        runCatching { codec.releaseOutputBuffer(index, false) }
        return isEos
    }

    private fun readCsd(format: MediaFormat, isVideo: Boolean): ByteArray? {
        val parts = mutableListOf<ByteArray>()
        format.getByteBuffer("csd-0")?.let { parts.add(it.duplicate().toByteArray()) }
        if (isVideo) format.getByteBuffer("csd-1")?.let { parts.add(it.duplicate().toByteArray()) }
        if (parts.isEmpty()) return null
        val total = parts.sumOf { it.size }
        return ByteArray(total).also { out ->
            var offset = 0
            parts.forEach { part ->
                System.arraycopy(part, 0, out, offset, part.size)
                offset += part.size
            }
        }
    }

    private fun ByteBuffer.toByteArray(): ByteArray = ByteArray(remaining()).also { get(it) }

    private fun createCodec(format: MediaFormat): MediaCodec {
        val type = format.getString(MediaFormat.KEY_MIME)!!
        val count = MediaCodecList.getCodecCount()
        for (i in 0 until count) {
            val info = MediaCodecList.getCodecInfoAt(i)
            if (!info.isEncoder || !info.supportedTypes.contains(type)) continue
            if (type == MediaFormat.MIMETYPE_VIDEO_AVC && !info.isHardwareAccelerated) continue
            val capabilities = info.getCapabilitiesForType(type)
            val name = info.name
            if (capabilities.colorFormats.contains(MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface) ||
                type == MediaFormat.MIMETYPE_AUDIO_AAC
            ) {
                return MediaCodec.createByCodecName(name)
            }
        }
        return MediaCodec.createEncoderByType(type)
    }

    companion object {
        fun isHardwareEncoderAvailable(mime: String): Boolean {
            val count = MediaCodecList.getCodecCount()
            for (i in 0 until count) {
                val info = MediaCodecList.getCodecInfoAt(i)
                if (info.isEncoder && info.isHardwareAccelerated && info.supportedTypes.contains(mime)) {
                    return true
                }
            }
            return false
        }

        fun buildVideoFormat(cfg: EncoderConfig): MediaFormat {
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, cfg.width, cfg.height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, cfg.videoBitrate)
                setInteger(MediaFormat.KEY_FRAME_RATE, cfg.fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, cfg.keyframeIntervalSec)
            }
            runCatching {
                format.setInteger(MediaFormat.KEY_PROFILE, cfg.avcProfile)
                format.setInteger(MediaFormat.KEY_LEVEL, cfg.avcLevel)
            }
            return format
        }

        fun buildAudioFormat(cfg: EncoderConfig): MediaFormat =
            MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, cfg.sampleRate, cfg.channelCount).apply {
                setInteger(MediaFormat.KEY_BIT_RATE, cfg.audioBitrate)
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            }
    }
}
