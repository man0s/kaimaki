package io.github.man0s.kaimaki.ui.greek

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.man0s.kaimaki.R
import io.github.man0s.kaimaki.domain.GREEK_RATIO
import io.github.man0s.kaimaki.domain.SETTLE
import io.github.man0s.kaimaki.domain.Sweetness
import io.github.man0s.kaimaki.scenes.GreekPlan
import io.github.man0s.kaimaki.scenes.GreekScene
import io.github.man0s.kaimaki.scenes.GreekStep
import io.github.man0s.kaimaki.ui.brew.TrayLine
import io.github.man0s.kaimaki.ui.common.clock
import io.github.man0s.kaimaki.ui.common.containerViewModel
import io.github.man0s.kaimaki.ui.common.grams
import io.github.man0s.kaimaki.ui.common.label
import io.github.man0s.kaimaki.ui.common.ltr
import io.github.man0s.kaimaki.ui.common.ratio
import io.github.man0s.kaimaki.ui.common.spoons
import io.github.man0s.kaimaki.ui.common.text
import io.github.man0s.kaimaki.ui.component.Choice
import io.github.man0s.kaimaki.ui.component.ClockWords
import io.github.man0s.kaimaki.ui.component.Counter
import io.github.man0s.kaimaki.ui.component.Glance
import io.github.man0s.kaimaki.ui.component.Guided
import io.github.man0s.kaimaki.ui.component.GuidedActions
import io.github.man0s.kaimaki.ui.component.MainButton
import io.github.man0s.kaimaki.ui.component.Recommended
import io.github.man0s.kaimaki.ui.component.Scale
import io.github.man0s.kaimaki.ui.component.Stage
import io.github.man0s.kaimaki.ui.component.StepWords
import io.github.man0s.kaimaki.ui.component.StepperRow

/** Greek coffee in a briki, on the stove or in hot sand. Parameters as in BrewScreen. */
@Composable
fun GreekScreen(
    contentPadding: PaddingValues,
    drinks: @Composable () -> Unit,
    onBusy: (Boolean) -> Unit,
    viewModel: GreekViewModel = containerViewModel { GreekViewModel(journal, signals) }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val making = state.now != null
    var open by rememberSaveable { mutableStateOf(false) }
    val scene = remember { GreekScene(viewModel.timer) }
    LaunchedEffect(making) { onBusy(making) }
    BackHandler(making, viewModel::close)
    BackHandler(open && !making) { open = false }

    Stage(
        scene,
        contentPadding,
        busy = making,
        onSize = { scene.plan = GreekPlan(state.now, state.sand, state.rose?.toFloat(), it) },
        drinks = drinks
    ) {
        val now = state.now
        if (now != null) {
            Guided(
                words(state, now),
                now.ordinal,
                GreekStep.entries.size,
                viewModel.timer,
                GuidedActions(viewModel::startClock, viewModel::finishClock, viewModel::next, viewModel::close)
            )
            return@Stage
        }
        Counter(open, { open = it }, glances(state)) { Amounts(state, viewModel) }
        if (!open) {
            StepperRow(stringResource(R.string.greek_cups), state.cups.toDouble(), Scale(1.0, 1.0, 4.0), {
                viewModel.setCups(it.toInt())
            })
        }
        MainButton(
            stringResource(R.string.greek_start),
            {
                open = false
                viewModel.begin()
            },
            Modifier.fillMaxWidth().padding(vertical = 6.dp),
            height = 60.dp
        )
    }
}

@Composable
private fun glances(state: GreekUiState): List<Glance> {
    val (water, coffee, sugar) = state.recipe
    return listOf(
        Glance(stringResource(R.string.greek_coffee), grams(coffee)),
        Glance(stringResource(R.string.water), ltr("${water.text} ml")),
        Glance(stringResource(R.string.guide_ratio), ratio(water / coffee)),
        Glance(stringResource(R.string.sugar_label), spoons(sugar))
    )
}

@Composable
private fun Amounts(state: GreekUiState, viewModel: GreekViewModel) {
    Choice(
        Sweetness.entries.map {
            it to stringResource(it.label)
        },
        state.sweetness,
        viewModel::setSweetness,
        label = stringResource(R.string.sugar_label)
    )
    Choice(
        listOf(false to stringResource(R.string.greek_stove), true to stringResource(R.string.greek_sand)),
        state.sand,
        viewModel::setSand,
        Modifier.padding(vertical = 8.dp),
        label = stringResource(R.string.greek_heat_on)
    )
    TrayLine()
    val (water, coffee) = state.recipe
    val cups = state.cups
    StepperRow(stringResource(R.string.water), water, Scale(5.0 * cups, 40.0 * cups, 150.0 * cups, "ml"), {
        viewModel.setCup(
            state.cup.copy(
                water =
                    it / cups
            )
        )
    })
    TrayLine()
    StepperRow(stringResource(R.string.greek_coffee), coffee, Scale(0.5 * cups, 3.0 * cups, 20.0 * cups, "g"), {
        viewModel.setCup(
            state.cup.copy(
                coffee =
                    it / cups
            )
        )
    })
    TrayLine()
    Recommended(coffee, water, "ml", GREEK_RATIO, if (state.changed) viewModel::reset else null)
}

@Composable
private fun words(state: GreekUiState, step: GreekStep): StepWords = when (step) {
    GreekStep.MIX -> {
        val (water, coffee, sugar) = state.recipe
        val sweet = if (sugar > 0) ", ${spoons(sugar)}" else ""
        val amounts = "${ltr("${water.text} ml")}, ${grams(coffee)}$sweet".removeSuffix(".")
        StepWords(stringResource(R.string.greek_steps_mix_title), "$amounts. ${stringResource(R.string.greek_steps_mix_text)}")
    }

    GreekStep.HEAT -> StepWords(
        stringResource(if (state.sand) R.string.greek_sand_heat_title else R.string.greek_steps_heat_title),
        stringResource(if (state.sand) R.string.greek_sand_heat_text else R.string.greek_steps_heat_text),
        ClockWords(
            stringResource(if (state.sand) R.string.greek_sand_light else R.string.greek_light),
            note = when {
                state.rose != null -> stringResource(R.string.greek_last, clock(state.rose.toInt()))
                state.sand -> stringResource(R.string.greek_sand_first)
                else -> stringResource(R.string.greek_first)
            },
            stop = stringResource(R.string.greek_rising),
            soon = state.soon,
            soonNote = stringResource(R.string.greek_watch)
        )
    )

    GreekStep.POUR -> StepWords(stringResource(R.string.greek_steps_pour_title), stringResource(R.string.greek_steps_pour_text))

    GreekStep.SETTLE -> StepWords(
        stringResource(R.string.greek_steps_settle_title),
        stringResource(R.string.greek_steps_settle_text),
        ClockWords(stringResource(R.string.greek_settle), SETTLE)
    )

    GreekStep.ENJOY -> StepWords(stringResource(R.string.greek_steps_enjoy_title), stringResource(R.string.greek_steps_enjoy_text))
}
