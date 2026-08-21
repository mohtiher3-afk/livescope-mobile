package com.livescope.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.edit
import com.livescope.app.domain.AppPreferences
import com.livescope.app.domain.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private object Keys {
        val theme = stringPreferencesKey("theme")
        val dataSaver = booleanPreferencesKey("data_saver")
        val language = stringPreferencesKey("language")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
    }

    val preferences: Flow<AppPreferences> = dataStore.data.map { values ->
        AppPreferences(
            theme = runCatching { ThemePreference.valueOf(values[Keys.theme] ?: ThemePreference.DARK.name) }
                .getOrDefault(ThemePreference.DARK),
            dataSaverEnabled = values[Keys.dataSaver] ?: false,
            languageCode = values[Keys.language] ?: "system",
            dynamicColorEnabled = values[Keys.dynamicColor] ?: false
        )
    }

    suspend fun setTheme(theme: ThemePreference) = dataStore.edit { it[Keys.theme] = theme.name }
    suspend fun setDataSaver(enabled: Boolean) = dataStore.edit { it[Keys.dataSaver] = enabled }
    suspend fun setLanguage(language: String) = dataStore.edit { it[Keys.language] = language }
    suspend fun setDynamicColor(enabled: Boolean) = dataStore.edit { it[Keys.dynamicColor] = enabled }
}
