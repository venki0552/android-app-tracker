package dev.ambati.apptracker.scan

import dev.ambati.apptracker.model.Severity

/** Plain-language meaning of the permissions that matter most for privacy. */
object PermissionCatalog {

    data class Info(val friendly: String, val severity: Severity?)

    private val map: Map<String, Info> = mapOf(
        // SMS & calls
        "android.permission.READ_SMS" to Info("Read your SMS (incl. OTPs)", Severity.HIGH),
        "android.permission.RECEIVE_SMS" to Info("Receive SMS as they arrive (incl. OTPs)", Severity.HIGH),
        "android.permission.SEND_SMS" to Info("Send SMS (can cost money)", Severity.HIGH),
        "android.permission.RECEIVE_MMS" to Info("Receive MMS", Severity.MEDIUM),
        "android.permission.READ_CALL_LOG" to Info("Read your call history", Severity.HIGH),
        "android.permission.WRITE_CALL_LOG" to Info("Change your call history", Severity.MEDIUM),
        "android.permission.PROCESS_OUTGOING_CALLS" to Info("See numbers you dial", Severity.HIGH),
        "android.permission.CALL_PHONE" to Info("Place phone calls", Severity.MEDIUM),
        "android.permission.ANSWER_PHONE_CALLS" to Info("Answer phone calls", Severity.MEDIUM),
        "android.permission.READ_PHONE_STATE" to Info("Phone status & identifiers", Severity.MEDIUM),
        "android.permission.READ_PHONE_NUMBERS" to Info("Read your phone number", Severity.MEDIUM),
        // Location
        "android.permission.ACCESS_FINE_LOCATION" to Info("Precise location", Severity.MEDIUM),
        "android.permission.ACCESS_COARSE_LOCATION" to Info("Approximate location", Severity.LOW),
        "android.permission.ACCESS_BACKGROUND_LOCATION" to Info("Location all the time (background)", Severity.HIGH),
        // Sensors & media capture
        "android.permission.CAMERA" to Info("Camera", Severity.MEDIUM),
        "android.permission.RECORD_AUDIO" to Info("Microphone", Severity.MEDIUM),
        "android.permission.BODY_SENSORS" to Info("Body sensors (heart rate)", Severity.MEDIUM),
        "android.permission.BODY_SENSORS_BACKGROUND" to Info("Body sensors in background", Severity.HIGH),
        "android.permission.ACTIVITY_RECOGNITION" to Info("Physical activity (walking, driving)", Severity.LOW),
        // Personal data
        "android.permission.READ_CONTACTS" to Info("Read your contacts", Severity.MEDIUM),
        "android.permission.WRITE_CONTACTS" to Info("Change your contacts", Severity.LOW),
        "android.permission.GET_ACCOUNTS" to Info("List accounts on device", Severity.LOW),
        "android.permission.READ_CALENDAR" to Info("Read your calendar", Severity.MEDIUM),
        "android.permission.WRITE_CALENDAR" to Info("Change your calendar", Severity.LOW),
        // Storage & media
        "android.permission.READ_EXTERNAL_STORAGE" to Info("Read shared storage", Severity.MEDIUM),
        "android.permission.WRITE_EXTERNAL_STORAGE" to Info("Write shared storage", Severity.LOW),
        "android.permission.READ_MEDIA_IMAGES" to Info("Read all your photos", Severity.MEDIUM),
        "android.permission.READ_MEDIA_VIDEO" to Info("Read all your videos", Severity.MEDIUM),
        "android.permission.READ_MEDIA_AUDIO" to Info("Read your audio files", Severity.LOW),
        "android.permission.READ_MEDIA_VISUAL_USER_SELECTED" to Info("Read photos you pick", null),
        "android.permission.ACCESS_MEDIA_LOCATION" to Info("Location stored in your photos", Severity.MEDIUM),
        // Nearby devices (can reveal location)
        "android.permission.BLUETOOTH_SCAN" to Info("Scan nearby Bluetooth devices", Severity.LOW),
        "android.permission.NEARBY_WIFI_DEVICES" to Info("Scan nearby Wi-Fi devices", Severity.LOW),
        "android.permission.UWB_RANGING" to Info("Ultra-wideband ranging", Severity.LOW),
        // Notifications
        "android.permission.POST_NOTIFICATIONS" to Info("Show notifications", null),
        // Special / app-op permissions (state checked separately)
        "android.permission.QUERY_ALL_PACKAGES" to Info("See every installed app", null),
        "android.permission.SYSTEM_ALERT_WINDOW" to Info("Draw over other apps", null),
        "android.permission.PACKAGE_USAGE_STATS" to Info("Usage access", null),
        "android.permission.REQUEST_INSTALL_PACKAGES" to Info("Install other apps", null),
        "android.permission.MANAGE_EXTERNAL_STORAGE" to Info("All files access", null),
        "android.permission.BIND_ACCESSIBILITY_SERVICE" to Info("Accessibility service", null),
    )

    fun info(name: String): Info? = map[name]

    fun friendly(name: String): String =
        map[name]?.friendly ?: name.substringAfterLast('.').replace('_', ' ').lowercase()
            .replaceFirstChar { it.uppercase() }
}
