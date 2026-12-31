package io.github.man0s.kaimaki.ui.training

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.man0s.kaimaki.R
import io.github.man0s.kaimaki.domain.Sample
import io.github.man0s.kaimaki.scenes.SampleScene
import io.github.man0s.kaimaki.scenes.SceneCanvas
import io.github.man0s.kaimaki.scenes.Slosh
import io.github.man0s.kaimaki.ui.common.containerViewModel
import io.github.man0s.kaimaki.ui.common.label
import io.github.man0s.kaimaki.ui.component.Choice
import io.github.man0s.kaimaki.ui.component.MainButton
import io.github.man0s.kaimaki.ui.component.Muted
import io.github.man0s.kaimaki.ui.component.Page
import io.github.man0s.kaimaki.ui.component.QuietButton
import io.github.man0s.kaimaki.ui.component.SideButton
import io.github.man0s.kaimaki.ui.component.Title
import io.github.man0s.kaimaki.ui.review.finger
import io.github.man0s.kaimaki.ui.theme.card
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlinx.coroutines.launch

/** What to make, how it feels, and how strong that is by seconds after a sip */
private enum class Lesson(val make: Int, val feel: Int, val color: Color, val strength: (Float) -> Float) {
    SOUR(R.string.senses_make_sour, R.string.senses_feel_sour, Color(0xFFC9A400), {
        if (it <
            0.8f
        ) {
            it / 0.8f
        } else {
            exp(-(it - 0.8f) / 1.7f)
        }
    }),
    BITTER(
        R.string.senses_make_bitter,
        R.string.senses_feel_bitter,
        Color(0xFFA85A36),
        { 0.92f * (1 - exp(-(it / 2.6f).pow(2))) * exp(-max(0f, it - 4.5f) / 9) }
    ),
    DRYING(R.string.senses_make_drying, R.string.senses_feel_drying, Color(0xFF1B8560), { 0.85f * (1 - exp(-(it / 5).pow(2))) })
}
private const val LONG = 10f

