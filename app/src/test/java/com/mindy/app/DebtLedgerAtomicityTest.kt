package com.mindy.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.db.DebtEntity
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.repo.DebtLedgerService
import com.mindy.app.data.repo.DebtPaymentRepository
import com.mindy.app.data.repo.FinanceRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * سداد الديون كوحدة واحدة: صف الدفعة والإجمالي المسدد بيتكتبوا جوه معاملة واحدة،
 * والقراءة من قاعدة البيانات نفسها مش من نسخة الشاشة.
 * فحتى لو الضغط تكرر بسرعة، مفيش صف زيادة بدون إجمالي ولا دفع أكبر من المتبقي.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class DebtLedgerAtomicityTest {

    private lateinit var db: MindyDatabase
    private lateinit var finance: FinanceRepository
    private lateinit var payments: DebtPaymentRepository
    private lateinit var service: DebtLedgerService

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MindyDatabase::class.java).allowMainThreadQueries().build()
        finance = FinanceRepository(db.transactionDao(), db.debtDao(), db.budgetDao(), db.walletDao())
        payments = DebtPaymentRepository(db.debtPaymentDao())
        service = DebtLedgerService(db)
    }

    @After
    fun tearDown() { db.close() }

    private suspend fun newDebt(amount: Double = 1000.0, paid: Double = 0.0): Long =
        finance.saveDebt(
            DebtEntity(
                personName = "أحمد",
                direction = FinanceRepository.LENT,
                amount = amount,
                paidAmount = paid,
                date = 0L
            )
        )

    @Test
    fun rapidDoubleSubmitRecordsOnePaymentAndKeepsRowAndTotalInStep() = runBlocking {
        val id = newDebt(amount = 1000.0)

        // محاكاة ضغطتين متتاليتين بسرعة على نفس الدفعة
        val first = service.addPayment(id, 100.0)
        val second = service.addPayment(id, 100.0)

        assertTrue(first is DebtLedgerService.Result.Recorded)
        assertTrue(second is DebtLedgerService.Result.Recorded)
        val rows = payments.forDebt(id)
        assertEquals("كل استدعاء بيسجل صف واحد بس", 2, rows.size)
        assertEquals("الإجمالي = مجموع الصفوف", rows.sumOf { it.amount }, payments.paidTotal(id), 0.0001)
        assertEquals(200.0, db.debtDao().byId(id)!!.paidAmount, 0.0001)
    }

    @Test
    fun aSecondSubmitCannotOverpayPastTheRemaining() = runBlocking {
        val id = newDebt(amount = 100.0)

        val first = service.addPayment(id, 80.0)
        val second = service.addPayment(id, 80.0)

        assertTrue(first is DebtLedgerService.Result.Recorded)
        assertTrue("الدفعة التانية مرفوضة", second is DebtLedgerService.Result.Rejected)
        assertEquals(1, payments.forDebt(id).size)
        val debt = db.debtDao().byId(id)!!
        assertEquals(80.0, debt.paidAmount, 0.0001)
        assertEquals(20.0, (second as DebtLedgerService.Result.Rejected).remaining, 0.0001)
    }

    @Test
    fun repeatedSubmitsUseTheLiveDebtNotTheScreensSnapshot() = runBlocking {
        val id = newDebt(amount = 100.0)
        val staleSnapshot = db.debtDao().byId(id)!!

        // كل استدعاء بيقرا الدين من القاعدة، مش من النسخة القديمة اللي الشاشة شايفاها
        assertTrue(service.addPayment(id, 40.0) is DebtLedgerService.Result.Recorded)
        assertTrue(service.addPayment(id, 40.0) is DebtLedgerService.Result.Recorded)
        assertTrue(service.addPayment(id, 40.0) is DebtLedgerService.Result.Rejected)

        val debt = db.debtDao().byId(id)!!
        assertEquals(0.0, staleSnapshot.paidAmount, 0.0001)
        assertEquals(80.0, debt.paidAmount, 0.0001)
        assertEquals(payments.paidTotal(id), debt.paidAmount, 0.0001)
        assertTrue(debt.paidAmount <= debt.amount)
    }

    @Test
    fun deletingAPaymentRecomputesFromTheRemainingRowsPlusTheUntrackedPart() = runBlocking {
        // دين قديم: ٣٠٠ مسدد قبل وجود السجل
        val id = newDebt(amount = 1000.0, paid = 300.0)
        service.addPayment(id, 200.0)
        assertEquals(500.0, db.debtDao().byId(id)!!.paidAmount, 0.0001)

        val row = payments.forDebt(id).single()
        val result = service.deletePayment(row.id)

        assertTrue(result is DebtLedgerService.Result.Recorded)
        val debt = db.debtDao().byId(id)!!
        assertEquals("الجزء غير المفصّل بيفضل، والصف المحذوف بيتشال", 300.0, debt.paidAmount, 0.0001)
        assertEquals(0, payments.forDebt(id).size)
    }

    @Test
    fun rejectingAnInvalidAmountLeavesNoTrace() = runBlocking {
        val id = newDebt(amount = 100.0)
        service.addPayment(id, 0.0)
        service.addPayment(id, -10.0)
        assertEquals(0, payments.forDebt(id).size)
        assertEquals(0.0, db.debtDao().byId(id)!!.paidAmount, 0.0001)
    }
}
