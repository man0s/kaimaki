package io.github.man0s.kaimaki.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.man0s.kaimaki.data.JournalRepository
import io.github.man0s.kaimaki.data.PreferencesRepository
import io.github.man0s.kaimaki.data.ThemeMode
import io.github.man0s.kaimaki.domain.PAGE
import io.github.man0s.kaimaki.domain.Shared
import io.github.man0s.kaimaki.domain.fromFragment
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A link that was opened. @property recipe Null when the link does not work */
data class Received(val recipe: Shared?)

/**
 * @property theme Null until everything is loaded
 * @property failing The journal cannot be saved, and nobody has been told yet
 */
data class AppUiState(
    val theme: ThemeMode? = null,
    val intro: Intro = Intro.OVER,
    val received: Received? = null,
    val failing: Boolean = false
)

/** The whole one the first time, and a short one when the app is opened again. */
enum class Intro { LONG, SHORT, OVER }

class AppViewModel(private val repository: JournalRepository, private val preferences: PreferencesRepository) : ViewModel() {
    private val introduced = MutableStateFlow(false)
    private val received = MutableStateFlow<Received?>(null)
    private val told = MutableStateFlow(false)

    private val problem = combine(repository.saving, told) { saving, told -> !saving && !told }

    val uiState = combine(repository.loaded, preferences.preferences, introduced, received, problem) {
            loaded,
            preferences,
            introduced,
            received,
            problem
        ->
        val intro = if (introduced) {
            Intro.OVER
        } else if (preferences.welcomed) {
            Intro.SHORT
        } else {
            Intro.LONG
        }
        if (loaded) AppUiState(preferences.theme, intro, received, problem) else AppUiState()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AppUiState())

    fun endIntro() {
        introduced.value = true
        viewModelScope.launch { preferences.setWelcomed() }
    }

    /** Opens a link with a recipe in it. */
    fun open(link: String) {
        val fragment = link.substringAfter('#', "")
        if (link.startsWith(PAGE.trimEnd('/')) && fragment.startsWith("r=")) received.value = Received(fromFragment(fragment))
    }
    fun addReceived() {
        val recipe = received.value?.recipe ?: return
        repository.update { addShared(recipe, System.currentTimeMillis()) }
        closeReceived()
    }
    fun closeReceived() {
        received.value = null
    }
    fun closeWarning() = told.update { true }
}
