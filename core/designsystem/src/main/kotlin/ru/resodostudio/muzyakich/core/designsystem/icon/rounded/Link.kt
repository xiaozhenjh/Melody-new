package ru.resodostudio.muzyakich.core.designsystem.icon.rounded

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import ru.resodostudio.muzyakich.core.designsystem.icon.MuzIcons

val MuzIcons.Rounded.Link: ImageVector
    get() {
        if (_Link != null) return _Link!!
        _Link = ImageVector.Builder(
            name = "Rounded.Link",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 960f,
            viewportHeight = 960f,
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(440f, 680f)
                lineTo(280f, 680f)
                quadTo(197f, 680f, 138.5f, 621.5f)
                quadTo(80f, 563f, 80f, 480f)
                quadTo(80f, 397f, 138.5f, 338.5f)
                quadTo(197f, 280f, 280f, 280f)
                lineTo(440f, 280f)
                lineTo(440f, 360f)
                lineTo(280f, 360f)
                quadTo(230f, 360f, 195f, 395f)
                quadTo(160f, 430f, 160f, 480f)
                quadTo(160f, 530f, 195f, 565f)
                quadTo(230f, 600f, 280f, 600f)
                lineTo(440f, 600f)
                lineTo(440f, 680f)
                close()
                moveTo(320f, 520f)
                lineTo(320f, 440f)
                lineTo(640f, 440f)
                lineTo(640f, 520f)
                lineTo(320f, 520f)
                close()
                moveTo(520f, 680f)
                lineTo(520f, 600f)
                lineTo(680f, 600f)
                quadTo(730f, 600f, 765f, 565f)
                quadTo(800f, 530f, 800f, 480f)
                quadTo(800f, 430f, 765f, 395f)
                quadTo(730f, 360f, 680f, 360f)
                lineTo(520f, 360f)
                lineTo(520f, 280f)
                lineTo(680f, 280f)
                quadTo(763f, 280f, 821.5f, 338.5f)
                quadTo(880f, 397f, 880f, 480f)
                quadTo(880f, 563f, 821.5f, 621.5f)
                quadTo(763f, 680f, 680f, 680f)
                lineTo(520f, 680f)
                close()
            }
        }.build()
        return _Link!!
    }

@Suppress("ObjectPropertyName")
private var _Link: ImageVector? = null
