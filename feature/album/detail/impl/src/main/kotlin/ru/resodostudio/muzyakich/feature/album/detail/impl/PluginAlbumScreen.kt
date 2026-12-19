package ru.resodostudio.muzyakich.feature.album.detail.impl

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.resodostudio.muzyakich.core.designsystem.component.MuzFilledTonalIconButton
import ru.resodostudio.muzyakich.core.designsystem.icon.MuzIcons
import ru.resodostudio.muzyakich.core.designsystem.icon.rounded.Album
import ru.resodostudio.muzyakich.core.designsystem.icon.rounded.ArrowBack
import ru.resodostudio.muzyakich.core.designsystem.theme.DynamicMuzTheme
import ru.resodostudio.muzyakich.core.ui.ArtworkBackground
import ru.resodostudio.muzyakich.core.ui.LoadingState
import ru.resodostudio.muzyakich.core.ui.PlayShuffleButtonGroup
import ru.resodostudio.muzyakich.core.ui.rememberPlaylistPlaySwipeAction
import ru.resodostudio.muzyakich.core.ui.songs
import ru.resodostudio.muzyakich.core.ui.songsInfo
import ru.resodostudio.muzyakich.core.locales.R as localesR

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PluginAlbumScreen(
    onBackClick: () -> Unit,
    onSongMenuClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PluginAlbumViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val album = uiState.album
    val artworkUri = album?.artwork.orEmpty()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val listState = rememberLazyGridState()
    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 750
        }
    }

    DynamicMuzTheme(artworkUri = artworkUri) {
        Scaffold(
            modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            topBar = {
                val containerColor = if (isScrolled) MaterialTheme.colorScheme.surface else Color.Transparent
                CenterAlignedTopAppBar(
                    title = {
                        AnimatedVisibility(
                            visible = isScrolled,
                            enter = fadeIn(),
                            exit = fadeOut(),
                        ) {
                            Text(
                                text = album?.title.orEmpty(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    navigationIcon = {
                        MuzFilledTonalIconButton(
                            icon = MuzIcons.Rounded.ArrowBack,
                            onClick = onBackClick,
                            contentDescription = stringResource(localesR.string.core_locales_back),
                            modifier = Modifier.padding(start = 8.dp),
                            tooltipPosition = TooltipAnchorPosition.Right,
                            colors = if (isScrolled) {
                                IconButtonDefaults.iconButtonVibrantColors()
                            } else {
                                IconButtonDefaults.filledTonalIconButtonColors()
                            },
                            containerSize = IconButtonDefaults.smallContainerSize(IconButtonDefaults.IconButtonWidthOption.Narrow),
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = containerColor,
                        scrolledContainerColor = containerColor,
                    ),
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { paddingValues ->
            Box(modifier = Modifier.fillMaxSize()) {
                ArtworkBackground(
                    artworkUri = artworkUri,
                    sharedElementId = "plugin_album_${album?.platform}_${album?.id}",
                    placeholderIcon = MuzIcons.Rounded.Album,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val isHeaderVisible = listState.firstVisibleItemIndex == 0
                            translationY = if (isHeaderVisible) {
                                -listState.firstVisibleItemScrollOffset.toFloat()
                            } else {
                                -10000f
                            }
                            alpha = if (isHeaderVisible) 1f else 0f
                        },
                )
                LazyVerticalGrid(
                    state = listState,
                    columns = GridCells.Adaptive(300.dp),
                    contentPadding = PaddingValues(bottom = 104.dp + paddingValues.calculateBottomPadding()),
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column {
                            Spacer(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f),
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp, top = 32.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = album?.title.orEmpty(),
                                    style = MaterialTheme.typography.headlineMedium,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val subtitle = listOfNotNull(
                                    album?.artist?.takeIf { it.isNotBlank() },
                                    album?.date?.takeIf { it.isNotBlank() },
                                    album?.platform,
                                ).joinToString(" · ")
                                if (subtitle.isNotBlank()) {
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (!album?.description.isNullOrBlank()) {
                                    Text(
                                        text = album?.description.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 4.dp),
                                    )
                                }
                            }
                        }
                    }

                    item(span = { GridItemSpan(maxLineSpan) }) {
                        PlayShuffleButtonGroup(
                            onPlayClick = { viewModel.playSongs(uiState.songs, 0, false) },
                            onShuffleClick = { viewModel.playSongs(uiState.songs, 0, true) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            buttonSize = ButtonDefaults.MediumContainerHeight,
                            enabled = uiState.songs.isNotEmpty(),
                        )
                    }

                    if (uiState.isLoading && uiState.songs.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            LoadingState(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                            )
                        }
                    } else if (uiState.error != null && uiState.songs.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                text = uiState.error.orEmpty(),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                    } else {
                        songs(
                            songs = uiState.songs,
                            currentMediaId = uiState.nowPlayingState.mediaId,
                            isPlaying = uiState.nowPlayingState.isPlaying,
                            onPlaySongsClick = { songs, index ->
                                viewModel.playSongs(songs, index, false)
                            },
                            onSongMenuClick = onSongMenuClick,
                            modifier = Modifier.padding(horizontal = 16.dp),
                            startToEndSwipeAction = { song ->
                                rememberPlaylistPlaySwipeAction(
                                    song = song,
                                    onSwipe = viewModel::playSongNext,
                                )
                            },
                        )

                        if (!uiState.isEnd) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    OutlinedButton(
                                        onClick = viewModel::loadMore,
                                        enabled = !uiState.isLoadingMore,
                                    ) {
                                        if (uiState.isLoadingMore) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        } else {
                                            Text(stringResource(localesR.string.core_locales_load_more))
                                        }
                                    }
                                }
                            }
                        }

                        songsInfo(
                            songs = uiState.songs,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
            }
        }
    }
}
