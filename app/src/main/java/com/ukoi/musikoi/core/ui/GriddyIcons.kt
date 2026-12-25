package com.ukoi.musikoi.core.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Crisp, geometric grid-aligned minimalist vector icons inspired by griddyicon.com.
 */
object GriddyIcons {

    private val strokeBrush = SolidColor(Color.White)

    val Play: ImageVector by lazy {
        ImageVector.Builder(
            name = "GriddyPlay",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = strokeBrush,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(7f, 4.5f)
                lineTo(19.5f, 12f)
                lineTo(7f, 19.5f)
                close()
            }
        }.build()
    }

    val Pause: ImageVector by lazy {
        ImageVector.Builder(
            name = "GriddyPause",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = strokeBrush) {
                moveTo(6.5f, 5f)
                horizontalLineTo(10f)
                verticalLineTo(19f)
                horizontalLineTo(6.5f)
                close()
                moveTo(14f, 5f)
                horizontalLineTo(17.5f)
                verticalLineTo(19f)
                horizontalLineTo(14f)
                close()
            }
        }.build()
    }

    val SkipPrevious: ImageVector by lazy {
        ImageVector.Builder(
            name = "GriddySkipPrevious",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = strokeBrush) {
                moveTo(5.5f, 5.5f)
                horizontalLineTo(8f)
                verticalLineTo(18.5f)
                horizontalLineTo(5.5f)
                close()
                moveTo(18.5f, 5.5f)
                lineTo(9.5f, 12f)
                lineTo(18.5f, 18.5f)
                close()
            }
        }.build()
    }

    val SkipNext: ImageVector by lazy {
        ImageVector.Builder(
            name = "GriddySkipNext",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = strokeBrush) {
                moveTo(16f, 5.5f)
                horizontalLineTo(18.5f)
                verticalLineTo(18.5f)
                horizontalLineTo(16f)
                close()
                moveTo(5.5f, 5.5f)
                lineTo(14.5f, 12f)
                lineTo(5.5f, 18.5f)
                close()
            }
        }.build()
    }

    val Shuffle: ImageVector by lazy {
        ImageVector.Builder(
            name = "GriddyShuffle",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(3.5f, 7f)
                horizontalLineTo(7.5f)
                lineTo(15.5f, 17f)
                horizontalLineTo(19.5f)
                moveTo(3.5f, 17f)
                horizontalLineTo(7.5f)
                lineTo(10.2f, 13.6f)
                moveTo(12.8f, 10.4f)
                lineTo(15.5f, 7f)
                horizontalLineTo(19.5f)
                moveTo(17.5f, 4.8f)
                lineTo(20f, 7f)
                lineTo(17.5f, 9.2f)
                moveTo(17.5f, 14.8f)
                lineTo(20f, 17f)
                lineTo(17.5f, 19.2f)
            }
        }.build()
    }

    val Repeat: ImageVector by lazy {
        ImageVector.Builder(
            name = "GriddyRepeat",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(4f, 11f)
                verticalLineTo(7f)
                horizontalLineTo(19f)
                moveTo(16.8f, 4.6f)
                lineTo(19.5f, 7f)
                lineTo(16.8f, 9.4f)
                moveTo(20f, 13f)
                verticalLineTo(17f)
                horizontalLineTo(5f)
                moveTo(7.2f, 14.6f)
                lineTo(4.5f, 17f)
                lineTo(7.2f, 19.4f)
            }
        }.build()
    }

    val RepeatOne: ImageVector by lazy {
        ImageVector.Builder(
            name = "GriddyRepeatOne",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(4f, 11f)
                verticalLineTo(7f)
                horizontalLineTo(19f)
                moveTo(16.8f, 4.6f)
                lineTo(19.5f, 7f)
                lineTo(16.8f, 9.4f)
                moveTo(20f, 13f)
                verticalLineTo(17f)
                horizontalLineTo(5f)
                moveTo(7.2f, 14.6f)
                lineTo(4.5f, 17f)
                lineTo(7.2f, 19.4f)
                moveTo(12f, 9.5f)
                verticalLineTo(14.5f)
                moveTo(10.7f, 10.5f)
                lineTo(12f, 9.5f)
            }
        }.build()
    }

    val Crossfade: ImageVector by lazy {
        ImageVector.Builder(
            name = "GriddyCrossfade",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                // DJ/DAW crossfade envelope: outgoing fade-out + incoming fade-in + baseline
                moveTo(3.5f, 6.5f)
                horizontalLineTo(7.5f)
                lineTo(16.5f, 18.5f)
                moveTo(7.5f, 18.5f)
                lineTo(16.5f, 6.5f)
                horizontalLineTo(20.5f)
                moveTo(3.5f, 18.5f)
                horizontalLineTo(20.5f)
                moveTo(12f, 16f)
                verticalLineTo(18.5f)
            }
        }.build()
    }

    val SidebarHandle: ImageVector by lazy {
        ImageVector.Builder(
            name = "GriddySidebarHandle",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(4f, 6f)
                horizontalLineTo(20f)
                moveTo(4f, 12f)
                horizontalLineTo(15f)
                moveTo(4f, 18f)
                horizontalLineTo(11f)
            }
        }.build()
    }

    val Search: ImageVector by lazy {
        ImageVector.Builder(
            name = "GriddySearch",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(5f, 5f)
                horizontalLineTo(14.5f)
                verticalLineTo(14.5f)
                horizontalLineTo(5f)
                close()
                moveTo(14.5f, 14.5f)
                lineTo(19.5f, 19.5f)
            }
        }.build()
    }

    val Close: ImageVector by lazy {
        ImageVector.Builder(
            name = "GriddyClose",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(6f, 6f)
                lineTo(18f, 18f)
                moveTo(18f, 6f)
                lineTo(6f, 18f)
            }
        }.build()
    }

    val Queue: ImageVector by lazy {
        ImageVector.Builder(
            name = "GriddyQueue",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(4f, 6.5f)
                horizontalLineTo(15f)
                moveTo(4f, 11.5f)
                horizontalLineTo(15f)
                moveTo(4f, 16.5f)
                horizontalLineTo(11f)
                moveTo(18f, 13f)
                verticalLineTo(19f)
                moveTo(15f, 16f)
                horizontalLineTo(21f)
            }
        }.build()
    }

    val MusicNote: ImageVector by lazy {
        ImageVector.Builder(
            name = "GriddyMusicNote",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(9.5f, 16.5f)
                verticalLineTo(5.5f)
                lineTo(18.5f, 4f)
                verticalLineTo(14.5f)
                moveTo(5.5f, 15.5f)
                horizontalLineTo(9.5f)
                verticalLineTo(19.5f)
                horizontalLineTo(5.5f)
                close()
                moveTo(14.5f, 13.5f)
                horizontalLineTo(18.5f)
                verticalLineTo(17.5f)
                horizontalLineTo(14.5f)
                close()
            }
        }.build()
    }

    val Sliders: ImageVector by lazy {
        ImageVector.Builder(
            name = "GriddySliders",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = strokeBrush,
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Square,
                strokeLineJoin = StrokeJoin.Miter
            ) {
                moveTo(4f, 7f)
                horizontalLineTo(20f)
                moveTo(8f, 4.5f)
                verticalLineTo(9.5f)
                moveTo(4f, 12f)
                horizontalLineTo(20f)
                moveTo(15f, 9.5f)
                verticalLineTo(14.5f)
                moveTo(4f, 17f)
                horizontalLineTo(20f)
                moveTo(10.5f, 14.5f)
                verticalLineTo(19.5f)
            }
        }.build()
    }
}
