package ru.resodostudio.muzyakich.core.database

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import kotlin.uuid.Uuid

internal object DatabaseMigrations {

    val Schema4to5 = object : Migration(4, 5) {
        override suspend fun migrate(connection: SQLiteConnection) {
            connection.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `playlist_songs_new` (
                    `uuid` TEXT NOT NULL,
                    `playlist_uuid` TEXT NOT NULL,
                    `song_uuid` TEXT NOT NULL,
                    `position` INTEGER NOT NULL,
                    PRIMARY KEY(`uuid`),
                    FOREIGN KEY(`playlist_uuid`) REFERENCES `playlists`(`uuid`) ON DELETE CASCADE,
                    FOREIGN KEY(`song_uuid`) REFERENCES `songs`(`uuid`) ON DELETE CASCADE
                )
                """.trimIndent()
            )

            val existingRows = buildList {
                connection.prepare(
                    "SELECT `playlist_uuid`, `song_uuid`, `position` FROM `playlist_songs`"
                ).use { statement ->
                    while (statement.step()) {
                        add(
                            Triple(
                                statement.getText(0),
                                statement.getText(1),
                                statement.getInt(2),
                            )
                        )
                    }
                }
            }

            connection.prepare(
                "INSERT INTO `playlist_songs_new` (`uuid`, `playlist_uuid`, `song_uuid`, `position`) " +
                        "VALUES (?, ?, ?, ?)"
            ).use { statement ->
                for ((playlistUuid, songUuid, position) in existingRows) {
                    statement.bindText(1, Uuid.random().toHexString())
                    statement.bindText(2, playlistUuid)
                    statement.bindText(3, songUuid)
                    statement.bindInt(4, position)
                    statement.step()
                    statement.reset()
                }
            }

            connection.execSQL("DROP TABLE `playlist_songs`")
            connection.execSQL("ALTER TABLE `playlist_songs_new` RENAME TO `playlist_songs`")

            connection.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_playlist_songs_playlist_uuid_position` " +
                        "ON `playlist_songs` (`playlist_uuid`, `position`)"
            )
            connection.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_playlist_songs_song_uuid` " +
                        "ON `playlist_songs` (`song_uuid`)"
            )
        }
    }

    val Schema5to6 = object : Migration(5, 6) {
        override suspend fun migrate(connection: SQLiteConnection) {
            connection.execSQL("ALTER TABLE `songs` ADD COLUMN `platform` TEXT NOT NULL DEFAULT '本地'")
            connection.execSQL("ALTER TABLE `songs` ADD COLUMN `external_id` TEXT NOT NULL DEFAULT ''")
            connection.execSQL("ALTER TABLE `songs` ADD COLUMN `title` TEXT NOT NULL DEFAULT ''")
            connection.execSQL("ALTER TABLE `songs` ADD COLUMN `artist` TEXT NOT NULL DEFAULT ''")
            connection.execSQL("ALTER TABLE `songs` ADD COLUMN `album` TEXT NOT NULL DEFAULT ''")
            connection.execSQL("ALTER TABLE `songs` ADD COLUMN `artwork_uri` TEXT NOT NULL DEFAULT ''")
            connection.execSQL("ALTER TABLE `songs` ADD COLUMN `media_uri` TEXT NOT NULL DEFAULT ''")
            connection.execSQL("ALTER TABLE `songs` ADD COLUMN `duration` INTEGER NOT NULL DEFAULT 0")
            connection.execSQL("ALTER TABLE `songs` ADD COLUMN `raw_json` TEXT")

            connection.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `plugins` (
                    `platform` TEXT NOT NULL,
                    `author` TEXT NOT NULL,
                    `version` TEXT NOT NULL,
                    `src_url` TEXT,
                    `file_name` TEXT NOT NULL,
                    `hash` TEXT NOT NULL,
                    `is_enabled` INTEGER NOT NULL,
                    `user_variables_json` TEXT NOT NULL,
                    `installed_at` INTEGER NOT NULL,
                    PRIMARY KEY(`platform`)
                )
                """.trimIndent()
            )
            connection.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `subscriptions` (
                    `id` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `url` TEXT NOT NULL,
                    `cached_plugins_json` TEXT NOT NULL,
                    `last_updated` INTEGER,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
        }
    }
}
