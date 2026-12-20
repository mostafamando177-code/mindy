package com.mindy.app.data.repo

import com.mindy.app.data.db.BudgetEntity
import com.mindy.app.data.db.BudgetDao
import com.mindy.app.data.db.DebtDao
import com.mindy.app.data.db.DebtEntity
import com.mindy.app.data.db.EventDao
import com.mindy.app.data.db.EventEntity
import com.mindy.app.data.db.FileDao
import com.mindy.app.data.db.FileEntryEntity
import com.mindy.app.data.db.FileSourceEntity
import com.mindy.app.data.db.FocusDao
import com.mindy.app.data.db.FocusSessionEntity
import com.mindy.app.data.db.HabitDao
import com.mindy.app.data.db.HabitEntity
import com.mindy.app.data.db.HabitLogDao
import com.mindy.app.data.db.HabitLogEntity
import com.mindy.app.data.db.NoteDao
import com.mindy.app.data.db.NoteEntity
import com.mindy.app.data.db.TaskDao
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.db.TransactionDao
import com.mindy.app.data.db.WalletDao
import com.mindy.app.data.db.WalletEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.util.Dates
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

class TaskRepository(private val dao: TaskDao) {
    fun observeAll(): Flow<List<TaskEntity>> = dao.observeAll()
    fun pendingCount(): Flow<Int> = dao.observePendingCount()
    fun completedCount(): Flow<Int> = dao.observeCompletedCount()
    fun completedSince(from: Long): Flow<Int> = dao.observeCompletedSince(from)
    fun overdueCount(now: Long = System.currentTimeMillis()): Flow<Int> = dao.observeOverdueCount(now)
    suspend fun byId(id: Long): TaskEntity? = dao.byId(id)
    suspend fun all(): List<TaskEntity> = dao.all()
    suspend fun pendingWithDue(): List<TaskEntity> = dao.pendingWithDue()
    suspend fun save(task: TaskEntity): Long {
        val action = if (task.id == 0L) ActivityLogRepository.Action.ADD else ActivityLogRepository.Action.EDIT
        val id = if (task.id == 0L) dao.insert(task.copy(updatedAt = System.currentTimeMillis()))
        else { dao.update(task.copy(updatedAt = System.currentTimeMillis())); task.id }
        ActivityRecorder.record(action, ActivityLogRepository.Section.TASKS, "مهمة")
        return id
    }

    suspend fun setCompleted(task: TaskEntity, completed: Boolean) {
        ActivityRecorder.record(ActivityLogRepository.Action.EDIT, ActivityLogRepository.Section.TASKS, "حالة المهمة")
        dao.update(task.copy(isCompleted = completed, completedAt = if (completed) System.currentTimeMillis() else null, updatedAt = System.currentTimeMillis()))
    }
    suspend fun delete(task: TaskEntity) {
        dao.delete(task)
        ActivityRecorder.record(ActivityLogRepository.Action.DELETE, ActivityLogRepository.Section.TASKS, "مهمة")
    }
    suspend fun replaceAll(items: List<TaskEntity>) { dao.deleteAll(); dao.insertAll(items) }
    suspend fun clear() = dao.deleteAll()
}

class EventRepository(private val dao: EventDao) {
    fun observeAll(): Flow<List<EventEntity>> = dao.observeAll()
    fun observeBetween(from: Long, to: Long): Flow<List<EventEntity>> = dao.observeBetween(from, to)
    fun observeUpcoming(limit: Int = 3): Flow<List<EventEntity>> = dao.observeUpcoming(System.currentTimeMillis(), limit)
    suspend fun all(): List<EventEntity> = dao.all()
    suspend fun upcomingWithReminder(now: Long = System.currentTimeMillis()): List<EventEntity> = dao.upcomingWithReminder(now)
    suspend fun save(event: EventEntity): Long {
        val action = if (event.id == 0L) ActivityLogRepository.Action.ADD else ActivityLogRepository.Action.EDIT
        val id = if (event.id == 0L) dao.insert(event) else { dao.update(event); event.id }
        ActivityRecorder.record(action, ActivityLogRepository.Section.EVENTS, "موعد")
        return id
    }
    suspend fun delete(event: EventEntity) {
        dao.delete(event)
        ActivityRecorder.record(ActivityLogRepository.Action.DELETE, ActivityLogRepository.Section.EVENTS, "موعد")
    }
    suspend fun replaceAll(items: List<EventEntity>) { dao.deleteAll(); dao.insertAll(items) }
    suspend fun clear() = dao.deleteAll()
}

