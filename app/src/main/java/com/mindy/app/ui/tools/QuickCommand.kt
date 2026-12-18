package com.mindy.app.ui.tools

import com.mindy.app.data.db.NoteEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.db.TransactionEntity
import com.mindy.app.data.db.WorkEntryEntity
import com.mindy.app.data.repo.FinanceRepository
import com.mindy.app.data.repo.NoteRepository
import com.mindy.app.data.repo.TaskRepository
import com.mindy.app.data.repo.WorkRepository
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * الأوامر السريعة: صيغة نصية صغيرة ومحدودة (قائمة مسموحة صريحة) تُقرأ محليًا بالكامل.
 * لا تنفيذ كود، ولا شبكة، ولا ذكاء اصطناعي: كل أمر يُترجم إلى سجل واحد يعرضه التطبيق
 * قبل التأكيد، ولا يُكتب شيء إلا بعد ضغط «تأكيد».
 */
sealed interface QuickCommand {
    data class Attendance(val date: LocalDate, val note: String = "") : QuickCommand
    data class Absence(val date: LocalDate, val note: String = "") : QuickCommand
    data class Rest(val date: LocalDate, val note: String = "") : QuickCommand
    data class Task(val title: String) : QuickCommand
    data class Note(val text: String) : QuickCommand
    data class Expense(val amount: Double, val description: String = "") : QuickCommand
    data class Invalid(val reason: String) : QuickCommand
}

object QuickCommands {

    /** أقصى مبلغ مقبول في أمر مصروف واحد، حماية من خطأ إدخال ضخم. */
    const val MAX_AMOUNT = 1_000_000.0
    const val MAX_TEXT = 2000

    private val attendWords = setOf("حضور", "حاضر", "حضرت", "سجلت", "present", "attend", "checkin")
    private val absentWords = setOf("غياب", "غايب", "غبت", "absent", "absence")
    private val restWords = setOf("راحة", "أجازة", "اجازة", "rest", "off", "dayoff")
    private val taskWords = setOf("مهمة", "مهمه", "تاسك", "task", "todo")
    private val noteWords = setOf("ملاحظة", "ملاحظه", "نوت", "note", "memo")
    private val expenseWords = setOf("مصروف", "صرفت", "صرف", "expense", "spent", "spend")

    private val todayWords = setOf("النهاردة", "النهارده", "اليوم", "today")
    private val yesterdayWords = setOf("امبارح", "امبارحه", "أمس", "امس", "yesterday")
    private val currencyWords = setOf("جنيه", "ج.م", "ج.م.", "egp", "pound", "pounds")

    fun parse(raw: String, today: LocalDate = LocalDate.now()): QuickCommand {
        val text = raw.trim()
        if (text.isEmpty()) return QuickCommand.Invalid("اكتب أمرًا أولًا.")
        val parts = text.split(Regex("\\s+"))
        val head = normalizeWord(parts[0])
        val rest = parts.drop(1)

        fun join(from: Int) = rest.drop(from).joinToString(" ").trim()

        return when {
            head in attendWords -> dateCommand(rest, today) { date, note -> QuickCommand.Attendance(date, note) }
            head in absentWords -> dateCommand(rest, today) { date, note -> QuickCommand.Absence(date, note) }
            head in restWords -> dateCommand(rest, today) { date, note -> QuickCommand.Rest(date, note) }
            head in taskWords -> {
                val title = join(0)
                when {
                    title.isEmpty() -> QuickCommand.Invalid("اكتب عنوان المهمة بعد كلمة «مهمة».")
                    title.length > MAX_TEXT -> QuickCommand.Invalid("عنوان المهمة طويل جدًا.")
                    else -> QuickCommand.Task(title)
                }
            }
            head in noteWords -> {
                val body = join(0)
                when {
                    body.isEmpty() -> QuickCommand.Invalid("اكتب نص الملاحظة بعد كلمة «ملاحظة».")
                    body.length > MAX_TEXT -> QuickCommand.Invalid("الملاحظة طويلة جدًا.")
                    else -> QuickCommand.Note(body)
                }
            }
            head in expenseWords -> expense(rest)
            else -> QuickCommand.Invalid(
                "أمر غير معروف. الأوامر المتاحة: حضور، غياب، راحة، مهمة، ملاحظة، مصروف."
            )
        }
    }

