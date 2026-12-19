package ru.resodostudio.muzyakich.feature.library.impl.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.SubcomposeAsyncImage
import ru.resodostudio.muzyakich.core.designsystem.component.MuzSegmentedListItem
import ru.resodostudio.muzyakich.core.designsystem.icon.MuzIcons
import ru.resodostudio.muzyakich.core.designsystem.icon.rounded.Album
import ru.resodostudio.muzyakich.core.designsystem.icon.rounded.Artist
import ru.resodostudio.muzyakich.core.designsystem.icon.rounded.Close
import ru.resodostudio.muzyakich.core.designsystem.icon.rounded.LibraryMusic
import ru.resodostudio.muzyakich.core.designsystem.icon.rounded.Link
import ru.resodostudio.muzyakich.core.designsystem.icon.rounded.Search
import ru.resodostudio.muzyakich.core.model.PluginAlbumItem
import ru.resodostudio.muzyakich.core.model.PluginArtistItem
import ru.resodostudio.muzyakich.core.model.PluginInfo
import ru.resodostudio.muzyakich.core.model.PluginPlaylistItem
import ru.resodostudio.muzyakich.core.model.SearchType
import ru.resodostudio.muzyakich.core.ui.EmptyState
import ru.resodostudio.muzyakich.core.ui.LoadingState
import ru.resodostudio.muzyakich.core.ui.SongItem
import ru.resodostudio.muzyakich.core.ui.rememberPlaylistPlaySwipeAction
import ru.resodostudio.muzyakich.core.locales.R as localesR

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SearchTabScreen(
    innerPadding: PaddingValues,
    onSongMenuClick: (String) -> Unit,
    onPluginAlbumClick: (platform: String, albumId: String) -> Unit,
    onPluginArtistClick: (platform: String, artistId: String) -> Unit,
    onPluginPlaylistClick: (platform: String, playlistId: String, isTopList: Boolean) -> Unit,
    onOpenSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val combined by viewModel.uiState.collectAsStateWithLifecycle()
    val state = combined.screen
    val enabledPlugins = combined.enabledPlugins
    val keyboardController = LocalSoftwareKeyboardController.current

    var showImportDialog by rememberSaveable { mutableStateOf(false) }

    val importCapablePlugins = remember(enabledPlugins) {
        enabledPlugins.filter { it.capabilities.hasImportMusicItem || it.capabilities.hasImportPlaylist }
    }

    if (showImportDialog && importCapablePlugins.isNotEmpty()) {
        ImportProtocolDialog(
            plugins = importCapablePlugins,
            isLoading = state.importLoading,
            error = state.importError,
            onDismiss = {
                viewModel.clearImportError()
                showImportDialog = false
            },
            onImportMusic = { platform, urlLike ->
                viewModel.importMusic(platform, urlLike) { song ->
                    showImportDialog = false
                    viewModel.playSongs(listOf(song), 0)
                }
            },
            onImportPlaylist = { platform, urlLike ->
                viewModel.importPlaylist(platform, urlLike) { playlist ->
                    showImportDialog = false
                    onPluginPlaylistClick(playlist.platform, playlist.id, false)
                }
            },
        )
    }

    val bottomClearance = innerPadding + PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = 8.dp,
        bottom = 140.dp,
    ) + WindowInsets.navigationBars.asPaddingValues()

    if (enabledPlugins.isEmpty()) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(bottomClearance)
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            EmptyState(
                messageRes = localesR.string.core_locales_enable_plugins_hint,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onOpenSettingsClick,
                modifier = Modifier.testTag("open_settings_from_search_button"),
            ) {
                Text(stringResource(localesR.string.core_locales_settings))
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("search_list"),
        contentPadding = bottomClearance,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.queryInput,
                    onValueChange = viewModel::onQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_input_field"),
                    placeholder = {
                        Text(
                            text = stringResource(localesR.string.core_locales_search_hint),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    singleLine = true,
                    shape = CircleShape,
                    leadingIcon = {
                        Icon(
                            imageVector = MuzIcons.Rounded.Search,
                            contentDescription = stringResource(localesR.string.core_locales_search),
                        )
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (state.queryInput.isNotEmpty()) {
                                IconButton(
                                    onClick = viewModel::clearSearch,
                                    modifier = Modifier.testTag("clear_search_button"),
                                ) {
                                    Icon(
                                        imageVector = MuzIcons.Rounded.Close,
                                        contentDescription = stringResource(localesR.string.core_locales_clear),
                                    )
                                }
                            } else if (importCapablePlugins.isNotEmpty()) {
                                IconButton(
                                    onClick = { showImportDialog = true },
                                    modifier = Modifier.testTag("open_import_dialog_button"),
                                ) {
                                    Icon(
                                        imageVector = MuzIcons.Rounded.Link,
                                        contentDescription = stringResource(localesR.string.core_locales_import_music),
                                    )
                                }
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            keyboardController?.hide()
                            viewModel.submitSearch()
                        },
                    ),
                )

                val searchTypes = SearchType.entries
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(searchTypes, key = { it.key }) { type ->
                        val labelRes = when (type) {
                            SearchType.MUSIC -> localesR.string.core_locales_search_type_music
                            SearchType.ALBUM -> localesR.string.core_locales_search_type_album
                            SearchType.ARTIST -> localesR.string.core_locales_search_type_artist
                            SearchType.PLAYLIST -> localesR.string.core_locales_search_type_playlist
                            SearchType.LYRIC -> localesR.string.core_locales_search_type_lyric
                        }
                        FilterChip(
                            selected = state.selectedType == type,
                            onClick = { viewModel.selectSearchType(type) },
                            label = { Text(stringResource(labelRes)) },
                            modifier = Modifier.testTag("search_type_chip_${type.key}"),
                        )
                    }
                }

                val supportingPlugins = remember(enabledPlugins, state.selectedType) {
                    enabledPlugins.filter {
                        it.capabilities.hasSearch && state.selectedType in it.supportedSearchType
                    }
                }
                if (supportingPlugins.isNotEmpty() && state.submittedQuery.isNotBlank()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (supportingPlugins.size > 1) {
                            item {
                                FilterChip(
                                    selected = state.selectedPlatform == null,
                                    onClick = { viewModel.selectSearchPlatform(null) },
                                    label = { Text(stringResource(localesR.string.core_locales_all_plugins)) },
                                    modifier = Modifier.testTag("search_platform_chip_all"),
                                )
                            }
                        }
                        items(supportingPlugins, key = { it.platform }) { plugin ->
                            FilterChip(
                                selected = state.selectedPlatform == plugin.platform,
                                onClick = { viewModel.selectSearchPlatform(plugin.platform) },
                                label = { Text(plugin.platform) },
                                modifier = Modifier.testTag("search_platform_chip_${plugin.platform}"),
                            )
                        }
                    }
                }
            }
        }

        if (state.submittedQuery.isNotBlank()) {
            if (state.isSearching) {
                item {
                    LoadingState(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                    )
                }
            } else {
                when (state.selectedType) {
                    SearchType.MUSIC -> {
                        if (state.musicResults.isEmpty()) {
                            item { SearchEmptySection(error = state.searchError) }
                        } else {
                            itemsIndexed(
                                items = state.musicResults,
                                key = { _, song -> song.mediaId },
                            ) { index, song ->
                                SongItem(
                                    song = song,
                                    isPlaying = combined.nowPlayingState.mediaId == song.mediaId &&
                                        combined.nowPlayingState.isPlaying,
                                    shapes = ListItemDefaults.segmentedShapes(index, state.musicResults.size),
                                    onClick = { viewModel.playSongs(state.musicResults, index) },
                                    onMenuClick = { onSongMenuClick(song.mediaId) },
                                    startToEndSwipeAction = rememberPlaylistPlaySwipeAction(
                                        song = song,
                                        onSwipe = viewModel::playSongNext,
                                    ),
                                )
                            }
                        }
                    }

                    SearchType.LYRIC -> {
                        if (state.lyricResults.isEmpty()) {
                            item { SearchEmptySection(error = state.searchError) }
                        } else {
                            itemsIndexed(
                                items = state.lyricResults,
                                key = { _, song -> "lyric_${song.mediaId}" },
                            ) { index, song ->
                                SongItem(
                                    song = song,
                                    isPlaying = combined.nowPlayingState.mediaId == song.mediaId &&
                                        combined.nowPlayingState.isPlaying,
                                    shapes = ListItemDefaults.segmentedShapes(index, state.lyricResults.size),
                                    onClick = { viewModel.playSongs(state.lyricResults, index) },
                                    onMenuClick = { onSongMenuClick(song.mediaId) },
                                    startToEndSwipeAction = rememberPlaylistPlaySwipeAction(
                                        song = song,
                                        onSwipe = viewModel::playSongNext,
                                    ),
                                )
                            }
                        }
                    }

                    SearchType.ALBUM -> {
                        if (state.albumResults.isEmpty()) {
                            item { SearchEmptySection(error = state.searchError) }
                        } else {
                            itemsIndexed(
                                items = state.albumResults,
                                key = { _, item -> "album_${item.platform}::${item.id}" },
                            ) { index, album ->
                                PluginAlbumRow(
                                    album = album,
                                    index = index,
                                    count = state.albumResults.size,
                                    onClick = {
                                        viewModel.cacheAlbum(album)
                                        onPluginAlbumClick(album.platform, album.id)
                                    },
                                )
                            }
                        }
                    }

                    SearchType.ARTIST -> {
                        if (state.artistResults.isEmpty()) {
                            item { SearchEmptySection(error = state.searchError) }
                        } else {
                            itemsIndexed(
                                items = state.artistResults,
                                key = { _, item -> "artist_${item.platform}::${item.id}" },
                            ) { index, artist ->
                                PluginArtistRow(
                                    artist = artist,
                                    index = index,
                                    count = state.artistResults.size,
                                    onClick = {
                                        viewModel.cacheArtist(artist)
                                        onPluginArtistClick(artist.platform, artist.id)
                                    },
                                )
                            }
                        }
                    }

                    SearchType.PLAYLIST -> {
                        if (state.playlistResults.isEmpty()) {
                            item { SearchEmptySection(error = state.searchError) }
                        } else {
                            itemsIndexed(
                                items = state.playlistResults,
                                key = { _, item -> "playlist_${item.platform}::${item.id}" },
                            ) { index, playlist ->
                                PluginPlaylistRow(
                                    playlist = playlist,
                                    index = index,
                                    count = state.playlistResults.size,
                                    onClick = {
                                        viewModel.cachePlaylist(playlist, isTopList = false)
                                        onPluginPlaylistClick(playlist.platform, playlist.id, false)
                                    },
                                )
                            }
                        }
                    }
                }

                if (state.hasMoreResults) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            OutlinedButton(
                                onClick = viewModel::loadMoreResults,
                                enabled = !state.isLoadingMore,
                                modifier = Modifier.testTag("search_load_more_button"),
                            ) {
                                if (state.isLoadingMore) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Text(stringResource(localesR.string.core_locales_load_more))
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val topListPlugins = enabledPlugins.filter { it.capabilities.hasGetTopLists }
            val recommendPlugins = enabledPlugins.filter {
                it.capabilities.hasGetRecommendPlaylistTags || it.capabilities.hasGetRecommendPlaylistsByTag
            }

            if (topListPlugins.isNotEmpty() || recommendPlugins.isNotEmpty()) {
                item {
                    val modes = buildList {
                        if (topListPlugins.isNotEmpty()) add(DiscoveryMode.TOP_LISTS)
                        if (recommendPlugins.isNotEmpty()) add(DiscoveryMode.RECOMMEND_PLAYLISTS)
                    }
                    if (modes.size > 1) {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            modes.forEachIndexed { idx, mode ->
                                val labelRes = when (mode) {
                                    DiscoveryMode.TOP_LISTS -> localesR.string.core_locales_top_lists
                                    DiscoveryMode.RECOMMEND_PLAYLISTS -> localesR.string.core_locales_recommend_playlists
                                }
                                SegmentedButton(
                                    selected = state.discoveryMode == mode,
                                    onClick = { viewModel.selectDiscoveryMode(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, modes.size),
                                    modifier = Modifier.testTag("discovery_mode_${mode.name.lowercase()}"),
                                ) {
                                    Text(stringResource(labelRes))
                                }
                            }
                        }
                    }
                }

                when (state.discoveryMode) {
                    DiscoveryMode.TOP_LISTS -> {
                        if (topListPlugins.isNotEmpty()) {
                            item {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(topListPlugins, key = { it.platform }) { plugin ->
                                        FilterChip(
                                            selected = state.selectedTopListPlatform == plugin.platform,
                                            onClick = { viewModel.selectTopListPlatform(plugin.platform) },
                                            label = { Text(plugin.platform) },
                                        )
                                    }
                                }
                            }
                            if (state.topListsLoading) {
                                item {
                                    LoadingState(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 32.dp),
                                    )
                                }
                            } else if (state.topListsError != null) {
                                item {
                                    Text(
                                        text = state.topListsError,
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(vertical = 16.dp),
                                    )
                                }
                            } else {
                                state.topLists.forEach { group ->
                                    if (!group.title.isNullOrBlank()) {
                                        item {
                                            Text(
                                                text = group.title.orEmpty(),
                                                style = MaterialTheme.typography.titleMedium,
                                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                                            )
                                        }
                                    }
                                    itemsIndexed(
                                        items = group.data,
                                        key = { _, item -> "toplist_${item.platform}::${item.id}" },
                                    ) { index, item ->
                                        PluginPlaylistRow(
                                            playlist = item,
                                            index = index,
                                            count = group.data.size,
                                            onClick = {
                                                viewModel.cachePlaylist(item, isTopList = true)
                                                onPluginPlaylistClick(item.platform, item.id, true)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    DiscoveryMode.RECOMMEND_PLAYLISTS -> {
                        if (recommendPlugins.isNotEmpty()) {
                            item {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(recommendPlugins, key = { it.platform }) { plugin ->
                                        FilterChip(
                                            selected = state.selectedRecommendPlatform == plugin.platform,
                                            onClick = { viewModel.selectRecommendPlatform(plugin.platform) },
                                            label = { Text(plugin.platform) },
                                        )
                                    }
                                }
                            }
                            val tagsResult = state.recommendTags
                            if (state.recommendTagsLoading) {
                                item {
                                    LoadingState(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 24.dp),
                                    )
                                }
                            } else if (tagsResult != null) {
                                val allTags = (tagsResult.pinned + tagsResult.data.flatMap { it.data })
                                    .distinctBy { it.id }
                                if (allTags.isNotEmpty()) {
                                    item {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            allTags.take(24).forEach { tag ->
                                                FilterChip(
                                                    selected = state.selectedTag?.id == tag.id,
                                                    onClick = { viewModel.selectRecommendTag(tag) },
                                                    label = { Text(tag.title) },
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (state.recommendPlaylistsLoading && state.recommendPlaylists.isEmpty()) {
                                item {
                                    LoadingState(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 32.dp),
                                    )
                                }
                            } else if (state.recommendError != null && state.recommendPlaylists.isEmpty()) {
                                item {
                                    Text(
                                        text = state.recommendError,
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(vertical = 16.dp),
                                    )
                                }
                            } else {
                                itemsIndexed(
                                    items = state.recommendPlaylists,
                                    key = { _, item -> "rec_${item.platform}::${item.id}" },
                                ) { index, playlist ->
                                    PluginPlaylistRow(
                                        playlist = playlist,
                                        index = index,
                                        count = state.recommendPlaylists.size,
                                        onClick = {
                                            viewModel.cachePlaylist(playlist, isTopList = false)
                                            onPluginPlaylistClick(playlist.platform, playlist.id, false)
                                        },
                                    )
                                }

                                if (!state.recommendIsEnd) {
                                    item {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            OutlinedButton(
                                                onClick = viewModel::loadMoreRecommendPlaylists,
                                                enabled = !state.recommendPlaylistsLoading,
                                            ) {
                                                if (state.recommendPlaylistsLoading) {
                                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                                } else {
                                                    Text(stringResource(localesR.string.core_locales_load_more))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchEmptySection(error: String?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (error != null) {
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            EmptyState(
                messageRes = localesR.string.core_locales_search_empty,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun PluginAlbumRow(
    album: PluginAlbumItem,
    index: Int,
    count: Int,
    onClick: () -> Unit,
) {
    MuzSegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        leadingContent = {
            PluginArtworkThumb(url = album.artwork, fallbackIcon = MuzIcons.Rounded.Album)
        },
        content = {
            Text(text = album.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        supportingContent = {
            val subtitle = listOfNotNull(album.artist?.takeIf { it.isNotBlank() }, album.platform)
                .joinToString(" · ")
            Text(text = subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
    )
}

@Composable
private fun PluginArtistRow(
    artist: PluginArtistItem,
    index: Int,
    count: Int,
    onClick: () -> Unit,
) {
    MuzSegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        leadingContent = {
            PluginArtworkThumb(
                url = artist.avatar,
                fallbackIcon = MuzIcons.Rounded.Artist,
                isCircular = true,
            )
        },
        content = {
            Text(text = artist.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        supportingContent = {
            Text(text = artist.platform, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
    )
}

@Composable
private fun PluginPlaylistRow(
    playlist: PluginPlaylistItem,
    index: Int,
    count: Int,
    onClick: () -> Unit,
) {
    MuzSegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        leadingContent = {
            PluginArtworkThumb(url = playlist.artwork, fallbackIcon = MuzIcons.Rounded.LibraryMusic)
        },
        content = {
            Text(text = playlist.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        supportingContent = {
            val songsStr = playlist.worksNum?.takeIf { it > 0 }?.let {
                pluralStringResource(localesR.plurals.core_locales_number_of_songs, it, it)
            }
            val subtitle = listOfNotNull(
                playlist.artist?.takeIf { it.isNotBlank() },
                songsStr,
                playlist.platform,
            ).joinToString(" · ")
            Text(text = subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
    )
}

@Composable
private fun PluginArtworkThumb(
    url: String?,
    fallbackIcon: ImageVector,
    isCircular: Boolean = false,
) {
    val shape = if (isCircular) CircleShape else MaterialTheme.shapes.medium
    SubcomposeAsyncImage(
        model = url,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(56.dp)
            .clip(shape),
        error = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Icon(
                    imageVector = fallbackIcon,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImportProtocolDialog(
    plugins: List<PluginInfo>,
    isLoading: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onImportMusic: (platform: String, urlLike: String) -> Unit,
    onImportPlaylist: (platform: String, urlLike: String) -> Unit,
) {
    var selectedPlugin by remember(plugins) { mutableStateOf(plugins.first()) }
    var importPlaylistMode by remember(selectedPlugin) {
        mutableStateOf(!selectedPlugin.capabilities.hasImportMusicItem && selectedPlugin.capabilities.hasImportPlaylist)
    }
    var urlInput by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (importPlaylistMode) {
                    stringResource(localesR.string.core_locales_import_playlist)
                } else {
                    stringResource(localesR.string.core_locales_import_music)
                },
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (selectedPlugin.capabilities.hasImportMusicItem && selectedPlugin.capabilities.hasImportPlaylist) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !importPlaylistMode,
                            onClick = { importPlaylistMode = false },
                            label = { Text(stringResource(localesR.string.core_locales_import_music)) },
                        )
                        FilterChip(
                            selected = importPlaylistMode,
                            onClick = { importPlaylistMode = true },
                            label = { Text(stringResource(localesR.string.core_locales_import_playlist)) },
                        )
                    }
                }
                val matchingPlugins = plugins.filter {
                    if (importPlaylistMode) it.capabilities.hasImportPlaylist else it.capabilities.hasImportMusicItem
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    matchingPlugins.forEach { plugin ->
                        FilterChip(
                            selected = selectedPlugin.platform == plugin.platform,
                            onClick = { selectedPlugin = plugin },
                            label = { Text(plugin.platform) },
                        )
                    }
                }

                val hints = if (importPlaylistMode) {
                    selectedPlugin.hints.importPlaylist
                } else {
                    selectedPlugin.hints.importMusicItem
                }
                hints.forEach { hint ->
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text(stringResource(localesR.string.core_locales_import_url_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) {
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = urlInput.trim()
                    if (trimmed.isNotEmpty()) {
                        if (importPlaylistMode) {
                            onImportPlaylist(selectedPlugin.platform, trimmed)
                        } else {
                            onImportMusic(selectedPlugin.platform, trimmed)
                        }
                    }
                },
                enabled = !isLoading && urlInput.isNotBlank(),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(stringResource(localesR.string.core_locales_confirm))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(localesR.string.core_locales_cancel))
            }
        },
    )
}
