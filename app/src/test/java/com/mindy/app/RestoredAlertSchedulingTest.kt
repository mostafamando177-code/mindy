package com.mindy.app

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.backup.BackupManager
import com.mindy.app.data.backup.BackupPayload
import com.mindy.app.data.db.EventEntity
import com.mindy.app.data.db.HabitEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.reminder.Notifier
import com.mindy.app.reminder.ReminderRearm
import com.mindy.app.reminder.ReminderScheduler
import com.mindy.app.reminder.WorkStartReminder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/**
 * يتحقق من جدولة المنبّهات فعليًا في طابور النظام (Robolectric)، لا من استدعاء الدالة فقط.
 * ده يغطي إعادة الجدولة بعد استعادة نسخة احتياطية، ومنع تكرار نفس المنبّه،
 * وإن مهام/مواعيد/عادات مختلفة ما تتلخبطش في بعض حتى لو رقمها واحد.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class RestoredAlertSchedulingTest {

    private lateinit var context: Context
    private lateinit var container: AppContainer
    private lateinit var alarms: ShadowAlarmManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        container = MindyApp.instance.container
        container.reminders.registry.clear()
        alarms = shadowOf(context.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
    }

    private fun kindsScheduled(): List<String> = alarms.scheduledAlarms.mapNotNull { alarm ->
        shadowOf(alarm.operation).savedIntent?.getStringExtra(ReminderScheduler.EXTRA_KIND)
    }

    private fun triggerFor(kind: String): Long? = alarms.scheduledAlarms.firstOrNull { alarm ->
        shadowOf(alarm.operation).savedIntent?.getStringExtra(ReminderScheduler.EXTRA_KIND) == kind
    }?.triggerAtTime

    /**
     * ميعاد الشغل هنا نسبي (بعد ٣ ساعات من دلوقتي) مش ٩:٠٠ ثابتة،
     * عشان الاختبار ما يبقاش بيتوقف على الساعة اللي بيتشغل فيها.
     */
    private suspend fun workSettings(alertsOn: Boolean, lead: Int) {
        val s = container.settings
        val startMinute = ((LocalDateTime.now().hour + 3) % 24) * 60
        s.setWorkEnabled(true)
        s.setWorkDays("1,2,3,4,5,6,7")
        s.setWorkHours(startMinute, (startMinute + 8 * 60) % (24 * 60))
        s.setWorkAlertBefore(alertsOn)
        s.setWorkAlertAtStart(alertsOn)
        s.setWorkAlertLeadMinutes(lead)
    }

    @Test
    fun restoreRearmsWorkAlertsWithTheRestoredLeadTime() = runBlocking {
        workSettings(alertsOn = true, lead = 45)

        ReminderRearm.afterRestore(container)

        val kinds = kindsScheduled()
        assertTrue("تنبيه قبل الشغل لازم يتجدول", kinds.contains(WorkStartReminder.KIND_WORK_BEFORE))
        assertTrue("تنبيه ميعاد الشغل لازم يتجدول", kinds.contains(WorkStartReminder.KIND_WORK_AT))

        val before = triggerFor(WorkStartReminder.KIND_WORK_BEFORE)!!
        val at = triggerFor(WorkStartReminder.KIND_WORK_AT)!!
        assertEquals(
            "الفارق بين التنبيهين لازم يساوي المدة المستعادة",
            TimeUnit.MINUTES.toMillis(45), at - before
        )
    }

    @Test
    fun restoredSwitchesTurnedOffRemoveTheAlerts() = runBlocking {
        workSettings(alertsOn = true, lead = 30)
        ReminderRearm.afterRestore(container)
        assertTrue(kindsScheduled().contains(WorkStartReminder.KIND_WORK_BEFORE))

        workSettings(alertsOn = false, lead = 30)
        ReminderRearm.afterRestore(container)

        val kinds = kindsScheduled()
        assertFalse("التنبيه لازم يتلغي بعد الاستعادة بإيقافه", kinds.contains(WorkStartReminder.KIND_WORK_BEFORE))
        assertFalse("تنبيه الميعاد لازم يتلغي بعد الاستعادة بإيقافه", kinds.contains(WorkStartReminder.KIND_WORK_AT))
    }

    /**
     * لو الاستعادة بدّلت السجلات وضاعت خريطة الهوية والمنبّه لسه في طابور النظام،
     * الإلغاء بالهوية لوحده مش بيلاقيه. الإلغاء بالكود الثابت بتاع الوظيفة لازم يشيله،
     * وإلا تنبيه ميعاد الشغل بيفضل شغّال بعد ما المستخدم قفل التنبيهات.
     */
    @Test
    fun aLostIdentityMappingCannotLeaveAWorkAlertBehind() = runBlocking {
        workSettings(alertsOn = true, lead = 30)
        val jobId = container.jobRepo.activeJobs().firstOrNull()?.id ?: container.jobRepo.ensureDefaultJob()

        WorkStartReminder.armAll(container)
        assertTrue("تنبيه الميعاد اتسجل", kindsScheduled().contains(WorkStartReminder.KIND_WORK_AT))

        container.reminders.registry.forget(ReminderScheduler.workAtIdentity(jobId))

        workSettings(alertsOn = false, lead = 30)
        ReminderRearm.afterRestore(container)

        assertFalse(
            "منبّه الميعاد لازم يتلغي حتى لو خريطة الهوية ضاعت",
            kindsScheduled().contains(WorkStartReminder.KIND_WORK_AT)
        )
        assertFalse(
            "ومنبه قبل الميعاد كمان",
            kindsScheduled().contains(WorkStartReminder.KIND_WORK_BEFORE)
        )
    }

    /** الاستعادة بتستبدل السجلات، فتذكيرات المهام والمواعيد والعادات لازم تتجدول هي كمان. */
    @Test
    fun restoreRearmsTaskEventAndHabitReminders() = runBlocking {
        val now = System.currentTimeMillis()
        container.taskRepo.save(
            TaskEntity(
                title = "مهمة بعد الاستعادة",
                dueAt = now + TimeUnit.HOURS.toMillis(3),
                remindMinutes = 10
            )
        )
        container.eventRepo.save(
            EventEntity(
                title = "موعد بعد الاستعادة",
                startAt = now + TimeUnit.HOURS.toMillis(4),
                endAt = now + TimeUnit.HOURS.toMillis(5),
                remindMinutes = 15
            )
        )
        container.habitRepo.saveHabit(
            HabitEntity(
                name = "عادة بعد الاستعادة",
                reminderHour = (LocalDateTime.now().hour + 1) % 24,
                reminderMinute = 0
            )
        )

        ReminderRearm.afterRestore(container)

        val kinds = kindsScheduled()
        assertTrue("تذكير المهمة لازم يتجدول بعد الاستعادة", kinds.contains(ReminderScheduler.KIND_TASK))
        assertTrue("تذكير الموعد لازم يتجدول بعد الاستعادة", kinds.contains(ReminderScheduler.KIND_EVENT))
        assertTrue("تذكير العادة لازم يتجدول بعد الاستعادة", kinds.contains(ReminderScheduler.KIND_HABIT))
    }

    /** نفس الرقم في مهمة وموعد وعادة = تلات منبّهات منفصلة، مش واحد بيغطي التاني. */
    @Test
    fun taskEventAndHabitWithTheSameNumberStayDistinct() {
        val at = System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(30)
        val id = 5L
        container.reminders.schedule(
            at, ReminderScheduler.taskRequestCode(id), "مهمة", "نص",
            Notifier.CHANNEL_REMINDERS, ReminderScheduler.KIND_TASK
        )
        container.reminders.schedule(
            at, ReminderScheduler.eventRequestCode(id), "موعد", "نص",
            Notifier.CHANNEL_REMINDERS, ReminderScheduler.KIND_EVENT
        )
        container.reminders.scheduleDailyHabit(at, id, "عادة", 9, 0)

        val kinds = kindsScheduled()
        assertEquals("تذكير المهمة مرة واحدة", 1, kinds.count { it == ReminderScheduler.KIND_TASK })
        assertEquals("تذكير الموعد مرة واحدة", 1, kinds.count { it == ReminderScheduler.KIND_EVENT })
        assertEquals("تذكير العادة مرة واحدة", 1, kinds.count { it == ReminderScheduler.KIND_HABIT })
        assertTrue(
            "أرقام الطلب لازم تختلف بين الأنواع",
            ReminderScheduler.taskRequestCode(id) != ReminderScheduler.eventRequestCode(id) &&
                ReminderScheduler.eventRequestCode(id) != ReminderScheduler.habitRequestCode(id)
        )
    }

    @Test
    fun schedulingTheSameReminderTwiceKeepsOneAlarm() {
        val at = System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(10)
        val code = 1_000_777
        container.reminders.schedule(at, code, "مهمة", "نص", Notifier.CHANNEL_REMINDERS, ReminderScheduler.KIND_TASK)
        container.reminders.schedule(at + 60_000, code, "مهمة", "نص", Notifier.CHANNEL_REMINDERS, ReminderScheduler.KIND_TASK)

        val taskAlarms = kindsScheduled().count { it == ReminderScheduler.KIND_TASK }
        assertEquals("نفس المنبّه يتحدّث مكانه ولا يتكرر", 1, taskAlarms)
    }

    /** المسار الحقيقي: استعادة من BackupManager ثم إعادة الجدولة، ثم استعادة تشيل السجل. */
    @Test
    fun restoreArmsTheBackupsRemindersAndCancelsOnesTheNextBackupDropped() = runBlocking {
        val now = System.currentTimeMillis()
        val withTask = BackupPayload(
            tasks = listOf(
                TaskEntity(id = 11, title = "مهمة من النسخة", dueAt = now + TimeUnit.HOURS.toMillis(3), remindMinutes = 5)
            ),
            events = listOf(
                EventEntity(
                    id = 21, title = "موعد من النسخة",
                    startAt = now + TimeUnit.HOURS.toMillis(4), endAt = now + TimeUnit.HOURS.toMillis(5),
                    remindMinutes = 15
                )
            )
        )
        assertEquals(BackupManager.RestoreOutcome.Complete, container.backup.restore(withTask))
        ReminderRearm.afterRestore(container)

        var kinds = kindsScheduled()
        assertTrue("تذكير مهمة النسخة لازم يتجدول", kinds.contains(ReminderScheduler.KIND_TASK))
        assertTrue("تذكير موعد النسخة لازم يتجدول", kinds.contains(ReminderScheduler.KIND_EVENT))

        // نسخة تانية مفيهاش المهمة ولا الموعد
        assertEquals(BackupManager.RestoreOutcome.Complete, container.backup.restore(BackupPayload()))
        ReminderRearm.afterRestore(container)

        kinds = kindsScheduled()
        assertFalse("منبّه مهمة اتشالت بالاستعادة لازم يتلغي", kinds.contains(ReminderScheduler.KIND_TASK))
        assertFalse("منبّه موعد اتشال بالاستعادة لازم يتلغي", kinds.contains(ReminderScheduler.KIND_EVENT))
    }

    /** منبّه ميعاده بقى في الماضي لازم يتلغي، مايفضلش في الطابور على وقته القديم. */
    @Test
    fun reminderMovedIntoThePastIsCancelledInsteadOfStayingQueued() = runBlocking {
        val now = System.currentTimeMillis()
        val task = TaskEntity(id = 31, title = "مهمة", dueAt = now + TimeUnit.HOURS.toMillis(2), remindMinutes = 10)
        container.reminders.armTask(task)
        assertTrue(kindsScheduled().contains(ReminderScheduler.KIND_TASK))

        container.reminders.armTask(task.copy(dueAt = now - TimeUnit.MINUTES.toMillis(5)))
        assertFalse(
            "منبّه ميعاده عدّى لازم يتلغي",
            kindsScheduled().contains(ReminderScheduler.KIND_TASK)
        )
    }

    /** تغيير ميعاد نفس المهمة يحدّث المنبّه مكانه، مايعملش نسخة تانية. */
    @Test
    fun changingATasksDueTimeUpdatesOneAlarmInsteadOfStacking() = runBlocking {
        val now = System.currentTimeMillis()
        val task = TaskEntity(id = 41, title = "مهمة", dueAt = now + TimeUnit.HOURS.toMillis(2), remindMinutes = 10)
        container.reminders.armTask(task)
        val first = triggerFor(ReminderScheduler.KIND_TASK)!!

        container.reminders.armTask(task.copy(dueAt = now + TimeUnit.HOURS.toMillis(5)))
        assertEquals(
            "منبّه واحد للمهمة بعد تغيير الميعاد",
            1, kindsScheduled().count { it == ReminderScheduler.KIND_TASK }
        )
        assertNotEquals("الميعاد الجديد هو المطبّق", first, triggerFor(ReminderScheduler.KIND_TASK))
    }

    /** مهمتان رقمهم بيفرق ١٠٠٠٠٠ مايتلخبطوش في نفس رقم الطلب. */
    @Test
    fun tasksWhoseIdsDifferByOneHundredThousandGetSeparateAlarms() = runBlocking {
        val now = System.currentTimeMillis()
        val first = TaskEntity(id = 5, title = "مهمة أ", dueAt = now + TimeUnit.HOURS.toMillis(1), remindMinutes = 0)
        val second = TaskEntity(id = 100_005, title = "مهمة ب", dueAt = now + TimeUnit.HOURS.toMillis(2), remindMinutes = 0)
        assertEquals(
            "الرقم المفضّل بيتكرر بالفعل",
            ReminderScheduler.taskRequestCode(first.id), ReminderScheduler.taskRequestCode(second.id)
        )

        container.reminders.armTask(first)
        container.reminders.armTask(second)

        // نقيّد العد على منبّهات المهام فقط: تنبيهات الشغل والقبض قد تكون مجدولة
        // من اختبار آخر في نفس الفئة، وعدّها هنا كان يجعل الاختبار يعتمد على ترتيب التشغيل.
        val ids = alarms.scheduledAlarms.mapNotNull { alarm ->
            val intent = shadowOf(alarm.operation).savedIntent ?: return@mapNotNull null
            if (intent.getStringExtra(ReminderScheduler.EXTRA_KIND) != ReminderScheduler.KIND_TASK) null
            else intent.getIntExtra(ReminderScheduler.EXTRA_ID, 0)
        }
        assertEquals("منبّهين منفصلين", 2, kindsScheduled().count { it == ReminderScheduler.KIND_TASK })
        assertEquals("رقمين طلب مختلفين", 2, ids.distinct().size)
    }
}
