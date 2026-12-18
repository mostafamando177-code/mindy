package com.mindy.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import com.mindy.app.data.db.JobEntity
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.data.prefs.WorkSchedule
import com.mindy.app.ui.dashboard.DashboardScreen
import com.mindy.app.ui.i18n.Lang
import com.mindy.app.ui.theme.MindyTheme
import com.mindy.app.ui.theme.MindyThemeConfig
import com.mindy.app.util.JobScheduleResolver
import com.mindy.app.util.WorkPay
import android.os.Looper
import kotlinx.coroutines.runBlocking
import org.robolectric.Shadows.shadowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * فحص متسق من مصدر واحد لسلسلة الشغل: البذرة بتزرع **أيام العمل الفعلية** حسب جدول
 * الوظيفة (الأحد–الخميس)، مش 13 يوم تقويمي. الرقم المتوقع بيتحسب من نفس الدالة
 * اللي الشاشتين بتستدعيها (WorkPay.streakForJob)، وبعدها بنتأكد إن الرئيسية
 * بترسم نفس العدد لهب مرقم.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class StreakFlameCountTest {

    @get:Rule
    val compose = createComposeRule()

    private val container get() = MindyApp.instance.container
    private val workDayNumbers = setOf(7, 1, 2, 3, 4) // الأحد–الخميس

    private var jobId: Long = 0L
    private lateinit var job: JobEntity

    @Before
    fun seedActualWorkDays() {
        runBlocking {
            container.workRepo.clear()
            // نفس الوظيفة اللي الرئيسية بتعرضها: أول وظيفة نشطة (الافتراضية)، مش وظيفة زيادة
            // عشان ما نختبرش وظيفة مش معروضة.
            if (container.jobRepo.activeJobs().isEmpty()) container.jobRepo.ensureDefaultJob()
            val base = container.jobRepo.activeJobs().first()
            jobId = base.id
            container.jobRepo.save(
                base.copy(
                    workDays = "7,1,2,3,4",
                    startMinute = 7 * 60,
                    endMinute = 15 * 60,
                    dailyRate = 200.0
                )
            )
            job = container.jobRepo.activeJobs().first { it.id == jobId }

            // 13 يوم عمل فعلي (نقفز الجمعة والسبت) بتنتهي النهارده.
            var day = LocalDate.now()
            var seeded = 0
            while (seeded < 13) {
                if (day.dayOfWeek.value in workDayNumbers) {
                    container.workRepo.save(
                        WorkEntryEntity(
                            epochDay = day.toEpochDay(),
                            checkInMinute = 7 * 60,
                            checkOutMinute = 15 * 60,
                            dayRate = 200.0,
                            jobId = jobId
                        )
                    )
                    seeded++
                }
                day = day.minusDays(1)
            }
        }
    }

    @Test
    fun dashboardDrawsOneNumberedFlamePerWorkStreakDay() {
        val (expected, diag) = runBlocking {
            val active = container.jobRepo.activeJobs()
            val first = active.firstOrNull()
            val entries = container.workRepo.all()
            val schedule = JobScheduleResolver.schedule(first, WorkSchedule(enabled = true, days = workDayNumbers))
            val value = if (first == null) -1 else WorkPay.streakForJob(entries, first.id, schedule, LocalDate.now())
            value to "activeJobs=${active.map { it.id to it.name }} entries=${entries.size} entryJobs=${entries.map { it.jobId }.distinct()} scheduleDays=${schedule.days} enabled=${schedule.enabled} seededJob=$jobId"
        }
        println("DIAG: $diag")
        assertEquals("البذرة لازم تطلع 13 يوم عمل متتابع — $diag", 13, expected)

        Lang.apply("AR")
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MindyTheme(config = MindyThemeConfig(language = "AR")) { DashboardScreen(onOpenRoute = {}) }
            }
        }
        // الكارت بيتملي من coroutine على الـ main looper، فبننتظر لحد ما اللهب يتكوّن
        var settled = 0
        repeat(80) {
            shadowOf(Looper.getMainLooper()).idle()
            compose.waitForIdle()
            if (compose.onAllNodesWithTag("streak_flame").fetchSemanticsNodes().isNotEmpty()) return@repeat
            settled++
            Thread.sleep(30)
        }

        // الكارت ممكن يكون تحت في القائمة — نوصله زي المستخدم
        val listTag = compose.onAllNodesWithTag("dashboard_root").fetchSemanticsNodes()
        if (listTag.isNotEmpty()) {
            compose.onNodeWithTag("dashboard_root").performScrollToNode(hasTestTag("streak_flame"))
            compose.waitForIdle()
        }

        val flames = compose.onAllNodesWithTag("streak_flame").fetchSemanticsNodes().size
        val numbers = compose.onAllNodesWithTag("streak_flame_day").fetchSemanticsNodes()
            .mapNotNull { it.config.getOrNull(SemanticsProperties.Text)?.joinToString("") { t -> t.text } }

        // النار بقت مكان علامة الصح على صف التواريخ نفسه: عددها = أيام الحضور في الصف،
        // مش عدد السلسلة. السلسلة (13) بتفضل في الرقم الكبير وفي سطر «N يوم حضور متتابع».
        val row = runBlocking {
            com.mindy.app.util.DashboardCharts.lastTenDays(
                container.workRepo.all(),
                jobId,
                LocalDate.now()
            )
        }
        val presentInRow = row.count { it.state == com.mindy.app.util.DashboardCharts.DayState.PRESENT }
        assertEquals("عدد النار = أيام الحضور في صف التواريخ", presentInRow, flames)
        assertEquals("كل نار ليها تاريخ يومها تحتها", presentInRow, numbers.size)
        val expectedNumbers = row.filter { it.state == com.mindy.app.util.DashboardCharts.DayState.PRESENT }
            .map { java.time.LocalDate.ofEpochDay(it.epochDay).dayOfMonth.toString() }
        assertEquals("أرقام الأيام تحت النار هي تواريخ الأيام نفسها", expectedNumbers, numbers)
        compose.onNodeWithText(expected.toString(), useUnmergedTree = true)
    }

    /** مفيش حضور = مفيش أي عقدة نار في صف التواريخ، والرموز بتفضل رموز. */
    @Test
    fun noAttendanceMeansNoFlamesOnTheDateRow() {
        runBlocking {
            container.workRepo.clear()
        }
        Lang.apply("AR")
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MindyTheme(config = MindyThemeConfig(language = "AR")) { DashboardScreen(onOpenRoute = {}) }
            }
        }
        repeat(40) {
            shadowOf(Looper.getMainLooper()).idle()
            compose.waitForIdle()
            Thread.sleep(30)
        }
        assertEquals("مفيش نار من غير حضور", 0, compose.onAllNodesWithTag("streak_flame").fetchSemanticsNodes().size)
    }
}
