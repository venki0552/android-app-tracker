package dev.ambati.apptracker.scan

import dev.ambati.apptracker.model.ManifestQueries
import dev.ambati.apptracker.model.QueryIntent
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile

/**
 * Reads another app's AndroidManifest.xml straight out of its APK (APK files under
 * /data/app are world-readable) and extracts the `<queries>` block. Android exposes no
 * API for `<queries>`, so parsing the manifest is the only way to see it.
 */
object ManifestReader {

    fun readQueries(apkPath: String?): ManifestQueries {
        if (apkPath == null || !File(apkPath).canRead()) {
            return ManifestQueries(error = "APK not readable")
        }
        return try {
            ZipFile(apkPath).use { zip ->
                val entry = zip.getEntry("AndroidManifest.xml")
                    ?: return ManifestQueries(error = "No manifest in APK")
                val bytes = zip.getInputStream(entry).use { it.readAtMost(MAX_MANIFEST_BYTES) }
                    ?: return ManifestQueries(error = "Manifest too large to read")
                parseQueries(bytes)
            }
        } catch (e: Exception) {
            ManifestQueries(error = e.javaClass.simpleName + ": " + (e.message ?: ""))
        }
    }

    /** Real manifests are a few hundred KB. The cap stops one that inflates to gigabytes. */
    private const val MAX_MANIFEST_BYTES = 16 * 1024 * 1024

    /** Reads the whole stream, or returns null as soon as it turns out to be longer than [max]. */
    private fun InputStream.readAtMost(max: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val chunk = ByteArray(64 * 1024)
        while (true) {
            val n = read(chunk)
            if (n < 0) return out.toByteArray()
            if (out.size() + n > max) return null
            out.write(chunk, 0, n)
        }
    }

    fun parseQueries(manifestBytes: ByteArray): ManifestQueries {
        val packages = linkedSetOf<String>()
        val providers = linkedSetOf<String>()
        val intents = mutableListOf<QueryIntent>()

        val path = ArrayDeque<String>()
        var actions = mutableListOf<String>()
        var categories = mutableListOf<String>()
        var schemes = mutableListOf<String>()
        var mimes = mutableListOf<String>()
        var hosts = mutableListOf<String>()

        AxmlParser(manifestBytes).parse(object : AxmlParser.Visitor {
            override fun startElement(name: String, attrs: Map<String, String>) {
                val parent = path.lastOrNull()
                val grand = path.getOrNull(path.size - 2)
                path.add(name)

                if (parent == "queries") {
                    when (name) {
                        "package" -> attrs["name"]?.takeIf { it.isNotBlank() }?.let { packages += it }
                        "provider" -> attrs["authorities"]?.split(';')?.forEach { a ->
                            if (a.isNotBlank()) providers += a.trim()
                        }
                        "intent" -> {
                            actions = mutableListOf(); categories = mutableListOf()
                            schemes = mutableListOf(); mimes = mutableListOf(); hosts = mutableListOf()
                        }
                    }
                } else if (parent == "intent" && grand == "queries") {
                    when (name) {
                        "action" -> attrs["name"]?.let { actions += it }
                        "category" -> attrs["name"]?.let { categories += it }
                        "data" -> {
                            attrs["scheme"]?.let { schemes += it }
                            attrs["mimeType"]?.let { mimes += it }
                            attrs["host"]?.let { hosts += it }
                        }
                    }
                }
            }

            override fun endElement(name: String) {
                if (name == "intent" && path.getOrNull(path.size - 2) == "queries") {
                    intents += QueryIntent(actions, categories, schemes, mimes, hosts)
                }
                // removeAt(lastIndex) instead of removeLast(): the latter crashes on Android < 15.
                if (path.isNotEmpty()) path.removeAt(path.lastIndex)
            }
        })

        return ManifestQueries(packages.toList(), intents, providers.toList())
    }
}
