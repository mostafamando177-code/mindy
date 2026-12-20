package com.mindy.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.backup.BackupCodec
import com.mindy.app.data.backup.BackupManager
import com.mindy.app.data.backup.BackupResult
import com.mindy.app.data.db.ActivityLogEntity
import com.mindy.app.data.db.DebtEntity
import com.mindy.app.data.db.MindyDatabase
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
 * مسار «جنب القديمة»: ملف نسخة احتياطية من 1.0.5 (الجداول القديمة بس) بيتستعاد في 2.0،
 * والاختبار بيفصل بين حاجتين:
 *  - اللي موجود فعلًا في ملف 1.0.5 (مهام، مواعيد، ملاحظات، حركات، ديون، ميزانيات، عادات، تركيز، ملفات، شغل)
 *    لازم يرجع زي ما هو.
 *  - اللي مالوش مقابل في الملف القديم (وظائف، محافظ، أهداف ادخار، أهداف، سجل نشاط) ما بيترجعش من الملف،
 *    والاستعادة بتبدأ منه نضيف مع ضمان الوظيفة والمحفظة الافتراضيتين.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class LegacyRestoreSeparationTest {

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

    /** ملف بشكل 1.0.5: الجداول القديمة بس، ومفيش أي مفتاح من مفاتيح المرحلة ٢. */
    private fun legacyFile(): String {
        val data = JSONObject()
        data.put("tasks", JSONArray().apply {
            put(JSONObject().apply {
                put("id", 1); put("title", "مهمة من 1.0.5"); put("description", "قديمة")
                put("priority", 1); put("category", "عام"); put("isCompleted", false)
                put("createdAt", 100L); put("updatedAt", 100L)
            })
        })
        data.put("events", JSONArray().apply {
            put(JSONObject().apply {
                put("id", 1); put("title", "موعد قديم"); put("startAt", 5_000L); put("endAt", 6_000L)
                put("remindMinutes", 10); put("createdAt", 100L)
            })
        })
        data.put("notes", JSONArray().apply {
            put(JSONObject().apply { put("id", 1); put("title", "ملاحظة"); put("content", "محتوى"); put("createdAt", 100L); put("updatedAt", 100L) })
        })
        data.put("transactions", JSONArray().apply {
            put(JSONObject().apply { put("id", 1); put("type", "EXPENSE"); put("amount", 50.0); put("category", "طعام"); put("description", ""); put("date", 2_000L); put("createdAt", 100L) })
        })
        data.put("debts", JSONArray().apply {
            put(JSONObject().apply { put("id", 1); put("personName", "أحمد"); put("direction", "LENT"); put("amount", 300.0); put("paidAmount", 100.0); put("date", 3_000L); put("note", ""); put("isSettled", false); put("createdAt", 100L) })
        })
        data.put("budgets", JSONArray().apply {
            put(JSONObject().apply { put("id", 1); put("month", "2026-12"); put("category", "طعام"); put("amount", 500.0) })
        })
        data.put("habits", JSONArray().apply {
            put(JSONObject().apply { put("id", 1); put("name", "قراءة"); put("frequency", "DAILY"); put("targetPerWeek", 7) })
        })
        data.put("habitLogs", JSONArray().apply {
            put(JSONObject().apply { put("id", 1); put("habitId", 1); put("epochDay", 20_000L) })
        })
        data.put("focusSessions", JSONArray())
        data.put("fileSources", JSONArray())
        data.put("fileEntries", JSONArray())
        data.put("workEntries", JSONArray())
        data.put("workAdvances", JSONArray())
        data.put("settings", JSONObject())
        val root = JSONObject()
        root.put("format", BackupCodec.FORMAT)
        root.put("version", 1)
        root.put("appVersion", "1.0.5")
        root.put("createdAt", 7_000L)
        root.put("checksum", BackupCodec.sha256(data.toString()))
        root.put("data", data)
        return root.toString(2)
    }

    @Test
    fun oldFileRestoresOldTablesAndLeavesTheNewOnesEmpty() = runBlocking {
        // حالة موجودة على الجهاز الجديد قبل الاستعادة: سجل نشاط ووظيفة ومحفظة وهدف ادخار
        db.activityLogDao().insert(
            ActivityLogEntity(at = 1L, action = "ADD", section = "tasks", summary = "مهمة")
        )
        db.jobDao().insert(com.mindy.app.data.db.JobEntity(name = "وظيفة موجودة", usesDefaultName = false))
        db.walletDao().insert(com.mindy.app.data.db.WalletEntity(name = "محفظة موجودة", isDefault = true, usesDefaultName = false))
        db.savingsGoalDao().insert(
            com.mindy.app.data.db.SavingsGoalEntity(name = "هدف موجود", targetAmount = 1000.0, savedAmount = 100.0)
        )

        val decoded = BackupCodec.decode(legacyFile())
        assertTrue("ملف 1.0.5 بيتقرا", decoded is BackupResult.Success)
        val payload = (decoded as BackupResult.Success).payload
        assertTrue("ملف قديم مفيش فيه سجل نشاط", payload.activityLog.isEmpty())
        assertTrue("ملف قديم مفيش فيه جداول المرحلة ٢", !payload.hasPhaseTwoTables)

        assertEquals(BackupManager.RestoreOutcome.Complete, manager.restore(payload) { })

        // ١) اللي كان في الملف: رجع بالظبط
        assertEquals(listOf("مهمة من 1.0.5"), db.taskDao().all().map { it.title })
        assertEquals(listOf("موعد قديم"), db.eventDao().all().map { it.title })
        assertEquals(listOf("ملاحظة"), db.noteDao().all().map { it.title })
        assertEquals(1, db.transactionDao().all().size)
        val debt = db.debtDao().all().single()
        assertEquals(300.0, debt.amount, 0.0001)
        assertEquals(100.0, debt.paidAmount, 0.0001)
        assertEquals(1, db.budgetDao().all().size)
        assertEquals(1, db.habitDao().all().size)
        assertEquals(1, db.habitLogDao().all().size)

        // ٢) اللي مالوش مقابل في الملف: مابقاش فيه بيانات قديمة من الجهاز، والضمانات شغالة
        assertTrue("سجل النشاط مافيهوش سطور من قبل الاستعادة", db.activityLogDao().all().isEmpty())
        // الملف القديم مالوش بيانات شغل، فمفيش وظيفة وهمية بتتزرع (سلوك vc5 المشحون).
        assertEquals("مفيش وظيفة وهمية من غير بيانات شغل", 0, db.jobDao().count())
        assertEquals("محفظة واحدة افتراضية بس", 1, db.walletDao().count())
        assertTrue("الوظيفة القديمة اللي كانت على الجهاز مش موجودة", db.jobDao().all().none { it.name == "وظيفة موجودة" })
        assertTrue("هدف الادخار القديم مش موجود", db.savingsGoalDao().all().isEmpty())
        assertTrue("مفيش ديون مدفوعة مسجلة من غير الملف", db.debtPaymentDao().all().isEmpty())
    }

    /** الحركة القديمة اللي بلا محفظة بتتنسب للمحفظة الافتراضية، ومفيش سطر بمعرّف صفر. */
    @Test
    fun oldTransactionsWithoutWalletLandOnTheDefaultWallet() = runBlocking {
        val decoded = BackupCodec.decode(legacyFile()) as BackupResult.Success
        assertEquals(BackupManager.RestoreOutcome.Complete, manager.restore(decoded.payload) { })

        val wallet = db.walletDao().defaultWallet() ?: db.walletDao().all().first()
        val transaction = db.transactionDao().all().single()
        assertEquals("الحركة اتنسبت للمحفظة الافتراضية", wallet.id, transaction.walletId)
        assertTrue("مفيش حركة على محفظة صفر", transaction.walletId != 0L)
    }

    /** ملف 1.0.5 فيه دين مسدد بالكامل بيتستعاد عادي، والحالة بتتحفظ. */
    @Test
    fun settledDebtFromAnOldFileKeepsItsState() = runBlocking {
        val data = JSONObject(legacyFile()).getJSONObject("data")
        data.put("debts", JSONArray().apply {
            put(JSONObject().apply {
                put("id", 1); put("personName", "سارة"); put("direction", "BORROWED")
                put("amount", 200.0); put("paidAmount", 200.0); put("date", 3_000L)
                put("note", ""); put("isSettled", true); put("createdAt", 100L)
            })
        })
        val root = JSONObject(legacyFile())
        root.put("checksum", BackupCodec.sha256(data.toString()))
        root.put("data", data)

        val decoded = BackupCodec.decode(root.toString(2)) as BackupResult.Success
        assertEquals(BackupManager.RestoreOutcome.Complete, manager.restore(decoded.payload) { })
        val debt: DebtEntity = db.debtDao().all().single()
        assertTrue("الدين المسدد فضل مسدد", debt.isSettled)
        assertEquals(0.0, (debt.amount - debt.paidAmount), 0.0001)
    }
}
