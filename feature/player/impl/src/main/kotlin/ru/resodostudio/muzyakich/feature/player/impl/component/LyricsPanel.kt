package ru.resodostudio.muzyakich.feature.player.impl.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import kotlinx.coroutines.delay
import ru.resodostudio.muzyakich.core.model.ParsedLyricLine
import ru.resodostudio.muzyakich.core.ui.EmptyState
import ru.resodostudio.muzyakich.core.ui.LoadingState
import ru.resodostudio.muzyakich.feature.player.impl.LyricUiState
import ru.resodostudio.muzyakich.core.locales.R as localesR

@Composable
internal fun LyricsPanel(
    lyricUiState: LyricUiState,
    player: Player?,
    playWhenReady: Boolean,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (lyricUiState) {
        LyricUiState.Loading -> {
            LoadingState(
                modifier = modifier.fillMaxSize(),
            )
        }

        LyricUiState.Empty -> {
            EmptyState(
                messageRes = localesR.string.core_locales_no_lyrics,
                modifier = modifier
                    .fillMaxSize()
                    .padding(32.dp)
                    .testTag("lyrics_empty_state"),
            )
        }

        is LyricUiState.Loaded -> {
            val lines = lyricUiState.source.lines
            var positionMs by remember(player) { mutableLongStateOf(player?.currentPosition ?: 0L) }
            val isAllUntimed = remember(lines) { lines.isNotEmpty() && lines.all { it.startMs < 0 } }

            LaunchedEffect(player, playWhenReady, lines) {
                while (true) {
                    positionMs = player?.currentPosition ?: 0L
                    delay(if (playWhenReady) 80L else 300L)
                }
            }

            val activeIndex = remember(lines, positionMs, isAllUntimed) {
                if (isAllUntimed) return@remember -1
                var found = -1
                for (i in lines.indices) {
                    val line = lines[i]
                    if (line.startMs < 0) continue
                    if (line.startMs <= positionMs) {
                        val end = line.endMs
                        if (end == null || positionMs <= end) {
                            found = i
                        } else if (i + 1 < lines.size && lines[i + 1].startMs > positionMs) {
                            found = i
                        }
                    } else {
                        break
                    }
                }
                found
            }

            val listState = rememberLazyListState()
            LaunchedEffect(activeIndex) {
                if (activeIndex >= 0) {
                    val target = (activeIndex - 2).coerceAtLeast(0)
                    listState.animateScrollToItem(target)
                }
            }

            val primaryVoice = remember(lines) { lines.firstOrNull { !it.voice.isNullOrBlank() }?.voice }

            LazyColumn(
                state = listState,
                modifier = modifier
                    .fillMaxSize()
                    .testTag("lyrics_list"),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 48.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                itemsIndexed(
                    items = lines,
                    key = { index, line -> "${index}_${line.startMs}" },
                ) { index, line ->
                    val isActive = index == activeIndex
                    val isSecondaryVoice = !line.voice.isNullOrBlank() &&
                        primaryVoice != null &&
                        line.voice != primaryVoice
                    LyricLineItem(
                        line = line,
                        positionMs = positionMs,
                        isActive = isActive,
                        isUntimed = isAllUntimed,
                        isSecondaryVoice = isSecondaryVoice,
                        onClick = {
                            if (line.startMs >= 0) {
                                onSeekTo(line.startMs)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun LyricLineItem(
    line: ParsedLyricLine,
    positionMs: Long,
    isActive: Boolean,
    isUntimed: Boolean,
    isSecondaryVoice: Boolean,
    onClick: () -> Unit,
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val defaultColor = when {
        isActive -> MaterialTheme.colorScheme.onSurface
        isUntimed -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (line.isBackground) 0.5f else 0.72f)
    }
    val subColor = if (isActive) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    }
    val alignment = when {
        line.isBackground -> TextAlign.Center
        isSecondaryVoice -> TextAlign.End
        else -> TextAlign.Start
    }
    val horizontalAlign = when {
        line.isBackground -> Alignment.CenterHorizontally
        isSecondaryVoice -> Alignment.End
        else -> Alignment.Start
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = horizontalAlign,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            val segments = line.original.segments
            if (isActive && !segments.isNullOrEmpty()) {
                val annotated = buildAnnotatedString {
                    segments.forEach { seg ->
                        val segEndMs = seg.endMs
                        val segActive = positionMs >= seg.startMs &&
                            (segEndMs == null || positionMs <= segEndMs || positionMs > line.startMs)
                        val highlighted = positionMs >= seg.startMs
                        withStyle(
                            SpanStyle(
                                color = if (highlighted) activeColor else defaultColor,
                                fontWeight = if (segActive) FontWeight.Bold else FontWeight.SemiBold,
                            ),
                        ) {
                            append(seg.text)
                        }
                    }
                }
                Text(
                    text = annotated,
                    style = if (line.isBackground) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.titleLarge,
                    textAlign = alignment,
                )
            } else {
                Text(
                    text = line.original.plainText,
                    style = if (line.isBackground) {
                        MaterialTheme.typography.bodyLarge
                    } else if (isActive) {
                        MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    } else {
                        MaterialTheme.typography.titleMedium
                    },
                    color = if (isActive) activeColor else defaultColor,
                    textAlign = alignment,
                )
            }

            line.romanization?.plainText?.takeIf { it.isNotBlank() }?.let { roman ->
                Text(
                    text = roman,
                    style = MaterialTheme.typography.bodySmall,
                    color = subColor,
                    textAlign = alignment,
                )
            }
            line.translation?.plainText?.takeIf { it.isNotBlank() }?.let { trans ->
                Text(
                    text = trans,
                    style = MaterialTheme.typography.bodyMedium,
                    color = subColor,
                    textAlign = alignment,
                )
            }
        }
    }
}
