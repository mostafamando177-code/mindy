package com.mindy.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.repo.TaskRepository
import com.mindy.app.data.repo.TaskSeriesEngine
import com.mindy.app.util.TaskRepeat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * مولّد مرات السلسلة المتكررة على قاعدة بيانات حقيقية في الذاكرة:
 * التوليد مستقل عن إكمال المرات القديمة، آمن لو اتشغّل أكتر من مرة،
 * بيستخدم هوية سلسلة ثابتة، وبيحافظ على المرات المكتملة كما هي.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class TaskSeriesEngineTest {

    private lateinit var db: MindyDatabase
    private lateinit var tasks: TaskRepository
    private lateinit var engine: TaskSeriesEngine

    private val zone: ZoneId = ZoneId.systemDefault()

    private fun at(date: LocalDate, time: LocalTime = LocalTime.of(9, 0)): Long =
        date.atTime(time).atZone(zone).toInstant().toEpochMilli()

    private fun dateOf(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MindyDatabase::class.java).allowMainThreadQueries().build()
        tasks = TaskRepository(db.taskDao())
        engine = TaskSeriesEngine(db, tasks)
    }

    @After
    fun tearDown() { db.close() }

    private suspend fun repeatingTask(
        title: String,
        due: LocalDate,
        rule: String = TaskRepeat.DAILY,
        every: Int = 1,
        anchor: Long = 0L
    ): TaskEntity {
        val id = tasks.save(
            TaskEntity(title = title, dueAt = at(due), repeatRule = rule, repeatEvery = every, repeatAnchor = anchor)
        )
        val saved = tasks.byId(id)!!
        val withSeries = saved.copy(seriesId = saved.id, occurrenceIndex = 0)
        tasks.save(withSeries)
        return tasks.byId(id)!!
    }

    @Test
    fun overdueOccurrenceStillGetsTheNextOnesGenerated() = runBlocking {
        val today = LocalDate.now()
        val task = repeatingTask("تمرين", today.minusDays(3))
        val now = at(today, LocalTime.of(10, 0))

        engine.ensure(task.seriesId, now)

        val rows = db.taskSeriesDao().inSeries(task.seriesId).sortedBy { it.occurrenceIndex }
        // الأصل + ٣ أيام فاتت + مرة جاية بكرة
        assertEquals(5, rows.size)
        assertEquals(listOf(0, 1, 2, 3, 4), rows.map { it.occurrenceIndex })
        assertTrue("المرة القديمة لسه ما اتكملتش", rows.none { it.isCompleted })
        assertEquals(today.minusDays(3), dateOf(rows.first().dueAt!!))
        assertEquals(today, dateOf(rows[3].dueAt!!))
        assertTrue("فيه مرة جاية بعد النهاردة عشان تبان في التقويم", dateOf(rows[4].dueAt!!).isAfter(today))
    }

    @Test
    fun runningTheGeneratorAgainCreatesNothing() = runBlocking {
        val today = LocalDate.now()
        val task = repeatingTask("مراجعة", today.minusDays(2))
        val now = at(today, LocalTime.of(10, 0))

        engine.ensure(task.seriesId, now)
        val first = db.taskSeriesDao().inSeries(task.seriesId).size
        engine.ensure(task.seriesId, now)
        engine.ensure(task.seriesId, now)
        val second = db.taskSeriesDao().inSeries(task.seriesId).size

        assertEquals("إعادة التوليد ما بتعملش نسخ", first, second)
    }

    @Test
    fun completingOneOccurrenceKeepsItsHistoryAndDoesNotDuplicate() = runBlocking {
        val today = LocalDate.now()
        val task = repeatingTask("فاتورة", today)
        val now = at(today, LocalTime.of(10, 0))
        engine.ensure(task.seriesId, now)

        val rows = db.taskSeriesDao().inSeries(task.seriesId).sortedBy { it.occurrenceIndex }
        val current = rows.first { it.occurrenceIndex == 0 }
        val completedAt = at(today, LocalTime.of(11, 0))
        tasks.save(current.copy(isCompleted = true, completedAt = completedAt))

        engine.ensure(task.seriesId, now)
        engine.ensure(task.seriesId, now)

        val after = db.taskSeriesDao().inSeries(task.seriesId).sortedBy { it.occurrenceIndex }
        val kept = after.first { it.occurrenceIndex == 0 }
        assertTrue("المرة المكتملة بتفضل مكتملة", kept.isCompleted)
        assertEquals("تاريخ الإكمال ما بيتغيّرش", completedAt, kept.completedAt)
        assertEquals("مافيش نسخة زيادة لنفس رقم المرة", after.size, after.distinctBy { it.occurrenceIndex }.size)
    }

    @Test
    fun twoSeriesWithTheSameTitleDoNotSuppressEachOther() = runBlocking {
        val today = LocalDate.now()
        val first = repeatingTask("قراءة", today.minusDays(1))
        val second = repeatingTask("قراءة", today.minusDays(1), rule = TaskRepeat.WEEKLY)
        val now = at(today, LocalTime.of(10, 0))

        engine.ensure(first.seriesId, now)
        engine.ensure(second.seriesId, now)

        assertTrue(first.seriesId != second.seriesId)
        val firstRows = db.taskSeriesDao().inSeries(first.seriesId)
        val secondRows = db.taskSeriesDao().inSeries(second.seriesId)
        assertEquals("السلسلة اليومية اتولدت", 3, firstRows.size)
        assertEquals("السلسلة الأسبوعية اتولدت", 2, secondRows.size)
    }

    @Test
    fun monthlySeriesKeepsTheAnchorDayAcrossShortMonths() = runBlocking {
        val anchorDay = LocalDate.of(2026, 1, 31)
        val task = repeatingTask("إيجار", anchorDay, rule = TaskRepeat.MONTHLY, anchor = anchorDay.toEpochDay())
        val now = at(LocalDate.of(2026, 4, 1), LocalTime.of(10, 0))

        engine.ensure(task.seriesId, now)

        val dates = db.taskSeriesDao().inSeries(task.seriesId).sortedBy { it.occurrenceIndex }
            .mapNotNull { it.dueAt }
            .map { dateOf(it) }
        assertEquals(
            listOf(
                LocalDate.of(2026, 1, 31),
                LocalDate.of(2026, 2, 28),
                LocalDate.of(2026, 3, 31)
            ),
            dates.take(3)
        )
    }

    @Test
    fun generationStopsAtTheBoundedLimit() = runBlocking {
        val today = LocalDate.now()
        val task = repeatingTask("يومية قديمة", today.minusDays(400))
        val now = at(today, LocalTime.of(10, 0))

        engine.ensure(task.seriesId, now)

        val rows = db.taskSeriesDao().inSeries(task.seriesId)
        assertTrue("التوليد محدود في التشغيل الواحد", rows.size <= com.mindy.app.util.TaskSeries.MAX_PER_RUN + 1)
    }

    @Test
    fun stoppingTheSeriesKeepsHistoryAndStopsNewOccurrences() = runBlocking {
        val today = LocalDate.now()
        val task = repeatingTask("تسليم", today.minusDays(1))
        val now = at(today, LocalTime.of(10, 0))
        engine.ensure(task.seriesId, now)

        val before = db.taskSeriesDao().inSeries(task.seriesId).sortedBy { it.occurrenceIndex }
        tasks.save(before.first().copy(isCompleted = true, completedAt = at(today)))

        assertTrue(engine.stopSeries(task.seriesId))

        val after = db.taskSeriesDao().inSeries(task.seriesId).sortedBy { it.occurrenceIndex }
        val completed = after.first { it.occurrenceIndex == 0 }
        assertTrue("السجل المكتمل بيفضل مكتمل", completed.isCompleted)
        assertEquals("مافيش سجل اتشال", before.size, after.size)
        assertEquals(TaskRepeat.NONE, after.maxByOrNull { it.occurrenceIndex }!!.repeatRule)

        engine.ensure(task.seriesId, now + 30L * 24L * 60L * 60L * 1000L)
        assertEquals("مفيش توليد بعد الإيقاف", after.size, db.taskSeriesDao().inSeries(task.seriesId).size)
    }

    @Test
    fun ensureAllGeneratesForEverySeriesWithoutTheTasksScreen() = runBlocking {
        val today = LocalDate.now()
        val daily = repeatingTask("يومية", today.minusDays(2))
        val weekly = repeatingTask("أسبوعية", today.minusDays(7), rule = TaskRepeat.WEEKLY)
        val plain = tasks.save(TaskEntity(title = "عادية", dueAt = at(today)))

        engine.ensureAll(at(today, LocalTime.of(10, 0)))

        assertTrue(db.taskSeriesDao().inSeries(daily.seriesId).size > 1)
        assertTrue(db.taskSeriesDao().inSeries(weekly.seriesId).size > 1)
        assertEquals("المهمة غير المتكررة ما اتلمستش", 1, db.taskDao().all().count { it.id == plain })
    }
}
