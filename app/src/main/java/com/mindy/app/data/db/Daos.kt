package com.mindy.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY isCompleted ASC, CASE WHEN dueAt IS NULL THEN 1 ELSE 0 END, dueAt ASC, priority DESC")
    fun observeAll(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun byId(id: Long): TaskEntity?

    @Query("SELECT COUNT(*) FROM tasks WHERE isCompleted = 0")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM tasks WHERE isCompleted = 1")
    fun observeCompletedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM tasks WHERE isCompleted = 1 AND completedAt >= :from")
    fun observeCompletedSince(from: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM tasks WHERE isCompleted = 0 AND dueAt IS NOT NULL AND dueAt < :now")
    fun observeOverdueCount(now: Long): Flow<Int>

    @Query("SELECT * FROM tasks WHERE isCompleted = 0 AND dueAt IS NOT NULL")
    suspend fun pendingWithDue(): List<TaskEntity>

    @Query("SELECT * FROM tasks")
    suspend fun all(): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: TaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tasks: List<TaskEntity>)

    @Update
    suspend fun update(task: TaskEntity)

    @Delete
    suspend fun delete(task: TaskEntity)

    @Query("DELETE FROM tasks")
    suspend fun deleteAll()
}

@Dao
interface EventDao {
    @Query("SELECT * FROM events ORDER BY startAt ASC")
    fun observeAll(): Flow<List<EventEntity>>

    @Query("SELECT * FROM events WHERE startAt >= :from AND startAt <= :to ORDER BY startAt ASC")
    fun observeBetween(from: Long, to: Long): Flow<List<EventEntity>>

    @Query("SELECT * FROM events WHERE startAt >= :now ORDER BY startAt ASC LIMIT :limit")
    fun observeUpcoming(now: Long, limit: Int): Flow<List<EventEntity>>

    @Query("SELECT * FROM events")
    suspend fun all(): List<EventEntity>

    @Query("SELECT * FROM events WHERE remindMinutes IS NOT NULL AND startAt > :now")
    suspend fun upcomingWithReminder(now: Long): List<EventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: EventEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(events: List<EventEntity>)

    @Update
    suspend fun update(event: EventEntity)

    @Delete
    suspend fun delete(event: EventEntity)

    @Query("DELETE FROM events")
    suspend fun deleteAll()
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun byId(id: Long): NoteEntity?

    @Query("SELECT * FROM notes")
    suspend fun all(): List<NoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(note: NoteEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(notes: List<NoteEntity>)

    @Update
    suspend fun update(note: NoteEntity)

    @Delete
    suspend fun delete(note: NoteEntity)

    @Query("DELETE FROM notes")
    suspend fun deleteAll()
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE date >= :from AND date < :to ORDER BY date DESC")
    fun observeBetween(from: Long, to: Long): Flow<List<TransactionEntity>>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM transactions WHERE type = :type AND date >= :from AND date < :to")
    fun observeSum(type: String, from: Long, to: Long): Flow<Double>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM transactions WHERE type = :type AND date >= :from AND date < :to")
    suspend fun sum(type: String, from: Long, to: Long): Double

    @Query("SELECT * FROM transactions WHERE date >= :from AND date < :to ORDER BY date DESC")
    suspend fun between(from: Long, to: Long): List<TransactionEntity>

    @Query("SELECT * FROM transactions")
    suspend fun all(): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<TransactionEntity>)

    @Update
    suspend fun update(item: TransactionEntity)

    @Delete
    suspend fun delete(item: TransactionEntity)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}

@Dao
interface DebtDao {

    @Query("SELECT * FROM debts WHERE id = :id")
    suspend fun byId(id: Long): DebtEntity?

    @Query("SELECT * FROM debts ORDER BY isSettled ASC, date DESC")
    fun observeAll(): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debts")
    suspend fun all(): List<DebtEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: DebtEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<DebtEntity>)

    @Update
    suspend fun update(item: DebtEntity)

    @Delete
    suspend fun delete(item: DebtEntity)

    @Query("DELETE FROM debts")
    suspend fun deleteAll()
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets WHERE month = :month")
    fun observeForMonth(month: String): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets")
    suspend fun all(): List<BudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: BudgetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<BudgetEntity>)

    @Update
    suspend fun update(item: BudgetEntity)

    @Delete
    suspend fun delete(item: BudgetEntity)

    @Query("DELETE FROM budgets")
    suspend fun deleteAll()
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits WHERE isArchived = 0 ORDER BY createdAt ASC")
    fun observeActive(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits")
    suspend fun all(): List<HabitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: HabitEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<HabitEntity>)

    @Update
    suspend fun update(item: HabitEntity)

    @Delete
    suspend fun delete(item: HabitEntity)

    @Query("DELETE FROM habits")
    suspend fun deleteAll()
}

@Dao
interface HabitLogDao {
    @Query("SELECT * FROM habit_logs ORDER BY epochDay DESC")
    fun observeAll(): Flow<List<HabitLogEntity>>

    @Query("SELECT * FROM habit_logs WHERE epochDay = :epochDay")
    fun observeForDay(epochDay: Long): Flow<List<HabitLogEntity>>

    @Query("SELECT * FROM habit_logs")
    suspend fun all(): List<HabitLogEntity>

    @Query("SELECT * FROM habit_logs WHERE habitId = :habitId ORDER BY epochDay DESC")
    suspend fun forHabit(habitId: Long): List<HabitLogEntity>

    @Query("SELECT COUNT(*) FROM habit_logs WHERE habitId = :habitId AND epochDay = :epochDay")
    suspend fun countFor(habitId: Long, epochDay: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: HabitLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<HabitLogEntity>)

