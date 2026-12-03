package com.jaquisoft.jaquisms.features.usage

import com.jaquisoft.jaquisms.data.repository.DashboardRepository
import com.jaquisoft.jaquisms.domain.model.ApiKeyScopes
import com.jaquisoft.jaquisms.features.history.ServerHistoryStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase07ContractsTest {

    @Test
    fun `usage periods map to backend values`() {
        assertEquals("day", UsagePeriod.DAY.apiValue)
        assertEquals("month", UsagePeriod.MONTH.apiValue)
        assertEquals("range", UsagePeriod.RANGE.apiValue)
    }

    @Test
    fun `usage dimensions map to backend values`() {
        assertEquals("device", UsageDimension.DEVICE.apiValue)
        assertEquals("sim", UsageDimension.SIM.apiValue)
        assertEquals("apiKey", UsageDimension.API_KEY.apiValue)
    }

    @Test
    fun `pending history filter expands to every pending status`() {
        assertEquals(
            "QUEUED,WAITING_FOR_DEVICE,RESERVED,ACCEPTED,SENDING",
            ServerHistoryStatus.PENDING.apiValue,
        )
        assertNull(ServerHistoryStatus.ALL.apiValue)
        assertEquals(DashboardRepository.PENDING_STATUSES, ServerHistoryStatus.PENDING.apiValue)
    }

    @Test
    fun `api key scopes include least privilege cancel scope`() {
        assertTrue(ApiKeyScopes.selectable.contains(ApiKeyScopes.SMS_CANCEL))
        assertEquals(7, ApiKeyScopes.selectable.size)
        assertEquals("sms:cancel", ApiKeyScopes.label(ApiKeyScopes.SMS_CANCEL))
        assertEquals(ApiKeyScopes.selectable.distinct().size, ApiKeyScopes.selectable.size)
    }
}