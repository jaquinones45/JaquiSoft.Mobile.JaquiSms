package com.jaquisoft.jaquisms.data.repository

import com.jaquisoft.jaquisms.core.database.dao.GatewaySettingsDao
import com.jaquisoft.jaquisms.core.designsystem.AppLanguage
import com.jaquisoft.jaquisms.core.designsystem.ThemeMode
import com.jaquisoft.jaquisms.core.di.DefaultApiBaseUrl
import com.jaquisoft.jaquisms.data.mapper.AppSettings
import com.jaquisoft.jaquisms.data.mapper.defaultSettings
import com.jaquisoft.jaquisms.data.mapper.toDomain
import com.jaquisoft.jaquisms.data.mapper.toEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepository @Inject constructor(
    private val dao: GatewaySettingsDao,
    @DefaultApiBaseUrl private val defaultApiBaseUrl: String,
) {
    val settings: Flow<AppSettings> = dao.observe().map { entity ->
        entity?.toDomain(defaultApiBaseUrl) ?: defaultSettings(defaultApiBaseUrl)
    }

    suspend fun current(): AppSettings =
        dao.get()?.toDomain(defaultApiBaseUrl) ?: defaultSettings(defaultApiBaseUrl)

    suspend fun setThemeMode(mode: ThemeMode) = mutate { it.copy(themeMode = mode) }

    suspend fun setLanguage(language: AppLanguage) = mutate { it.copy(language = language) }

    suspend fun setApiBaseUrl(url: String) = mutate { it.copy(apiBaseUrl = url) }

    suspend fun setOnboardingCompleted(completed: Boolean) =
        mutate { it.copy(onboardingCompleted = completed) }

    suspend fun setSelectedSubscriptionId(id: Int?) =
        mutate { it.copy(selectedSubscriptionId = id) }

    suspend fun setEngineEnabled(enabled: Boolean) = mutate { it.copy(engineEnabled = enabled) }

    suspend fun setDailySegmentLimit(limit: Int) =
        mutate { it.copy(dailySegmentLimit = limit.coerceIn(0, 10_000)) }

    suspend fun setMonthlySegmentLimit(limit: Int) =
        mutate { it.copy(monthlySegmentLimit = limit.coerceIn(0, 100_000)) }

    suspend fun setMaxSegmentsPerMessage(max: Int) =
        mutate { it.copy(maxSegmentsPerMessage = max.coerceIn(1, 10)) }

    suspend fun setConfirmManualSend(confirm: Boolean) =
        mutate { it.copy(confirmManualSend = confirm) }

    suspend fun setHistoryRetentionDays(days: Int) =
        mutate { it.copy(historyRetentionDays = days.coerceIn(1, 365)) }

    suspend fun setSelectedCountryIso(iso: String) = mutate { it.copy(selectedCountryIso = iso) }

    suspend fun recordDiagnosticCheck(timestamp: Long) =
        mutate { it.copy(lastDiagnosticAt = timestamp) }

    suspend fun recordRecovery(timestamp: Long) = mutate { it.copy(lastRecoveryAt = timestamp) }

    private suspend fun mutate(transform: (AppSettings) -> AppSettings) {
        val updated = transform(current())
        dao.upsert(updated.toEntity())
    }
}