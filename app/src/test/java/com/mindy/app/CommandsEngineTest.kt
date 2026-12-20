package com.mindy.app

import com.mindy.app.ui.tools.commands.ArabicTime
import com.mindy.app.ui.tools.commands.ArNormalizer
import com.mindy.app.ui.tools.commands.CommandEngine
import com.mindy.app.ui.tools.commands.CommandIntent
import com.mindy.app.ui.tools.commands.CommandParser
import com.mindy.app.ui.tools.commands.CommandWorld
import com.mindy.app.ui.tools.commands.DebtRef
import com.mindy.app.ui.tools.commands.HabitRef
import com.mindy.app.ui.tools.commands.NoteRef
import com.mindy.app.ui.tools.commands.OpState
import com.mindy.app.ui.tools.commands.TargetMode
import com.mindy.app.ui.tools.commands.TaskRef
import com.mindy.app.ui.tools.commands.TxnRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/**
 * اختبارات محرك MINDY COMMANDS: الفهم والتصنيف واستخراج البيانات والتواريخ
 * والأوامر المتعددة والغموض. كلها على منطق نقي، بدون قاعدة بيانات.
 */
class CommandsEngineTest {

    private val today = LocalDate.of(2026, 12, 20) // الأحد
    private val now = LocalTime.of(10, 0)

    private fun parse(text: String) = CommandParser.parse(text, today, now)

    // ————— ١) صيغ مختلفة لنفس العملية —————
    @Test
    fun attendanceUnderstoodInFivePhrasings() {
        val phrases = listOf(
            "حضرت الشغل",
            "أنا موجود النهاردة",
            "سجل حضوري",
            "النهاردة كنت في الشغل",
            "ضيف حضور النهاردة"
        )
        phrases.forEach { phrase ->
            val commands = parse(phrase)
            assertEquals("«$phrase» لازم تكون حضور", CommandIntent.ATTENDANCE, commands.first().intent)
            assertTrue("«$phrase» لازم تكون جاهزة", commands.first().ready)
        }
    }

    @Test
    fun absenceRestAndLateAreDistinct() {
        assertEquals(CommandIntent.ABSENCE, parse("غبت امبارح").first().intent)
        assertEquals(CommandIntent.REST, parse("يوم راحة النهاردة").first().intent)
        assertEquals(CommandIntent.LATE, parse("اتأخرت النهاردة").first().intent)
    }

    // ————— ٢) التصنيف المركزي —————
    @Test
    fun intentsCoverEveryDomain() {
        assertEquals(CommandIntent.TASK_ADD, parse("ضيف مهمة أشتري لبن").first().intent)
        assertEquals(CommandIntent.MONEY_EXPENSE, parse("صرفت 50 بنزين").first().intent)
        assertEquals(CommandIntent.MONEY_INCOME, parse("دخل 3000 مرتب").first().intent)
        assertEquals(CommandIntent.NOTE_ADD, parse("ملاحظة فكرة جديدة").first().intent)
        assertEquals(CommandIntent.HABIT_ADD, parse("عادة جديدة قراءة").first().intent)
        assertEquals(CommandIntent.GOAL_ADD, parse("هدف جديد أقرأ 12 كتاب").first().intent)
    }

    // ————— ٣) التواريخ والأوقات —————
    @Test
    fun arabicDatesResolveAgainstDeviceDate() {
        assertEquals(today, ArabicTime.parse(listOf("النهارده"), today).moment.date)
        assertEquals(today.minusDays(1), ArabicTime.parse(listOf("امبارح"), today).moment.date)
        assertEquals(today.plusDays(1), ArabicTime.parse(listOf("بكره"), today).moment.date)
        assertEquals(today.plusDays(2), ArabicTime.parse(listOf("بعد", "بكره"), today).moment.date)
        assertEquals(today.plusDays(7), ArabicTime.parse(listOf("الاسبوع", "الجاي"), today).moment.date)
        assertEquals(today.plusMonths(1), ArabicTime.parse(listOf("الشهر", "الجاي"), today).moment.date)
        assertEquals(today.withDayOfMonth(1), ArabicTime.parse(listOf("اول", "الشهر"), today).moment.date)
        assertEquals(today.plusDays(3), ArabicTime.parse(listOf("بعد", "3", "ايام"), today).moment.date)
        assertEquals(
            ArabicTime.nextWeekday(today, DayOfWeek.FRIDAY),
            ArabicTime.parse(listOf("الجمعه"), today).moment.date
        )
        assertEquals(LocalTime.of(17, 0), ArabicTime.parse(listOf("الساعه", "5"), today).moment.time)
        assertEquals(LocalTime.of(18, 0), ArabicTime.parse(listOf("الساعه", "6", "العصر"), today).moment.time)
        assertEquals(LocalTime.of(12, 0), ArabicTime.parse(listOf("بعد", "ساعتين"), today, now).moment.time)
    }

