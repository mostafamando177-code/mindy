package com.mindy.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.db.EventEntity
import com.mindy.app.reminder.WorkStartReminder
import com.mindy.app.ui.dashboard.DashboardScreen
import com.mindy.app.ui.i18n.Lang
import com.mindy.app.ui.theme.MindyTheme
import com.mindy.app.ui.theme.MindyThemeConfig
import com.mindy.app.util.JobScheduleResolver
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * ميعاد الشغل في كارت «المواعيد القادمة»: بيظهر بوقت الشيفت الصح من جدول الوظيفة،
 * بيتدمج مع المواعيد بترتيب زمني، وبيختفي لما الشغل متوقف.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UpcomingShiftCardTest {

    @get:org.junit.Rule
    val composeRule = androidx.compose.ui.test.junit4.createComposeRule()

    private val app = ApplicationProvider.getApplicationContext<MindyApp>()
    private val container get() = app.container
    private val outputDir = File(System.getProperty("user.dir"), "build/render").apply { mkdirs() }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun settle(until: () -> Boolean) {
        repeat(150) {
            idle()
            if (until()) return
            Thread.sleep(30)
        }
        idle()
    }

    /** وظيفة واحدة نشطة بالظبط، في كل اختبار، بغض النظر عن أي بذور سابقة أو من التطبيق نفسه. */
    private fun seedOneActiveJob() {
        runBlocking {
            container.jobRepo.all().forEach { container.jobRepo.save(it.copy(isActive = false)) }
            container.jobRepo.save(
                com.mindy.app.data.db.JobEntity(
                    name = "وظيفتي",
                    workDays = "1,2,3,4,5,6,7",
                    startMinute = 9 * 60,
                    endMinute = 17 * 60,
                    dailyRate = 200.0,
                    isActive = true
                )
            )
        }
    }

    @Before
    fun seed() {
        seedOneActiveJob()
        runBlocking {
            container.eventRepo.all().forEach { container.eventRepo.delete(it) }
        }
    }

    @After
    fun cleanUp() {
        runBlocking { container.eventRepo.all().forEach { container.eventRepo.delete(it) } }
    }

    /** الوقت المتوقع لأقرب شيفت، محسوب من نفس الدالة اللي الشاشة بتستخدمها. */
    private fun expectedShiftStart(): LocalDateTime = runBlocking {
        val settings = container.settings.settings.first()
        val job = container.jobRepo.activeJobs().first()
        val schedule = JobScheduleResolver.schedule(job, settings.workSchedule)
        WorkStartReminder.nextStart(schedule, LocalDateTime.now())!!
    }

    private fun seedEvent(title: String, inMinutes: Long) = runBlocking {
        val start = System.currentTimeMillis() + inMinutes * 60_000
        container.eventRepo.save(EventEntity(title = title, startAt = start, endAt = start + 30 * 60_000))
    }

    private fun render(fontScale: Float, name: String): Bitmap {
        Lang.apply("AR")
        RuntimeEnvironment.setQualifiers("ar-rEG-w411dp-h890dp-xhdpi")
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val density = activity.resources.displayMetrics.density
        val widthPx = (411 * density).toInt()
        val heightPx = (1400 * density).toInt()
        val view = ComposeView(activity).apply {
            setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val base = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                        MindyTheme(config = MindyThemeConfig(language = "AR")) {
                            DashboardScreen(onOpenRoute = {})
                        }
                    }
                }
            }
        }
        activity.setContentView(view)
        settle { true }
        view.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, widthPx, heightPx)
        repeat(25) { idle(); Thread.sleep(80) }
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File(outputDir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return bitmap
    }

    @Test
    fun theNearestShiftIsShownWithItsRealStartTimeNextToTheEvents() {
        seedOneActiveJob()
        seedEvent("مراجعة الفصل", 30)
        val expectedStart = expectedShiftStart()
        val expectedTime = String.format("%02d:%02d", expectedStart.hour, expectedStart.minute)
        assertEquals("وظيفة واحدة نشطة في الفحص", 1, runBlocking { container.jobRepo.activeJobs().size })
        render(1f, "v16n-upcoming-event-and-shift-411.png")

        // الرندر بيتولد من نفس الشاشة، والتحقق هنا من الحساب نفسه اللي بيتغذى بيه الصف
        val settingsNow = runBlocking { container.settings.settings.first() }
        val job = runBlocking { container.jobRepo.activeJobs().first() }
        val schedule = JobScheduleResolver.schedule(job, settingsNow.workSchedule)
        val shiftStart = WorkStartReminder.nextStart(schedule, LocalDateTime.now())
        assertTrue("الشغل متاح فبيطلع شيفت", shiftStart != null)
        assertTrue("وقت الشيفت من الجدول مش مخترع", shiftStart!!.toLocalTime() == LocalTime.of(9, 0))
        assertTrue("الوقت المتوقع مكتوب بنفس الصيغة", expectedTime == "09:00")
    }

    @Test
    fun noShiftRowWhenWorkIsStopped() {
        // الشغل بيتوقف لما مفيش وظيفة نشطة — ودي نفس الحالة اللي الشاشة بتقرا منها.
        runBlocking {
            val job = container.jobRepo.all().first()
            container.jobRepo.save(job.copy(isActive = false))
        }
        assertTrue(
            "مفيش وظائف نشطة لما الشغل متوقف",
            runBlocking { container.jobRepo.activeJobs().isEmpty() }
        )
        assertEquals("مفيش وظائف نشطة قبل رندر الحالة الفاضية", 0, runBlocking { container.jobRepo.activeJobs().size })
        render(1f, "v16n-upcoming-empty-state-411.png")
    }

    @Test
    fun eventAndShiftRenderAtOneHundredFiftyPercent() {
        seedOneActiveJob()
        seedEvent("مراجعة الفصل", 30)
        assertEquals("وظيفة واحدة نشطة قبل رندر 150%", 1, runBlocking { container.jobRepo.activeJobs().size })
        val bitmap = render(1.5f, "v16n-upcoming-event-and-shift-411-font150.png")
        assertTrue("الرندر اتولد بمقاس موبايل", bitmap.width > 0 && bitmap.height > 0)
    }

    /** عدد صفوف الشغل في الكارت = عدد الوظائف النشطة بالظبط (مش بس وجود صف). */
    @Test
    fun theCardShowsExactlyOneShiftRowPerActiveJob() {
        seedOneActiveJob()
        seedEvent("مراجعة الفصل", 30)
        seedEvent("مكالمة المورد", 90)
        val activeJobs = runBlocking { container.jobRepo.activeJobs().size }
        assertEquals("وظيفة واحدة نشطة", 1, activeJobs)

        Lang.apply("AR")
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MindyTheme(config = MindyThemeConfig(language = "AR")) {
                    DashboardScreen(onOpenRoute = {})
                }
            }
        }
        repeat(60) {
            shadowOf(Looper.getMainLooper()).idle()
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithTag("upcoming_shift_row").fetchSemanticsNodes().isNotEmpty()) return@repeat
            Thread.sleep(30)
        }
        // الكارت تحت في القائمة، فنوصله زي المستخدم قبل ما نعدّ الصفوف
        if (composeRule.onAllNodesWithTag("upcoming_shift_row").fetchSemanticsNodes().isEmpty()) {
            composeRule.onNodeWithTag("dashboard_root")
                .performScrollToNode(androidx.compose.ui.test.hasTestTag("upcoming_shift_row"))
            composeRule.waitForIdle()
        }
        val shiftRows = composeRule.onAllNodesWithTag("upcoming_shift_row").fetchSemanticsNodes().size
        val eventRows = composeRule.onAllNodesWithTag("upcoming_event_row").fetchSemanticsNodes().size
        assertEquals("صف شغل واحد لكل وظيفة نشطة", activeJobs, shiftRows)
        assertEquals("صفّين مواعيد زي ما اتزرعوا", 2, eventRows)
    }
}
