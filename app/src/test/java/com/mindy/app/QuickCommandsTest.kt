package com.mindy.app

import com.mindy.app.ui.tools.QuickCommand
import com.mindy.app.ui.tools.QuickCommands
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * نافذة الأوامر: المطابقة حتمية، فلازم كل عبارة معروفة تطلع نفس الأمر دايمًا.
 * الاختبارات دي بتغطي المرادفات والعامية المصري والإنجليزي والأخطاء الإملائية،
 * وبتتأكد إن الكلمة مش لازم تكون أول الجملة.
 */
class QuickCommandsTest {

    private val today = LocalDate.of(2026, 12, 19)

    private fun parse(text: String) = QuickCommands.parse(text, today)

    @Test
    fun expenseWithAmountAnywhere() {
        assertEquals(QuickCommand.Expense(50.0, "بنزين"), parse("صرفت 50 بنزين"))
        assertEquals(QuickCommand.Expense(30.0, "مواصلات"), parse("دفعت ٣٠ مواصلات"))
        assertEquals(QuickCommand.Expense(120.0, "عشاء"), parse("خدت 120 عشاء"))
        assertEquals(QuickCommand.Expense(75.0, "قهوة"), parse("اشتريت قهوة بـ75"))
    }

    @Test
    fun incomeVariants() {
        assertEquals(QuickCommand.Income(3000.0, "مرتب"), parse("قبضت 3000 مرتب"))
        assertEquals(QuickCommand.Income(500.0, "شغل إضافي"), parse("دخل 500 شغل إضافي"))
        assertEquals(QuickCommand.Income(1200.0, ""), parse("استلمت 1200"))
    }

    @Test
    fun attendanceAndAbsenceAndRest() {
        assertEquals(QuickCommand.Attendance(today, ""), parse("حضور"))
        assertEquals(QuickCommand.Attendance(today.minusDays(1), ""), parse("حضور امبارح"))
        assertEquals(QuickCommand.Absence(today.minusDays(1), ""), parse("مروحتش امبارح"))
        assertEquals(QuickCommand.Rest(today, ""), parse("اجازة النهاردة"))
        assertEquals(QuickCommand.Rest(today, ""), parse("إجازة النهاردة"))
    }

    @Test
    fun taskAndNoteKeepOriginalSpelling() {
        assertEquals(QuickCommand.Task("اشتري حليب"), parse("فكرني اشتري حليب"))
        assertEquals(QuickCommand.Task("مكالمة الفريق"), parse("مهمة مكالمة الفريق"))
        assertEquals(QuickCommand.Note("فكرة جديدة للشغل"), parse("ملاحظة فكرة جديدة للشغل"))
    }

    @Test
    fun keywordDoesNotHaveToBeFirstWord() {
        val expense = parse("النهاردة صرفت 40 ساندوتش")
        assertTrue(expense is QuickCommand.Expense)
        assertEquals(40.0, (expense as QuickCommand.Expense).amount, 0.001)
    }

    @Test
    fun unknownPhraseIsRejectedNotGuessed() {
        // كلام مالوش أي أمر معروف: بنرفض، مش بنخمّن.
        assertTrue(parse("كلام مالوش معنى خالص هنا") is QuickCommand.Invalid)
        // لكن «ابحث» بقت أمر تنقل لشاشة البحث، وده صح مش خطأ.
        assertTrue(parse("ابحث عن معنى الحياة") is QuickCommand.Navigate)
    }

    @Test
    fun screenNamesOpenScreensWithoutWriting() {
        assertEquals(QuickCommand.Navigate(com.mindy.app.ui.nav.Routes.FINANCE, "المالية"), parse("المالية"))
        assertEquals(QuickCommand.Navigate(com.mindy.app.ui.nav.Routes.HABITS, "العادات"), parse("عادة"))
        assertEquals(QuickCommand.Navigate(com.mindy.app.ui.nav.Routes.GOALS, "الأهداف"), parse("هدف"))
        assertEquals(QuickCommand.Navigate(com.mindy.app.ui.nav.Routes.PROJECTS, "المشروعات"), parse("مشروع"))
        assertEquals(QuickCommand.Navigate(com.mindy.app.ui.nav.Routes.DEBT_LEDGER, "سجل الديون"), parse("دين"))
        assertEquals(QuickCommand.Navigate(com.mindy.app.ui.nav.Routes.SAVINGS, "أهداف الادخار"), parse("ادخار"))
        // اسم الشاشة مش بيكتب بيانات: النتيجة تنقل بس.
        assertTrue(parse("المهام") is QuickCommand.Navigate)
    }

    @Test
    fun newWriteCommandsParse() {
        assertEquals(QuickCommand.DebtPayment(200.0, ""), parse("سداد دين 200"))
        assertEquals(QuickCommand.SavingsDeposit(500.0, ""), parse("ادخار 500"))
        assertEquals(QuickCommand.HabitLog("قراءة"), parse("عادة قراءة"))
        assertEquals(QuickCommand.NewProject("موقع المطعم"), parse("مشروع جديد موقع المطعم"))
    }

    @Test
    fun ambiguousDebtStopsAndAsks() {
        val two = com.mindy.app.ui.tools.QuickWorld(openDebts = listOf(1L to "أحمد", 2L to "سارة"))
        assertTrue(com.mindy.app.ui.tools.QuickResolver.resolve(QuickCommand.DebtPayment(200.0), two)
            is com.mindy.app.ui.tools.QuickResolution.NeedsChoice)
        assertEquals(
            2L,
            (com.mindy.app.ui.tools.QuickResolver.resolve(QuickCommand.DebtPayment(200.0, "سارة"), two)
                as com.mindy.app.ui.tools.QuickResolution.Ready).targetId
        )
        assertTrue(com.mindy.app.ui.tools.QuickResolver.resolve(
            QuickCommand.DebtPayment(200.0), com.mindy.app.ui.tools.QuickWorld()
        ) is com.mindy.app.ui.tools.QuickResolution.NeedsDetail)
    }

    @Test
    fun habitThatDoesNotExistIsNotCreated() {
        val world = com.mindy.app.ui.tools.QuickWorld(habits = listOf(7L to "قراءة"))
        assertEquals(
            7L,
            (com.mindy.app.ui.tools.QuickResolver.resolve(QuickCommand.HabitLog("قراءة"), world)
                as com.mindy.app.ui.tools.QuickResolution.Ready).targetId
        )
        assertTrue(com.mindy.app.ui.tools.QuickResolver.resolve(QuickCommand.HabitLog("جري"), world)
            is com.mindy.app.ui.tools.QuickResolution.NeedsDetail)
    }

    @Test
    fun singleSavingsGoalIsPrefilled() {
        val world = com.mindy.app.ui.tools.QuickWorld(savingsGoals = listOf(3L to "لابتوب"))
        val ready = com.mindy.app.ui.tools.QuickResolver.resolve(QuickCommand.SavingsDeposit(500.0), world)
        assertTrue(ready is com.mindy.app.ui.tools.QuickResolution.Ready)
        assertEquals(3L, (ready as com.mindy.app.ui.tools.QuickResolution.Ready).targetId)
    }

    @Test
    fun suggestionsRankTheMostLikelyFirst() {
        val suggestions = QuickCommands.suggestions("صرفت 50 بنزين")
        assertTrue(suggestions.isNotEmpty())
        assertEquals("مصروف", suggestions.first())
    }
}
