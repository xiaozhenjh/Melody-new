package ru.resodostudio.muzyakich.core.designsystem.icon.rounded

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import ru.resodostudio.muzyakich.core.designsystem.icon.MuzIcons

val MuzIcons.Rounded.Public: ImageVector
    get() {
        if (_Public != null) return _Public!!
        _Public = ImageVector.Builder(
            name = "Rounded.Public",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 960f,
            viewportHeight = 960f,
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(480f, 880f)
                quadTo(397f, 880f, 324f, 848.5f)
                quadTo(251f, 817f, 197f, 763f)
                quadTo(143f, 709f, 111.5f, 636f)
                quadTo(80f, 563f, 80f, 480f)
                quadTo(80f, 397f, 111.5f, 324f)
                quadTo(143f, 251f, 197f, 197f)
                quadTo(251f, 143f, 324f, 111.5f)
                quadTo(397f, 80f, 480f, 80f)
                quadTo(563f, 80f, 636f, 111.5f)
                quadTo(709f, 143f, 763f, 197f)
                quadTo(817f, 251f, 848.5f, 324f)
                quadTo(880f, 397f, 880f, 480f)
                quadTo(880f, 563f, 848.5f, 636f)
                quadTo(817f, 709f, 763f, 763f)
                quadTo(709f, 817f, 636f, 848.5f)
                quadTo(563f, 880f, 480f, 880f)
                close()
                moveTo(440f, 798f)
                lineTo(440f, 720f)
                quadTo(407f, 720f, 383.5f, 696.5f)
                quadTo(360f, 673f, 360f, 640f)
                lineTo(360f, 600f)
                lineTo(168f, 408f)
                quadTo(164f, 426f, 162f, 444f)
                quadTo(160f, 462f, 160f, 480f)
                quadTo(160f, 603f, 239.5f, 695f)
                quadTo(319f, 787f, 440f, 798f)
                close()
                moveTo(716f, 696f)
                quadTo(745f, 661f, 766f, 620.5f)
                quadTo(787f, 580f, 795f, 535f)
                quadTo(775f, 535f, 756f, 524f)
                quadTo(737f, 513f, 724f, 495f)
                lineTo(660f, 400f)
                lineTo(540f, 400f)
                quadTo(507f, 400f, 483.5f, 376.5f)
                quadTo(460f, 353f, 460f, 320f)
                lineTo(460f, 240f)
                lineTo(540f, 240f)
                quadTo(573f, 240f, 596.5f, 216.5f)
                quadTo(620f, 193f, 620f, 160f)
                lineTo(620f, 192f)
                quadTo(553f, 160f, 480f, 160f)
                quadTo(368f, 160f, 281f, 226f)
                quadTo(194f, 292f, 168f, 396f)
                lineTo(440f, 668f)
                lineTo(440f, 720f)
                quadTo(440f, 753f, 463.5f, 776.5f)
                quadTo(487f, 800f, 520f, 800f)
                lineTo(560f, 800f)
                lineTo(560f, 680f)
                quadTo(560f, 647f, 583.5f, 623.5f)
                quadTo(607f, 600f, 640f, 600f)
                lineTo(680f, 600f)
                lineTo(680f, 640f)
                quadTo(680f, 668f, 695.5f, 687.5f)
                quadTo(711f, 707f, 716f, 696f)
                close()
            }
        }.build()
        return _Public!!
    }

@Suppress("ObjectPropertyName")
private var _Public: ImageVector? = null
