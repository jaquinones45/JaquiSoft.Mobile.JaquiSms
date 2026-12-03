package com.jaquisoft.jaquisms.core.auth

import android.content.Context
import com.jaquisoft.jaquisms.core.security.SecureSecretStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persistent auth material. Only the opaque refresh token, the cached profile
 * snapshot and the selected account are persisted; both are encrypted with the
 * Android Keystore. The access token never touches disk.
 */
@Singleton
class SecureTokenStorage @Inject constructor(
    @ApplicationContext context: Context,
    private val secrets: SecureSecretStore,
) {
    private val preferences = context.getSharedPreferences(INSTALLATION_PREFS, Context.MODE_PRIVATE)

    fun refreshToken(): String? = secrets.get(KEY_REFRESH_TOKEN)

    fun saveRefreshToken(token: String) = secrets.put(KEY_REFRESH_TOKEN, token)

    fun cachedSession(): String? = secrets.get(KEY_CACHED_SESSION)

    fun saveCachedSession(json: String) = secrets.put(KEY_CACHED_SESSION, json)

    fun activeAccountId(): String? = secrets.get(KEY_ACTIVE_ACCOUNT)

    fun saveActiveAccountId(accountId: String?) {
        if (accountId == null) secrets.remove(KEY_ACTIVE_ACCOUNT)
        else secrets.put(KEY_ACTIVE_ACCOUNT, accountId)
    }

    fun installationId(): String {
        val existing = preferences.getString(KEY_INSTALLATION_ID, null)
        if (existing != null) return existing
        val created = "install_${UUID.randomUUID().toString().replace("-", "")}"
        preferences.edit().putString(KEY_INSTALLATION_ID, created).apply()
        return created
    }

    /** Clears the session but keeps the installation id used for session naming. */
    fun clearSession() {
        secrets.remove(KEY_REFRESH_TOKEN)
        secrets.remove(KEY_CACHED_SESSION)
        secrets.remove(KEY_ACTIVE_ACCOUNT)
    }

    private companion object {
        const val INSTALLATION_PREFS = "jaquisms_installation"
        const val KEY_INSTALLATION_ID = "installation_id"

        const val KEY_REFRESH_TOKEN = "auth_refresh_token"
        const val KEY_CACHED_SESSION = "auth_cached_session"
        const val KEY_ACTIVE_ACCOUNT = "auth_active_account"
    }
}