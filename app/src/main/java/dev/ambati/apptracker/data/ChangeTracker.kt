package dev.ambati.apptracker.data

import android.content.Context
import dev.ambati.apptracker.model.AppReport
import dev.ambati.apptracker.model.ChangeEvent
import dev.ambati.apptracker.model.ChangeEvent.Type
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Compares each scan with the previous one and records what changed: new installs,
 * updates, removals, newly granted permissions, special access switched on/off, and
 * changes to an app's `<queries>` list. Stored as small JSON files in app-private storage.
 */
class ChangeTracker(context: Context) {

    private val snapshotFile = File(context.filesDir, "snapshot.json")
    private val eventsFile = File(context.filesDir, "events.json")

    private data class Snap(
        val label: String,
        val versionCode: Long,
        val lastUpdate: Long,
        val granted: Set<String>,
        val special: Set<String>,
        val queryCount: Int,
    )

    /** Returns only the events produced by this diff (already persisted). */
    @Synchronized
    fun diffAndRecord(reports: List<AppReport>): List<ChangeEvent> {
        val now = System.currentTimeMillis()
        val previous = loadSnapshot()
        val current = reports.associate { r ->
            r.packageName to Snap(
                label = r.label,
                versionCode = r.versionCode,
                lastUpdate = r.lastUpdateTime,
                granted = r.permissions.filter { it.granted }.map { it.name }.toSet(),
                special = r.specialAccess.map { it.name }.toSet(),
                queryCount = r.queries.packages.size,
            )
        }
        val byPkg = reports.associateBy { it.packageName }

        val events = mutableListOf<ChangeEvent>()
        if (previous == null) {
            events += ChangeEvent(now, Type.BASELINE, "", "All apps", "Recorded ${current.size} apps as the starting point.")
        } else {
            for ((pkg, cur) in current) {
                val old = previous[pkg]
                if (old == null) {
                    val r = byPkg.getValue(pkg)
                    val worst = r.concerns.take(3).joinToString("; ") { it.title }
                    events += ChangeEvent(
                        now, Type.INSTALLED, pkg, cur.label,
                        if (worst.isEmpty()) "No concerns found." else "${r.concerns.size} concern(s): $worst",
                    )
                    continue
                }
                if (cur.versionCode != old.versionCode || cur.lastUpdate != old.lastUpdate) {
                    events += ChangeEvent(now, Type.UPDATED, pkg, cur.label, "Version ${byPkg[pkg]?.versionName ?: cur.versionCode}")
                }
                (cur.granted - old.granted).forEach {
                    events += ChangeEvent(now, Type.PERMISSION_GRANTED, pkg, cur.label, friendly(it))
                }
                (old.granted - cur.granted).forEach {
                    events += ChangeEvent(now, Type.PERMISSION_REVOKED, pkg, cur.label, friendly(it))
                }
                (cur.special - old.special).forEach {
                    events += ChangeEvent(now, Type.SPECIAL_ACCESS_ON, pkg, cur.label, specialLabel(it))
                }
                (old.special - cur.special).forEach {
                    events += ChangeEvent(now, Type.SPECIAL_ACCESS_OFF, pkg, cur.label, specialLabel(it))
                }
                if (cur.queryCount != old.queryCount) {
                    events += ChangeEvent(
                        now, Type.QUERIES_CHANGED, pkg, cur.label,
                        "Now checks for ${cur.queryCount} apps (was ${old.queryCount}).",
                    )
                }
            }
            for ((pkg, old) in previous) {
                if (pkg !in current) events += ChangeEvent(now, Type.REMOVED, pkg, old.label, "Uninstalled")
            }
        }

        saveSnapshot(current)
        if (events.isNotEmpty()) appendEvents(events)
        return events
    }

    @Synchronized
    fun loadEvents(): List<ChangeEvent> {
        if (!eventsFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(eventsFile.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ChangeEvent(
                    o.getLong("t"),
                    runCatching { Type.valueOf(o.getString("type")) }.getOrDefault(Type.UPDATED),
                    o.optString("pkg"),
                    o.optString("label"),
                    o.optString("detail"),
                )
            }.sortedByDescending { it.timestamp }
        }.getOrDefault(emptyList())
    }

    private fun appendEvents(newEvents: List<ChangeEvent>) {
        val all = (newEvents + loadEvents()).sortedByDescending { it.timestamp }.take(MAX_EVENTS)
        val arr = JSONArray()
        all.forEach { e ->
            arr.put(
                JSONObject()
                    .put("t", e.timestamp).put("type", e.type.name)
                    .put("pkg", e.packageName).put("label", e.label).put("detail", e.detail)
            )
        }
        writeAtomically(eventsFile, arr.toString())
    }

    private fun loadSnapshot(): Map<String, Snap>? {
        if (!snapshotFile.exists()) return null
        return runCatching {
            val o = JSONObject(snapshotFile.readText())
            o.keys().asSequence().associateWith { pkg ->
                val s = o.getJSONObject(pkg)
                Snap(
                    s.optString("label", pkg),
                    s.optLong("vc"),
                    s.optLong("lu"),
                    s.optJSONArray("g").toSet(),
                    s.optJSONArray("s").toSet(),
                    s.optInt("q"),
                )
            }
        }.getOrNull()
    }

    private fun saveSnapshot(map: Map<String, Snap>) {
        val o = JSONObject()
        map.forEach { (pkg, s) ->
            o.put(
                pkg, JSONObject()
                    .put("label", s.label).put("vc", s.versionCode).put("lu", s.lastUpdate)
                    .put("g", JSONArray(s.granted.toList())).put("s", JSONArray(s.special.toList()))
                    .put("q", s.queryCount)
            )
        }
        writeAtomically(snapshotFile, o.toString())
    }

    private fun writeAtomically(target: File, text: String) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(target)) {
            target.writeText(text)
            tmp.delete()
        }
    }

    private fun JSONArray?.toSet(): Set<String> =
        if (this == null) emptySet() else (0 until length()).map { getString(it) }.toSet()

    private fun friendly(perm: String) = dev.ambati.apptracker.scan.PermissionCatalog.friendly(perm)

    private fun specialLabel(name: String) =
        runCatching { dev.ambati.apptracker.model.SpecialAccess.valueOf(name).label }.getOrDefault(name)

    companion object {
        private const val MAX_EVENTS = 500
    }
}
