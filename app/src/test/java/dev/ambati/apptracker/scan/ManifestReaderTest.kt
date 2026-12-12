package dev.ambati.apptracker.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fixture: a real binary manifest produced by aapt2 from a test manifest with <queries>. */
class ManifestReaderTest {

    private fun fixture() = javaClass.classLoader!!.getResourceAsStream("spy_manifest.bin")!!.readBytes()

    @Test
    fun extractsQueriedPackages() {
        val q = ManifestReader.parseQueries(fixture())
        assertEquals(listOf("com.phonepe.app", "com.tinder", "com.chase.sig.android"), q.packages)
    }

    @Test
    fun extractsIntentsAndFlagsLauncherQuery() {
        val q = ManifestReader.parseQueries(fixture())
        assertEquals(2, q.intents.size)
        assertTrue(q.hasBroadLauncherQuery)
        val upi = q.intents[1]
        assertEquals(listOf("android.intent.action.VIEW"), upi.actions)
        assertEquals(listOf("upi"), upi.schemes)
        assertEquals(listOf("pay"), upi.hosts)
    }

    @Test
    fun extractsProviders() {
        val q = ManifestReader.parseQueries(fixture())
        assertEquals(listOf("com.facebook.katana.provider.PlatformProvider"), q.providers)
    }

    @Test
    fun categorizesSensitivePackages() {
        assertEquals(PackageCategories.Category.FINANCE, PackageCategories.categorize("com.phonepe.app"))
        assertEquals(PackageCategories.Category.DATING, PackageCategories.categorize("com.tinder"))
        assertEquals(PackageCategories.Category.FINANCE, PackageCategories.categorize("com.somecu.mobilebanking"))
        assertEquals(PackageCategories.Category.SOCIAL, PackageCategories.categorize("com.whatsapp.w4b"))
    }
}
