package com.purefit.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "auth_tokens")

class TokenDataStore(private val context: Context) {

    companion object {
        private val ACCESS_TOKEN_KEY = stringPreferencesKey("access_token")
        private val REFRESH_TOKEN_KEY = stringPreferencesKey("refresh_token")
        private val USERNAME_KEY = stringPreferencesKey("username")
    }

    suspend fun saveTokens(accessToken: String, refreshToken: String, username: String) {
        context.dataStore.edit { prefs ->
            prefs[ACCESS_TOKEN_KEY] = accessToken
            prefs[REFRESH_TOKEN_KEY] = refreshToken
            prefs[USERNAME_KEY] = username
        }
    }

    suspend fun getAccessToken(): String? =
        context.dataStore.data.map { it[ACCESS_TOKEN_KEY] }.first()

    suspend fun getRefreshToken(): String? =
        context.dataStore.data.map { it[REFRESH_TOKEN_KEY] }.first()

    suspend fun getUsername(): String? =
        context.dataStore.data.map { it[USERNAME_KEY] }.first()

    suspend fun isLoggedIn(): Boolean = getAccessToken() != null

    suspend fun saveHasProfile(hasProfile: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[stringPreferencesKey("has_profile")] = hasProfile.toString()
        }
    }

    suspend fun hasProfile(): Boolean =
        context.dataStore.data.map { it[stringPreferencesKey("has_profile")] != "false" }.first()

    suspend fun getUserId(): String? {
        val token = getAccessToken() ?: return null
        return try {
            val payload = token.split(".").getOrNull(1) ?: return null
            val decoded = String(android.util.Base64.decode(payload, android.util.Base64.URL_SAFE or android.util.Base64.NO_PADDING))
            val json = org.json.JSONObject(decoded)
            json.optString("http://schemas.xmlsoap.org/ws/2005/05/identity/claims/sid").takeIf { it.isNotEmpty() }
        } catch (e: Exception) { null }
    }

    suspend fun clearTokens() {
        context.dataStore.edit { it.clear() }
    }
}
