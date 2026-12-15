package dev.ambati.apptracker.scan

/**
 * A job the user handed to one app in Settings > Default apps. Android itself grants the
 * app holding the job a fixed set of permissions, so those are expected, not a warning sign.
 *
 * The sets follow Android's role definitions: the phone app gets phone, call log, contacts,
 * SMS, microphone and camera; the SMS app gets phone, contacts, SMS, storage, microphone
 * and camera (see androidx.core.role.RoleManagerCompat). Location is in neither.
 */
enum class DefaultRole(val label: String, val permissions: Set<String>) {
    DIALER("default phone app", PHONE + CALL_LOG + CONTACTS + SMS_GROUP + MICROPHONE + CAMERA),
    SMS("default SMS app", PHONE + CONTACTS + SMS_GROUP + STORAGE + MICROPHONE + CAMERA),
}

private fun android(vararg names: String): Set<String> = names.map { "android.permission.$it" }.toSet()

private val PHONE = android(
    "READ_PHONE_STATE", "READ_PHONE_NUMBERS", "CALL_PHONE", "ANSWER_PHONE_CALLS",
    "ADD_VOICEMAIL", "USE_SIP", "ACCEPT_HANDOVER",
)
private val CALL_LOG = android("READ_CALL_LOG", "WRITE_CALL_LOG", "PROCESS_OUTGOING_CALLS")
private val CONTACTS = android("READ_CONTACTS", "WRITE_CONTACTS", "GET_ACCOUNTS")
private val SMS_GROUP = android("READ_SMS", "RECEIVE_SMS", "SEND_SMS", "RECEIVE_MMS", "RECEIVE_WAP_PUSH")
private val MICROPHONE = android("RECORD_AUDIO")
private val CAMERA = android("CAMERA")
private val STORAGE = android(
    "READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE", "READ_MEDIA_IMAGES", "READ_MEDIA_VIDEO",
    "READ_MEDIA_AUDIO", "READ_MEDIA_VISUAL_USER_SELECTED",
)
