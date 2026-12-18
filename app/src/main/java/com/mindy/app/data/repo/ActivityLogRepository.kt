package com.mindy.app.data.repo

import com.mindy.app.data.db.ActivityLogDao
import com.mindy.app.data.db.ActivityLogEntity

/**
 * سجل النشاط: نقطة واحدة بيسجّل فيها كل قسم عملياته، والقراءة بفلترة بالقسم والعملية
 * وبحث في الوصف. السجل محلي بالكامل ومفيش فيه أي نص من بيانات المستخدم.
 */
class ActivityLogRepository(private val dao: ActivityLogDao) {

    /** أنواع العمليات؛ نص ثابت بيتخزن زي ما هو عشان الفلترة تبقى بسيطة. */
    object Action {
        const val ADD = "ADD"
        const val EDIT = "EDIT"
        const val DELETE = "DELETE"
    }

    /** أقسام التطبيق اللي بتتسجل. */
    object Section {
        const val TASKS = "tasks"
        const val NOTES = "notes"
        const val EVENTS = "events"
        const val FINANCE = "finance"
        const val DEBTS = "debts"
        const val BUDGETS = "budgets"
        const val HABITS = "habits"
        const val WORK = "work"
        const val JOBS = "jobs"
        const val SAVINGS = "savings"
        const val PROJECTS = "projects"
        const val WALLETS = "wallets"
        const val GOALS = "goals"
    }

    suspend fun record(action: String, section: String, summary: String = "") {
        dao.insert(ActivityLogEntity(action = action, section = section, summary = summary))
    }

    suspend fun all(): List<ActivityLogEntity> = dao.all()

    suspend fun search(
        section: String? = null,
        action: String? = null,
        query: String? = null,
        limit: Int = 300
    ): List<ActivityLogEntity> = dao.search(section, action, query?.trim()?.ifBlank { null }, limit)

    /** الاستعادة بتبدأ من نظافة: السجل بيتبدّل كله بملف النسخة. */
    suspend fun replaceAll(items: List<ActivityLogEntity>) {
        dao.deleteAll()
        if (items.isNotEmpty()) dao.insertAll(items.map { it.copy(id = 0) })
    }

    suspend fun clear() = dao.deleteAll()
}
