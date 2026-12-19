package ru.resodostudio.muzyakich.feature.library.impl.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object FavoritesTabNavKey : NavKey

@Serializable
data object SearchTabNavKey : NavKey

@Serializable
data object HistoryTabNavKey : NavKey
