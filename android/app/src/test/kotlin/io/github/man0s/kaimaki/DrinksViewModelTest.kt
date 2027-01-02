package io.github.man0s.kaimaki

import io.github.man0s.kaimaki.domain.BeanDetails
import io.github.man0s.kaimaki.domain.Drink
import io.github.man0s.kaimaki.domain.FreddoKind
import io.github.man0s.kaimaki.domain.FreddoStep
import io.github.man0s.kaimaki.domain.Journal
import io.github.man0s.kaimaki.domain.Roast
import io.github.man0s.kaimaki.domain.Sweetness
import io.github.man0s.kaimaki.domain.Taste
import io.github.man0s.kaimaki.scenes.GreekStep
import io.github.man0s.kaimaki.ui.freddo.FreddoViewModel
import io.github.man0s.kaimaki.ui.greek.GreekViewModel
import kotlinx.coroutines.flow.launchIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class DrinksViewModelTest {
    @get:Rule val main = MainThread()
    private val signals = FakeSignals()

    private fun freddo(repository: FakeJournalRepository) =
        FreddoViewModel(repository, signals, main.time).also { it.uiState.launchIn(main.scope.backgroundScope) }
    private fun greek(repository: FakeJournalRepository) =
        GreekViewModel(repository, signals, main.time).also { it.uiState.launchIn(main.scope.backgroundScope) }
    private val FreddoViewModel.step get() = main.pass(0.0).let { uiState.value.now }
    private val GreekViewModel.step get() = main.pass(0.0).let { uiState.value.now }

    @Test fun `a freddo from the shot to the taste`() {
        val repository = FakeJournalRepository()
        val viewModel = freddo(repository)
        viewModel.begin()
        assertEquals(FreddoStep.PULL, viewModel.step)
        viewModel.startClock()
        main.pass(35.0)
        viewModel.finishClock()
        val shot = repository.now.shots.single()
        assertEquals(Drink.FREDDO, shot.drink)
        assertEquals(35.0, shot.time, 0.0)
        assertEquals(45.0, shot.recipe.out, 0.0)
        assertEquals(FreddoStep.SHAKE, viewModel.step)
        viewModel.startClock()
        main.pass(15.0)
        assertEquals(FreddoStep.STRAIN, viewModel.step)
        assertTrue("chime 2" in signals.log)
        // The tap that came just too late
        viewModel.finishClock()
        assertEquals(FreddoStep.STRAIN, viewModel.step)
        viewModel.next()
        assertEquals(FreddoStep.ENJOY, viewModel.step)
        viewModel.rate()
        assertNull(viewModel.step)
        viewModel.reviewer.change { copy(taste = Taste(-0.6, 0.0)) }
        viewModel.reviewer.save()
        viewModel.reviewer.use()
        assertEquals(1, repository.now.shots.size)
        assertEquals(-0.6, repository.now.shots.single().taste!!.balance, 0.0)
        assertEquals("the espresso keeps its recipe", RECIPE, repository.now.bean!!.next)
    }

    @Test fun `the frother is heard with the sound on, and stops with the clock`() {
        val repository = FakeJournalRepository()
        val viewModel = freddo(repository)
        viewModel.setKind(FreddoKind.CAPPUCCINO)
        fun froth(step: FreddoStep): List<String> {
            signals.log.clear()
            viewModel.begin()
            while (viewModel.step != step) viewModel.next()
            viewModel.startClock()
            main.pass(40.0)
            return signals.log.filter { "frother" in it }
        }
        assertEquals(emptyList<String>(), froth(FreddoStep.SHAKE))
        repository.update { edit { copy(sound = true) } }
        assertEquals(listOf("frother with ice", "frother off"), froth(FreddoStep.SHAKE))
        assertEquals(listOf("frother", "frother off"), froth(FreddoStep.MILK))
    }

    @Test fun `a shot of a few seconds was a mistake`() {
        val repository = FakeJournalRepository()
        val viewModel = freddo(repository)
        viewModel.begin()
        viewModel.startClock()
        main.pass(4.0)
        viewModel.finishClock()
        assertTrue(repository.now.shots.isEmpty())
    }

    @Test fun `without beans it asks for them before the taste`() {
        val repository = FakeJournalRepository(Journal())
        val viewModel = freddo(repository)
        viewModel.begin()
        viewModel.startClock()
        main.pass(30.0)
        viewModel.finishClock()
        viewModel.rate()
        main.pass(0.0)
        assertTrue(viewModel.uiState.value.needsBeans)
        viewModel.addBean(BeanDetails("Pacamara", Roast.MEDIUM, null, null))
        assertEquals(30.0, viewModel.reviewer.review.value!!.time, 0.0)
        viewModel.reviewer.save()
        assertEquals(1, repository.now.shots.size)
    }

    @Test fun `every kind and sweetness reaches the end`() {
        for (kind in FreddoKind.entries) {
            for (sweetness in Sweetness.entries) {
                val viewModel = freddo(FakeJournalRepository())
                viewModel.setKind(kind)
                viewModel.setSweetness(sweetness)
                viewModel.begin()
                val count = viewModel.step.let { viewModel.uiState.value.steps.size }
                repeat(count - 1) {
                    assertNotNull(viewModel.step)
                    viewModel.next()
                }
                assertEquals(viewModel.uiState.value.steps.last(), viewModel.step)
                viewModel.close()
                assertNull(viewModel.step)
            }
        }
    }

    @Test fun `leaving stops the clock`() {
        val viewModel = freddo(FakeJournalRepository())
        viewModel.begin()
        viewModel.startClock()
        main.pass(5.0)
        viewModel.close()
        assertFalse(viewModel.timer.running)
        main.pass(100.0)
        assertFalse("soon" in signals.log)
    }

    @Test fun `greek coffee remembers when the foam rose`() {
        val repository = FakeJournalRepository(Journal())
        val viewModel = greek(repository)
        viewModel.setCups(2)
        viewModel.begin()
        assertEquals(GreekStep.MIX, viewModel.step)
        viewModel.next()
        viewModel.startClock()
        main.pass(150.0)
        assertTrue("chime 1" in signals.log)
        viewModel.finishClock()
        assertEquals(mapOf(2 to 150.0), repository.now.settings.rises)
        assertEquals(125f, viewModel.step.let { viewModel.uiState.value.soon })
        viewModel.setSand(true)
        main.pass(0.0)
        assertNull("sand has its own times", viewModel.uiState.value.rose)
    }

    @Test fun `greek coffee settles by itself`() {
        val viewModel = greek(FakeJournalRepository(Journal()))
        viewModel.begin()
        while (viewModel.step != GreekStep.SETTLE) viewModel.next()
        viewModel.startClock()
        main.pass(600.0)
        assertFalse(viewModel.timer.running)
        val after = viewModel.step
        viewModel.finishClock()
        assertEquals(after, viewModel.step)
    }
}
