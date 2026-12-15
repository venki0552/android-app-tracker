package dev.ambati.apptracker.model

enum class Severity(val weight: Int, val label: String) {
    HIGH(10, "High"),
    MEDIUM(4, "Medium"),
    LOW(1, "Info"),
}

/** One plain-language finding shown to the user. */
data class Concern(
    val severity: Severity,
    val title: String,
    val detail: String,
    /** Short hash of the facts this concern stands for; see [key]. */
    val fingerprint: String = "",
) {
    /**
     * What "I'm OK with this" is remembered by: the concern, how serious it is, and the facts
     * behind it. If any of those change (other trackers, other apps checked for, a higher
     * severity), the key changes and the concern is shown again.
     */
    val key: String = title + KEY_SEPARATOR + severity.name + KEY_SEPARATOR + fingerprint

    companion object {
        const val KEY_SEPARATOR = "\n"

        /** The title part of a [key]. */
        fun titleOf(key: String): String = key.substringBefore(KEY_SEPARATOR)
    }
}

/** A `<queries><intent>` entry from an app's manifest. */
data class QueryIntent(
    val actions: List<String>,
    val categories: List<String>,
    val schemes: List<String>,
    val mimeTypes: List<String>,
    val hosts: List<String>,
) {
    /** MAIN (or wildcard) with no data constraint and no category beyond LAUNCHER = sees every app with an icon. */
    val isBroadLauncherQuery: Boolean
        get() {
            val hasMain = actions.any { it == "android.intent.action.MAIN" || it == "*" }
            if (!hasMain) return false
            if (schemes.isNotEmpty() || mimeTypes.isNotEmpty()) return false
            return categories.isEmpty() || categories.all { it == "android.intent.category.LAUNCHER" }
        }

    fun describe(): String {
        val parts = mutableListOf<String>()
        if (actions.isNotEmpty()) parts += actions.joinToString { it.removePrefix("android.intent.action.") }
        if (categories.isNotEmpty()) parts += "cat: " + categories.joinToString { it.removePrefix("android.intent.category.") }
        if (schemes.isNotEmpty()) parts += "scheme: " + schemes.joinToString()
        if (hosts.isNotEmpty()) parts += "host: " + hosts.joinToString()
        if (mimeTypes.isNotEmpty()) parts += "type: " + mimeTypes.joinToString()
        return parts.joinToString(" · ").ifEmpty { "(empty intent)" }
    }
}

/** What an app declared in its `<queries>` block. */
data class ManifestQueries(
    val packages: List<String> = emptyList(),
    val intents: List<QueryIntent> = emptyList(),
    val providers: List<String> = emptyList(),
    val error: String? = null,
) {
    val hasBroadLauncherQuery: Boolean get() = intents.any { it.isBroadLauncherQuery }
}

/** An ad/analytics/tracking SDK found in an app. */
data class TrackerSdk(
    val name: String,
    /** Exodus categories, e.g. Advertisement, Analytics, Profiling, Location, Identification, Crash reporting. */
    val categories: List<String>,
)

data class PermissionEntry(
    val name: String,
    val friendlyName: String,
    val granted: Boolean,
    val dangerous: Boolean,
)

/** Special access the app actually holds right now (not just requested). */
enum class SpecialAccess(val label: String, val explain: String, val severity: Severity) {
    ACCESSIBILITY(
        "Accessibility service ON",
        "Can read everything on your screen and tap/type for you. Banking malware relies on this.",
        Severity.HIGH,
    ),
    NOTIFICATION_LISTENER(
        "Reads all notifications",
        "Sees every notification, including OTP codes, messages and bank alerts.",
        Severity.HIGH,
    ),
    DEVICE_ADMIN(
        "Device admin active",
        "Can lock/wipe the device or enforce policies, and is harder to uninstall.",
        Severity.HIGH,
    ),
    DEFAULT_SMS(
        "Default SMS app",
        "Receives and can read all SMS, including OTPs.",
        Severity.MEDIUM,
    ),
    KEYBOARD(
        "Enabled keyboard",
        "A keyboard sees everything you type, including passwords (unless the field blocks it).",
        Severity.MEDIUM,
    ),
    USAGE_ACCESS(
        "Usage access allowed",
        "Sees which apps you open, when, and for how long.",
        Severity.MEDIUM,
    ),
    OVERLAY(
        "Can draw over other apps",
        "Can show windows on top of other apps — used for fake login screens.",
        Severity.MEDIUM,
    ),
    INSTALL_APPS(
        "Can install other apps",
        "Allowed to install APKs from outside the store.",
        Severity.MEDIUM,
    ),
    ALL_FILES(
        "All files access",
        "Can read and change every file in shared storage.",
        Severity.MEDIUM,
    ),
}

data class AppReport(
    val packageName: String,
    val label: String,
    val versionName: String?,
    val versionCode: Long,
    val firstInstallTime: Long,
    val lastUpdateTime: Long,
    val installer: String?,
    val isSystem: Boolean,
    val targetSdk: Int,
    val requestsQueryAllPackages: Boolean,
    val permissions: List<PermissionEntry>,
    val specialAccess: Set<SpecialAccess>,
    val queries: ManifestQueries,
    val trackers: List<TrackerSdk>,
    /** false until the app's code (DEX) has been scanned; trackers then come from the manifest only. */
    val codeScanned: Boolean,
    val concerns: List<Concern>,
    /** What the code scan could not read, so [trackers] may be incomplete; null when it read everything. */
    val codeScanError: String? = null,
    /** [Concern.key]s of the concerns the user marked "I'm OK with this" for this app. */
    val acknowledged: Set<String> = emptySet(),
) {
    val grantedDangerous: List<PermissionEntry> get() = permissions.filter { it.dangerous && it.granted }

    /** Concerns the user has not accepted. Only these count towards the score and the verdict. */
    val openConcerns: List<Concern> get() = concerns.filter { it.key !in acknowledged }

    /** Concerns the user accepted. Still shown, but they no longer count. */
    val okConcerns: List<Concern> get() = concerns.filter { it.key in acknowledged }

    val score: Int get() = openConcerns.sumOf { it.severity.weight }
    val topSeverity: Severity? get() = openConcerns.minByOrNull { it.severity.ordinal }?.severity
}

data class ChangeEvent(
    val timestamp: Long,
    val type: Type,
    val packageName: String,
    val label: String,
    val detail: String,
) {
    enum class Type(val label: String) {
        INSTALLED("Installed"),
        UPDATED("Updated"),
        REMOVED("Removed"),
        PERMISSION_GRANTED("Permission granted"),
        PERMISSION_REVOKED("Permission removed"),
        SPECIAL_ACCESS_ON("Special access turned on"),
        SPECIAL_ACCESS_OFF("Special access turned off"),
        QUERIES_CHANGED("App-detection list changed"),
        BASELINE("First scan"),
    }
}

data class ScanResult(
    val reports: List<AppReport>,
    val scannedAt: Long,
    /** installed package -> package names of installed apps whose <queries> list it. */
    val watchedBy: Map<String, List<String>>,
)

enum class ScanMode {
    /** App is open: may read app code (DEX) for any app not yet scanned. */
    FOREGROUND,
    /** Background job: permissions/special access for all apps, APK reads only for new or updated apps. */
    BACKGROUND,
}
