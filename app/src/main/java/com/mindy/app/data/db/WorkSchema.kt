package com.mindy.app.data.db

/**
 * تعريف SQL لجداول الشغل، مطابق حرفياً لما يولّده Room (من app/schemas/…/3.json).
 * يُستخدم في الترحيل نفسه وفي اختبار مطابقة الأعمدة.
 * نبدأ بإسقاط الجدولين: لا يوجد في النسخ المشحونة السابقة (١ و٢) أي منهما،
 * فالإسقاط لا يفقد بيانات مستخدم، ويصلح أي قاعدة بيانات بقيت في حالة ترحيل فاشل.
 */
object WorkSchema {
    const val DROP_WORK_ADVANCES = "DROP TABLE IF EXISTS `work_advances`"
    const val DROP_WORK_ENTRIES = "DROP TABLE IF EXISTS `work_entries`"

    const val CREATE_WORK_ENTRIES =
        "CREATE TABLE IF NOT EXISTS `work_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `epochDay` INTEGER NOT NULL, `checkInMinute` INTEGER NOT NULL, `checkOutMinute` INTEGER NOT NULL, `dayRate` REAL NOT NULL, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `isRest` INTEGER NOT NULL)"

    const val CREATE_WORK_ENTRIES_INDEX =
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_work_entries_epochDay` ON `work_entries` (`epochDay`)"

    const val CREATE_WORK_ADVANCES =
        "CREATE TABLE IF NOT EXISTS `work_advances` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `epochDay` INTEGER NOT NULL, `amount` REAL NOT NULL, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)"
}
