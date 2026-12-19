package ru.resodostudio.muzyakich.core.data.repository.impl

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import ru.resodostudio.muzyakich.core.data.repository.PluginRepository
import ru.resodostudio.muzyakich.core.data.repository.SongsRepository
import ru.resodostudio.muzyakich.core.database.dao.SongDao
import ru.resodostudio.muzyakich.core.database.model.SongEntity
import ru.resodostudio.muzyakich.core.mediastore.MediaStoreDataSource
import ru.resodostudio.muzyakich.core.mediastore.model.asExternalModel
import ru.resodostudio.muzyakich.core.model.LOCAL_PLATFORM
import ru.resodostudio.muzyakich.core.model.Song
import ru.resodostudio.muzyakich.core.model.SortBy
import ru.resodostudio.muzyakich.core.model.SortOrder
import javax.inject.Inject
import kotlin.time.Clock
import kotlin.uuid.Uuid

internal class SongsRepositoryImpl @Inject constructor(
    private val mediaStoreDataSource: MediaStoreDataSource,
    private val songDao: SongDao,
    private val pluginRepository: PluginRepository,
) : SongsRepository {

    override fun getSong(mediaId: String): Flow<Song?> {
        return combine(
            mediaStoreDataSource.songs,
            songDao.getSong(mediaId),
            pluginRepository.transientSongs,
        ) { mediaStoreSongs, songEntity, transientMap ->
            val transient = transientMap[mediaId]
            val local = mediaStoreSongs.find { it.mediaId == mediaId }
            when {
                local != null -> local.asExternalModel(
                    isFavorite = songEntity?.isFavorite ?: false,
                    playCount = songEntity?.playCount ?: 0,
                )
                songEntity != null && songEntity.platform != LOCAL_PLATFORM && songEntity.title.isNotEmpty() -> {
                    songEntity.asPluginSong(transient?.rawJson)
                }
                transient != null -> transient.copy(
                    isFavorite = songEntity?.isFavorite ?: transient.isFavorite,
                    playCount = songEntity?.playCount ?: transient.playCount,
                    lastPlayedEpochMs = songEntity?.lastPlayed?.toEpochMilliseconds(),
                )
                else -> null
            }
        }
    }

    override fun getSongs(
        sortBy: SortBy,
        sortOrder: SortOrder,
    ): Flow<List<Song>> {
        return combine(
            mediaStoreDataSource.songs,
            songDao.getSongs(),
        ) { mediaStoreSongs, songEntities ->
            val entityById = songEntities.associateBy { it.mediaId }
            val result = ArrayList<Song>(mediaStoreSongs.size + songEntities.size)
            val seenIds = HashSet<String>()

            for (msSong in mediaStoreSongs) {
                val entity = entityById[msSong.mediaId]
                seenIds.add(msSong.mediaId)
                result.add(
                    msSong.asExternalModel(
                        isFavorite = entity?.isFavorite ?: false,
                        playCount = entity?.playCount ?: 0,
                    )
                )
            }
            for (entity in songEntities) {
                if (entity.mediaId !in seenIds && entity.platform != LOCAL_PLATFORM && entity.title.isNotEmpty()) {
                    result.add(entity.asPluginSong())
                }
            }
            val comparator = when (sortBy) {
                SortBy.ARTIST -> compareBy(Song::artist)
                SortBy.TITLE -> compareBy(Song::title)
            }
            result.apply {
                sortWith(if (sortOrder == SortOrder.ASCENDING) comparator else comparator.reversed())
            }
        }
    }

    override fun getFavoriteSongs(): Flow<List<Song>> {
        return combine(
            songDao.getFavoriteSongs(),
            mediaStoreDataSource.songs,
        ) { favEntities, mediaStoreSongs ->
            val msMap = mediaStoreSongs.associateBy { it.mediaId }
            favEntities.mapNotNull { entity ->
                val ms = msMap[entity.mediaId]
                when {
                    ms != null -> ms.asExternalModel(isFavorite = true, playCount = entity.playCount)
                    entity.platform != LOCAL_PLATFORM && entity.title.isNotEmpty() -> entity.asPluginSong()
                    else -> null
                }
            }
        }
    }

    override fun getHistorySongs(): Flow<List<Song>> {
        return combine(
            songDao.getHistorySongs(),
            mediaStoreDataSource.songs,
        ) { historyEntities, mediaStoreSongs ->
            val msMap = mediaStoreSongs.associateBy { it.mediaId }
            historyEntities.mapNotNull { entity ->
                val ms = msMap[entity.mediaId]
                when {
                    ms != null -> ms.asExternalModel(
                        isFavorite = entity.isFavorite,
                        playCount = entity.playCount,
                    ).copy(lastPlayedEpochMs = entity.lastPlayed?.toEpochMilliseconds())
                    entity.platform != LOCAL_PLATFORM && entity.title.isNotEmpty() -> entity.asPluginSong()
                    else -> null
                }
            }
        }
    }

    override fun getTotalPlayCount(): Flow<Int> = songDao.getTotalPlayCount().map { it ?: 0 }

    override suspend fun ensureSongSaved(song: Song) {
        val existing = songDao.getSong(song.mediaId).first()
        songDao.upsertSong(
            SongEntity(
                uuid = existing?.uuid ?: Uuid.random(),
                mediaId = song.mediaId,
                isFavorite = existing?.isFavorite ?: song.isFavorite,
                playCount = existing?.playCount ?: song.playCount,
                lastPlayed = existing?.lastPlayed,
                platform = song.platform,
                externalId = song.externalId.ifBlank { existing?.externalId.orEmpty() },
                title = song.title.ifBlank { existing?.title.orEmpty() },
                artist = song.artist.ifBlank { existing?.artist.orEmpty() },
                album = song.album.ifBlank { existing?.album.orEmpty() },
                artworkUri = song.artworkUri.ifBlank { existing?.artworkUri.orEmpty() },
                mediaUri = song.mediaUri.ifBlank { existing?.mediaUri.orEmpty() },
                duration = if (song.duration > 0) song.duration else existing?.duration ?: 0L,
                rawJson = song.rawJson ?: existing?.rawJson,
            )
        )
    }

    override suspend fun toggleFavorite(mediaId: String, isFavorite: Boolean) {
        val cached = pluginRepository.getCachedSong(mediaId)
        val songEntity = songDao.getSong(mediaId).first()
        songDao.upsertSong(
            SongEntity(
                uuid = songEntity?.uuid ?: Uuid.random(),
                mediaId = mediaId,
                isFavorite = isFavorite,
                playCount = songEntity?.playCount ?: 0,
                lastPlayed = songEntity?.lastPlayed,
                platform = cached?.platform ?: songEntity?.platform ?: LOCAL_PLATFORM,
                externalId = cached?.externalId ?: songEntity?.externalId.orEmpty(),
                title = cached?.title ?: songEntity?.title.orEmpty(),
                artist = cached?.artist ?: songEntity?.artist.orEmpty(),
                album = cached?.album ?: songEntity?.album.orEmpty(),
                artworkUri = cached?.artworkUri ?: songEntity?.artworkUri.orEmpty(),
                mediaUri = cached?.mediaUri ?: songEntity?.mediaUri.orEmpty(),
                duration = cached?.duration ?: songEntity?.duration ?: 0L,
                rawJson = cached?.rawJson ?: songEntity?.rawJson,
            )
        )
    }

    override suspend fun toggleFavorite(song: Song, isFavorite: Boolean) {
        pluginRepository.cacheSongs(listOf(song))
        ensureSongSaved(song)
        val songEntity = songDao.getSong(song.mediaId).first() ?: return
        songDao.upsertSong(songEntity.copy(isFavorite = isFavorite))
    }

    override suspend fun incrementPlayCount(mediaId: String) {
        val lastPlayed = Clock.System.now()
        val updatedRows = songDao.incrementPlayCount(mediaId, lastPlayed)
        if (updatedRows == 0) {
            val cached = pluginRepository.getCachedSong(mediaId)
            songDao.upsertSong(
                SongEntity(
                    uuid = Uuid.random(),
                    mediaId = mediaId,
                    isFavorite = false,
                    playCount = 1,
                    lastPlayed = lastPlayed,
                    platform = cached?.platform ?: LOCAL_PLATFORM,
                    externalId = cached?.externalId.orEmpty(),
                    title = cached?.title.orEmpty(),
                    artist = cached?.artist.orEmpty(),
                    album = cached?.album.orEmpty(),
                    artworkUri = cached?.artworkUri.orEmpty(),
                    mediaUri = cached?.mediaUri.orEmpty(),
                    duration = cached?.duration ?: 0L,
                    rawJson = cached?.rawJson,
                )
            )
        }
    }

    override suspend fun recordPlayback(song: Song) {
        pluginRepository.cacheSongs(listOf(song))
        val lastPlayed = Clock.System.now()
        val existing = songDao.getSong(song.mediaId).first()
        songDao.upsertSong(
            SongEntity(
                uuid = existing?.uuid ?: Uuid.random(),
                mediaId = song.mediaId,
                isFavorite = existing?.isFavorite ?: song.isFavorite,
                playCount = (existing?.playCount ?: 0) + 1,
                lastPlayed = lastPlayed,
                platform = song.platform,
                externalId = song.externalId.ifBlank { existing?.externalId.orEmpty() },
                title = song.title.ifBlank { existing?.title.orEmpty() },
                artist = song.artist.ifBlank { existing?.artist.orEmpty() },
                album = song.album.ifBlank { existing?.album.orEmpty() },
                artworkUri = song.artworkUri.ifBlank { existing?.artworkUri.orEmpty() },
                mediaUri = song.mediaUri.ifBlank { existing?.mediaUri.orEmpty() },
                duration = if (song.duration > 0) song.duration else existing?.duration ?: 0L,
                rawJson = song.rawJson ?: existing?.rawJson,
            )
        )
    }

    override suspend fun removeFromHistory(mediaId: String) {
        songDao.removeFromHistory(mediaId)
    }

    override suspend fun clearHistory() {
        songDao.clearHistory()
    }
}

internal fun SongEntity.asPluginSong(fallbackRawJson: String? = null): Song {
    return Song(
        mediaId = mediaId,
        mediaUri = mediaUri,
        artworkUri = artworkUri,
        title = title,
        artist = artist,
        album = album,
        duration = duration,
        isFavorite = isFavorite,
        playCount = playCount,
        platform = platform,
        externalId = externalId,
        rawJson = rawJson ?: fallbackRawJson,
        lastPlayedEpochMs = lastPlayed?.toEpochMilliseconds(),
    )
}