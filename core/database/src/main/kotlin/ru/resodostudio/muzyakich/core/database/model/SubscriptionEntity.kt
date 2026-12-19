package ru.resodostudio.muzyakich.core.database.model

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "subscriptions")
data class SubscriptionEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val url: String,
    @ColumnInfo(name = "cached_plugins_json")
    val cachedPluginsJson: String,
    @ColumnInfo(name = "last_updated")
    val lastUpdated: Long?,
)
