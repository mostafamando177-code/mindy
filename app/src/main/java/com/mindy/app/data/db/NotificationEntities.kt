package com.mindy.app.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * سطر في سجل الإشعارات: نفس اللي اتكتب في شريط النظام، محفوظ محلياً عشان
 * شاشة الإشعارات تعرضه بعدين. مفيش أي حاجة بتتبعت بره الجهاز.
 */
@Entity(
    tableName = "notification_history",
    indices = [Index("at"), Index("isRead")]
)
data class NotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** وقت الإشعار بالمللي ثانية. */
    val at: Long = System.currentTimeMillis(),
    val title: String,
    val body: String = "",
    /** القناة اللي طلع عليها: reminders / timers / habits / backup. */
    val channel: String = "reminders",
    val isRead: Boolean = false
)

object NotificationSchema {

    val CREATE = """
        CREATE TABLE IF NOT EXISTS `notification_history` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `at` INTEGER NOT NULL,
            `title` TEXT NOT NULL,
            `body` TEXT NOT NULL,
            `channel` TEXT NOT NULL,
            `isRead` INTEGER NOT NULL
        )
    """.trimIndent()

    val CREATE_INDEX_AT =
        "CREATE INDEX IF NOT EXISTS `index_notification_history_at` ON `notification_history` (`at`)"
    val CREATE_INDEX_READ =
        "CREATE INDEX IF NOT EXISTS `index_notification_history_isRead` ON `notification_history` (`isRead`)"
}

@Dao
interface NotificationDao {

    @Insert
    suspend fun insert(item: NotificationEntity): Long

    @Insert
    suspend fun insertAll(items: List<NotificationEntity>)

    @Query("SELECT * FROM notification_history ORDER BY at DESC, id DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<NotificationEntity>

    @Query("SELECT * FROM notification_history ORDER BY at DESC, id DESC")
    suspend fun all(): List<NotificationEntity>

    @Query("SELECT COUNT(*) FROM notification_history WHERE isRead = 0")
    fun unreadCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM notification_history WHERE isRead = 0")
    suspend fun unreadCountOnce(): Int

    @Query("UPDATE notification_history SET isRead = 1 WHERE id = :id")
    suspend fun markRead(id: Long)

    @Query("UPDATE notification_history SET isRead = 1")
    suspend fun markAllRead()

    @Query("DELETE FROM notification_history")
    suspend fun deleteAll()
}