    private fun dateCommand(
        rest: List<String>,
        today: LocalDate,
        build: (LocalDate, String) -> QuickCommand
    ): QuickCommand {
        var date = today
        var consumed = 0
        val first = rest.firstOrNull()
        val parsedDate = first?.let { parseDate(it, today) }
        if (parsedDate != null) {
            date = parsedDate
            consumed = 1
        }
        val note = rest.drop(consumed).joinToString(" ").trim()
        if (date.isAfter(today)) return QuickCommand.Invalid("التاريخ في المستقبل. سجّل يومًا حتى تاريخ اليوم فقط.")
        if (date.isBefore(today.minusDays(730))) return QuickCommand.Invalid("التاريخ قديم جدًا (أكثر من سنتين).")
        if (note.length > MAX_TEXT) return QuickCommand.Invalid("النص طويل جدًا.")
        return build(date, note)
    }

    private fun expense(rest: List<String>): QuickCommand {
        if (rest.isEmpty()) return QuickCommand.Invalid("اكتب المبلغ بعد كلمة «مصروف»، مثال: مصروف 50 بنزين.")
        val amountIndex = rest.indexOfFirst { parseAmount(it) != null }
        if (amountIndex < 0) return QuickCommand.Invalid("مش لاقي مبلغ صحيح في الأمر.")
        val amount = parseAmount(rest[amountIndex])!!
        if (amount <= 0.0) return QuickCommand.Invalid("المبلغ لازم يكون أكبر من صفر.")
        if (amount > MAX_AMOUNT) return QuickCommand.Invalid("المبلغ كبير جدًا، راجع الرقم.")
        val description = rest.filterIndexed { i, _ -> i != amountIndex }
            .filterNot { it.lowercase() in currencyWords }
            .joinToString(" ").trim()
        if (description.length > MAX_TEXT) return QuickCommand.Invalid("الوصف طويل جدًا.")
        return QuickCommand.Expense(amount, description)
    }

    fun parseDate(token: String, today: LocalDate): LocalDate? {
        val t = normalizeWord(token)
        if (t in todayWords) return today
        if (t in yesterdayWords) return today.minusDays(1)
        Regex("^(\\d{4})-(\\d{1,2})-(\\d{1,2})$").find(t)?.let { m ->
            return runCatching {
                LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
            }.getOrNull()
        }
        Regex("^(\\d{1,2})[/-](\\d{1,2})(?:[/-](\\d{2,4}))?$").find(t)?.let { m ->
            val day = m.groupValues[1].toInt()
            val month = m.groupValues[2].toInt()
            var year = m.groupValues[3].takeIf { it.isNotEmpty() }?.toInt() ?: today.year
            if (year < 100) year += 2000
            return runCatching { LocalDate.of(year, month, day) }.getOrNull()
        }
        return null
    }

    fun parseAmount(token: String): Double? {
        val cleaned = buildString {
            token.forEach { c ->
                when {
                    c in '٠'..'٩' -> append('0' + (c - '٠'))
                    c in '۰'..'۹' -> append('0' + (c - '۰'))
                    c.isDigit() -> append(c)
                    c == '.' || c == '٫' || c == ',' -> append('.')
                }
            }
        }
        if (cleaned.isEmpty()) return null
        return cleaned.toDoubleOrNull()
    }

    private fun normalizeWord(word: String): String =
        word.trim().trim('،', ',', '.', ':', '؛', ';', '!', '?', '؟').lowercase()
}

sealed interface QuickApply {
    /** معاينة أو نتيجة: نفس النص في الحالتين، فما يُعرض هو ما يُكتب. */
    data class Ready(val text: String) : QuickApply
    data class Blocked(val text: String) : QuickApply
    data class Done(val text: String) : QuickApply
}

/**
 * ينفّذ أمرًا واحدًا فقط، بعد التحقق، وبمنع التكرار لنفس اليوم.
 * كل عمليات الكتابة تمر على مستودعات التطبيق المحلية.
 */
