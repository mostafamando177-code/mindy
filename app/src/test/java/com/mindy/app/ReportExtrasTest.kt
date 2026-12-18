package com.mindy.app

import com.mindy.app.data.db.DebtEntity
import com.mindy.app.data.db.DebtPaymentEntity
import com.mindy.app.data.db.JobEntity
import com.mindy.app.data.db.SavingsContributionEntity
import com.mindy.app.data.db.SavingsGoalEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.db.WorkAdvanceEntity
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.export.CsvExporter
import com.mindy.app.export.ReportBuilder
import com.mindy.app.export.ReportExtras
import com.mindy.app.export.ReportExtrasBuilder
import com.mindy.app.export.ReportPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * أرقام التقارير الجديدة من سجلات حقيقية: الحضور والغياب، السلف والمرتبات، الادخار،
 * المقارنة بالفترة السابقة والسنة، وتصدير CSV.
 */
class ReportExtrasTest {

    private fun day(date: String): Long = LocalDate.parse(date).toEpochDay()
    private fun millis(date: String): Long =
        LocalDate.parse(date).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()

    private val school = JobEntity(id = 1L, name = "المدرسة", workDays = "1,2,3,4,5", startMinute = 540, endMinute = 1020)
    private val shop = JobEntity(id = 2L, name = "المحل", workDays = "6,7", startMinute = 1080, endMinute = 1320)

    private fun entry(date: String, jobId: Long, rest: Boolean = false, absent: Boolean = false, rate: Double = 100.0) =
        WorkEntryEntity(
            epochDay = day(date),
            checkInMinute = if (rest || absent) -1 else 540,
            checkOutMinute = if (rest || absent) -1 else 1020,
            dayRate = if (rest || absent) 0.0 else rate,
            jobId = jobId,
            isRest = rest,
            isAbsent = absent
        )

    @Test
    fun attendanceCountsEachStatePerJobInsideTheRange() {
        val entries = listOf(
            entry("2026-12-01", 1L),
            entry("2026-12-02", 1L),
            entry("2026-12-03", 1L, absent = true),
            entry("2026-12-04", 1L, rest = true),
            entry("2026-12-05", 2L),
            entry("2026-11-30", 1L) // خارج الفترة
        )
        val rows = ReportExtrasBuilder.attendance(entries, listOf(school, shop), day("2026-12-01"), day("2026-12-31"))
        assertEquals(2, rows.size)
        assertEquals("حضور", 2, rows[0].present)
        assertEquals("غياب", 1, rows[0].absent)
        assertEquals("راحة", 1, rows[0].rest)
        assertEquals("الوظيفة التانية يوم واحد", 1, rows[1].present)
    }

    @Test
    fun advancesKeepOriginalRepaidAndOutstandingApart() {
        val advances = listOf(
            WorkAdvanceEntity(epochDay = day("2026-12-04"), amount = 500.0, repaidAmount = 200.0, jobId = 1L),
            WorkAdvanceEntity(epochDay = day("2026-12-18"), amount = 300.0, jobId = 1L)
        )
        val rows = ReportExtrasBuilder.advances(advances, listOf(school), day("2026-12-01"), day("2026-12-31"))
        assertEquals(800.0, rows[0].original, 0.0001)
        assertEquals(200.0, rows[0].repaid, 0.0001)
        assertEquals("المتبقي مش المتبقي على الوظيفة كلها", 600.0, rows[0].outstanding, 0.0001)
    }

    @Test
    fun theSalaryReportCountsOnlyPresentDaysAndSubtractsAdvances() {
        val entries = listOf(
            entry("2026-12-01", 1L, rate = 100.0),
            entry("2026-12-02", 1L, rate = 100.0),
            entry("2026-12-03", 1L, rest = true),
            entry("2026-12-04", 1L, absent = true)
        )
        val advances = listOf(WorkAdvanceEntity(epochDay = day("2026-12-04"), amount = 50.0, jobId = 1L))
        val rows = ReportExtrasBuilder.jobs(entries, advances, listOf(school), day("2026-12-01"), day("2026-12-31"))
        assertEquals(2, rows[0].days)
        assertEquals(200.0, rows[0].gross, 0.0001)
        assertEquals(50.0, rows[0].advances, 0.0001)
        assertEquals(150.0, rows[0].net, 0.0001)
    }

