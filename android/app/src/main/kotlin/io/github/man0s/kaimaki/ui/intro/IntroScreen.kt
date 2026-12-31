package io.github.man0s.kaimaki.ui.intro

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import io.github.man0s.kaimaki.R
import io.github.man0s.kaimaki.scenes.Engine
import io.github.man0s.kaimaki.scenes.GLASS
import io.github.man0s.kaimaki.scenes.Motion
import io.github.man0s.kaimaki.ui.component.Lettering
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/** Seconds. The long intro writes the name first, the short one only opens. */
private const val WRITTEN = 2.1f
private const val SHORT = 0.12f
private const val OPENING = 0.85f

/** Nobody waits longer than this for the graphics. */
private const val PATIENCE = 2f

private val Soft = CubicBezierEasing(0.3f, 0f, 0.1f, 1f)
private val Spring = Easing { t -> 1 + 2.4f * (t - 1) * (t - 1) * (t - 1) + 1.4f * (t - 1) * (t - 1) }

/** How far something is that starts at [from] and takes [length] seconds, 0 to 1 */
private fun Float.part(from: Float, length: Float, easing: Easing = Soft) = easing.transform(((this - from) / length).coerceIn(0f, 1f))

/**
 * Takes over from the splash screen without a seam: the pot moves aside, the name is written next to it,
 * and then foam rises out of the pot and opens onto the app, which has been getting ready underneath.
 * A tap goes straight in.
 */
@Composable
fun IntroScreen(long: Boolean, onDone: () -> Unit) {
    val done by rememberUpdatedState(onDone)
    var time by remember { mutableFloatStateOf(0f) }
    var opening by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    var hurry by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (Motion.calm) return@LaunchedEffect done()
        val earliest = if (long) WRITTEN else SHORT
        var last = withFrameNanos { it }
        while (time < opening + OPENING) {
            withFrameNanos {
                // A frame that took long must not skip a part of it.
                time += ((it - last) / 1e9f).coerceAtMost(0.034f)
                last = it
            }
            val ready = Engine.isReady(GLASS) || time > earliest + PATIENCE
            if (opening == Float.MAX_VALUE && ready && (time > earliest || hurry)) opening = time
        }
        done()
    }

    val colors = MaterialTheme.colorScheme
    val lettering = remember { Lettering() }
    val letters = remember { lettering.letters() }
    val shapes = remember { Array(3) { Path() } }
    val measurer = rememberTextMeasurer()
    val tagline = stringResource(R.string.tagline)
    val style = MaterialTheme.typography.titleMedium.copy(color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
    var words by remember { mutableStateOf<TextLayoutResult?>(null) }
    Canvas(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { hurry = true } }) {
        val text =
            words
                ?: measurer.measure(tagline, style, constraints = Constraints(maxWidth = (size.width * 0.84f).toInt())).also { words = it }
        val move = if (long) time.part(0.15f, 0.65f) else 0f

        // The mark, from the middle of the splash screen to its place in front of the name
        val unit = min(size.width * 0.74f, 360.dp.toPx()) / 882
        val origin = Offset((size.width - 882 * unit) / 2 + 200 * unit, size.height / 2 + 60 * unit)
        val mark = lerp(1.0543.dp.toPx(), 1.9f * unit, move)
        val corner = lerp(center - Offset(53f, 52.5f) * 1.0543.dp.toPx(), origin + Offset(-212f, -171f) * unit, move)
        val foam = corner + Offset(41f, 30f) * mark

        val open = time.part(opening, OPENING, CubicBezierEasing(0.5f, 0f, 0.6f, 1f))
        val far = hypot(maxOf(foam.x, size.width - foam.x), maxOf(foam.y, size.height - foam.y)) * 1.12f
        val (cover, rim, hole) = shapes
        hole.foam(foam, far * ((open - 0.12f) / 0.88f).coerceAtLeast(0f), time)
        rim.foam(foam, far * open.coerceAtLeast(0f) * 1.25f, -time)
        cover.rewind()
        cover.addRect(Rect(Offset.Zero, size))
        // What the hole leaves over
        cover.op(cover, hole, PathOperation.Difference)
        drawPath(cover, colors.background)

        if (open < 0.35f) {
            translate(corner.x, corner.y) { scale(mark, Offset.Zero) { pot(lettering, colors) } }
            if (long) {
                translate(origin.x, origin.y) { scale(unit, Offset.Zero) { name(letters, time, colors) } }
                val shown = time.part(1.15f, 0.5f)
                drawText(
                    text,
                    alpha = shown,
                    topLeft = Offset(
                        (size.width - text.size.width) / 2,
                        origin.y + 44 * unit + 12.dp.toPx() * (2 - shown)
                    )
                )
            }
        }
        if (open > 0) {
            rim.op(rim, hole, PathOperation.Difference)
            drawPath(rim, colors.primary)
        }
    }
}

private fun DrawScope.pot(lettering: Lettering, colors: ColorScheme) {
    drawPath(lettering.foam, colors.primary)
    drawPath(lettering.pot, colors.onSurface)
    drawLine(colors.onSurface, Offset(66f, 47f), Offset(94f, 33f), 8f, StrokeCap.Round)
}

/** The letters come up one after the other, and the dots drop onto them. */
private fun DrawScope.name(letters: List<Path>, time: Float, colors: ColorScheme) {
    letters.forEachIndexed { i, letter ->
        val up = time.part(0.42f + i * 0.065f, 0.5f, Spring)
        if (time > 0.42f + i * 0.065f) translate(top = 90 * (1 - up)) { drawPath(letter, colors.onSurface, alpha = up.coerceIn(0f, 1f)) }
    }
    for ((x, from) in listOf(241f to 0.95f, 664.5f to 1.1f)) {
        val down = time.part(from, 0.45f, Spring)
        if (time > from) drawCircle(colors.primary, 17.8f, Offset(x, -134 - 130 * (1 - down)), down.coerceIn(0f, 1f))
    }
}

/** A round patch with a soft, uneven edge */
private fun Path.foam(middle: Offset, radius: Float, time: Float) {
    rewind()
    if (radius <= 0) return
    val points = 180
    for (i in 0..points) {
        val a = 2 * PI.toFloat() * i / points
        val r = radius * (1 + 0.045f * sin(3 * a + time * 3) + 0.022f * sin(5 * a - time * 4))
        val x = middle.x + r * cos(a)
        val y = middle.y + r * sin(a)
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** The word in its letters, from left to right. A piece that overlaps another one is a hole in it. */
private fun Lettering.letters(): List<Path> = pieces.sortedBy { it.getBounds().left }.fold(mutableListOf()) { letters, piece ->
    val before = letters.lastOrNull()
    if (before != null && piece.getBounds().left < before.getBounds().right) {
        before.addPath(piece)
    } else {
        letters += Path().apply {
            fillType = PathFillType.EvenOdd
            addPath(piece)
        }
    }
    letters
}
