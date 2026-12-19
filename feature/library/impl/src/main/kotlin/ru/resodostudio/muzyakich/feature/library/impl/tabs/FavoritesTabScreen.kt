package ru.resodostudio.muzyakich.feature.library.impl.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import coil3.compose.SubcomposeAsyncImage
import ru.resodostudio.muzyakich.core.designsystem.icon.MuzIcons
import ru.resodostudio.muzyakich.core.designsystem.icon.rounded.LibraryMusic
import ru.resodostudio.muzyakich.core.model.Playlist
import ru.resodostudio.muzyakich.core.model.Song
import ru.resodostudio.muzyakich.core.ui.EmptyState
import ru.resodostudio.muzyakich.core.ui.LoadingState
import ru.resodostudio.muzyakich.core.ui.PlayShuffleButtonGroup
import ru.resodostudio.muzyakich.core.ui.rememberPlaylistPlaySwipeAction
import ru.resodostudio.muzyakich.core.ui.songs
import ru.resodostudio.muzyakich.core.ui.songsInfo
import kotlin.uuid.Uuid
import ru.resodostudio.muzyakich.core.locales.R as localesR

@Composable
internal fun FavoritesTabScreen(
    innerPadding: PaddingValues,
    onPlaylistClick: (Uuid) -> Unit,
    onSongMenuClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FavoritesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    when (val state = uiState) {
        FavoritesUiState.Loading -> {
            LoadingState(
                modifier = modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            )
        }

        is FavoritesUiState.Success -> {
            if (state.favoriteSongs.isEmpty() && state.playlists.isEmpty()) {
                EmptyState(
                    messageRes = localesR.string.core_locales_favorites_empty,
                    modifier = modifier
                        .fillMaxSize()
                        .padding(32.dp)
                        .padding(innerPadding)
                        .testTag("favorites_empty_state"),
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(300.dp),
                    modifier = modifier
                        .fillMaxSize()
                        .testTag("favorites_grid"),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = innerPadding + PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 140.dp,
                    ) + WindowInsets.navigationBars.asPaddingValues(),
                ) {
                    if (state.playlists.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(bottom = 12.dp),
                            ) {
                                Text(
                                    text = stringResource(localesR.string.core_locales_playlists),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(
                                        items = state.playlists,
                                        key = { it.uuid.toString() },
                                    ) { playlist ->
                                        PlaylistMiniCard(
                                            playlist = playlist,
                                            onClick = { onPlaylistClick(playlist.uuid) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (state.favoriteSongs.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(bottom = 8.dp),
                            ) {
                                if (state.playlists.isNotEmpty()) {
                                    Text(
                                        text = stringResource(localesR.string.core_locales_favorites),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                }
                                PlayShuffleButtonGroup(
                                    onPlayClick = { viewModel.playSongs(state.favoriteSongs, 0, false) },
                                    onShuffleClick = { viewModel.playSongs(state.favoriteSongs, 0, true) },
                                    modifier = Modifier.fillMaxWidth(),
                                    buttonSize = ButtonDefaults.MediumContainerHeight,
                                )
                            }
                        }

                        songs(
                            songs = state.favoriteSongs,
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
                        )

                        songsInfo(songs = state.favoriteSongs)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistMiniCard(
    playlist: Playlist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedCard(
        onClick = dropUnlessResumed { onClick() },
        modifier = modifier
            .width(136.dp)
            .testTag("favorite_playlist_card_${playlist.uuid}"),
    ) {
        Column {
            SubcomposeAsyncImage(
                model = playlist.coverFilePath,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(MaterialTheme.shapes.medium),
                error = {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        Icon(
                            imageVector = MuzIcons.Rounded.LibraryMusic,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(0.35f),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = playlist.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = pluralStringResource(
                        localesR.plurals.core_locales_number_of_songs,
                        playlist.songs.size,
                        playlist.songs.size,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