class QuickCommandRunner(
    private val work: WorkRepository,
    private val tasks: TaskRepository,
    private val notes: NoteRepository,
    private val finance: FinanceRepository,
    private val dayRate: suspend () -> Double,
    private val today: () -> LocalDate = { LocalDate.now() }
) {
    private val df: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    private fun dateText(date: LocalDate) = date.format(df)

    suspend fun describe(cmd: QuickCommand): QuickApply = when (cmd) {
        is QuickCommand.Invalid -> QuickApply.Blocked(cmd.reason)
        is QuickCommand.Attendance -> {
            val existing = work.byDay(cmd.date.toEpochDay())
            when {
                existing == null || existing.isRest || existing.isAbsent ->
                    QuickApply.Ready("حضور يوم ${dateText(cmd.date)}" + noteSuffix(cmd.note))
                else -> QuickApply.Blocked("يوم ${dateText(cmd.date)} مسجّل حضور بالفعل. مفيش تكرار.")
            }
        }
        is QuickCommand.Absence -> {
            val existing = work.byDay(cmd.date.toEpochDay())
            when {
                existing == null || !existing.isAbsent ->
                    QuickApply.Ready("غياب يوم ${dateText(cmd.date)}" + noteSuffix(cmd.note))
                else -> QuickApply.Blocked("يوم ${dateText(cmd.date)} مسجّل غياب بالفعل.")
            }
        }
        is QuickCommand.Rest -> {
            val existing = work.byDay(cmd.date.toEpochDay())
            when {
                existing == null || !existing.isRest ->
                    QuickApply.Ready("راحة يوم ${dateText(cmd.date)}" + noteSuffix(cmd.note))
                else -> QuickApply.Blocked("يوم ${dateText(cmd.date)} مسجّل راحة بالفعل.")
            }
        }
        is QuickCommand.Task -> QuickApply.Ready("مهمة: ${cmd.title}")
        is QuickCommand.Note -> QuickApply.Ready("ملاحظة: ${cmd.text}")
        is QuickCommand.Expense -> QuickApply.Ready(
            "مصروف ${formatAmount(cmd.amount)}" + if (cmd.description.isBlank()) "" else " - ${cmd.description}"
        )
    }

    suspend fun apply(cmd: QuickCommand): QuickApply {
        val check = describe(cmd)
        if (check !is QuickApply.Ready) return check
        val now = System.currentTimeMillis()
        when (cmd) {
            is QuickCommand.Attendance -> work.save(
                WorkEntryEntity(
                    epochDay = cmd.date.toEpochDay(),
                    dayRate = dayRate(),
                    note = cmd.note,
                    isRest = false,
                    isAbsent = false
                )
            )
            is QuickCommand.Absence -> work.save(
                WorkEntryEntity(epochDay = cmd.date.toEpochDay(), dayRate = 0.0, note = cmd.note, isAbsent = true)
            )
            is QuickCommand.Rest -> work.save(
                WorkEntryEntity(epochDay = cmd.date.toEpochDay(), dayRate = 0.0, note = cmd.note, isRest = true)
            )
            is QuickCommand.Task -> tasks.save(TaskEntity(title = cmd.title, createdAt = now, updatedAt = now))
            is QuickCommand.Note -> notes.save(
                NoteEntity(title = cmd.text.take(40), content = cmd.text, createdAt = now, updatedAt = now)
            )
            is QuickCommand.Expense -> finance.saveTransaction(
                TransactionEntity(
                    type = "EXPENSE",
                    amount = cmd.amount,
                    category = "عام",
                    description = cmd.description,
                    date = today().toEpochDay() * 86_400_000L,
                    createdAt = now
                )
            )
            is QuickCommand.Invalid -> return check
        }
        return QuickApply.Done(check.text)
    }

    private fun noteSuffix(note: String) = if (note.isBlank()) "" else " - $note"

    private fun formatAmount(value: Double): String {
        val rounded = kotlin.math.round(value * 100) / 100
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
    }
}
