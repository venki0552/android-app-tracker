package dev.ambati.apptracker.scan

import dev.ambati.apptracker.model.AppReport
import dev.ambati.apptracker.scan.SummaryLine.Kind

/** One plain sentence about an app, with an optional second line of specifics. */
data class SummaryLine(val kind: Kind, val title: String, val detail: String? = null) {
    enum class Kind { SEES_APPS, CHECKS_APPS, TRACKERS, ACCESS, SPECIAL_ACCESS, SOURCE, CLEAN, WATCHED }
}

/**
 * The short version of an app's page: everything it can learn about you in a handful of
 * lines. The full lists stay behind "Show full details".
 */
object AppSummary {

    /**
     * @param installedCount how many of the apps it checks for are on this phone, when known.
     * @param watchedBy names of the other apps on this phone that check for this one.
     * @param forSharing leave out everything that describes this phone or its owner (what is
     *   installed, what was allowed), so the result is safe to post: only facts about the app.
     */
    fun lines(
        r: AppReport,
        installedCount: Int? = null,
        forSharing: Boolean = false,
        watchedBy: List<String> = emptyList(),
    ): List<SummaryLine> {
        val out = mutableListOf<SummaryLine>()
        val q = r.queries

        if (r.requestsQueryAllPackages || q.hasBroadLauncherQuery) {
            out += SummaryLine(Kind.SEES_APPS, if (forSharing) "Can see every app on the phone" else "Can see every app on your phone")
        }

        if (q.packages.isNotEmpty()) {
            val sensitive = PackageCategories.breakdown(q.packages)
                .filterKeys { it.sensitive }
                .map { (category, apps) -> "${apps.size} ${category.label.lowercase()}" }
            val detail = listOfNotNull(
                if (sensitive.isEmpty()) null
                else "Including " + sensitive.take(3).joinToString(", ") + if (sensitive.size > 3) " and more" else "",
                if (forSharing || installedCount == null) null
                else when (installedCount) {
                    0 -> "None of them are on your phone"
                    1 -> "1 is on your phone"
                    else -> "$installedCount are on your phone"
                },
            ).joinToString(" · ").ifEmpty { null }
            out += SummaryLine(Kind.CHECKS_APPS, "Checks for ${count(q.packages.size, "specific app")}", detail)
        }

        if (r.trackers.isNotEmpty()) {
            out += SummaryLine(Kind.TRACKERS, "${count(r.trackers.size, "tracker")} built in", shortList(r.trackers.map { it.name }))
        }

        val sensitivePermissions = r.permissions
            .mapNotNull { p -> PermissionCatalog.info(p.name)?.takeIf { it.severity != null }?.let { p to it } }
            .filter { (p, _) -> forSharing || p.granted }
            .sortedBy { (_, info) -> info.severity!!.ordinal }
            .map { (_, info) -> info.friendly }
        if (sensitivePermissions.isNotEmpty()) {
            val n = count(sensitivePermissions.size, "sensitive permission")
            out += SummaryLine(Kind.ACCESS, if (forSharing) "Asks for $n" else "$n allowed", shortList(sensitivePermissions))
        }

        if (!forSharing) {
            if (r.specialAccess.isNotEmpty()) {
                val n = r.specialAccess.size
                out += SummaryLine(
                    Kind.SPECIAL_ACCESS,
                    "$n ${if (n == 1) "kind" else "kinds"} of special access switched on",
                    r.specialAccess.sortedBy { it.ordinal }.joinToString(", ") { it.label.removeSuffix(" ON") },
                )
            }
            if (r.concerns.any { it.title == RiskEngine.NOT_FROM_A_STORE }) {
                out += SummaryLine(Kind.SOURCE, RiskEngine.NOT_FROM_A_STORE, r.installer?.let { "Installed by $it" })
            }
        }

        if (out.isEmpty()) {
            val pending = !r.codeScanned && !r.isSystem
            out += SummaryLine(
                Kind.CLEAN, "Nothing to report",
                "No app checks, trackers or sensitive access found" + if (pending) " so far. Its code has not been scanned yet." else ".",
            )
        }
        if (!forSharing && watchedBy.isNotEmpty()) {
            val n = watchedBy.size
            out += SummaryLine(
                Kind.WATCHED,
                "$n of your apps ${if (n == 1) "checks" else "check"} whether you have it",
                shortList(watchedBy),
            )
        }
        return out
    }

    private fun count(n: Int, noun: String) = "$n $noun" + if (n == 1) "" else "s"

    /** "A, B, C and 4 more" */
    private fun shortList(items: List<String>, max: Int = 3): String =
        items.take(max).joinToString(", ") + if (items.size > max) " and ${items.size - max} more" else ""
}
