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
import com.mindy.app.data.db.HabitEntity
import com.mindy.app.data.db.HabitLogEntity
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.db.NoteEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.db.WorkAdvanceEntity
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.data.prefs.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * نسخة احتياطية كُتبت في 1.0.5 تُستعاد في البناء الجديد.
 *
 * صيغة الملف JSON عادي: لا تشفير، ولا مفتاح، ولا توقيع، ولا أي ارتباط بهوية التثبيت.
 * بصمة التحقق SHA-256 لمحتوى البيانات فقط. لذلك تغيير مفتاح التوقيع لا يمنع الاستعادة.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class LegacyBackupCrossVersionTest {

    private lateinit var context: Context
    private lateinit var db: MindyDatabase
    private lateinit var manager: BackupManager
    private lateinit var settings: SettingsRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MindyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        settings = SettingsRepository(context)
        manager = BackupManager(context, db, settings)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun writeTempFile(name: String, content: String): Uri {
        val file = File(context.cacheDir, name)
        file.writeText(content)
        return Uri.fromFile(file)
    }

    /** حمولة تغطي كل الجداول اللي 1.0.5 كان يصدّرها. */
    private fun fullPayload() = BackupPayload(
        tasks = listOf(TaskEntity(id = 1, title = "مهمة قديمة", priority = 2, category = "دراسة")),
        notes = listOf(NoteEntity(id = 1, title = "ملاحظة", content = "محتوى محفوظ", isPinned = true)),
        transactions = listOf(
            TransactionEntity(id = 1, type = "EXPENSE", amount = 123.45, category = "طعام", date = 1_700_000_000_000L)
        ),
        habits = listOf(HabitEntity(id = 1, name = "قراءة ٢٠ صفحة")),
        habitLogs = listOf(HabitLogEntity(id = 1, habitId = 1, epochDay = 20_000L)),
        workEntries = listOf(
            WorkEntryEntity(epochDay = 20_000L, checkInMinute = 9 * 60, checkOutMinute = 17 * 60, dayRate = 300.0)
        ),
        workAdvances = listOf(WorkAdvanceEntity(epochDay = 19_990L, amount = 250.0, note = "سلفة")),
        settings = BackupSettings(
            userName = "مصطفى الشامي",
            currency = "ج.م",
            themeStyle = "GLASS",
            accentHex = "#5D9CE8",
            workEnabled = true,
            workDays = "7,1,2,3,4",
            workStartMinute = 9 * 60,
            workEndMinute = 17 * 60
        )
    )

    @Test
    fun backupWrittenBy105RestoresEveryExportedTable() = runBlocking {
        val json = BackupCodec.encode(fullPayload(), "1.0.5", 1_700_000_000_000L)
        assertTrue("الصيغة نصية JSON بدون تشفير", json.contains("\"format\": \"MINDY_BACKUP\""))
        assertTrue("لا يوجد أي مفتاح أو توقيع داخل الملف", !json.contains("keystore") && !json.contains("signature"))

        val result = manager.readAndValidate(writeTempFile("legacy-105.json", json))
        assertTrue("ملف 1.0.5 يجب أن يُقبل", result is BackupResult.Success)
        manager.restore((result as BackupResult.Success).payload)

        assertEquals(1, db.taskDao().all().size)
        assertEquals("مهمة قديمة", db.taskDao().all().first().title)
        assertEquals(1, db.noteDao().all().size)
        assertEquals(1, db.transactionDao().all().size)
        assertEquals(123.45, db.transactionDao().all().first().amount, 0.0001)
        assertEquals(1, db.habitDao().all().size)
        assertEquals(1, db.habitLogDao().all().size)
        assertEquals(1L, db.habitLogDao().all().first().habitId)
        assertEquals(1, db.workDao().all().size)
        assertEquals(300.0, db.workDao().all().first().dayRate, 0.0001)
        assertEquals(1, db.workAdvanceDao().all().size)

        val restoredSettings = settings.settings.first()
        assertEquals("مصطفى الشامي", restoredSettings.userName)
        assertEquals("ج.م", restoredSettings.currency)
        assertEquals("GLASS", restoredSettings.themeStyle)
        assertEquals("#5D9CE8", restoredSettings.accentHex)
        assertEquals(true, restoredSettings.workEnabled)
        assertEquals(9 * 60, restoredSettings.workStartMinute)
    }

    @Test
    fun appVersionLabelIsNotAGate() = runBlocking {
        listOf("1.0.0", "1.0.5", "2.0.0").forEach { label ->
            val json = BackupCodec.encode(fullPayload(), label, 1L)
            val result = manager.readAndValidate(writeTempFile("v-$label.json", json))
            assertTrue("appVersion=$label يجب أن يُقبل", result is BackupResult.Success)
        }
    }

    @Test
    fun newerFileFormatIsRejected() = runBlocking {
        val json = BackupCodec.encode(fullPayload(), "1.0.5", 1L)
            .replace("\"version\": ${BackupCodec.VERSION}", "\"version\": 99")
        val result = manager.readAndValidate(writeTempFile("future.json", json))
        assertTrue("صيغة أحدث من التطبيق يجب أن تُرفض بأمان", result is BackupResult.Failure)
    }
}
