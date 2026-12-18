package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "instasave_prefs")

data class AppPreferences(
  val autoDetectClipboard: Boolean = true,
  val preferOriginalHd: Boolean = true,
)

class UserPreferencesRepository(private val context: Context) {

  private object Keys {
    val AUTO_DETECT_CLIPBOARD = booleanPreferencesKey("auto_detect_clipboard")
    val PREFER_ORIGINAL_HD = booleanPreferencesKey("prefer_original_hd")
  }

  val preferencesFlow: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
    AppPreferences(
      autoDetectClipboard = prefs[Keys.AUTO_DETECT_CLIPBOARD] ?: true,
      preferOriginalHd = prefs[Keys.PREFER_ORIGINAL_HD] ?: true,
    )
  }

  suspend fun setAutoDetectClipboard(enabled: Boolean) {
    context.dataStore.edit { it[Keys.AUTO_DETECT_CLIPBOARD] = enabled }
  }

  suspend fun setPreferOriginalHd(enabled: Boolean) {
    context.dataStore.edit { it[Keys.PREFER_ORIGINAL_HD] = enabled }
  }
}
