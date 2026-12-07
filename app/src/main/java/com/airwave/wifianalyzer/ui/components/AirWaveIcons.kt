package com.airwave.wifianalyzer.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object AirWaveIcons {

    val Wifi: ImageVector by lazy {
        vectorIcon("Wifi") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(2f, 8.82f)
                curveToRelative(5.5f, -5.09f, 14.5f, -5.09f, 20f, 0f)
                moveTo(5.5f, 12.5f)
                curveToRelative(3.6f, -3.3f, 9.4f, -3.3f, 13f, 0f)
                moveTo(9f, 16.2f)
                curveToRelative(1.65f, -1.5f, 4.35f, -1.5f, 6f, 0f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 19.5f)
                moveToRelative(-1.4f, 0f)
                arcToRelative(1.4f, 1.4f, 0f, true, true, 2.8f, 0f)
                arcToRelative(1.4f, 1.4f, 0f, true, true, -2.8f, 0f)
            }
        }
    }

    val ChannelBars: ImageVector by lazy {
        vectorIcon("ChannelBars") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 20f)
                verticalLineTo(14f)
                moveTo(10f, 20f)
                verticalLineTo(6f)
                moveTo(16f, 20f)
                verticalLineTo(10f)
                moveTo(21f, 20f)
                horizontalLineTo(3f)
            }
        }
    }

    val BookGlossary: ImageVector by lazy {
        vectorIcon("BookGlossary") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 19.5f)
                arcToRelative(2.5f, 2.5f, 0f, false, true, 2.5f, -2.5f)
                horizontalLineTo(20f)
                verticalLineTo(4f)
                horizontalLineTo(6.5f)
                arcTo(2.5f, 2.5f, 0f, false, false, 4f, 6.5f)
                close()
                moveTo(4f, 19.5f)
                verticalLineTo(20f)
                horizontalLineTo(20f)
            }
        }
    }

    val HelpCircle: ImageVector by lazy {
        vectorIcon("HelpCircle") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 22f)
                arcToRelative(10f, 10f, 0f, true, true, 0f, -20f)
                arcToRelative(10f, 10f, 0f, true, true, 0f, 20f)
                close()
                moveTo(9.4f, 9f)
                arcToRelative(2.6f, 2.6f, 0f, false, true, 5.1f, 0.8f)
                curveToRelative(0f, 1.7f, -2.5f, 2.2f, -2.5f, 3.7f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 17.2f)
                moveToRelative(-1f, 0f)
                arcToRelative(1f, 1f, 0f, true, true, 2f, 0f)
                arcToRelative(1f, 1f, 0f, true, true, -2f, 0f)
            }
        }
    }

    val Refresh: ImageVector by lazy {
        vectorIcon("Refresh") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(21f, 12f)
                arcToRelative(9f, 9f, 0f, true, true, -2.64f, -6.36f)
                moveTo(21f, 4f)
                verticalLineTo(10f)
                horizontalLineTo(15f)
            }
        }
    }

    val Warning: ImageVector by lazy {
        vectorIcon("Warning") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3f)
                lineTo(2.5f, 19.5f)
                horizontalLineTo(21.5f)
                close()
                moveTo(12f, 10f)
                verticalLineTo(14f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 17f)
                moveToRelative(-1f, 0f)
                arcToRelative(1f, 1f, 0f, true, true, 2f, 0f)
                arcToRelative(1f, 1f, 0f, true, true, -2f, 0f)
            }
        }
    }

    val LocationPin: ImageVector by lazy {
        vectorIcon("LocationPin") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 21f)
                reflectiveCurveToRelative(6f, -5.4f, 6f, -10.5f)
                arcToRelative(6f, 6f, 0f, true, false, -12f, 0f)
                curveTo(6f, 15.6f, 12f, 21f, 12f, 21f)
                close()
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f
            ) {
                moveTo(12f, 10.5f)
                moveToRelative(-2f, 0f)
                arcToRelative(2f, 2f, 0f, true, true, 4f, 0f)
                arcToRelative(2f, 2f, 0f, true, true, -4f, 0f)
            }
        }
    }

    val ChevronDown: ImageVector by lazy {
        vectorIcon("ChevronDown") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(6f, 9f)
                lineTo(12f, 15f)
                lineTo(18f, 9f)
            }
        }
    }

    val Route: ImageVector by lazy {
        vectorIcon("Route") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 19f)
                moveToRelative(-2f, 0f)
                arcToRelative(2f, 2f, 0f, true, true, 4f, 0f)
                arcToRelative(2f, 2f, 0f, true, true, -4f, 0f)
                moveTo(18f, 5f)
                moveToRelative(-2f, 0f)
                arcToRelative(2f, 2f, 0f, true, true, 4f, 0f)
                arcToRelative(2f, 2f, 0f, true, true, -4f, 0f)
                moveTo(8f, 19f)
                horizontalLineTo(15f)
                arcToRelative(3f, 3f, 0f, false, false, 0f, -6f)
                horizontalLineTo(9f)
                arcToRelative(3f, 3f, 0f, false, true, 0f, -6f)
                horizontalLineTo(16f)
            }
        }
    }

    val Trash: ImageVector by lazy {
        vectorIcon("Trash") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 7f)
                horizontalLineTo(20f)
                moveTo(9f, 7f)
                verticalLineTo(4f)
                horizontalLineTo(15f)
                verticalLineTo(7f)
                moveTo(6f, 7f)
                lineTo(7f, 20f)
                horizontalLineTo(17f)
                lineTo(18f, 7f)
                moveTo(10f, 11f)
                verticalLineTo(16f)
                moveTo(14f, 11f)
                verticalLineTo(16f)
            }
        }
    }

    val Globe: ImageVector by lazy {
        vectorIcon("Globe") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 22f)
                arcToRelative(10f, 10f, 0f, true, true, 0f, -20f)
                arcToRelative(10f, 10f, 0f, true, true, 0f, 20f)
                close()
                moveTo(2f, 12f)
                horizontalLineTo(22f)
                moveTo(12f, 2f)
                curveToRelative(3f, 3f, 4.5f, 6.3f, 4.5f, 10f)
                curveToRelative(0f, 3.7f, -1.5f, 7f, -4.5f, 10f)
                curveToRelative(-3f, -3f, -4.5f, -6.3f, -4.5f, -10f)
                curveToRelative(0f, -3.7f, 1.5f, -7f, 4.5f, -10f)
                close()
            }
        }
    }

    val Share: ImageVector by lazy {
        vectorIcon("Share") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 16f)
                verticalLineTo(3f)
                moveTo(8f, 7f)
                lineTo(12f, 3f)
                lineTo(16f, 7f)
                moveTo(5f, 13f)
                verticalLineTo(20f)
                horizontalLineTo(19f)
                verticalLineTo(13f)
            }
        }
    }

    val ChevronUp: ImageVector by lazy {
        vectorIcon("ChevronUp") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(18f, 15f)
                lineTo(12f, 9f)
                lineTo(6f, 15f)
            }
        }
    }

    val Settings: ImageVector by lazy {
        vectorIcon("Settings") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 15f)
                moveToRelative(-3f, 0f)
                arcToRelative(3f, 3f, 0f, true, true, 6f, 0f)
                arcToRelative(3f, 3f, 0f, true, true, -6f, 0f)
                moveTo(19.4f, 15f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, 0.33f, 1.82f)
                lineToRelative(0.06f, 0.06f)
                arcToRelative(2f, 2f, 0f, true, true, -2.83f, 2.83f)
                lineToRelative(-0.06f, -0.06f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, -1.82f, -0.33f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, -1f, 1.51f)
                verticalLineTo(21f)
                arcToRelative(2f, 2f, 0f, true, true, -4f, 0f)
                verticalLineToRelative(-0.09f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, -1.08f, -1.51f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, -1.82f, 0.33f)
                lineToRelative(-0.06f, 0.06f)
                arcToRelative(2f, 2f, 0f, true, true, -2.83f, -2.83f)
                lineToRelative(0.06f, -0.06f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, 0.33f, -1.82f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, -1.51f, -1f)
                horizontalLineTo(3f)
                arcToRelative(2f, 2f, 0f, true, true, 0f, -4f)
                horizontalLineToRelative(0.09f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, 1.51f, -1.08f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, -0.33f, -1.82f)
                lineToRelative(-0.06f, -0.06f)
                arcToRelative(2f, 2f, 0f, true, true, 2.83f, -2.83f)
                lineToRelative(0.06f, 0.06f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, 1.82f, 0.33f)
                horizontalLineTo(9f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, 1f, -1.51f)
                verticalLineTo(3f)
                arcToRelative(2f, 2f, 0f, true, true, 4f, 0f)
                verticalLineToRelative(0.09f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, 1f, 1.51f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, 1.82f, -0.33f)
                lineToRelative(0.06f, -0.06f)
                arcToRelative(2f, 2f, 0f, true, true, 2.83f, 2.83f)
                lineToRelative(-0.06f, 0.06f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, -0.33f, 1.82f)
                verticalLineTo(9f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, 1.51f, 1f)
                horizontalLineTo(21f)
                arcToRelative(2f, 2f, 0f, true, true, 0f, 4f)
                horizontalLineToRelative(-0.09f)
                arcToRelative(1.65f, 1.65f, 0f, false, false, -1.51f, 1f)
                close()
            }
        }
    }

    val Copy: ImageVector by lazy {
        vectorIcon("Copy") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9f, 9f)
                horizontalLineTo(20f)
                verticalLineTo(20f)
                horizontalLineTo(9f)
                close()
                moveTo(5f, 15f)
                horizontalLineTo(4f)
                arcToRelative(1f, 1f, 0f, false, true, -1f, -1f)
                verticalLineTo(4f)
                arcToRelative(1f, 1f, 0f, false, true, 1f, -1f)
                horizontalLineTo(14f)
                arcToRelative(1f, 1f, 0f, false, true, 1f, 1f)
                verticalLineTo(5f)
            }
        }
    }

    val Search: ImageVector by lazy {
        vectorIcon("Search") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(11f, 11f)
                moveToRelative(-7f, 0f)
                arcToRelative(7f, 7f, 0f, true, true, 14f, 0f)
                arcToRelative(7f, 7f, 0f, true, true, -14f, 0f)
                moveTo(20f, 20f)
                lineTo(16.2f, 16.2f)
            }
        }
    }

    val Radar: ImageVector by lazy {
        vectorIcon("Radar") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 12f)
                moveToRelative(-9f, 0f)
                arcToRelative(9f, 9f, 0f, true, true, 18f, 0f)
                arcToRelative(9f, 9f, 0f, true, true, -18f, 0f)
                moveTo(12f, 12f)
                moveToRelative(-5f, 0f)
                arcToRelative(5f, 5f, 0f, true, true, 10f, 0f)
                arcToRelative(5f, 5f, 0f, true, true, -10f, 0f)
                moveTo(12f, 12f)
                lineTo(18f, 6f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 12f)
                moveToRelative(-1.5f, 0f)
                arcToRelative(1.5f, 1.5f, 0f, true, true, 3f, 0f)
                arcToRelative(1.5f, 1.5f, 0f, true, true, -3f, 0f)
            }
        }
    }

    val Close: ImageVector by lazy {
        vectorIcon("Close") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(18f, 6f)
                lineTo(6f, 18f)
                moveTo(6f, 6f)
                lineTo(18f, 18f)
            }
        }
    }

    val Check: ImageVector by lazy {
        vectorIcon("Check") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(20f, 6f)
                lineTo(9f, 17f)
                lineTo(4f, 12f)
            }
        }
    }

    private fun vectorIcon(
        name: String,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()
}
