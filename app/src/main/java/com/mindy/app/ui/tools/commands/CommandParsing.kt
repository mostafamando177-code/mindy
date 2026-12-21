package com.mindy.app.ui.tools.commands

import com.mindy.app.ui.tools.QuickLexicon
import java.time.LocalDate
import java.time.LocalTime

/** المشكلة اللي بتخلي أمر مش جاهز للتنفيذ. مفيش تنفيذ على تخمين. */
enum class IssueKind { MISSING_AMOUNT, UNCLEAR_KIND, UNCLEAR_DATE, UNCLEAR_TARGET, NO_COMMAND, NEEDS_CHOICE, OUT_OF_RANGE }

data class CommandIssue(val kind: IssueKind, val message: String)

/** إزاي نلاقي العنصر اللي الأمر بيتكلم عنه: بالاسم، أو آخر عنصر، أو مش محدد. */
enum class TargetMode { NONE, LATEST, BY_NAME }

/** أمر واحد بعد الفهم: النوع، والكيانات المستخرجة، وأي غموض. */
data class ParsedCommand(
    val source: String,
    val intent: CommandIntent,
    val moment: WhenSpec = WhenSpec(),
    val amount: Double? = null,
    val category: String = "",
    val text: String = "",
    val person: String = "",
    val priority: Int? = null,
    val targetMode: TargetMode = TargetMode.NONE,
    val navRoute: String = "",
    val issues: List<CommandIssue> = emptyList()
) {
    val ready: Boolean get() = issues.isEmpty() && intent != CommandIntent.UNKNOWN
}

/**
 * المحلل: بيقسّم الرسالة لأوامر، ويحدد نوع كل أمر، ويستخرج الكيانات.
 *
 * مفيش أي نموذج لغوي: مطابقة عبارات من [CommandVocabulary] على نص مطبَّع،
 * ثم قواعد استخراج صريحة قابلة للاختبار.
 */
object CommandParser {

    private data class Found(val trigger: CommandTrigger, val start: Int, val end: Int)

    /** فهرس الصيغ بعد إزالة «ال» وواو العطف، عشان «وصرفت» تطابق «صرفت». */
    private val stemIndex: Map<String, List<CommandTrigger>> = buildMap {
        CommandVocabulary.byPhrase.forEach { (phrase, list) ->
            val key = phrase.split(' ').joinToString(" ") { ArNormalizer.stem(it) }
            put(key, (get(key) ?: emptyList()) + list)
        }
    }

    private val maxStemWords: Int = stemIndex.keys.maxOfOrNull { it.split(' ').size } ?: 1

    private val conjunctions = setOf("و", "ثم", "كمان", "برضه", "وبعدين", "بعدها")

    private val latestWords = setOf("اخر", "الاخير", "الاخيره", "اخيره", "السابق", "اللي")

    fun parse(raw: String, today: LocalDate, now: LocalTime = LocalTime.now()): List<ParsedCommand> {
        val text = raw.trim()
        if (text.isEmpty()) {
            return listOf(
                ParsedCommand(
                    source = text,
                    intent = CommandIntent.UNKNOWN,
                    issues = listOf(CommandIssue(IssueKind.NO_COMMAND, "اكتب الأمر الأول."))
                )
            )
        }
        val words = ArNormalizer.words(text)
        val original = rawWords(text)
        val found = findAll(words)
        if (found.isEmpty()) {
            val nav = QuickLexicon.rank(text).firstOrNull { it is QuickLexicon.NavMatch } as? QuickLexicon.NavMatch
            return listOf(
                if (nav != null) {
                    ParsedCommand(
                        source = text,
                        intent = CommandIntent.NAVIGATE,
                        text = nav.spec.label,
                        navRoute = nav.spec.route
                    )
                } else {
                    ParsedCommand(
                        source = text,
                        intent = CommandIntent.UNKNOWN,
                        issues = listOf(
                            CommandIssue(
                                IssueKind.NO_COMMAND,
                                "مفيش أمر واضح في الكلام ده. جرّب: صرفت ٥٠ بنزين، حضرت النهاردة، مهمة أكلم محمد بكرة الساعة ٦."
                            )
                        )
                    )
                }
            )
        }
        val groups = group(found, words)
        val bounds = groups.mapIndexed { index, group ->
            group.first().start to (groups.getOrNull(index + 1)?.first()?.start ?: words.size)
        }
        return groups.mapIndexed { index, group ->
            analyze(group, words, original, today, now, bounds[index].second)
        }
    }

