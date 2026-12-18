package com.mindy.app.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query

/**
 * سطر في سجل النشاط: نوع العملية والقسم ووصف قصير، بالوقت.
 * مفيش أي نص من بيانات المستخدم هنا — الوصف بيتكتب من الكود (زي "مهمة" أو "وظيفة"),
 * مش من محتوى الحقول، عشان السجل ما يبقاش نسخة تانية من البيانات.
 */
@Entity(
    tableName = "activity_log",
    indices = [Index("at"), Index("section"), Index("action")]
)
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** وقت العملية بالمللي ثانية. */
    val at: Long = System.currentTimeMillis(),
    /** ADD / EDIT / DELETE */
    val action: String,
    /** القسم: tasks / notes / finance / debts / habits / work / jobs / savings / projects / wallets / goals */
    val section: String,
    /** وصف قصير من الكود، مش نص المستخدم. */
    val summary: String = ""
)

object ActivityLogSchema {

    val CREATE = """
        CREATE TABLE IF NOT EXISTS `activity_log` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `at` INTEGER NOT NULL,
            `action` TEXT NOT NULL,
            `section` TEXT NOT NULL,
            `summary` TEXT NOT NULL
        )
    """.trimIndent()

    val CREATE_INDEX_AT = "CREATE INDEX IF NOT EXISTS `index_activity_log_at` ON `activity_log` (`at`)"
    val CREATE_INDEX_SECTION = "CREATE INDEX IF NOT EXISTS `index_activity_log_section` ON `activity_log` (`section`)"
    val CREATE_INDEX_ACTION = "CREATE INDEX IF NOT EXISTS `index_activity_log_action` ON `activity_log` (`action`)"
}

@Dao
interface ActivityLogDao {

    @Insert
    suspend fun insert(item: ActivityLogEntity): Long

    @Insert
    suspend fun insertAll(items: List<ActivityLogEntity>)

    @Query("SELECT * FROM activity_log ORDER BY at DESC, id DESC")
    suspend fun all(): List<ActivityLogEntity>

    @Query("SELECT * FROM activity_log ORDER BY at DESC, id DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<ActivityLogEntity>

    @Query(
        """
        SELECT * FROM activity_log
        WHERE (:section IS NULL OR section = :section)
          AND (:action IS NULL OR action = :action)
          AND (:query IS NULL OR summary LIKE '%' || :query || '%' OR section LIKE '%' || :query || '%')
        ORDER BY at DESC, id DESC
        LIMIT :limit
        """
    )
    suspend fun search(section: String?, action: String?, query: String?, limit: Int): List<ActivityLogEntity>

    @Query("DELETE FROM activity_log")
    suspend fun deleteAll()
}
