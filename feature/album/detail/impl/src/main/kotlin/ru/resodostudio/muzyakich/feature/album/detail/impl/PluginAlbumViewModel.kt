package ru.resodostudio.muzyakich.feature.album.detail.impl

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
import ru.resodostudio.muzyakich.core.model.PluginAlbumItem
import ru.resodostudio.muzyakich.core.model.Song
import kotlin.time.Duration.Companion.seconds

internal data class PluginAlbumUiState(
    val album: PluginAlbumItem? = null,
    val songs: List<Song> = emptyList(),
    val page: Int = 1,
    val isEnd: Boolean = true,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val nowPlayingState: NowPlayingState = NowPlayingState(),
)

@HiltViewModel(assistedFactory = PluginAlbumViewModel.Factory::class)
internal class PluginAlbumViewModel @AssistedInject constructor(
    @Assisted("platform") private val platform: String,
    @Assisted("albumId") private val albumId: String,
    private val pluginRepository: PluginRepository,
    private val musicServiceConnection: MusicServiceConnection,
) : ViewModel() {

    private val _state = MutableStateFlow(PluginAlbumUiState())

    val uiState: StateFlow<PluginAlbumUiState> = combine(
        _state,
        musicServiceConnection.nowPlayingState,
    ) { st, nowPlaying ->
        st.copy(nowPlayingState = nowPlaying)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5.seconds),
        initialValue = PluginAlbumUiState(),
    )

    init {
        loadInitial()
    }

    private fun loadInitial() {
        val cached = pluginRepository.getCachedAlbum(platform, albumId)
            ?: PluginAlbumItem(platform = platform, id = albumId, title = albumId, rawJson = "{}")
        _state.update {
            it.copy(
                album = cached,
                songs = cached.musicList,
                isLoading = cached.musicList.isEmpty(),
                error = null,
            )
        }
        viewModelScope.launch {
            pluginRepository.getAlbumInfo(cached, page = 1)
                .onSuccess { detail ->
                    val mergedAlbum = detail.albumItem ?: cached
                    pluginRepository.cacheAlbum(mergedAlbum)
                    _state.update {
                        it.copy(
                            album = mergedAlbum,
                            songs = detail.musicList.ifEmpty { cached.musicList },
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
        val album = current.album ?: return
        if (current.isLoading || current.isLoadingMore || current.isEnd) return
        val nextPage = current.page + 1
        _state.update { it.copy(isLoadingMore = true, error = null) }
        viewModelScope.launch {
            pluginRepository.getAlbumInfo(album, page = nextPage)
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
            @Assisted("albumId") albumId: String,
        ): PluginAlbumViewModel
    }
}
