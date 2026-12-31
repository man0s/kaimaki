package io.github.man0s.kaimaki.ui.common

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.man0s.kaimaki.R
import io.github.man0s.kaimaki.domain.CupsRead
import io.github.man0s.kaimaki.domain.FIRST_GRINDER
import io.github.man0s.kaimaki.domain.Flag
import io.github.man0s.kaimaki.domain.FreddoKind
import io.github.man0s.kaimaki.domain.Grinder
import io.github.man0s.kaimaki.domain.Lever
import io.github.man0s.kaimaki.domain.Match
import io.github.man0s.kaimaki.domain.Note
import io.github.man0s.kaimaki.domain.Recipe
import io.github.man0s.kaimaki.domain.Roast
import io.github.man0s.kaimaki.domain.Sample
import io.github.man0s.kaimaki.domain.Sense
import io.github.man0s.kaimaki.domain.Shot
import io.github.man0s.kaimaki.domain.Sweetness
import io.github.man0s.kaimaki.domain.Taste
import io.github.man0s.kaimaki.domain.Verdict
import io.github.man0s.kaimaki.domain.Why
import io.github.man0s.kaimaki.domain.round
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

// Numbers

/** 18 and 18.5, never 18.0 */
val Double.text: String get() = if (this % 1.0 == 0.0) {
    toLong().toString()
} else {
    round(this, 0.01).toBigDecimal().stripTrailingZeros().toPlainString()
}

/** Keeps numbers and units in order inside a text that runs from right to left. */
fun ltr(text: String) = "\u2066$text\u2069"
fun grams(value: Double) = ltr("${value.text} g")
fun ratio(value: Double) = ltr("1 : ${round(value, 0.1).text}")

/** 2:05 */
fun clock(seconds: Int) = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"

// Names of things

@get:StringRes
val Roast.label get() = when (this) {
    Roast.LIGHT -> R.string.roast_light
    Roast.MEDIUM -> R.string.roast_medium
    Roast.DARK -> R.string.roast_dark
}

@get:StringRes
val Roast.fullName get() = when (this) {
    Roast.LIGHT -> R.string.roasted_light
    Roast.MEDIUM -> R.string.roasted_medium
    Roast.DARK -> R.string.roasted_dark
}

@get:StringRes
val Flag.label get() = when (this) {
    Flag.BOTH -> R.string.flags_both
    Flag.DRYING -> R.string.flags_drying
    Flag.UNEVEN -> R.string.flags_uneven
}

@get:StringRes
val Verdict.label get() = when (this) {
    Verdict.BETTER -> R.string.review_better
    Verdict.SAME -> R.string.review_same
    Verdict.WORSE -> R.string.review_worse
}

@get:StringRes
val Lever.label get() = when (this) {
    Lever.NONE -> R.string.levers_none
    Lever.PREP -> R.string.levers_prep
    Lever.FINER -> R.string.levers_finer
    Lever.COARSER -> R.string.levers_coarser
    Lever.LONGER -> R.string.levers_longer
    Lever.SHORTER -> R.string.levers_shorter
    Lever.HOTTER -> R.string.levers_hotter
    Lever.COOLER -> R.string.levers_cooler
    Lever.WATER -> R.string.levers_water
}

@get:StringRes
val Why.text get() = when (this) {
    Why.PREP_AGAIN -> R.string.why_prep_again
    Why.CHANNELS -> R.string.why_channels
    Why.SLOW_SOUR -> R.string.why_slow_sour
    Why.FAST_SOUR -> R.string.why_fast_sour
    Why.SOUR_THIN -> R.string.why_sour_thin
    Why.MORE_WATER -> R.string.why_more_water
    Why.MORE_HEAT -> R.string.why_more_heat
    Why.AT_THE_EDGE -> R.string.why_at_the_edge
    Why.TOO_LONG -> R.string.why_too_long
    Why.DRYING -> R.string.why_drying
    Why.FAST_BITTER -> R.string.why_fast_bitter
    Why.HEAVY_BITTER -> R.string.why_heavy_bitter
    Why.LAST_GRAMS -> R.string.why_last_grams
    Why.LESS_HEAT -> R.string.why_less_heat
    Why.SHORT_ALREADY -> R.string.why_short_already
    Why.WEAK_SHORTER -> R.string.why_weak_shorter
    Why.WEAK_FINER -> R.string.why_weak_finer
    Why.STRONG_LONGER -> R.string.why_strong_longer
    Why.STRONG_COARSER -> R.string.why_strong_coarser
    Why.TRIED_ALL -> R.string.why_tried_all
    Why.GOOD -> R.string.why_good
}

@get:StringRes
val Note.text get() = when (this) {
    Note.STIR -> R.string.notes_stir
    Note.HEADROOM -> R.string.notes_headroom
    Note.RESTING -> R.string.notes_resting
    Note.FADING -> R.string.notes_fading
    Note.CLEAN -> R.string.notes_clean
    Note.DARK_ROAST -> R.string.notes_dark_roast
}