/** Three things from the kitchen, then a blind tasting */
@Composable
fun SensesScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onBrew: () -> Unit,
    viewModel: SensesViewModel = containerViewModel { SensesViewModel(journal) }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val stage = state.stage
    BackHandler(stage != SensesStage.INTRO && stage != SensesStage.RESULT) { viewModel.back() }
    // Each stage starts at the top
    key(stage) {
        Page(contentPadding) {
            when (stage) {
                SensesStage.INTRO -> {
                    Title(stringResource(R.string.senses_title))
                    Glass(Sample.SOUR)
                    Text(stringResource(R.string.senses_intro))
                    state.last?.let { Muted(stringResource(R.string.senses_last, "$it")) }
                    Next(stringResource(R.string.senses_begin), viewModel::next)
                    QuietButton(stringResource(R.string.nav_guide), onBack, Modifier.fillMaxWidth())
                }

                SensesStage.SOUR, SensesStage.BITTER, SensesStage.DRYING -> Learn(state.sample!!, viewModel::next)

                SensesStage.SHUFFLE -> {
                    Title(stringResource(R.string.senses_blind))
                    Text(stringResource(R.string.senses_blind_text))
                    Next(stringResource(R.string.senses_ready), viewModel::next)
                }

                SensesStage.GUESS -> {
                    Title(stringResource(R.string.senses_blind))
                    val names = Sample.entries.map { it to stringResource(it.label) }
                    state.said.forEachIndexed { i, said ->
                        Choice(names, said, { viewModel.say(i, it) }, title = stringResource(R.string.senses_cup, "${i + 1}"))
                    }
                    Next(stringResource(R.string.senses_turn), viewModel::next, null !in state.said)
                }

                SensesStage.CHECK -> {
                    Title(stringResource(R.string.senses_turn))
                    Text(stringResource(R.string.senses_turn_text))
                    val answers = listOf(true to stringResource(R.string.senses_right), false to stringResource(R.string.senses_wrong))
                    state.right.forEachIndexed { i, right ->
                        val said = state.said[i]?.let { stringResource(it.label) }.orEmpty()
                        Choice(answers, right, {
                            viewModel.check(i, it)
                        }, title = "${stringResource(R.string.senses_cup, "${i + 1}")}: $said")
                    }
                    Next(stringResource(R.string.senses_result), viewModel::next, null !in state.right)
                }

                SensesStage.RESULT -> state.outcome?.let { (score, swaps) ->
                    Text(
                        stringResource(R.string.senses_score, "$score"),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.displayMedium
                    )
                    Text(
                        stringResource(
                            if (score == 3) {
                                R.string.senses_all
                            } else if (swaps) {
                                R.string.senses_swaps
                            } else {
                                R.string.senses_some
                            }
                        )
                    )
                    Next(stringResource(R.string.senses_brew), onBrew)
                    SideButton(stringResource(R.string.senses_again), viewModel::shuffle, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun Next(text: String, onClick: () -> Unit, enabled: Boolean = true) = MainButton(text, onClick, Modifier.fillMaxWidth(), enabled)

@Composable
private fun Glass(sample: Sample) {
    val slosh = remember { Slosh() }
    val scene = remember { SampleScene(slosh) }
    scene.sample = sample
    SceneCanvas(
        scene,
        Modifier.fillMaxWidth().height(240.dp).clip(MaterialTheme.shapes.large).pointerInput(Unit) {
            finger(grab = false, {}) { _, way -> slosh.push(way.x.toDp().value, way.y.toDp().value) }
        }
    )
}

@Composable
private fun ColumnScope.Learn(sample: Sample, onNext: () -> Unit) {
    val lesson = Lesson.entries[sample.ordinal]
    val sip = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val dark = MaterialTheme.colorScheme.background.red < 0.5f
    Text(
        stringResource(sample.label),
        color = lerp(lesson.color, if (dark) Color.White else Color.Black, if (dark) 0.35f else 0.3f),
        style = MaterialTheme.typography.headlineLarge
    )
    Glass(sample)
    Text(stringResource(lesson.make))
    Feeling(lesson) { sip.value }
    Text(stringResource(lesson.feel))
    SideButton(
        stringResource(if (sip.isRunning) R.string.senses_follow else R.string.senses_sip),
        {
            scope.launch {
                sip.snapTo(0f)
                sip.animateTo(LONG, tween(LONG.toInt() * 1000, easing = LinearEasing))
            }
        },
        Modifier.fillMaxWidth()
    )
    Next(stringResource(R.string.next), onNext)
}

/** How strong it feels after a sip. @param sip Seconds since then, or 0 */
@Composable
private fun Feeling(lesson: Lesson, sip: () -> Float) {
    val colors = MaterialTheme.colorScheme
    val label = "${stringResource(R.string.senses_chart)}. ${stringResource(lesson.feel)}"
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(colors.card).padding(12.dp).semantics {
                contentDescription =
                    label
            }
        ) {
            Canvas(Modifier.fillMaxWidth().aspectRatio(3f)) {
                val floor = size.height - 2.dp.toPx()
                fun spot(seconds: Float) = Offset(size.width * seconds / LONG, floor - lesson.strength(seconds) * (floor - 10.dp.toPx()))
                val line = Path().apply { for (i in 0..100) spot(i / 10f).let { (x, y) -> if (i == 0) moveTo(x, y) else lineTo(x, y) } }
                val area = Path().apply {
                    addPath(line)
                    lineTo(size.width, floor)
                    lineTo(0f, floor)
                    close()
                }
                val now = spot(sip())
                drawPath(line, lesson.color.copy(alpha = 0.4f), style = Stroke(2.5.dp.toPx()))
                clipRect(right = now.x) {
                    drawPath(area, lesson.color.copy(alpha = 0.28f))
                    drawPath(line, lesson.color, style = Stroke(4.dp.toPx()))
                }
                drawLine(colors.outlineVariant, Offset(0f, floor), Offset(size.width, floor), 2.dp.toPx())
                if (sip() > 0) {
                    drawCircle(colors.card, 10.dp.toPx(), now)
                    drawCircle(lesson.color, 7.5.dp.toPx(), now)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), Arrangement.SpaceBetween) {
                Muted(stringResource(R.string.senses_sip_at))
                Muted(stringResource(R.string.senses_seconds_later))
            }
        }
    }
}
