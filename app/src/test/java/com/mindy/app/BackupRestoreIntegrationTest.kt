package com.mindy.app

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.backup.BackupCodec
import com.mindy.app.data.backup.BackupManager
import com.mindy.app.data.backup.BackupPayload
import com.mindy.app.data.backup.BackupResult
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.db.NoteEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.db.TransactionEntity
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * اختبار تكامل حقيقي لقاعدة بيانات Room مع مسار النسخ الاحتياطي والاستعادة.
 * يتحقق من أن فشل التحقق لا يمس البيانات الحالية إطلاقًا.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class BackupRestoreIntegrationTest {

    private lateinit var context: Context
    private lateinit var db: MindyDatabase
    private lateinit var manager: BackupManager
    private lateinit var settingsRepository: com.mindy.app.data.prefs.SettingsRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MindyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        settingsRepository = com.mindy.app.data.prefs.SettingsRepository(context)
        manager = BackupManager(context, db, settingsRepository)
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

    @Test
    fun invalidChecksumLeavesExistingDataUntouched() = runBlocking {
        db.taskDao().insert(TaskEntity(title = "مهمة أصلية"))
        db.noteDao().insert(NoteEntity(title = "ملاحظة أصلية", content = "محتوى"))

        val validJson = BackupCodec.encode(
            BackupPayload(tasks = listOf(TaskEntity(id = 9, title = "مهمة جديدة"))),
            "1.0.0",
            System.currentTimeMillis()
        )
        val tampered = validJson.replace("مهمة جديدة", "مهمة معدلة")
        val uri = writeTempFile("tampered.json", tampered)

        val result = manager.readAndValidate(uri)
        assertTrue("يجب رفض الملف المعدل", result is BackupResult.Failure)

        // البيانات الأصلية كما هي
        assertEquals(1, db.taskDao().all().size)
        assertEquals("مهمة أصلية", db.taskDao().all()[0].title)
        assertEquals(1, db.noteDao().all().size)
    }

    @Test
    fun structurallyInvalidBackupIsRejectedBeforeRestore() = runBlocking {
        db.taskDao().insert(TaskEntity(title = "مهمة أصلية"))

        // نسخة صالحة بصمتها، لكن بياناتها غير منطقية (مهمة بلا عنوان)
        val json = BackupCodec.encode(
            BackupPayload(tasks = listOf(TaskEntity(id = 5, title = "   "))),
            "1.0.0",
            1L
        )
        val uri = writeTempFile("broken.json", json)
        val result = manager.readAndValidate(uri)

        assertTrue("يجب رفض النسخة غير الصالحة", result is BackupResult.Failure)
        assertEquals(1, db.taskDao().all().size)
    }

    @Test
    fun validBackupReplacesDataCompletely() = runBlocking {
        db.taskDao().insert(TaskEntity(title = "قديمة"))
        db.transactionDao().insert(
            TransactionEntity(type = "EXPENSE", amount = 10.0, category = "طعام", date = 1L)
        )

        val payload = BackupPayload(
            tasks = listOf(TaskEntity(id = 3, title = "مستعادة ١"), TaskEntity(id = 4, title = "مستعادة ٢")),
            transactions = listOf(
                TransactionEntity(id = 7, type = "INCOME", amount = 500.0, category = "راتب", date = 2L)
            )
        )
        val uri = writeTempFile("valid.json", BackupCodec.encode(payload, "1.0.0", 99L))
        val result = manager.readAndValidate(uri)
        assertTrue(result is BackupResult.Success)

        manager.restore((result as BackupResult.Success).payload)

        val tasks = db.taskDao().all()
        assertEquals(2, tasks.size)
        assertTrue(tasks.none { it.title == "قديمة" })
        val transactions = db.transactionDao().all()
        assertEquals(1, transactions.size)
        assertEquals("INCOME", transactions[0].type)
    }

    @Test
    fun exportProducesReadableFileWithAllEntities() = runBlocking {
        db.taskDao().insert(TaskEntity(title = "مهمة"))
        db.noteDao().insert(NoteEntity(title = "ملاحظة", content = "نص"))

        val target = File(context.cacheDir, "export.json")
        manager.exportTo(Uri.fromFile(target))

        assertTrue(target.exists())
        val text = target.readText()
        assertTrue(text.contains(BackupCodec.FORMAT))
        assertTrue(text.contains("\"checksum\""))

        val decoded = BackupCodec.decode(text)
        assertTrue(decoded is BackupResult.Success)
        assertEquals(1, (decoded as BackupResult.Success).payload.tasks.size)
        assertEquals(1, decoded.payload.notes.size)
    }

    /** الاسترجاع بيمسح صورة الثيم القديمة ويرجّع الخلفية للأصل، من غير ما يسيب USER معلّق. */
    @Test
    fun restoreClearsTheThemeImageAndItsFiles() = runBlocking {
        val themeDir = java.io.File(context.filesDir, "theme").apply { mkdirs() }
        val stale = java.io.File(themeDir, "background_old.img").apply { writeText("x") }
        settingsRepository.setBackgroundImagePath(stale.absolutePath)
        settingsRepository.setBackgroundStyle("USER")
        assertTrue("قبل الاسترجاع: ملف موجود", stale.exists())

        val uri = writeTempFile("theme-restore.json", BackupCodec.encode(BackupPayload(), "1.0.0", 5L))
        val result = manager.readAndValidate(uri)
        assertTrue(result is BackupResult.Success)
        manager.restore((result as BackupResult.Success).payload)

        val after = settingsRepository.settings.first()
        assertNotEquals("مفيش USER معلّق بعد الاسترجاع", "USER", after.backgroundStyle)
        assertEquals("المسار اتصفّر", "", after.backgroundImagePath)
        assertTrue("ملفات الصورة القديمة اتمسحت", themeDir.listFiles().isNullOrEmpty())
    }
}
