package ru.resodostudio.muzyakich.core.data.repository

import kotlinx.coroutines.flow.Flow
import ru.resodostudio.muzyakich.core.model.Playlist
import ru.resodostudio.muzyakich.core.model.Song
import kotlin.uuid.Uuid

interface PlaylistsRepository {

    fun getPlaylist(uuid: Uuid): Flow<Playlist?>

    fun getPlaylists(): Flow<List<Playlist>>

    suspend fun upsertPlaylist(playlist: Playlist)

    suspend fun deletePlaylist(uuid: Uuid)

    suspend fun addSongToPlaylist(playlistUuid: Uuid, songMediaId: String, position: Int)

    suspend fun addSongToPlaylist(playlistUuid: Uuid, song: Song, position: Int)

    suspend fun removeSongFromPlaylist(playlistSongUuid: Uuid)
}
