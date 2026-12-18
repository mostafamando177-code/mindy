package com.mindy.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.backup.BackupCodec
import com.mindy.app.data.backup.BackupManager
import com.mindy.app.data.backup.BackupPayload
import com.mindy.app.data.backup.BackupResult
import com.mindy.app.data.db.ActivityLogEntity
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.prefs.SettingsRepository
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

/**
 * سجل النشاط جوه النسخة الاحتياطية (payload v3):
 * ملف جديد بيرجع السجل كامل، وملف قديم (v2، بدون مفتاح السجل) بيتقرا ويتستعاد عادي
 * بسجل فاضي بدل ما يفشل، والاستعادة بتبدّل السجل باللي في الملف.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ActivityLogBackupTest {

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

    private fun sampleLog() = listOf(
        ActivityLogEntity(at = 1_000L, action = "ADD", section = "tasks", summary = "مهمة"),
        ActivityLogEntity(at = 2_000L, action = "EDIT", section = "debts", summary = "دين"),
        ActivityLogEntity(at = 3_000L, action = "DELETE", section = "budgets", summary = "ميزانية")
    )

    /** ملف بصيغة الإصدار القديم: نفس البنية بدون مفتاح activityLog وببصمة محسوبة صح. */
    private fun legacyV2File(): String {
        val data = JSONObject()
        data.put("tasks", JSONArray().apply {
            put(JSONObject().apply {
                put("id", 1); put("title", "مهمة قديمة"); put("description", "")
                put("priority", 1); put("category", "عام"); put("isCompleted", false)
                put("createdAt", 500L); put("updatedAt", 500L)
            })
        })
        data.put("events", JSONArray())
        data.put("notes", JSONArray())
        data.put("transactions", JSONArray())
        data.put("debts", JSONArray())
        data.put("budgets", JSONArray())
        data.put("habits", JSONArray())
        data.put("habitLogs", JSONArray())
        data.put("settings", JSONObject())
        val root = JSONObject()
        root.put("format", BackupCodec.FORMAT)
        root.put("version", 2)
        root.put("appVersion", "1.0.6")
        root.put("createdAt", 9_000L)
        root.put("checksum", BackupCodec.sha256(data.toString()))
        root.put("data", data)
        return root.toString(2)
    }

    @Test
    fun newFileCarriesTheLogAndReadsItBack() {
        val json = BackupCodec.encode(
            BackupPayload(tasks = listOf(TaskEntity(id = 1, title = "مهمة")), activityLog = sampleLog()),
            "1.0.6",
            5_000L
        )
        assertEquals(3, JSONObject(json).getInt("version"))

        val decoded = BackupCodec.decode(json)
        assertTrue(decoded is BackupResult.Success)
        val payload = (decoded as BackupResult.Success).payload
        assertEquals(3, payload.activityLog.size)
        assertEquals(listOf("ADD", "EDIT", "DELETE"), payload.activityLog.map { it.action })
        assertEquals(listOf("tasks", "debts", "budgets"), payload.activityLog.map { it.section })
        assertEquals(listOf("مهمة", "دين", "ميزانية"), payload.activityLog.map { it.summary })
        assertEquals(3, payload.recordCount - 1)
    }

    @Test
    fun oldFileWithoutLogStillDecodes() {
        val decoded = BackupCodec.decode(legacyV2File())
        assertTrue(decoded is BackupResult.Success)
        val payload = (decoded as BackupResult.Success).payload
        assertEquals(1, payload.tasks.size)
        assertTrue(payload.activityLog.isEmpty())
    }

    @Test
    fun restoringNewFileReplacesTheLog() = runBlocking {
        db.activityLogDao().insert(
            ActivityLogEntity(at = 1L, action = "ADD", section = "notes", summary = "ملاحظة")
        )
        val payload = BackupPayload(activityLog = sampleLog())
        val outcome = manager.restore(payload) { }
        assertEquals(BackupManager.RestoreOutcome.Complete, outcome)

        val restored = db.activityLogDao().all()
        assertEquals(3, restored.size)
        assertTrue(restored.none { it.section == "notes" })
        assertEquals(3_000L, restored.first().at)
    }

    @Test
    fun restoringOldFileLeavesAnEmptyLogAndKeepsRecords() = runBlocking {
        db.activityLogDao().insert(
            ActivityLogEntity(at = 1L, action = "ADD", section = "notes", summary = "ملاحظة")
        )
        val decoded = BackupCodec.decode(legacyV2File()) as BackupResult.Success
        val outcome = manager.restore(decoded.payload) { }
        assertEquals(BackupManager.RestoreOutcome.Complete, outcome)
        assertEquals(1, db.taskDao().all().size)
        assertTrue(db.activityLogDao().all().isEmpty())
    }
}
