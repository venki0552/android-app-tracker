package dev.ambati.apptracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/**
 * Renders the Google Play listing screenshots (1080 x 1920) from the real screens with the
 * fictional sample apps. Paparazzi caps a picture at 1000 px, so each screen is rendered as
 * four 540 x 960 tiles that `store/play/make_assets.py` puts back together.
 *
 * Skipped in normal test runs. To refresh the listing pictures:
 *   STORE_ASSETS=1 ./gradlew recordPaparazziDebug --tests '*StoreScreenshots' && python3 store/play/make_assets.py
 */
class StoreScreenshots {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_6.copy(screenWidth = TILE_W, screenHeight = TILE_H, softButtons = false),
    )

    private val data = SampleData.fullResult
    private val byPkg = data.reports.associateBy { it.packageName }

    private fun shoot(name: String, screen: @Composable () -> Unit) {
        assumeTrue("set STORE_ASSETS=1 to render the store pictures", System.getenv("STORE_ASSETS") != null)
        for (row in 0 until 2) for (col in 0 until 2) {
            paparazzi.snapshot(name = "${name}_r${row}c$col") {
                AppTheme(dark = false, dynamic = false) { Tile(col * TILE_W, row * TILE_H, screen) }
            }
        }
    }

    /** Lays the screen out at the full 1080 x 1920 and shows the part of it that starts at ([x], [y]). */
    @Composable
    private fun Tile(x: Int, y: Int, screen: @Composable () -> Unit) {
        val full = with(LocalDensity.current) { (2 * TILE_W).toDp() to (2 * TILE_H).toDp() }
        Box(Modifier.fillMaxSize().clipToBounds()) {
            Box(
                Modifier
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .layout { measurable, constraints ->
                        val p = measurable.measure(constraints)
                        layout(p.width, p.height) { p.place(-x, -y) }
                    }
                    .requiredSize(full.first, full.second)
            ) { screen() }
        }
    }

    @Test
    fun apps() = shoot("1_apps") {
        HomeScreen(data, SampleData.events, scanning = false, onRefresh = {}, onOpenApp = {}, initialTab = 0, now = SampleData.NOW)
    }

    @Test
    fun appPage() = shoot("2_app_page") {
        DetailScreen(byPkg.getValue("com.quickloan.pro"), byPkg, emptyList(), onBack = {}, onOpenApp = {})
    }

    @Test
    fun markedOk() = shoot("3_marked_ok") {
        val app = byPkg.getValue("com.shopnow.app")
        DetailScreen(
            app.copy(acknowledged = app.concerns.take(2).map { it.key }.toSet()),
            byPkg, emptyList(), onBack = {}, onOpenApp = {},
        )
    }

    @Test
    fun access() = shoot("4_access") {
        HomeScreen(data, SampleData.events, scanning = false, onRefresh = {}, onOpenApp = {}, initialTab = 1, now = SampleData.NOW)
    }

    @Test
    fun shareCard() = shoot("5_share") {
        Column(
            Modifier.fillMaxSize().background(Color(0xFFEEF2F7)).padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "Share what an app can see", style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold, color = Color(0xFF1E3A5F), textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "A picture with facts about the app.\nNothing about you or your phone.",
                style = MaterialTheme.typography.bodyLarge, color = Color(0xFF44546A), textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            Box(Modifier.clip(RoundedCornerShape(20.dp))) {
                ShareCard(byPkg.getValue("com.shopnow.app"), Modifier.width(CARD_WIDTH))
            }
        }
    }

    @Test
    fun onboarding() = shoot("6_onboarding") { OnboardingScreen(onEnableAlerts = {}, onSkip = {}) }

    private companion object {
        const val TILE_W = 540
        const val TILE_H = 960
    }
}
