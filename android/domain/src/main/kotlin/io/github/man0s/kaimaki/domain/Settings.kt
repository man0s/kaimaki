package io.github.man0s.kaimaki.domain

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

/** What you picked last time, so your usual is ready */
@Serializable
data class Usual(
    val freddo: FreddoKind? = null,
    val freddoSugar: Sweetness? = null,
    val cups: Int? = null,
    val greekSugar: Sweetness? = null
)

/**
 * @property rises Seconds until the foam last rose, by number of cups. In sand ten places further on.
 * @property palate Cups named correctly out of three in the last blind tasting
 * @property pre Seconds of pre-infusion
 * @property freddoDose Grams of coffee for a freddo, when not the same as for an espresso
 * @property freddo Grams of espresso for a freddo
 * @property milk Millilitres of cold milk on a freddo cappuccino
 * @property greek For one cup
 * @property sound The machine can be heard while a shot runs
 * @property sand Greek coffee in hot sand instead of on the stove
 * @property backupAt When the last backup was saved, or put off
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class Settings(
    @EncodeDefault val grinders: List<Grinder> = listOf(Grinder(FIRST_GRINDER, "", Finer.LOWER, 1.0)),
    @EncodeDefault val grinderId: String = FIRST_GRINDER,
    @EncodeDefault val hasTemp: Boolean = false,
    @EncodeDefault val dose: Double = 18.0,
    @EncodeDefault val activeBeanId: String? = null,
    val rises: Map<Int, Double>? = null,
    val palate: Int? = null,
    val pre: Double? = null,
    val freddoDose: Double? = null,
    val freddo: Double? = null,
    val milk: Double? = null,
    val greek: GreekCup? = null,
    val sound: Boolean? = null,
    val sand: Boolean? = null,
    val usual: Usual? = null,
    val backupAt: Long? = null
)
