package ru.resodostudio.muzyakich.core.designsystem.icon.rounded

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import ru.resodostudio.muzyakich.core.designsystem.icon.MuzIcons

val MuzIcons.Rounded.Comment: ImageVector
    get() {
        if (_Comment != null) return _Comment!!
        _Comment = ImageVector.Builder(
            name = "Rounded.Comment",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 960f,
            viewportHeight = 960f,
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(240f, 560f)
                lineTo(720f, 560f)
                lineTo(720f, 480f)
                lineTo(240f, 480f)
                lineTo(240f, 560f)
                close()
                moveTo(240f, 440f)
                lineTo(720f, 440f)
                lineTo(720f, 360f)
                lineTo(240f, 360f)
                lineTo(240f, 440f)
                close()
                moveTo(240f, 320f)
                lineTo(720f, 320f)
                lineTo(720f, 240f)
                lineTo(240f, 240f)
                lineTo(240f, 320f)
                close()
                moveTo(80f, 880f)
                lineTo(80f, 160f)
                quadTo(80f, 127f, 103.5f, 103.5f)
                quadTo(127f, 80f, 160f, 80f)
                lineTo(800f, 80f)
                quadTo(833f, 80f, 856.5f, 103.5f)
                quadTo(880f, 127f, 880f, 160f)
                lineTo(880f, 640f)
                quadTo(880f, 673f, 856.5f, 696.5f)
                quadTo(833f, 720f, 800f, 720f)
                lineTo(240f, 720f)
                lineTo(80f, 880f)
                close()
                moveTo(160f, 640f)
                lineTo(800f, 640f)
                lineTo(800f, 160f)
                lineTo(160f, 160f)
                lineTo(160f, 640f)
                close()
            }
        }.build()
        return _Comment!!
    }

@Suppress("ObjectPropertyName")
private var _Comment: ImageVector? = null
