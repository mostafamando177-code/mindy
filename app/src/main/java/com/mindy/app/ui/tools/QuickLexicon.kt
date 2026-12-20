package com.mindy.app.ui.tools

import com.mindy.app.ui.nav.Routes

/**
 * قاموس أوامر النافذة: مطابقة حتمية بالكلمات، بدون أي نموذج لغوي.
 * كل أمر له مجموعة عبارات (فصحى، عامية مصرية، إنجليزي، وأخطاء إملائية شائعة)،
 * والمطابقة بتحصل على أي كلمة في الجملة مش أول كلمة بس.
 */
object QuickLexicon {

    /** تطبيع عربي: همزات، تاء مربوطة، ألف مقصورة، تشكيل، تطويل، وحروف فارسية. */
    fun normalize(input: String): String = buildString {
        input.forEach { raw ->
            when (raw) {
                in '\u064B'..'\u0652', '\u0670', '\u0640' -> Unit
                'أ', 'إ', 'آ', 'ٱ', 'ٲ', 'ٳ' -> append('ا')
                'ى', 'ئ' -> append('ي')
                'ة' -> append('ه')
                'ؤ' -> append('و')
                'ک', 'گ' -> append('ك')
                'پ' -> append('ب')
                'ڤ' -> append('ف')
                '٠' -> append('0'); '١' -> append('1'); '٢' -> append('2'); '٣' -> append('3'); '٤' -> append('4')
                '٥' -> append('5'); '٦' -> append('6'); '٧' -> append('7'); '٨' -> append('8'); '٩' -> append('9')
                else -> append(raw.lowercaseChar())
            }
        }
    }

