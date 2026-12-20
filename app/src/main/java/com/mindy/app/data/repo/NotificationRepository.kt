package com.mindy.app.data.repo

import com.mindy.app.data.db.NotificationDao
import com.mindy.app.data.db.NotificationEntity
import kotlinx.coroutines.flow.Flow

/** سجل الإشعارات المحلي: كتابة عند كل إشعار، وقراءة لشاشة الإشعارات. */
class NotificationRepository(private val dao: NotificationDao) {

    suspend fun record(title: String, body: String, channel: String) {
        if (title.isBlank()) return
        dao.insert(NotificationEntity(title = title, body = body, channel = channel))
    }

    suspend fun recent(limit: Int = 200): List<NotificationEntity> = dao.recent(limit)

    suspend fun all(): List<NotificationEntity> = dao.all()

    fun unreadCount(): Flow<Int> = dao.unreadCount()

    suspend fun markRead(id: Long) = dao.markRead(id)

    suspend fun markAllRead() = dao.markAllRead()

    suspend fun clear() = dao.deleteAll()

    suspend fun replaceAll(items: List<NotificationEntity>) {
        dao.deleteAll()
        if (items.isNotEmpty()) dao.insertAll(items)
    }
}
