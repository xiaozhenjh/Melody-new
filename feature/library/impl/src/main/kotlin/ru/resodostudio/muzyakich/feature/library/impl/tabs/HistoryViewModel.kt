package ru.resodostudio.muzyakich.feature.library.impl.tabs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.resodostudio.muzyakich.core.data.repository.SongsRepository
import ru.resodostudio.muzyakich.core.media.service.MusicServiceConnection
import ru.resodostudio.muzyakich.core.model.NowPlayingState
import ru.resodostudio.muzyakich.core.model.Song
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

@HiltViewModel
internal class HistoryViewModel @Inject constructor(
    private val songsRepository: SongsRepository,
    private val musicServiceConnection: MusicServiceConnection,
) : ViewModel() {

    val uiState: StateFlow<HistoryUiState> = combine(
        songsRepository.getHistorySongs(),
        musicServiceConnection.nowPlayingState,
    ) { historySongs, nowPlayingState ->
        HistoryUiState.Success(
            historySongs = historySongs,
            nowPlayingState = nowPlayingState,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5.seconds),
        initialValue = HistoryUiState.Loading,
    )

    fun playSongs(songs: List<Song>, index: Int = 0, shuffle: Boolean = false) {
        musicServiceConnection.playSongs(songs = songs, startIndex = index, shuffle = shuffle)
    }

    fun playSongNext(song: Song) {
        musicServiceConnection.playSongsNext(listOf(song))
    }

    fun removeFromHistory(mediaId: String) {
        viewModelScope.launch {
            songsRepository.removeFromHistory(mediaId)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            songsRepository.clearHistory()
        }
    }
}

internal sealed interface HistoryUiState {
    data object Loading : HistoryUiState
    data class Success(
        val historySongs: List<Song>,
        val nowPlayingState: NowPlayingState,
    ) : HistoryUiState
}
