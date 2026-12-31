// Data reads better on one line.
@file:Suppress("ktlint:standard:max-line-length")

package io.github.man0s.kaimaki.domain

import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.double
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The same checks as src/core/core.test.ts, so both apps give the same advice. */
class CoreTest {
    private val gear = Gear(Finer.LOWER, 1.0, true)
    private val fine = gear.copy(grindStep = 0.25)
    private fun recipe(dose: Double, out: Double, grind: Double? = 10.0, temp: Double? = 92.0) = Recipe(dose, out, grind, temp)
    private val usual = recipe(18.0, 36.0)
    private fun shot(grind: Double, time: Double, vararg flags: Flag) =
        Shot("$grind-$time", "b", 0, usual.copy(grind = grind), time, null, flags.toList())
    private val shots = listOf(shot(12.0, 20.0), shot(11.0, 24.0), shot(10.0, 28.8))
    private fun sour(recipe: Recipe, time: Double, gear: Gear = this.gear, model: GrindModel? = null) =
        diagnose(Tasted(recipe, time, Roast.MEDIUM, Taste(-0.5, 0.0), emptyList(), gear, model = model)).next.grind!!

    @Test fun `gives the shared answers`() {
        val vectors = Json.parseToJsonElement(File(System.getProperty("vectors")!!).readText()).jsonArray
        assertTrue(vectors.size >= 17)
        for (v in vectors.map { it.jsonObject }) {
            fun JsonElement.recipe() = jsonArray.map { it.jsonPrimitive.doubleOrNull }.let { (d, y, g, t) -> Recipe(d!!, y!!, g, t) }
            fun text(key: String) = v[key]?.jsonPrimitive?.content
            val (balance, strength) = v.getValue("taste").jsonArray.map { it.jsonPrimitive.double }
            val result = diagnose(
                Tasted(
                    v.getValue("recipe").recipe(),
                    text("time")!!.toDouble(),
                    Roast.valueOf(text("roast")!!.uppercase()),
                    Taste(balance, strength),
                    v.getValue("flags").jsonArray.map { Flag.valueOf(it.jsonPrimitive.content.uppercase()) },
                    gear.copy(finer = Finer.valueOf((text("finer") ?: "lower").uppercase())),
                    unevenBefore = text("unevenBefore") == "true"
                )
            )
            val (kind, lever, next) = v.getValue("expect").jsonArray
            assertEquals(
                text("name"),
                Triple(kind.jsonPrimitive.content, lever.jsonPrimitive.content, next.recipe()),
                Triple(result.kind.name.lowercase(), result.lever.name.lowercase(), result.next)
            )
        }
    }

    @Test fun `judges a freddo as the longer shot it is`() {
        val target = freddoTarget(Roast.MEDIUM, 18.0, 45.0)
        assertEquals(29.0 to 41.0, target.time)
        fun taste(balance: Double, time: Double, strength: Double = 0.0, limits: Target? = target) =
            diagnose(Tasted(recipe(18.0, 45.0), time, Roast.MEDIUM, Taste(balance, strength), emptyList(), gear, target = limits)).let {
                Triple(it.lever, it.next.out, it.next.grind)
            }
        assertEquals(Triple(Lever.NONE, 45.0, 10.0), taste(0.0, 36.0))
        assertEquals(Triple(Lever.LONGER, 48.5, 10.0), taste(-0.5, 36.0))
        assertEquals(Triple(Lever.FINER, 45.0, 9.0), taste(-0.5, 25.0))
        assertEquals(Triple(Lever.SHORTER, 41.5, 10.0), taste(0.5, 36.0))
        assertEquals(Triple(Lever.SHORTER, 41.5, 10.0), taste(0.0, 36.0, -0.5))
        assertEquals(Lever.COARSER, taste(0.5, 36.0, limits = null).first)
    }

    @Test fun `never changes more than one thing`() {
        for (roast in Roast.entries) {
            for (time in 10..60 step 5) {
                for (out in 20..60 step 4) {
                    for (b in -4..4) {
                        for (s in -2..2) {
                            val before = recipe(18.0, out.toDouble(), temp = 91.0)
                            val next = diagnose(Tasted(before, time.toDouble(), roast, Taste(b / 4.0, s / 2.0), emptyList(), gear)).next
                            assertTrue(
                                listOf(
                                    before.dose != next.dose,
                                    before.out != next.out,
                                    before.grind != next.grind,
                                    before.temp != next.temp
                                ).count {
                                    it
                                } <=
                                    1
                            )
                        }
                    }
                }
            }
        }
    }

