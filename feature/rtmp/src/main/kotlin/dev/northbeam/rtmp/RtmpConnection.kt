package dev.northbeam.rtmp

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.net.ssl.SSLSocketFactory
import kotlin.random.Random

private const val HANDSHAKE_SIZE = 1536
private const val MSG_CHUNK_SIZE = 1
private const val MSG_PING = 4
private const val MSG_COMMAND_AMF0 = 20
private const val MSG_DATA_AMF0 = 18
private const val CHUNK_STREAM_COMMAND = 3
private const val CHUNK_STREAM_DATA = 4
private const val CHUNK_STREAM_AUDIO = 5
private const val CHUNK_STREAM_VIDEO = 6

data class RtmpMessage(val type: Int, val streamId: Int, val timestamp: Int, val payload: ByteArray)

/** Low-level RTMP/RTMPS chunk stream over a socket. Not thread-safe; single I/O thread owns reads. */
class RtmpConnection(
    private val endpoint: RtmpEndpoint,
    private val onMessage: (RtmpMessage) -> Unit = {},
) {
    @Volatile
    var connected: Boolean = false
        private set

    private var socket: Socket? = null
    private var input: InputStream? = null
    private var output: OutputStream? = null
    private var incomingChunkSize = 128
    private var outgoingChunkSize = 64 * 1024
    private val incoming = mutableMapOf<Int, ChunkAssembler>()
    private val writeLock = Any()

    fun connect() {
        val raw = if (endpoint.isTls) {
            SSLSocketFactory.getDefault().createSocket() as Socket
        } else {
            Socket()
        }
        raw.tcpNoDelay = true
        raw.connect(InetSocketAddress(endpoint.host, endpoint.port), 10_000)
        socket = raw
        input = BufferedInputStream(raw.getInputStream(), 64 * 1024)
        output = BufferedOutputStream(raw.getOutputStream(), 64 * 1024)
        handshake()
        sendSetChunkSize(outgoingChunkSize)
        connected = true
    }

    fun readMessage(timeoutMs: Int = 1000): Boolean {
        val stream = input ?: return false
        // Socket timeout is set to timeoutMs so the publisher loop can check stop flags.
        socket?.soTimeout = timeoutMs
        return try {
            readNextMessage(stream)?.let { msg ->
                when (msg.type) {
                    MSG_CHUNK_SIZE -> {
                        if (msg.payload.size >= 4) {
                            val size = ByteBuffer.wrap(msg.payload).int
                            if (size in 1..16_000_000) incomingChunkSize = size
                        }
                    }
                    MSG_PING -> {
                        if (msg.payload.size >= 6) {
                            val event = ((msg.payload[0].toInt() and 0xFF) shl 8) or (msg.payload[1].toInt() and 0xFF)
                            if (event == 6) { // PingRequest
                                val pong = ByteBuffer.allocate(6).order(ByteOrder.BIG_ENDIAN)
                                    .putShort(7).put(msg.payload, 2, 4).array()
                                sendMessage(MSG_PING, 0, 0, pong, CHUNK_STREAM_COMMAND)
                            }
                        }
                    }
                    else -> onMessage(msg)
                }
            }
            true
        } catch (e: java.net.SocketTimeoutException) {
            true // idle read, caller decides
        } catch (e: IOException) {
            connected = false
            throw e
        }
    }

    fun sendCommand(
        streamId: Int,
        transactionId: Double,
        commandName: String,
        vararg args: Any?,
        csid: Int = CHUNK_STREAM_COMMAND,
    ) {
        val payload = Amf0.encode(transactionId, commandName, *args)
        sendMessage(MSG_COMMAND_AMF0, streamId, 0, payload, csid)
    }

    fun sendData(streamId: Int, vararg args: Any?, csid: Int = CHUNK_STREAM_DATA) {
        val payload = Amf0.encode(*args)
        sendMessage(MSG_DATA_AMF0, streamId, 0, payload, csid)
    }

    fun sendMessage(type: Int, streamId: Int, timestamp: Int, payload: ByteArray, csid: Int) {
        synchronized(writeLock) {
            val out = output ?: throw IOException("RTMP socket closed")
            var offset = 0
            var first = true
            while (offset < payload.size || first) {
                val chunk = minOf(outgoingChunkSize, payload.size - offset)
                writeBasicHeader(out, if (first) 0 else 3, csid)
                if (first) {
                    val extTs = timestamp >= 0xFFFFFF
                    writeU24(out, if (extTs) 0xFFFFFF else timestamp)
                    writeU24(out, payload.size)
                    out.write(type)
                    writeU32LE(out, streamId)
                    if (extTs) writeU32BE(out, timestamp)
                }
                out.write(payload, offset, chunk)
                offset += chunk
                first = false
            }
            out.flush()
        }
    }

    private fun sendSetChunkSize(size: Int) {
        val payload = ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(size).array()
        sendMessage(MSG_CHUNK_SIZE, 0, 0, payload, CHUNK_STREAM_COMMAND)
    }

    private fun handshake() {
        val input = input ?: throw IOException("RTMP input not initialized")
        val output = output ?: throw IOException("RTMP output not initialized")
        val c1 = ByteArray(HANDSHAKE_SIZE)
        Random.nextBytes(c1)
        c1[0] = 0; c1[1] = 0; c1[2] = 0; c1[3] = 0
        c1[4] = 0; c1[5] = 0; c1[6] = 0; c1[7] = 0
        output.write(0x03)
        output.write(c1)
        output.flush()

        val s0 = input.read()
        if (s0 != 0x03) {
            throw IOException("Server requires complex RTMP handshake (version 0x${s0.toString(16)}); simple handshake not accepted")
        }
        val s1 = ByteArray(HANDSHAKE_SIZE)
        readFully(input, s1)
        val s2 = ByteArray(HANDSHAKE_SIZE)
        readFully(input, s2)
        output.write(s1) // C2 echoes S1
        output.flush()
    }

    private fun readNextMessage(input: InputStream): RtmpMessage? {
        val first = input.read()
        if (first < 0) return null
        val fmt = (first ushr 6) and 0x03
        var csid = first and 0x3F
        if (csid == 0) csid = input.read() + 64
        else if (csid == 1) csid = (input.read() or (input.read() shl 8)) + 64

        val state = incoming.getOrPut(csid) { ChunkAssembler() }
        var extTimestamp = false
        when (fmt) {
            0 -> {
                val ts = readU24(input)
                state.length = readU24(input)
                state.type = input.read()
                state.streamId = readU32LE(input)
                state.timestamp = ts
                state.delta = 0
                extTimestamp = ts == 0xFFFFFF
                state.buffer = ByteArray(state.length)
                state.received = 0
            }
            1 -> {
                val delta = readU24(input)
                state.length = readU24(input)
                state.type = input.read()
                state.delta = delta
                state.timestamp += delta
                extTimestamp = delta == 0xFFFFFF
                state.buffer = ByteArray(state.length)
                state.received = 0
            }
            2 -> {
                val delta = readU24(input)
                state.delta = delta
                state.timestamp += delta
                extTimestamp = delta == 0xFFFFFF
                state.buffer = ByteArray(state.length)
                state.received = 0
            }
            3 -> {
                if (state.received == 0) {
                    state.timestamp += state.delta
                    extTimestamp = state.lastExtTimestamp
                }
                // Type 3 chunks continue the existing message; reallocating here
                // would discard previously received bytes of a multi-chunk message.
            }
        }
        if (extTimestamp) {
            state.timestamp = readU32BE(input)
            state.lastExtTimestamp = true
        } else {
            state.lastExtTimestamp = false
        }
        check(state.length <= 16_000_000) { "RTMP message too large: ${state.length}" }
        val toRead = minOf(incomingChunkSize, state.length - state.received)
        readFully(input, state.buffer, state.received, toRead)
        state.received += toRead
        if (state.received < state.length) return null
        return RtmpMessage(state.type, state.streamId, state.timestamp, state.buffer)
    }

    fun close() {
        connected = false
        runCatching { socket?.close() }
        socket = null
        input = null
        output = null
        incoming.clear()
    }

    private class ChunkAssembler {
        var type: Int = 0
        var streamId: Int = 0
        var timestamp: Int = 0
        var delta: Int = 0
        var length: Int = 0
        var received: Int = 0
        var buffer: ByteArray = ByteArray(0)
        var lastExtTimestamp: Boolean = false
    }

    companion object {
        const val CHUNK_COMMAND = CHUNK_STREAM_COMMAND
        const val CHUNK_DATA = CHUNK_STREAM_DATA
        const val CHUNK_AUDIO = CHUNK_STREAM_AUDIO
        const val CHUNK_VIDEO = CHUNK_STREAM_VIDEO
    }
}

