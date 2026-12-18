package com.mindy.app

import com.mindy.app.ui.tools.QuickCommand
import com.mindy.app.ui.tools.QuickCommands
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** قراءة الأوامر السريعة: صيغ مسموحة، ورفض المدخلات غير الصحيحة. */
class QuickCommandsTest {

    private val today = LocalDate.of(2026, 12, 16)

    @Test
    fun attendanceDefaultsToTodayAndAcceptsYesterday() {
        assertEquals(QuickCommand.Attendance(today), QuickCommands.parse("حضور", today))
        assertEquals(
            QuickCommand.Attendance(today.minusDays(1)),
            QuickCommands.parse("حضور امبارح", today)
        )
        assertEquals(
            QuickCommand.Attendance(today.minusDays(1), "شغل إضافي"),
            QuickCommands.parse("حضور امبارح شغل إضافي", today)
        )
    }

    @Test
    fun absenceAndRestParseWithDates() {
        assertEquals(
            QuickCommand.Absence(LocalDate.of(2026, 12, 12)),
            QuickCommands.parse("غياب 12/12", today)
        )
        assertEquals(
            QuickCommand.Rest(LocalDate.of(2026, 11, 30)),
            QuickCommands.parse("راحة 2026-11-30", today)
        )
        assertEquals(QuickCommand.Rest(today), QuickCommands.parse("اجازة", today))
    }

    @Test
    fun futureDateIsRejected() {
        val cmd = QuickCommands.parse("حضور 20/12", today)
        assertTrue(cmd is QuickCommand.Invalid)
        assertTrue((cmd as QuickCommand.Invalid).reason.contains("المستقبل"))
    }

    @Test
    fun taskAndNoteKeepTheText() {
        assertEquals(QuickCommand.Task("اشتري حليب"), QuickCommands.parse("مهمة اشتري حليب", today))
        assertEquals(QuickCommand.Note("فكرة جديدة"), QuickCommands.parse("ملاحظة فكرة جديدة", today))
        assertTrue(QuickCommands.parse("مهمة", today) is QuickCommand.Invalid)
        assertTrue(QuickCommands.parse("ملاحظة", today) is QuickCommand.Invalid)
    }

    @Test
    fun expenseParsesAmountIncludingArabicDigits() {
        assertEquals(QuickCommand.Expense(50.0, "بنزين"), QuickCommands.parse("مصروف 50 بنزين", today))
        assertEquals(QuickCommand.Expense(12.5, ""), QuickCommands.parse("مصروف ١٢٫٥", today))
        assertEquals(QuickCommand.Expense(75.0, "عشاء"), QuickCommands.parse("مصروف 75 جنيه عشاء", today))
    }

    @Test
    fun expenseRejectsMissingOrHugeAmounts() {
        assertTrue(QuickCommands.parse("مصروف", today) is QuickCommand.Invalid)
        assertTrue(QuickCommands.parse("مصروف بنزين", today) is QuickCommand.Invalid)
        assertTrue(QuickCommands.parse("مصروف 0", today) is QuickCommand.Invalid)
        assertTrue(QuickCommands.parse("مصروف 5000000", today) is QuickCommand.Invalid)
    }

    @Test
    fun unknownCommandIsRejectedWithTheAllowedList() {
        val cmd = QuickCommands.parse("احجز لي تذكرة", today)
        assertTrue(cmd is QuickCommand.Invalid)
        assertTrue((cmd as QuickCommand.Invalid).reason.contains("حضور"))
    }

    @Test
    fun blankInputIsRejected() {
        assertTrue(QuickCommands.parse("   ", today) is QuickCommand.Invalid)
    }
}