    /** كلمات النص الأصلي (قبل التطبيع) عشان العنوان يتسجل بإملاء المستخدم. */
    private fun rawWords(raw: String): List<String> =
        raw.replace(Regex("[\\p{Punct}«»؟،؛…]+"), " ").split(Regex("\\s+")).filter { it.isNotBlank() }

    private fun findAll(words: List<String>): List<Found> {
        val stems = words.map { ArNormalizer.stem(it) }
        val out = mutableListOf<Found>()
        var i = 0
        while (i < words.size) {
            var matched: Found? = null
            var len = minOf(maxStemWords, words.size - i)
            while (len >= 1) {
                val key = stems.subList(i, i + len).joinToString(" ")
                val candidates = stemIndex[key]
                if (!candidates.isNullOrEmpty()) {
                    val best = candidates.maxByOrNull { it.weight + (if (it.verb) 1 else 0) }!!
                    matched = Found(best, i, i + len)
                    break
                }
                len--
            }
            if (matched != null) {
                out.add(matched)
                i = matched.end
            } else {
                i++
            }
        }
        return out
    }

    /** تجميع المطابقات في أوامر: كل فعل جديد بعد حرف عطف، أو مجال مختلف، يبدأ أمراً. */
    private fun group(found: List<Found>, words: List<String>): List<MutableList<Found>> {
        val groups = mutableListOf<MutableList<Found>>()
        var current = mutableListOf<Found>()
        for (item in found) {
            val previous = current.lastOrNull()
            val newCommand = previous == null || run {
                val prevWord = words.getOrNull(item.start - 1)?.let { ArNormalizer.stem(it) }
                val afterConjunction = prevWord != null && prevWord in conjunctions
                val domainChanged = previous.trigger.intent.domain != item.trigger.intent.domain
                val sameIntent = previous.trigger.intent == item.trigger.intent
                when {
                    sameIntent -> false
                    item.trigger.verb && afterConjunction -> true
                    domainChanged && item.trigger.verb -> true
                    else -> false
                }
            }
            if (newCommand && current.isNotEmpty()) {
                groups.add(current)
                current = mutableListOf()
            }
            current.add(item)
        }
        if (current.isNotEmpty()) groups.add(current)
        return groups
    }

