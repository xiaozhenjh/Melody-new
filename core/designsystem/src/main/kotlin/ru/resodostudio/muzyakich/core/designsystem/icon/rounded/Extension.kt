package ru.resodostudio.muzyakich.core.designsystem.icon.rounded

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import ru.resodostudio.muzyakich.core.designsystem.icon.MuzIcons

val MuzIcons.Rounded.Extension: ImageVector
    get() {
        if (_Extension != null) return _Extension!!
        _Extension = ImageVector.Builder(
            name = "Rounded.Extension",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 960f,
            viewportHeight = 960f,
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(350f, 840f)
                lineTo(200f, 840f)
                quadTo(167f, 840f, 143.5f, 816.5f)
                quadTo(120f, 793f, 120f, 760f)
                lineTo(120f, 610f)
                quadTo(158f, 610f, 189f, 584.5f)
                quadTo(220f, 559f, 220f, 520f)
                quadTo(220f, 481f, 189f, 455.5f)
                quadTo(158f, 430f, 120f, 430f)
                lineTo(120f, 280f)
                quadTo(120f, 247f, 143.5f, 223.5f)
                quadTo(167f, 200f, 200f, 200f)
                lineTo(360f, 200f)
                quadTo(360f, 150f, 395f, 115f)
                quadTo(430f, 80f, 480f, 80f)
                quadTo(530f, 80f, 565f, 115f)
                quadTo(600f, 150f, 600f, 200f)
                lineTo(760f, 200f)
                quadTo(793f, 200f, 816.5f, 223.5f)
                quadTo(840f, 247f, 840f, 280f)
                lineTo(840f, 440f)
                quadTo(890f, 440f, 925f, 475f)
                quadTo(960f, 510f, 960f, 560f)
                quadTo(960f, 610f, 925f, 645f)
                quadTo(890f, 680f, 840f, 680f)
                lineTo(840f, 840f)
                quadTo(840f, 840f, 760f, 840f)
                lineTo(610f, 840f)
                quadTo(610f, 802f, 584.5f, 771f)
                quadTo(559f, 740f, 520f, 740f)
                quadTo(481f, 740f, 455.5f, 771f)
                quadTo(430f, 802f, 430f, 840f)
                lineTo(350f, 840f)
                close()
                moveTo(200f, 760f)
                lineTo(366f, 760f)
                quadTo(385f, 712f, 427.5f, 686f)
                quadTo(470f, 660f, 520f, 660f)
                quadTo(570f, 660f, 612.5f, 686f)
                quadTo(655f, 712f, 674f, 760f)
                lineTo(760f, 760f)
                lineTo(760f, 600f)
                lineTo(840f, 600f)
                quadTo(857f, 600f, 868.5f, 588.5f)
                quadTo(880f, 577f, 880f, 560f)
                quadTo(880f, 543f, 868.5f, 531.5f)
                quadTo(857f, 520f, 840f, 520f)
                lineTo(760f, 520f)
                lineTo(760f, 280f)
                lineTo(520f, 280f)
                lineTo(520f, 200f)
                quadTo(520f, 183f, 508.5f, 171.5f)
                quadTo(497f, 160f, 480f, 160f)
                quadTo(463f, 160f, 451.5f, 171.5f)
                quadTo(440f, 183f, 440f, 200f)
                lineTo(440f, 280f)
                lineTo(200f, 280f)
                lineTo(200f, 366f)
                quadTo(248f, 385f, 274f, 427.5f)
                quadTo(300f, 470f, 300f, 520f)
                quadTo(300f, 570f, 274f, 612.5f)
                quadTo(248f, 655f, 200f, 674f)
                lineTo(200f, 760f)
                close()
            }
        }.build()
        return _Extension!!
    }

@Suppress("ObjectPropertyName")
private var _Extension: ImageVector? = null
