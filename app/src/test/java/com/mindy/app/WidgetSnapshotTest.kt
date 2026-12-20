package com.mindy.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.db.JobEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.data.repo.monthRange
import com.mindy.app.util.Money
import com.mindy.app.widget.MindyWidgetProvider
import com.mindy.app.widget.WidgetSize
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * ويدجت الشاشة الرئيسية: لازم يقرأ نفس أرقام الرئيسية بالظبط
 * (المهام المفتوحة، صافي الشهر، أقرب موعد بما فيه وردية الشغل) ويتحدث لما البيانات تتغير.
 * التوقعات بتتحسب من نفس قاعدة البيانات عشان الاختبار ما يعتمدش على ترتيب التشغيل.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetSnapshotTest {

    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun applyWidget(): View = runBlocking {
        val views = MindyWidgetProvider.buildViews(context)
        val view = views.apply(context, null)
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).create().start().resume().visible().get()
        activity.setContentView(view)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(760, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(420, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, 760, 420)
        view
    }

    private fun applyWidgetOfSize(size: WidgetSize): View = runBlocking {
        val views = MindyWidgetProvider.buildViews(context, size)
        val view = views.apply(context, null)
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).create().start().resume().visible().get()
        activity.setContentView(view)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(760, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, 760, 500)
        view
    }

    private fun textOf(view: View, id: Int): String =
        (view.findViewById<TextView>(id))?.text?.toString() ?: ""

    @Test
    fun widgetReadsTheSameNumbersAsTheHomeScreen() {
        val container = MindyApp.instance.container
        val expected = runBlocking {
            val walletId = container.walletRepo.ensureDefaultWallet()
            container.financeRepo.saveTransaction(
                TransactionEntity(
                    type = FinanceRepository.INCOME, amount = 3200.0, category = "دخل",
                    date = System.currentTimeMillis(), walletId = walletId
                )
            )
            container.financeRepo.saveTransaction(
                TransactionEntity(
                    type = FinanceRepository.EXPENSE, amount = 1530.0, category = "مصروف",
                    date = System.currentTimeMillis(), walletId = walletId
                )
            )
            container.taskRepo.save(TaskEntity(title = "مهمة ويدجت"))
            val pending = container.taskRepo.observeAll().first().count { !it.isCompleted }
            val range = monthRange()
            val net = container.financeRepo.sum(FinanceRepository.INCOME, range.first, range.second) -
                container.financeRepo.sum(FinanceRepository.EXPENSE, range.first, range.second)
            val currency = container.settings.settings.first().currency
            pending to Money.format(net, currency)
        }

        val view = applyWidget()

        // المهام المفتوحة = نفس رقم «متبقية» في الرئيسية.
        assertEquals(expected.first.toString(), textOf(view, R.id.widget_tasks_value))
        // الرصيد = صافي الشهر (دخل − مصروف) مش رصيد المحفظة النقدية.
        assertEquals(expected.second, textOf(view, R.id.widget_balance_value))
    }

    @Test
    fun widgetShowsTheNextShiftFromTheJobSchedule() {
        val container = MindyApp.instance.container
        val jobName = runBlocking {
            val job = container.jobRepo.activeJobs().firstOrNull()
                ?: container.jobRepo.activeJobs().firstOrNull()
                ?: run {
                    container.jobRepo.save(JobEntity(name = "وظيفتي", dailyRate = 300.0))
                    container.jobRepo.activeJobs().first()
                }
            container.settings.setSelectedJobId(job.id)
            container.settings.setWorkEnabled(true)
            container.settings.setWorkDays("7,1,2,3,4,5,6")
            container.settings.setWorkHours(18 * 60, 23 * 60)
            job.name
        }
        val view = applyWidget()
        val next = textOf(view, R.id.widget_next)
        assertTrue("أقرب موعد لازم يعرض وردية الشغل مش «مفيش مواعيد»: $next", next.contains("شغل"))
        assertTrue("اسم الوظيفة لازم يظهر في أقرب موعد: $next", next.contains(jobName))
    }

    /** رسم ويدجت بمقاس خلية حقيقي (dp) وحفظ الصورة للمراجعة بالعين. */
    private fun renderWidget(size: WidgetSize, widthDp: Int, heightDp: Int, name: String): View = runBlocking {
        // مقاس خلية حقيقي على شاشة xhdpi (زي أغلب الأجهزة): الكثافة 2، فـ250dp = 500px.
        org.robolectric.RuntimeEnvironment.setQualifiers("ar-rEG-w411dp-h891dp-xhdpi")
        val views = MindyWidgetProvider.buildViews(context, size, 0, widthDp, heightDp)
        val view = views.apply(context, null)
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).create().start().resume().visible().get()
        activity.setContentView(view)
        val density = activity.resources.displayMetrics.density
        val w = (widthDp * density).toInt()
        val h = (heightDp * density).toInt()
        view.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, w, h)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.parseColor("#FF101014"))
        view.draw(canvas)
        val out = File("build/render").apply { mkdirs() }.resolve("mindy3-widget-$name.png")
        out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        view
    }

    @Test
    fun widgetSizesRenderAtRealHomeScreenCellSizes() {
        // مقاسات الخلايا الحقيقية: 2×1، 2×2، 4×1، 4×2، 4×4.
        renderWidget(WidgetSize.SMALL, 155, 73, "2x1")
        renderWidget(WidgetSize.SMALL, 110, 110, "2x2")
        renderWidget(WidgetSize.SMALL, 250, 73, "4x1")
        renderWidget(WidgetSize.MEDIUM, 250, 110, "4x2")
        renderWidget(WidgetSize.LARGE, 250, 250, "4x4")
        listOf("2x1", "2x2", "4x1", "4x2", "4x4").forEach { name ->
            assertTrue("رندر $name لازم يكون موجود", File("build/render/mindy3-widget-$name.png").length() > 0)
        }
    }

    @Test
    fun allThreeWidgetSizesShowRealNumbers() {
        val container = MindyApp.instance.container
        val expected = runBlocking {
            val tasks = container.taskRepo.all()
            val stats = com.mindy.app.util.Metrics.taskStats(tasks, System.currentTimeMillis(), com.mindy.app.util.Dates.startOfToday())
            val habits = container.habitRepo.allHabits()
            val logs = container.habitRepo.allLogs()
            val habitStats = com.mindy.app.util.Metrics.habitStats(habits, logs, com.mindy.app.util.Dates.epochDay())
            Triple(stats.percent, habitStats, stats.pending)
        }
        val small = applyWidgetOfSize(WidgetSize.SMALL)
        assertEquals("${expected.first}%", textOf(small, R.id.widget_percent))
        assertTrue("الصغير لازم يعرض أقرب موعد", textOf(small, R.id.widget_next).isNotEmpty())

        val medium = applyWidgetOfSize(WidgetSize.MEDIUM)
        assertEquals(expected.third.toString(), textOf(medium, R.id.widget_tasks_value))
        assertTrue("المتوسط لازم يعرض صافي الشهر", textOf(medium, R.id.widget_balance_value).isNotEmpty())

        val large = applyWidgetOfSize(WidgetSize.LARGE)
        assertEquals(
            "${expected.second.done}/${expected.second.total}",
            textOf(large, R.id.widget_habits_value)
        )
        val report = textOf(large, R.id.widget_report)
        assertTrue("التقرير لازم يقول أنجزت: $report", report.contains("أنجزت"))
        assertTrue("التقرير لازم يقول التزمت: $report", report.contains("التزمت"))
    }

    @Test
    fun widgetSizeIsPickedFromTheHomeScreenCellSize() {
        assertEquals(WidgetSize.SMALL, MindyWidgetProvider.sizeFor(120, 120))
        assertEquals(WidgetSize.MEDIUM, MindyWidgetProvider.sizeFor(250, 160))
        assertEquals(WidgetSize.LARGE, MindyWidgetProvider.sizeFor(320, 260))
    }

    @Test
    fun widgetUpdatesWhenDataChangesAndRenders() {
        val container = MindyApp.instance.container
        val before = textOf(applyWidget(), R.id.widget_tasks_value)
        runBlocking { container.taskRepo.save(TaskEntity(title = "مهمة جديدة للويدجت")) }
        val after = textOf(applyWidget(), R.id.widget_tasks_value)
        assertTrue("الودجت لازم يتغير بعد إضافة مهمة ($before → $after)", before != after)

        val view = applyWidget()
        val bitmap = Bitmap.createBitmap(760, 420, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.WHITE)
        view.draw(canvas)
        var lit = 0
        for (y in 0 until bitmap.height step 4) {
            for (x in 0 until bitmap.width step 4) {
                val pixel = bitmap.getPixel(x, y)
                // أي بكسل اتغيّر عن الخلفية البيضاء = حاجة اترسمت فعلًا.
                if (pixel != android.graphics.Color.WHITE) lit++
            }
        }
        assertTrue("الودجت لازم يرسم محتوى (lit=$lit)", lit > 100)
        val out = File("build/render").apply { mkdirs() }.resolve("mindy3-widget.png")
        out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
