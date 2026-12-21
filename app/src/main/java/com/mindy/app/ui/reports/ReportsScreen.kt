package com.mindy.app.ui.reports

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mindy.app.export.PdfExporter
import com.mindy.app.export.ReportData
import com.mindy.app.export.ReportPeriod
import com.mindy.app.export.ReportXlsx
import com.mindy.app.export.XlsxWriter
import com.mindy.app.ui.components.AreaChart
import com.mindy.app.ui.components.ColumnChart
import com.mindy.app.ui.components.DonutChart
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.MindyChip
import com.mindy.app.ui.components.MindyScaffold
import com.mindy.app.ui.components.ProgressLine
import com.mindy.app.ui.theme.DangerRed
import com.mindy.app.ui.theme.SuccessGreen
import com.mindy.app.util.Money
import com.mindy.app.util.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.mindy.app.ui.theme.Palette
import com.mindy.app.ui.i18n.trf
import com.mindy.app.ui.i18n.tr

@Composable
fun ReportsScreen() {
    val viewModel: ReportsViewModel = viewModel()
    val context = LocalContext.current
    val period by viewModel.period.collectAsStateWithLifecycle()
    val report by viewModel.report.collectAsStateWithLifecycle()
    val perJob by viewModel.perJob.collectAsStateWithLifecycle()
    val message by viewModel.exportMessage.collectAsStateWithLifecycle()
    val extras by viewModel.extras.collectAsStateWithLifecycle()
    val customFrom by viewModel.customFrom.collectAsStateWithLifecycle()
    val customTo by viewModel.customTo.collectAsStateWithLifecycle()
    val rangeLabel by viewModel.rangeLabel.collectAsStateWithLifecycle()
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> uri?.let { exportPdf(context, it, report, extras, scope, viewModel) } }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        uri?.let { target ->
            val csv = viewModel.csvForExport()
            if (csv == null) {
                viewModel.setMessage("التقرير لسه بيتجهّز، حاول تاني.")
            } else {
                runCatching {
                    context.contentResolver.openOutputStream(target)?.use { stream ->
                        stream.write(csv.toByteArray(Charsets.UTF_8))
                        stream.flush()
                    }
                }.onSuccess { viewModel.setMessage("تم تصدير CSV.") }
                    .onFailure { viewModel.setMessage("تعذر تصدير الملف.") }
            }
        }
    }

    val xlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri -> uri?.let { exportXlsx(context, it, report, extras, scope, viewModel) } }

    LaunchedEffect(message) {
        message?.let {
            context.toast(it)
            viewModel.clearMessage()
        }
    }

    MindyScaffold(
        title = tr("التقارير والإحصائيات"),
        subtitle = rangeLabel ?: tr("جاري الحساب"),
        actions = {
            Text(
                tr("تحديث"),
                color = Palette.current.accent,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .padding(end = 12.dp)
                    .background(Palette.current.surfaceVariant, RoundedCornerShape(20.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    ) { padding ->
        val data = report
        if (data == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(tr("جاري تجهيز التقرير..."), color = Palette.current.textSecondary)
            }
            return@MindyScaffold
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ReportPeriod.values().toList()) { item ->
                        MindyChip(item.label, period == item) { viewModel.setPeriod(item) }
                    }
                }
            }
            if (period == ReportPeriod.CUSTOM) {
                item {
                    val today = java.time.LocalDate.now()
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                android.app.DatePickerDialog(
                                    context,
                                    { _, year, month, day ->
                                        viewModel.setCustomFrom(java.time.LocalDate.of(year, month + 1, day))
                                    },
                                    customFrom.year,
                                    customFrom.monthValue - 1,
                                    customFrom.dayOfMonth
                                ).show()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                tr("من") + ": " + customFrom.format(java.time.format.DateTimeFormatter.ofPattern("d/M/yyyy")),
                                color = Palette.current.accent
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                android.app.DatePickerDialog(
                                    context,
                                    { _, year, month, day ->
                                        viewModel.setCustomTo(java.time.LocalDate.of(year, month + 1, day))
                                    },
                                    customTo.year,
                                    customTo.monthValue - 1,
                                    customTo.dayOfMonth
                                ).show()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                tr("إلى") + ": " + customTo.format(java.time.format.DateTimeFormatter.ofPattern("d/M/yyyy")),
                                color = Palette.current.accent
                            )
                        }
                    }
                }
            }
            item {
                MindyCard(highlighted = true) {
                    Text(tr("الملخص المالي"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
                    Spacer(Modifier.height(8.dp))
                    SummaryRow(tr("الدخل"), moneyOf(data.income, data.currency), SuccessGreen)
                    SummaryRow(tr("المصروفات"), moneyOf(data.expense, data.currency), DangerRed)
                    SummaryRow(
                        tr("الصافي"),
                        moneyOf(data.balance, data.currency),
                        if (data.balance >= 0) SuccessGreen else DangerRed
                    )
                }
            }
            if (extras.jobsCount > 0) {
                item {
                    MindyCard {
                        Text(tr("تقرير الحضور والغياب"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
                        Spacer(Modifier.height(8.dp))
                        if (extras.attendance.isEmpty()) {
                            Text(
                                tr("مفيش حركة في الفترة دي"),
                                style = MaterialTheme.typography.bodySmall,
                                color = Palette.current.textSecondary
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(tr("الوظيفة"), style = MaterialTheme.typography.labelSmall, color = Palette.current.textTertiary)
                            Text(tr("حضور / غياب / راحة"), style = MaterialTheme.typography.labelSmall, color = Palette.current.textTertiary)
                        }
                        extras.attendance.forEach { row ->
                            ReportBlock(
                                label = row.jobName,
                                values = listOf(
                                    tr("حضور") to row.present.toString(),
                                    tr("غياب") to row.absent.toString(),
                                    tr("راحة") to row.rest.toString()
                                ),
                                valueColor = Palette.current.textPrimary
                            )
                        }
                    }
                }
            }
            if (extras.jobsCount > 0) {
                item {
                    MindyCard {
                        Text(tr("تقرير السلف"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
                        Spacer(Modifier.height(8.dp))
                        if (extras.advances.isEmpty()) {
                            Text(
                                tr("مفيش حركة في الفترة دي"),
                                style = MaterialTheme.typography.bodySmall,
                                color = Palette.current.textSecondary
                            )
                        }
                        extras.advances.forEach { row ->
                            ReportBlock(
                                label = row.jobName,
                                values = listOf(
                                    tr("أصلي") to moneyOf(row.original, data.currency),
                                    tr("مسدد") to moneyOf(row.repaid, data.currency),
                                    tr("متبقي") to moneyOf(row.outstanding, data.currency)
                                ),
                                valueColor = Palette.current.textPrimary
                            )
                        }
                    }
                }
            }
            if (extras.jobsCount > 0) {
                item {
                    MindyCard {
                        Text(tr("تقرير المرتبات"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
                        Spacer(Modifier.height(8.dp))
                        if (extras.jobs.isEmpty()) {
                            Text(
                                tr("مفيش حركة في الفترة دي"),
                                style = MaterialTheme.typography.bodySmall,
                                color = Palette.current.textSecondary
                            )
                        }
                        extras.jobs.forEach { row ->
                            ReportBlock(
                                label = row.name,
                                values = listOf(
                                    tr("أيام") to row.days.toString(),
                                    tr("الأجر") to moneyOf(row.gross, data.currency),
                                    tr("السلف") to moneyOf(row.advances, data.currency),
                                    tr("الصافي") to moneyOf(row.net, data.currency)
                                ),
                                valueColor = Palette.current.textPrimary
                            )
                        }
                    }
                }
            }
            if (extras.savings.isNotEmpty() || extras.savingsContributedInPeriod > 0.0) {
                item {
                    MindyCard {
                        Text(tr("تقرير الادخار والأهداف"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
                        Spacer(Modifier.height(8.dp))
                        extras.savings.forEach { row ->
                            SummaryRow(
                                row.name,
                                moneyOf(row.saved, data.currency) + " / " + moneyOf(row.target, data.currency) + " • ${row.percent}%",
                                Palette.current.textPrimary
                            )
                            ProgressLine(fraction = row.percent / 100f, height = 6)
                            Spacer(Modifier.height(6.dp))
                        }
                        SummaryRow(
                            tr("مساهمات الفترة"),
                            moneyOf(extras.savingsContributedInPeriod, data.currency),
                            SuccessGreen
                        )
                    }
                }
            }
            if (extras.debtsCount > 0) {
                item {
                    MindyCard {
                        Text(tr("تقرير الديون والتحصيل"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
                        Spacer(Modifier.height(8.dp))
                        if (extras.debts.isEmpty()) {
                            Text(
                                tr("مفيش ديون مفتوحة ولا تحصيل في الفترة دي"),
                                style = MaterialTheme.typography.bodySmall,
                                color = Palette.current.textSecondary
                            )
                        }
                        extras.debts.forEach { row ->
                            val direction = if (row.direction == com.mindy.app.data.repo.FinanceRepository.LENT) tr("مستحق لي") else tr("مستحق عليّ")
                            SummaryRow(
                                "${row.personName} • $direction",
                                moneyOf(row.paid, data.currency) + " / " + moneyOf(row.amount, data.currency),
                                if (row.isSettled) SuccessGreen else Palette.current.textPrimary
                            )
                            Text(
                                trf("متبقي %s", moneyOf(row.remaining, data.currency)) +
                                    if (row.collectedInPeriod > 0.0) " • " + trf("تحصيل الفترة %s", moneyOf(row.collectedInPeriod, data.currency)) else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = Palette.current.textTertiary
                            )
                            Spacer(Modifier.height(6.dp))
                        }
                        SummaryRow(
                            tr("تحصيل من الناس في الفترة"),
                            moneyOf(extras.collectedFromOthersInPeriod, data.currency),
                            SuccessGreen
                        )
                        SummaryRow(
                            tr("سداد لديوني في الفترة"),
                            moneyOf(extras.paidToOthersInPeriod, data.currency),
                            SuccessGreen
                        )
                    }
                }
            }
            extras.comparison?.let { comparison ->
                item {
                    MindyCard {
                        Text(tr("مقارنة شهرية وسنوية"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
                        Spacer(Modifier.height(8.dp))
                        listOf(comparison.previous, comparison.currentYear, comparison.lastYear).forEach { totals ->
                            ReportBlock(
                                label = totals.label,
                                values = listOf(
                                    tr("الدخل") to moneyOf(totals.income, data.currency),
                                    tr("المصروفات") to moneyOf(totals.expense, data.currency),
                                    tr("الصافي") to moneyOf(totals.net, data.currency)
                                ),
                                valueColor = if (totals.net >= 0) SuccessGreen else DangerRed
                            )
                        }
                    }
                }
            }
            if (perJob.isNotEmpty()) {
                item {
                    MindyCard {
                        Text(
                            tr("تقرير الوظائف"),
                            style = MaterialTheme.typography.titleMedium,
                            color = Palette.current.accent
                        )
                        Spacer(Modifier.height(8.dp))
                        perJob.forEach { row ->
                            Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                Text(row.name, style = MaterialTheme.typography.titleSmall, color = Palette.current.textPrimary)
                                Text(
                                    trf(
                                        "%d يوم • أجر: %s • سلف: %s • صافي: %s",
                                        row.days,
                                        moneyOf(row.gross, data.currency),
                                        moneyOf(row.advances, data.currency),
                                        moneyOf(row.net, data.currency)
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Palette.current.textSecondary
                                )
                            }
                        }
                    }
                }
            }
            item {
                MindyCard {
                    Text(tr("توزيع المصروفات"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
                    Spacer(Modifier.height(8.dp))
                    if (data.expenseByCategory.isEmpty()) {
                        Text(tr("لا توجد مصروفات في هذه الفترة."), style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary)
                    } else {
                        DonutChart(
                            slices = data.expenseByCategory.map { it.category to it.amount },
                            colors = com.mindy.app.ui.theme.EventColors,
                            centerValue = moneyOf(data.expense, data.currency),
                            centerLabel = tr("إجمالي المصروف")
                        )
                        Spacer(Modifier.height(10.dp))
                        val max = data.expenseByCategory.maxOf { it.amount }.coerceAtLeast(1.0)
                        data.expenseByCategory.forEach { item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(item.category, style = MaterialTheme.typography.bodySmall, color = Palette.current.textPrimary)
                                Text(
                                    moneyOf(item.amount, data.currency),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Palette.current.textSecondary
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            ProgressLine(fraction = (item.amount / max).toFloat(), height = 6)
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
            }
            item {
                MindyCard {
                    Text(tr("الإنفاق اليومي"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
                    Spacer(Modifier.height(10.dp))
                    if (data.expenseByDay.isEmpty()) {
                        Text(tr("لا توجد مصروفات مسجلة في هذه الفترة."), style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary)
                    } else {
                        AreaChart(values = data.expenseByDay.map { it.amount })
                        Spacer(Modifier.height(12.dp))
                        val lastSeven = data.expenseByDay.takeLast(7)
                        ColumnChart(
                            bars = lastSeven.map { day ->
                                val label = com.mindy.app.util.Dates.dateOfEpochDay(day.epochDay).dayOfMonth.toString()
                                label to day.amount
                            }
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "أعمدة آخر ${lastSeven.size} يوماً إنفاقاً، والخط يعرض اتجاه الفترة كاملة.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Palette.current.textTertiary
                        )
                    }
                }
            }
            item {
                MindyCard {
                    Text(tr("المهام والتركيز"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
                    Spacer(Modifier.height(8.dp))
                    SummaryRow(tr("مكتملة في الفترة"), data.tasksCompleted.toString(), Palette.current.textPrimary)
                    SummaryRow(tr("متبقية"), data.tasksPending.toString(), Palette.current.textPrimary)
                    SummaryRow(tr("متأخرة"), data.tasksOverdue.toString(), if (data.tasksOverdue > 0) DangerRed else Palette.current.textPrimary)
                    SummaryRow(tr("دقائق التركيز"), data.focusMinutes.toString(), Palette.current.textPrimary)
                    SummaryRow(tr("مستحق لي"), moneyOf(data.debtsLentRemaining, data.currency), SuccessGreen)
                    SummaryRow(tr("مستحق عليّ"), moneyOf(data.debtsBorrowedRemaining, data.currency), DangerRed)
                }
            }
            item {
                MindyCard {
                    Text(tr("العادات"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
                    Spacer(Modifier.height(8.dp))
                    if (data.habits.isEmpty()) {
                        Text(tr("لا توجد عادات."), style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary)
                    } else {
                        data.habits.forEach { habit ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(habit.name, style = MaterialTheme.typography.bodySmall, color = Palette.current.textPrimary)
                                Text(
                                    "${habit.doneDays}/${habit.targetDays} • ${habit.ratePercent}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Palette.current.textSecondary
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            ProgressLine(fraction = habit.ratePercent / 100f, height = 6)
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { pdfLauncher.launch("mindy-report-${System.currentTimeMillis()}.pdf") },
                        colors = ButtonDefaults.buttonColors(containerColor = Palette.current.accent, contentColor = com.mindy.app.ui.theme.Palette.current.background),
                        modifier = Modifier.weight(1f)
                    ) { Text(tr("تصدير PDF")) }
                    OutlinedButton(
                        onClick = { xlsxLauncher.launch("mindy-report-${System.currentTimeMillis()}.xlsx") },
                        modifier = Modifier.weight(1f)
                    ) { Text(tr("تصدير Excel"), color = Palette.current.accent) }
                    OutlinedButton(
                        onClick = { csvLauncher.launch("mindy-report-${System.currentTimeMillis()}.csv") },
                        modifier = Modifier.weight(1f)
                    ) { Text(tr("تصدير CSV"), color = Palette.current.accent) }
                }
            }
            item {
                Text(
                    tr("التقارير تُنشأ داخل الجهاز بالكامل بدون أي اتصال بالإنترنت."),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textTertiary
                )
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}


/** سطر تقرير مرتّب: العنوان في سطر، والقيم تحته، فمفيش تراكب مهما كبر الخط. */
@Composable
private fun ReportBlock(label: String, values: List<Pair<String, String>>, valueColor: androidx.compose.ui.graphics.Color) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Palette.current.textPrimary)
        values.forEach { (name, value) ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(name, style = MaterialTheme.typography.labelSmall, color = Palette.current.textSecondary)
                Text(value, style = MaterialTheme.typography.labelMedium, color = valueColor)
            }
        }
    }
}

/** مبلغ بمسافة غير قابلة للكسر بين الرقم والوحدة، فالوحدة ما تنزلش سطر لوحدها. */
private fun moneyOf(value: Double, currency: String): String =
    Money.format(value, currency).replace(" ", "\u00A0")

@Composable
private fun SummaryRow(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = color)
    }
}

private fun exportPdf(
    context: Context,
    uri: Uri,
    report: ReportData?,
    extras: com.mindy.app.export.ReportExtras,
    scope: kotlinx.coroutines.CoroutineScope,
    viewModel: ReportsViewModel
) {
    if (report == null) {
        viewModel.setMessage(tr("التقرير لم يُجهّز بعد."))
        return
    }
    scope.launch {
        try {
            withContext(Dispatchers.IO) { PdfExporter.export(context, uri, report, extras) }
            viewModel.setMessage(tr("تم تصدير ملف PDF بنجاح."))
        } catch (e: Exception) {
            viewModel.setMessage("تعذر تصدير PDF: ${e.message}")
        }
    }
}

private fun exportXlsx(
    context: Context,
    uri: Uri,
    report: ReportData?,
    extras: com.mindy.app.export.ReportExtras,
    scope: kotlinx.coroutines.CoroutineScope,
    viewModel: ReportsViewModel
) {
    if (report == null) {
        viewModel.setMessage(tr("التقرير لم يُجهّز بعد."))
        return
    }
    scope.launch {
        try {
            val bytes = withContext(Dispatchers.Default) {
                XlsxWriter.build(ReportXlsx.sheets(report, extras))
            }
            withContext(Dispatchers.IO) {
                val stream = context.contentResolver.openOutputStream(uri, "wt")
                    ?: error(tr("تعذر فتح الملف للكتابة"))
                stream.use { it.write(bytes) }
            }
            viewModel.setMessage(tr("تم تصدير ملف Excel بنجاح."))
        } catch (e: Exception) {
            viewModel.setMessage("تعذر تصدير Excel: ${e.message}")
        }
    }
}
