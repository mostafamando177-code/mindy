package com.mindy.app

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.db.JobEntity
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.data.repo.WorkRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * الحضور بعد تعدد الوظائف: يوم واحد لكل وظيفة، مش يوم واحد للكل.
 * الفهرس القديم كان فريد على اليوم فقط، فكان بيمنع وظيفتين في نفس اليوم،
 * ولذلك الترحيل ٥ → ٦ بيستبدله بفهرس فريد على (اليوم + الوظيفة).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class WorkMultiJobTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private lateinit var dbFile: File
    private var db: MindyDatabase? = null

    @Before
    fun setUp() {
        dbFile = context.getDatabasePath("mindy-multijob.db").apply { parentFile?.mkdirs() }
        if (dbFile.exists()) dbFile.delete()
    }

    @After
    fun tearDown() {
        db?.close()
        if (dbFile.exists()) dbFile.delete()
    }

    private fun open(): MindyDatabase =
        Room.databaseBuilder(context, MindyDatabase::class.java, dbFile.absolutePath)
            .addMigrations(*MindyDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
            .also { db = it; it.openHelper.writableDatabase }

    private fun indices(target: MindyDatabase): List<Pair<String, Boolean>> {
        val out = mutableListOf<Pair<String, Boolean>>()
        target.openHelper.readableDatabase.query("PRAGMA index_list(`work_entries`)").use { c ->
            val name = c.getColumnIndex("name")
            val unique = c.getColumnIndex("unique")
            while (c.moveToNext()) out.add(c.getString(name) to (c.getInt(unique) == 1))
        }
        return out
    }

    @Test
    fun roomUsesAUniqueIndexPerDayAndJobInsteadOfPerDay() = runBlocking {
        val opened = open()
        val list = indices(opened)
        assertTrue(
            "لازم يبقى فيه فهرس فريد على اليوم والوظيفة معًا: $list",
            list.any { it.first == "index_work_entries_epochDay_jobId" && it.second }
        )
        assertTrue(
            "الفهرس الفريد القديم على اليوم لوحده لازم يختفي: $list",
            list.none { it.first == "index_work_entries_epochDay" }
        )
    }

    @Test
    fun twoJobsCanBothRecordTheSameDayAndEachKeepsOneRowPerDay() = runBlocking {
        val opened = open()
        val repo = WorkRepository(opened.workDao(), opened.workAdvanceDao())
        val school = opened.jobDao().insert(JobEntity(name = "المدرسة", dailyRate = 300.0))
        val shop = opened.jobDao().insert(JobEntity(name = "المحل", dailyRate = 150.0))
        val day = 20_000L

        repo.save(WorkEntryEntity(epochDay = day, checkInMinute = 540, checkOutMinute = 1020, dayRate = 300.0, jobId = school))
        repo.save(WorkEntryEntity(epochDay = day, checkInMinute = 1200, checkOutMinute = 1500, dayRate = 150.0, jobId = shop))

        val rows = opened.workDao().all().filter { it.epochDay == day }
        assertEquals("الوظيفتين ليهم سجلين في نفس اليوم", 2, rows.size)
        assertEquals(setOf(school, shop), rows.map { it.jobId }.toSet())
        assertEquals(300.0, rows.first { it.jobId == school }.dayRate, 0.0001)
        assertEquals(150.0, rows.first { it.jobId == shop }.dayRate, 0.0001)

        // تسجيل تاني لنفس اليوم في نفس الوظيفة يحدّث الصف الموجود
        repo.save(WorkEntryEntity(epochDay = day, checkInMinute = 600, checkOutMinute = 1080, dayRate = 320.0, jobId = school))
        val after = opened.workDao().all().filter { it.epochDay == day }
        assertEquals("مفيش تكرار داخل نفس الوظيفة", 2, after.size)
        assertEquals(320.0, after.first { it.jobId == school }.dayRate, 0.0001)
        assertEquals(600, after.first { it.jobId == school }.checkInMinute)

        assertEquals(school, opened.workDao().byDayForJob(school, day)!!.jobId)
        assertEquals(shop, opened.workDao().byDayForJob(shop, day)!!.jobId)
    }

    @Test
    fun legacyCallersWithoutAJobStillGetOneRowOnTheActiveJob() = runBlocking {
        val opened = open()
        val repo = WorkRepository(opened.workDao(), opened.workAdvanceDao())
        val job = opened.jobDao().insert(JobEntity(name = "وظيفتي", dailyRate = 300.0))
        val day = 20_100L

        // نفس الاستدعاء القديم بالحرف: بلا معرّف وظيفة
        repo.save(WorkEntryEntity(epochDay = day, checkInMinute = 540, checkOutMinute = 1020, dayRate = 300.0))
        repo.save(WorkEntryEntity(epochDay = day, checkInMinute = 600, checkOutMinute = 1080, dayRate = 310.0))

        val rows = opened.workDao().all().filter { it.epochDay == day }
        assertEquals("سجل واحد زي الأول", 1, rows.size)
        assertEquals("اتسجل على الوظيفة النشطة", job, rows.single().jobId)
        assertEquals(310.0, rows.single().dayRate, 0.0001)

        // البحث القديم بيشوف سجل الوظيفة النشطة
        assertEquals(600, repo.byDay(day)!!.checkInMinute)
        assertNull(repo.byDay(day - 1))
    }

    @Test
    fun migratedRowsKeepTheirJobAndTheirOldIndexIsGone() = runBlocking {
        // قاعدة إصدار ٤ حقيقية من المخطط المصدَّر: فهرس فريد على اليوم، ومفيش جدول وظائف
        val schema = javaClass.classLoader!!
            .getResourceAsStream("com.mindy.app.data.db.MindyDatabase/4.json")
            ?.bufferedReader()?.readText()
            ?: error("4.json مش موجود على مسار الاختبارات")
        val database = org.json.JSONObject(schema).getJSONObject("database")
        val sqlite = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            val entities = database.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                sqlite.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = entity.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) {
                    sqlite.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
                }
            }
            database.optJSONArray("setupQueries")?.let { setup ->
                for (i in 0 until setup.length()) sqlite.execSQL(setup.getString(i))
            }
            sqlite.execSQL("INSERT INTO `work_entries` (`epochDay`,`checkInMinute`,`checkOutMinute`,`dayRate`,`note`,`createdAt`,`isRest`,`isAbsent`) VALUES (20000,540,1020,300.0,'',1,0,0)")
            sqlite.execSQL("INSERT INTO `work_entries` (`epochDay`,`checkInMinute`,`checkOutMinute`,`dayRate`,`note`,`createdAt`,`isRest`,`isAbsent`) VALUES (20001,540,1020,320.0,'',2,0,0)")
            sqlite.version = 4
        } finally {
            sqlite.close()
        }

        val opened = open()
        val rows = opened.workDao().all()
        assertEquals("السجلين القديمين فضلوا", 2, rows.size)
        assertTrue("كلهم على الوظيفة الافتراضية", rows.all { it.jobId == 1L })
        assertEquals(300.0, rows.first { it.epochDay == 20_000L }.dayRate, 0.0001)
        assertEquals(320.0, rows.first { it.epochDay == 20_001L }.dayRate, 0.0001)
        assertTrue(
            "الفهرس القديم اتشال والجديد موجود: " + indices(opened),
            indices(opened).none { it.first == "index_work_entries_epochDay" } &&
                indices(opened).any { it.first == "index_work_entries_epochDay_jobId" && it.second }
        )

        // وبعد الترقية: وظيفة تانية تقدر تسجل نفس اليوم
        val second = opened.jobDao().insert(JobEntity(name = "المحل", dailyRate = 150.0))
        val repo = WorkRepository(opened.workDao(), opened.workAdvanceDao())
        repo.save(WorkEntryEntity(epochDay = 20_000L, dayRate = 150.0, jobId = second))
        assertEquals(3, opened.workDao().all().size)
        assertEquals(second, opened.workDao().byDayForJob(second, 20_000L)!!.jobId)
        assertEquals(1L, opened.workDao().byDayForJob(1L, 20_000L)!!.jobId)
    }
}
