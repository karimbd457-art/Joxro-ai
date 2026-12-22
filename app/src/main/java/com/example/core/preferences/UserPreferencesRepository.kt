package com.example.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.localization.AppLanguage
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.jexoraDataStore: DataStore<Preferences> by preferencesDataStore(name = "jexora_prefs")

class UserPreferencesRepository(private val context: Context) {
    private val languageKey = stringPreferencesKey("app_language")
    private val themeKey = stringPreferencesKey("app_theme")
    private val notificationsEnabledKey = booleanPreferencesKey("notifications_enabled")
    private val hideMessagePreviewKey = booleanPreferencesKey("hide_message_preview")

    val languageFlow: Flow<AppLanguage> = context.jexoraDataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[languageKey])
    }

    val themeFlow: Flow<ThemePreference> = context.jexoraDataStore.data.map { prefs ->
        val raw = prefs[themeKey]
        ThemePreference.entries.firstOrNull { it.name == raw } ?: ThemePreference.DARK
    }

    val notificationsEnabledFlow: Flow<Boolean> = context.jexoraDataStore.data.map { prefs ->
        prefs[notificationsEnabledKey] ?: true
    }

    val hideMessagePreviewFlow: Flow<Boolean> = context.jexoraDataStore.data.map { prefs ->
        prefs[hideMessagePreviewKey] ?: true
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.jexoraDataStore.edit { prefs ->
            prefs[languageKey] = language.code
        }
    }

    suspend fun setTheme(theme: ThemePreference) {
        context.jexoraDataStore.edit { prefs ->
            prefs[themeKey] = theme.name
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.jexoraDataStore.edit { prefs ->
            prefs[notificationsEnabledKey] = enabled
        }
    }

    suspend fun setHideMessagePreview(hide: Boolean) {
        context.jexoraDataStore.edit { prefs ->
            prefs[hideMessagePreviewKey] = hide
        }
    }
}
