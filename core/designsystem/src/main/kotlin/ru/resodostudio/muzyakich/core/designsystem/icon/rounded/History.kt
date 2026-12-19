package ru.resodostudio.muzyakich.core.designsystem.icon.rounded

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import ru.resodostudio.muzyakich.core.designsystem.icon.MuzIcons

val MuzIcons.Rounded.History: ImageVector
    get() {
        if (_History != null) return _History!!
        _History = ImageVector.Builder(
            name = "Rounded.History",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 960f,
            viewportHeight = 960f,
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(480f, 840f)
                quadTo(342f, 840f, 241f, 747.5f)
                quadTo(140f, 655f, 123f, 519f)
                quadTo(121f, 502f, 132f, 491f)
                quadTo(143f, 480f, 160f, 480f)
                quadTo(175f, 480f, 186f, 490f)
                quadTo(197f, 500f, 200f, 515f)
                quadTo(214f, 622f, 294f, 691f)
                quadTo(374f, 760f, 480f, 760f)
                quadTo(597f, 760f, 678.5f, 678.5f)
                quadTo(760f, 597f, 760f, 480f)
                quadTo(760f, 363f, 678.5f, 281.5f)
                quadTo(597f, 200f, 480f, 200f)
                quadTo(411f, 200f, 351.5f, 231.5f)
                quadTo(292f, 263f, 254f, 316f)
                lineTo(320f, 316f)
                quadTo(337f, 316f, 348.5f, 327.5f)
                quadTo(360f, 339f, 360f, 356f)
                quadTo(360f, 373f, 348.5f, 384.5f)
                quadTo(337f, 396f, 320f, 396f)
                lineTo(160f, 396f)
                quadTo(143f, 396f, 131.5f, 384.5f)
                quadTo(120f, 373f, 120f, 356f)
                lineTo(120f, 196f)
                quadTo(120f, 179f, 131.5f, 167.5f)
                quadTo(143f, 156f, 160f, 156f)
                quadTo(177f, 156f, 188.5f, 167.5f)
                quadTo(200f, 179f, 200f, 196f)
                lineTo(200f, 254f)
                quadTo(249f, 193f, 321.5f, 156.5f)
                quadTo(394f, 120f, 480f, 120f)
                quadTo(555f, 120f, 620.5f, 148.5f)
                quadTo(686f, 177f, 734.5f, 225.5f)
                quadTo(783f, 274f, 811.5f, 339.5f)
                quadTo(840f, 405f, 840f, 480f)
                quadTo(840f, 555f, 811.5f, 620.5f)
                quadTo(783f, 686f, 734.5f, 734.5f)
                quadTo(686f, 783f, 620.5f, 811.5f)
                quadTo(555f, 840f, 480f, 840f)
                close()
                moveTo(578f, 606f)
                lineTo(452f, 480f)
                lineTo(452f, 312f)
                quadTo(452f, 295f, 463.5f, 283.5f)
                quadTo(475f, 272f, 492f, 272f)
                quadTo(509f, 272f, 520.5f, 283.5f)
                quadTo(532f, 295f, 532f, 312f)
                lineTo(532f, 447f)
                lineTo(635f, 550f)
                quadTo(646f, 561f, 646f, 577.5f)
                quadTo(646f, 594f, 635f, 605f)
                quadTo(623f, 617f, 606.5f, 617f)
                quadTo(590f, 617f, 578f, 606f)
                close()
            }
        }.build()
        return _History!!
    }

@Suppress("ObjectPropertyName")
private var _History: ImageVector? = null
