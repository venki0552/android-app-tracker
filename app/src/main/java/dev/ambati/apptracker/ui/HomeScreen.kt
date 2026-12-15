package dev.ambati.apptracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.ambati.apptracker.model.AppReport
import dev.ambati.apptracker.model.ChangeEvent
import dev.ambati.apptracker.model.ScanResult
import dev.ambati.apptracker.model.Severity
import java.util.Calendar

/** Shortcut filters behind the summary numbers. */
enum class QuickFilter(val label: String, val matches: (AppReport) -> Boolean) {
    HIGH_RISK("High-risk apps", { it.topSeverity == Severity.HIGH }),
    SEES_ALL("Can see all your apps", { it.requestsQueryAllPackages || it.queries.hasBroadLauncherQuery }),
    CHECKS("Check for specific apps", { it.queries.packages.isNotEmpty() }),
    SPECIAL("Have special access", { it.specialAccess.isNotEmpty() }),
}

fun plural(n: Int, one: String, many: String = one + "s") = "$n ${if (n == 1) one else many}"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    result: ScanResult?,
    events: List<ChangeEvent>,
    scanning: Boolean,
    onRefresh: () -> Unit,
    onOpenApp: (String) -> Unit,
    initialTab: Int = 0,
    now: Long = System.currentTimeMillis(),
    codeProgress: Pair<Int, Int>? = null,
    alertsOff: Boolean = false,
    onEnableAlerts: () -> Unit = {},
    onShare: () -> Unit = {},
) {
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    var quick by rememberSaveable { mutableStateOf<QuickFilter?>(null) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("App Tracker", fontWeight = FontWeight.SemiBold)
                        Text(
                            when {
                                codeProgress != null -> "Scanning app code ${codeProgress.first}/${codeProgress.second}…"
                                result != null -> "${plural(result.reports.size, "app")} · scanned ${formatDate(result.scannedAt)}"
                                else -> "First scan in progress…"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onShare, enabled = result != null) {
                        Icon(Icons.Default.Share, contentDescription = "Share report")
                    }
                    IconButton(onClick = onRefresh, enabled = !scanning) {
                        Icon(Icons.Default.Refresh, contentDescription = "Scan again")
                    }
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            when {
                codeProgress != null && codeProgress.second > 0 -> LinearProgressIndicator(
                    progress = { codeProgress.first.toFloat() / codeProgress.second },
                    modifier = Modifier.fillMaxWidth(),
                )
                scanning -> LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            if (result == null) {
                FirstScan()
                return@Column
            }
            if (alertsOff) AlertsOffBanner(onEnableAlerts)
            SummaryRow(result) { f -> quick = f; tab = 0 }
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Apps") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Access") })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Watching") })
                Tab(selected = tab == 3, onClick = { tab = 3 }, text = { Text("Changes") })
            }
            when (tab) {
                0 -> AppsTab(result, quick, onClearQuick = { quick = null }, onOpenApp)
                1 -> AccessTab(result, onOpenApp)
                2 -> WatchingTab(result, onOpenApp)
                else -> ChangesTab(events, onOpenApp, now)
            }
        }
    }
}

@Composable
private fun FirstScan() {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(16.dp))
        Text("Reading every app's manifest…", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "Everything stays on this phone. The app has no internet permission.",
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun AlertsOffBanner(onEnable: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp),
    ) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Notifications, null, Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                "Alerts are off — you won't hear about new apps or permissions.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onEnable) { Text("Turn on") }
        }
    }
}

@Composable
private fun SummaryRow(r: ScanResult, onPick: (QuickFilter) -> Unit) {
    val user = r.reports.filter { !it.isSystem }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Stat(user.count(QuickFilter.HIGH_RISK.matches), "high risk", HighRed, Modifier.weight(1f)) { onPick(QuickFilter.HIGH_RISK) }
        Stat(user.count(QuickFilter.SEES_ALL.matches), "see all apps", MediumAmber, Modifier.weight(1f)) { onPick(QuickFilter.SEES_ALL) }
        Stat(user.count(QuickFilter.CHECKS.matches), "check apps", MediumAmber, Modifier.weight(1f)) { onPick(QuickFilter.CHECKS) }
        Stat(user.count(QuickFilter.SPECIAL.matches), "special access", HighRed, Modifier.weight(1f)) { onPick(QuickFilter.SPECIAL) }
    }
}

@Composable
private fun Stat(value: Int, label: String, accent: Color, modifier: Modifier, onClick: () -> Unit) {
    val color = if (value == 0) SafeGreen else accent
    Surface(
        modifier = modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick),
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$value", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
private fun AppsTab(
    result: ScanResult,
    quick: QuickFilter?,
    onClearQuick: () -> Unit,
    onOpenApp: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var hideSystem by rememberSaveable { mutableStateOf(true) }
    var concernsOnly by rememberSaveable { mutableStateOf(false) }

    val list = remember(result, query, hideSystem, concernsOnly, quick) {
        result.reports
            .filter { !hideSystem || !it.isSystem }
            .filter { !concernsOnly || it.openConcerns.any { c -> c.severity != Severity.LOW } }
            .filter { quick == null || quick.matches(it) }
            .filter { query.isBlank() || it.label.contains(query, true) || it.packageName.contains(query, true) }
    }

    LazyColumn {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                placeholder = { Text("Search apps") },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        item {
            Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (quick != null) {
                    FilterChip(
                        selected = true, onClick = onClearQuick, label = { Text(quick.label) },
                        trailingIcon = { Icon(Icons.Default.Close, "Clear filter", Modifier.size(16.dp)) },
                    )
                }
                FilterChip(selected = hideSystem, onClick = { hideSystem = !hideSystem }, label = { Text("Hide system") })
                FilterChip(selected = concernsOnly, onClick = { concernsOnly = !concernsOnly }, label = { Text("Concerns only") })
            }
        }
        if (list.isEmpty()) item { Text("No apps match.", Modifier.padding(16.dp)) }
        items(list, key = { it.packageName }) { r -> AppRow(r) { onOpenApp(r.packageName) } }
    }
}

