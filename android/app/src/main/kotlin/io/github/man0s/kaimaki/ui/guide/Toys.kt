package io.github.man0s.kaimaki.ui.guide

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.man0s.kaimaki.R
import io.github.man0s.kaimaki.domain.Roast
import io.github.man0s.kaimaki.domain.profile
import io.github.man0s.kaimaki.scenes.BeanScene
import io.github.man0s.kaimaki.scenes.CupPainter
import io.github.man0s.kaimaki.scenes.GRIND
import io.github.man0s.kaimaki.scenes.PUCK
import io.github.man0s.kaimaki.scenes.SceneCanvas
import io.github.man0s.kaimaki.scenes.SliderScene
import io.github.man0s.kaimaki.ui.common.fullName
import io.github.man0s.kaimaki.ui.common.label
import io.github.man0s.kaimaki.ui.common.ltr
import io.github.man0s.kaimaki.ui.common.ratio
import io.github.man0s.kaimaki.ui.common.text
import io.github.man0s.kaimaki.ui.component.Choice
import io.github.man0s.kaimaki.ui.component.Muted
import io.github.man0s.kaimaki.ui.component.QuietButton
import io.github.man0s.kaimaki.ui.component.ToySlider
import io.github.man0s.kaimaki.ui.review.finger
import io.github.man0s.kaimaki.ui.theme.card
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt

/** What a toy shows: the outcome, and a number next to it */
@Composable
private fun Outcome(verdict: String, detail: String? = null) {
    FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
        Text(verdict, style = MaterialTheme.typography.titleLarge)
        if (detail != null) Muted(detail)
    }
}

private enum class Tool { STIR, MILK }

/** A cup from above. Stir it, or pour milk into it. */
@Composable
fun CupToy() {
    val painter = remember { CupPainter() }
    var tool by rememberSaveable { mutableStateOf(Tool.STIR) }
    val now by rememberUpdatedState(tool)
    val label = stringResource(R.string.guide_cup)
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
        Box(Modifier.widthIn(max = 336.dp).fillMaxWidth().aspectRatio(1f)) {
            Box(
                Modifier.align(
                    Alignment.BottomEnd
                ).padding(end = 4.dp, bottom = 32.dp).fillMaxWidth(0.34f).aspectRatio(2.8f).rotate(42f).shadow(8.dp, CircleShape)
                    .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFC6CDD2))), CircleShape)
            )
            Box(
                Modifier.fillMaxSize(
                    0.92f
                ).shadow(
                    18.dp,
                    CircleShape
                ).background(Brush.linearGradient(listOf(Color.White, Color(0xFFD5DBDF))), CircleShape).padding(14.dp)
            ) {
                SceneCanvas(
                    painter,
                    Modifier.fillMaxSize().clip(CircleShape).background(
                        Brush.radialGradient(
                            0.4f to Color(0xFFCF924C),
                            1f to Color(0xFF6B3A1B)
                        )
                    )
                        .semantics { contentDescription = label }.pointerInput(Unit) {
                            var last = 0L
                            finger(grab = true, { if (!it) painter.stopPouring() }) { at, way ->
                                val x = at.x / size.width
                                val y = 1 - at.y / size.height
                                val time = System.nanoTime()
                                val dt = ((time - last) / 1e9f).coerceIn(0.008f, 0.1f)
                                last = time
                                val strength = if (now == Tool.STIR) 0.45f else 0.12f
                                if (way != Offset.Zero) {
                                    val push = way * (strength / dt)
                                    painter.push(
                                        x,
                                        y,
                                        (push.x / size.width).coerceIn(-1.6f, 1.6f),
                                        (-push.y / size.height).coerceIn(-1.6f, 1.6f)
                                    )
                                }
                                if (now == Tool.MILK) painter.pourAt(x, y)
                            }
                        },
                    opaque = false
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Choice(
                listOf(Tool.STIR to stringResource(R.string.guide_stir), Tool.MILK to stringResource(R.string.guide_milk)),
                tool,
                { tool = it },
                Modifier.weight(1f),
                label = stringResource(R.string.guide_tool)
            )
            QuietButton(stringResource(R.string.guide_new_cup), painter::reset)
        }
    }
}

/** Must match flow() in src/gl/puck.frag. The average is always 1, which is the point. */
private fun flow(x: Float, uneven: Float) =
    1 - 0.62f * uneven + uneven * 3.33f * listOf(0.23f, 0.58f, 0.81f).sumOf { exp(-((x - it) / 0.035f).pow(2)).toDouble() }.toFloat()

