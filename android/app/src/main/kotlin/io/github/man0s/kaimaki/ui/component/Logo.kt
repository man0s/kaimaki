package io.github.man0s.kaimaki.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private fun shape(data: String) = PathParser().parsePathString(data).toPath()

class Lettering {
    val foam: Path = shape("M20 36a21 21 0 0 1 42 0Z")
    val pot: Path = shape("M15 43H68L61 55C75 64 76 90 62 90H21C7 90 8 64 22 55Z")
    val word: Path = shape(WORD).apply { fillType = PathFillType.EvenOdd }

    /** Every outline of the word by itself */
    val pieces: List<Path> get() = WORD.split('Z').filter { it.isNotBlank() }.map { shape(it + "Z") }
}

/** Custom lettering. Same artwork as docs/brand. */
@Composable
fun Logo(modifier: Modifier = Modifier, height: Dp = 29.dp) {
    val lettering = remember { Lettering() }
    val ink = MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.primary
    // A name reads from left to right in every language
    Canvas(modifier.height(height).aspectRatio(882f / 160f).semantics { contentDescription = "Kaimaki" }) {
        scale(size.width / 882f, Offset.Zero) {
            translate(200f, 156f) {
                translate(-212f, -171f) {
                    scale(1.9f, Offset.Zero) {
                        drawPath(lettering.foam, accent)
                        drawPath(lettering.pot, ink)
                        drawLine(ink, Offset(66f, 47f), Offset(94f, 33f), 8f, StrokeCap.Round)
                    }
                }
                drawPath(lettering.word, ink)
                drawCircle(accent, 17.8f, Offset(241f, -134f))
                drawCircle(accent, 17.8f, Offset(664.5f, -134f))
            }
        }
    }
}

private const val WORD =
    "M0 -152H27V-63.5H33A36.5 36.5 0 0 0 69.5 -100H96.5A63.5 63.5 0 0 1 72.5 -50A63.5 63.5 0 0 1 96.5 0H69.5A36.5 3" +
        "6.5 0 0 0 33 -36.5H27V0H0ZM158.5 -100H208.5V0H158.5A50 50 0 0 1 158.5 -100ZM181.5 -50A23 23 0 1 0 135.5 -50A23" +
        " 23 0 1 0 181.5 -50ZM227.5 -100H254.5V0H227.5ZM273.5 0V-100H365.0A39.5 39.5 0 0 1 404.5 -60.5V0ZM300.5 0V-60.5" +
        "A12.5 12.5 0 0 1 325.5 -60.5V0ZM352.5 0V-60.5A12.5 12.5 0 0 1 377.5 -60.5V0ZM473.5 -100H523.5V0H473.5A50 50 0 " +
        "0 1 473.5 -100ZM496.5 -50A23 23 0 1 0 450.5 -50A23 23 0 1 0 496.5 -50ZM542.5 -152H569.5V-63.5H575.5A36.5 36.5 " +
        "0 0 0 612.0 -100H639.0A63.5 63.5 0 0 1 615.0 -50A63.5 63.5 0 0 1 639.0 0H612.0A36.5 36.5 0 0 0 575.5 -36.5H569" +
        ".5V0H542.5ZM651.0 -100H678.0V0H651.0Z"
