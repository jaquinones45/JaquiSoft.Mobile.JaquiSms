package com.jaquisoft.jaquisms.data.repository

import com.jaquisoft.jaquisms.core.network.ApiConnectivity
import com.jaquisoft.jaquisms.core.network.ApiFactory
import com.jaquisoft.jaquisms.core.network.hostRoot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HealthRepository @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json,
) {
    suspend fun check(apiBaseUrl: String): ApiConnectivity = withContext(Dispatchers.IO) {
        runCatching {
            val api = ApiFactory.create(hostRoot(apiBaseUrl), okHttpClient, json)
            val health = api.health()
            val info = runCatching { api.info() }.getOrNull()
            ApiConnectivity(
                reachable = true,
                status = health.status,
                version = info?.version,
                error = null,
            )
        }.getOrElse { error ->
            ApiConnectivity(
                reachable = false,
                status = null,
                version = null,
                error = error.message ?: "network_error",
            )
        }
    }
}