package com.jaquisoft.jaquisms.features.integrations

import com.jaquisoft.jaquisms.domain.model.DeviceAccessMode
import com.jaquisoft.jaquisms.domain.model.DeviceSim
import com.jaquisoft.jaquisms.domain.model.DeviceStatus
import com.jaquisoft.jaquisms.domain.model.DeviceConnectionStatus
import com.jaquisoft.jaquisms.domain.model.DeviceSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiKeyWizardValidationTest {

    @Test
    fun `blank numeric limits are allowed`() {
        assertTrue(ApiKeyWizardUiState().limitsValid)
    }

    @Test
    fun `numeric limits must be positive integers`() {
        assertFalse(ApiKeyWizardUiState(dailyLimit = "0").limitsValid)
        assertFalse(ApiKeyWizardUiState(monthlyLimit = "-5").limitsValid)
        assertFalse(ApiKeyWizardUiState(rpmLimit = "abc").limitsValid)
        assertTrue(
            ApiKeyWizardUiState(
                dailyLimit = "500",
                monthlyLimit = "10000",
                rpmLimit = "10",
            ).limitsValid,
        )
    }

    @Test
    fun `countries accept iso codes and normalize case`() {
        val state = ApiKeyWizardUiState(countries = " co, us ;mx ")
        assertTrue(state.countriesValid)
        assertEquals(listOf("CO", "US", "MX"), state.parsedCountries)
        assertEquals(emptyList<String>(), ApiKeyWizardUiState().parsedCountries)
    }

    @Test
    fun `countries reject non iso values`() {
        assertFalse(ApiKeyWizardUiState(countries = "COL").countriesValid)
        assertFalse(ApiKeyWizardUiState(countries = "C1").countriesValid)
    }

    @Test
    fun `expiry requires iso date`() {
        assertTrue(ApiKeyWizardUiState().expiryValid)
        assertTrue(ApiKeyWizardUiState(expiresAt = "2027-01-01").expiryValid)
        assertFalse(ApiKeyWizardUiState(expiresAt = "01/01/2027").expiryValid)
        assertFalse(ApiKeyWizardUiState(expiresAt = "2027-13-01").expiryValid)
    }

    @Test
    fun `selected devices drive available sims`() {
        val simA = DeviceSim(id = "sim_1", slotIndex = 0, displayName = "SIM 1")
        val simB = DeviceSim(id = "sim_2", slotIndex = 1, displayName = "SIM 2")
        val deviceA = device("dev_1", simA)
        val deviceB = device("dev_2", simB)
        val state = ApiKeyWizardUiState(
            devices = listOf(deviceA, deviceB),
            deviceAccessMode = DeviceAccessMode.SELECTED,
            selectedDeviceIds = setOf("dev_1"),
        )
        assertEquals(listOf(deviceA), state.selectedDevices)
        assertEquals(listOf(simA), state.availableSims)
    }

    private fun device(id: String, sim: DeviceSim) = DeviceSummary(
        id = id,
        name = "Device $id",
        status = DeviceStatus.ACTIVE,
        connectionStatus = DeviceConnectionStatus.OFFLINE,
        sims = listOf(sim),
    )
}
