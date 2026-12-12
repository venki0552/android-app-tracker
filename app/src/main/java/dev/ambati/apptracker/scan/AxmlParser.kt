package dev.ambati.apptracker.scan

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Minimal reader for Android's compiled ("binary") XML, the format AndroidManifest.xml
 * is stored in inside an APK. It streams start/end element events with their attributes.
 *
 * Format reference: AOSP frameworks/base/libs/androidfw/include/androidfw/ResourceTypes.h
 */
class AxmlParser(bytes: ByteArray) {

    interface Visitor {
        fun startElement(name: String, attrs: Map<String, String>)
        fun endElement(name: String)
    }

    private val buf: ByteBuffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    private var strings: Array<String> = emptyArray()
    private var resourceIds: IntArray = IntArray(0)

    fun parse(visitor: Visitor) {
        if (buf.limit() < 8) throw IllegalArgumentException("file too small")
        val fileType = buf.getShort(0).toInt() and 0xFFFF
        if (fileType != RES_XML_TYPE) throw IllegalArgumentException("not binary XML (type=0x${fileType.toString(16)})")
        val fileHeaderSize = buf.getShort(2).toInt() and 0xFFFF
        val fileSize = minOf(buf.getInt(4), buf.limit())

        var pos = fileHeaderSize
        while (pos + 8 <= fileSize) {
            val type = buf.getShort(pos).toInt() and 0xFFFF
            val headerSize = buf.getShort(pos + 2).toInt() and 0xFFFF
            val size = buf.getInt(pos + 4)
            if (size < 8 || pos + size > fileSize) break

            when (type) {
                RES_STRING_POOL_TYPE -> strings = readStringPool(pos)
                RES_XML_RESOURCE_MAP_TYPE -> {
                    val count = (size - headerSize) / 4
                    resourceIds = IntArray(count) { buf.getInt(pos + headerSize + it * 4) }
                }
                RES_XML_START_ELEMENT_TYPE -> readStartElement(pos, headerSize, visitor)
                RES_XML_END_ELEMENT_TYPE -> {
                    val ext = pos + headerSize
                    visitor.endElement(str(buf.getInt(ext + 4)))
                }
            }
            pos += size
        }
    }

    private fun readStartElement(pos: Int, headerSize: Int, visitor: Visitor) {
        val ext = pos + headerSize
        val name = str(buf.getInt(ext + 4))
        val attributeStart = buf.getShort(ext + 8).toInt() and 0xFFFF
        val attributeSize = buf.getShort(ext + 10).toInt() and 0xFFFF
        val attributeCount = buf.getShort(ext + 12).toInt() and 0xFFFF

        val attrs = HashMap<String, String>(attributeCount)
        for (i in 0 until attributeCount) {
            val a = ext + attributeStart + i * attributeSize
            val nameIdx = buf.getInt(a + 4)
            val rawValue = buf.getInt(a + 8)
            val dataType = buf.get(a + 15).toInt() and 0xFF
            val data = buf.getInt(a + 16)

            // Prefer the framework resource id (survives attribute-name obfuscation).
            val resId = if (nameIdx in resourceIds.indices) resourceIds[nameIdx] else 0
            val attrName = ANDROID_ATTR_IDS[resId] ?: str(nameIdx)
            if (attrName.isEmpty()) continue

            // Android resolves an attribute from its typed value. The raw value is only the
            // original source text, so a crafted manifest can make it say something else.
            val value = when {
                dataType == TYPE_STRING -> str(data)
                dataType == TYPE_INT_BOOLEAN -> (data != 0).toString()
                dataType == TYPE_REFERENCE -> "@0x" + Integer.toHexString(data)
                rawValue != -1 -> str(rawValue)
                else -> data.toString()
            }
            attrs[attrName] = value
        }
        visitor.startElement(name, attrs)
    }

    private fun str(index: Int): String = if (index in strings.indices) strings[index] else ""

    private fun readStringPool(pos: Int): Array<String> {
        val headerSize = buf.getShort(pos + 2).toInt() and 0xFFFF
        val stringCount = buf.getInt(pos + 8)
        val flags = buf.getInt(pos + 16)
        val stringsStart = buf.getInt(pos + 20)
        val utf8 = flags and UTF8_FLAG != 0
        val offsetsBase = pos + headerSize
        val dataBase = pos + stringsStart

        return Array(stringCount.coerceIn(0, 200_000)) { i ->
            try {
                val off = dataBase + buf.getInt(offsetsBase + i * 4)
                if (utf8) readUtf8(off) else readUtf16(off)
            } catch (_: Exception) {
                ""
            }
        }
    }

    private fun readUtf8(start: Int): String {
        var p = start
        // utf16 length (unused), then utf8 byte length; each 1 or 2 bytes
        p += if (buf.get(p).toInt() and 0x80 != 0) 2 else 1
        val b0 = buf.get(p).toInt() and 0xFF
        val len: Int
        if (b0 and 0x80 != 0) {
            len = ((b0 and 0x7F) shl 8) or (buf.get(p + 1).toInt() and 0xFF)
            p += 2
        } else {
            len = b0
            p += 1
        }
        requireInBuffer(p, len.toLong())
        val bytes = ByteArray(len)
        for (k in 0 until len) bytes[k] = buf.get(p + k)
        return String(bytes, Charsets.UTF_8)
    }

    private fun readUtf16(start: Int): String {
        var p = start
        val u0 = buf.getShort(p).toInt() and 0xFFFF
        val len: Int
        if (u0 and 0x8000 != 0) {
            len = ((u0 and 0x7FFF) shl 16) or (buf.getShort(p + 2).toInt() and 0xFFFF)
            p += 4
        } else {
            len = u0
            p += 2
        }
        requireInBuffer(p, len.toLong() * 2)
        val chars = CharArray(len) { buf.getChar(p + it * 2) }
        return String(chars)
    }

    /** A string can't be longer than the file it is in. Checked before any memory is allocated. */
    private fun requireInBuffer(start: Int, byteLength: Long) {
        if (start < 0 || byteLength < 0 || start + byteLength > buf.limit()) {
            throw IllegalArgumentException("string runs past the end of the file")
        }
    }

    companion object {
        private const val RES_STRING_POOL_TYPE = 0x0001
        private const val RES_XML_TYPE = 0x0003
        private const val RES_XML_START_ELEMENT_TYPE = 0x0102
        private const val RES_XML_END_ELEMENT_TYPE = 0x0103
        private const val RES_XML_RESOURCE_MAP_TYPE = 0x0180
        private const val UTF8_FLAG = 1 shl 8

        private const val TYPE_REFERENCE = 0x01
        private const val TYPE_STRING = 0x03
        private const val TYPE_INT_BOOLEAN = 0x12

        /** android:* attribute resource ids we care about. */
        private val ANDROID_ATTR_IDS = mapOf(
            0x01010003 to "name",
            0x01010018 to "authorities",
            0x01010026 to "mimeType",
            0x01010027 to "scheme",
            0x01010028 to "host",
        )
    }
}
