package com.mindy.app.data.repo

import androidx.room.withTransaction
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.db.PayAdjustmentDao
import com.mindy.app.data.db.PayAdjustmentEntity
import com.mindy.app.data.db.WorkAdvanceDao
import com.mindy.app.data.db.WorkAdvanceEntity
import com.mindy.app.data.db.WorkAuditDao
import com.mindy.app.data.db.WorkAuditEntity
import com.mindy.app.data.db.WorkAuditSchema
import com.mindy.app.data.db.WorkDao
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.util.Money
import com.mindy.app.util.PayRules
import kotlinx.coroutines.flow.Flow

/**
 * كل تغيير في الحضور أو السلف بيمرّ من هنا.
 *
 * سطر التدقيق بيتكتب في نفس المعاملة اللي بتكتب السجل، فمستحيل يتسجل تغيير من غير أثر
 * في السجل — سواء جاء من الشاشة أو من الأوامر السريعة أو من أي مسار كتابة تاني.
 * الـ DAO الخاص بالتدقيق اختياري في التركيب عشان الاختبارات القديمة تفضل زي ما هي.
 */
class WorkRepository(
    private val dao: WorkDao,
    private val advanceDao: WorkAdvanceDao,
    private val auditDao: WorkAuditDao? = null,
    private val db: MindyDatabase? = null,
    private val payAdjustmentDao: PayAdjustmentDao? = null
) {

    fun observeAll(): Flow<List<WorkEntryEntity>> = dao.observeAll()

    fun observeAdvances(): Flow<List<WorkAdvanceEntity>> = advanceDao.observeAll()

    suspend fun all(): List<WorkEntryEntity> = dao.all()

    suspend fun allAdvances(): List<WorkAdvanceEntity> = advanceDao.all()

    suspend fun byDay(epochDay: Long): WorkEntryEntity? = dao.byDay(epochDay)

    suspend fun byDayForJob(jobId: Long, epochDay: Long): WorkEntryEntity? = dao.byDayForJob(jobId, epochDay)

    suspend fun activeJobId(): Long? = dao.activeJobId()

    /**
     * يسجّل الحضور مرة واحدة لكل يوم لكل وظيفة: نفس اليوم في وظيفة تانية صف مستقل،
     * ونفس اليوم في نفس الوظيفة يحدّث الصف الموجود ولا ينشئ واحد جديد.
     * أي استدعاء قديم بلا وظيفة (jobId = 0) يتسجّل على الوظيفة النشطة، فسلوك الوظيفة الواحدة ما اتغيرش.
     */
    suspend fun save(entry: WorkEntryEntity): Long {
        val jobId = if (entry.jobId == 0L) (dao.activeJobId() ?: 0L) else entry.jobId
        val resolved = entry.copy(jobId = jobId)
        val savedId = inTransaction {
            val existing = dao.byDayForJob(jobId, entry.epochDay)
            val id = dao.upsert(
                if (existing == null) resolved else resolved.copy(id = existing.id, createdAt = existing.createdAt)
            )
            recordAudit(
                entryId = id,
                jobId = jobId,
                epochDay = entry.epochDay,
                action = actionFor(resolved),
                before = existing,
                after = dao.byDayForJob(jobId, entry.epochDay)
            )
            id
        }
        ActivityRecorder.record(
            if (entry.id == 0L) ActivityLogRepository.Action.ADD else ActivityLogRepository.Action.EDIT,
            ActivityLogRepository.Section.WORK,
            "يوم حضور"
        )
        return savedId
    }

    /** حذف سجل حضور: سطر التدقيق بيتكتب قبل الحذف في نفس المعاملة، وبيفضل بعد الحذف. */
    suspend fun delete(id: Long) {
        inTransaction {
            val entry = dao.all().firstOrNull { it.id == id }
            if (entry != null) {
                recordAudit(
                    entryId = entry.id,
                    jobId = entry.jobId,
                    epochDay = entry.epochDay,
                    action = WorkAuditSchema.ACTION_CLEAR,
                    before = entry,
                    after = null
                )
            }
            dao.delete(id)
            id
        }
    }

    suspend fun saveAdvance(advance: WorkAdvanceEntity): Long {
        val id = saveAdvanceInTransaction(advance)
        ActivityRecorder.record(
            if (advance.id == 0L) ActivityLogRepository.Action.ADD else ActivityLogRepository.Action.EDIT,
            ActivityLogRepository.Section.WORK,
            "سلفة"
        )
        return id
    }

    private suspend fun saveAdvanceInTransaction(advance: WorkAdvanceEntity): Long = inTransaction {
        val id = advanceDao.upsert(advance)
        auditDao?.insert(
            WorkAuditEntity(
                entryId = id,
                jobId = advance.jobId,
                epochDay = advance.epochDay,
                action = WorkAuditSchema.ACTION_ADVANCE_ADD,
                beforeText = "",
                afterText = "سلفة ${Money.plain(advance.amount)}"
            )
        )
        id
    }

    suspend fun deleteAdvance(id: Long) {
        deleteAdvanceInTransaction(id)
        ActivityRecorder.record(ActivityLogRepository.Action.DELETE, ActivityLogRepository.Section.WORK, "سلفة")
    }

    private suspend fun deleteAdvanceInTransaction(id: Long) = inTransaction {
        val advance = advanceDao.all().firstOrNull { it.id == id }
        if (advance != null) {
            auditDao?.insert(
                WorkAuditEntity(
                    entryId = advance.id,
                    jobId = advance.jobId,
                    epochDay = advance.epochDay,
                    action = WorkAuditSchema.ACTION_ADVANCE_DELETE,
                    beforeText = "سلفة ${Money.plain(advance.amount)}",
                    afterText = ""
                )
            )
        }
        advanceDao.delete(id)
    }

    /** نتيجة السداد: إما المبلغ اللي اتسجّل بالظبط، أو رفض بسبب واضح ومعاه المتبقي. */
    sealed class RepayResult {
        data class Done(val applied: Double, val outstanding: Double) : RepayResult()
        data class Rejected(val reason: RepayReason, val outstanding: Double) : RepayResult()
        data object NotFound : RepayResult()
    }

    enum class RepayReason { INVALID_AMOUNT, EXCEEDS_OUTSTANDING, ALREADY_SETTLED }

    /**
     * سداد جزء من سلفة: المبلغ المسدد بيزيد على السجل المحفوظ، والسطر بيتكتب في سجل التدقيق
     * في نفس المعاملة. السداد مش بيمسح السلفة: المتبقي هو اللي بيتخصم من المرتب.
     *
     * المبلغ اللي أكبر من المتبقي بيترفض ومعاه المتبقي — مفيش تسجيل مبلغ أصغر من اللي المستخدم كتبه.
     */
    suspend fun repayAdvance(advanceId: Long, amount: Double): RepayResult = inTransaction {
        val advance = advanceDao.all().firstOrNull { it.id == advanceId }
            ?: return@inTransaction RepayResult.NotFound
        val outstanding = PayRules.outstandingAdvance(advance.amount, advance.repaidAmount)
        if (outstanding <= 0.0) return@inTransaction RepayResult.Rejected(RepayReason.ALREADY_SETTLED, 0.0)
        val requested = PayRules.money(amount)
        if (requested <= 0.0) return@inTransaction RepayResult.Rejected(RepayReason.INVALID_AMOUNT, outstanding)
        if (requested > outstanding) return@inTransaction RepayResult.Rejected(RepayReason.EXCEEDS_OUTSTANDING, outstanding)
        advanceDao.upsert(
            advance.copy(repaidAmount = PayRules.money(advance.repaidAmount + requested))
        )
        auditDao?.insert(
            WorkAuditEntity(
                entryId = advance.id,
                jobId = advance.jobId,
                epochDay = advance.epochDay,
                action = WorkAuditSchema.ACTION_ADVANCE_REPAY,
                beforeText = "سلفة ${Money.plain(advance.amount)} • مسدد ${Money.plain(advance.repaidAmount)}",
                afterText = "مسدد ${Money.plain(PayRules.money(advance.repaidAmount + requested))} • باقي ${Money.plain(PayRules.money(outstanding - requested))}"
            )
        )
        RepayResult.Done(applied = requested, outstanding = PayRules.money(outstanding - requested))
    }

    fun observeAdjustments(): Flow<List<PayAdjustmentEntity>> =
        payAdjustmentDao?.observeAll() ?: kotlinx.coroutines.flow.flowOf(emptyList())

    suspend fun allAdjustments(): List<PayAdjustmentEntity> = payAdjustmentDao?.all() ?: emptyList()

    /** مكافأة أو خصم: السطر + سطر التدقيق في معاملة واحدة. */
    suspend fun saveAdjustment(item: PayAdjustmentEntity): Long {
        val id = saveAdjustmentInTransaction(item)
        ActivityRecorder.record(
            if (item.id == 0L) ActivityLogRepository.Action.ADD else ActivityLogRepository.Action.EDIT,
            ActivityLogRepository.Section.WORK,
            if (item.kind == PayAdjustmentEntity.REWARD) "مكافأة" else "خصم"
        )
        return id
    }

    private suspend fun saveAdjustmentInTransaction(item: PayAdjustmentEntity): Long = inTransaction {
        val resolved = if (item.jobId == 0L) item.copy(jobId = dao.activeJobId() ?: 0L) else item
        val id = payAdjustmentDao?.upsert(resolved) ?: 0L
        val label = if (resolved.kind == PayAdjustmentEntity.REWARD) "مكافأة" else "خصم"
        auditDao?.insert(
            WorkAuditEntity(
                entryId = id,
                jobId = resolved.jobId,
                epochDay = resolved.epochDay,
                action = if (resolved.kind == PayAdjustmentEntity.REWARD) {
                    WorkAuditSchema.ACTION_REWARD
                } else {
                    WorkAuditSchema.ACTION_DEDUCTION
                },
                beforeText = "",
                afterText = "$label ${Money.plain(resolved.amount)}"
            )
        )
        id
    }

    suspend fun deleteAdjustment(id: Long) {
        deleteAdjustmentInTransaction(id)
        ActivityRecorder.record(ActivityLogRepository.Action.DELETE, ActivityLogRepository.Section.WORK, "تعديل على المرتب")
    }

    private suspend fun deleteAdjustmentInTransaction(id: Long) = inTransaction {
        val item = payAdjustmentDao?.byId(id)
        if (item != null) {
            val label = if (item.kind == PayAdjustmentEntity.REWARD) "مكافأة" else "خصم"
            auditDao?.insert(
                WorkAuditEntity(
                    entryId = item.id,
                    jobId = item.jobId,
                    epochDay = item.epochDay,
                    action = if (item.kind == PayAdjustmentEntity.REWARD) {
                        WorkAuditSchema.ACTION_REWARD
                    } else {
                        WorkAuditSchema.ACTION_DEDUCTION
                    },
                    beforeText = "$label ${Money.plain(item.amount)}",
                    afterText = "محذوف"
                )
            )
        }
        payAdjustmentDao?.delete(id)
    }

    suspend fun clear() = inTransaction {
        dao.deleteAll()
        advanceDao.deleteAll()
    }

    suspend fun insertAll(entries: List<WorkEntryEntity>, advances: List<WorkAdvanceEntity>) = inTransaction {
        dao.insertAll(entries)
        advanceDao.insertAll(advances)
    }

    private fun actionFor(entry: WorkEntryEntity): String = when {
        entry.isRest -> WorkAuditSchema.ACTION_REST
        entry.isAbsent -> WorkAuditSchema.ACTION_ABSENT
        else -> WorkAuditSchema.ACTION_ATTENDANCE
    }

    private fun describe(entry: WorkEntryEntity?): String = when {
        entry == null -> ""
        entry.isRest -> "راحة"
        entry.isAbsent -> "غياب"
        else -> {
            fun minute(value: Int) = if (value < 0) "—" else String.format("%02d:%02d", value / 60, value % 60)
            "حضور ${minute(entry.checkInMinute)}–${minute(entry.checkOutMinute)} • أجر ${Money.plain(entry.dayRate)}"
        }
    }

    private suspend fun recordAudit(
        entryId: Long,
        jobId: Long,
        epochDay: Long,
        action: String,
        before: WorkEntryEntity?,
        after: WorkEntryEntity?
    ) {
        auditDao?.insert(
            WorkAuditEntity(
                entryId = entryId,
                jobId = jobId,
                epochDay = epochDay,
                action = action,
                beforeText = describe(before),
                afterText = describe(after)
            )
        )
    }

    /** الكتابة والتدقيق في معاملة واحدة لو القاعدة متاحة، وإلا بالترتيب العادي. */
    private suspend fun <T> inTransaction(block: suspend () -> T): T {
        val database = db
        return if (database != null) database.withTransaction { block() } else block()
    }
}
