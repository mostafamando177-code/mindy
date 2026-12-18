package com.mindy.app.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * سجل تدقيق الحضور والسلف: سطر لكل تغيير، بإضافة فقط.
 *
 * مفيش تعديل ولا حذف لسطر تدقيق: لو المستخدم عدّل يوم أو حذفه، القديم بيفضل
 * مسجّل بالتاريخ اللي حصل فيه التغيير. السجل مش بيأثر على أي حساب، هو بس شاهد.
 */
@Entity(
    tableName = "work_audit",
    indices = [Index(value = ["jobId", "epochDay"], name = "index_work_audit_job_day")]
)
data class WorkAuditEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** معرّف صف الحضور المرتبط، أو صفر لو الصف كان جديد */
    val entryId: Long = 0,
    val jobId: Long,
    val epochDay: Long,
    /** ATTENDANCE أو REST أو ABSENT أو CLEAR أو ADVANCE_ADD أو ADVANCE_DELETE */
    val action: String,
    /** وصف مختصر للحالة قبل التغيير، فاضي لو مفيش سجل قبل كده */
    val beforeText: String = "",
    val afterText: String = "",
    val at: Long = System.currentTimeMillis()
)

@Dao
interface WorkAuditDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: WorkAuditEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<WorkAuditEntity>)

    @Query("SELECT * FROM work_audit ORDER BY at DESC, id DESC")
    fun observeRecent(): Flow<List<WorkAuditEntity>>

    @Query("SELECT * FROM work_audit ORDER BY at DESC, id DESC")
    suspend fun all(): List<WorkAuditEntity>

    @Query("SELECT * FROM work_audit WHERE jobId = :jobId ORDER BY at DESC, id DESC LIMIT :limit")
    suspend fun forJob(jobId: Long, limit: Int = 200): List<WorkAuditEntity>

    @Query("SELECT * FROM work_audit WHERE epochDay = :epochDay ORDER BY at DESC, id DESC")
    suspend fun forDay(epochDay: Long): List<WorkAuditEntity>

    @Query("DELETE FROM work_audit")
    suspend fun deleteAll()
}

/** ترحيل ٨ → ٩: جدول تدقيق الحضور والسلف. إضافة فقط، ومفيش أي تغيير في الجداول الموجودة. */
object WorkAuditSchema {

    const val ACTION_ATTENDANCE = "ATTENDANCE"
    const val ACTION_REST = "REST"
    const val ACTION_ABSENT = "ABSENT"
    const val ACTION_CLEAR = "CLEAR"
    const val ACTION_ADVANCE_ADD = "ADVANCE_ADD"
    const val ACTION_ADVANCE_DELETE = "ADVANCE_DELETE"
    const val ACTION_ADVANCE_REPAY = "ADVANCE_REPAY"
    const val ACTION_REWARD = "REWARD"
    const val ACTION_DEDUCTION = "DEDUCTION"

    val CREATE_WORK_AUDIT = """
        CREATE TABLE IF NOT EXISTS `work_audit` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `entryId` INTEGER NOT NULL,
            `jobId` INTEGER NOT NULL,
            `epochDay` INTEGER NOT NULL,
            `action` TEXT NOT NULL,
            `beforeText` TEXT NOT NULL,
            `afterText` TEXT NOT NULL,
            `at` INTEGER NOT NULL
        )
    """.trimIndent()

    val CREATE_WORK_AUDIT_INDEX =
        "CREATE INDEX IF NOT EXISTS `index_work_audit_job_day` ON `work_audit` (`jobId`, `epochDay`)"
}
