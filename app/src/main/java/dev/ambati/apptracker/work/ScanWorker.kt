package dev.ambati.apptracker.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.ambati.apptracker.data.TrackerRepository
import dev.ambati.apptracker.model.ScanMode

/** Runs a scan in the background and notifies about anything new or risky. */
class ScanWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        val repo = TrackerRepository.get(applicationContext)
        val events = repo.scan(ScanMode.BACKGROUND)
        Notifier.notifyChanges(applicationContext, events, repo.result.value)
        Result.success()
    } catch (e: Exception) {
        Result.retry()
    }
}
