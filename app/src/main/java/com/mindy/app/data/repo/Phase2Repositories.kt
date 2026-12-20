package com.mindy.app.data.repo

import com.mindy.app.data.db.DebtPaymentDao
import com.mindy.app.data.db.GoalDao
import com.mindy.app.data.db.WorkAuditDao
import com.mindy.app.data.db.WorkAuditEntity
import com.mindy.app.data.db.GoalEntity
import com.mindy.app.data.prefs.WorkSchedule
import com.mindy.app.data.db.TaskChecklistDao
import com.mindy.app.data.db.TaskChecklistEntity
import com.mindy.app.data.db.DebtPaymentEntity
import com.mindy.app.data.db.JobDao
import com.mindy.app.data.db.JobEntity
import com.mindy.app.data.db.Phase2Schema
import com.mindy.app.data.db.ProjectDao
import com.mindy.app.data.db.ProjectEntity
import com.mindy.app.data.db.SavingsGoalDao
import com.mindy.app.data.db.SavingsGoalEntity
import com.mindy.app.data.db.WalletDao
import com.mindy.app.data.db.WalletEntity
import com.mindy.app.data.db.WalletTransferDao
import com.mindy.app.data.db.WalletTransferEntity
import com.mindy.app.data.prefs.SettingsRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * الوظائف ومصادر الدخل.
 *
 * قاعدة الترقية: الوظيفة الافتراضية اللي أنشأها الترحيل لازم تاخد مواعيد الشغل والأجر
 * ويوم القبض من الإعدادات الموجودة على الجهاز، لأن الترحيل نفسه لا يقرأ DataStore.
 * المزامنة تحدث مرة واحدة فقط، فأي تعديل بعدها من المستخدم لا يُستبدل.
 */
