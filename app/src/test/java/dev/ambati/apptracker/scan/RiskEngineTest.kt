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
        installerVerified: Boolean = true, codeScanError: String? = null, roles: Set<DefaultRole> = emptySet(),
    ) = RiskEngine.Input(
        isSystem, installer, 35,
        perms.map { PermissionEntry(it, it, granted = true, dangerous = true) },
        false, special, ManifestQueries(packages = List(queried) { "com.example.app$it" }), trackers, 0,
        installerVerified = installerVerified, codeScanError = codeScanError, defaultRoles = roles,
    )

    private fun p(name: String) = "android.permission.$name"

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

    /** The phone app you chose needs calls, call history, SMS, contacts and the microphone to work. */
    @Test
    fun defaultPhoneAppIsNotHighRiskForWhatAPhoneAppNeeds() {
        val perms = listOf("READ_SMS", "RECEIVE_SMS", "SEND_SMS", "READ_CALL_LOG", "WRITE_CALL_LOG",
            "PROCESS_OUTGOING_CALLS", "CALL_PHONE", "READ_PHONE_STATE", "READ_CONTACTS", "RECORD_AUDIO", "CAMERA").map(::p)
        val withRole = RiskEngine.evaluate(input(perms, roles = setOf(DefaultRole.DIALER)))
        val permissionConcerns = withRole.filter { it.title.startsWith("Allowed:") || it.title.contains("SMS") }

        assertEquals(10, permissionConcerns.size)
        assertEquals(emptyList<String>(), permissionConcerns.filter { it.severity != Severity.LOW }.map { it.title })
        assertTrue(permissionConcerns.all { it.detail.contains("default phone app") })
        // The same permissions on an app that is not the phone app are still high risk.
        assertTrue(RiskEngine.evaluate(input(perms)).any { it.severity == Severity.HIGH })
    }

    /** Being the phone app explains phone access. It does not explain location. */
    @Test
    fun defaultPhoneAppIsStillFlaggedForAccessAPhoneAppDoesNotNeed() {
        val c = RiskEngine.evaluate(input(
            listOf(p("READ_CALL_LOG"), p("ACCESS_FINE_LOCATION"), p("ACCESS_BACKGROUND_LOCATION")),
            roles = setOf(DefaultRole.DIALER),
        ))
        assertEquals(Severity.MEDIUM, c.first { it.title == "Allowed: Precise location" }.severity)
        assertEquals(Severity.HIGH, c.first { it.title.contains("Location all the time") }.severity)
    }

    @Test
    fun defaultSmsAppIsNotHighRiskForSmsButIsForCallHistory() {
        val c = RiskEngine.evaluate(input(
            listOf(p("READ_SMS"), p("SEND_SMS"), p("READ_CONTACTS"), p("READ_CALL_LOG")),
            roles = setOf(DefaultRole.SMS),
        ))
        assertEquals(Severity.LOW, c.first { it.title.startsWith("Can read your SMS") }.severity)
        assertEquals(Severity.LOW, c.first { it.title.startsWith("Allowed: Send SMS") }.severity)
        assertEquals(Severity.LOW, c.first { it.title == "Allowed: Read your contacts" }.severity)
        assertTrue(c.first { it.title.startsWith("Can read your SMS") }.detail.contains("default SMS app"))
        assertEquals(Severity.HIGH, c.first { it.title == "Allowed: Read your call history" }.severity)
    }

    /** Which app handles your calls is worth one line of its own, more so when it did not come with the phone. */
    @Test
    fun beingTheDefaultPhoneAppIsShownAsOneConcern() {
        fun sev(system: Boolean) = RiskEngine.evaluate(input(isSystem = system, roles = setOf(DefaultRole.DIALER)))
            .first { it.title == "Default phone app" }.severity
        assertEquals(Severity.MEDIUM, sev(false))
        assertEquals(Severity.LOW, sev(true))
        assertEquals(null, RiskEngine.evaluate(input()).firstOrNull { it.title == "Default phone app" })
    }

    /** The default SMS app is already listed as special access; the role must not list it twice. */
    @Test
    fun defaultSmsAppIsListedOnce() {
        val c = RiskEngine.evaluate(input(special = setOf(SpecialAccess.DEFAULT_SMS), roles = setOf(DefaultRole.SMS)))
        assertEquals(1, c.count { it.title == "Default SMS app" })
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

    // --- What "I'm OK with this" is tied to: an accepted concern must come back when it changes.

    private fun key(i: RiskEngine.Input, titleStart: String) =
        RiskEngine.evaluate(i).first { it.title.startsWith(titleStart) }.key

    @Test
    fun sameNumberOfDifferentTrackersIsADifferentConcern() {
        fun ads(vararg names: String) = input(trackers = names.map { TrackerSdk(it, listOf("Advertisement")) })
        val before = key(ads("Google AdMob", "Unity3d Ads"), "2 trackers")
        assertEquals(before, key(ads("Unity3d Ads", "Google AdMob"), "2 trackers"))
        assertTrue(before != key(ads("Google AdMob", "Pangle"), "2 trackers"))
    }

    @Test
    fun sameNumberOfDifferentCheckedAppsIsADifferentConcern() {
        fun checks(vararg pkgs: String, onPhone: Int = 0) =
            input().copy(queries = ManifestQueries(packages = pkgs.toList()), queriedInstalledCount = onPhone)
        val before = key(checks("com.bank.one", "com.shop.two"), "Checks whether 2")
        assertTrue(before != key(checks("com.bank.one", "com.dating.three"), "Checks whether 2"))
        // What happens to be installed on this phone today is not part of what was accepted.
        assertEquals(before, key(checks("com.shop.two", "com.bank.one", onPhone = 2), "Checks whether 2"))
    }

    @Test
    fun aConcernThatGotMoreSeriousIsADifferentConcern() {
        val sms = listOf(p("READ_SMS"))
        val asDefaultSmsApp = key(input(sms, roles = setOf(DefaultRole.SMS)), "Can read your SMS")
        val afterLosingTheRole = key(input(sms), "Can read your SMS")
        assertTrue(asDefaultSmsApp != afterLosingTheRole)
    }

    @Test
    fun aDifferentInstallerIsADifferentConcern() {
        val unknown = key(input(installer = null), RiskEngine.NOT_FROM_A_STORE)
        assertTrue(unknown != key(input(installer = "com.some.browser"), RiskEngine.NOT_FROM_A_STORE))
    }

    @Test
    fun readingMoreSmsPermissionsIsADifferentConcern() {
        val one = key(input(listOf(p("RECEIVE_SMS"))), "Can read your SMS")
        assertTrue(one != key(input(listOf(p("RECEIVE_SMS"), p("READ_SMS"))), "Can read your SMS"))
    }
}
