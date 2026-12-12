package dev.ambati.apptracker.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DexScannerTest {

    private val matcher = ExodusMatcher.fromJson(File("src/main/assets/exodus_trackers.json").readText())
    private val scanner = DexScanner(matcher)

    private fun resource(name: String) = File(javaClass.classLoader!!.getResource(name)!!.toURI()).path

    @Test
    fun loadsExodusSignatures() {
        assertTrue("expected hundreds of signatures, got ${matcher.size}", matcher.size > 500)
    }

    /** Fixture: a real classes.dex built with d8 from 4 stub classes, 3 of them in tracker packages. */
    @Test
    fun findsTrackerClassesInDex() {
        val r = scanner.scanApk(listOf(resource("trackers_fixture.apk")))
        assertEquals(4, r.classCount)
        val names = r.trackers.map { it.name }
        assertTrue(names.toString(), "AppsFlyer" in names)
        assertTrue(names.toString(), "Google AdMob" in names)
        assertTrue(names.toString(), names.any { it.startsWith("Branch") })
        assertEquals(3, names.size)
    }

    @Test
    fun ignoresNonTrackerClasses() {
        assertEquals(null, matcher.match("com.example.app.Main"))
        assertEquals(null, matcher.match("androidx.compose.ui.Modifier"))
        assertEquals("AppsFlyer", matcher.match("com.appsflyer.internal.AFa1")?.name)
    }

    /**
     * Real-world check: scan this app's own debug APK (Compose + AndroidX, ~10 MB of DEX).
     * It contains no trackers, so this also guards against false positives. Prints timing.
     */
    @Test
    fun scansOwnApkWithoutFalsePositives() {
        val apk = File("build/outputs/apk/debug/app-debug.apk")
        if (!apk.exists()) return
        val t0 = System.nanoTime()
        val r = scanner.scanApk(listOf(apk.path))
        val ms = (System.nanoTime() - t0) / 1_000_000
        println("BENCH own apk: ${r.classCount} classes, ${r.trackers.size} trackers, ${ms} ms")
        assertTrue(r.classCount > 1000)
        assertEquals(emptyList<String>(), r.trackers.map { it.name })
    }
}
