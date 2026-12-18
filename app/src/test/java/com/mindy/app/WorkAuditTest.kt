package com.mindy.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.db.WorkAuditEntity
import com.mindy.app.data.db.WorkAuditSchema
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.data.repo.WorkAuditRepository
import com.mindy.app.data.repo.WorkRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * سجل تدقيق الحضور: إضافة فقط. تعديل يوم أو حذفه بيسيب سطر التدقيق مكانه،
 * والسجل ما بيغيّرش أي رقم في الحضور أو السلف.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class WorkAuditTest {

    private lateinit var db: MindyDatabase
    private lateinit var work: WorkRepository
    private lateinit var audit: WorkAuditRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MindyDatabase::class.java).allowMainThreadQueries().build()
        work = WorkRepository(db.workDao(), db.workAdvanceDao())
        audit = WorkAuditRepository(db.workAuditDao())
    }

    @After
    fun tearDown() { db.close() }

    private suspend fun record(action: String, jobId: Long = 1L, epochDay: Long = 20_000L, before: String = "", after: String = "") =
        audit.record(
            WorkAuditEntity(
                jobId = jobId,
                epochDay = epochDay,
                action = action,
                beforeText = before,
                afterText = after
            )
        )

    @Test
    fun everyChangeLeavesItsOwnRowAndNothingIsRewritten() = runBlocking {
        record(WorkAuditSchema.ACTION_ATTENDANCE, after = "حضور 09:00–17:00 • أجر 300")
        record(WorkAuditSchema.ACTION_ATTENDANCE, before = "حضور 09:00–17:00 • أجر 300", after = "حضور 10:00–18:00 • أجر 300")
        record(WorkAuditSchema.ACTION_CLEAR, before = "حضور 10:00–18:00 • أجر 300")

        val rows = audit.all()
        assertEquals("كل تغيير سطر مستقل", 3, rows.size)
        assertEquals(WorkAuditSchema.ACTION_CLEAR, rows.first().action)
        assertTrue("السطر الأول لسه زي ما هو", rows.any { it.beforeText.isBlank() && it.afterText.contains("09:00") })
    }

    @Test
    fun deletingAWorkEntryKeepsItsAuditRows() = runBlocking {
        val id = work.save(WorkEntryEntity(epochDay = 20_000L, dayRate = 300.0, jobId = 1L))
        record(WorkAuditSchema.ACTION_ATTENDANCE, epochDay = 20_000L, after = "حضور • أجر 300")
        record(WorkAuditSchema.ACTION_CLEAR, epochDay = 20_000L, before = "حضور • أجر 300")

        work.delete(id)

        assertEquals("سجل الحضور اتشال", 0, db.workDao().all().size)
        assertEquals("سجل التدقيق فضل", 2, audit.all().size)
        assertEquals(2, audit.forDay(20_000L).size)
    }

    @Test
    fun auditRowsAreScopedPerJob() = runBlocking {
        record(WorkAuditSchema.ACTION_ATTENDANCE, jobId = 1L)
        record(WorkAuditSchema.ACTION_ATTENDANCE, jobId = 2L)
        record(WorkAuditSchema.ACTION_REST, jobId = 2L)

        assertEquals(1, audit.forJob(1L).size)
        assertEquals(2, audit.forJob(2L).size)
    }

    @Test
    fun recordingAuditNeverChangesWorkEntriesOrAdvances() = runBlocking {
        work.save(WorkEntryEntity(epochDay = 20_001L, dayRate = 250.0, jobId = 1L))
        val before = work.all().single()

        record(WorkAuditSchema.ACTION_ATTENDANCE, epochDay = 20_001L, after = "حضور")
        record(WorkAuditSchema.ACTION_ADVANCE_ADD, epochDay = 20_001L, after = "سلفة 100")

        val after = work.all().single()
        assertEquals(before.dayRate, after.dayRate, 0.0001)
        assertEquals(before.epochDay, after.epochDay)
        assertEquals("السلف ما اتلمستش", 0, work.allAdvances().size)
    }
}
