package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "vecino_sos_prefs")

data class UserProfilePrefs(
  val userName: String = "",
  val houseReference: String = "",
  val sirenEnabled: Boolean = true,
)

class UserPreferencesRepository(private val context: Context) {
  private object Keys {
    val USER_NAME = stringPreferencesKey("user_name")
    val HOUSE_REFERENCE = stringPreferencesKey("house_reference")
    val SIREN_ENABLED = booleanPreferencesKey("siren_enabled")
  }

  val userProfileFlow: Flow<UserProfilePrefs> =
    context.dataStore.data.map { prefs ->
      UserProfilePrefs(
        userName = prefs[Keys.USER_NAME] ?: "",
        houseReference = prefs[Keys.HOUSE_REFERENCE] ?: "",
        sirenEnabled = prefs[Keys.SIREN_ENABLED] ?: true,
      )
    }

  suspend fun updateProfile(name: String, houseReference: String) {
    context.dataStore.edit { prefs ->
      prefs[Keys.USER_NAME] = name.trim()
      prefs[Keys.HOUSE_REFERENCE] = houseReference.trim()
    }
  }

  suspend fun setSirenEnabled(enabled: Boolean) {
    context.dataStore.edit { prefs -> prefs[Keys.SIREN_ENABLED] = enabled }
  }
}
