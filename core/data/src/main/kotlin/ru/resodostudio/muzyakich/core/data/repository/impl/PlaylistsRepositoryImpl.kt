package ru.resodostudio.muzyakich.core.data.repository.impl

import android.content.Context
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import ru.resodostudio.muzyakich.core.common.Dispatcher
import ru.resodostudio.muzyakich.core.common.MuzDispatchers.IO
import ru.resodostudio.muzyakich.core.data.model.asEntity
import ru.resodostudio.muzyakich.core.data.model.asExternalModel
import ru.resodostudio.muzyakich.core.data.repository.PlaylistsRepository
import ru.resodostudio.muzyakich.core.data.repository.PluginRepository
import ru.resodostudio.muzyakich.core.data.repository.SongsRepository
import ru.resodostudio.muzyakich.core.database.dao.PlaylistDao
import ru.resodostudio.muzyakich.core.database.dao.SongDao
import ru.resodostudio.muzyakich.core.database.model.PlaylistSongCrossRef
import ru.resodostudio.muzyakich.core.database.model.SongEntity
import ru.resodostudio.muzyakich.core.mediastore.MediaStoreDataSource
import ru.resodostudio.muzyakich.core.mediastore.model.asExternalModel
import ru.resodostudio.muzyakich.core.model.LOCAL_PLATFORM
import ru.resodostudio.muzyakich.core.model.Playlist
import ru.resodostudio.muzyakich.core.model.PlaylistSong
import ru.resodostudio.muzyakich.core.model.Song
import java.io.File
import javax.inject.Inject
import kotlin.uuid.Uuid

