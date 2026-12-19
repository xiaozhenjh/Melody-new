package ru.resodostudio.muzyakich.feature.library.impl.tabs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.resodostudio.muzyakich.core.data.repository.PluginRepository
import ru.resodostudio.muzyakich.core.media.service.MusicServiceConnection
import ru.resodostudio.muzyakich.core.model.NowPlayingState
import ru.resodostudio.muzyakich.core.model.PluginAlbumItem
import ru.resodostudio.muzyakich.core.model.PluginArtistItem
import ru.resodostudio.muzyakich.core.model.PluginInfo
import ru.resodostudio.muzyakich.core.model.PluginPlaylistGroup
import ru.resodostudio.muzyakich.core.model.PluginPlaylistItem
import ru.resodostudio.muzyakich.core.model.PluginTag
import ru.resodostudio.muzyakich.core.model.RecommendPlaylistTagsResult
import ru.resodostudio.muzyakich.core.model.SearchType
import ru.resodostudio.muzyakich.core.model.Song
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

internal enum class DiscoveryMode {
    TOP_LISTS,
    RECOMMEND_PLAYLISTS,
}

internal data class SearchScreenState(
    val queryInput: String = "",
    val submittedQuery: String = "",
    val selectedType: SearchType = SearchType.MUSIC,
    val selectedPlatform: String? = null,
    val isSearching: Boolean = false,
    val isLoadingMore: Boolean = false,
    val searchError: String? = null,
    val musicResults: List<Song> = emptyList(),
    val albumResults: List<PluginAlbumItem> = emptyList(),
    val artistResults: List<PluginArtistItem> = emptyList(),
    val playlistResults: List<PluginPlaylistItem> = emptyList(),
    val lyricResults: List<Song> = emptyList(),
    val platformPages: Map<String, Int> = emptyMap(),
    val platformIsEnd: Map<String, Boolean> = emptyMap(),
    val discoveryMode: DiscoveryMode = DiscoveryMode.TOP_LISTS,
    val selectedTopListPlatform: String? = null,
    val topListsLoading: Boolean = false,
    val topListsError: String? = null,
    val topLists: List<PluginPlaylistGroup> = emptyList(),
    val selectedRecommendPlatform: String? = null,
    val recommendTagsLoading: Boolean = false,
    val recommendTags: RecommendPlaylistTagsResult? = null,
    val selectedTag: PluginTag? = null,
    val recommendPlaylistsLoading: Boolean = false,
    val recommendPlaylists: List<PluginPlaylistItem> = emptyList(),
    val recommendPage: Int = 1,
    val recommendIsEnd: Boolean = true,
    val recommendError: String? = null,
    val importLoading: Boolean = false,
    val importError: String? = null,
) {
    val hasMoreResults: Boolean
        get() = platformIsEnd.values.any { !it }
}

internal data class SearchCombinedState(
    val screen: SearchScreenState = SearchScreenState(),
    val enabledPlugins: List<PluginInfo> = emptyList(),
    val nowPlayingState: NowPlayingState = NowPlayingState(),
)

