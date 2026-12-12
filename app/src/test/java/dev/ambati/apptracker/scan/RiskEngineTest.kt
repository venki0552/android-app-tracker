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
        installerVerified: Boolean = true, codeScanError: String? = null,
    ) = RiskEngine.Input(
        isSystem, installer, 35,
        perms.map { PermissionEntry(it, it, granted = true, dangerous = true) },
        false, special, ManifestQueries(packages = List(queried) { "com.example.app$it" }), trackers, 0,
        installerVerified = installerVerified, codeScanError = codeScanError,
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

    /** Any app can call itself "org.fdroid.fdroid". The name only counts when the store is confirmed. */
    @Test
    fun storeNameAloneIsNotTrusted() {
        val c = RiskEngine.evaluate(input(installer = "org.fdroid.fdroid", installerVerified = false))
            .firstOrNull { it.title == "Not installed from an app store" }
        assertTrue("an unconfirmed store must be flagged", c != null)
        assertTrue(c!!.detail, c.detail.contains("could not be confirmed"))
    }

    @Test
    fun incompleteCodeScanIsShownAsAConcern() {
        val c = RiskEngine.evaluate(input(codeScanError = "classes2.dex is too large to scan"))
            .firstOrNull { it.title == "Code scan incomplete" }
        assertTrue("an incomplete scan must be visible", c != null)
        assertTrue(c!!.detail, c.detail.contains("classes2.dex is too large to scan"))
        assertEquals(null, RiskEngine.evaluate(input()).firstOrNull { it.title == "Code scan incomplete" })
    }

    @Test
    fun knownStoreCertificatesAreSha256Digests() {
        assertEquals(listOf(32), KnownStores.certificatesFor("org.fdroid.fdroid").map { it.size })
        assertEquals(0x43.toByte(), KnownStores.certificatesFor("org.fdroid.fdroid").first()[0])
        assertTrue(KnownStores.certificatesFor("com.example.fake.store").isEmpty())
    }

    @Test
    fun trackerSeverityDependsOnCategory() {
        fun sev(vararg t: TrackerSdk) = RiskEngine.evaluate(input(trackers = t.toList())).firstOrNull { it.title.contains("tracker") }?.severity
        assertEquals(Severity.LOW, sev(TrackerSdk("Amplitude", listOf("Analytics"))))
        assertEquals(Severity.MEDIUM, sev(TrackerSdk("Pilgrim by Foursquare", listOf("Location"))))
        assertEquals(null, sev(TrackerSdk("Sentry", listOf("Crash reporting"))))
    }

    /** The concern must show the same number as the tracker list on the same page. */
    @Test
    fun trackerConcernCountsEveryTrackerOnTheList() {
        val c = RiskEngine.evaluate(input(trackers = listOf(
            TrackerSdk("AppsFlyer", listOf("Analytics")),
            TrackerSdk("Facebook Share", emptyList()),
            TrackerSdk("Sentry", listOf("Crash reporting")),
        ))).first { it.title.contains("tracker") }
        assertEquals("3 trackers in this app", c.title)
        assertTrue(c.detail, c.detail.startsWith("1 analytics, 2 other."))
        assertTrue(c.detail, c.detail.contains("Facebook Share"))
    }

    @Test
    fun reportListsRiskyAppsAndAccess() {
        val md = ReportBuilder.markdown(SampleData.fullResult)
        assertTrue(md.contains("### QuickLoan Pro — high risk"))
        assertTrue(md.contains("**SMS** (1): QuickLoan Pro"))
        assertTrue(md.contains("WhatsApp: 3"))
    }
}
