package io.github.man0s.kaimaki.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Greek coffee is ordered by its sugar: sketos, me oligi, metrios, glykos. In level teaspoons for one cup, and for a freddo or a frappé. */
@Serializable
enum class Sweetness(val sugar: Double, val coldSugar: Double) {
    @SerialName("none")
    NONE(0.0, 0.0),

    @SerialName("little")
    LITTLE(0.5, 1.0),

    @SerialName("medium")
    MEDIUM(1.0, 2.0),

    @SerialName("sweet")
    SWEET(2.0, 4.0)
}

/** Water in ml and coffee in g */
@Serializable
data class GreekCup(val water: Double, val coffee: Double)
data class GreekRecipe(val water: Double, val coffee: Double, val sugar: Double)

/** One small cup is about 65 ml of cold water and 7 g of coffee, a heaped teaspoon. */
val GREEK_CUP = GreekCup(65.0, 7.0)

/** Coffee to water for a Greek coffee */
val GREEK_RATIO = 8.0 to 10.0

fun greekRecipe(cups: Int, sweetness: Sweetness, cup: GreekCup = GREEK_CUP) = GreekRecipe(
    cup.water * cups,
    cup.coffee * cups,
    sweetness.sugar * cups
)

@Serializable
enum class FreddoKind {
    @SerialName("espresso")
    ESPRESSO,

    @SerialName("cappuccino")
    CAPPUCCINO,

    @SerialName("frappe")
    FRAPPE
}

/** @property seconds For the steps that run on a clock */
enum class FreddoStep(val seconds: Int? = null) { PULL, SUGAR, SHAKE(15), STRAIN, MILK(30), ENJOY, MIX, FROTH(15), FILL, SIP }

/** Coffee to espresso for a freddo. Longer than a usual double, but not weak, because the ice adds water too. */
val FREDDO_RATIO = 2.5 to 3.0

/** Grams of espresso for one freddo: 18 g of coffee give 45 g. */
fun freddoYield(dose: Double) = jsRound(dose * FREDDO_RATIO.first)

/** ml, cold */
const val FREDDO_MILK = 100.0

fun freddoSteps(kind: FreddoKind, sweetness: Sweetness): List<FreddoStep> = if (kind == FreddoKind.FRAPPE) {
    listOf(FreddoStep.MIX, FreddoStep.FROTH, FreddoStep.FILL, FreddoStep.SIP)
} else {
    listOfNotNull(
        FreddoStep.PULL,
        FreddoStep.SUGAR.takeIf { sweetness != Sweetness.NONE },
        FreddoStep.SHAKE,
        FreddoStep.STRAIN,
        FreddoStep.MILK.takeIf { kind == FreddoKind.CAPPUCCINO },
        FreddoStep.ENJOY
    )
}

/** How long a shot takes when it runs to another weight at the same grind. The first drops take equally long. */
fun timeFor(time: Double, from: Double, to: Double, soak: Double) = jsRound(soak + (time - soak) * to / from)

/** Seconds before the first drops fall */
const val SOAK = 5.0

/** What to aim for with a freddo: a longer shot, which also takes longer. Without pre-infusion. */
fun freddoTarget(roast: Roast, dose: Double, out: Double): Target {
    val (ratio, _, time) = roast.profile
    fun longer(s: Double) = timeFor(s, dose * ratio.second, out, SOAK)
    return Target(Triple(2.0, FREDDO_RATIO.first, FREDDO_RATIO.second), longer(time.first) to longer(time.second))
}

/** Level teaspoons of instant coffee for one frappé */
const val FRAPPE_COFFEE = 2.0

/** Seconds of rest before drinking, so the grounds sink */
const val SETTLE = 120
