package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.i18n.AppLanguage
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.tammatDataStore by preferencesDataStore(name = "tammat_prefs")

data class AppPreferences(
  val language: AppLanguage = AppLanguage.AR,
  val themeMode: ThemeMode = ThemeMode.SYSTEM,
  val simulateFailureEnabled: Boolean = false,
  val pushPromptShown: Boolean = false,
)

class PreferencesRepository(private val context: Context) {
  private object Keys {
    val language = stringPreferencesKey("language")
    val themeMode = stringPreferencesKey("theme_mode")
    val simulateFailure = booleanPreferencesKey("simulate_failure")
    val pushPromptShown = booleanPreferencesKey("push_prompt_shown")
  }

  val preferences: Flow<AppPreferences> =
    context.tammatDataStore.data.map { prefs ->
      val lang =
        when (prefs[Keys.language]) {
          AppLanguage.EN.name -> AppLanguage.EN
          else -> AppLanguage.AR
        }
      val theme =
        when (prefs[Keys.themeMode]) {
          ThemeMode.LIGHT.name -> ThemeMode.LIGHT
          ThemeMode.DARK.name -> ThemeMode.DARK
          else -> ThemeMode.SYSTEM
        }
      val simFail = prefs[Keys.simulateFailure] ?: false
      val promptShown = prefs[Keys.pushPromptShown] ?: false
      AppPreferences(
        language = lang,
        themeMode = theme,
        simulateFailureEnabled = simFail,
        pushPromptShown = promptShown,
      )
    }

  suspend fun setLanguage(language: AppLanguage) {
    context.tammatDataStore.edit { it[Keys.language] = language.name }
  }

  suspend fun setThemeMode(mode: ThemeMode) {
    context.tammatDataStore.edit { it[Keys.themeMode] = mode.name }
  }

  suspend fun setSimulateFailure(enabled: Boolean) {
    context.tammatDataStore.edit { it[Keys.simulateFailure] = enabled }
  }

  suspend fun setPushPromptShown(shown: Boolean) {
    context.tammatDataStore.edit { it[Keys.pushPromptShown] = shown }
  }
}
