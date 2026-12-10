package com.example.modlib

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

/**
 * Little-endian binary reader tailored for GameMaker IFF (FORM) data files.
 */
class BinaryReader(val data: ByteArray) {
    var position: Int = 0
        set(value) {
            field = value.coerceIn(0, data.size)
        }

    val size: Int get() = data.size
    val remaining: Int get() = (data.size - position).coerceAtLeast(0)

    fun hasRemaining(count: Int): Boolean = position + count <= data.size

    fun readByte(): Byte {
        if (!hasRemaining(1)) return 0
        return data[position++]
    }

    fun readUByte(): Int = readByte().toInt() and 0xFF

    fun readShort(): Short {
        if (!hasRemaining(2)) return 0
        val b0 = data[position++].toInt() and 0xFF
        val b1 = data[position++].toInt() and 0xFF
        return ((b1 shl 8) or b0).toShort()
    }

    fun readUShort(): Int = readShort().toInt() and 0xFFFF

    fun readInt(): Int {
        if (!hasRemaining(4)) return 0
        val b0 = data[position++].toInt() and 0xFF
        val b1 = data[position++].toInt() and 0xFF
        val b2 = data[position++].toInt() and 0xFF
        val b3 = data[position++].toInt() and 0xFF
        return (b3 shl 24) or (b2 shl 16) or (b1 shl 8) or b0
    }

    fun readUInt(): Long = readInt().toLong() and 0xFFFFFFFFL

    fun readLong(): Long {
        if (!hasRemaining(8)) return 0L
        val lo = readUInt()
        val hi = readUInt()
        return (hi shl 32) or lo
    }

    fun readFloat(): Float = java.lang.Float.intBitsToFloat(readInt())

    fun readDouble(): Double = java.lang.Double.longBitsToDouble(readLong())

    fun readAscii(length: Int): String {
        val safeLen = length.coerceIn(0, remaining)
        val str = String(data, position, safeLen, StandardCharsets.US_ASCII)
        position += safeLen
        return str
    }

    fun readBytes(length: Int): ByteArray {
        val safeLen = length.coerceIn(0, remaining)
        val out = data.copyOfRange(position, position + safeLen)
        position += safeLen
        return out
    }

    /**
     * Reads a GameMaker string referenced by its absolute file pointer.
     * In GameMaker data.win files, string pointers point directly to the UTF-8
     * character bytes (4 bytes after the string's uint32 length prefix in STRG).
     */
    fun readGmStringAt(pointer: Int): String {
        if (pointer <= 0 || pointer >= data.size) return ""
        var end = pointer
        val maxEnd = (pointer + 65536).coerceAtMost(data.size)
        while (end < maxEnd && data[end] != 0.toByte()) {
            end++
        }
        return String(data, pointer, end - pointer, StandardCharsets.UTF_8)
    }

    /**
     * Reads a length-prefixed null-terminated string from an entry offset inside STRG.
     */
    fun readStrgEntryAt(entryOffset: Int): Pair<Int, String>? {
        if (entryOffset < 0 || entryOffset + 4 > data.size) return null
        val saved = position
        position = entryOffset
        val declaredLen = readInt()
        val contentOffset = position
        if (declaredLen < 0 || contentOffset + declaredLen > data.size) {
            position = saved
            return null
        }
        val text = String(data, contentOffset, declaredLen, StandardCharsets.UTF_8)
        position = saved
        return contentOffset to text
    }
}

/**
 * Little-endian binary writer with patchable offsets and alignment helpers.
 */
class BinaryWriter(initialCapacity: Int = 1024) {
    private var buffer = ByteArray(initialCapacity.coerceAtLeast(64))
    var size: Int = 0
        private set

    private fun ensureCapacity(extra: Int) {
        val required = size + extra
        if (required <= buffer.size) return
        var newCap = buffer.size * 2
        while (newCap < required) newCap *= 2
        buffer = buffer.copyOf(newCap)
    }

    fun writeByte(value: Int) {
        ensureCapacity(1)
        buffer[size++] = (value and 0xFF).toByte()
    }

