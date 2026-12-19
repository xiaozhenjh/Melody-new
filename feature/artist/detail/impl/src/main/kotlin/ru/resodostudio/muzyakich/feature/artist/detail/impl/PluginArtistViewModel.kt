package ru.resodostudio.muzyakich.feature.artist.detail.impl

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
import ru.resodostudio.muzyakich.core.model.PluginArtistItem
import ru.resodostudio.muzyakich.core.model.Song
import kotlin.time.Duration.Companion.seconds

internal enum class ArtistWorksTab {
    SONGS,
    ALBUMS,
}

internal data class PluginArtistUiState(
    val artist: PluginArtistItem? = null,
    val selectedTab: ArtistWorksTab = ArtistWorksTab.SONGS,
    val songs: List<Song> = emptyList(),
    val songsPage: Int = 1,
    val songsIsEnd: Boolean = true,
    val songsLoading: Boolean = true,
    val albums: List<PluginAlbumItem> = emptyList(),
    val albumsPage: Int = 1,
    val albumsIsEnd: Boolean = true,
    val albumsLoading: Boolean = false,
    val albumsLoadedOnce: Boolean = false,
    val error: String? = null,
    val nowPlayingState: NowPlayingState = NowPlayingState(),
)

@HiltViewModel(assistedFactory = PluginArtistViewModel.Factory::class)
internal class PluginArtistViewModel @AssistedInject constructor(
    @Assisted("platform") private val platform: String,
    @Assisted("artistId") private val artistId: String,
    private val pluginRepository: PluginRepository,
    private val musicServiceConnection: MusicServiceConnection,
) : ViewModel() {

    private val _state = MutableStateFlow(PluginArtistUiState())

    val uiState: StateFlow<PluginArtistUiState> = combine(
        _state,
        musicServiceConnection.nowPlayingState,
    ) { st, nowPlaying ->
        st.copy(nowPlayingState = nowPlaying)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5.seconds),
        initialValue = PluginArtistUiState(),
    )

    init {
        val cached = pluginRepository.getCachedArtist(platform, artistId)
            ?: PluginArtistItem(platform = platform, id = artistId, name = artistId, rawJson = "{}")
        _state.update {
            it.copy(
                artist = cached,
                songs = cached.musicList,
                albums = cached.albumList,
            )
        }
        loadSongs(page = 1, append = false)
    }

    fun selectTab(tab: ArtistWorksTab) {
        _state.update { it.copy(selectedTab = tab) }
        if (tab == ArtistWorksTab.ALBUMS && !_state.value.albumsLoadedOnce) {
            loadAlbums(page = 1, append = false)
        }
    }

    fun loadMoreSongs() {
        val st = _state.value
        if (st.songsLoading || st.songsIsEnd) return
        loadSongs(page = st.songsPage + 1, append = true)
    }

    fun loadMoreAlbums() {
        val st = _state.value
        if (st.albumsLoading || st.albumsIsEnd) return
        loadAlbums(page = st.albumsPage + 1, append = true)
    }

    private fun loadSongs(page: Int, append: Boolean) {
        val artist = _state.value.artist ?: return
        _state.update { it.copy(songsLoading = true, error = null) }
        viewModelScope.launch {
            pluginRepository.getArtistWorksSongs(artist, page)
                .onSuccess { paged ->
                    _state.update { st ->
                        val merged = if (append) (st.songs + paged.data).distinctBy { it.mediaId } else paged.data.ifEmpty { st.songs }
                        st.copy(
                            songs = merged,
                            songsPage = page,
                            songsIsEnd = paged.isEnd || paged.data.isEmpty(),
                            songsLoading = false,
                        )
                    }
                }
                .onFailure { err ->
                    _state.update { it.copy(songsLoading = false, error = err.message) }
                }
        }
    }

    private fun loadAlbums(page: Int, append: Boolean) {
        val artist = _state.value.artist ?: return
        _state.update { it.copy(albumsLoading = true, albumsLoadedOnce = true, error = null) }
        viewModelScope.launch {
            pluginRepository.getArtistWorksAlbums(artist, page)
                .onSuccess { paged ->
                    _state.update { st ->
                        val merged = if (append) {
                            (st.albums + paged.data).distinctBy { "${it.platform}::${it.id}" }
                        } else {
                            paged.data.ifEmpty { st.albums }
                        }
                        st.copy(
                            albums = merged,
                            albumsPage = page,
                            albumsIsEnd = paged.isEnd || paged.data.isEmpty(),
                            albumsLoading = false,
                        )
                    }
                }
                .onFailure { err ->
                    _state.update { it.copy(albumsLoading = false, error = err.message) }
                }
        }
    }

    fun playSongs(songs: List<Song>, index: Int = 0, shuffle: Boolean = false) {
        musicServiceConnection.playSongs(songs = songs, startIndex = index, shuffle = shuffle)
    }

    fun playSongNext(song: Song) {
        musicServiceConnection.playSongsNext(listOf(song))
    }

    fun cacheAlbum(album: PluginAlbumItem) {
        pluginRepository.cacheAlbum(album)
    }

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("platform") platform: String,
            @Assisted("artistId") artistId: String,
        ): PluginArtistViewModel
    }
}
