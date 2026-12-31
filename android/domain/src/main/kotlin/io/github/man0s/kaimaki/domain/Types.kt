package io.github.man0s.kaimaki.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// The names in the file are those of the web app, so a backup from one opens in the other.
// A property without a default is always written, even when it is null: the web app expects it to be there.

@Serializable
enum class Roast {
    @SerialName("light")
    LIGHT,

    @SerialName("medium")
    MEDIUM,

    @SerialName("dark")
    DARK
}

/** Things tasted or seen that a point on the taste map cannot express. */
@Serializable
enum class Flag {
    @SerialName("both")
    BOTH,

    @SerialName("drying")
    DRYING,

    @SerialName("uneven")
    UNEVEN
}

@Serializable
enum class Verdict {
    @SerialName("better")
    BETTER,

    @SerialName("same")
    SAME,

    @SerialName("worse")
    WORSE
}

/** Which way the number moves when you grind finer */
@Serializable
enum class Finer {
    @SerialName("lower")
    LOWER,

    @SerialName("higher")
    HIGHER
}

/** Pulled for another drink */
@Serializable
enum class Drink {
    @SerialName("freddo")
    FREDDO
}

/**
 * @property balance -1 sour, 0 balanced, 1 bitter
 * @property strength -1 thin, 0 right, 1 too strong
 */
@Serializable
data class Taste(val balance: Double, val strength: Double)

/**
 * @property dose Dry coffee, grams
 * @property out Espresso in the cup, grams (not millilitres)
 * @property grind Number on the grinder, if it has one
 * @property temp Brew temperature in Celsius, if the machine can set it
 */
@Serializable
data class Recipe(val dose: Double, @SerialName("yield") val out: Double, val grind: Double?, val temp: Double?)

/** What was left in the bag, in grams, when you last said so */
@Serializable
data class Bag(val grams: Double, val at: Long)

/** The advice you are following. The next shot shows whether it helped. */
@Serializable
data class Trying(val shotId: String, val lever: Lever, val to: Recipe, val grinderId: String)

/** The recipe you settled on */
@Serializable
data class Best(val recipe: Recipe, val time: Double, val grinderId: String, val shotId: String, val pre: Double? = null)

/**
 * @property roastedOn ISO date, e.g. 2026-12-30
 * @property grinds Where these beans were on your other grinders. The current one is in [next].
 * @property freddoGrind How far the grind for a freddo is from [next], by grinder. It moves along when the espresso changes.
 * @property freddoTemp The same for the temperature
 */
@Serializable
data class Bean(
    val id: String,
    val name: String,
    val roast: Roast,
    val roastedOn: String?,
    val createdAt: Long,
    val next: Recipe,
    val best: Best? = null,
    val grinds: Map<String, Double>? = null,
    val freddoGrind: Map<String, Double>? = null,
    val freddoTemp: Double? = null,
    val bag: Bag? = null,
    val trying: Trying? = null
)

/** The change a shot tried, the shot it came from, and what you thought of it */
@Serializable
data class Trial(val lever: Lever, val from: String, val verdict: Verdict)

/**
 * @property time Seconds from pump on to pump off
 * @property grinderId Missing on shots from before there could be several grinders
 * @property pre Seconds of pre-infusion, part of [time]
 */
@Serializable
data class Shot(
    val id: String,
    val beanId: String,
    val at: Long,
    val recipe: Recipe,
    val time: Double,
    val taste: Taste?,
    val flags: List<Flag>,
    val grinderId: String? = null,
    val pre: Double? = null,
    val drink: Drink? = null,
    val trial: Trial? = null
)

@Serializable
data class Grinder(val id: String, val name: String, val finer: Finer, val grindStep: Double)

/** The grinder in use, and what the machine can do */
data class Gear(val finer: Finer, val grindStep: Double, val hasTemp: Boolean)
