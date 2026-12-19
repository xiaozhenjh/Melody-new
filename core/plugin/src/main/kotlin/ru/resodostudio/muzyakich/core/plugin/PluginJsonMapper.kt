package ru.resodostudio.muzyakich.core.plugin

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import ru.resodostudio.muzyakich.core.model.LOCAL_PLATFORM
import ru.resodostudio.muzyakich.core.model.LyricSource
import ru.resodostudio.muzyakich.core.model.MediaSourceResult
import ru.resodostudio.muzyakich.core.model.MusicComment
import ru.resodostudio.muzyakich.core.model.PagedResult
import ru.resodostudio.muzyakich.core.model.PluginAlbumItem
import ru.resodostudio.muzyakich.core.model.PluginArtistItem
import ru.resodostudio.muzyakich.core.model.PluginCapabilities
import ru.resodostudio.muzyakich.core.model.PluginHints
import ru.resodostudio.muzyakich.core.model.PluginInfo
import ru.resodostudio.muzyakich.core.model.PluginPlaylistGroup
import ru.resodostudio.muzyakich.core.model.PluginPlaylistItem
import ru.resodostudio.muzyakich.core.model.PluginQuality
import ru.resodostudio.muzyakich.core.model.PluginTag
import ru.resodostudio.muzyakich.core.model.PluginTagGroup
import ru.resodostudio.muzyakich.core.model.PluginUserVariable
import ru.resodostudio.muzyakich.core.model.RecommendPlaylistTagsResult
import ru.resodostudio.muzyakich.core.model.SearchType
import ru.resodostudio.muzyakich.core.model.Song
import ru.resodostudio.muzyakich.core.model.SubscriptionPluginItem
import ru.resodostudio.muzyakich.core.model.buildPluginMediaId
import kotlin.math.roundToLong

