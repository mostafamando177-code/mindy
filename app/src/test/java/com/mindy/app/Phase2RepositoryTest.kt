package com.mindy.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.db.DebtEntity
import com.mindy.app.data.db.JobEntity
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.db.Phase2Schema
import com.mindy.app.data.db.SavingsGoalEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.db.WalletEntity
import com.mindy.app.data.prefs.SettingsRepository
import com.mindy.app.data.repo.DebtPaymentRepository
import com.mindy.app.data.repo.JobRepository
import com.mindy.app.data.repo.SavingsRepository
import com.mindy.app.data.repo.WalletRepository
import com.mindy.app.ui.i18n.jobDisplayName
import com.mindy.app.ui.i18n.walletDisplayName
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * مرحلة ٢: قواعد الوظائف والمحافظ والادخار وسجل سداد الديون.
 * لا تغيّر أي قاعدة مالية قديمة: الأجر اليومي كما هو، والرصيد = الحركات الفعلية.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class Phase2RepositoryTest {

    private lateinit var db: MindyDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var jobs: JobRepository
    private lateinit var wallets: WalletRepository
    private lateinit var debtPayments: DebtPaymentRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MindyDatabase::class.java).allowMainThreadQueries().build()
        settings = SettingsRepository(context)
        jobs = JobRepository(db.jobDao(), settings)
        wallets = WalletRepository(db.walletDao(), db.walletTransferDao())
        debtPayments = DebtPaymentRepository(db.debtPaymentDao())
    }

    @After
    fun tearDown() { db.close() }

    @Test
    fun defaultJobTakesExistingWorkSettingsAfterUpgrade() = runBlocking {
        settings.setWorkDailyRate(320.0)
        settings.setWorkDays("7,1,2,3,4")
        settings.setWorkHours(8 * 60, 16 * 60)
        settings.setPaydayDay(25)
        settings.setDefaultJobSynced(false)
        val id = db.jobDao().insert(JobEntity(name = "وظيفتي"))

        assertTrue("المزامنة تحدث مرة واحدة", jobs.syncDefaultJobFromSettingsOnce())

        val job = db.jobDao().byId(id)!!
        assertEquals(320.0, job.dailyRate, 0.0001)
        assertEquals("7,1,2,3,4", job.workDays)
        assertEquals(8 * 60, job.startMinute)
        assertEquals(16 * 60, job.endMinute)
        assertEquals(25, job.paydayDay)
        assertEquals(JobEntity.RATE_DAILY, job.rateType)
        assertTrue("تُعلَّم كمزامنة", settings.settings.first().defaultJobSynced)
    }

    @Test
    fun userEditsAreNotOverwrittenByTheSync() = runBlocking {
        settings.setWorkDailyRate(100.0)
        settings.setDefaultJobSynced(false)
        val id = db.jobDao().insert(JobEntity(name = "وظيفتي"))
        jobs.syncDefaultJobFromSettingsOnce()

        val edited = db.jobDao().byId(id)!!.copy(name = "المدرسة", dailyRate = 450.0)
        db.jobDao().update(edited)

        settings.setWorkDailyRate(999.0)
        assertTrue("المزامنة لا تتكرر بعد أول مرة", !jobs.syncDefaultJobFromSettingsOnce())

        val after = db.jobDao().byId(id)!!
        assertEquals("الاسم كما عدّله المستخدم", "المدرسة", after.name)
        assertEquals("الأجر كما عدّله المستخدم", 450.0, after.dailyRate, 0.0001)
    }

    @Test
    fun walletBalanceIsOpeningPlusActualMovements() = runBlocking {
        val cash = db.walletDao().insert(WalletEntity(name = "نقدية", openingBalance = 500.0, isDefault = true))
        val bank = db.walletDao().insert(WalletEntity(name = "بنك", kind = WalletEntity.KIND_BANK))

        db.transactionDao().insert(
            TransactionEntity(type = "INCOME", amount = 1000.0, category = "راتب", date = 1L, walletId = cash)
        )
        db.transactionDao().insert(
            TransactionEntity(type = "EXPENSE", amount = 200.0, category = "طعام", date = 2L, walletId = cash)
        )

        assertEquals("رصيد الافتتاح + الدخل − المصروف", 1300.0, wallets.balanceOf(db.walletDao().byId(cash)!!), 0.0001)

        wallets.transfer(cash, bank, 300.0)

        assertEquals(1000.0, wallets.balanceOf(db.walletDao().byId(cash)!!), 0.0001)
        assertEquals(300.0, wallets.balanceOf(db.walletDao().byId(bank)!!), 0.0001)
        assertEquals("التحويل لا يغيّر الإجمالي", 1300.0, wallets.totalBalance(), 0.0001)
    }

    @Test
    fun transferRejectsSameWalletAndNonPositiveAmount() = runBlocking {
        val cash = db.walletDao().insert(WalletEntity(name = "نقدية", isDefault = true))
        val other = db.walletDao().insert(WalletEntity(name = "بنك"))
        assertTrue("تحويل لنفس المحفظة مرفوض", runCatching { wallets.transfer(cash, cash, 10.0) }.isFailure)
        assertTrue("مبلغ صفر مرفوض", runCatching { wallets.transfer(cash, other, 0.0) }.isFailure)
    }

    @Test
    fun savingsProgressAndRequiredAmounts() {
        val today = LocalDate.of(2026, 12, 17)
        val goal = SavingsGoalEntity(
            name = "لابتوب",
            targetAmount = 12_000.0,
            savedAmount = 3_000.0,
            deadlineEpochDay = LocalDate.of(2027, 3, 17).toEpochDay()
        )
        assertEquals(25, SavingsRepository.progressPercent(goal))
        assertEquals(9_000.0, SavingsRepository.remaining(goal), 0.0001)

        val perMonth = SavingsRepository.requiredPerMonth(goal, today)!!
        assertEquals("٩٠٠٠ على ٤ شهور", 2_250.0, perMonth, 1.0)

        val perDay = SavingsRepository.requiredPerDay(goal, today)!!
        assertTrue("المطلوب يوميًا أصغر من الشهري", perDay < perMonth)

        val done = goal.copy(savedAmount = 12_000.0)
        assertEquals(100, SavingsRepository.progressPercent(done))
        assertEquals(0.0, SavingsRepository.remaining(done), 0.0001)
    }

    @Test
    fun debtPaymentLedgerSumsPartialPayments() = runBlocking {
        val debtId = db.debtDao().insert(
            DebtEntity(personName = "أحمد", direction = "LENT", amount = 1000.0, date = 1L)
        )
        debtPayments.addPayment(debtId, 250.0, date = 10L, note = "دفعة أولى")
        debtPayments.addPayment(debtId, 150.0, date = 20L, note = "دفعة ثانية")

        assertEquals(400.0, debtPayments.paidTotal(debtId), 0.0001)
        assertEquals(2, debtPayments.forDebt(debtId).size)
        assertTrue("الدفعة السالبة مرفوضة", runCatching { debtPayments.addPayment(debtId, -5.0) }.isFailure)
    }

    @Test
    fun seededNamesFollowTheLanguageButUserWrittenNamesDoNot() = runBlocking {
        val seededJob = JobEntity(name = Phase2Schema.DEFAULT_JOB_NAME, usesDefaultName = true)
        assertEquals("الاسم المزروع يُترجم", "وظيفتي", jobDisplayName(seededJob))

        // المستخدم كتب نفس الاسم العربي بنفسه: يفضل اسمًا كتبه هو
        val typedSameName = JobEntity(name = Phase2Schema.DEFAULT_JOB_NAME, usesDefaultName = false)
        assertEquals("اسم كتبه المستخدم لا يُعامل كافتراضي", Phase2Schema.DEFAULT_JOB_NAME, jobDisplayName(typedSameName))

        val seededWallet = WalletEntity(name = Phase2Schema.DEFAULT_WALLET_NAME, usesDefaultName = true)
        assertEquals("نقدية", walletDisplayName(seededWallet))

        // إعادة التسمية من الكود تطفئ العلم
        val id = db.jobDao().insert(JobEntity(name = Phase2Schema.DEFAULT_JOB_NAME))
        jobs.rename(db.jobDao().byId(id)!!, "المدرسة")
        val renamed = db.jobDao().byId(id)!!
        assertEquals("المدرسة", renamed.name)
        assertTrue("العلم اتطفى بعد التسمية", !renamed.usesDefaultName)
        assertEquals("المدرسة", jobDisplayName(renamed))
    }

}
