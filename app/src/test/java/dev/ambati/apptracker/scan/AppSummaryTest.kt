package dev.ambati.apptracker.scan

import dev.ambati.apptracker.scan.SummaryLine.Kind
import dev.ambati.apptracker.ui.SampleData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSummaryTest {

    private fun app(pkg: String) = SampleData.reports.first { it.packageName == pkg }
    private val shopNow = app("com.shopnow.app")
    private val whatsApp = SampleData.fullResult.reports.first { it.packageName == "com.whatsapp" }

    /** The short version must still cover everything the app can learn: apps, trackers, access. */
    @Test
    fun coversAppChecksTrackersAndAccess() {
        val lines = AppSummary.lines(shopNow, installedCount = 7)
        assertEquals(listOf(Kind.SEES_APPS, Kind.CHECKS_APPS, Kind.TRACKERS, Kind.ACCESS), lines.map { it.kind })

        val checks = lines.first { it.kind == Kind.CHECKS_APPS }
        assertEquals("Checks for 120 specific apps", checks.title)
        assertTrue(checks.detail, checks.detail!!.contains("9 banking & payments"))
        assertTrue(checks.detail, checks.detail!!.contains("7 are on your phone"))

        assertEquals("4 trackers built in", lines.first { it.kind == Kind.TRACKERS }.title)
        val access = lines.first { it.kind == Kind.ACCESS }
        assertEquals("2 sensitive permissions allowed", access.title)
        assertEquals("Camera, Precise location", access.detail)
    }

    @Test
    fun longListsAreCutShort() {
        val trackers = AppSummary.lines(app("com.weathertoday")).first { it.kind == Kind.TRACKERS }
        assertEquals("6 trackers built in", trackers.title)
        assertEquals("Google AdMob, Unity3d Ads, ironSource and 3 more", trackers.detail)
    }

    /** A shared card says what the app does. It must not say what is on your phone or what you allowed. */
    @Test
    fun sharingLeavesOutEverythingAboutYourPhone() {
        val lines = AppSummary.lines(app("com.quickloan.pro"), installedCount = 9, forSharing = true)
        assertEquals(listOf(Kind.CHECKS_APPS, Kind.TRACKERS, Kind.ACCESS), lines.map { it.kind })
        assertTrue(lines.none { (it.title + it.detail).contains("your phone") })
        assertTrue(lines.none { (it.title + it.detail).contains("allowed") })
        assertEquals("Asks for 5 sensitive permissions", lines.first { it.kind == Kind.ACCESS }.title)
    }

    @Test
    fun sharingCountsPermissionsTheAppAsksForEvenIfYouDeniedThem() {
        val access = AppSummary.lines(shopNow, forSharing = true).first { it.kind == Kind.ACCESS }
        assertEquals("Asks for 3 sensitive permissions", access.title)
        assertEquals("Camera, Precise location, Read your contacts", access.detail)
    }

    @Test
    fun specialAccessAndSideloadingAreCalledOut() {
        val lines = AppSummary.lines(app("com.quickloan.pro"), installedCount = 9)
        val special = lines.first { it.kind == Kind.SPECIAL_ACCESS }
        assertEquals("2 kinds of special access switched on", special.title)
        assertTrue(special.detail, special.detail!!.contains("Accessibility service"))
        assertEquals("Not installed from an app store", lines.first { it.kind == Kind.SOURCE }.title)
    }

    @Test
    fun appWithNothingToReportGetsOneReassuringLine() {
        val lines = AppSummary.lines(app("org.notes.simple"))
        assertEquals(listOf(Kind.CLEAN), lines.map { it.kind })
    }

    @Test
    fun saysWhichOfYourAppsCheckForThisOne() {
        val lines = AppSummary.lines(whatsApp, watchedBy = listOf("ShopNow", "QuickLoan Pro", "Weather Today", "PhotoEdit"))

        val watched = lines.single { it.kind == SummaryLine.Kind.WATCHED }
        assertEquals("4 of your apps check whether you have it", watched.title)
        assertEquals("ShopNow, QuickLoan Pro, Weather Today and 1 more", watched.detail)
        // The app itself is still clean, and the page should say so.
        assertEquals(SummaryLine.Kind.CLEAN, lines.first().kind)
    }

    @Test
    fun oneWatcherReadsNaturally() {
        val watched = AppSummary.lines(whatsApp, watchedBy = listOf("ShopNow")).single { it.kind == SummaryLine.Kind.WATCHED }
        assertEquals("1 of your apps checks whether you have it", watched.title)
    }

    @Test
    fun whoWatchesAnAppIsNeverOnTheSharedCard() {
        val lines = AppSummary.lines(whatsApp, watchedBy = listOf("ShopNow"), forSharing = true)
        assertTrue(lines.none { it.kind == SummaryLine.Kind.WATCHED })
    }
}