object PluginJsonMapper {

    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun parsePluginInfo(
        metaJson: String,
        fileName: String,
        hash: String,
        isEnabled: Boolean,
        userVariableValues: Map<String, String>,
        fallbackSrcUrl: String? = null,
    ): PluginInfo {
        val obj = json.parseToJsonElement(metaJson).jsonObject
        val platform = obj.str("platform")?.trim().orEmpty()
        require(platform.isNotEmpty()) { "Plugin platform is required" }
        require(platform != LOCAL_PLATFORM) { "Plugin platform cannot be '$LOCAL_PLATFORM'" }

        val author = obj.str("author").orEmpty()
        val version = obj.str("version")?.takeIf { it.isNotBlank() } ?: "0.0.0"
        val srcUrl = obj.str("srcUrl")?.takeIf { it.isNotBlank() } ?: fallbackSrcUrl?.takeIf { it.isNotBlank() }
        val cacheControl = obj.str("cacheControl")

        val rawSearchTypes = (obj["supportedSearchType"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            ?: emptyList()
        var rawPlaylistKey = "playlist"
        val supportedSearchType = if (rawSearchTypes.isEmpty()) {
            SearchType.entries
        } else {
            val mapped = mutableListOf<SearchType>()
            for (raw in rawSearchTypes) {
                if (raw.equals("sheet", ignoreCase = true)) {
                    rawPlaylistKey = "sheet"
                }
                val parsed = SearchType.fromKey(raw)
                if (parsed != null && parsed !in mapped) {
                    mapped.add(parsed)
                }
            }
            mapped
        }

        val hintsObj = obj["hints"] as? JsonObject
        val importMusicHints = hintsObj?.strList("importMusicItem").orEmpty()
        val importPlaylistHints = hintsObj?.strList("importPlaylist")
            ?: hintsObj?.strList("importMusicSheet")
            ?: emptyList()

        val userVariables = (obj["userVariables"] as? JsonArray)?.mapNotNull { item ->
            val vObj = item as? JsonObject ?: return@mapNotNull null
            val key = vObj.str("key")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            PluginUserVariable(
                key = key,
                name = vObj.str("name")?.takeIf { it.isNotBlank() } ?: key,
                hint = vObj.str("hint").orEmpty(),
            )
        }.orEmpty()

        val capsObj = obj["capabilities"] as? JsonObject
        val capabilities = PluginCapabilities(
            hasSearch = capsObj?.bool("hasSearch") == true,
            hasGetMediaSource = capsObj?.bool("hasGetMediaSource") == true,
            hasGetMusicInfo = capsObj?.bool("hasGetMusicInfo") == true,
            hasGetLyric = capsObj?.bool("hasGetLyric") == true,
            hasGetAlbumInfo = capsObj?.bool("hasGetAlbumInfo") == true,
            hasGetPlaylistInfo = capsObj?.bool("hasGetPlaylistInfo") == true,
            hasGetArtistWorks = capsObj?.bool("hasGetArtistWorks") == true,
            hasImportMusicItem = capsObj?.bool("hasImportMusicItem") == true,
            hasImportPlaylist = capsObj?.bool("hasImportPlaylist") == true,
            hasGetTopLists = capsObj?.bool("hasGetTopLists") == true,
            hasGetTopListDetail = capsObj?.bool("hasGetTopListDetail") == true,
            hasGetRecommendPlaylistTags = capsObj?.bool("hasGetRecommendPlaylistTags") == true,
            hasGetRecommendPlaylistsByTag = capsObj?.bool("hasGetRecommendPlaylistsByTag") == true,
            hasGetMusicComments = capsObj?.bool("hasGetMusicComments") == true,
        )

        return PluginInfo(
            platform = platform,
            author = author,
            version = version,
            srcUrl = srcUrl,
            supportedSearchType = supportedSearchType,
            rawPlaylistSearchKey = rawPlaylistKey,
            hints = PluginHints(
                importMusicItem = importMusicHints,
                importPlaylist = importPlaylistHints,
            ),
            userVariables = userVariables,
            userVariableValues = userVariableValues,
            cacheControl = cacheControl,
            capabilities = capabilities,
            isEnabled = isEnabled,
            fileName = fileName,
            hash = hash,
        )
    }

    fun parseSong(element: JsonElement, platform: String): Song? {
        val obj = element as? JsonObject ?: return null
        val id = obj.idStr() ?: return null
        val title = obj.str("title").orEmpty().ifBlank { id }
        val artist = obj.str("artist").orEmpty()
        val album = obj.str("album").orEmpty()
        val artwork = normalizeUrl(obj.str("artwork")).orEmpty()
        val url = normalizeUrl(obj.str("url")).orEmpty()
        // Protocol: duration is in seconds (may be float). App stores ms.
        val durationSec = obj.doubleVal("duration")
        val durationMs = if (durationSec != null && durationSec.isFinite() && durationSec > 0) {
            // Heuristic guard: if > 86400 treat as ms just in case, else s -> ms
            if (durationSec > 86_400.0) durationSec.roundToLong() else (durationSec * 1000.0).roundToLong()
        } else 0L

        val stampedObj = stampPlatform(obj, platform)
        val mediaId = buildPluginMediaId(platform, id)
        return Song(
            mediaId = mediaId,
            title = title,
            artist = artist,
            album = album,
            artworkUri = artwork,
            mediaUri = url,
            duration = durationMs,
            platform = platform,
            externalId = id,
            rawJson = stampedObj.toString(),
        )
    }

    fun mergeMusicInfo(existing: Song, partialJson: String): Song {
        val partialObj = runCatching { json.parseToJsonElement(partialJson) as? JsonObject }.getOrNull()
            ?: return existing
        val existingObj = existing.rawJson?.let {
            runCatching { json.parseToJsonElement(it) as? JsonObject }.getOrNull()
        } ?: JsonObject(emptyMap())

        val mergedMap = existingObj.toMutableMap()
        for ((k, v) in partialObj) {
            if (k != "platform" && k != "id" && v !is kotlinx.serialization.json.JsonNull) {
                mergedMap[k] = v
            }
        }
        val mergedObj = stampPlatform(JsonObject(mergedMap), existing.platform)
        val updatedParsed = parseSong(mergedObj, existing.platform) ?: return existing
        return existing.copy(
            title = updatedParsed.title.ifBlank { existing.title },
            artist = updatedParsed.artist.ifBlank { existing.artist },
            album = updatedParsed.album.ifBlank { existing.album },
            artworkUri = updatedParsed.artworkUri.ifBlank { existing.artworkUri },
            mediaUri = updatedParsed.mediaUri.ifBlank { existing.mediaUri },
            duration = if (updatedParsed.duration > 0) updatedParsed.duration else existing.duration,
            rawJson = mergedObj.toString(),
        )
    }

    fun parseAlbum(element: JsonElement, platform: String): PluginAlbumItem? {
        val obj = element as? JsonObject ?: return null
        val id = obj.idStr() ?: return null
        val stamped = stampPlatform(obj, platform)
        val musicList = (obj["musicList"] as? JsonArray)?.mapNotNull { parseSong(it, platform) }.orEmpty()
        return PluginAlbumItem(
            platform = platform,
            id = id,
            title = obj.str("title").orEmpty().ifBlank { id },
            artwork = normalizeUrl(obj.str("artwork")),
            description = obj.str("description"),
            worksNum = obj.intVal("worksNum"),
            playCount = obj.longVal("playCount"),
            date = obj.str("date"),
            artist = obj.str("artist"),
            musicList = musicList,
            rawJson = stamped.toString(),
        )
    }

    fun parseArtist(element: JsonElement, platform: String): PluginArtistItem? {
        val obj = element as? JsonObject ?: return null
        val id = obj.idStr() ?: return null
        val stamped = stampPlatform(obj, platform)
        val musicList = (obj["musicList"] as? JsonArray)?.mapNotNull { parseSong(it, platform) }.orEmpty()
        val albumList = (obj["albumList"] as? JsonArray)?.mapNotNull { parseAlbum(it, platform) }.orEmpty()
        return PluginArtistItem(
            platform = platform,
            id = id,
            name = obj.str("name").orEmpty().ifBlank { id },
            avatar = normalizeUrl(obj.str("avatar")),
            fans = obj.longVal("fans"),
            description = obj.str("description"),
            musicList = musicList,
            albumList = albumList,
            rawJson = stamped.toString(),
        )
    }

    fun parsePlaylist(element: JsonElement, platform: String): PluginPlaylistItem? {
        val obj = element as? JsonObject ?: return null
        val id = obj.idStr() ?: return null
        val stamped = stampPlatform(obj, platform)
        val musicList = (obj["musicList"] as? JsonArray)?.mapNotNull { parseSong(it, platform) }.orEmpty()
        return PluginPlaylistItem(
            platform = platform,
            id = id,
            title = obj.str("title").orEmpty().ifBlank { id },
            artwork = normalizeUrl(obj.str("artwork")),
            description = obj.str("description"),
            worksNum = obj.intVal("worksNum"),
            playCount = obj.longVal("playCount"),
            createAt = obj.longVal("createAt"),
            artist = obj.str("artist"),
            musicList = musicList,
            rawJson = stamped.toString(),
        )
    }

    fun parseMediaSource(rawJson: String, cacheControl: String?): MediaSourceResult? {
        val elem = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() ?: return null
        val obj = elem as? JsonObject ?: return null
        return parseMediaSourceObject(obj, cacheControl)
    }

    fun parseMediaSourceObject(obj: JsonObject, cacheControl: String?): MediaSourceResult? {
        val url = normalizeUrl(obj.str("url"))?.takeIf { it.isNotEmpty() } ?: return null
        val headers = (obj["headers"] as? JsonObject)?.mapNotNull { (k, v) ->
            val value = (v as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
            k to value
        }?.toMap().orEmpty()
        val userAgent = obj.str("userAgent")?.takeIf { it.isNotBlank() }
        val maxAgeRaw = obj.doubleVal("maxAge")
        val maxAgeSeconds: Long? = when {
            maxAgeRaw == null -> when (cacheControl?.lowercase()) {
                "cache" -> -1L
                "no-store" -> 0L
                else -> 600L // default 10 minutes
            }
            maxAgeRaw.isInfinite() && maxAgeRaw > 0 -> -1L
            !maxAgeRaw.isFinite() -> 600L
            maxAgeRaw < 0 -> -1L
            else -> maxAgeRaw.roundToLong()
        }
        val quality = obj.str("quality")?.let { PluginQuality.fromKey(it) }
        val size = obj.longVal("size")?.takeIf { it > 0 }
        val loudness = obj.doubleVal("loudness")?.takeIf { it.isFinite() && it in -70.0..0.0 }
        val peak = obj.doubleVal("peak")?.takeIf { it.isFinite() && it in -60.0..6.0 }
        return MediaSourceResult(
            url = url,
            headers = headers,
            userAgent = userAgent,
            maxAgeSeconds = maxAgeSeconds,
            quality = quality,
            size = size,
            loudness = loudness,
            peak = peak,
        )
    }

    /**
     * Resolves embedded fallback audio sources from MusicItem.rawJson:
     * source[q] -> qualities[q].url -> top-level url.
     */
    fun extractEmbeddedSource(
        song: Song,
        qualityOrder: List<PluginQuality>,
        cacheControl: String?,
    ): MediaSourceResult? {
        val obj = song.rawJson?.let {
            runCatching { json.parseToJsonElement(it) as? JsonObject }.getOrNull()
        }
        if (obj != null) {
            val sourceObj = obj["source"] as? JsonObject
            val qualitiesObj = obj["qualities"] as? JsonObject
            for (q in qualityOrder) {
                val fromSource = (sourceObj?.get(q.key) as? JsonObject)?.let {
                    parseMediaSourceObject(it, cacheControl)?.copy(quality = q)
                }
                if (fromSource != null) return fromSource

                val qUrl = (qualitiesObj?.get(q.key) as? JsonObject)?.str("url")?.takeIf { it.isNotBlank() }
                if (qUrl != null) {
                    val size = (qualitiesObj[q.key] as? JsonObject)?.longVal("size")
                    return MediaSourceResult(
                        url = qUrl,
                        quality = q,
                        size = size,
                        maxAgeSeconds = 600L,
                    )
                }
            }
            val topUrl = obj.str("url")?.takeIf { it.isNotBlank() }
            if (topUrl != null) {
                return MediaSourceResult(url = topUrl, maxAgeSeconds = 600L)
            }
        }
        if (song.mediaUri.isNotBlank() && !song.mediaUri.startsWith("plugin://")) {
            return MediaSourceResult(url = song.mediaUri, maxAgeSeconds = 600L)
        }
        return null
    }

    fun parseLyricResult(rawJson: String): LyricSource? {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty() || trimmed == "null") return null

        val unbase64 = decodeBase64IfApplicable(trimmed) ?: trimmed

        val element = runCatching { json.parseToJsonElement(unbase64) }.getOrNull()
        if (element == null) {
            // Non-JSON response: parse directly as raw LRC or URL
            return if (looksLikeUrl(unbase64)) {
                LyricSource(lrcUrl = normalizeUrl(unbase64))
            } else {
                LyricParser.parse(rawLrc = unbase64)
            }
        }

        return when (element) {
            is JsonPrimitive -> {
                if (!element.isString) return null
                val str = decodeBase64IfApplicable(element.content) ?: element.content
                if (looksLikeUrl(str)) {
                    LyricSource(lrcUrl = normalizeUrl(str))
                } else {
                    LyricParser.parse(rawLrc = str)
                }
            }
            is JsonArray -> {
                LyricParser.parse(rawLinesJson = element)
            }
            is JsonObject -> {
                parseLyricFromObject(element)
            }
        }
    }

    private fun parseLyricFromObject(obj: JsonObject): LyricSource {
        val dataObj = obj["data"] as? JsonObject
        val lrcObj = obj["lrc"] as? JsonObject
        val tlyricObj = (obj["tlyric"] as? JsonObject) ?: (dataObj?.get("tlyric") as? JsonObject)
        val romaObj = (obj["romalrc"] as? JsonObject) ?: (obj["roma"] as? JsonObject)

        var rawLrc = obj.str("rawLrc")
            ?: obj.str("lyric")
            ?: (if (!looksLikeUrl(obj.str("lrc"))) obj.str("lrc") else null)
            ?: lrcObj?.str("lyric")
            ?: lrcObj?.str("lrc")
            ?: dataObj?.str("lyric")
            ?: dataObj?.str("rawLrc")
            ?: (if (!looksLikeUrl(dataObj?.str("lrc"))) dataObj?.str("lrc") else null)
            ?: (if (!looksLikeUrl(obj.str("data"))) obj.str("data") else null)

        if (rawLrc != null) {
            rawLrc = decodeBase64IfApplicable(rawLrc) ?: rawLrc
        }

        var translation = obj.str("translation")
            ?: obj.str("trans")
            ?: obj.str("tlyric")
            ?: tlyricObj?.str("lyric")
            ?: dataObj?.str("translation")
            ?: dataObj?.str("tlyric")

        if (translation != null) {
            translation = decodeBase64IfApplicable(translation) ?: translation
        }

        val romanization = obj.str("romanization")
            ?: obj.str("romalrc")
            ?: obj.str("roma")
            ?: romaObj?.str("lyric")
            ?: dataObj?.str("romalrc")

        val linesElem = obj["lines"]
            ?: obj["lrclist"]
            ?: dataObj?.get("lrclist")
            ?: dataObj?.get("lines")
            ?: (obj["data"] as? JsonArray)

        val lrcField = normalizeUrl(obj.str("lrc")) ?: normalizeUrl(dataObj?.str("lrc"))
        val urlField = normalizeUrl(obj.str("url"))
        val effectiveRawLrc = if (!rawLrc.isNullOrBlank() && !looksLikeUrl(rawLrc)) rawLrc else null
        val resolvedLrcUrl = when {
            !lrcField.isNullOrBlank() && looksLikeUrl(lrcField) -> lrcField
            !rawLrc.isNullOrBlank() && looksLikeUrl(rawLrc) -> normalizeUrl(rawLrc)
            !urlField.isNullOrBlank() && looksLikeUrl(urlField) -> urlField
            else -> null
        }

        val parsed = LyricParser.parse(
            rawLrc = effectiveRawLrc,
            translation = translation,
            romanization = romanization,
            rawLinesJson = linesElem,
        )
        return parsed.copy(lrcUrl = resolvedLrcUrl)
    }

    fun decodeBase64IfApplicable(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.length < 16) return null
        if (trimmed.contains('\n') || trimmed.contains('[') || trimmed.contains('<') || trimmed.contains(' ')) return null
        return runCatching {
            val sanitized = trimmed.replace('-', '+').replace('_', '/')
            val bytes = java.util.Base64.getDecoder().decode(sanitized)
            val decoded = String(bytes, Charsets.UTF_8)
            if (decoded.contains('[') || decoded.contains('\n') || decoded.contains('{') || decoded.contains("lyric")) {
                decoded
            } else null
        }.getOrNull()
    }

    fun normalizeUrl(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
            ?: return null
        return if (trimmed.startsWith("//")) "https:$trimmed" else trimmed
    }

    fun looksLikeUrl(raw: String?): Boolean {
        val trimmed = raw?.trim() ?: return false
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return false
        return trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("//")
    }

    fun parseTopLists(rawJson: String, platform: String): List<PluginPlaylistGroup> {
        val arr = runCatching { json.parseToJsonElement(rawJson) as? JsonArray }.getOrNull() ?: return emptyList()
        return arr.mapNotNull { groupElem ->
            val groupObj = groupElem as? JsonObject ?: return@mapNotNull null
            val title = groupObj.str("title")
            val data = (groupObj["data"] as? JsonArray)?.mapNotNull { parsePlaylist(it, platform) }.orEmpty()
            if (data.isEmpty()) return@mapNotNull null
            PluginPlaylistGroup(title = title, data = data)
        }
    }

    fun parseRecommendTags(rawJson: String): RecommendPlaylistTagsResult {
        val obj = runCatching { json.parseToJsonElement(rawJson) as? JsonObject }.getOrNull()
            ?: return RecommendPlaylistTagsResult()
        val pinned = (obj["pinned"] as? JsonArray)?.mapNotNull { parseTag(it) }.orEmpty()
        val groups = (obj["data"] as? JsonArray)?.mapNotNull { groupElem ->
            val groupObj = groupElem as? JsonObject ?: return@mapNotNull null
            val title = groupObj.str("title").orEmpty()
            val tags = (groupObj["data"] as? JsonArray)?.mapNotNull { parseTag(it) }.orEmpty()
            if (tags.isEmpty()) return@mapNotNull null
            PluginTagGroup(title = title, data = tags)
        }.orEmpty()
        return RecommendPlaylistTagsResult(pinned = pinned, data = groups)
    }

    private fun parseTag(elem: JsonElement): PluginTag? {
        val obj = elem as? JsonObject ?: return null
        val id = obj.idStr() ?: return null
        val title = obj.str("title")?.takeIf { it.isNotBlank() } ?: id
        return PluginTag(id = id, title = title)
    }

    fun parseComments(rawJson: String): PagedResult<MusicComment> {
        val obj = runCatching { json.parseToJsonElement(rawJson) as? JsonObject }.getOrNull()
            ?: return PagedResult()
        val isEnd = obj.bool("isEnd") ?: true
        val data = (obj["data"] as? JsonArray)?.mapNotNull { parseComment(it, allowReplies = true) }.orEmpty()
        return PagedResult(isEnd = isEnd, data = data)
    }

    private fun parseComment(elem: JsonElement, allowReplies: Boolean): MusicComment? {
        val obj = elem as? JsonObject ?: return null
        val nickName = obj.str("nickName").orEmpty().ifBlank { "匿名" }
        val comment = obj.str("comment").orEmpty()
        if (comment.isBlank()) return null
        val replies = if (allowReplies) {
            (obj["replies"] as? JsonArray)?.mapNotNull { parseComment(it, allowReplies = false) }.orEmpty()
        } else emptyList()
        return MusicComment(
            id = obj.idStr(),
            nickName = nickName,
            avatar = normalizeUrl(obj.str("avatar")),
            comment = comment,
            like = obj.longVal("like"),
            createAt = obj.longVal("createAt"),
            location = obj.str("location"),
            replies = replies,
        )
    }

    fun parseSubscriptionPlugins(rawJson: String): Pair<String?, List<SubscriptionPluginItem>> {
        val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() ?: return null to emptyList()
        return when (root) {
            is JsonArray -> null to root.mapNotNull { parseSubscriptionItem(it) }
            is JsonObject -> {
                val desc = root.str("desc") ?: root.str("name")
                val arr = (root["plugins"] as? JsonArray)
                    ?: (root["urls"] as? JsonArray)
                    ?: (root["data"] as? JsonArray)
                    ?: return desc to emptyList()
                desc to arr.mapNotNull { parseSubscriptionItem(it) }
            }
            else -> null to emptyList()
        }
    }

    private fun parseSubscriptionItem(elem: JsonElement): SubscriptionPluginItem? {
        val obj = elem as? JsonObject ?: return null
        val url = obj.str("url")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val name = obj.str("name")?.takeIf { it.isNotBlank() } ?: url.substringAfterLast('/')
        val version = obj.str("version")?.takeIf { it.isNotBlank() } ?: "0.0.0"
        return SubscriptionPluginItem(name = name, url = url, version = version)
    }

    private fun stampPlatform(obj: JsonObject, platform: String): JsonObject {
        val map = obj.toMutableMap()
        map["platform"] = JsonPrimitive(platform)
        return JsonObject(map)
    }

    private fun JsonObject.str(key: String): String? {
        val p = this[key] as? JsonPrimitive ?: return null
        return if (p.isString) p.content else p.contentOrNull
    }

    private fun JsonObject.idStr(): String? {
        val p = this["id"] as? JsonPrimitive ?: return null
        return p.contentOrNull?.takeIf { it.isNotBlank() }
    }

    private fun JsonObject.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull
    private fun JsonObject.intVal(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull
    private fun JsonObject.longVal(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull
    private fun JsonObject.doubleVal(key: String): Double? = (this[key] as? JsonPrimitive)?.doubleOrNull

    private fun JsonObject.strList(key: String): List<String>? {
        val arr = this[key] as? JsonArray ?: return null
        return arr.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf { s -> s.isNotBlank() } }
    }
}