@HiltViewModel
internal class SearchViewModel @Inject constructor(
    private val pluginRepository: PluginRepository,
    private val musicServiceConnection: MusicServiceConnection,
) : ViewModel() {

    private val _state = MutableStateFlow(SearchScreenState())
    private var searchJob: Job? = null
    private var topListsJob: Job? = null
    private var recommendJob: Job? = null

    val uiState: StateFlow<SearchCombinedState> = combine(
        _state.asStateFlow(),
        pluginRepository.plugins,
        musicServiceConnection.nowPlayingState,
    ) { screen, plugins, nowPlaying ->
        val enabled = plugins.filter { it.isEnabled }
        SearchCombinedState(
            screen = screen,
            enabledPlugins = enabled,
            nowPlayingState = nowPlaying,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5.seconds),
        initialValue = SearchCombinedState(),
    )

    init {
        viewModelScope.launch {
            pluginRepository.plugins.collect { plugins ->
                val enabled = plugins.filter { it.isEnabled }
                val current = _state.value

                val topListPlugins = enabled.filter { it.capabilities.hasGetTopLists }
                val recPlugins = enabled.filter {
                    it.capabilities.hasGetRecommendPlaylistTags || it.capabilities.hasGetRecommendPlaylistsByTag
                }

                if (current.selectedTopListPlatform == null && topListPlugins.isNotEmpty()) {
                    selectTopListPlatform(topListPlugins.first().platform)
                } else if (current.selectedTopListPlatform != null && topListPlugins.none { it.platform == current.selectedTopListPlatform }) {
                    _state.update { it.copy(selectedTopListPlatform = topListPlugins.firstOrNull()?.platform, topLists = emptyList()) }
                }

                if (current.selectedRecommendPlatform == null && recPlugins.isNotEmpty()) {
                    selectRecommendPlatform(recPlugins.first().platform)
                } else if (current.selectedRecommendPlatform != null && recPlugins.none { it.platform == current.selectedRecommendPlatform }) {
                    _state.update { it.copy(selectedRecommendPlatform = recPlugins.firstOrNull()?.platform, recommendTags = null, recommendPlaylists = emptyList()) }
                }

                if (topListPlugins.isEmpty() && recPlugins.isNotEmpty() && current.discoveryMode == DiscoveryMode.TOP_LISTS) {
                    _state.update { it.copy(discoveryMode = DiscoveryMode.RECOMMEND_PLAYLISTS) }
                }
            }
        }
    }

    fun onQueryChange(newQuery: String) {
        _state.update { it.copy(queryInput = newQuery) }
        if (newQuery.isBlank() && _state.value.submittedQuery.isNotBlank()) {
            clearSearch()
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        _state.update {
            it.copy(
                queryInput = "",
                submittedQuery = "",
                isSearching = false,
                isLoadingMore = false,
                searchError = null,
                musicResults = emptyList(),
                albumResults = emptyList(),
                artistResults = emptyList(),
                playlistResults = emptyList(),
                lyricResults = emptyList(),
                platformPages = emptyMap(),
                platformIsEnd = emptyMap(),
            )
        }
    }

    fun selectSearchType(type: SearchType) {
        val current = _state.value
        if (current.selectedType == type) return
        val enabled = uiState.value.enabledPlugins
        val validPlatform = current.selectedPlatform?.takeIf { platform ->
            enabled.any { it.platform == platform && it.capabilities.hasSearch && type in it.supportedSearchType }
        }
        _state.update {
            it.copy(
                selectedType = type,
                selectedPlatform = validPlatform,
            )
        }
        if (_state.value.submittedQuery.isNotBlank()) {
            submitSearch()
        }
    }

    fun selectSearchPlatform(platform: String?) {
        if (_state.value.selectedPlatform == platform) return
        _state.update { it.copy(selectedPlatform = platform) }
        if (_state.value.submittedQuery.isNotBlank()) {
            submitSearch()
        }
    }

    fun submitSearch() {
        val query = _state.value.queryInput.trim()
        if (query.isBlank()) {
            clearSearch()
            return
        }
        val type = _state.value.selectedType
        val targetPlugins = resolveTargetSearchPlugins(type, _state.value.selectedPlatform)
        searchJob?.cancel()

        if (targetPlugins.isEmpty()) {
            _state.update {
                it.copy(
                    submittedQuery = query,
                    isSearching = false,
                    isLoadingMore = false,
                    searchError = null,
                    musicResults = emptyList(),
                    albumResults = emptyList(),
                    artistResults = emptyList(),
                    playlistResults = emptyList(),
                    lyricResults = emptyList(),
                    platformPages = emptyMap(),
                    platformIsEnd = emptyMap(),
                )
            }
            return
        }

        _state.update {
            it.copy(
                submittedQuery = query,
                isSearching = true,
                isLoadingMore = false,
                searchError = null,
                musicResults = emptyList(),
                albumResults = emptyList(),
                artistResults = emptyList(),
                playlistResults = emptyList(),
                lyricResults = emptyList(),
                platformPages = targetPlugins.associate { p -> p.platform to 1 },
                platformIsEnd = targetPlugins.associate { p -> p.platform to true },
            )
        }

        searchJob = viewModelScope.launch {
            executeSearchPage(
                query = query,
                type = type,
                platforms = targetPlugins.map { it.platform },
                pageByPlatform = targetPlugins.associate { it.platform to 1 },
                append = false,
            )
        }
    }

    fun loadMoreResults() {
        val current = _state.value
        if (current.isSearching || current.isLoadingMore || current.submittedQuery.isBlank() || !current.hasMoreResults) return
        val platformsToLoad = current.platformIsEnd.filterValues { !it }.keys.toList()
        if (platformsToLoad.isEmpty()) return

        val nextPages = platformsToLoad.associateWith { (current.platformPages[it] ?: 1) + 1 }
        _state.update { it.copy(isLoadingMore = true, searchError = null) }
        searchJob = viewModelScope.launch {
            executeSearchPage(
                query = current.submittedQuery,
                type = current.selectedType,
                platforms = platformsToLoad,
                pageByPlatform = nextPages,
                append = true,
            )
        }
    }

    private fun resolveTargetSearchPlugins(type: SearchType, selectedPlatform: String?): List<PluginInfo> {
        val supporting = uiState.value.enabledPlugins.filter {
            it.capabilities.hasSearch && type in it.supportedSearchType
        }
        return if (selectedPlatform != null) {
            supporting.filter { it.platform == selectedPlatform }
        } else {
            supporting
        }
    }

    private suspend fun executeSearchPage(
        query: String,
        type: SearchType,
        platforms: List<String>,
        pageByPlatform: Map<String, Int>,
        append: Boolean,
    ) = coroutineScope {
        val updatedPages = _state.value.platformPages.toMutableMap()
        val updatedIsEnd = _state.value.platformIsEnd.toMutableMap()
        var firstError: String? = null

        when (type) {
            SearchType.MUSIC -> {
                val results = platforms.map { platform ->
                    val page = pageByPlatform[platform] ?: 1
                    async { Triple(platform, page, pluginRepository.searchMusic(platform, query, page)) }
                }.awaitAll()
                val collected = mutableListOf<Song>()
                results.forEach { (platform, page, res) ->
                    res.onSuccess { paged ->
                        updatedPages[platform] = page
                        updatedIsEnd[platform] = paged.isEnd || paged.data.isEmpty()
                        collected += paged.data
                    }.onFailure { err ->
                        updatedIsEnd[platform] = true
                        if (firstError == null) firstError = err.message
                    }
                }
                _state.update { st ->
                    val merged = if (append) (st.musicResults + collected).distinctBy { it.mediaId } else collected
                    st.copy(
                        isSearching = false,
                        isLoadingMore = false,
                        musicResults = merged,
                        platformPages = updatedPages,
                        platformIsEnd = updatedIsEnd,
                        searchError = if (merged.isEmpty()) firstError else null,
                    )
                }
            }

            SearchType.ALBUM -> {
                val results = platforms.map { platform ->
                    val page = pageByPlatform[platform] ?: 1
                    async { Triple(platform, page, pluginRepository.searchAlbums(platform, query, page)) }
                }.awaitAll()
                val collected = mutableListOf<PluginAlbumItem>()
                results.forEach { (platform, page, res) ->
                    res.onSuccess { paged ->
                        updatedPages[platform] = page
                        updatedIsEnd[platform] = paged.isEnd || paged.data.isEmpty()
                        collected += paged.data
                    }.onFailure { err ->
                        updatedIsEnd[platform] = true
                        if (firstError == null) firstError = err.message
                    }
                }
                _state.update { st ->
                    val merged = if (append) (st.albumResults + collected).distinctBy { "${it.platform}::${it.id}" } else collected
                    st.copy(
                        isSearching = false,
                        isLoadingMore = false,
                        albumResults = merged,
                        platformPages = updatedPages,
                        platformIsEnd = updatedIsEnd,
                        searchError = if (merged.isEmpty()) firstError else null,
                    )
                }
            }

            SearchType.ARTIST -> {
                val results = platforms.map { platform ->
                    val page = pageByPlatform[platform] ?: 1
                    async { Triple(platform, page, pluginRepository.searchArtists(platform, query, page)) }
                }.awaitAll()
                val collected = mutableListOf<PluginArtistItem>()
                results.forEach { (platform, page, res) ->
                    res.onSuccess { paged ->
                        updatedPages[platform] = page
                        updatedIsEnd[platform] = paged.isEnd || paged.data.isEmpty()
                        collected += paged.data
                    }.onFailure { err ->
                        updatedIsEnd[platform] = true
                        if (firstError == null) firstError = err.message
                    }
                }
                _state.update { st ->
                    val merged = if (append) (st.artistResults + collected).distinctBy { "${it.platform}::${it.id}" } else collected
                    st.copy(
                        isSearching = false,
                        isLoadingMore = false,
                        artistResults = merged,
                        platformPages = updatedPages,
                        platformIsEnd = updatedIsEnd,
                        searchError = if (merged.isEmpty()) firstError else null,
                    )
                }
            }

            SearchType.PLAYLIST -> {
                val results = platforms.map { platform ->
                    val page = pageByPlatform[platform] ?: 1
                    async { Triple(platform, page, pluginRepository.searchPlaylists(platform, query, page)) }
                }.awaitAll()
                val collected = mutableListOf<PluginPlaylistItem>()
                results.forEach { (platform, page, res) ->
                    res.onSuccess { paged ->
                        updatedPages[platform] = page
                        updatedIsEnd[platform] = paged.isEnd || paged.data.isEmpty()
                        collected += paged.data
                    }.onFailure { err ->
                        updatedIsEnd[platform] = true
                        if (firstError == null) firstError = err.message
                    }
                }
                _state.update { st ->
                    val merged = if (append) (st.playlistResults + collected).distinctBy { "${it.platform}::${it.id}" } else collected
                    st.copy(
                        isSearching = false,
                        isLoadingMore = false,
                        playlistResults = merged,
                        platformPages = updatedPages,
                        platformIsEnd = updatedIsEnd,
                        searchError = if (merged.isEmpty()) firstError else null,
                    )
                }
            }

            SearchType.LYRIC -> {
                val results = platforms.map { platform ->
                    val page = pageByPlatform[platform] ?: 1
                    async { Triple(platform, page, pluginRepository.searchLyrics(platform, query, page)) }
                }.awaitAll()
                val collected = mutableListOf<Song>()
                results.forEach { (platform, page, res) ->
                    res.onSuccess { paged ->
                        updatedPages[platform] = page
                        updatedIsEnd[platform] = paged.isEnd || paged.data.isEmpty()
                        collected += paged.data
                    }.onFailure { err ->
                        updatedIsEnd[platform] = true
                        if (firstError == null) firstError = err.message
                    }
                }
                _state.update { st ->
                    val merged = if (append) (st.lyricResults + collected).distinctBy { it.mediaId } else collected
                    st.copy(
                        isSearching = false,
                        isLoadingMore = false,
                        lyricResults = merged,
                        platformPages = updatedPages,
                        platformIsEnd = updatedIsEnd,
                        searchError = if (merged.isEmpty()) firstError else null,
                    )
                }
            }
        }
    }

    fun selectDiscoveryMode(mode: DiscoveryMode) {
        _state.update { it.copy(discoveryMode = mode) }
    }

    fun selectTopListPlatform(platform: String) {
        topListsJob?.cancel()
        _state.update {
            it.copy(
                selectedTopListPlatform = platform,
                topListsLoading = true,
                topListsError = null,
            )
        }
        topListsJob = viewModelScope.launch {
            pluginRepository.getTopLists(platform)
                .onSuccess { groups ->
                    _state.update {
                        it.copy(
                            topListsLoading = false,
                            topLists = groups,
                            topListsError = null,
                        )
                    }
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(
                            topListsLoading = false,
                            topLists = emptyList(),
                            topListsError = err.message,
                        )
                    }
                }
        }
    }

    fun selectRecommendPlatform(platform: String) {
        recommendJob?.cancel()
        _state.update {
            it.copy(
                selectedRecommendPlatform = platform,
                recommendTagsLoading = true,
                recommendPlaylistsLoading = false,
                recommendTags = null,
                selectedTag = null,
                recommendPlaylists = emptyList(),
                recommendPage = 1,
                recommendIsEnd = true,
                recommendError = null,
            )
        }
        recommendJob = viewModelScope.launch {
            pluginRepository.getRecommendPlaylistTags(platform)
                .onSuccess { tagsResult ->
                    val defaultTag = tagsResult.pinned.firstOrNull()
                        ?: tagsResult.data.firstOrNull()?.data?.firstOrNull()
                    _state.update {
                        it.copy(
                            recommendTagsLoading = false,
                            recommendTags = tagsResult,
                            selectedTag = defaultTag,
                        )
                    }
                    if (defaultTag != null) {
                        loadRecommendPlaylists(platform = platform, tag = defaultTag, page = 1, append = false)
                    }
                }
                .onFailure { err ->
                    _state.update {
                        it.copy(
                            recommendTagsLoading = false,
                            recommendError = err.message,
                        )
                    }
                }
        }
    }

    fun selectRecommendTag(tag: PluginTag) {
        val platform = _state.value.selectedRecommendPlatform ?: return
        _state.update {
            it.copy(
                selectedTag = tag,
                recommendPlaylists = emptyList(),
                recommendPage = 1,
                recommendIsEnd = true,
                recommendError = null,
            )
        }
        recommendJob?.cancel()
        recommendJob = viewModelScope.launch {
            loadRecommendPlaylists(platform = platform, tag = tag, page = 1, append = false)
        }
    }

    fun loadMoreRecommendPlaylists() {
        val current = _state.value
        val platform = current.selectedRecommendPlatform ?: return
        val tag = current.selectedTag ?: return
        if (current.recommendPlaylistsLoading || current.recommendIsEnd) return
        recommendJob = viewModelScope.launch {
            loadRecommendPlaylists(platform = platform, tag = tag, page = current.recommendPage + 1, append = true)
        }
    }

    private suspend fun loadRecommendPlaylists(
        platform: String,
        tag: PluginTag,
        page: Int,
        append: Boolean,
    ) {
        _state.update { it.copy(recommendPlaylistsLoading = true, recommendError = null) }
        pluginRepository.getRecommendPlaylistsByTag(platform, tag, page)
            .onSuccess { paged ->
                _state.update { st ->
                    val merged = if (append) {
                        (st.recommendPlaylists + paged.data).distinctBy { "${it.platform}::${it.id}" }
                    } else {
                        paged.data
                    }
                    st.copy(
                        recommendPlaylistsLoading = false,
                        recommendPlaylists = merged,
                        recommendPage = page,
                        recommendIsEnd = paged.isEnd || paged.data.isEmpty(),
                        recommendError = null,
                    )
                }
            }
            .onFailure { err ->
                _state.update {
                    it.copy(
                        recommendPlaylistsLoading = false,
                        recommendError = err.message,
                    )
                }
            }
    }

    fun importMusic(platform: String, urlLike: String, onSuccess: (Song) -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(importLoading = true, importError = null) }
            pluginRepository.importMusicItem(platform, urlLike)
                .onSuccess { song ->
                    pluginRepository.cacheSongs(listOf(song))
                    _state.update { it.copy(importLoading = false, importError = null) }
                    onSuccess(song)
                }
                .onFailure { err ->
                    _state.update { it.copy(importLoading = false, importError = err.message) }
                }
        }
    }

    fun importPlaylist(
        platform: String,
        urlLike: String,
        onSuccess: (PluginPlaylistItem) -> Unit,
    ) {
        viewModelScope.launch {
            _state.update { it.copy(importLoading = true, importError = null) }
            pluginRepository.importPlaylist(platform, urlLike)
                .onSuccess { songs ->
                    val imported = PluginPlaylistItem(
                        platform = platform,
                        id = "imported_${urlLike.hashCode()}",
                        title = urlLike,
                        artwork = songs.firstOrNull { it.artworkUri.isNotBlank() }?.artworkUri,
                        worksNum = songs.size,
                        musicList = songs,
                        rawJson = "{}",
                    )
                    pluginRepository.cachePlaylist(imported, isTopList = false)
                    _state.update { it.copy(importLoading = false, importError = null) }
                    onSuccess(imported)
                }
                .onFailure { err ->
                    _state.update { it.copy(importLoading = false, importError = err.message) }
                }
        }
    }

    fun clearImportError() {
        _state.update { it.copy(importError = null) }
    }

    fun playSongs(songs: List<Song>, index: Int) {
        musicServiceConnection.playSongs(songs = songs, startIndex = index)
    }

    fun playSongNext(song: Song) {
        musicServiceConnection.playSongsNext(listOf(song))
    }

    fun cacheAlbum(item: PluginAlbumItem) {
        pluginRepository.cacheAlbum(item)
    }

    fun cacheArtist(item: PluginArtistItem) {
        pluginRepository.cacheArtist(item)
    }

    fun cachePlaylist(item: PluginPlaylistItem, isTopList: Boolean) {
        pluginRepository.cachePlaylist(item, isTopList)
    }
}
