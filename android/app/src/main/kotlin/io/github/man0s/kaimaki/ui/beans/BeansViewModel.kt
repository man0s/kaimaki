package io.github.man0s.kaimaki.ui.beans

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.man0s.kaimaki.data.BackupFiles
import io.github.man0s.kaimaki.data.JournalRepository
import io.github.man0s.kaimaki.domain.Bean
import io.github.man0s.kaimaki.domain.BeanDetails
import io.github.man0s.kaimaki.domain.Drink
import io.github.man0s.kaimaki.domain.Finer
import io.github.man0s.kaimaki.domain.Flag
import io.github.man0s.kaimaki.domain.Journal
import io.github.man0s.kaimaki.domain.Left
import io.github.man0s.kaimaki.domain.Recipe
import io.github.man0s.kaimaki.domain.Shot
import io.github.man0s.kaimaki.domain.predictTime
import io.github.man0s.kaimaki.domain.toBackup
import io.github.man0s.kaimaki.ui.review.Reviewer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * @property tasted Shots with a place on the taste map
 * @property perStep Seconds that one finer step on the grinder adds
 * @property unsaved Shots without a backup, when there are enough to say something
 */
data class BeansUiState(
    val journal: Journal,
    val bean: Bean?,
    val shots: List<Shot>,
    val tasted: List<Shot>,
    val left: Left?,
    val perStep: Double?,
    val unsaved: Int?
)

fun Journal.toBeansUiState(): BeansUiState {
    val bean = bean
    val shots = bean?.let { shotsOf(it.id) }.orEmpty()
    return BeansUiState(
        journal = this,
        bean = bean,
        shots = shots,
        tasted = shots.filter { it.taste != null && Flag.BOTH !in it.flags },
        left = bean?.let(::left),
        perStep = bean?.let(::perStep),
        unsaved = unsaved.takeIf { shouldBackUp }
    )
}

private fun Journal.perStep(bean: Bean): Double? {
    val model = model(bean) ?: return null
    val from = (model.from + model.to) / 2
    val finer = from + if (gear.finer == Finer.LOWER) -gear.grindStep else gear.grindStep
    val now = predictTime(model, from, bean.next.out, gear) ?: return null
    return predictTime(model, finer, bean.next.out, gear)?.minus(now)
}

class BeansViewModel(private val repository: JournalRepository, private val files: BackupFiles) : ViewModel() {
    val uiState = repository.journal.map { it.toBeansUiState() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), repository.journal.value.toBeansUiState())
    val reviewer = Reviewer(repository)

    fun choose(id: String) = repository.update { edit { copy(activeBeanId = id) } }
    fun save(bean: Bean?, details: BeanDetails) = repository.update {
        val now = System.currentTimeMillis()
        if (bean == null) addBean(details, now) else editBean(bean.id, details, now)
    }
    fun remove(bean: Bean) = repository.update { removeBean(bean.id) }
    fun remove(shot: Shot) = repository.update { removeShot(shot.id) }
    fun setBest(bean: Bean, shot: Shot?) = repository.update { setBest(bean.id, shot) }
    fun brewAgain(bean: Bean, recipe: Recipe, grinderId: String?, drink: Drink? = null) = repository.update {
        if (drink == null) brewAgain(bean.id, recipe, grinderId) else freddoAgain(bean.id, recipe, grinderId)
    }

    fun backUp(uri: Uri) {
        viewModelScope.launch {
            val journal = repository.journal.value
            if (files.write(uri, journal.toBackup())) markSaved()
        }
    }

    /** Says nothing about backups for a while. */
    fun markSaved() = repository.update { edit { copy(backupAt = System.currentTimeMillis()) } }
}
