package ru.resodostudio.muzyakich.core.database.dao

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow
import ru.resodostudio.muzyakich.core.database.model.PluginEntity

@Dao
interface PluginDao {

    @Query("SELECT * FROM plugins ORDER BY installed_at DESC")
    fun getPlugins(): Flow<List<PluginEntity>>

    @Query("SELECT * FROM plugins WHERE platform = :platform")
    suspend fun getPlugin(platform: String): PluginEntity?

    @Upsert
    suspend fun upsertPlugin(plugin: PluginEntity)

    @Query("UPDATE plugins SET is_enabled = :isEnabled WHERE platform = :platform")
    suspend fun setPluginEnabled(platform: String, isEnabled: Boolean)

    @Query("UPDATE plugins SET user_variables_json = :varsJson WHERE platform = :platform")
    suspend fun updateUserVariables(platform: String, varsJson: String)

    @Query("DELETE FROM plugins WHERE platform = :platform")
    suspend fun deletePlugin(platform: String)
}
