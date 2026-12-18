package com.mindy.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.db.BudgetEntity
import com.mindy.app.data.db.DebtEntity
import com.mindy.app.data.db.HabitEntity
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.repo.ActivityLogRepository
import com.mindy.app.data.repo.ActivityRecorder
import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.data.repo.HabitRepository
import com.mindy.app.data.repo.TaskRepository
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
 * تغطية تسجيل العمليات: كل عملية إضافة/تعديل/حذف بتدخل من مسار الـ repository
 * بتسيب سطر في السجل بالقسم الصح، والسجل ما بيحملش أي نص من بيانات المستخدم.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ActivityLogCoverageTest {

    private lateinit var db: MindyDatabase
    private lateinit var log: ActivityLogRepository
    private lateinit var finance: FinanceRepository
    private lateinit var tasks: TaskRepository
    private lateinit var habits: HabitRepository

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MindyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        log = ActivityLogRepository(db.activityLogDao())
        ActivityRecorder.attach(log)
        finance = FinanceRepository(db.transactionDao(), db.debtDao(), db.budgetDao(), db.walletDao())
        tasks = TaskRepository(db.taskDao())
        habits = HabitRepository(db.habitDao(), db.habitLogDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun rows() = runBlocking { log.all() }

    @Test
    fun debtAddEditDeleteEachLeaveOneRow() = runBlocking {
        val id = finance.saveDebt(DebtEntity(direction = "LENT", personName = "س", amount = 100.0, date = 1_000L))
        val saved = finance.allDebts().first { it.id == id }
        finance.saveDebt(saved.copy(amount = 150.0))
        finance.deleteDebt(saved.copy(amount = 150.0))

        val debtRows = rows().filter { it.section == ActivityLogRepository.Section.DEBTS }
        assertEquals(3, debtRows.size)
        assertEquals(
            setOf(
                ActivityLogRepository.Action.ADD,
                ActivityLogRepository.Action.EDIT,
                ActivityLogRepository.Action.DELETE
            ),
            debtRows.map { it.action }.toSet()
        )
    }

    @Test
    fun budgetAddEditDeleteEachLeaveOneRow() = runBlocking {
        val id = finance.saveBudget(BudgetEntity(month = "2026-12", category = "طعام", amount = 500.0))
        val saved = finance.allBudgets().first { it.id == id }
        finance.saveBudget(saved.copy(amount = 700.0))
        finance.deleteBudget(saved.copy(amount = 700.0))

        val budgetRows = rows().filter { it.section == ActivityLogRepository.Section.BUDGETS }
        assertEquals(3, budgetRows.size)
        assertEquals(
            setOf(
                ActivityLogRepository.Action.ADD,
                ActivityLogRepository.Action.EDIT,
                ActivityLogRepository.Action.DELETE
            ),
            budgetRows.map { it.action }.toSet()
        )
    }

    @Test
    fun taskSaveAndCompletionAreLogged() = runBlocking {
        val id = tasks.save(TaskEntity(title = "مهمة", priority = 1))
        val saved = db.taskDao().all().first { it.id == id }
        tasks.setCompleted(saved, true)
        tasks.delete(saved)

        val taskRows = rows().filter { it.section == ActivityLogRepository.Section.TASKS }
        assertEquals(3, taskRows.size)
        assertEquals(ActivityLogRepository.Action.ADD, taskRows.last().action)
        assertEquals(ActivityLogRepository.Action.DELETE, taskRows.first().action)
    }

    @Test
    fun habitCheckInLogsAddThenDelete() = runBlocking {
        val habitId = habits.saveHabit(HabitEntity(name = "قراءة", targetPerWeek = 7))
        val on = habits.toggleToday(habitId, 20_000L)
        val off = habits.toggleToday(habitId, 20_000L)
        assertTrue(on)
        assertFalse(off)

        val habitRows = rows().filter { it.section == ActivityLogRepository.Section.HABITS }
        // سطر العادة نفسها + تسجيل + إلغاء تسجيل
        assertEquals(3, habitRows.size)
        assertEquals(ActivityLogRepository.Action.DELETE, habitRows.first().action)
        assertEquals(ActivityLogRepository.Action.ADD, habitRows[1].action)
    }

    /** السجل ما بيحملش نص من بيانات المستخدم: الوصف ثابت، والقسم ونوع العملية بس. */
    @Test
    fun logNeverCarriesUserText() = runBlocking {
        val marker = "ZZ_MARKER_TEXT_9137"
        val debtId = finance.saveDebt(
            DebtEntity(direction = "BORROWED", personName = marker, amount = 10.0, date = 1_000L, note = marker)
        )
        val debt = finance.allDebts().first { it.id == debtId }
        finance.saveDebt(debt.copy(note = marker))
        finance.deleteDebt(debt)
        tasks.save(TaskEntity(title = marker, description = marker, priority = 1))
        db.transactionDao().insert(
            com.mindy.app.data.db.TransactionEntity(
                type = "EXPENSE", amount = 5.0, category = marker, description = marker, date = 1_000L
            )
        )
        finance.saveTransaction(
            com.mindy.app.data.db.TransactionEntity(
                type = "EXPENSE", amount = 5.0, category = marker, description = marker, date = 2_000L
            )
        )

        val all = rows()
        assertTrue(all.isNotEmpty())
        all.forEach { row ->
            assertFalse("السجل فيه نص من بيانات المستخدم: ${row.summary}", row.summary.contains(marker))
            assertFalse(row.summary.contains("ZZ_"))
        }
    }
}
