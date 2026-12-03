package com.jaquisoft.jaquisms.data.mapper

import com.jaquisoft.jaquisms.core.network.apikeys.ApiKeyDto
import com.jaquisoft.jaquisms.domain.model.ApiKeyEnvironment
import com.jaquisoft.jaquisms.domain.model.ApiKeyStatus
import com.jaquisoft.jaquisms.domain.model.DeviceAccessMode
import com.jaquisoft.jaquisms.domain.model.abbreviateDeviceId
import com.jaquisoft.jaquisms.domain.model.SimSubscription
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceMappersTest {

    @Test
    fun `sim report masks the phone number and normalizes the country`() {
        val sim = SimSubscription(
            subscriptionId = 7,
            slotIndex = 1,
            displayName = "",
            carrierName = "Telcel",
            countryIso = "mx",
            phoneNumber = "+52 155 1234 5678",
            isActive = true,
        )

        val report = sim.toReport(selectedSubscriptionId = null, fallbackSlot = 0)

        assertEquals(1, report.slotIndex)
        assertEquals("SIM 2", report.displayName)
        assertEquals("MX", report.countryIso)
        assertEquals("••••5678", report.maskedPhoneNumber)
        assertTrue(report.isAvailable)
        assertFalse(report.isDefault)
    }

    @Test
    fun `sim report marks the selected subscription as default`() {
        val sim = SimSubscription(subscriptionId = 7, slotIndex = 0, displayName = "Personal")

        val report = sim.toReport(selectedSubscriptionId = 7, fallbackSlot = 3)

        assertTrue(report.isDefault)
        assertEquals("Personal", report.displayName)
    }

    @Test
    fun `sim report never sends an unmaskable or invalid country`() {
        val sim = SimSubscription(
            subscriptionId = 1,
            slotIndex = null,
            displayName = "",
            countryIso = "MEX",
            phoneNumber = "123",
        )

        val report = sim.toReport(selectedSubscriptionId = null, fallbackSlot = 2)

        assertEquals(2, report.slotIndex)
        assertEquals("SIM 3", report.displayName)
        assertNull(report.countryIso)
        assertNull(report.maskedPhoneNumber)
    }

    @Test
    fun `long device ids are abbreviated keeping both ends`() {
        assertEquals("DEV-1234567890…9f2c", abbreviateDeviceId("DEV-1234567890abcdef9f2c"))
        assertEquals("short-id", abbreviateDeviceId("short-id"))
    }

    @Test
    fun `api key mapping honors environment, status and mutability`() {
        val dto = ApiKeyDto(
            id = "key_1",
            name = "JaquiLead",
            environment = "TEST",
            status = "PAUSED",
            maskedKey = "jqs_test_••••1234",
            scopes = listOf("integration:validate"),
            deviceAccessMode = "ALL",
            allowedDeviceIds = listOf("dev_1"),
        )

        val key = dto.toDomain()

        assertEquals(ApiKeyEnvironment.TEST, key.environment)
        assertEquals(ApiKeyStatus.PAUSED, key.status)
        assertEquals(DeviceAccessMode.ALL, key.deviceAccessMode)
        assertTrue(key.isMutable)
    }

    @Test
    fun `revoked api keys are not mutable`() {
        val key = ApiKeyDto(id = "key_2", name = "Old", status = "REVOKED").toDomain()

        assertFalse(key.isMutable)
    }
}
