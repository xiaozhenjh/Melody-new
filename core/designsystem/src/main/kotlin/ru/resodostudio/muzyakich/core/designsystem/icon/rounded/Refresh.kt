package ru.resodostudio.muzyakich.core.designsystem.icon.rounded

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import ru.resodostudio.muzyakich.core.designsystem.icon.MuzIcons

val MuzIcons.Rounded.Refresh: ImageVector
    get() {
        if (_Refresh != null) return _Refresh!!
        _Refresh = ImageVector.Builder(
            name = "Rounded.Refresh",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 960f,
            viewportHeight = 960f,
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(480f, 800f)
                quadTo(346f, 800f, 253f, 707f)
                quadTo(160f, 614f, 160f, 480f)
                quadTo(160f, 346f, 253f, 253f)
                quadTo(346f, 160f, 480f, 160f)
                quadTo(549f, 160f, 611f, 188.5f)
                quadTo(673f, 217f, 718f, 268f)
                lineTo(718f, 160f)
                lineTo(798f, 160f)
                lineTo(798f, 420f)
                lineTo(538f, 420f)
                lineTo(538f, 340f)
                lineTo(668f, 340f)
                quadTo(632f, 294f, 583.5f, 267f)
                quadTo(535f, 240f, 480f, 240f)
                quadTo(380f, 240f, 310f, 310f)
                quadTo(240f, 380f, 240f, 480f)
                quadTo(240f, 580f, 310f, 650f)
                quadTo(380f, 720f, 480f, 720f)
                quadTo(559f, 720f, 621.5f, 675f)
                quadTo(684f, 630f, 708f, 560f)
                lineTo(792f, 560f)
                quadTo(766f, 666f, 681f, 733f)
                quadTo(596f, 800f, 480f, 800f)
                close()
            }
        }.build()
        return _Refresh!!
    }

@Suppress("ObjectPropertyName")
private var _Refresh: ImageVector? = null
