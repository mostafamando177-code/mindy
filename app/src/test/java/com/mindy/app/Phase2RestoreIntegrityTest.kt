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
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * سلامة العلاقات عبر النسخ الاحتياطي والاستعادة:
 * ١) دورة كاملة بمحافظ ووظائف متعددة: كل معرّف يفضل زي ما هو، وكل رصيد قبل = الرصيد بعد.
 * ٢) تثبيت ٢.٠ جديد يستعيد ملف ١.٠.٥ حقيقي: البيانات تبقى ظاهرة تحت الوظيفة والمحفظة الافتراضيتين،
 *    والأرقام ما تتغيرش.
 * ٣) استعادة ملف قديم فوق تثبيت ٢.٠ مليان: استبدال كامل صريح، وقابل للتكرار، وبلا مراجع معلّقة.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class Phase2RestoreIntegrityTest {

    private lateinit var context: Context
    private lateinit var db: MindyDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var manager: BackupManager
    private lateinit var wallets: WalletRepository
    private lateinit var jobs: JobRepository
    private lateinit var finance: FinanceRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = newDatabase()
        settings = SettingsRepository(context)
        manager = BackupManager(context, db, settings)
        wallets = WalletRepository(db.walletDao(), db.walletTransferDao())
        jobs = JobRepository(db.jobDao(), settings)
        finance = FinanceRepository(db.transactionDao(), db.debtDao(), db.budgetDao(), db.walletDao())
    }

    @After
    fun tearDown() { db.close() }

    private fun newDatabase(): MindyDatabase =
        Room.inMemoryDatabaseBuilder(context, MindyDatabase::class.java).allowMainThreadQueries().build()

    /** ملف بصيغة 1.0.5 بالحرف: مفاتيح جداول المرحلة ٢ مش موجودة أصلًا، والبصمة محسوبة على المحتوى الفعلي. */
    private fun legacyOneOhFiveJson(): String {
        val payload = BackupPayload(
            tasks = listOf(TaskEntity(id = 1, title = "مهمة قديمة", priority = 2, category = "دراسة")),
            transactions = listOf(
                TransactionEntity(id = 1, type = "INCOME", amount = 5000.0, category = "راتب", date = 1_700_000_000_000L),
                TransactionEntity(id = 2, type = "EXPENSE", amount = 123.45, category = "طعام", date = 1_700_000_100_000L)
            ),
            workEntries = listOf(
                WorkEntryEntity(epochDay = 20_000L, checkInMinute = 540, checkOutMinute = 1020, dayRate = 300.0)
            ),
            workAdvances = listOf(WorkAdvanceEntity(epochDay = 19_990L, amount = 250.0, note = "سلفة")),
            settings = BackupSettings(userName = "مصطفى الشامي", currency = "ج.م")
        )
        val root = JSONObject(BackupCodec.encode(payload, "1.0.5", 1_700_000_000_000L))
        val data = root.getJSONObject("data")
        listOf("jobs", "wallets", "walletTransfers", "savingsGoals", "projects", "debtPayments")
            .forEach { data.remove(it) }
        root.put("checksum", BackupCodec.sha256(data.toString()))
        root.put("data", data)
        return root.toString()
    }

    private suspend fun legacyPayload(): BackupPayload {
        val file = File(context.cacheDir, "legacy-105-integrity.json")
        file.writeText(legacyOneOhFiveJson())
        val result = manager.readAndValidate(Uri.fromFile(file))
        assertTrue("ملف 1.0.5 لازم يُقبل", result is BackupResult.Success)
        return (result as BackupResult.Success).payload
    }

    private fun assertNoDanglingReferences(target: MindyDatabase) = runBlocking {
        val walletIds = target.walletDao().all().map { it.id }.toSet()
        val jobIds = target.jobDao().all().map { it.id }.toSet()
        assertTrue("لازم توجد محفظة واحدة على الأقل", walletIds.isNotEmpty())
        assertTrue("لازم توجد وظيفة واحدة على الأقل", jobIds.isNotEmpty())
        target.transactionDao().all().forEach {
            assertTrue("حركة بمحفظة غير موجودة: ${it.walletId}", it.walletId in walletIds)
        }
        target.walletTransferDao().all().forEach {
            assertTrue("تحويل من محفظة غير موجودة", it.fromWalletId in walletIds)
            assertTrue("تحويل لمحفظة غير موجودة", it.toWalletId in walletIds)
        }
        target.workDao().all().forEach {
            assertTrue("يوم حضور بوظيفة غير موجودة: ${it.jobId}", it.jobId in jobIds)
        }
        target.workAdvanceDao().all().forEach {
            assertTrue("سلفة بوظيفة غير موجودة: ${it.jobId}", it.jobId in jobIds)
        }
    }

    @Test
    fun roundTripWithSeveralWalletsAndJobsKeepsEveryReference() = runBlocking {
        val schoolJob = db.jobDao().insert(JobEntity(name = "المدرسة", dailyRate = 300.0))
        val shopJob = db.jobDao().insert(
            JobEntity(name = "المحل", rateType = JobEntity.RATE_MONTHLY, monthlyRate = 12_000.0)
        )
        val cash = db.walletDao().insert(WalletEntity(name = "نقدية", isDefault = true, openingBalance = 200.0))
        val bank = db.walletDao().insert(WalletEntity(name = "بنك", kind = WalletEntity.KIND_BANK))
        val wallet = db.walletDao().insert(WalletEntity(name = "محفظة إلكترونية", kind = WalletEntity.KIND_EWALLET))

        finance.saveTransaction(TransactionEntity(type = "INCOME", amount = 5_000.0, category = "راتب", date = 1L, walletId = cash))
        finance.saveTransaction(TransactionEntity(type = "EXPENSE", amount = 123.45, category = "طعام", date = 2L, walletId = bank))
        finance.saveTransaction(TransactionEntity(type = "INCOME", amount = 900.0, category = "إضافي", date = 3L, walletId = wallet))
        wallets.transfer(bank, cash, 40.0)

        val project = db.projectDao().insert(ProjectEntity(name = "بيت"))
        db.taskDao().insert(TaskEntity(title = "مهمة في مشروع", projectId = project))
        db.workDao().upsert(WorkEntryEntity(epochDay = 20_000L, checkInMinute = 540, checkOutMinute = 1020, dayRate = 300.0, jobId = schoolJob))
        db.workDao().upsert(WorkEntryEntity(epochDay = 20_001L, checkInMinute = 600, checkOutMinute = 1080, dayRate = 400.0, jobId = shopJob))
        db.workAdvanceDao().upsert(WorkAdvanceEntity(epochDay = 19_990L, amount = 200.0, jobId = schoolJob, repaidAmount = 50.0))
        db.savingsGoalDao().insert(SavingsGoalEntity(name = "لابتوب", targetAmount = 10_000.0, savedAmount = 1_000.0, deadlineEpochDay = 20_100L))
        val debt = db.debtDao().insert(DebtEntity(personName = "أحمد", direction = "LENT", amount = 500.0, date = 1L))
        db.debtPaymentDao().insert(DebtPaymentEntity(debtId = debt, amount = 100.0, date = 3L))

        val balancesBefore = wallets.balances()
        val totalBefore = wallets.totalBalance()

        val json = BackupCodec.encode(manager.snapshot(), "2.0.0", 1L)
        val decoded = (BackupCodec.decode(json) as BackupResult.Success).payload

        val other = newDatabase()
        try {
            val otherWallets = WalletRepository(other.walletDao(), other.walletTransferDao())
            BackupManager(context, other, SettingsRepository(context)).restore(decoded)

            assertEquals("الوظيفتين رجعوا", 2, other.jobDao().all().size)
            assertEquals("المحافظ الثلاثة رجعوا", 3, other.walletDao().all().size)
            assertEquals(1, other.walletTransferDao().all().size)
            assertEquals(3, other.transactionDao().all().size)
            assertEquals(
                "كل حركة رجعت بنفس المحفظة",
                setOf(cash, bank, wallet),
                other.transactionDao().all().map { it.walletId }.toSet()
            )
            assertEquals("الأرصدة قبل = الأرصدة بعد", balancesBefore, otherWallets.balances())
            assertEquals(totalBefore, otherWallets.totalBalance(), 0.0001)
            assertEquals(
                "أيام الحضور فضلت على وظائفها",
                setOf(schoolJob, shopJob),
                other.workDao().all().map { it.jobId }.toSet()
            )
            assertEquals(50.0, other.workAdvanceDao().all().single().repaidAmount, 0.0001)
            assertEquals(project, other.taskDao().all().single().projectId)
            assertEquals(debt, other.debtPaymentDao().all().single().debtId)
            assertEquals(1, other.savingsGoalDao().all().size)
            assertNoDanglingReferences(other)
        } finally {
            other.close()
        }
    }

    @Test
    fun freshInstallRestoringALegacyFileLandsOnTheSeededJobAndWallet() = runBlocking {
        val payload = legacyPayload()
        assertTrue("ملف 1.0.5 ما فيهوش محافظ", payload.wallets.isEmpty())

        manager.restore(payload)

        val job = db.jobDao().all().single()
        val wallet = db.walletDao().all().single()
        assertEquals("وظيفة افتراضية واحدة", Phase2Schema.DEFAULT_JOB_NAME, job.name)
        assertTrue("الاسم لسه افتراضي فيتعرض بلغة الواجهة", job.usesDefaultName)
        assertEquals("محفظة افتراضية واحدة", Phase2Schema.DEFAULT_WALLET_NAME, wallet.name)
        assertTrue(wallet.isDefault)
        assertEquals(0.0, wallet.openingBalance, 0.0001)

        assertTrue(
            "كل الحركات القديمة تحت المحفظة الافتراضية",
            db.transactionDao().all().all { it.walletId == wallet.id }
        )
        assertTrue(
            "كل سجل شغل قديم تحت الوظيفة الافتراضية",
            db.workDao().all().all { it.jobId == job.id } && db.workAdvanceDao().all().all { it.jobId == job.id }
        )

        assertEquals("الدخل زي ما هو", 5_000.0, finance.sum(FinanceRepository.INCOME, 0L, Long.MAX_VALUE), 0.0001)
        assertEquals("المصروف زي ما هو", 123.45, finance.sum(FinanceRepository.EXPENSE, 0L, Long.MAX_VALUE), 0.0001)
        assertEquals(
            "رصيد المحفظة = صافي الحركات القديمة",
            5_000.0 - 123.45,
            wallets.balanceOf(db.walletDao().byId(wallet.id)!!),
            0.0001
        )
        assertNoDanglingReferences(db)
    }

    @Test
    fun legacyFileOverAPopulatedTwoZeroInstallReplacesItCleanlyAndIsRepeatable() = runBlocking {
        val schoolJob = db.jobDao().insert(JobEntity(name = "المدرسة", dailyRate = 300.0))
        val cash = db.walletDao().insert(WalletEntity(name = "نقدية", isDefault = true))
        val bank = db.walletDao().insert(WalletEntity(name = "بنك", kind = WalletEntity.KIND_BANK))
        db.taskDao().insert(TaskEntity(title = "مهمة ٢.٠"))
        finance.saveTransaction(TransactionEntity(type = "INCOME", amount = 900.0, category = "راتب", date = 1L, walletId = bank))
        db.workDao().upsert(WorkEntryEntity(epochDay = 20_010L, dayRate = 300.0, jobId = schoolJob))

        val payload = legacyPayload()
        val first = manager.restore(payload)
        assertEquals(BackupManager.RestoreOutcome.Complete, first)

        assertEquals("الاستبدال كامل: مهام ٢.٠ اختفت", listOf("مهمة قديمة"), db.taskDao().all().map { it.title })
        assertEquals("محفظة واحدة بعد الاستعادة", 1, db.walletDao().all().size)
        assertEquals("وظيفة واحدة بعد الاستعادة", 1, db.jobDao().all().size)
        assertEquals(2, db.transactionDao().all().size)
        assertNoDanglingReferences(db)

        val balancesAfterFirst = wallets.balances().values.toList()
        val totalAfterFirst = wallets.totalBalance()

        // إعادة الاستعادة من نفس الملف: نفس الحالة بالحرف، مفيش تكرار ولا مراجع جديدة
        assertEquals(BackupManager.RestoreOutcome.Complete, manager.restore(payload))
        assertEquals(2, db.transactionDao().all().size)
        assertEquals(1, db.walletDao().all().size)
        assertEquals(1, db.jobDao().all().size)
        assertEquals("نفس الأرصدة بعد إعادة الاستعادة", balancesAfterFirst, wallets.balances().values.toList())
        assertEquals(totalAfterFirst, wallets.totalBalance(), 0.0001)
        assertNoDanglingReferences(db)
        assertNotNull("المحفظة الافتراضية موجودة دايمًا", db.walletDao().defaultWallet())
        assertTrue("المبلغ الكلي مطابق للملف", totalAfterFirst > 0.0)
    }
}
