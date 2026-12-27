package dev.northbeam.encode

import android.media.MediaCodec
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteBuffer

/** Writes the same encoded AVC/AAC packets as the live publishers into a local MP4. */
class Mp4Recorder(outputFile: File) {
    private val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    private var videoTrack = -1
    private var audioTrack = -1
    private var started = false
    private var released = false
    private val lock = Any()
    private val bufferInfo = MediaCodec.BufferInfo()

    val file: File = outputFile

    fun addVideoFormat(format: MediaFormat) {
        synchronized(lock) {
            if (released || videoTrack >= 0) return
            videoTrack = muxer.addTrack(format)
            maybeStart()
        }
    }

    fun addAudioFormat(format: MediaFormat) {
        synchronized(lock) {
            if (released || audioTrack >= 0) return
            audioTrack = muxer.addTrack(format)
            maybeStart()
        }
    }

    private fun maybeStart() {
        if (!started && videoTrack >= 0 && audioTrack >= 0) {
            muxer.start()
            started = true
        }
    }

    fun write(packet: EncodedPacket) {
        synchronized(lock) {
            if (!started || released || packet.isConfig) return
            val track = if (packet.isVideo) videoTrack else audioTrack
            if (track < 0) return
            bufferInfo.set(0, packet.data.size, packet.presentationTimeUs, packet.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME)
            val buf = ByteBuffer.wrap(packet.data)
            runCatching { muxer.writeSampleData(track, buf, bufferInfo) }
        }
    }

    fun stop() {
        synchronized(lock) {
            if (released) return
            released = true
            if (started) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }
}
