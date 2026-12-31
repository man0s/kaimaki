package io.github.man0s.kaimaki.ui.freddo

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
import io.github.man0s.kaimaki.domain.FRAPPE_COFFEE
import io.github.man0s.kaimaki.domain.FREDDO_RATIO
import io.github.man0s.kaimaki.domain.FreddoKind
import io.github.man0s.kaimaki.domain.FreddoStep
import io.github.man0s.kaimaki.domain.Sweetness
import io.github.man0s.kaimaki.scenes.FreddoPlan
import io.github.man0s.kaimaki.scenes.FreddoScene
import io.github.man0s.kaimaki.scenes.Slosh
import io.github.man0s.kaimaki.ui.beans.BeanForm
import io.github.man0s.kaimaki.ui.brew.TrayLine
import io.github.man0s.kaimaki.ui.common.atGrind
import io.github.man0s.kaimaki.ui.common.containerViewModel
import io.github.man0s.kaimaki.ui.common.grams
import io.github.man0s.kaimaki.ui.common.label
import io.github.man0s.kaimaki.ui.common.locale
import io.github.man0s.kaimaki.ui.common.ratio
import io.github.man0s.kaimaki.ui.common.shotWords
import io.github.man0s.kaimaki.ui.common.spoons
import io.github.man0s.kaimaki.ui.common.text
import io.github.man0s.kaimaki.ui.component.Choice
import io.github.man0s.kaimaki.ui.component.ClockWords
import io.github.man0s.kaimaki.ui.component.Counter
import io.github.man0s.kaimaki.ui.component.Glance
import io.github.man0s.kaimaki.ui.component.Guided
import io.github.man0s.kaimaki.ui.component.GuidedActions
import io.github.man0s.kaimaki.ui.component.LastShot
import io.github.man0s.kaimaki.ui.component.MainButton
import io.github.man0s.kaimaki.ui.component.QuietButton
import io.github.man0s.kaimaki.ui.component.Recommended
import io.github.man0s.kaimaki.ui.component.Scale
import io.github.man0s.kaimaki.ui.component.Sheet
import io.github.man0s.kaimaki.ui.component.Stage
import io.github.man0s.kaimaki.ui.component.StepWords
import io.github.man0s.kaimaki.ui.component.StepperRow
import io.github.man0s.kaimaki.ui.component.Title
import io.github.man0s.kaimaki.ui.review.ReviewSheet

