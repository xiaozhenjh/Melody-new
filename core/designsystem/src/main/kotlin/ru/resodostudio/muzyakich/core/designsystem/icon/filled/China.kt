package ru.resodostudio.muzyakich.core.designsystem.icon.filled

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import ru.resodostudio.muzyakich.core.designsystem.icon.MuzIcons
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val MuzIcons.Filled.China: ImageVector
    get() {
        if (_China != null) {
            return _China!!
        }
        _China = ImageVector.Builder(
            name = "Filled.China",
            defaultWidth = 32.dp,
            defaultHeight = 32.dp,
            viewportWidth = 32f,
            viewportHeight = 32f,
        ).apply {
            path(fill = SolidColor(Color(0xFFDE2910))) {
                moveTo(5f, 4f)
                lineTo(27f, 4f)
                arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 31f, 8f)
                lineTo(31f, 24f)
                arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 27f, 28f)
                lineTo(5f, 28f)
                arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 1f, 24f)
                lineTo(1f, 8f)
                arcTo(4f, 4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 5f, 4f)
                close()
            }
            path(
                fill = SolidColor(Color.Black),
                fillAlpha = 0.15f,
                strokeAlpha = 0.15f,
            ) {
                moveTo(27f, 4f)
                lineTo(5f, 4f)
                curveToRelative(-2.209f, 0f, -4f, 1.791f, -4f, 4f)
                lineTo(1f, 24f)
                curveToRelative(0f, 2.209f, 1.791f, 4f, 4f, 4f)
                lineTo(27f, 28f)
                curveToRelative(2.209f, 0f, 4f, -1.791f, 4f, -4f)
                lineTo(31f, 8f)
                curveToRelative(0f, -2.209f, -1.791f, -4f, -4f, -4f)
                close()
                moveTo(30f, 24f)
                curveToRelative(0f, 1.654f, -1.346f, 3f, -3f, 3f)
                lineTo(5f, 27f)
                curveToRelative(-1.654f, 0f, -3f, -1.346f, -3f, -3f)
                lineTo(2f, 8f)
                curveToRelative(0f, -1.654f, 1.346f, -3f, 3f, -3f)
                lineTo(27f, 5f)
                curveToRelative(1.654f, 0f, 3f, 1.346f, 3f, 3f)
                lineTo(30f, 24f)
                close()
            }
            path(fill = SolidColor(Color(0xFFFFDE00))) {
                drawStar(cx = 7.5f, cy = 11.5f, outerR = 3.5f, innerR = 1.4f, rotationDeg = 0f)
                drawStar(cx = 13.0f, cy = 7.8f, outerR = 1.2f, innerR = 0.5f, rotationDeg = -45f)
                drawStar(cx = 15.0f, cy = 10.2f, outerR = 1.2f, innerR = 0.5f, rotationDeg = -25f)
                drawStar(cx = 15.0f, cy = 13.2f, outerR = 1.2f, innerR = 0.5f, rotationDeg = 5f)
                drawStar(cx = 13.0f, cy = 15.6f, outerR = 1.2f, innerR = 0.5f, rotationDeg = 30f)
            }
            path(
                fill = SolidColor(Color.White),
                fillAlpha = 0.2f,
                strokeAlpha = 0.2f,
            ) {
                moveTo(27f, 5f)
                horizontalLineTo(5f)
                curveToRelative(-1.657f, 0f, -3f, 1.343f, -3f, 3f)
                verticalLineToRelative(1f)
                curveToRelative(0f, -1.657f, 1.343f, -3f, 3f, -3f)
                horizontalLineTo(27f)
                curveToRelative(1.657f, 0f, 3f, 1.343f, 3f, 3f)
                verticalLineToRelative(-1f)
                curveToRelative(0f, -1.657f, -1.343f, -3f, -3f, -3f)
                close()
            }
        }.build()

        return _China!!
    }

private fun PathBuilder.drawStar(
    cx: Float,
    cy: Float,
    outerR: Float,
    innerR: Float,
    rotationDeg: Float = 0f,
) {
    val rotRad = Math.toRadians(rotationDeg.toDouble())
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) outerR else innerR
        val angle = rotRad - PI / 2 + i * PI / 5
        val x = (cx + r * cos(angle)).toFloat()
        val y = (cy + r * sin(angle)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

@Suppress("ObjectPropertyName")
private var _China: ImageVector? = null
