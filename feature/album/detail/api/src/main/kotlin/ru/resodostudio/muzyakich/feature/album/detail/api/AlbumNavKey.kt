package ru.resodostudio.muzyakich.feature.album.detail.api

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import ru.resodostudio.muzyakich.core.navigation.Navigator

@Serializable
data class AlbumNavKey(val albumId: Long) : NavKey

@Serializable
data class PluginAlbumNavKey(val platform: String, val albumId: String) : NavKey

fun Navigator.navigateToAlbum(albumId: Long) = navigate(AlbumNavKey(albumId))

fun Navigator.navigateToPluginAlbum(platform: String, albumId: String) =
    navigate(PluginAlbumNavKey(platform, albumId))
