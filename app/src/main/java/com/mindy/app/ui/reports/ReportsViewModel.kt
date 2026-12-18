package com.mindy.app.ui.reports

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mindy.app.MindyApp
import com.mindy.app.export.ReportBuilder
import com.mindy.app.export.ReportData
import com.mindy.app.export.ReportPeriod
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

class ReportsViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as MindyApp).container
    private val financeRepo = container.financeRepo
    private val taskRepo = container.taskRepo
    private val habitRepo = container.habitRepo
    private val focusRepo = container.focusRepo
    private val settingsRepo = container.settings

    private val _period = MutableStateFlow(ReportPeriod.MONTH)
    val period: StateFlow<ReportPeriod> = _period.asStateFlow()

    private val _report = MutableStateFlow<ReportData?>(null)
    val report: StateFlow<ReportData?> = _report.asStateFlow()

    /** تقرير لكل وظيفة على حدة للشهر الحالي: أيام، أجر، سلف، صافي. */
    data class JobPayRow(
        val name: String,
        val days: Int,
        val gross: Double,
        val advances: Double,
        val net: Double
    )

    private val _perJob = MutableStateFlow<List<JobPayRow>>(emptyList())
    val perJob: StateFlow<List<JobPayRow>> = _perJob.asStateFlow()

    private val _exportMessage = MutableStateFlow<String?>(null)
    val exportMessage: StateFlow<String?> = _exportMessage.asStateFlow()

    /** الأرقام الجديدة: الحضور والغياب، السلف والمرتبات، الادخار، والمقارنة. */
    private val _extras = MutableStateFlow(com.mindy.app.export.ReportExtras())
    val extras: StateFlow<com.mindy.app.export.ReportExtras> = _extras.asStateFlow()

    /** الفترة المخصصة من/إلى، بترويسة أيام كاملة. */
    private val _customFrom = MutableStateFlow(LocalDate.now().withDayOfMonth(1))
    val customFrom: StateFlow<LocalDate> = _customFrom.asStateFlow()

    private val _customTo = MutableStateFlow(LocalDate.now())
    val customTo: StateFlow<LocalDate> = _customTo.asStateFlow()

    /** عنوان الفترة المختصر: «شهري • 1–31 ديسمبر 2026». */
    private val _rangeLabel = MutableStateFlow<String?>(null)
    val rangeLabel: StateFlow<String?> = _rangeLabel.asStateFlow()

    init {
        refresh()
    }

    fun setPeriod(value: ReportPeriod) {
        _period.value = value
        refresh()
    }

    /** تغيير بداية الفترة المخصصة؛ لو بقت بعد النهاية بنظبّط النهاية معاها. */
    fun setCustomFrom(value: LocalDate) {
        _customFrom.value = value
        if (_customTo.value < value) _customTo.value = value
        if (_period.value == ReportPeriod.CUSTOM) refresh()
    }

    fun setCustomTo(value: LocalDate) {
        _customTo.value = value
        if (_customFrom.value > value) _customFrom.value = value
        if (_period.value == ReportPeriod.CUSTOM) refresh()
    }

    /** مدى الفترة المختارة بالمللي ثانية، للفترة المخصصة أو للفترات الجاهزة. */
    private fun rangeNow(): Pair<Long, Long> = if (_period.value == ReportPeriod.CUSTOM) {
        ReportBuilder.customRange(_customFrom.value, _customTo.value)
    } else {
        ReportBuilder.rangeFor(_period.value, LocalDate.now())
    }

    fun clearMessage() { _exportMessage.value = null }

    fun setMessage(message: String) { _exportMessage.value = message }

    /** مهمة التحديث الحالية: بتتلغي قبل كل تحديث جديد عشان نتيجة فترة قديمة ما تكتبش فوق الجديدة. */
    private var refreshJob: kotlinx.coroutines.Job? = null

    fun refresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val period = _period.value
            val (from, to) = rangeNow()
            _rangeLabel.value = period.label + " • " + ReportBuilder.compactRangeLabel(
                com.mindy.app.util.Dates.toLocalDate(from),
                com.mindy.app.util.Dates.toLocalDate(to)
            )
            val currency = settingsRepo.settings.first().currency
            runCatching { refreshPerJob(from, to) }
            runCatching { refreshExtras(from, to, period) }
            _report.value = ReportBuilder.build(
                period = period,
                from = from,
                to = to,
                transactions = financeRepo.allTransactions(),
                tasks = taskRepo.all(),
                habits = habitRepo.allHabits(),
                habitLogs = habitRepo.allLogs(),
                debts = financeRepo.allDebts(),
                sessions = focusRepo.all(),
                currency = currency
            )
        }
    }

    /**
     * الأرقام الجديدة كلها من السجلات الحقيقية: الحضور والغياب والسلف والمرتب لكل وظيفة،
     * الادخار والأهداف، ومقارنة بالفترة السابقة والشهر/السنة.
     */
    private suspend fun refreshExtras(from: Long, to: Long, period: ReportPeriod) {
        val jobs = container.jobRepo.all()
        val entries = container.workRepo.all()
        val advances = container.workRepo.allAdvances()
        val fromDay = com.mindy.app.util.Dates.toLocalDate(from).toEpochDay()
        val toDay = com.mindy.app.util.Dates.toLocalDate(to).toEpochDay()
        val transactions = financeRepo.allTransactions()
        val goals = container.savingsRepo.all()
        val allDebts = financeRepo.allDebts()
        val debtPayments = container.debtPaymentRepo.all()
        val contributions = container.database.savingsContributionDao().all()

        val (savingsRows, contributed) =
            com.mindy.app.export.ReportExtrasBuilder.savings(goals, contributions, from, to)

        val debtReport = com.mindy.app.export.ReportExtrasBuilder.debts(allDebts, debtPayments, from, to)

        // مقارنة: الفترة السابقة بنفس طول الفترة الحالية، والسنة الحالية مقابل اللي فاتت.
        val length = (to - from).coerceAtLeast(1L)
        val previousFrom = from - length
        val previousTo = from - 1
        val year = java.time.Year.now().value
        val zone = java.time.ZoneId.systemDefault()
        fun yearRange(y: Int): Pair<Long, Long> {
            val start = java.time.LocalDate.of(y, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
            val end = java.time.LocalDate.of(y, 12, 31).atTime(23, 59, 59).atZone(zone).toInstant().toEpochMilli()
            return start to end
        }
        val (cyFrom, cyTo) = yearRange(year)
        val (lyFrom, lyTo) = yearRange(year - 1)
        val comparison = com.mindy.app.export.ComparisonBlock(
            previous = com.mindy.app.export.ReportExtrasBuilder.totals(
                com.mindy.app.ui.i18n.tr("الفترة السابقة"), transactions, previousFrom, previousTo
            ),
            currentYear = com.mindy.app.export.ReportExtrasBuilder.totals(
                com.mindy.app.ui.i18n.trf("سنة %s", year.toString()), transactions, cyFrom, cyTo
            ),
            lastYear = com.mindy.app.export.ReportExtrasBuilder.totals(
                com.mindy.app.ui.i18n.trf("سنة %s", (year - 1).toString()), transactions, lyFrom, lyTo
            )
        )

        _extras.value = com.mindy.app.export.ReportExtras(
            attendance = com.mindy.app.export.ReportExtrasBuilder.attendance(entries, jobs, fromDay, toDay),
            advances = com.mindy.app.export.ReportExtrasBuilder.advances(advances, jobs, fromDay, toDay),
            jobs = com.mindy.app.export.ReportExtrasBuilder.jobs(entries, advances, jobs, fromDay, toDay),
            savings = savingsRows,
            savingsContributedInPeriod = contributed,
            comparison = comparison,
            jobsCount = jobs.size,
            debts = debtReport.rows,
            collectedFromOthersInPeriod = debtReport.collectedFromOthersInPeriod,
            paidToOthersInPeriod = debtReport.paidToOthersInPeriod,
            debtsCount = debtReport.debtsCount
        )
    }

    /** CSV للتقرير الحالي بنفس الأرقام المعروضة على الشاشة. */
    fun csvForExport(): String? {
        val data = _report.value ?: return null
        return com.mindy.app.export.CsvExporter.build(data, _extras.value)
    }

    /**
     * تقرير الوظائف بيتبع الفترة المختارة زي باقي الأقسام، وكل وظيفة على حدة:
     * أيام الحضور والأجر والسلف والصافي من نفس السجلات اللي الرسم بيقراها.
     */
    private suspend fun refreshPerJob(from: Long, to: Long) {
        val jobs = container.jobRepo.all()
        val entries = container.workRepo.all()
        val advances = container.workRepo.allAdvances()
        val fromDay = com.mindy.app.util.Dates.toLocalDate(from).toEpochDay()
        val toDay = com.mindy.app.util.Dates.toLocalDate(to).toEpochDay()
        _perJob.value = com.mindy.app.export.ReportExtrasBuilder
            .jobs(entries, advances, jobs, fromDay, toDay)
            .map { JobPayRow(name = it.name, days = it.days, gross = it.gross, advances = it.advances, net = it.net) }
    }
}
