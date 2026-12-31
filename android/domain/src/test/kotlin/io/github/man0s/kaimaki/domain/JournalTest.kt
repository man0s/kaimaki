// Data reads better on one line.
@file:Suppress("ktlint:standard:max-line-length")

package io.github.man0s.kaimaki.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalTest {
    private val recipe = Recipe(18.0, 36.0, 10.0, null)
    private val bean = Bean("b", "Καφές Ελ Σαλβαδόρ", Roast.MEDIUM, null, 1, recipe)
    private var clock = 100L
    private var journal = Journal().addBean(bean)
    private fun shot(
        id: String,
        balance: Double?,
        time: Double = 28.0,
        trial: Trial? = null,
        drink: Drink? = null,
        recipe: Recipe = this.recipe
    ) = Shot(id, "b", clock++, recipe, time, balance?.let { Taste(it, 0.0) }, emptyList(), journal.grinder.id, null, drink, trial)
        .also { journal = journal.addShot(it) }

    @Test fun `remembers advice and takes back what did not help`() {
        val first = shot("1", -0.5)
        val advice = journal.advise(first)!!
        assertEquals(Lever.LONGER, advice.lever)
        journal = journal.follow("b", advice)
        assertEquals(39.5, journal.bean!!.next.out, 0.0)
        val trying = journal.trying(journal.bean!!)!!
        val worse = shot("2", -0.8, trial = Trial(trying.lever, trying.shotId, Verdict.WORSE), recipe = journal.bean!!.next)
        assertNull(journal.bean!!.trying)
        val second = journal.advise(worse)!!
        assertEquals(Lever.LONGER, second.undo)
        assertEquals(recipe, second.from)
        assertNotEquals(Lever.LONGER, second.lever)
    }

    @Test fun `keeps freddo and espresso apart`() {
        assertEquals(Recipe(18.0, 45.0, 10.0, null), journal.freddoRecipe)
        val sour = shot("f", -0.5, 22.0, drink = Drink.FREDDO, recipe = journal.freddoRecipe)
        journal = journal.setFreddo("b", journal.advise(sour)!!.next)
        assertEquals(9.0, journal.freddoRecipe.grind!!, 0.0)
        assertEquals(recipe, journal.bean!!.next)
        // The freddo moves along with the espresso
        journal = journal.setNext("b", recipe.copy(grind = 12.0))
        assertEquals(11.0, journal.freddoRecipe.grind!!, 0.0)
        assertNull(journal.settings.freddo)
        assertNull(journal.settings.freddoDose)
    }

    @Test fun `gives every grinder its own number`() {
        journal = journal.addGrinder()
        val hand = journal.grinder.id
        assertNull(journal.bean!!.next.grind)
        journal = journal.setNext("b", recipe.copy(grind = 21.0))
        journal = journal.useGrinder(FIRST_GRINDER)
        assertEquals(10.0, journal.bean!!.next.grind!!, 0.0)
        journal = journal.useGrinder("gone")
        assertEquals(FIRST_GRINDER, journal.grinder.id)
        journal = journal.removeGrinder(FIRST_GRINDER)
        assertEquals(hand, journal.grinder.id)
        assertEquals(21.0, journal.bean!!.next.grind!!, 0.0)
        journal = journal.removeGrinder(hand)
        assertEquals(1, journal.settings.grinders.size)
    }

    @Test fun `a file survives the trip`() {
        shot("1", 0.0)
        shot("2", null)
        journal =
            journal.edit {
                copy(
                    rises = mapOf(1 to 140.0, 12 to 200.0),
                    greek = GreekCup(70.0, 8.0),
                    usual = Usual(FreddoKind.CAPPUCCINO, Sweetness.SWEET, 2)
                )
            }
        val text = writeBackup(journal.toBackup())
        assertEquals(journal.toBackup(), parseBackup(text))
        // The web app wants these to be there, and the others to be missing.
        assertTrue(text.contains("\"temp\":null") && text.contains("\"roastedOn\":null") && text.contains("\"taste\":null"))
        assertFalse(text.contains("\"best\"") || text.contains("\"pre\"") || text.contains("\"trial\""))
        assertEquals(journal, parseBackup(text).toJournal())
        val other = Journal().restore(parseBackup(text))
        assertEquals(journal.beans, other.beans)
        assertEquals(journal.shots, other.shots)
        assertEquals(0, other.unsaved)
    }

    @Test fun `reads what the web app writes, and refuses the rest`() {
        fun file(settings: String = "", dose: String = "18") =
            """{"app":"kaimaki","version":1,"beans":[{"id":"b","name":"Pacamara","roast":"medium","roastedOn":"2026-12-20","createdAt":1798715166360,
            "next":{"dose":$dose,"yield":36.5,"grind":2.25,"temp":null},"grinds":{"hand":21}}],"shots":[{"id":"s","beanId":"b","at":1798715166361,"recipe":{"dose":18,"yield":36,"grind":null,"temp":92},
            "time":28,"taste":{"balance":-0.45,"strength":0},"flags":["both"],"drink":"freddo"}]$settings}"""
        assertNull(parseBackup(file()).settings)
        val settings = ""","settings":{"grinders":[{"id":"main","name":"","finer":"lower","grindStep":0.25}],"grinderId":"main","hasTemp":true,"dose":18,"activeBeanId":null,"usual":{"cups":CUPS}}"""
        assertEquals(2, parseBackup(file(settings.replace("CUPS", "2"))).settings!!.usual!!.cups)
        fun refuses(text: String, foreign: Boolean) {
            val error = assertThrows(BackupError::class.java) { parseBackup(text) }
            assertEquals(foreign, error.foreign)
        }
        refuses("hello", true)
        refuses("""{"app":"other"}""", true)
        refuses("[]", true)
        refuses(file(dose = "0"), false)
        refuses(file(dose = "\"many\""), false)
        refuses(file(settings.replace("CUPS", "9")), false)
        refuses(file(settings.replace("CUPS", "2").replace("\"grinderId\":\"main\"", "\"grinderId\":\"gone\"")), false)
    }

    @Test fun `shares a recipe in a link`() {
        val shared = Shared("Καφές Ελ Σαλβαδόρ", Roast.MEDIUM, Recipe(18.0, 40.0, 2.25, null), 29.0, "Niche")
        val fragment = toLink(shared).substringAfter('#')
        assertEquals(shared, fromFragment(fragment))
        // Written by the web app
        assertEquals(
            Shared("Pacamara", Roast.LIGHT, Recipe(18.0, 45.0, null, 94.0), null, ""),
            fromFragment("r=WzEsIlBhY2FtYXJhIiwibGlnaHQiLDE4LDQ1LG51bGwsOTQsbnVsbCwiIl0")
        )
        assertNull(fromFragment("r=nonsense"))
        assertNull(fromFragment("brew"))
        assertNull(fromFragment(null))
        assertNull(fromFragment(toLink(shared.copy(recipe = shared.recipe.copy(dose = 500.0))).substringAfter('#')))
    }

    @Test fun `reminds of a backup`() {
        repeat(20) { shot("$it", 0.0) }
        assertTrue(journal.shouldBackUp)
        journal = journal.edit { copy(backupAt = clock) }
        assertFalse(journal.shouldBackUp)
    }
}
