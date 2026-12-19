package ru.resodostudio.muzyakich.feature.settings.impl

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.resodostudio.muzyakich.core.designsystem.component.MuzIconButton
import ru.resodostudio.muzyakich.core.designsystem.component.MuzSwitch
import ru.resodostudio.muzyakich.core.designsystem.component.MuzToggableListItem
import ru.resodostudio.muzyakich.core.designsystem.icon.MuzIcons
import ru.resodostudio.muzyakich.core.designsystem.icon.filled.Delete
import ru.resodostudio.muzyakich.core.designsystem.icon.filled.Edit
import ru.resodostudio.muzyakich.core.designsystem.icon.rounded.Add
import ru.resodostudio.muzyakich.core.designsystem.icon.rounded.ArrowBack
import ru.resodostudio.muzyakich.core.designsystem.icon.rounded.Link
import ru.resodostudio.muzyakich.core.designsystem.icon.rounded.MoreVert
import ru.resodostudio.muzyakich.core.designsystem.icon.rounded.MusicNote
import ru.resodostudio.muzyakich.core.designsystem.icon.rounded.PlaylistAdd
import ru.resodostudio.muzyakich.core.designsystem.icon.rounded.Public
import ru.resodostudio.muzyakich.core.designsystem.icon.rounded.Refresh
import ru.resodostudio.muzyakich.core.designsystem.icon.rounded.Tune
import ru.resodostudio.muzyakich.core.designsystem.icon.rounded.UploadFile
import ru.resodostudio.muzyakich.core.model.PluginInfo
import ru.resodostudio.muzyakich.core.model.PluginSubscription
import ru.resodostudio.muzyakich.core.model.SubscriptionPluginItem
import ru.resodostudio.muzyakich.core.ui.EmptyState
import ru.resodostudio.muzyakich.core.ui.LoadingState
import ru.resodostudio.muzyakich.core.ui.LocalSnackbarHostState
import ru.resodostudio.muzyakich.core.locales.R as localesR

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PluginsScreen(
    onBackClick: () -> Unit,
    viewModel: PluginsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current

    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showInstallUrlDialog by rememberSaveable { mutableStateOf(false) }
    var showAddSubDialog by rememberSaveable { mutableStateOf(false) }
    var editingSub by remember { mutableStateOf<PluginSubscription?>(null) }
    var varsTargetPlugin by remember { mutableStateOf<PluginInfo?>(null) }
    var importMusicTargetPlugin by remember { mutableStateOf<PluginInfo?>(null) }
    var importPlaylistTargetPlugin by remember { mutableStateOf<PluginInfo?>(null) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.installFromUri(uri)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(localesR.string.core_locales_plugins)) },
                navigationIcon = {
                    MuzIconButton(
                        onClick = onBackClick,
                        icon = MuzIcons.Rounded.ArrowBack,
                        contentDescription = stringResource(localesR.string.core_locales_back),
                        tooltipPosition = TooltipAnchorPosition.Right,
                    )
                },
                actions = {
                    MuzIconButton(
                        onClick = { showInstallUrlDialog = true },
                        icon = MuzIcons.Rounded.Link,
                        contentDescription = stringResource(localesR.string.core_locales_install_from_url),
                        modifier = Modifier.testTag("install_plugin_url_button"),
                    )
                    MuzIconButton(
                        onClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                        icon = MuzIcons.Rounded.UploadFile,
                        contentDescription = stringResource(localesR.string.core_locales_import_local_plugin),
                        modifier = Modifier.testTag("import_local_plugin_button"),
                    )
                },
            )
        },
        floatingActionButton = {
            if (selectedTab == 1) {
                FloatingActionButton(
                    onClick = { showAddSubDialog = true },
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = 80.dp)
                        .testTag("add_subscription_fab"),
                ) {
                    Icon(
                        imageVector = MuzIcons.Rounded.Add,
                        contentDescription = stringResource(localesR.string.core_locales_add_subscription),
                    )
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding()),
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text(stringResource(localesR.string.core_locales_installed)) },
                    modifier = Modifier.testTag("plugins_tab_installed"),
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text(stringResource(localesR.string.core_locales_subscriptions)) },
                    modifier = Modifier.testTag("plugins_tab_subscriptions"),
                )
            }

            when (val state = uiState) {
                PluginsUiState.Loading -> LoadingState(modifier = Modifier.fillMaxSize())
                is PluginsUiState.Success -> {
                    if (state.isBusy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    if (selectedTab == 0) {
                        InstalledPluginsList(
                            plugins = state.plugins,
                            allowPluginDowngrade = state.allowPluginDowngrade,
                            onAllowDowngradeChange = viewModel::setAllowPluginDowngrade,
                            onToggleEnabled = viewModel::setPluginEnabled,
                            onUpdateClick = viewModel::updatePlugin,
                            onVariablesClick = { varsTargetPlugin = it },
                            onImportMusicClick = { importMusicTargetPlugin = it },
                            onImportPlaylistClick = { importPlaylistTargetPlugin = it },
                            onUninstallClick = viewModel::uninstallPlugin,
                        )
                    } else {
                        SubscriptionsList(
                            subscriptions = state.subscriptions,
                            installedPlugins = state.plugins,
                            onRefreshClick = viewModel::refreshSubscription,
                            onEditClick = { editingSub = it },
                            onDeleteClick = viewModel::deleteSubscription,
                            onInstallPluginUrl = viewModel::installFromUrl,
                        )
                    }
                }
            }
        }
    }

    if (showInstallUrlDialog) {
        UrlInputDialog(
            title = stringResource(localesR.string.core_locales_install_from_url),
            placeholder = stringResource(localesR.string.core_locales_plugin_url_hint),
            hints = emptyList(),
            onConfirm = { url ->
                viewModel.installFromUrl(url)
                showInstallUrlDialog = false
            },
            onDismiss = { showInstallUrlDialog = false },
        )
    }

    if (showAddSubDialog || editingSub != null) {
        SubscriptionDialog(
            initialName = editingSub?.name.orEmpty(),
            initialUrl = editingSub?.url.orEmpty(),
            isEdit = editingSub != null,
            onConfirm = { name, url ->
                val target = editingSub
                if (target != null) {
                    viewModel.updateSubscription(target.id, name, url)
                } else {
                    viewModel.addSubscription(name, url)
                }
                showAddSubDialog = false
                editingSub = null
            },
            onDismiss = {
                showAddSubDialog = false
                editingSub = null
            },
        )
    }

    varsTargetPlugin?.let { plugin ->
        UserVariablesDialog(
            plugin = plugin,
            onSave = { values ->
                viewModel.updateUserVariables(plugin.platform, values)
                varsTargetPlugin = null
            },
            onDismiss = { varsTargetPlugin = null },
        )
    }

    importMusicTargetPlugin?.let { plugin ->
        UrlInputDialog(
            title = "${plugin.platform} · ${stringResource(localesR.string.core_locales_import_music)}",
            placeholder = stringResource(localesR.string.core_locales_import_url_hint),
            hints = plugin.hints.importMusicItem,
            onConfirm = { urlLike ->
                viewModel.importMusicItem(plugin.platform, urlLike)
                importMusicTargetPlugin = null
            },
            onDismiss = { importMusicTargetPlugin = null },
        )
    }

    importPlaylistTargetPlugin?.let { plugin ->
        UrlInputDialog(
            title = "${plugin.platform} · ${stringResource(localesR.string.core_locales_import_playlist)}",
            placeholder = stringResource(localesR.string.core_locales_import_url_hint),
            hints = plugin.hints.importPlaylist,
            onConfirm = { urlLike ->
                viewModel.importPlaylist(plugin.platform, urlLike)
                importPlaylistTargetPlugin = null
            },
            onDismiss = { importPlaylistTargetPlugin = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InstalledPluginsList(
    plugins: List<PluginInfo>,
    allowPluginDowngrade: Boolean,
    onAllowDowngradeChange: (Boolean) -> Unit,
    onToggleEnabled: (String, Boolean) -> Unit,
    onUpdateClick: (String) -> Unit,
    onVariablesClick: (PluginInfo) -> Unit,
    onImportMusicClick: (PluginInfo) -> Unit,
    onImportPlaylistClick: (PluginInfo) -> Unit,
    onUninstallClick: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "downgrade_toggle") {
            MuzToggableListItem(
                shapes = ListItemDefaults.shapes(shape = RoundedCornerShape(16.dp)),
                content = { Text(stringResource(localesR.string.core_locales_allow_plugin_downgrade)) },
                supportingContent = { Text(stringResource(localesR.string.core_locales_allow_plugin_downgrade_desc)) },
                trailingContent = {
                    MuzSwitch(checked = allowPluginDowngrade, onCheckedChange = null)
                },
                checked = allowPluginDowngrade,
                onCheckedChange = onAllowDowngradeChange,
                modifier = Modifier.testTag("allow_plugin_downgrade_toggle"),
            )
        }

        if (plugins.isEmpty()) {
            item(key = "empty_plugins") {
                EmptyState(
                    messageRes = localesR.string.core_locales_plugins_empty,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp, horizontal = 24.dp),
                )
            }
        } else {
            items(
                items = plugins,
                key = { it.platform },
            ) { plugin ->
                PluginCard(
                    plugin = plugin,
                    onToggleEnabled = { onToggleEnabled(plugin.platform, it) },
                    onUpdateClick = { onUpdateClick(plugin.platform) },
                    onVariablesClick = { onVariablesClick(plugin) },
                    onImportMusicClick = { onImportMusicClick(plugin) },
                    onImportPlaylistClick = { onImportPlaylistClick(plugin) },
                    onUninstallClick = { onUninstallClick(plugin.platform) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun PluginCard(
    plugin: PluginInfo,
    onToggleEnabled: (Boolean) -> Unit,
    onUpdateClick: () -> Unit,
    onVariablesClick: () -> Unit,
    onImportMusicClick: () -> Unit,
    onImportPlaylistClick: () -> Unit,
    onUninstallClick: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("plugin_card_${plugin.platform}"),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = plugin.platform,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitleParts = buildList {
                        add("v${plugin.version}")
                        if (plugin.author.isNotBlank()) add(plugin.author)
                    }
                    Text(
                        text = subtitleParts.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                MuzSwitch(
                    checked = plugin.isEnabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("plugin_switch_${plugin.platform}"),
                )
                Box {
                    MuzIconButton(
                        onClick = { menuExpanded = true },
                        icon = MuzIcons.Rounded.MoreVert,
                        contentDescription = stringResource(localesR.string.core_locales_more_options),
                    )
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        if (!plugin.srcUrl.isNullOrBlank()) {
                            DropdownMenuItem(
                                text = { Text(stringResource(localesR.string.core_locales_update)) },
                                leadingIcon = { Icon(MuzIcons.Rounded.Refresh, null) },
                                onClick = {
                                    menuExpanded = false
                                    onUpdateClick()
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(localesR.string.core_locales_uninstall)) },
                            leadingIcon = { Icon(MuzIcons.Filled.Delete, null) },
                            onClick = {
                                menuExpanded = false
                                onUninstallClick()
                            },
                        )
                    }
                }
            }

            val hasChips = plugin.userVariables.isNotEmpty() ||
                plugin.capabilities.hasImportMusicItem ||
                plugin.capabilities.hasImportPlaylist

            if (hasChips) {
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (plugin.userVariables.isNotEmpty()) {
                        AssistChip(
                            onClick = onVariablesClick,
                            label = { Text(stringResource(localesR.string.core_locales_user_variables)) },
                            leadingIcon = {
                                Icon(MuzIcons.Rounded.Tune, null, modifier = Modifier.size(18.dp))
                            },
                        )
                    }
                    if (plugin.capabilities.hasImportMusicItem) {
                        AssistChip(
                            onClick = onImportMusicClick,
                            label = { Text(stringResource(localesR.string.core_locales_import_music)) },
                            leadingIcon = {
                                Icon(MuzIcons.Rounded.MusicNote, null, modifier = Modifier.size(18.dp))
                            },
                        )
                    }
                    if (plugin.capabilities.hasImportPlaylist) {
                        AssistChip(
                            onClick = onImportPlaylistClick,
                            label = { Text(stringResource(localesR.string.core_locales_import_playlist)) },
                            leadingIcon = {
                                Icon(MuzIcons.Rounded.PlaylistAdd, null, modifier = Modifier.size(18.dp))
                            },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun SubscriptionsList(
    subscriptions: List<PluginSubscription>,
    installedPlugins: List<PluginInfo>,
    onRefreshClick: (String) -> Unit,
    onEditClick: (PluginSubscription) -> Unit,
    onDeleteClick: (String) -> Unit,
    onInstallPluginUrl: (String) -> Unit,
) {
    val installedByName = remember(installedPlugins) { installedPlugins.associateBy { it.platform } }
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }

    if (subscriptions.isEmpty()) {
        EmptyState(
            messageRes = localesR.string.core_locales_no_subscriptions,
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(
            items = subscriptions,
            key = { it.id },
        ) { sub ->
            val isExpanded = expandedId == sub.id || subscriptions.size == 1
            ElevatedCard(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                onClick = { expandedId = if (expandedId == sub.id) null else sub.id },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = MuzIcons.Rounded.Public,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp),
                        ) {
                            Text(
                                text = sub.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = sub.url,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        MuzIconButton(
                            onClick = { onRefreshClick(sub.id) },
                            icon = MuzIcons.Rounded.Refresh,
                            contentDescription = stringResource(localesR.string.core_locales_refresh),
                        )
                        MuzIconButton(
                            onClick = { onEditClick(sub) },
                            icon = MuzIcons.Filled.Edit,
                            contentDescription = stringResource(localesR.string.core_locales_edit),
                        )
                        MuzIconButton(
                            onClick = { onDeleteClick(sub.id) },
                            icon = MuzIcons.Filled.Delete,
                            contentDescription = stringResource(localesR.string.core_locales_delete),
                        )
                    }

                    if (isExpanded && sub.plugins.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(6.dp))
                        sub.plugins.forEach { item ->
                            SubscriptionPluginRow(
                                item = item,
                                installed = installedByName[item.name],
                                onInstallClick = { onInstallPluginUrl(item.url) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SubscriptionPluginRow(
    item: SubscriptionPluginItem,
    installed: PluginInfo?,
    onInstallClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "v${item.version}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val labelRes = when {
            installed == null -> localesR.string.core_locales_install
            installed.version != item.version -> localesR.string.core_locales_update
            else -> localesR.string.core_locales_installed
        }
        TextButton(
            onClick = onInstallClick,
            shapes = ButtonDefaults.shapes(),
        ) {
            Text(stringResource(labelRes))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UrlInputDialog(
    title: String,
    placeholder: String,
    hints: List<String>,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hints.isNotEmpty()) {
                    hints.forEach { hintLine ->
                        Text(
                            text = hintLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text(placeholder) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (text.isNotBlank()) onConfirm(text.trim()) },
                enabled = text.isNotBlank(),
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(localesR.string.core_locales_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(localesR.string.core_locales_cancel))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SubscriptionDialog(
    initialName: String,
    initialUrl: String,
    isEdit: Boolean,
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var url by rememberSaveable { mutableStateOf(initialUrl) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (isEdit) localesR.string.core_locales_edit else localesR.string.core_locales_add_subscription
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(localesR.string.core_locales_subscription_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text(stringResource(localesR.string.core_locales_subscription_url)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (url.isNotBlank()) onConfirm(name, url) },
                enabled = url.isNotBlank(),
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(localesR.string.core_locales_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(localesR.string.core_locales_cancel))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UserVariablesDialog(
    plugin: PluginInfo,
    onSave: (Map<String, String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val draft = remember(plugin.platform) {
        mutableStateMapOf<String, String>().apply {
            plugin.userVariables.forEach { v ->
                put(v.key, plugin.userVariableValues[v.key].orEmpty())
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${plugin.platform} · ${stringResource(localesR.string.core_locales_user_variables)}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                plugin.userVariables.forEach { variable ->
                    OutlinedTextField(
                        value = draft[variable.key].orEmpty(),
                        onValueChange = { draft[variable.key] = it },
                        label = { Text(variable.name) },
                        placeholder = if (variable.hint.isNotBlank()) {
                            { Text(variable.hint) }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(draft.toMap()) },
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(localesR.string.core_locales_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(localesR.string.core_locales_cancel))
            }
        },
    )
}
