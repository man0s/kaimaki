package io.github.man0s.kaimaki.domain

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/** Shots without a grinder came from this one. */
const val FIRST_GRINDER = "main"

/** Steps that real grinders have. Any other can be typed in. */
val GRIND_STEPS = listOf(0.05, 0.1, 0.2, 0.25, 0.5, 1.0, 2.0, 5.0)

/**
 * How one grinder behaves with one bean: ln(time / yield) = a + b * grind.
 * Flow changes by a roughly constant factor per step, which makes the logarithm a straight line.
 */
data class GrindModel(val a: Double, val b: Double, val from: Double, val to: Double)

private val Shot.clean get() = Flag.UNEVEN !in flags && Flag.BOTH !in flags

/** Learns from your shots, or returns null when they do not show a clear pattern yet. */
fun learnGrinder(shots: List<Shot>, dose: Double, gear: Gear): GrindModel? {
    val points = shots
        .filter { it.recipe.grind != null && abs(it.recipe.dose - dose) <= 0.5 && it.time > 5 && it.recipe.out > 0 && it.clean }
        .sortedByDescending { it.at }
        .take(20)
        .map { it.recipe.grind!! to ln(it.time / it.recipe.out) }
    if (points.size < 3) return null

    val mx = points.map { it.first }.average()
    val my = points.map { it.second }.average()
    val spread = points.map { (x) -> (x - mx) * (x - mx) }.average()
    if (spread == 0.0) return null

    val b = points.map { (x, y) -> (x - mx) * (y - my) }.average() / spread
    // Finer must mean slower. If the data says otherwise, something else changed between the shots.
    if (if (gear.finer == Finer.LOWER) b >= 0 else b <= 0) return null
    return GrindModel(my - b * mx, b, points.minOf { it.first }, points.maxOf { it.first })
}

/** Predicted time, or null too far away from anything you have tried. */
fun predictTime(model: GrindModel, grind: Double, out: Double, gear: Gear): Double? {
    val margin = max(model.to - model.from, gear.grindStep)
    if (grind < model.from - margin || grind > model.to + margin) return null
    return exp(model.a + model.b * grind) * out
}

/** The exact setting for a time. Your grinder may not be able to hit it, so count in steps from where you are. */
fun grindFor(model: GrindModel, time: Double, out: Double) = (ln(time / out) - model.a) / model.b

/** Moves beans to another grinder. A number means nothing on a different one, so each keeps its own. */
fun onGrinder(bean: Bean, from: String, to: String): Bean {
    if (from == to) return bean
    val grinds = bean.grinds.orEmpty() - to
    return bean.copy(
        grinds = if (bean.next.grind != null) grinds + (from to bean.next.grind) else grinds,
        next = bean.next.copy(grind = bean.grinds?.get(to))
    )
}

/**
 * @property seconds How much sooner the last shots ended
 * @property grind The setting that should bring the time back
 */
data class Drift(val seconds: Int, val grind: Double)

private fun flow(time: Double, recipe: Recipe) = ln(time / recipe.out)
private const val FASTER = 0.12

/**
 * Beans run faster as they age. Notices when the last two shots both ran clearly faster than before at the same setting.
 * Expects shots from one grinder.
 */
fun findDrift(shots: List<Shot>, next: Recipe, gear: Gear, best: Best?, model: GrindModel?): Drift? {
    if (next.grind == null) return null
    fun alike(r: Recipe) = r.grind == next.grind && abs(r.dose - next.dose) <= 0.5
    val clean = shots.filter { it.time > 5 && it.clean }.sortedByDescending { it.at }
    val last = clean.take(2)
    if (last.size < 2 || !last.all { alike(it.recipe) }) return null
    // Taste wins: a faster shot that is not sour or thin needs no fixing.
    last[0].taste?.let { if (it.balance > 0.2 || (it.balance >= -0.2 && it.strength >= -0.25)) return null }

    val earlier = clean.drop(2).filter { alike(it.recipe) }.take(5).map { flow(it.time, it.recipe) }.sorted()
    val usual = when {
        best != null && alike(best.recipe) -> flow(best.time, best.recipe)
        earlier.size >= 2 -> earlier[earlier.size / 2]
        else -> return null
    }
    if (last.any { flow(it.time, it.recipe) > usual - FASTER }) return null

    val now = last.map { flow(it.time, it.recipe) }.average()
    val steps = if (model != null) min(4.0, max(1.0, jsRound((usual - now) / (abs(model.b) * gear.grindStep)))) else 1.0
    val grind = max(0.0, round(next.grind + (if (gear.finer == Finer.LOWER) -1 else 1) * steps * gear.grindStep, 0.01))
    return if (grind == next.grind) null else Drift(jsRound((exp(usual) - exp(now)) * next.out).toInt(), grind)
}
