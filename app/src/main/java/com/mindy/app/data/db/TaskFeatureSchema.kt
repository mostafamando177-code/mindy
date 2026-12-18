package com.mindy.app.data.db

/**
 * ترحيل ٥ → ٦: ميزات المهام (التكرار، المهام الفرعية، قوائم التحقق، الربط بموعد).
 *
 * إضافة فقط: كل عمود جديد إما nullable أو له قيمة افتراضية، فكل مهمة موجودة
 * تفضل زي ما هي بقيمها الحالية، والمهام القديمة تُقرأ كأنها غير متكررة.
 */
object TaskFeatureSchema {

    /** قواعد التكرار المسموحة، مخزّنة كنص في العمود repeatRule. */
    const val REPEAT_NONE = "NONE"
    const val REPEAT_DAILY = "DAILY"
    const val REPEAT_WEEKLY = "WEEKLY"
    const val REPEAT_MONTHLY = "MONTHLY"
    const val REPEAT_YEARLY = "YEARLY"
    const val REPEAT_CUSTOM = "CUSTOM"

    val ADD_TASK_REPEAT_RULE = "ALTER TABLE `tasks` ADD COLUMN `repeatRule` TEXT NOT NULL DEFAULT 'NONE'"
    val ADD_TASK_REPEAT_EVERY = "ALTER TABLE `tasks` ADD COLUMN `repeatEvery` INTEGER NOT NULL DEFAULT 1"
    val ADD_TASK_REPEAT_ANCHOR = "ALTER TABLE `tasks` ADD COLUMN `repeatAnchor` INTEGER NOT NULL DEFAULT 0"
    val ADD_TASK_EVENT = "ALTER TABLE `tasks` ADD COLUMN `eventId` INTEGER"
    val ADD_TASK_PARENT = "ALTER TABLE `tasks` ADD COLUMN `parentTaskId` INTEGER"
    val ADD_TASK_SERIES = "ALTER TABLE `tasks` ADD COLUMN `seriesId` INTEGER NOT NULL DEFAULT 0"
    val ADD_TASK_OCCURRENCE = "ALTER TABLE `tasks` ADD COLUMN `occurrenceIndex` INTEGER NOT NULL DEFAULT 0"

    val CREATE_TASK_CHECKLIST = """
        CREATE TABLE IF NOT EXISTS `task_checklist` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `taskId` INTEGER NOT NULL,
            `text` TEXT NOT NULL,
            `isDone` INTEGER NOT NULL DEFAULT 0,
            `position` INTEGER NOT NULL,
            `createdAt` INTEGER NOT NULL
        )
    """.trimIndent()

    val ADD_FOCUS_SESSION_TASK = "ALTER TABLE `focus_sessions` ADD COLUMN `taskId` INTEGER"

    val CREATE_TASK_CHECKLIST_INDEX =
        "CREATE INDEX IF NOT EXISTS `index_task_checklist_taskId` ON `task_checklist` (`taskId`)"
}
