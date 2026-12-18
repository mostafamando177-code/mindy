package com.mindy.app

import com.mindy.app.data.backup.BackupManager
import com.mindy.app.data.backup.BackupPayload
import com.mindy.app.data.backup.BackupSettings
import com.mindy.app.data.db.JobEntity
import com.mindy.app.data.prefs.WorkSchedule
import com.mindy.app.util.JobInputError
import com.mindy.app.util.validateJobInput
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * الحمايات الأربعة اللي كانت من غير تغطية: تنظيف ساعات الوظيفة عند الكتابة،
 * رفض شيفت بطول صفر في الإعدادات، استعادة بتتخطى الساعات المستحيلة وتكمّل الباقي،
 * وشاشة تعديل الشغل بترفض الإدخال الغلط بدل ما تحفظ قيمة افتراضية.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class HardeningGuardsTest {

    private val container get() = MindyApp.instance.container

    @Test
    fun jobWritesKeepTheOldHoursWhenTheNewShiftIsImpossible() = runBlocking {
        val id = container.jobRepo.save(
            JobEntity(
                name = "  المدرسة  ",
                workDays = "1,2,9,x,2",
                startMinute = 9 * 60,
                endMinute = 17 * 60
            )
        )
        val created = container.jobRepo.byId(id)!!
        assertEquals("الاسم بيتنضّف", "المدرسة", created.name)
        assertEquals("أيام الشغل بتتحصر في 1–7 وتتكرر مرة واحدة", "1,2", created.workDays)

        // محاولة تخزين وردية بطول صفر على وظيفة موجودة: الساعات القديمة بتفضل.
        container.jobRepo.save(created.copy(startMinute = 10 * 60, endMinute = 10 * 60))
        val afterBad = container.jobRepo.byId(id)!!
        assertEquals("البداية فضلت زي ما هي", 9 * 60, afterBad.startMinute)
        assertEquals("والنهاية كذلك", 17 * 60, afterBad.endMinute)

        // وظيفة جديدة بساعات مستحيلة: بتاخد الافتراضي بدل صفر.
        val newId = container.jobRepo.save(JobEntity(name = "المحل", startMinute = 0, endMinute = 0))
        val fresh = container.jobRepo.byId(newId)!!
        val defaults = WorkSchedule()
        assertEquals(defaults.startMinute, fresh.startMinute)
        assertEquals(defaults.endMinute, fresh.endMinute)
        assertTrue("الوردية الجديدة صالحة", WorkSchedule.isValidHours(fresh.startMinute, fresh.endMinute))
    }

    @Test
    fun settingsRefuseAZeroLengthShiftAndKeepTheOldOne() = runBlocking {
        container.settings.setWorkHours(10 * 60, 18 * 60)
        val before = container.settings.settings.first()
        assertEquals(10 * 60, before.workStartMinute)
        assertEquals(18 * 60, before.workEndMinute)

        // محاولة شيفت بطول صفر: مرفوضة، والقيم القديمة بتفضل.
        container.settings.setWorkHours(11 * 60, 11 * 60)
        val after = container.settings.settings.first()
        assertEquals("البداية ما اتغيّرتش", 10 * 60, after.workStartMinute)
        assertEquals("النهاية ما اتغيّرتش", 18 * 60, after.workEndMinute)

        // شيفت ليلي صالح لازم يعدّي.
        container.settings.setWorkHours(22 * 60, 6 * 60)
        val overnight = container.settings.settings.first()
        assertEquals(22 * 60, overnight.workStartMinute)
        assertEquals(6 * 60, overnight.workEndMinute)
    }

    @Test
    fun restoreSkipsImpossibleHoursButStillAppliesTheRest() = runBlocking {
        container.settings.setWorkHours(10 * 60, 18 * 60)
        container.settings.setCurrency("ج.م")

        // نسخة فيها ساعات مستحيلة وعملة مختلفة: العملة بتتطبّق والساعات بتتخطى.
        val payload = BackupPayload(
            settings = BackupSettings(
                currency = "USD",
                workStartMinute = 12 * 60,
                workEndMinute = 12 * 60
            )
        )
        val outcome = container.backup.restore(payload)
        assertTrue("الاستعادة كملت", outcome is BackupManager.RestoreOutcome.Complete)

        val after = container.settings.settings.first()
        assertEquals("العملة اتطبّقت", "USD", after.currency)
        assertEquals("الساعات المستحيلة اتخطّت", 10 * 60, after.workStartMinute)
        assertEquals(18 * 60, after.workEndMinute)
        assertTrue(WorkSchedule.isValidHours(after.workStartMinute, after.workEndMinute))
    }

    @Test
    fun theJobEditorRejectsBadInputInsteadOfDefaultingIt() {
        assertNull("إدخال سليم", validateJobInput(9, 17, 3, 250.0))
        assertEquals(JobInputError.START_HOUR, validateJobInput(null, 17, 3, 250.0))
        assertEquals(JobInputError.START_HOUR, validateJobInput(24, 17, 3, 250.0))
        assertEquals(JobInputError.END_HOUR, validateJobInput(9, null, 3, 250.0))
        assertEquals(JobInputError.SAME_HOURS, validateJobInput(9, 9, 3, 250.0))
        assertEquals(JobInputError.PAYDAY, validateJobInput(9, 17, 0, 250.0))
        assertEquals(JobInputError.PAYDAY, validateJobInput(9, 17, 32, 250.0))
        assertEquals(JobInputError.RATE, validateJobInput(9, 17, 3, null))
        assertEquals(JobInputError.RATE, validateJobInput(9, 17, 3, -1.0))
    }
}
