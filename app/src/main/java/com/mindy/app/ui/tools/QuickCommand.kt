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
    data class Income(val amount: Double, val description: String = "") : QuickCommand
    data class DebtPayment(val amount: Double, val note: String = "") : QuickCommand
    data class HabitLog(val name: String) : QuickCommand
    data class SavingsDeposit(val amount: Double, val note: String = "") : QuickCommand
    data class NewProject(val name: String) : QuickCommand

    /** أمر تنقل: بيفتح شاشة، ومش بيكتب أي بيانات. */
    data class Navigate(val route: String, val label: String) : QuickCommand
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

    /**
     * يقرأ الأمر من أي كلمة في الجملة (مش أول كلمة بس)، بمطابقة حتمية على قاموس
     * [QuickLexicon]، ويرجّع الأمر الأعلى ترتيبًا. مفيش أي نموذج لغوي هنا.
     */
    fun parse(raw: String, today: LocalDate = LocalDate.now()): QuickCommand {
        val text = raw.trim()
        if (text.isEmpty()) return QuickCommand.Invalid("اكتب أمرًا أولًا.")
        val tokens = QuickLexicon.words(text)
        val rawTokens = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        val ranked = QuickLexicon.rank(text)
        // أمر تنقل: بيفتح شاشة، ومش بيكتب أي بيانات.
        (ranked.firstOrNull() as? QuickLexicon.NavMatch)?.let { nav ->
            return QuickCommand.Navigate(nav.spec.route, nav.spec.label)
        }
        val top = ranked.firstOrNull() as? QuickLexicon.Match
            ?: return QuickCommand.Invalid(
                "مش فاهم الأمر ده. جرّب: صرفت ٥٠ بنزين، مهمة اشتري حليب، حضور امبارح، ملاحظة فكرة، دخل ٣٠٠٠ مرتب."
            )
        // النص المحفوظ بنستخدم فيه الكلمات الأصلية زي ما كتبها المستخدم،
        // والتطبيع للمطابقة بس عشان ما نفسدش الإملاء في السجل.
        val phraseWords = QuickLexicon.words(top.phrase)
        val phraseLen = phraseWords.size
        // بنشتغل على الكلمات الأصلية زي ما كتبها المستخدم: تقسيم اللكسيكون بيشيل الرموز،
        // فـ«20/12» كانت بتتحول لـ«20 12» والتاريخ يضيع ويتسجل النهاردة بدل اليوم المطلوب.
        val rawNorm = rawTokens.map { normalizeWord(it) }
        var matchPos = -1
        for (i in 0..(rawNorm.size - phraseLen)) {
            if (rawNorm.subList(i, i + phraseLen) == phraseWords) {
                matchPos = i
                break
            }
        }
        val rest = if (matchPos >= 0) {
            rawTokens.take(matchPos) + rawTokens.drop(matchPos + phraseLen)
        } else {
            // مفيش مطابقة بالكلمات الأصلية: نرجع لطريقة اللكسيكون المعتادة.
            val pos = QuickLexicon.positionOf(tokens, top.phrase).coerceAtLeast(0)
            tokens.take(pos) + tokens.drop(pos + phraseLen)
        }
        return when (top.kind) {
            QuickLexicon.WriteKind.ATTENDANCE ->
                dateCommand(rest, today) { date, note -> QuickCommand.Attendance(date, note) }
            QuickLexicon.WriteKind.ABSENCE ->
                dateCommand(rest, today) { date, note -> QuickCommand.Absence(date, note) }
            QuickLexicon.WriteKind.REST ->
                dateCommand(rest, today) { date, note -> QuickCommand.Rest(date, note) }
            QuickLexicon.WriteKind.TASK -> {
                val title = rest.joinToString(" ").trim()
                when {
                    title.isEmpty() -> QuickCommand.Invalid("اكتب عنوان المهمة بعد كلمة «مهمة».")
                    title.length > MAX_TEXT -> QuickCommand.Invalid("عنوان المهمة طويل جدًا.")
                    else -> QuickCommand.Task(title)
                }
            }
            QuickLexicon.WriteKind.NOTE -> {
                val body = rest.joinToString(" ").trim()
                when {
                    body.isEmpty() -> QuickCommand.Invalid("اكتب نص الملاحظة بعد كلمة «ملاحظة».")
                    body.length > MAX_TEXT -> QuickCommand.Invalid("الملاحظة طويلة جدًا.")
                    else -> QuickCommand.Note(body)
                }
            }
            QuickLexicon.WriteKind.EXPENSE -> expense(rest)
            QuickLexicon.WriteKind.INCOME -> income(rest)
            QuickLexicon.WriteKind.DEBT_PAYMENT -> {
                // «سداد دين» لوحدها من غير مبلغ = افتح شاشة الديون.
                if (rest.isEmpty()) navFallback(ranked)
                    ?: QuickCommand.Invalid("اكتب المبلغ، مثال: سداد دين 200.")
                else amountOnly(rest, "سداد دين") { amount, note -> QuickCommand.DebtPayment(amount, note) }
            }
            QuickLexicon.WriteKind.SAVINGS_DEPOSIT -> {
                if (rest.isEmpty()) navFallback(ranked)
                    ?: QuickCommand.Invalid("اكتب المبلغ، مثال: ادخار 200.")
                else amountOnly(rest, "ادخار") { amount, note -> QuickCommand.SavingsDeposit(amount, note) }
            }
            QuickLexicon.WriteKind.HABIT_LOG -> {
                val name = rest.joinToString(" ").trim()
                when {
                    name.isNotEmpty() -> QuickCommand.HabitLog(name)
                    // «عادة» لوحدها = افتح شاشة العادات، مش أمر ناقص.
                    else -> navFallback(ranked)
                        ?: QuickCommand.Invalid("اكتب اسم العادة، مثال: عادة قراءة.")
                }
            }
            QuickLexicon.WriteKind.NEW_PROJECT -> {
                val name = rest.joinToString(" ").trim()
                if (name.isEmpty()) QuickCommand.Invalid("اكتب اسم المشروع، مثال: مشروع جديد موقع المطعم.")
                else QuickCommand.NewProject(name)
            }
        }
    }

    /** لو الأمر ناقص، وأقرب تطابق شاشة، بنفتح الشاشة بدل ما نرفض الأمر. */
    private fun navFallback(ranked: List<Any>): QuickCommand? =
        (ranked.firstOrNull { it is QuickLexicon.NavMatch } as? QuickLexicon.NavMatch)
            ?.let { QuickCommand.Navigate(it.spec.route, it.spec.label) }

    /** الأوامر المقترحة للجملة، الأعلى ترتيبًا أولًا (للعرض فوق خانة الكتابة). */
    fun suggestions(raw: String, limit: Int = 4): List<String> {
        if (raw.isBlank()) return emptyList()
        return QuickLexicon.rank(raw).take(limit).map { item ->
            when (item) {
                is QuickLexicon.Match -> when (item.kind) {
                    QuickLexicon.WriteKind.ATTENDANCE -> "حضور"
                    QuickLexicon.WriteKind.ABSENCE -> "غياب"
                    QuickLexicon.WriteKind.REST -> "راحة"
                    QuickLexicon.WriteKind.TASK -> "مهمة"
                    QuickLexicon.WriteKind.NOTE -> "ملاحظة"
                    QuickLexicon.WriteKind.EXPENSE -> "مصروف"
                    QuickLexicon.WriteKind.INCOME -> "دخل"
                    QuickLexicon.WriteKind.DEBT_PAYMENT -> "سداد دين"
                    QuickLexicon.WriteKind.HABIT_LOG -> "عادة"
                    QuickLexicon.WriteKind.SAVINGS_DEPOSIT -> "ادخار"
                    QuickLexicon.WriteKind.NEW_PROJECT -> "مشروع جديد"
                }
                is QuickLexicon.NavMatch -> "افتح ${item.spec.label}"
                else -> ""
            }
        }.filter { it.isNotEmpty() }.distinct()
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
        // التوكن اللي شكله تاريخ (أرقام/شرطة) لكن مش تاريخ صالح — زي «32/12» — لازم يترفض،
        // مش يتحول لملاحظة واليوم يتسجل بتاريخ النهاردة.
        if (parsedDate == null && first != null && looksLikeDate(first)) {
            return QuickCommand.Invalid("تاريخ غير صالح: $first. اكتب يوم/شهر صحيح، مثال: 20/12.")
        }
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

    /** أمر بمبلغ بس (سداد دين / ادخار): الباقي وصف اختياري. */
    private fun amountOnly(
        rest: List<String>,
        label: String,
        build: (Double, String) -> QuickCommand
    ): QuickCommand {
        if (rest.isEmpty()) return QuickCommand.Invalid("اكتب المبلغ بعد «$label»، مثال: $label 200.")
        val amountIndex = rest.indexOfFirst { parseAmount(it) != null }
        if (amountIndex < 0) return QuickCommand.Invalid("مش لاقي مبلغ صحيح في الأمر.")
        val amount = parseAmount(rest[amountIndex])!!
        if (amount <= 0.0) return QuickCommand.Invalid("المبلغ لازم يكون أكبر من صفر.")
        if (amount > MAX_AMOUNT) return QuickCommand.Invalid("المبلغ كبير جدًا، راجع الرقم.")
        val note = rest.filterIndexed { i, _ -> i != amountIndex }
            .filterNot { it.lowercase() in currencyWords }
            .joinToString(" ").trim()
        return build(amount, note)
    }

    private fun income(rest: List<String>): QuickCommand {
        if (rest.isEmpty()) return QuickCommand.Invalid("اكتب المبلغ بعد كلمة «دخل»، مثال: دخل 3000 مرتب.")
        val amountIndex = rest.indexOfFirst { parseAmount(it) != null }
        if (amountIndex < 0) return QuickCommand.Invalid("مش لاقي مبلغ صحيح في الأمر.")
        val amount = parseAmount(rest[amountIndex])!!
        if (amount <= 0.0) return QuickCommand.Invalid("المبلغ لازم يكون أكبر من صفر.")
        if (amount > MAX_AMOUNT) return QuickCommand.Invalid("المبلغ كبير جدًا، راجع الرقم.")
        val description = rest.filterIndexed { i, _ -> i != amountIndex }
            .filterNot { it.lowercase() in currencyWords }
            .joinToString(" ").trim()
        if (description.length > MAX_TEXT) return QuickCommand.Invalid("الوصف طويل جدًا.")
        return QuickCommand.Income(amount, description)
    }

    /** توكن شكله تاريخ: أرقام مفصولة بـ/ أو - (20/12 أو 2026-12-20). */
    fun looksLikeDate(token: String): Boolean =
        Regex("^\\d{1,4}[/\\-]\\d{1,2}([/\\-]\\d{1,4})?$").matches(token.trim())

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

/** العناصر الموجودة فعلاً في التطبيق، عشان الأمر يعرف يختار من غير تخمين. */
data class QuickWorld(
    val openDebts: List<Pair<Long, String>> = emptyList(),
    val habits: List<Pair<Long, String>> = emptyList(),
    val savingsGoals: List<Pair<Long, String>> = emptyList()
)

/** قرار الأمر: جاهز للتأكيد، محتاج اختيار، أو محتاج تفاصيل ناقصة. */
sealed interface QuickResolution {
    data class Ready(val targetId: Long, val text: String) : QuickResolution
    data class NeedsChoice(val text: String) : QuickResolution
    data class NeedsDetail(val text: String) : QuickResolution
}

/**
 * قرارات الأوامر اللي بتحتاج بيانات موجودة. القاعدة: مفيش كتابة على أمر غامض.
 * لو الهدف واحد بنجهّز المعاينة، ولو أكتر من واحد بنسأل، ولو مفيش بنقول الناقص.
 */
object QuickResolver {

    fun resolve(cmd: QuickCommand, world: QuickWorld): QuickResolution? = when (cmd) {
        is QuickCommand.DebtPayment -> resolveAgainst(
            candidates = world.openDebts,
            hint = cmd.note,
            amount = cmd.amount,
            kindLabel = "دين",
            readyText = { name, amount -> "سداد $amount على دين $name" },
            noneText = "مفيش دين مفتوح مسجّل. سجّل الدين الأول من شاشة الديون.",
            manyPrefix = "فيه أكتر من دين مفتوح"
        )
        is QuickCommand.SavingsDeposit -> resolveAgainst(
            candidates = world.savingsGoals,
            hint = cmd.note,
            amount = cmd.amount,
            kindLabel = "هدف ادخار",
            readyText = { name, amount -> "ادخار $amount في هدف $name" },
            noneText = "مفيش هدف ادخار. اعمل هدف الأول من شاشة أهداف الادخار.",
            manyPrefix = "فيه أكتر من هدف ادخار"
        )
        is QuickCommand.HabitLog -> {
            val wanted = QuickLexicon.normalize(cmd.name).trim()
            val matches = world.habits.filter { (_, name) ->
                val n = QuickLexicon.normalize(name).trim()
                n == wanted || n.contains(wanted) || wanted.contains(n)
            }
            when {
                matches.size == 1 -> QuickResolution.Ready(matches[0].first, "تسجيل عادة ${matches[0].second} النهاردة")
                matches.isEmpty() -> QuickResolution.NeedsDetail(
                    "مفيش عادة اسمها «${cmd.name}». لو عايز تعملها جديدة اكتب: عادة جديدة ${cmd.name}"
                )
                else -> QuickResolution.NeedsChoice(
                    "فيه أكتر من عادة بالاسم ده: " + matches.joinToString("، ") { it.second } + ". اكتب الاسم كامل."
                )
            }
        }
        is QuickCommand.NewProject -> QuickResolution.Ready(0L, "مشروع جديد: ${cmd.name}")
        else -> null
    }

    private fun resolveAgainst(
        candidates: List<Pair<Long, String>>,
        hint: String,
        amount: Double,
        kindLabel: String,
        readyText: (String, String) -> String,
        noneText: String,
        manyPrefix: String
    ): QuickResolution {
        val named = if (hint.isBlank()) emptyList() else {
            val wanted = QuickLexicon.normalize(hint)
            candidates.filter { (_, name) ->
                val n = QuickLexicon.normalize(name)
                wanted.contains(n) || n.contains(wanted)
            }
        }
        val amountText = if (amount % 1.0 == 0.0) amount.toInt().toString() else amount.toString()
        return when {
            named.size == 1 -> QuickResolution.Ready(named[0].first, readyText(named[0].second, amountText))
            candidates.size == 1 -> QuickResolution.Ready(candidates[0].first, readyText(candidates[0].second, amountText))
            candidates.isEmpty() -> QuickResolution.NeedsDetail(noneText)
            else -> QuickResolution.NeedsChoice(
                "$manyPrefix: " + candidates.joinToString("، ") { it.second } + ". اكتب اسم $kindLabel في الأمر."
            )
        }
    }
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
    /** العناصر الموجودة فعلاً، عشان الأوامر الغامضة تتوقف بدل ما تكتب في المكان الغلط. */
    private val world: suspend () -> QuickWorld = { QuickWorld() },
    private val payDebt: suspend (Long, Double, String) -> Unit = { _, _, _ -> },
    private val logHabit: suspend (Long) -> Unit = { },
    private val depositSavings: suspend (Long, Double) -> Unit = { _, _ -> },
    private val createProject: suspend (String) -> Unit = { },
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
        is QuickCommand.Navigate -> QuickApply.Ready("افتح: ${cmd.label}")
        is QuickCommand.DebtPayment, is QuickCommand.SavingsDeposit,
        is QuickCommand.HabitLog, is QuickCommand.NewProject -> resolveApply(cmd)
        is QuickCommand.Income -> QuickApply.Ready(
            "دخل ${formatAmount(cmd.amount)}" + if (cmd.description.isBlank()) "" else " - ${cmd.description}"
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
            is QuickCommand.Income -> finance.saveTransaction(
                TransactionEntity(
                    type = "INCOME",
                    amount = cmd.amount,
                    category = "عام",
                    description = cmd.description,
                    date = today().toEpochDay() * 86_400_000L,
                    createdAt = now
                )
            )
            is QuickCommand.Navigate -> return QuickApply.Done(check.text)
            is QuickCommand.DebtPayment -> {
                val ready = QuickResolver.resolve(cmd, world()) as? QuickResolution.Ready ?: return check
                payDebt(ready.targetId, cmd.amount, cmd.note)
                return QuickApply.Done(check.text)
            }
            is QuickCommand.SavingsDeposit -> {
                val ready = QuickResolver.resolve(cmd, world()) as? QuickResolution.Ready ?: return check
                depositSavings(ready.targetId, cmd.amount)
                return QuickApply.Done(check.text)
            }
            is QuickCommand.HabitLog -> {
                val ready = QuickResolver.resolve(cmd, world()) as? QuickResolution.Ready ?: return check
                logHabit(ready.targetId)
                return QuickApply.Done(check.text)
            }
            is QuickCommand.NewProject -> {
                createProject(cmd.name)
                return QuickApply.Done(check.text)
            }
            is QuickCommand.Invalid -> return check
        }
        return QuickApply.Done(check.text)
    }

    /** يحوّل قرار الأمر لمعاينة أو رسالة توقف، من غير أي كتابة. */
    private suspend fun resolveApply(cmd: QuickCommand): QuickApply =
        when (val resolution = QuickResolver.resolve(cmd, world())) {
            is QuickResolution.Ready -> QuickApply.Ready(resolution.text)
            is QuickResolution.NeedsChoice -> QuickApply.Blocked(resolution.text)
            is QuickResolution.NeedsDetail -> QuickApply.Blocked(resolution.text)
            null -> QuickApply.Blocked("أمر غير معروف.")
        }

    private fun noteSuffix(note: String) = if (note.isBlank()) "" else " - $note"

    private fun formatAmount(value: Double): String {
        val rounded = kotlin.math.round(value * 100) / 100
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
    }
}
