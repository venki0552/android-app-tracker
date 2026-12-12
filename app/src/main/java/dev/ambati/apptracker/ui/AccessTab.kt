package dev.ambati.apptracker.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.ambati.apptracker.model.AppReport
import dev.ambati.apptracker.model.ScanResult
import dev.ambati.apptracker.scan.ACCESS_TYPES
import dev.ambati.apptracker.scan.AccessType

@Composable
fun AccessTab(result: ScanResult, onOpenApp: (String) -> Unit) {
    var includeSystem by rememberSaveable { mutableStateOf(false) }
    var expanded by remember { mutableStateOf<String?>(null) }
    val apps = remember(result, includeSystem) { result.reports.filter { includeSystem || !it.isSystem } }
    val rows = remember(apps) {
        ACCESS_TYPES.map { t -> t to apps.filter(t.matches) }
            .sortedWith(compareBy<Pair<AccessType, List<AppReport>>> { it.second.isEmpty() }.thenBy { it.first.severity.ordinal })
    }

    LazyColumn {
        item {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Who can do what on your phone right now.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(start = 4.dp),
                )
                FilterChip(selected = includeSystem, onClick = { includeSystem = !includeSystem }, label = { Text("Include system") })
            }
        }
        items(rows, key = { it.first.title }) { (type, list) ->
            Column(
                Modifier.fillMaxWidth()
                    .clickable(enabled = list.isNotEmpty()) { expanded = if (expanded == type.title) null else type.title }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(type.title, fontWeight = FontWeight.SemiBold)
                        Text(type.why, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(8.dp))
                    if (list.isEmpty()) Pill("None", SafeGreen)
                    else Pill(plural(list.size, "app"), type.severity.color())
                }
                if (expanded == type.title) {
                    list.sortedBy { it.label.lowercase() }.forEach { app ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onOpenApp(app.packageName) }.padding(start = 4.dp, top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIcon(app.packageName, 28.dp, app.label)
                            Spacer(Modifier.width(10.dp))
                            Text(app.label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            HorizontalDivider()
        }
    }
}
