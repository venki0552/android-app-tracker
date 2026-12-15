package dev.ambati.apptracker.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.ambati.apptracker.model.AppReport
import dev.ambati.apptracker.model.Concern
import dev.ambati.apptracker.model.Severity
import dev.ambati.apptracker.scan.AppSummary
import dev.ambati.apptracker.scan.PackageCategories
import dev.ambati.apptracker.scan.SpecialAccessReader

/**
 * One app's page. The short version comes first: a verdict, a handful of plain lines that
 * cover everything the app can learn, and the concerns that matter. Every list behind those
 * numbers stays one tap away under "Show full details".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    report: AppReport,
    installed: Map<String, AppReport>,
    watchedBy: List<String>,
    onBack: () -> Unit,
    onOpenApp: (String) -> Unit,
    onAcknowledge: (titles: List<String>, ok: Boolean) -> Unit = { _, _ -> },
    initialDetailsOpen: Boolean = false,
    listState: LazyListState = rememberLazyListState(),
) {
    val context = LocalContext.current
    var detailsOpen by rememberSaveable(report.packageName) { mutableStateOf(initialDetailsOpen) }
    var acceptedOpen by rememberSaveable(report.packageName) { mutableStateOf(false) }
    var expanded by rememberSaveable(report.packageName) { mutableStateOf<String?>(null) }
    var allConcerns by rememberSaveable(report.packageName) { mutableStateOf(false) }
    var sharing by remember(report.packageName) { mutableStateOf(false) }

    val main = report.openConcerns.filter { it.severity != Severity.LOW }
    val minor = report.openConcerns.filter { it.severity == Severity.LOW }
    val accepted = report.okConcerns
    val onPhone = report.queries.packages.count { it in installed }

    if (sharing) ShareCardDialog(report, onDismiss = { sharing = false })

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(report.label) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { sharing = true }) {
                        Icon(Icons.Filled.Share, contentDescription = "Share what this app tracks")
                    }
                },
            )
        },
    ) { pad ->
        LazyColumn(Modifier.padding(pad), state = listState) {
            item { Header(report) }
            item { Verdict(report) }
            item {
                SummaryCard(
                    AppSummary.lines(
                        report,
                        installedCount = onPhone.takeIf { report.queries.packages.isNotEmpty() },
                        watchedBy = watchedBy.map { installed[it]?.label ?: it },
                    )
                )
            }
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(onClick = { sharing = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Share")
                    }
                    OutlinedButton(
                        onClick = {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${report.packageName}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("Manage in Settings") }
                }
            }

            if (main.isNotEmpty()) {
                section("What to know (${main.size})")
                item { Hint("Tap one to see why. Mark what you are fine with and it stops counting.") }
                // The worst ones first; a long list would bury everything below it.
                val shown = if (allConcerns || main.size <= SHORT_LIST + 1) main else main.take(SHORT_LIST)
                shown.forEach { c ->
                    item(key = "open:" + c.title) {
                        ConcernRow(
                            c, open = expanded == c.title,
                            onToggle = { expanded = if (expanded == c.title) null else c.title },
                            onOk = { expanded = null; onAcknowledge(listOf(c.title), true) },
                        )
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                        if (shown.size < main.size) {
                            TextButton(onClick = { allConcerns = true }) { Text("Show ${main.size - shown.size} more") }
                        }
                        Spacer(Modifier.weight(1f))
                        if (main.size > 1) {
                            TextButton(onClick = { expanded = null; onAcknowledge(main.map { it.title }, true) }) {
                                Text("I'm OK with all ${main.size}")
                            }
                        }
                    }
                }
            }

            if (accepted.isNotEmpty()) {
                item {
                    Toggle("Marked OK by you (${accepted.size})", acceptedOpen) { acceptedOpen = !acceptedOpen }
                }
                if (acceptedOpen) {
                    item { Hint("These no longer count towards this app's risk score. They come back if the app changes.") }
                    accepted.forEach { c ->
                        item(key = "ok:" + c.title) {
                            Row(
                                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(c.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                TextButton(onClick = { onAcknowledge(listOf(c.title), false) }) { Text("Undo") }
                            }
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = { detailsOpen = !detailsOpen },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                ) {
                    Text(if (detailsOpen) "Hide full details" else "Show full details")
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        if (detailsOpen) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                        contentDescription = null, modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (detailsOpen) fullDetails(
                report, installed, watchedBy, minor, onPhone, onOpenApp,
                onOk = { onAcknowledge(listOf(it), true) },
                openSettings = { action ->
                    runCatching { context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                },
            )
            item { Spacer(Modifier.height(32.dp)) }
        }
    }
}

/** How many concerns the page lists before "Show more". */
private const val SHORT_LIST = 3

