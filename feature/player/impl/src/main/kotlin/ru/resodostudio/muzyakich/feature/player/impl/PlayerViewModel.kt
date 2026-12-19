package ru.resodostudio.muzyakich.feature.player.impl

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.resodostudio.muzyakich.core.data.repository.PluginRepository
import ru.resodostudio.muzyakich.core.data.repository.SongsRepository
import ru.resodostudio.muzyakich.core.domain.CheckAndShowReviewUseCase
import ru.resodostudio.muzyakich.core.media.service.MusicServiceConnection
import ru.resodostudio.muzyakich.core.model.LyricSource
import ru.resodostudio.muzyakich.core.model.MusicComment
import ru.resodostudio.muzyakich.core.model.QueueSong
import ru.resodostudio.muzyakich.core.model.Song
import ru.resodostudio.muzyakich.core.model.SortBy
import ru.resodostudio.muzyakich.core.model.SortOrder
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

internal sealed interface LyricUiState {
    data object Loading : LyricUiState
    data object Empty : LyricUiState
    data class Loaded(val source: LyricSource) : LyricUiState
}

internal data class CommentsUiState(
    val visible: Boolean = false,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val comments: List<MusicComment> = emptyList(),
    val page: Int = 1,
    val isEnd: Boolean = true,
    val error: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
internal class PlayerViewModel @Inject constructor(
    private val songsRepository: SongsRepository,
    private val pluginRepository: PluginRepository,
    private val musicServiceConnection: MusicServiceConnection,
    private val checkAndShowReviewUseCase: CheckAndShowReviewUseCase,
) : ViewModel() {

    val player = musicServiceConnection.playerState
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5.seconds),
            initialValue = null,
        )

    private val currentSongFlow = musicServiceConnection.nowPlayingState
        .map { it.mediaId }
        .flatMapLatest { mediaId ->
            if (mediaId.isBlank()) flowOf(null) else songsRepository.getSong(mediaId)
        }

    val playerUiState = combine(
        musicServiceConnection.nowPlayingState,
        currentSongFlow,
        pluginRepository.plugins,
        songsRepository.getSongs(sortBy = SortBy.TITLE, sortOrder = SortOrder.ASCENDING),
    ) { nowPlayingState, currentSong, plugins, songs ->
        if (nowPlayingState.mediaId.isBlank()) {
            PlayerUiState.Error
        } else if (currentSong == null) {
            PlayerUiState.Loading
        } else {
            val canShowComments = currentSong.isPluginSong && plugins.any {
                it.isEnabled && it.platform == currentSong.platform && it.capabilities.hasGetMusicComments
            }
            PlayerUiState.Success(
                playingQueue = nowPlayingState.playingQueue,
                currentSong = currentSong,
                songs = songs,
                playWhenReady = nowPlayingState.playWhenReady,
                canShowComments = canShowComments,
            )
        }
    }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5.seconds),
            initialValue = PlayerUiState.Loading,
        )

    private val _lyricUiState = MutableStateFlow<LyricUiState>(LyricUiState.Empty)
    val lyricUiState: StateFlow<LyricUiState> = _lyricUiState.asStateFlow()

    private val _commentsUiState = MutableStateFlow(CommentsUiState())
    val commentsUiState: StateFlow<CommentsUiState> = _commentsUiState.asStateFlow()

    private var currentLoadedSong: Song? = null
    private val lyricRetryTrigger = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            combine(
                currentSongFlow,
                pluginRepository.plugins,
                lyricRetryTrigger,
            ) { song, plugins, retryCount ->
                val pluginReady = song != null && plugins.any {
                    it.platform == song.platform && it.capabilities.hasGetLyric
                }
                Triple(song, pluginReady, retryCount)
            }
                .distinctUntilChanged { old, new ->
                    old.first?.mediaId == new.first?.mediaId &&
                        old.first?.rawJson == new.first?.rawJson &&
                        old.second == new.second &&
                        old.third == new.third
                }
                .collectLatest { (song, _, _) ->
                    val mediaChanged = currentLoadedSong?.mediaId != song?.mediaId
                    currentLoadedSong = song
                    if (mediaChanged) {
                        _commentsUiState.value = CommentsUiState()
                    }
                    if (song == null || !song.isPluginSong) {
                        _lyricUiState.value = LyricUiState.Empty
                        return@collectLatest
                    }
                    if (!mediaChanged && _lyricUiState.value is LyricUiState.Loaded) {
                        return@collectLatest
                    }
                    _lyricUiState.value = LyricUiState.Loading
                    val result = pluginRepository.getLyric(song)
                    result.onFailure { err ->
                        Log.w("PlayerViewModel", "Failed to load lyrics for ${song.mediaId}", err)
                    }
                    val source = result.getOrNull()
                    _lyricUiState.value = if (source != null && source.lines.isNotEmpty()) {
                        LyricUiState.Loaded(source)
                    } else {
                        LyricUiState.Empty
                    }
                }
        }
    }

    fun retryLyricsIfEmpty() {
        val song = currentLoadedSong ?: return
        if (!song.isPluginSong) return
        if (_lyricUiState.value is LyricUiState.Empty) {
            lyricRetryTrigger.update { it + 1 }
        }
    }

    fun skipToSong(uid: String) = musicServiceConnection.skipToSong(uid)

    fun removeSong(uid: String) = musicServiceConnection.removeSongFromQueue(uid)

    fun moveSong(fromUid: String, toUid: String) = musicServiceConnection.moveSong(fromUid, toUid)

    fun setSongFavorite(song: Song, isFavorite: Boolean, activity: Activity) {
        viewModelScope.launch {
            songsRepository.toggleFavorite(song, isFavorite)
            checkAndShowReviewUseCase(activity)
        }
    }

    fun openComments() {
        val song = currentLoadedSong ?: return
        _commentsUiState.update {
            it.copy(
                visible = true,
                isLoading = true,
                comments = emptyList(),
                page = 1,
                isEnd = true,
                error = null,
            )
        }
        viewModelScope.launch {
            pluginRepository.getMusicComments(song, page = 1)
                .onSuccess { paged ->
                    _commentsUiState.update {
                        it.copy(
                            isLoading = false,
                            comments = paged.data,
                            page = 1,
                            isEnd = paged.isEnd || paged.data.isEmpty(),
                            error = null,
                        )
                    }
                }
                .onFailure { err ->
                    _commentsUiState.update {
                        it.copy(isLoading = false, error = err.message)
                    }
                }
        }
    }

    fun loadMoreComments() {
        val song = currentLoadedSong ?: return
        val current = _commentsUiState.value
        if (current.isLoading || current.isLoadingMore || current.isEnd) return
        val nextPage = current.page + 1
        _commentsUiState.update { it.copy(isLoadingMore = true, error = null) }
        viewModelScope.launch {
            pluginRepository.getMusicComments(song, page = nextPage)
                .onSuccess { paged ->
                    _commentsUiState.update {
                        it.copy(
                            isLoadingMore = false,
                            comments = it.comments + paged.data,
                            page = nextPage,
                            isEnd = paged.isEnd || paged.data.isEmpty(),
                        )
                    }
                }
                .onFailure { err ->
                    _commentsUiState.update {
                        it.copy(isLoadingMore = false, error = err.message)
                    }
                }
        }
    }

    fun closeComments() {
        _commentsUiState.update { it.copy(visible = false) }
    }
}

sealed interface PlayerUiState {

    data object Loading : PlayerUiState

    data object Error : PlayerUiState

    data class Success(
        val playingQueue: List<QueueSong>,
        val currentSong: Song,
        val songs: List<Song>,
        val playWhenReady: Boolean,
        val canShowComments: Boolean = false,
    ) : PlayerUiState
}
