package com.vplay.player.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vplay.player.data.VideoItem
import com.vplay.player.data.VideoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LibraryUiState(
    val loading: Boolean = false,
    val loadedOnce: Boolean = false,
    val videos: List<VideoItem> = emptyList(),
    val error: String? = null,
)

class LibraryViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = VideoRepository(app)
    private val _state = MutableStateFlow(LibraryUiState())
    val state: StateFlow<LibraryUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        if (_state.value.loading) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val result = runCatching { repository.loadVideos() }
            result.fold(
                onSuccess = { videos ->
                    _state.update { it.copy(loading = false, loadedOnce = true, videos = videos) }
                },
                onFailure = { error ->
                    _state.update {
                        it.copy(
                            loading = false,
                            loadedOnce = true,
                            error = error.message ?: "Could not read your videos",
                        )
                    }
                },
            )
        }
    }

    suspend fun resolveExternal(uri: Uri): VideoItem? =
        runCatching { repository.resolveExternalUri(uri) }.getOrNull()
}
