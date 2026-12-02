package com.aira.delhi.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TokenManager @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs: SharedPreferences by lazy {
        try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "aira_secure_prefs",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        } catch (_: Exception) {
            context.getSharedPreferences("aira_fallback_prefs", Context.MODE_PRIVATE)
        }
    }

    private val _darkThemeFlow = MutableStateFlow(prefs.getBoolean(KEY_DARK_THEME, false))
    val darkThemeFlow: StateFlow<Boolean> = _darkThemeFlow.asStateFlow()

    private val _unitsFlow = MutableStateFlow(prefs.getString(KEY_UNITS, "metric") ?: "metric")
    val unitsFlow: StateFlow<String> = _unitsFlow.asStateFlow()

    fun saveSession(token: String, userId: Int, email: String, fullName: String, role: String) {
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putInt(KEY_USER_ID, userId)
            .putString(KEY_EMAIL, email)
            .putString(KEY_FULL_NAME, fullName)
            .putString(KEY_ROLE, role)
            .apply()
    }

    fun getToken(): String? = prefs.getString(KEY_TOKEN, null)
    fun getUserId(): Int = prefs.getInt(KEY_USER_ID, -1)
    fun getEmail(): String = prefs.getString(KEY_EMAIL, "") ?: ""
    fun getFullName(): String = prefs.getString(KEY_FULL_NAME, "") ?: ""
    fun getRole(): String = prefs.getString(KEY_ROLE, "citizen") ?: "citizen"
    fun isLoggedIn(): Boolean = !getToken().isNullOrBlank()

    fun clearSession() {
        prefs.edit()
            .remove(KEY_TOKEN)
            .remove(KEY_USER_ID)
            .remove(KEY_EMAIL)
            .remove(KEY_FULL_NAME)
            .remove(KEY_ROLE)
            .apply()
    }

    fun isOnboardingDone(): Boolean = prefs.getBoolean(KEY_ONBOARDING_DONE, false)
    fun setOnboardingDone(done: Boolean = true) {
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, done).apply()
    }

    fun setDarkTheme(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_THEME, enabled).apply()
        _darkThemeFlow.value = enabled
    }

    fun setUnits(units: String) {
        prefs.edit().putString(KEY_UNITS, units).apply()
        _unitsFlow.value = units
    }

    fun getPreferredStationId(): Int? {
        val id = prefs.getInt(KEY_PREFERRED_STATION_ID, -1)
        return if (id > 0) id else null
    }

    fun setPreferredStationId(stationId: Int) {
        prefs.edit().putInt(KEY_PREFERRED_STATION_ID, stationId).apply()
    }

    companion object {
        private const val KEY_TOKEN = "jwt_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_EMAIL = "user_email"
        private const val KEY_FULL_NAME = "user_name"
        private const val KEY_ROLE = "user_role"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_DARK_THEME = "dark_theme"
        private const val KEY_UNITS = "units"
        private const val KEY_PREFERRED_STATION_ID = "preferred_station_id"
    }
}
