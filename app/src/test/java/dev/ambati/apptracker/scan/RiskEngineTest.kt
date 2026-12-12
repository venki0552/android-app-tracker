package dev.ambati.apptracker.scan

import dev.ambati.apptracker.data.ReportBuilder
import dev.ambati.apptracker.model.ManifestQueries
import dev.ambati.apptracker.model.PermissionEntry
import dev.ambati.apptracker.model.Severity
import dev.ambati.apptracker.model.SpecialAccess
import dev.ambati.apptracker.model.TrackerSdk
import dev.ambati.apptracker.ui.SampleData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RiskEngineTest {

    private fun input(
        perms: List<String> = emptyList(), installer: String? = "com.android.vending", isSystem: Boolean = false,
        special: Set<SpecialAccess> = emptySet(), queried: Int = 0, trackers: List<TrackerSdk> = emptyList(),
    ) = RiskEngine.Input(
        isSystem, installer, 35,
        perms.map { PermissionEntry(it, it, granted = true, dangerous = true) },
        false, special, ManifestQueries(packages = List(queried) { "com.example.app$it" }), trackers, 0,
    )

    private fun titles(i: RiskEngine.Input) = RiskEngine.evaluate(i).map { it.title }

    @Test
    fun smsReadAndReceiveBecomeOneHighConcern() {
        val c = RiskEngine.evaluate(input(listOf("android.permission.READ_SMS", "android.permission.RECEIVE_SMS")))
        assertEquals(1, c.count { it.title.contains("SMS") })
        assertEquals(Severity.HIGH, c.first { it.title.contains("SMS") }.severity)
    }

    @Test
    fun queryListSeverityScalesWithSize() {
        fun sev(n: Int) = RiskEngine.evaluate(input(queried = n)).first { it.title.startsWith("Checks whether") }.severity
        assertEquals(Severity.LOW, sev(10))
        assertEquals(Severity.MEDIUM, sev(60))
        assertEquals(Severity.HIGH, sev(712))
    }

    @Test
    fun preinstalledKeyboardIsInfoButThirdPartyKeyboardIsMedium() {
        fun sev(system: Boolean) = RiskEngine.evaluate(input(isSystem = system, special = setOf(SpecialAccess.KEYBOARD)))
            .first { it.title == SpecialAccess.KEYBOARD.label }.severity
        assertEquals(Severity.LOW, sev(true))
        assertEquals(Severity.MEDIUM, sev(false))
    }

    @Test
    fun sideloadedAppsAreFlagged() {
        assertTrue(titles(input(installer = null)).contains("Not installed from an app store"))
        assertTrue(!titles(input(installer = "org.fdroid.fdroid")).contains("Not installed from an app store"))
    }

    @Test
    fun trackerSeverityDependsOnCategory() {
        fun sev(vararg t: TrackerSdk) = RiskEngine.evaluate(input(trackers = t.toList())).firstOrNull { it.title.contains("tracker") }?.severity
        assertEquals(Severity.LOW, sev(TrackerSdk("Amplitude", listOf("Analytics"))))
        assertEquals(Severity.MEDIUM, sev(TrackerSdk("Pilgrim by Foursquare", listOf("Location"))))
        assertEquals(null, sev(TrackerSdk("Sentry", listOf("Crash reporting"))))
    }

    @Test
    fun reportListsRiskyAppsAndAccess() {
        val md = ReportBuilder.markdown(SampleData.fullResult)
        assertTrue(md.contains("### QuickLoan Pro — high risk"))
        assertTrue(md.contains("**SMS** (1): QuickLoan Pro"))
        assertTrue(md.contains("WhatsApp: 3"))
    }
}
