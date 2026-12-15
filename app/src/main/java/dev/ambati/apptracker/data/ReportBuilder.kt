package dev.ambati.apptracker.data

import dev.ambati.apptracker.model.ScanResult
import dev.ambati.apptracker.model.Severity
import dev.ambati.apptracker.scan.ACCESS_TYPES
import java.text.DateFormat
import java.util.Date

/** Plain-text (Markdown) report for the share sheet. Built on-device; nothing is uploaded. */
object ReportBuilder {

    fun markdown(r: ScanResult, maxApps: Int = 25): String = buildString {
        val user = r.reports.filter { !it.isSystem }
        val high = user.filter { it.topSeverity == Severity.HIGH }
        val medium = user.filter { it.topSeverity == Severity.MEDIUM }

        appendLine("# App Tracker report")
        appendLine("_${DateFormat.getDateTimeInstance().format(Date(r.scannedAt))}_")
        appendLine()
        appendLine("- ${user.size} user apps scanned (${r.reports.size - user.size} system apps)")
        appendLine("- ${high.size} high risk, ${medium.size} worth a look")
        appendLine("- ${user.count { it.requestsQueryAllPackages || it.queries.hasBroadLauncherQuery }} can see all installed apps")
        appendLine("- ${user.count { it.queries.packages.isNotEmpty() }} check for specific apps " +
            "(largest list: ${user.maxOfOrNull { it.queries.packages.size } ?: 0} apps)")
        appendLine("- ${user.sumOf { it.trackers.size }} trackers across ${user.count { it.trackers.isNotEmpty() }} apps")
        appendLine()

        appendLine("## Who can do what")
        ACCESS_TYPES.forEach { t ->
            val apps = user.filter(t.matches)
            if (apps.isNotEmpty()) appendLine("- **${t.title}** (${apps.size}): " + apps.joinToString(", ") { it.label })
        }
        appendLine()

        appendLine("## Apps to review")
        (high + medium).take(maxApps).forEach { a ->
            appendLine("### ${a.label} — ${if (a.topSeverity == Severity.HIGH) "high risk" else "worth a look"} (score ${a.score})")
            appendLine("`${a.packageName}` · source: ${a.installer ?: "unknown"}")
            a.openConcerns.filter { it.severity != Severity.LOW }.forEach { c -> appendLine("- ${c.title}: ${c.detail}") }
            appendLine()
        }
        if (high.size + medium.size > maxApps) appendLine("…and ${high.size + medium.size - maxApps} more.\n")

        val watched = r.watchedBy.entries.sortedByDescending { it.value.size }.take(10)
        if (watched.isNotEmpty()) {
            val labels = r.reports.associate { it.packageName to it.label }
            appendLine("## Your apps that others check for")
            watched.forEach { (pkg, w) -> appendLine("- ${labels[pkg] ?: pkg}: ${w.size} (" + w.joinToString(", ") { labels[it] ?: it } + ")") }
            appendLine()
        }
        appendLine("_Generated on-device by App Tracker. Tracker data: Exodus Privacy (ODbL)._")
    }
}
