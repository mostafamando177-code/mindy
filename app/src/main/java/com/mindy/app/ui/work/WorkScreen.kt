package com.mindy.app.ui.work

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mindy.app.data.db.WorkAdvanceEntity
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.data.prefs.WorkSchedule
import com.mindy.app.ui.calendar.WorkScheduleCard
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.MindyChip
import com.mindy.app.ui.components.MindyScaffold
import com.mindy.app.ui.components.MindyTextField
import com.mindy.app.ui.components.pickDate
import com.mindy.app.ui.components.pickTime
import com.mindy.app.ui.theme.DangerRed
import com.mindy.app.ui.theme.Palette
import com.mindy.app.util.Dates
import com.mindy.app.util.WorkPay
import com.mindy.app.util.toast
import java.time.LocalDate
import java.time.YearMonth
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.i18n.trf

@Composable
fun WorkScreen() {
    val viewModel: WorkViewModel = viewModel()
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val advances by viewModel.advances.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val jobs by viewModel.jobs.collectAsStateWithLifecycle()
    val auditRecent by viewModel.auditRecent.collectAsStateWithLifecycle()
    val selectedJobId by viewModel.selectedJobId.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    // كل حساب في الشاشة يخص الوظيفة المختارة: الأجر والسلف والتقويم لا تختلط بين وظيفتين.
    val adjustments by viewModel.adjustments.collectAsStateWithLifecycle()
    val jobEntries = entries.filter { it.jobId == selectedJobId }
    val jobAdvances = advances.filter { it.jobId == selectedJobId }
    val context = LocalContext.current

    androidx.compose.runtime.LaunchedEffect(message) {
        message?.let { context.toast(it); viewModel.clearMessage() }
    }
    val today = LocalDate.now()
    val streak = viewModel.streakForSelectedJob(today)
    // الشهر المعروض: الملخص والمرتب وسجل الحضور كلهم بيتبعوه، فالأرقام متفقة مع بعضها.
    var browsedMonth by remember { mutableStateOf(viewModel.periodForPayday()) }
    val period = browsedMonth
    // ملخّص لكل وظيفة على حدة: عرض فقط، ونفس دوال الحساب المستخدمة في تفاصيل الوظيفة المختارة.
    val jobSummaries = jobs.map { job ->
        val entriesOfJob = entries.filter { it.jobId == job.id }
        val advancesOfJob = advances.filter { it.jobId == job.id }
        WorkJobSummary(
            name = job.name,
            days = WorkPay.daysIn(entriesOfJob, period),
            payable = WorkPay.payableExpected(entriesOfJob, advancesOfJob, period)
        )
    }
    val gross = WorkPay.expectedFor(jobEntries, period)
    val deducted = WorkPay.advancesIn(jobAdvances, period)
    val payable = WorkPay.payableExpected(jobEntries, jobAdvances, period)
    val shortfall = WorkPay.shortfall(jobEntries, jobAdvances, period)
    val days = WorkPay.daysIn(jobEntries, period)
    val restCount = WorkPay.restDaysIn(jobEntries, period)
    val nextPayday = WorkPay.nextPayday(today, settings.paydayDay)

    var rateText by remember(settings.workDailyRate, selectedJobId) {
        val effective = viewModel.effectiveDailyRate()
        mutableStateOf(if (effective > 0) trim(effective) else "")
    }
    var paydayText by remember(settings.paydayDay) { mutableStateOf(settings.paydayDay.toString()) }
    var addingAdvance by remember { mutableStateOf(false) }
    var addingReward by remember { mutableStateOf(false) }
    var addingDeduction by remember { mutableStateOf(false) }
    var repayingAdvance by remember { mutableStateOf<com.mindy.app.data.db.WorkAdvanceEntity?>(null) }
    var calMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDays by remember { mutableStateOf<Set<Long>>(emptySet()) }

    // محرر يوم واحد: يصلح لتسجيل اليوم أو تعديل أي يوم فات
    var editDate by remember { mutableStateOf(today) }
    val existing = jobEntries.firstOrNull { it.epochDay == editDate.toEpochDay() }
    var mode by remember(existing) { mutableStateOf(when {
        existing == null -> "WORK"
        existing.isRest -> "REST"
        else -> "WORK"
    }) }
    var checkIn by remember(existing) { mutableStateOf(existing?.checkInMinute ?: -1) }
    var checkOut by remember(existing) { mutableStateOf(existing?.checkOutMinute ?: -1) }

    MindyScaffold(
        title = tr("الشغل"),
        subtitle = tr("الحضور والأجر والسلف"),
        actions = {
            Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                Text(com.mindy.app.ui.i18n.trf("استريك: %s", streak), style = MaterialTheme.typography.labelMedium, color = Palette.current.accent)
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // توضيح الاستريك: مكانه هنا مش في الشريط العلوي — الشريط ضيق والسطر كان بيتقص.
            // بيختفي لو جدول الشغل موقوف أو مفيش أيام محددة.
            val selectedJobNow = jobs.firstOrNull { it.id == selectedJobId }
            val workScheduleNow = com.mindy.app.util.JobScheduleResolver.schedule(selectedJobNow, settings.workSchedule)
            if (workScheduleNow.enabled && workScheduleNow.days.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.fillMaxWidth().testTag("work_streak_work_days_line")) {
                        Text(
                            tr("السلسلة بتعد أيام الشغل المجدولة بس:"),
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.current.textTertiary
                        )
                        Text(
                            workScheduleNow.daysLabel(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.current.textTertiary
                        )
                    }
                }
            }
            if (jobs.size > 1) {
                item {
                    MindyCard {
                        Text(tr("الوظيفة"), style = MaterialTheme.typography.titleSmall, color = Palette.current.accent)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            jobs.forEach { job ->
                                MindyChip(
                                    text = com.mindy.app.ui.i18n.jobDisplayName(job),
                                    selected = job.id == selectedJobId,
                                    modifier = Modifier.testTag("work_job_${job.id}")
                                ) { viewModel.selectJob(job.id) }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            tr("الحضور والسلف في الصفحة دي تخص الوظيفة المختارة."),
                            style = MaterialTheme.typography.labelSmall,
                            color = Palette.current.textTertiary
                        )
                    }
                }
            }
            item {
                MindyCard {
                    Text(tr("تقويم الحضور"), style = MaterialTheme.typography.titleSmall, color = Palette.current.accent)
                    Spacer(Modifier.height(6.dp))
                    WorkMonthCalendar(
                        month = calMonth,
                        entries = jobEntries,
                        selectedDays = selectedDays,
                        onToggleDay = { date ->
                            val key = date.toEpochDay()
                            selectedDays = if (selectedDays.contains(key)) selectedDays - key else selectedDays + key
                        },
                        onPreviousMonth = { calMonth = calMonth.minusMonths(1) },
                        onNextMonth = { calMonth = calMonth.plusMonths(1) },
                        onApply = { status ->
                            viewModel.applyStatus(selectedDays, status)
                            selectedDays = emptySet()
                        }
                    )
                }
            }
            item {
                MindyCard {
                    Text(tr("تسجيل يوم"), style = MaterialTheme.typography.titleSmall, color = Palette.current.accent)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        com.mindy.app.ui.i18n.trf("اليوم المختار: %s", Dates.formatDate(Dates.startOfDay(editDate))),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.current.textPrimary,
                        modifier = Modifier
                            .clickable {
                                pickDate(context = context, initialMillis = Dates.startOfDay(editDate)) { millis ->
                                    editDate = Dates.toLocalDate(millis)
                                }
                            }
                            .testTag("work_pick_date")
                    )
                    Text(
                        tr("اضغط التاريخ لتعديل أي يوم فات."),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textTertiary
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MindyChip(tr("يوم عمل"), mode == "WORK") { mode = "WORK" }
                        MindyChip(tr("يوم راحة"), mode == "REST") { mode = "REST" }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (mode == "WORK") {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TimeButton(tr("الحضور"), checkIn, "work_check_in") { h, m -> checkIn = h * 60 + m }
                            TimeButton(tr("الانصراف"), checkOut, "work_check_out") { h, m -> checkOut = h * 60 + m }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            com.mindy.app.ui.i18n.trf("أجر اليوم: %s %s", trim(if (existing != null && !existing.isRest) existing.dayRate else viewModel.effectiveDailyRate()), settings.currency),
                            style = MaterialTheme.typography.labelMedium,
                            color = Palette.current.textSecondary
                        )
                    } else {
                        Text(
                            tr("يوم الراحة بلا أجر: المتوقع يقل بأجر يوم واحد عن لو اشتغلت، والاستريك ما بيتقطعش."),
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.current.textSecondary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            when {
                                existing == null -> tr("لا يوجد تسجيل لهذا اليوم")
                                existing!!.isRest -> tr("مسجّل: يوم راحة")
                                else -> tr("مسجّل: يوم عمل — الحفظ يعدّل نفس اليوم")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Palette.current.textTertiary,
                            modifier = Modifier.weight(1f)
                        )
                        if (existing != null) {
                            TextButton(onClick = { viewModel.deleteAttendance(existing!!) }) {
                                Text(tr("مسح"), color = DangerRed)
                            }
                        }
                        TextButton(
                            onClick = {
                                if (mode == "REST") {
                                    viewModel.saveRest(editDate)
                                } else {
                                    viewModel.saveAttendance(
                                        date = editDate,
                                        checkInMinute = checkIn,
                                        checkOutMinute = checkOut,
                                        rate = viewModel.effectiveDailyRate()
                                    )
                                }
                            },
                            modifier = Modifier.testTag("work_save_day")
                        ) {
                            Text(if (existing == null) tr("حفظ") else tr("تحديث"), color = Palette.current.accent)
                        }
                    }
                }
            }

            item {
                MindyCard(highlighted = true) {
                    Text(tr("المتوقع يوم القبض"), style = MaterialTheme.typography.titleSmall, color = Palette.current.accent)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        com.mindy.app.ui.i18n.trf("يوم القبض: %s", Dates.formatDate(Dates.startOfDay(nextPayday))),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.current.textPrimary
                    )
                    Text(
                        com.mindy.app.ui.i18n.trf("الفترة المحسوبة: %s", WorkPay.periodLabel(period)),
                        style = MaterialTheme.typography.labelMedium,
                        color = Palette.current.textSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    CalcRow(tr("أيام العمل"), com.mindy.app.ui.i18n.trf("%s يوم", days))
                    CalcRow(tr("أيام راحة (بدون أجر)"), com.mindy.app.ui.i18n.trf("%s يوم", restCount))
                    CalcRow(tr("أجر أيام العمل"), "${trim(gross)} ${tr(settings.currency)}")
                    CalcRow(tr("سلف مخصومة"), "− ${trim(deducted)} ${tr(settings.currency)}")
                    if (jobSummaries.size > 1) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            tr("ملخّص الوظائف في الفترة"),
                            style = MaterialTheme.typography.labelMedium,
                            color = Palette.current.textSecondary
                        )
                        Spacer(Modifier.height(4.dp))
                        jobSummaries.forEach { summary ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    summary.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Palette.current.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    com.mindy.app.ui.i18n.trf("%d يوم • %s %s", summary.days, trim(summary.payable), tr(settings.currency)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Palette.current.textSecondary
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(tr("المتوقع الصافي"), style = MaterialTheme.typography.titleSmall, color = Palette.current.textPrimary)
                        Text(
                            "${trim(payable)} ${tr(settings.currency)}",
                            style = MaterialTheme.typography.titleSmall,
                            color = Palette.current.accent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (shortfall > 0) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            com.mindy.app.ui.i18n.trf("سلف أكبر من أجر الفترة بمقدار %s %s", trim(shortfall), settings.currency) + ". " + com.mindy.app.ui.i18n.tr("المبلغ ده مش مستحق لك، والتطبيق مش بيحسب سداد تلقائي — محتاج تسوية مع جهة العمل."),
                            style = MaterialTheme.typography.labelMedium,
                            color = DangerRed
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        tr("الحساب: أجر أيام العمل في الفترة − السلف المسجّلة داخل نفس الفترة. أيام الراحة أجرها صفر فلا تُخصم مرتين. الفترة المعروضة محسوبة على أساس الشهر الميلادي السابق ليوم القبض. الرقم تقديري من تسجيلاتك وليس راتباً مؤكداً."),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textTertiary
                    )
                }
            }

            item {
                val payroll = viewModel.payroll(browsedMonth)
                val totals = viewModel.advancesTotals()
                MindyCard {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { browsedMonth = browsedMonth.minusMonths(1) }) {
                            Text("‹", color = Palette.current.accent)
                        }
                        Text(
                            tr("مرتب الفترة"),
                            style = MaterialTheme.typography.titleSmall,
                            color = Palette.current.accent,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { browsedMonth = browsedMonth.plusMonths(1) }) {
                            Text("›", color = Palette.current.accent)
                        }
                    }
                    Text(
                        com.mindy.app.ui.i18n.trf("الفترة: %s", WorkPay.periodLabel(payroll.month)),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    PayrollRow(
                        label = if (payroll.monthlyRate > 0.0) tr("المرتب الشهري") else tr("أجر أيام الحضور"),
                        value = trim(payroll.attendancePay) + " " + tr(settings.currency)
                    )
                    if (payroll.monthlyRate > 0.0) {
                        PayrollRow(
                            label = com.mindy.app.ui.i18n.trf("خصم الغياب والراحة غير المدفوعة (%d من %d يوم مجدول)", payroll.unpaidDays, payroll.scheduledDays),
                            value = "− " + trim(payroll.absenceDeduction) + " " + tr(settings.currency)
                        )
                    }
                    PayrollRow(
                        label = tr("السلف المتبقية في الفترة"),
                        value = "− " + trim(payroll.advances) + " " + tr(settings.currency)
                    )
                    PayrollRow(
                        label = tr("مكافآت"),
                        value = "+ " + trim(payroll.rewards) + " " + tr(settings.currency)
                    )
                    PayrollRow(
                        label = tr("خصومات"),
                        value = "− " + trim(payroll.deductions) + " " + tr(settings.currency)
                    )
                    Spacer(Modifier.height(6.dp))
                    val due = WorkPay.isDue(payroll.month, viewModel.effectivePaydayDay(), today)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            if (due) tr("صافي المرتب المستحق") else tr("صافي المرتب المتوقع"),
                            style = MaterialTheme.typography.titleSmall,
                            color = Palette.current.textPrimary
                        )
                        Text(
                            trim(payroll.payable) + " " + tr(settings.currency),
                            style = MaterialTheme.typography.titleSmall,
                            color = Palette.current.accent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (due) {
                            tr("الفترة دي ويوم القبض بتاعها عدّوا، فالمبلغ مستحق حسب تسجيلاتك — بس مفيش سجل إنه اتدفع. التطبيق مش بيسجّل مبلغ مستلم مؤكد.")
                        } else {
                            tr("ده مبلغ متوقع لسه ما استحقش (يوم القبض جاي)، ومش مبلغ مؤكد إنه اتدفع. التطبيق مش بيسجّل مبلغ مستلم مؤكد.")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textTertiary
                    )
                    if (payroll.shortfall > 0.0) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            com.mindy.app.ui.i18n.trf("النقص في الفترة: %s %s — مش مستحق لك، والتطبيق مش بيحسب سداد تلقائي.", trim(payroll.shortfall), settings.currency),
                            style = MaterialTheme.typography.labelMedium,
                            color = DangerRed
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(tr("إجمالي السلف المسجّلة"), style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary)
                        Text(trim(totals.first) + " " + tr(settings.currency), style = MaterialTheme.typography.bodySmall, color = Palette.current.textPrimary)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(tr("المتبقي من السلف"), style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary)
                        Text(trim(totals.second) + " " + tr(settings.currency), style = MaterialTheme.typography.bodySmall, color = Palette.current.textPrimary)
                    }
                    if (jobs.size > 1) {
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(tr("إجمالي الدخل المتوقع من كل الوظائف"), style = MaterialTheme.typography.titleSmall, color = Palette.current.textPrimary)
                            Text(
                                trim(viewModel.totalIncome(browsedMonth)) + " " + tr(settings.currency),
                                style = MaterialTheme.typography.titleSmall,
                                color = Palette.current.accent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        viewModel.payrollAll(browsedMonth).forEach { line ->
                            val job = jobs.firstOrNull { it.id == line.jobId }
                            if (job != null) {
                                PayrollRow(
                                    label = com.mindy.app.ui.i18n.jobDisplayName(job),
                                    value = trim(line.payable) + " " + tr(settings.currency)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { addingReward = true }) { Text(tr("مكافأة"), color = Palette.current.accent) }
                        TextButton(onClick = { addingDeduction = true }) { Text(tr("خصم"), color = DangerRed) }
                    }
                    val monthAdjustments = adjustments.filter {
                        it.jobId == selectedJobId && it.epochDay in payroll.month.atDay(1).toEpochDay()..payroll.month.atEndOfMonth().toEpochDay()
                    }
                    monthAdjustments.forEach { item ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                (if (item.kind == com.mindy.app.data.db.PayAdjustmentEntity.REWARD) tr("مكافأة") else tr("خصم")) +
                                    " • " + trim(item.amount) + " " + tr(settings.currency) +
                                    (if (item.note.isBlank()) "" else " • " + item.note),
                                style = MaterialTheme.typography.bodySmall,
                                color = Palette.current.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { viewModel.deleteAdjustment(item) }) {
                                Icon(Icons.Filled.Delete, contentDescription = tr("حذف"), tint = DangerRed)
                            }
                        }
                    }
                    Text(
                        tr("خصم الغياب = المرتب ÷ أيام الشغل المجدولة في الشهر × (أيام الغياب + أيام الراحة المسجّلة في يوم مجدول). اليوم المش مجدول مش بيتخصم. السلفة بتخصم متبقيها بس بعد أي سداد. الأرقام بتتحسب بالأجر والجدول المحفوظين دلوقتي، فلو غيّرت الأجر أو الجدول الأرقام التاريخية بتتغيّر معاهم."),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textTertiary
                    )
                }
            }

            item {
                MindyCard {
                    Text(tr("الأجر ويوم القبض"), style = MaterialTheme.typography.titleSmall, color = Palette.current.accent)
                    Spacer(Modifier.height(8.dp))
                    MindyTextField(value = rateText, onValueChange = { rateText = it }, label = com.mindy.app.ui.i18n.trf("الأجر اليومي (%s)", settings.currency))
                    Spacer(Modifier.height(8.dp))
                    MindyTextField(value = paydayText, onValueChange = { paydayText = it }, label = tr("يوم القبض في الشهر (1–31)"))
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = {
                            rateText.toDoubleOrNull()?.let { viewModel.setDailyRate(it) }
                            paydayText.toIntOrNull()?.let { viewModel.setPaydayDay(it) }
                        }) { Text(tr("حفظ"), color = Palette.current.accent) }
                    }
                    Text(
                        tr("الأجر المحدد الآن يُستخدم في التسجيلات الجديدة فقط؛ الأيام المسجّلة سابقاً تحتفظ بأجرها."),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textTertiary
                    )
                }
            }

            item {
                WorkScheduleCard(schedule = settings.workSchedule, onSave = { viewModel.setSchedule(it) })
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        tr("السلف"),
                        style = MaterialTheme.typography.titleSmall,
                        color = Palette.current.accent,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { addingAdvance = true }, modifier = Modifier.testTag("work_add_advance")) {
                        Text(tr("إضافة سلفة"), color = Palette.current.accent)
                    }
                }
            }
            if (jobAdvances.isEmpty()) {
                item { Text(tr("لا توجد سلف مسجّلة."), style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary) }
            } else {
                items(jobAdvances.size) { index ->
                    val advance = jobAdvances[index]
                    AdvanceRow(advance, tr(settings.currency), onRepay = { repayingAdvance = advance }, onDelete = { viewModel.deleteAdvance(advance) })
                }
            }

            if (auditRecent.isNotEmpty()) {
                item {
                    MindyCard {
                        Text(tr("سجل التغييرات"), style = MaterialTheme.typography.titleSmall, color = Palette.current.accent)
                        Spacer(Modifier.height(6.dp))
                        auditRecent.forEach { row ->
                            Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                Text(
                                    trf("%s • %s", Dates.formatDate(Dates.startOfDay(java.time.LocalDate.ofEpochDay(row.epochDay))), auditActionLabel(row.action)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Palette.current.textSecondary
                                )
                                Text(
                                    if (row.beforeText.isBlank()) row.afterText
                                    else if (row.afterText.isBlank()) trf("كان: %s", row.beforeText)
                                    else trf("%s ← %s", row.afterText, row.beforeText),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Palette.current.textPrimary
                                )
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    com.mindy.app.ui.i18n.trf("سجل الشهر المعروض — %s", WorkPay.periodLabel(browsedMonth)),
                    style = MaterialTheme.typography.titleSmall,
                    color = Palette.current.accent
                )
            }
            val month = browsedMonth
            val monthEntries = jobEntries.filter {
                it.epochDay >= month.atDay(1).toEpochDay() && it.epochDay <= month.atEndOfMonth().toEpochDay()
            }
            if (monthEntries.isEmpty()) {
                item {
                    Text(
                        com.mindy.app.ui.i18n.trf("لا يوجد تسجيل في %s.", WorkPay.periodLabel(browsedMonth)),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.current.textSecondary
                    )
                }
            } else {
                items(monthEntries.size) { index ->
                    val entry = monthEntries[index]
                    AttendanceRow(entry, tr(settings.currency)) { viewModel.deleteAttendance(entry) }
                }
            }
            item { Spacer(Modifier.height(60.dp)) }
        }
    }

    if (addingReward) {
        PayEntryDialog(
            title = tr("مكافأة على المرتب"),
            currency = tr(settings.currency),
            onDismiss = { addingReward = false },
            onSave = { amount, note ->
                viewModel.addAdjustment(com.mindy.app.data.db.PayAdjustmentEntity.REWARD, amount, note)
                addingReward = false
            }
        )
    }
    if (addingDeduction) {
        PayEntryDialog(
            title = tr("خصم على المرتب"),
            currency = tr(settings.currency),
            onDismiss = { addingDeduction = false },
            onSave = { amount, note ->
                viewModel.addAdjustment(com.mindy.app.data.db.PayAdjustmentEntity.DEDUCTION, amount, note)
                addingDeduction = false
            }
        )
    }
    repayingAdvance?.let { advance ->
        PayEntryDialog(
            title = com.mindy.app.ui.i18n.trf("سداد من سلفة (المتبقي %s)", trim(advance.amount - advance.repaidAmount)),
            currency = tr(settings.currency),
            onDismiss = { repayingAdvance = null },
            onSave = { amount, _ ->
                viewModel.repayAdvance(advance, amount)
                repayingAdvance = null
            }
        )
    }
    if (addingAdvance) {
        AdvanceDialog(
            currency = tr(settings.currency),
            onDismiss = { addingAdvance = false },
            onSave = { date, amount, note ->
                viewModel.addAdvance(date, amount, note)
                addingAdvance = false
            }
        )
    }
}

