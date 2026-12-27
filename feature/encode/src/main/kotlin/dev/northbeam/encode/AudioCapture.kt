package dev.northbeam.encode

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.nio.ByteBuffer

/** Microphone PCM capture feeding the AAC encoder. */
class AudioCapture(
    private val sampleRate: Int = 48_000,
    private val channelCount: Int = 2,
) {
    private var record: AudioRecord? = null
    private val channelMask = if (channelCount >= 2) AudioFormat.CHANNEL_IN_STEREO else AudioFormat.CHANNEL_IN_MONO

    val minBufferSize: Int = AudioRecord.getMinBufferSize(sampleRate, channelMask, AudioFormat.ENCODING_PCM_16BIT)
        .coerceAtLeast(sampleRate / 10 * channelCount * 2)

    fun start(): Boolean {
        if (record != null) return true
        val r = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                channelMask,
                AudioFormat.ENCODING_PCM_16BIT,
                minBufferSize * 2,
            )
        } catch (e: SecurityException) {
            return false
        } catch (e: Exception) {
            return false
        }
        return try {
            r.startRecording()
            record = r
            true
        } catch (e: IllegalStateException) {
            r.release()
            false
        }
    }

    /** Reads interleaved 16-bit PCM into [buffer]; returns byte count, or 0 if none available. */
    fun read(buffer: ByteBuffer): Int {
        val r = record ?: return 0
        return runCatching { r.read(buffer, buffer.remaining()) }.getOrDefault(0)
    }

    fun stop() {
        runCatching { record?.stop() }
        runCatching { record?.release() }
        record = null
    }
}
