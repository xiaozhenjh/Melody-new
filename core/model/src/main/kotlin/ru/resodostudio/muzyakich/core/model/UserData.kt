package ru.resodostudio.muzyakich.core.model

data class UserData(
    val darkThemeConfig: DarkThemeConfig,
    val useDynamicColor: Boolean,
    val filterConfig: FilterConfig,
    val preferredQuality: PluginQuality = PluginQuality.STANDARD,
    val allowPluginDowngrade: Boolean = false,
)