    private fun analyze(
        group: MutableList<Found>,
        words: List<String>,
        original: List<String>,
        today: LocalDate,
        now: LocalTime,
        segmentEnd: Int
    ): ParsedCommand {
        val start = group.first().start
        val end = segmentEnd.coerceAtMost(words.size).coerceAtLeast(group.last().end)
        val segmentWords = words.subList(start, end)
        val segmentRaw = if (original.size == words.size) original.subList(start, end) else segmentWords
        val primary = group.maxByOrNull { it.trigger.weight }!!.trigger.intent
        val consumed = mutableSetOf<Int>()
        group.forEach { found -> for (k in found.start until found.end) consumed.add(k - start) }

        val timeParsed = ArabicTime.parse(segmentWords, today, now)
        timeParsed.consumed.forEach { consumed.add(it) }

        var amount: Double? = null
        var category = ""
        var person = ""
        var priority: Int? = null
        if (primary.domain == CommandDomain.MONEY) {
            val money = extractAmount(segmentWords, consumed)
            amount = money.first
            money.second.forEach { consumed.add(it) }
        }
        for (idx in segmentWords.indices) {
            if (consumed.contains(idx)) continue
            val mapped = CommandVocabulary.categoryWords[ArNormalizer.stem(segmentWords[idx])]
            if (mapped != null) {
                category = mapped
                consumed.add(idx)
                break
            }
        }
        for (idx in segmentWords.indices) {
            val stem = ArNormalizer.stem(segmentWords[idx])
            when {
                stem in CommandVocabulary.priorityHigh -> { priority = 2; consumed.add(idx) }
                stem in CommandVocabulary.priorityMedium -> { priority = 1; consumed.add(idx) }
                stem in CommandVocabulary.priorityLow -> { priority = 0; consumed.add(idx) }
            }
        }

        val leftover = segmentWords.indices.filter { !consumed.contains(it) }
            .map { it to segmentWords[it] }
            .filterNot { (_, w) -> ArNormalizer.stem(w) in CommandVocabulary.fillerWords }
            .filterNot { (_, w) -> w in CommandVocabulary.currencyWords }
            .filterNot { (_, w) -> ArNormalizer.stem(w) in CommandVocabulary.timeWords }
        var name = leftover.map { it.second }.joinToString(" ").trim()
        if (name.isNotEmpty()) {
            val rawLeft = leftover.mapNotNull { (i, _) -> segmentRaw.getOrNull(i) }
            if (rawLeft.size == leftover.size) name = rawLeft.joinToString(" ").trim()
        }

        val targetMode = when (primary) {
            CommandIntent.TASK_DELETE, CommandIntent.TASK_EDIT, CommandIntent.TASK_COMPLETE,
            CommandIntent.TASK_POSTPONE, CommandIntent.TASK_DUE, CommandIntent.TASK_PRIORITY,
            CommandIntent.NOTE_EDIT, CommandIntent.NOTE_DELETE,
            CommandIntent.MONEY_EDIT_AMOUNT, CommandIntent.MONEY_DELETE, CommandIntent.MONEY_CATEGORIZE,
            CommandIntent.GOAL_EDIT, CommandIntent.GOAL_PROGRESS, CommandIntent.GOAL_COMPLETE,
            CommandIntent.WORK_EDIT -> if (isLatestReference(segmentWords)) TargetMode.LATEST else TargetMode.BY_NAME
            else -> TargetMode.NONE
        }
        if (targetMode == TargetMode.LATEST) name = ""

        if (primary == CommandIntent.MONEY_LEND || primary == CommandIntent.MONEY_BORROW) {
            person = name
            name = ""
        }

        val issues = validate(primary, amount, name, timeParsed.moment, targetMode, today)
        return ParsedCommand(
            source = segmentRaw.joinToString(" ").trim(),
            intent = primary,
            moment = timeParsed.moment,
            amount = amount,
            category = category,
            text = name,
            person = person,
            priority = priority,
            targetMode = targetMode,
            issues = issues
        )
    }

    private fun isLatestReference(words: List<String>): Boolean =
        words.any { ArNormalizer.stem(it) in latestWords }

    /** أول مبلغ في الأمر: أرقام عربية/إنجليزية أو كلمات (خمسين، مية)، مع «ألف» مضاعِفة. */
    private fun extractAmount(words: List<String>, consumed: Set<Int>): Pair<Double?, Set<Int>> {
        val used = mutableSetOf<Int>()
        for (i in words.indices) {
            if (consumed.contains(i)) continue
            val normalized = ArNormalizer.normalize(words[i])
            val digits = ArNormalizer.digitsOnly(normalized)
            val wordValue = CommandVocabulary.numberWords[ArNormalizer.stem(normalized)]
            var value: Double? = digits.toDoubleOrNull() ?: wordValue?.toDouble()
            if (value == null) continue
            used.add(i)
            val nextRaw = words.getOrNull(i + 1)?.let { ArNormalizer.normalize(it) }
            if (nextRaw != null && nextRaw in setOf("الف", "الاف", "مليون")) {
                val multiplier = if (nextRaw == "مليون") 1_000_000.0 else 1000.0
                value = value * multiplier
                used.add(i + 1)
            }
            return value to used
        }
        return null to used
    }

