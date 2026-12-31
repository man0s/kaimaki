package io.github.man0s.kaimaki.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.max

/** One family of icons on a grid of 24, drawn with a round pen. They are drawn and not stored, so they can move. */
class Pen(private val scope: DrawScope, private val color: Color) {
    private val stroke = Stroke(1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round)

    fun path(alpha: Float = 1f, draw: Path.() -> Unit) = scope.drawPath(Path().apply(draw), color, alpha, stroke)
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
        scope.drawLine(color, Offset(x1, y1), Offset(x2, y2), stroke.width, StrokeCap.Round)
    fun ring(x: Float, y: Float, radius: Float) = scope.drawCircle(color, radius, Offset(x, y), style = stroke)
    fun oval(x: Float, y: Float, width: Float, height: Float) = scope.drawOval(color, Offset(x, y), Size(width, height), style = stroke)
    fun turned(degrees: Float, draw: Pen.() -> Unit) = scope.rotate(degrees, Offset(12f, 12f)) { Pen(this, color).draw() }
}

/**
 * @param play 0 when at rest, 1 when chosen. What happens in between is up to the icon.
 */
@Composable
fun PenIcon(modifier: Modifier = Modifier, size: Dp = 24.dp, play: () -> Float = { 0f }, draw: Pen.(play: Float) -> Unit) {
    val color = LocalContentColor.current
    Canvas(modifier.size(size)) {
        scale(this.size.width / 24f, Offset.Zero) { Pen(this, color).draw(play()) }
    }
}

object PenIcons {
    /** The steam rises when you choose it */
    val Cup: Pen.(Float) -> Unit = { play ->
        path {
            moveTo(4.5f, 10f)
            lineTo(16.5f, 10f)
            lineTo(16.5f, 14f)
            cubicTo(16.5f, 17.6f, 14f, 20f, 10.5f, 20f)
            cubicTo(7f, 20f, 4.5f, 17.6f, 4.5f, 14f)
            close()
        }
        path {
            moveTo(16.5f, 11.5f)
            lineTo(17.7f, 11.5f)
            cubicTo(21f, 11.5f, 21f, 16.3f, 17.7f, 16.3f)
            lineTo(16f, 16.3f)
        }
        val up = lerp(1.6f, 0f, play)
        for (x in listOf(8.3f, 12.7f)) {
            path(alpha = max(0.35f, play.coerceAtMost(1f))) {
                moveTo(x, 6.6f + up)
                cubicTo(x - 1.3f, 5.3f + up, x + 1.3f, 4.4f + up, x, 3f + up)
            }
        }
    }

    /** It rolls over */
    val Bean: Pen.(Float) -> Unit = { play ->
        turned(lerp(38f, 218f, play)) {
            oval(6.3f, 3.2f, 11.4f, 17.6f)
            path {
                moveTo(12f, 3.4f)
                cubicTo(8.6f, 8.2f, 15.4f, 15.8f, 12f, 20.6f)
            }
        }
    }

    /** A page turns */
    val Book: Pen.(Float) -> Unit = { play ->
        path {
            moveTo(12f, 6.6f)
            cubicTo(9.8f, 5f, 6.6f, 4.6f, 3.5f, 5.2f)
            lineTo(3.5f, 18.4f)
            cubicTo(6.6f, 17.8f, 9.8f, 18.2f, 12f, 19.8f)
            cubicTo(14.2f, 18.2f, 17.4f, 17.8f, 20.5f, 18.4f)
            lineTo(20.5f, 5.2f)
            cubicTo(17.4f, 4.6f, 14.2f, 5f, 12f, 6.6f)
            close()
        }
        // From the right page over the middle to the left one, and it stays in the fold
        val x = lerp(20.5f, 12f, play.coerceIn(0f, 1f))
        val lift = 2.4f * 4 * play * (1 - play)
        path {
            moveTo(12f, 6.6f)
            quadraticTo((12f + x) / 2, 5.4f - lift, x, lerp(5.2f, 6.6f, play.coerceIn(0f, 1f)) - lift)
            moveTo(12f, 6.6f)
            lineTo(12f, 19.6f)
        }
    }

    /** The knobs change places */
    val Sliders: Pen.(Float) -> Unit = { play ->
        for ((y, from, to) in listOf(Triple(8f, 15.5f, 8.5f), Triple(16f, 8.5f, 15.5f))) {
            val x = lerp(from, to, play)
            line(3.5f, y, x - 2.7f, y)
            line(x + 2.7f, y, 20.5f, y)
            ring(x, y, 2.7f)
        }
    }
    val Plus: Pen.(Float) -> Unit = {
        line(6f, 12f, 18f, 12f)
        line(12f, 6f, 12f, 18f)
    }
    val Minus: Pen.(Float) -> Unit = { line(6f, 12f, 18f, 12f) }
    val Calendar: Pen.(Float) -> Unit = {
        path { addRoundRect(RoundRect(4f, 5.5f, 20f, 20f, CornerRadius(3.2f))) }
        line(4.2f, 10.3f, 19.8f, 10.3f)
        line(8.5f, 3.5f, 8.5f, 7f)
        line(15.5f, 3.5f, 15.5f, 7f)
    }
    val Close: Pen.(Float) -> Unit = {
        line(6.5f, 6.5f, 17.5f, 17.5f)
        line(17.5f, 6.5f, 6.5f, 17.5f)
    }
    val Down: Pen.(Float) -> Unit = {
        path {
            moveTo(6.5f, 9.5f)
            lineTo(12f, 15f)
            lineTo(17.5f, 9.5f)
        }
    }

    /** Points the way you read */
    @Composable
    fun forward(): Pen.(Float) -> Unit {
        val turn = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 90f else -90f
        return { turned(turn) { Down(0f) } }
    }

    /** One amount turns into the next */
    @Composable
    fun arrow(): Pen.(Float) -> Unit {
        val turn = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 180f else 0f
        return {
            turned(turn) {
                line(4f, 12f, 19.5f, 12f)
                path {
                    moveTo(14f, 6.8f)
                    lineTo(19.5f, 12f)
                    lineTo(14f, 17.2f)
                }
            }
        }
    }
}
