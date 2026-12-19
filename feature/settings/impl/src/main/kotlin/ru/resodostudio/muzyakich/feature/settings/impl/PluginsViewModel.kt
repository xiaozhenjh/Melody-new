package ru.resodostudio.muzyakich.feature.settings.impl

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.resodostudio.muzyakich.core.data.repository.PlaylistsRepository
import ru.resodostudio.muzyakich.core.data.repository.PluginRepository
import ru.resodostudio.muzyakich.core.data.repository.SongsRepository
import ru.resodostudio.muzyakich.core.data.repository.UserDataRepository
import ru.resodostudio.muzyakich.core.media.service.MusicServiceConnection
import ru.resodostudio.muzyakich.core.model.Playlist
import ru.resodostudio.muzyakich.core.model.PlaylistSong
import ru.resodostudio.muzyakich.core.model.PluginInfo
import ru.resodostudio.muzyakich.core.model.PluginSubscription
import javax.inject.Inject
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.Uuid

@HiltViewModel
internal class PluginsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val pluginRepository: PluginRepository,
    private val userDataRepository: UserDataRepository,
    private val songsRepository: SongsRepository,
    private val playlistsRepository: PlaylistsRepository,
    private val musicServiceConnection: MusicServiceConnection,
) : ViewModel() {

    private val _isBusy = MutableStateFlow(false)
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    val uiState: StateFlow<PluginsUiState> = combine(
        pluginRepository.plugins,
        pluginRepository.subscriptions,
        userDataRepository.userData,
        _isBusy,
    ) { plugins, subscriptions, userData, isBusy ->
        PluginsUiState.Success(
            plugins = plugins,
            subscriptions = subscriptions,
            allowPluginDowngrade = userData.allowPluginDowngrade,
            isBusy = isBusy,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5.seconds),
        initialValue = PluginsUiState.Loading,
    )

    fun clearMessage() {
        _message.update { null }
    }

    fun setAllowPluginDowngrade(allow: Boolean) {
        viewModelScope.launch {
            userDataRepository.setAllowPluginDowngrade(allow)
        }
    }

    fun installFromUrl(url: String) {
        viewModelScope.launch {
            _isBusy.value = true
            pluginRepository.installPluginFromUrl(url)
                .onSuccess { _message.value = "已安装 ${it.platform} v${it.version}" }
                .onFailure { _message.value = it.message ?: "安装失败" }
            _isBusy.value = false
        }
    }

    fun installFromUri(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            runCatching {
                val code = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: throw IllegalStateException("无法读取文件")
                }
                pluginRepository.installPluginFromCode(code).getOrThrow()
            }.onSuccess {
                _message.value = "已安装 ${it.platform} v${it.version}"
            }.onFailure {
                _message.value = it.message ?: "导入失败"
            }
            _isBusy.value = false
        }
    }

    fun updatePlugin(platform: String) {
        viewModelScope.launch {
            _isBusy.value = true
            pluginRepository.updatePlugin(platform)
                .onSuccess { _message.value = "已更新 ${it.platform} v${it.version}" }
                .onFailure { _message.value = it.message ?: "更新失败" }
            _isBusy.value = false
        }
    }

    fun setPluginEnabled(platform: String, enabled: Boolean) {
        viewModelScope.launch {
            pluginRepository.setPluginEnabled(platform, enabled)
        }
    }

    fun updateUserVariables(platform: String, values: Map<String, String>) {
        viewModelScope.launch {
            pluginRepository.updateUserVariables(platform, values)
            _message.value = "已保存变量设置"
        }
    }

    fun uninstallPlugin(platform: String) {
        viewModelScope.launch {
            pluginRepository.uninstallPlugin(platform)
            _message.value = "已卸载 $platform"
        }
    }

    fun importMusicItem(platform: String, urlLike: String) {
        viewModelScope.launch {
            _isBusy.value = true
            pluginRepository.importMusicItem(platform, urlLike)
                .onSuccess { song ->
                    songsRepository.ensureSongSaved(song)
                    musicServiceConnection.playSongs(listOf(song))
                    _message.value = "已导入并播放: ${song.title}"
                }
                .onFailure { _message.value = it.message ?: "导入单曲失败" }
            _isBusy.value = false
        }
    }

    fun importPlaylist(platform: String, urlLike: String) {
        viewModelScope.launch {
            _isBusy.value = true
            pluginRepository.importPlaylist(platform, urlLike)
                .onSuccess { songs ->
                    if (songs.isEmpty()) {
                        _message.value = "歌单为空"
                    } else {
                        val playlist = Playlist(
                            uuid = Uuid.random(),
                            title = "$platform · 导入歌单",
                            timestamp = Clock.System.now(),
                            coverFilePath = songs.firstOrNull { it.artworkUri.isNotBlank() }?.artworkUri,
                            songs = songs.map { song -> PlaylistSong(uuid = Uuid.random(), song = song) },
                        )
                        playlistsRepository.upsertPlaylist(playlist)
                        musicServiceConnection.playSongs(songs)
                        _message.value = "已导入 ${songs.size} 首歌曲到歌单"
                    }
                }
                .onFailure { _message.value = it.message ?: "导入歌单失败" }
            _isBusy.value = false
        }
    }

    fun addSubscription(name: String, url: String) {
        viewModelScope.launch {
            _isBusy.value = true
            pluginRepository.addSubscription(name, url)
                .onSuccess { _message.value = "已添加订阅: ${it.name}" }
                .onFailure { _message.value = it.message ?: "添加订阅失败" }
            _isBusy.value = false
        }
    }

    fun updateSubscription(id: String, name: String, url: String) {
        viewModelScope.launch {
            _isBusy.value = true
            pluginRepository.updateSubscription(id, name, url)
                .onSuccess { _message.value = "已更新订阅: ${it.name}" }
                .onFailure { _message.value = it.message ?: "更新订阅失败" }
            _isBusy.value = false
        }
    }

    fun refreshSubscription(id: String) {
        viewModelScope.launch {
            _isBusy.value = true
            pluginRepository.refreshSubscription(id)
                .onSuccess { _message.value = "已刷新: ${it.name}" }
                .onFailure { _message.value = it.message ?: "刷新失败" }
            _isBusy.value = false
        }
    }

    fun deleteSubscription(id: String) {
        viewModelScope.launch {
            pluginRepository.deleteSubscription(id)
            _message.value = "已删除订阅"
        }
    }
}

sealed interface PluginsUiState {
    data object Loading : PluginsUiState
    data class Success(
        val plugins: List<PluginInfo>,
        val subscriptions: List<PluginSubscription>,
        val allowPluginDowngrade: Boolean,
        val isBusy: Boolean,
    ) : PluginsUiState
}
