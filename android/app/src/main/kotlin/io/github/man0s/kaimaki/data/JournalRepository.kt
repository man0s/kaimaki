package io.github.man0s.kaimaki.data

import android.util.Log
import androidx.datastore.core.DataStore
import io.github.man0s.kaimaki.domain.Backup
import io.github.man0s.kaimaki.domain.Journal
import io.github.man0s.kaimaki.domain.toBackup
import io.github.man0s.kaimaki.domain.toJournal
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The only owner of the journal. */
interface JournalRepository {
    /** The journal as it is now. Empty until [loaded]. */
    val journal: StateFlow<Journal>
    val loaded: Flow<Boolean>

    /** False while saving fails, for example on a full phone. Edits still work until the app closes. */
    val saving: StateFlow<Boolean>

    /** Takes effect at once and is written to disk in the background. */
    fun update(change: Journal.() -> Journal)
}

/** @param scope Lives as long as the app, so that leaving a screen never cancels a write. */
class StoredJournalRepository(private val store: DataStore<Backup>, scope: CoroutineScope) : JournalRepository {
    private val _journal = MutableStateFlow(Journal())
    override val journal = _journal.asStateFlow()
    private val _loaded = MutableStateFlow(false)
    override val loaded = _loaded.asStateFlow()
    private val _saving = MutableStateFlow(true)
    override val saving = _saving.asStateFlow()

    init {
        scope.launch {
            val stored = try {
                store.data.first().toJournal()
            } catch (e: IOException) {
                Log.e(TAG, "Cannot read the journal", e)
                null
            }
            if (stored == null) {
                // What is on the disk may be fine the next time. Never write over it.
                _saving.value = false
                _loaded.value = true
                return@launch
            }
            _journal.value = stored
            _loaded.value = true
            // Not drop(1): something may have changed before this line is reached.
            _journal.dropWhile { it == stored }.conflate().collect { journal ->
                _saving.value = try {
                    store.updateData { journal.toBackup() }
                    true
                } catch (e: IOException) {
                    Log.e(TAG, "Cannot save the journal", e)
                    false
                }
            }
        }
    }

    override fun update(change: Journal.() -> Journal) = _journal.update(change)

    private companion object {
        const val TAG = "Journal"
    }
}
