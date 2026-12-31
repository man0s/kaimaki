package io.github.man0s.kaimaki.domain

import java.util.UUID
import kotlin.math.max

/** Shots without a backup before the app says something */
private const val REMIND = 20

/**
 * Advice about one shot, in the light of the ones before it.
 *
 * @property from The recipe the change starts from
 * @property undo The last change, when it made things worse and is taken back
 */
data class Advice(val diagnosis: Diagnosis, val from: Recipe, val shotId: String, val undo: Lever? = null) {
    val kind get() = diagnosis.kind
    val lever get() = diagnosis.lever
    val next get() = diagnosis.next
}

/** Times as they would be without pre-infusion */
private fun Shot.withoutPre() = copy(time = time - (pre ?: 0.0))
private fun Best.withoutPre() = copy(time = time - (pre ?: 0.0))

/**
 * What you write down about beans.
 * @property roastedOn ISO date
 * @property bag Grams left in the bag
 */
data class BeanDetails(val name: String, val roast: Roast, val roastedOn: String?, val bag: Double?)

fun newId(): String = UUID.randomUUID().toString()

/**
 * Your beans, shots and settings, newest first. It never changes: every edit returns a new journal.
 */
data class Journal(val beans: List<Bean> = emptyList(), val shots: List<Shot> = emptyList(), val settings: Settings = Settings()) {
    /** The beans in the hopper */
    val bean: Bean? = beans.find { it.id == settings.activeBeanId } ?: beans.firstOrNull()
    val grinder: Grinder = settings.grinders.find { it.id == settings.grinderId } ?: settings.grinders.first()
    val gear: Gear = gearOf(grinder)
    val pre: Double get() = settings.pre ?: 0.0

    /** Grams of coffee for the next shot */
    val dose: Double get() = bean?.next?.dose ?: settings.dose

    /** The recipe for the next freddo. Grind and temperature follow the espresso, plus what your freddos taught you. */
    val freddoRecipe: Recipe
        get() {
            val dose = settings.freddoDose ?: dose
            return Recipe(
                dose = dose,
                out = settings.freddo ?: freddoYield(dose),
                grind = bean?.next?.grind?.let { max(0.0, round(it + (bean.freddoGrind?.get(grinder.id) ?: 0.0), 0.01)) },
                temp = bean?.next?.temp?.let { it + (bean.freddoTemp ?: 0.0) }
            )
        }

    /** Shots since the last backup */
    val unsaved: Int get() = shots.count { it.at > (settings.backupAt ?: 0) }
    val shouldBackUp: Boolean get() = unsaved >= REMIND

    private fun gearOf(grinder: Grinder) = Gear(grinder.finer, grinder.grindStep, settings.hasTemp)

    fun shotsOf(beanId: String): List<Shot> = shots.filter { it.beanId == beanId }

    /** Shots to learn from. A freddo runs longer, which would make the grinder look faster than it is. */
    private fun shotsOn(bean: Bean, grinderId: String) = shotsOf(bean.id)
        .filter { it.drink == null && (it.grinderId ?: FIRST_GRINDER) == grinderId }
        .map { it.withoutPre() }

    fun model(bean: Bean, on: Grinder = grinder): GrindModel? = learnGrinder(shotsOn(bean, on.id), bean.next.dose, gearOf(on))

    fun drift(bean: Bean): Drift? {
        val best = bean.best?.takeIf { it.grinderId == grinder.id }?.withoutPre()
        return findDrift(shotsOn(bean, grinder.id), bean.next, gear, best, model(bean))
    }

    fun left(bean: Bean): Left? = coffeeLeft(bean, shots)

    /** The change being tried, unless you have changed the recipe since */
    fun trying(bean: Bean): Trying? = bean.trying?.takeIf { trying ->
        trying.grinderId == grinder.id && trying.to == bean.next && shots.any { it.id == trying.shotId }
    }

