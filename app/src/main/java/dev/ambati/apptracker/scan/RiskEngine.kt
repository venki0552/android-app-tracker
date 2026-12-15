package dev.ambati.apptracker.scan

import dev.ambati.apptracker.model.Concern
import dev.ambati.apptracker.model.ManifestQueries
import dev.ambati.apptracker.model.PermissionEntry
import dev.ambati.apptracker.model.Severity
import dev.ambati.apptracker.model.SpecialAccess
import dev.ambati.apptracker.model.TrackerSdk
import java.security.MessageDigest

/**
 * Turns raw facts into plain-language concerns. Rules are intentionally simple and
 * explainable — every concern says exactly what the app can do, not a vague "risky".
 */
object RiskEngine {

    const val NOT_FROM_A_STORE = "Not installed from an app store"

    private const val GOOGLE_PLAY = "com.android.vending"
    private val TRUSTED_STORES = setOf(
        GOOGLE_PLAY, "com.google.android.packageinstaller.store", "com.sec.android.app.samsungapps",
        "com.amazon.venezia", "org.fdroid.fdroid", "com.aurora.store", "com.huawei.appmarket",
    )

    data class Input(
        val isSystem: Boolean,
        val installer: String?,
        val targetSdk: Int,
        val permissions: List<PermissionEntry>,
        val requestsQueryAllPackages: Boolean,
        val specialAccess: Set<SpecialAccess>,
        val queries: ManifestQueries,
        val trackers: List<TrackerSdk>,
        /** How many of the queried packages are installed on this phone. */
        val queriedInstalledCount: Int,
        /**
         * True when the installing app was confirmed to be a real store: it is pre-installed,
         * or signed with a store key we know. Its package name alone proves nothing.
         */
        val installerVerified: Boolean,
        /** What the code scan could not read, or null when it read everything (or hasn't run). */
        val codeScanError: String?,
        /** The default-app jobs this app holds right now (phone app, SMS app). */
        val defaultRoles: Set<DefaultRole>,
    )

    fun evaluate(i: Input): List<Concern> {
        val out = mutableListOf<Concern>()

        // 1. Special access that is actually switched on
        for (sa in i.specialAccess) {
            // Pre-installed keyboards / SMS apps are expected; still listed as info.
            val expectedForSystem = i.isSystem &&
                (sa == SpecialAccess.KEYBOARD || sa == SpecialAccess.DEFAULT_SMS)
            out += Concern(
                if (expectedForSystem) Severity.LOW else sa.severity,
                sa.label,
                sa.explain,
            )
        }

        // The phone app the user chose. (The default SMS app is already listed as special access.)
        if (DefaultRole.DIALER in i.defaultRoles) {
            out += Concern(
                if (i.isSystem) Severity.LOW else Severity.MEDIUM,
                "Default phone app",
                "Handles your calls and sees your call history. Android also lets it use your SMS, contacts, microphone and camera.",
            )
        }

        // 2. Granted runtime permissions that expose personal data.
        // A permission Android itself gives to the user's default phone or SMS app is expected:
        // it is listed as info, and the reason is the role, not the permission.
        fun roleCovering(permission: String) = i.defaultRoles.firstOrNull { permission in it.permissions }
        fun expected(role: DefaultRole) = "Android gives this to the app you chose as your ${role.label}."

        val grantedNames = i.permissions.filter { it.granted }.map { it.name }.toSet()
        val smsRead = grantedNames.intersect(SMS_READ)
        if (smsRead.isNotEmpty()) {
            val role = roleCovering(smsRead.first())
            out += Concern(
                when {
                    role != null -> Severity.LOW
                    i.isSystem -> Severity.MEDIUM
                    else -> Severity.HIGH
                },
                "Can read your SMS (incl. OTPs)",
                role?.let(::expected) ?: permissionWhy("android.permission.READ_SMS"),
                facts(smsRead),
            )
        }
        for (p in i.permissions.filter { it.granted && it.name !in SMS_READ }) {
            val info = PermissionCatalog.info(p.name) ?: continue
            val sev = info.severity ?: continue
            val role = roleCovering(p.name)
            out += Concern(
                when {
                    role != null -> Severity.LOW
                    i.isSystem && sev == Severity.HIGH -> Severity.MEDIUM
                    else -> sev
                },
                "Allowed: ${info.friendly}",
                role?.let(::expected) ?: permissionWhy(p.name),
                facts(listOf(p.name)),
            )
        }

        // 3. App discovery: can it find out what other apps you have?
        if (i.requestsQueryAllPackages && !i.isSystem) {
            out += Concern(
                Severity.MEDIUM,
                "Can see every app you have installed",
                "Uses QUERY_ALL_PACKAGES. Your app list reveals your bank, health, dating and religious apps.",
            )
        }
        if (i.queries.hasBroadLauncherQuery && !i.isSystem) {
            out += Concern(
                Severity.MEDIUM,
                "Can see every app with a home-screen icon",
                "Its manifest asks for all apps that respond to the launcher intent — effectively your whole app list, without the restricted permission.",
            )
        }
        val n = i.queries.packages.size
        if (n > 0 && !i.isSystem) {
            val cats = PackageCategories.breakdown(i.queries.packages)
                .filterKeys { it.sensitive }
                .map { (c, l) -> "${l.size} ${c.label.lowercase()}" }
            val sev = when {
                n >= 300 -> Severity.HIGH
                n >= 50 -> Severity.MEDIUM
                else -> Severity.LOW
            }
            val catText = if (cats.isEmpty()) "" else " Includes " + cats.joinToString(", ") + "."
            out += Concern(
                sev,
                "Checks whether $n specific apps are installed",
                "It can tell which of these you have (${i.queriedInstalledCount} of them are on this phone).$catText",
                // The list itself, not how many of them happen to be on this phone today.
                facts(i.queries.packages),
            )
        }

        // 4. Install source & age of the app's rules
        val storeName = i.installer != null && i.installer in TRUSTED_STORES
        if (!i.isSystem && !(storeName && i.installerVerified)) {
            val source = when {
                i.installer == null -> "Installed by an unknown source (sideloaded / adb)."
                storeName -> "Installed by ${i.installer}, which has an app store's name but could not be confirmed as the real one."
                else -> "Installed by ${i.installer}."
            }
            out += Concern(
                Severity.MEDIUM,
                NOT_FROM_A_STORE,
                "$source Store-installed apps get malware scanning; this one may not have.",
                facts(listOf(i.installer ?: "unknown", "verified=${i.installerVerified}")),
            )
        }
        if (!i.isSystem && i.targetSdk in 1..22) {
            out += Concern(
                Severity.MEDIUM,
                "Built for very old Android (API ${i.targetSdk})",
                "Apps targeting Android 5.1 or lower were granted dangerous permissions at install time without asking.",
            )
        }

        // 5. Trackers (from the app's code when scanned, else its manifest)
        val tracking = i.trackers.filter { t ->
            t.categories.any { it in TRACKING_CATEGORIES }
        }
        if (tracking.isNotEmpty()) {
            val byCat = TRACKING_CATEGORIES.mapNotNull { c ->
                val n = tracking.count { c in it.categories }
                if (n == 0) null else "$n ${CATEGORY_WORD[c] ?: c.lowercase()}"
            }
            val sensitive = tracking.any { t -> t.categories.any { it == "Location" || it == "Identification" || it == "Profiling" } }
            // Count and name every tracker on the list, so this matches the tracker section
            // of the same page. Only the tracking ones above decide whether to raise it and how high.
            val all = i.trackers
            val other = all.size - tracking.size
            val parts = if (other > 0) byCat + "$other other" else byCat
            out += Concern(
                if (tracking.size >= 5 || sensitive) Severity.MEDIUM else Severity.LOW,
                "${all.size} tracker${if (all.size > 1) "s" else ""} in this app",
                parts.joinToString(", ") + ". " + all.take(6).joinToString(", ") { it.name } +
                    if (all.size > 6) " +${all.size - 6} more" else "",
                facts(all.map { it.name }),
            )
        }

        // 6. Code the scanner could not read: say so, instead of showing a list that looks complete
        if (i.codeScanError != null) {
            out += Concern(
                Severity.LOW,
                "Code scan incomplete",
                "Part of this app's code could not be read (${i.codeScanError}), so its tracker list may be missing some.",
            )
        }

        return out.sortedBy { it.severity.ordinal }
    }

