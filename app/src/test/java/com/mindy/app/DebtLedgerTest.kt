package com.mindy.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.db.DebtEntity
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.repo.DebtPaymentRepository
import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.util.DebtLedger
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * سجل سداد الديون: الدفعات الجزئية، الدفعة المكرّرة، والحفاظ على المبلغ المسدد القديم.
 * القيم المالية في 1.0.5 ما بتتغيرش: أي مبلغ مسدد قبل وجود السجل بيفضل كما هو.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class DebtLedgerTest {

    private lateinit var db: MindyDatabase
    private lateinit var finance: FinanceRepository
    private lateinit var payments: DebtPaymentRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MindyDatabase::class.java).allowMainThreadQueries().build()
        finance = FinanceRepository(db.transactionDao(), db.debtDao(), db.budgetDao(), db.walletDao())
        payments = DebtPaymentRepository(db.debtPaymentDao())
    }

    @After
    fun tearDown() { db.close() }

    private fun debt(amount: Double = 1000.0, paid: Double = 0.0) = DebtEntity(
        personName = "أحمد",
        direction = FinanceRepository.LENT,
        amount = amount,
        paidAmount = paid,
        date = 0L
    )

    @Test
    fun partialPaymentsAccumulateAndSettleExactlyAtTheTotal() {
        var current = debt()
        current = DebtLedger.afterPayment(current, 400.0)
        assertEquals(400.0, current.paidAmount, 0.0001)
        assertFalse(current.isSettled)
        assertEquals(600.0, DebtLedger.remaining(current), 0.0001)

        current = DebtLedger.afterPayment(current, 600.0)
        assertEquals(1000.0, current.paidAmount, 0.0001)
        assertTrue("وصل للإجمالي يبقى مسدد", current.isSettled)
        assertEquals(0.0, DebtLedger.remaining(current), 0.0001)
    }

    @Test
    fun payingMoreThanTheRemainingNeverExceedsTheDebt() {
        val current = DebtLedger.afterPayment(debt(amount = 100.0, paid = 90.0), 50.0)
        assertEquals("المسدد ما بيعديش قيمة الدين", 100.0, current.paidAmount, 0.0001)
        assertTrue(current.isSettled)
    }

    @Test
    fun twoIdenticalPaymentsAreBothCountedOnceEach() = runBlocking {
        val id = finance.saveDebt(debt())
        // الدفعة بتتحسب على السجل المحفوظ نفسه، مش على نسخة بمعرّف صفر
        val first = DebtLedger.afterPayment(db.debtDao().all().first { it.id == id }, 250.0)
        finance.saveDebt(first)
        payments.addPayment(debtId = id, amount = 250.0)
        val second = DebtLedger.afterPayment(db.debtDao().all().first { it.id == id }, 250.0)
        finance.saveDebt(second)
        payments.addPayment(debtId = id, amount = 250.0)

        val stored = db.debtDao().all().first { it.id == id }
        assertEquals("دفعتين بنفس القيمة بيتحسبوا مرتين", 500.0, stored.paidAmount, 0.0001)
        assertEquals(2, payments.forDebt(id).size)
        assertEquals(500.0, payments.paidTotal(id), 0.0001)
    }

    @Test
    fun legacyPaidAmountWithoutRowsIsPreservedAndShownAsUntracked() = runBlocking {
        val id = finance.saveDebt(debt(amount = 1000.0, paid = 300.0))
        val stored = db.debtDao().all().first { it.id == id }

        assertEquals("المبلغ المسدد القديم ما اتصفّرش", 300.0, stored.paidAmount, 0.0001)
        assertEquals("مفيش دفعات مفصّلة لسه", 0, payments.forDebt(id).size)
        assertEquals("الفرق بيظهر كسداد غير مفصّل", 300.0, DebtLedger.untracked(stored, 0.0), 0.0001)

        payments.addPayment(debtId = id, amount = 200.0)
        val updated = DebtLedger.afterPayment(stored, 200.0)
        finance.saveDebt(updated)
        val after = db.debtDao().all().first { it.id == id }

        assertEquals(500.0, after.paidAmount, 0.0001)
        assertEquals("الجزء غير المفصّل بيفضل معروف", 300.0, DebtLedger.untracked(after, payments.paidTotal(id)), 0.0001)
        assertEquals(500.0, DebtLedger.remaining(after), 0.0001)
    }

    @Test
    fun deletingAPaymentLowersThePaidTotalAndReopensTheDebt() = runBlocking {
        val id = finance.saveDebt(debt(amount = 500.0))
        payments.addPayment(debtId = id, amount = 500.0)
        finance.saveDebt(DebtLedger.afterPayment(db.debtDao().all().first { it.id == id }, 500.0))
        assertTrue(db.debtDao().all().first { it.id == id }.isSettled)

        val row = payments.forDebt(id).single()
        payments.delete(row.id)
        val reopened = DebtLedger.afterRemoval(db.debtDao().all().first { it.id == id }, row.amount)
        finance.saveDebt(reopened)

        val after = db.debtDao().all().first { it.id == id }
        assertEquals(0.0, after.paidAmount, 0.0001)
        assertFalse("حذف الدفعة بيرجّع الدين غير مسدد", after.isSettled)
        assertEquals(500.0, DebtLedger.remaining(after), 0.0001)
        assertEquals(0, payments.forDebt(id).size)
    }

    @Test
    fun removingMoreThanWasPaidNeverGoesNegative() {
        val current = DebtLedger.afterRemoval(debt(amount = 100.0, paid = 50.0), 80.0)
        assertEquals(0.0, current.paidAmount, 0.0001)
        assertFalse(current.isSettled)
    }

    @Test
    fun zeroAmountPaymentChangesNothing() {
        val original = debt(amount = 100.0, paid = 10.0)
        assertEquals(original, DebtLedger.afterPayment(original, 0.0))
        assertEquals(original, DebtLedger.afterPayment(original, -5.0))
    }
}
