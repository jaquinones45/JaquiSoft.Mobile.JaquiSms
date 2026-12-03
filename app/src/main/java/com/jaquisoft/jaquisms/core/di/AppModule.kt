package com.jaquisoft.jaquisms.core.di

import android.content.Context
import androidx.room.Room
import com.jaquisoft.jaquisms.BuildConfig
import com.jaquisoft.jaquisms.core.auth.LocalScopeProvider
import com.jaquisoft.jaquisms.core.auth.SessionManager
import com.jaquisoft.jaquisms.core.database.JaquiSmsDatabase
import com.jaquisoft.jaquisms.core.database.dao.GatewayCommandDao
import com.jaquisoft.jaquisms.core.database.dao.GatewayConfigurationDao
import com.jaquisoft.jaquisms.core.database.dao.GatewayConnectionEventDao
import com.jaquisoft.jaquisms.core.database.dao.GatewayDiagnosticDao
import com.jaquisoft.jaquisms.core.database.dao.GatewayRuntimeStateDao
import com.jaquisoft.jaquisms.core.database.dao.GatewaySettingsDao
import com.jaquisoft.jaquisms.core.database.dao.RemoteSmsAttemptDao
import com.jaquisoft.jaquisms.core.database.dao.RemoteSmsEventDao
import com.jaquisoft.jaquisms.core.database.dao.RemoteSmsJobDao
import com.jaquisoft.jaquisms.core.database.dao.RemoteSmsSegmentDao
import com.jaquisoft.jaquisms.core.database.dao.RemoteSmsSettingsDao
import com.jaquisoft.jaquisms.core.database.dao.RemoteSmsSyncStateDao
import com.jaquisoft.jaquisms.core.database.dao.SmsEventDao
import com.jaquisoft.jaquisms.core.database.dao.SmsMessageDao
import com.jaquisoft.jaquisms.core.database.dao.SmsMessagePartDao
import com.jaquisoft.jaquisms.core.database.dao.SmsProcessingJobDao
import com.jaquisoft.jaquisms.core.permissions.AndroidSimProvider
import com.jaquisoft.jaquisms.core.permissions.SimProvider
import com.jaquisoft.jaquisms.core.permissions.SmsPermissionChecker
import com.jaquisoft.jaquisms.core.permissions.SmsPermissionManager
import com.jaquisoft.jaquisms.core.utils.AppClock
import com.jaquisoft.jaquisms.core.utils.IdGenerator
import com.jaquisoft.jaquisms.core.utils.SystemAppClock
import com.jaquisoft.jaquisms.core.utils.UuidGenerator
import com.jaquisoft.jaquisms.data.repository.HealthRepository
import com.jaquisoft.jaquisms.domain.gateway.AndroidSmsGateway
import com.jaquisoft.jaquisms.domain.gateway.SmsGateway
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .callTimeout(15, TimeUnit.SECONDS)

        if (BuildConfig.DEBUG) {
            builder.addInterceptor(
                HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC },
            )
        }
        return builder.build()
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): JaquiSmsDatabase =
        Room.databaseBuilder(context, JaquiSmsDatabase::class.java, JaquiSmsDatabase.NAME)
            .addMigrations(
                JaquiSmsDatabase.MIGRATION_1_2,
                JaquiSmsDatabase.MIGRATION_2_3,
                JaquiSmsDatabase.MIGRATION_3_4,
                JaquiSmsDatabase.MIGRATION_4_5,
            )
            .build()

    @Provides
    @Singleton
    fun provideLocalScopeProvider(session: SessionManager): LocalScopeProvider = session

    @Provides
    fun provideSmsMessageDao(database: JaquiSmsDatabase): SmsMessageDao = database.smsMessageDao()

    @Provides
    fun provideSmsMessagePartDao(database: JaquiSmsDatabase): SmsMessagePartDao =
        database.smsMessagePartDao()

    @Provides
    fun provideSmsEventDao(database: JaquiSmsDatabase): SmsEventDao = database.smsEventDao()

    @Provides
    fun provideSmsJobDao(database: JaquiSmsDatabase): SmsProcessingJobDao =
        database.smsProcessingJobDao()

    @Provides
    fun provideSettingsDao(database: JaquiSmsDatabase): GatewaySettingsDao =
        database.gatewaySettingsDao()

    @Provides
    fun provideGatewayRuntimeStateDao(database: JaquiSmsDatabase): GatewayRuntimeStateDao =
        database.gatewayRuntimeStateDao()

    @Provides
    fun provideGatewayConfigurationDao(database: JaquiSmsDatabase): GatewayConfigurationDao =
        database.gatewayConfigurationDao()

    @Provides
    fun provideGatewayConnectionEventDao(database: JaquiSmsDatabase): GatewayConnectionEventDao =
        database.gatewayConnectionEventDao()

    @Provides
    fun provideGatewayCommandDao(database: JaquiSmsDatabase): GatewayCommandDao =
        database.gatewayCommandDao()

    @Provides
    fun provideGatewayDiagnosticDao(database: JaquiSmsDatabase): GatewayDiagnosticDao =
        database.gatewayDiagnosticDao()

    @Provides
    fun provideRemoteSmsJobDao(database: JaquiSmsDatabase): RemoteSmsJobDao =
        database.remoteSmsJobDao()

    @Provides
    fun provideRemoteSmsAttemptDao(database: JaquiSmsDatabase): RemoteSmsAttemptDao =
        database.remoteSmsAttemptDao()

    @Provides
    fun provideRemoteSmsSegmentDao(database: JaquiSmsDatabase): RemoteSmsSegmentDao =
        database.remoteSmsSegmentDao()

    @Provides
    fun provideRemoteSmsEventDao(database: JaquiSmsDatabase): RemoteSmsEventDao =
        database.remoteSmsEventDao()

    @Provides
    fun provideRemoteSmsSyncStateDao(database: JaquiSmsDatabase): RemoteSmsSyncStateDao =
        database.remoteSmsSyncStateDao()

    @Provides
    fun provideRemoteSmsSettingsDao(database: JaquiSmsDatabase): RemoteSmsSettingsDao =
        database.remoteSmsSettingsDao()

    @Provides
    @IoDispatcher
    fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    @DefaultApiBaseUrl
    fun provideDefaultApiBaseUrl(): String = BuildConfig.API_BASE_URL

    @Provides
    @DiagnosticToken
    fun provideDiagnosticToken(): String = BuildConfig.WS_DIAGNOSTIC_TOKEN

    @Provides
    @WsPath
    fun provideWsPath(): String = BuildConfig.WS_PATH

    @Provides
    @Singleton
    fun provideSmsGateway(androidSmsGateway: AndroidSmsGateway): SmsGateway = androidSmsGateway

    @Provides
    @Singleton
    fun providePermissionChecker(manager: SmsPermissionManager): SmsPermissionChecker = manager

    @Provides
    @Singleton
    fun provideSimProvider(provider: AndroidSimProvider): SimProvider = provider

    @Provides
    @Singleton
    fun provideClock(clock: SystemAppClock): AppClock = clock

    @Provides
    @Singleton
    fun provideIdGenerator(generator: UuidGenerator): IdGenerator = generator

    @Provides
    @Singleton
    fun provideHealthRepository(client: OkHttpClient, json: Json): HealthRepository =
        HealthRepository(client, json)
}