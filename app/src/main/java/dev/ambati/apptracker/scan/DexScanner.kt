package dev.ambati.apptracker.scan

import dev.ambati.apptracker.model.TrackerSdk
import org.json.JSONObject
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipFile

/**
 * Finds tracker SDKs inside an app's compiled code. It lists every class an APK
 * defines (from the class_defs table of each classesN.dex) and matches the names
 * against the Exodus Privacy code signatures — the same method Exodus and F-Droid use.
 *
 * Only class *names* are read; no code is executed or decompiled.
 */
class DexScanner(private val matcher: ExodusMatcher) {

    data class Result(val trackers: List<TrackerSdk>, val classCount: Int, val error: String? = null)

    fun scanApk(apkPaths: List<String>): Result {
        val found = LinkedHashMap<String, TrackerSdk>()
        var classes = 0
        var error: String? = null
        for (path in apkPaths) {
            try {
                ZipFile(path).use { zip ->
                    val dexEntries = zip.entries().asSequence()
                        .filter { DEX_NAME.matches(it.name) }
                        .toList()
                    for (entry in dexEntries) {
                        if (entry.size > MAX_DEX_BYTES) continue
                        val bytes = zip.getInputStream(entry).use { it.readFully(entry.size) }
                        classes += forEachClassName(bytes) { name ->
                            matcher.match(name)?.let { t -> found.putIfAbsent(t.name, t) }
                        }
                    }
                }
            } catch (e: Exception) {
                error = e.javaClass.simpleName
            }
        }
        return Result(found.values.sortedBy { it.name.lowercase() }, classes, error)
    }

    private fun InputStream.readFully(size: Long): ByteArray =
        if (size in 1..Int.MAX_VALUE.toLong()) {
            val out = ByteArray(size.toInt())
            var off = 0
            while (off < out.size) {
                val n = read(out, off, out.size - off)
                if (n < 0) break
                off += n
            }
            out
        } else readBytes()

    companion object {
        private val DEX_NAME = Regex("classes\\d*\\.dex")
        private const val MAX_DEX_BYTES = 96L * 1024 * 1024

        /**
         * Calls [onClass] with the dotted name of every class defined in a DEX file.
         * Returns how many classes were visited. DEX format: source.android.com/docs/core/runtime/dex-format
         */
        fun forEachClassName(dex: ByteArray, onClass: (String) -> Unit): Int {
            if (dex.size < 0x70 || dex[0] != 'd'.code.toByte() || dex[1] != 'e'.code.toByte() || dex[2] != 'x'.code.toByte()) {
                return 0
            }
            val b = ByteBuffer.wrap(dex).order(ByteOrder.LITTLE_ENDIAN)
            val stringIdsOff = b.getInt(0x3C)
            val typeIdsSize = b.getInt(0x40)
            val typeIdsOff = b.getInt(0x44)
            val classDefsSize = b.getInt(0x60)
            val classDefsOff = b.getInt(0x64)
            if (classDefsSize <= 0 || classDefsOff <= 0) return 0

            var count = 0
            val sb = StringBuilder(96)
            for (i in 0 until classDefsSize) {
                val classIdx = b.getInt(classDefsOff + i * 32)
                if (classIdx !in 0 until typeIdsSize) continue
                val descriptorIdx = b.getInt(typeIdsOff + classIdx * 4)
                var p = b.getInt(stringIdsOff + descriptorIdx * 4)
                // skip uleb128 utf16 length
                while (dex[p].toInt() and 0x80 != 0) p++
                p++
                if (dex[p] != 'L'.code.toByte()) continue
                p++
                sb.setLength(0)
                while (p < dex.size) {
                    val c = dex[p].toInt() and 0xFF
                    if (c == 0 || c == ';'.code) break
                    sb.append(if (c == '/'.code) '.' else c.toChar())
                    p++
                }
                onClass(sb.toString())
                count++
            }
            return count
        }
    }
}

/**
 * Exodus signatures are class-name fragments such as "com.appsflyer." — matched anywhere
 * in a class name. Fragments are indexed by their first two package segments, so each
 * class costs one hash lookup plus a few startsWith checks instead of ~600 searches.
 */
class ExodusMatcher(trackers: List<Entry>) {

    data class Entry(val name: String, val categories: List<String>, val signatures: List<String>)

    private val byKey = HashMap<String, MutableList<Pair<String, TrackerSdk>>>()
    private val anywhere = mutableListOf<Pair<String, TrackerSdk>>()

    init {
        for (t in trackers) {
            val sdk = TrackerSdk(t.name, t.categories)
            for (sig in t.signatures) {
                val key = key(sig)
                if (sig.startsWith(".") || key == null) anywhere += sig to sdk
                else byKey.getOrPut(key) { mutableListOf() } += sig to sdk
            }
        }
    }

    val size: Int get() = byKey.values.sumOf { it.size } + anywhere.size

    fun match(className: String): TrackerSdk? {
        key(className)?.let { k ->
            byKey[k]?.forEach { (sig, sdk) -> if (className.startsWith(sig)) return sdk }
        }
        for ((sig, sdk) in anywhere) if (className.contains(sig)) return sdk
        return null
    }

    /** "com.appsflyer.internal.X" -> "com.appsflyer"; null if there aren't two segments. */
    private fun key(s: String): String? {
        val first = s.indexOf('.')
        if (first <= 0) return null
        val second = s.indexOf('.', first + 1)
        return if (second < 0) {
            if (first + 1 < s.length) s else null
        } else s.substring(0, second)
    }

    companion object {
        fun fromJson(json: String): ExodusMatcher {
            val arr = JSONObject(json).getJSONArray("trackers")
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val cats = o.getJSONArray("c").let { a -> (0 until a.length()).map { a.getString(it) } }
                val sigs = o.getJSONArray("s").let { a -> (0 until a.length()).map { a.getString(it) } }
                Entry(o.getString("n"), cats, sigs)
            }
            return ExodusMatcher(list)
        }
    }
}