    /** يقسّم النص لكلمات مطبّعة بدون ترقيم. */
    fun words(input: String): List<String> =
        normalize(input)
            .replace(Regex("[\\p{Punct}«»؟،؛…]+"), " ")
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }

    /** أوامر الكتابة: كل أمر بعباراته. العبارة ممكن تكون أكثر من كلمة. */
    enum class WriteKind {
        ATTENDANCE, ABSENCE, REST, TASK, NOTE, EXPENSE, INCOME,
        DEBT_PAYMENT, HABIT_LOG, SAVINGS_DEPOSIT, NEW_PROJECT
    }

    private val writePhrases: Map<WriteKind, List<String>> = mapOf(
        WriteKind.ATTENDANCE to listOf(
            "حضور", "حاضر", "حضرت", "حاضرت", "سجلت حضور", "سجل حضور", "روحت الشغل", "نزلت الشغل",
            "كنت في الشغل", "الشغل النهاردة", "present", "attend", "attendance", "checkin", "check in", "checked in"
        ),
        WriteKind.ABSENCE to listOf(
            "غياب", "غايب", "غبت", "غيبت", "مروحتش", "ما روحتش", "ماروحتش", "مسجل غياب",
            "absent", "absence", "missed work"
        ),
        WriteKind.REST to listOf(
            "راحه", "اجازه", "اجازه", "رست", "يوم راحه", "مش شغال", "قافل", "اوف",
            "rest", "day off", "dayoff", "off day", "vacation", "holiday"
        ),
        WriteKind.TASK to listOf(
            "مهمه", "مهمة", "تاسك", "ضيف مهمه", "ضيف مهمة", "اضف مهمه", "عايز اعمل", "عاوز اعمل",
            "فكرني", "فكرنى", "افتكرني", "لازم اعمل", "مطلوب مني", "شغل جديد", "تاسك جديد",
            "task", "todo", "remind me", "reminder", "add task"
        ),
        WriteKind.NOTE to listOf(
            "ملاحظه", "ملاحظة", "نوت", "اكتب", "سجل ملاحظه", "سجل ملاحظة", "احفظ", "خد عندك",
            "note", "memo", "write down", "remember this"
        ),
        WriteKind.EXPENSE to listOf(
            "مصروف", "مصاريف", "صرفت", "صرف", "دفعت", "دفع", "خدت", "اشتريت", "شريت", "حولت",
            "فاتوره", "فاتورة", "قبضت من", "خرج", "خسرت",
            "expense", "spent", "spend", "paid", "buy", "bought", "payment"
        ),
        WriteKind.DEBT_PAYMENT to listOf(
            "سداد دين", "سددت", "سداد", "دفعت دين", "قضيت دين", "سديت", "رجعت فلوس", "pay debt", "settle debt"
        ),
        WriteKind.HABIT_LOG to listOf(
            "عادة", "سجلت عادة", "عملت عادة", "خلصت عادة", "انجزت عادة", "habit done", "did habit"
        ),
        WriteKind.SAVINGS_DEPOSIT to listOf(
            "ادخار", "ادخرت", "وفرت", "حوشت", "حطيت في الادخار", "saved", "savings deposit"
        ),
        WriteKind.NEW_PROJECT to listOf(
            "مشروع جديد", "ضيف مشروع", "اعمل مشروع", "new project", "add project"
        ),
        WriteKind.INCOME to listOf(
            "دخل", "دخلت", "قبضت", "استلمت", "مرتب", "راتب", "وارد", "كسبت", "جالي",
            "income", "received", "salary", "earned", "got paid"
        )
    )

    /** أوامر التنقل: كل شاشة في التطبيق. */
    data class NavSpec(val route: String, val label: String, val phrases: List<String>)

    val navSpecs: List<NavSpec> = listOf(
        NavSpec(Routes.DASHBOARD, "الرئيسية", listOf("الرئيسيه", "الرئيسية", "هوم", "dashboard", "home")),
        NavSpec(Routes.TASKS, "المهام", listOf("المهام", "مهام", "التاسكات", "tasks")),
        NavSpec(Routes.CALENDAR, "المواعيد", listOf("المواعيد", "التقويم", "الكالندر", "calendar", "appointments")),
        NavSpec(Routes.NOTES, "الملاحظات", listOf("الملاحظات", "النوتس", "notes")),
        NavSpec(Routes.FINANCE, "المالية", listOf("الماليه", "المالية", "الفلوس", "الحسابات", "finance", "money")),
        NavSpec(Routes.TRANSACTIONS, "الحركات", listOf("الحركات", "المعاملات", "transactions")),
        NavSpec(Routes.WALLETS, "المحافظ", listOf("المحافظ", "المحفظه", "محفظة", "wallets")),
        NavSpec(Routes.SAVINGS, "أهداف الادخار", listOf("الادخار", "التوفير", "اهداف الادخار", "ادخار", "savings")),
        NavSpec(Routes.DEBT_LEDGER, "سجل الديون", listOf("الديون", "السلف", "سجل الديون", "دين", "debts", "loans")),
        NavSpec(Routes.HABITS, "العادات", listOf("العادات", "عاداتي", "عادة", "عادات", "habits")),
        NavSpec(Routes.GOALS, "الأهداف", listOf("الاهداف", "اهدافي", "هدف", "اهداف", "goals")),
        NavSpec(Routes.PROJECTS, "المشروعات", listOf("المشروعات", "المشاريع", "مشروع", "projects")),
        NavSpec(Routes.WORK, "العمل", listOf("الشغل", "العمل", "الحضور", "work")),
        NavSpec(Routes.JOBS, "الوظائف", listOf("الوظايف", "الوظائف", "jobs")),
        NavSpec(Routes.TIME, "الوقت", listOf("الوقت", "المؤقت", "الفوكس", "مؤقت", "timer", "focus")),
        NavSpec(Routes.FILES, "الملفات", listOf("الملفات", "ملف", "files")),
        NavSpec(Routes.REPORTS, "التقارير", listOf("التقارير", "الاحصائيات", "reports", "stats")),
        NavSpec(Routes.ACTIVITY_LOG, "سجل النشاط", listOf("سجل النشاط", "النشاط", "activity")),
        NavSpec(Routes.LIFE_RADAR, "رادار الحياة", listOf("الرادار", "رادار الحياه", "radar")),
        NavSpec(Routes.NOTIFICATIONS, "الإشعارات", listOf("الاشعارات", "الإشعارات", "notifications")),
        NavSpec(Routes.SEARCH, "البحث", listOf("البحث", "ابحث", "search")),
        NavSpec(Routes.PROFILE, "الملف الشخصي", listOf("الملف الشخصي", "بروفايل", "profile")),
        NavSpec(Routes.SETTINGS, "الإعدادات", listOf("الاعدادات", "الإعدادات", "settings")),
        NavSpec(Routes.TOOLS, "الأدوات", listOf("الادوات", "الأدوات", "tools")),
        NavSpec(Routes.MORE, "المزيد", listOf("المزيد", "more"))
    )

    data class Match(val kind: WriteKind, val score: Int, val phrase: String)
    data class NavMatch(val spec: NavSpec, val score: Int, val phrase: String)

    /** كل العبارات مطبّعة ومقسّمة لكلمات، عشان المطابقة على أي موضع. */
    private val writeIndex: List<Triple<WriteKind, List<String>, String>> =
        writePhrases.flatMap { (kind, list) -> list.map { Triple(kind, words(it), it) } }

    private val navIndex: List<Triple<NavSpec, List<String>, String>> =
        navSpecs.flatMap { spec -> spec.phrases.map { Triple(spec, words(it), it) } }

    /**
     * يرجّع كل الأوامر اللي فيها أي كلمة من الجملة، مرتبة بالأقرب.
     * الوزن: طول العبارة المطابقة أولًا، وبعدين إن كانت في أول الجملة، وبعدين موضعها.
     */
    fun rank(input: String): List<Any> {
        val tokens = words(input)
        if (tokens.isEmpty()) return emptyList()
        val results = mutableListOf<Pair<Int, Any>>()

        writeIndex.forEach { (kind, phraseWords, phrase) ->
            val pos = indexOfPhrase(tokens, phraseWords)
            if (pos >= 0) results += score(tokens, phraseWords, pos) to Match(kind, score(tokens, phraseWords, pos), phrase)
        }
        navIndex.forEach { (spec, phraseWords, phrase) ->
            val pos = indexOfPhrase(tokens, phraseWords)
            if (pos >= 0) results += (score(tokens, phraseWords, pos) - 1) to NavMatch(spec, score(tokens, phraseWords, pos) - 1, phrase)
        }
        return results.sortedByDescending { it.first }.map { it.second }
    }

    private fun indexOfPhrase(tokens: List<String>, phrase: List<String>): Int {
        if (phrase.isEmpty() || phrase.size > tokens.size) return -1
        for (i in 0..(tokens.size - phrase.size)) {
            var ok = true
            for (j in phrase.indices) if (tokens[i + j] != phrase[j]) { ok = false; break }
            if (ok) return i
        }
        return -1
    }

    private fun score(tokens: List<String>, phrase: List<String>, position: Int): Int {
        val lengthScore = phrase.size * 10
        val positionBonus = if (position == 0) 6 else 0
        val exactBonus = if (tokens.size == phrase.size) 3 else 0
        return lengthScore + positionBonus + exactBonus
    }

    /** موضع أول ظهور لعبارة في الكلمات، أو -1 لو مش موجودة. */
    fun positionOf(tokens: List<String>, phrase: String): Int = indexOfPhrase(tokens, words(phrase))

    /** يشيل أول ظهور لعبارة من الكلمات، عشان الباقي يتقرأ كمبلغ/تاريخ/وصف. */
    fun withoutPhrase(tokens: List<String>, phrase: String): List<String> {
        val pw = words(phrase)
        val pos = indexOfPhrase(tokens, pw)
        if (pos < 0) return tokens
        return tokens.take(pos) + tokens.drop(pos + pw.size)
    }
}