class NoteRepository(private val dao: NoteDao) {
    fun observeAll(): Flow<List<NoteEntity>> = dao.observeAll()
    suspend fun byId(id: Long): NoteEntity? = dao.byId(id)
    suspend fun all(): List<NoteEntity> = dao.all()
    suspend fun save(note: NoteEntity): Long {
        val action = if (note.id == 0L) ActivityLogRepository.Action.ADD else ActivityLogRepository.Action.EDIT
        val id = if (note.id == 0L) dao.insert(note) else { dao.update(note); note.id }
        ActivityRecorder.record(action, ActivityLogRepository.Section.NOTES, "ملاحظة")
        return id
    }
    suspend fun delete(note: NoteEntity) {
        dao.delete(note)
        ActivityRecorder.record(ActivityLogRepository.Action.DELETE, ActivityLogRepository.Section.NOTES, "ملاحظة")
    }
    suspend fun replaceAll(items: List<NoteEntity>) { dao.deleteAll(); dao.insertAll(items) }
    suspend fun clear() = dao.deleteAll()
}

data class PeriodSummary(val income: Double, val expense: Double) {
    val balance: Double get() = income - expense
}

class FinanceRepository(
    private val transactionDao: TransactionDao,
    private val debtDao: DebtDao,
    private val budgetDao: BudgetDao,
    private val walletDao: WalletDao
) {
    companion object {
        const val INCOME = "INCOME"
        const val EXPENSE = "EXPENSE"
        const val LENT = "LENT"
        const val BORROWED = "BORROWED"
    }

    fun observeTransactions(): Flow<List<TransactionEntity>> = transactionDao.observeAll()
    fun observeBetween(from: Long, to: Long): Flow<List<TransactionEntity>> = transactionDao.observeBetween(from, to)
    fun observeSum(type: String, from: Long, to: Long): Flow<Double> = transactionDao.observeSum(type, from, to)
    suspend fun sum(type: String, from: Long, to: Long): Double = transactionDao.sum(type, from, to)

    suspend fun allTransactions(): List<TransactionEntity> = transactionDao.all()
    /**
     * كل حركة مالية لازم تحمل محفظة صريحة. لو المستدعي ما حددش محفظة،
     * تُكتب المحفظة الافتراضية في السجل نفسه وقت الحفظ — مفيش سجل بمعرّف صفر.
     */
    suspend fun saveTransaction(item: TransactionEntity): Long {
        val resolved = if (item.walletId == 0L) item.copy(walletId = resolveWalletId()) else item
        val action = if (resolved.id == 0L) ActivityLogRepository.Action.ADD else ActivityLogRepository.Action.EDIT
        val id = if (resolved.id == 0L) transactionDao.insert(resolved)
        else { transactionDao.update(resolved); resolved.id }
        ActivityRecorder.record(action, ActivityLogRepository.Section.FINANCE, "حركة مالية")
        return id
    }

    private suspend fun resolveWalletId(): Long =
        walletDao.defaultWallet()?.id ?: walletDao.insert(
            WalletEntity(name = "نقدية", isDefault = true)
        )
    suspend fun deleteTransaction(item: TransactionEntity) {
        transactionDao.delete(item)
        ActivityRecorder.record(ActivityLogRepository.Action.DELETE, ActivityLogRepository.Section.FINANCE, "حركة مالية")
    }

    fun observeDebts(): Flow<List<DebtEntity>> = debtDao.observeAll()
    suspend fun allDebts(): List<DebtEntity> = debtDao.all()
    suspend fun saveDebt(item: DebtEntity): Long {
        val action = if (item.id == 0L) ActivityLogRepository.Action.ADD else ActivityLogRepository.Action.EDIT
        val id = if (item.id == 0L) debtDao.insert(item) else { debtDao.update(item); item.id }
        ActivityRecorder.record(action, ActivityLogRepository.Section.DEBTS, "دين")
        return id
    }
    suspend fun deleteDebt(item: DebtEntity) {
        debtDao.delete(item)
        ActivityRecorder.record(ActivityLogRepository.Action.DELETE, ActivityLogRepository.Section.DEBTS, "دين")
    }

    fun observeBudgets(month: String): Flow<List<BudgetEntity>> = budgetDao.observeForMonth(month)
    suspend fun allBudgets(): List<BudgetEntity> = budgetDao.all()
    suspend fun saveBudget(item: BudgetEntity): Long {
        val action = if (item.id == 0L) ActivityLogRepository.Action.ADD else ActivityLogRepository.Action.EDIT
        val id = if (item.id == 0L) budgetDao.insert(item) else { budgetDao.update(item); item.id }
        ActivityRecorder.record(action, ActivityLogRepository.Section.BUDGETS, "ميزانية")
        return id
    }
    suspend fun deleteBudget(item: BudgetEntity) {
        budgetDao.delete(item)
        ActivityRecorder.record(ActivityLogRepository.Action.DELETE, ActivityLogRepository.Section.BUDGETS, "ميزانية")
    }

    suspend fun replaceAll(
        transactions: List<TransactionEntity>,
        debts: List<DebtEntity>,
        budgets: List<BudgetEntity>
    ) {
        transactionDao.deleteAll(); transactionDao.insertAll(transactions)
        debtDao.deleteAll(); debtDao.insertAll(debts)
        budgetDao.deleteAll(); budgetDao.insertAll(budgets)
    }

    suspend fun clear() {
        transactionDao.deleteAll(); debtDao.deleteAll(); budgetDao.deleteAll()
    }
}

