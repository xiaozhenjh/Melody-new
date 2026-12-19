package ru.resodostudio.muzyakich.feature.settings.impl

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import ru.resodostudio.muzyakich.core.designsystem.component.MuzSelectableListItem
import ru.resodostudio.muzyakich.core.designsystem.icon.MuzIcons
import ru.resodostudio.muzyakich.core.designsystem.icon.filled.HighQuality
import ru.resodostudio.muzyakich.core.model.PluginQuality
import ru.resodostudio.muzyakich.core.locales.R as localesR

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun QualityDialog(
    currentQuality: PluginQuality,
    onQualityUpdate: (PluginQuality) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedQuality by rememberSaveable { mutableStateOf(currentQuality) }
    val options = listOf(
        PluginQuality.LOW to stringResource(localesR.string.core_locales_quality_low),
        PluginQuality.STANDARD to stringResource(localesR.string.core_locales_quality_standard),
        PluginQuality.HIGH to stringResource(localesR.string.core_locales_quality_high),
        PluginQuality.SUPER to stringResource(localesR.string.core_locales_quality_super),
    )

    AlertDialog(
        title = {
            Text(
                text = stringResource(localesR.string.core_locales_preferred_quality),
                textAlign = TextAlign.Center,
            )
        },
        icon = {
            Icon(
                imageVector = MuzIcons.Filled.HighQuality,
                contentDescription = null,
            )
        },
        onDismissRequest = onDismiss,
        modifier = modifier,
        confirmButton = {
            Button(
                onClick = {
                    onQualityUpdate(selectedQuality)
                    onDismiss()
                },
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(localesR.string.core_locales_confirm))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(localesR.string.core_locales_cancel))
            }
        },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                itemsIndexed(
                    items = options,
                    key = { _, item -> item.first.name },
                ) { index, (quality, label) ->
                    val selected = selectedQuality == quality
                    MuzSelectableListItem(
                        content = {
                            Text(
                                text = label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        selected = selected,
                        onClick = { selectedQuality = quality },
                        trailingContent = {
                            RadioButton(
                                selected = selected,
                                onClick = null,
                            )
                        },
                        shapes = ListItemDefaults.segmentedShapes(index, options.size),
                        colors = ListItemDefaults.segmentedColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                    )
                }
            }
        },
    )
}