@Composable
private fun CalcRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary)
        Text(value, style = MaterialTheme.typography.bodySmall, color = Palette.current.textPrimary)
    }
    Spacer(Modifier.height(2.dp))
}

@Composable
private fun TimeButton(label: String, minute: Int, tag: String, onPicked: (Int, Int) -> Unit) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .background(Palette.current.surfaceVariant, RoundedCornerShape(14.dp))
            .clickable {
                val hour = if (minute >= 0) minute / 60 else 9
                val min = if (minute >= 0) minute % 60 else 0
                pickTime(context, hour, min) { h, m -> onPicked(h, m) }
            }
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(tag)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Palette.current.textTertiary)
        Text(
            if (minute >= 0) WorkSchedule.formatMinute(minute) else "—",
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.current.textPrimary
        )
    }
}

@Composable
private fun AdvanceRow(advance: WorkAdvanceEntity, currency: String, onRepay: () -> Unit, onDelete: () -> Unit) {
    val date = LocalDate.ofEpochDay(advance.epochDay)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Palette.current.surface, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("${trim(advance.amount)} $currency", style = MaterialTheme.typography.bodyMedium, color = Palette.current.textPrimary)
            Text(
                buildString {
                    append(Dates.formatDate(Dates.startOfDay(date)))
                    if (advance.note.isNotBlank()) append(" • ${advance.note}")
                    val outstanding = advance.amount - advance.repaidAmount
                    if (advance.repaidAmount > 0.0) {
                        append(" • ")
                        append(com.mindy.app.ui.i18n.trf("مسدد %s • باقي %s", trim(advance.repaidAmount), trim(outstanding)))
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.textTertiary
            )
        }
        TextButton(onClick = onRepay) { Text(tr("سداد"), color = Palette.current.accent) }
        TextButton(onClick = onDelete) { Text(tr("حذف"), color = DangerRed) }
    }
}

