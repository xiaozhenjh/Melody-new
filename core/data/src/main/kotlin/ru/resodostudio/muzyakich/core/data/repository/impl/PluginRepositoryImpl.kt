package ru.resodostudio.muzyakich.core.data.repository.impl

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import ru.resodostudio.muzyakich.core.common.Dispatcher
import ru.resodostudio.muzyakich.core.common.MuzDispatchers.IO
import ru.resodostudio.muzyakich.core.common.di.ApplicationScope
import ru.resodostudio.muzyakich.core.data.repository.AlbumDetailResult
import ru.resodostudio.muzyakich.core.data.repository.PlaylistDetailResult
import ru.resodostudio.muzyakich.core.data.repository.PluginRepository
import ru.resodostudio.muzyakich.core.database.dao.PluginDao
import ru.resodostudio.muzyakich.core.database.dao.SubscriptionDao
import ru.resodostudio.muzyakich.core.database.model.PluginEntity
import ru.resodostudio.muzyakich.core.database.model.SubscriptionEntity
import ru.resodostudio.muzyakich.core.datastore.MuzPreferencesDataSource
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
import ru.resodostudio.muzyakich.core.model.SearchType
import ru.resodostudio.muzyakich.core.model.Song
import ru.resodostudio.muzyakich.core.model.SubscriptionPluginItem
import ru.resodostudio.muzyakich.core.plugin.JsPluginEngine
import ru.resodostudio.muzyakich.core.plugin.PluginJsonMapper
import ru.resodostudio.muzyakich.core.plugin.SemverUtils
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.uuid.Uuid

private const val TAG = "PluginRepositoryImpl"
private const val DEFAULT_SUBSCRIPTION_URL = "https://qwerwhr.github.io/musicfree-plugins/plugins.json"
private const val DEFAULT_SUBSCRIPTION_NAME = "默认订阅"
private const val MEDIA_SOURCE_TIMEOUT_MS = 10_000L