    @Test fun `learns a grinder, or stays silent`() {
        val model = learnGrinder(shots, 18.0, gear)!!
        assertEquals(34.56, predictTime(model, 9.0, 36.0, gear)!!, 0.05)
        assertEquals(9.96, grindFor(model, 29.0, 36.0), 0.005)
        assertNull(predictTime(model, 3.0, 36.0, gear))
        assertNull(learnGrinder(shots.take(2), 18.0, gear))
        assertNull(learnGrinder(listOf(shot(10.0, 25.0), shot(10.0, 26.0), shot(10.0, 27.0)), 18.0, gear))
        assertNull(learnGrinder(listOf(shot(10.0, 20.0), shot(11.0, 25.0), shot(12.0, 30.0)), 18.0, gear))
        assertNull(learnGrinder(shots.take(2) + shot(10.0, 9.0, Flag.UNEVEN), 18.0, gear))
        assertNull(learnGrinder(shots, 14.0, gear))
    }

    @Test fun `sizes the change of grind`() {
        assertEquals(10.0, sour(usual.copy(grind = 14.0), 14.0, model = learnGrinder(shots, 18.0, gear)), 0.0)
        assertEquals(2.5, sour(usual.copy(grind = 2.75), 20.0, fine), 0.0)
        assertEquals(2.75, sour(usual.copy(grind = 3.0), 20.0, fine), 0.0)
        assertEquals(9.5, sour(usual.copy(grind = 10.5), 20.0), 0.0)
        val model = learnGrinder(listOf(shot(4.0, 16.0), shot(3.0, 22.0), shot(2.5, 26.0)), 18.0, fine)
        assertEquals(2.25, sour(usual.copy(grind = 4.0), 16.0, fine, model), 0.0)
        assertTrue(sour(usual.copy(grind = 9.0), 10.0, fine, model) >= 2)
    }

    @Test fun `knows about roasts`() {
        assertEquals(recipe(14.0, 28.0), scale(usual, 14.0))
        val zone = ZoneId.of("Europe/Athens")
        val now = LocalDateTime.of(2026, 12, 30, 23, 30).atZone(zone).toInstant().toEpochMilli()
        assertEquals(10, daysOffRoast("2026-12-20", now, zone))
        assertNull(daysOffRoast("2027-01-05", now, zone))
        assertNull(daysOffRoast("yesterday", now, zone))
        assertEquals(Freshness.RESTING, freshness(Roast.LIGHT, 10))
        assertEquals(Freshness.READY, freshness(Roast.MEDIUM, 10))
    }

    @Test fun `trains the tongue`() {
        assertEquals(listOf(14.0, 22.0, 30.0), cupTimes(30.0))
        assertEquals(listOf(12.0, 18.0, 24.0), cupTimes(24.0))
        assertEquals(CupsRead.CLEAR, readCups(listOf(Sense.SOUR, Sense.SWEET, Sense.BITTER)))
        assertEquals(CupsRead.SWAPPED, readCups(listOf(Sense.BITTER, Sense.SWEET, Sense.SOUR)))
        assertEquals(CupsRead.CLOSE, readCups(listOf(Sense.BITTER, Sense.BITTER, Sense.BITTER)))
        assertEquals(Blind(1, true), readBlind(listOf(Sample.SOUR, Sample.BITTER, Sample.DRYING), listOf(false, false, true)))
        assertEquals(Blind(1, false), readBlind(listOf(Sample.SOUR, Sample.DRYING, Sample.BITTER), listOf(true, false, false)))
        val levers = Match.entries.map {
            matchTaste(it).let { (taste, flags) -> diagnose(Tasted(usual, 28.0, Roast.MEDIUM, taste, flags, gear)).lever }
        }
        assertEquals(listOf(Lever.LONGER, Lever.NONE, Lever.SHORTER, Lever.PREP), levers)
    }

