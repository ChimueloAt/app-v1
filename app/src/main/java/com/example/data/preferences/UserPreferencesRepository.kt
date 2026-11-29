package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "vecino_sos_prefs")

data class UserProfilePrefs(
  val sirenEnabled: Boolean = true,
)

class UserPreferencesRepository(private val context: Context) {
  private object Keys {
    val SIREN_ENABLED = booleanPreferencesKey("siren_enabled")
  }

  val userProfileFlow: Flow<UserProfilePrefs> =
    context.dataStore.data.map { prefs ->
      UserProfilePrefs(
        sirenEnabled = prefs[Keys.SIREN_ENABLED] ?: true,
      )
    }

  suspend fun setSirenEnabled(enabled: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.SIREN_ENABLED] = enabled }
  }
}
