package ru.resodostudio.muzyakich.core.model

enum class PluginQuality(val key: String) {
    LOW("low"),
    STANDARD("standard"),
    HIGH("high"),
    SUPER("super");

    companion object {
        fun fromKey(key: String?): PluginQuality {
            return entries.find { it.key.equals(key, ignoreCase = true) } ?: STANDARD
        }
    }
}

enum class SearchType(val key: String) {
    MUSIC("music"),
    ALBUM("album"),
    ARTIST("artist"),
    PLAYLIST("playlist"),
    LYRIC("lyric");

    companion object {
        fun fromKey(key: String?): SearchType? {
            return when (key?.lowercase()) {
                "music" -> MUSIC
                "album" -> ALBUM
                "artist" -> ARTIST
                "playlist", "sheet" -> PLAYLIST
                "lyric" -> LYRIC
                else -> null
            }
        }
    }
}

data class PluginUserVariable(
    val key: String,
    val name: String = key,
    val hint: String = "",
)

data class PluginHints(
    val importMusicItem: List<String> = emptyList(),
    val importPlaylist: List<String> = emptyList(),
)

data class PluginCapabilities(
    val hasSearch: Boolean = false,
    val hasGetMediaSource: Boolean = false,
    val hasGetMusicInfo: Boolean = false,
    val hasGetLyric: Boolean = false,
    val hasGetAlbumInfo: Boolean = false,
    val hasGetPlaylistInfo: Boolean = false,
    val hasGetArtistWorks: Boolean = false,
    val hasImportMusicItem: Boolean = false,
    val hasImportPlaylist: Boolean = false,
    val hasGetTopLists: Boolean = false,
    val hasGetTopListDetail: Boolean = false,
    val hasGetRecommendPlaylistTags: Boolean = false,
    val hasGetRecommendPlaylistsByTag: Boolean = false,
    val hasGetMusicComments: Boolean = false,
)

data class PluginInfo(
    val platform: String,
    val author: String = "",
    val version: String = "0.0.0",
    val srcUrl: String? = null,
    val supportedSearchType: List<SearchType> = SearchType.entries,
    val rawPlaylistSearchKey: String = "playlist",
    val hints: PluginHints = PluginHints(),
    val userVariables: List<PluginUserVariable> = emptyList(),
    val userVariableValues: Map<String, String> = emptyMap(),
    val cacheControl: String? = null,
    val capabilities: PluginCapabilities = PluginCapabilities(),
    val isEnabled: Boolean = true,
    val fileName: String = "",
    val hash: String = "",
)

data class SubscriptionPluginItem(
    val name: String,
    val url: String,
    val version: String = "0.0.0",
)

data class PluginSubscription(
    val id: String,
    val name: String,
    val url: String,
    val lastUpdated: Long? = null,
    val plugins: List<SubscriptionPluginItem> = emptyList(),
)

data class MediaSourceResult(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val userAgent: String? = null,
    val maxAgeSeconds: Long? = null,
    val quality: PluginQuality? = null,
    val size: Long? = null,
    val loudness: Double? = null,
    val peak: Double? = null,
)

data class PagedResult<T>(
    val isEnd: Boolean = true,
    val data: List<T> = emptyList(),
)

data class PluginAlbumItem(
    val platform: String,
    val id: String,
    val title: String,
    val artwork: String? = null,
    val description: String? = null,
    val worksNum: Int? = null,
    val playCount: Long? = null,
    val date: String? = null,
    val artist: String? = null,
    val musicList: List<Song> = emptyList(),
    val rawJson: String,
)

data class PluginArtistItem(
    val platform: String,
    val id: String,
    val name: String,
    val avatar: String? = null,
    val fans: Long? = null,
    val description: String? = null,
    val musicList: List<Song> = emptyList(),
    val albumList: List<PluginAlbumItem> = emptyList(),
    val rawJson: String,
)

data class PluginPlaylistItem(
    val platform: String,
    val id: String,
    val title: String,
    val artwork: String? = null,
    val description: String? = null,
    val worksNum: Int? = null,
    val playCount: Long? = null,
    val createAt: Long? = null,
    val artist: String? = null,
    val musicList: List<Song> = emptyList(),
    val rawJson: String,
)

data class PluginPlaylistGroup(
    val title: String? = null,
    val data: List<PluginPlaylistItem> = emptyList(),
)

data class PluginTag(
    val id: String,
    val title: String,
)

data class PluginTagGroup(
    val title: String,
    val data: List<PluginTag> = emptyList(),
)

data class RecommendPlaylistTagsResult(
    val pinned: List<PluginTag> = emptyList(),
    val data: List<PluginTagGroup> = emptyList(),
)

data class LyricSegment(
    val startMs: Long,
    val endMs: Long? = null,
    val text: String,
)

data class LyricText(
    val plainText: String,
    val segments: List<LyricSegment>? = null,
)

data class ParsedLyricLine(
    val startMs: Long,
    val endMs: Long? = null,
    val original: LyricText,
    val translation: LyricText? = null,
    val romanization: LyricText? = null,
    val voice: String? = null,
    val isBackground: Boolean = false,
)

data class LyricSource(
    val rawLrc: String? = null,
    val translation: String? = null,
    val romanization: String? = null,
    val lines: List<ParsedLyricLine> = emptyList(),
    val lrcUrl: String? = null,
)

data class MusicComment(
    val id: String? = null,
    val nickName: String,
    val avatar: String? = null,
    val comment: String,
    val like: Long? = null,
    val createAt: Long? = null,
    val location: String? = null,
    val replies: List<MusicComment> = emptyList(),
)
