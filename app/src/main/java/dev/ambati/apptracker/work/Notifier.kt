package dev.ambati.apptracker.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dev.ambati.apptracker.MainActivity
import dev.ambati.apptracker.R
import dev.ambati.apptracker.model.ChangeEvent
import dev.ambati.apptracker.model.ScanResult
import dev.ambati.apptracker.model.Severity

object Notifier {
    private const val CHANNEL = "app-changes"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CHANNEL, "App changes", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "New apps, updates and newly granted permissions"
            }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    fun notifyChanges(context: Context, events: List<ChangeEvent>, result: ScanResult?) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val interesting = events.filter {
            it.type == ChangeEvent.Type.INSTALLED ||
                it.type == ChangeEvent.Type.PERMISSION_GRANTED ||
                it.type == ChangeEvent.Type.SPECIAL_ACCESS_ON ||
                it.type == ChangeEvent.Type.QUERIES_CHANGED
        }
        if (interesting.isEmpty()) return

        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val nm = NotificationManagerCompat.from(context)
        for ((i, e) in interesting.take(5).withIndex()) {
            val report = result?.reports?.firstOrNull { it.packageName == e.packageName }
            val high = report?.openConcerns?.count { it.severity == Severity.HIGH } ?: 0
            val title = when (e.type) {
                ChangeEvent.Type.INSTALLED -> "New app: ${e.label}" + if (high > 0) " — $high high concern(s)" else ""
                ChangeEvent.Type.PERMISSION_GRANTED -> "${e.label} got a new permission"
                ChangeEvent.Type.SPECIAL_ACCESS_ON -> "${e.label} got special access"
                else -> "${e.label} changed which apps it checks for"
            }
            val n = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(e.detail)
                .setStyle(NotificationCompat.BigTextStyle().bigText(e.detail))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            try {
                nm.notify((e.packageName + e.type).hashCode() + i, n)
            } catch (_: SecurityException) {
            }
        }
    }
}
