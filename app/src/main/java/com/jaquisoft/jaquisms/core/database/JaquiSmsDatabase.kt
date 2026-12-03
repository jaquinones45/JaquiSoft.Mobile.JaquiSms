package com.jaquisoft.jaquisms.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
import com.jaquisoft.jaquisms.core.database.entity.GatewayCommandEntity
import com.jaquisoft.jaquisms.core.database.entity.GatewayConfigurationEntity
import com.jaquisoft.jaquisms.core.database.entity.GatewayConnectionEventEntity
import com.jaquisoft.jaquisms.core.database.entity.GatewayDiagnosticEntity
import com.jaquisoft.jaquisms.core.database.entity.GatewayRuntimeStateEntity
import com.jaquisoft.jaquisms.core.database.entity.GatewaySettingsEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsAttemptEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsEventEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsJobEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsSegmentEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsSettingsEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsSyncStateEntity
import com.jaquisoft.jaquisms.core.database.entity.SmsEventEntity
import com.jaquisoft.jaquisms.core.database.entity.SmsMessageEntity
import com.jaquisoft.jaquisms.core.database.entity.SmsMessagePartEntity
import com.jaquisoft.jaquisms.core.database.entity.SmsProcessingJobEntity

@Database(
    entities = [
        SmsMessageEntity::class,
        SmsMessagePartEntity::class,
        SmsEventEntity::class,
        SmsProcessingJobEntity::class,
        GatewaySettingsEntity::class,
        GatewayRuntimeStateEntity::class,
        GatewayConfigurationEntity::class,
        GatewayConnectionEventEntity::class,
        GatewayCommandEntity::class,
        GatewayDiagnosticEntity::class,
        RemoteSmsJobEntity::class,
        RemoteSmsAttemptEntity::class,
        RemoteSmsSegmentEntity::class,
        RemoteSmsEventEntity::class,
        RemoteSmsSyncStateEntity::class,
        RemoteSmsSettingsEntity::class,
    ],
    version = 5,
    exportSchema = false,
)
abstract class JaquiSmsDatabase : RoomDatabase() {
    abstract fun smsMessageDao(): SmsMessageDao
    abstract fun smsMessagePartDao(): SmsMessagePartDao
    abstract fun smsEventDao(): SmsEventDao
    abstract fun smsProcessingJobDao(): SmsProcessingJobDao
    abstract fun gatewaySettingsDao(): GatewaySettingsDao
    abstract fun gatewayRuntimeStateDao(): GatewayRuntimeStateDao
    abstract fun gatewayConfigurationDao(): GatewayConfigurationDao
    abstract fun gatewayConnectionEventDao(): GatewayConnectionEventDao
    abstract fun gatewayCommandDao(): GatewayCommandDao
    abstract fun gatewayDiagnosticDao(): GatewayDiagnosticDao
    abstract fun remoteSmsJobDao(): RemoteSmsJobDao
    abstract fun remoteSmsAttemptDao(): RemoteSmsAttemptDao
    abstract fun remoteSmsSegmentDao(): RemoteSmsSegmentDao
    abstract fun remoteSmsEventDao(): RemoteSmsEventDao
    abstract fun remoteSmsSyncStateDao(): RemoteSmsSyncStateDao
    abstract fun remoteSmsSettingsDao(): RemoteSmsSettingsDao

