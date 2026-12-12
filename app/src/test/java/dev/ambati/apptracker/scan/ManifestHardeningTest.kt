package dev.ambati.apptracker.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Manifests built to fool or crash the parser must not hide what an app checks for. */
class ManifestHardeningTest {

    private fun queriesManifest(content: AxmlBuilder.() -> Unit): ByteArray {
        val b = AxmlBuilder()
        b.start("manifest").start("queries")
        b.content()
        return b.end("queries").end("manifest").build()
    }

    @Test
    fun builderProducesAManifestTheParserReads() {
        val bytes = queriesManifest {
            start("package", nameAttr("com.example.one", "com.example.one")).end("package")
        }
        assertEquals(listOf("com.example.one"), ManifestReader.parseQueries(bytes).packages)
    }

    /** Android reads the typed value. A decoy raw value must not be what we show. */
    @Test
    fun reportsThePackageAndroidWillActuallyCheck() {
        val bytes = queriesManifest {
            start("package", nameAttr(rawValue = "com.example.decoy", typedValue = "com.real.bank")).end("package")
        }
        assertEquals(listOf("com.real.bank"), ManifestReader.parseQueries(bytes).packages)
    }

    /** A string that claims to be two billion characters long must not take the parser down. */
    @Test
    fun impossibleStringLengthDoesNotStopTheParse() {
        val bytes = queriesManifest {
            val huge = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
            huge.putShort(0xFFFF.toShort()).putShort(0xFFFF.toShort())
            rawString(huge.array())
            start("package", nameAttr("com.real.bank", "com.real.bank")).end("package")
        }
        assertEquals(listOf("com.real.bank"), ManifestReader.parseQueries(bytes).packages)
    }

    /** A manifest that inflates to far more than any real one is reported, not loaded into memory. */
    @Test
    fun oversizedManifestIsReportedAsUnreadable() {
        val apk = File.createTempFile("big-manifest", ".apk").apply { deleteOnExit() }
        ZipOutputStream(apk.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("AndroidManifest.xml"))
            val block = ByteArray(1024 * 1024)
            repeat(17) { zip.write(block) }
            zip.closeEntry()
        }
        val q = ManifestReader.readQueries(apk.path)
        assertNotNull(q.error)
        assertTrue(q.error, q.error!!.contains("too large"))
    }
}
