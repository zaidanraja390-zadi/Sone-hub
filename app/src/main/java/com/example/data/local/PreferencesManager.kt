package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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
    val accessToken: String?,
    val refreshToken: String?,
    val user: UserProfile?,
)

class PreferencesManager(private val context: Context) {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val userAdapter = moshi.adapter(UserProfile::class.java)

    private object Keys {
        val ACCESS_TOKEN = stringPreferencesKey("supabase_access_token")
        val REFRESH_TOKEN = stringPreferencesKey("supabase_refresh_token")
        val USER_JSON = stringPreferencesKey("supabase_user_json")
    }

    val sessionFlow: Flow<StoredSession> = context.tailorDataStore.data.map { prefs ->
        val userJson = prefs[Keys.USER_JSON]
        val parsedUser = userJson?.let {
            runCatching { userAdapter.fromJson(it) }.getOrNull()
        }
        StoredSession(
            accessToken = prefs[Keys.ACCESS_TOKEN]?.takeIf { it.isNotBlank() },
            refreshToken = prefs[Keys.REFRESH_TOKEN]?.takeIf { it.isNotBlank() },
            user = parsedUser,
        )
    }

    suspend fun getSessionSnapshot(): StoredSession = sessionFlow.first()

    suspend fun saveAuthSession(accessToken: String, refreshToken: String?, user: UserProfile) {
        context.tailorDataStore.edit { prefs ->
            prefs[Keys.ACCESS_TOKEN] = accessToken
            if (!refreshToken.isNullOrBlank()) {
                prefs[Keys.REFRESH_TOKEN] = refreshToken
            }
            prefs[Keys.USER_JSON] = userAdapter.toJson(user)
        }
    }

    suspend fun saveTokens(accessToken: String, refreshToken: String?) {
        context.tailorDataStore.edit { prefs ->
            prefs[Keys.ACCESS_TOKEN] = accessToken
            if (!refreshToken.isNullOrBlank()) {
                prefs[Keys.REFRESH_TOKEN] = refreshToken
            }
        }
    }

    suspend fun saveUserProfile(user: UserProfile) {
        context.tailorDataStore.edit { prefs ->
            prefs[Keys.USER_JSON] = userAdapter.toJson(user)
        }
    }

    suspend fun clearAuthSession() {
        context.tailorDataStore.edit { prefs ->
            prefs.remove(Keys.ACCESS_TOKEN)
            prefs.remove(Keys.REFRESH_TOKEN)
            prefs.remove(Keys.USER_JSON)
        }
    }
}
