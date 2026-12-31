package io.github.man0s.kaimaki.ui.greek

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.man0s.kaimaki.data.JournalRepository
import io.github.man0s.kaimaki.device.Signals
import io.github.man0s.kaimaki.domain.GREEK_CUP
import io.github.man0s.kaimaki.domain.GreekCup
import io.github.man0s.kaimaki.domain.GreekRecipe
import io.github.man0s.kaimaki.domain.Journal
import io.github.man0s.kaimaki.domain.SETTLE
import io.github.man0s.kaimaki.domain.Sweetness
import io.github.man0s.kaimaki.domain.greekRecipe
import io.github.man0s.kaimaki.domain.round
import io.github.man0s.kaimaki.scenes.GreekStep
import io.github.man0s.kaimaki.ui.common.Mark
import io.github.man0s.kaimaki.ui.common.ShotTimer
import kotlin.math.max
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/**
 * @property cup Amounts for one cup
 * @property rose Seconds until the foam rose last time with this many cups. It depends on your stove, so nobody else can tell you.
 * @property now The step that is being made, or null before the start
 */
data class GreekUiState(
    val cups: Int,
    val sweetness: Sweetness,
    val cup: GreekCup,
    val sand: Boolean,
    val rose: Double?,
    val now: GreekStep?
) {
    val recipe: GreekRecipe = greekRecipe(cups, sweetness, cup)
    val changed get() = cup != GREEK_CUP

    /** Seconds after which the foam may rise any moment */
    val soon: Float get() = if (rose != null) {
        max(20.0, rose - 25).toFloat()
    } else if (sand) {
        160f
    } else {
        110f
    }
}

/** Sand is slower, so it has times of its own, kept ten places further on. */
private fun slot(cups: Int, sand: Boolean) = cups + if (sand) 10 else 0

private fun Journal.toUiState(now: GreekStep?): GreekUiState {
    val cups = settings.usual?.cups ?: 1
    val sand = settings.sand ?: false
    return GreekUiState(
        cups,
        settings.usual?.greekSugar ?: Sweetness.MEDIUM,
        settings.greek ?: GREEK_CUP,
        sand,
        settings.rises?.get(slot(cups, sand)),
        now
    )
}

class GreekViewModel(
    private val repository: JournalRepository,
    private val signals: Signals,
    time: () -> Long = SystemClock::elapsedRealtime
) : ViewModel() {
    private val now = MutableStateFlow<GreekStep?>(null)
    val uiState = combine(repository.journal, now) { journal, now -> journal.toUiState(now) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), repository.journal.value.toUiState(null))
    val timer = ShotTimer(signals, viewModelScope, time)

    fun begin() {
        now.value = GreekStep.MIX
    }
    fun close() {
        timer.cancel()
        now.value = null
    }
    fun next() = now.update { step -> step?.let { GreekStep.entries.getOrNull(it.ordinal + 1) } }

    fun startClock() = when (now.value) {
        GreekStep.HEAT -> timer.start(marks = listOf(Mark(repository.journal.value.toUiState(GreekStep.HEAT).soon) { signals.chime(1) }))

        GreekStep.SETTLE -> timer.start(
            marks = listOf(
                Mark(SETTLE.toFloat()) {
                    signals.chime(2)
                    finishClock(quiet = true)
                }
            )
        )

        else -> Unit
    }
    fun finishClock(quiet: Boolean = false) {
        if (!timer.running) return // it just ended by itself
        val seconds = timer.stop(quiet).toDouble()
        if (now.value == GreekStep.HEAT && seconds > 30) {
            repository.update {
                val state = toUiState(null)
                edit { copy(rises = rises.orEmpty() + (slot(state.cups, state.sand) to round(seconds, 1.0))) }
            }
        }
        next()
    }

    fun setCups(cups: Int) = repository.update { editUsual { copy(cups = cups) } }
    fun setSweetness(sweetness: Sweetness) = repository.update { editUsual { copy(greekSugar = sweetness) } }
    fun setSand(sand: Boolean) = repository.update { edit { copy(sand = sand) } }
    fun setCup(cup: GreekCup) = repository.update { edit { copy(greek = cup) } }
    fun reset() = repository.update { edit { copy(greek = null) } }

    override fun onCleared() = timer.cancel()
}
