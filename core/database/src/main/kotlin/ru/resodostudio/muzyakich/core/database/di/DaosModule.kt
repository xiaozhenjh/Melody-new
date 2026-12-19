package ru.resodostudio.muzyakich.core.database.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import ru.resodostudio.muzyakich.core.database.MuzDatabase
import ru.resodostudio.muzyakich.core.database.dao.PlaylistDao
import ru.resodostudio.muzyakich.core.database.dao.PluginDao
import ru.resodostudio.muzyakich.core.database.dao.SongDao
import ru.resodostudio.muzyakich.core.database.dao.SubscriptionDao

@Module
@InstallIn(SingletonComponent::class)
internal object DaosModule {

    @Provides
    fun providesFavoriteSongDao(database: MuzDatabase): SongDao = database.songDao()

    @Provides
    fun providesPlaylistDao(database: MuzDatabase): PlaylistDao = database.playlistDao()

    @Provides
    fun providesPluginDao(database: MuzDatabase): PluginDao = database.pluginDao()

    @Provides
    fun providesSubscriptionDao(database: MuzDatabase): SubscriptionDao = database.subscriptionDao()
}