    companion object {
        const val NAME = "jaquisms.db"

        /**
         * Non-destructive 1 -> 2 migration: the old `local_sms` rows are copied
         * into `sms_messages`, each one gets a MESSAGE_IMPORTED event, and the
         * old table is only dropped after the copy. No message is lost.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sms_messages` (" +
                        "`id` TEXT NOT NULL, " +
                        "`externalReference` TEXT, " +
                        "`idempotencyKey` TEXT NOT NULL, " +
                        "`source` TEXT NOT NULL, " +
                        "`phoneNumber` TEXT NOT NULL, " +
                        "`message` TEXT NOT NULL, " +
                        "`subscriptionId` INTEGER, " +
                        "`encoding` TEXT NOT NULL, " +
                        "`segmentCount` INTEGER NOT NULL, " +
                        "`characterCount` INTEGER NOT NULL, " +
                        "`status` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`queuedAt` INTEGER, " +
                        "`processingAt` INTEGER, " +
                        "`submittedAt` INTEGER, " +
                        "`sentAt` INTEGER, " +
                        "`deliveredAt` INTEGER, " +
                        "`failedAt` INTEGER, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "`errorCode` TEXT, " +
                        "`errorMessage` TEXT, " +
                        "`attemptCount` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_sms_messages_status` " +
                        "ON `sms_messages` (`status`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_sms_messages_createdAt` " +
                        "ON `sms_messages` (`createdAt`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_sms_messages_subscriptionId` " +
                        "ON `sms_messages` (`subscriptionId`)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_sms_messages_idempotencyKey` " +
                        "ON `sms_messages` (`idempotencyKey`)",
                )

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sms_message_parts` (" +
                        "`id` TEXT NOT NULL, " +
                        "`messageId` TEXT NOT NULL, " +
                        "`partIndex` INTEGER NOT NULL, " +
                        "`totalParts` INTEGER NOT NULL, " +
                        "`status` TEXT NOT NULL, " +
                        "`callbackCode` INTEGER NOT NULL, " +
                        "`submittedAt` INTEGER, " +
                        "`sentAt` INTEGER, " +
                        "`deliveredAt` INTEGER, " +
                        "`errorCode` TEXT, " +
                        "`errorMessage` TEXT, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`), " +
                        "FOREIGN KEY(`messageId`) REFERENCES `sms_messages`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_sms_message_parts_messageId` " +
                        "ON `sms_message_parts` (`messageId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_sms_message_parts_status` " +
                        "ON `sms_message_parts` (`status`)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS " +
                        "`index_sms_message_parts_messageId_partIndex` " +
                        "ON `sms_message_parts` (`messageId`, `partIndex`)",
                )

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sms_events` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`messageId` TEXT NOT NULL, " +
                        "`partId` TEXT, " +
                        "`type` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`errorCode` TEXT, " +
                        "`metadata` TEXT, " +
                        "FOREIGN KEY(`messageId`) REFERENCES `sms_messages`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_sms_events_messageId` " +
                        "ON `sms_events` (`messageId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_sms_events_createdAt` " +
                        "ON `sms_events` (`createdAt`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_sms_events_type` " +
                        "ON `sms_events` (`type`)",
                )

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sms_processing_jobs` (" +
                        "`messageId` TEXT NOT NULL, " +
                        "`state` TEXT NOT NULL, " +
                        "`attemptCount` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`claimedAt` INTEGER, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`messageId`))",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_sms_processing_jobs_state` " +
                        "ON `sms_processing_jobs` (`state`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_sms_processing_jobs_createdAt` " +
                        "ON `sms_processing_jobs` (`createdAt`)",
                )

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `gateway_settings_new` (" +
                        "`id` INTEGER NOT NULL, " +
                        "`themeMode` TEXT NOT NULL, " +
                        "`language` TEXT NOT NULL, " +
                        "`apiBaseUrl` TEXT NOT NULL, " +
                        "`onboardingCompleted` INTEGER NOT NULL, " +
                        "`selectedSubscriptionId` INTEGER, " +
                        "`lastDiagnosticAt` INTEGER, " +
                        "`engineEnabled` INTEGER NOT NULL, " +
                        "`dailySegmentLimit` INTEGER NOT NULL, " +
                        "`monthlySegmentLimit` INTEGER NOT NULL, " +
                        "`maxSegmentsPerMessage` INTEGER NOT NULL, " +
                        "`confirmManualSend` INTEGER NOT NULL, " +
                        "`historyRetentionDays` INTEGER NOT NULL, " +
                        "`selectedCountryIso` TEXT NOT NULL, " +
                        "`allowSpecialDestinations` INTEGER NOT NULL, " +
                        "`lastRecoveryAt` INTEGER, " +
                        "PRIMARY KEY(`id`))",
                )
                db.execSQL(
                    "INSERT INTO `gateway_settings_new` (" +
                        "`id`, `themeMode`, `language`, `apiBaseUrl`, `onboardingCompleted`, " +
                        "`selectedSubscriptionId`, `lastDiagnosticAt`, `engineEnabled`, " +
                        "`dailySegmentLimit`, `monthlySegmentLimit`, `maxSegmentsPerMessage`, " +
                        "`confirmManualSend`, `historyRetentionDays`, `selectedCountryIso`, " +
                        "`allowSpecialDestinations`, `lastRecoveryAt`) " +
                        "SELECT `id`, `themeMode`, `language`, `apiBaseUrl`, `onboardingCompleted`, " +
                        "`selectedSubscriptionId`, `lastDiagnosticAt`, 1, 100, 1000, 5, 1, 14, " +
                        "'CO', 0, NULL FROM `gateway_settings`",
                )
                db.execSQL("DROP TABLE `gateway_settings`")
                db.execSQL("ALTER TABLE `gateway_settings_new` RENAME TO `gateway_settings`")

                db.execSQL(
                    "INSERT INTO `sms_messages` (" +
                        "`id`, `externalReference`, `idempotencyKey`, `source`, `phoneNumber`, " +
                        "`message`, `subscriptionId`, `encoding`, `segmentCount`, `characterCount`, " +
                        "`status`, `createdAt`, `queuedAt`, `processingAt`, `submittedAt`, " +
                        "`sentAt`, `deliveredAt`, `failedAt`, `updatedAt`, `errorCode`, " +
                        "`errorMessage`, `attemptCount`) " +
                        "SELECT `id`, NULL, 'legacy-' || `id`, 'LOCAL_TEST', `phoneNumber`, " +
                        "`message`, `subscriptionId`, 'GSM7', `segmentCount`, LENGTH(`message`), " +
                        "CASE `status` " +
                        "WHEN 'PENDING' THEN 'CREATED' " +
                        "WHEN 'SENDING' THEN 'PROCESSING' " +
                        "WHEN 'SENT' THEN 'SENT' " +
                        "WHEN 'DELIVERED' THEN 'DELIVERED' " +
                        "WHEN 'FAILED' THEN 'FAILED' " +
                        "ELSE 'UNKNOWN' END, " +
                        "`createdAt`, " +
                        "CASE WHEN `status` = 'PENDING' THEN NULL ELSE `createdAt` END, " +
                        "NULL, " +
                        "CASE WHEN `status` IN ('SENT', 'DELIVERED', 'FAILED', 'UNKNOWN') " +
                        "THEN `createdAt` ELSE NULL END, " +
                        "`sentAt`, `deliveredAt`, " +
                        "CASE WHEN `status` IN ('FAILED', 'UNKNOWN') THEN `createdAt` ELSE NULL END, " +
                        "`createdAt`, NULL, `errorMessage`, 0 " +
                        "FROM `local_sms`",
                )
                db.execSQL(
                    "INSERT INTO `sms_events` " +
                        "(`messageId`, `partId`, `type`, `createdAt`, `errorCode`, `metadata`) " +
                        "SELECT `id`, NULL, 'MESSAGE_IMPORTED', `createdAt`, NULL, " +
                        "'legacy local_sms row' FROM `local_sms`",
                )
                db.execSQL("DROP TABLE `local_sms`")
            }
        }

        /**
         * Adds the local data isolation scope. Existing rows stay NULL, which
         * means "device-local before sign-in": they are never auto-assigned to
         * an account and remain visible only while signed out.
         */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sms_messages` ADD COLUMN `ownerScope` TEXT")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_sms_messages_ownerScope` " +
                        "ON `sms_messages` (`ownerScope`)",
                )
            }
        }
        /**
         * Adds the gateway runtime tables. All are new, so no existing data is
         * touched and a downgrade only loses gateway history, never SMS data.
         */
        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `gateway_runtime_state` (" +
                        "`id` INTEGER NOT NULL, " +
                        "`manualEnabled` INTEGER NOT NULL, " +
                        "`adminPaused` INTEGER NOT NULL, " +
                        "`state` TEXT NOT NULL, " +
                        "`connectionId` TEXT, " +
                        "`lastErrorCode` TEXT, " +
                        "`lastErrorAt` TEXT, " +
                        "`lastConnectedAt` INTEGER, " +
                        "`lastDisconnectedAt` INTEGER, " +
                        "`lastHeartbeatAt` INTEGER, " +
                        "`reconnectAttempt` INTEGER NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `gateway_configuration` (" +
                        "`id` INTEGER NOT NULL, " +
                        "`version` INTEGER NOT NULL, " +
                        "`gatewayEnabled` INTEGER NOT NULL, " +
                        "`heartbeatIntervalSeconds` INTEGER NOT NULL, " +
                        "`heartbeatTimeoutSeconds` INTEGER NOT NULL, " +
                        "`allowedSimIds` TEXT NOT NULL, " +
                        "`defaultSimId` TEXT, " +
                        "`remoteSmsAvailable` INTEGER NOT NULL, " +
                        "`updatedAt` TEXT, " +
                        "PRIMARY KEY(`id`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `gateway_connection_events` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`type` TEXT NOT NULL, " +
                        "`at` INTEGER NOT NULL, " +
                        "`detail` TEXT)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_gateway_connection_events_at` " +
                        "ON `gateway_connection_events` (`at`)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `gateway_commands` (" +
                        "`commandId` TEXT NOT NULL, " +
                        "`type` TEXT NOT NULL, " +
                        "`status` TEXT NOT NULL, " +
                        "`receivedAt` INTEGER NOT NULL, " +
                        "`completedAt` INTEGER, " +
                        "`errorCode` TEXT, " +
                        "PRIMARY KEY(`commandId`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `gateway_diagnostics` (" +
                        "`id` INTEGER NOT NULL, " +
                        "`payload` TEXT NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))",
                )
            }
        }

        /**
         * Adds the remote job tables. Every table is new and nothing existing is
         * altered, so a downgrade can only lose remote-job history, never local
         * SMS data. No destructive fallback is configured on the builder.
         */
        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `remote_sms_jobs` (" +
                        "`jobId` TEXT NOT NULL, " +
                        "`attemptId` TEXT, " +
                        "`attemptNumber` INTEGER NOT NULL, " +
                        "`reservationId` TEXT, " +
                        "`reservationExpiresAt` INTEGER, " +
                        "`simId` TEXT, " +
                        "`phoneNumber` TEXT NOT NULL, " +
                        "`phoneMasked` TEXT NOT NULL, " +
                        "`message` TEXT NOT NULL, " +
                        "`encoding` TEXT NOT NULL, " +
                        "`estimatedSegments` INTEGER NOT NULL, " +
                        "`actualSegments` INTEGER, " +
                        "`status` TEXT NOT NULL, " +
                        "`serverStatus` TEXT, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`expiresAt` INTEGER NOT NULL, " +
                        "`acceptedAt` INTEGER, " +
                        "`startedAt` INTEGER, " +
                        "`completedAt` INTEGER, " +
                        "`errorCode` TEXT, " +
                        "`errorMessage` TEXT, " +
                        "`contentPurged` INTEGER NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`jobId`))",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_remote_sms_jobs_status` " +
                        "ON `remote_sms_jobs` (`status`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_remote_sms_jobs_createdAt` " +
                        "ON `remote_sms_jobs` (`createdAt`)",
                )

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `remote_sms_attempts` (" +
                        "`jobId` TEXT NOT NULL, " +
                        "`attemptId` TEXT NOT NULL, " +
                        "`attemptNumber` INTEGER NOT NULL, " +
                        "`simId` TEXT, " +
                        "`subscriptionId` INTEGER, " +
                        "`status` TEXT NOT NULL, " +
                        "`reservedAt` INTEGER NOT NULL, " +
                        "`reservationExpiresAt` INTEGER NOT NULL, " +
                        "`acceptedAt` INTEGER, " +
                        "`startedAt` INTEGER, " +
                        "`completedAt` INTEGER, " +
                        "`errorCode` TEXT, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`jobId`, `attemptId`))",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_remote_sms_attempts_attemptId` " +
                        "ON `remote_sms_attempts` (`attemptId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_remote_sms_attempts_status` " +
                        "ON `remote_sms_attempts` (`status`)",
                )

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `remote_sms_segments` (" +
                        "`segmentKey` TEXT NOT NULL, " +
                        "`jobId` TEXT NOT NULL, " +
                        "`attemptId` TEXT NOT NULL, " +
                        "`index` INTEGER NOT NULL, " +
                        "`total` INTEGER NOT NULL, " +
                        "`status` TEXT NOT NULL, " +
                        "`callbackCode` INTEGER NOT NULL, " +
                        "`nativeResultCode` INTEGER, " +
                        "`submittedAt` INTEGER, " +
                        "`sentAt` INTEGER, " +
                        "`deliveredAt` INTEGER, " +
                        "`failedAt` INTEGER, " +
                        "`errorCode` TEXT, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`segmentKey`))",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_remote_sms_segments_jobId` " +
                        "ON `remote_sms_segments` (`jobId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_remote_sms_segments_status` " +
                        "ON `remote_sms_segments` (`status`)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_remote_sms_segments_callbackCode` " +
                        "ON `remote_sms_segments` (`callbackCode`)",
                )

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `remote_sms_events` (" +
                        "`eventId` TEXT NOT NULL, " +
                        "`jobId` TEXT NOT NULL, " +
                        "`attemptId` TEXT NOT NULL, " +
                        "`status` TEXT NOT NULL, " +
                        "`segmentsJson` TEXT NOT NULL, " +
                        "`occurredAt` INTEGER NOT NULL, " +
                        "`state` TEXT NOT NULL, " +
                        "`attempts` INTEGER NOT NULL, " +
                        "`nextAttemptAt` INTEGER NOT NULL, " +
                        "`lastError` TEXT, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`eventId`))",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_remote_sms_events_jobId` " +
                        "ON `remote_sms_events` (`jobId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_remote_sms_events_state` " +
                        "ON `remote_sms_events` (`state`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_remote_sms_events_nextAttemptAt` " +
                        "ON `remote_sms_events` (`nextAttemptAt`)",
                )

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `remote_sms_sync_state` (" +
                        "`id` INTEGER NOT NULL, " +
                        "`lastJobsAt` INTEGER, " +
                        "`lastClaimAt` INTEGER, " +
                        "`lastResultSyncAt` INTEGER, " +
                        "`lastHintAt` INTEGER, " +
                        "`pendingCount` INTEGER NOT NULL, " +
                        "`lastErrorCode` TEXT, " +
                        "`lastErrorAt` INTEGER, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))",
                )

                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `remote_sms_settings` (" +
                        "`id` INTEGER NOT NULL, " +
                        "`executionAuthorized` INTEGER NOT NULL, " +
                        "`sendWindowEnabled` INTEGER NOT NULL, " +
                        "`sendWindowStartHour` INTEGER NOT NULL, " +
                        "`sendWindowEndHour` INTEGER NOT NULL, " +
                        "`maxSegmentsPerMessage` INTEGER NOT NULL, " +
                        "`dailySegmentLimit` INTEGER NOT NULL, " +
                        "`monthlySegmentLimit` INTEGER NOT NULL, " +
                        "`allowInternationalSms` INTEGER NOT NULL, " +
                        "`serverGatewayEnabled` INTEGER NOT NULL, " +
                        "`serverRemoteSmsAvailable` INTEGER NOT NULL, " +
                        "`serverSettingsAt` INTEGER, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))",
                )
            }
        }
    }
}