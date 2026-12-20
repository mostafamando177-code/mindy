package com.mindy.app

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.data.repo.NoteRepository
import com.mindy.app.data.repo.TaskRepository
import com.mindy.app.data.repo.WorkRepository
import com.mindy.app.ui.tools.QuickApply
import com.mindy.app.ui.tools.QuickCommand
import com.mindy.app.ui.tools.QuickCommandRunner
import com.mindy.app.ui.tools.QuickCommands
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * الأوامر السريعة على قاعدة بيانات حقيقية:
 * المعاينة تطابق ما يُكتب، الإلغاء لا يكتب، والتكرار لا ينشئ صفًا ثانيًا.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = MindyApp::class)
class QuickCommandsFlowTest {

    private lateinit var db: MindyDatabase
    private lateinit var runner: QuickCommandRunner
    private val today = LocalDate.of(2026, 12, 16)
    private val rate = 300.0

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(context, MindyDatabase::class.java).allowMainThreadQueries().build()
        runner = QuickCommandRunner(
            work = WorkRepository(db.workDao(), db.workAdvanceDao()),
            tasks = TaskRepository(db.taskDao()),
            notes = NoteRepository(db.noteDao()),
            finance = FinanceRepository(db.transactionDao(), db.debtDao(), db.budgetDao(), db.walletDao()),
            dayRate = { rate },
            today = { today }
        )
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun previewMatchesWhatIsWrittenForAttendance() = runBlocking {
        val cmd = QuickCommands.parse("حضور", today)
        val preview = runner.describe(cmd)
        assertTrue(preview is QuickApply.Ready)
        val applied = runner.apply(cmd)
        assertTrue(applied is QuickApply.Done)
        assertEquals((preview as QuickApply.Ready).text, (applied as QuickApply.Done).text)
        val row = db.workDao().byDay(today.toEpochDay())
        assertNotNull(row)
        assertEquals(rate, row!!.dayRate, 0.001)
        assertEquals(false, row.isAbsent)
        assertEquals(false, row.isRest)
    }

    @Test
    fun duplicateAttendanceIsBlockedAndCreatesNoSecondRow() = runBlocking {
        runner.apply(QuickCommands.parse("حضور", today))
        val second = runner.apply(QuickCommands.parse("حضور", today))
        assertTrue(second is QuickApply.Blocked)
        val rows = db.workDao().all()
        assertEquals(1, rows.size)
    }

    @Test
    fun absenceThenAttendanceReplacesTheSameDayRow() = runBlocking {
        runner.apply(QuickCommands.parse("غياب", today))
        assertEquals(true, db.workDao().byDay(today.toEpochDay())!!.isAbsent)
        runner.apply(QuickCommands.parse("حضور", today))
        val row = db.workDao().byDay(today.toEpochDay())!!
        assertEquals(false, row.isAbsent)
        assertEquals(rate, row.dayRate, 0.001)
        assertEquals(1, db.workDao().all().size)
    }

    @Test
    fun cancelLeavesNoRecord() = runBlocking {
        val cmd = QuickCommands.parse("حضور امبارح", today)
        runner.describe(cmd) // معاينة فقط، كما تفعل الواجهة قبل التأكيد
        assertNull(db.workDao().byDay(today.minusDays(1).toEpochDay()))
        assertEquals(0, db.workDao().all().size)
        assertEquals(0, db.taskDao().all().size)
        assertEquals(0, db.noteDao().all().size)
        assertEquals(0, db.transactionDao().all().size)
    }

    @Test
    fun taskNoteAndExpenseAreWrittenOnce() = runBlocking {
        runner.apply(QuickCommands.parse("مهمة اشتري حليب", today))
        runner.apply(QuickCommands.parse("ملاحظة فكرة جديدة", today))
        val expense = runner.apply(QuickCommands.parse("مصروف 50 بنزين", today))
        assertTrue(expense is QuickApply.Done)
        assertEquals(1, db.taskDao().all().size)
        assertEquals("اشتري حليب", db.taskDao().all().first().title)
        assertEquals(1, db.noteDao().all().size)
        assertEquals(1, db.transactionDao().all().size)
        val tx = db.transactionDao().all().first()
        assertEquals(50.0, tx.amount, 0.001)
        assertEquals("EXPENSE", tx.type)
        assertEquals("بنزين", tx.description)
    }

    @Test
    fun invalidCommandNeverWrites() = runBlocking {
        // ١) «حضور» لوحدها = النهاردة.
        val bare = QuickCommands.parse("حضور", today)
        assertTrue("حضور لوحدها بتسجّل النهاردة", bare is QuickCommand.Attendance && bare.date == today)

        // ٢) «حضور 14/12» = تاريخ من غير ساعة مقبول، ولازم يتسجل على اليوم المطلوب
        // نفسه مش النهاردة (ده اللي كان بيضيع قبل التصليح).
        val dated = QuickCommands.parse("حضور 14/12", today)
        assertTrue("حضور بتاريخ صالح", dated is QuickCommand.Attendance)
        assertEquals(
            "التاريخ المسجّل هو اليوم المطلوب",
            LocalDate.of(2026, 12, 14),
            (dated as QuickCommand.Attendance).date
        )

        // ٣) الأوامر الغلط بترفض قبل أي كتابة.
        val impossible = QuickCommands.parse("حضور 32/12", today)
        assertTrue("تاريخ مستحيل لازم يترفض", impossible is QuickCommand.Invalid)
        assertTrue("الأمر الغلط ما بيكتبش", runner.apply(impossible) is QuickApply.Blocked)
        assertEquals("مفيش أي يوم اتسجّل", 0, db.workDao().all().size)

        // ٤) تاريخ في المستقبل مرفوض كمان، وما بيكتبش.
        val future = QuickCommands.parse("حضور 20/12", today)
        assertTrue("المستقبل مرفوض", future is QuickCommand.Invalid)
        runner.apply(future)
        assertEquals("المستقبل ما بيكتبش", 0, db.workDao().all().size)

        // ٥) الأمر الصالح بيتكتب على اليوم الصح بالظبط.
        runner.apply(dated)
        assertEquals("اتسجل يوم واحد", 1, db.workDao().all().size)
        assertEquals(
            "اليوم المسجّل في قاعدة البيانات هو 14/12",
            LocalDate.of(2026, 12, 14).toEpochDay(),
            db.workDao().all().first().epochDay
        )
    }
}
