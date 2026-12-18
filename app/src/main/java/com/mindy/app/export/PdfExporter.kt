package com.mindy.app.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import com.mindy.app.util.Dates
import com.mindy.app.util.Money

/**
 * مُصدّر تقارير PDF يعمل بالكامل على الجهاز باستخدام واجهات أندرويد فقط.
 */
object PdfExporter {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2

    fun export(context: Context, uri: Uri, report: ReportData, extras: ReportExtras = ReportExtras()) {
        val document = PdfDocument()
        val writer = PageWriter(document)
        writer.start()

        writer.title("تقرير MINDY — ${report.periodLabel}")
        writer.subtitle("${report.fromLabel} - ${report.toLabel}")
        writer.subtitle("تاريخ الإنشاء: ${Dates.formatDateTime(report.generatedAt)}")
        writer.space(10f)

        writer.section("الملخص المالي")
        writer.row("إجمالي الدخل", Money.format(report.income, report.currency), 0xFF2E7D32.toInt())
        writer.row("إجمالي المصروفات", Money.format(report.expense, report.currency), 0xFFC62828.toInt())
        writer.row(
            "صافي الرصيد",
            Money.format(report.balance, report.currency),
            if (report.balance >= 0) 0xFF2E7D32.toInt() else 0xFFC62828.toInt()
        )
        writer.row("مستحق لي", Money.format(report.debtsLentRemaining, report.currency))
        writer.row("مستحق عليّ", Money.format(report.debtsBorrowedRemaining, report.currency))
        writer.space(10f)

        writer.section("توزيع المصروفات حسب التصنيف")
        if (report.expenseByCategory.isEmpty()) {
            writer.subtitle("لا توجد مصروفات في هذه الفترة.")
        } else {
            val max = report.expenseByCategory.maxOf { it.amount }.coerceAtLeast(1.0)
            report.expenseByCategory.forEach { item ->
                writer.bar(
                    item.category,
                    Money.format(item.amount, report.currency),
                    (item.amount / max).toFloat()
                )
            }
        }
        writer.space(10f)

        if (report.incomeByCategory.isNotEmpty()) {
            writer.section("مصادر الدخل")
            report.incomeByCategory.forEach { item ->
                writer.row(item.category, Money.format(item.amount, report.currency))
            }
            writer.space(10f)
        }

        writer.section("المهام")
        writer.row("مهام مكتملة في الفترة", report.tasksCompleted.toString())
        writer.row("مهام متبقية", report.tasksPending.toString())
        writer.row("مهام متأخرة", report.tasksOverdue.toString())
        writer.row("دقائق التركيز", report.focusMinutes.toString())
        writer.space(10f)

        writer.section("العادات")
        if (report.habits.isEmpty()) {
            writer.subtitle("لا توجد عادات مسجلة.")
        } else {
            report.habits.forEach { habit ->
                writer.row(
                    habit.name,
                    "${habit.doneDays}/${habit.targetDays} • ${habit.ratePercent}% • سلسلة ${habit.streak}"
                )
            }
        }

        writer.space(10f)
        writer.section("الحضور والغياب")
        if (extras.attendance.isEmpty()) {
            writer.subtitle("مفيش حضور أو غياب في الفترة دي.")
        } else {
            extras.attendance.forEach { row ->
                writer.row(row.jobName, "حضور ${row.present} • غياب ${row.absent} • راحة ${row.rest}")
            }
        }

        writer.space(10f)
        writer.section("السلف")
        if (extras.advances.isEmpty()) {
            writer.subtitle("مفيش حركة في الفترة دي.")
        } else {
            extras.advances.forEach { row ->
                writer.row(
                    row.jobName,
                    "الأصلي ${Money.format(row.original, report.currency)} • المسدد ${Money.format(row.repaid, report.currency)} • المتبقي ${Money.format(row.outstanding, report.currency)}"
                )
            }
        }

        writer.space(10f)
        writer.section("المرتبات")
        if (extras.jobs.isEmpty()) {
            writer.subtitle("مفيش حركة في الفترة دي.")
        } else {
            extras.jobs.forEach { row ->
                writer.row(
                    row.name,
                    "${row.days} يوم • ${Money.format(row.gross, report.currency)} • سلف ${Money.format(row.advances, report.currency)} • صافي ${Money.format(row.net, report.currency)}"
                )
            }
        }

        writer.space(10f)
        writer.section("الادخار والأهداف")
        if (extras.savings.isEmpty() && extras.savingsContributedInPeriod <= 0.0) {
            writer.subtitle("مفيش أهداف ادخار ولا مساهمات في الفترة دي.")
        } else {
            extras.savings.forEach { row ->
                writer.row(
                    row.name,
                    "${Money.format(row.saved, report.currency)} / ${Money.format(row.target, report.currency)} • ${row.percent}%"
                )
            }
            writer.row("مساهمات الفترة", Money.format(extras.savingsContributedInPeriod, report.currency))
        }

        writer.space(10f)
        writer.section("الديون والتحصيل")
        if (extras.debtsCount == 0) {
            writer.subtitle("مفيش ديون مسجلة.")
        } else {
            if (extras.debts.isEmpty()) writer.subtitle("مفيش ديون مفتوحة ولا تحصيل في الفترة دي.")
            extras.debts.forEach { row ->
                val direction = if (row.direction == com.mindy.app.data.repo.FinanceRepository.LENT) "مستحق لي" else "مستحق عليّ"
                writer.row(
                    "${row.personName} • $direction",
                    "مسدد ${Money.format(row.paid, report.currency)} من ${Money.format(row.amount, report.currency)} • متبقي ${Money.format(row.remaining, report.currency)}" +
                        if (row.collectedInPeriod > 0.0) " • حركة الفترة ${Money.format(row.collectedInPeriod, report.currency)}" else ""
                )
            }
            writer.row("تحصيل من الناس في الفترة", Money.format(extras.collectedFromOthersInPeriod, report.currency))
            writer.row("سداد لديوني في الفترة", Money.format(extras.paidToOthersInPeriod, report.currency))
        }

        extras.comparison?.let { comparison ->
            writer.space(10f)
            writer.section("مقارنة شهرية وسنوية")
            listOf(comparison.previous, comparison.currentYear, comparison.lastYear).forEach { totals ->
                writer.row(
                    totals.label,
                    "دخل ${Money.format(totals.income, report.currency)} • مصروفات ${Money.format(totals.expense, report.currency)} • صافي ${Money.format(totals.net, report.currency)}"
                )
            }
        }

        writer.space(14f)
        writer.subtitle("تم إنشاء هذا التقرير محليًا على الجهاز بواسطة MINDY.")
        writer.finish()

        val stream = context.contentResolver.openOutputStream(uri, "wt")
            ?: error("تعذر فتح الملف للكتابة")
        stream.use { document.writeTo(it) }
        document.close()
    }

