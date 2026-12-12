package dev.ambati.apptracker.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Brand palette (matches the launcher icon) used when Material You colours aren't available.
private val Navy = Color(0xFF1E3A5F)
private val Mint = Color(0xFF3DDC97)

private val BrandLight = lightColorScheme(
    primary = Navy,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3E3FF),
    onPrimaryContainer = Color(0xFF001C3A),
    secondary = Color(0xFF00875A),
    secondaryContainer = Color(0xFFC8F5DF),
    onSecondaryContainer = Color(0xFF002114),
    tertiary = Color(0xFF6B5778),
)

private val BrandDark = darkColorScheme(
    primary = Color(0xFFA4C9FF),
    onPrimary = Color(0xFF00315E),
    primaryContainer = Navy,
    onPrimaryContainer = Color(0xFFD3E3FF),
    secondary = Mint,
    secondaryContainer = Color(0xFF00513A),
    onSecondaryContainer = Color(0xFFC8F5DF),
    tertiary = Color(0xFFD7BEE4),
)

@Composable
fun AppTheme(
    dark: Boolean = isSystemInDarkTheme(),
    dynamic: Boolean = true,
    content: @Composable () -> Unit,
) {
    val ctx = LocalContext.current
    val scheme = when {
        dynamic && Build.VERSION.SDK_INT >= 31 && dark -> dynamicDarkColorScheme(ctx)
        dynamic && Build.VERSION.SDK_INT >= 31 -> dynamicLightColorScheme(ctx)
        dark -> BrandDark
        else -> BrandLight
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
