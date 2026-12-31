package io.github.man0s.kaimaki.ui.review

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.man0s.kaimaki.R
import io.github.man0s.kaimaki.domain.Lever
import io.github.man0s.kaimaki.domain.Recipe
import io.github.man0s.kaimaki.scenes.BasketScene
import io.github.man0s.kaimaki.scenes.CompareGlassScene
import io.github.man0s.kaimaki.scenes.CompareGrindScene
import io.github.man0s.kaimaki.scenes.SceneCanvas
import io.github.man0s.kaimaki.scenes.Slosh
import io.github.man0s.kaimaki.ui.common.Change
import io.github.man0s.kaimaki.ui.component.SideButton
import io.github.man0s.kaimaki.ui.component.ToySlider
import kotlin.math.abs
import kotlinx.coroutines.launch

/** Follows one finger. @param grab Take every movement. Otherwise only sideways ones, so the page can still scroll. */
suspend fun PointerInputScope.finger(grab: Boolean, onHold: (Boolean) -> Unit, onMove: (at: Offset, way: Offset) -> Unit) =
    awaitEachGesture {
        val down = awaitFirstDown()
        if (grab) down.consume()
        onMove(down.position, Offset.Zero)
        onHold(true)
        var ours = grab
        var gone = Offset.Zero
        do {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (change.isConsumed) break
            val way = change.positionChange()
            gone += way
            if (!ours && abs(gone.x) > viewConfiguration.touchSlop && abs(gone.x) > abs(gone.y)) ours = true
            if (way != Offset.Zero) onMove(change.position, way)
            if (ours) change.consume()
        } while (change.pressed)
        onHold(false)
    }

private enum class Stage { STIR, TAMPING, DONE }

/** Break up the clumps with a needle, then tamp. */
@Composable
fun BasketToy() {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    var stage by remember { mutableStateOf(Stage.STIR) }
    var left by remember { mutableIntStateOf(BasketScene.COUNT) }
    val scene = remember {
        BasketScene().apply {
            onTamped = {
                scope.launch {
                    stage = Stage.DONE
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                }
            }
        }
    }
    val label = stringResource(R.string.tips_basket)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SceneCanvas(
            scene,
            Modifier.fillMaxWidth().height(272.dp).semantics { contentDescription = label }.pointerInput(Unit) {
                finger(grab = true, { scene.holding = it }) { at, _ ->
                    if (stage != Stage.STIR) return@finger
                    val now = scene.stir(at.x, at.y, size.width.toFloat(), size.height.toFloat())
                    if (now < left) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    left = now
                }
            },
            opaque = false
        )
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Text(
                stringResource(
                    when {
                        stage == Stage.DONE -> R.string.tips_level
                        stage == Stage.TAMPING -> R.string.tips_down
                        left > 0 -> R.string.tips_drag
                        else -> R.string.tips_no_clumps
                    }
                ),
                Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.titleSmall
            )
            if (stage == Stage.DONE) {
                SideButton(stringResource(R.string.tips_again), {
                    scene.again()
                    left = BasketScene.COUNT
                    stage = Stage.STIR
                })
            } else {
                SideButton(
                    if (left > 0) pluralStringResource(R.plurals.tips_left, left, "$left") else stringResource(R.string.tips_tamp),
                    {
                        stage = Stage.TAMPING
                        scene.tamp()
                    },
                    enabled = stage == Stage.STIR && left == 0
                )
            }
        }
    }
}

/** Shows this shot first, then slides to the next one by itself, unless you get there before it. */
@Composable
fun Compare(lever: Lever, from: Recipe, to: Recipe, change: Change?) {
    val grind = lever == Lever.FINER || lever == Lever.COARSER
    val compares = lever != Lever.NONE && lever != Lever.WATER
    val at = remember { Animatable(0f) }
    LaunchedEffect(Unit) { if (compares) at.animateTo(1f, tween(1100, 900, LinearEasing)) }
    val scope = rememberCoroutineScope()

    val label = stringResource(
        if (grind) {
            R.string.tips_grounds
        } else if (lever == Lever.WATER) {
            R.string.tips_water_glass
        } else {
            R.string.tips_espresso_glass
        }
    )
    val place = Modifier.fillMaxWidth().height(288.dp).semantics { contentDescription = label }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (grind) {
            val scene = remember { CompareGrindScene(lever == Lever.FINER) }
            scene.at = at.value
            SceneCanvas(
                scene,
                place.pointerInput(Unit) {
                    finger(grab = false, { scene.turn.held = it }) { _, way -> scene.turn.by(-way.x.toDp().value, 0.01f, 0.4f) }
                },
                opaque = false
            )
        } else {
            val slosh = remember { Slosh() }
            val scene = remember { CompareGlassScene(lever, from.out.toFloat(), to.out.toFloat(), slosh) }
            scene.at = at.value
            SceneCanvas(
                scene,
                place.clip(MaterialTheme.shapes.large).pointerInput(Unit) {
                    finger(grab = false, { scene.turn.held = it }) { _, way ->
                        slosh.push(way.x.toDp().value, way.y.toDp().value)
                        scene.turn.by(way.x.toDp().value, 0f, 0.12f)
                    }
                }
            )
        }
        if (compares) {
            val one = stringResource(R.string.tips_this_shot)
            val two = stringResource(R.string.tips_next_shot)
            ToySlider(
                at.value,
                { scope.launch { at.snapTo(it) } },
                stringResource(R.string.tips_compare),
                if (change == null) one else "$one: ${change.from}",
                if (change == null) two else "$two: ${change.to}",
                if (at.value < 0.5f) one else two
            )
        }
    }
}
