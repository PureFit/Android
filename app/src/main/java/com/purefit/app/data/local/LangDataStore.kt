package com.purefit.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.langDataStore: DataStore<Preferences> by preferencesDataStore(name = "lang_prefs")

class LangDataStore(private val context: Context) {

    companion object {
        private val LANG_KEY = stringPreferencesKey("app_language")
        const val LANG_SYSTEM = "system"
        const val LANG_RU = "ru"
        const val LANG_EN = "en"
        const val DEFAULT_LANG = LANG_SYSTEM
    }

    val langFlow: Flow<String> = context.langDataStore.data
        .map { prefs -> prefs[LANG_KEY] ?: DEFAULT_LANG }

    suspend fun getLang(): String =
        context.langDataStore.data.first()[LANG_KEY] ?: DEFAULT_LANG

    suspend fun setLang(lang: String) {
        context.langDataStore.edit { prefs ->
            prefs[LANG_KEY] = lang
        }
    }
}
