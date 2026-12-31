package io.github.man0s.kaimaki.ui.brew

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.man0s.kaimaki.data.JournalRepository
import io.github.man0s.kaimaki.device.Signals
import io.github.man0s.kaimaki.domain.Bean
import io.github.man0s.kaimaki.domain.BeanDetails
import io.github.man0s.kaimaki.domain.Best
import io.github.man0s.kaimaki.domain.Drift
import io.github.man0s.kaimaki.domain.Freshness
import io.github.man0s.kaimaki.domain.Gear
import io.github.man0s.kaimaki.domain.Grinder
import io.github.man0s.kaimaki.domain.Journal
import io.github.man0s.kaimaki.domain.Left
import io.github.man0s.kaimaki.domain.Recipe
import io.github.man0s.kaimaki.domain.Shot
import io.github.man0s.kaimaki.domain.daysOffRoast
import io.github.man0s.kaimaki.domain.freshness
import io.github.man0s.kaimaki.domain.predictTime
import io.github.man0s.kaimaki.domain.profile
import io.github.man0s.kaimaki.ui.common.Mark
import io.github.man0s.kaimaki.ui.common.ShotTimer
import io.github.man0s.kaimaki.ui.review.Reviewer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** @property bean Null until you add some */
data class BrewUiState(
    val beans: List<Bean>,
    val bean: BrewBean?,
    val grinders: List<Grinder>,
    val grinder: Grinder,
    val gear: Gear,
    val pre: Float
)

/**
 * @property usual Seconds a shot takes with this roast
 * @property expected Seconds it probably takes at this grind
 * @property drift The beans got older, and the grind should follow
 * @property best The recipe you settled on, when the next one is different
 * @property unsaved Shots without a backup, when there are enough to say something
 */
data class BrewBean(
    val bean: Bean,
    val usual: Pair<Float, Float>,
    val warmth: Double,
    val days: Int?,
    val resting: Boolean,
    val left: Left?,
    val expected: Double?,
    val drift: Drift?,
    val best: Best?,
    val unsaved: Int?,
    val last: Shot?
)

fun Journal.toBrewUiState() = BrewUiState(beans, bean?.let(::toBrewBean), settings.grinders, grinder, gear, pre.toFloat())

private fun Journal.toBrewBean(bean: Bean): BrewBean {
    val profile = bean.roast.profile
    val days = daysOffRoast(bean.roastedOn)
    val expected = bean.next.grind?.let { grind -> model(bean)?.let { predictTime(it, grind, bean.next.out, gear) } }
    return BrewBean(
        bean = bean,
        usual = (profile.time.first + pre).toFloat() to (profile.time.second + pre).toFloat(),
        warmth = profile.temp.second,
        days = days,
        resting = days != null && freshness(bean.roast, days) == Freshness.RESTING,
        left = left(bean)?.takeIf { it.shots <= 3 },
        expected = expected?.plus(pre),
        drift = drift(bean),
        // Only on the grinder it belongs to. The other one has a number of its own.
        best = bean.best?.takeIf { it.grinderId == grinder.id && it.recipe != bean.next },
        unsaved = unsaved.takeIf { shouldBackUp },
        last = shotsOf(bean.id).find { it.drink == null }
    )
}

class BrewViewModel(
    private val repository: JournalRepository,
    private val signals: Signals,
    time: () -> Long = SystemClock::elapsedRealtime
) : ViewModel() {
    val uiState = repository.journal.map { it.toBrewUiState() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), repository.journal.value.toBrewUiState())
    val timer = ShotTimer(signals, viewModelScope, time)
    val reviewer = Reviewer(repository)

    fun start() {
        val journal = repository.journal.value
        val bean = journal.bean ?: return
        timer.start(
            machine = journal.pre.toFloat().takeIf { journal.settings.sound == true },
            // Feel when the shot reaches its usual time, with your eyes on the cup.
            marks = listOf(Mark((bean.roast.profile.time.first + journal.pre).toFloat(), signals::soon))
        )
    }
    fun stop() {
        if (timer.running) reviewer.open(timer.stop().toDouble())
    }
    fun alreadyPulled() = reviewer.open(28 + repository.journal.value.pre)

    fun addBean(details: BeanDetails) = repository.update { addBean(details, System.currentTimeMillis()) }
    fun choose(bean: Bean) = repository.update { edit { copy(activeBeanId = bean.id) } }
    fun setNext(bean: Bean, recipe: Recipe) = repository.update { setNext(bean.id, recipe) }
    fun useGrinder(id: String) = repository.update { useGrinder(id) }
    fun setGrindStep(step: Double) = repository.update { editGrinder { copy(grindStep = step) } }
    fun followDrift(bean: Bean, drift: Drift) = repository.update { followDrift(bean.id, drift) }
    fun goBack(bean: Bean, best: Best) = repository.update { brewAgain(bean.id, best.recipe, best.grinderId) }

    override fun onCleared() = timer.cancel()
}