/** Every list behind the short version. */
private fun LazyListScope.fullDetails(
    report: AppReport,
    installed: Map<String, AppReport>,
    watchedBy: List<String>,
    minor: List<Concern>,
    onPhone: Int,
    onOpenApp: (String) -> Unit,
    onOk: (String) -> Unit,
    openSettings: (String) -> Unit,
) {
    section("About this install")
    item {
        Column {
            Body("Version ${report.versionName ?: report.versionCode} · targets API ${report.targetSdk}")
            Body("Installed ${formatDate(report.firstInstallTime)}")
            Body("Updated ${formatDate(report.lastUpdateTime)}")
            Body("Source: ${report.installer ?: "unknown"}" + if (report.isSystem) " · system app" else "")
        }
    }

    if (minor.isNotEmpty()) {
        section("Smaller notes (${minor.size})")
        minor.forEach { c ->
            item(key = "minor:" + c.title) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(c.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                        Text(c.detail, style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = { onOk(c.title) }) { Text("OK") }
                }
            }
        }
    }

    if (report.specialAccess.isNotEmpty()) {
        section("Special access that is ON")
        report.specialAccess.forEach { sa ->
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(sa.label, fontWeight = FontWeight.SemiBold)
                        Text(sa.explain, style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedButton(onClick = { openSettings(SpecialAccessReader.settingsAction(sa)) }) { Text("Review") }
                }
            }
        }
    }

    val granted = report.permissions.filter { it.granted && it.dangerous }
    if (granted.isNotEmpty()) {
        section("Sensitive permissions allowed (${granted.size})")
        granted.forEach { p -> item { Body("✓ ${p.friendlyName}") } }
    }

    // App discovery
    val q = report.queries
    val discovers = q.packages.isNotEmpty() || report.requestsQueryAllPackages ||
        q.hasBroadLauncherQuery || q.error != null
    if (discovers) section("Apps it checks for (${q.packages.size})")
    if (report.requestsQueryAllPackages) item { Body("⚠ Has QUERY_ALL_PACKAGES — can list every app you have.") }
    if (q.hasBroadLauncherQuery) item { Body("⚠ Queries the launcher intent — can see every app with an icon.") }
    if (q.error != null) item { Body("Couldn't read manifest: ${q.error}") }
    if (q.packages.isNotEmpty()) {
        item { Body("$onPhone of these are installed on your phone — this app can know that.") }
        PackageCategories.breakdown(q.packages).forEach { (cat, pkgs) ->
            item { CategoryGroup(cat, pkgs, installed, onOpenApp) }
        }
    }
    if (q.intents.isNotEmpty()) {
        section("App types it looks for (${q.intents.size})")
        q.intents.forEach { item { Body("• " + it.describe(), mono = true) } }
    }
    if (q.providers.isNotEmpty()) {
        section("Data providers it looks for (${q.providers.size})")
        q.providers.forEach { item { Body("• $it", mono = true) } }
    }

    if (watchedBy.isNotEmpty()) {
        section("Apps that check whether you have ${report.label} (${watchedBy.size})")
        watchedBy.forEach { w ->
            item {
                Text(
                    "• " + (installed[w]?.label ?: w),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenApp(w) }
                        .padding(horizontal = 16.dp, vertical = 3.dp),
                )
            }
        }
    }

    section("Trackers in this app (${report.trackers.size})")
    item {
        val note = when {
            report.codeScanError != null ->
                "Code scan incomplete: ${report.codeScanError}. Some trackers may be missing from this list."
            report.codeScanned -> "Found in the app's code using the Exodus Privacy tracker list."
            report.isSystem -> "Pre-installed app: code scan skipped. Showing SDKs declared in its manifest."
            else -> "Code scan pending (runs while App Tracker is open). Showing SDKs declared in its manifest."
        }
        Hint(note)
    }
    if (report.trackers.isEmpty()) item { Body(if (report.codeScanned) "No known trackers found." else "None declared.") }
    report.trackers.forEach { t ->
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(t.name, Modifier.weight(1f))
                t.categories.take(2).forEach { c ->
                    Spacer(Modifier.width(4.dp))
                    Pill(c, trackerColor(c))
                }
            }
        }
    }

    if (report.permissions.isNotEmpty()) {
        item { AllPermissions(report) }
    }
}

private fun LazyListScope.section(title: String) {
    item {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 6.dp),
        )
    }
}

@Composable
private fun Body(text: String, mono: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        fontFamily = if (mono) FontFamily.Monospace else null,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
    )
}

