package dev.ambati.apptracker.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.ambati.apptracker.model.AppReport
import dev.ambati.apptracker.model.Concern
import dev.ambati.apptracker.scan.PackageCategories
import dev.ambati.apptracker.scan.SpecialAccessReader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    report: AppReport,
    installed: Map<String, AppReport>,
    watchedBy: List<String>,
    onBack: () -> Unit,
    onOpenApp: (String) -> Unit,
) {
    val context = LocalContext.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(report.label) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { pad ->
        LazyColumn(Modifier.padding(pad)) {
            item { Header(report) }
            item { Verdict(report) }
            item {
                Row(Modifier.padding(horizontal = 16.dp)) {
                    Button(onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${report.packageName}"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }) { Text("Manage in Settings") }
                }
            }

            if (report.concerns.isNotEmpty()) section("What to know (${report.concerns.size})")
            report.concerns.forEach { c -> item { ConcernCard(c) } }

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
                            OutlinedButton(onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(SpecialAccessReader.settingsAction(sa)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            }) { Text("Review") }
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
                val onPhone = q.packages.count { it in installed }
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
                Text(
                    note, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                )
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
            item { Spacer(Modifier.height(32.dp)) }
        }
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
private fun Header(r: AppReport) {
    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        AppIcon(r.packageName, 56.dp, r.label)
        Spacer(Modifier.width(16.dp))
        Column {
            Text(r.packageName, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
            Text("Version ${r.versionName ?: r.versionCode} · targets API ${r.targetSdk}", style = MaterialTheme.typography.bodySmall)
            Text("Installed ${formatDate(r.firstInstallTime)}", style = MaterialTheme.typography.bodySmall)
            Text("Updated ${formatDate(r.lastUpdateTime)}", style = MaterialTheme.typography.bodySmall)
            Text(
                "Source: ${r.installer ?: "unknown"}" + if (r.isSystem) " · system app" else "",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun ConcernCard(c: Concern) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = c.severity.color().copy(alpha = 0.10f)),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pill(c.severity.label, c.severity.color())
                Spacer(Modifier.width(8.dp))
                Text(c.title, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(4.dp))
            Text(c.detail, style = MaterialTheme.typography.bodySmall)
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
    val high = r.concerns.count { it.severity == dev.ambati.apptracker.model.Severity.HIGH }
    val med = r.concerns.count { it.severity == dev.ambati.apptracker.model.Severity.MEDIUM }
    val (color, title, sub) = when {
        high > 0 -> Triple(HighRed, "High risk", "$high high · $med medium concerns")
        med > 0 -> Triple(MediumAmber, "Worth a look", "$med medium concerns")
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
