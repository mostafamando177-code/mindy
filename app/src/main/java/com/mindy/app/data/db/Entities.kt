package com.mindy.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val dueAt: Long? = null,
    val priority: Int = 1,
    val category: String = "عام",
    val isCompleted: Boolean = false,
    val completedAt: Long? = null,
    val remindMinutes: Int? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    /** المشروع أو القائمة المرتبطة — اختياري */
    val projectId: Long? = null,
    /** قاعدة تكرار المهمة: NONE أو DAILY/WEEKLY/MONTHLY/YEARLY/CUSTOM */
    @androidx.room.ColumnInfo(defaultValue = "'NONE'") val repeatRule: String = TaskFeatureSchema.REPEAT_NONE,
    /** الفاصل: كل كام يوم/أسبوع/شهر/سنة */
    @androidx.room.ColumnInfo(defaultValue = "1") val repeatEvery: Int = 1,
    /** يوم مرساة السلسلة (epochDay)؛ صفر معناها يُحسب من dueAt */
    @androidx.room.ColumnInfo(defaultValue = "0") val repeatAnchor: Long = 0,
    /** ربط اختياري بموعد في التقويم */
    val eventId: Long? = null,
    /** المهمة الأم لو دي مهمة فرعية */
    val parentTaskId: Long? = null,
    /** هوية ثابتة لسلسلة التكرار: أول مرة في السلسلة بتحمل رقمها، وصفر معناها مش سلسلة */
    @androidx.room.ColumnInfo(defaultValue = "0") val seriesId: Long = 0,
    /** رقم المرة داخل السلسلة: ٠ أول مرة، وبيزيد مرة واحدة لكل مرة */
    @androidx.room.ColumnInfo(defaultValue = "0") val occurrenceIndex: Int = 0
)

@Entity(tableName = "events")
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val startAt: Long,
    val endAt: Long,
    val location: String = "",
    val remindMinutes: Int? = null,
    val taskId: Long? = null,
    val colorIndex: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val category: String = "عام",
    val colorIndex: Int = 0,
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val amount: Double,
    val category: String,
    val description: String = "",
    val date: Long,
    val createdAt: Long = System.currentTimeMillis(),
    /** المحفظة التي تمت منها الحركة؛ ٠ = المحفظة الافتراضية قبل الترقية */
    @androidx.room.ColumnInfo(defaultValue = "0") val walletId: Long = 0
)

@Entity(tableName = "debts")
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personName: String,
    val direction: String,
    val amount: Double,
    val paidAmount: Double = 0.0,
    val date: Long,
    val dueDate: Long? = null,
    val note: String = "",
    val isSettled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val month: String,
    val category: String = "",
    val amount: Double
)

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val frequency: String = "DAILY",
    val targetPerWeek: Int = 7,
    val daysOfWeek: String = "",
    val reminderHour: Int? = null,
    val reminderMinute: Int? = null,
    val colorIndex: Int = 0,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "habit_logs",
    indices = [Index(value = ["habitId", "epochDay"], unique = true)]
)
data class HabitLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val epochDay: Long,
    val completedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val label: String = "",
    val startedAt: Long,
    val endedAt: Long,
    val plannedSeconds: Int,
    val actualSeconds: Int,
    val isCompleted: Boolean = true,
    /** المهمة المرتبطة بجلسة التركيز — اختياري */
    val taskId: Long? = null
)

@Entity(tableName = "file_sources")
data class FileSourceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val treeUri: String,
    val displayName: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "file_entries", indices = [Index(value = ["uri"], unique = true)])
data class FileEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uri: String,
    val name: String,
    val mimeType: String = "",
    val size: Long = 0,
    val category: String = "عام",
    val isFavorite: Boolean = false,
    val addedAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long? = null
)

/**
 * تسجيل حضور يوم شغل. يوم واحد لكل تاريخ (فهرس فريد يمنع التكرار)،
 * والأجر اليومي يُحفظ مع التسجيل حتى لا يتغيّر بأثر رجعي عند تعديل المعدل.
 */
@Entity(tableName = "work_entries", indices = [Index(value = ["epochDay", "jobId"], unique = true)])
data class WorkEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val checkInMinute: Int = -1,
    val checkOutMinute: Int = -1,
    val dayRate: Double = 0.0,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    /** يوم راحة مسجّل صريحًا: بلا أجر، ولا يقطع سلسلة الحضور */
    val isRest: Boolean = false,
    /** غياب مسجّل صريحًا: بلا أجر، ويقطع السلسلة (يختلف عن اليوم غير المسجّل) */
    @androidx.room.ColumnInfo(defaultValue = "0") val isAbsent: Boolean = false,
    /** الوظيفة التي يخصها اليوم؛ ٠ = الوظيفة الافتراضية قبل الترقية */
    @androidx.room.ColumnInfo(defaultValue = "0") val jobId: Long = 0
)

/** سُلفة على المرتب: تُخصم من أجر الفترة التي أُخذت فيها. */
@Entity(tableName = "work_advances")
data class WorkAdvanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val amount: Double,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    /** الوظيفة التي خُصمت منها السلفة؛ ٠ = الافتراضية قبل الترقية */
    @androidx.room.ColumnInfo(defaultValue = "0") val jobId: Long = 0,
    /** المبلغ المسدد من السلفة (سداد جزئي أو كامل) */
    @androidx.room.ColumnInfo(defaultValue = "0") val repaidAmount: Double = 0.0
)
