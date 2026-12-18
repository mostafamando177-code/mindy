package com.mindy.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** بنود قوائم التحقق: كل بند تابع لمهمة واحدة. */
@Dao
interface TaskChecklistDao {

    @Query("SELECT * FROM task_checklist WHERE taskId = :taskId ORDER BY position ASC, id ASC")
    fun observeFor(taskId: Long): Flow<List<TaskChecklistEntity>>

    @Query("SELECT * FROM task_checklist WHERE taskId = :taskId ORDER BY position ASC, id ASC")
    suspend fun forTask(taskId: Long): List<TaskChecklistEntity>

    @Query("SELECT * FROM task_checklist ORDER BY taskId ASC, position ASC, id ASC")
    suspend fun all(): List<TaskChecklistEntity>

    @Query("SELECT * FROM task_checklist ORDER BY taskId ASC, position ASC, id ASC")
    fun observeAll(): Flow<List<TaskChecklistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: TaskChecklistEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<TaskChecklistEntity>)

    @Update
    suspend fun update(item: TaskChecklistEntity)

    @Query("DELETE FROM task_checklist WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM task_checklist WHERE taskId = :taskId")
    suspend fun deleteForTask(taskId: Long)

    @Query("DELETE FROM task_checklist")
    suspend fun deleteAll()
}

/**
 * قراءة سلاسل التكرار: كل مرة ليها رقم داخل السلسلة، والتكرار بيمنع التكرار
 * بمعرّف السلسلة ورقم المرة، مش بالعنوان ولا بالتاريخ.
 */
@Dao
interface TaskSeriesDao {

    @Query("SELECT COUNT(*) FROM tasks WHERE seriesId = :seriesId AND occurrenceIndex = :occurrenceIndex")
    suspend fun countInSeries(seriesId: Long, occurrenceIndex: Int): Int

    @Query("SELECT * FROM tasks WHERE seriesId = :seriesId ORDER BY occurrenceIndex ASC")
    suspend fun inSeries(seriesId: Long): List<TaskEntity>

    @Query("SELECT MAX(occurrenceIndex) FROM tasks WHERE seriesId = :seriesId")
    suspend fun maxOccurrence(seriesId: Long): Int?
}
