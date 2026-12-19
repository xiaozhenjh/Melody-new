package ru.resodostudio.muzyakich.feature.playlist.detail.impl

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.resodostudio.muzyakich.core.data.repository.PluginRepository
import ru.resodostudio.muzyakich.core.media.service.MusicServiceConnection
import ru.resodostudio.muzyakich.core.model.NowPlayingState
import ru.resodostudio.muzyakich.core.model.PluginPlaylistItem
import ru.resodostudio.muzyakich.core.model.Song
import kotlin.time.Duration.Companion.seconds

internal data class PluginPlaylistUiState(
    val playlist: PluginPlaylistItem? = null,
    val songs: List<Song> = emptyList(),
    val page: Int = 1,
    val isEnd: Boolean = true,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val nowPlayingState: NowPlayingState = NowPlayingState(),
)

@HiltViewModel(assistedFactory = PluginPlaylistViewModel.Factory::class)
internal class PluginPlaylistViewModel @AssistedInject constructor(
    @Assisted("platform") private val platform: String,
    @Assisted("playlistId") private val playlistId: String,
    @Assisted private val isTopList: Boolean,
    private val pluginRepository: PluginRepository,
    private val musicServiceConnection: MusicServiceConnection,
) : ViewModel() {

    private val _state = MutableStateFlow(PluginPlaylistUiState())

    val uiState: StateFlow<PluginPlaylistUiState> = combine(
        _state,
        musicServiceConnection.nowPlayingState,
    ) { st, nowPlaying ->
        st.copy(nowPlayingState = nowPlaying)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5.seconds),
        initialValue = PluginPlaylistUiState(),
    )

    init {
        loadInitial()
    }

    private fun loadInitial() {
        val cachedEntry = pluginRepository.getCachedPlaylist(platform, playlistId)
        val cachedItem = cachedEntry?.first
            ?: PluginPlaylistItem(platform = platform, id = playlistId, title = playlistId, rawJson = "{}")
        val effectiveTopList = cachedEntry?.second ?: isTopList
        _state.update {
            it.copy(
                playlist = cachedItem,
                songs = cachedItem.musicList,
                isLoading = cachedItem.musicList.isEmpty(),
                error = null,
            )
        }
        if (playlistId.startsWith("imported_") && cachedItem.musicList.isNotEmpty()) {
            _state.update { it.copy(isLoading = false, isEnd = true) }
            return
        }
        viewModelScope.launch {
            val result = if (effectiveTopList) {
                pluginRepository.getTopListDetail(cachedItem, page = 1)
            } else {
                pluginRepository.getPlaylistInfo(cachedItem, page = 1)
            }
            result
                .onSuccess { detail ->
                    val merged = detail.playlistItem ?: cachedItem
                    pluginRepository.cachePlaylist(merged, effectiveTopList)
                    _state.update {
                        it.copy(
                            playlist = merged,
                            songs = detail.musicList.ifEmpty { cachedItem.musicList },
                            page = 1,
                            isEnd = detail.isEnd,
                            isLoading = false,
                            error = null,
                        )
                    }
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = if (it.songs.isEmpty()) err.message else null,
                        )
                    }
                }
        }
    }

    fun loadMore() {
        val current = _state.value
        val item = current.playlist ?: return
        if (current.isLoading || current.isLoadingMore || current.isEnd) return
        val nextPage = current.page + 1
        _state.update { it.copy(isLoadingMore = true, error = null) }
        viewModelScope.launch {
            val result = if (isTopList) {
                pluginRepository.getTopListDetail(item, page = nextPage)
            } else {
                pluginRepository.getPlaylistInfo(item, page = nextPage)
            }
            result
                .onSuccess { detail ->
                    _state.update { st ->
                        val merged = (st.songs + detail.musicList).distinctBy { it.mediaId }
                        st.copy(
                            songs = merged,
                            page = nextPage,
                            isEnd = detail.isEnd || detail.musicList.isEmpty(),
                            isLoadingMore = false,
                        )
                    }
                }
                .onFailure { err ->
                    _state.update { it.copy(isLoadingMore = false, error = err.message) }
                }
        }
    }

    fun playSongs(songs: List<Song>, index: Int = 0, shuffle: Boolean = false) {
        musicServiceConnection.playSongs(songs = songs, startIndex = index, shuffle = shuffle)
    }

    fun playSongNext(song: Song) {
        musicServiceConnection.playSongsNext(listOf(song))
    }

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("platform") platform: String,
            @Assisted("playlistId") playlistId: String,
            isTopList: Boolean,
        ): PluginPlaylistViewModel
    }
}
