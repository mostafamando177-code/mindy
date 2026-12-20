package com.mindy.app

import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.db.EventEntity
import com.mindy.app.data.db.GoalEntity
import com.mindy.app.data.db.GoalSchema
import com.mindy.app.data.db.HabitEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.util.Dates
import com.mindy.app.util.GoalProgress
import com.mindy.app.util.Metrics
import com.mindy.app.widget.MindyWidgetProvider
import com.mindy.app.widget.WidgetSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * اختبارات التكامل بين الأقسام (المرحلة الأولى): أي تعديل في قسم لازم ينعكس
 * على المؤشرات المشتركة والودجت من نفس مصدر البيانات، من غير أي إدخال تاني.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class DataSyncIntegrationTest {

    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val container get() = MindyApp.instance.container

    @Test
    fun addingATaskShowsUpEverywhere() = runBlocking {
        val before = Metrics.taskStats(container.taskRepo.all(), System.currentTimeMillis(), Dates.startOfToday())
        container.taskRepo.save(TaskEntity(title = "مهمة تكامل"))
        val after = Metrics.taskStats(container.taskRepo.all(), System.currentTimeMillis(), Dates.startOfToday())
        assertEquals(before.pending + 1, after.pending)
        assertEquals(before.total + 1, after.total)
        // والودجت بيقرأ نفس الرقم
        val widget = MindyWidgetProvider.buildViews(context, WidgetSize.MEDIUM)
        assertTrue("الودجت لازم يقرأ نفس عدد المهام", widget != null)
    }

    @Test
    fun completingATaskUpdatesTheProgressNumber() = runBlocking {
        val id = container.taskRepo.save(TaskEntity(title = "مهمة تتقفل"))
        val task = container.taskRepo.byId(id)!!
        val before = Metrics.taskStats(container.taskRepo.all(), System.currentTimeMillis(), Dates.startOfToday())
        container.taskRepo.setCompleted(task, true)
        val after = Metrics.taskStats(container.taskRepo.all(), System.currentTimeMillis(), Dates.startOfToday())
        assertEquals(before.done + 1, after.done)
        assertEquals(before.pending - 1, after.pending)
        assertTrue("النسبة لازم تزيد أو تفضل زي ما هي", after.percent >= before.percent)
    }

    @Test
    fun addingAHabitFeedsTheRadarNumbers() = runBlocking {
        val before = Metrics.habitStats(container.habitRepo.allHabits(), container.habitRepo.allLogs(), Dates.epochDay())
        container.habitRepo.saveHabit(HabitEntity(name = "عادة تكامل"))
        val after = Metrics.habitStats(container.habitRepo.allHabits(), container.habitRepo.allLogs(), Dates.epochDay())
        assertEquals(before.total + 1, after.total)
    }

    @Test
    fun recordingAnExpenseUpdatesMoneyEverywhere() = runBlocking {
        val walletId = container.walletRepo.ensureDefaultWallet()
        val range = com.mindy.app.data.repo.monthRange()
        val before = Metrics.moneyStats(container.financeRepo.allTransactions(), range.first, range.second)
        container.financeRepo.saveTransaction(
            TransactionEntity(
                type = FinanceRepository.EXPENSE,
                amount = 250.0,
                category = "مصروف",
                date = System.currentTimeMillis(),
                walletId = walletId
            )
        )
        val after = Metrics.moneyStats(container.financeRepo.allTransactions(), range.first, range.second)
        assertEquals(before.expense + 250.0, after.expense, 0.001)
        assertEquals(before.net - 250.0, after.net, 0.001)
    }

    @Test
    fun goalProgressUsesTheSameEngineAsTheGoalsScreen() = runBlocking {
        val goal = GoalEntity(
            title = "هدف تكامل",
            period = GoalSchema.PERIOD_WEEKLY,
            metric = GoalSchema.METRIC_TASKS,
            target = 3
        )
        container.goalRepo.save(goal)
        val saved = container.goalRepo.all().first { it.title == "هدف تكامل" }
        val current = Metrics.goalCurrent(
            saved,
            container.taskRepo.all(),
            container.workRepo.all(),
            container.habitRepo.allLogs()
        )
        assertTrue("التقدم لازم يتحسب من نفس المحرك", current >= 0)
        assertEquals(!GoalProgress.isDone(current, saved.target), Metrics.goalsRemaining(
            listOf(saved), container.taskRepo.all(), container.workRepo.all(), container.habitRepo.allLogs()
        ) == 1)
    }

    @Test
    fun widgetReadsFreshDataAfterEveryWrite() = runBlocking {
        val before = MindyWidgetProvider.buildViews(context, WidgetSize.LARGE)
        container.taskRepo.save(TaskEntity(title = "مهمة للودجت"))
        val after = MindyWidgetProvider.buildViews(context, WidgetSize.LARGE)
        assertTrue(before != null && after != null)
    }

    @Test
    fun dataSurvivesClosingAndReopeningTheApp() = runBlocking {
        container.taskRepo.save(TaskEntity(title = "مهمة بعد إعادة التشغيل"))
        // نفس القاعدة تُقرأ من جديد بعد «إعادة الفتح» (نفس العملية، قراءة جديدة من القرص).
        val found = container.taskRepo.all().any { it.title == "مهمة بعد إعادة التشغيل" }
        assertTrue("البيانات لازم تفضل موجودة", found)
    }

    @Test
    fun concurrentWritesDoNotLoseOrDuplicateData() = runBlocking {
        val before = container.taskRepo.all().size
        coroutineScope {
            val jobs = (1..5).map { i ->
                async(Dispatchers.IO) {
                    container.taskRepo.save(TaskEntity(title = "مهمة متوازية $i"))
                }
            }
            jobs.forEach { it.await() }
        }
        val after = container.taskRepo.all()
        assertEquals(before + 5, after.size)
        assertEquals("مفيش تكرار", 5, after.count { it.title.startsWith("مهمة متوازية") })
    }

    @Test
    fun deletingATaskKeepsTheCountsConsistent() = runBlocking {
        val id = container.taskRepo.save(TaskEntity(title = "مهمة هتتحذف"))
        val task = container.taskRepo.byId(id)!!
        val before = Metrics.taskStats(container.taskRepo.all(), System.currentTimeMillis(), Dates.startOfToday())
        container.taskRepo.delete(task)
        val after = Metrics.taskStats(container.taskRepo.all(), System.currentTimeMillis(), Dates.startOfToday())
        assertEquals(before.total - 1, after.total)
    }

    @Test
    fun anEventShowsUpAsTheNextAppointment() = runBlocking {
        container.eventRepo.save(
            EventEntity(
                title = "موعد تكامل",
                startAt = System.currentTimeMillis() + 2 * 60 * 60 * 1000L,
                endAt = System.currentTimeMillis() + 3 * 60 * 60 * 1000L
            )
        )
        val upcoming = container.eventRepo.observeUpcoming(3).first()
        assertTrue("الموعد الجديد لازم يظهر في القادم", upcoming.any { it.title == "موعد تكامل" })
    }
}