/** Freddo espresso, freddo cappuccino and frappé, step by step. Parameters as in BrewScreen. */
@Composable
fun FreddoScreen(
    contentPadding: PaddingValues,
    drinks: @Composable () -> Unit,
    onBusy: (Boolean) -> Unit,
    onOpenBeans: () -> Unit,
    viewModel: FreddoViewModel = containerViewModel { FreddoViewModel(journal, signals) }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val making = state.now != null
    var open by rememberSaveable { mutableStateOf(false) }
    val slosh = remember { Slosh() }
    val scene = remember { FreddoScene(viewModel.timer, slosh) }
    LaunchedEffect(making) { onBusy(making) }
    BackHandler(making, viewModel::close)
    BackHandler(open && !making) { open = false }

    Stage(
        scene,
        contentPadding,
        busy = making,
        onSize = { size ->
            scene.plan =
                FreddoPlan(
                    state.now,
                    state.steps,
                    state.kind,
                    state.recipe.out.toFloat(),
                    state.milk.toFloat(),
                    state.usual,
                    state.pre,
                    size
                )
        },
        slosh = slosh,
        drinks = drinks
    ) {
        val now = state.now
        if (now != null) {
            Guided(
                words(state, now),
                state.index,
                state.steps.size,
                viewModel.timer,
                GuidedActions(
                    viewModel::startClock,
                    viewModel::finishClock,
                    viewModel::next,
                    viewModel::close,
                    if (state.frappe) null else viewModel::rate
                )
            )
            return@Stage
        }
        Counter(open, { open = it }, glances(state), flow = !state.frappe) { Amounts(state, viewModel) }
        if (!open) {
            Choice(
                FreddoKind.entries.map { it to stringResource(it.label) },
                state.kind,
                viewModel::setKind,
                Modifier.padding(vertical = 4.dp),
                label = stringResource(R.string.freddo_kind)
            )
            val last = state.last
            if (!state.frappe && last != null) LastShot(last, onOpenBeans) { viewModel.reviewer.open(last) }
        }
        MainButton(
            stringResource(if (state.frappe) R.string.freddo_frappe_start else R.string.freddo_start),
            {
                open = false
                viewModel.begin()
            },
            Modifier.fillMaxWidth().padding(vertical = 6.dp),
            height = 60.dp
        )
    }
    ReviewSheet(viewModel.reviewer)
    if (state.needsBeans) {
        Sheet(viewModel::forget) {
            Title(stringResource(R.string.brew_which))
            BeanForm(viewModel::addBean)
            QuietButton(stringResource(R.string.cancel), viewModel::forget, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun glances(state: FreddoUiState): List<Glance> {
    val (dose, out) = state.recipe
    val sugar = Glance(stringResource(R.string.sugar_label), spoons(state.sweetness.coldSugar))
    if (state.frappe) return listOf(Glance(stringResource(R.string.freddo_instant), spoons(FRAPPE_COFFEE)), sugar)
    return listOf(
        Glance(stringResource(R.string.coffee_in), grams(dose)),
        Glance(stringResource(R.string.espresso_out), grams(out)),
        Glance(stringResource(R.string.guide_ratio), ratio(out / dose)),
        sugar
    )
}

@Composable
private fun Amounts(state: FreddoUiState, viewModel: FreddoViewModel) {
    Choice(
        Sweetness.entries.map { it to stringResource(it.label) },
        state.sweetness,
        viewModel::setSweetness,
        Modifier.padding(bottom = 8.dp),
        label = stringResource(R.string.sugar_label)
    )
    if (state.frappe) return
    val (dose, out, grind) = state.recipe
    TrayLine()
    StepperRow(stringResource(R.string.coffee_in), dose, Scale(0.5, 5.0, 30.0, "g"), viewModel::setDose)
    TrayLine()
    if (grind != null) {
        StepperRow(stringResource(R.string.grinder), grind, Scale(state.grinder.grindStep), viewModel::setGrind)
        TrayLine()
    }
    StepperRow(stringResource(R.string.espresso_out), out, Scale(1.0, 20.0, 90.0, "g"), viewModel::setOut)
    TrayLine()
    if (state.kind == FreddoKind.CAPPUCCINO) {
        StepperRow(stringResource(R.string.freddo_milk), state.milk, Scale(10.0, 30.0, 200.0, "ml"), viewModel::setMilk)
        TrayLine()
    }
    Recommended(dose, out, "g", FREDDO_RATIO, if (state.changed) viewModel::reset else null)
}

/** "2 tsp" may already end with a full stop. */
private fun String.sentence() = removeSuffix(".") + ". "

@Composable
private fun words(state: FreddoUiState, step: FreddoStep): StepWords {
    val sugar = spoons(state.sweetness.coldSugar)
    val usual = stringResource(R.string.brew_usually, state.usual.first.toDouble().text, state.usual.second.toDouble().text)
    val froth = ClockWords(stringResource(R.string.freddo_start_timer), step.seconds)
    return when (step) {
        FreddoStep.PULL -> {
            val (_, out, grind) = state.recipe
            val shot = shotWords(state.recipe, (state.usual.first + state.usual.second) / 2.0)
            val at = grind?.let { atGrind(it, state.grinder.id, state.grinders) }.orEmpty()
            StepWords(
                stringResource(R.string.freddo_steps_pull_title),
                (shot + at).sentence() + stringResource(R.string.freddo_steps_pull_text),
                ClockWords(
                    stringResource(R.string.freddo_start_shot),
                    note = usual,
                    stop = stringResource(R.string.brew_stop),
                    at = stringResource(R.string.brew_at, out.text),
                    soon = state.usual.first
                )
            )
        }

        FreddoStep.SUGAR -> StepWords(
            "${stringResource(R.string.freddo_steps_sugar_title)}: $sugar",
            stringResource(R.string.freddo_steps_sugar_text)
        )

        FreddoStep.SHAKE -> StepWords(
            stringResource(R.string.freddo_steps_shake_title),
            stringResource(R.string.freddo_steps_shake_text),
            froth
        )

        FreddoStep.STRAIN -> StepWords(
            stringResource(R.string.freddo_steps_strain_title),
            stringResource(R.string.freddo_steps_strain_text)
        )

        FreddoStep.MILK -> StepWords(
            stringResource(R.string.freddo_steps_milk_title),
            stringResource(R.string.freddo_steps_milk_text, state.milk.text),
            froth
        )

        FreddoStep.ENJOY -> StepWords(
            "Freddo ${if (state.kind == FreddoKind.CAPPUCCINO) "cappuccino" else "espresso"}",
            stringResource(R.string.freddo_steps_enjoy_text)
        )

        FreddoStep.MIX -> {
            val sweet = if (state.sweetness == Sweetness.NONE) {
                ""
            } else {
                " + ${sugar.removeSuffix(".")} (${stringResource(R.string.sugar_label).lowercase(locale())})"
            }
            StepWords(
                stringResource(R.string.freddo_steps_mix_title),
                (spoons(FRAPPE_COFFEE).removeSuffix(".") + sweet).sentence() + stringResource(R.string.freddo_steps_mix_text)
            )
        }

        FreddoStep.FROTH -> StepWords(
            stringResource(R.string.freddo_steps_froth_title),
            stringResource(R.string.freddo_steps_froth_text),
            froth
        )

        FreddoStep.FILL -> StepWords(stringResource(R.string.freddo_steps_fill_title), stringResource(R.string.freddo_steps_fill_text))

        FreddoStep.SIP -> StepWords(stringResource(R.string.freddo_steps_sip_title), stringResource(R.string.freddo_steps_sip_text))
    }
}
