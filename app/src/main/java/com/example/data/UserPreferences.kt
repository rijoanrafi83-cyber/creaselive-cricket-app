package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ThemePreference
import com.example.ui.localization.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "creaselive_prefs")

data class AppPreferences(
    val themePreference: ThemePreference = ThemePreference.DARK,
    val notifyWickets: Boolean = true,
    val notifyMilestones: Boolean = true,
    val notifyBoundaries: Boolean = false,
    val notifyOvers: Boolean = false,
    val ttsCommentary: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val guestMode: Boolean = false,
    val appLanguage: AppLanguage = AppLanguage.ENGLISH,
    val commentaryLanguage: AppLanguage = AppLanguage.ENGLISH,
    val isLoaded: Boolean = false
)

class UserPreferencesRepository(context: Context) {

    private val appContext = context.applicationContext

    private object Keys {
        val THEME = stringPreferencesKey("theme_preference")
        val NOTIFY_WICKETS = booleanPreferencesKey("notify_wickets")
        val NOTIFY_MILESTONES = booleanPreferencesKey("notify_milestones")
        val NOTIFY_BOUNDARIES = booleanPreferencesKey("notify_boundaries")
        val NOTIFY_OVERS = booleanPreferencesKey("notify_overs")
        val TTS_COMMENTARY = booleanPreferencesKey("tts_commentary")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val GUEST_MODE = booleanPreferencesKey("guest_mode")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val COMMENTARY_LANGUAGE = stringPreferencesKey("commentary_language")
    }

    val preferences: Flow<AppPreferences> = appContext.dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
            val appLang = AppLanguage.safeValueOf(prefs[Keys.APP_LANGUAGE])
            val commLangRaw = prefs[Keys.COMMENTARY_LANGUAGE]
            val commLang = if (commLangRaw != null) AppLanguage.safeValueOf(commLangRaw) else appLang
            AppPreferences(
                themePreference = ThemePreference.safeValueOf(prefs[Keys.THEME]),
                notifyWickets = prefs[Keys.NOTIFY_WICKETS] ?: true,
                notifyMilestones = prefs[Keys.NOTIFY_MILESTONES] ?: true,
                notifyBoundaries = prefs[Keys.NOTIFY_BOUNDARIES] ?: false,
                notifyOvers = prefs[Keys.NOTIFY_OVERS] ?: false,
                ttsCommentary = prefs[Keys.TTS_COMMENTARY] ?: false,
                hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
                guestMode = prefs[Keys.GUEST_MODE] ?: false,
                appLanguage = appLang,
                commentaryLanguage = commLang,
                isLoaded = true
            )
        }

    suspend fun setTheme(theme: ThemePreference) {
        appContext.dataStore.edit { it[Keys.THEME] = theme.name }
    }

    suspend fun setNotifyWickets(enabled: Boolean) {
        appContext.dataStore.edit { it[Keys.NOTIFY_WICKETS] = enabled }
    }

    suspend fun setNotifyMilestones(enabled: Boolean) {
        appContext.dataStore.edit { it[Keys.NOTIFY_MILESTONES] = enabled }
    }

    suspend fun setNotifyBoundaries(enabled: Boolean) {
        appContext.dataStore.edit { it[Keys.NOTIFY_BOUNDARIES] = enabled }
    }

    suspend fun setNotifyOvers(enabled: Boolean) {
        appContext.dataStore.edit { it[Keys.NOTIFY_OVERS] = enabled }
    }

    suspend fun setTtsCommentary(enabled: Boolean) {
        appContext.dataStore.edit { it[Keys.TTS_COMMENTARY] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        appContext.dataStore.edit { it[Keys.HAPTICS] = enabled }
    }

    suspend fun setGuestMode(enabled: Boolean) {
        appContext.dataStore.edit { it[Keys.GUEST_MODE] = enabled }
    }

    suspend fun setAppLanguage(language: AppLanguage, alsoSyncCommentary: Boolean = false) {
        appContext.dataStore.edit {
            it[Keys.APP_LANGUAGE] = language.name
            if (alsoSyncCommentary) {
                it[Keys.COMMENTARY_LANGUAGE] = language.name
            }
        }
    }

    suspend fun setCommentaryLanguage(language: AppLanguage) {
        appContext.dataStore.edit { it[Keys.COMMENTARY_LANGUAGE] = language.name }
    }
}