@Composable
private fun AttendanceRow(entry: WorkEntryEntity, currency: String, onDelete: () -> Unit) {
    val date = LocalDate.ofEpochDay(entry.epochDay)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Palette.current.surface, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                Dates.formatDate(Dates.startOfDay(date)),
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.current.textPrimary
            )
            Text(
                if (entry.isRest) {
                    tr("يوم راحة — بدون أجر")
                } else buildString {
                    if (entry.checkInMinute >= 0) append("من ${WorkSchedule.formatMinute(entry.checkInMinute)}")
                    if (entry.checkOutMinute >= 0) append(" إلى ${WorkSchedule.formatMinute(entry.checkOutMinute)}")
                    if (entry.checkInMinute < 0 && entry.checkOutMinute < 0) append(tr("بدون أوقات"))
                },
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.textTertiary
            )
        }
        Text(
            if (entry.isRest) tr("راحة") else "${trim(entry.dayRate)} $currency",
            style = MaterialTheme.typography.labelMedium,
            color = if (entry.isRest) Palette.current.textTertiary else Palette.current.accent
        )
        TextButton(onClick = onDelete) { Text(tr("حذف"), color = DangerRed) }
    }
}

@Composable
private fun AdvanceDialog(
    currency: String,
    onDismiss: () -> Unit,
    onSave: (LocalDate, Double, String) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now()) }
    val context = LocalContext.current

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .background(Palette.current.surfaceStrong, RoundedCornerShape(22.dp))
                .padding(16.dp)
        ) {
            Text(tr("إضافة سلفة"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
            Spacer(Modifier.height(10.dp))
            MindyTextField(value = amountText, onValueChange = { amountText = it }, label = "المبلغ ($currency)")
            Spacer(Modifier.height(8.dp))
            MindyTextField(value = note, onValueChange = { note = it }, label = tr("ملاحظة (اختياري)"))
            Spacer(Modifier.height(8.dp))
            Text(
                com.mindy.app.ui.i18n.trf("التاريخ: %s", Dates.formatDate(Dates.startOfDay(date))),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.current.textSecondary,
                modifier = Modifier.clickable {
                    pickDate(context, Dates.startOfDay(date)) { millis -> date = Dates.toLocalDate(millis) }
                }
            )
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(tr("إلغاء"), color = Palette.current.textSecondary) }
                TextButton(
                    onClick = {
                        val amount = amountText.toDoubleOrNull() ?: 0.0
                        if (amount > 0) onSave(date, amount, note)
                    },
                    modifier = Modifier.testTag("work_advance_save")
                ) { Text(tr("حفظ"), color = Palette.current.accent) }
            }
        }
    }
}