class JobRepository(
    private val dao: JobDao,
    private val settings: SettingsRepository
) {
    suspend fun all(): List<JobEntity> = dao.all()
    suspend fun byId(id: Long): JobEntity? = dao.byId(id)
    suspend fun count(): Int = dao.count()
    /**
     * كل كتابة وظيفة بتعدي من هنا: الاسم بيتنضّف، وأيام الشغل بتتحصر في 1–7،
     * والوردية المستحيلة (بداية = نهاية) ما بتتخزنش — بنسيب ساعات الوظيفة القديمة
     * أو الافتراضية للجديدة، بدل ما نخزّن وردية بطول صفر.
     */
    suspend fun save(job: JobEntity): Long {
        val days = job.workDays.split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .distinct()
        val existing = job.id.takeIf { it > 0L }?.let { dao.byId(it) }
        val hoursOk = WorkSchedule.isValidHours(job.startMinute, job.endMinute)
        val start = when {
            hoursOk -> job.startMinute
            existing != null -> existing.startMinute
            else -> WorkSchedule().startMinute
        }
        val end = when {
            hoursOk -> job.endMinute
            existing != null -> existing.endMinute
            else -> WorkSchedule().endMinute
        }
        val id = dao.insert(
            job.copy(
                name = job.name.trim(),
                workDays = days.joinToString(","),
                startMinute = start,
                endMinute = end
            )
        )
        ActivityRecorder.record(
            if (job.id == 0L) ActivityLogRepository.Action.ADD else ActivityLogRepository.Action.EDIT,
            ActivityLogRepository.Section.JOBS,
            "وظيفة"
        )
        return id
    }

    /** إعادة تسمية وظيفة: العلم يوضّح إن الاسم بقى من عند المستخدم فلا يُترجم. */
    suspend fun rename(job: JobEntity, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        dao.update(job.copy(name = trimmed, usesDefaultName = false))
    }
    suspend fun delete(id: Long) {
        dao.delete(id)
        ActivityRecorder.record(ActivityLogRepository.Action.DELETE, ActivityLogRepository.Section.JOBS, "وظيفة")
    }

    suspend fun activeJobs(): List<JobEntity> = dao.all().filter { it.isActive }

    /**
     * مسح الوظيفة الافتراضية القديمة "وظيفتي" مرة واحدة، وبس لو هي فعلاً ما اتلمستش:
     * نفس الاسم الافتراضي، الأجر صفر، ومفيش أي حضور أو سلف أو قبض مرتبط بيها.
     * لو المستخدم عدّلها أو عندها سجلات، بتفضل زي ما هي.
     */
    suspend fun removeUntouchedDefaultJob(): Boolean {
        val jobs = dao.all()
        if (jobs.size != 1) return false
        val job = jobs.first()
        if (!job.usesDefaultName) return false
        if (job.name.trim() != Phase2Schema.DEFAULT_JOB_NAME) return false
        if (job.dailyRate != 0.0 || job.monthlyRate != 0.0) return false
        if (dao.workEntriesFor(job.id) > 0 || dao.workAdvancesFor(job.id) > 0) return false
        dao.delete(job.id)
        ActivityRecorder.record(ActivityLogRepository.Action.DELETE, ActivityLogRepository.Section.JOBS, "وظيفة افتراضية")
        return true
    }

    /**
     * الوظيفة الافتراضية موجودة دايمًا: الترقية بتنشئها، والتثبيت الجديد ما بيمرّش على الترحيل،
     * فالإنشاء هنا مرة واحدة فقط لو مفيش أي وظيفة.
     */
    suspend fun ensureDefaultJob(): Long {
        val existing = dao.all()
        if (existing.isNotEmpty()) return existing.first().id
        return dao.insert(JobEntity(name = Phase2Schema.DEFAULT_JOB_NAME, usesDefaultName = true))
    }

    /** يزامن الوظيفة الافتراضية مع إعدادات الشغل الحالية مرة واحدة بعد الترقية. */
    suspend fun syncDefaultJobFromSettingsOnce(): Boolean {
        val current = settings.settings.first()
        if (current.defaultJobSynced) return false
        val jobs = dao.all()
        // بس الوظيفة الافتراضية القديمة اللي كانت بتتزرع هي اللي بتتزامن؛
        // أي وظيفة يعملها المستخدم بنفسه ما بتتلمسش.
        val only = jobs.singleOrNull()
        // «الوظيفة الافتراضية» = اللي اتزرعت بالتطبيق: إما معلّمة، أو باسمها الافتراضي
        // (نسخ قديمة اتزرعت قبل ما العلم ده يتسجّل).
        if (only != null && (only.usesDefaultName || only.name == Phase2Schema.DEFAULT_JOB_NAME)) {
            val job = only
            dao.update(
                job.copy(
                    rateType = JobEntity.RATE_DAILY,
                    dailyRate = current.workDailyRate,
                    workDays = current.workDays,
                    startMinute = current.workStartMinute,
                    endMinute = current.workEndMinute,
                    paydayDay = current.paydayDay
                )
            )
        }
        settings.setDefaultJobSynced(true)
        return true
    }
}

/**
 * المحافظ: الرصيد الحالي = رصيد افتتاحي + دخل − مصروف + تحويلات داخلة − تحويلات خارجة.
 * لا يُخزَّن رصيد محسوب، حتى لا يختلف الرقم عن الحركات الفعلية.
 */
