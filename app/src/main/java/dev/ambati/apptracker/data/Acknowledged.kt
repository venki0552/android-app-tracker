package dev.ambati.apptracker.data

import dev.ambati.apptracker.model.AppReport
import dev.ambati.apptracker.model.ScanResult
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Remembers which concerns the user marked "I'm OK with this", per app. A concern is
 * identified by its title, so when the fact behind it changes (an app that checked for
 * 96 apps now checks for 120) the title changes and the concern shows up again.
 */
class AckStore(private val file: File) {

    private val map: MutableMap<String, MutableSet<String>> = load()

    @Synchronized
    fun all(): Map<String, Set<String>> = map.mapValues { it.value.toSet() }

    @Synchronized
    fun forPackage(pkg: String): Set<String> = map[pkg]?.toSet().orEmpty()

    @Synchronized
    fun set(pkg: String, title: String, ok: Boolean) {
        val titles = map.getOrPut(pkg) { mutableSetOf() }
        val changed = if (ok) titles.add(title) else titles.remove(title)
        if (titles.isEmpty()) map.remove(pkg)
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
        for ((pkg, titles) in map) root.put(pkg, JSONArray(titles.sorted()))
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
