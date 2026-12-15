package dev.ambati.apptracker.ui

import android.content.Context
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import dev.ambati.apptracker.model.Severity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

val HighRed = Color(0xFFD32F2F)
val MediumAmber = Color(0xFFF57C00)
val InfoBlue = Color(0xFF546E7A)
val SafeGreen = Color(0xFF2E7D32)

fun Severity.color(): Color = when (this) {
    Severity.HIGH -> HighRed
    Severity.MEDIUM -> MediumAmber
    Severity.LOW -> InfoBlue
}

private val iconCache = LruCache<String, ImageBitmap>(300)

private fun loadIcon(context: Context, pkg: String, sharp: Boolean): ImageBitmap? {
    if (!sharp) iconCache.get(pkg)?.let { return it }
    val px = if (sharp) 256 else 96
    return runCatching {
        context.packageManager.getApplicationIcon(pkg).toBitmap(px, px).asImageBitmap()
    }.getOrNull()?.also { if (!sharp) iconCache.put(pkg, it) }
}

/** @param sharp load a larger icon (not cached) for something that is exported as an image. */
@Composable
fun AppIcon(pkg: String, size: Dp = 40.dp, label: String? = null, sharp: Boolean = false) {
    val context = LocalContext.current
    var icon by remember(pkg, sharp) { mutableStateOf(iconCache.get(pkg)) }
    LaunchedEffect(pkg, sharp) {
        if (icon == null || sharp) {
            withContext(Dispatchers.IO) { loadIcon(context, pkg, sharp) }?.let { icon = it }
        }
    }
    val bmp = icon
    if (bmp != null) {
        Image(bmp, contentDescription = null, modifier = Modifier.size(size))
    } else {
        // Letter avatar until (or if) the real icon can't be loaded.
        val name = label ?: pkg.substringAfterLast('.')
        val hue = (pkg.hashCode().toUInt() % 360u).toFloat()
        Box(
            Modifier.size(size).clip(RoundedCornerShape(size / 4))
                .background(Color.hsl(hue, 0.45f, 0.45f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                name.firstOrNull()?.uppercase() ?: "?",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.45f).sp,
            )
        }
    }
}

@Composable
fun Pill(text: String, color: Color) {
    Text(
        text,
        color = Color.White,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

fun formatDate(ts: Long): String =
    if (ts <= 0) "—" else DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(ts))
