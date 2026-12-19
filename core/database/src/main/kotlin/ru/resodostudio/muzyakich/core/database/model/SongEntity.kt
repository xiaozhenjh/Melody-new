package ru.resodostudio.muzyakich.core.database.model

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey
import ru.resodostudio.muzyakich.core.model.LOCAL_PLATFORM
import kotlin.time.Instant
import kotlin.uuid.Uuid

@Entity(
    tableName = "songs",
    indices = [
        Index("media_id"),
    ],
)
data class SongEntity(
    @PrimaryKey
    val uuid: Uuid,
    @ColumnInfo(name = "media_id")
    val mediaId: String,
    @ColumnInfo(name = "is_favorite")
    val isFavorite: Boolean,
    @ColumnInfo(name = "play_count")
    val playCount: Int,
    @ColumnInfo(name = "last_played")
    val lastPlayed: Instant?,
    @ColumnInfo(name = "platform", defaultValue = LOCAL_PLATFORM)
    val platform: String = LOCAL_PLATFORM,
    @ColumnInfo(name = "external_id", defaultValue = "")
    val externalId: String = "",
    @ColumnInfo(name = "title", defaultValue = "")
    val title: String = "",
    @ColumnInfo(name = "artist", defaultValue = "")
    val artist: String = "",
    @ColumnInfo(name = "album", defaultValue = "")
    val album: String = "",
    @ColumnInfo(name = "artwork_uri", defaultValue = "")
    val artworkUri: String = "",
    @ColumnInfo(name = "media_uri", defaultValue = "")
    val mediaUri: String = "",
    @ColumnInfo(name = "duration", defaultValue = "0")
    val duration: Long = 0L,
    @ColumnInfo(name = "raw_json")
    val rawJson: String? = null,
)