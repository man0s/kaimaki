package io.github.man0s.kaimaki.data

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.core.content.edit
import java.util.Locale

/**
 * The language of the app. From Android 13 on the system remembers it and shows it in its own settings.
 * Before that it is kept here, and [wrap] applies it to the activity.
 */
class LanguageRepository(private val context: Context) {
    private val stored get() = context.getSharedPreferences("language", Context.MODE_PRIVATE)

    /** A language tag, or null for the language of the phone */
    val current: String?
        get() = if (Build.VERSION.SDK_INT >= 33) {
            context.getSystemService(LocaleManager::class.java).applicationLocales.takeIf { !it.isEmpty }?.get(0)?.toLanguageTag()
        } else {
            stored.getString(KEY, null)
        }

    /** @return true when the activity has to be recreated to show it */
    fun set(tag: String?): Boolean {
        if (Build.VERSION.SDK_INT >= 33) {
            context.getSystemService(LocaleManager::class.java).applicationLocales =
                if (tag == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
            return false
        }
        stored.edit(commit = true) { if (tag == null) remove(KEY) else putString(KEY, tag) }
        return true
    }

    companion object {
        private const val KEY = "tag"

        /** The names never change with the language, so that you can always find yours. */
        val ALL = listOf(
            "en" to "English", "el" to "Ελληνικά", "de" to "Deutsch", "es" to "Español", "fr" to "Français", "it" to "Italiano",
            "nl" to "Nederlands", "pt" to "Português", "sv" to "Svenska", "pl" to "Polski", "ro" to "Română", "tr" to "Türkçe",
            "uk" to "Українська", "ru" to "Русский", "ar" to "العربية", "id" to "Indonesia", "vi" to "Tiếng Việt", "zh" to "简体中文",
            "ja" to "日本語", "ko" to "한국어"
        )

        fun wrap(base: Context): Context {
            if (Build.VERSION.SDK_INT >= 33) return base
            val tag = LanguageRepository(base).current ?: return base
            val locale = Locale.forLanguageTag(tag)
            Locale.setDefault(locale)
            return base.createConfigurationContext(Configuration(base.resources.configuration).apply { setLocale(locale) })
        }
    }
}
