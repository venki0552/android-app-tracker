package dev.ambati.apptracker.data

import android.content.Context
import dev.ambati.apptracker.model.ManifestQueries
import dev.ambati.apptracker.model.QueryIntent
import dev.ambati.apptracker.model.TrackerSdk
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Disk cache of everything that only changes when an app is installed or updated:
 * its `<queries>` block, its manifest-declared SDKs and its code (DEX) tracker scan.
 * Keyed by package + lastUpdateTime, so an entry is exact until the app changes —
 * background runs never re-read an unchanged APK.
 */
class ScanCache(context: Context) {

    data class Entry(
        val lastUpdate: Long,
        val queries: ManifestQueries,
        val manifestTrackers: List<TrackerSdk>,
        /** null = code not scanned yet. */
        val codeTrackers: List<TrackerSdk>?,
        /** What the code scan could not read; null when it read everything. */
        val codeScanError: String? = null,
    )

    private val file = File(context.filesDir, "scan_cache.json")
    private val map: MutableMap<String, Entry> = load()
    private var dirty = false

    @Synchronized
    fun get(pkg: String, lastUpdate: Long): Entry? = map[pkg]?.takeIf { it.lastUpdate == lastUpdate }

    @Synchronized
    fun put(pkg: String, entry: Entry) {
        map[pkg] = entry; dirty = true
    }

    @Synchronized
    fun setCodeTrackers(pkg: String, lastUpdate: Long, trackers: List<TrackerSdk>, error: String?) {
        val e = map[pkg] ?: return
        if (e.lastUpdate != lastUpdate) return
        map[pkg] = e.copy(codeTrackers = trackers, codeScanError = error); dirty = true
    }

    /** Drop uninstalled apps and write to disk if anything changed. */
    @Synchronized
    fun retainAndSave(installed: Set<String>) {
        if (map.keys.retainAll(installed)) dirty = true
        if (!dirty) return
        val root = JSONObject()
        for ((pkg, e) in map) root.put(pkg, e.toJson())
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(root.toString())
        if (!tmp.renameTo(file)) { file.writeText(root.toString()); tmp.delete() }
        dirty = false
    }

    private fun load(): MutableMap<String, Entry> {
        if (!file.exists()) return HashMap()
        return runCatching {
            val root = JSONObject(file.readText())
            root.keys().asSequence().associateWithTo(HashMap()) { root.getJSONObject(it).toEntry() }
        }.getOrElse { HashMap() }
    }

    private fun Entry.toJson() = JSONObject()
        .put("lu", lastUpdate)
        .put("qp", JSONArray(queries.packages))
        .put("qprov", JSONArray(queries.providers))
        .put("qerr", queries.error ?: JSONObject.NULL)
        .put("qi", JSONArray().apply {
            queries.intents.forEach { i ->
                put(JSONObject()
                    .put("a", JSONArray(i.actions)).put("c", JSONArray(i.categories))
                    .put("s", JSONArray(i.schemes)).put("m", JSONArray(i.mimeTypes)).put("h", JSONArray(i.hosts)))
            }
        })
        .put("mt", trackersJson(manifestTrackers))
        .put("ct", codeTrackers?.let { trackersJson(it) } ?: JSONObject.NULL)
        .put("cerr", codeScanError ?: JSONObject.NULL)

    private fun trackersJson(list: List<TrackerSdk>) = JSONArray().apply {
        list.forEach { put(JSONObject().put("n", it.name).put("c", JSONArray(it.categories))) }
    }

    private fun JSONObject.toEntry(): Entry {
        val intents = optJSONArray("qi").objects().map {
            QueryIntent(
                it.optJSONArray("a").strings(), it.optJSONArray("c").strings(), it.optJSONArray("s").strings(),
                it.optJSONArray("m").strings(), it.optJSONArray("h").strings(),
            )
        }
        val queries = ManifestQueries(
            packages = optJSONArray("qp").strings(),
            intents = intents,
            providers = optJSONArray("qprov").strings(),
            error = if (isNull("qerr")) null else optString("qerr"),
        )
        return Entry(
            lastUpdate = getLong("lu"),
            queries = queries,
            manifestTrackers = optJSONArray("mt").trackers(),
            codeTrackers = if (isNull("ct")) null else optJSONArray("ct").trackers(),
            codeScanError = if (isNull("cerr")) null else optString("cerr"),
        )
    }

    private fun JSONArray?.strings(): List<String> =
        if (this == null) emptyList() else (0 until length()).map { getString(it) }

    private fun JSONArray?.objects(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }

    private fun JSONArray?.trackers(): List<TrackerSdk> =
        objects().map { TrackerSdk(it.getString("n"), it.optJSONArray("c").strings()) }
}
