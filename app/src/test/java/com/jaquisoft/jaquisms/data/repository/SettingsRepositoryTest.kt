package com.jaquisoft.jaquisms.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.jaquisoft.jaquisms.core.database.JaquiSmsDatabase
import com.jaquisoft.jaquisms.core.database.entity.GatewaySettingsEntity
import com.jaquisoft.jaquisms.core.designsystem.AppLanguage
import com.jaquisoft.jaquisms.core.designsystem.ThemeMode
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SettingsRepositoryTest {

    private val defaultUrl = "http://10.0.2.2:3000/"
    private lateinit var db: JaquiSmsDatabase
    private lateinit var repository: SettingsRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, JaquiSmsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = SettingsRepository(db.gatewaySettingsDao(), defaultUrl)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `returns defaults when nothing is stored`() = runTest {
        val settings = repository.current()

        assertEquals(ThemeMode.SYSTEM, settings.themeMode)
        assertEquals(AppLanguage.SYSTEM, settings.language)
        assertEquals(defaultUrl, settings.apiBaseUrl)
        assertFalse(settings.onboardingCompleted)
    }

    @Test
    fun `persists theme language and api url`() = runTest {
        repository.setThemeMode(ThemeMode.DARK)
        repository.setLanguage(AppLanguage.SPANISH)
        repository.setApiBaseUrl("https://api.example.com/")

        val settings = repository.current()

        assertEquals(ThemeMode.DARK, settings.themeMode)
        assertEquals(AppLanguage.SPANISH, settings.language)
        assertEquals("https://api.example.com/", settings.apiBaseUrl)
    }

    @Test
    fun `persists onboarding completion and selected sim`() = runTest {
        repository.setOnboardingCompleted(true)
        repository.setSelectedSubscriptionId(3)

        val settings = repository.current()

        assertTrue(settings.onboardingCompleted)
        assertEquals(3, settings.selectedSubscriptionId)
    }

    @Test
    fun `blank stored url falls back to the build default`() = runTest {
        db.gatewaySettingsDao().upsert(GatewaySettingsEntity(apiBaseUrl = ""))

        assertEquals(defaultUrl, repository.current().apiBaseUrl)
    }
}