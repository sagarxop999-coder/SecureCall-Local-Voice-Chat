package com.example.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import com.example.model.UserProfilePrefs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "securecall_prefs")

class UserPreferencesStore(private val context: Context) {

    private object Keys {
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val SELF_PHONE = stringPreferencesKey("self_phone")
        val SHARE_PHONE = booleanPreferencesKey("share_phone_with_peers")
        val LANGUAGE = stringPreferencesKey("app_language")
        val BATTERY_OPT = booleanPreferencesKey("battery_optimization_mode")
    }

    val prefsFlow: Flow<UserProfilePrefs> = context.dataStore.data.map { prefs ->
        val langCode = prefs[Keys.LANGUAGE] ?: AppLanguage.EN.code
        UserProfilePrefs(
            displayName = prefs[Keys.DISPLAY_NAME] ?: "",
            selfPhoneNumber = prefs[Keys.SELF_PHONE] ?: "",
            sharePhoneWithPeers = prefs[Keys.SHARE_PHONE] ?: false,
            language = if (langCode == AppLanguage.NE.code) AppLanguage.NE else AppLanguage.EN,
            batteryOptimizationMode = prefs[Keys.BATTERY_OPT] ?: false
        )
    }

    suspend fun updateIdentity(displayName: String, selfPhone: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DISPLAY_NAME] = displayName.trim()
            prefs[Keys.SELF_PHONE] = selfPhone.trim()
        }
    }

    suspend fun setSharePhoneWithPeers(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SHARE_PHONE] = enabled
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.code
        }
    }

    suspend fun setBatteryOptimization(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BATTERY_OPT] = enabled
        }
    }
}