    @Test
    fun savingsShowProgressAndOnlyActiveContributionsInsideTheRange() {
        val goals = listOf(SavingsGoalEntity(id = 1L, name = "لابتوب", targetAmount = 1000.0, savedAmount = 250.0))
        val contributions = listOf(
            SavingsContributionEntity(goalId = 1L, walletId = 1L, amount = 100.0, at = millis("2026-12-05")),
            SavingsContributionEntity(goalId = 1L, walletId = 1L, amount = 40.0, at = millis("2026-12-06"), reversed = true),
            SavingsContributionEntity(goalId = 1L, walletId = 1L, amount = 70.0, at = millis("2026-11-06"))
        )
        val (rows, contributed) = ReportExtrasBuilder.savings(
            goals, contributions, millis("2026-12-01"), millis("2026-12-31") + 86_399_000L
        )
        assertEquals(25, rows[0].percent)
        assertEquals("المساهمة الملغية والخارج الفترة مش محسوبين", 100.0, contributed, 0.0001)
    }

    @Test
    fun comparisonTotalsSplitIncomeFromExpense() {
        val rows = listOf(
            TransactionEntity(type = FinanceRepository.INCOME, amount = 300.0, category = "أجر", date = millis("2026-12-02")),
            TransactionEntity(type = FinanceRepository.EXPENSE, amount = 120.0, category = "طعام", date = millis("2026-12-03")),
            TransactionEntity(type = FinanceRepository.EXPENSE, amount = 80.0, category = "مواصلات", date = millis("2026-11-03"))
        )
        val totals = ReportExtrasBuilder.totals(
            "ديسمبر", rows, millis("2026-12-01"), millis("2026-12-31") + 86_399_000L
        )
        assertEquals(300.0, totals.income, 0.0001)
        assertEquals(120.0, totals.expense, 0.0001)
        assertEquals(180.0, totals.net, 0.0001)
    }

    @Test
    fun theCustomRangeCoversWholeDaysAndSortsReversedInput() {
        val from = LocalDate.parse("2026-12-05")
        val to = LocalDate.parse("2026-12-17")

        val (start, end) = ReportBuilder.customRange(from, to)

        assertEquals("البداية أول لحظة في اليوم", millis("2026-12-05"), start)
        assertTrue("النهاية بعد بداية اليوم الأخير", end > millis("2026-12-17"))
        assertTrue("والنهاية بتغطي اليوم كله", end - millis("2026-12-17") >= 86_000_000L)

        val (reversedStart, reversedEnd) = ReportBuilder.customRange(to, from)
        assertEquals("لو المستخدم عكس التاريخ بيترتب", start, reversedStart)
        assertEquals(end, reversedEnd)
    }

    @Test
    fun jobsWithNoMovementInThePeriodGetNoRowAtAll() {
        val entries = listOf(entry("2026-12-01", 1L)) // المدرسة بس
        val advances = emptyList<WorkAdvanceEntity>()
        val jobs = listOf(school, shop)

        val attendance = ReportExtrasBuilder.attendance(entries, jobs, day("2026-12-01"), day("2026-12-31"))
        val salary = ReportExtrasBuilder.jobs(entries, advances, jobs, day("2026-12-01"), day("2026-12-31"))
        val advancesRows = ReportExtrasBuilder.advances(advances, jobs, day("2026-12-01"), day("2026-12-31"))

        assertEquals("الوظيفة اللي بلا تسجيل مش بتاخد صف", 1, attendance.size)
        assertEquals("المدرسة", attendance[0].jobName)
        assertEquals("نفس الكلام على المرتبات", 1, salary.size)
        assertEquals("ومافيش سلف خالص", 0, advancesRows.size)
    }

