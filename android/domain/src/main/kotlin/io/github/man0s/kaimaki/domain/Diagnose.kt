package io.github.man0s.kaimaki.domain

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class Kind { GOOD, UNDER, OVER, UNEVEN, WEAK, STRONG }

@Serializable
enum class Lever {
    @SerialName("none")
    NONE,

    @SerialName("prep")
    PREP,

    @SerialName("finer")
    FINER,

    @SerialName("coarser")
    COARSER,

    @SerialName("longer")
    LONGER,

    @SerialName("shorter")
    SHORTER,

    @SerialName("hotter")
    HOTTER,

    @SerialName("cooler")
    COOLER,

    @SerialName("water")
    WATER
}

/** Why a change should help */
enum class Why {
    PREP_AGAIN,
    CHANNELS,
    SLOW_SOUR,
    FAST_SOUR,
    SOUR_THIN,
    MORE_WATER,
    MORE_HEAT,
    AT_THE_EDGE,
    TOO_LONG,
    DRYING,
    FAST_BITTER,
    HEAVY_BITTER,
    LAST_GRAMS,
    LESS_HEAT,
    SHORT_ALREADY,
    WEAK_SHORTER,
    WEAK_FINER,
    STRONG_LONGER,
    STRONG_COARSER,
    TRIED_ALL,
    GOOD
}
enum class Note { STIR, HEADROOM, RESTING, FADING, CLEAN, DARK_ROAST }

/** Limits for another drink than an espresso */
data class Target(val ratio: Triple<Double, Double, Double>, val time: Pair<Double, Double>)

/**
 * @property unevenBefore The shot before this one was uneven too, so careful prep did not solve it
 * @property avoid Changes that made it worse lately
 * @property target Replaces the limits of the roast
 */
data class Tasted(
    val recipe: Recipe,
    val time: Double,
    val roast: Roast,
    val taste: Taste,
    val flags: List<Flag>,
    val gear: Gear,
    val daysOffRoast: Int? = null,
    val unevenBefore: Boolean = false,
    val model: GrindModel? = null,
    val avoid: List<Lever> = emptyList(),
    val target: Target? = null
) {
    internal val ratios get() = target?.ratio ?: ROASTS.getValue(roast).ratio
    internal val window get() = target?.time ?: ROASTS.getValue(roast).time
    internal val temps get() = ROASTS.getValue(roast).temp
}

data class Diagnosis(val kind: Kind, val lever: Lever, val why: Why, val next: Recipe, val notes: List<Note>)

private const val SOUR = -0.2
private const val BITTER = 0.2
private const val THIN = -0.25
private const val HEAVY = 0.25

private data class Rule(val kind: Kind, val lever: Lever, val why: Why)

