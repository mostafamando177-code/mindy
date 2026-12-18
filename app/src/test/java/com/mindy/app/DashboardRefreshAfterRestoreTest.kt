package com.mindy.app

import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.backup.BackupManager
import com.mindy.app.data.backup.BackupPayload
import com.mindy.app.data.db.Phase2Schema
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.ui.dashboard.DashboardViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * سبب «الرئيسية بتقول صفر والشغل بيقول ١٣»: الشاشة الرئيسية كانت بتقرأ الاستريك وأيام الحضور
 * مرة واحدة وقت إنشاء الـ ViewModel، فبعد استرجاع نسخة احتياطية وهي في الخلفية، الأرقام تفضل
 * على اللقطة القديمة. البيانات نفسها سليمة — الدليل إن شاشة الشغل بتحسب من نفس السجلات وبتطلع صح.
 *
 * الاختبار ده بيثبت الحالتين: اللقطة القديمة (قبل التحديث) والقراءة الجديدة بعد loadStreak().
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class DashboardRefreshAfterRestoreTest {

    private val container get() = MindyApp.instance.container

    @After
    fun cleanUp() = runBlocking {
        container.workRepo.clear()
        container.jobRepo.all().forEach { container.jobRepo.delete(it.id) }
    }

    private fun idle() {
        shadowOf(android.os.Looper.getMainLooper()).idle()
    }

    private fun settle(until: () -> Boolean) {
        repeat(100) {
            idle()
            if (until()) return
            Thread.sleep(40)
        }
        idle()
    }

    @Test
    fun dashboardStaysStaleAfterRestoreUntilItReloads() = runBlocking {
        // حالة نظيفة: مفيش وظائف ولا أيام
        container.workRepo.clear()
        container.jobRepo.all().forEach { container.jobRepo.delete(it.id) }

        val app = ApplicationProvider.getApplicationContext<MindyApp>()
        val viewModel = DashboardViewModel(app)
        settle { true }
        assertEquals("قبل أي بيانات: استريك صفر", 0, viewModel.streak.value)
        assertEquals("قبل أي بيانات: صفر أيام", 0, viewModel.workDays.value)

        // استرجاع نسخة فيها أيام حضور في الشهر الحالي (نفس شكل سطور 1.0.5: بلا وظيفة)
        // أيام حضور متتالية بتنتهي النهارده، عشان السلسلة تبقى أكبر من صفر فعلًا
        val today = LocalDate.now()
        val days = listOf(today, today.minusDays(1), today.minusDays(2))
        val payload = BackupPayload(
            workEntries = days.map { day ->
                WorkEntryEntity(
                    epochDay = day.toEpochDay(),
                    checkInMinute = 8 * 60,
                    checkOutMinute = 16 * 60,
                    dayRate = 200.0
                )
            }
        )
        assertEquals(BackupManager.RestoreOutcome.Complete, container.backup.restore(payload) { })
        settle { true }

        // اللقطة القديمة: نفس الـ ViewModel لسه بيقول صفر — ده العَرَض اللي المستخدم شافه
        assertEquals("الشاشة القديمة لسه على صفر", 0, viewModel.streak.value)
        assertEquals("الشاشة القديمة لسه صفر أيام", 0, viewModel.workDays.value)

        // نفس الـ ViewModel بعد إعادة القراءة (اللي بيعمله رجوع الشاشة للمقدمة)
        viewModel.loadStreak()
        settle { viewModel.workDays.value > 0 }
        assertTrue("بعد إعادة القراءة: أيام حضور ظاهرة", viewModel.workDays.value > 0)
        assertTrue("بعد إعادة القراءة: الاستريك بقى أكبر من صفر", viewModel.streak.value > 0)

        // ونفس السجلات بتدي نفس الرقم في شاشة الشغل (مصدر الحساب واحد)
        val job = container.jobRepo.all().firstOrNull { it.isActive } ?: container.jobRepo.all().first()
        assertEquals(
            "الأيام على الوظيفة المعروضة = عدد الأيام المستعادة",
            days.size,
            container.workRepo.all().count { it.jobId == job.id }
        )
        assertEquals("الوظيفة الافتراضية موجودة", Phase2Schema.DEFAULT_JOB_NAME, job.name)
    }
}
