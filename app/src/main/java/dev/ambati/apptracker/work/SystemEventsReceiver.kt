package dev.ambati.apptracker.work

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Manifest receiver for broadcasts that are exempt from the implicit-broadcast ban. */
class SystemEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED) return
        Scheduling.schedulePeriodic(context)
        Scheduling.scanNow(context)
    }

    private companion object {
        val HANDLED = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_PACKAGE_FULLY_REMOVED,
        )
    }
}

/** Runtime receiver (registered while our process lives) for installs and updates. */
class PackageChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Ignore the "removed" half of an update; the matching ADDED/REPLACED will follow.
        if (intent.action == Intent.ACTION_PACKAGE_REMOVED &&
            intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
        ) return
        Scheduling.scanNow(context)
    }
}
