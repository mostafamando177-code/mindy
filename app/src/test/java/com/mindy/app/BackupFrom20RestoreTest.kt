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
import com.mindy.app.data.db.DebtEntity
import com.mindy.app.data.db.EventEntity
import com.mindy.app.data.db.GoalEntity
import com.mindy.app.data.db.HabitEntity
import com.mindy.app.data.db.HabitLogEntity
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.db.NoteEntity
import com.mindy.app.data.db.ProjectEntity
import com.mindy.app.data.db.SavingsGoalEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.db.WalletEntity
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
 * ملف نسخة احتياطية طالع من MINDY 2.0 يترجع في 3.0.
 *
 * الملف بيتكتب بنفس codec النسختين (صيغة MINDY_BACKUP إصدار 3)، وبعدين بتتشال منه
 * المفاتيح اللي اتضافت في 3.0 بس — بالظبط زي ما 2.0 كان بيكتبه. الاختبار بيتأكد إن
 * كل صف رجع في مكانه وإن الإعدادات القديمة اتحفظت.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class BackupFrom20RestoreTest {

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

    private fun payload20() = BackupPayload(
        tasks = listOf(TaskEntity(id = 1, title = "مهمة من 2.0", priority = 2, category = "شغل")),
        events = listOf(EventEntity(id = 1, title = "موعد 2.0", startAt = 1_700_000_000_000L, endAt = 1_700_000_600_000L)),
        notes = listOf(NoteEntity(id = 1, title = "ملاحظة 2.0", content = "محتوى محفوظ", isPinned = true)),
        transactions = listOf(
            TransactionEntity(id = 1, type = "EXPENSE", amount = 123.45, category = "طعام", date = 1_700_000_000_000L, walletId = 1)
        ),
        habits = listOf(HabitEntity(id = 1, name = "قراءة")),
        habitLogs = listOf(HabitLogEntity(id = 1, habitId = 1, epochDay = 20_000L)),
        workEntries = listOf(WorkEntryEntity(epochDay = 20_000L, dayRate = 300.0)),
        goals = listOf(GoalEntity(id = 1, title = "هدف 2.0", period = "MONTHLY", metric = "MANUAL", target = 10)),
        wallets = listOf(WalletEntity(id = 1, name = "نقدية", isDefault = true)),
        debts = listOf(DebtEntity(id = 1, personName = "محمد", direction = "LENT", amount = 500.0, date = 1_700_000_000_000L)),
        savingsGoals = listOf(SavingsGoalEntity(id = 1, name = "ادخار 2.0", targetAmount = 5000.0)),
        projects = listOf(ProjectEntity(id = 1, name = "مشروع 2.0")),
        settings = BackupSettings(userName = "مستخدم 2.0", currency = "ج.م", themeStyle = "GLASS")
    )

    /** يحوّل ملف 3.0 لملف بالشكل اللي 2.0 كان بيكتبه: نفس المحتوى بدون المفاتيح الجديدة. */
    private fun asVersion20File(json: String): String {
        val root = org.json.JSONObject(json)
        val data = root.optJSONObject("data") ?: root
        data.remove("notifications")
        data.optJSONObject("settings")?.let { settingsObject ->
            settingsObject.remove("dashboardLayout")
            settingsObject.remove("radarConfig")
        }
        // بصمة التحقق بتتحسب على البيانات زي ما 2.0 كان بيعمل بالظبط.
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(data.toString().toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        root.put("checksum", digest)
        return root.toString()
    }

    @Test
    fun backupFrom20RestoresEveryTableIn30() = runBlocking {
        val json30 = BackupCodec.encode(payload20(), "2.0", 1_700_000_000_000L)
        val json20 = asVersion20File(json30)
        assertTrue("ملف 2.0 ما لازمش يحتوي مفاتيح 3.0", !json20.contains("\"dashboardLayout\":"))
        assertTrue("ملف 2.0 ما لازمش يحتوي إشعارات", !json20.contains("\"notifications\":"))

        val file = File(context.cacheDir, "mindy-2.0-backup.json").apply { writeText(json20) }
        val result = manager.readAndValidate(Uri.fromFile(file))
        assertTrue("ملف 2.0 لازم يتقبل: " + (result as? BackupResult.Failure)?.reason, result is BackupResult.Success)

        manager.restore((result as BackupResult.Success).payload)

        assertEquals(1, db.taskDao().all().size)
        assertEquals("مهمة من 2.0", db.taskDao().all().first().title)
        assertEquals(1, db.eventDao().all().size)
        assertEquals(1, db.noteDao().all().size)
        assertEquals(1, db.transactionDao().all().size)
        assertEquals(123.45, db.transactionDao().all().first().amount, 0.0001)
        assertEquals(1, db.habitDao().all().size)
        assertEquals(1, db.habitLogDao().all().size)
        assertEquals(1, db.workDao().all().size)
        assertEquals(1, db.goalDao().all().size)
        assertEquals("هدف 2.0", db.goalDao().all().first().title)
        assertEquals(1, db.walletDao().all().size)
        assertEquals(1, db.debtDao().all().size)
        assertEquals(1, db.savingsGoalDao().all().size)
        assertEquals(1, db.projectDao().all().size)

        val restored = settings.settings.first()
        assertEquals("مستخدم 2.0", restored.userName)
        assertEquals("GLASS", restored.themeStyle)
    }
}
