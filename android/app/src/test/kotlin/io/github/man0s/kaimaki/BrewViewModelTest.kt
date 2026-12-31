package io.github.man0s.kaimaki

import io.github.man0s.kaimaki.domain.Flag
import io.github.man0s.kaimaki.domain.Journal
import io.github.man0s.kaimaki.domain.Taste
import io.github.man0s.kaimaki.domain.Verdict
import io.github.man0s.kaimaki.ui.brew.BrewViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class BrewViewModelTest {
    @get:Rule val main = MainThread()
    private val repository = FakeJournalRepository()
    private val signals = FakeSignals()
    private val viewModel by lazy { BrewViewModel(repository, signals, main.time) }
    private val review get() = viewModel.reviewer.review.value

    private fun pull(seconds: Double) {
        viewModel.start()
        main.pass(seconds)
        viewModel.stop()
    }

    @Test fun `times a shot and signals when it reaches its usual time`() {
        viewModel.start()
        assertTrue(viewModel.timer.running)
        main.pass(20.0)
        assertEquals(listOf("started"), signals.log)
        main.pass(9.0)
        assertEquals(listOf("started", "soon"), signals.log)
        viewModel.stop()
        assertEquals(29.0, review!!.time, 0.0)
        assertEquals("stopped", signals.log.last())
        main.pass(100.0)
        assertEquals(3, signals.log.size)
    }

    @Test fun `a second tap on stop changes nothing`() {
        pull(28.0)
        val first = review
        viewModel.stop()
        assertEquals(first, review)
        viewModel.reviewer.close()
        viewModel.stop()
        assertNull(review)
    }

    @Test fun `a bitter shot is saved and gets advice, which becomes the next recipe`() {
        pull(33.0)
        viewModel.reviewer.change { copy(taste = Taste(0.7, 0.3)) }
        viewModel.reviewer.save()
        val shot = repository.now.shots.single()
        assertEquals(33.0, shot.time, 0.0)
        assertEquals(0.7, shot.taste!!.balance, 0.0)
        val next = review!!.advice!!.next
        assertEquals(RECIPE, repository.now.bean!!.next)
        viewModel.reviewer.use()
        assertEquals(next, repository.now.bean!!.next)
        assertNotNull(repository.now.bean!!.trying)
        assertNull(review)
    }

    @Test fun `saving twice keeps one shot`() {
        pull(33.0)
        viewModel.reviewer.change { copy(taste = Taste(0.7, 0.3)) }
        viewModel.reviewer.save()
        viewModel.reviewer.save()
        assertEquals(1, repository.now.shots.size)
    }

    @Test fun `keeping the recipe still keeps the shot`() {
        pull(33.0)
        viewModel.reviewer.change { copy(taste = Taste(0.7, 0.3)) }
        viewModel.reviewer.save()
        viewModel.reviewer.close()
        assertEquals(1, repository.now.shots.size)
        assertEquals(RECIPE, repository.now.bean!!.next)
    }

    @Test fun `a shot that was not tasted is saved without advice and can be rated later`() {
        pull(28.0)
        viewModel.reviewer.save()
        assertNull(review)
        val shot = repository.now.shots.single()
        assertNull(shot.taste)
        viewModel.reviewer.open(shot)
        viewModel.reviewer.change { copy(taste = Taste(0.0, 0.0)) }
        viewModel.reviewer.save()
        assertTrue(review!!.good)
        assertEquals(shot.id, repository.now.shots.single().id)
        viewModel.reviewer.use()
        assertEquals(shot.id, repository.now.bean!!.best!!.shotId)
    }

    @Test fun `discarding leaves no trace`() {
        pull(28.0)
        viewModel.reviewer.close()
        assertTrue(repository.now.shots.isEmpty())
        viewModel.reviewer.save()
        viewModel.reviewer.use()
        assertTrue(repository.now.shots.isEmpty())
    }

    @Test fun `asks whether the advice helped`() {
        pull(33.0)
        viewModel.reviewer.change { copy(taste = Taste(0.7, 0.3)) }
        viewModel.reviewer.save()
        viewModel.reviewer.use()
        pull(28.0)
        assertNotNull(review!!.trying)
        viewModel.reviewer.change { copy(flags = setOf(Flag.DRYING), verdict = Verdict.BETTER) }
        viewModel.reviewer.save()
        assertEquals(Verdict.BETTER, repository.now.shots.first().trial!!.verdict)
    }

    @Test fun `pre-infusion moves the clock and is kept with the shot`() {
        repository.update { edit { copy(pre = 5.0, sound = true) } }
        pull(34.0)
        assertTrue("machine 5.0" in signals.log && "machine off" in signals.log)
        viewModel.reviewer.save()
        assertEquals(5.0, repository.now.shots.single().pre!!, 0.0)
    }

    @Test fun `nothing starts without beans`() {
        val empty = BrewViewModel(FakeJournalRepository(Journal()), signals, main.time)
        empty.start()
        empty.alreadyPulled()
        assertFalse(empty.timer.running)
        assertNull(empty.reviewer.review.value)
    }

    @Test fun `beans that were deleted while tasting do not crash anything`() {
        pull(33.0)
        repository.update { removeBean("b") }
        viewModel.reviewer.change { copy(taste = Taste(0.7, 0.3)) }
        viewModel.reviewer.save()
        viewModel.reviewer.use()
        assertNull(repository.now.bean)
    }
}