internal fun trim(value: Double): String {
    val rounded = Math.round(value * 100.0) / 100.0
    return if (rounded == rounded.toLong().toDouble()) rounded.toLong().toString() else String.format("%.2f", rounded)
}

/** بطاقة الاستريك على الصفحة الرئيسية: أيام الحضور المتتابعة، وتفتح صفحة الشغل. */
@Composable
fun WorkStreakCard(onOpen: () -> Unit) {
    val viewModel: WorkViewModel = viewModel()
    val strings = com.mindy.app.ui.i18n.LocalAppStrings.current
    val today = LocalDate.now()
    // السلسلة من دالة واحدة: حضور الوظيفة المختارة بس، والراحة لا تقطع، والغياب يقطع.
    val streak = viewModel.streakForSelectedJob(today)
    val recordedToday = viewModel.attendanceRecordedToday(today)
    val restToday = viewModel.restRecordedToday(today)
    val scheduledToday = WorkPay.isWorkday(today, viewModel.effectiveSchedule())

    MindyCard(highlighted = streak > 0) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable { onOpen() },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(strings.workStreak, style = MaterialTheme.typography.titleSmall, color = Palette.current.accent)
                Spacer(Modifier.height(4.dp))
                Text(
                    if (streak > 0) com.mindy.app.ui.i18n.trf("%s يوم حضور متتابع", streak) else tr("ابدأ بسلسلة حضور جديدة"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.current.textPrimary
                )
                if (streak > 0) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        val shown = if (streak > 10) 10 else streak
                        for (i in 1..shown) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("🔥", style = MaterialTheme.typography.bodyMedium)
                                Text(i.toString(), style = MaterialTheme.typography.labelSmall, color = Palette.current.accent)
                            }
                        }
                        if (streak > 10) {
                            Text(
                                "+${streak - 10}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Palette.current.textTertiary,
                                modifier = Modifier.align(Alignment.Bottom)
                            )
                        }
                    }
                }
                Text(
                    when {
                        recordedToday -> tr("حضور النهاردة متسجّل ✅")
                        restToday -> tr("النهاردة راحة مسجّلة")
                        scheduledToday -> tr("لسه مسجّلتش النهاردة — سجّل من صفحة الشغل")
                        else -> tr("النهاردة يوم راحة في جدولك")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textTertiary
                )
            }
            TextButton(onClick = onOpen, modifier = Modifier.testTag("work_streak_open")) {
                Text(strings.openWorkPage, color = Palette.current.accent)
            }
        }
    }
}