data class HabitWithLogs(
    val habit: HabitEntity,
    val logs: List<HabitLogEntity>
) {
    val completedDays: Set<Long> get() = logs.map { it.epochDay }.toSet()

    fun isCompletedOn(epochDay: Long): Boolean = completedDays.contains(epochDay)

    fun isCompletedToday(): Boolean = isCompletedOn(Dates.epochDay())

    fun currentStreak(): Int {
        val days = completedDays
        if (days.isEmpty()) return 0
        var streak = 0
        var cursor = Dates.epochDay()
        if (!days.contains(cursor)) {
            cursor -= 1
            if (!days.contains(cursor)) return 0
        }
        while (days.contains(cursor)) {
            streak++
            cursor--
        }
        return streak
    }

    fun bestStreak(): Int {
        val sorted = completedDays.sorted()
        if (sorted.isEmpty()) return 0
        var best = 1
        var run = 1
        for (i in 1 until sorted.size) {
            if (sorted[i] == sorted[i - 1] + 1) run++ else run = 1
            if (run > best) best = run
        }
        return best
    }

    fun expectedInLast(days: Int): Int {
        if (days <= 0) return 0
        val today = Dates.epochDay()
        return com.mindy.app.util.HabitSchedule.expectedInRange(habit, today - (days - 1), today)
    }

    fun completionRate(days: Int): Int {
        if (days <= 0) return 0
        val expected = expectedInLast(days)
        if (expected <= 0) return 0
        return ((doneInLast(days) * 100) / expected).coerceIn(0, 100)
    }

    fun isScheduledToday(): Boolean = com.mindy.app.util.HabitSchedule.isScheduledToday(habit)

    fun doneInLast(days: Int): Int {
        val today = Dates.epochDay()
        val from = today - (days - 1)
        return completedDays.count { it in from..today }
    }
}

