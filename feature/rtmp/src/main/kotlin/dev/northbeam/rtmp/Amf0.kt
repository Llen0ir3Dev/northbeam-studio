package dev.northbeam.rtmp

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

private const val TYPE_NUMBER = 0x00
private const val TYPE_BOOLEAN = 0x01
private const val TYPE_STRING = 0x02
private const val TYPE_OBJECT = 0x03
private const val TYPE_NULL = 0x05
private const val TYPE_UNDEFINED = 0x06
private const val TYPE_ECMA_ARRAY = 0x08
private const val TYPE_OBJECT_END = 0x09
private const val TYPE_STRICT_ARRAY = 0x0A

/** Minimal AMF0 encoder/decoder for RTMP command and data messages. */
object Amf0 {
    fun encode(vararg values: Any?): ByteArray {
        val out = ByteArrayOutputStream()
        values.forEach { writeValue(out, it) }
        return out.toByteArray()
    }

    fun decodeAll(bytes: ByteArray): List<Any?> {
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        val result = mutableListOf<Any?>()
        while (buf.hasRemaining()) result.add(readValue(buf))
        return result
    }

    private fun writeValue(out: ByteArrayOutputStream, value: Any?) {
        when (value) {
            null -> out.write(TYPE_NULL)
            is Boolean -> {
                out.write(TYPE_BOOLEAN)
                out.write(if (value) 1 else 0)
            }
            is Number -> {
                out.write(TYPE_NUMBER)
                val doubleBits = java.lang.Double.doubleToLongBits(value.toDouble())
                for (shift in 56 downTo 0 step 8) out.write((doubleBits ushr shift).toInt() and 0xFF)
            }
            is String -> writeString(out, value)
            is Map<*, *> -> writeObject(out, value)
            is List<*> -> {
                out.write(TYPE_STRICT_ARRAY)
                writeU32(out, value.size)
                value.forEach { writeValue(out, it) }
            }
            is EcmaArray -> {
                out.write(TYPE_ECMA_ARRAY)
                writeU32(out, value.items.size)
                writeObjectBody(out, value.items)
            }
            else -> throw IllegalArgumentException("Unsupported AMF0 type: ${value.javaClass}")
        }
    }

    private fun writeString(out: ByteArrayOutputStream, s: String) {
        val bytes = s.toByteArray(StandardCharsets.UTF_8)
        out.write(TYPE_STRING)
        writeU16(out, bytes.size)
        out.write(bytes)
    }

    private fun writeObject(out: ByteArrayOutputStream, map: Map<*, *>) {
        out.write(TYPE_OBJECT)
        writeObjectBody(out, map)
    }

    private fun writeObjectBody(out: ByteArrayOutputStream, map: Map<*, *>) {
        map.forEach { (k, v) ->
            val key = k?.toString() ?: return@forEach
            val keyBytes = key.toByteArray(StandardCharsets.UTF_8)
            writeU16(out, keyBytes.size)
            out.write(keyBytes)
            writeValue(out, v)
        }
        writeU16(out, 0)
        out.write(TYPE_OBJECT_END)
    }

    private fun writeU16(out: ByteArrayOutputStream, v: Int) {
        out.write((v ushr 8) and 0xFF)
        out.write(v and 0xFF)
    }

    private fun writeU32(out: ByteArrayOutputStream, v: Int) {
        for (shift in 24 downTo 0 step 8) out.write((v ushr shift) and 0xFF)
    }

    private fun readValue(buf: ByteBuffer): Any? {
        val type = buf.get().toInt() and 0xFF
        return when (type) {
            TYPE_NUMBER -> java.lang.Double.longBitsToDouble(buf.long)
            TYPE_BOOLEAN -> buf.get() != 0.toByte()
            TYPE_STRING -> {
                val len = buf.short.toInt() and 0xFFFF
                val bytes = ByteArray(len)
                buf.get(bytes)
                String(bytes, StandardCharsets.UTF_8)
            }
            TYPE_NULL, TYPE_UNDEFINED -> null
            TYPE_OBJECT, TYPE_ECMA_ARRAY -> {
                val count = if (type == TYPE_ECMA_ARRAY) (buf.int and 0x7FFFFFFF) else 0
                val map = LinkedHashMap<String, Any?>()
                var read = 0
                while (buf.hasRemaining()) {
                    val keyLen = buf.short.toInt() and 0xFFFF
                    if (keyLen == 0) {
                        val endMarker = buf.get().toInt() and 0xFF
                        if (endMarker == TYPE_OBJECT_END) break
                        buf.position(buf.position() - 1)
                    }
                    val keyBytes = ByteArray(keyLen)
                    buf.get(keyBytes)
                    map[String(keyBytes, StandardCharsets.UTF_8)] = readValue(buf)
                    read++
                    if (type == TYPE_ECMA_ARRAY && read >= count) break
                }
                map
            }
            TYPE_STRICT_ARRAY -> {
                val count = buf.int and 0x7FFFFFFF
                List(count.coerceAtMost(4096)) { readValue(buf) }
            }
            else -> throw IllegalArgumentException("Unsupported AMF0 type 0x${type.toString(16)}")
        }
    }

    data class EcmaArray(val items: Map<String, Any?>)
}
