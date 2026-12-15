package dev.ambati.apptracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.NightMode
import org.junit.Rule
import org.junit.Test

/** Renders real screens with sample data. Run: ./gradlew recordPaparazziDebug */
class ScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6, maxPercentDifference = 0.1)

    private val data = SampleData.fullResult
    private val byPkg = data.reports.associateBy { it.packageName }

    @Test
    fun home_apps_light() = paparazzi.snapshot {
        AppTheme(dark = false, dynamic = false) {
            HomeScreen(data, SampleData.events, scanning = false, onRefresh = {}, onOpenApp = {}, initialTab = 0, now = SampleData.NOW)
        }
    }

    @Test
    fun home_watching_light() = paparazzi.snapshot {
        AppTheme(dark = false, dynamic = false) {
            HomeScreen(data, SampleData.events, scanning = false, onRefresh = {}, onOpenApp = {}, initialTab = 2, now = SampleData.NOW)
        }
    }

    @Test
    fun home_changes_light() = paparazzi.snapshot {
        AppTheme(dark = false, dynamic = false) {
            HomeScreen(data, SampleData.events, scanning = false, onRefresh = {}, onOpenApp = {}, initialTab = 3, now = SampleData.NOW)
        }
    }

    @Test
    fun detail_quickloan_light() = paparazzi.snapshot {
        AppTheme(dark = false, dynamic = false) {
            DetailScreen(byPkg.getValue("com.quickloan.pro"), byPkg, emptyList(), onBack = {}, onOpenApp = {})
        }
    }

    @Test
    fun home_apps_dark() {
        paparazzi.unsafeUpdateConfig(DeviceConfig.PIXEL_6.copy(nightMode = NightMode.NIGHT))
        paparazzi.snapshot {
            AppTheme(dark = true, dynamic = false) {
                HomeScreen(data, SampleData.events, scanning = false, onRefresh = {}, onOpenApp = {}, initialTab = 0, now = SampleData.NOW)
            }
        }
    }

    @Test
    fun detail_whatsapp_dark() {
        paparazzi.unsafeUpdateConfig(DeviceConfig.PIXEL_6.copy(nightMode = NightMode.NIGHT))
        paparazzi.snapshot {
            AppTheme(dark = true, dynamic = false) {
                DetailScreen(
                    byPkg.getValue("com.whatsapp"), byPkg,
                    data.watchedBy["com.whatsapp"].orEmpty(), onBack = {}, onOpenApp = {},
                )
            }
        }
    }

    @Test
    fun detail_shopnow_light() = paparazzi.snapshot {
        AppTheme(dark = false, dynamic = false) {
            DetailScreen(byPkg.getValue("com.shopnow.app"), byPkg, emptyList(), onBack = {}, onOpenApp = {})
        }
    }

    @Test
    fun first_scan_light() = paparazzi.snapshot {
        AppTheme(dark = false, dynamic = false) {
            HomeScreen(null, emptyList(), scanning = true, onRefresh = {}, onOpenApp = {})
        }
    }

    @Test
    fun onboarding_light() = paparazzi.snapshot {
        AppTheme(dark = false, dynamic = false) { OnboardingScreen(onEnableAlerts = {}, onSkip = {}) }
    }

    @Test
    fun home_code_scan_alerts_off_light() = paparazzi.snapshot {
        AppTheme(dark = false, dynamic = false) {
            HomeScreen(
                data, SampleData.events, scanning = true, onRefresh = {}, onOpenApp = {}, now = SampleData.NOW,
                codeProgress = 37 to 112, alertsOff = true,
            )
        }
    }

    @Test
    fun detail_photoedit_pending_light() = paparazzi.snapshot {
        AppTheme(dark = false, dynamic = false) {
            DetailScreen(byPkg.getValue("com.photoedit.studio"), byPkg, emptyList(), onBack = {}, onOpenApp = {})
        }
    }

    @Test
    fun home_access_light() = paparazzi.snapshot {
        AppTheme(dark = false, dynamic = false) {
            HomeScreen(data, SampleData.events, scanning = false, onRefresh = {}, onOpenApp = {}, initialTab = 1, now = SampleData.NOW)
        }
    }

    @Test
    fun detail_quickloan_full_details_light() = paparazzi.snapshot {
        AppTheme(dark = false, dynamic = false) {
            DetailScreen(
                byPkg.getValue("com.quickloan.pro"), byPkg, emptyList(), onBack = {}, onOpenApp = {},
                initialDetailsOpen = true,
                // Start at the "Show full details" button so the picture shows what is behind it.
                listState = androidx.compose.foundation.lazy.rememberLazyListState(initialFirstVisibleItemIndex = 9),
            )
        }
    }

    @Test
    fun detail_shopnow_some_marked_ok_light() = paparazzi.snapshot {
        val app = byPkg.getValue("com.shopnow.app")
        AppTheme(dark = false, dynamic = false) {
            DetailScreen(
                app.copy(acknowledged = app.concerns.take(2).map { it.title }.toSet()),
                byPkg, emptyList(), onBack = {}, onOpenApp = {},
            )
        }
    }

    @Test
    fun share_card_shopnow() = paparazzi.snapshot {
        AppTheme(dark = false, dynamic = false) { ShareCardPreview(byPkg.getValue("com.shopnow.app")) }
    }

    @Test
    fun share_card_quickloan() = paparazzi.snapshot {
        AppTheme(dark = false, dynamic = false) { ShareCardPreview(byPkg.getValue("com.quickloan.pro")) }
    }

    /** The card at the size it has in the share dialog, instead of stretched over the screen. */
    @androidx.compose.runtime.Composable
    private fun ShareCardPreview(report: dev.ambati.apptracker.model.AppReport) {
        androidx.compose.foundation.layout.Box(
            androidx.compose.ui.Modifier
                .background(androidx.compose.ui.graphics.Color(0xFFECEFF3))
                .padding(24.dp)
        ) { ShareCard(report, androidx.compose.ui.Modifier.width(CARD_WIDTH)) }
    }
}
