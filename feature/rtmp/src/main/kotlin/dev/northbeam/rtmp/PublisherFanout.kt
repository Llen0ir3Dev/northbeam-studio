package dev.northbeam.rtmp

import dev.northbeam.encode.EncodedPacket
import dev.northbeam.encode.PacketSink

/** Fans one encoded packet stream out to any number of independent RTMP/RTMPS destinations. */
class PublisherFanout : PacketSink {
    private val publishers = linkedMapOf<String, RtmpPublisher>()

    val active: Collection<RtmpPublisher> get() = publishers.values

    fun configure(destinations: List<Pair<String, RtmpEndpoint>>, width: Int, height: Int, fps: Int) {
        stopAll()
        destinations.forEach { (label, endpoint) ->
            val key = "${label}:${endpoint.tcUrl}:${endpoint.streamName}"
            if (key !in publishers) {
                publishers[key] = RtmpPublisher(label, endpoint).apply { setVideoInfo(width, height, fps) }
            }
        }
        // Remove stale publishers.
        val valid = destinations.map { (label, e) -> "${label}:${e.tcUrl}:${e.streamName}" }.toSet()
        publishers.keys.retainAll(valid)
    }

    fun startAll() = publishers.values.forEach { it.start() }

    fun stopAll() {
        publishers.values.forEach { it.stop() }
        publishers.clear()
    }

    override fun onConfig(isVideo: Boolean, data: ByteArray) {
        publishers.values.forEach { runCatching { it.onConfig(isVideo, data) } }
    }

    override fun onPacket(packet: EncodedPacket) {
        publishers.values.forEach { runCatching { it.onPacket(packet) } }
    }
}
