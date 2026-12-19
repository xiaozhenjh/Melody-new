package ru.resodostudio.muzyakich.feature.artist.detail.api

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import ru.resodostudio.muzyakich.core.navigation.Navigator

@Serializable
data class ArtistNavKey(val artistId: Long) : NavKey

@Serializable
data class PluginArtistNavKey(val platform: String, val artistId: String) : NavKey

fun Navigator.navigateToArtist(artistId: Long) = navigate(ArtistNavKey(artistId))

fun Navigator.navigateToPluginArtist(platform: String, artistId: String) =
    navigate(PluginArtistNavKey(platform, artistId))
