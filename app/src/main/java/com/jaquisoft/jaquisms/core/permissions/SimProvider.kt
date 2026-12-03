package com.jaquisoft.jaquisms.core.permissions

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import com.jaquisoft.jaquisms.data.repository.SettingsRepository
import com.jaquisoft.jaquisms.domain.model.SimSubscription
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

sealed interface SimSelection {
    data class Selected(val subscription: SimSubscription) : SimSelection
    data class Missing(val subscriptionId: Int) : SimSelection
    data object NotSelected : SimSelection
    data object NoSims : SimSelection
}

interface SimProvider {
    fun isTelephonyAvailable(): Boolean
    suspend fun subscriptions(): List<SimSubscription>
    suspend fun select(requestedId: Int?): SimSelection
}

@Singleton
class AndroidSimProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
) : SimProvider {

    override fun isTelephonyAvailable(): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)

    @SuppressLint("MissingPermission")
    override suspend fun subscriptions(): List<SimSubscription> {
        if (!isTelephonyAvailable()) return emptyList()
        val manager = context.getSystemService(SubscriptionManager::class.java) ?: return emptyList()

        return try {
            val defaultSmsId = runCatching {
                SubscriptionManager.getDefaultSmsSubscriptionId()
            }.getOrNull() ?: SubscriptionManager.getDefaultSubscriptionId()

            manager.activeSubscriptionInfoList.orEmpty().map { info ->
                info.toDomain(defaultSmsId)
            }
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    override suspend fun select(requestedId: Int?): SimSelection {
        val subscriptions = subscriptions()
        if (subscriptions.isEmpty()) return SimSelection.NoSims

        val settings = settingsRepository.current()
        val persisted = settings.selectedSubscriptionId
        val targetId = requestedId
            ?: persisted
            ?: subscriptions.firstOrNull { it.isDefaultForSms }?.subscriptionId
            ?: return SimSelection.NotSelected

        return subscriptions.firstOrNull { it.subscriptionId == targetId }
            ?.let(SimSelection::Selected)
            ?: SimSelection.Missing(targetId)
    }

    @SuppressLint("MissingPermission")
    private fun SubscriptionInfo.toDomain(defaultSmsId: Int): SimSubscription {
        val slot = simSlotIndex
        val number = runCatching { number }.getOrNull()?.takeIf { it.isNotBlank() }
        return SimSubscription(
            subscriptionId = subscriptionId,
            slotIndex = slot.takeIf { it >= 0 },
            displayName = displayName?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                ?: if (slot >= 0) "SIM ${slot + 1}" else "SIM",
            carrierName = carrierName?.toString()?.takeIf { it.isNotBlank() },
            countryIso = countryIso?.takeIf { it.isNotBlank() },
            phoneNumber = number,
            isEmbedded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) isEmbedded else null,
            isDefaultForSms = subscriptionId == defaultSmsId,
            isActive = true,
        )
    }
}