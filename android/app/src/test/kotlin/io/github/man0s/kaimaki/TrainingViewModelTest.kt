package io.github.man0s.kaimaki

import io.github.man0s.kaimaki.domain.Match
import io.github.man0s.kaimaki.domain.Sample
import io.github.man0s.kaimaki.domain.Sense
import io.github.man0s.kaimaki.ui.training.CupsViewModel
import io.github.man0s.kaimaki.ui.training.SensesStage
import io.github.man0s.kaimaki.ui.training.SensesViewModel
import kotlinx.coroutines.flow.launchIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TrainingViewModelTest {
    @get:Rule val main = MainThread()
    private val repository = FakeJournalRepository()
    private val signals = FakeSignals()
    private val cups by lazy { CupsViewModel(repository, signals, main.time).also { it.uiState.launchIn(main.scope.backgroundScope) } }
    private val state get() = main.pass(0.0).let { cups.uiState.value }

    @Test fun `one bell for each cup and three at the end`() {
        cups.start()
        main.pass(60.0)
        assertEquals(listOf("started", "chime 1", "chime 1", "chime 3"), signals.log)
        cups.stop()
        Sense.entries.take(3).forEachIndexed(cups::say)
        cups.read()
        assertNotNull(state.tasting!!.read)
        cups.match(Match.entries.first())
        cups.match(Match.entries.last())
        assertEquals("a second tap does not save a second shot", 1, repository.now.shots.size)
        assertNotNull(state.tasting!!.advice)
        cups.use()
        assertNull(state.tasting)
    }

    @Test fun `a shot that ends before the third cup starts again`() {
        cups.start()
        main.pass(3.0)
        cups.stop()
        assertTrue(state.short)
        assertNull(state.tasting)
        cups.start()
        assertFalse(state.short)
    }

    @Test fun `blind tasting counts, remembers and never runs past the end`() {
        val senses = SensesViewModel(repository)
        repeat(6) { senses.next() }
        Sample.entries.take(3).forEachIndexed(senses::say)
        senses.check(0, true)
        senses.check(1, true)
        senses.check(2, false)
        repeat(5) { senses.next() }
        assertEquals(SensesStage.RESULT, senses.uiState.value.stage)
        assertNotNull(senses.uiState.value.outcome)
        assertEquals(2, repository.now.settings.palate)
        assertFalse(senses.back())
        senses.shuffle()
        assertEquals(SensesStage.SHUFFLE, senses.uiState.value.stage)
        assertEquals(listOf(null, null, null), senses.uiState.value.said)
    }
}