/** Water in a clumpy puck finds shortcuts */
@Composable
fun PuckToy() {
    var uneven by rememberSaveable { mutableFloatStateOf(0.85f) }
    val scene = remember { SliderScene(PUCK, "uneven", uneven) }
    scene.value = uneven
    val flows = List(200) { flow((it + 0.5f) / 200, uneven) }
    val sour = flows.count { it < 0.65f } / 200f
    val bitter = flows.count { it > 1.6f } / 200f
    val verdict = stringResource(
        if (sour >
            0.4f
        ) {
            R.string.guide_both
        } else if (bitter > 0.05f) {
            R.string.guide_harsh
        } else {
            R.string.guide_sweet
        }
    )
    Picture(scene, "${stringResource(R.string.guide_puck_alt)}. $verdict", 240)
    ToySlider(uneven, {
        uneven = it
    }, stringResource(R.string.guide_prep), stringResource(R.string.guide_even), stringResource(R.string.guide_clumpy), verdict)
    Row(Modifier.fillMaxWidth().height(14.dp).clip(CircleShape)) {
        for ((part, color) in listOf(sour to 0xFFE3CC6B, 1 - sour - bitter to 0xFFC27533, bitter to 0xFF26120A)) {
            if (part > 0) Box(Modifier.weight(part).fillMaxSize().background(Color(color)))
        }
    }
    Outcome(verdict, stringResource(R.string.guide_puck_shot))
}

@Composable
private fun Picture(scene: SliderScene, label: String, height: Int, opaque: Boolean = scene.opaque) = SceneCanvas(
    scene,
    Modifier.fillMaxWidth().height(height.dp).clip(MaterialTheme.shapes.large).semantics { contentDescription = label },
    opaque
)

/** Finer grounds slow the water down */
@Composable
fun GrindToy() {
    var fine by rememberSaveable { mutableFloatStateOf(0.25f) }
    val scene = remember { SliderScene(GRIND, "fine", fine, opaque = true) }
    scene.value = fine
    val seconds = (11 * exp(fine * 1.75f)).roundToInt()
    val verdict = stringResource(
        when {
            seconds < 20 -> R.string.guide_too_fast
            seconds < 24 -> R.string.guide_nearly
            seconds <= 34 -> R.string.guide_window
            seconds <= 45 -> R.string.guide_slow
            else -> R.string.guide_clogged
        }
    )
    val about = stringResource(R.string.guide_about, "$seconds")
    Picture(scene, "${stringResource(R.string.guide_grind_alt)}. $verdict", 208)
    ToySlider(fine, {
        fine = it
    }, stringResource(R.string.guide_grind), stringResource(R.string.guide_coarse), stringResource(R.string.guide_fine), "$verdict, $about")
    Outcome(verdict, about)
}

/** A drawing on a white card. Its units are those of [width] by [height], and it is never mirrored. */
@Composable
private fun Drawing(width: Float, height: Float, label: String, draw: DrawScope.(TextMeasurer, TextStyle) -> Unit) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurface)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Canvas(
            Modifier.fillMaxWidth().aspectRatio(width / height).clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.card)
                .semantics { contentDescription = label }
        ) { draw(measurer, style) }
    }
}

private class Curve(val name: String, val color: Color, val labelAt: Float, val height: (Float) -> Float)

