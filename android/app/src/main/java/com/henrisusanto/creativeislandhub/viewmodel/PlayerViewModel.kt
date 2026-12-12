package com.henrisusanto.creativeislandhub.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.henrisusanto.creativeislandhub.data.model.Gallery
import com.henrisusanto.creativeislandhub.data.model.Video
import com.henrisusanto.creativeislandhub.ui.player.PlayerAction
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update

enum class PlayerPlaybackState {
    LOADING,
    CUED,
    BUFFERING,
    PLAYING,
    PAUSED,
    ENDED,
    ERROR,
}

sealed interface PlayerError {
    val code: Int
    val canRetry: Boolean

    /** YouTube IFrame API failed to load (offline, DNS, or script timeout). */
    data class ApiLoadFailed(override val code: Int = PlayerViewModel.ERROR_API_LOAD_FAILED) : PlayerError {
        override val canRetry: Boolean = true
    }

    /** Error 101, 150, or 153: owner disabled embedding or embed client identity rejected. */
    data class EmbedNotAllowed(override val code: Int) : PlayerError {
        override val canRetry: Boolean = false
    }

    /** Error 100 or invalid video id: video removed, private, or not found. */
    data class VideoUnavailable(override val code: Int) : PlayerError {
        override val canRetry: Boolean = false
    }

    /** Recoverable playback error (2, 5, etc.). */
    data class PlaybackError(override val code: Int) : PlayerError {
        override val canRetry: Boolean = true
    }
}

sealed interface PlayerEffect {
    data class ShowErrorSnackbar(
        val error: PlayerError,
    ) : PlayerEffect

    /** A video reached its end; the home screen uses this to deprioritize the gallery. */
    data class VideoCompleted(
        val galleryId: String,
        val videoId: String,
    ) : PlayerEffect
}

/**
 * One entry of the playback queue. The queue can span galleries (Favorit), so
 * every entry keeps the gallery it belongs to.
 */
data class PlayerQueueItem(
    val galleryId: String,
    val galleryTitle: String,
    val video: Video,
)

data class PlayerUiState(
    val galleryId: String = "",
    val galleryTitle: String = "",
    val queueKey: String = "",
    val queueGalleryIds: List<String> = emptyList(),
    val queueGalleryTitles: List<String> = emptyList(),
    val videos: List<Video> = emptyList(),
    val currentIndex: Int = 0,
    val loadToken: Long = 0L,
    val pageReloadToken: Long = 0L,
    val playerAction: PlayerAction? = null,
    val isPlayerReady: Boolean = false,
    val playbackState: PlayerPlaybackState = PlayerPlaybackState.LOADING,
    val autoplayRequested: Boolean = true,
    val autoplayBlocked: Boolean = false,
    val pausedByLifecycle: Boolean = false,
    val error: PlayerError? = null,
) {
    val currentVideo: Video?
        get() = videos.getOrNull(currentIndex)

    val currentVideoId: String?
        get() = currentVideo?.youtubeVideoId

    val hasPrevious: Boolean
        get() = currentIndex > 0 && videos.isNotEmpty()

    val hasNext: Boolean
        get() = currentIndex < videos.lastIndex

    val isPlaying: Boolean
        get() = playbackState == PlayerPlaybackState.PLAYING

    val autoplayOnLoad: Boolean
        get() = autoplayRequested && !pausedByLifecycle

    val showPlayOverlay: Boolean
        get() = currentVideo != null &&
            error == null &&
            (autoplayBlocked || pausedByLifecycle)
}