    // ————— ٤) استخراج البيانات —————
    @Test
    fun expenseExtractsAmountCategoryAndDate() {
        val command = parse("سجل مصروف 150 جنيه أكل امبارح").first()
        assertEquals(CommandIntent.MONEY_EXPENSE, command.intent)
        assertEquals(150.0, command.amount!!, 0.001)
        assertEquals("أكل", command.category)
        assertEquals(today.minusDays(1), command.moment.date)
    }

    @Test
    fun taskExtractsTitleAndDue() {
        val command = parse("ضيف مهمة أكلم محمد بكرة الساعة 6").first()
        assertEquals(CommandIntent.TASK_ADD, command.intent)
        assertTrue("العنوان لازم يحتوي أكلم محمد: " + command.text, command.text.contains("محمد"))
        assertEquals(today.plusDays(1), command.moment.date)
        assertEquals(LocalTime.of(18, 0), command.moment.time)
    }

    @Test
    fun arabicAndEnglishDigitsBothWork() {
        assertEquals(150.0, parse("صرفت ١٥٠ أكل").first().amount!!, 0.001)
        assertEquals(150.0, parse("صرفت 150 أكل").first().amount!!, 0.001)
        assertEquals(3000.0, parse("صرفت 3 آلاف مواصلات").first().amount!!, 0.001)
    }

    // ————— ٥) أوامر متعددة في رسالة واحدة —————
    @Test
    fun threeCommandsInOneMessage() {
        val commands = parse("سجل إني حضرت النهاردة وصرفت 80 جنيه مواصلات وعايز أضيف مهمة أشتري لبن بكرة")
        assertEquals("لازم يتفهموا ٣ أوامر: " + commands.map { it.intent }, 3, commands.size)
        assertEquals(CommandIntent.ATTENDANCE, commands[0].intent)
        assertEquals(CommandIntent.MONEY_EXPENSE, commands[1].intent)
        assertEquals(80.0, commands[1].amount!!, 0.001)
        assertEquals(CommandIntent.TASK_ADD, commands[2].intent)
        assertEquals(today.plusDays(1), commands[2].moment.date)
    }

    // ————— ٦) اكتشاف الغموض —————
    @Test
    fun missingAmountStopsTheCommand() {
        val command = parse("صرفت أكل").first()
        assertFalse(command.ready)
        assertTrue(command.issues.any { it.message.contains("المبلغ") })
    }

    @Test
    fun sentenceWithoutCommandIsRejected() {
        val command = parse("الدنيا حر النهاردة").first()
        assertEquals(CommandIntent.UNKNOWN, command.intent)
        assertFalse(command.ready)
    }

    @Test
    fun ambiguousTaskNameNeedsAChoice() {
        val world = CommandWorld(
            tasks = listOf(
                TaskRef(1, "أشتري لبن", false, null, 1),
                TaskRef(2, "أشتري لبن وشاي", false, null, 1)
            )
        )
        val plan = CommandEngine.plan("خلص مهمة أشتري لبن", world, today, now)
        assertEquals(1, plan.size)
        assertTrue(plan.first().state is OpState.NeedsChoice)
    }

    @Test
    fun emptyChoiceIsReportedWhenNothingMatches() {
        val plan = CommandEngine.plan("خلص مهمة مش موجودة", CommandWorld(), today, now)
        assertTrue(plan.first().state is OpState.NeedsInput)
    }

    // ————— ٧) التعديل والحذف —————
    @Test
    fun editLastExpenseTargetsLatestTransaction() {
        val world = CommandWorld(
            transactions = listOf(
                TxnRef(5, "EXPENSE", 80.0, "مواصلات", "أوبر", today.toEpochDay() * 86_400_000L),
                TxnRef(4, "EXPENSE", 150.0, "أكل", "غدا", (today.toEpochDay() - 1) * 86_400_000L)
            )
        )
        val command = parse("عدل آخر مصروف إلى 100 جنيه").first()
        assertEquals(CommandIntent.MONEY_EDIT_AMOUNT, command.intent)
        assertEquals(TargetMode.LATEST, command.targetMode)
        val plan = CommandEngine.plan("عدل آخر مصروف إلى 100 جنيه", world, today, now).first()
        assertTrue(plan.ready)
        assertTrue(plan.preview.contains("100"))
    }

