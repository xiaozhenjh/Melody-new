package ru.resodostudio.muzyakich.core.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import ru.resodostudio.muzyakich.core.model.LyricSource
import ru.resodostudio.muzyakich.core.model.MediaSourceResult
import ru.resodostudio.muzyakich.core.model.MusicComment
import ru.resodostudio.muzyakich.core.model.PagedResult
import ru.resodostudio.muzyakich.core.model.PluginAlbumItem
import ru.resodostudio.muzyakich.core.model.PluginArtistItem
import ru.resodostudio.muzyakich.core.model.PluginInfo
import ru.resodostudio.muzyakich.core.model.PluginPlaylistGroup
import ru.resodostudio.muzyakich.core.model.PluginPlaylistItem
import ru.resodostudio.muzyakich.core.model.PluginQuality
import ru.resodostudio.muzyakich.core.model.PluginSubscription
import ru.resodostudio.muzyakich.core.model.PluginTag
import ru.resodostudio.muzyakich.core.model.RecommendPlaylistTagsResult
import ru.resodostudio.muzyakich.core.model.Song

data class AlbumDetailResult(
    val isEnd: Boolean = true,
    val musicList: List<Song> = emptyList(),
    val albumItem: PluginAlbumItem? = null,
)

data class PlaylistDetailResult(
    val isEnd: Boolean = true,
    val musicList: List<Song> = emptyList(),
    val playlistItem: PluginPlaylistItem? = null,
)

interface PluginRepository {

    val plugins: Flow<List<PluginInfo>>
    val subscriptions: Flow<List<PluginSubscription>>
    val transientSongs: StateFlow<Map<String, Song>>

    suspend fun ensureInitialized()

    suspend fun installPluginFromUrl(url: String): Result<PluginInfo>

    suspend fun installPluginFromCode(jsCode: String, srcUrl: String? = null): Result<PluginInfo>

    suspend fun updatePlugin(platform: String): Result<PluginInfo>

    suspend fun setPluginEnabled(platform: String, enabled: Boolean)

    suspend fun updateUserVariables(platform: String, values: Map<String, String>)

    suspend fun uninstallPlugin(platform: String)

    suspend fun addSubscription(name: String, url: String): Result<PluginSubscription>

    suspend fun updateSubscription(id: String, name: String, url: String): Result<PluginSubscription>

    suspend fun refreshSubscription(id: String): Result<PluginSubscription>

    suspend fun deleteSubscription(id: String)

    suspend fun searchMusic(platform: String, query: String, page: Int): Result<PagedResult<Song>>

    suspend fun searchAlbums(platform: String, query: String, page: Int): Result<PagedResult<PluginAlbumItem>>

    suspend fun searchArtists(platform: String, query: String, page: Int): Result<PagedResult<PluginArtistItem>>

    suspend fun searchPlaylists(platform: String, query: String, page: Int): Result<PagedResult<PluginPlaylistItem>>

    suspend fun searchLyrics(platform: String, query: String, page: Int): Result<PagedResult<Song>>

    suspend fun resolveMediaSource(song: Song, preferredQuality: PluginQuality): Result<MediaSourceResult>

    suspend fun getMusicInfo(song: Song): Result<Song>

    suspend fun getLyric(song: Song): Result<LyricSource?>

    suspend fun getAlbumInfo(albumItem: PluginAlbumItem, page: Int): Result<AlbumDetailResult>

    suspend fun getPlaylistInfo(playlistItem: PluginPlaylistItem, page: Int): Result<PlaylistDetailResult>

    suspend fun getArtistWorksSongs(artistItem: PluginArtistItem, page: Int): Result<PagedResult<Song>>

    suspend fun getArtistWorksAlbums(artistItem: PluginArtistItem, page: Int): Result<PagedResult<PluginAlbumItem>>

    suspend fun importMusicItem(platform: String, urlLike: String): Result<Song>

    suspend fun importPlaylist(platform: String, urlLike: String): Result<List<Song>>

    suspend fun getTopLists(platform: String): Result<List<PluginPlaylistGroup>>

    suspend fun getTopListDetail(topListItem: PluginPlaylistItem, page: Int): Result<PlaylistDetailResult>

    suspend fun getRecommendPlaylistTags(platform: String): Result<RecommendPlaylistTagsResult>

    suspend fun getRecommendPlaylistsByTag(platform: String, tag: PluginTag, page: Int): Result<PagedResult<PluginPlaylistItem>>

    suspend fun getMusicComments(song: Song, page: Int): Result<PagedResult<MusicComment>>

    fun cacheSongs(songs: List<Song>)
    fun getCachedSong(mediaId: String): Song?

    fun cacheAlbum(item: PluginAlbumItem)
    fun getCachedAlbum(platform: String, id: String): PluginAlbumItem?

    fun cacheArtist(item: PluginArtistItem)
    fun getCachedArtist(platform: String, id: String): PluginArtistItem?

    fun cachePlaylist(item: PluginPlaylistItem, isTopList: Boolean = false)
    fun getCachedPlaylist(platform: String, id: String): Pair<PluginPlaylistItem, Boolean>?
}
