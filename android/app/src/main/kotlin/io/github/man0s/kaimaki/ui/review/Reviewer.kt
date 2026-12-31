package io.github.man0s.kaimaki.ui.review

import io.github.man0s.kaimaki.data.JournalRepository
import io.github.man0s.kaimaki.domain.Advice
import io.github.man0s.kaimaki.domain.Bean
import io.github.man0s.kaimaki.domain.Drink
import io.github.man0s.kaimaki.domain.Flag
import io.github.man0s.kaimaki.domain.Journal
import io.github.man0s.kaimaki.domain.Kind
import io.github.man0s.kaimaki.domain.Recipe
import io.github.man0s.kaimaki.domain.Shot
import io.github.man0s.kaimaki.domain.Taste
import io.github.man0s.kaimaki.domain.Trial
import io.github.man0s.kaimaki.domain.Trying
import io.github.man0s.kaimaki.domain.Verdict
import io.github.man0s.kaimaki.domain.newId
import io.github.man0s.kaimaki.domain.round
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * A shot that is being tasted.
 * @property saved Already in the journal, but not tasted yet
 * @property trying What you changed after the last shot, if this one can tell whether it helped
 * @property advice Set once the shot is saved
 */
data class Review(
    val bean: Bean,
    val recipe: Recipe,
    val time: Double,
    val out: Double,
    val drink: Drink? = null,
    val saved: Shot? = null,
    val trying: Trying? = null,
    val taste: Taste? = null,
    val flags: Set<Flag> = emptySet(),
    val verdict: Verdict? = null,
    val advice: Advice? = null
) {
    val good get() = advice?.kind == Kind.GOOD
    val tasted get() = taste != null || flags.isNotEmpty()
}

/** Asks how a shot tastes, writes it down and says what to change. Shared by the screens that make shots. */
class Reviewer(private val repository: JournalRepository, private val now: () -> Long = System::currentTimeMillis) {
    private val _review = MutableStateFlow<Review?>(null)
    val review = _review.asStateFlow()

    /** A shot that was just made. Without a recipe it was the next espresso. */
    fun open(seconds: Double, recipe: Recipe? = null, drink: Drink? = null) {
        val journal = repository.journal.value
        val bean = journal.bean ?: return
        val brewed = recipe ?: bean.next
        _review.value =
            Review(bean, brewed, round(seconds, 1.0), brewed.out, drink, trying = if (drink == null) journal.trying(bean) else null)
    }

    /** A shot from the journal that was not tasted yet */
    fun open(shot: Shot) {
        val bean = repository.journal.value.beans.find { it.id == shot.beanId } ?: return
        _review.value = Review(bean, shot.recipe, shot.time, shot.recipe.out, shot.drink, shot)
    }

    fun change(change: Review.() -> Review) = _review.update { it?.change() }

    fun close() {
        _review.value = null
    }

    fun save() {
        val review = _review.value ?: return
        val journal = repository.journal.value
        val shot = (review.saved ?: review.newShot(journal)).copy(
            time = review.time,
            recipe = review.recipe.copy(out = review.out),
            taste = review.taste ?: if (review.flags.isEmpty()) null else Taste(0.0, 0.0),
            flags = Flag.entries.filter { it in review.flags },
            trial = if (review.trying != null && review.verdict != null) {
                Trial(review.trying.lever, review.trying.shotId, review.verdict)
            } else {
                null
            }
        )
        repository.update { if (review.saved != null) updateShot(shot) else addShot(shot) }
        val advice = repository.journal.value.advise(shot)
        if (advice == null) close() else _review.value = review.copy(saved = shot, advice = advice)
    }

    private fun Review.newShot(journal: Journal) = Shot(
        id = newId(),
        beanId = bean.id,
        at = now(),
        recipe = recipe,
        time = time,
        taste = null,
        flags = emptyList(),
        grinderId = journal.grinder.id,
        pre = journal.pre.takeIf { it > 0 },
        drink = drink
    )

    /** Takes the advice for the next shot. A good one becomes the recipe to go back to. */
    fun use() {
        val review = _review.value ?: return
        val advice = review.advice ?: return
        repository.update {
            when {
                review.drink != null -> setFreddo(review.bean.id, advice.next)
                review.good -> follow(review.bean.id, advice).setBest(review.bean.id, review.saved)
                else -> follow(review.bean.id, advice)
            }
        }
        close()
    }
}
