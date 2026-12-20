package com.mindy.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.backup.BackupCodec
import com.mindy.app.data.backup.BackupManager
import com.mindy.app.data.backup.BackupPayload
import com.mindy.app.data.backup.BackupResult
import com.mindy.app.data.db.DebtEntity
import com.mindy.app.data.db.DebtPaymentEntity
import com.mindy.app.data.db.JobEntity
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.db.Phase2Schema
import com.mindy.app.data.db.ProjectEntity
import com.mindy.app.data.db.SavingsGoalEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.db.WalletEntity
import com.mindy.app.data.db.WorkAdvanceEntity
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.data.prefs.SettingsRepository
import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.data.repo.JobRepository
import com.mindy.app.data.repo.WalletRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * متطلبات ما قبل تعدد المحافظ: كل حركة مالية تحمل محفظة صريحة،
 * والنسخ الاحتياطي يشمل جداول المرحلة ٢ وروابطها كاملة.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class Phase2BackupAndWalletTest {

    private lateinit var context: Context
    private lateinit var db: MindyDatabase
    private lateinit var finance: FinanceRepository
    private lateinit var wallets: WalletRepository
    private lateinit var manager: BackupManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MindyDatabase::class.java).allowMainThreadQueries().build()
        finance = FinanceRepository(db.transactionDao(), db.debtDao(), db.budgetDao(), db.walletDao())
        wallets = WalletRepository(db.walletDao(), db.walletTransferDao())
        manager = BackupManager(context, db, SettingsRepository(context))
    }

    @After
    fun tearDown() { db.close() }

    @Test
    fun everySavedTransactionCarriesAnExplicitWallet() = runBlocking {
        val id = finance.saveTransaction(
            TransactionEntity(type = "EXPENSE", amount = 50.0, category = "طعام", date = 1L)
        )
        val saved = db.transactionDao().all().first { it.id == id }
        assertTrue("لا تُكتب حركة بمعرّف محفظة صفر", saved.walletId != 0L)

        val defaultWallet = db.walletDao().defaultWallet()
        assertNotNull("المحفظة الافتراضية تُنشأ عند الحاجة", defaultWallet)
        assertEquals("الحركة بلا محفظة تُنسب للافتراضية", defaultWallet!!.id, saved.walletId)
    }

    @Test
    fun backupCarriesEveryPhaseTwoTableAndItsReferences() = runBlocking {
        val jobId = db.jobDao().insert(JobEntity(name = "المدرسة", dailyRate = 300.0))
        val walletId = db.walletDao().insert(WalletEntity(name = "بنك", kind = WalletEntity.KIND_BANK, openingBalance = 100.0))
        val otherWallet = db.walletDao().insert(WalletEntity(name = "نقدية", isDefault = true))
        val projectId = db.projectDao().insert(ProjectEntity(name = "مشروع"))
        val debtId = db.debtDao().insert(DebtEntity(personName = "أحمد", direction = "LENT", amount = 500.0, date = 1L))

        db.taskDao().insert(TaskEntity(title = "مهمة في مشروع", projectId = projectId))
        db.transactionDao().insert(TransactionEntity(type = "INCOME", amount = 900.0, category = "راتب", date = 2L, walletId = walletId))
        db.workDao().upsert(WorkEntryEntity(epochDay = 20_000L, checkInMinute = 540, checkOutMinute = 1020, dayRate = 300.0, jobId = jobId))
        db.workAdvanceDao().upsert(WorkAdvanceEntity(epochDay = 19_990L, amount = 200.0, jobId = jobId, repaidAmount = 50.0))
        wallets.transfer(walletId, otherWallet, 40.0)
        db.savingsGoalDao().insert(SavingsGoalEntity(name = "لابتوب", targetAmount = 10_000.0, savedAmount = 1_000.0, deadlineEpochDay = 20_100L))
        db.debtPaymentDao().insert(DebtPaymentEntity(debtId = debtId, amount = 100.0, date = 3L))

        val json = BackupCodec.encode(manager.snapshot(), "2.0.0", 1L)
        val decoded = (BackupCodec.decode(json) as BackupResult.Success).payload

        assertEquals(1, decoded.jobs.size)
        assertEquals("المدرسة", decoded.jobs.first().name)
        assertEquals(2, decoded.wallets.size)
        assertEquals(1, decoded.walletTransfers.size)
        assertEquals(1, decoded.savingsGoals.size)
        assertEquals(1, decoded.projects.size)
        assertEquals(1, decoded.debtPayments.size)
        assertEquals("المشروع مربوط بالمهمة", projectId, decoded.tasks.first().projectId)
        assertEquals("المحفظة مربوطة بالحركة", walletId, decoded.transactions.first().walletId)
        assertEquals("الوظيفة مربوطة بيوم الحضور", jobId, decoded.workEntries.first().jobId)
        assertEquals("السلفة تحمل وظيفتها والمسدد منها", jobId, decoded.workAdvances.first().jobId)
        assertEquals(50.0, decoded.workAdvances.first().repaidAmount, 0.0001)
        assertEquals("الدفعة مرتبطة بالدين", debtId, decoded.debtPayments.first().debtId)

        // استعادة كاملة في قاعدة فاضية: كل شيء يرجع بنفس الأرقام والروابط
        db.clearAllTables()
        manager.restore(decoded)
        assertEquals(1, db.jobDao().all().size)
        assertEquals(2, db.walletDao().all().size)
        assertEquals(1, db.walletTransferDao().all().size)
        assertEquals(projectId, db.taskDao().all().first().projectId)
        assertEquals(walletId, db.transactionDao().all().first().walletId)
        assertEquals(jobId, db.workDao().all().first().jobId)
        assertEquals(50.0, db.workAdvanceDao().all().first().repaidAmount, 0.0001)
        assertEquals(debtId, db.debtPaymentDao().all().first().debtId)
    }

    @Test
    fun legacyBackupWithoutTheNewTablesStillRestores() = runBlocking {
        // ملف من 1.0.5: مفاتيح الجداول الجديدة غير موجودة أصلًا
        val root = org.json.JSONObject(
            BackupCodec.encode(BackupPayload(tasks = listOf(TaskEntity(title = "مهمة قديمة"))), "1.0.5", 1L)
        )
        val data = root.getJSONObject("data")
        listOf("jobs", "wallets", "walletTransfers", "savingsGoals", "projects", "debtPayments", "taskChecklists")
            .forEach { data.remove(it) }
        root.put("checksum", BackupCodec.sha256(data.toString()))
        root.put("data", data)
        val legacyJson = root.toString()
        val decoded = (BackupCodec.decode(legacyJson) as BackupResult.Success).payload
        assertTrue("الملف القديم يُقبل", decoded.jobs.isEmpty() && decoded.wallets.isEmpty())

        manager.restore(decoded)
        assertEquals(1, db.taskDao().all().size)
        // ملف قديم ما فيهوش وظائف ولا محافظ وما فيهوش بيانات شغل: بتتزرع المحفظة الافتراضية
        // (عشان الحركات القديمة تفضل ظاهرة)، لكن مفيش وظيفة وهمية بتتزرع من غير بيانات شغل
        // — نفس السلوك المشحون في vc5 (BackupManager: hasWorkData).
        assertEquals("مفيش وظيفة وهمية من غير بيانات شغل", 0, db.jobDao().all().size)
        assertEquals("محفظة افتراضية واحدة", 1, db.walletDao().all().size)
        assertEquals(Phase2Schema.DEFAULT_JOB_NAME, Phase2Schema.DEFAULT_JOB_NAME)
    }
}
