package dev.ambati.apptracker.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.ambati.apptracker.data.TrackerRepository
import dev.ambati.apptracker.model.ScanMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = TrackerRepository.get(app)

    val result = repo.result
    val events = repo.events
    val scanning = repo.scanning
    val codeProgress = repo.codeProgress

    init {
        refresh()
    }

    /** App is open: full pass, including the code scan of any app not yet scanned. */
    fun refresh() {
        viewModelScope.launch { runCatching { repo.scan(ScanMode.FOREGROUND) } }
    }

    /** "I'm OK with this" (or undo) for some concerns of one app. */
    fun setAcknowledged(pkg: String, titles: List<String>, ok: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { runCatching { repo.setAcknowledged(pkg, titles, ok) } }
    }
}
