package com.example.ui.i18n

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class AppLanguage(
    val code: String,
    val nativeLabel: String,
    val englishName: String
) {
    ENGLISH("en", "English", "English"),
    KANNADA("kn", "ಕನ್ನಡ", "Kannada"),
    HINDI("hi", "हिन्दी", "Hindi");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
    }
}

private val Context.settingsDataStore by preferencesDataStore(name = "storesync_settings")

class LanguagePreferences(private val appContext: Context) {
    private val languageKey = stringPreferencesKey("app_language")

    val languageFlow: Flow<AppLanguage> = appContext.settingsDataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[languageKey])
    }

    suspend fun setLanguage(language: AppLanguage) {
        appContext.settingsDataStore.edit { prefs ->
            prefs[languageKey] = language.code
        }
    }
}
