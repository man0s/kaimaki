package io.github.man0s.kaimaki

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import io.github.man0s.kaimaki.data.BackupFiles
import io.github.man0s.kaimaki.data.JournalRepository
import io.github.man0s.kaimaki.data.JsonStore
import io.github.man0s.kaimaki.data.LanguageRepository
import io.github.man0s.kaimaki.data.Preferences
import io.github.man0s.kaimaki.data.PreferencesRepository
import io.github.man0s.kaimaki.data.StoredJournalRepository
import io.github.man0s.kaimaki.data.ThemeMode
import io.github.man0s.kaimaki.device.DeviceSignals
import io.github.man0s.kaimaki.device.Haptics
import io.github.man0s.kaimaki.device.Signals
import io.github.man0s.kaimaki.device.SoundPlayer
import io.github.man0s.kaimaki.domain.BackupError
import io.github.man0s.kaimaki.domain.Journal
import io.github.man0s.kaimaki.domain.parseBackup
import io.github.man0s.kaimaki.domain.toBackup
import io.github.man0s.kaimaki.domain.writeBackup
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.SerializationException

/** Everything that lives as long as the app. Passed to constructors by hand: the app is small enough not to need a framework. */
class AppContainer(context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val journal: JournalRepository = context.dataStoreFile("journal.json").let { file ->
        StoredJournalRepository(
            store = DataStoreFactory.create(
                serializer = JsonStore(Journal().toBackup(), ::writeBackup) { text ->
                    try {
                        parseBackup(text)
                    } catch (e: BackupError) {
                        throw SerializationException(e)
                    }
                },
                corruptionHandler = ReplaceFileCorruptionHandler { error ->
                    Log.e("Journal", "The file is damaged", error)
                    rescue(file)
                    Journal().toBackup()
                },
                produceFile = { file }
            ),
            scope = scope
        )
    }
    val preferences = PreferencesRepository(
        store = DataStoreFactory.create(
            serializer = JsonStore(Preferences(), Preferences.serializer()),
            corruptionHandler = ReplaceFileCorruptionHandler { Preferences() },
            produceFile = { context.dataStoreFile("preferences.json") }
        ),
        applyTheme = { theme ->
            if (Build.VERSION.SDK_INT >= 31) context.getSystemService(UiModeManager::class.java).setApplicationNightMode(theme.nightMode)
        }
    )
    val language = LanguageRepository(context)
    val signals: Signals = DeviceSignals(Haptics(context), SoundPlayer(context))
    val files = BackupFiles(context.contentResolver)

    private val ThemeMode.nightMode
        get() = when (this) {
            ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
            ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
            ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
        }

    /** Never write over something that may still be repaired. */
    private fun rescue(file: File) {
        try {
            file.copyTo(File(file.parentFile, "journal-damaged.json"), overwrite = true)
        } catch (e: IOException) {
            Log.e("Journal", "Cannot keep a copy", e)
        }
    }
}
