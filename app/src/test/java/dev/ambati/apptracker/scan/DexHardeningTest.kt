package dev.ambati.apptracker.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/** Code the scanner cannot read must be reported, and must not hide the code it can read. */
class DexHardeningTest {

    private val matcher = ExodusMatcher.fromJson(File("src/main/assets/exodus_trackers.json").readText())
    private val scanner = DexScanner(matcher)

    private val fixtureApk = File(javaClass.classLoader!!.getResource("trackers_fixture.apk")!!.toURI())

    /** The fixture's classes.dex: 4 classes, 3 of them in tracker packages. */
    private fun fixtureDex(): ByteArray =
        ZipFile(fixtureApk).use { zip -> zip.getInputStream(zip.getEntry("classes.dex")).readBytes() }

    private fun apkOf(vararg dex: Pair<String, ByteArray>): String {
        val apk = File.createTempFile("dex-test", ".apk").apply { deleteOnExit() }
        ZipOutputStream(apk.outputStream()).use { zip ->
            for ((name, bytes) in dex) {
                zip.putNextEntry(ZipEntry(name)); zip.write(bytes); zip.closeEntry()
            }
        }
        return apk.path
    }

    @Test
    fun cleanScanReportsNoError() {
        assertNull(scanner.scanApk(listOf(fixtureApk.path)).error)
    }

    /** A DEX file over the size limit is not read. That must be said, not passed over in silence. */
    @Test
    fun dexOverTheSizeLimitIsReported() {
        val r = DexScanner(matcher, maxDexBytes = 64).scanApk(listOf(fixtureApk.path))
        assertEquals(emptyList<String>(), r.trackers.map { it.name })
        assertTrue(r.error, r.error!!.contains("too large"))
    }

    /** A DEX file whose class table points outside the file must not hide the next DEX file. */
    @Test
    fun unreadableDexDoesNotHideTrackersInOtherDexFiles() {
        val broken = ByteBuffer.allocate(0x70).order(ByteOrder.LITTLE_ENDIAN)
        broken.put("dex\n035".toByteArray()).put(0)
        broken.putInt(0x60, 5).putInt(0x64, 0x10000)   // 5 class_defs at an offset past the end

        val r = scanner.scanApk(listOf(apkOf("classes.dex" to broken.array(), "classes2.dex" to fixtureDex())))

        assertEquals(3, r.trackers.size)
        assertNotNull("the unreadable DEX must be reported", r.error)
    }

    /** One class entry that points nowhere must not stop the classes after it from being read. */
    @Test
    fun malformedClassEntryDoesNotHideOtherClasses() {
        val dex = fixtureDex()
        val b = ByteBuffer.wrap(dex).order(ByteOrder.LITTLE_ENDIAN)
        val typeIdsOff = b.getInt(0x44)
        val classDefsOff = b.getInt(0x64)
        val firstClassType = b.getInt(classDefsOff)
        b.putInt(typeIdsOff + firstClassType * 4, 0x00FFFFFF)   // its name now points far outside the file

        val r = scanner.scanApk(listOf(apkOf("classes.dex" to dex)))

        assertEquals(3, r.classCount)
        assertTrue(r.trackers.toString(), r.trackers.size >= 2)
        assertNotNull("the skipped class must be reported", r.error)
    }
}
