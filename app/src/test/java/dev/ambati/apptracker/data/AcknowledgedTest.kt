package dev.ambati.apptracker.data

import dev.ambati.apptracker.model.Severity
import dev.ambati.apptracker.ui.SampleData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AcknowledgedTest {

    private val loanApp = SampleData.reports.first { it.packageName == "com.quickloan.pro" }
    private fun tempFile() = File.createTempFile("acks", ".json").apply { delete(); deleteOnExit() }

    @Test
    fun acceptedConcernNoLongerCountsTowardsScoreOrVerdict() {
        val high = loanApp.concerns.filter { it.severity == Severity.HIGH }
        assertTrue(high.isNotEmpty())
        val after = loanApp.copy(acknowledged = high.map { it.key }.toSet())

        assertEquals(loanApp.score - high.sumOf { it.severity.weight }, after.score)
        assertEquals(Severity.MEDIUM, after.topSeverity)
        assertEquals(high, after.okConcerns)
        assertEquals(loanApp.concerns - high.toSet(), after.openConcerns)
        // Nothing is thrown away: the full list is still there.
        assertEquals(loanApp.concerns, after.concerns)
    }

    @Test
    fun choicesSurviveARestart() {
        val file = tempFile()
        AckStore(file).set("com.example", "Allowed: Camera", ok = true)
        AckStore(file).set("com.example", "Allowed: Microphone", ok = true)

        assertEquals(setOf("Allowed: Camera", "Allowed: Microphone"), AckStore(file).forPackage("com.example"))
        assertEquals(emptySet<String>(), AckStore(file).forPackage("com.other"))
    }

    @Test
    fun undoBringsTheConcernBack() {
        val file = tempFile()
        val store = AckStore(file)
        store.set("com.example", "Allowed: Camera", ok = true)
        store.set("com.example", "Allowed: Camera", ok = false)

        assertEquals(emptySet<String>(), AckStore(file).forPackage("com.example"))
        assertFalse(AckStore(file).all().containsKey("com.example"))
    }

    @Test
    fun uninstalledAppsAreForgotten() {
        val file = tempFile()
        val store = AckStore(file)
        store.set("com.gone", "Allowed: Camera", ok = true)
        store.set("com.kept", "Allowed: Camera", ok = true)
        store.retain(setOf("com.kept"))

        assertEquals(setOf("com.kept"), AckStore(file).all().keys)
    }

    @Test
    fun damagedFileIsTreatedAsEmpty() {
        val file = tempFile().apply { writeText("{not json") }
        assertEquals(emptyMap<String, Set<String>>(), AckStore(file).all())
    }

    @Test
    fun appListIsReorderedOnceAConcernIsAccepted() {
        val before = SampleData.fullResult
        assertEquals("com.quickloan.pro", before.reports.first().packageName)

        val after = before.withAcknowledged(mapOf("com.quickloan.pro" to loanApp.concerns.map { it.key }.toSet()))

        assertEquals(0, after.reports.first { it.packageName == "com.quickloan.pro" }.score)
        assertTrue(after.reports.first().packageName != "com.quickloan.pro")
        assertEquals(after.reports.map { it.score }.sortedDescending(), after.reports.map { it.score })
        assertEquals(before.reports.map { it.packageName }.toSet(), after.reports.map { it.packageName }.toSet())
    }

    @Test
    fun sharedReportLeavesOutAcceptedConcerns() {
        val before = ReportBuilder.markdown(SampleData.fullResult)
        assertTrue(before.contains("- Accessibility service ON"))

        val md = ReportBuilder.markdown(
            SampleData.fullResult.withAcknowledged(
                mapOf("com.quickloan.pro" to setOf(loanApp.concerns.first { it.title == "Accessibility service ON" }.key))
            )
        )
        assertTrue(md.contains("### QuickLoan Pro"))
        assertFalse(md.contains("- Accessibility service ON"))
    }

    /** Accepting "4 trackers" must not hide four different trackers after an update. */
    @Test
    fun acceptedConcernComesBackWhenTheFactsBehindItChange() {
        val trackers = loanApp.concerns.first { it.title.endsWith("in this app") }
        val accepted = loanApp.copy(acknowledged = setOf(trackers.key))
        assertFalse(trackers in accepted.openConcerns)

        val changed = trackers.copy(fingerprint = "different trackers")
        val afterUpdate = accepted.copy(concerns = loanApp.concerns.map { if (it == trackers) changed else it })

        assertTrue(changed in afterUpdate.openConcerns)
        assertEquals(loanApp.score, afterUpdate.score)
    }

    @Test
    fun acceptedConcernComesBackWhenItGetsMoreSerious() {
        val medium = loanApp.concerns.first { it.severity == Severity.MEDIUM }
        val accepted = loanApp.copy(acknowledged = setOf(medium.key))

        val worse = medium.copy(severity = Severity.HIGH)
        val later = accepted.copy(concerns = loanApp.concerns.map { if (it == medium) worse else it })

        assertTrue(worse in later.openConcerns)
    }

    /** Only the latest decision about a concern is kept, however often it changed. */
    @Test
    fun acceptingAChangedConcernReplacesTheOldDecision() {
        val file = tempFile()
        val trackers = loanApp.concerns.first { it.title.endsWith("in this app") }
        val changed = trackers.copy(fingerprint = "different trackers")
        val store = AckStore(file)
        store.set("com.quickloan.pro", trackers.key, ok = true)
        store.set("com.quickloan.pro", changed.key, ok = true)

        assertEquals(setOf(changed.key), AckStore(file).forPackage("com.quickloan.pro"))
    }
}