@Singleton
internal class PluginRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val pluginDao: PluginDao,
    private val subscriptionDao: SubscriptionDao,
    private val preferencesDataSource: MuzPreferencesDataSource,
    private val jsPluginEngine: JsPluginEngine,
    private val okHttpClient: OkHttpClient,
    @ApplicationScope private val appScope: CoroutineScope,
    @Dispatcher(IO) private val ioDispatcher: CoroutineDispatcher,
) : PluginRepository {

    private val initMutex = Mutex()
    @Volatile
    private var initialized = false

    private val loadedMetaMap = MutableStateFlow<Map<String, PluginInfo>>(emptyMap())

    private val _transientSongs = MutableStateFlow<Map<String, Song>>(emptyMap())
    override val transientSongs: StateFlow<Map<String, Song>> = _transientSongs.asStateFlow()

    private val transientAlbums = ConcurrentHashMap<String, PluginAlbumItem>()
    private val transientArtists = ConcurrentHashMap<String, PluginArtistItem>()
    private val transientPlaylists = ConcurrentHashMap<String, Pair<PluginPlaylistItem, Boolean>>()

    private data class CachedMediaSource(
        val result: MediaSourceResult,
        val expiresAtMs: Long, // Long.MAX_VALUE for permanent
    )

    private val mediaSourceCache = ConcurrentHashMap<String, CachedMediaSource>()

    init {
        appScope.launch {
            runCatching { ensureInitialized() }
                .onFailure { Log.e(TAG, "Plugin repository startup init failed", it) }
        }
    }

    override val plugins: Flow<List<PluginInfo>> = combine(
        pluginDao.getPlugins(),
        loadedMetaMap,
    ) { entities, metaMap ->
        entities.map { entity ->
            val vars = parseUserVariablesMap(entity.userVariablesJson)
            val meta = metaMap[entity.platform]
            meta?.copy(
                isEnabled = entity.isEnabled,
                userVariableValues = vars,
                srcUrl = entity.srcUrl ?: meta.srcUrl,
                fileName = entity.fileName,
                hash = entity.hash,
            ) ?: PluginInfo(
                platform = entity.platform,
                author = entity.author,
                version = entity.version,
                srcUrl = entity.srcUrl,
                userVariableValues = vars,
                isEnabled = entity.isEnabled,
                fileName = entity.fileName,
                hash = entity.hash,
            )
        }
    }

    override val subscriptions: Flow<List<PluginSubscription>> =
        subscriptionDao.getSubscriptions().map { entities ->
            entities.map { entity ->
                val (_, items) = PluginJsonMapper.parseSubscriptionPlugins(entity.cachedPluginsJson)
                PluginSubscription(
                    id = entity.id,
                    name = entity.name,
                    url = entity.url,
                    lastUpdated = entity.lastUpdated,
                    plugins = items,
                )
            }
        }

    override suspend fun ensureInitialized() {
        if (initialized) return
        initMutex.withLock {
            if (initialized) return@withLock
            var dbReady = false
            withContext(ioDispatcher) {
                val entities = runCatching { pluginDao.getPlugins().first() }
                    .onFailure { Log.e(TAG, "Failed to read installed plugins from database", it) }
                    .getOrNull()
                if (entities != null) {
                    dbReady = true
                    val loaded = mutableMapOf<String, PluginInfo>()
                    for (entity in entities) {
                        val file = runCatching { File(getPluginsDir(), entity.fileName) }.getOrNull()
                            ?: continue
                        if (!file.exists()) continue
                        val jsCode = runCatching { file.readText() }.getOrNull() ?: continue
                        val vars = parseUserVariablesMap(entity.userVariablesJson)
                        runCatching {
                            val metaJson = jsPluginEngine.loadPlugin(
                                pluginKey = entity.platform,
                                jsCode = jsCode,
                                userVariableValues = vars,
                            )
                            PluginJsonMapper.parsePluginInfo(
                                metaJson = metaJson,
                                fileName = entity.fileName,
                                hash = entity.hash,
                                isEnabled = entity.isEnabled,
                                userVariableValues = vars,
                                fallbackSrcUrl = entity.srcUrl,
                            )
                        }.onSuccess { info ->
                            loaded[entity.platform] = info
                        }.onFailure { err ->
                            Log.w(TAG, "Failed to load plugin ${entity.platform}", err)
                        }
                    }
                    loadedMetaMap.update { it + loaded }

                    runCatching {
                        if (!preferencesDataSource.defaultSubscriptionSeeded.first()) {
                            val defaultId = Uuid.random().toHexString()
                            val existing = subscriptionDao.getSubscriptions().first()
                            if (existing.none { it.url == DEFAULT_SUBSCRIPTION_URL }) {
                                val fetchedJson = runCatching { fetchText(DEFAULT_SUBSCRIPTION_URL) }.getOrNull()
                                val cachedJson = if (fetchedJson != null) fetchedJson else "[]"
                                subscriptionDao.upsertSubscription(
                                    SubscriptionEntity(
                                        id = defaultId,
                                        name = DEFAULT_SUBSCRIPTION_NAME,
                                        url = DEFAULT_SUBSCRIPTION_URL,
                                        cachedPluginsJson = cachedJson,
                                        lastUpdated = if (fetchedJson != null) System.currentTimeMillis() else null,
                                    )
                                )
                            }
                            preferencesDataSource.setDefaultSubscriptionSeeded()
                        }
                    }.onFailure { err ->
                        Log.w(TAG, "Failed to seed default subscription", err)
                    }
                }
            }
            if (dbReady) {
                initialized = true
            }
        }
    }

    override suspend fun installPluginFromUrl(url: String): Result<PluginInfo> = runCatching {
        ensureInitialized()
        val trimmedUrl = url.trim()
        require(trimmedUrl.startsWith("http://") || trimmedUrl.startsWith("https://")) {
            "Invalid plugin URL"
        }
        val code = withContext(ioDispatcher) { fetchText(trimmedUrl) }
        installPluginFromCode(code, trimmedUrl).getOrThrow()
    }

    override suspend fun installPluginFromCode(jsCode: String, srcUrl: String?): Result<PluginInfo> = runCatching {
        ensureInitialized()
        val hash = sha256Hex(jsCode)
        val tempKey = "__temp_$hash"
        val metaJson = jsPluginEngine.loadPlugin(tempKey, jsCode)
        val parsed = try {
            PluginJsonMapper.parsePluginInfo(
                metaJson = metaJson,
                fileName = "$hash.js",
                hash = hash,
                isEnabled = true,
                userVariableValues = emptyMap(),
                fallbackSrcUrl = srcUrl,
            )
        } finally {
            runCatching { jsPluginEngine.unloadPlugin(tempKey) }
        }

        val existing = pluginDao.getPlugin(parsed.platform)
        val allowDowngrade = preferencesDataSource.userData.first().allowPluginDowngrade
        if (existing != null && !allowDowngrade) {
            if (SemverUtils.compare(parsed.version, existing.version) < 0) {
                throw IllegalStateException(
                    "插件版本过低 (${parsed.version} < ${existing.version})，可在设置中开启允许降级"
                )
            }
        }

        val existingVars = existing?.let { parseUserVariablesMap(it.userVariablesJson) }.orEmpty()
        val finalFileName = "${hash}.js"
        withContext(ioDispatcher) {
            val dir = getPluginsDir()
            if (existing != null && existing.fileName != finalFileName) {
                runCatching { File(dir, existing.fileName).delete() }
            }
            File(dir, finalFileName).writeText(jsCode)
        }

        val realMetaJson = jsPluginEngine.loadPlugin(
            pluginKey = parsed.platform,
            jsCode = jsCode,
            userVariableValues = existingVars,
        )
        val effectiveSrcUrl = srcUrl?.takeIf { it.isNotBlank() } ?: parsed.srcUrl ?: existing?.srcUrl
        val finalInfo = PluginJsonMapper.parsePluginInfo(
            metaJson = realMetaJson,
            fileName = finalFileName,
            hash = hash,
            isEnabled = existing?.isEnabled ?: true,
            userVariableValues = existingVars,
            fallbackSrcUrl = effectiveSrcUrl,
        )

        pluginDao.upsertPlugin(
            PluginEntity(
                platform = finalInfo.platform,
                author = finalInfo.author,
                version = finalInfo.version,
                srcUrl = finalInfo.srcUrl,
                fileName = finalInfo.fileName,
                hash = finalInfo.hash,
                isEnabled = finalInfo.isEnabled,
                userVariablesJson = encodeUserVariablesMap(existingVars),
                installedAt = System.currentTimeMillis(),
            )
        )
        loadedMetaMap.update { it + (finalInfo.platform to finalInfo) }
        finalInfo
    }

    override suspend fun updatePlugin(platform: String): Result<PluginInfo> = runCatching {
        ensureInitialized()
        val entity = pluginDao.getPlugin(platform)
            ?: throw IllegalStateException("Plugin not found: $platform")
        val updateUrl = loadedMetaMap.value[platform]?.srcUrl ?: entity.srcUrl
            ?: throw IllegalStateException("No update URL configured")
        val remoteCode = withContext(ioDispatcher) { fetchText(updateUrl) }
        val remoteHash = sha256Hex(remoteCode)
        if (remoteHash == entity.hash) {
            return@runCatching loadedMetaMap.value[platform]
                ?: throw IllegalStateException("Plugin already up to date")
        }
        installPluginFromCode(remoteCode, updateUrl).getOrThrow()
    }

    override suspend fun setPluginEnabled(platform: String, enabled: Boolean) {
        ensureInitialized()
        pluginDao.setPluginEnabled(platform, enabled)
    }

    override suspend fun updateUserVariables(platform: String, values: Map<String, String>) {
        ensureInitialized()
        val encoded = encodeUserVariablesMap(values)
        pluginDao.updateUserVariables(platform, encoded)
        jsPluginEngine.updateUserVariables(platform, values)
        loadedMetaMap.update { map ->
            val current = map[platform] ?: return@update map
            map + (platform to current.copy(userVariableValues = values))
        }
    }

    override suspend fun uninstallPlugin(platform: String) {
        ensureInitialized()
        val entity = pluginDao.getPlugin(platform)
        if (entity != null) {
            withContext(ioDispatcher) {
                runCatching { File(getPluginsDir(), entity.fileName).delete() }
            }
        }
        runCatching { jsPluginEngine.unloadPlugin(platform) }
        pluginDao.deletePlugin(platform)
        loadedMetaMap.update { it - platform }
    }

    override suspend fun addSubscription(name: String, url: String): Result<PluginSubscription> = runCatching {
        ensureInitialized()
        val cleanUrl = url.trim()
        require(cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
            "Invalid subscription URL"
        }
        val rawJson = withContext(ioDispatcher) { fetchText(cleanUrl) }
        val (desc, items) = PluginJsonMapper.parseSubscriptionPlugins(rawJson)
        val finalName = name.trim().ifBlank { desc ?: cleanUrl.substringAfterLast('/').ifBlank { cleanUrl } }
        val normalizedJson = serializeSubscriptionItems(finalName, items)
        val id = Uuid.random().toHexString()
        val now = System.currentTimeMillis()
        subscriptionDao.upsertSubscription(
            SubscriptionEntity(
                id = id,
                name = finalName,
                url = cleanUrl,
                cachedPluginsJson = normalizedJson,
                lastUpdated = now,
            )
        )
        PluginSubscription(
            id = id,
            name = finalName,
            url = cleanUrl,
            lastUpdated = now,
            plugins = items,
        )
    }

    override suspend fun updateSubscription(id: String, name: String, url: String): Result<PluginSubscription> = runCatching {
        ensureInitialized()
        val existing = subscriptionDao.getSubscription(id) ?: throw IllegalStateException("Subscription not found")
        val cleanUrl = url.trim()
        val cleanName = name.trim().ifBlank { existing.name }
        val rawJson = withContext(ioDispatcher) { fetchText(cleanUrl) }
        val (_, items) = PluginJsonMapper.parseSubscriptionPlugins(rawJson)
        val normalizedJson = serializeSubscriptionItems(cleanName, items)
        val now = System.currentTimeMillis()
        subscriptionDao.upsertSubscription(
            SubscriptionEntity(
                id = id,
                name = cleanName,
                url = cleanUrl,
                cachedPluginsJson = normalizedJson,
                lastUpdated = now,
            )
        )
        PluginSubscription(
            id = id,
            name = cleanName,
            url = cleanUrl,
            lastUpdated = now,
            plugins = items,
        )
    }

    override suspend fun refreshSubscription(id: String): Result<PluginSubscription> = runCatching {
        ensureInitialized()
        val existing = subscriptionDao.getSubscription(id)
            ?: throw IllegalStateException("Subscription not found")
        val rawJson = withContext(ioDispatcher) { fetchText(existing.url) }
        val (desc, items) = PluginJsonMapper.parseSubscriptionPlugins(rawJson)
        val name = existing.name.ifBlank { desc ?: existing.url }
        val normalizedJson = serializeSubscriptionItems(name, items)
        val now = System.currentTimeMillis()
        subscriptionDao.upsertSubscription(
            existing.copy(
                name = name,
                cachedPluginsJson = normalizedJson,
                lastUpdated = now,
            )
        )
        PluginSubscription(
            id = existing.id,
            name = name,
            url = existing.url,
            lastUpdated = now,
            plugins = items,
        )
    }

    override suspend fun deleteSubscription(id: String) {
        ensureInitialized()
        subscriptionDao.deleteSubscription(id)
    }

    override suspend fun searchMusic(platform: String, query: String, page: Int): Result<PagedResult<Song>> =
        runCatching {
            val res = executeSearch(platform, query, page, SearchType.MUSIC.key)
            val songs = res.data.mapNotNull { PluginJsonMapper.parseSong(it, platform) }
            cacheSongs(songs)
            PagedResult(isEnd = res.isEnd, data = songs)
        }

    override suspend fun searchAlbums(platform: String, query: String, page: Int): Result<PagedResult<PluginAlbumItem>> =
        runCatching {
            val res = executeSearch(platform, query, page, SearchType.ALBUM.key)
            val albums = res.data.mapNotNull { PluginJsonMapper.parseAlbum(it, platform) }
            albums.forEach { cacheAlbum(it) }
            PagedResult(isEnd = res.isEnd, data = albums)
        }

    override suspend fun searchArtists(platform: String, query: String, page: Int): Result<PagedResult<PluginArtistItem>> =
        runCatching {
            val res = executeSearch(platform, query, page, SearchType.ARTIST.key)
            val artists = res.data.mapNotNull { PluginJsonMapper.parseArtist(it, platform) }
            artists.forEach { cacheArtist(it) }
            PagedResult(isEnd = res.isEnd, data = artists)
        }

    override suspend fun searchPlaylists(platform: String, query: String, page: Int): Result<PagedResult<PluginPlaylistItem>> =
        runCatching {
            ensureInitialized()
            val pluginInfo = loadedMetaMap.value[platform]
            val typeKey = pluginInfo?.rawPlaylistSearchKey ?: "playlist"
            val res = executeSearch(platform, query, page, typeKey)
            val playlists = res.data.mapNotNull { PluginJsonMapper.parsePlaylist(it, platform) }
            playlists.forEach { cachePlaylist(it, isTopList = false) }
            PagedResult(isEnd = res.isEnd, data = playlists)
        }

    override suspend fun searchLyrics(platform: String, query: String, page: Int): Result<PagedResult<Song>> =
        runCatching {
            val res = executeSearch(platform, query, page, SearchType.LYRIC.key)
            val songs = res.data.mapNotNull { PluginJsonMapper.parseSong(it, platform) }
            cacheSongs(songs)
            PagedResult(isEnd = res.isEnd, data = songs)
        }

    private data class RawPagedJson(val isEnd: Boolean, val data: List<JsonElement>)

    private suspend fun executeSearch(
        platform: String,
        query: String,
        page: Int,
        typeKey: String,
    ): RawPagedJson {
        ensureInitialized()
        val raw = jsPluginEngine.invoke(
            pluginKey = platform,
            method = "search",
            args = listOf(JsonPrimitive(query), JsonPrimitive(page), JsonPrimitive(typeKey)),
        )
        val obj = runCatching { PluginJsonMapper.json.parseToJsonElement(raw) as? JsonObject }.getOrNull()
            ?: return RawPagedJson(isEnd = true, data = emptyList())
        val isEnd = (obj["isEnd"] as? JsonPrimitive)?.booleanOrNull ?: true
        val data = (obj["data"] as? JsonArray)?.toList().orEmpty()
        return RawPagedJson(isEnd = isEnd, data = data)
    }

    override suspend fun resolveMediaSource(
        song: Song,
        preferredQuality: PluginQuality,
    ): Result<MediaSourceResult> = runCatching {
        ensureInitialized()
        val now = System.currentTimeMillis()
        val cacheKey = "${song.mediaId}::${preferredQuality.key}"
        val cached = mediaSourceCache[cacheKey]
        if (cached != null && now < cached.expiresAtMs) {
            return@runCatching cached.result
        }

        val pluginInfo = loadedMetaMap.value[song.platform]
        val qualityOrder = buildQualityFallbackOrder(preferredQuality)
        val musicItemJson = songRawJsonElement(song)

        var resolved: MediaSourceResult? = null
        if (pluginInfo?.capabilities?.hasGetMediaSource == true) {
            for (q in qualityOrder) {
                val result = runCatching {
                    val raw = jsPluginEngine.invoke(
                        pluginKey = song.platform,
                        method = "getMediaSource",
                        args = listOf(musicItemJson, JsonPrimitive(q.key)),
                        timeoutMs = MEDIA_SOURCE_TIMEOUT_MS,
                    )
                    PluginJsonMapper.parseMediaSource(raw, pluginInfo.cacheControl)
                }.getOrNull()
                if (result != null && result.url.isNotBlank()) {
                    resolved = if (result.quality == null) result.copy(quality = q) else result
                    break
                }
            }
        }

        if (resolved == null) {
            resolved = PluginJsonMapper.extractEmbeddedSource(
                song = song,
                qualityOrder = qualityOrder,
                cacheControl = pluginInfo?.cacheControl,
            )
        }

        val finalResult = resolved ?: throw IllegalStateException("无法获取该歌曲的播放音源")
        val maxAgeSec = finalResult.maxAgeSeconds ?: 600L
        if (maxAgeSec < 0) {
            mediaSourceCache[cacheKey] = CachedMediaSource(finalResult, Long.MAX_VALUE)
        } else if (maxAgeSec > 0) {
            mediaSourceCache[cacheKey] = CachedMediaSource(finalResult, now + maxAgeSec * 1000L)
        }
        finalResult
    }

    override suspend fun getMusicInfo(song: Song): Result<Song> = runCatching {
        ensureInitialized()
        val pluginInfo = loadedMetaMap.value[song.platform]
        if (pluginInfo?.capabilities?.hasGetMusicInfo != true) {
            return@runCatching song
        }
        val raw = jsPluginEngine.invoke(
            pluginKey = song.platform,
            method = "getMusicInfo",
            args = listOf(songRawJsonElement(song)),
        )
        val merged = PluginJsonMapper.mergeMusicInfo(song, raw)
        cacheSongs(listOf(merged))
        merged
    }

    override suspend fun getLyric(song: Song): Result<LyricSource?> = runCatching {
        ensureInitialized()
        val pluginInfo = loadedMetaMap.value[song.platform]
        var pluginError: Throwable? = null
        if (pluginInfo?.capabilities?.hasGetLyric == true) {
            val pluginResult = runCatching {
                val raw = jsPluginEngine.invoke(
                    pluginKey = song.platform,
                    method = "getLyric",
                    args = listOf(songRawJsonElement(song)),
                )
                val parsed = PluginJsonMapper.parseLyricResult(raw)
                resolveLyricSource(parsed)
            }.onFailure { err ->
                pluginError = err
                Log.w(TAG, "Plugin getLyric failed for ${song.mediaId}", err)
            }.getOrNull()
            if (pluginResult != null && (pluginResult.lines.isNotEmpty() || !pluginResult.rawLrc.isNullOrBlank())) {
                return@runCatching pluginResult
            }
        }
        // Fallback to embedded rawLrc or lrc URL if present in MusicItem
        val rawObj = song.rawJson?.let {
            runCatching { PluginJsonMapper.json.parseToJsonElement(it) as? JsonObject }.getOrNull()
        }
        val embeddedRawLrc = (rawObj?.get("rawLrc") as? JsonPrimitive)?.contentOrNull
        val embeddedLrcUrl = PluginJsonMapper.normalizeUrl((rawObj?.get("lrc") as? JsonPrimitive)?.contentOrNull)
        val embeddedCandidate = when {
            !embeddedRawLrc.isNullOrBlank() && !PluginJsonMapper.looksLikeUrl(embeddedRawLrc) -> {
                ru.resodostudio.muzyakich.core.plugin.LyricParser.parse(rawLrc = embeddedRawLrc)
            }
            !embeddedLrcUrl.isNullOrBlank() && PluginJsonMapper.looksLikeUrl(embeddedLrcUrl) -> {
                resolveLyricSource(LyricSource(lrcUrl = embeddedLrcUrl))
            }
            !embeddedRawLrc.isNullOrBlank() && PluginJsonMapper.looksLikeUrl(embeddedRawLrc) -> {
                resolveLyricSource(LyricSource(lrcUrl = PluginJsonMapper.normalizeUrl(embeddedRawLrc)))
            }
            else -> null
        }
        if (embeddedCandidate != null && (embeddedCandidate.lines.isNotEmpty() || !embeddedCandidate.rawLrc.isNullOrBlank())) {
            return@runCatching embeddedCandidate
        }
        if (pluginError != null) {
            throw pluginError
        }
        null
    }

    private suspend fun resolveLyricSource(parsed: LyricSource?): LyricSource? {
        if (parsed == null) return null
        if (parsed.lines.isNotEmpty() || !parsed.rawLrc.isNullOrBlank()) {
            return parsed
        }
        val lrcUrl = PluginJsonMapper.normalizeUrl(parsed.lrcUrl) ?: return parsed
        if (!PluginJsonMapper.looksLikeUrl(lrcUrl)) return parsed
        val fetchedText = withContext(ioDispatcher) {
            runCatching { fetchText(lrcUrl) }
                .onFailure { Log.w(TAG, "Failed to fetch remote lyric URL: $lrcUrl", it) }
                .getOrNull()
        } ?: return null
        if (fetchedText.isBlank()) return null
        return ru.resodostudio.muzyakich.core.plugin.LyricParser.parse(
            rawLrc = fetchedText,
            translation = parsed.translation,
            romanization = parsed.romanization,
        ).copy(lrcUrl = lrcUrl)
    }

    override suspend fun getAlbumInfo(albumItem: PluginAlbumItem, page: Int): Result<AlbumDetailResult> =
        runCatching {
            ensureInitialized()
            val pluginInfo = loadedMetaMap.value[albumItem.platform]
            if (pluginInfo?.capabilities?.hasGetAlbumInfo != true) {
                if (albumItem.musicList.isNotEmpty()) {
                    return@runCatching AlbumDetailResult(isEnd = true, musicList = albumItem.musicList, albumItem = albumItem)
                }
                throw IllegalStateException("插件未实现专辑详情")
            }
            val rawObj = PluginJsonMapper.json.parseToJsonElement(albumItem.rawJson)
            val raw = jsPluginEngine.invoke(
                pluginKey = albumItem.platform,
                method = "getAlbumInfo",
                args = listOf(rawObj, JsonPrimitive(page)),
            )
            val obj = PluginJsonMapper.json.parseToJsonElement(raw).jsonObject
            val isEnd = (obj["isEnd"] as? JsonPrimitive)?.booleanOrNull ?: true
            val songs = (obj["musicList"] as? JsonArray)
                ?.mapNotNull { PluginJsonMapper.parseSong(it, albumItem.platform) }
                .orEmpty()
            cacheSongs(songs)
            val extraAlbum = (obj["albumItem"] as? JsonObject)?.let { extra ->
                val baseMap = rawObj.jsonObject.toMutableMap()
                extra.forEach { (k, v) -> if (k != "platform" && k != "id") baseMap[k] = v }
                PluginJsonMapper.parseAlbum(JsonObject(baseMap), albumItem.platform)
            }
            val updatedAlbum = extraAlbum ?: albumItem
            cacheAlbum(updatedAlbum)
            AlbumDetailResult(isEnd = isEnd, musicList = songs, albumItem = updatedAlbum)
        }

    override suspend fun getPlaylistInfo(playlistItem: PluginPlaylistItem, page: Int): Result<PlaylistDetailResult> =
        runCatching {
            ensureInitialized()
            val pluginInfo = loadedMetaMap.value[playlistItem.platform]
            if (pluginInfo?.capabilities?.hasGetPlaylistInfo != true) {
                if (playlistItem.musicList.isNotEmpty()) {
                    return@runCatching PlaylistDetailResult(isEnd = true, musicList = playlistItem.musicList, playlistItem = playlistItem)
                }
                throw IllegalStateException("插件未实现歌单详情")
            }
            val rawObj = PluginJsonMapper.json.parseToJsonElement(playlistItem.rawJson)
            val raw = jsPluginEngine.invoke(
                pluginKey = playlistItem.platform,
                method = "getPlaylistInfo",
                args = listOf(rawObj, JsonPrimitive(page)),
            )
            val obj = PluginJsonMapper.json.parseToJsonElement(raw).jsonObject
            val isEnd = (obj["isEnd"] as? JsonPrimitive)?.booleanOrNull ?: true
            val songs = (obj["musicList"] as? JsonArray)
                ?.mapNotNull { PluginJsonMapper.parseSong(it, playlistItem.platform) }
                .orEmpty()
            cacheSongs(songs)
            val extraObj = (obj["playlistItem"] as? JsonObject) ?: (obj["sheetItem"] as? JsonObject)
            val updatedPlaylist = if (extraObj != null) {
                val baseMap = rawObj.jsonObject.toMutableMap()
                extraObj.forEach { (k, v) -> if (k != "platform" && k != "id") baseMap[k] = v }
                PluginJsonMapper.parsePlaylist(JsonObject(baseMap), playlistItem.platform) ?: playlistItem
            } else playlistItem
            cachePlaylist(updatedPlaylist, isTopList = false)
            PlaylistDetailResult(isEnd = isEnd, musicList = songs, playlistItem = updatedPlaylist)
        }

    override suspend fun getArtistWorksSongs(artistItem: PluginArtistItem, page: Int): Result<PagedResult<Song>> =
        runCatching {
            ensureInitialized()
            val rawObj = PluginJsonMapper.json.parseToJsonElement(artistItem.rawJson)
            val raw = jsPluginEngine.invoke(
                pluginKey = artistItem.platform,
                method = "getArtistWorks",
                args = listOf(rawObj, JsonPrimitive(page), JsonPrimitive("music")),
            )
            val obj = PluginJsonMapper.json.parseToJsonElement(raw).jsonObject
            val isEnd = (obj["isEnd"] as? JsonPrimitive)?.booleanOrNull ?: true
            val songs = (obj["data"] as? JsonArray)
                ?.mapNotNull { PluginJsonMapper.parseSong(it, artistItem.platform) }
                .orEmpty()
            cacheSongs(songs)
            PagedResult(isEnd = isEnd, data = songs)
        }

    override suspend fun getArtistWorksAlbums(artistItem: PluginArtistItem, page: Int): Result<PagedResult<PluginAlbumItem>> =
        runCatching {
            ensureInitialized()
            val rawObj = PluginJsonMapper.json.parseToJsonElement(artistItem.rawJson)
            val raw = jsPluginEngine.invoke(
                pluginKey = artistItem.platform,
                method = "getArtistWorks",
                args = listOf(rawObj, JsonPrimitive(page), JsonPrimitive("album")),
            )
            val obj = PluginJsonMapper.json.parseToJsonElement(raw).jsonObject
            val isEnd = (obj["isEnd"] as? JsonPrimitive)?.booleanOrNull ?: true
            val albums = (obj["data"] as? JsonArray)
                ?.mapNotNull { PluginJsonMapper.parseAlbum(it, artistItem.platform) }
                .orEmpty()
            albums.forEach { cacheAlbum(it) }
            PagedResult(isEnd = isEnd, data = albums)
        }

    override suspend fun importMusicItem(platform: String, urlLike: String): Result<Song> = runCatching {
        ensureInitialized()
        val raw = jsPluginEngine.invoke(
            pluginKey = platform,
            method = "importMusicItem",
            args = listOf(JsonPrimitive(urlLike)),
        )
        val elem = PluginJsonMapper.json.parseToJsonElement(raw)
        val song = PluginJsonMapper.parseSong(elem, platform)
            ?: throw IllegalStateException("未能解析到单曲")
        cacheSongs(listOf(song))
        song
    }

    override suspend fun importPlaylist(platform: String, urlLike: String): Result<List<Song>> = runCatching {
        ensureInitialized()
        val raw = jsPluginEngine.invoke(
            pluginKey = platform,
            method = "importPlaylist",
            args = listOf(JsonPrimitive(urlLike)),
        )
        val arr = PluginJsonMapper.json.parseToJsonElement(raw) as? JsonArray
            ?: throw IllegalStateException("未能解析到歌单曲目")
        val songs = arr.mapNotNull { PluginJsonMapper.parseSong(it, platform) }
        cacheSongs(songs)
        songs
    }

    override suspend fun getTopLists(platform: String): Result<List<PluginPlaylistGroup>> = runCatching {
        ensureInitialized()
        val raw = jsPluginEngine.invoke(
            pluginKey = platform,
            method = "getTopLists",
            args = emptyList(),
        )
        val groups = PluginJsonMapper.parseTopLists(raw, platform)
        groups.forEach { group ->
            group.data.forEach { cachePlaylist(it, isTopList = true) }
        }
        groups
    }

    override suspend fun getTopListDetail(topListItem: PluginPlaylistItem, page: Int): Result<PlaylistDetailResult> =
        runCatching {
            ensureInitialized()
            val pluginInfo = loadedMetaMap.value[topListItem.platform]
            if (pluginInfo?.capabilities?.hasGetTopListDetail != true) {
                if (topListItem.musicList.isNotEmpty()) {
                    return@runCatching PlaylistDetailResult(isEnd = true, musicList = topListItem.musicList, playlistItem = topListItem)
                }
                throw IllegalStateException("插件未实现榜单详情")
            }
            val rawObj = PluginJsonMapper.json.parseToJsonElement(topListItem.rawJson)
            val raw = jsPluginEngine.invoke(
                pluginKey = topListItem.platform,
                method = "getTopListDetail",
                args = listOf(rawObj, JsonPrimitive(page)),
            )
            val obj = PluginJsonMapper.json.parseToJsonElement(raw).jsonObject
            val isEnd = (obj["isEnd"] as? JsonPrimitive)?.booleanOrNull ?: true
            val songs = (obj["musicList"] as? JsonArray)
                ?.mapNotNull { PluginJsonMapper.parseSong(it, topListItem.platform) }
                .orEmpty()
            cacheSongs(songs)
            val extraObj = obj["topListItem"] as? JsonObject
            val updated = if (extraObj != null) {
                val baseMap = rawObj.jsonObject.toMutableMap()
                extraObj.forEach { (k, v) -> if (k != "platform" && k != "id") baseMap[k] = v }
                PluginJsonMapper.parsePlaylist(JsonObject(baseMap), topListItem.platform) ?: topListItem
            } else topListItem
            cachePlaylist(updated, isTopList = true)
            PlaylistDetailResult(isEnd = isEnd, musicList = songs, playlistItem = updated)
        }

    override suspend fun getRecommendPlaylistTags(platform: String): Result<RecommendPlaylistTagsResult> =
        runCatching {
            ensureInitialized()
            val raw = jsPluginEngine.invoke(
                pluginKey = platform,
                method = "getRecommendPlaylistTags",
                args = emptyList(),
            )
            PluginJsonMapper.parseRecommendTags(raw)
        }

    override suspend fun getRecommendPlaylistsByTag(
        platform: String,
        tag: PluginTag,
        page: Int,
    ): Result<PagedResult<PluginPlaylistItem>> = runCatching {
        ensureInitialized()
        val tagObj = buildJsonObject {
            put("id", tag.id)
            put("title", tag.title)
        }
        val raw = jsPluginEngine.invoke(
            pluginKey = platform,
            method = "getRecommendPlaylistsByTag",
            args = listOf(tagObj, JsonPrimitive(page)),
        )
        val obj = PluginJsonMapper.json.parseToJsonElement(raw).jsonObject
        val isEnd = (obj["isEnd"] as? JsonPrimitive)?.booleanOrNull ?: true
        val playlists = (obj["data"] as? JsonArray)
            ?.mapNotNull { PluginJsonMapper.parsePlaylist(it, platform) }
            .orEmpty()
        playlists.forEach { cachePlaylist(it, isTopList = false) }
        PagedResult(isEnd = isEnd, data = playlists)
    }

    override suspend fun getMusicComments(song: Song, page: Int): Result<PagedResult<MusicComment>> =
        runCatching {
            ensureInitialized()
            val raw = jsPluginEngine.invoke(
                pluginKey = song.platform,
                method = "getMusicComments",
                args = listOf(songRawJsonElement(song), JsonPrimitive(page)),
            )
            PluginJsonMapper.parseComments(raw)
        }

    override fun cacheSongs(songs: List<Song>) {
        if (songs.isEmpty()) return
        _transientSongs.update { map ->
            val mutable = map.toMutableMap()
            for (s in songs) {
                val prev = mutable[s.mediaId]
                mutable[s.mediaId] = if (prev != null && prev.rawJson != null && s.rawJson == null) {
                    s.copy(rawJson = prev.rawJson)
                } else s
            }
            mutable
        }
    }

    override fun getCachedSong(mediaId: String): Song? = _transientSongs.value[mediaId]

    override fun cacheAlbum(item: PluginAlbumItem) {
        transientAlbums["${item.platform}::${item.id}"] = item
    }

    override fun getCachedAlbum(platform: String, id: String): PluginAlbumItem? =
        transientAlbums["$platform::$id"]

    override fun cacheArtist(item: PluginArtistItem) {
        transientArtists["${item.platform}::${item.id}"] = item
    }

    override fun getCachedArtist(platform: String, id: String): PluginArtistItem? =
        transientArtists["$platform::$id"]

    override fun cachePlaylist(item: PluginPlaylistItem, isTopList: Boolean) {
        transientPlaylists["${item.platform}::${item.id}"] = item to isTopList
    }

    override fun getCachedPlaylist(platform: String, id: String): Pair<PluginPlaylistItem, Boolean>? =
        transientPlaylists["$platform::$id"]

    private fun songRawJsonElement(song: Song): JsonElement {
        val parsed = song.rawJson?.let {
            runCatching { PluginJsonMapper.json.parseToJsonElement(it) as? JsonObject }.getOrNull()
        }
        return parsed ?: buildJsonObject {
            put("platform", song.platform)
            put("id", song.externalId.ifBlank { song.mediaId })
            put("title", song.title)
            put("artist", song.artist)
            put("album", song.album)
            put("artwork", song.artworkUri)
            if (song.duration > 0) put("duration", song.duration / 1000.0)
        }
    }

    private fun buildQualityFallbackOrder(preferred: PluginQuality): List<PluginQuality> {
        return when (preferred) {
            PluginQuality.SUPER -> listOf(PluginQuality.SUPER, PluginQuality.HIGH, PluginQuality.STANDARD, PluginQuality.LOW)
            PluginQuality.HIGH -> listOf(PluginQuality.HIGH, PluginQuality.STANDARD, PluginQuality.LOW, PluginQuality.SUPER)
            PluginQuality.STANDARD -> listOf(PluginQuality.STANDARD, PluginQuality.HIGH, PluginQuality.LOW, PluginQuality.SUPER)
            PluginQuality.LOW -> listOf(PluginQuality.LOW, PluginQuality.STANDARD, PluginQuality.HIGH, PluginQuality.SUPER)
        }
    }

    private fun fetchText(url: String): String {
        val request = Request.Builder().url(url).get().build()
        okHttpClient.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("HTTP ${resp.code}: ${resp.message}")
            }
            return resp.body?.string() ?: throw IllegalStateException("Empty response")
        }
    }

    private fun getPluginsDir(): File {
        return File(context.filesDir, "plugins").apply {
            if (!exists()) mkdirs()
        }
    }

    private fun sha256Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun parseUserVariablesMap(jsonStr: String): Map<String, String> {
        val obj = runCatching { PluginJsonMapper.json.parseToJsonElement(jsonStr) as? JsonObject }.getOrNull()
            ?: return emptyMap()
        return obj.mapNotNull { (k, v) ->
            val str = (v as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
            k to str
        }.toMap()
    }

    private fun encodeUserVariablesMap(map: Map<String, String>): String {
        return buildJsonObject {
            map.forEach { (k, v) -> put(k, v) }
        }.toString()
    }

    private fun serializeSubscriptionItems(name: String, items: List<SubscriptionPluginItem>): String {
        return buildJsonObject {
            put("desc", name)
            put(
                "plugins",
                buildJsonArray {
                    items.forEach { item ->
                        add(
                            buildJsonObject {
                                put("name", item.name)
                                put("url", item.url)
                                put("version", item.version)
                            }
                        )
                    }
                },
            )
        }.toString()
    }
}