    @Test fun `makes other drinks`() {
        assertEquals(GreekRecipe(130.0, 14.0, 2.0), greekRecipe(2, Sweetness.MEDIUM))
        assertEquals(listOf(35.0, 40.0, 45.0, 50.0), listOf(14.0, 16.0, 18.0, 20.0).map(::freddoYield))
        assertEquals(
            listOf(FreddoStep.PULL, FreddoStep.SHAKE, FreddoStep.STRAIN, FreddoStep.ENJOY),
            freddoSteps(FreddoKind.ESPRESSO, Sweetness.NONE)
        )
        assertEquals(6, freddoSteps(FreddoKind.CAPPUCCINO, Sweetness.SWEET).size)
        assertEquals(4, freddoSteps(FreddoKind.FRAPPE, Sweetness.SWEET).size)
        assertEquals(29.0, timeFor(29.0, 36.0, 36.0, 5.0), 0.0)
        assertEquals(38.0, timeFor(29.0, 36.0, 50.0, 5.0), 0.0)
    }

    @Test fun `notices beans that run faster`() {
        val next = usual.copy(grind = 2.5)
        fun run(vararg times: Int, taste: Taste? = null, next: Recipe = usual.copy(grind = 2.5), gear: Gear = fine, best: Best? = null) =
            findDrift(
                times.mapIndexed { i, t ->
                    Shot("$i", "b", i.toLong(), usual.copy(grind = 2.5), t.toDouble(), taste.takeIf { i == times.size - 1 }, emptyList())
                },
                next,
                gear,
                best,
                null
            )
        assertEquals(Drift(6, 2.25), run(30, 31, 30, 25, 24))
        assertNull(run(30, 31, 30, 30, 24))
        assertNull(run(25, 24))
        val best = Best(next, 30.0, "main", "x")
        assertEquals(2.25, run(25, 24, best = best)!!.grind, 0.0)
        assertEquals(2.75, run(25, 24, best = best, gear = fine.copy(finer = Finer.HIGHER))!!.grind, 0.0)
        assertNull(run(30, 31, 30, 25, 24, taste = Taste(0.0, 0.0)))
        assertNull(run(30, 31, 30, 25, 24, taste = Taste(0.5, 0.0)))
        assertNotNull(run(30, 31, 30, 25, 24, taste = Taste(-0.5, 0.0)))
        assertNull(run(30, 31, 30, 25, 24, next = next.copy(grind = 2.25)))
    }

    @Test fun `tries the next best thing`() {
        fun ask(vararg avoid: Lever, taste: Taste = Taste(-0.5, 0.0), time: Double = 28.0, recipe: Recipe = usual) =
            diagnose(Tasted(recipe, time, Roast.MEDIUM, taste, emptyList(), gear, avoid = avoid.toList()))
        assertEquals(Lever.LONGER, ask().lever)
        assertEquals(Lever.HOTTER, ask(Lever.LONGER).lever)
        assertEquals(Lever.WATER, ask(Lever.LONGER, Lever.HOTTER).lever)
        assertEquals(Lever.LONGER, ask(Lever.FINER, time = 17.0).lever)
        assertEquals(Lever.COOLER, ask(Lever.SHORTER, taste = Taste(0.5, 0.0)).lever)
        assertEquals(Why.TRIED_ALL, ask(Lever.LONGER, recipe = usual.copy(temp = null)).why)
        assertEquals(Why.AT_THE_EDGE, ask(recipe = usual.copy(out = 45.0, temp = null)).why)
        assertEquals(Lever.NONE, ask(Lever.LONGER, Lever.FINER, taste = Taste(0.0, 0.0)).lever)
    }

    @Test fun `counts what is left in the bag`() {
        val bean = Bean("b", "Pacamara", Roast.MEDIUM, null, 0, usual, bag = Bag(250.0, 100))
        fun at(at: Long, id: String = "b") = Shot("$at", id, at, usual, 28.0, null, emptyList())
        assertEquals(Left(214.0, 11), coffeeLeft(bean, listOf(at(50), at(150), at(160), at(170, "other"))))
        assertEquals(Left(0.0, 0), coffeeLeft(bean.copy(bag = Bag(10.0, 0)), listOf(at(50))))
        assertNull(coffeeLeft(bean.copy(bag = null), emptyList()))
    }
}
