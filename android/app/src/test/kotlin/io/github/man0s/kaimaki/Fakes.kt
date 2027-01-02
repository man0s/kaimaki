package io.github.man0s.kaimaki

import io.github.man0s.kaimaki.data.JournalRepository
import io.github.man0s.kaimaki.device.Signals
import io.github.man0s.kaimaki.domain.Bean
import io.github.man0s.kaimaki.domain.Journal
import io.github.man0s.kaimaki.domain.Recipe
import io.github.man0s.kaimaki.domain.Roast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

val RECIPE = Recipe(18.0, 36.0, 10.0, null)
val BEAN = Bean("b", "Pacamara", Roast.MEDIUM, null, 1, RECIPE)

class FakeJournalRepository(journal: Journal = Journal().addBean(BEAN)) : JournalRepository {
    override val journal = MutableStateFlow(journal)
    override val loaded = MutableStateFlow(true)
    override val saving = MutableStateFlow(true)
    val now get() = journal.value
    override fun update(change: Journal.() -> Journal) = journal.update(change)
}

/** Writes down what you would hear and feel. */
class FakeSignals : Signals {
    val log = mutableListOf<String>()
    override fun started() = note("started")
    override fun stopped() = note("stopped")
    override fun tick() = note("tick")
    override fun soon() = note("soon")
    override fun chime(notes: Int) = note("chime $notes")
    override fun startMachine(pre: Float) = note("machine $pre")
    override fun stopMachine() = note("machine off")
    override fun startFrother(ice: Boolean) = note(if (ice) "frother with ice" else "frother")
    override fun stopFrother() = note("frother off")
    private fun note(what: String) {
        log += what
    }
}

/** View models run on the main thread. In a test that is a clock which only moves when it is told to. */
@OptIn(ExperimentalCoroutinesApi::class)
class MainThread : TestWatcher() {
    private val dispatcher = StandardTestDispatcher()
    val scope = TestScope(dispatcher)
    val time: () -> Long = { dispatcher.scheduler.currentTime }

    fun pass(seconds: Double) {
        scope.advanceTimeBy((seconds * 1000).toLong())
        scope.runCurrent()
    }
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)
    override fun finished(description: Description) = Dispatchers.resetMain()
}