    @Test
    fun aPeriodWithNoMovementAnywhereGivesEmptyListsNotZeroRows() {
        val jobs = listOf(school, shop)
        val emptyEntries = emptyList<WorkEntryEntity>()
        val emptyAdvances = emptyList<WorkAdvanceEntity>()

        assertEquals(
            0,
            ReportExtrasBuilder.attendance(emptyEntries, jobs, day("2026-12-01"), day("2026-12-31")).size
        )
        assertEquals(
            0,
            ReportExtrasBuilder.advances(emptyAdvances, jobs, day("2026-12-01"), day("2026-12-31")).size
        )
        assertEquals(
            0,
            ReportExtrasBuilder.jobs(emptyEntries, emptyAdvances, jobs, day("2026-12-01"), day("2026-12-31")).size
        )
    }

    @Test
    fun theCompactRangeLabelReadsNaturallyInArabic() {
        assertEquals(
            "شهر واحد",
            "1–31 ديسمبر 2026",
            ReportBuilder.compactRangeLabel(LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-31"))
        )
        assertEquals(
            "يوم واحد",
            "17 ديسمبر 2026",
            ReportBuilder.compactRangeLabel(LocalDate.parse("2026-12-17"), LocalDate.parse("2026-12-17"))
        )
        assertEquals(
            "شهرين مختلفين",
            "28 نوفمبر – 4 ديسمبر 2026",
            ReportBuilder.compactRangeLabel(LocalDate.parse("2026-11-28"), LocalDate.parse("2026-12-04"))
        )
        assertEquals(
            "سنتين",
            "28 ديسمبر 2025 – 4 يناير 2026",
            ReportBuilder.compactRangeLabel(LocalDate.parse("2025-12-28"), LocalDate.parse("2026-01-04"))
        )
        assertEquals(
            "المعكوس بيترتب",
            "1–5 ديسمبر 2026",
            ReportBuilder.compactRangeLabel(LocalDate.parse("2026-12-05"), LocalDate.parse("2026-12-01"))
        )
    }

    @Test
    fun theCsvCarriesEverySectionWithQuotedValues() {
        val period = ReportPeriod.MONTH
        val (from, to) = ReportBuilder.rangeFor(period, LocalDate.parse("2026-12-17"))
        val data = ReportBuilder.build(
            period = period,
            from = from,
            to = to,
            transactions = listOf(
                TransactionEntity(type = FinanceRepository.EXPENSE, amount = 120.0, category = "طعام, متنوع", date = millis("2026-12-03"))
            ),
            tasks = emptyList(),
            habits = emptyList(),
            habitLogs = emptyList(),
            debts = emptyList(),
            sessions = emptyList(),
            currency = "ج.م"
        )
        val csv = CsvExporter.build(
            data,
            ReportExtras(
                attendance = listOf(com.mindy.app.export.AttendanceRow("المدرسة", 2, 1, 1)),
                savings = listOf(com.mindy.app.export.SavingsRow("لابتوب", 250.0, 1000.0, 25))
            )
        )
        assertTrue("العنوان", csv.contains("تقرير MINDY"))
        assertTrue("قسم الحضور", csv.contains("الحضور والغياب"))
        assertTrue("قسم الادخار", csv.contains("الادخار والأهداف"))
        assertTrue("قيمة فيها فاصلة بتتقتبس", csv.contains("\"طعام, متنوع\""))
        assertTrue("الصافي", csv.contains("الصافي"))
        assertTrue("سطور CRLF", csv.contains("\r\n"))
    }
    /**
     * تقرير الديون والتحصيل: كل دين مفتوح بيظهر، والدين المسدد بيظهر بس لو اتحصّل منه
     * في الفترة، والاتجاهين بيتجمعوا لوحدهم: تحصيل من الناس ≠ سداد لديوني.
     */
    @Test
    fun debtsReportKeepsTheTwoDirectionsApartInsideTheSamePeriod() {
        val debts = listOf(
            DebtEntity(id = 1, personName = "أحمد", direction = FinanceRepository.LENT, amount = 1000.0, paidAmount = 300.0, date = 1_000L),
            DebtEntity(id = 2, personName = "سارة", direction = FinanceRepository.BORROWED, amount = 500.0, paidAmount = 200.0, date = 1_000L),
            DebtEntity(id = 3, personName = "خالد", direction = FinanceRepository.LENT, amount = 200.0, paidAmount = 200.0, date = 1_000L, isSettled = true)
        )
        val payments = listOf(
            // داخل الفترة: ٣٠٠ اتحصّلوا من أحمد (مستحق لي)، و٢٠٠ سددتهم لسارة (مستحق عليّ)
            DebtPaymentEntity(id = 1, debtId = 1, amount = 300.0, date = 5_000L),
            DebtPaymentEntity(id = 2, debtId = 2, amount = 200.0, date = 6_000L),
            // برّه الفترة: مايتحسبش
            DebtPaymentEntity(id = 3, debtId = 1, amount = 100.0, date = 90_000L)
        )

        val report = ReportExtrasBuilder.debts(debts, payments, 4_000L, 10_000L)

        assertEquals("عدد الديون المسجلة", 3, report.debtsCount)
        assertEquals("اللي حصّلته من الناس", 300.0, report.collectedFromOthersInPeriod, 0.0001)
        assertEquals("اللي سددته لديوني", 200.0, report.paidToOthersInPeriod, 0.0001)
        assertTrue(
            "الاتجاهين مايتجمعوش في رقم واحد",
            report.collectedFromOthersInPeriod != report.paidToOthersInPeriod
        )
        assertEquals("صفين: دين مفتوح ودين عليه حركة في الفترة", 2, report.rows.size)
        assertTrue("المسدد من غير تحصيل في الفترة مش ظاهر", report.rows.none { it.personName == "خالد" })

        val lent = report.rows.first { it.personName == "أحمد" }
        assertEquals(1000.0, lent.amount, 0.0001)
        assertEquals(300.0, lent.paid, 0.0001)
        assertEquals(700.0, lent.remaining, 0.0001)
        assertEquals("التحصيل جوه الفترة بس", 300.0, lent.collectedInPeriod, 0.0001)
        assertTrue("الدين لسه مفتوح", !lent.isSettled)

        val borrowed = report.rows.first { it.personName == "سارة" }
        assertEquals(300.0, borrowed.remaining, 0.0001)
        assertEquals(200.0, borrowed.collectedInPeriod, 0.0001)
        assertEquals(FinanceRepository.BORROWED, borrowed.direction)
    }

    /** التصدير CSV فيه قسم الديون والتحصيل بنفس الأرقام. */
    @Test
    fun csvCarriesTheDebtAndCollectionSection() {
        val period = ReportPeriod.MONTH
        val (from, to) = ReportBuilder.rangeFor(period, LocalDate.parse("2026-12-17"))
        val data = ReportBuilder.build(
            period = period, from = from, to = to,
            transactions = emptyList(), tasks = emptyList(), habits = emptyList(),
            habitLogs = emptyList(), debts = emptyList(), sessions = emptyList(), currency = "ج.م"
        )
        val csv = CsvExporter.build(
            data,
            ReportExtras(
                debts = listOf(com.mindy.app.export.DebtReportRow("أحمد", FinanceRepository.LENT, 1000.0, 300.0, 700.0, 300.0, false)),
                collectedFromOthersInPeriod = 300.0,
                paidToOthersInPeriod = 200.0,
                debtsCount = 1
            )
        )
        assertTrue("عنوان القسم", csv.contains("الديون والتحصيل"))
        assertTrue("صف الدين", csv.contains("أحمد"))
        assertTrue("تحصيل من الناس", csv.contains("تحصيل من الناس في الفترة,300"))
        assertTrue("سداد لديوني", csv.contains("سداد لديوني في الفترة,200"))
    }
    /**
     * Excel: المبالغ والأعداد خلايا رقمية حقيقية (t="n" مع <v>)، والعناوين نص،
     * فالمستخدم يقدر يجمع ويفرز. الاختبار بيفك ملف XLSX نفسه ويقرا الخلايا.
     */
    @Test
    fun excelWritesAmountsAndCountsAsRealNumbersAndHeadersAsText() {
        val period = ReportPeriod.MONTH
        val (from, to) = ReportBuilder.rangeFor(period, LocalDate.parse("2026-12-17"))
        val data = ReportBuilder.build(
            period = period, from = from, to = to,
            transactions = listOf(
                TransactionEntity(type = FinanceRepository.EXPENSE, amount = 120.5, category = "طعام", date = millis("2026-12-03"))
            ),
            tasks = emptyList(), habits = emptyList(),
            habitLogs = emptyList(), debts = emptyList(), sessions = emptyList(), currency = "ج.م"
        )
        val extras = ReportExtras(
            attendance = listOf(com.mindy.app.export.AttendanceRow("المدرسة", 2, 1, 1)),
            debts = listOf(com.mindy.app.export.DebtReportRow("أحمد", FinanceRepository.LENT, 1000.0, 300.0, 700.0, 300.0, false)),
            collectedFromOthersInPeriod = 300.0,
            paidToOthersInPeriod = 200.0,
            debtsCount = 1
        )

        val sheets = com.mindy.app.export.ReportXlsx.sheets(data, extras)
        val names = sheets.map { it.name }
        assertTrue("شيت الديون", names.contains("الديون والتحصيل"))
        assertTrue("شيت المرتبات", names.contains("المرتبات"))
        assertTrue("شيت المقارنة", names.contains("المقارنة"))

        // النوع على مستوى الخلية
        val debtSheet = sheets.first { it.name == "الديون والتحصيل" }
        val debtRow = debtSheet.rows.first { row -> row.any { it is com.mindy.app.export.XlsxWriter.Cell.Text && it.value == "أحمد" } }
        assertTrue("اسم الشخص نص", debtRow[0] is com.mindy.app.export.XlsxWriter.Cell.Text)
        assertEquals(1000.0, (debtRow[2] as com.mindy.app.export.XlsxWriter.Cell.Number).value, 0.0001)
        assertEquals(700.0, (debtRow[4] as com.mindy.app.export.XlsxWriter.Cell.Number).value, 0.0001)
        val collectedRow = debtSheet.rows.first { row ->
            row.any { it is com.mindy.app.export.XlsxWriter.Cell.Text && it.value == "تحصيل من الناس في الفترة" }
        }
        assertEquals(300.0, (collectedRow[1] as com.mindy.app.export.XlsxWriter.Cell.Number).value, 0.0001)
        val paidRow = debtSheet.rows.first { row ->
            row.any { it is com.mindy.app.export.XlsxWriter.Cell.Text && it.value == "سداد لديوني في الفترة" }
        }
        assertEquals(200.0, (paidRow[1] as com.mindy.app.export.XlsxWriter.Cell.Number).value, 0.0001)

        // والنوع كمان في ملف الـ XLSX نفسه: بنفك الصفوف وندور على الصف اللي فيه العنوان
        val bytes = com.mindy.app.export.XlsxWriter.build(sheets)
        val xml = unzipEntry(bytes, "xl/worksheets/sheet1.xml")
        val rows = xml.split("<row ").drop(1)
        val headerRow = rows.first { it.contains(">البند<") }
        assertTrue("عنوان البند نص", headerRow.contains("t=\"inlineStr\""))
        val incomeRow = rows.first { it.contains("إجمالي الدخل") }
        assertTrue("خلية الدخل رقمية", incomeRow.contains("t=\"n\""))
        assertTrue("قيمة الدخل كرقم", incomeRow.contains("<v>0</v>"))
        val netRow = rows.first { it.contains("صافي الرصيد") }
        assertTrue("الصافي رقم سالب في ملف Excel: " + netRow, netRow.contains("<v>-120.50</v>"))
    }

    private fun unzipEntry(bytes: ByteArray, name: String): String {
        java.util.zip.ZipInputStream(bytes.inputStream()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name == name) return zip.readBytes().toString(Charsets.UTF_8)
                entry = zip.nextEntry
            }
        }
        error("العنصر $name مش موجود في الملف")
    }
}
