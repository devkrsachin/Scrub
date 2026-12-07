package dev.krsachin.scrub.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.krsachin.scrub.data.Prefs
import dev.krsachin.scrub.data.RecentStore
import dev.krsachin.scrub.data.ScrubItem
import dev.krsachin.scrub.data.Scrubber
import dev.krsachin.scrub.data.installedTargets
import dev.krsachin.scrub.data.saveToGallery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface ScrubState {
    data object Idle : ScrubState
    data object Working : ScrubState
    data class Review(val items: List<ScrubItem>) : ScrubState
    data class Done(val items: List<ScrubItem>) : ScrubState
    data class Failed(val message: String) : ScrubState
}

class ScrubViewModel(app: Application) : AndroidViewModel(app) {

    private val scrubber = Scrubber(app)
    private val prefs = Prefs(app)
    private val recentStore = RecentStore(app)

    private val _state = MutableStateFlow<ScrubState>(ScrubState.Idle)
    val state: StateFlow<ScrubState> = _state.asStateFlow()

    private val _recent = MutableStateFlow<List<RecentStore.Entry>>(emptyList())
    val recent: StateFlow<List<RecentStore.Entry>> = _recent.asStateFlow()

    val targets = installedTargets(app)

    var keepColorProfile by mutableStateOf(prefs.keepColorProfile)
        private set
    var skipReview by mutableStateOf(prefs.skipReview)
        private set

    private var uris: List<Uri> = emptyList()
    private var job: Job? = null

    init {
        viewModelScope.launch { _recent.value = withContext(Dispatchers.IO) { recentStore.list() } }
    }

    fun start(uris: List<Uri>) {
        this.uris = uris
        run()
    }

    private fun run() {
        job?.cancel()
        _state.value = ScrubState.Working
        val keep = keepColorProfile
        job = viewModelScope.launch {
            val items = withContext(Dispatchers.IO) {
                val dir = scrubber.newRunDir()
                uris.mapIndexedNotNull { i, uri ->
                    runCatching { scrubber.scrub(uri, i, keep, dir) }
                        .onFailure { Log.w(TAG, "Failed on $uri", it) }
                        .getOrNull()
                }
            }
            _state.value = when {
                items.isEmpty() -> ScrubState.Failed("Couldn't read that image.")
                skipReview -> { addToRecent(items); ScrubState.Done(items) }
                else -> ScrubState.Review(items)
            }
        }
    }

    fun updateKeepColor(value: Boolean) {
        keepColorProfile = value
        prefs.keepColorProfile = value
        if (_state.value is ScrubState.Review) run()
    }

    fun updateSkipReview(value: Boolean) {
        skipReview = value
        prefs.skipReview = value
    }

    fun confirm() {
        val review = _state.value as? ScrubState.Review ?: return
        addToRecent(review.items)
        _state.value = ScrubState.Done(review.items)
    }

    fun reset() {
        job?.cancel()
        _state.value = ScrubState.Idle
    }

    suspend fun saveCopies(items: List<ScrubItem>): Int =
        withContext(Dispatchers.IO) { saveToGallery(getApplication<Application>(), items) }

    private fun addToRecent(items: List<ScrubItem>) {
        viewModelScope.launch(Dispatchers.IO) {
            recentStore.add(items)
            _recent.value = recentStore.list()
        }
    }

    private companion object {
        const val TAG = "ScrubViewModel"
    }
}
