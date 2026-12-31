package io.github.man0s.kaimaki.data

import android.util.Log
import androidx.datastore.core.DataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.serialization.Serializable

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Choices about this phone, which do not belong in a backup. @property welcomed Has seen the long intro */
@Serializable
data class Preferences(val theme: ThemeMode = ThemeMode.SYSTEM, val welcomed: Boolean = false)

/** @param applyTheme Tells the system, so that the splash screen has the right colours */
class PreferencesRepository(private val store: DataStore<Preferences>, private val applyTheme: (ThemeMode) -> Unit) {
    val preferences: Flow<Preferences> = store.data.catch { e ->
        if (e !is IOException) throw e
        Log.e("Preferences", "Cannot read them", e)
        emit(Preferences())
    }

    suspend fun setTheme(theme: ThemeMode) {
        applyTheme(theme)
        update { copy(theme = theme) }
    }
    suspend fun setWelcomed() = update { copy(welcomed = true) }

    private suspend fun update(change: Preferences.() -> Preferences) {
        try {
            store.updateData(change)
        } catch (e: IOException) {
            Log.e("Preferences", "Cannot save them", e)
        }
    }
}