@Composable
private fun Hint(text: String) {
    Text(
        text, style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
    )
}

@Composable
private fun Toggle(title: String, open: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Icon(
            if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            contentDescription = if (open) "Collapse" else "Expand",
        )
    }
}

@Composable
private fun Header(r: AppReport) {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        AppIcon(r.packageName, 44.dp, r.label)
        Spacer(Modifier.width(14.dp))
        Column {
            Text(r.packageName, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
            Text(
                "Version ${r.versionName ?: r.versionCode}" + if (r.isSystem) " · system app" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The short version: one line per thing the app can learn. */
@Composable
private fun SummaryCard(lines: List<dev.ambati.apptracker.scan.SummaryLine>) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
    ) {
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 6.dp)) {
            Text(
                "IN SHORT", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            lines.forEach { line ->
                SummaryRow(
                    line,
                    iconTint = if (line.kind == dev.ambati.apptracker.scan.SummaryLine.Kind.CLEAN) SafeGreen else MaterialTheme.colorScheme.primary,
                    titleColor = MaterialTheme.colorScheme.onSurface,
                    detailColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** One concern on one line; tap for the explanation and the "I'm OK with this" button. */
@Composable
private fun ConcernRow(c: Concern, open: Boolean, onToggle: () -> Unit, onOk: () -> Unit) {
    Card(
        onClick = onToggle,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp),
        colors = CardDefaults.cardColors(containerColor = c.severity.color().copy(alpha = 0.10f)),
    ) {
        Column(Modifier.padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = if (open) 2.dp else 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pill(c.severity.label, c.severity.color())
                Spacer(Modifier.width(8.dp))
                Text(c.title, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Icon(
                    if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = if (open) "Hide explanation" else "Show explanation",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (open) {
                Spacer(Modifier.height(6.dp))
                Text(c.detail, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(end = 4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onOk) { Text("I'm OK with this") }
                }
            }
        }
    }
}

@Composable
private fun CategoryGroup(
    cat: PackageCategories.Category,
    pkgs: List<String>,
    installed: Map<String, AppReport>,
    onOpenApp: (String) -> Unit,
) {
    var open by remember { mutableStateOf(cat.sensitive && pkgs.size <= 15) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(
            Modifier.fillMaxWidth().clickable { open = !open },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                (if (open) "▾ " else "▸ ") + cat.label,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            val here = pkgs.count { it in installed }
            if (here > 0) Pill("$here on phone", if (cat.sensitive) MediumAmber else InfoBlue)
            Spacer(Modifier.width(6.dp))
            Text("${pkgs.size}")
        }
        if (open) {
            pkgs.sortedByDescending { it in installed }.forEach { p ->
                val app = installed[p]
                Text(
                    if (app != null) "✓ ${app.label}  ($p)" else "   $p",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = if (app != null) FontWeight.Bold else null,
                    modifier = Modifier.padding(start = 12.dp, top = 2.dp)
                        .clickable(enabled = app != null) { onOpenApp(p) },
                )
            }
        }
    }
}

@Composable
private fun Verdict(r: AppReport) {
    val high = r.openConcerns.count { it.severity == Severity.HIGH }
    val med = r.openConcerns.count { it.severity == Severity.MEDIUM }
    val ok = r.okConcerns.size
    val okNote = if (ok > 0) " · $ok marked OK by you" else ""
    val (color, title, sub) = when {
        high > 0 -> Triple(HighRed, "High risk", "$high high" + (if (med > 0) " · $med medium" else "") + okNote)
        med > 0 -> Triple(MediumAmber, "Worth a look", "$med medium ${if (med == 1) "concern" else "concerns"}" + okNote)
        ok > 0 -> Triple(SafeGreen, "Nothing left to review", "You marked $ok ${if (ok == 1) "concern" else "concerns"} as OK")
        else -> Triple(SafeGreen, "Looks clean", "No sensitive access, app checks or trackers found")
    }
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.14f)),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = color)
                Text(sub, style = MaterialTheme.typography.bodySmall)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${r.score}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = color)
                Text("risk score", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun AllPermissions(r: AppReport) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Text(
            (if (open) "▾ " else "▸ ") + "All requested permissions (${r.permissions.size})",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        if (open) r.permissions.forEach { p ->
            Body((if (p.granted) "✓ " else "✗ ") + p.name.removePrefix("android.permission."), mono = true)
        }
    }
}

private fun trackerColor(category: String) = when (category) {
    "Advertisement", "Profiling", "Location", "Identification" -> MediumAmber
    "Crash reporting" -> SafeGreen
    else -> InfoBlue
}
