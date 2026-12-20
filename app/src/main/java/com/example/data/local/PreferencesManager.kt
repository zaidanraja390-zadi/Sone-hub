package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.data.model.UserProfile
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.tailorDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "tailor_shop_prefs",
)

data class StoredSession(
    val serverBaseUrl: String,
    val authToken: String?,
    val user: UserProfile?,
)

class PreferencesManager(private val context: Context) {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val userAdapter = moshi.adapter(UserProfile::class.java)

    private object Keys {
        val SERVER_BASE_URL = stringPreferencesKey("server_base_url")
        val AUTH_TOKEN = stringPreferencesKey("auth_token")
        val USER_JSON = stringPreferencesKey("user_json")
    }

    val sessionFlow: Flow<StoredSession> = context.tailorDataStore.data.map { prefs ->
        val rawUrl = prefs[Keys.SERVER_BASE_URL]
            ?.takeIf { it.isNotBlank() }
            ?: BuildConfig.DEFAULT_API_BASE_URL
        val userJson = prefs[Keys.USER_JSON]
        val parsedUser = userJson?.let {
            runCatching { userAdapter.fromJson(it) }.getOrNull()
        }
        StoredSession(
            serverBaseUrl = normalizeBaseUrl(rawUrl),
            authToken = prefs[Keys.AUTH_TOKEN]?.takeIf { it.isNotBlank() },
            user = parsedUser,
        )
    }

    suspend fun getSessionSnapshot(): StoredSession = sessionFlow.first()

    suspend fun saveServerBaseUrl(rawUrl: String) {
        val normalized = normalizeBaseUrl(rawUrl)
        context.tailorDataStore.edit { prefs ->
            prefs[Keys.SERVER_BASE_URL] = normalized
        }
    }

    suspend fun saveAuthSession(token: String, user: UserProfile) {
        context.tailorDataStore.edit { prefs ->
            prefs[Keys.AUTH_TOKEN] = token
            prefs[Keys.USER_JSON] = userAdapter.toJson(user)
        }
    }

    suspend fun saveUserProfile(user: UserProfile) {
        context.tailorDataStore.edit { prefs ->
            prefs[Keys.USER_JSON] = userAdapter.toJson(user)
        }
    }

    suspend fun clearAuthSession() {
        context.tailorDataStore.edit { prefs ->
            prefs.remove(Keys.AUTH_TOKEN)
            prefs.remove(Keys.USER_JSON)
        }
    }

    companion object {
        fun normalizeBaseUrl(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return ""
            val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed
            } else {
                "https://$trimmed"
            }
            return if (withScheme.endsWith("/")) withScheme else "$withScheme/"
        }
    }
}