    @Query("DELETE FROM habit_logs WHERE habitId = :habitId AND epochDay = :epochDay")
    suspend fun deleteFor(habitId: Long, epochDay: Long)

    @Query("DELETE FROM habit_logs WHERE habitId = :habitId")
    suspend fun deleteForHabit(habitId: Long)

    @Query("DELETE FROM habit_logs")
    suspend fun deleteAll()
}

@Dao
interface FocusDao {
    @Query("SELECT * FROM focus_sessions ORDER BY startedAt DESC LIMIT 100")
    fun observeRecent(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions ORDER BY startedAt DESC")
    suspend fun all(): List<FocusSessionEntity>

    @Query("SELECT COALESCE(SUM(actualSeconds), 0) FROM focus_sessions WHERE startedAt >= :from AND type != 'BREAK'")
    fun observeSecondsSince(from: Long): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: FocusSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<FocusSessionEntity>)

    @Delete
    suspend fun delete(item: FocusSessionEntity)

    @Query("DELETE FROM focus_sessions")
    suspend fun deleteAll()
}

@Dao
interface FileDao {
    @Query("SELECT * FROM file_sources ORDER BY addedAt ASC")
    fun observeSources(): Flow<List<FileSourceEntity>>

    @Query("SELECT * FROM file_sources")
    suspend fun sources(): List<FileSourceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSource(item: FileSourceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSources(items: List<FileSourceEntity>)

    @Query("DELETE FROM file_sources WHERE id = :id")
    suspend fun deleteSource(id: Long)

    @Query("DELETE FROM file_sources")
    suspend fun deleteAllSources()

    @Query("SELECT * FROM file_entries ORDER BY name ASC")
    fun observeEntries(): Flow<List<FileEntryEntity>>

    @Query("SELECT * FROM file_entries")
    suspend fun entries(): List<FileEntryEntity>

    @Query("SELECT * FROM file_entries WHERE uri = :uri")
    suspend fun entryByUri(uri: String): FileEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntry(item: FileEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntries(items: List<FileEntryEntity>)

    @Update
    suspend fun updateEntry(item: FileEntryEntity)

    @Delete
    suspend fun deleteEntry(item: FileEntryEntity)

    @Query("DELETE FROM file_entries")
    suspend fun deleteAllEntries()
}

@Dao
interface WorkDao {
    @Query("SELECT * FROM work_entries ORDER BY epochDay DESC")
    fun observeAll(): Flow<List<WorkEntryEntity>>

    @Query("SELECT * FROM work_entries ORDER BY epochDay DESC")
    suspend fun all(): List<WorkEntryEntity>

    /**
     * المسار القديم (وظيفة واحدة): يوم واحد للوظيفة النشطة.
     * لو مفيش وظائف مسجّلة يرجّع أي سجل لليوم، عشان التطبيق يفضل شغّال قبل الترقية.
     */
    @Query(
        "SELECT * FROM work_entries WHERE epochDay = :epochDay AND (" +
            "jobId = (SELECT id FROM jobs WHERE isActive = 1 ORDER BY id ASC LIMIT 1) " +
            "OR NOT EXISTS (SELECT 1 FROM jobs)) ORDER BY id ASC LIMIT 1"
    )
    suspend fun byDay(epochDay: Long): WorkEntryEntity?

    /** سجل يوم واحد لوظيفة محددة: ده اللي بيستخدمه تعدد الوظائف. */
    @Query("SELECT * FROM work_entries WHERE epochDay = :epochDay AND jobId = :jobId LIMIT 1")
    suspend fun byDayForJob(jobId: Long, epochDay: Long): WorkEntryEntity?

    /** الوظيفة النشطة الافتراضية: أول وظيفة نشطة. */
    @Query("SELECT id FROM jobs WHERE isActive = 1 ORDER BY id ASC LIMIT 1")
    suspend fun activeJobId(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: WorkEntryEntity): Long

    @Query("DELETE FROM work_entries WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM work_entries")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<WorkEntryEntity>)

    /** أي يوم حضور بيشير لوظيفة مش موجودة يترد على الوظيفة الافتراضية. */
    @Query("UPDATE work_entries SET jobId = :jobId WHERE jobId NOT IN (SELECT id FROM jobs)")
    suspend fun reassignMissingJob(jobId: Long): Int
}

@Dao
interface WorkAdvanceDao {
    @Query("SELECT * FROM work_advances ORDER BY epochDay DESC")
    fun observeAll(): Flow<List<WorkAdvanceEntity>>

    @Query("SELECT * FROM work_advances ORDER BY epochDay DESC")
    suspend fun all(): List<WorkAdvanceEntity>

    /** سلف فترة واحدة بأيامها، للرسم الشهري من غير قراءة كل السجل. */
    @Query("SELECT * FROM work_advances WHERE epochDay >= :fromDay AND epochDay <= :toDay ORDER BY epochDay DESC")
    suspend fun betweenDays(fromDay: Long, toDay: Long): List<WorkAdvanceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(advance: WorkAdvanceEntity): Long

    @Query("DELETE FROM work_advances WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM work_advances")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(advances: List<WorkAdvanceEntity>)

    /** أي سلفة بتشير لوظيفة مش موجودة تترد على الوظيفة الافتراضية. */
    @Query("UPDATE work_advances SET jobId = :jobId WHERE jobId NOT IN (SELECT id FROM jobs)")
    suspend fun reassignMissingJob(jobId: Long): Int
}