class HabitRepository(
    private val habitDao: HabitDao,
    private val logDao: HabitLogDao
) {
    fun observeHabits(): Flow<List<HabitEntity>> = habitDao.observeActive()
    fun observeLogs(): Flow<List<HabitLogEntity>> = logDao.observeAll()
    suspend fun allHabits(): List<HabitEntity> = habitDao.all()
    suspend fun allLogs(): List<HabitLogEntity> = logDao.all()
    suspend fun saveHabit(item: HabitEntity): Long {
        val action = if (item.id == 0L) ActivityLogRepository.Action.ADD else ActivityLogRepository.Action.EDIT
        val id = if (item.id == 0L) habitDao.insert(item) else { habitDao.update(item); item.id }
        ActivityRecorder.record(action, ActivityLogRepository.Section.HABITS, "عادة")
        return id
    }
    suspend fun deleteHabit(item: HabitEntity) {
        logDao.deleteForHabit(item.id)
        habitDao.delete(item)
        ActivityRecorder.record(ActivityLogRepository.Action.DELETE, ActivityLogRepository.Section.HABITS, "عادة")
    }

    suspend fun toggleOn(habitId: Long, epochDay: Long): Boolean = toggleToday(habitId, epochDay)

    suspend fun toggleToday(habitId: Long, epochDay: Long = Dates.epochDay()): Boolean {
        return if (logDao.countFor(habitId, epochDay) > 0) {
            logDao.deleteFor(habitId, epochDay)
            ActivityRecorder.record(ActivityLogRepository.Action.DELETE, ActivityLogRepository.Section.HABITS, "تسجيل عادة")
            false
        } else {
            logDao.insert(HabitLogEntity(habitId = habitId, epochDay = epochDay))
            ActivityRecorder.record(ActivityLogRepository.Action.ADD, ActivityLogRepository.Section.HABITS, "تسجيل عادة")
            true
        }
    }

    /** تسجيل التزام مرة واحدة في اليوم؛ لو مسجّل بالفعل ما بيتكررش ولا بيتشالش. */
    suspend fun logOn(habitId: Long, epochDay: Long) {
        if (logDao.countFor(habitId, epochDay) > 0) return
        logDao.insert(HabitLogEntity(habitId = habitId, epochDay = epochDay))
        ActivityRecorder.record(ActivityLogRepository.Action.ADD, ActivityLogRepository.Section.HABITS, "تسجيل عادة")
    }

    suspend fun replaceAll(habits: List<HabitEntity>, logs: List<HabitLogEntity>) {
        logDao.deleteAll(); habitDao.deleteAll()
        habitDao.insertAll(habits); logDao.insertAll(logs)
    }

    suspend fun clear() { logDao.deleteAll(); habitDao.deleteAll() }
}

class FocusRepository(private val dao: FocusDao) {
    fun observeRecent(): Flow<List<FocusSessionEntity>> = dao.observeRecent()
    fun observeSecondsSince(from: Long): Flow<Long> = dao.observeSecondsSince(from)
    suspend fun all(): List<FocusSessionEntity> = dao.all()
    suspend fun save(item: FocusSessionEntity): Long = dao.insert(item)
    suspend fun delete(item: FocusSessionEntity) = dao.delete(item)
    suspend fun replaceAll(items: List<FocusSessionEntity>) { dao.deleteAll(); dao.insertAll(items) }
    suspend fun clear() = dao.deleteAll()
}

class FileRepository(private val dao: FileDao) {
    fun observeSources(): Flow<List<FileSourceEntity>> = dao.observeSources()
    fun observeEntries(): Flow<List<FileEntryEntity>> = dao.observeEntries()
    suspend fun sources(): List<FileSourceEntity> = dao.sources()
    suspend fun entries(): List<FileEntryEntity> = dao.entries()
    suspend fun addSource(item: FileSourceEntity): Long = dao.insertSource(item)
    suspend fun removeSource(id: Long) = dao.deleteSource(id)
    suspend fun entryByUri(uri: String): FileEntryEntity? = dao.entryByUri(uri)
    suspend fun addEntry(item: FileEntryEntity): Long = dao.insertEntry(item)
    suspend fun updateEntry(item: FileEntryEntity) = dao.updateEntry(item)
    suspend fun deleteEntry(item: FileEntryEntity) = dao.deleteEntry(item)
    suspend fun replaceAll(sources: List<FileSourceEntity>, entries: List<FileEntryEntity>) {
        dao.deleteAllSources(); dao.deleteAllEntries()
        dao.insertSources(sources); dao.insertEntries(entries)
    }
    suspend fun clear() { dao.deleteAllSources(); dao.deleteAllEntries() }
}

fun monthRange(date: LocalDate = LocalDate.now()): Pair<Long, Long> {
    val start = Dates.startOfMonth(java.time.YearMonth.from(date))
    val end = Dates.endOfMonth(java.time.YearMonth.from(date))
    return start to end
}
