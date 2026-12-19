package ru.resodostudio.muzyakich.core.model

const val LOCAL_PLATFORM = "本地"

fun buildPluginMediaId(platform: String, id: String): String = "$platform::$id"

data class Song(
    val mediaId: String,
    val artistId: Long = 0L,
    val albumId: Long = 0L,
    val mediaUri: String = "",
    val artworkUri: String = "",
    val title: String,
    val artist: String,
    val album: String = "",
    val path: String = "",
    val duration: Long = 0L,
    val dateModified: Long = 0L,
    val bitrate: Int = 0,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val size: Int = 0,
    val bitsPerSample: Int? = null,
    val sampleRate: Int? = null,
    val trackNumber: Int = 0,
    val year: Int? = null,
    val genre: String? = null,
    val platform: String = LOCAL_PLATFORM,
    val externalId: String = "",
    val rawJson: String? = null,
    val lastPlayedEpochMs: Long? = null,
) {
    val isPluginSong: Boolean
        get() = platform != LOCAL_PLATFORM && (rawJson != null || externalId.isNotEmpty())
}
