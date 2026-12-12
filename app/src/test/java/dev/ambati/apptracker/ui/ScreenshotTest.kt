package dev.ambati.apptracker.ui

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
}