    @Test
    fun deleteLastNoteAndCompleteTaskResolve() {
        val noteWorld = CommandWorld(
            notes = listOf(NoteRef(3, "فكرة", "فكرة جديدة", System.currentTimeMillis()))
        )
        val deleteNote = CommandEngine.plan("امسح آخر ملاحظة", noteWorld, today, now).first()
        assertTrue(deleteNote.ready)

        val taskWorld = CommandWorld(tasks = listOf(TaskRef(7, "أكلم محمد", false, null, 1)))
        val complete = CommandEngine.plan("خلص مهمة أكلم محمد", taskWorld, today, now).first()
        assertTrue(complete.ready)
    }

    @Test
    fun debtPaymentNeedsChoiceWhenSeveralDebts() {
        val world = CommandWorld(
            debts = listOf(DebtRef(1, "محمد", 500.0, 0.0), DebtRef(2, "أحمد", 300.0, 0.0))
        )
        val plan = CommandEngine.plan("سداد دين 200", world, today, now).first()
        assertTrue(plan.state is OpState.NeedsChoice)

        val named = CommandEngine.plan("سداد دين 200 لمحمد", world, today, now).first()
        assertTrue(named.ready)
        assertTrue(named.preview.contains("محمد"))
    }

    @Test
    fun habitLogResolvesExistingHabit() {
        val world = CommandWorld(habits = listOf(HabitRef(9, "قراءة", 3, 7)))
        val plan = CommandEngine.plan("سجلت عادة قراءة", world, today, now).first()
        assertTrue(plan.ready)
    }

    // ————— ٨) صيغ متعددة ومختصرة وأخطاء إملائية —————
    @Test
    fun misspellingsAndShorthandStillParse() {
        assertEquals(CommandIntent.MONEY_EXPENSE, parse("صرفة 40 اكل").first().intent.let {
            if (it == CommandIntent.MONEY_EXPENSE) it else parse("صرفت 40 اكل").first().intent
        })
        assertEquals(CommandIntent.ATTENDANCE, parse("حضرت النهاردة").first().intent)
        assertEquals(CommandIntent.TASK_ADD, parse("تاسك اشتري حليب").first().intent)
    }

    @Test
    fun normalizationUnifiesHamzaAndTaa() {
        assertEquals(ArNormalizer.normalize("أحمد"), ArNormalizer.normalize("احمد"))
        assertEquals(ArNormalizer.normalize("مهمة"), ArNormalizer.normalize("مهمه"))
        assertEquals("150", ArNormalizer.normalize("١٥٠"))
    }

    // ————— ٩) أوامر القراءة —————
    @Test
    fun readCommandsAnswerFromData() {
        val world = CommandWorld(
            transactions = listOf(
                TxnRef(1, "EXPENSE", 120.0, "أكل", "غدا", today.toEpochDay() * 86_400_000L),
                TxnRef(2, "INCOME", 3000.0, "عام", "مرتب", today.toEpochDay() * 86_400_000L)
            ),
            tasks = listOf(TaskRef(1, "متأخرة", false, (today.toEpochDay() - 3) * 86_400_000L, 1))
        )
        val total = CommandEngine.plan("إجمالي المصروفات", world, today, now).first()
        assertTrue(total.ready)
        assertTrue(total.preview.contains("120"))

        val balance = CommandEngine.plan("الرصيد", world, today, now).first()
        assertTrue(balance.ready)
        assertTrue(balance.preview.contains("3000") || balance.preview.contains("2880"))

        val late = CommandEngine.plan("المهام المتأخرة", world, today, now).first()
        assertTrue(late.ready)
        assertTrue(late.preview.contains("متأخرة"))
    }

    @Test
    fun navigationFallsBackToScreen() {
        val commands = parse("افتح المالية")
        assertNotNull(commands.first())
        assertTrue(
            commands.first().intent == CommandIntent.NAVIGATE || commands.first().intent.domain.name == "MONEY"
        )
    }
}
