package dev.ambati.apptracker.scan

import dev.ambati.apptracker.model.AppReport
import dev.ambati.apptracker.model.Severity
import dev.ambati.apptracker.model.SpecialAccess

/** One kind of access, answered across all apps: "who can read my SMS?" */
class AccessType(
    val title: String,
    val why: String,
    val severity: Severity,
    val matches: (AppReport) -> Boolean,
)

private fun granted(vararg perms: String): (AppReport) -> Boolean = { r ->
    r.permissions.any { it.granted && it.name in perms }
}

private fun special(sa: SpecialAccess): (AppReport) -> Boolean = { it.specialAccess.contains(sa) }

val ACCESS_TYPES = listOf(
    AccessType("Accessibility service", "Sees everything on screen and can tap for you", Severity.HIGH, special(SpecialAccess.ACCESSIBILITY)),
    AccessType("Notification access", "Reads every notification, including OTPs", Severity.HIGH, special(SpecialAccess.NOTIFICATION_LISTENER)),
    AccessType("SMS", "Can read texts, including bank OTPs",
        Severity.HIGH, granted("android.permission.READ_SMS", "android.permission.RECEIVE_SMS")),
    AccessType("Device admin", "Can lock or wipe the phone", Severity.HIGH, special(SpecialAccess.DEVICE_ADMIN)),
    AccessType("Location all the time", "Tracks you in the background", Severity.HIGH, granted("android.permission.ACCESS_BACKGROUND_LOCATION")),
    AccessType("Call history", "Who you call and for how long", Severity.HIGH, granted("android.permission.READ_CALL_LOG")),
    AccessType("Precise location", "Within a few meters, while in use", Severity.MEDIUM, granted("android.permission.ACCESS_FINE_LOCATION")),
    AccessType("Microphone", "Can record audio while in use", Severity.MEDIUM, granted("android.permission.RECORD_AUDIO")),
    AccessType("Camera", "Can take photos and video while in use", Severity.MEDIUM, granted("android.permission.CAMERA")),
    AccessType("Contacts", "Can read your address book", Severity.MEDIUM, granted("android.permission.READ_CONTACTS")),
    AccessType("All photos & videos", "Not just the ones you pick", Severity.MEDIUM,
        granted("android.permission.READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_VIDEO", "android.permission.READ_EXTERNAL_STORAGE")),
    AccessType("All files", "Every file in shared storage", Severity.MEDIUM, special(SpecialAccess.ALL_FILES)),
    AccessType("Usage access", "Which apps you use and when", Severity.MEDIUM, special(SpecialAccess.USAGE_ACCESS)),
    AccessType("Draw over other apps", "Can cover other apps' screens", Severity.MEDIUM, special(SpecialAccess.OVERLAY)),
    AccessType("Install other apps", "Can install APKs from outside a store", Severity.MEDIUM, special(SpecialAccess.INSTALL_APPS)),
    AccessType("Sees all your apps", "Can list every installed app", Severity.MEDIUM,
        { it.requestsQueryAllPackages || it.queries.hasBroadLauncherQuery }),
    AccessType("Keyboard", "Sees what you type", Severity.MEDIUM, special(SpecialAccess.KEYBOARD)),
)
