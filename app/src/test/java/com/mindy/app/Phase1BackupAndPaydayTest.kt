package com.mindy.app

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.backup.BackupCodec
import com.mindy.app.data.backup.BackupManager
import com.mindy.app.data.backup.BackupPayload
import com.mindy.app.data.backup.BackupResult
import com.mindy.app.data.backup.BackupSettings
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.prefs.SettingsRepository
import com.mindy.app.reminder.WorkPayReminder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

/** مرحلة الاستقرار: إعدادات النسخة القديمة، وتكرار الاستعادة، وجدولة تنبيه القبض. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class Phase1BackupAndPaydayTest {

    private lateinit var context: Context
    private lateinit var db: MindyDatabase
    private lateinit var manager: BackupManager
    private lateinit var settings: SettingsRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MindyDatabase::class.java)
            .allowMainThreadQueries().build()
        settings = SettingsRepository(context)
        manager = BackupManager(context, db, settings)
    }

    @After
    fun tearDown() { db.close() }

    private fun file(name: String, text: String): Uri {
        val f = File(context.cacheDir, name); f.writeText(text); return Uri.fromFile(f)
    }

    /** يبني ملفًا بصيغة 1.0.5 بالضبط: إعدادات بدون المفاتيح اللي اتضافت بعدها، وبصمة محسوبة من جديد. */
    private fun legacyShapedFile(): String {
        val json = BackupCodec.encode(
            BackupPayload(
                tasks = listOf(TaskEntity(id = 1, title = "مهمة قديمة")),
                settings = BackupSettings(userName = "مصطفى", themeStyle = "GLASS")
            ),
            "1.0.5", 1_700_000_000_000L
        )
        val root = JSONObject(json)
        val data = root.getJSONObject("data")
        val s = data.getJSONObject("settings")
        BackupCodec.LATER_SETTINGS_KEYS.forEach { s.remove(it) }
        data.put("settings", s)
        root.put("data", data)
        root.put("checksum", BackupCodec.sha256(data.toString()))
        return root.toString(2)
    }

    @Test
    fun legacyFileIsFlaggedAndCurrentValuesAreKept() = runBlocking {
        settings.setPaydayDay(25)
        settings.setBackgroundStyle("ART")

        val result = manager.readAndValidate(file("legacy-shaped.json", legacyShapedFile()))
        assertTrue("ملف بصيغة 1.0.5 لازم يُقبل", result is BackupResult.Success)
        val payload = (result as BackupResult.Success).payload
        assertEquals(
            "كل الإعدادات الناقصة لازم تتذكر للمستخدم",
            BackupCodec.LATER_SETTINGS_KEYS.toSet(), payload.missingSettings.toSet()
        )

        manager.restore(payload)
        assertEquals(1, db.taskDao().all().size)
        // الإعدادات اللي مش في الملف تفضل على حالها بدل ما ترجع للافتراضي
        val after = settings.settings.first()
        assertEquals(25, after.paydayDay)
        assertEquals("ART", after.backgroundStyle)
    }

    @Test
    fun newerFileCarriesThoseSettingsAndTheyAreRestored() = runBlocking {
        val payload = BackupPayload(
            settings = BackupSettings(
                paydayDay = 25, workDailyRate = 320.0, workAlertBefore = false,
                workAlertLeadMinutes = 45, language = "EN", backgroundStyle = "ART"
            )
        )
        val result = manager.readAndValidate(
            file("new.json", BackupCodec.encode(payload, "1.0.6", 1L))
        )
        assertTrue(result is BackupResult.Success)
        val decoded = (result as BackupResult.Success).payload
        assertTrue("ملف جديد مفيش فيه إعدادات ناقصة", decoded.missingSettings.isEmpty())

        manager.restore(decoded)
        val after = settings.settings.first()
        assertEquals(25, after.paydayDay)
        assertEquals(320.0, after.workDailyRate, 0.0001)
        assertEquals(false, after.workAlertBefore)
        assertEquals(45, after.workAlertLeadMinutes)
        assertEquals("EN", after.language)
        assertEquals("ART", after.backgroundStyle)
    }

    @Test
    fun restoreTwiceDoesNotDuplicateRecords() = runBlocking {
        val payload = BackupPayload(tasks = listOf(TaskEntity(id = 1, title = "مهمة")))
        val uri = file("twice.json", BackupCodec.encode(payload, "1.0.6", 1L))
        val decoded = (manager.readAndValidate(uri) as BackupResult.Success).payload
        manager.restore(decoded)
        manager.restore(decoded)
        assertEquals("الاستعادة المتكررة تصل لنفس الحالة بدون تكرار", 1, db.taskDao().all().size)
    }

    @Test
    fun paydayAlertAlwaysLandsInTheFuture() {
        val payday = LocalDate.of(2027, 1, 3)
        // قبل الـ٩ صباحًا يوم القبض: نفس اليوم
        assertEquals(payday, WorkPayReminder.nextAlertDay(LocalDateTime.of(2027, 1, 3, 8, 0), 3))
        // بعد الـ٩ صباحًا يوم القبض: الشهر الجاي بدل ما مفيش منبّه
        assertEquals(LocalDate.of(2027, 2, 3), WorkPayReminder.nextAlertDay(LocalDateTime.of(2027, 1, 3, 10, 0), 3))
        // يوم عادي: أقرب قبض
        assertEquals(payday, WorkPayReminder.nextAlertDay(LocalDateTime.of(2026, 12, 30, 12, 0), 3))
        // يوم قبض ٣١ في شهر أقصر: يُقصّ لآخر يوم
        assertEquals(LocalDate.of(2027, 2, 28), WorkPayReminder.nextAlertDay(LocalDateTime.of(2027, 1, 31, 12, 0), 31))
    }

    /**
     * فشل حقيقي بعد ما السجلات اتكتبت جوه معاملة Room، وقبل تطبيق الإعدادات.
     * الضمانة: السجلات مكتملة، الإعدادات لم تُطبَّق، والاستعادة قابلة للتكرار وتصلّح الحالة.
     */
    @Test
    fun failureAfterRecordsCommitIsRecoverable() = runBlocking {
        val payload = BackupPayload(
            tasks = listOf(TaskEntity(id = 1, title = "مهمة")),
            settings = BackupSettings(userName = "مصطفى", paydayDay = 25)
        )

        settings.setUserName("قبل الاستعادة")
        settings.setPaydayDay(3)

        val failed = manager.restore(payload) { throw IllegalStateException("فشل تخزين الإعدادات") }
        assertTrue("لازم يبلّغ إن السجلات اتكتبت والإعدادات لأ", failed is BackupManager.RestoreOutcome.RecordsOnly)
        assertEquals("السجلات اتكتبت في معاملة واحدة", 1, db.taskDao().all().size)
        assertEquals("الإعدادات ما اتطبقتش", "قبل الاستعادة", settings.settings.first().userName)

        val retried = manager.restore(payload)
        assertTrue("إعادة المحاولة تكمّل", retried is BackupManager.RestoreOutcome.Complete)
        assertEquals("مفيش تكرار للسجلات", 1, db.taskDao().all().size)
        assertEquals("مصطفى", settings.settings.first().userName)
        assertEquals(25, settings.settings.first().paydayDay)
    }
}
