package io.github.man0s.kaimaki.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import kotlin.math.floor
import kotlin.math.max

/**
 * @property ratio Yield divided by dose: least, start, most
 * @property rest Days after roasting when the beans are usually at their best
 */
data class RoastProfile(
    val ratio: Triple<Double, Double, Double>,
    val temp: Triple<Double, Double, Double>,
    val time: Pair<Double, Double>,
    val rest: Pair<Int, Int>
)

/** Starting points and limits. Rules of thumb, not laws: taste always wins. */
val ROASTS = mapOf(
    Roast.LIGHT to RoastProfile(Triple(2.0, 2.5, 3.0), Triple(92.0, 94.0, 96.0), 25.0 to 40.0, 14 to 45),
    Roast.MEDIUM to RoastProfile(Triple(1.7, 2.0, 2.5), Triple(90.0, 92.0, 94.0), 24.0 to 34.0, 8 to 35),
    Roast.DARK to RoastProfile(Triple(1.3, 1.8, 2.2), Triple(86.0, 89.0, 91.0), 20.0 to 30.0, 5 to 25)
)
val Roast.profile get() = ROASTS.getValue(this)

/** Halves go up, as in the web app */
internal fun jsRound(value: Double) = floor(value + 0.5)
fun round(value: Double, step: Double): Double = Math.round(jsRound(value / step) * step * 1000) / 1000.0

fun startRecipe(roast: Roast, dose: Double, gear: Gear) =
    Recipe(dose, round(dose * roast.profile.ratio.second, 0.5), null, if (gear.hasTemp) roast.profile.temp.second else null)

/** Changes the dose and keeps the ratio, so the strength stays the same. */
fun scale(recipe: Recipe, dose: Double) = recipe.copy(dose = dose, out = round(recipe.out / recipe.dose * dose, 0.5))

fun daysOffRoast(roastedOn: String?, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): Int? {
    val roasted = try {
        LocalDate.parse(roastedOn ?: return null)
    } catch (_: DateTimeParseException) {
        return null
    }
    return ChronoUnit.DAYS.between(roasted, Instant.ofEpochMilli(now).atZone(zone).toLocalDate()).toInt().takeIf { it >= 0 }
}

enum class Freshness { RESTING, READY, FADING }

fun freshness(roast: Roast, days: Int): Freshness {
    val (from, to) = roast.profile.rest
    return if (days < from) {
        Freshness.RESTING
    } else if (days > to) {
        Freshness.FADING
    } else {
        Freshness.READY
    }
}

data class Left(val grams: Double, val shots: Int)

/** Coffee left in the bag. Counts doses only, so a grinder that keeps some makes it a little less. */
fun coffeeLeft(bean: Bean, shots: List<Shot>): Left? {
    val (grams, at) = bean.bag ?: return null
    val left = max(0.0, round(grams - shots.filter { it.beanId == bean.id && it.at > at }.sumOf { it.recipe.dose }, 0.5))
    return Left(left, floor(left / bean.next.dose).toInt())
}
