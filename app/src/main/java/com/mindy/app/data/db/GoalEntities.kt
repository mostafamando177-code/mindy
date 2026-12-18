package com.mindy.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * هدف أسبوعي أو شهري: عنوان + فترة + مقياس + قيمة مستهدفة.
 * المقياس بيحدد إزاي بيتحسب التقدم من بيانات التطبيق نفسها،
 * و«يدوي» معناه إن المستخدم بيسجّل التقدم بنفسه.
 */
@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    /** WEEKLY أو MONTHLY */
    val period: String,
    /** TASKS_COMPLETED أو WORK_DAYS أو HABITS_DONE أو MANUAL */
    val metric: String,
    val target: Int,
    @ColumnInfo(defaultValue = "0") val manualValue: Int = 0,
    @ColumnInfo(defaultValue = "0") val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface GoalDao {

    @Query("SELECT * FROM goals ORDER BY isArchived ASC, id ASC")
    fun observeAll(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals ORDER BY isArchived ASC, id ASC")
    suspend fun all(): List<GoalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(goal: GoalEntity): Long

    @Update
    suspend fun update(goal: GoalEntity)

    @Query("DELETE FROM goals WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM goals")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<GoalEntity>)
}

/** ترحيل ٦ → ٧: أهداف أسبوعية وشهرية. جدول جديد بس، مفيش أي تغيير في جداول موجودة. */
object GoalSchema {

    const val PERIOD_WEEKLY = "WEEKLY"
    const val PERIOD_MONTHLY = "MONTHLY"

    const val METRIC_TASKS = "TASKS_COMPLETED"
    const val METRIC_WORK_DAYS = "WORK_DAYS"
    const val METRIC_HABITS = "HABITS_DONE"
    const val METRIC_MANUAL = "MANUAL"

    val CREATE_GOALS = """
        CREATE TABLE IF NOT EXISTS `goals` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `title` TEXT NOT NULL,
            `period` TEXT NOT NULL,
            `metric` TEXT NOT NULL,
            `target` INTEGER NOT NULL,
            `manualValue` INTEGER NOT NULL DEFAULT 0,
            `isArchived` INTEGER NOT NULL DEFAULT 0,
            `createdAt` INTEGER NOT NULL
        )
    """.trimIndent()
}