/** اختصار «صفحة الشغل» في الصفحة الرئيسية، أسفل بطاقة الاستريك مباشرة. */
@Composable
fun WorkShortcutTile(onOpen: () -> Unit) {
    MindyCard {
        Row(
            modifier = Modifier.fillMaxWidth().clickable { onOpen() }.testTag("shortcut_work"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("🕒", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(tr("صفحة الشغل"), style = MaterialTheme.typography.titleSmall, color = Palette.current.textPrimary)
                Text(
                    tr("سجّل حضورك أو غيابك من التقويم"),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textTertiary
                )
            }
            Text("‹", style = MaterialTheme.typography.titleLarge, color = Palette.current.accent)
        }
    }
}

/** سطر ملخّص لوظيفة واحدة في الفترة الحالية. */
private data class WorkJobSummary(val name: String, val days: Int, val payable: Double)

/** تسمية عربية لنوع العملية في سجل التدقيق. */
private fun auditActionLabel(action: String): String = when (action) {
    com.mindy.app.data.db.WorkAuditSchema.ACTION_REST -> tr("راحة")
    com.mindy.app.data.db.WorkAuditSchema.ACTION_ABSENT -> tr("غياب")
    com.mindy.app.data.db.WorkAuditSchema.ACTION_CLEAR -> tr("حذف سجل")
    com.mindy.app.data.db.WorkAuditSchema.ACTION_ADVANCE_ADD -> tr("إضافة سلفة")
    com.mindy.app.data.db.WorkAuditSchema.ACTION_ADVANCE_DELETE -> tr("حذف سلفة")
    else -> tr("حضور")
}

/** سطر في كشف المرتب: البند وقيمته. */
@Composable
private fun PayrollRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodySmall, color = Palette.current.textPrimary)
    }
}

/** إدخال مبلغ مكافأة أو خصم أو سداد: مبلغ + ملاحظة اختيارية. */
@Composable
private fun PayEntryDialog(
    title: String,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (Double, String) -> Unit
) {
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                MindyTextField(amount, { amount = it }, com.mindy.app.ui.i18n.trf("المبلغ (%s)", currency), keyboardType = KeyboardType.Decimal)
                Spacer(Modifier.height(8.dp))
                MindyTextField(note, { note = it }, tr("ملاحظة (اختياري)"))
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(amount.trim().toDoubleOrNull() ?: 0.0, note.trim()) }) { Text(tr("حفظ")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("إلغاء")) } }
    )
}
