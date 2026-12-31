package io.github.man0s.kaimaki.ui.setup

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.man0s.kaimaki.data.BackupFiles
import io.github.man0s.kaimaki.data.JournalRepository
import io.github.man0s.kaimaki.data.LanguageRepository
import io.github.man0s.kaimaki.data.PreferencesRepository
import io.github.man0s.kaimaki.data.ThemeMode
import io.github.man0s.kaimaki.device.Signals
import io.github.man0s.kaimaki.domain.BackupError
import io.github.man0s.kaimaki.domain.Gear
import io.github.man0s.kaimaki.domain.Grinder
import io.github.man0s.kaimaki.domain.Journal
import io.github.man0s.kaimaki.domain.toBackup
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What came of an import or a backup */
sealed interface FileResult {
    data class Imported(val beans: Int, val shots: Int) : FileResult
    data object Foreign : FileResult
    data object Damaged : FileResult
    data object Failed : FileResult
}

data class SetupUiState(
    val language: String?,
    val theme: ThemeMode,
    val gear: Gear,
    val grinder: Grinder,
    val grinders: List<Grinder>,
    val dose: Double,
    val sound: Boolean,
    val pre: Double,
    val result: FileResult? = null
)

private fun Journal.toUiState(theme: ThemeMode, language: String?, result: FileResult?) =
    SetupUiState(language, theme, gear, grinder, settings.grinders, settings.dose, settings.sound ?: false, pre, result)

class SetupViewModel(
    private val repository: JournalRepository,
    private val preferences: PreferencesRepository,
    private val languages: LanguageRepository,
    private val files: BackupFiles,
    private val signals: Signals
) : ViewModel() {
    private val language = MutableStateFlow(languages.current)
    private val result = MutableStateFlow<FileResult?>(null)
    private var hearing: Job? = null

    val uiState = combine(repository.journal, preferences.preferences, language, result) { journal, preferences, language, result ->
        journal.toUiState(preferences.theme, language, result)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        repository.journal.value.toUiState(ThemeMode.SYSTEM, languages.current, null)
    )

    /** The language can also be chosen in the settings of the phone. */
    fun refreshLanguage() {
        language.value = languages.current
    }

    /** @return true when the activity has to be recreated to show it */
    fun setLanguage(tag: String?): Boolean {
        language.value = tag
        return languages.set(tag)
    }
    fun setTheme(theme: ThemeMode) {
        viewModelScope.launch { preferences.setTheme(theme) }
    }

    fun editGrinder(change: Grinder.() -> Grinder) = repository.update { editGrinder(change) }
    fun useGrinder(id: String) = repository.update { useGrinder(id) }
    fun addGrinder() = repository.update { addGrinder() }
    fun removeGrinder(grinder: Grinder) = repository.update { removeGrinder(grinder.id) }

    fun setDose(dose: Double) = repository.update { edit { copy(dose = dose) } }
    fun setHasTemp(on: Boolean) = repository.update { edit { copy(hasTemp = on) } }
    fun setPre(pre: Double) = repository.update { edit { copy(pre = pre) } }

    /** Turning the sound on plays a little of it. */
    fun setSound(on: Boolean) {
        repository.update { edit { copy(sound = on) } }
        hearing?.cancel()
        if (!on) return signals.stopMachine()
        hearing = viewModelScope.launch {
            signals.startMachine(0f)
            delay(3_000)
            signals.stopMachine()
        }
    }

    fun backUp(uri: Uri) {
        viewModelScope.launch {
            val saved = files.write(uri, repository.journal.value.toBackup())
            if (saved) repository.update { edit { copy(backupAt = System.currentTimeMillis()) } }
            result.value = if (saved) null else FileResult.Failed
        }
    }
    fun restore(uri: Uri) {
        viewModelScope.launch {
            result.value = try {
                val backup = files.read(uri)
                repository.update { restore(backup) }
                FileResult.Imported(backup.beans.size, backup.shots.size)
            } catch (e: BackupError) {
                if (e.foreign) FileResult.Foreign else FileResult.Damaged
            } catch (e: IOException) {
                Log.e("Backup", "Cannot read", e)
                FileResult.Failed
            }
        }
    }

    override fun onCleared() {
        if (hearing?.isActive == true) signals.stopMachine()
    }
}