    private class PageWriter(private val document: PdfDocument) {
        private var page: PdfDocument.Page? = null
        private var canvas: Canvas? = null
        private var y: Float = MARGIN.toFloat()
        private var pageNumber = 0

        private val textPaint = TextPaint().apply {
            isAntiAlias = true
            color = Color.BLACK
            typeface = Typeface.DEFAULT
        }

        fun start() {
            newPage()
        }

        private fun newPage() {
            page?.let { document.finishPage(it) }
            pageNumber++
            val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            val newPage = document.startPage(info)
            page = newPage
            canvas = newPage.canvas
            y = MARGIN.toFloat()
        }

        private fun ensureSpace(height: Float) {
            if (y + height > PAGE_HEIGHT - MARGIN) newPage()
        }

        private fun drawText(
            text: String,
            size: Float,
            bold: Boolean,
            color: Int = Color.BLACK,
            alignEnd: Boolean = true,
            left: Float = MARGIN.toFloat(),
            width: Int = CONTENT_WIDTH
        ): Float {
            textPaint.textSize = size
            textPaint.color = color
            textPaint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, textPaint, width)
                .setAlignment(if (alignEnd) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setIncludePad(false)
                .setLineSpacing(0f, 1.15f)
                .build()
            ensureSpace(layout.height.toFloat() + 2f)
            canvas?.save()
            canvas?.translate(left, y)
            layout.draw(canvas!!)
            canvas?.restore()
            y += layout.height + 2f
            return y
        }

        fun title(text: String) {
            ensureSpace(30f)
            drawText(text, 19f, true, 0xFFB8860B.toInt())
            y += 4f
        }

        fun subtitle(text: String) {
            drawText(text, 10.5f, false, 0xFF444444.toInt())
        }

        fun section(text: String) {
            ensureSpace(26f)
            y += 6f
            drawText(text, 13f, true, 0xFF111111.toInt())
            val c = canvas ?: return
            val paint = Paint().apply {
                color = 0xFFD4AF37.toInt()
                strokeWidth = 1.2f
            }
            c.drawLine(
                MARGIN.toFloat(),
                y + 2f,
                (PAGE_WIDTH - MARGIN).toFloat(),
                y + 2f,
                paint
            )
            y += 8f
        }

        fun row(label: String, value: String, valueColor: Int = Color.BLACK) {
            ensureSpace(20f)
            val c = canvas ?: return
            textPaint.textSize = 11f
            textPaint.color = Color.DKGRAY
            textPaint.typeface = Typeface.DEFAULT
            c.drawText(label, (PAGE_WIDTH - MARGIN).toFloat(), y + 12f, textPaint.also { it.textAlign = Paint.Align.RIGHT })
            textPaint.color = valueColor
            textPaint.typeface = Typeface.DEFAULT_BOLD
            c.drawText(value, MARGIN.toFloat(), y + 12f, textPaint.also { it.textAlign = Paint.Align.LEFT })
            textPaint.textAlign = Paint.Align.LEFT
            y += 18f
        }

        fun bar(label: String, value: String, fraction: Float) {
            ensureSpace(28f)
            val c = canvas ?: return
            textPaint.textSize = 10.5f
            textPaint.color = Color.DKGRAY
            textPaint.typeface = Typeface.DEFAULT
            c.drawText(label, (PAGE_WIDTH - MARGIN).toFloat(), y + 10f, textPaint.also { it.textAlign = Paint.Align.RIGHT })
            textPaint.color = Color.BLACK
            textPaint.typeface = Typeface.DEFAULT_BOLD
            c.drawText(value, MARGIN.toFloat(), y + 10f, textPaint.also { it.textAlign = Paint.Align.LEFT })
            textPaint.textAlign = Paint.Align.LEFT

            val trackTop = y + 14f
            val paint = Paint().apply { color = 0xFFEEEEEE.toInt() }
            c.drawRect(MARGIN.toFloat(), trackTop, (PAGE_WIDTH - MARGIN).toFloat(), trackTop + 6f, paint)
            paint.color = 0xFFD4AF37.toInt()
            val width = (CONTENT_WIDTH * fraction.coerceIn(0f, 1f))
            c.drawRect(
                (PAGE_WIDTH - MARGIN).toFloat() - width,
                trackTop,
                (PAGE_WIDTH - MARGIN).toFloat(),
                trackTop + 6f,
                paint
            )
            y += 26f
        }

        fun space(amount: Float) {
            y += amount
        }

        fun finish() {
            page?.let { document.finishPage(it) }
            page = null
            canvas = null
        }
    }
}
