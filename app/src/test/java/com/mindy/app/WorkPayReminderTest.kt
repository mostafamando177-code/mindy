package com.mindy.app

import com.mindy.app.reminder.WorkPayReminder
import com.mindy.app.util.WorkPay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

/** منبّه يوم القبض: إعادة الضبط المتكررة لا تُنشئ منبّهات مكررة، والتوقيت 9:00 صباحًا. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class WorkPayReminderTest {

    private val container get() = MindyApp.instance.container

    @Test
    fun repeatedArmingKeepsASingleAlarm() = runBlocking {
        val context = container.appContext
        val alarmManager = context.getSystemService(android.app.AlarmManager::class.java)
        WorkPayReminder.armNext(container)
        WorkPayReminder.armNext(container)
        WorkPayReminder.armNext(container)
        val expectedMillis = WorkPay.nextPayday(LocalDate.now(), container.settings.settings.first().paydayDay)
            .atTime(LocalTime.of(WorkPayReminder.HOUR, WorkPayReminder.MINUTE))
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val paydayAlarms = shadowOf(alarmManager).scheduledAlarms
            .filter { it.triggerAtTime == expectedMillis }
        assertEquals(1, paydayAlarms.size)
    }

    @Test
    fun alarmFiresOnTheNextPaydayAtNineInTheMorning() = runBlocking {
        val context = container.appContext
        val alarmManager = context.getSystemService(android.app.AlarmManager::class.java)
        container.settings.setPaydayDay(3)
        WorkPayReminder.armNext(container)
        val expectedDate = WorkPay.nextPayday(LocalDate.now(), 3)
        val expectedMillis = expectedDate.atTime(LocalTime.of(WorkPayReminder.HOUR, WorkPayReminder.MINUTE))
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val paydayAlarm = shadowOf(alarmManager).scheduledAlarms
            .firstOrNull { it.triggerAtTime == expectedMillis }
        assertEquals(expectedMillis, paydayAlarm?.triggerAtTime)
        assertEquals(YearMonth.from(expectedDate).minusMonths(1), WorkPay.periodForPayday(LocalDate.now(), 3))
    }
}
