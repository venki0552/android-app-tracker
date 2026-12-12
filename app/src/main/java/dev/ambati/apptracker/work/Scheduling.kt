package dev.ambati.apptracker.work

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * How new installs are caught (Android 8+ blocks manifest receivers for PACKAGE_ADDED):
 *  1. While the app process is alive: a runtime-registered receiver (see TrackerApp) → scanNow().
 *  2. Always: a periodic WorkManager job (minimum interval is 15 min) diffs against the last snapshot.
 *  3. After reboot / our own update / an app fully removed: exempt broadcasts → scanNow().
 * Every path ends in the same diff, so nothing is missed — only the delay differs.
 */
object Scheduling {
    private const val PERIODIC = "periodic-scan"
    private const val ONE_SHOT = "scan-now"

    fun schedulePeriodic(context: Context) {
        val req = PeriodicWorkRequestBuilder<ScanWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    fun scanNow(context: Context) {
        val req = OneTimeWorkRequestBuilder<ScanWorker>()
            .setInitialDelay(3, TimeUnit.SECONDS) // let the installer finish writing
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(ONE_SHOT, ExistingWorkPolicy.REPLACE, req)
    }
}