@get:StringRes
val Sweetness.label get() = when (this) {
    Sweetness.NONE -> R.string.sugar_none
    Sweetness.LITTLE -> R.string.sugar_little
    Sweetness.MEDIUM -> R.string.sugar_medium
    Sweetness.SWEET -> R.string.sugar_sweet
}

@get:StringRes
val FreddoKind.label get() = when (this) {
    FreddoKind.ESPRESSO -> R.string.freddo_espresso
    FreddoKind.CAPPUCCINO -> R.string.freddo_cappuccino
    FreddoKind.FRAPPE -> R.string.freddo_frappe
}

@get:StringRes
val Sense.label get() = when (this) {
    Sense.SOUR -> R.string.sense_sour
    Sense.SWEET -> R.string.sense_sweet
    Sense.BITTER -> R.string.sense_bitter
}

@get:StringRes
val Sample.label get() = when (this) {
    Sample.SOUR -> R.string.senses_names_sour
    Sample.BITTER -> R.string.senses_names_bitter
    Sample.DRYING -> R.string.senses_names_drying
}

@get:StringRes
val Match.label get() = when (this) {
    Match.FIRST -> R.string.cups_match_first
    Match.SECOND -> R.string.cups_match_second
    Match.THIRD -> R.string.cups_match_third
    Match.BOTH -> R.string.cups_match_both
}

@get:StringRes
val CupsRead.title get() = when (this) {
    CupsRead.CLEAR -> R.string.cups_clear
    CupsRead.SWAPPED -> R.string.cups_swapped
    CupsRead.CLOSE -> R.string.cups_close
}

@get:StringRes
val CupsRead.text get() = when (this) {
    CupsRead.CLEAR -> R.string.cups_clear_text
    CupsRead.SWAPPED -> R.string.cups_swapped_text
    CupsRead.CLOSE -> R.string.cups_close_text
}

// Sentences

@Composable
@ReadOnlyComposable
fun locale(): Locale = LocalConfiguration.current.locales[0]

/** "A bit sour, thin" */
@Composable
@ReadOnlyComposable
fun tasteWords(taste: Taste): String {
    val (balance, strength) = taste
    val much = abs(balance) > 0.6
    val first = when {
        abs(balance) <= 0.2 -> R.string.taste_balanced
        balance < 0 -> if (much) R.string.taste_very_sour else R.string.taste_bit_sour
        else -> if (much) R.string.taste_very_bitter else R.string.taste_bit_bitter
    }
    val then = when {
        abs(strength) <= 0.25 -> ""
        strength < 0 -> stringResource(R.string.taste_thin)
        else -> stringResource(R.string.taste_strong)
    }
    return stringResource(first) + then
}

/** What you said about a shot, or null when you did not taste it */
@Composable
@ReadOnlyComposable
fun tasteWords(shot: Shot): String? = if (Flag.BOTH in
    shot.flags
) {
    stringResource(R.string.flags_both)
} else {
    shot.taste?.let { tasteWords(it) }
}

@Composable
fun spoons(count: Double): String = when (count) {
    0.0 -> stringResource(R.string.spoons_none)
    0.5 -> stringResource(R.string.spoons_half)
    else -> pluralStringResource(R.plurals.spoons, ceil(count).toInt(), count.text)
}

@Composable
@ReadOnlyComposable
fun grinderName(grinder: Grinder, all: List<Grinder>): String =
    grinder.name.ifEmpty { stringResource(R.string.setup_nth, "${all.indexOfFirst { it.id == grinder.id } + 1}") }

/** ", grinder 12". With several grinders, a number needs the name of its grinder next to it. */
@Composable
@ReadOnlyComposable
fun atGrind(grind: Double, grinderId: String?, all: List<Grinder>): String {
    val name = if (all.size > 1) all.find { it.id == (grinderId ?: FIRST_GRINDER) }?.let { " (${grinderName(it, all)})" }.orEmpty() else ""
    return stringResource(R.string.beans_at_grind, grind.text) + name
}

/** "18 g to 36 g in 28 s" */
@Composable
@ReadOnlyComposable
fun shotWords(recipe: Recipe, seconds: Double): String =
    stringResource(R.string.beans_shot, recipe.dose.text, recipe.out.text, round(seconds, 1.0).text)

@Composable
@ReadOnlyComposable
fun moment(at: Long): String {
    val locale = locale()
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "dMMMHm")
    return DateTimeFormatter.ofPattern(pattern, locale).format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))
}

/** A change in numbers */
data class Change(val label: String, val from: String, val to: String)

/** Null when there is no number to change */
@Composable
@ReadOnlyComposable
fun change(from: Recipe, to: Recipe): Change? = when {
    from.grind != to.grind -> Change(stringResource(R.string.grinder), from.grind?.text ?: "–", to.grind?.text ?: "–")
    from.out != to.out -> Change(stringResource(R.string.in_cup), grams(from.out), grams(to.out))
    from.temp != to.temp -> Change(stringResource(R.string.temperature), degrees(from.temp), degrees(to.temp))
    else -> null
}
private fun degrees(value: Double?) = if (value == null) "–" else ltr("${value.text} °C")
