package ru.resodostudio.muzyakich.feature.library.impl.model

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavKey
import ru.resodostudio.muzyakich.core.designsystem.icon.MuzIcons
import ru.resodostudio.muzyakich.core.designsystem.icon.filled.Star
import ru.resodostudio.muzyakich.core.designsystem.icon.rounded.History
import ru.resodostudio.muzyakich.core.designsystem.icon.rounded.Search
import ru.resodostudio.muzyakich.core.designsystem.icon.rounded.Star
import ru.resodostudio.muzyakich.core.locales.R
import ru.resodostudio.muzyakich.feature.library.impl.navigation.FavoritesTabNavKey
import ru.resodostudio.muzyakich.feature.library.impl.navigation.HistoryTabNavKey
import ru.resodostudio.muzyakich.feature.library.impl.navigation.SearchTabNavKey

enum class LibraryTab(
    @StringRes val titleRes: Int,
    val unselectedIcon: ImageVector,
    val selectedIcon: ImageVector,
    val navKey: NavKey,
) {
    FAVORITES(
        titleRes = R.string.core_locales_favorites,
        unselectedIcon = MuzIcons.Rounded.Star,
        selectedIcon = MuzIcons.Filled.Star,
        navKey = FavoritesTabNavKey,
    ),
    SEARCH(
        titleRes = R.string.core_locales_search,
        unselectedIcon = MuzIcons.Rounded.Search,
        selectedIcon = MuzIcons.Rounded.Search,
        navKey = SearchTabNavKey,
    ),
    HISTORY(
        titleRes = R.string.core_locales_history,
        unselectedIcon = MuzIcons.Rounded.History,
        selectedIcon = MuzIcons.Rounded.History,
        navKey = HistoryTabNavKey,
    ),
}