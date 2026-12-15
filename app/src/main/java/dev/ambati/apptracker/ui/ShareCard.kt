package dev.ambati.apptracker.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import dev.ambati.apptracker.model.AppReport
import dev.ambati.apptracker.scan.AppSummary
import dev.ambati.apptracker.scan.SummaryLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

fun SummaryLine.Kind.icon(): ImageVector = when (this) {
    SummaryLine.Kind.SEES_APPS -> Icons.AutoMirrored.Filled.List
    SummaryLine.Kind.CHECKS_APPS -> Icons.Filled.Search
    SummaryLine.Kind.TRACKERS -> Icons.AutoMirrored.Filled.Send
    SummaryLine.Kind.ACCESS -> Icons.Filled.Lock
    SummaryLine.Kind.SPECIAL_ACCESS -> Icons.Filled.Warning
    SummaryLine.Kind.SOURCE -> Icons.Filled.Info
    SummaryLine.Kind.CLEAN -> Icons.Filled.CheckCircle
    SummaryLine.Kind.WATCHED -> Icons.Filled.Person
}

@Composable
fun SummaryRow(line: SummaryLine, iconTint: Color, titleColor: Color, detailColor: Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
        Icon(line.kind.icon(), contentDescription = null, tint = iconTint, modifier = Modifier.padding(top = 1.dp).size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(line.title, color = titleColor, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge)
            line.detail?.let { Text(it, color = detailColor, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

// The card is an image that leaves the app, so its colours never follow the phone's theme.
private val CardTop = Color(0xFF1E3A5F)
private val CardBottom = Color(0xFF12253F)
private val CardMint = Color(0xFF3DDC97)
private val CardSoft = Color(0xFFC3D2E4)

/** Width the shared picture is laid out at. */
val CARD_WIDTH = 360.dp

const val PROJECT_URL = "github.com/venki0552/android-app-tracker"

/**
 * What one app can learn, as a picture to post. It only states facts about the app that
 * are the same for everyone who has it: nothing about this phone, what else is installed,
 * or which permissions its owner allowed.
 */
@Composable
fun ShareCard(report: AppReport, modifier: Modifier = Modifier) {
    val lines = AppSummary.lines(report, forSharing = true)
    Column(
        modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(CardTop, CardBottom)))
            .padding(horizontal = 20.dp, vertical = 22.dp),
    ) {
        Text(
            "WHAT THIS APP CAN SEE", color = CardMint, fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelSmall, letterSpacing = 1.5.sp,
        )
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(report.packageName, 52.dp, report.label, sharp = true)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    report.label, color = Color.White, fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    report.packageName, color = CardSoft, fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        lines.forEach { SummaryRow(it, iconTint = CardMint, titleColor = Color.White, detailColor = CardSoft) }
        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = Color.White.copy(alpha = 0.18f))
        Spacer(Modifier.height(12.dp))
        Text(
            "Read from the app itself, on the phone. Nothing was uploaded.",
            color = CardSoft, style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Android App Tracker · free and open source", color = Color.White,
            fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall,
        )
        Text(PROJECT_URL, color = CardMint, style = MaterialTheme.typography.bodySmall)
    }
}

/** Shows the card and hands it to the share sheet as a PNG. */
@Composable
fun ShareCardDialog(report: AppReport, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    var failed by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), tonalElevation = 6.dp) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                Text("Share what ${report.label} can see", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "The picture only has facts about the app. Nothing about you, your phone or your other apps.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val shrink = (maxWidth / CARD_WIDTH).coerceAtMost(1f)
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(16.dp))
                            // The picture always has the same width, whatever the dialog allows;
                            // only this preview of it is scaled down to fit.
                            .layout { measurable, _ ->
                                val w = CARD_WIDTH.roundToPx()
                                val card = measurable.measure(Constraints(minWidth = w, maxWidth = w))
                                layout((card.width * shrink).roundToInt(), (card.height * shrink).roundToInt()) {
                                    card.placeWithLayer(0, 0) {
                                        scaleX = shrink
                                        scaleY = shrink
                                        transformOrigin = TransformOrigin(0f, 0f)
                                    }
                                }
                            }
                            .drawWithContent {
                                // Draw into a layer we can turn into a bitmap, then show that layer.
                                layer.record { this@drawWithContent.drawContent() }
                                drawLayer(layer)
                            }
                    ) { ShareCard(report) }
                }
                if (failed) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Couldn't create the picture. Please try again.",
                        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = {
                        scope.launch {
                            val sent = runCatching {
                                ShareImage.send(context, layer.toImageBitmap().asAndroidBitmap(), report.label)
                            }.isSuccess
                            if (sent) onDismiss() else failed = true
                        }
                    }) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Share picture")
                    }
                }
            }
        }
    }
}

/** Writes the card to the app's private cache and offers that one file to the share sheet. */
object ShareImage {
    /** Must match res/xml/share_paths.xml. */
    private const val DIR = "shared"

    suspend fun send(context: Context, card: Bitmap, appLabel: String) {
        val file = withContext(Dispatchers.IO) { write(File(context.cacheDir, DIR), card) }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".share", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, "What $appLabel can see on a phone. Checked with Android App Tracker (free, open source): https://$PROJECT_URL")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newUri(context.contentResolver, "App Tracker card", uri)
        context.startActivity(Intent.createChooser(send, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Keeps only the newest card on disk. */
    private fun write(dir: File, card: Bitmap): File {
        dir.mkdirs()
        dir.listFiles()?.forEach { it.delete() }
        // A bitmap that lives on the GPU can't be encoded directly.
        val pixels = if (card.config == Bitmap.Config.HARDWARE) card.copy(Bitmap.Config.ARGB_8888, false) else card
        val file = File(dir, "app-tracker-${System.currentTimeMillis()}.png")
        file.outputStream().use { check(pixels.compress(Bitmap.CompressFormat.PNG, 100, it)) { "PNG encoding failed" } }
        return file
    }
}
