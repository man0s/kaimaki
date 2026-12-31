package io.github.man0s.kaimaki.ui.beans

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.man0s.kaimaki.R
import io.github.man0s.kaimaki.domain.Shot
import io.github.man0s.kaimaki.ui.common.moment
import io.github.man0s.kaimaki.ui.common.tasteWords
import io.github.man0s.kaimaki.ui.component.Muted
import io.github.man0s.kaimaki.ui.component.Subtitle
import io.github.man0s.kaimaki.ui.component.cardFrame
import io.github.man0s.kaimaki.ui.theme.card
import io.github.man0s.kaimaki.ui.theme.good
import kotlin.math.abs

private const val SHOWN = 12

/** Tasted shots, newest first. Shows how sour and bitter settle down over time. */
@Composable
fun Progress(tasted: List<Shot>, onOpen: (Shot) -> Unit) {
    val row = remember(tasted) { tasted.take(SHOWN).reversed() }
    val balanced = row.count { abs(it.taste!!.balance) <= 0.2 }
    val colors = MaterialTheme.colorScheme
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Subtitle(stringResource(R.string.progress_title))
        Text(stringResource(R.string.progress_score, "$balanced", "${row.size}"))
        Muted(stringResource(R.string.map_bitter))
        Box(Modifier.fillMaxWidth().height(176.dp).cardFrame().background(colors.card)) {
            Canvas(Modifier.fillMaxSize().padding(horizontal = 6.dp)) {
                drawRect(colors.good.copy(alpha = 0.18f), Offset(-20f, size.height * 0.416f), Size(size.width + 40f, size.height * 0.168f))
                val spots = row.mapIndexed { i, shot ->
                    val x = (i + 0.5f) / row.size
                    Offset(size.width * if (mirrored) 1 - x else x, size.height * (0.5f - shot.taste!!.balance.toFloat() * 0.42f))
                }
                val line = Path().apply { spots.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x, y) else lineTo(x, y) } }
                drawPath(line, colors.onSurfaceVariant.copy(alpha = 0.6f), style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
                spots.forEachIndexed { i, spot ->
                    val latest = i == spots.lastIndex
                    val radius = (if (latest) 7.5f else 5f).dp.toPx()
                    drawCircle(colors.card, radius + 2.dp.toPx(), spot)
                    drawCircle(if (latest) colors.primary else colors.onSurfaceVariant, radius, spot)
                }
            }
            Row(Modifier.fillMaxSize().padding(horizontal = 6.dp)) {
                for (shot in row) {
                    val words = "${moment(shot.at)}: ${tasteWords(shot.taste!!)}"
                    Box(Modifier.weight(1f).fillMaxHeight().clickable { onOpen(shot) }.semantics { contentDescription = words })
                }
            }
        }
        Muted(stringResource(R.string.map_sour))
        Muted(stringResource(R.string.progress_hint))
    }
}
