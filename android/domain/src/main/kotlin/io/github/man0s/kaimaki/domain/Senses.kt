package io.github.man0s.kaimaki.domain

enum class Sense { SOUR, SWEET, BITTER }
enum class Sample { SOUR, BITTER, DRYING }

private const val FIRST_DROPS = 6.0 // seconds before the first drops, which belong to no cup

/** When to change cups so that each one catches a third of the flow, and when to stop. */
fun cupTimes(total: Double): List<Double> {
    val part = (total - FIRST_DROPS) / 3
    return listOf(jsRound(FIRST_DROPS + part), jsRound(FIRST_DROPS + 2 * part), jsRound(total))
}

enum class CupsRead { CLEAR, SWAPPED, CLOSE }

/** Early coffee is usually sour and late coffee bitter. Says whether you tasted it that way. */
fun readCups(cups: List<Sense>): CupsRead = when (cups.first() to cups.last()) {
    Sense.SOUR to Sense.BITTER -> CupsRead.CLEAR
    Sense.BITTER to Sense.SOUR -> CupsRead.SWAPPED
    else -> CupsRead.CLOSE
}

enum class Match { FIRST, SECOND, THIRD, BOTH }

/** The cup your whole shot reminds you of, as a taste the diagnosis understands. */
fun matchTaste(match: Match): Pair<Taste, List<Flag>> {
    val balance = when (match) {
        Match.FIRST -> -0.5
        Match.THIRD -> 0.5
        else -> 0.0
    }
    return Taste(balance, 0.0) to if (match == Match.BOTH) listOf(Flag.BOTH) else emptyList()
}

data class Blind(val score: Int, val swapsSourBitter: Boolean)

/** Reads a blind tasting: what you said for each cup, and whether it was right. */
fun readBlind(said: List<Sample>, right: List<Boolean>): Blind {
    val wrong = said.filterIndexed { i, _ -> !right[i] }
    return Blind(said.size - wrong.size, Sample.SOUR in wrong && Sample.BITTER in wrong)
}
