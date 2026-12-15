package dev.ambati.apptracker.scan

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.InputMethodManager
import androidx.core.app.NotificationManagerCompat
import dev.ambati.apptracker.model.SpecialAccess

/**
 * Reads which apps currently HOLD powerful special access — the switches users flip in
 * Settings > Special app access, which never show up as normal runtime permissions.
 */
class SpecialAccessReader(private val context: Context) {

    /** Device-wide state, read once per scan. */
    private val accessibilityPkgs: Set<String> = runCatching {
        val am = context.getSystemService(AccessibilityManager::class.java)
        am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .mapNotNull { it.resolveInfo?.serviceInfo?.packageName }.toSet()
    }.getOrDefault(emptySet())

    private val notificationListenerPkgs: Set<String> = runCatching {
        NotificationManagerCompat.getEnabledListenerPackages(context)
    }.getOrDefault(emptySet())

    private val deviceAdminPkgs: Set<String> = runCatching {
        val dpm = context.getSystemService(DevicePolicyManager::class.java)
        dpm.activeAdmins?.map { it.packageName }?.toSet() ?: emptySet()
    }.getOrDefault(emptySet())

    private val defaultSms: String? = runCatching { Telephony.Sms.getDefaultSmsPackage(context) }.getOrNull()

    private val defaultDialer: String? = runCatching {
        context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage
    }.getOrNull()

    private val keyboardPkgs: Set<String> = runCatching {
        val imm = context.getSystemService(InputMethodManager::class.java)
        imm.enabledInputMethodList.map { it.packageName }.toSet()
    }.getOrDefault(emptySet())

    private val appOps = context.getSystemService(AppOpsManager::class.java)

    fun forPackage(pkg: String, uid: Int, requested: Set<String>): Set<SpecialAccess> {
        val out = mutableSetOf<SpecialAccess>()
        if (pkg in accessibilityPkgs) out += SpecialAccess.ACCESSIBILITY
        if (pkg in notificationListenerPkgs) out += SpecialAccess.NOTIFICATION_LISTENER
        if (pkg in deviceAdminPkgs) out += SpecialAccess.DEVICE_ADMIN
        if (pkg == defaultSms) out += SpecialAccess.DEFAULT_SMS
        if (pkg in keyboardPkgs) out += SpecialAccess.KEYBOARD

        // App-op backed access. Only checked when the app requests the permission.
        if ("android.permission.PACKAGE_USAGE_STATS" in requested &&
            opAllowed(AppOpsManager.OPSTR_GET_USAGE_STATS, uid, pkg) == true
        ) out += SpecialAccess.USAGE_ACCESS
        if ("android.permission.SYSTEM_ALERT_WINDOW" in requested &&
            opAllowed(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, uid, pkg) == true
        ) out += SpecialAccess.OVERLAY
        if ("android.permission.REQUEST_INSTALL_PACKAGES" in requested &&
            opAllowed("android:request_install_packages", uid, pkg) == true
        ) out += SpecialAccess.INSTALL_APPS
        if (Build.VERSION.SDK_INT >= 30 &&
            "android.permission.MANAGE_EXTERNAL_STORAGE" in requested &&
            opAllowed("android:manage_external_storage", uid, pkg) == true
        ) out += SpecialAccess.ALL_FILES
        return out
    }

    /** The default-app jobs [pkg] holds: the phone app and the SMS app the user chose. */
    fun rolesFor(pkg: String): Set<DefaultRole> = buildSet {
        if (pkg == defaultDialer) add(DefaultRole.DIALER)
        if (pkg == defaultSms) add(DefaultRole.SMS)
    }

    /** true = allowed, false = denied, null = default/unknown (couldn't tell). */
    private fun opAllowed(op: String, uid: Int, pkg: String): Boolean? = try {
        @Suppress("DEPRECATION")
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            appOps.unsafeCheckOpNoThrow(op, uid, pkg)
        } else {
            appOps.checkOpNoThrow(op, uid, pkg)
        }
        when (mode) {
            AppOpsManager.MODE_ALLOWED -> true
            AppOpsManager.MODE_IGNORED, AppOpsManager.MODE_ERRORED -> false
            else -> null
        }
    } catch (_: Exception) {
        null
    }

    companion object {
        /** Settings screen the user can open to review a given special access. */
        fun settingsAction(access: SpecialAccess): String = when (access) {
            SpecialAccess.ACCESSIBILITY -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            SpecialAccess.NOTIFICATION_LISTENER -> Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
            SpecialAccess.DEVICE_ADMIN -> Settings.ACTION_SECURITY_SETTINGS
            SpecialAccess.DEFAULT_SMS -> Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS
            SpecialAccess.KEYBOARD -> Settings.ACTION_INPUT_METHOD_SETTINGS
            SpecialAccess.USAGE_ACCESS -> Settings.ACTION_USAGE_ACCESS_SETTINGS
            SpecialAccess.OVERLAY -> Settings.ACTION_MANAGE_OVERLAY_PERMISSION
            SpecialAccess.INSTALL_APPS -> Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES
            SpecialAccess.ALL_FILES -> "android.settings.MANAGE_ALL_FILES_ACCESS_PERMISSION" // API 30+
        }
    }
}