    fun advise(shot: Shot): Advice? {
        val bean = beans.find { it.id == shot.beanId } ?: return null
        val taste = shot.taste ?: return null
        val on = settings.grinders.find { it.id == (shot.grinderId ?: FIRST_GRINDER) } ?: grinder
        // What helps an espresso says little about a longer shot, so a freddo starts fresh.
        val avoid = if (shot.drink != null) {
            emptyList()
        } else {
            shotsOn(bean, shot.grinderId ?: FIRST_GRINDER)
                .filter { it.at <= shot.at }
                .take(5)
                .mapNotNull { earlier -> earlier.trial?.takeIf { it.verdict == Verdict.WORSE }?.lever }
        }
        fun about(it: Shot, tasted: Taste) = diagnose(
            Tasted(
                recipe = it.recipe,
                time = it.withoutPre().time,
                roast = bean.roast,
                taste = tasted,
                flags = it.flags,
                gear = gearOf(on),
                daysOffRoast = daysOffRoast(bean.roastedOn, shot.at),
                unevenBefore = shots.find { earlier -> earlier.beanId == it.beanId && earlier.at < it.at }
                    ?.flags?.any { flag -> flag != Flag.DRYING } ?: false,
                model = if (it.drink == null) model(bean, on) else null,
                avoid = avoid,
                target = if (it.drink == null) null else freddoTarget(bean.roast, it.recipe.dose, it.recipe.out)
            )
        )
        val advice = about(shot, taste)
        // It got worse: go back to where it was better, and turn something else from there.
        val trial = shot.trial
        if (trial?.verdict == Verdict.WORSE && trial.lever != Lever.PREP && advice.kind != Kind.GOOD) {
            val base = shots.find { it.id == trial.from }
            if (base?.taste != null) return Advice(about(base, base.taste), base.recipe, base.id, trial.lever)
        }
        return Advice(advice, shot.recipe, shot.id)
    }

    // Edits. Those about beans take an id, and do nothing when the beans are gone.

    fun edit(change: Settings.() -> Settings): Journal = copy(settings = settings.change())

    fun editUsual(change: Usual.() -> Usual): Journal = edit { copy(usual = (usual ?: Usual()).change()) }

    fun editBean(id: String, change: Bean.() -> Bean): Journal = copy(beans = beans.map { if (it.id == id) it.change() else it })

    fun setNext(beanId: String, next: Recipe): Journal = editBean(beanId) { copy(next = next) }

    fun addBean(bean: Bean): Journal = copy(beans = listOf(bean) + beans, settings = settings.copy(activeBeanId = bean.id))

    fun addBean(details: BeanDetails, now: Long): Journal = addBean(
        Bean(
            id = newId(),
            name = details.name,
            roast = details.roast,
            roastedOn = details.roastedOn,
            createdAt = now,
            // The grinder number carries over from the last beans: a better guess than none.
            next = startRecipe(details.roast, settings.dose, gear).copy(grind = bean?.next?.grind),
            bag = details.bag?.takeIf { it > 0 }?.let { Bag(it, now) }
        )
    )

    fun editBean(id: String, details: BeanDetails, now: Long): Journal {
        val before = beans.find { it.id == id }?.let(::left)?.grams
        return editBean(id) {
            copy(
                name = details.name,
                roast = details.roast,
                roastedOn = details.roastedOn,
                // Only a new number starts a new count.
                bag = if (details.bag == before) bag else details.bag?.takeIf { it > 0 }?.let { Bag(it, now) }
            )
        }
    }

    fun addShared(shared: Shared, now: Long): Journal = addBean(
        Bean(
            id = newId(),
            name = shared.name,
            roast = shared.roast,
            roastedOn = null,
            createdAt = now,
            next = shared.recipe.copy(grind = null, temp = shared.recipe.temp.takeIf { settings.hasTemp })
        )
    )

    fun removeBean(id: String): Journal = copy(beans = beans.filter { it.id != id }, shots = shots.filter { it.beanId != id })

    fun addShot(shot: Shot): Journal {
        val added = copy(shots = listOf(shot) + shots)
        // Only the first shot after a change can say whether it helped.
        return if (shot.drink == null) added.editBean(shot.beanId) { copy(trying = null) } else added
    }

    /** A shot you tasted later */
    fun updateShot(shot: Shot): Journal = copy(shots = shots.map { if (it.id == shot.id) shot else it })

    fun removeShot(id: String): Journal = copy(shots = shots.filter { it.id != id })

    /** Takes the advice, and remembers it so the next shot can tell whether it helped. */
    fun follow(beanId: String, advice: Advice): Journal = editBean(beanId) {
        val worthAsking = advice.lever != Lever.NONE && advice.lever != Lever.WATER
        copy(
            next = advice.next,
            trying = if (worthAsking) Trying(advice.shotId, advice.lever, advice.next, grinder.id) else null
        )
    }

