package io.github.man0s.kaimaki.ui.training

import androidx.lifecycle.ViewModel
import io.github.man0s.kaimaki.data.JournalRepository
import io.github.man0s.kaimaki.domain.Blind
import io.github.man0s.kaimaki.domain.Sample
import io.github.man0s.kaimaki.domain.readBlind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class SensesStage { INTRO, SOUR, BITTER, DRYING, SHUFFLE, GUESS, CHECK, RESULT }

/**
 * @property last Cups named correctly in the last blind tasting
 * @property said What you called each cup
 * @property right Whether that was right
 */
data class SensesUiState(
    val stage: SensesStage = SensesStage.INTRO,
    val last: Int? = null,
    val said: List<Sample?> = listOf(null, null, null),
    val right: List<Boolean?> = listOf(null, null, null)
) {
    /** The drink on the table, if there is one */
    val sample: Sample? get() = when (stage) {
        SensesStage.INTRO, SensesStage.SOUR -> Sample.SOUR
        SensesStage.BITTER -> Sample.BITTER
        SensesStage.DRYING -> Sample.DRYING
        else -> null
    }
    val outcome: Blind? get() = if (stage == SensesStage.RESULT) readBlind(said.filterNotNull(), right.filterNotNull()) else null
}

/** Sour, bitter or drying: get to know them, then taste without looking. */
class SensesViewModel(private val repository: JournalRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(SensesUiState(last = repository.journal.value.settings.palate))
    val uiState = _uiState.asStateFlow()

    fun next() {
        val stage = SensesStage.entries.getOrNull(_uiState.value.stage.ordinal + 1) ?: return
        _uiState.update { it.copy(stage = stage) }
        if (stage == SensesStage.RESULT) {
            val score = _uiState.value.right.count { it == true }
            repository.update { edit { copy(palate = score) } }
        }
    }

    /** One step back. @return false at the start */
    fun back(): Boolean {
        val stage = _uiState.value.stage
        if (stage == SensesStage.INTRO || stage == SensesStage.RESULT) return false
        _uiState.update { it.copy(stage = SensesStage.entries[stage.ordinal - 1]) }
        return true
    }
    fun shuffle() = _uiState.update { SensesUiState(SensesStage.SHUFFLE, it.last) }
    fun say(cup: Int, sample: Sample) = _uiState.update { it.copy(said = it.said.with(cup, sample)) }
    fun check(cup: Int, right: Boolean) = _uiState.update { it.copy(right = it.right.with(cup, right)) }

    private fun <T> List<T>.with(index: Int, value: T) = mapIndexed { i, before -> if (i == index) value else before }
}