/** What each gram adds to the cup */
@Composable
fun StopToy() {
    var stop by rememberSaveable { mutableFloatStateOf(48f) }
    val curves = listOf(
        Curve(stringResource(R.string.map_sour), Color(0xFFD9B92E), 5f) { exp(-it / 13) },
        Curve(stringResource(R.string.guide_sweetness), Color(0xFFD07A30), 21f) { 0.85f * exp(-((it - 21) / 14).pow(2)) },
        Curve(stringResource(R.string.map_bitter), Color(0xFFB8623C), 52f) { 0.8f * (1 - exp(-(it / 42).pow(3))) }
    )
    val verdict = stringResource(
        if (stop <
            27
        ) {
            R.string.guide_sour_heavy
        } else if (stop <= 41) {
            R.string.guide_balanced
        } else {
            R.string.guide_thin_bitter
        }
    )
    val accent = MaterialTheme.colorScheme.primary
    Drawing(320f, 160f, "${stringResource(R.string.guide_stop_alt)}. $verdict") { measurer, style ->
        fun x(grams: Float) = grams / 60 * size.width
        fun y(value: Float) = size.height * (0.96f - value * 0.78f)
        for (curve in curves) {
            val line = Path().apply {
                for (g in 0..60) {
                    if (g == 0) {
                        moveTo(x(0f), y(curve.height(0f)))
                    } else {
                        lineTo(x(g.toFloat()), y(curve.height(g.toFloat())))
                    }
                }
            }
            val area = Path().apply {
                addPath(line)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(line, curve.color.copy(alpha = 0.35f), style = Stroke(2.dp.toPx()))
            clipRect(right = x(stop)) {
                drawPath(area, curve.color.copy(alpha = 0.3f))
                drawPath(line, curve.color, style = Stroke(4.dp.toPx()))
            }
            val text = measurer.measure(curve.name, style)
            val left = (
                x(curve.labelAt) - if (curve.labelAt <
                    10
                ) {
                    0f
                } else {
                    text.size.width / 2f
                }
                ).coerceIn(4f, size.width - text.size.width - 4f)
            drawText(text, topLeft = Offset(left, (y(curve.height(curve.labelAt)) - text.size.height - 6.dp.toPx()).coerceAtLeast(2f)))
        }
        drawLine(accent, Offset(x(stop), 0f), Offset(x(stop), size.height), 3.dp.toPx())
    }
    ToySlider(
        stop,
        { stop = it.roundToInt().toFloat() },
        stringResource(R.string.guide_stop_at),
        "0 g",
        "60 g",
        "${stop.toInt()} g, $verdict",
        range = 5f..60f
    )
    Outcome(verdict, stringResource(R.string.guide_stopped, "${stop.toInt()}"))
}

/** Crema is mostly gas, so millilitres say little. */
@Composable
fun GlassToy() {
    var days by rememberSaveable { mutableFloatStateOf(4f) }
    val foam = 0.08f + 0.55f * exp(-days / 14)
    val weight = (30 * (1 - foam) + 30 * foam * 0.2f).roundToInt()
    val age = days.toInt()
    val after = pluralStringResource(R.plurals.guide_after, age, "$age")
    val colors = MaterialTheme.colorScheme
    Drawing(320f, 190f, stringResource(R.string.guide_glass_alt, "$weight")) { measurer, style ->
        val unit = size.width / 320
        val scaleText = measurer.measure("$weight g", style.copy(fontSize = 18.sp, color = colors.inverseOnSurface))
        val lineText = measurer.measure("30 ml", style)
        scale(unit, Offset.Zero) {
            val glass = Path().apply {
                moveTo(96f, 20f)
                lineTo(224f, 20f)
                lineTo(212f, 140f)
                quadraticTo(210f, 150f, 200f, 150f)
                lineTo(120f, 150f)
                quadraticTo(110f, 150f, 108f, 140f)
                close()
            }
            val top = 34f
            val line = top + 112 * foam
            clipPath(glass) {
                drawRect(
                    Brush.verticalGradient(0f to Color(0xFF7A4020), 0.4f to Color(0xFF2E140A), startY = line, endY = 150f),
                    Offset(90f, line),
                    Size(140f, 130f)
                )
                drawRect(Color(0xFFCF924C), Offset(90f, top), Size(140f, line - top))
                for (i in 0 until 46) {
                    val spot = Offset(100 + i * 0.754878f % 1 * 120, top + i * 0.56984f % 1 * (line - top))
                    drawCircle(Color(0xFFF0C48A), 1.5f + i * 7 % 5 * 0.7f, spot, 0.6f)
                }
            }
            drawPath(glass, colors.onSurfaceVariant, style = Stroke(3f))
            drawLine(colors.onSurface, Offset(226f, top), Offset(244f, top), 2f, StrokeCap.Round)
            drawRoundRect(colors.inverseSurface, Offset(70f, 154f), Size(180f, 30f), CornerRadius(8f))
        }
        drawText(lineText, topLeft = Offset(250 * unit, 34 * unit - lineText.size.height / 2))
        drawText(scaleText, topLeft = Offset(160 * unit - scaleText.size.width / 2, 169 * unit - scaleText.size.height / 2))
    }
    ToySlider(
        days,
        {
            days = it.roundToInt().toFloat()
        },
        stringResource(R.string.guide_days),
        stringResource(R.string.guide_fresh),
        stringResource(R.string.guide_old),
        "$after, $weight g",
        range = 2f..40f
    )
    Outcome(stringResource(R.string.guide_same_line, "$weight"), after)
}

/** A bean you can turn, and where to start with its roast */
@Composable
fun BeanToy() {
    var amount by rememberSaveable { mutableFloatStateOf(0.5f) }
    val scene = remember { BeanScene() }
    scene.roast = amount
    val roast = if (amount < 0.34f) {
        Roast.LIGHT
    } else if (amount < 0.67f) {
        Roast.MEDIUM
    } else {
        Roast.DARK
    }
    val name = stringResource(roast.fullName)
    val label = "${stringResource(R.string.guide_bean_alt)}. $name"
    SceneCanvas(
        scene,
        Modifier.fillMaxWidth().height(256.dp).semantics { contentDescription = label }.pointerInput(Unit) {
            finger(grab = false, { scene.turn.held = it }) { _, way ->
                scene.turn.by(-way.x.toDp().value, 0.012f, 0.5f)
                scene.turn.pitch = (scene.turn.pitch - way.y.toDp().value * 0.012f).coerceIn(-1.4f, 1.4f)
            }
        },
        opaque = false
    )
    ToySlider(amount, {
        amount = it
    }, stringResource(R.string.guide_roast), stringResource(Roast.LIGHT.label), stringResource(Roast.DARK.label), name)
    Outcome(name)
    val (ratio, warmth, time, rest) = roast.profile
    val facts = listOf(
        stringResource(R.string.guide_ratio) to ratio(ratio.second),
        stringResource(R.string.time) to ltr("${time.first.text}–${time.second.text} s"),
        stringResource(R.string.water) to ltr("${warmth.second.text} °C"),
        stringResource(R.string.guide_best_age) to stringResource(R.string.guide_days_range, "${rest.first}", "${rest.second}")
    )
    Column {
        for ((fact, value) in facts) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.SpaceBetween) {
                Muted(fact)
                Text(value, style = MaterialTheme.typography.titleSmall)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}
