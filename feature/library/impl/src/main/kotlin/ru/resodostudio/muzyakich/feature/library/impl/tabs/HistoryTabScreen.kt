package ru.resodostudio.muzyakich.feature.library.impl.tabs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.resodostudio.muzyakich.core.designsystem.icon.MuzIcons
import ru.resodostudio.muzyakich.core.designsystem.icon.filled.Delete
import ru.resodostudio.muzyakich.core.ui.DeleteConfirmationDialog
import ru.resodostudio.muzyakich.core.ui.EmptyState
import ru.resodostudio.muzyakich.core.ui.LoadingState
import ru.resodostudio.muzyakich.core.ui.PlayShuffleButtonGroup
import ru.resodostudio.muzyakich.core.ui.SwipeAction
import ru.resodostudio.muzyakich.core.ui.rememberPlaylistPlaySwipeAction
import ru.resodostudio.muzyakich.core.ui.songs
import ru.resodostudio.muzyakich.core.ui.songsInfo
import ru.resodostudio.muzyakich.core.locales.R as localesR

@Composable
internal fun HistoryTabScreen(
    innerPadding: PaddingValues,
    onSongMenuClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showClearConfirm by rememberSaveable { mutableStateOf(false) }

    if (showClearConfirm) {
        DeleteConfirmationDialog(
            title = stringResource(localesR.string.core_locales_clear_history),
            text = stringResource(localesR.string.core_locales_clear_history_confirm),
            confirmButtonText = stringResource(localesR.string.core_locales_clear),
            onConfirm = {
                viewModel.clearHistory()
                showClearConfirm = false
            },
            onDismissRequest = { showClearConfirm = false },
        )
    }

    when (val state = uiState) {
        HistoryUiState.Loading -> {
            LoadingState(
                modifier = modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            )
        }

        is HistoryUiState.Success -> {
            if (state.historySongs.isEmpty()) {
                EmptyState(
                    messageRes = localesR.string.core_locales_history_empty,
                    modifier = modifier
                        .fillMaxSize()
                        .padding(32.dp)
                        .padding(innerPadding)
                        .testTag("history_empty_state"),
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(300.dp),
                    modifier = modifier
                        .fillMaxSize()
                        .testTag("history_grid"),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = innerPadding + PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 140.dp,
                    ) + WindowInsets.navigationBars.asPaddingValues(),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PlayShuffleButtonGroup(
                                onPlayClick = { viewModel.playSongs(state.historySongs, 0, false) },
                                onShuffleClick = { viewModel.playSongs(state.historySongs, 0, true) },
                                modifier = Modifier.weight(1f),
                                buttonSize = ButtonDefaults.MediumContainerHeight,
                            )
                            TextButton(
                                onClick = { showClearConfirm = true },
                                modifier = Modifier.testTag("clear_history_button"),
                            ) {
                                Icon(
                                    imageVector = MuzIcons.Filled.Delete,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(localesR.string.core_locales_clear))
                            }
                        }
                    }

                    songs(
                        songs = state.historySongs,
                        currentMediaId = state.nowPlayingState.mediaId,
                        isPlaying = state.nowPlayingState.isPlaying,
                        onPlaySongsClick = { songs, index ->
                            viewModel.playSongs(songs, index, false)
                        },
                        onSongMenuClick = onSongMenuClick,
                        startToEndSwipeAction = { song ->
                            rememberPlaylistPlaySwipeAction(
                                song = song,
                                onSwipe = viewModel::playSongNext,
                            )
                        },
                        endToStartSwipeAction = { song ->
                            SwipeAction(
                                icon = MuzIcons.Filled.Delete,
                                backgroundColor = MaterialTheme.colorScheme.errorContainer,
                                iconColor = MaterialTheme.colorScheme.onErrorContainer,
                                action = { viewModel.removeFromHistory(song.mediaId) },
                            )
                        },
                    )

                    songsInfo(songs = state.historySongs)
                }
            }
        }
    }
}