@Composable
private fun AppRow(r: AppReport, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(r.packageName, label = r.label)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(r.label, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val summary = buildList {
                if (r.specialAccess.isNotEmpty()) add(plural(r.specialAccess.size, "special access", "special accesses"))
                if (r.requestsQueryAllPackages || r.queries.hasBroadLauncherQuery) add("sees all apps")
                else if (r.queries.packages.isNotEmpty()) add("checks ${plural(r.queries.packages.size, "app")}")
                if (r.grantedDangerous.isNotEmpty()) add(plural(r.grantedDangerous.size, "permission"))
                if (r.trackers.isNotEmpty()) add(plural(r.trackers.size, "tracker"))
            }.joinToString(" · ").ifEmpty { r.packageName }
            Text(
                summary, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        val high = r.openConcerns.count { it.severity == Severity.HIGH }
        val med = r.openConcerns.count { it.severity == Severity.MEDIUM }
        when {
            high > 0 -> Pill("$high high", Severity.HIGH.color())
            med > 0 -> Pill("$med medium", Severity.MEDIUM.color())
            else -> Pill("OK", SafeGreen)
        }
    }
    HorizontalDivider(Modifier.padding(start = 68.dp))
}

@Composable
private fun WatchingTab(result: ScanResult, onOpenApp: (String) -> Unit) {
    val reports = result.reports.associateBy { it.packageName }
    val rows = result.watchedBy.entries.sortedByDescending { it.value.size }
    var expanded by remember { mutableStateOf<String?>(null) }

    LazyColumn {
        item {
            Text(
                "Apps on your phone that other apps check for. Being on these lists lets those apps learn that you use them.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
        if (rows.isEmpty()) item { Text("No installed app is on another app's list.", Modifier.padding(16.dp)) }
        items(rows, key = { it.key }) { (pkg, watchers) ->
            val names = watchers.map { reports[it]?.label ?: it }.sortedBy { it.lowercase() }
            Column(
                Modifier.fillMaxWidth()
                    .clickable { expanded = if (expanded == pkg) null else pkg }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(pkg, 36.dp, reports[pkg]?.label)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(reports[pkg]?.label ?: pkg, fontWeight = FontWeight.SemiBold)
                        Text(
                            names.take(2).joinToString(", ") + if (names.size > 2) " +${names.size - 2} more" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Pill(
                        "${watchers.size} watching",
                        when {
                            watchers.size >= 5 -> Severity.HIGH.color()
                            watchers.size >= 2 -> Severity.MEDIUM.color()
                            else -> InfoBlue
                        },
                    )
                }
                if (expanded == pkg) {
                    Spacer(Modifier.height(6.dp))
                    watchers.sortedBy { reports[it]?.label?.lowercase() ?: it }.forEach { wPkg ->
                        Text(
                            "• " + (reports[wPkg]?.label ?: wPkg),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(start = 48.dp, top = 4.dp).clickable { onOpenApp(wPkg) },
                        )
                    }
                }
            }
            HorizontalDivider(Modifier.padding(start = 64.dp))
        }
    }
}

private fun ChangeEvent.Type.color(): Color = when (this) {
    ChangeEvent.Type.INSTALLED, ChangeEvent.Type.SPECIAL_ACCESS_ON -> HighRed
    ChangeEvent.Type.PERMISSION_GRANTED, ChangeEvent.Type.QUERIES_CHANGED -> MediumAmber
    ChangeEvent.Type.PERMISSION_REVOKED, ChangeEvent.Type.SPECIAL_ACCESS_OFF, ChangeEvent.Type.REMOVED -> SafeGreen
    else -> InfoBlue
}

private fun dayLabel(ts: Long, now: Long = System.currentTimeMillis()): String {
    fun dayIndex(t: Long) = Calendar.getInstance().apply { timeInMillis = t }.let {
        it.get(Calendar.YEAR) * 400 + it.get(Calendar.DAY_OF_YEAR)
    }
    return when (dayIndex(now) - dayIndex(ts)) {
        0 -> "Today"
        1 -> "Yesterday"
        else -> java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(ts))
    }
}

@Composable
private fun ChangesTab(events: List<ChangeEvent>, onOpenApp: (String) -> Unit, now: Long = System.currentTimeMillis()) {
    if (events.isEmpty()) {
        Text("No changes yet. New installs, updates and permission changes will appear here.", Modifier.padding(16.dp))
        return
    }
    val grouped = events.groupBy { dayLabel(it.timestamp, now) }
    LazyColumn {
        grouped.forEach { (day, list) ->
            item(key = "h-$day") {
                Text(
                    day,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
                )
            }
            items(list) { e ->
                Row(
                    Modifier.fillMaxWidth()
                        .clickable(enabled = e.packageName.isNotEmpty() && e.type != ChangeEvent.Type.REMOVED) {
                            onOpenApp(e.packageName)
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Box(Modifier.padding(top = 6.dp).size(10.dp).clip(CircleShape).background(e.type.color()))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(e.label, fontWeight = FontWeight.SemiBold)
                        Text(
                            e.type.label, style = MaterialTheme.typography.labelMedium, color = e.type.color(),
                        )
                        Text(e.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(e.timestamp)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
