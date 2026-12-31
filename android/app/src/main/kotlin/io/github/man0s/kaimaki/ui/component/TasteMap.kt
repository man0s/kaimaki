package io.github.man0s.kaimaki.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.man0s.kaimaki.R
import io.github.man0s.kaimaki.domain.Flag
import io.github.man0s.kaimaki.domain.Shot
import io.github.man0s.kaimaki.domain.Taste
import io.github.man0s.kaimaki.ui.common.tasteWords
import io.github.man0s.kaimaki.ui.theme.card
import io.github.man0s.kaimaki.ui.theme.good
import io.github.man0s.kaimaki.ui.theme.snappy
import kotlin.math.abs
import kotlin.math.round

private const val REACH = 0.44f
private fun Taste.place() = Offset(0.5f + balance.toFloat() * REACH, 0.5f - strength.toFloat() * REACH)

/** @return -1 to 1 in steps of 0.05 */
private fun part(at: Float) = round(((at - 0.5f) / REACH).coerceIn(-1f, 1f) * 20) / 20.0

/** Sour to bitter, thin to strong. Without [onChange] it shows where [shots], newest first, were. */
@Composable
fun TasteMap(value: Taste?, onChange: ((Taste) -> Unit)?, shots: List<Shot> = emptyList()) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.red < 0.5f
    // Sour and bitter at once has no place on the map.
    val past = remember(shots) { shots.filter { it.taste != null && Flag.BOTH !in it.flags }.take(12) }
    var held by remember { mutableStateOf(false) }
    val spot by animateOffsetAsState((value ?: Taste(0.0, 0.0)).place(), if (held) snap() else snappy(), label = "spot")
    val grow by animateFloatAsState(if (held) 1.25f else 1f, snappy(), label = "grow")
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
        // Sour stays on the left, or the map would change with the language
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(
                Modifier.widthIn(max = 296.dp).fillMaxWidth().aspectRatio(1f).cardFrame().background(colors.card).then(
                    if (onChange != null) {
                        Modifier.touch(onChange) { held = it }
                    } else {
                        Modifier
                    }
                )
            ) {
                val sour = if (dark) Color(0xFF35361C) else Color(0xFFF2EFC4)
                val bitter = if (dark) Color(0xFF3C261C) else Color(0xFFEAD6CA)
                Canvas(Modifier.fillMaxSize()) {
                    val wide = size.width
                    drawRect(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(sour, colors.card, bitter)))
                    val line = colors.outlineVariant
                    drawLine(line, Offset(wide * 0.5f, wide * 0.12f), Offset(wide * 0.5f, wide * 0.88f), 1.dp.toPx())
                    drawLine(line, Offset(wide * 0.15f, wide * 0.5f), Offset(wide * 0.85f, wide * 0.5f), 1.dp.toPx())
                    drawCircle(colors.good.copy(alpha = 0.16f), wide * 0.12f)
                    drawCircle(colors.good, wide * 0.12f, style = Stroke(2.dp.toPx()))
                    for (i in past.indices.reversed()) {
                        val newest = i == 0 && onChange == null
                        val at = past[i].taste!!.place() * wide
                        drawCircle(colors.card, (if (newest) 11 else 7).dp.toPx(), at)
                        drawCircle(
                            if (newest) colors.primary else colors.onSurfaceVariant.copy(alpha = 1 - i * 0.07f),
                            (if (newest) 9 else 5).dp.toPx(),
                            at
                        )
                    }
                    if (onChange != null) {
                        val at = spot * wide
                        val radius = 18.dp.toPx() * grow
                        if (value == null) {
                            drawCircle(
                                colors.onSurfaceVariant,
                                radius,
                                at,
                                style = Stroke(3.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())))
                            )
                        } else {
                            drawCircle(Color.Black.copy(alpha = 0.16f), radius * 1.08f, at + Offset(0f, 2.dp.toPx()))
                            drawCircle(colors.card, radius, at)
                            drawCircle(colors.primary, radius - 4.dp.toPx(), at)
                        }
                    }
                }
                Edge(R.string.map_strong, Alignment.TopCenter)
                Edge(R.string.map_thin, Alignment.BottomCenter)
                Edge(R.string.map_sour, Alignment.CenterStart)
                Edge(R.string.map_bitter, Alignment.CenterEnd)
                if (onChange != null) {
                    // For screen readers, which cannot use a map
                    val taste = value ?: Taste(0.0, 0.0)
                    Level(stringResource(R.string.map_sour_bitter), taste.balance, taste, Alignment.CenterStart) {
                        onChange(taste.copy(balance = it))
                    }
                    Level(stringResource(R.string.map_thin_strong), taste.strength, taste, Alignment.CenterEnd) {
                        onChange(taste.copy(strength = it))
                    }
                }
            }
        }
        if (onChange != null) {
            Text(
                if (value == null) stringResource(R.string.map_touch) else tasteWords(value),
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.titleSmall
            )
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.Edge(text: Int, at: Alignment) =
    Text(stringResource(text), Modifier.align(at).padding(12.dp).clearAndSetSemantics {}, style = MaterialTheme.typography.labelMedium)

@Composable
private fun androidx.compose.foundation.layout.BoxScope.Level(
    label: String,
    at: Double,
    taste: Taste,
    side: Alignment,
    onChange: (Double) -> Unit
) {
    val words = tasteWords(taste)
    Box(
        Modifier.align(side).fillMaxWidth(0.5f).fillMaxHeight().semantics {
            contentDescription = label
            stateDescription = words
            progressBarRangeInfo = ProgressBarRangeInfo(at.toFloat(), -1f..1f, 19)
            setProgress {
                onChange(round(it.toDouble() * 10) / 10)
                true
            }
        }
    )
}

@Composable
private fun Modifier.touch(onChange: (Taste) -> Unit, onHold: (Boolean) -> Unit): Modifier {
    val change by rememberUpdatedState(onChange)
    val haptics = LocalHapticFeedback.current
    return pointerInput(Unit) {
        var last: Taste? = null
        fun at(place: Offset) {
            val taste = Taste(part(place.x / size.width), -part(place.y / size.height))
            if (taste == last) return
            val centred = abs(taste.balance) <= 0.2 && abs(taste.strength) <= 0.25
            val before = last?.let { abs(it.balance) <= 0.2 && abs(it.strength) <= 0.25 }
            if (centred != before) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            last = taste
            change(taste)
        }
        awaitEachGesture {
            val down = awaitFirstDown()
            down.consume()
            at(down.position)
            onHold(true)
            do {
                val event = awaitPointerEvent()
                val finger = event.changes.firstOrNull { it.id == down.id } ?: break
                if (finger.positionChanged()) {
                    finger.consume()
                    at(finger.position)
                }
            } while (finger.pressed)
            onHold(false)
        }
    }
}
