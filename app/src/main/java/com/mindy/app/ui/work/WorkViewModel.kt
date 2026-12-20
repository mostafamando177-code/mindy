package com.mindy.app.ui.work

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mindy.app.MindyApp
import com.mindy.app.data.db.JobEntity
import com.mindy.app.data.db.PayAdjustmentEntity
import com.mindy.app.data.db.WorkAuditEntity
import com.mindy.app.data.db.WorkAuditSchema
import com.mindy.app.data.db.WorkAdvanceEntity
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.data.prefs.AppSettings
import com.mindy.app.data.prefs.WorkSchedule
import com.mindy.app.util.Money
import com.mindy.app.util.PayRules
import com.mindy.app.util.WorkPay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.i18n.trf

class WorkViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as MindyApp).container
    private val repo = container.workRepo
    private val audit = container.workAuditRepo

    val entries: StateFlow<List<WorkEntryEntity>> = repo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val advances: StateFlow<List<WorkAdvanceEntity>> = repo.observeAdvances()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** مكافآت وخصومات المرتب: كل سطر بتاريخه، وبيتحسب في شهره. */
    val adjustments: StateFlow<List<PayAdjustmentEntity>> = repo.observeAdjustments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AppSettings> = container.settings.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    /** الوظائف المتاحة، والوظيفة المختارة: كل تسجيل حضور يخص وظيفة واحدة. */
    private val _jobs = MutableStateFlow<List<JobEntity>>(emptyList())
    val jobs: StateFlow<List<JobEntity>> = _jobs.asStateFlow()

    private val _selectedJobId = MutableStateFlow(0L)
    val selectedJobId: StateFlow<Long> = _selectedJobId.asStateFlow()

    /** آخر تغييرات الحضور والسلف للوظيفة المختارة: للعرض فقط، السجل إضافة فقط. */
    val auditRecent: StateFlow<List<WorkAuditEntity>> =
        combine(audit.observeRecent(), _selectedJobId) { list, jobId ->
            list.filter { it.jobId == jobId }.take(12)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** رسالة للمستخدم عند رفض تسجيل لا يمكن تنفيذه بأمان. */
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()


    /** بنود المرتب لشهر واحد: كل بند في سطره، والناتج من القواعد المعتمدة بس. */
    data class Payroll(
        val month: YearMonth,
        val monthlyRate: Double,
        val scheduledDays: Int,
        val unpaidDays: Int,
        val attendancePay: Double,
        val absenceDeduction: Double,
        val advances: Double,
        val rewards: Double,
        val deductions: Double,
        val net: Double,
        val payable: Double,
        val shortfall: Double
    )

    /** سطر دخل وظيفة واحدة في شهر: للمجموع عبر الوظائف. */
    data class JobPayroll(val jobId: Long, val name: String, val payable: Double, val net: Double)

    /**
     * مرتب الفترة: أجر الحضور أو المرتب الشهري، ناقص خصم الغياب والراحة غير المدفوعة
     * (المرتب ÷ أيام الشغل المجدولة)، ناقص السلف المتبقية، زايد المكافآت، ناقص الخصومات.
     *
     * الأرقام بتتحسب من الأجر والجدول المحفوظين دلوقتي، فلو عدّلت الأجر أو الجدول
     * الأرقام التاريخية بتتغيّر معاهم — مفيش لقطة تاريخية للأجر.
     */
    fun payroll(month: YearMonth = periodForPayday()): Payroll =
        payrollFor(selectedJob(), month)

    private fun payrollFor(job: JobEntity?, month: YearMonth): Payroll {
        val jobId = job?.id ?: selectedJobId.value
        val jobEntries = entries.value.filter { it.jobId == jobId }
        val jobAdvances = advances.value.filter { it.jobId == jobId }
        val jobAdjustments = adjustments.value.filter { it.jobId == jobId }
        val schedule = com.mindy.app.util.JobScheduleResolver.schedule(job, settings.value.workSchedule)
        val monthly = if (job?.rateType == JobEntity.RATE_MONTHLY) job.monthlyRate else 0.0
        val scheduled = PayRules.scheduledWorkdays(month, schedule)
        val unpaid = WorkPay.unpaidDaysForMonthly(jobEntries, month, schedule)
        val absenceDeduction = if (monthly > 0.0) PayRules.monthlyDeduction(monthly, unpaid, scheduled) else 0.0
        val attendancePay = if (monthly > 0.0) monthly else WorkPay.expectedFor(jobEntries, month)
        val advancesOut = WorkPay.advancesIn(jobAdvances, month)
        val rewards = WorkPay.rewardsIn(jobAdjustments, month)
        val deductions = WorkPay.deductionsIn(jobAdjustments, month)
        val net = PayRules.expectedNet(attendancePay, absenceDeduction, advancesOut, rewards, deductions)
        return Payroll(
            month = month,
            monthlyRate = monthly,
            scheduledDays = scheduled,
            unpaidDays = unpaid,
            attendancePay = attendancePay,
            absenceDeduction = absenceDeduction,
            advances = advancesOut,
            rewards = rewards,
            deductions = deductions,
            net = net,
            payable = net.coerceAtLeast(0.0),
            shortfall = (-net).coerceAtLeast(0.0)
        )
    }

    /** كل وظيفة بسطرها في الشهر، ومجموع الدخل المتوقع من جميع الوظائف. */
    fun payrollAll(month: YearMonth): List<JobPayroll> = jobs.value.map { job ->
        val line = payrollFor(job, month)
        JobPayroll(jobId = job.id, name = job.name, payable = line.payable, net = line.net)
    }

    fun totalIncome(month: YearMonth): Double =
        PayRules.money(payrollAll(month).sumOf { it.payable })

    /** إجمالي السلف المسجّلة للوظيفة المختارة والمتبقي منها. */
    fun advancesTotals(): Pair<Double, Double> {
        val list = advances.value.filter { it.jobId == selectedJobId.value }
        val total = PayRules.money(list.sumOf { it.amount })
        val remaining = PayRules.money(list.sumOf { PayRules.outstandingAdvance(it.amount, it.repaidAmount) })
        return total to remaining
    }

    /** مكافأة أو خصم على المرتب: السطر بيتحفظ بتاريخه، ومعه سطر تدقيق. */
    fun addAdjustment(kind: String, amount: Double, note: String = "") {
        if (amount <= 0.0) {
            _message.value = tr("المبلغ لازم يكون أكبر من صفر.")
            return
        }
        viewModelScope.launch {
            runCatching {
                repo.saveAdjustment(
                    PayAdjustmentEntity(
                        jobId = selectedJobId.value,
                        epochDay = LocalDate.now().toEpochDay(),
                        kind = kind,
                        amount = amount,
                        note = note
                    )
                )
            }.onSuccess {
                _message.value = if (kind == PayAdjustmentEntity.REWARD) tr("تم تسجيل المكافأة.") else tr("تم تسجيل الخصم.")
            }.onFailure {
                _message.value = tr("ماحصلش الحفظ، حاول تاني.")
            }
        }
    }

    fun deleteAdjustment(item: PayAdjustmentEntity) {
        viewModelScope.launch {
            runCatching { repo.deleteAdjustment(item.id) }
                .onSuccess { _message.value = tr("تم حذف السطر، والحركة فضلت في السجل.") }
        }
    }

    /** سداد جزء من سلفة: المبلغ زي ما اتكتب، أو رفض واضح ومعاه المتبقي. */
    fun repayAdvance(advance: WorkAdvanceEntity, amount: Double) {
        viewModelScope.launch {
            when (val result = runCatching { repo.repayAdvance(advance.id, amount) }.getOrNull()) {
                is com.mindy.app.data.repo.WorkRepository.RepayResult.Done ->
                    _message.value = trf(
                        "تم تسجيل سداد %s، والباقي %s بيتخصم من المرتب.",
                        Money.format(result.applied),
                        Money.format(result.outstanding)
                    )
                is com.mindy.app.data.repo.WorkRepository.RepayResult.Rejected -> {
                    val outstanding = Money.format(result.outstanding)
                    _message.value = when (result.reason) {
                        com.mindy.app.data.repo.WorkRepository.RepayReason.EXCEEDS_OUTSTANDING ->
                            trf("المبلغ أكبر من المتبقي على السلفة (%s). اكتب المتبقي أو أقل.", outstanding)
                        com.mindy.app.data.repo.WorkRepository.RepayReason.ALREADY_SETTLED ->
                            tr("السلفة دي اتسددت بالكامل.")
                        else -> tr("المبلغ لازم يكون أكبر من صفر.")
                    }
                }
                else -> _message.value = tr("ماحصلش تسجيل السداد، حاول تاني.")
            }
        }
    }

    fun clearMessage() { _message.value = null }

    init {
        viewModelScope.launch {
            val list = runCatching { container.jobRepo.all() }.getOrDefault(emptyList())
            _jobs.value = list
            if (_selectedJobId.value == 0L) {
                val saved = runCatching { container.settings.settings.first().selectedJobId }.getOrDefault(0L)
                val savedExists = list.any { it.id == saved }
                _selectedJobId.value = if (savedExists) saved else (list.firstOrNull()?.id ?: 0L)
            }
        }
    }

    /**
     * سلسلة الحضور للوظيفة المختارة: سجلات الحضور بس (مش راحة ومش غياب)،
     * على جدول الوظيفة نفسها، والراحة المسجّلة لا تزيد ولا تقطع، والغياب المسجّل يقطع.
     * اليوم الواحد بيتحسب مرة واحدة مهما كان عليه سجلات.
     */
    fun streakForSelectedJob(today: LocalDate = LocalDate.now()): Int =
        WorkPay.streakForJob(entries.value, selectedJobId.value, effectiveSchedule(), today)

    /** هل النهاردة فيه حضور متسجّل للوظيفة المختارة؟ الراحة والغياب مش حضور. */
    fun attendanceRecordedToday(today: LocalDate = LocalDate.now()): Boolean =
        entries.value.any {
            it.jobId == selectedJobId.value && it.epochDay == today.toEpochDay() && !it.isRest && !it.isAbsent
        }

    /** هل النهاردة مسجّل راحة للوظيفة المختارة؟ */
    fun restRecordedToday(today: LocalDate = LocalDate.now()): Boolean =
        entries.value.any {
            it.jobId == selectedJobId.value && it.epochDay == today.toEpochDay() && it.isRest
        }

    fun selectJob(jobId: Long) {
        _selectedJobId.value = jobId
        // الاختيار بيتحفظ: الرئيسية والشغل والاستريك والوردية الجاية كلهم بيقروا نفس الوظيفة.
        viewModelScope.launch { runCatching { container.settings.setSelectedJobId(jobId) } }
    }

    /** الأجر اليومي المطبّق: أجر الوظيفة المختارة، وإلا الأجر المحفوظ في الإعدادات. */
    fun effectiveDailyRate(): Double {
        val job = _jobs.value.firstOrNull { it.id == _selectedJobId.value }
        val jobRate = job?.dailyRate ?: 0.0
        return if (jobRate > 0.0) jobRate else settings.value.workDailyRate
    }

    fun entryFor(date: LocalDate): WorkEntryEntity? =
        entries.value.firstOrNull { it.epochDay == date.toEpochDay() && it.jobId == _selectedJobId.value }

    /** يحدّد سجل اليوم للوظيفة المختارة فقط، حتى لا يتعارض يوم وظيفة بيوم وظيفة أخرى. */
    private fun entryForJob(epochDay: Long): WorkEntryEntity? =
        entries.value.firstOrNull { it.epochDay == epochDay && it.jobId == _selectedJobId.value }

    /** يسجّل أو يحدّث يوم عمل واحد فقط (لا تكرار لنفس اليوم)، ويحفظ الأجر المأخوذ وقت التسجيل. */
    fun saveAttendance(date: LocalDate, checkInMinute: Int, checkOutMinute: Int, rate: Double, note: String = "") {
        viewModelScope.launch {
            container.sounds.play(com.mindy.app.util.SoundEvent.ATTENDANCE)
            val existing = entryForJob(date.toEpochDay())
            val jobId = _selectedJobId.value
            val dayRate = if (existing != null && !existing.isRest && existing.dayRate > 0.0) existing.dayRate else rate
            repo.save(
                WorkEntryEntity(
                    id = existing?.id ?: 0L,
                    epochDay = date.toEpochDay(),
                    checkInMinute = checkInMinute,
                    checkOutMinute = checkOutMinute,
                    dayRate = dayRate,
                    note = note,
                    isRest = false,
                    jobId = jobId
                )
            )
            runCatching { com.mindy.app.reminder.WorkPayReminder.armAll(container) }
        }
    }

    /** يوم راحة مسجّل صريحًا: بلا أجر، ولا يقطع السلسلة. */
    fun saveRest(date: LocalDate, note: String = "") {
        viewModelScope.launch {
            container.sounds.play(com.mindy.app.util.SoundEvent.ABSENCE)
            val existing = entryForJob(date.toEpochDay())
            val jobId = _selectedJobId.value
            repo.save(
                WorkEntryEntity(
                    id = existing?.id ?: 0L,
                    epochDay = date.toEpochDay(),
                    checkInMinute = -1,
                    checkOutMinute = -1,
                    dayRate = 0.0,
                    note = note,
                    isRest = true,
                    jobId = jobId
                )
            )
            runCatching { com.mindy.app.reminder.WorkPayReminder.armAll(container) }
        }
    }

    fun deleteAttendance(entry: WorkEntryEntity) {
        viewModelScope.launch {
            repo.delete(entry.id)
        }
    }

    /** تطبيق حالة على عدة أيام مرة واحدة: WORK أو ABSENT أو REST أو CLEAR */
    fun applyStatus(epochDays: Set<Long>, status: String) {
        if (epochDays.isEmpty()) return
        viewModelScope.launch {
            val rate = effectiveDailyRate()
            val jobId = _selectedJobId.value
            epochDays.forEach { epochDay ->
                val existing = entryForJob(epochDay)
                    when (status) {
                    "CLEAR" -> existing?.let { repo.delete(it.id) }
                    "REST" -> repo.save(
                        WorkEntryEntity(
                            id = existing?.id ?: 0L, epochDay = epochDay, dayRate = 0.0,
                            isRest = true, jobId = jobId
                        )
                    )
                    "ABSENT" -> repo.save(
                        WorkEntryEntity(
                            id = existing?.id ?: 0L, epochDay = epochDay, dayRate = 0.0,
                            isAbsent = true, jobId = jobId
                        )
                    )
                    else -> repo.save(
                        WorkEntryEntity(
                            id = existing?.id ?: 0L,
                            epochDay = epochDay,
                            checkInMinute = existing?.checkInMinute ?: -1,
                            checkOutMinute = existing?.checkOutMinute ?: -1,
                            dayRate = if (existing != null && !existing.isRest && !existing.isAbsent && existing.dayRate > 0.0)
                                existing.dayRate else rate,
                            jobId = jobId
                        )
                    )
                }
            }
            runCatching { com.mindy.app.reminder.WorkPayReminder.armNext(container) }
            runCatching { com.mindy.app.reminder.WorkPayReminder.armAll(container) }
        }
    }

    fun addAdvance(date: LocalDate, amount: Double, note: String) {
        if (amount <= 0.0) return
        viewModelScope.launch {
            val jobId = _selectedJobId.value
            repo.saveAdvance(
                WorkAdvanceEntity(
                    epochDay = date.toEpochDay(), amount = amount, note = note,
                    jobId = jobId
                )
            )
            runCatching { com.mindy.app.reminder.WorkPayReminder.armAll(container) }
        }
    }

    fun deleteAdvance(advance: WorkAdvanceEntity) {
        viewModelScope.launch {
            repo.deleteAdvance(advance.id)
        }
    }

    fun setDailyRate(value: Double) {
        viewModelScope.launch { container.settings.setWorkDailyRate(value) }
    }

    fun setPaydayDay(value: Int) {
        viewModelScope.launch {
            container.settings.setPaydayDay(value)
            runCatching { com.mindy.app.reminder.WorkPayReminder.armAll(container) }
        }
    }

    fun setCurrency(value: String) {
        viewModelScope.launch { container.settings.setCurrency(value) }
    }

    fun setSchedule(schedule: WorkSchedule) {
        viewModelScope.launch {
            container.settings.setWorkEnabled(schedule.enabled)
            container.settings.setWorkDays(schedule.encodeDays())
            container.settings.setWorkHours(schedule.startMinute, schedule.endMinute)
            // نفس الاختيار بيتكتب على الوظيفة المختارة كمان: جدول الوظيفة بياخد أولوية على
            // الإعدادات العامة في حساب السلسلة، فمن غير كده تغيير الأيام هنا كان بيتجاهَل.
            val job = selectedJob()
            if (job != null) {
                runCatching {
                    container.jobRepo.save(
                        job.copy(
                            // لما الجدول يتوقف بنفرّغ أيام الوظيفة، فيرجع لحكم مفتاح «مفعّلة/موقوفة».
                            workDays = if (schedule.enabled) schedule.encodeDays() else "",
                            startMinute = schedule.startMinute,
                            endMinute = schedule.endMinute
                        )
                    )
                }
            }
            runCatching { com.mindy.app.reminder.WorkStartReminder.armAll(container) }
        }
    }

    /** الوظيفة المختارة، أو null لو لسه مفيش وظائف. */
    private fun selectedJob(): JobEntity? = _jobs.value.firstOrNull { it.id == _selectedJobId.value }

    /**
     * يوم القبض المطبّق: يوم الوظيفة المختارة لو موجود، وإلا يوم الإعدادات.
     * الوظيفة بتاخد أولوية عشان تعدد الوظائف يكون ليه معنى.
     */
    fun effectivePaydayDay(): Int =
        com.mindy.app.util.JobScheduleResolver.paydayDay(selectedJob(), settings.value.paydayDay)

    /** جدول العمل المطبّق: أيام وساعات الوظيفة المختارة، وإلا الإعدادات. */
    fun effectiveSchedule(): WorkSchedule =
        com.mindy.app.util.JobScheduleResolver.schedule(selectedJob(), settings.value.workSchedule)

    fun periodForPayday(): YearMonth = WorkPay.periodForPayday(LocalDate.now(), effectivePaydayDay())
}
