package com.example.controlh

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

object TokenManager {
    private const val PREFS_NAME = "jwt_prefs"
    private const val JWT_TOKEN_KEY = "jwt_token"
    private const val AUTH_STATE_KEY = "auth_state"
    private const val NOVU_EMAIL_KEY = "novu_email"
    private const val OF_CONTROL_KEY = "of_control"
    private const val NICKNAME_KEY = "nickname"

    @Volatile
    private var _preferences: SharedPreferences? = null

    // Correctly initialize SharedPreferences with an Application context.
    fun init(context: Context) {
        if (_preferences == null) {
            synchronized(this) {
                if (_preferences == null) {
                    val masterKey = MasterKey.Builder(context)
                        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                        .build()

                    _preferences = EncryptedSharedPreferences.create(
                        context,
                        PREFS_NAME,
                        masterKey,
                        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                    )
                    Log.d("TokenManager", "EncryptedSharedPreferences initialized.")
                }
            }
        }
    }

    private val preferences: SharedPreferences
        get() = _preferences ?: throw IllegalStateException("TokenManager has not been initialized. Call init() first.")

    fun saveToken(token: String) {
        preferences.edit().putString(JWT_TOKEN_KEY, token).apply()
        Log.d("TokenManager", "Token saved.")
    }

    fun getToken(): String? {
        return preferences.getString(JWT_TOKEN_KEY, null)
    }

    fun saveAuthState(authState: net.openid.appauth.AuthState) {
        preferences.edit().putString(AUTH_STATE_KEY, authState.jsonSerializeString()).apply()
        authState.accessToken?.let { saveToken(it) }
    }

    fun getAuthState(): net.openid.appauth.AuthState? {
        val json = preferences.getString(AUTH_STATE_KEY, null)
        return json?.let { net.openid.appauth.AuthState.jsonDeserialize(it) }
    }

    fun saveNovuEmail(email: String) {
        preferences.edit().putString(NOVU_EMAIL_KEY, email).apply()
    }

    fun getNovuEmail(): String? {
        return preferences.getString(NOVU_EMAIL_KEY, null)
    }

    fun saveOfControl(time: String) {
        preferences.edit().putString(OF_CONTROL_KEY, time).apply()
    }

    fun getOfControl(): String? {
        return preferences.getString(OF_CONTROL_KEY, null)
    }

    fun saveNickname(nickname: String) {
        preferences.edit().putString(NICKNAME_KEY, nickname).apply()
    }

    fun getNickname(): String? {
        return preferences.getString(NICKNAME_KEY, null)
    }

    fun clearToken() {
        preferences.edit().remove(JWT_TOKEN_KEY).remove(AUTH_STATE_KEY).apply()
        Log.d("TokenManager", "Token cleared.")
    }




}