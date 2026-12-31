package io.github.man0s.kaimaki

import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import io.github.man0s.kaimaki.data.JsonStore
import io.github.man0s.kaimaki.data.Preferences
import io.github.man0s.kaimaki.data.PreferencesRepository
import io.github.man0s.kaimaki.data.StoredJournalRepository
import io.github.man0s.kaimaki.data.ThemeMode
import io.github.man0s.kaimaki.domain.Backup
import io.github.man0s.kaimaki.domain.Journal
import io.github.man0s.kaimaki.domain.PAGE
import io.github.man0s.kaimaki.domain.Shared
import io.github.man0s.kaimaki.domain.parseBackup
import io.github.man0s.kaimaki.domain.toBackup
import io.github.man0s.kaimaki.domain.toJournal
import io.github.man0s.kaimaki.domain.toLink
import io.github.man0s.kaimaki.domain.writeBackup
import io.github.man0s.kaimaki.ui.AppViewModel
import io.github.man0s.kaimaki.ui.Intro
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class StorageTest {
    @get:Rule val main = MainThread()

    @get:Rule val folder = TemporaryFolder()

    /** A disk that can fail */
    private class Disk(var stored: Backup = Journal().toBackup()) : DataStore<Backup> {
        var readable = true
        var writable = true
        var writes = 0
        override val data: Flow<Backup> get() = if (readable) flowOf(stored) else flow { throw IOException("broken") }
        override suspend fun updateData(transform: suspend (Backup) -> Backup): Backup {
            if (!writable) throw IOException("full")
            writes++
            return transform(stored).also { stored = it }
        }
    }

    @Test fun `what you change is there the next time`() = runTest {
        val disk = Disk()
        val repository = StoredJournalRepository(disk, backgroundScope)
        assertFalse(repository.loaded.first())
        runCurrent()
        assertTrue(repository.loaded.first())
        assertEquals("loading is no reason to write", 0, disk.writes)
        repository.update { addBean(BEAN) }
        runCurrent()
        val again = StoredJournalRepository(disk, backgroundScope)
        runCurrent()
        assertEquals("Pacamara", again.journal.value.bean!!.name)
    }

    @Test fun `a full phone warns, and saves everything once there is room`() = runTest {
        val disk = Disk()
        val repository = StoredJournalRepository(disk, backgroundScope)
        runCurrent()
        disk.writable = false
        repository.update { addBean(BEAN) }
        runCurrent()
        assertFalse(repository.saving.value)
        assertEquals("Pacamara", repository.journal.value.bean!!.name)
        disk.writable = true
        repository.update { edit { copy(dose = 19.0) } }
        runCurrent()
        assertTrue(repository.saving.value)
        assertEquals("Pacamara", disk.stored.toJournal().bean!!.name)
    }

    @Test fun `a journal that cannot be read is never overwritten`() = runTest {
        val disk = Disk(Journal().addBean(BEAN).toBackup()).apply { readable = false }
        val repository = StoredJournalRepository(disk, backgroundScope)
        runCurrent()
        assertTrue(repository.loaded.first())
        assertFalse(repository.saving.value)
        repository.update { addBean(BEAN.copy(id = "new", name = "Other")) }
        runCurrent()
        assertEquals("Pacamara", disk.stored.toJournal().bean!!.name)
    }

    @Test fun `real files survive a restart`() = runTest {
        val file = folder.newFile("journal.json").apply { delete() }
        fun store() = JsonStore(Journal().toBackup(), ::writeBackup, ::parseBackup)
        val store = DataStoreFactory.create(store(), scope = backgroundScope) { file }
        store.updateData { Journal().addBean(BEAN).toBackup() }
        assertEquals(BEAN, store().readFrom(file.inputStream()).toJournal().bean)
    }

    private fun preferences(changed: (ThemeMode) -> Unit = {}): PreferencesRepository {
        val file = folder.root.resolve("preferences.json")
        return PreferencesRepository(
            DataStoreFactory.create(JsonStore(Preferences(), Preferences.serializer()), scope = main.scope.backgroundScope) { file },
            changed
        )
    }

    @Test fun `the long intro is only for the first time`() {
        val preferences = preferences()
        fun open() = AppViewModel(FakeJournalRepository(), preferences).also { main.pass(0.1) }
        val first = open()
        assertEquals(Intro.LONG, first.uiState.value.intro)
        first.endIntro()
        main.pass(0.1)
        assertEquals(Intro.OVER, first.uiState.value.intro)
        assertEquals(Intro.SHORT, open().uiState.value.intro)
    }

    @Test fun `links with recipes, and links with anything else`() {
        val repository = FakeJournalRepository()
        val viewModel = AppViewModel(repository, preferences())
        val received = { main.pass(0.1).let { viewModel.uiState.value.received } }
        val recipe = Shared("Καφές & <Pacamara>", BEAN.roast, RECIPE, 28.0, "")
        for (link in listOf("https://example.com/#r=x", PAGE, "$PAGE#other", "")) {
            viewModel.open(link)
            assertNull(received())
        }
        for (link in listOf("$PAGE#r=", "$PAGE#r=%%%", "$PAGE#r=WzEsMl0", "$PAGE#r=" + "A".repeat(50_000))) {
            viewModel.open(link)
            assertNull(received()!!.recipe)
            viewModel.addReceived()
            viewModel.closeReceived()
        }
        assertEquals(1, repository.now.beans.size)
        viewModel.open(toLink(recipe))
        assertEquals(recipe.name, received()!!.recipe!!.name)
        viewModel.addReceived()
        viewModel.addReceived()
        assertEquals(2, repository.now.beans.size)
        assertEquals(recipe.name, repository.now.bean!!.name)
    }

    @Test fun `tells you once that nothing is saved`() {
        val repository = FakeJournalRepository().apply { saving.value = false }
        val viewModel = AppViewModel(repository, preferences())
        main.pass(0.1)
        assertTrue(viewModel.uiState.value.failing)
        viewModel.closeWarning()
        main.pass(0.1)
        assertFalse(viewModel.uiState.value.failing)
    }
}
