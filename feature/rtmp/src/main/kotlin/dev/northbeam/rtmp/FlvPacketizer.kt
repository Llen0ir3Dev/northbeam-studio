package dev.northbeam.rtmp

import android.media.MediaCodec
import dev.northbeam.encode.EncodedPacket

/** Converts Android MediaCodec AVCC/AAC-LC packets into RTMP FLV message payloads. */
class FlvPacketizer {
    private var avcSequenceHeader: ByteArray? = null
    private var aacSequenceHeader: ByteArray? = null
    private var videoSequenceSent = false
    private var audioSequenceSent = false
    var width: Int = 1280
    var height: Int = 720
    var fps: Int = 30

    fun setConfig(isVideo: Boolean, data: ByteArray) {
        if (isVideo) {
            avcSequenceHeader = buildAvcSequenceHeader(data)
        } else {
            val specificConfig = if (data.size >= 2) data.copyOfRange(0, 2)
                else byteArrayOf(0x11.toByte(), 0x90.toByte())
            aacSequenceHeader = byteArrayOf(0xAF.toByte(), specificConfig[0], specificConfig[1])
        }
    }

    val hasConfig: Boolean get() = avcSequenceHeader != null && aacSequenceHeader != null

    fun videoMessages(packet: EncodedPacket, timestampMs: Int): List<RtmpPayload> {
        val header = avcSequenceHeader ?: return emptyList()
        val out = mutableListOf<RtmpPayload>()
        if (!videoSequenceSent) {
            out += RtmpPayload(9, timestampMs, byteArrayOf(0x17, 0x00, 0x00, 0x00, 0x00) + header)
            videoSequenceSent = true
        }
        val keyframe = (packet.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0
        val frameType = if (keyframe) 1 else 2
        val flv = ByteArray(5 + packet.data.size)
        flv[0] = ((frameType shl 4) or 7).toByte()
        flv[1] = 1 // AVC NALU
        flv[2] = 0; flv[3] = 0; flv[4] = 0 // composition time offset
        System.arraycopy(packet.data, 0, flv, 5, packet.data.size)
        out += RtmpPayload(9, timestampMs, flv)
        return out
    }

    fun audioMessages(packet: EncodedPacket, timestampMs: Int): List<RtmpPayload> {
        val header = aacSequenceHeader ?: return emptyList()
        val out = mutableListOf<RtmpPayload>()
        if (!audioSequenceSent) {
            out += RtmpPayload(8, timestampMs, header)
            audioSequenceSent = true
        }
        val flv = ByteArray(1 + packet.data.size)
        flv[0] = 0xAF.toByte()
        System.arraycopy(packet.data, 0, flv, 1, packet.data.size)
        out += RtmpPayload(8, timestampMs, flv)
        return out
    }

    fun reset() {
        videoSequenceSent = false
        audioSequenceSent = false
    }

    fun metadata(): ByteArray = Amf0.encode(
        "@setDataFrame",
        "onMetaData",
        Amf0.EcmaArray(
            linkedMapOf(
                "width" to width,
                "height" to height,
                "framerate" to fps,
                "videocodecid" to 7,
                "audiocodecid" to 10,
                "encoder" to "Northbeam Studio",
            ),
        ),
    )

    data class RtmpPayload(val messageType: Int, val timestampMs: Int, val data: ByteArray)

    companion object {
        /** Android csd-0/csd-1 for AVC contain AVCC length-prefixed NAL units; FLV wants raw NALs. */
        internal fun buildAvcSequenceHeader(csd: ByteArray): ByteArray {
            val out = mutableListOf<Byte>()
            var offset = 0
            while (offset + 4 <= csd.size) {
                val len = ((csd[offset].toInt() and 0xFF) shl 24) or
                    ((csd[offset + 1].toInt() and 0xFF) shl 16) or
                    ((csd[offset + 2].toInt() and 0xFF) shl 8) or
                    (csd[offset + 3].toInt() and 0xFF)
                if (len <= 0 || offset + 4 + len > csd.size) break
                out.addAll(csd.copyOfRange(offset + 4, offset + 4 + len).toList())
                offset += 4 + len
            }
            // If no valid length-prefixed NALs were found, pass the csd bytes through unchanged.
            return if (out.isEmpty()) csd else out.toByteArray()
        }
    }
}
