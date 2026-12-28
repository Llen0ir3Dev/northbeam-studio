package dev.northbeam.rtmp

import dev.northbeam.encode.EncodedPacket
import dev.northbeam.encode.PacketSink
import java.io.IOException
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

enum class PublishState { IDLE, CONNECTING, LIVE, RECONNECTING, ERROR }

/**
 * Single-destination RTMP/RTMPS publisher with automatic reconnect.
 * Thread-safe [PacketSink]: media packets are copied into a bounded queue so a slow
 * uplink never stalls the shared hardware encoder.
 */
class RtmpPublisher(
    val label: String,
    val endpoint: RtmpEndpoint,
) : PacketSink {
    @Volatile
    var state: PublishState = PublishState.IDLE
        private set

    @Volatile
    var lastError: String? = null
        private set

    val reconnects = AtomicInteger(0)
    val droppedPackets = AtomicInteger(0)
    val sentPackets = AtomicInteger(0)

    private val running = AtomicBoolean(false)
    private val queue = ArrayBlockingQueue<Outbound>(256)
    private val configAvc = AtomicReference<ByteArray?>(null)
    private val configAac = AtomicReference<ByteArray?>(null)
    private val packetizer = FlvPacketizer()
    private var worker: Thread? = null

    fun setVideoInfo(width: Int, height: Int, fps: Int) {
        packetizer.width = width
        packetizer.height = height
        packetizer.fps = fps
    }

    fun start() {
        if (running.get()) return
        running.set(true)
        lastError = null
        val t = Thread({ publishLoop() }, "northbeam-rtmp-${label.take(16)}")
        t.isDaemon = true
        worker = t
        t.start()
    }

    fun stop() {
        if (!running.getAndSet(false)) return
        queue.clear()
        worker?.interrupt()
        worker?.join(3000)
        worker = null
        state = PublishState.IDLE
    }

    override fun onConfig(isVideo: Boolean, data: ByteArray) {
        if (isVideo) configAvc.set(data.copyOf()) else configAac.set(data.copyOf())
        queue.offer(Outbound.Config(isVideo, data.copyOf()))
    }

    override fun onPacket(packet: EncodedPacket) {
        if (!running.get()) return
        queue.offer(Outbound.Media(packet.copy())) ?: run {
            // Drop the oldest queued packet to keep latency bounded.
            queue.poll()
            droppedPackets.incrementAndGet()
            if (!queue.offer(Outbound.Media(packet.copy()))) droppedPackets.incrementAndGet()
        }
    }

    private fun publishLoop() {
        var backoffMs = 1000L
        while (running.get()) {
            var connection: RtmpConnection? = null
            try {
                state = if (reconnects.get() == 0) PublishState.CONNECTING else PublishState.RECONNECTING
                connection = openAndPublish()
                backoffMs = 1000L
                state = PublishState.LIVE
                lastError = null
                val conn = connection
                var basePtsUs: Long? = null
                var lastVideoMs = -1
                var lastAudioMs = -1
                var lastPingMs = System.currentTimeMillis()

                while (running.get() && conn.connected) {
                    conn.readMessage(250)
                    while (running.get()) {
                        val item = queue.poll() ?: break
                        when (item) {
                            is Outbound.Config -> {
                                configAvc.get()?.let { packetizer.setConfig(true, it) }
                                configAac.get()?.let { packetizer.setConfig(false, it) }
                            }
                            is Outbound.Media -> {
                                val packet = item.packet
                                val ts = basePtsUs ?: packet.presentationTimeUs.also { basePtsUs = it }
                                val ms = ((packet.presentationTimeUs - ts) / 1000L).toInt().coerceAtLeast(0)
                                val messages = if (packet.isVideo) {
                                    val effective = maxOf(ms, lastVideoMs + 1)
                                    lastVideoMs = effective
                                    packetizer.videoMessages(packet, effective)
                                } else {
                                    val effective = maxOf(ms, lastAudioMs + 1)
                                    lastAudioMs = effective
                                    packetizer.audioMessages(packet, effective)
                                }
                                messages.forEach { m ->
                                    conn.sendMessage(m.messageType, connStreamId, m.timestampMs, m.data,
                                        if (m.messageType == 9) RtmpConnection.CHUNK_VIDEO else RtmpConnection.CHUNK_AUDIO)
                                    sentPackets.incrementAndGet()
                                }
                            }
                        }
                    }
                    val now = System.currentTimeMillis()
                    if (now - lastPingMs > 20_000L) {
                        val payload = java.nio.ByteBuffer.allocate(6).order(java.nio.ByteOrder.BIG_ENDIAN)
                            .putShort(6)
                            .putInt((now and 0x7FFFFFFF).toInt())
                            .array()
                        conn.sendMessage(4, 0, 0, payload, RtmpConnection.CHUNK_COMMAND)
                        lastPingMs = now
                    }
                }
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
                break
            } catch (e: Exception) {
                if (!running.get()) break
                lastError = e.message ?: "RTMP connection failed"
                state = PublishState.RECONNECTING
                reconnects.incrementAndGet()
            } finally {
                connection?.close()
            }
            if (!running.get()) break
            try {
                Thread.sleep(backoffMs)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                break
            }
            backoffMs = (backoffMs * 2).coerceAtMost(30_000L)
        }
    }

    @Volatile
    private var connStreamId: Int = 0

    private fun openAndPublish(): RtmpConnection {
        val pending = PendingReplies()
        val conn = RtmpConnection(endpoint) { msg ->
            if (msg.type == 20) {
                val values = runCatching { Amf0.decodeAll(msg.payload) }.getOrDefault(emptyList())
                if (values.size >= 2 && values[0] is Number) {
                    val txn = (values[0] as Number).toInt()
                    val name = values[1] as? String
                    val args = values.drop(2)
                    when (name) {
                        "_result" -> pending.complete(txn, args)
                        "_error" -> pending.fail(txn, describeStatus(args))
                        "onStatus" -> {
                            val code = statusCode(args)
                            if (code == "NetStream.Publish.Start") pending.complete(PUBLISH_TXN, args)
                            if (code != null && code.contains("Error")) pending.fail(PUBLISH_TXN, code)
                        }
                    }
                }
            }
        }
        conn.connect()

        // 1. connect
        val connectArgs = mapOf(
            "app" to endpoint.app,
            "flashVer" to "FMLE/3.0 (compatible; FMSc/1.0)",
            "tcUrl" to endpoint.tcUrl,
            "fpad" to false,
            "capabilities" to 239,
            "audioCodecs" to 3191,
            "videoCodecs" to 252,
            "videoFunction" to 1,
            "pageUrl" to "",
            "swfUrl" to "",
        )
        pending.register(1)
        conn.sendCommand(0, 1.0, "connect", connectArgs)
        val connectResult = pending.await(1, 10_000L, conn)
        val connectStatus = statusCode(connectResult)
        if (connectStatus != "NetConnection.Connect.Success") {
            throw IOException("RTMP connect rejected: ${connectStatus ?: "no response"}")
        }

        // 2. createStream
        pending.register(2)
        conn.sendCommand(0, 2.0, "createStream", null)
        val streamResult = pending.await(2, 10_000L, conn)
        connStreamId = streamResult.firstOrNull { it is Number }?.let { (it as Number).toInt() } ?: 1
        val streamCsid = RtmpConnection.CHUNK_COMMAND

        // 3. publish
        pending.register(PUBLISH_TXN)
        conn.sendCommand(connStreamId, 3.0, "publish", null, endpoint.streamName, "live", csid = streamCsid)
        pending.await(PUBLISH_TXN, 10_000L, conn)

        // 4. Prepare packetizer with the current codec config and send onMetaData.
        packetizer.reset()
        configAvc.get()?.let { packetizer.setConfig(true, it) }
        configAac.get()?.let { packetizer.setConfig(false, it) }
        conn.sendData(connStreamId, packetizer.metadata(), csid = RtmpConnection.CHUNK_DATA)
        return conn
    }

    private fun statusCode(args: List<Any?>): String? {
        args.forEach { arg ->
            if (arg is Map<*, *>) {
                (arg["code"] as? String)?.let { return it }
            }
        }
        return null
    }

    private fun describeStatus(args: List<Any?>): String =
        statusCode(args) ?: (args.firstOrNull { it is String } as? String) ?: "RTMP command error"

    private class PendingReplies {
        private val latches = java.util.concurrent.ConcurrentHashMap<Int, CountDownLatch>()
        private val results = java.util.concurrent.ConcurrentHashMap<Int, List<Any?>>()
        private val errors = java.util.concurrent.ConcurrentHashMap<Int, String>()

        fun complete(txn: Int, args: List<Any?>) {
            results[txn] = args
            latches[txn]?.countDown()
        }

        fun fail(txn: Int, message: String) {
            errors[txn] = message
            latches[txn]?.countDown()
        }

        fun register(txn: Int): CountDownLatch =
            latches.computeIfAbsent(txn) { CountDownLatch(1) }

        /** Pump inbound RTMP messages while waiting; command replies arrive on the same socket. */
        fun await(txn: Int, timeoutMs: Long, conn: RtmpConnection): List<Any?> {
            val latch = register(txn)
            val deadline = System.currentTimeMillis() + timeoutMs
            while (latch.count > 0 && System.currentTimeMillis() < deadline) {
                val remaining = deadline - System.currentTimeMillis()
                if (latch.await(50, TimeUnit.MILLISECONDS)) break
                if (remaining > 0) conn.readMessage(50)
            }
            if (latch.count > 0) throw IOException("RTMP command $txn timed out")
            latches.remove(txn)
            errors.remove(txn)?.let { throw IOException(it) }
            return results.remove(txn) ?: emptyList()
        }
    }

    private sealed interface Outbound {
        data class Config(val isVideo: Boolean, val data: ByteArray) : Outbound
        data class Media(val packet: EncodedPacket) : Outbound
    }

    companion object {
        private const val PUBLISH_TXN = 3
    }
}
