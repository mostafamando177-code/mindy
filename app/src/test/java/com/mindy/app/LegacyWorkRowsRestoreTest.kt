package com.mindy.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.backup.BackupCodec
import com.mindy.app.data.backup.BackupManager
import com.mindy.app.data.backup.BackupResult
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.db.Phase2Schema
import com.mindy.app.data.prefs.SettingsRepository
import com.mindy.app.util.WorkPay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * تشخيص «الحضور صفر بعد استرجاع نسخة 1.0.5»: هل الأيام موجودة ومربوطة بغير الوظيفة،
 * ولا اتشالت وقت الاستيراد؟
 *
 * ملف 1.0.5 بيكتب workEntries من غير عمود jobId (الوظائف ما كانتش موجودة)،
 * فالسطور بتوصل بمعرّف صفر، والاستعادة المفروض تردّها على الوظيفة الافتراضية.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class LegacyWorkRowsRestoreTest {

    private lateinit var context: Context
    private lateinit var db: MindyDatabase
    private lateinit var manager: BackupManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MindyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        manager = BackupManager(context, db, SettingsRepository(context))
    }

    @After
    fun tearDown() {
        db.close()
    }

    /** ملف بشكل 1.0.5 بالحرف: workEntries من غير jobId، وأيام حضور في الشهر الحالي. */
    private fun legacyFileWithWorkDays(days: List<Int>): String {
        val today = LocalDate.now()
        val data = JSONObject()
        data.put("tasks", JSONArray())
        data.put("events", JSONArray())
        data.put("notes", JSONArray())
        data.put("transactions", JSONArray())
        data.put("debts", JSONArray())
        data.put("budgets", JSONArray())
        data.put("habits", JSONArray())
        data.put("habitLogs", JSONArray())
        data.put("focusSessions", JSONArray())
        data.put("fileSources", JSONArray())
        data.put("fileEntries", JSONArray())
        data.put(
            "workEntries",
            JSONArray().apply {
                days.forEachIndexed { index, day ->
                    put(JSONObject().apply {
                        put("id", index + 1)
                        put("epochDay", today.withDayOfMonth(day).toEpochDay())
                        put("checkInMinute", 8 * 60)
                        put("checkOutMinute", 16 * 60)
                        put("dayRate", 200.0)
                        put("note", "")
                        put("createdAt", 1_000L)
                    })
                }
            }
        )
        data.put("workAdvances", JSONArray())
        data.put("settings", JSONObject().apply {
            put("workEnabled", true)
            put("workDays", "1,2,3,4,5,6,7")
            put("workStartMinute", 8 * 60)
            put("workEndMinute", 16 * 60)
            put("paydayDay", 3)
        })
        val root = JSONObject()
        root.put("format", BackupCodec.FORMAT)
        root.put("version", 2)
        root.put("appVersion", "1.0.5")
        root.put("createdAt", 5_000L)
        root.put("checksum", BackupCodec.sha256(data.toString()))
        root.put("data", data)
        return root.toString(2)
    }

    @Test
    fun legacyWorkDaysSurviveRestoreAndReachTheShownJob() = runBlocking {
        val today = LocalDate.now()
        val days = listOf(1, 2, 3, 4, 5).filter { it <= today.dayOfMonth }.ifEmpty { listOf(1) }
        val decoded = BackupCodec.decode(legacyFileWithWorkDays(days))
        assertTrue(decoded is BackupResult.Success)
        val payload = (decoded as BackupResult.Success).payload
        assertEquals("الأيام اتقرت من الملف", days.size, payload.workEntries.size)

        assertEquals(BackupManager.RestoreOutcome.Complete, manager.restore(payload) { })

        // ١) السطور موجودة، ومربوطة بوظيفة حقيقية مش صفر
        val entries = db.workDao().all()
        assertEquals("الأيام موجودة بعد الاستعادة", days.size, entries.size)
        assertTrue("مفيش سطر بمعرّف وظيفة صفر", entries.none { it.jobId == 0L })
        val defaultJob = db.jobDao().all().firstOrNull { it.name == Phase2Schema.DEFAULT_JOB_NAME }
            ?: db.jobDao().all().firstOrNull()
        assertTrue("فيه وظيفة افتراضية", defaultJob != null)
        assertEquals("كل الأيام على الوظيفة الافتراضية", entries.map { it.jobId }.toSet(), setOf(defaultJob!!.id))

        // ٢) نفس حساب الشاشة الرئيسية: الوظيفة المعروضة = أول وظيفة نشطة
        val shown = db.jobDao().all().firstOrNull { it.isActive } ?: db.jobDao().all().first()
        val jobEntries = entries.filter { it.jobId == shown.id }
        val settings = SettingsRepository(context).settings.first()
        val period = WorkPay.periodForPayday(today, settings.paydayDay)
        val inPeriod = jobEntries.filter { it.epochDay in period.atDay(1).toEpochDay()..period.atEndOfMonth().toEpochDay() }
        assertTrue("فيه أيام حضور داخل فترة المرتب", inPeriod.isNotEmpty())
        assertEquals("أيام الحضور في الفترة = اللي في الملف", days.size, WorkPay.daysIn(jobEntries, period))
        assertTrue("المرتب المتوقع أكبر من صفر", WorkPay.expectedFor(jobEntries, period) > 0.0)
    }

    /** لو الملف فيه أيام في شهر سابق، لازم تفضل موجودة (مش بتتشال) وتظهر في تقرير شهرها. */
    @Test
    fun daysFromAnotherMonthAreKeptNotDropped() = runBlocking {
        val today = LocalDate.now()
        val previousMonth = today.minusMonths(1)
        val data = JSONObject(legacyFileWithWorkDays(listOf(1)))
        val entries = data.getJSONObject("data").getJSONArray("workEntries")
        entries.put(JSONObject().apply {
            put("id", 99)
            put("epochDay", previousMonth.withDayOfMonth(10).toEpochDay())
            put("checkInMinute", 8 * 60)
            put("checkOutMinute", 16 * 60)
            put("dayRate", 150.0)
            put("note", "")
            put("createdAt", 1_000L)
        })
        data.getJSONObject("data").put("workEntries", entries)
        val root = JSONObject(legacyFileWithWorkDays(listOf(1)))
        root.put("data", data.getJSONObject("data"))
        root.put("checksum", BackupCodec.sha256(data.getJSONObject("data").toString()))

        val decoded = BackupCodec.decode(root.toString(2)) as BackupResult.Success
        assertEquals(BackupManager.RestoreOutcome.Complete, manager.restore(decoded.payload) { })

        val restored = db.workDao().all()
        assertEquals("السطرين موجودين", 2, restored.size)
        val shown = db.jobDao().all().firstOrNull { it.isActive } ?: db.jobDao().all().first()
        val jobEntries = restored.filter { it.jobId == shown.id }
        val previousPeriod = java.time.YearMonth.from(previousMonth)
        assertEquals("يوم الشهر اللي فات محفوظ ومحسوب في شهره", 1, WorkPay.daysIn(jobEntries, previousPeriod))
    }
}