    /**
     * A short, order-independent hash of the facts a concern stands for. It is part of
     * [Concern.key], so a concern the user accepted is shown again once these change.
     */
    private fun facts(items: Collection<String>): String {
        val digest = MessageDigest.getInstance("SHA-256")
        items.sorted().forEach { digest.update(it.toByteArray()); digest.update(0) }
        return digest.digest().take(8).joinToString("") { "%02x".format(it) }
    }

    private val TRACKING_CATEGORIES = listOf("Advertisement", "Profiling", "Location", "Identification", "Analytics")
    private val CATEGORY_WORD = mapOf(
        "Advertisement" to "advertising", "Profiling" to "profiling", "Location" to "location",
        "Identification" to "identification", "Analytics" to "analytics",
    )

    private val SMS_READ = setOf("android.permission.READ_SMS", "android.permission.RECEIVE_SMS")

    private fun permissionWhy(name: String): String = when (name) {
        "android.permission.READ_SMS", "android.permission.RECEIVE_SMS" ->
            "One-time passwords from banks arrive by SMS; this app can read them."
        "android.permission.SEND_SMS" -> "Can send texts without opening your messaging app."
        "android.permission.READ_CALL_LOG" -> "Sees who you called, who called you, and for how long."
        "android.permission.PROCESS_OUTGOING_CALLS" -> "Sees every number you dial."
        "android.permission.ACCESS_BACKGROUND_LOCATION" -> "Can track where you are even when you're not using it."
        "android.permission.ACCESS_FINE_LOCATION" -> "Knows your location to within a few meters while in use."
        "android.permission.CAMERA" -> "Can take photos/video while in use."
        "android.permission.RECORD_AUDIO" -> "Can record audio while in use."
        "android.permission.READ_CONTACTS" -> "Can upload your whole address book."
        "android.permission.READ_PHONE_STATE" -> "Sees your carrier, call state and some device identifiers."
        "android.permission.READ_MEDIA_IMAGES", "android.permission.READ_EXTERNAL_STORAGE" ->
            "Can read all photos on the device, not just ones you pick."
        "android.permission.ACCESS_MEDIA_LOCATION" -> "Can read the GPS location saved inside your photos."
        "android.permission.BODY_SENSORS_BACKGROUND" -> "Reads health sensors even when closed."
        else -> "Granted by you (or at install). Review it in the app's settings if unexpected."
    }
}
