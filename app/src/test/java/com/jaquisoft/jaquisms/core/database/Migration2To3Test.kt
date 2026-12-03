package com.jaquisoft.jaquisms.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class Migration2To3Test {

    private val dbName = "migration-2-3.db"

    @Test
    fun `migration keeps legacy sms rows unscoped and adds the scope index`() = runTest {
        val context: Context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(dbName)
        createVersion2Database(context)

        val db = Room.databaseBuilder(context, JaquiSmsDatabase::class.java, dbName)
            .addMigrations(JaquiSmsDatabase.MIGRATION_2_3, JaquiSmsDatabase.MIGRATION_3_4, JaquiSmsDatabase.MIGRATION_4_5)
            .allowMainThreadQueries()
            .build()

        try {
            val legacy = db.smsMessageDao().findById("legacy-1")
            assertEquals("Hola mundo", legacy?.message)
            assertEquals("+573001234567", legacy?.phoneNumber)
            assertEquals("SENT", legacy?.status)
            assertNull(legacy?.ownerScope)

            val localHistory = db.smsMessageDao()
                .observeFiltered("LOCAL", null, null, "", null, null, 50, 0)
                .first()
            assertEquals(listOf("legacy-1"), localHistory.map { it.id })

            val accountHistory = db.smsMessageDao()
                .observeFiltered("ACC:acc_a", null, null, "", null, null, 50, 0)
                .first()
            assertTrue(accountHistory.isEmpty())

            assertTrue(hasIndex(db, "index_sms_messages_ownerScope"))

            val settings = db.gatewaySettingsDao().get()
            assertEquals("https://api.example.com/", settings?.apiBaseUrl)
        } finally {
            db.close()
        }
    }

    private fun hasIndex(db: JaquiSmsDatabase, name: String): Boolean {
        db.openHelper.readableDatabase.query("PRAGMA index_list(`sms_messages`)").use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
                if (cursor.getString(nameIndex) == name) return true
            }
        }
        return false
    }

    /** Recreates the exact v2 schema produced by MIGRATION_1_2 and seeds legacy rows. */
    private fun createVersion2Database(context: Context) {
        val database = context.openOrCreateDatabase(dbName, Context.MODE_PRIVATE, null)
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS `sms_messages` (" +
                "`id` TEXT NOT NULL, `externalReference` TEXT, `idempotencyKey` TEXT NOT NULL, " +
                "`source` TEXT NOT NULL, `phoneNumber` TEXT NOT NULL, `message` TEXT NOT NULL, " +
                "`subscriptionId` INTEGER, `encoding` TEXT NOT NULL, `segmentCount` INTEGER NOT NULL, " +
                "`characterCount` INTEGER NOT NULL, `status` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                "`queuedAt` INTEGER, `processingAt` INTEGER, `submittedAt` INTEGER, `sentAt` INTEGER, " +
                "`deliveredAt` INTEGER, `failedAt` INTEGER, `updatedAt` INTEGER NOT NULL, " +
                "`errorCode` TEXT, `errorMessage` TEXT, `attemptCount` INTEGER NOT NULL, " +
                "PRIMARY KEY(`id`))",
        )
        database.execSQL("CREATE INDEX IF NOT EXISTS `index_sms_messages_status` ON `sms_messages` (`status`)")
        database.execSQL("CREATE INDEX IF NOT EXISTS `index_sms_messages_createdAt` ON `sms_messages` (`createdAt`)")
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_sms_messages_subscriptionId` " +
                "ON `sms_messages` (`subscriptionId`)",
        )
        database.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_sms_messages_idempotencyKey` " +
                "ON `sms_messages` (`idempotencyKey`)",
        )
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS `sms_message_parts` (" +
                "`id` TEXT NOT NULL, `messageId` TEXT NOT NULL, `partIndex` INTEGER NOT NULL, " +
                "`totalParts` INTEGER NOT NULL, `status` TEXT NOT NULL, `callbackCode` INTEGER NOT NULL, " +
                "`submittedAt` INTEGER, `sentAt` INTEGER, `deliveredAt` INTEGER, `errorCode` TEXT, " +
                "`errorMessage` TEXT, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), " +
                "FOREIGN KEY(`messageId`) REFERENCES `sms_messages`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE)",
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_sms_message_parts_messageId` " +
                "ON `sms_message_parts` (`messageId`)",
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_sms_message_parts_status` " +
                "ON `sms_message_parts` (`status`)",
        )
        database.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_sms_message_parts_messageId_partIndex` " +
                "ON `sms_message_parts` (`messageId`, `partIndex`)",
        )
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS `sms_events` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `messageId` TEXT NOT NULL, " +
                "`partId` TEXT, `type` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                "`errorCode` TEXT, `metadata` TEXT, " +
                "FOREIGN KEY(`messageId`) REFERENCES `sms_messages`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE)",
        )
        database.execSQL("CREATE INDEX IF NOT EXISTS `index_sms_events_messageId` ON `sms_events` (`messageId`)")
        database.execSQL("CREATE INDEX IF NOT EXISTS `index_sms_events_createdAt` ON `sms_events` (`createdAt`)")
        database.execSQL("CREATE INDEX IF NOT EXISTS `index_sms_events_type` ON `sms_events` (`type`)")
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS `sms_processing_jobs` (" +
                "`messageId` TEXT NOT NULL, `state` TEXT NOT NULL, `attemptCount` INTEGER NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, `claimedAt` INTEGER, `updatedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`messageId`))",
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_sms_processing_jobs_state` " +
                "ON `sms_processing_jobs` (`state`)",
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_sms_processing_jobs_createdAt` " +
                "ON `sms_processing_jobs` (`createdAt`)",
        )
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS `gateway_settings` (" +
                "`id` INTEGER NOT NULL, `themeMode` TEXT NOT NULL, `language` TEXT NOT NULL, " +
                "`apiBaseUrl` TEXT NOT NULL, `onboardingCompleted` INTEGER NOT NULL, " +
                "`selectedSubscriptionId` INTEGER, `lastDiagnosticAt` INTEGER, " +
                "`engineEnabled` INTEGER NOT NULL, `dailySegmentLimit` INTEGER NOT NULL, " +
                "`monthlySegmentLimit` INTEGER NOT NULL, `maxSegmentsPerMessage` INTEGER NOT NULL, " +
                "`confirmManualSend` INTEGER NOT NULL, `historyRetentionDays` INTEGER NOT NULL, " +
                "`selectedCountryIso` TEXT NOT NULL, `allowSpecialDestinations` INTEGER NOT NULL, " +
                "`lastRecoveryAt` INTEGER, PRIMARY KEY(`id`))",
        )

        database.execSQL(
            "INSERT INTO `sms_messages` (" +
                "`id`, `externalReference`, `idempotencyKey`, `source`, `phoneNumber`, `message`, " +
                "`subscriptionId`, `encoding`, `segmentCount`, `characterCount`, `status`, `createdAt`, " +
                "`queuedAt`, `processingAt`, `submittedAt`, `sentAt`, `deliveredAt`, `failedAt`, " +
                "`updatedAt`, `errorCode`, `errorMessage`, `attemptCount`) VALUES (" +
                "'legacy-1', NULL, 'key-legacy-1', 'LOCAL_TEST', '+573001234567', 'Hola mundo', " +
                "1, 'GSM7', 1, 10, 'SENT', 1000, 1000, 1000, 1000, 1000, NULL, NULL, 1000, " +
                "NULL, NULL, 0)",
        )
        database.execSQL(
            "INSERT INTO `sms_processing_jobs` (`messageId`, `state`, `attemptCount`, `createdAt`, " +
                "`claimedAt`, `updatedAt`) VALUES ('legacy-1', 'DONE', 1, 1000, 1000, 1000)",
        )
        database.execSQL(
            "INSERT INTO `gateway_settings` (`id`, `themeMode`, `language`, `apiBaseUrl`, " +
                "`onboardingCompleted`, `selectedSubscriptionId`, `lastDiagnosticAt`, `engineEnabled`, " +
                "`dailySegmentLimit`, `monthlySegmentLimit`, `maxSegmentsPerMessage`, " +
                "`confirmManualSend`, `historyRetentionDays`, `selectedCountryIso`, " +
                "`allowSpecialDestinations`, `lastRecoveryAt`) VALUES (" +
                "1, 'SYSTEM', 'SYSTEM', 'https://api.example.com/', 1, NULL, NULL, 1, " +
                "100, 1000, 5, 1, 14, 'CO', 0, NULL)",
        )
        database.version = 2
        database.close()
    }
}