class WalletRepository(
    private val dao: WalletDao,
    private val transfers: WalletTransferDao
) {
    suspend fun all(): List<WalletEntity> = dao.all()
    suspend fun count(): Int = dao.count()
    suspend fun save(wallet: WalletEntity): Long {
        val id = dao.insert(wallet)
        ActivityRecorder.record(
            if (wallet.id == 0L) ActivityLogRepository.Action.ADD else ActivityLogRepository.Action.EDIT,
            ActivityLogRepository.Section.WALLETS,
            "محفظة"
        )
        return id
    }

    suspend fun rename(wallet: WalletEntity, newName: String) {
        ActivityRecorder.record(ActivityLogRepository.Action.EDIT, ActivityLogRepository.Section.WALLETS, "اسم المحفظة")
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        dao.update(wallet.copy(name = trimmed, usesDefaultName = false))
    }

    suspend fun defaultWalletId(): Long =
        dao.defaultWallet()?.id ?: dao.insert(
            WalletEntity(name = Phase2Schema.DEFAULT_WALLET_NAME, isDefault = true, usesDefaultName = true)
        )
    suspend fun delete(id: Long) = dao.delete(id)

    /** محفظة نقدية افتراضية موجودة دايمًا (التثبيت الجديد ما بيمرّش على الترحيل اللي بيزرعها). */
    suspend fun ensureDefaultWallet(): Long {
        val existing = dao.all()
        if (existing.isNotEmpty()) {
            return (existing.firstOrNull { it.isDefault } ?: existing.first()).id
        }
        return dao.insert(
            WalletEntity(
                name = Phase2Schema.DEFAULT_WALLET_NAME,
                kind = WalletEntity.KIND_CASH,
                openingBalance = 0.0,
                isDefault = true,
                usesDefaultName = true
            )
        )
    }

    /**
     * أي حركة بلا محفظة (walletId = 0) تُنسب للمحفظة الافتراضية.
     * الحركات القديمة بعد الترقية بتنسبها الميجريشن، والباقي هو اللي بيتضاف أو بيترجع من نسخة احتياطية.
     * المجاميع ما بتتغيرش: الحركة بتنقل من "بلا محفظة" للمحفظة الافتراضية.
     */
    suspend fun attributeUnassignedToDefault(): Int {
        val target = dao.defaultWallet() ?: return 0
        return dao.attributeUnassigned(target.id)
    }

    suspend fun balanceOf(wallet: WalletEntity): Double =
        wallet.openingBalance +
            dao.incomeIn(wallet.id) -
            dao.expenseIn(wallet.id) +
            dao.transferredIn(wallet.id) -
            dao.transferredOut(wallet.id) -
            dao.savingsOut(wallet.id)

    suspend fun balances(): Map<Long, Double> = dao.all().associate { it.id to balanceOf(it) }

    /**
     * المحفظة النقدية هي مصدر «صافي الرصيد» في التطبيق كله.
     * لو مفيش محفظة نقدية (حالة نادرة بعد نسخة احتياطية قديمة) بنرجع للمحفظة الافتراضية.
     */
    suspend fun cashWallet(): WalletEntity? =
        dao.all().firstOrNull { it.kind == WalletEntity.KIND_CASH } ?: dao.defaultWallet()

    /**
     * صافي الرصيد = رصيد المحفظة النقدية.
     * الرقم اللي بيظهر في الرئيسية هو نفسه اللي بيظهر جنب المحفظة النقدية، فمستحيل يختلفوا.
     */
    suspend fun netBalance(): Double = cashWallet()?.let { balanceOf(it) } ?: 0.0

    /**
     * تعديل رصيد المحفظة باليد: بيزحزح الرصيد الافتتاحي بالفرق بين الرقم المطلوب والرصيد الحالي،
     * فالحركات المسجّلة كلها بتفضل زي ما هي والرصيد النهائي بيطلع بالظبط الرقم اللي اتكتب.
     */
    suspend fun setBalanceByHand(wallet: WalletEntity, target: Double) {
        val delta = target - balanceOf(wallet)
        if (delta == 0.0) return
        dao.update(wallet.copy(openingBalance = wallet.openingBalance + delta))
    }

    suspend fun totalBalance(): Double = balances().values.sum()

    /** تحويل بين محفظتين: يرفض نفس المحفظة أو مبلغًا غير موجب. */
    suspend fun transfer(fromWalletId: Long, toWalletId: Long, amount: Double, note: String = "", date: Long = System.currentTimeMillis()): Long {
        ActivityRecorder.record(ActivityLogRepository.Action.ADD, ActivityLogRepository.Section.WALLETS, "تحويل بين المحافظ")
        require(fromWalletId != toWalletId) { "لا يمكن التحويل إلى نفس المحفظة" }
        require(amount > 0) { "المبلغ لازم يكون أكبر من صفر" }
        return transfers.insert(
            WalletTransferEntity(
                fromWalletId = fromWalletId,
                toWalletId = toWalletId,
                amount = amount,
                note = note,
                date = date
            )
        )
    }

    suspend fun allTransfers(): List<WalletTransferEntity> = transfers.all()
}

/** أهداف الادخار: نسبة الإنجاز والمبلغ المطلوب يوميًا أو شهريًا للوصول في الموعد. */
class SavingsRepository(private val dao: SavingsGoalDao) {

