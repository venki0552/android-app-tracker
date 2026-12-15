package dev.ambati.apptracker

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.ambati.apptracker.data.Prefs
import dev.ambati.apptracker.data.ReportBuilder
import dev.ambati.apptracker.ui.AppTheme
import dev.ambati.apptracker.ui.DetailScreen
import dev.ambati.apptracker.ui.HomeScreen
import dev.ambati.apptracker.ui.MainViewModel
import dev.ambati.apptracker.ui.OnboardingScreen

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AppTheme { Root(vm) } }
    }

    override fun onResume() {
        super.onResume()
        // App is open: pick up anything installed meanwhile and finish any pending code scans.
        if (vm.result.value != null) vm.refresh()
    }
}

private fun alertsEnabled(ctx: Context) = NotificationManagerCompat.from(ctx).areNotificationsEnabled()

@Composable
private fun Root(vm: MainViewModel) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    val result by vm.result.collectAsStateWithLifecycle()
    val events by vm.events.collectAsStateWithLifecycle()
    val scanning by vm.scanning.collectAsStateWithLifecycle()
    val codeProgress by vm.codeProgress.collectAsStateWithLifecycle()

    var onboarded by rememberSaveable { mutableStateOf(prefs.onboarded) }
    var alertsOn by remember { mutableStateOf(alertsEnabled(ctx)) }
    LifecycleResumeEffect(Unit) {
        alertsOn = alertsEnabled(ctx)
        onPauseOrDispose { }
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        alertsOn = alertsEnabled(ctx)
        prefs.onboarded = true
        onboarded = true
    }

    val enableAlerts: () -> Unit = {
        if (Build.VERSION.SDK_INT >= 33 && !alertsEnabled(ctx) && prefs.notificationAsks < 2) {
            // Android stops showing the prompt after two denials; after that, go to Settings.
            prefs.notificationAsks = prefs.notificationAsks + 1
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            if (!alertsEnabled(ctx)) {
                ctx.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            prefs.onboarded = true
            onboarded = true
        }
    }

    if (!onboarded) {
        OnboardingScreen(
            onEnableAlerts = enableAlerts,
            onSkip = { prefs.onboarded = true; onboarded = true },
        )
        return
    }

    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val backStack = remember { mutableListOf<String>() }
    val open: (String) -> Unit = { pkg ->
        selected?.let { backStack.add(it) }
        selected = pkg
    }
    val report = result?.reports?.firstOrNull { it.packageName == selected }
    // Keeps the home screen's tab, search, filters and scroll position while an app's page is open.
    val screens = rememberSaveableStateHolder()

    if (selected != null && report != null) {
        BackHandler { selected = backStack.removeLastOrNull() }
        val r = result!!
        DetailScreen(
            report = report,
            installed = r.reports.associateBy { it.packageName },
            watchedBy = r.watchedBy[report.packageName].orEmpty(),
            onBack = { selected = backStack.removeLastOrNull() },
            onOpenApp = open,
            onAcknowledge = { keys, ok -> vm.setAcknowledged(report.packageName, keys, ok) },
        )
    } else screens.SaveableStateProvider("home") {
        HomeScreen(
            result = result,
            events = events,
            scanning = scanning,
            onRefresh = vm::refresh,
            onOpenApp = { backStack.clear(); open(it) },
            codeProgress = codeProgress,
            alertsOff = !alertsOn,
            onEnableAlerts = enableAlerts,
            onShare = {
                result?.let { r ->
                    val send = Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_SUBJECT, "App Tracker report")
                        .putExtra(Intent.EXTRA_TEXT, ReportBuilder.markdown(r))
                    ctx.startActivity(Intent.createChooser(send, "Share report").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            },
        )
    }
}
