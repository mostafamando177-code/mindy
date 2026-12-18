package com.mindy.app

import android.app.AlarmManager
import com.mindy.app.data.db.JobEntity
import com.mindy.app.reminder.ReminderScheduler
import com.mindy.app.reminder.WorkPayReminder
import com.mindy.app.reminder.WorkStartReminder
import com.mindy.app.util.WorkPay
import com.mindy.app.util.JobScheduleResolver
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalTime
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * منبّهات لكل وظيفة على حدة: وظيفتان مستقلتان، لكل واحدة هويات بداية وقبل البداية ويوم قبض،
 * والتعديل والأرشفة والحذف والاستعادة بيمسّوا وظيفة واحدة بس.
 *
 * مهم لأي حالة جديدة هنا: الكلاس ده بيتشارك نفس قاعدة البيانات ونفس سجل الهويات بين الاختبارات،
 * فأي حالة بتستخدم نفس دقايق البداية ونفس يوم القبض بتاعة حالة تانية بتتصادم معاها
 * والنتيجة تبان كأنها عيب في التطبيق. كل حالة بتاخد دقايق بداية ويوم قبض مختلفين،
 * والاختبار بيمسح الوظائف والهويات في الأول عشان ما يورّثش أثر.
 *
 * التنبيهات الفيزيائية (ظهور الإشعار على الجهاز) مش ممكن إثباتها من غير جهاز؛
 * اللي بنثبته هنا: الهوية المحفوظة، ووقت المنبّه المسجّل في AlarmManager.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class WorkPerJobAlarmQueueTest {

    private val container get() = MindyApp.instance.container
    private val registry get() = container.reminders.registry

    private fun alarmManager(): AlarmManager =
        container.appContext.getSystemService(AlarmManager::class.java)

    private fun triggers(): List<Long> =
        shadowOf(alarmManager()).scheduledAlarms.map { it.triggerAtTime }

    private fun startOf(job: JobEntity): LocalDateTime? {
        val settings = runBlocking { container.settings.settings.first() }
        val schedule = JobScheduleResolver.schedule(job, settings.workSchedule)
        return WorkStartReminder.nextStart(schedule, LocalDateTime.now())
    }

    private fun millis(at: LocalDateTime): Long =
        at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /**
     * عزل الحالة: الكلاس ده بيتشارك نفس القاعدة ونفس سجل الهويات ونفس AlarmManager مع باقي
     * الاختبارات في نفس الـ JVM. أي هوية أو منبّه متبقي من اختبار تاني كان بيخلّي العدّ يطلع
     * أكتر من واحد ويبان كأنه عيب في التطبيق. فبنمسح كل الهويات والمنبّهات في الأول والآخر،
     * من غير أي تغيير في منطق المنتج.
     */
    private suspend fun resetAlarmState() {
        registry.identities().toList().forEach { container.reminders.cancelIdentity(it) }
        shadowOf(alarmManager()).scheduledAlarms.toList().forEach { alarm ->
            alarm.operation?.let { pending ->
                runCatching { pending.cancel() }
            }
        }
        container.settings.setPayNotifiedDay(-1L)
    }

    @Before
    fun setUp() = runBlocking {
        resetAlarmState()
        container.settings.setWorkEnabled(true)
        container.settings.setWorkDays("1,2,3,4,5,6,7")
        container.settings.setWorkAlertBefore(true)
        container.settings.setWorkAlertAtStart(true)
        container.settings.setWorkAlertLeadMinutes(30)
        container.settings.setPaydayDay(3)
        container.jobRepo.all().forEach { container.jobRepo.delete(it.id) }
    }

    @After
    fun tearDown() = runBlocking {
        resetAlarmState()
        container.jobRepo.all().forEach { container.jobRepo.delete(it.id) }
    }

    private fun newJob(name: String, startMinute: Int, payday: Int): Long = runBlocking {
        container.jobRepo.save(
            JobEntity(
                name = name,
                dailyRate = 300.0,
                workDays = "1,2,3,4,5,6,7",
                startMinute = startMinute,
                endMinute = (startMinute + 480) % (24 * 60),
                paydayDay = payday,
                isActive = true,
                usesDefaultName = false
            )
        )
    }

    private fun minutesFromNow(hours: Int): Int {
        val now = LocalDateTime.now()
        return ((now.hour * 60 + now.minute) + hours * 60) % (24 * 60)
    }

    @Test
    fun twoIndependentJobsGetTheirOwnThreeIdentities() = runBlocking {
        val school = newJob("المدرسة", minutesFromNow(2), 2)
        val shop = newJob("المحل", minutesFromNow(3), 3)

        WorkStartReminder.armAll(container)
        WorkPayReminder.armAll(container)

        val identities = registry.identities()
        listOf(
            ReminderScheduler.workBeforeIdentity(school),
            ReminderScheduler.workAtIdentity(school),
            ReminderScheduler.paydayIdentity(school),
            ReminderScheduler.workBeforeIdentity(shop),
            ReminderScheduler.workAtIdentity(shop),
            ReminderScheduler.paydayIdentity(shop)
        ).forEach { assertTrue("هوية ناقصة: $it", it in identities) }

        assertEquals(
            "كل وظيفة ليها كود مختلف",
            6,
            setOf(
                ReminderScheduler.workBeforeCode(school),
                ReminderScheduler.workAtCode(school),
                ReminderScheduler.paydayCode(school),
                ReminderScheduler.workBeforeCode(shop),
                ReminderScheduler.workAtCode(shop),
                ReminderScheduler.paydayCode(shop)
            ).size
        )

        val schoolStart = startOf(container.jobRepo.byId(school)!!)!!
        val shopStart = startOf(container.jobRepo.byId(shop)!!)!!
        val alarms = triggers()
        assertTrue("منبّه بداية المدرسة", alarms.contains(millis(schoolStart)))
        assertTrue("منبّه بداية المحل", alarms.contains(millis(shopStart)))
        assertTrue("منبّه قبل بداية المدرسة", alarms.contains(millis(WorkStartReminder.beforeTime(schoolStart))))
        assertTrue("منبّه قبل بداية المحل", alarms.contains(millis(WorkStartReminder.beforeTime(shopStart))))
    }

    @Test
    fun editingOneJobReschedulesOnlyThatJob() = runBlocking {
        val school = newJob("المدرسة", minutesFromNow(4), 4)
        val shop = newJob("المحل", minutesFromNow(5), 5)
        WorkStartReminder.armAll(container)
        val schoolStartBefore = startOf(container.jobRepo.byId(school)!!)!!
        val shopStartBefore = startOf(container.jobRepo.byId(shop)!!)!!
        assertTrue(triggers().contains(millis(shopStartBefore)))

        val shopJob = container.jobRepo.byId(shop)!!
        container.jobRepo.save(shopJob.copy(startMinute = minutesFromNow(6)))
        WorkStartReminder.armAll(container)

        val schoolNow = startOf(container.jobRepo.byId(school)!!)!!
        val shopNow = startOf(container.jobRepo.byId(shop)!!)!!
        assertEquals("المدرسة ما اتغيّرتش", schoolStartBefore, schoolNow)
        assertTrue("المحل اتحرك", shopNow != shopStartBefore)

        val alarms = triggers()
        assertTrue("منبّه المدرسة زي ما هو", alarms.contains(millis(schoolNow)))
        assertTrue("منبّه المحل على الوقت الجديد", alarms.contains(millis(shopNow)))
        assertFalse("مفيش منبّه على الوقت القديم للمحل", alarms.contains(millis(shopStartBefore)))
    }

    @Test
    fun archivingAJobCancelsOnlyItsIdentities() = runBlocking {
        val school = newJob("المدرسة", minutesFromNow(7), 6)
        val shop = newJob("المحل", minutesFromNow(8), 7)
        WorkStartReminder.armAll(container)
        WorkPayReminder.armAll(container)

        val shopJob = container.jobRepo.byId(shop)!!
        container.jobRepo.save(shopJob.copy(isActive = false))
        WorkStartReminder.armAll(container)
        WorkPayReminder.armAll(container)

        val identities = registry.identities()
        assertFalse(ReminderScheduler.workBeforeIdentity(shop) in identities)
        assertFalse(ReminderScheduler.workAtIdentity(shop) in identities)
        assertFalse("منبّه القبض بيتلغي كمان", ReminderScheduler.paydayIdentity(shop) in identities)
        assertTrue("المدرسة لسه موجودة", ReminderScheduler.workAtIdentity(school) in identities)
        assertTrue(ReminderScheduler.paydayIdentity(school) in identities)
        assertEquals("وظيفة واحدة نشطة", 1, container.jobRepo.activeJobs().size)
    }

    @Test
    fun deletingAJobRemovesItsIdentitiesAndKeepsTheOtherJobWorking() = runBlocking {
        val school = newJob("المدرسة", minutesFromNow(9), 8)
        val shop = newJob("المحل", minutesFromNow(10), 9)
        WorkStartReminder.armAll(container)

        container.jobRepo.delete(shop)
        WorkStartReminder.armAll(container)

        val identities = registry.identities()
        assertFalse(ReminderScheduler.workAtIdentity(shop) in identities)
        assertTrue(ReminderScheduler.workAtIdentity(school) in identities)
        val schoolStart = startOf(container.jobRepo.byId(school)!!)!!
        assertTrue("منبّه المدرسة لسه متسجّل", triggers().contains(millis(schoolStart)))
    }

    @Test
    fun restoringABackupBringsBackBothJobsIdentities() = runBlocking {
        val school = newJob("المدرسة", minutesFromNow(11), 10)
        val shop = newJob("المحل", minutesFromNow(12), 11)
        val payload = container.backup.snapshot()

        container.jobRepo.delete(shop)
        WorkStartReminder.armAll(container)
        assertFalse(ReminderScheduler.workAtIdentity(shop) in registry.identities())

        val restored = container.backup.restore(payload)
        assertTrue(restored is com.mindy.app.data.backup.BackupManager.RestoreOutcome.Complete)
        WorkStartReminder.armAll(container)
        WorkPayReminder.armAll(container)

        val identities = registry.identities()
        assertTrue("وظيفة الاستعادة رجعت", ReminderScheduler.workAtIdentity(shop) in identities)
        assertTrue(ReminderScheduler.paydayIdentity(shop) in identities)
        assertTrue(ReminderScheduler.workAtIdentity(school) in identities)
        assertEquals(2, container.jobRepo.all().size)
        assertNotNull(container.jobRepo.byId(shop))
    }

    @Test
    fun disablingTheWorkAlertsCancelsEveryJobsAlarms() = runBlocking {
        val school = newJob("المدرسة", minutesFromNow(13), 12)
        val shop = newJob("المحل", minutesFromNow(14), 13)
        WorkStartReminder.armAll(container)
        assertTrue(ReminderScheduler.workAtIdentity(school) in registry.identities())

        container.settings.setWorkAlertAtStart(false)
        container.settings.setWorkAlertBefore(false)
        WorkStartReminder.armAll(container)

        val identities = registry.identities()
        assertFalse(ReminderScheduler.workAtIdentity(school) in identities)
        assertFalse(ReminderScheduler.workAtIdentity(shop) in identities)
        assertFalse(ReminderScheduler.workBeforeIdentity(school) in identities)
        assertNull(registry.codeOf(ReminderScheduler.workAtIdentity(shop)))
    }

    /**
     * حذف وظيفة لازم يشيل منبّهها حتى لو خريطة الهوية نفسها ضاعت:
     * الإلغاء بالكود الثابت بتاع الوظيفة هو اللي بيلاقي المنبّه في الحالة دي.
     */
    @Test
    fun aDeletedJobsAlertsAreCancelledByItsDeterministicCodeToo() = runBlocking {
        val shop = newJob("المحل", minutesFromNow(15), 14)
        WorkStartReminder.armAll(container)
        WorkPayReminder.armAll(container)
        val shopJob = container.jobRepo.byId(shop)!!
        val shopStart = startOf(shopJob)!!
        assertTrue("المنبّه اتسجل الأول", triggers().contains(millis(shopStart)))

        container.reminders.registry.forget(ReminderScheduler.workAtIdentity(shop))
        WorkStartReminder.cancelJob(container, shop)
        WorkPayReminder.cancelJob(container, shop)

        assertFalse("منبّه الميعاد اتلغي بالكود الثابت", triggers().contains(millis(shopStart)))
        assertFalse(ReminderScheduler.workAtIdentity(shop) in registry.identities())
        assertFalse(ReminderScheduler.paydayIdentity(shop) in registry.identities())
    }

    @Test
    fun armingThroughBothEntryPointsNeverDuplicatesAPaydayAlarm() = runBlocking {
        val school = newJob("المدرسة", minutesFromNow(16), 15)
        val shop = newJob("المحل", minutesFromNow(17), 16)

        // نفس تسلسل الشاشة: armNext بعدين armAll، مرتين — لازم يفضل منبّه واحد لكل وظيفة.
        WorkPayReminder.armNext(container)
        WorkPayReminder.armAll(container)
        WorkPayReminder.armNext(container)
        WorkPayReminder.armAll(container)

        val identities = registry.identities()
        assertTrue("مفيش هوية قبض قديمة جنب هويات الوظائف", ReminderScheduler.IDENTITY_PAYDAY !in identities)
        assertTrue(ReminderScheduler.paydayIdentity(school) in identities)
        assertTrue(ReminderScheduler.paydayIdentity(shop) in identities)

        val schoolPayday = WorkPay.nextPayday(LocalDate.now(), 15)
        // يوم القبض اللي الزرعناه للمحل هو 16 (newJob فوق)، فالتوقع لازم يبقى نفس اليوم.
        val shopPayday = WorkPay.nextPayday(LocalDate.now(), 16)
        val schoolAt = schoolPayday.atTime(LocalTime.of(WorkPayReminder.HOUR, WorkPayReminder.MINUTE))
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val shopAt = shopPayday.atTime(LocalTime.of(WorkPayReminder.HOUR, WorkPayReminder.MINUTE))
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val alarms = triggers()
        assertEquals("منبّه واحد ليوم قبض المدرسة", 1, alarms.count { it == schoolAt })
        assertEquals("منبّه واحد ليوم قبض المحل", 1, alarms.count { it == shopAt })
    }

    @Test
    fun armingTheWorkAlertsThroughBothEntryPointsAlsoStaysSingle() = runBlocking {
        newJob("المدرسة", minutesFromNow(18), 17)
        WorkStartReminder.armNext(container)
        WorkStartReminder.armAll(container)
        WorkStartReminder.armNext(container)

        val identities = registry.identities()
        assertTrue(ReminderScheduler.IDENTITY_WORK_AT !in identities)
        assertTrue(ReminderScheduler.IDENTITY_WORK_BEFORE !in identities)
    }
}