    suspend fun all(): List<SavingsGoalEntity> = dao.all()
    suspend fun save(goal: SavingsGoalEntity): Long {
        val id = dao.insert(goal)
        ActivityRecorder.record(
            if (goal.id == 0L) ActivityLogRepository.Action.ADD else ActivityLogRepository.Action.EDIT,
            ActivityLogRepository.Section.SAVINGS,
            "هدف ادخار"
        )
        return id
    }
    suspend fun delete(id: Long) {
        dao.delete(id)
        ActivityRecorder.record(ActivityLogRepository.Action.DELETE, ActivityLogRepository.Section.SAVINGS, "هدف ادخار")
    }

    companion object {
        fun remaining(goal: SavingsGoalEntity): Double =
            (goal.targetAmount - goal.savedAmount).coerceAtLeast(0.0)

        fun progressPercent(goal: SavingsGoalEntity): Int {
            if (goal.targetAmount <= 0.0) return 0
            return ((goal.savedAmount / goal.targetAmount) * 100).toInt().coerceIn(0, 100)
        }

        /** المبلغ المطلوب شهريًا للوصول في الموعد؛ null لو مفيش موعد أو الموعد فات. */
        fun requiredPerMonth(goal: SavingsGoalEntity, today: LocalDate = LocalDate.now()): Double? {
            val deadline = goal.deadlineEpochDay?.let { LocalDate.ofEpochDay(it) } ?: return null
            val months = ChronoUnit.MONTHS.between(today.withDayOfMonth(1), deadline.withDayOfMonth(1)).toInt()
            val left = remaining(goal)
            if (left <= 0.0) return 0.0
            return left / (months + 1).coerceAtLeast(1)
        }

        fun requiredPerDay(goal: SavingsGoalEntity, today: LocalDate = LocalDate.now()): Double? {
            val deadline = goal.deadlineEpochDay?.let { LocalDate.ofEpochDay(it) } ?: return null
            val days = ChronoUnit.DAYS.between(today, deadline)
            val left = remaining(goal)
            if (left <= 0.0) return 0.0
            return left / (days + 1).coerceAtLeast(1)
        }

        fun isOverdue(goal: SavingsGoalEntity, today: LocalDate = LocalDate.now()): Boolean {
            val deadline = goal.deadlineEpochDay?.let { LocalDate.ofEpochDay(it) } ?: return false
            return remaining(goal) > 0.0 && deadline.isBefore(today)
        }
    }
}

/** المشروعات: تجميع المهام في قوائم مستقلة. */
class ProjectRepository(private val dao: ProjectDao) {
    suspend fun all(): List<ProjectEntity> = dao.all()
    suspend fun save(project: ProjectEntity): Long {
        val id = dao.insert(project)
        ActivityRecorder.record(
            if (project.id == 0L) ActivityLogRepository.Action.ADD else ActivityLogRepository.Action.EDIT,
            ActivityLogRepository.Section.PROJECTS,
            "مشروع"
        )
        return id
    }
    suspend fun delete(id: Long) {
        dao.delete(id)
        ActivityRecorder.record(ActivityLogRepository.Action.DELETE, ActivityLogRepository.Section.PROJECTS, "مشروع")
    }
}

/** سجل تدقيق الحضور: إضافة فقط، والقراءة للعرض أو التصدير. */
class WorkAuditRepository(private val dao: WorkAuditDao) {
    fun observeRecent(): kotlinx.coroutines.flow.Flow<List<WorkAuditEntity>> = dao.observeRecent()
    suspend fun all(): List<WorkAuditEntity> = dao.all()
    suspend fun forJob(jobId: Long, limit: Int = 200): List<WorkAuditEntity> = dao.forJob(jobId, limit)
    suspend fun forDay(epochDay: Long): List<WorkAuditEntity> = dao.forDay(epochDay)
    suspend fun record(item: WorkAuditEntity): Long = dao.insert(item)
    suspend fun clear() = dao.deleteAll()
    suspend fun replaceAll(items: List<WorkAuditEntity>) { dao.deleteAll(); dao.insertAll(items) }
}

