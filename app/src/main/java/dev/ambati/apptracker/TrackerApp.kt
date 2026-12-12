package dev.ambati.apptracker

import android.app.Application
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import dev.ambati.apptracker.work.Notifier
import dev.ambati.apptracker.work.PackageChangeReceiver
import dev.ambati.apptracker.work.Scheduling

class TrackerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifier.createChannel(this)
        Scheduling.schedulePeriodic(this)

        // Live install/update detection while our process is running.
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(this, PackageChangeReceiver(), filter, ContextCompat.RECEIVER_NOT_EXPORTED) // system broadcasts still arrive
    }
}
