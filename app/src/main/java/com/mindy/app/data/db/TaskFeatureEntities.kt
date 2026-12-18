package com.mindy.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * بند في قائمة تحقق مهمة. البنود تُحذف مع المهمة نفسها، ومفيش مهمة بتتحذف
 * وتسيب بنود معلّقة.
 */
@Entity(
    tableName = "task_checklist",
    indices = [Index(value = ["taskId"], name = "index_task_checklist_taskId")]
)
data class TaskChecklistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val text: String,
    @ColumnInfo(defaultValue = "0") val isDone: Boolean = false,
    val position: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)
