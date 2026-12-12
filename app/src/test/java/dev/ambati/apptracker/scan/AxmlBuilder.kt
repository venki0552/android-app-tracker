package dev.ambati.apptracker.scan

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Test helper: writes Android binary XML by hand, so tests can produce manifests that
 * aapt2 would never emit (mismatched raw/typed values, impossible string lengths).
 * String index 0 is always "name", mapped to android:name through the resource map.
 */
internal class AxmlBuilder {

    class Attr(val name: Int, val rawValue: Int, val dataType: Int, val data: Int)

    private val strings = mutableListOf<ByteArray>()
    private val index = HashMap<String, Int>()
    private val body = ByteArrayOutputStream()

    val nameAttr: Int = string("name")

    fun string(s: String): Int = index.getOrPut(s) {
        val b = le(2 + s.length * 2 + 2)
        b.putShort(s.length.toShort())
        s.forEach { b.putChar(it) }
        b.putShort(0)
        strings += b.array()
        strings.size - 1
    }

    /** Adds a string-pool entry from already-encoded bytes (for malformed entries). */
    fun rawString(encoded: ByteArray): Int {
        strings += encoded
        return strings.size - 1
    }

    /** android:name="..." where the raw and the typed value may point at different strings. */
    fun nameAttr(rawValue: String?, typedValue: String) =
        Attr(nameAttr, rawValue?.let { string(it) } ?: -1, TYPE_STRING, string(typedValue))

    fun start(element: String, vararg attrs: Attr): AxmlBuilder {
        val b = le(16 + 20 + 20 * attrs.size)
        b.putShort(0x0102).putShort(16).putInt(b.capacity())
        b.putInt(1).putInt(-1)                       // line number, comment
        b.putInt(-1).putInt(string(element))         // namespace, name
        b.putShort(20).putShort(20).putShort(attrs.size.toShort())
        b.putShort(0).putShort(0).putShort(0)        // id, class, style index
        for (a in attrs) {
            b.putInt(-1).putInt(a.name).putInt(a.rawValue)
            b.putShort(8).put(0).put(a.dataType.toByte()).putInt(a.data)
        }
        body.write(b.array())
        return this
    }

    fun end(element: String): AxmlBuilder {
        val b = le(24)
        b.putShort(0x0103).putShort(16).putInt(24)
        b.putInt(1).putInt(-1).putInt(-1).putInt(string(element))
        body.write(b.array())
        return this
    }

    fun build(): ByteArray {
        val data = ByteArrayOutputStream()
        val offsets = IntArray(strings.size)
        strings.forEachIndexed { i, s -> offsets[i] = data.size(); data.write(s) }
        while (data.size() % 4 != 0) data.write(0)

        val poolSize = 28 + 4 * strings.size + data.size()
        val pool = le(poolSize)
        pool.putShort(0x0001).putShort(28).putInt(poolSize)
        pool.putInt(strings.size).putInt(0).putInt(0)   // string count, style count, flags (UTF-16)
        pool.putInt(28 + 4 * strings.size).putInt(0)    // strings start, styles start
        offsets.forEach { pool.putInt(it) }
        pool.put(data.toByteArray())

        val map = le(12)
        map.putShort(0x0180).putShort(8).putInt(12).putInt(0x01010003) // string 0 = android:name

        val total = 8 + poolSize + 12 + body.size()
        val out = le(total)
        out.putShort(0x0003).putShort(8).putInt(total)
        out.put(pool.array()).put(map.array()).put(body.toByteArray())
        return out.array()
    }

    private fun le(size: Int) = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)

    companion object {
        const val TYPE_STRING = 0x03
    }
}