/** الأهداف الأسبوعية والشهرية: سجلات بسيطة، والتقدم بيتحسب من البيانات نفسها. */
class GoalRepository(private val dao: GoalDao) {
    fun observeAll(): kotlinx.coroutines.flow.Flow<List<GoalEntity>> = dao.observeAll()
    suspend fun all(): List<GoalEntity> = dao.all()
    suspend fun save(goal: GoalEntity): Long {
        val action = if (goal.id == 0L) ActivityLogRepository.Action.ADD else ActivityLogRepository.Action.EDIT
        val id = if (goal.id == 0L) dao.insert(goal) else { dao.update(goal); goal.id }
        ActivityRecorder.record(action, ActivityLogRepository.Section.GOALS, "هدف")
        return id
    }
    suspend fun delete(id: Long) {
        dao.delete(id)
        ActivityRecorder.record(ActivityLogRepository.Action.DELETE, ActivityLogRepository.Section.GOALS, "هدف")
    }
    suspend fun clear() = dao.deleteAll()
    suspend fun replaceAll(items: List<GoalEntity>) { dao.deleteAll(); dao.insertAll(items) }
}

/** بنود قوائم التحقق: تُحذف مع المهمة، ومفيش بند بيفضل معلّق بعد حذف مهمته. */
class TaskChecklistRepository(private val dao: TaskChecklistDao) {
    fun observeFor(taskId: Long): kotlinx.coroutines.flow.Flow<List<TaskChecklistEntity>> = dao.observeFor(taskId)
    fun observeAll(): kotlinx.coroutines.flow.Flow<List<TaskChecklistEntity>> = dao.observeAll()
    suspend fun forTask(taskId: Long): List<TaskChecklistEntity> = dao.forTask(taskId)
    suspend fun all(): List<TaskChecklistEntity> = dao.all()
    suspend fun add(taskId: Long, text: String, position: Int): Long {
        val id = dao.insert(TaskChecklistEntity(taskId = taskId, text = text.trim(), position = position))
        ActivityRecorder.record(ActivityLogRepository.Action.ADD, ActivityLogRepository.Section.TASKS, "بند تحقق")
        return id
    }
    suspend fun update(item: TaskChecklistEntity) {
        dao.update(item)
        ActivityRecorder.record(ActivityLogRepository.Action.EDIT, ActivityLogRepository.Section.TASKS, "بند تحقق")
    }
    suspend fun delete(id: Long) {
        dao.delete(id)
        ActivityRecorder.record(ActivityLogRepository.Action.DELETE, ActivityLogRepository.Section.TASKS, "بند تحقق")
    }
    suspend fun deleteForTask(taskId: Long) = dao.deleteForTask(taskId)
    suspend fun clear() = dao.deleteAll()
    suspend fun replaceAll(items: List<TaskChecklistEntity>) { dao.deleteAll(); dao.insertAll(items) }
}

/** سجل سداد الديون: كل دفعة سطر مستقل، والإجمالي المسدد مجموع الدفعات. */
class DebtPaymentRepository(private val dao: DebtPaymentDao) {
    suspend fun all(): List<DebtPaymentEntity> = dao.all()
    suspend fun forDebt(debtId: Long): List<DebtPaymentEntity> = dao.forDebt(debtId)
    suspend fun paidTotal(debtId: Long): Double = dao.paidTotal(debtId)

    suspend fun addPayment(debtId: Long, amount: Double, date: Long = System.currentTimeMillis(), note: String = ""): Long {
        ActivityRecorder.record(ActivityLogRepository.Action.ADD, ActivityLogRepository.Section.DEBTS, "تحصيل دين")
        require(amount > 0) { "قيمة الدفعة لازم تكون أكبر من صفر" }
        return dao.insert(DebtPaymentEntity(debtId = debtId, amount = amount, date = date, note = note))
    }

    /** حذف دفعة واحدة: الطالب (ViewModel) هو اللي بيعدّل الإجمالي المسدد على الدين. */
    suspend fun delete(paymentId: Long) {
        dao.delete(paymentId)
        ActivityRecorder.record(ActivityLogRepository.Action.DELETE, ActivityLogRepository.Section.DEBTS, "تحصيل دين")
    }
}
