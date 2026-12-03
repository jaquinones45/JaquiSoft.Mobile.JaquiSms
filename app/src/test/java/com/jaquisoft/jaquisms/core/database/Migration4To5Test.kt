package com.jaquisoft.jaquisms.core.database

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class Migration4To5Test {

    private val dbName = "migration-4-5.db"

    @Test
    fun `migration creates remote tables with a unique callback code`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(dbName)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(4) {
                    override fun onCreate(db: SupportSQLiteDatabase) = Unit
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )
        val db = helper.writableDatabase
        try {
            JaquiSmsDatabase.MIGRATION_4_5.migrate(db)

            for (table in listOf(
                "remote_sms_jobs",
                "remote_sms_attempts",
                "remote_sms_segments",
                "remote_sms_events",
                "remote_sms_sync_state",
                "remote_sms_settings",
            )) {
                assertTrue("missing table $table", tableExists(db, table))
            }
            assertTrue(
                hasIndex(db, "remote_sms_segments", "index_remote_sms_segments_callbackCode"),
            )

            db.execSQL(
                "INSERT INTO remote_sms_segments (" +
                    "segmentKey, jobId, attemptId, `index`, total, status, callbackCode, updatedAt" +
                    ") VALUES ('s1', 'j1', 'a1', 0, 1, 'PENDING', 5, 1)",
            )
            assertThrows(SQLiteException::class.java) {
                db.execSQL(
                    "INSERT INTO remote_sms_segments (" +
                        "segmentKey, jobId, attemptId, `index`, total, status, callbackCode, updatedAt" +
                        ") VALUES ('s2', 'j1', 'a1', 1, 2, 'PENDING', 5, 1)",
                )
            }
            assertEquals(1, countSegments(db))
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }

    private fun tableExists(db: SupportSQLiteDatabase, table: String): Boolean =
        db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='$table'").use {
            it.count > 0
        }

    private fun hasIndex(db: SupportSQLiteDatabase, table: String, index: String): Boolean =
        db.query("PRAGMA index_list(`$table`)").use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
                if (cursor.getString(nameIndex) == index) return true
            }
            false
        }

    private fun countSegments(db: SupportSQLiteDatabase): Int =
        db.query("SELECT COUNT(*) FROM remote_sms_segments").use {
            it.moveToFirst()
            it.getInt(0)
        }
}
