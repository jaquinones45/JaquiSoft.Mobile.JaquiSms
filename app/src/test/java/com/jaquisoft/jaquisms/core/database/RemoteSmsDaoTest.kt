package com.jaquisoft.jaquisms.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsAttemptEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsEventEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsJobEntity
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsJobStatus
import com.jaquisoft.jaquisms.core.database.entity.RemoteSmsSegmentEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class RemoteSmsDaoTest {

    private lateinit var db: JaquiSmsDatabase

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, JaquiSmsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `segments get unique callback codes derived from row ids`() = runTest {
        val dao = db.remoteSmsSegmentDao()
        val now = 1_000L
        val base = dao.maxRowId()
        val codes = (0..2).map { ((base + 1 + it) and 0x7FFFFFFF).toInt() }
        dao.insertAll(
            (0..2).map { index ->
                segment(
                    key = "seg-$index",
                    index = index,
                    status = "PENDING",
                    code = codes[index],
                    at = now,
                )
            },
        )

        assertEquals(3, codes.distinct().size)
        assertEquals(2, dao.findByCallbackCode(codes[2])?.index)
        assertEquals(2, dao.maxRowId() - base - 1)

        dao.markAllSubmitted("job-1", "attempt-1", now)
        assertEquals("SUBMITTED", dao.find("seg-0")?.status)
        dao.markSent("seg-0", -1, now)
        dao.markDelivered("seg-0", -1, now)
        assertEquals("DELIVERED", dao.find("seg-0")?.status)
        dao.markSent("seg-1", 2, now + 1)
        assertEquals("SENT", dao.find("seg-1")?.status)
    }

    @Test
    fun `events are deduplicated by event id`() = runTest {
        val dao = db.remoteSmsEventDao()
        val event = RemoteSmsEventEntity(
            eventId = "evt-1",
            jobId = "job-1",
            attemptId = "attempt-1",
            status = "SENT",
            segmentsJson = "[]",
            occurredAt = 10,
            createdAt = 10,
            updatedAt = 10,
        )
        dao.insert(event)
        dao.insert(event.copy(occurredAt = 20))
        assertEquals(1, dao.pendingCount())
    }

    @Test
    fun `expired reservations are found and terminal jobs purge content`() = runTest {
        val now = 10_000L
        db.remoteSmsJobDao().upsert(
            RemoteSmsJobEntity(
                jobId = "job-1",
                attemptId = "attempt-1",
                phoneNumber = "+573001234567",
                phoneMasked = "+57***4567",
                message = "secret body",
                status = RemoteSmsJobStatus.CLAIMED,
                createdAt = now,
                expiresAt = now + 60_000,
                updatedAt = now,
            ),
        )
        db.remoteSmsAttemptDao().upsert(
            RemoteSmsAttemptEntity(
                jobId = "job-1",
                attemptId = "attempt-1",
                attemptNumber = 1,
                status = "RESERVED",
                reservedAt = now,
                reservationExpiresAt = now - 1,
                updatedAt = now,
            ),
        )

        assertEquals(1, db.remoteSmsAttemptDao().expiredReservations(now).size)

        db.remoteSmsJobDao().markCompleted(
            "job-1",
            RemoteSmsJobStatus.SENT,
            now,
            null,
            null,
            1,
        )
        db.remoteSmsJobDao().purgeContent("job-1", now + 1)
        val purged = db.remoteSmsJobDao().find("job-1")
        assertEquals("", purged?.message)
        assertTrue(purged?.contentPurged == true)
        assertEquals("SENT", purged?.status)
        assertEquals(1, db.remoteSmsJobDao().deleteFinishedBefore(now + 2))
        assertNull(db.remoteSmsJobDao().find("job-1"))
    }

    private fun segment(
        key: String,
        index: Int,
        status: String,
        code: Int,
        at: Long,
    ) = RemoteSmsSegmentEntity(
        segmentKey = key,
        jobId = "job-1",
        attemptId = "attempt-1",
        index = index,
        total = 3,
        status = status,
        callbackCode = code,
        updatedAt = at,
    )
}
