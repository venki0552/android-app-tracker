package dev.ambati.apptracker.data

import dev.ambati.apptracker.model.AppReport
import dev.ambati.apptracker.model.Concern
import dev.ambati.apptracker.model.ScanResult
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Remembers which concerns the user marked "I'm OK with this", per app, by [Concern.key].
 * The key covers the concern, its severity and a hash of the facts behind it, so an accepted
 * concern shows up again when it changes: other trackers, other apps checked for, or a
 * higher severity.
 */
class AckStore(private val file: File) {

    private val map: MutableMap<String, MutableSet<String>> = load()

    @Synchronized
    fun all(): Map<String, Set<String>> = map.mapValues { it.value.toSet() }

    @Synchronized
    fun forPackage(pkg: String): Set<String> = map[pkg]?.toSet().orEmpty()

    @Synchronized
    fun set(pkg: String, key: String, ok: Boolean) {
        val keys = map.getOrPut(pkg) { mutableSetOf() }
        // One decision per concern: an earlier answer about an older state of it is dropped.
        val title = Concern.titleOf(key)
        var changed = keys.removeAll { it != key && Concern.titleOf(it) == title }
        changed = (if (ok) keys.add(key) else keys.remove(key)) || changed
        if (keys.isEmpty()) map.remove(pkg)
        if (changed) save()
    }

    /** Forget apps that are no longer installed. */
    @Synchronized
    fun retain(installed: Set<String>) {
        if (map.keys.retainAll(installed)) save()
    }

    private fun load(): MutableMap<String, MutableSet<String>> {
        if (!file.exists()) return HashMap()
        return runCatching {
            val root = JSONObject(file.readText())
            val out = HashMap<String, MutableSet<String>>()
            for (pkg in root.keys()) {
                val arr = root.getJSONArray(pkg)
                out[pkg] = (0 until arr.length()).mapTo(mutableSetOf()) { arr.getString(it) }
            }
            out
        }.getOrElse { HashMap() }
    }

    private fun save() {
        val root = JSONObject()
        for ((pkg, keys) in map) root.put(pkg, JSONArray(keys.sorted()))
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(root.toString())
        if (!tmp.renameTo(file)) { file.writeText(root.toString()); tmp.delete() }
    }
}

/** The same result with the user's accepted concerns applied, most concerning app first. */
fun ScanResult.withAcknowledged(acks: Map<String, Set<String>>): ScanResult = copy(
    reports = reports
        .map { r ->
            val accepted = acks[r.packageName].orEmpty()
            if (r.acknowledged == accepted) r else r.copy(acknowledged = accepted)
        }
        .sortedWith(compareByDescending<AppReport> { it.score }.thenBy { it.label.lowercase() })
)
