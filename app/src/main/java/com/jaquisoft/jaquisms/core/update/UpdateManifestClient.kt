package com.jaquisoft.jaquisms.core.update

import com.jaquisoft.jaquisms.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UpdateManifestClient @Inject constructor(
    private val client: OkHttpClient,
    private val json: Json,
) {
    suspend fun fetch(url: String = BuildConfig.UPDATE_MANIFEST_URL): UpdateManifest? =
        withContext(Dispatchers.IO) {
            if (!UpdatePolicy.isTrustedUrl(url)) return@withContext null
            runCatching {
                val request = Request.Builder()
                    .url(url)
                    .cacheControl(CacheControl.Builder().noCache().build())
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val body = response.body?.string() ?: return@use null
                    json.decodeFromString(UpdateManifest.serializer(), body)
                }
            }.getOrNull()?.takeIf(UpdatePolicy::isValidManifest)
        }
}
