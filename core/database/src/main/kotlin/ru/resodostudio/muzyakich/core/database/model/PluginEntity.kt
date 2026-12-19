package ru.resodostudio.muzyakich.core.database.model

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "plugins")
data class PluginEntity(
    @PrimaryKey
    val platform: String,
    val author: String,
    val version: String,
    @ColumnInfo(name = "src_url")
    val srcUrl: String?,
    @ColumnInfo(name = "file_name")
    val fileName: String,
    val hash: String,
    @ColumnInfo(name = "is_enabled")
    val isEnabled: Boolean,
    @ColumnInfo(name = "user_variables_json")
    val userVariablesJson: String,
    @ColumnInfo(name = "installed_at")
    val installedAt: Long,
)
