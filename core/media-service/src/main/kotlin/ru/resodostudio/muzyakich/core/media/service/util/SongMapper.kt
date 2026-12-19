package ru.resodostudio.muzyakich.core.media.service.util

import android.net.Uri
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import ru.resodostudio.muzyakich.core.model.QueueSong
import ru.resodostudio.muzyakich.core.model.Song

internal fun Song.asMediaItem(): MediaItem {
    val resolvedUri = if (isPluginSong) {
        Uri.Builder()
            .scheme("plugin")
            .authority("resolve")
            .appendQueryParameter("mediaId", mediaId)
            .build()
    } else {
        mediaUri.toUri()
    }
    return buildPlayableMediaItem(
        mediaId = mediaId,
        mediaUri = resolvedUri,
        artworkUri = artworkUri.toUri(),
        title = title,
        artist = artist,
    )
}

internal fun MediaItem.asQueueSong(uid: String): QueueSong {
    return QueueSong(
        uid = uid,
        mediaId = mediaId,
        artist = mediaMetadata.artist?.toString() ?: "Unknown",
        artworkUri = mediaMetadata.artworkUri?.toString().orEmpty(),
        title = mediaMetadata.title?.toString() ?: "Unknown",
    )
}