internal class PlaylistsRepositoryImpl @Inject constructor(
    private val playlistDao: PlaylistDao,
    private val songDao: SongDao,
    private val mediaStoreDataSource: MediaStoreDataSource,
    private val pluginRepository: PluginRepository,
    private val songsRepository: SongsRepository,
    @ApplicationContext private val context: Context,
    @Dispatcher(IO) private val ioDispatcher: CoroutineDispatcher,
) : PlaylistsRepository {

    override fun getPlaylist(uuid: Uuid): Flow<Playlist?> {
        return combine(
            playlistDao.getPlaylistWithSongsEntity(uuid),
            playlistDao.getPlaylistSongCrossRefs(uuid),
            mediaStoreDataSource.songs,
        ) { playlistWithSongs, crossRefs, mediaStoreSongs ->
            playlistWithSongs?.let {
                val msMap = mediaStoreSongs.associateBy { ms -> ms.mediaId }
                val playlistSongs = crossRefs.mapNotNull { crossRef ->
                    val songEntity = it.songs
                        .find { entity -> entity.uuid == crossRef.songUuid }
                        ?: return@mapNotNull null
                    val song = resolveEntityToSong(songEntity, msMap) ?: return@mapNotNull null

                    PlaylistSong(
                        uuid = crossRef.uuid,
                        song = song,
                    )
                }

                it.playlist.asExternalModel(songs = playlistSongs)
            }
        }
    }

    override fun getPlaylists(): Flow<List<Playlist>> {
        return combine(
            playlistDao.getPlaylistWithSongsEntities(),
            playlistDao.getAllPlaylistSongCrossRefs(),
            mediaStoreDataSource.songs,
        ) { playlistsWithSongs, allCrossRefs, mediaStoreSongs ->
            val msMap = mediaStoreSongs.associateBy { ms -> ms.mediaId }
            playlistsWithSongs.map { playlistWithSongs ->
                val playlistCrossRefs = allCrossRefs
                    .filter { it.playlistUuid == playlistWithSongs.playlist.uuid }
                val playlistSongs = playlistCrossRefs.mapNotNull { crossRef ->
                    val songEntity = playlistWithSongs.songs
                        .find { entity -> entity.uuid == crossRef.songUuid }
                        ?: return@mapNotNull null
                    val song = resolveEntityToSong(songEntity, msMap) ?: return@mapNotNull null

                    PlaylistSong(
                        uuid = crossRef.uuid,
                        song = song,
                    )
                }

                playlistWithSongs.playlist.asExternalModel(songs = playlistSongs)
            }
        }
    }

    private fun resolveEntityToSong(
        entity: SongEntity,
        msMap: Map<String, ru.resodostudio.muzyakich.core.mediastore.model.MediaStoreSong>,
    ): Song? {
        val ms = msMap[entity.mediaId]
        return when {
            ms != null -> ms.asExternalModel(isFavorite = entity.isFavorite, playCount = entity.playCount)
            entity.platform != LOCAL_PLATFORM && entity.title.isNotEmpty() -> entity.asPluginSong()
            else -> null
        }
    }

    override suspend fun upsertPlaylist(playlist: Playlist) {
        val oldCoverPath = playlistDao.getPlaylistWithSongsEntity(playlist.uuid)
            .first()?.playlist?.coverFilePath

        val finalCoverPath = if (playlist.coverFilePath != oldCoverPath) {
            oldCoverPath?.let { deleteCoverFile(it) }
            playlist.coverFilePath?.let { coverFilePath ->
                saveCoverFile(
                    uriString = coverFilePath,
                    playlistUuid = playlist.uuid,
                )
            }
        } else {
            oldCoverPath
        }

        val finalPlaylist = playlist.copy(coverFilePath = finalCoverPath)

        val crossRefs = finalPlaylist.songs.mapIndexed { index, playlistSong ->
            songsRepository.ensureSongSaved(playlistSong.song)
            PlaylistSongCrossRef(
                uuid = playlistSong.uuid,
                playlistUuid = finalPlaylist.uuid,
                songUuid = ensureSongEntityExists(playlistSong.song.mediaId),
                position = index,
            )
        }
        playlistDao.updatePlaylistWithSongs(finalPlaylist.asEntity(), crossRefs)
    }

    override suspend fun deletePlaylist(uuid: Uuid) {
        playlistDao.getPlaylistWithSongsEntity(uuid)
            .first()?.playlist?.coverFilePath
            ?.let { deleteCoverFile(it) }
        playlistDao.deletePlaylist(uuid)
    }

    override suspend fun addSongToPlaylist(playlistUuid: Uuid, songMediaId: String, position: Int) {
        pluginRepository.getCachedSong(songMediaId)?.let { songsRepository.ensureSongSaved(it) }
        playlistDao.upsertPlaylistSongCrossRefs(
            listOf(
                PlaylistSongCrossRef(
                    uuid = Uuid.random(),
                    playlistUuid = playlistUuid,
                    songUuid = ensureSongEntityExists(songMediaId),
                    position = position,
                )
            )
        )
    }

    override suspend fun addSongToPlaylist(playlistUuid: Uuid, song: Song, position: Int) {
        pluginRepository.cacheSongs(listOf(song))
        songsRepository.ensureSongSaved(song)
        addSongToPlaylist(playlistUuid, song.mediaId, position)
    }

    override suspend fun removeSongFromPlaylist(playlistSongUuid: Uuid) {
        playlistDao.deletePlaylistSongCrossRefAndShiftPositions(playlistSongUuid)
    }

    private suspend fun ensureSongEntityExists(songMediaId: String): Uuid {
        val songEntity = songDao.getSong(songMediaId).first()
        val songUuid = songEntity?.uuid ?: Uuid.random()

        if (songEntity == null) {
            val cached = pluginRepository.getCachedSong(songMediaId)
            songDao.upsertSong(
                SongEntity(
                    uuid = songUuid,
                    mediaId = songMediaId,
                    isFavorite = false,
                    playCount = 0,
                    lastPlayed = null,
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
        return songUuid
    }

    private suspend fun getCoversDir(): File = withContext(ioDispatcher) {
        File(context.filesDir, "playlist_covers").apply {
            if (!exists()) mkdirs()
        }
    }

    private suspend fun saveCoverFile(uriString: String, playlistUuid: Uuid): String? =
        withContext(ioDispatcher) {
            runCatching {
                val destinationFile = File(getCoversDir(), "$playlistUuid.jpg")
                context.contentResolver.openInputStream(uriString.toUri())?.use { input ->
                    destinationFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                destinationFile.absolutePath
            }.getOrNull()
        }

    private suspend fun deleteCoverFile(filePath: String) {
        withContext(ioDispatcher) {
            runCatching {
                File(filePath).takeIf { it.exists() }?.delete()
            }
        }
    }
}