    /** Changes the next freddo and leaves the espresso alone. */
    fun setFreddo(beanId: String, recipe: Recipe): Journal = editBean(beanId) {
        val offsets = freddoGrind.orEmpty()
        val warmer = if (recipe.temp != null && next.temp != null) recipe.temp - next.temp else freddoTemp
        copy(
            freddoGrind = if (recipe.grind != null && next.grind != null) {
                offsets + (grinder.id to round(recipe.grind - next.grind, 0.01))
            } else {
                offsets
            },
            freddoTemp = warmer?.takeIf { it != 0.0 }
        )
    }.edit {
        copy(
            freddoDose = recipe.dose.takeIf { it != this@Journal.dose },
            freddo = recipe.out.takeIf { it != freddoYield(recipe.dose) }
        )
    }

    /** Goes back to an earlier recipe, and to the grinder it was made on if you still have it. */
    fun brewAgain(beanId: String, recipe: Recipe, grinderId: String?): Journal {
        val on = grinderId ?: FIRST_GRINDER
        return with(useGrinder(on)) {
            editBean(beanId) { copy(next = if (on == grinder.id) recipe else recipe.copy(grind = next.grind)) }
        }
    }

    /** The same for a freddo, which leaves the espresso alone */
    fun freddoAgain(beanId: String, recipe: Recipe, grinderId: String?): Journal {
        val on = grinderId ?: FIRST_GRINDER
        return with(useGrinder(on)) { setFreddo(beanId, if (on == grinder.id) recipe else recipe.copy(grind = null)) }
    }

    fun setBest(beanId: String, shot: Shot?): Journal = editBean(beanId) {
        copy(best = shot?.let { Best(it.recipe, it.time, it.grinderId ?: FIRST_GRINDER, it.id, it.pre) })
    }

    /** Follows the beans as they age. The recipe you settled on moves along, or it would be out of date. */
    fun followDrift(beanId: String, drift: Drift): Journal = editBean(beanId) {
        val moves = best != null && best.grinderId == grinder.id && best.recipe.grind == next.grind
        copy(
            next = next.copy(grind = drift.grind),
            best = if (moves) best.copy(recipe = best.recipe.copy(grind = drift.grind)) else best,
            trying = null
        )
    }

    fun editGrinder(change: Grinder.() -> Grinder): Journal = edit {
        copy(
            grinders = grinders.map {
                if (it.id ==
                    grinder.id
                ) {
                    it.change()
                } else {
                    it
                }
            }
        )
    }

    /** Does nothing when there is no such grinder any more. */
    fun useGrinder(id: String): Journal {
        if (id == grinder.id || settings.grinders.none { it.id == id }) return this
        return copy(beans = beans.map { onGrinder(it, grinder.id, id) }, settings = settings.copy(grinderId = id))
    }

    fun addGrinder(id: String = newId()): Journal = edit { copy(grinders = grinders + Grinder(id, "", Finer.LOWER, 1.0)) }.useGrinder(id)

    fun removeGrinder(id: String): Journal {
        val rest = settings.grinders.filter { it.id != id }
        if (rest.isEmpty()) return this
        return (if (grinder.id == id) useGrinder(rest.first().id) else this).edit { copy(grinders = rest) }
    }

    /** Adds what is in a backup, and replaces what is in both. */
    fun restore(backup: Backup): Journal {
        // The numbers of all beans have to belong to the grinder in use afterwards.
        val theirs = backup.settings
        val to = theirs?.grinderId ?: grinder.id
        val beanIds = backup.beans.map { it.id }.toSet()
        val shotIds = backup.shots.map { it.id }.toSet()
        val merged = theirs?.copy(
            grinders = theirs.grinders + settings.grinders.filter { mine -> theirs.grinders.none { it.id == mine.id } }
        ) ?: settings
        val mine = beans.filter { it.id !in beanIds }.map { onGrinder(it, grinder.id, to) }
        val restored = if (theirs != null) backup.beans else backup.beans.map { onGrinder(it, FIRST_GRINDER, to) }
        return Journal(
            beans = (mine + restored).sortedByDescending { it.createdAt },
            shots = (shots.filter { it.id !in shotIds } + backup.shots).sortedByDescending { it.at },
            // Shots that came from a file are already in a backup.
            settings = merged.copy(backupAt = (backup.shots.map { it.at } + listOfNotNull(merged.backupAt)).maxOrNull())
        )
    }
}
