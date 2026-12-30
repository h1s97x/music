package com.zenkit.music.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke

enum class MusicGlyph {
    Play,
    Pause,
    Next,
    Previous,
    Shuffle,
    Repeat,
    RepeatOne,
    Queue,
    Back,
    ChevronDown,
    Search,
    Close,
    Refresh,
    Sort,
    Check,
    Folder,
    MusicNote,
    ArrowUp,
    ArrowDown,
    Timer,
    Equalizer,
    Plus,
    Trash,
    Pencil,
    Playlist,
    Lyrics,
    Image,
    Heart,
    HeartFilled,
}

@Composable
fun MusicIcon(
    glyph: MusicGlyph,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = size.minDimension
        val stroke = Stroke(width = s * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(x: Float, y: Float) = Offset(w * x, h * y)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(tint, p(x1, y1), p(x2, y2), strokeWidth = stroke.width, cap = StrokeCap.Round)

        fun polyline(vararg pts: Pair<Float, Float>) {
            val path = Path().apply {
                moveTo(w * pts.first().first, h * pts.first().second)
                for (i in 1 until pts.size) lineTo(w * pts[i].first, h * pts[i].second)
            }
            drawPath(path, tint, style = stroke)
        }

        fun triangle(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
            val path = Path().apply {
                moveTo(w * x1, h * y1)
                lineTo(w * x2, h * y2)
                lineTo(w * x3, h * y3)
                close()
            }
            drawPath(path, tint)
            // Stroking the same filled path with a round join softens the corners so filled glyphs match the line icons.
            drawPath(path, tint, style = Stroke(width = s * 0.075f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        when (glyph) {
            MusicGlyph.Play -> triangle(0.28f, 0.18f, 0.82f, 0.5f, 0.28f, 0.82f)
            MusicGlyph.Pause -> {
                drawRoundRect(tint, p(0.26f, 0.2f), Size(w * 0.17f, h * 0.6f), CornerRadius(w * 0.06f))
                drawRoundRect(tint, p(0.57f, 0.2f), Size(w * 0.17f, h * 0.6f), CornerRadius(w * 0.06f))
            }
            MusicGlyph.Next -> {
                triangle(0.2f, 0.2f, 0.62f, 0.5f, 0.2f, 0.8f)
                drawRoundRect(tint, p(0.68f, 0.2f), Size(w * 0.12f, h * 0.6f), CornerRadius(w * 0.05f))
            }
            MusicGlyph.Previous -> {
                triangle(0.8f, 0.2f, 0.38f, 0.5f, 0.8f, 0.8f)
                drawRoundRect(tint, p(0.2f, 0.2f), Size(w * 0.12f, h * 0.6f), CornerRadius(w * 0.05f))
            }
            MusicGlyph.Shuffle -> {
                polyline(0.12f to 0.28f, 0.3f to 0.28f, 0.44f to 0.42f)
                polyline(0.56f to 0.58f, 0.7f to 0.72f, 0.86f to 0.72f)
                polyline(0.74f to 0.58f, 0.88f to 0.72f, 0.74f to 0.86f)
                polyline(0.12f to 0.72f, 0.3f to 0.72f, 0.44f to 0.58f)
                polyline(0.56f to 0.42f, 0.7f to 0.28f, 0.86f to 0.28f)
                polyline(0.74f to 0.14f, 0.88f to 0.28f, 0.74f to 0.42f)
            }
            MusicGlyph.Repeat, MusicGlyph.RepeatOne -> {
                val top = Path().apply {
                    moveTo(w * 0.24f, h * 0.26f)
                    lineTo(w * 0.72f, h * 0.26f)
                    quadraticTo(w * 0.88f, h * 0.26f, w * 0.88f, h * 0.42f)
                    lineTo(w * 0.88f, h * 0.46f)
                }
                val bottom = Path().apply {
                    moveTo(w * 0.76f, h * 0.74f)
                    lineTo(w * 0.28f, h * 0.74f)
                    quadraticTo(w * 0.12f, h * 0.74f, w * 0.12f, h * 0.58f)
                    lineTo(w * 0.12f, h * 0.54f)
                }
                drawPath(top, tint, style = stroke)
                drawPath(bottom, tint, style = stroke)
                polyline(0.36f to 0.14f, 0.24f to 0.26f, 0.36f to 0.38f)
                polyline(0.64f to 0.62f, 0.76f to 0.74f, 0.64f to 0.86f)
                if (glyph == MusicGlyph.RepeatOne) {
                    val digit = Path().apply {
                        moveTo(w * 0.44f, h * 0.4f)
                        lineTo(w * 0.52f, h * 0.34f)
                        lineTo(w * 0.52f, h * 0.62f)
                    }
                    drawPath(digit, tint, style = stroke)
                }
            }
            MusicGlyph.Queue -> {
                polyline(0.14f to 0.24f, 0.72f to 0.24f)
                polyline(0.14f to 0.5f, 0.72f to 0.5f)
                polyline(0.14f to 0.76f, 0.54f to 0.76f)
                triangle(0.72f, 0.6f, 0.72f, 0.92f, 0.94f, 0.76f)
            }
            MusicGlyph.Back -> polyline(0.62f to 0.16f, 0.28f to 0.5f, 0.62f to 0.84f)
            MusicGlyph.ChevronDown -> polyline(0.16f to 0.36f, 0.5f to 0.7f, 0.84f to 0.36f)
            MusicGlyph.Search -> {
                drawCircle(tint, radius = s * 0.27f, center = p(0.44f, 0.44f), style = stroke)
                line(0.65f, 0.65f, 0.86f, 0.86f)
            }
            MusicGlyph.Close -> {
                line(0.22f, 0.22f, 0.78f, 0.78f)
                line(0.78f, 0.22f, 0.22f, 0.78f)
            }
            MusicGlyph.Refresh -> {
                drawArc(
                    color = tint,
                    startAngle = -50f,
                    sweepAngle = 300f,
                    useCenter = false,
                    topLeft = p(0.18f, 0.18f),
                    size = Size(w * 0.64f, h * 0.64f),
                    style = stroke,
                )
                triangle(0.62f, 0.08f, 0.86f, 0.2f, 0.64f, 0.36f)
            }
            MusicGlyph.Sort -> {
                polyline(0.14f to 0.24f, 0.86f to 0.24f)
                polyline(0.14f to 0.5f, 0.62f to 0.5f)
                polyline(0.14f to 0.76f, 0.4f to 0.76f)
                polyline(0.76f to 0.4f, 0.76f to 0.84f)
                polyline(0.62f to 0.7f, 0.76f to 0.84f, 0.9f to 0.7f)
            }
            MusicGlyph.Check -> polyline(0.2f to 0.54f, 0.42f to 0.74f, 0.82f to 0.28f)
            MusicGlyph.Folder -> {
                val path = Path().apply {
                    moveTo(w * 0.12f, h * 0.3f)
                    lineTo(w * 0.4f, h * 0.3f)
                    lineTo(w * 0.5f, h * 0.4f)
                    lineTo(w * 0.88f, h * 0.4f)
                    lineTo(w * 0.88f, h * 0.78f)
                    lineTo(w * 0.12f, h * 0.78f)
                    close()
                }
                drawPath(path, tint, style = stroke)
            }
            MusicGlyph.MusicNote -> {
                drawCircle(tint, radius = s * 0.125f, center = p(0.28f, 0.74f))
                drawCircle(tint, radius = s * 0.125f, center = p(0.74f, 0.66f))
                line(0.21f, 0.74f, 0.21f, 0.3f)
                line(0.85f, 0.66f, 0.85f, 0.22f)
                val beam = Path().apply {
                    moveTo(w * 0.21f, h * 0.3f)
                    lineTo(w * 0.85f, h * 0.22f)
                    lineTo(w * 0.85f, h * 0.36f)
                    lineTo(w * 0.21f, h * 0.44f)
                    close()
                }
                drawPath(beam, tint)
            }
            MusicGlyph.ArrowUp -> {
                line(0.5f, 0.26f, 0.5f, 0.8f)
                polyline(0.28f to 0.48f, 0.5f to 0.26f, 0.72f to 0.48f)
            }
            MusicGlyph.ArrowDown -> {
                line(0.5f, 0.2f, 0.5f, 0.74f)
                polyline(0.28f to 0.52f, 0.5f to 0.74f, 0.72f to 0.52f)
            }
            MusicGlyph.Timer -> {
                drawCircle(tint, radius = s * 0.33f, center = p(0.5f, 0.56f), style = stroke)
                line(0.5f, 0.56f, 0.5f, 0.37f)
                line(0.5f, 0.56f, 0.64f, 0.63f)
                line(0.38f, 0.14f, 0.62f, 0.14f)
                line(0.5f, 0.14f, 0.5f, 0.23f)
            }
            MusicGlyph.Equalizer -> {
                line(0.26f, 0.16f, 0.26f, 0.84f)
                line(0.5f, 0.16f, 0.5f, 0.84f)
                line(0.74f, 0.16f, 0.74f, 0.84f)
                drawCircle(tint, radius = s * 0.085f, center = p(0.26f, 0.34f))
                drawCircle(tint, radius = s * 0.085f, center = p(0.5f, 0.64f))
                drawCircle(tint, radius = s * 0.085f, center = p(0.74f, 0.42f))
            }
            MusicGlyph.Plus -> {
                line(0.5f, 0.2f, 0.5f, 0.8f)
                line(0.2f, 0.5f, 0.8f, 0.5f)
            }
            MusicGlyph.Trash -> {
                line(0.18f, 0.28f, 0.82f, 0.28f)
                polyline(0.38f to 0.28f, 0.4f to 0.16f, 0.6f to 0.16f, 0.62f to 0.28f)
                polyline(0.26f to 0.28f, 0.3f to 0.82f, 0.7f to 0.82f, 0.74f to 0.28f)
                line(0.44f, 0.42f, 0.44f, 0.68f)
                line(0.56f, 0.42f, 0.56f, 0.68f)
            }
            MusicGlyph.Pencil -> {
                polyline(0.2f to 0.8f, 0.24f to 0.62f, 0.68f to 0.18f, 0.82f to 0.32f, 0.38f to 0.76f, 0.2f to 0.8f)
                line(0.58f, 0.28f, 0.72f, 0.42f)
            }
            MusicGlyph.Playlist -> {
                drawCircle(tint, radius = s * 0.035f, center = p(0.2f, 0.3f))
                drawCircle(tint, radius = s * 0.035f, center = p(0.2f, 0.5f))
                drawCircle(tint, radius = s * 0.035f, center = p(0.2f, 0.7f))
                line(0.36f, 0.3f, 0.84f, 0.3f)
                line(0.36f, 0.5f, 0.84f, 0.5f)
                line(0.36f, 0.7f, 0.7f, 0.7f)
            }
            MusicGlyph.Lyrics -> {
                drawRoundRect(
                    tint,
                    p(0.1f, 0.16f),
                    Size(w * 0.8f, h * 0.68f),
                    CornerRadius(w * 0.16f),
                    style = stroke,
                )
                line(0.28f, 0.38f, 0.72f, 0.38f)
                line(0.28f, 0.5f, 0.72f, 0.5f)
                line(0.28f, 0.62f, 0.56f, 0.62f)
            }
            MusicGlyph.Image -> {
                drawRoundRect(
                    tint,
                    p(0.1f, 0.18f),
                    Size(w * 0.8f, h * 0.64f),
                    CornerRadius(w * 0.14f),
                    style = stroke,
                )
                drawCircle(tint, radius = s * 0.065f, center = p(0.34f, 0.38f))
                polyline(0.2f to 0.72f, 0.42f to 0.52f, 0.58f to 0.66f, 0.7f to 0.56f, 0.84f to 0.68f)
            }
            MusicGlyph.Heart, MusicGlyph.HeartFilled -> {
                val path = Path().apply {
                    moveTo(w * 0.5f, h * 0.84f)
                    cubicTo(w * 0.14f, h * 0.6f, w * 0.1f, h * 0.32f, w * 0.29f, h * 0.22f)
                    cubicTo(w * 0.39f, h * 0.17f, w * 0.47f, h * 0.23f, w * 0.5f, h * 0.32f)
                    cubicTo(w * 0.53f, h * 0.23f, w * 0.61f, h * 0.17f, w * 0.71f, h * 0.22f)
                    cubicTo(w * 0.9f, h * 0.32f, w * 0.86f, h * 0.6f, w * 0.5f, h * 0.84f)
                    close()
                }
                if (glyph == MusicGlyph.HeartFilled) {
                    drawPath(path, tint)
                } else {
                    drawPath(path, tint, style = stroke)
                }
            }
        }
    }
}