    private fun validate(
        intent: CommandIntent,
        amount: Double?,
        name: String,
        moment: WhenSpec,
        targetMode: TargetMode,
        today: LocalDate
    ): List<CommandIssue> {
        val issues = mutableListOf<CommandIssue>()
        val needsAmount = intent in setOf(
            CommandIntent.MONEY_EXPENSE, CommandIntent.MONEY_INCOME, CommandIntent.MONEY_DEBT_PAY,
            CommandIntent.MONEY_LEND, CommandIntent.MONEY_BORROW, CommandIntent.MONEY_EDIT_AMOUNT
        )
        if (needsAmount && amount == null) {
            issues.add(
                CommandIssue(
                    IssueKind.MISSING_AMOUNT,
                    if (intent == CommandIntent.MONEY_EDIT_AMOUNT) "المبلغ الجديد كام؟"
                    else "المبلغ ناقص. اكتب المبلغ، مثال: " + exampleFor(intent)
                )
            )
        }
        if (amount != null && amount <= 0.0) {
            issues.add(CommandIssue(IssueKind.OUT_OF_RANGE, "المبلغ لازم يكون أكبر من صفر."))
        }
        if (amount != null && amount > 1_000_000.0) {
            issues.add(CommandIssue(IssueKind.OUT_OF_RANGE, "المبلغ كبير جداً، راجع الرقم."))
        }
        val needsName = intent in setOf(
            CommandIntent.TASK_ADD, CommandIntent.NOTE_ADD, CommandIntent.GOAL_ADD, CommandIntent.HABIT_ADD,
            CommandIntent.MONEY_LEND, CommandIntent.MONEY_BORROW
        )
        if (needsName && name.isBlank()) {
            issues.add(
                CommandIssue(
                    IssueKind.UNCLEAR_TARGET,
                    when (intent) {
                        CommandIntent.TASK_ADD -> "اكتب عنوان المهمة."
                        CommandIntent.NOTE_ADD -> "اكتب نص الملاحظة."
                        CommandIntent.GOAL_ADD -> "اكتب اسم الهدف."
                        CommandIntent.HABIT_ADD -> "اكتب اسم العادة."
                        else -> "اكتب اسم الشخص."
                    }
                )
            )
        }
        if (targetMode == TargetMode.BY_NAME && name.isBlank()) {
            issues.add(
                CommandIssue(IssueKind.NEEDS_CHOICE, "حدد العنصر المقصود بالاسم، أو اكتب «آخر ...» للعنصر الأخير.")
            )
        }
        if (moment.ambiguous) {
            issues.add(CommandIssue(IssueKind.UNCLEAR_DATE, moment.note.ifBlank { "التاريخ مش واضح." }))
        }
        if (intent.domain == CommandDomain.WORK && moment.date != null && moment.date.isAfter(today)) {
            issues.add(CommandIssue(IssueKind.OUT_OF_RANGE, "تاريخ الحضور في المستقبل. سجّل يوماً حتى النهاردة."))
        }
        return issues
    }

    private fun exampleFor(intent: CommandIntent): String = when (intent) {
        CommandIntent.MONEY_INCOME -> "دخل ٣٠٠٠ مرتب"
        CommandIntent.MONEY_DEBT_PAY -> "سداد دين ٢٠٠"
        CommandIntent.MONEY_LEND -> "سلفت محمد ٢٠٠"
        CommandIntent.MONEY_BORROW -> "استلفت ٥٠٠ من أحمد"
        CommandIntent.MONEY_EDIT_AMOUNT -> "عدل آخر مصروف إلى ١٠٠"
        else -> "صرفت ٥٠ بنزين"
    }

    /** اقتراحات أثناء الكتابة: عمليات مرتبطة بالكلمة المكتوبة. */
    fun suggestions(raw: String, limit: Int = 4): List<String> {
        val words = ArNormalizer.words(raw)
        if (words.isEmpty()) return emptyList()
        val last = ArNormalizer.stem(words.last())
        if (last.length < 2) return emptyList()
        val out = LinkedHashSet<String>()
        CommandVocabulary.triggers.forEach { trigger ->
            trigger.phrases.forEach { phrase ->
                val stems = phrase.split(' ').map { ArNormalizer.stem(it) }
                if (stems.any { it.startsWith(last) }) out.add(phrase)
            }
        }
        if (words.any { it in setOf("مصروف", "صرفت", "دفعت") }) {
            out.add("مصروف أكل")
            out.add("مصروف مواصلات")
            out.add("مصروف مشتريات")
        }
        return out.take(limit)
    }
}
