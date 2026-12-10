package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight, tree-shaken Material 24dp vector icons used across StreamFlix.
 * Replacing the 40MB+ `material-icons-extended` dependency with these ~30 crisp Material paths
 * shrinks the APK by ~17 MB and speeds up cold startup & DEX loading on Fire TV devices.
 */
object StreamFlixIcons {

    private fun materialVector(
        name: String,
        autoMirror: Boolean = false,
        block: PathBuilder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirror
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            fillAlpha = 1f,
            stroke = null,
            strokeAlpha = 1f,
            strokeLineWidth = 1f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Bevel,
            strokeLineMiter = 1f,
            pathFillType = PathFillType.NonZero,
            pathBuilder = block
        )
    }.build()

    val LiveTv: ImageVector by lazy {
        materialVector("LiveTv") {
            moveTo(21f, 6f); horizontalLineToRelative(-7.59f); lineToRelative(3.29f, -3.29f); lineTo(16f, 2f)
            lineToRelative(-4f, 4f); lineToRelative(-4f, -4f); lineToRelative(-0.71f, 0.71f); lineTo(10.59f, 6f)
            horizontalLineTo(3f); curveToRelative(-1.1f, 0f, -2f, 0.89f, -2f, 2f); verticalLineToRelative(12f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(18f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(8f); curveToRelative(0f, -1.11f, -0.9f, -2f, -2f, -2f); close()
            moveTo(21f, 20f); horizontalLineTo(3f); verticalLineTo(8f); horizontalLineToRelative(18f); verticalLineToRelative(12f); close()
            moveTo(9f, 10f); verticalLineToRelative(8f); lineToRelative(7f, -4f); close()
        }
    }

    val Tv: ImageVector by lazy {
        materialVector("Tv") {
            moveTo(21f, 3f); horizontalLineTo(3f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(12f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(5f); verticalLineToRelative(2f); horizontalLineToRelative(8f)
            verticalLineToRelative(-2f); horizontalLineToRelative(5f); curveToRelative(1.1f, 0f, 1.99f, -0.9f, 1.99f, -2f)
            lineTo(23f, 5f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
            moveTo(21f, 17f); horizontalLineTo(3f); verticalLineTo(5f); horizontalLineToRelative(18f); verticalLineToRelative(12f); close()
        }
    }

    val Movie: ImageVector by lazy {
        materialVector("Movie") {
            moveTo(18f, 4f); lineToRelative(2f, 4f); horizontalLineToRelative(-3f); lineToRelative(-2f, -4f); horizontalLineToRelative(-2f)
            lineToRelative(2f, 4f); horizontalLineToRelative(-3f); lineToRelative(-2f, -4f); horizontalLineTo(8f); lineToRelative(2f, 4f)
            horizontalLineTo(7f); lineTo(5f, 4f); horizontalLineTo(4f); curveToRelative(-1.1f, 0f, -1.99f, 0.9f, -1.99f, 2f)
            lineTo(2f, 18f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(16f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(4f); horizontalLineToRelative(-4f); close()
        }
    }

    val Bookmark: ImageVector by lazy {
        materialVector("Bookmark") {
            moveTo(17f, 3f); horizontalLineTo(7f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
            verticalLineToRelative(16f); lineToRelative(7f, -3f); lineToRelative(7f, 3f); verticalLineTo(5f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
        }
    }

    val BookmarkBorder: ImageVector by lazy {
        materialVector("BookmarkBorder") {
            moveTo(17f, 3f); horizontalLineTo(7f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
            verticalLineToRelative(16f); lineToRelative(7f, -3f); lineToRelative(7f, 3f); verticalLineTo(5f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
            moveTo(17f, 18f); lineToRelative(-5f, -2.18f); lineTo(7f, 18f); verticalLineTo(5f); horizontalLineToRelative(10f); verticalLineToRelative(13f); close()
        }
    }

    val Dns: ImageVector by lazy {
        materialVector("Dns") {
            moveTo(20f, 13f); horizontalLineTo(4f); curveToRelative(-0.55f, 0f, -1f, 0.45f, -1f, 1f); verticalLineToRelative(6f)
            curveToRelative(0f, 0.55f, 0.45f, 1f, 1f, 1f); horizontalLineToRelative(16f); curveToRelative(0.55f, 0f, 1f, -0.45f, 1f, -1f)
            verticalLineToRelative(-6f); curveToRelative(0f, -0.55f, -0.45f, -1f, -1f, -1f); close()
            moveTo(7f, 19f); curveToRelative(-1.1f, 0f, -2f, -0.9f, -2f, -2f); reflectiveCurveToRelative(0.9f, -2f, 2f, -2f)
            reflectiveCurveToRelative(2f, 0.9f, 2f, 2f); reflectiveCurveToRelative(-0.9f, 2f, -2f, 2f); close()
            moveTo(20f, 3f); horizontalLineTo(4f); curveToRelative(-0.55f, 0f, -1f, 0.45f, -1f, 1f); verticalLineToRelative(6f)
            curveToRelative(0f, 0.55f, 0.45f, 1f, 1f, 1f); horizontalLineToRelative(16f); curveToRelative(0.55f, 0f, 1f, -0.45f, 1f, -1f)
            verticalLineTo(4f); curveToRelative(0f, -0.55f, -0.45f, -1f, -1f, -1f); close()
            moveTo(7f, 9f); curveToRelative(-1.1f, 0f, -2f, -0.9f, -2f, -2f); reflectiveCurveToRelative(0.9f, -2f, 2f, -2f)
            reflectiveCurveToRelative(2f, 0.9f, 2f, 2f); reflectiveCurveToRelative(-0.9f, 2f, -2f, 2f); close()
        }
    }

    val AddLink: ImageVector by lazy {
        materialVector("AddLink") {
            moveTo(8f, 11f); horizontalLineToRelative(8f); verticalLineToRelative(2f); horizontalLineTo(8f); close()
            moveTo(20.1f, 12f); horizontalLineTo(22f); curveToRelative(0f, -2.76f, -2.24f, -5f, -5f, -5f); horizontalLineToRelative(-4f)
            verticalLineToRelative(1.9f); horizontalLineToRelative(4f); curveToRelative(1.71f, 0f, 3.1f, 1.39f, 3.1f, 3.1f); close()
            moveTo(3.9f, 12f); curveToRelative(0f, -1.71f, 1.39f, -3.1f, 3.1f, -3.1f); horizontalLineToRelative(4f); verticalLineTo(7f)
            horizontalLineTo(7f); curveToRelative(-2.76f, 0f, -5f, 2.24f, -5f, 5f); reflectiveCurveToRelative(2.24f, 5f, 5f, 5f)
            horizontalLineToRelative(4f); verticalLineToRelative(-1.9f); horizontalLineTo(7f); curveToRelative(-1.71f, 0f, -3.1f, -1.39f, -3.1f, -3.1f); close()
            moveTo(19f, 12f); horizontalLineToRelative(-2f); verticalLineToRelative(3f); horizontalLineToRelative(-3f); verticalLineToRelative(2f)
            horizontalLineToRelative(3f); verticalLineToRelative(3f); horizontalLineToRelative(2f); verticalLineToRelative(-3f)
            horizontalLineToRelative(3f); verticalLineToRelative(-2f); horizontalLineToRelative(-3f); close()
        }
    }

    val OpenInNew: ImageVector by lazy {
        materialVector("OpenInNew", autoMirror = true) {
            moveTo(19f, 19f); horizontalLineTo(5f); verticalLineTo(5f); horizontalLineToRelative(7f); verticalLineTo(3f)
            horizontalLineTo(5f); curveToRelative(-1.11f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(14f)
            curveToRelative(0f, 1.1f, 0.89f, 2f, 2f, 2f); horizontalLineToRelative(14f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineToRelative(-7f); horizontalLineToRelative(-2f); verticalLineToRelative(7f); close()
            moveTo(14f, 3f); verticalLineToRelative(2f); horizontalLineToRelative(3.59f); lineToRelative(-9.83f, 9.83f)
            lineToRelative(1.41f, 1.41f); lineTo(19f, 6.41f); verticalLineTo(10f); horizontalLineToRelative(2f); verticalLineTo(3f); horizontalLineToRelative(-7f); close()
        }
    }

    val Backspace: ImageVector by lazy {
        materialVector("Backspace", autoMirror = true) {
            moveTo(22f, 3f); horizontalLineTo(7f); curveToRelative(-0.69f, 0f, -1.23f, 0.35f, -1.59f, 0.88f)
            lineTo(0f, 12f); lineToRelative(5.41f, 8.11f); curveToRelative(0.36f, 0.53f, 0.9f, 0.89f, 1.59f, 0.89f)
            horizontalLineToRelative(15f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(5f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
            moveTo(19f, 15.59f); lineTo(17.59f, 17f); lineTo(14f, 13.41f); lineTo(10.41f, 17f); lineTo(9f, 15.59f)
            lineTo(12.59f, 12f); lineTo(9f, 8.41f); lineTo(10.41f, 7f); lineTo(14f, 10.59f); lineTo(17.59f, 7f)
            lineTo(19f, 8.41f); lineTo(15.41f, 12f); lineTo(19f, 15.59f); close()
        }
    }

    val Pause: ImageVector by lazy {
        materialVector("Pause") {
            moveTo(6f, 19f); horizontalLineToRelative(4f); verticalLineTo(5f); horizontalLineTo(6f); verticalLineToRelative(14f); close()
            moveTo(14f, 5f); verticalLineToRelative(14f); horizontalLineToRelative(4f); verticalLineTo(5f); horizontalLineToRelative(-4f); close()
        }
    }

    val SkipNext: ImageVector by lazy {
        materialVector("SkipNext") {
            moveTo(6f, 18f); lineToRelative(8.5f, -6f); lineTo(6f, 6f); verticalLineToRelative(12f); close()
            moveTo(16f, 6f); verticalLineToRelative(12f); horizontalLineToRelative(2f); verticalLineTo(6f); horizontalLineToRelative(-2f); close()
        }
    }

    val FastForward: ImageVector by lazy {
        materialVector("FastForward") {
            moveTo(4f, 18f); lineToRelative(8.5f, -6f); lineTo(4f, 6f); verticalLineToRelative(12f); close()
            moveTo(13f, 6f); verticalLineToRelative(12f); lineToRelative(8.5f, -6f); lineTo(13f, 6f); close()
        }
    }

    val FastRewind: ImageVector by lazy {
        materialVector("FastRewind") {
            moveTo(11f, 18f); verticalLineTo(6f); lineToRelative(-8.5f, 6f); lineToRelative(8.5f, 6f); close()
            moveTo(11.5f, 12f); lineToRelative(8.5f, 6f); verticalLineTo(6f); lineToRelative(-8.5f, 6f); close()
        }
    }

    val Replay: ImageVector by lazy {
        materialVector("Replay") {
            moveTo(12f, 5f); verticalLineTo(1f); lineTo(7f, 6f); lineToRelative(5f, 5f); verticalLineTo(7f)
            curveToRelative(3.31f, 0f, 6f, 2.69f, 6f, 6f); reflectiveCurveToRelative(-2.69f, 6f, -6f, 6f)
            reflectiveCurveToRelative(-6f, -2.69f, -6f, -6f); horizontalLineTo(4f)
            curveToRelative(0f, 4.42f, 3.58f, 8f, 8f, 8f); reflectiveCurveToRelative(8f, -3.58f, 8f, -8f)
            reflectiveCurveToRelative(-3.58f, -8f, -8f, -8f); close()
        }
    }

    val Replay10: ImageVector by lazy { Replay }

    val Forward10: ImageVector by lazy {
        materialVector("Forward10") {
            moveTo(12f, 5f); verticalLineTo(1f); lineToRelative(5f, 5f); lineToRelative(-5f, 5f); verticalLineTo(7f)
            curveToRelative(-3.31f, 0f, -6f, 2.69f, -6f, 6f); reflectiveCurveToRelative(2.69f, 6f, 6f, 6f)
            reflectiveCurveToRelative(6f, -2.69f, 6f, -6f); horizontalLineToRelative(2f)
            curveToRelative(0f, 4.42f, -3.58f, 8f, -8f, 8f); reflectiveCurveToRelative(-8f, -3.58f, -8f, -8f)
            reflectiveCurveToRelative(3.58f, -8f, 8f, -8f); close()
        }
    }

    val AspectRatio: ImageVector by lazy {
        materialVector("AspectRatio") {
            moveTo(19f, 12f); horizontalLineToRelative(-2f); verticalLineToRelative(3f); horizontalLineToRelative(-3f)
            verticalLineToRelative(2f); horizontalLineToRelative(5f); verticalLineToRelative(-5f); close()
            moveTo(7f, 9f); horizontalLineToRelative(3f); verticalLineTo(7f); horizontalLineTo(5f); verticalLineToRelative(5f)
            horizontalLineToRelative(2f); verticalLineTo(9f); close()
            moveTo(21f, 3f); horizontalLineTo(3f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(14f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(18f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(5f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
            moveTo(21f, 19.01f); horizontalLineTo(3f); verticalLineTo(4.99f); horizontalLineToRelative(18f); verticalLineToRelative(14.02f); close()
        }
    }

    val Speed: ImageVector by lazy {
        materialVector("Speed") {
            moveTo(20.38f, 8.57f); lineToRelative(-1.23f, 1.85f); curveToRelative(0.55f, 1.37f, 0.72f, 2.86f, 0.45f, 4.35f)
            curveToRelative(-0.24f, 1.31f, -0.83f, 2.53f, -1.71f, 3.53f); horizontalLineTo(6.11f)
            curveToRelative(-0.88f, -1f, -1.47f, -2.22f, -1.71f, -3.53f); curveToRelative(-0.56f, -3.05f, 1.44f, -6f, 4.49f, -6.57f)
            curveToRelative(1.88f, -0.35f, 3.81f, 0.14f, 5.28f, 1.35f); lineToRelative(1.85f, -1.23f)
            curveToRelative(-1.9f, -1.61f, -4.43f, -2.27f, -6.95f, -1.76f); curveToRelative(-4.2f, 0.85f, -6.92f, 4.95f, -6.07f, 9.15f)
            curveToRelative(0.36f, 1.78f, 1.25f, 3.4f, 2.56f, 4.65f); horizontalLineToRelative(12.88f)
            curveToRelative(2.74f, -2.62f, 3.56f, -6.71f, 1.94f, -10.22f); close()
            moveTo(10.59f, 15.41f); curveToRelative(0.78f, 0.78f, 2.05f, 0.78f, 2.83f, 0f)
            lineToRelative(5.66f, -8.49f); lineToRelative(-8.49f, 5.66f); curveToRelative(-0.78f, 0.78f, -0.78f, 2.05f, 0f, 2.83f); close()
        }
    }

    val Audiotrack: ImageVector by lazy {
        materialVector("Audiotrack") {
            moveTo(12f, 3f); verticalLineToRelative(9.28f); curveToRelative(-0.47f, -0.17f, -0.97f, -0.28f, -1.5f, -0.28f)
            curveTo(8.01f, 12f, 6f, 14.01f, 6f, 16.5f); reflectiveCurveTo(8.01f, 21f, 10.5f, 21f)
            curveToRelative(2.31f, 0f, 4.2f, -1.75f, 4.45f, -4f); horizontalLineTo(15f); verticalLineTo(6f)
            horizontalLineToRelative(4f); verticalLineTo(3f); horizontalLineToRelative(-7f); close()
        }
    }

    val Subtitles: ImageVector by lazy {
        materialVector("Subtitles") {
            moveTo(20f, 4f); horizontalLineTo(4f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(12f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(16f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(6f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
            moveTo(4f, 12f); horizontalLineToRelative(4f); verticalLineToRelative(2f); horizontalLineTo(4f); verticalLineToRelative(-2f); close()
            moveTo(14f, 18f); horizontalLineTo(4f); verticalLineToRelative(-2f); horizontalLineToRelative(10f); verticalLineToRelative(2f); close()
            moveTo(20f, 18f); horizontalLineToRelative(-4f); verticalLineToRelative(-2f); horizontalLineToRelative(4f); verticalLineToRelative(2f); close()
            moveTo(20f, 14f); horizontalLineTo(10f); verticalLineToRelative(-2f); horizontalLineToRelative(10f); verticalLineToRelative(2f); close()
        }
    }

    val LockOpen: ImageVector by lazy {
        materialVector("LockOpen") {
            moveTo(12f, 17f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); reflectiveCurveToRelative(-0.9f, -2f, -2f, -2f)
            reflectiveCurveToRelative(-2f, 0.9f, -2f, 2f); reflectiveCurveToRelative(0.9f, 2f, 2f, 2f); close()
            moveTo(18f, 8f); horizontalLineToRelative(-1f); verticalLineTo(6f); curveToRelative(0f, -2.76f, -2.24f, -5f, -5f, -5f)
            reflectiveCurveTo(7f, 3.24f, 7f, 6f); horizontalLineToRelative(1.9f); curveToRelative(0f, -1.71f, 1.39f, -3.1f, 3.1f, -3.1f)
            reflectiveCurveToRelative(3.1f, 1.39f, 3.1f, 3.1f); verticalLineToRelative(2f); horizontalLineTo(6f)
            curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(10f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(12f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(10f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
            moveTo(18f, 20f); horizontalLineTo(6f); verticalLineTo(10f); horizontalLineToRelative(12f); verticalLineToRelative(10f); close()
        }
    }

    val Shield: ImageVector by lazy {
        materialVector("Shield") {
            moveTo(12f, 1f); lineTo(3f, 5f); verticalLineToRelative(6f); curveToRelative(0f, 5.55f, 3.84f, 10.74f, 9f, 12f)
            curveToRelative(5.16f, -1.26f, 9f, -6.45f, 9f, -12f); verticalLineTo(5f); lineToRelative(-9f, -4f); close()
        }
    }

    val Key: ImageVector by lazy {
        materialVector("Key") {
            moveTo(12.65f, 10f); curveTo(11.83f, 7.67f, 9.61f, 6f, 7f, 6f); curveToRelative(-3.31f, 0f, -6f, 2.69f, -6f, 6f)
            reflectiveCurveToRelative(2.69f, 6f, 6f, 6f); curveToRelative(2.61f, 0f, 4.83f, -1.67f, 5.65f, -4f)
            horizontalLineTo(17f); verticalLineToRelative(4f); horizontalLineToRelative(4f); verticalLineToRelative(-4f)
            horizontalLineToRelative(2f); verticalLineToRelative(-4f); horizontalLineTo(12.65f); close()
            moveTo(7f, 14f); curveToRelative(-1.1f, 0f, -2f, -0.9f, -2f, -2f); reflectiveCurveToRelative(0.9f, -2f, 2f, -2f)
            reflectiveCurveToRelative(2f, 0.9f, 2f, 2f); reflectiveCurveToRelative(-0.9f, 2f, -2f, 2f); close()
        }
    }

    val ChildCare: ImageVector by lazy {
        materialVector("ChildCare") {
            moveTo(12f, 2f); curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f); reflectiveCurveToRelative(4.48f, 10f, 10f, 10f)
            reflectiveCurveToRelative(10f, -4.48f, 10f, -10f); reflectiveCurveTo(17.52f, 2f, 12f, 2f); close()
            moveTo(9f, 11f); curveToRelative(-0.83f, 0f, -1.5f, -0.67f, -1.5f, -1.5f); reflectiveCurveTo(8.17f, 8f, 9f, 8f)
            reflectiveCurveToRelative(1.5f, 0.67f, 1.5f, 1.5f); reflectiveCurveTo(9.83f, 11f, 9f, 11f); close()
            moveTo(15f, 11f); curveToRelative(-0.83f, 0f, -1.5f, -0.67f, -1.5f, -1.5f); reflectiveCurveTo(14.17f, 8f, 15f, 8f)
            reflectiveCurveToRelative(1.5f, 0.67f, 1.5f, 1.5f); reflectiveCurveTo(15.83f, 11f, 15f, 11f); close()
            moveTo(12f, 17.5f); curveToRelative(-2.33f, 0f, -4.31f, -1.46f, -5.11f, -3.5f); horizontalLineToRelative(10.22f)
            curveToRelative(-0.8f, 2.04f, -2.78f, 3.5f, -5.11f, 3.5f); close()
        }
    }

    val PlayCircleOutline: ImageVector by lazy {
        materialVector("PlayCircleOutline") {
            moveTo(10f, 16.5f); lineToRelative(6f, -4.5f); lineToRelative(-6f, -4.5f); verticalLineToRelative(9f); close()
            moveTo(12f, 2f); curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f); reflectiveCurveToRelative(4.48f, 10f, 10f, 10f)
            reflectiveCurveToRelative(10f, -4.48f, 10f, -10f); reflectiveCurveTo(17.52f, 2f, 12f, 2f); close()
            moveTo(12f, 20f); curveToRelative(-4.41f, 0f, -8f, -3.59f, -8f, -8f); reflectiveCurveToRelative(3.59f, -8f, 8f, -8f)
            reflectiveCurveToRelative(8f, 3.59f, 8f, 8f); reflectiveCurveToRelative(-3.59f, 8f, -8f, 8f); close()
        }
    }

    val DeleteOutline: ImageVector by lazy {
        materialVector("DeleteOutline") {
            moveTo(6f, 19f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(8f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(7f); horizontalLineTo(6f); verticalLineToRelative(12f); close()
            moveTo(8f, 9f); horizontalLineToRelative(8f); verticalLineToRelative(10f); horizontalLineTo(8f); verticalLineTo(9f); close()
            moveTo(15.5f, 4f); lineToRelative(-1f, -1f); horizontalLineToRelative(-5f); lineToRelative(-1f, 1f)
            horizontalLineTo(5f); verticalLineToRelative(2f); horizontalLineToRelative(14f); verticalLineTo(4f); horizontalLineToRelative(-3.5f); close()
        }
    }

    val ErrorOutline: ImageVector by lazy {
        materialVector("ErrorOutline") {
            moveTo(11f, 15f); horizontalLineToRelative(2f); verticalLineToRelative(2f); horizontalLineToRelative(-2f); close()
            moveTo(11f, 7f); horizontalLineToRelative(2f); verticalLineToRelative(6f); horizontalLineToRelative(-2f); close()
            moveTo(11.99f, 2f); curveTo(6.47f, 2f, 2f, 6.48f, 2f, 12f); reflectiveCurveToRelative(4.47f, 10f, 9.99f, 10f)
            curveTo(17.52f, 22f, 22f, 17.52f, 22f, 12f); reflectiveCurveTo(17.52f, 2f, 11.99f, 2f); close()
            moveTo(12f, 20f); curveToRelative(-4.42f, 0f, -8f, -3.58f, -8f, -8f); reflectiveCurveToRelative(3.58f, -8f, 8f, -8f)
            reflectiveCurveToRelative(8f, 3.58f, 8f, 8f); reflectiveCurveToRelative(-3.58f, 8f, -8f, 8f); close()
        }
    }

    val FolderOpen: ImageVector by lazy {
        materialVector("FolderOpen") {
            moveTo(20f, 6f); horizontalLineToRelative(-8f); lineToRelative(-2f, -2f); horizontalLineTo(4f)
            curveToRelative(-1.1f, 0f, -1.99f, 0.9f, -1.99f, 2f); lineTo(2f, 18f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(16f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(8f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
            moveTo(20f, 18f); horizontalLineTo(4f); verticalLineTo(8f); horizontalLineToRelative(16f); verticalLineToRelative(10f); close()
        }
    }

    val TextSnippet: ImageVector by lazy {
        materialVector("TextSnippet") {
            moveTo(14.17f, 5f); lineTo(19f, 9.83f); verticalLineTo(19f); horizontalLineTo(5f); verticalLineTo(5f); horizontalLineToRelative(9.17f)
            moveTo(14.17f, 3f); horizontalLineTo(5f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(14f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(14f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(9.83f); curveToRelative(0f, -0.53f, -0.21f, -1.04f, -0.59f, -1.41f); lineToRelative(-4.83f, -4.83f)
            curveTo(15.21f, 3.21f, 14.7f, 3f, 14.17f, 3f); close()
            moveTo(7f, 15f); horizontalLineToRelative(10f); verticalLineToRelative(2f); horizontalLineTo(7f); verticalLineToRelative(-2f); close()
            moveTo(7f, 11f); horizontalLineToRelative(10f); verticalLineToRelative(2f); horizontalLineTo(7f); verticalLineToRelative(-2f); close()
            moveTo(7f, 7f); horizontalLineToRelative(7f); verticalLineToRelative(2f); horizontalLineTo(7f); verticalLineTo(7f); close()
        }
    }

    val PlaylistPlay: ImageVector by lazy {
        materialVector("PlaylistPlay") {
            moveTo(3f, 10f); horizontalLineToRelative(11f); verticalLineToRelative(2f); horizontalLineTo(3f); close()
            moveTo(3f, 6f); horizontalLineToRelative(11f); verticalLineToRelative(2f); horizontalLineTo(3f); close()
            moveTo(3f, 14f); horizontalLineToRelative(7f); verticalLineToRelative(2f); horizontalLineTo(3f); close()
            moveTo(16f, 13f); verticalLineToRelative(8f); lineToRelative(6f, -4f); close()
        }
    }

    val ContentCopy: ImageVector by lazy {
        materialVector("ContentCopy") {
            moveTo(16f, 1f); horizontalLineTo(4f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(14f)
            horizontalLineToRelative(2f); verticalLineTo(3f); horizontalLineToRelative(12f); verticalLineTo(1f); close()
            moveTo(19f, 5f); horizontalLineTo(8f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(14f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(11f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(7f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
            moveTo(19f, 21f); horizontalLineTo(8f); verticalLineTo(7f); horizontalLineToRelative(11f); verticalLineToRelative(14f); close()
        }
    }

    val Casino: ImageVector by lazy {
        materialVector("Casino") {
            moveTo(19f, 3f); horizontalLineTo(5f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(14f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(14f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(5f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
            moveTo(7.5f, 18f); curveToRelative(-0.83f, 0f, -1.5f, -0.67f, -1.5f, -1.5f); reflectiveCurveTo(6.67f, 15f, 7.5f, 15f)
            reflectiveCurveToRelative(1.5f, 0.67f, 1.5f, 1.5f); reflectiveCurveTo(8.33f, 18f, 7.5f, 18f); close()
            moveTo(7.5f, 9f); curveTo(6.67f, 9f, 6f, 8.33f, 6f, 7.5f); reflectiveCurveTo(6.67f, 6f, 7.5f, 6f)
            reflectiveCurveTo(9f, 6.67f, 9f, 7.5f); reflectiveCurveTo(8.33f, 9f, 7.5f, 9f); close()
            moveTo(12f, 13.5f); curveToRelative(-0.83f, 0f, -1.5f, -0.67f, -1.5f, -1.5f); reflectiveCurveToRelative(0.67f, -1.5f, 1.5f, -1.5f)
            reflectiveCurveToRelative(1.5f, 0.67f, 1.5f, 1.5f); reflectiveCurveToRelative(-0.67f, 1.5f, -1.5f, 1.5f); close()
            moveTo(16.5f, 18f); curveToRelative(-0.83f, 0f, -1.5f, -0.67f, -1.5f, -1.5f); reflectiveCurveToRelative(0.67f, -1.5f, 1.5f, -1.5f)
            reflectiveCurveToRelative(1.5f, 0.67f, 1.5f, 1.5f); reflectiveCurveToRelative(-0.67f, 1.5f, -1.5f, 1.5f); close()
            moveTo(16.5f, 9f); curveToRelative(-0.83f, 0f, -1.5f, -0.67f, -1.5f, -1.5f); reflectiveCurveTo(15.67f, 6f, 16.5f, 6f)
            reflectiveCurveTo(18f, 6.67f, 18f, 7.5f); reflectiveCurveTo(17.33f, 9f, 16.5f, 9f); close()
        }
    }

    val QrCode: ImageVector by lazy {
        materialVector("QrCode") {
            moveTo(3f, 11f); horizontalLineToRelative(8f); verticalLineTo(3f); horizontalLineTo(3f); verticalLineToRelative(8f); close()
            moveTo(5f, 5f); horizontalLineToRelative(4f); verticalLineToRelative(4f); horizontalLineTo(5f); verticalLineTo(5f); close()
            moveTo(3f, 21f); horizontalLineToRelative(8f); verticalLineToRelative(-8f); horizontalLineTo(3f); verticalLineToRelative(8f); close()
            moveTo(5f, 15f); horizontalLineToRelative(4f); verticalLineToRelative(4f); horizontalLineTo(5f); verticalLineToRelative(-4f); close()
            moveTo(13f, 3f); verticalLineToRelative(8f); horizontalLineToRelative(8f); verticalLineTo(3f); horizontalLineToRelative(-8f); close()
            moveTo(19f, 9f); horizontalLineToRelative(-4f); verticalLineTo(5f); horizontalLineToRelative(4f); verticalLineToRelative(4f); close()
            moveTo(19f, 19f); horizontalLineToRelative(2f); verticalLineToRelative(2f); horizontalLineToRelative(-2f); close()
            moveTo(13f, 13f); horizontalLineToRelative(2f); verticalLineToRelative(2f); horizontalLineToRelative(-2f); close()
            moveTo(15f, 15f); horizontalLineToRelative(2f); verticalLineToRelative(2f); horizontalLineToRelative(-2f); close()
            moveTo(13f, 17f); horizontalLineToRelative(2f); verticalLineToRelative(2f); horizontalLineToRelative(-2f); close()
            moveTo(15f, 19f); horizontalLineToRelative(2f); verticalLineToRelative(2f); horizontalLineToRelative(-2f); close()
            moveTo(17f, 17f); horizontalLineToRelative(2f); verticalLineToRelative(2f); horizontalLineToRelative(-2f); close()
            moveTo(17f, 13f); horizontalLineToRelative(2f); verticalLineToRelative(2f); horizontalLineToRelative(-2f); close()
            moveTo(19f, 15f); horizontalLineToRelative(2f); verticalLineToRelative(2f); horizontalLineToRelative(-2f); close()
        }
    }

    val Download: ImageVector by lazy {
        materialVector("Download") {
            moveTo(5f, 20f); horizontalLineToRelative(14f); verticalLineToRelative(-2f); horizontalLineTo(5f); verticalLineToRelative(2f); close()
            moveTo(19f, 9f); horizontalLineToRelative(-4f); verticalLineTo(3f); horizontalLineTo(9f); verticalLineToRelative(6f); horizontalLineTo(5f)
            lineToRelative(7f, 7f); lineToRelative(7f, -7f); close()
        }
    }

    val Smartphone: ImageVector by lazy {
        materialVector("Smartphone") {
            moveTo(17f, 1.01f); lineTo(7f, 1f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(18f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(10f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(3f); curveToRelative(0f, -1.1f, -0.9f, -1.99f, -2f, -1.99f); close()
            moveTo(17f, 19f); horizontalLineTo(7f); verticalLineTo(5f); horizontalLineToRelative(10f); verticalLineToRelative(14f); close()
        }
    }

    val ExpandMore: ImageVector by lazy {
        materialVector("ExpandMore") {
            moveTo(16.59f, 8.59f); lineTo(12f, 13.17f); lineTo(7.41f, 8.59f); lineTo(6f, 10f)
            lineToRelative(6f, 6f); lineToRelative(6f, -6f); close()
        }
    }

    val ExpandLess: ImageVector by lazy {
        materialVector("ExpandLess") {
            moveTo(12f, 8f); lineToRelative(-6f, 6f); lineToRelative(1.41f, 1.41f); lineTo(12f, 10.83f)
            lineToRelative(4.59f, 4.58f); lineTo(18f, 14f); close()
        }
    }

    val AutoAwesome: ImageVector by lazy {
        materialVector("AutoAwesome") {
            moveTo(19f, 9f); lineToRelative(1.25f, -2.75f); lineTo(23f, 5f); lineToRelative(-2.75f, -1.25f)
            lineTo(19f, 1f); lineToRelative(-1.25f, 2.75f); lineTo(15f, 5f); lineToRelative(2.75f, 1.25f)
            lineTo(19f, 9f); close()
            moveTo(11.5f, 9.5f); lineTo(9f, 4f); lineTo(6.5f, 9.5f); lineTo(1f, 12f); lineToRelative(5.5f, 2.5f)
            lineTo(9f, 20f); lineToRelative(2.5f, -5.5f); lineTo(17f, 12f); lineToRelative(-5.5f, -2.5f); close()
            moveTo(19f, 15f); lineToRelative(-1.25f, 2.75f); lineTo(15f, 19f); lineToRelative(2.75f, 1.25f)
            lineTo(19f, 23f); lineToRelative(1.25f, -2.75f); lineTo(23f, 19f); lineToRelative(-2.75f, -1.25f)
            lineTo(19f, 15f); close()
        }
    }

    val ContentPaste: ImageVector by lazy {
        materialVector("ContentPaste") {
            moveTo(19f, 2f); horizontalLineToRelative(-4.18f); curveTo(14.4f, 0.84f, 13.3f, 0f, 12f, 0f)
            curveToRelative(-1.3f, 0f, -2.4f, 0.84f, -2.82f, 2f); horizontalLineTo(5f)
            curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(16f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(14f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(4f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
            moveTo(12f, 2f); curveToRelative(0.55f, 0f, 1f, 0.45f, 1f, 1f); reflectiveCurveToRelative(-0.45f, 1f, -1f, 1f)
            reflectiveCurveToRelative(-1f, -0.45f, -1f, -1f); reflectiveCurveToRelative(0.45f, -1f, 1f, -1f); close()
            moveTo(19f, 20f); horizontalLineTo(5f); verticalLineTo(4f); horizontalLineToRelative(2f)
            verticalLineToRelative(3f); horizontalLineToRelative(10f); verticalLineTo(4f); horizontalLineToRelative(2f)
            verticalLineToRelative(16f); close()
        }
    }

    val Star: ImageVector by lazy {
        materialVector("Star") {
            moveTo(12f, 17.27f); lineTo(18.18f, 21f); lineToRelative(-1.64f, -7.03f); lineTo(22f, 9.24f)
            lineToRelative(-7.19f, -0.61f); lineTo(12f, 2f); lineTo(9.19f, 8.63f); lineTo(2f, 9.24f)
            lineToRelative(5.46f, 4.73f); lineTo(5.82f, 21f); close()
        }
    }

    val StarOutline: ImageVector by lazy {
        materialVector("StarOutline") {
            moveTo(22f, 9.24f); lineToRelative(-7.19f, -0.62f); lineTo(12f, 2f); lineTo(9.19f, 8.63f)
            lineTo(2f, 9.24f); lineToRelative(5.46f, 4.73f); lineTo(5.82f, 21f); lineTo(12f, 17.27f)
            lineTo(18.18f, 21f); lineToRelative(-1.63f, -7.03f); lineTo(22f, 9.24f); close()
            moveTo(12f, 15.4f); lineToRelative(-3.76f, 2.27f); lineToRelative(1f, -4.28f); lineToRelative(-3.32f, -2.88f)
            lineToRelative(4.38f, -0.38f); lineTo(12f, 6.1f); lineToRelative(1.71f, 4.04f); lineToRelative(4.38f, 0.38f)
            lineToRelative(-3.32f, 2.88f); lineToRelative(1f, 4.28f); lineTo(12f, 15.4f); close()
        }
    }

    val Tune: ImageVector by lazy {
        materialVector("Tune") {
            moveTo(3f, 17f); verticalLineToRelative(2f); horizontalLineToRelative(6f); verticalLineToRelative(-2f); horizontalLineTo(3f); close()
            moveTo(3f, 5f); verticalLineToRelative(2f); horizontalLineToRelative(10f); verticalLineTo(5f); horizontalLineTo(3f); close()
            moveTo(13f, 21f); verticalLineToRelative(-2f); horizontalLineToRelative(8f); verticalLineToRelative(-2f); horizontalLineToRelative(-8f)
            verticalLineToRelative(-2f); horizontalLineToRelative(-2f); verticalLineToRelative(6f); horizontalLineToRelative(2f); close()
            moveTo(7f, 9f); verticalLineToRelative(2f); horizontalLineTo(3f); verticalLineToRelative(2f); horizontalLineToRelative(4f)
            verticalLineToRelative(2f); horizontalLineToRelative(2f); verticalLineTo(9f); horizontalLineTo(7f); close()
            moveTo(21f, 13f); verticalLineToRelative(-2f); horizontalLineTo(11f); verticalLineToRelative(2f); horizontalLineToRelative(10f); close()
            moveTo(15f, 9f); horizontalLineToRelative(2f); verticalLineTo(7f); horizontalLineToRelative(4f); verticalLineTo(5f)
            horizontalLineToRelative(-4f); verticalLineTo(3f); horizontalLineToRelative(-2f); verticalLineToRelative(6f); close()
        }
    }

    val Visibility: ImageVector by lazy {
        materialVector("Visibility") {
            moveTo(12f, 4.5f); curveTo(7f, 4.5f, 2.73f, 7.61f, 1f, 12f); curveToRelative(1.73f, 4.39f, 6f, 7.5f, 11f, 7.5f)
            reflectiveCurveToRelative(9.27f, -3.11f, 11f, -7.5f); curveToRelative(-1.73f, -4.39f, -6f, -7.5f, -11f, -7.5f); close()
            moveTo(12f, 17f); curveToRelative(-2.76f, 0f, -5f, -2.24f, -5f, -5f); reflectiveCurveToRelative(2.24f, -5f, 5f, -5f)
            reflectiveCurveToRelative(5f, 2.24f, 5f, 5f); reflectiveCurveToRelative(-2.24f, 5f, -5f, 5f); close()
            moveTo(12f, 9f); curveToRelative(-1.66f, 0f, -3f, 1.34f, -3f, 3f); reflectiveCurveToRelative(1.34f, 3f, 3f, 3f)
            reflectiveCurveToRelative(3f, -1.34f, 3f, -3f); reflectiveCurveToRelative(-1.34f, -3f, -3f, -3f); close()
        }
    }

    val VisibilityOff: ImageVector by lazy {
        materialVector("VisibilityOff") {
            moveTo(12f, 7f); curveToRelative(2.76f, 0f, 5f, 2.24f, 5f, 5f); curveToRelative(0f, 0.65f, -0.13f, 1.26f, -0.36f, 1.83f)
            lineToRelative(2.92f, 2.92f); curveToRelative(1.51f, -1.26f, 2.7f, -2.89f, 3.43f, -4.75f)
            curveToRelative(-1.73f, -4.39f, -6f, -7.5f, -11f, -7.5f); curveToRelative(-1.4f, 0f, -2.74f, 0.25f, -3.98f, 0.7f)
            lineToRelative(2.16f, 2.16f); curveTo(10.74f, 7.13f, 11.35f, 7f, 12f, 7f); close()
            moveTo(2f, 4.27f); lineToRelative(2.28f, 2.28f); lineToRelative(0.46f, 0.46f)
            curveTo(3.08f, 8.3f, 1.78f, 10.02f, 1f, 12f); curveToRelative(1.73f, 4.39f, 6f, 7.5f, 11f, 7.5f)
            curveToRelative(1.55f, 0f, 3.03f, -0.3f, 4.38f, -0.84f); lineToRelative(0.42f, 0.42f)
            lineTo(19.73f, 22f); lineTo(21f, 20.73f); lineTo(3.27f, 3f); lineTo(2f, 4.27f); close()
            moveTo(7.53f, 9.8f); lineToRelative(1.55f, 1.55f); curveToRelative(-0.05f, 0.21f, -0.08f, 0.43f, -0.08f, 0.65f)
            curveToRelative(0f, 1.66f, 1.34f, 3f, 3f, 3f); curveToRelative(0.22f, 0f, 0.44f, -0.03f, 0.65f, -0.08f)
            lineToRelative(1.55f, 1.55f); curveToRelative(-0.67f, 0.33f, -1.41f, 0.53f, -2.2f, 0.53f)
            curveToRelative(-2.76f, 0f, -5f, -2.24f, -5f, -5f); curveToRelative(0f, -0.79f, 0.2f, -1.53f, 0.53f, -2.2f); close()
        }
    }

    val PushPin: ImageVector by lazy {
        materialVector("PushPin") {
            moveTo(16f, 9f); verticalLineTo(4f); horizontalLineToRelative(1f); curveToRelative(0.55f, 0f, 1f, -0.45f, 1f, -1f)
            reflectiveCurveToRelative(-0.45f, -1f, -1f, -1f); horizontalLineTo(7f); curveToRelative(-0.55f, 0f, -1f, 0.45f, -1f, 1f)
            reflectiveCurveToRelative(0.45f, 1f, 1f, 1f); horizontalLineToRelative(1f); verticalLineToRelative(5f)
            curveToRelative(0f, 1.66f, -1.34f, 3f, -3f, 3f); verticalLineToRelative(2f); horizontalLineToRelative(5.97f)
            verticalLineToRelative(7f); lineToRelative(1f, 1f); lineToRelative(1f, -1f); verticalLineToRelative(-7f)
            horizontalLineTo(19f); verticalLineToRelative(-2f); curveToRelative(-1.66f, 0f, -3f, -1.34f, -3f, -3f); close()
        }
    }

    val ListAlt: ImageVector by lazy {
        materialVector("ListAlt") {
            moveTo(19f, 5f); verticalLineToRelative(14f); horizontalLineTo(5f); verticalLineTo(5f); horizontalLineToRelative(14f)
            moveTo(19f, 3f); horizontalLineTo(5f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(14f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(14f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(5f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
            moveTo(11f, 7f); horizontalLineToRelative(6f); verticalLineToRelative(2f); horizontalLineToRelative(-6f); verticalLineTo(7f); close()
            moveTo(11f, 11f); horizontalLineToRelative(6f); verticalLineToRelative(2f); horizontalLineToRelative(-6f); verticalLineToRelative(-2f); close()
            moveTo(11f, 15f); horizontalLineToRelative(6f); verticalLineToRelative(2f); horizontalLineToRelative(-6f); verticalLineToRelative(-2f); close()
            moveTo(7f, 7f); horizontalLineToRelative(2f); verticalLineToRelative(2f); horizontalLineTo(7f); verticalLineTo(7f); close()
            moveTo(7f, 11f); horizontalLineToRelative(2f); verticalLineToRelative(2f); horizontalLineTo(7f); verticalLineToRelative(-2f); close()
            moveTo(7f, 15f); horizontalLineToRelative(2f); verticalLineToRelative(2f); horizontalLineTo(7f); verticalLineToRelative(-2f); close()
        }
    }

    val History: ImageVector by lazy {
        materialVector("History") {
            moveTo(13f, 3f); curveToRelative(-4.97f, 0f, -9f, 4.03f, -9f, 9f); horizontalLineTo(1f); lineToRelative(3.89f, 3.89f)
            lineToRelative(0.07f, 0.14f); lineTo(9f, 12f); horizontalLineTo(6f); curveToRelative(0f, -3.87f, 3.13f, -7f, 7f, -7f)
            reflectiveCurveToRelative(7f, 3.13f, 7f, 7f); reflectiveCurveToRelative(-3.13f, 7f, -7f, 7f)
            curveToRelative(-1.93f, 0f, -3.68f, -0.79f, -4.94f, -2.06f); lineToRelative(-1.42f, 1.42f)
            curveTo(8.27f, 19.99f, 10.51f, 21f, 13f, 21f); curveToRelative(4.97f, 0f, 9f, -4.03f, 9f, -9f)
            reflectiveCurveToRelative(-4.03f, -9f, -9f, -9f); close()
            moveTo(12f, 8f); verticalLineToRelative(5f); lineToRelative(4.28f, 2.54f); lineToRelative(0.72f, -1.21f)
            lineToRelative(-3.5f, -2.08f); verticalLineTo(8f); horizontalLineTo(12f); close()
        }
    }

    val PictureInPicture: ImageVector by lazy {
        materialVector("PictureInPicture") {
            moveTo(19f, 11f); horizontalLineToRelative(-8f); verticalLineToRelative(6f); horizontalLineToRelative(8f); verticalLineToRelative(-6f); close()
            moveTo(23f, 19f); verticalLineTo(4.98f); curveTo(23f, 3.88f, 22.1f, 3f, 21f, 3f); horizontalLineTo(3f)
            curveToRelative(-1.1f, 0f, -2f, 0.88f, -2f, 1.98f); verticalLineTo(19f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(18f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); close()
            moveTo(21f, 19.02f); horizontalLineTo(3f); verticalLineTo(4.97f); horizontalLineToRelative(18f); verticalLineToRelative(14.05f); close()
        }
    }
}
