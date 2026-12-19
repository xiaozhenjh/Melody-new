package ru.resodostudio.muzyakich.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import ru.resodostudio.muzyakich.core.designsystem.icon.MuzIcons
import ru.resodostudio.muzyakich.core.designsystem.icon.rounded.MusicNote

@Composable
fun SongArtworkMini(
    artworkUri: String?,
    modifier: Modifier = Modifier,
) {
    val validArtworkUri = artworkUri?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
    val normalizedUri = if (validArtworkUri?.startsWith("//") == true) "https:$validArtworkUri" else validArtworkUri
    val context = LocalContext.current
    SubcomposeAsyncImage(
        modifier = modifier,
        model = ImageRequest.Builder(context)
            .data(normalizedUri)
            .size(256)
            .apply {
                if (normalizedUri != null) {
                    placeholderMemoryCacheKey(normalizedUri)
                    memoryCacheKey(normalizedUri)
                }
            }
            .build(),
        contentScale = ContentScale.Crop,
        contentDescription = null,
        error = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Icon(
                    imageVector = MuzIcons.Rounded.MusicNote,
                    contentDescription = null,
                    modifier = Modifier.fillMaxWidth(0.7f),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}