package dev.ambati.apptracker.scan

/**
 * Signing certificates of app stores that are not pre-installed, so their package name can
 * be checked against the key they are signed with. A store that is neither pre-installed
 * nor listed here (Aurora Store, for one: its builds are signed with different keys) can't
 * be confirmed, and apps it installed are shown as not coming from a store.
 */
object KnownStores {

    /** Package name -> SHA-256 digests of the signing certificate, in hex. */
    private val SHA256 = mapOf(
        // F-Droid client: https://f-droid.org/docs/Release_Channels_and_Signing_Keys/
        "org.fdroid.fdroid" to listOf("43238d512c1e5eb2d6569f4a3afbf5523418b82e0a3ed1552770abb9a9c9ccab"),
    )

    fun certificatesFor(packageName: String): List<ByteArray> =
        SHA256[packageName].orEmpty().map { hex -> ByteArray(hex.length / 2) { hex.substring(it * 2, it * 2 + 2).toInt(16).toByte() } }
}
