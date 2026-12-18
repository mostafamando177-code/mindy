package com.mindy.app.data.repo

import androidx.room.withTransaction
import com.mindy.app.data.db.MindyDatabase
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.util.TaskRepeat
import com.mindy.app.util.TaskSeries

/**
 * مولّد مرات السلسلة المتكررة.
 *
 * القواعد:
 * - هوية السلسلة هي seriesId، ورقم المرة occurrenceIndex، فمفيش اعتماد على العنوان
 *   أو التاريخ في منع التكرار: سلسلتين بنفس الاسم بيتولدوا مستقلين.
 * - لو فيه مرة جاية غير مكتملة، مفيش توليد خالص: التشغيل المتكرر آمن.
 * - لو كل المرات فاتت (متأخرة) أو مكتملة، بيتولد كل اللي فات + مرة واحدة جاية،
 *   فالتكرار بيكمل ميعاده حتى لو فيه مرة قديمة لسه ما اتكملتش.
 * - التوليد بحد أقصى [TaskSeries.MAX_PER_RUN] مرة في التشغيل، ومكتوب جوه معاملة.
 */
class TaskSeriesEngine(
    private val db: MindyDatabase,
    private val tasks: TaskRepository,
    private val onCreated: suspend (TaskEntity) -> Unit = {}
) {

    suspend fun ensureAll(now: Long = System.currentTimeMillis()) {
        val all = runCatching { tasks.all() }.getOrDefault(emptyList())
        all.filter { TaskRepeat.isRepeat(it.repeatRule) }
            .mapNotNull { if (it.seriesId > 0L) it.seriesId else it.id }
            .distinct()
            .forEach { seriesId -> runCatching { ensure(seriesId, now) } }
    }

    /**
     * إيقاف تكرار سلسلة: آخر مرة موجودة بتتحول لمهمة عادية (repeatRule = NONE)،
     * فمفيش توليد بعدها. المرات المكتملة وتواريخها ما بتتلمسش، والمرة الجاية
     * اللي اتولدت بالفعل بتفضل مهمة عادية بدل ما تتشال.
     */
    suspend fun stopSeries(seriesId: Long): Boolean {
        if (seriesId <= 0L) return false
        val rows = runCatching { db.taskSeriesDao().inSeries(seriesId) }.getOrDefault(emptyList())
        val last = rows.maxByOrNull { it.occurrenceIndex } ?: return false
        if (!TaskRepeat.isRepeat(last.repeatRule)) return false
        tasks.save(last.copy(repeatRule = TaskRepeat.NONE, repeatEvery = 1))
        if (!last.isCompleted) runCatching { onCreated(last.copy(repeatRule = TaskRepeat.NONE)) }
        return true
    }

    suspend fun ensure(seriesId: Long, now: Long = System.currentTimeMillis()) {
        if (seriesId <= 0L) return
        val dao = db.taskSeriesDao()
        val rows = dao.inSeries(seriesId)
        if (rows.isEmpty()) return
        val last = rows.maxByOrNull { it.occurrenceIndex } ?: return
        if (!TaskRepeat.isRepeat(last.repeatRule)) return
        val lastDue = last.dueAt ?: return
        // فيه مرة جاية بالفعل؟ يبقى مفيش حاجة نعملها.
        if (rows.any { !it.isCompleted && it.dueAt != null && it.dueAt > now }) return

        val anchor = TaskRepeat.anchorFor(lastDue, last.repeatAnchor)
        val planned = TaskSeries.dueAfter(
            lastDueAt = lastDue,
            rule = last.repeatRule,
            every = last.repeatEvery,
            anchorEpochDay = anchor,
            lastIndex = last.occurrenceIndex,
            now = now
        )
        planned.forEach { occurrence ->
            val created = db.withTransaction {
                if (dao.countInSeries(seriesId, occurrence.index) > 0) {
                    null
                } else {
                    val id = tasks.save(
                        last.copy(
                            id = 0L,
                            dueAt = occurrence.dueAt,
                            occurrenceIndex = occurrence.index,
                            seriesId = seriesId,
                            repeatAnchor = anchor,
                            isCompleted = false,
                            completedAt = null,
                            createdAt = System.currentTimeMillis()
                        )
                    )
                    tasks.byId(id)
                }
            }
            if (created != null) runCatching { onCreated(created) }
        }
    }
}
