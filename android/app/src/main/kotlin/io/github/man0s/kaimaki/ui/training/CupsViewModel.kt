package io.github.man0s.kaimaki.ui.training

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.man0s.kaimaki.data.JournalRepository
import io.github.man0s.kaimaki.device.Signals
import io.github.man0s.kaimaki.domain.Advice
import io.github.man0s.kaimaki.domain.Bean
import io.github.man0s.kaimaki.domain.BeanDetails
import io.github.man0s.kaimaki.domain.CupsRead
import io.github.man0s.kaimaki.domain.Journal
import io.github.man0s.kaimaki.domain.Kind
import io.github.man0s.kaimaki.domain.Match
import io.github.man0s.kaimaki.domain.Roast
import io.github.man0s.kaimaki.domain.Sense
import io.github.man0s.kaimaki.domain.Shot
import io.github.man0s.kaimaki.domain.cupTimes
import io.github.man0s.kaimaki.domain.matchTaste
import io.github.man0s.kaimaki.domain.newId
import io.github.man0s.kaimaki.domain.predictTime
import io.github.man0s.kaimaki.domain.profile
import io.github.man0s.kaimaki.domain.readCups
import io.github.man0s.kaimaki.domain.round
import io.github.man0s.kaimaki.ui.common.Mark
import io.github.man0s.kaimaki.ui.common.ShotTimer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/**
 * The tasting after the shot.
 * @property said What stood out in each cup
 * @property advice Set once the shot is saved
 */
data class CupsTasting(
    val said: List<Sense?> = listOf(null, null, null),
    val read: CupsRead? = null,
    val shot: Shot? = null,
    val advice: Advice? = null
) {
    val good get() = advice?.kind == Kind.GOOD
}

/**
 * @property times Seconds at which to change cups, and to stop
 * @property short The last shot ended before the third cup
 * @property tasting Null while there is nothing to taste
 */
data class CupsUiState(
    val bean: Bean?,
    val times: List<Float>,
    val usual: Pair<Float, Float>,
    val pre: Float,
    val short: Boolean = false,
    val tasting: CupsTasting? = null
)

private data class After(val short: Boolean = false, val tasting: CupsTasting? = null)

private fun Journal.toUiState(after: After): CupsUiState {
    val (from, to) = (bean?.roast ?: Roast.MEDIUM).profile.time
    // Your own usual time when the app knows it, otherwise the middle of the window for this roast
    val learned = bean?.let { bean -> bean.next.grind?.let { grind -> model(bean)?.let { predictTime(it, grind, bean.next.out, gear) } } }
    val total = (learned ?: ((from + to) / 2)).coerceIn(18.0, 60.0)
    return CupsUiState(
        bean,
        cupTimes(total).map {
            (it + pre).toFloat()
        },
        from.toFloat() to to.toFloat(),
        pre.toFloat(),
        after.short,
        after.tasting
    )
}

/** One shot in three cups */
class CupsViewModel(
    private val repository: JournalRepository,
    private val signals: Signals,
    time: () -> Long = SystemClock::elapsedRealtime
) : ViewModel() {
    private val after = MutableStateFlow(After())
    val uiState = combine(repository.journal, after) { journal, after -> journal.toUiState(after) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), repository.journal.value.toUiState(After()))
    val timer = ShotTimer(signals, viewModelScope, time)

    fun start() {
        val journal = repository.journal.value
        after.value = After()
        // One bell for each swap, three to stop
        val marks = journal.toUiState(After()).times.mapIndexed { i, at -> Mark(at) { signals.chime(if (i == 2) 3 else 1) } }
        timer.start(journal.pre.toFloat().takeIf { journal.settings.sound == true }, marks = marks)
    }
    fun stop() {
        if (!timer.running) return
        val times = repository.journal.value.toUiState(After()).times
        after.value = if (timer.stop() < times[1] + 1) After(short = true) else After(tasting = CupsTasting())
    }
    fun close() {
        after.value = After()
    }

    private fun taste(change: CupsTasting.() -> CupsTasting) = after.update { it.copy(tasting = it.tasting?.change()) }
    fun say(cup: Int, sense: Sense) = taste { copy(said = said.mapIndexed { i, before -> if (i == cup) sense else before }, read = null) }
    fun read() = taste { copy(read = readCups(said.filterNotNull())) }

    /** Which cup the whole shot reminds you of. That is a taste like any other, so the shot goes into the journal. */
    fun match(match: Match) {
        val journal = repository.journal.value
        val bean = journal.bean ?: return
        if (after.value.tasting?.shot != null) return
        val (taste, flags) = matchTaste(match)
        val shot = Shot(
            id = newId(), beanId = bean.id, at = System.currentTimeMillis(), recipe = bean.next,
            time = round(
                timer.elapsed.toDouble(),
                1.0
            ),
            taste = taste,
            flags = flags, grinderId = journal.grinder.id, pre = journal.pre.takeIf { it > 0 }
        )
        repository.update { addShot(shot) }
        taste { copy(shot = shot, advice = repository.journal.value.advise(shot)) }
    }
    fun use() {
        val tasting = after.value.tasting ?: return
        val shot = tasting.shot ?: return
        val advice = tasting.advice ?: return
        repository.update { follow(shot.beanId, advice).run { if (tasting.good) setBest(shot.beanId, shot) else this } }
        close()
    }
    fun addBean(details: BeanDetails) = repository.update { addBean(details, System.currentTimeMillis()) }

    override fun onCleared() = timer.cancel()
}