/** Turns one tasted shot into one change. Only ever one, or you cannot tell what helped. */
fun diagnose(input: Tasted): Diagnosis {
    val (recipe, time, _, taste, flags) = input
    val ratios = input.ratios
    val temps = input.temps
    val window = input.window
    val ratio = recipe.out / recipe.dose
    val fast = time < window.first
    val slow = time > window.second
    val sour = taste.balance < SOUR
    val bitter = taste.balance > BITTER
    val thin = taste.strength < THIN
    val heavy = taste.strength > HEAVY
    val canLengthen = ratio < ratios.third - 0.05
    val canShorten = ratio > ratios.first + 0.05
    val canHeat = recipe.temp != null && recipe.temp < temps.third
    val canCool = recipe.temp != null && recipe.temp > temps.first
    val size = if (abs(taste.balance) > 0.6) 2 else 1

    // Every rule that fits, the most likely one first
    val rules = mutableListOf<Rule>()
    fun on(fits: Boolean, kind: Kind, lever: Lever, why: Why) {
        if (fits) rules += Rule(kind, lever, why)
    }

    if (Flag.BOTH in flags || Flag.UNEVEN in flags) {
        on(input.unevenBefore, Kind.UNEVEN, Lever.COARSER, Why.PREP_AGAIN)
        on(true, Kind.UNEVEN, Lever.PREP, Why.CHANNELS)
        on(true, Kind.UNEVEN, Lever.COARSER, Why.PREP_AGAIN)
    } else if (sour) {
        on(slow, Kind.UNEVEN, Lever.COARSER, Why.SLOW_SOUR)
        on(fast, Kind.UNDER, Lever.FINER, Why.FAST_SOUR)
        on(thin && !slow, Kind.UNDER, Lever.FINER, Why.SOUR_THIN)
        on(canLengthen, Kind.UNDER, Lever.LONGER, Why.MORE_WATER)
        on(canHeat, Kind.UNDER, Lever.HOTTER, Why.MORE_HEAT)
        on(true, Kind.UNDER, Lever.WATER, Why.AT_THE_EDGE)
    } else if (bitter || Flag.DRYING in flags) {
        on(slow, Kind.OVER, Lever.COARSER, Why.TOO_LONG)
        on(Flag.DRYING in flags, Kind.OVER, Lever.COARSER, Why.DRYING)
        on(fast, Kind.UNEVEN, Lever.PREP, Why.FAST_BITTER)
        on(heavy, Kind.OVER, Lever.COARSER, Why.HEAVY_BITTER)
        on(canShorten, Kind.OVER, Lever.SHORTER, Why.LAST_GRAMS)
        on(canCool, Kind.OVER, Lever.COOLER, Why.LESS_HEAT)
        on(true, Kind.OVER, Lever.COARSER, Why.SHORT_ALREADY)
    } else if (thin) {
        on(canShorten, Kind.WEAK, Lever.SHORTER, Why.WEAK_SHORTER)
        on(true, Kind.WEAK, Lever.FINER, Why.WEAK_FINER)
    } else if (heavy) {
        on(canLengthen, Kind.STRONG, Lever.LONGER, Why.STRONG_LONGER)
        on(true, Kind.STRONG, Lever.COARSER, Why.STRONG_COARSER)
    } else {
        on(true, Kind.GOOD, Lever.NONE, Why.GOOD)
    }

    val (kind, lever, reason) = rules.find { it.lever !in input.avoid } ?: Rule(rules.first().kind, Lever.WATER, Why.TRIED_ALL)
    // Ending up at the water because of what you tried is not the same as a recipe at its limits.
    val why = if (lever == Lever.WATER && rules.any { it.lever in input.avoid }) Why.TRIED_ALL else reason
    return Diagnosis(kind, lever, why, apply(input, lever, size), notes(input, kind))
}

private fun apply(input: Tasted, lever: Lever, size: Int): Recipe {
    val (recipe, time, _, _, _, gear) = input
    val ratio = input.ratios
    val window = input.window
    return when (lever) {
        Lever.FINER, Lever.COARSER -> {
            if (recipe.grind == null) return recipe
            val direction = if ((lever == Lever.FINER) == (gear.finer == Finer.LOWER)) -1 else 1
            var steps = size.toDouble()
            val model = input.model
            if (model != null && (time < window.first || time > window.second)) {
                val target = grindFor(model, (window.first + window.second) / 2, recipe.out)
                val learned = jsRound((target - recipe.grind) * direction / gear.grindStep)
                // Close to settings you have tried, trust the shots. Further out, go carefully.
                val most = if (predictTime(model, target, recipe.out, gear) == null) 4.0 else Double.POSITIVE_INFINITY
                steps = min(most, max(1.0, learned))
            }
            recipe.copy(grind = max(0.0, round(recipe.grind + direction * steps * gear.grindStep, 0.01)))
        }

        Lever.LONGER -> recipe.copy(out = round(min(recipe.out + recipe.dose * 0.2 * size, recipe.dose * ratio.third), 0.5))

        Lever.SHORTER -> recipe.copy(out = round(max(recipe.out - recipe.dose * 0.2 * size, recipe.dose * ratio.first), 0.5))

        Lever.HOTTER -> recipe.copy(temp = min(recipe.temp!! + size, input.temps.third))

        Lever.COOLER -> recipe.copy(temp = max(recipe.temp!! - size, input.temps.first))

        Lever.NONE, Lever.PREP, Lever.WATER -> recipe
    }
}

private fun notes(input: Tasted, kind: Kind): List<Note> = buildList {
    if (kind == Kind.UNEVEN) {
        add(Note.STIR)
        add(Note.HEADROOM)
    }
    if (input.daysOffRoast != null && kind != Kind.GOOD) {
        when (freshness(input.roast, input.daysOffRoast)) {
            Freshness.RESTING -> add(Note.RESTING)
            Freshness.FADING -> add(Note.FADING)
            Freshness.READY -> {}
        }
    }
    if (kind == Kind.OVER) {
        add(Note.CLEAN)
        if (input.roast == Roast.DARK) add(Note.DARK_ROAST)
    }
}
