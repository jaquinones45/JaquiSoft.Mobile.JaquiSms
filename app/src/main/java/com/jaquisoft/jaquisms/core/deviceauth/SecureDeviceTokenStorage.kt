package com.jaquisoft.jaquisms.core.deviceauth

import com.jaquisoft.jaquisms.core.security.SecureSecretStore
import com.jaquisoft.jaquisms.domain.model.DeviceCredentials
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Device credentials are stored encrypted with the Android Keystore and kept
 * strictly separated from the user session. The Device ID is not a secret, but
 * both tokens are; the full pair is scoped per account so switching accounts can
 * never reuse another tenant's device.
 */
@Singleton
class SecureDeviceTokenStorage @Inject constructor(
    private val secrets: SecureSecretStore,
    private val json: Json,
) {
    fun credentials(accountId: String): DeviceCredentials? {
        val raw = secrets.get(keyFor(accountId)) ?: return null
        return runCatching { json.decodeFromString(DeviceCredentials.serializer(), raw) }
            .getOrNull()
            ?.takeIf { it.accountId == accountId }
    }

    fun save(credentials: DeviceCredentials) {
        secrets.put(
            keyFor(credentials.accountId),
            json.encodeToString(DeviceCredentials.serializer(), credentials),
        )
    }

    fun clear(accountId: String) {
        secrets.remove(keyFor(accountId))
    }

    fun clearAll() {
        ACCOUNT_KEY_PREFIXES.forEach { prefix ->
            secrets.keysWithPrefix(prefix).forEach(secrets::remove)
        }
    }

    private fun keyFor(accountId: String): String = "$ACCOUNT_KEY_PREFIX$accountId"

    private companion object {
        const val ACCOUNT_KEY_PREFIX = "device_credentials_"
        val ACCOUNT_KEY_PREFIXES = listOf(ACCOUNT_KEY_PREFIX)
    }
}
