package ru.resodostudio.muzyakich.core.designsystem.icon.rounded

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import ru.resodostudio.muzyakich.core.designsystem.icon.MuzIcons

val MuzIcons.Rounded.Lyrics: ImageVector
    get() {
        if (_Lyrics != null) return _Lyrics!!
        _Lyrics = ImageVector.Builder(
            name = "Rounded.Lyrics",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 960f,
            viewportHeight = 960f,
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(560f, 800f)
                quadTo(510f, 800f, 475f, 765f)
                quadTo(440f, 730f, 440f, 680f)
                quadTo(440f, 630f, 475f, 595f)
                quadTo(510f, 560f, 560f, 560f)
                quadTo(582f, 560f, 601.5f, 567f)
                quadTo(621f, 574f, 638f, 588f)
                lineTo(638f, 360f)
                lineTo(800f, 360f)
                lineTo(800f, 440f)
                lineTo(718f, 440f)
                lineTo(718f, 680f)
                quadTo(718f, 730f, 683f, 765f)
                quadTo(648f, 800f, 598f, 800f)
                lineTo(560f, 800f)
                close()
                moveTo(160f, 840f)
                quadTo(127f, 840f, 103.5f, 816.5f)
                quadTo(80f, 793f, 80f, 760f)
                lineTo(80f, 200f)
                quadTo(80f, 167f, 103.5f, 143.5f)
                quadTo(127f, 120f, 160f, 120f)
                lineTo(560f, 120f)
                quadTo(593f, 120f, 616.5f, 143.5f)
                quadTo(640f, 167f, 640f, 200f)
                lineTo(640f, 320f)
                lineTo(560f, 320f)
                lineTo(560f, 200f)
                lineTo(160f, 200f)
                lineTo(160f, 760f)
                lineTo(380f, 760f)
                lineTo(380f, 840f)
                lineTo(160f, 840f)
                close()
                moveTo(240f, 480f)
                lineTo(440f, 480f)
                lineTo(440f, 400f)
                lineTo(240f, 400f)
                lineTo(240f, 480f)
                close()
                moveTo(240f, 320f)
                lineTo(480f, 320f)
                lineTo(480f, 240f)
                lineTo(240f, 240f)
                lineTo(240f, 320f)
                close()
                moveTo(240f, 640f)
                lineTo(360f, 640f)
                lineTo(360f, 560f)
                lineTo(240f, 560f)
                lineTo(240f, 640f)
                close()
            }
        }.build()
        return _Lyrics!!
    }

@Suppress("ObjectPropertyName")
private var _Lyrics: ImageVector? = null
