package io.github.man0s.kaimaki.ui.freddo

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.man0s.kaimaki.data.JournalRepository
import io.github.man0s.kaimaki.device.Signals
import io.github.man0s.kaimaki.domain.BeanDetails
import io.github.man0s.kaimaki.domain.Drink
import io.github.man0s.kaimaki.domain.FREDDO_MILK
import io.github.man0s.kaimaki.domain.FreddoKind
import io.github.man0s.kaimaki.domain.FreddoStep
import io.github.man0s.kaimaki.domain.Grinder
import io.github.man0s.kaimaki.domain.Journal
import io.github.man0s.kaimaki.domain.Recipe
import io.github.man0s.kaimaki.domain.Roast
import io.github.man0s.kaimaki.domain.Shot
import io.github.man0s.kaimaki.domain.Sweetness
import io.github.man0s.kaimaki.domain.freddoSteps
import io.github.man0s.kaimaki.domain.freddoTarget
import io.github.man0s.kaimaki.domain.freddoYield
import io.github.man0s.kaimaki.domain.newId
import io.github.man0s.kaimaki.domain.round
import io.github.man0s.kaimaki.ui.common.Mark
import io.github.man0s.kaimaki.ui.common.ShotTimer
import io.github.man0s.kaimaki.ui.review.Reviewer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/**
 * @property usual Seconds the shot takes
 * @property changed The amounts are not the usual ones
 * @property last The last freddo
 * @property now The step that is being made, or null before the start
 * @property needsBeans A shot waits to be rated, but there are no beans to write it down with
 */
data class FreddoUiState(
    val kind: FreddoKind,
    val sweetness: Sweetness,
    val recipe: Recipe,
    val milk: Double,
    val usual: Pair<Float, Float>,
    val pre: Float,
    val grinder: Grinder,
    val grinders: List<Grinder>,
    val changed: Boolean,
    val last: Shot?,
    val now: FreddoStep? = null,
    val needsBeans: Boolean = false
) {
    val steps = freddoSteps(kind, sweetness)
    val index get() = steps.indexOf(now)
    val frappe get() = kind == FreddoKind.FRAPPE
}

/** What is being made right now. It is gone when you leave. */
private data class Making(val now: FreddoStep? = null, val pulled: Pulled? = null, val waiting: Pulled? = null)

/** A double for a freddo. @property saved Its place in the journal, when there are beans */
private data class Pulled(val seconds: Double, val recipe: Recipe, val saved: Shot?)

private fun Journal.toUiState(making: Making): FreddoUiState {
    val recipe = freddoRecipe
    val time = freddoTarget(bean?.roast ?: Roast.MEDIUM, recipe.dose, recipe.out).time
    return FreddoUiState(
        kind = settings.usual?.freddo ?: FreddoKind.ESPRESSO,
        sweetness = settings.usual?.freddoSugar ?: Sweetness.NONE,
        recipe = recipe,
        milk = settings.milk ?: FREDDO_MILK,
        usual = (time.first + pre).toFloat() to (time.second + pre).toFloat(),
        pre = pre.toFloat(),
        grinder = grinder,
        grinders = settings.grinders,
        changed = recipe.dose != dose || recipe.out != freddoYield(dose),
        last = bean?.let { bean -> shotsOf(bean.id).find { it.drink == Drink.FREDDO } },
        now = making.now,
        needsBeans = making.waiting != null
    )
}

class FreddoViewModel(
    private val repository: JournalRepository,
    private val signals: Signals,
    time: () -> Long = SystemClock::elapsedRealtime
) : ViewModel() {
    private val making = MutableStateFlow(Making())
    val uiState = combine(repository.journal, making) { journal, making -> journal.toUiState(making) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), repository.journal.value.toUiState(Making()))
    val timer = ShotTimer(signals, viewModelScope, time)
    val reviewer = Reviewer(repository)

    private fun current() = repository.journal.value.toUiState(making.value)

    fun begin() {
        making.value = Making(current().steps.first())
    }
    fun close() {
        timer.cancel()
        making.value = Making()
    }

    /** On to the next step, without the clock of this one */
    fun next() = making.update { it.copy(now = current().run { steps.getOrNull(index + 1) }) }

    fun startClock() {
        val state = current()
        val step = state.now ?: return
        val sound = repository.journal.value.settings.sound == true
        if (step == FreddoStep.PULL) {
            timer.start(
                machine = state.pre.takeIf { sound },
                marks = listOf(Mark(state.usual.first, signals::soon))
            )
        } else {
            val seconds = step.seconds ?: return
            timer.start(
                frother = (step == FreddoStep.SHAKE).takeIf { sound },
                marks = listOf(
                    Mark(seconds.toFloat()) {
                        signals.chime(2)
                        finishClock(quiet = true)
                    }
                )
            )
        }
    }
    fun finishClock(quiet: Boolean = false) {
        if (!timer.running) return // it just ended by itself
        val seconds = timer.stop(quiet).toDouble()
        // The double for a freddo is a shot like any other. It is in the journal at once, and you taste it at the end.
        if (making.value.now == FreddoStep.PULL && seconds >= 10) making.update { it.copy(pulled = pull(seconds)) }
        next()
    }
    private fun pull(seconds: Double): Pulled {
        val journal = repository.journal.value
        val recipe = journal.freddoRecipe
        val shot = journal.bean?.let {
            Shot(
                id = newId(), beanId = it.id, at = System.currentTimeMillis(), recipe = recipe, time = round(seconds, 1.0), taste = null,
                flags = emptyList(), grinderId = journal.grinder.id, pre = journal.pre.takeIf { pre -> pre > 0 }, drink = Drink.FREDDO
            )
        }
        if (shot != null) repository.update { addShot(shot) }
        return Pulled(seconds, recipe, shot)
    }

    /** Asks how it tastes, at the end */
    fun rate() {
        val state = current()
        val pulled = making.value.pulled ?: Pulled((state.usual.first + state.usual.second) / 2.0, state.recipe, null)
        val hasBeans = repository.journal.value.bean != null
        making.value = Making(waiting = pulled.takeUnless { hasBeans })
        if (hasBeans) review(pulled)
    }
    private fun review(pulled: Pulled) =
        if (pulled.saved != null) reviewer.open(pulled.saved) else reviewer.open(pulled.seconds, pulled.recipe, Drink.FREDDO)

    fun addBean(details: BeanDetails) {
        val waiting = making.value.waiting ?: return
        repository.update { addBean(details, System.currentTimeMillis()) }
        making.value = Making()
        review(waiting)
    }
    fun forget() {
        making.value = Making()
    }

    fun setKind(kind: FreddoKind) = repository.update { editUsual { copy(freddo = kind) } }
    fun setSweetness(sweetness: Sweetness) = repository.update { editUsual { copy(freddoSugar = sweetness) } }
    fun setDose(dose: Double) = repository.update { edit { copy(freddoDose = dose.takeIf { it != this@update.dose }) } }
    fun setOut(out: Double) = repository.update { edit { copy(freddo = out) } }
    fun setMilk(milk: Double) = repository.update { edit { copy(milk = milk) } }
    fun setGrind(grind: Double) = repository.update { bean?.let { setFreddo(it.id, freddoRecipe.copy(grind = grind)) } ?: this }
    fun reset() = repository.update { edit { copy(freddo = null, freddoDose = null) } }

    override fun onCleared() = timer.cancel()
}