private fun readFully(input: InputStream, target: ByteArray, offset: Int = 0, length: Int = target.size) {
    var pos = offset
    val end = offset + length
    while (pos < end) {
        val read = input.read(target, pos, end - pos)
        if (read < 0) throw IOException("Unexpected end of RTMP stream")
        pos += read
    }
}

private fun readU24(input: InputStream): Int {
    val b0 = input.read(); val b1 = input.read(); val b2 = input.read()
    if (b0 < 0 || b1 < 0 || b2 < 0) throw IOException("Unexpected end of RTMP stream")
    return (b0 shl 16) or (b1 shl 8) or b2
}

private fun readU32LE(input: InputStream): Int {
    val b0 = input.read(); val b1 = input.read(); val b2 = input.read(); val b3 = input.read()
    if (b0 < 0 || b1 < 0 || b2 < 0 || b3 < 0) throw IOException("Unexpected end of RTMP stream")
    return b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)
}

private fun readU32BE(input: InputStream): Int {
    val b0 = input.read(); val b1 = input.read(); val b2 = input.read(); val b3 = input.read()
    if (b0 < 0 || b1 < 0 || b2 < 0 || b3 < 0) throw IOException("Unexpected end of RTMP stream")
    return (b0 shl 24) or (b1 shl 16) or (b2 shl 8) or b3
}

private fun writeU24(out: OutputStream, value: Int) {
    out.write((value ushr 16) and 0xFF)
    out.write((value ushr 8) and 0xFF)
    out.write(value and 0xFF)
}

private fun writeU32LE(out: OutputStream, value: Int) {
    out.write(value and 0xFF)
    out.write((value ushr 8) and 0xFF)
    out.write((value ushr 16) and 0xFF)
    out.write((value ushr 24) and 0xFF)
}

private fun writeU32BE(out: OutputStream, value: Int) {
    out.write((value ushr 24) and 0xFF)
    out.write((value ushr 16) and 0xFF)
    out.write((value ushr 8) and 0xFF)
    out.write(value and 0xFF)
}

private fun writeBasicHeader(out: OutputStream, fmt: Int, csid: Int) {
    when {
        csid in 2..63 -> out.write((fmt shl 6) or csid)
        csid in 64..319 -> {
            out.write((fmt shl 6) or 0)
            out.write(csid - 64)
        }
        else -> {
            out.write((fmt shl 6) or 1)
            val v = csid - 64
            out.write(v and 0xFF)
            out.write((v ushr 8) and 0xFF)
        }
    }
}