    fun writeShort(value: Int) {
        ensureCapacity(2)
        buffer[size++] = (value and 0xFF).toByte()
        buffer[size++] = ((value ushr 8) and 0xFF).toByte()
    }

    fun writeInt(value: Int) {
        ensureCapacity(4)
        buffer[size++] = (value and 0xFF).toByte()
        buffer[size++] = ((value ushr 8) and 0xFF).toByte()
        buffer[size++] = ((value ushr 16) and 0xFF).toByte()
        buffer[size++] = ((value ushr 24) and 0xFF).toByte()
    }

    fun writeLong(value: Long) {
        writeInt((value and 0xFFFFFFFFL).toInt())
        writeInt(((value ushr 32) and 0xFFFFFFFFL).toInt())
    }

    fun writeFloat(value: Float) = writeInt(java.lang.Float.floatToRawIntBits(value))

    fun writeDouble(value: Double) = writeLong(java.lang.Double.doubleToRawLongBits(value))

    fun writeAscii(text: String) {
        val bytes = text.toByteArray(StandardCharsets.US_ASCII)
        writeBytes(bytes)
    }

    fun writeBytes(bytes: ByteArray) {
        ensureCapacity(bytes.size)
        System.arraycopy(bytes, 0, buffer, size, bytes.size)
        size += bytes.size
    }

    fun patchInt(offset: Int, value: Int) {
        if (offset < 0 || offset + 4 > size) return
        buffer[offset] = (value and 0xFF).toByte()
        buffer[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        buffer[offset + 2] = ((value ushr 16) and 0xFF).toByte()
        buffer[offset + 3] = ((value ushr 24) and 0xFF).toByte()
    }

    fun align(alignment: Int) {
        if (alignment <= 1) return
        val rem = size % alignment
        if (rem != 0) {
            val pad = alignment - rem
            ensureCapacity(pad)
            for (i in 0 until pad) {
                buffer[size++] = 0
            }
        }
    }

    fun toByteArray(): ByteArray = buffer.copyOf(size)
}

fun putIntLe(target: ByteArray, offset: Int, value: Int) {
    if (offset < 0 || offset + 4 > target.size) return
    target[offset] = (value and 0xFF).toByte()
    target[offset + 1] = ((value ushr 8) and 0xFF).toByte()
    target[offset + 2] = ((value ushr 16) and 0xFF).toByte()
    target[offset + 3] = ((value ushr 24) and 0xFF).toByte()
}

fun putFloatLe(target: ByteArray, offset: Int, value: Float) {
    putIntLe(target, offset, java.lang.Float.floatToRawIntBits(value))
}

fun putByteAt(target: ByteArray, offset: Int, value: Byte) {
    if (offset < 0 || offset >= target.size) return
    target[offset] = value
}

fun formatHexDump(bytes: ByteArray, baseOffset: Int = 0, maxBytes: Int = 4096): String {
    val limit = bytes.size.coerceAtMost(maxBytes)
    val sb = StringBuilder()
    var i = 0
    while (i < limit) {
        sb.append(String.format("%08X  ", baseOffset + i))
        val rowEnd = (i + 16).coerceAtMost(limit)
        for (j in i until i + 16) {
            if (j < rowEnd) {
                sb.append(String.format("%02X ", bytes[j].toInt() and 0xFF))
            } else {
                sb.append("   ")
            }
            if (j == i + 7) sb.append(' ')
        }
        sb.append(" |")
        for (j in i until rowEnd) {
            val c = bytes[j].toInt() and 0xFF
            sb.append(if (c in 32..126) c.toChar() else '.')
        }
        sb.append("|\n")
        i += 16
    }
    if (bytes.size > maxBytes) {
        sb.append("... (+${bytes.size - maxBytes} байт скрыто для производительности)")
    }
    return sb.toString()
}

fun formatByteSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes Б"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format("%.1f КБ", kb)
    val mb = kb / 1024.0
    return String.format("%.2f МБ", mb)
}
