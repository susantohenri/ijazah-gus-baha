package com.henrisusanto.creativeislandhub.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.henrisusanto.creativeislandhub.data.model.Gallery
import com.henrisusanto.creativeislandhub.data.repository.ContentError
import com.henrisusanto.creativeislandhub.data.repository.ContentRepository
import com.henrisusanto.creativeislandhub.data.repository.ContentResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface GalleryUiState {
    data object Loading : GalleryUiState
    data class Success(
        val galleries: List<Gallery>,
        val isFromCache: Boolean = false,
    ) : GalleryUiState
    data object Empty : GalleryUiState
    data class Error(val error: ContentError) : GalleryUiState
}

class GalleryViewModel(
    private val repository: ContentRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<GalleryUiState>(GalleryUiState.Loading)
    val uiState: StateFlow<GalleryUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
    }

    fun load() {
        // Ignore rapid retries: only the newest request may publish state.
        loadJob?.cancel()
        _uiState.value = GalleryUiState.Loading
        loadJob = viewModelScope.launch {
            when (val result = repository.loadContent()) {
                is ContentResult.Success -> _uiState.value =
                    if (result.content.galleries.isEmpty()) {
                        GalleryUiState.Empty
                    } else {
                        GalleryUiState.Success(
                            galleries = result.content.galleries,
                            isFromCache = result.isFromCache,
                        )
                    }

                is ContentResult.Failure -> _uiState.value =
                    if (result.error == ContentError.Empty) {
                        GalleryUiState.Empty
                    } else {
                        GalleryUiState.Error(result.error)
                    }
            }
        }
    }

    companion object {
        fun factory(repository: ContentRepository) = viewModelFactory {
            initializer { GalleryViewModel(repository) }
        }
    }
}
