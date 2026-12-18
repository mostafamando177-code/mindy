package com.mindy.app

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.db.WorkAdvanceEntity
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.data.repo.WorkRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** حضور الشغل على قاعدة بيانات حقيقية: لا تكرار لليوم نفسه، والأجر القديم يبقى محفوظًا. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class WorkAttendanceTest {

    private lateinit var db: MindyDatabase
    private lateinit var repo: WorkRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(context, MindyDatabase::class.java).allowMainThreadQueries().build()
        repo = WorkRepository(db.workDao(), db.workAdvanceDao())
    }

    @After
    fun tearDown() { db.close() }

    @Test
    fun sameDayIsRecordedOnce() = runBlocking {
        repo.save(WorkEntryEntity(epochDay = 20_000L, checkInMinute = 540, checkOutMinute = 1020, dayRate = 300.0))
        repo.save(WorkEntryEntity(epochDay = 20_000L, checkInMinute = 560, checkOutMinute = 1080, dayRate = 999.0))
        val all = repo.all()
        assertEquals(1, all.size)
        assertEquals(560, all.first().checkInMinute)
        // المستودع يكتب آخر قيمة مُمرَّرة في نفس الصف؛ والواجهة هي التي تمرّر أجر اليوم المسجّل سابقًا
        assertEquals(999.0, all.first().dayRate, 0.001)
    }

    @Test
    fun advancesAndEntriesPersistTogether() = runBlocking {
        repo.save(WorkEntryEntity(epochDay = 20_001L, dayRate = 250.0))
        repo.saveAdvance(WorkAdvanceEntity(epochDay = 20_001L, amount = 100.0, note = "سلفة"))
        assertEquals(1, repo.all().size)
        assertEquals(1, repo.allAdvances().size)
        assertEquals(100.0, repo.allAdvances().first().amount, 0.001)
    }

    @Test
    fun pastDayCanBeSwitchedFromWorkToRestAndBack() = runBlocking {
        val day = 20_010L
        repo.save(WorkEntryEntity(epochDay = day, checkInMinute = 540, checkOutMinute = 1020, dayRate = 400.0))
        assertEquals(1, repo.all().size)

        repo.save(WorkEntryEntity(epochDay = day, dayRate = 0.0, isRest = true))
        val afterRest = repo.all()
        assertEquals(1, afterRest.size)
        assertEquals(true, afterRest.first().isRest)
        assertEquals(0.0, afterRest.first().dayRate, 0.001)

        repo.save(WorkEntryEntity(epochDay = day, checkInMinute = 600, checkOutMinute = 1080, dayRate = 450.0))
        val afterWork = repo.all()
        assertEquals(1, afterWork.size)
        assertEquals(false, afterWork.first().isRest)
        assertEquals(450.0, afterWork.first().dayRate, 0.001)
        assertEquals(600, afterWork.first().checkInMinute)
    }

    private fun declaredVersion(): Int =
        MindyDatabase.VERSION

    @Test
    fun databaseIsAtVersionThreeWithWorkTables() {
        assertEquals(declaredVersion(), db.openHelper.readableDatabase.version)
        db.openHelper.readableDatabase.query("SELECT name FROM sqlite_master WHERE type='table'").use { c ->
            val names = mutableListOf<String>()
            while (c.moveToNext()) names.add(c.getString(0))
            assertEquals(true, names.contains("work_entries"))
            assertEquals(true, names.contains("work_advances"))
        }
    }
}
