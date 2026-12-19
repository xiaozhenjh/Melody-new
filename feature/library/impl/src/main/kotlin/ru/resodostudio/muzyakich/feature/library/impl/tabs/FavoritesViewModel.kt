package ru.resodostudio.muzyakich.feature.library.impl.tabs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import ru.resodostudio.muzyakich.core.data.repository.PlaylistsRepository
import ru.resodostudio.muzyakich.core.data.repository.SongsRepository
import ru.resodostudio.muzyakich.core.media.service.MusicServiceConnection
import ru.resodostudio.muzyakich.core.model.NowPlayingState
import ru.resodostudio.muzyakich.core.model.Playlist
import ru.resodostudio.muzyakich.core.model.Song
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

@HiltViewModel
internal class FavoritesViewModel @Inject constructor(
    songsRepository: SongsRepository,
    playlistsRepository: PlaylistsRepository,
    private val musicServiceConnection: MusicServiceConnection,
) : ViewModel() {

    val uiState: StateFlow<FavoritesUiState> = combine(
        songsRepository.getFavoriteSongs(),
        playlistsRepository.getPlaylists(),
        musicServiceConnection.nowPlayingState,
    ) { favoriteSongs, playlists, nowPlayingState ->
        FavoritesUiState.Success(
            favoriteSongs = favoriteSongs,
            playlists = playlists,
            nowPlayingState = nowPlayingState,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5.seconds),
        initialValue = FavoritesUiState.Loading,
    )

    fun playSongs(songs: List<Song>, index: Int = 0, shuffle: Boolean = false) {
        musicServiceConnection.playSongs(songs = songs, startIndex = index, shuffle = shuffle)
    }

    fun playSongNext(song: Song) {
        musicServiceConnection.playSongsNext(listOf(song))
    }
}

internal sealed interface FavoritesUiState {
    data object Loading : FavoritesUiState
    data class Success(
        val favoriteSongs: List<Song>,
        val playlists: List<Playlist>,
        val nowPlayingState: NowPlayingState,
    ) : FavoritesUiState
}