class PlayerViewModel(
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val _effects = Channel<PlayerEffect>(Channel.BUFFERED)
    val effects: Flow<PlayerEffect> = _effects.receiveAsFlow()

    private var actionCounter = 0L

    fun bindPlaylist(gallery: Gallery, initialIndex: Int) {
        bindQueue(
            queue = gallery.videos.map { video ->
                PlayerQueueItem(
                    galleryId = gallery.id,
                    galleryTitle = gallery.title,
                    video = video,
                )
            },
            initialIndex = initialIndex,
            queueKey = galleryQueueKey(gallery.id),
        )
    }

    /**
     * Binds the queue that the player walks through, together with the entry to
     * start at. Calling it again with the same [queueKey] keeps the current
     * position, so recomposition does not restart playback.
     */
    fun bindQueue(queue: List<PlayerQueueItem>, initialIndex: Int, queueKey: String) {
        val current = _uiState.value
        if (current.queueKey == queueKey && current.videos.isNotEmpty()) {
            return
        }

        val videos = queue.map { it.video }
        val savedQueueKey = savedStateHandle.get<String>(KEY_QUEUE_KEY)
        val savedIndex = if (savedQueueKey == queueKey) {
            savedStateHandle.get<Int>(KEY_CURRENT_INDEX) ?: initialIndex
        } else {
            initialIndex
        }
        val clampedIndex = if (videos.isEmpty()) {
            0
        } else {
            savedIndex.coerceIn(0, videos.lastIndex)
        }
        savedStateHandle[KEY_QUEUE_KEY] = queueKey
        savedStateHandle[KEY_CURRENT_INDEX] = clampedIndex

        val initialVideo = videos.getOrNull(clampedIndex)
        val initialError = if (initialVideo != null && initialVideo.youtubeVideoId == null) {
            PlayerError.VideoUnavailable(code = ERROR_INVALID_PARAMETER)
        } else {
            null
        }
        val initialItem = queue.getOrNull(clampedIndex)

        _uiState.update {
            it.copy(
                galleryId = initialItem?.galleryId.orEmpty(),
                galleryTitle = initialItem?.galleryTitle.orEmpty(),
                queueKey = queueKey,
                queueGalleryIds = queue.map { item -> item.galleryId },
                queueGalleryTitles = queue.map { item -> item.galleryTitle },
                videos = videos,
                currentIndex = clampedIndex,
                loadToken = it.loadToken + 1L,
                autoplayRequested = initialError == null,
                autoplayBlocked = false,
                pausedByLifecycle = false,
                playbackState = if (initialError != null) {
                    PlayerPlaybackState.ERROR
                } else {
                    PlayerPlaybackState.LOADING
                },
                error = initialError,
            )
        }

        if (initialError != null) {
            _effects.trySend(
                PlayerEffect.ShowErrorSnackbar(
                    error = initialError,
                ),
            )
        }
    }

    fun next() {
        val state = _uiState.value
        if (!state.hasNext) return
        selectIndex(state.currentIndex + 1)
    }

    fun previous() {
        val state = _uiState.value
        if (!state.hasPrevious) return
        selectIndex(state.currentIndex - 1)
    }

    fun play() {
        val state = _uiState.value
        if (state.currentVideo == null) return
        if (state.error != null) {
            retry()
            return
        }
        val token = ++actionCounter
        _uiState.update {
            it.copy(
                autoplayRequested = true,
                autoplayBlocked = false,
                pausedByLifecycle = false,
                playbackState = PlayerPlaybackState.BUFFERING,
                playerAction = PlayerAction.Play(token),
            )
        }
    }

    fun pause() {
        val state = _uiState.value
        if (state.currentVideo == null) return
        val token = ++actionCounter
        _uiState.update {
            it.copy(
                autoplayRequested = false,
                playbackState = PlayerPlaybackState.PAUSED,
                playerAction = PlayerAction.Pause(token),
            )
        }
    }

    fun retry() {
        val state = _uiState.value
        val video = state.currentVideo ?: return
        if (video.youtubeVideoId == null) return
        if (state.error != null && !state.error.canRetry) return

        val needsPageReload = !state.isPlayerReady || state.error is PlayerError.ApiLoadFailed
        _uiState.update {
            it.copy(
                loadToken = it.loadToken + 1L,
                pageReloadToken = if (needsPageReload) it.pageReloadToken + 1L else it.pageReloadToken,
                isPlayerReady = if (needsPageReload) false else it.isPlayerReady,
                autoplayRequested = true,
                autoplayBlocked = false,
                pausedByLifecycle = false,
                playbackState = PlayerPlaybackState.LOADING,
                error = null,
            )
        }
    }

    fun onPlayerReady() {
        _uiState.update { it.copy(isPlayerReady = true) }
    }

    fun onPlayerStateChange(ytState: Int) {
        if (ytState == YT_STATE_ENDED) {
            val state = _uiState.value
            val finishedVideo = state.currentVideo
            if (finishedVideo != null) {
                _effects.trySend(
                    PlayerEffect.VideoCompleted(
                        galleryId = state.galleryId,
                        videoId = finishedVideo.id,
                    ),
                )
            }
            if (state.hasNext) {
                selectIndex(state.currentIndex + 1)
                return
            }
            if (state.videos.isNotEmpty()) {
                // Last video of the queue (playlist or Favorit) finished:
                // restart at the first video and keep playing.
                selectIndex(0)
                return
            }
        }
        _uiState.update { state ->
            when (ytState) {
                YT_STATE_PLAYING -> state.copy(
                    playbackState = PlayerPlaybackState.PLAYING,
                    autoplayRequested = true,
                    autoplayBlocked = false,
                    pausedByLifecycle = false,
                    error = null,
                )

                YT_STATE_PAUSED -> state.copy(
                    playbackState = PlayerPlaybackState.PAUSED,
                    autoplayRequested = false,
                )

                YT_STATE_BUFFERING -> state.copy(
                    playbackState = PlayerPlaybackState.BUFFERING,
                    autoplayBlocked = false,
                    error = null,
                )

                YT_STATE_ENDED -> state.copy(
                    playbackState = PlayerPlaybackState.ENDED,
                    autoplayRequested = false,
                )

                YT_STATE_CUED -> {
                    val blocked = state.autoplayRequested && !state.pausedByLifecycle
                    state.copy(
                        playbackState = PlayerPlaybackState.CUED,
                        autoplayBlocked = blocked,
                        autoplayRequested = if (blocked) false else state.autoplayRequested,
                    )
                }

                YT_STATE_UNSTARTED -> state.copy(
                    playbackState = if (state.autoplayRequested && !state.pausedByLifecycle) {
                        PlayerPlaybackState.LOADING
                    } else {
                        PlayerPlaybackState.CUED
                    },
                )

                else -> state
            }
        }
    }

    fun onAutoplayBlocked() {
        _uiState.update {
            it.copy(
                autoplayBlocked = true,
                autoplayRequested = false,
                playbackState = PlayerPlaybackState.PAUSED,
            )
        }
    }

    fun onPlayerError(errorCode: Int) {
        val mapped = mapYouTubeError(errorCode)
        _uiState.update { state ->
            state.copy(
                playbackState = PlayerPlaybackState.ERROR,
                autoplayRequested = false,
                error = mapped,
            )
        }
        _effects.trySend(
            PlayerEffect.ShowErrorSnackbar(
                error = mapped,
            ),
        )
    }

    fun onAppBackgrounded() {
        _uiState.update { state ->
            val updatedPlayback = when (state.playbackState) {
                PlayerPlaybackState.PLAYING,
                PlayerPlaybackState.BUFFERING,
                PlayerPlaybackState.LOADING,
                -> PlayerPlaybackState.PAUSED

                else -> state.playbackState
            }
            state.copy(
                pausedByLifecycle = true,
                autoplayRequested = false,
                playbackState = updatedPlayback,
            )
        }
    }

    private fun selectIndex(index: Int) {
        val state = _uiState.value
        val clamped = index.coerceIn(0, state.videos.lastIndex)
        savedStateHandle[KEY_CURRENT_INDEX] = clamped

        val video = state.videos.getOrNull(clamped)
        val invalidError = if (video != null && video.youtubeVideoId == null) {
            PlayerError.VideoUnavailable(code = ERROR_INVALID_PARAMETER)
        } else {
            null
        }

        _uiState.update {
            it.copy(
                galleryId = state.queueGalleryIds.getOrNull(clamped) ?: it.galleryId,
                galleryTitle = state.queueGalleryTitles.getOrNull(clamped) ?: it.galleryTitle,
                currentIndex = clamped,
                loadToken = it.loadToken + 1L,
                autoplayRequested = invalidError == null,
                autoplayBlocked = false,
                pausedByLifecycle = false,
                playbackState = if (invalidError != null) {
                    PlayerPlaybackState.ERROR
                } else {
                    PlayerPlaybackState.LOADING
                },
                error = invalidError,
            )
        }

        if (invalidError != null) {
            _effects.trySend(
                PlayerEffect.ShowErrorSnackbar(
                    error = invalidError,
                ),
            )
        }
    }

    companion object {
        private const val KEY_CURRENT_INDEX = "current_index"
        private const val KEY_QUEUE_KEY = "queue_key"
        const val BOOKMARKS_QUEUE_KEY = "bookmarks"

        fun galleryQueueKey(galleryId: String): String = "gallery:$galleryId"

        const val YT_STATE_UNSTARTED = -1
        const val YT_STATE_ENDED = 0
        const val YT_STATE_PLAYING = 1
        const val YT_STATE_PAUSED = 2
        const val YT_STATE_BUFFERING = 3
        const val YT_STATE_CUED = 5

        const val ERROR_API_LOAD_FAILED = -1
        const val ERROR_INVALID_PARAMETER = 2
        const val ERROR_HTML5_PLAYER = 5
        const val ERROR_NOT_FOUND = 100
        const val ERROR_EMBED_DISABLED_101 = 101
        const val ERROR_EMBED_DISABLED_150 = 150
        const val ERROR_EMBED_CONFIG_153 = 153

        fun mapYouTubeError(code: Int): PlayerError = when (code) {
            ERROR_API_LOAD_FAILED -> PlayerError.ApiLoadFailed(code)

            ERROR_EMBED_DISABLED_101,
            ERROR_EMBED_DISABLED_150,
            ERROR_EMBED_CONFIG_153,
            -> PlayerError.EmbedNotAllowed(code)

            ERROR_NOT_FOUND -> PlayerError.VideoUnavailable(code)
            else -> PlayerError.PlaybackError(code)
        }

        val Factory = viewModelFactory {
            initializer {
                PlayerViewModel(createSavedStateHandle())
            }
        }
    }
}
