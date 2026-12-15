package dev.ambati.apptracker.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.SystemClock
import android.util.Log
import java.io.File
import dev.ambati.apptracker.model.ChangeEvent
import dev.ambati.apptracker.model.ScanMode
import dev.ambati.apptracker.model.ScanResult
import dev.ambati.apptracker.scan.AppScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Single source of truth shared by the UI and the background worker (same process),
 * so a scan triggered by a new install refreshes the open screen automatically.
 */
class TrackerRepository private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val cache = ScanCache(appContext)
    private val scanner = AppScanner(appContext, cache)
    private val changes = ChangeTracker(appContext)
    private val mutex = Mutex()

    /** Concerns the user marked "I'm OK with this". Loaded on first use, off the main thread. */
    private val acks by lazy { AckStore(File(appContext.filesDir, "acknowledged.json")) }
    private val publishLock = Any()
    private var latest: ScanResult? = null

    private val _result = MutableStateFlow<ScanResult?>(null)
    val result: StateFlow<ScanResult?> = _result.asStateFlow()

    private val _events = MutableStateFlow(changes.loadEvents())
    val events: StateFlow<List<ChangeEvent>> = _events.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    /** (done, total) while app code is being scanned; null otherwise. */
    private val _codeProgress = MutableStateFlow<Pair<Int, Int>?>(null)
    val codeProgress: StateFlow<Pair<Int, Int>?> = _codeProgress.asStateFlow()

    /**
     * Phase 1 (both modes): permissions, special access, manifests of new/updated apps, diff.
     * Phase 2: code (DEX) tracker scan — every pending app when the app is open,
     * at most [BACKGROUND_CODE_BUDGET] newest apps in the background.
     */
    suspend fun scan(mode: ScanMode): List<ChangeEvent> {
        // The open app re-requests scans on resume; don't queue duplicates behind a running scan.
        if (mode == ScanMode.FOREGROUND && mutex.isLocked) return emptyList()
        return mutex.withLock {
            _scanning.value = true
            try {
                withContext(Dispatchers.Default) {
                    val t0 = SystemClock.elapsedRealtime()
                    var current = scanner.scanAll()
                    val newEvents = changes.diffAndRecord(current.reports)
                    Log.i(TAG, "phase1 mode=$mode apps=${current.reports.size} apkReads=${scanner.lastApkReads} " +
                        "events=${newEvents.size} ms=${SystemClock.elapsedRealtime() - t0}")
                    if (current.reports.isNotEmpty()) acks.retain(current.reports.mapTo(HashSet()) { it.packageName })
                    publish(current)
                    _events.value = changes.loadEvents()

                    val pending = scanner.pendingCodeScan(current)
                    val todo = if (mode == ScanMode.FOREGROUND) pending else pending.take(BACKGROUND_CODE_BUDGET)
                    if (todo.isNotEmpty()) {
                        var done = 0
                        _codeProgress.value = 0 to todo.size
                        try {
                            for (chunk in todo.chunked(6)) {
                                ensureActive()
                                chunk.forEach { pkg ->
                                    val ts = SystemClock.elapsedRealtime()
                                    val r = runCatching { scanner.scanCode(pkg) }
                                    Log.i(TAG, "code pkg=$pkg classes=${r.getOrNull()?.classCount} " +
                                        "trackers=${r.getOrNull()?.trackers?.size} err=${r.exceptionOrNull() ?: r.getOrNull()?.error} " +
                                        "ms=${SystemClock.elapsedRealtime() - ts}")
                                }
                                done += chunk.size
                                current = scanner.rebuild(current, chunk)
                                publish(current)
                                _codeProgress.value = done to todo.size
                            }
                        } finally {
                            scanner.saveCache()
                            _codeProgress.value = null
                        }
                        Log.i(TAG, "codeScan done apps=${todo.size} ms=${SystemClock.elapsedRealtime() - t0}")
                    }
                    Log.i(TAG, "scan complete mode=$mode totalMs=${SystemClock.elapsedRealtime() - t0}")
                    if (isDebuggable) runCatching {
                        // Debug builds only: lets the phone-test script pull a summary with `run-as`.
                        File(appContext.filesDir, "last_report.md").writeText(ReportBuilder.markdown(_result.value ?: current))
                    }
                    newEvents
                }
            } finally {
                _scanning.value = false
            }
        }
    }

    /** Every result the UI sees has the user's accepted concerns applied. */
    private fun publish(r: ScanResult?) = synchronized(publishLock) {
        latest = r
        _result.value = r?.withAcknowledged(acks.all())
    }

    /** Mark concerns of one app (by [dev.ambati.apptracker.model.Concern.key]) as accepted ([ok] = true) or bring them back. Does disk I/O. */
    fun setAcknowledged(pkg: String, keys: Collection<String>, ok: Boolean) = synchronized(publishLock) {
        keys.forEach { acks.set(pkg, it, ok) }
        publish(latest)
    }

    private val isDebuggable = appContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    companion object {
        const val TAG = "AppTracker"
        const val BACKGROUND_CODE_BUDGET = 5

        @Volatile private var instance: TrackerRepository? = null

        fun get(context: Context): TrackerRepository =
            instance ?: synchronized(this) {
                instance ?: TrackerRepository(context).also { instance = it }
            }
    }
}
