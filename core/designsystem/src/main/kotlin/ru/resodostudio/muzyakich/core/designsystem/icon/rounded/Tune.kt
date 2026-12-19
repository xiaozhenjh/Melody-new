package ru.resodostudio.muzyakich.core.designsystem.icon.rounded

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import ru.resodostudio.muzyakich.core.designsystem.icon.MuzIcons

val MuzIcons.Rounded.Tune: ImageVector
    get() {
        if (_Tune != null) return _Tune!!
        _Tune = ImageVector.Builder(
            name = "Rounded.Tune",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 960f,
            viewportHeight = 960f,
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(440f, 840f)
                lineTo(440f, 600f)
                lineTo(520f, 600f)
                lineTo(520f, 680f)
                lineTo(840f, 680f)
                lineTo(840f, 760f)
                lineTo(520f, 760f)
                lineTo(520f, 840f)
                lineTo(440f, 840f)
                close()
                moveTo(120f, 760f)
                lineTo(120f, 680f)
                lineTo(360f, 680f)
                lineTo(360f, 760f)
                lineTo(120f, 760f)
                close()
                moveTo(280f, 600f)
                lineTo(280f, 520f)
                lineTo(120f, 520f)
                lineTo(120f, 440f)
                lineTo(280f, 440f)
                lineTo(280f, 360f)
                lineTo(360f, 360f)
                lineTo(360f, 600f)
                lineTo(280f, 600f)
                close()
                moveTo(440f, 520f)
                lineTo(440f, 440f)
                lineTo(840f, 440f)
                lineTo(840f, 520f)
                lineTo(440f, 520f)
                close()
                moveTo(600f, 360f)
                lineTo(600f, 120f)
                lineTo(680f, 120f)
                lineTo(680f, 200f)
                lineTo(840f, 200f)
                lineTo(840f, 280f)
                lineTo(680f, 280f)
                lineTo(680f, 360f)
                lineTo(600f, 360f)
                close()
                moveTo(120f, 280f)
                lineTo(120f, 200f)
                lineTo(520f, 200f)
                lineTo(520f, 280f)
                lineTo(120f, 280f)
                close()
            }
        }.build()
        return _Tune!!
    }

@Suppress("ObjectPropertyName")
private var _Tune: ImageVector? = null
