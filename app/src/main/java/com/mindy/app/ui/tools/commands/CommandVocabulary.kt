package com.mindy.app.ui.tools.commands

/** مجالات الأوامر: كل نوع عملية بينتمي لمجال واحد. */
enum class CommandDomain { WORK, TASKS, MONEY, NOTES, GOALS, HABITS, READ, NAV, UNKNOWN }

/**
 * تصنيف مركزي لأنواع العمليات. كل أمر في التطبيق له معرّف واحد هنا،
 * والفهم والتنفيذ بيعتمدوا عليه — فمفيش صيغة بتتنفذ من غير ما تكون نوع معروف.
 */
enum class CommandIntent(
    val domain: CommandDomain,
    val label: String,
    val writes: Boolean
) {
    ATTENDANCE(CommandDomain.WORK, "تسجيل حضور", true),
    ABSENCE(CommandDomain.WORK, "تسجيل غياب", true),
    REST(CommandDomain.WORK, "تسجيل راحة", true),
    LATE(CommandDomain.WORK, "تسجيل تأخير", true),
    CHECKOUT(CommandDomain.WORK, "تسجيل انصراف", true),
    WORK_EDIT(CommandDomain.WORK, "تعديل سجل الحضور", true),
    WORK_VIEW(CommandDomain.WORK, "عرض سجل الحضور", false),

    TASK_ADD(CommandDomain.TASKS, "إضافة مهمة", true),
    TASK_DELETE(CommandDomain.TASKS, "حذف مهمة", true),
    TASK_EDIT(CommandDomain.TASKS, "تعديل مهمة", true),
    TASK_COMPLETE(CommandDomain.TASKS, "إتمام مهمة", true),
    TASK_POSTPONE(CommandDomain.TASKS, "تأجيل مهمة", true),
    TASK_DUE(CommandDomain.TASKS, "تحديد موعد مهمة", true),
    TASK_PRIORITY(CommandDomain.TASKS, "تحديد أولوية", true),
    TASK_VIEW_LATE(CommandDomain.TASKS, "عرض المتأخرة", false),
    TASK_VIEW_TODAY(CommandDomain.TASKS, "مهام اليوم", false),
    TASK_VIEW_WEEK(CommandDomain.TASKS, "مهام الأسبوع", false),

    MONEY_EXPENSE(CommandDomain.MONEY, "تسجيل مصروف", true),
    MONEY_INCOME(CommandDomain.MONEY, "تسجيل دخل", true),
    MONEY_DEBT_PAY(CommandDomain.MONEY, "سداد دين", true),
    MONEY_LEND(CommandDomain.MONEY, "سلفة لشخص", true),
    MONEY_BORROW(CommandDomain.MONEY, "سلفة من شخص", true),
    MONEY_EDIT_AMOUNT(CommandDomain.MONEY, "تعديل مبلغ", true),
    MONEY_DELETE(CommandDomain.MONEY, "حذف معاملة", true),
    MONEY_CATEGORIZE(CommandDomain.MONEY, "تصنيف مصروف", true),
    MONEY_TOTAL(CommandDomain.MONEY, "إجمالي المصروفات", false),
    MONEY_BALANCE(CommandDomain.MONEY, "الرصيد", false),
    MONEY_COMPARE(CommandDomain.MONEY, "مقارنة المصروفات", false),

    NOTE_ADD(CommandDomain.NOTES, "إضافة ملاحظة", true),
    NOTE_EDIT(CommandDomain.NOTES, "تعديل ملاحظة", true),
    NOTE_DELETE(CommandDomain.NOTES, "حذف ملاحظة", true),
    NOTE_SEARCH(CommandDomain.NOTES, "بحث في الملاحظات", false),
    NOTE_LIST(CommandDomain.NOTES, "آخر الملاحظات", false),

    GOAL_ADD(CommandDomain.GOALS, "إضافة هدف", true),
    GOAL_EDIT(CommandDomain.GOALS, "تعديل هدف", true),
    GOAL_PROGRESS(CommandDomain.GOALS, "متابعة إنجاز", true),
    GOAL_COMPLETE(CommandDomain.GOALS, "إتمام هدف", true),
    HABIT_ADD(CommandDomain.HABITS, "إضافة عادة", true),
    HABIT_LOG(CommandDomain.HABITS, "تسجيل التزام", true),
    HABIT_RATE(CommandDomain.HABITS, "معدل الالتزام", false),

    NAVIGATE(CommandDomain.NAV, "فتح شاشة", false),
    UNKNOWN(CommandDomain.UNKNOWN, "غير معروف", false)
}

/**
 * قاموس المرادفات. كل مدخل: مجموعة صيغ مطبَّعة + النوع + هل هي فعل (تقدر تبدأ أمرًا جديدًا).
 * الإضافة هنا هي كل اللي محتاجه أي صيغة جديدة — مفيش كود بيتغير.
 */
data class CommandTrigger(
    val intent: CommandIntent,
    val phrases: Set<String>,
    val verb: Boolean,
    val weight: Int
)

object CommandVocabulary {

    val triggers: List<CommandTrigger> = listOf(
        // ————— الحضور والعمل —————
        CommandTrigger(
            CommandIntent.ATTENDANCE,
            setOf(
                "حضرت", "حضور", "حاضر", "حضوري", "سجل حضور", "سجلت حضوري", "تسجيل حضور", "ضيف حضور",
                "رحت الشغل", "كنت في الشغل", "انا موجود", "موجود النهارده", "موجود النهاردة",
                "شغلت النهارده", "استلمت الشغل", "checkin", "check in", "attended", "present"
            ),
            verb = true, weight = 10
        ),
        CommandTrigger(
            CommandIntent.ABSENCE,
            setOf(
                "غياب", "غايب", "غبت", "ماجيتش", "مجيتش", "مروحتش", "سجل غياب", "تسجيل غياب",
                "absent", "absence"
            ),
            verb = true, weight = 10
        ),
        CommandTrigger(
            CommandIntent.REST,
            setOf(
                "راحه", "اجازه", "يوم راحه", "يوم اجازه", "سجل راحه", "مرتاح النهارده",
                "rest", "day off", "off"
            ),
            verb = true, weight = 9
        ),
        CommandTrigger(
            CommandIntent.LATE,
            setOf("تاخير", "اتاخرت", "متاخر", "جيت متاخر", "late"),
            verb = true, weight = 9
        ),
        CommandTrigger(
            CommandIntent.CHECKOUT,
            setOf("انصراف", "سجل انصراف", "خلصت الشغل", "مشيت من الشغل", "قفلت الشغل", "checkout", "check out"),
            verb = true, weight = 9
        ),
        CommandTrigger(
            CommandIntent.WORK_EDIT,
            setOf(
                "عدل الحضور", "تعديل الحضور", "عدل سجل الحضور", "الغي تسجيل الحضور",
                "امسح الحضور", "احذف الحضور", "شيل الحضور", "غير يوم الحضور"
            ),
            verb = true, weight = 11
        ),
        CommandTrigger(
            CommandIntent.WORK_VIEW,
            setOf(
                "عرض سجل الحضور", "سجل الحضور", "كشف الحضور", "حضوري الشهر", "ايام الحضور",
                "حضرت كام يوم", "attendance log"
            ),
            verb = false, weight = 8
        ),

        // ————— المهام —————
        CommandTrigger(
            CommandIntent.TASK_ADD,
            setOf(
                "مهمه", "مهمه جديده", "ضيف مهمه", "اعمل مهمه", "اضيف مهمه", "عايز اضيف مهمه",
                "فكرني", "تاسك", "task", "todo", "لازم اعمل"
            ),
            verb = true, weight = 8
        ),
        CommandTrigger(
            CommandIntent.TASK_DELETE,
            setOf(
                "امسح مهمه", "احذف مهمه", "شيل مهمه", "الغي مهمه", "مسح المهمه", "delete task",
                "امسح اخر مهمه", "احذف المهمه"
            ),
            verb = true, weight = 12
        ),
        CommandTrigger(
            CommandIntent.TASK_EDIT,
            setOf("عدل مهمه", "غير اسم المهمه", "تعديل المهمه", "غير عنوان المهمه", "edit task"),
            verb = true, weight = 12
        ),
        CommandTrigger(
            CommandIntent.TASK_COMPLETE,
            setOf(
                "خلصت مهمه", "خلص المهمه", "خلصتها", "انجزت", "اتمتت", "كملت المهمه",
                "تمت المهمه", "عملتها", "خلصت المهمه", "complete task", "done task", "خلص اخر مهمه"
            ),
            verb = true, weight = 12
        ),
        CommandTrigger(
            CommandIntent.TASK_POSTPONE,
            setOf("اجل المهمه", "اجلها", "اخر المهمه", "أجل مهمة", "postpone"),
            verb = true, weight = 12
        ),
        CommandTrigger(
            CommandIntent.TASK_DUE,
            setOf("موعد المهمه", "غير موعد المهمه", "خلي موعد المهمه", "حدد موعد", "set due"),
            verb = true, weight = 12
        ),
        CommandTrigger(
            CommandIntent.TASK_PRIORITY,
            setOf("اولويه المهمه", "خلي المهمه", "خليها عاليه", "خليها متوسطه", "خليها منخفضه", "غير الاولويه"),
            verb = true, weight = 11
        ),
        CommandTrigger(
            CommandIntent.TASK_VIEW_LATE,
            setOf("المهام المتاخره", "المتاخره", "ايه المتاخر", "المهام اللي فاتت", "late tasks"),
            verb = false, weight = 9
        ),
        CommandTrigger(
            CommandIntent.TASK_VIEW_TODAY,
            setOf("مهام اليوم", "مهام النهارده", "مهام النهاردة", "شغل النهارده", "today tasks"),
            verb = false, weight = 9
        ),
        CommandTrigger(
            CommandIntent.TASK_VIEW_WEEK,
            setOf("مهام الاسبوع", "مهام الاسبوع الجاي", "مهام الاسبوع القادم", "week tasks"),
            verb = false, weight = 9
        ),

        // ————— المال —————
        CommandTrigger(
            CommandIntent.MONEY_EXPENSE,
            setOf(
                "مصروف", "صرفت", "صرف", "دفعت", "اشتريت", "خرج مني", "expense", "spent", "paid"
            ),
            verb = true, weight = 8
        ),
        CommandTrigger(
            CommandIntent.MONEY_INCOME,
            setOf("دخل", "قبضت", "استلمت", "مرتب", "راتب", "جالي", "اتقبض", "income", "salary", "received"),
            verb = true, weight = 9
        ),
        CommandTrigger(
            CommandIntent.MONEY_DEBT_PAY,
            setOf("سداد", "سددت", "سداد دين", "دفعت دين", "قفلت دين", "سددت الدين", "pay debt"),
            verb = true, weight = 12
        ),
        CommandTrigger(
            CommandIntent.MONEY_LEND,
            setOf("سلفت", "قرضت", "اديته سلفه", "سلفه ل", "سلفه لـ", "lent"),
            verb = true, weight = 11
        ),
        CommandTrigger(
            CommandIntent.MONEY_BORROW,
            setOf("استلفت", "خدت سلفه", "سلفني", "سلفه من", "borrowed"),
            verb = true, weight = 11
        ),
        CommandTrigger(
            CommandIntent.MONEY_EDIT_AMOUNT,
            setOf(
                "عدل المبلغ", "غير المبلغ", "المبلغ كان", "عدل مبلغ", "صحح المبلغ", "edit amount",
                "عدل اخر مصروف", "عدل اخر معامله", "عدل العمليه", "عدل المصروف", "غير مبلغ العمليه"
            ),
            verb = true, weight = 12
        ),
        CommandTrigger(
            CommandIntent.MONEY_DELETE,
            setOf(
                "امسح مصروف", "احذف مصروف", "امسح المعامله", "احذف المعامله", "الغي العمليه",
                "امسح العمليه", "امسح اخر مصروف", "delete transaction"
            ),
            verb = true, weight = 12
        ),
        CommandTrigger(
            CommandIntent.MONEY_CATEGORIZE,
            setOf("صنف المصروف", "تصنيف المصروف", "غير تصنيف", "خلي تصنيف", "صنف العمليه", "categorize"),
            verb = true, weight = 12
        ),
        CommandTrigger(
            CommandIntent.MONEY_TOTAL,
            setOf(
                "اجمالي المصروفات", "مجموع المصروفات", "صرفت كام", "كام صرفت", "اجمالي مصروفات الشهر",
                "total expenses"
            ),
            verb = false, weight = 10
        ),
        CommandTrigger(
            CommandIntent.MONEY_BALANCE,
            setOf("الرصيد", "رصيدي", "كام معايا", "المتبقي معايا", "balance"),
            verb = false, weight = 10
        ),
        CommandTrigger(
            CommandIntent.MONEY_COMPARE,
            setOf("قارن المصروفات", "مقارنه المصروفات", "مصروفات الشهر ده مقابل", "compare expenses"),
            verb = false, weight = 11
        ),

        // ————— الملاحظات —————
        CommandTrigger(
            CommandIntent.NOTE_ADD,
            setOf("ملاحظه", "نوت", "اكتب ملاحظه", "سجل ملاحظه", "احفظ ملاحظه", "note", "memo"),
            verb = true, weight = 8
        ),
        CommandTrigger(
            CommandIntent.NOTE_EDIT,
            setOf("عدل ملاحظه", "غير ملاحظه", "تعديل الملاحظه", "edit note", "عدل اخر ملاحظه"),
            verb = true, weight = 12
        ),
        CommandTrigger(
            CommandIntent.NOTE_DELETE,
            setOf(
                "امسح ملاحظه", "احذف ملاحظه", "شيل الملاحظه", "delete note",
                "امسح اخر ملاحظه", "احذف اخر ملاحظه", "امسح الملاحظه"
            ),
            verb = true, weight = 12
        ),
        CommandTrigger(
            CommandIntent.NOTE_SEARCH,
            setOf("دور علي", "ابحث", "دور في الملاحظات", "بحث في الملاحظات", "search notes"),
            verb = false, weight = 10
        ),
        CommandTrigger(
            CommandIntent.NOTE_LIST,
            setOf("اخر الملاحظات", "الملاحظات الاخيره", "عرض الملاحظات", "قائمة الملاحظات", "list notes"),
            verb = false, weight = 10
        ),

        // ————— الأهداف والعادات —————
        CommandTrigger(
            CommandIntent.GOAL_ADD,
            setOf("هدف جديد", "ضيف هدف", "اعمل هدف", "اضيف هدف", "new goal"),
            verb = true, weight = 12
        ),
        CommandTrigger(
            CommandIntent.GOAL_EDIT,
            setOf("عدل الهدف", "غير الهدف", "تعديل هدف", "edit goal"),
            verb = true, weight = 12
        ),
        CommandTrigger(
            CommandIntent.GOAL_PROGRESS,
            setOf("تقدم الهدف", "زود تقدم", "انجزت من الهدف", "متابعه هدف", "قدمت في الهدف", "goal progress"),
            verb = true, weight = 12
        ),
        CommandTrigger(
            CommandIntent.GOAL_COMPLETE,
            setOf("خلصت الهدف", "اتمم الهدف", "اكملت الهدف", "complete goal"),
            verb = true, weight = 12
        ),
        CommandTrigger(
            CommandIntent.HABIT_ADD,
            setOf("عاده جديده", "ضيف عاده", "اعمل عاده", "عاده جديد", "new habit"),
            verb = true, weight = 12
        ),
        CommandTrigger(
            CommandIntent.HABIT_LOG,
            setOf("سجلت عاده", "عملت عاده", "سجل التزام", "التزمت بـ", "التزمت ب", "habit log", "log habit"),
            verb = true, weight = 11
        ),
        CommandTrigger(
            CommandIntent.HABIT_RATE,
            setOf("معدل الالتزام", "نسبه الالتزام", "التزامي", "habit rate"),
            verb = false, weight = 11
        )
    )

    /** فهرس: نص الصيغة → كل المداخل اللي فيها. */
    val byPhrase: Map<String, List<CommandTrigger>> = buildMap {
        triggers.forEach { trigger ->
            trigger.phrases.forEach { phrase ->
                val key = phrase.trim()
                put(key, (get(key) ?: emptyList()) + trigger)
            }
        }
    }

    /** أطول صيغة ممكنة بالكلمات، عشان المطابقة تجرب الأطول الأول. */
    val maxPhraseWords: Int = byPhrase.keys.maxOfOrNull { it.split(' ').size } ?: 1

    /** تصنيفات المصروفات: كلمة → تصنيف. */
    val categoryWords: Map<String, String> = mapOf(
        "اكل" to "أكل", "طعام" to "أكل", "غدا" to "أكل", "فطار" to "أكل", "عشا" to "أكل",
        "كافيه" to "أكل", "قهوه" to "أكل", "مطعم" to "أكل", "سوبر ماركت" to "أكل", "بقاله" to "أكل",
        "مواصلات" to "مواصلات", "تاكسي" to "مواصلات", "اوبر" to "مواصلات", "بنزين" to "مواصلات",
        "مترو" to "مواصلات", "اتوبيس" to "مواصلات", "توك توك" to "مواصلات", "صيانه عربيه" to "مواصلات",
        "مشتريات" to "مشتريات", "هدوم" to "مشتريات", "ملابس" to "مشتريات", "تسوق" to "مشتريات",
        "فواتير" to "فواتير", "كهربا" to "فواتير", "غاز" to "فواتير", "نت" to "فواتير",
        "انترنت" to "فواتير", "موبايل" to "فواتير", "مياه" to "فواتير",
        "صحه" to "صحة", "دوا" to "صحة", "دكتور" to "صحة", "صيدليه" to "صحة", "تحاليل" to "صحة",
        "ترفيه" to "ترفيه", "سينما" to "ترفيه", "خروجه" to "ترفيه", "لعبه" to "ترفيه",
        "تعليم" to "تعليم", "كتب" to "تعليم", "كورس" to "تعليم", "دوره" to "تعليم",
        "ايجار" to "سكن", "سكن" to "سكن", "جمعيه" to "أخرى", "صدقه" to "أخرى", "تبرع" to "أخرى"
    )

    /** كلمات بتتشال من عنوان المهمة/الملاحظة بعد استخراج الأمر. */
    val fillerWords: Set<String> = setOf(
        "سجل", "سجلت", "ضيف", "ضيفي", "اضيف", "اضافه", "عايز", "عاوز", "محتاج", "لو سمحت",
        "من فضلك", "اني", "ان", "انه", "لي", "لـ", "عندي", "جديد", "جديده", "كمان", "برضه",
        "وبعدين", "بعدين", "ثم", "و", "في", "على", "علي", "بس", "دلوقتي", "حاليا", "يعني",
        "ممكن", "اريد", "عايزه", "ياريت", "بلييز", "please", "add", "new"
    )

    /** كلمات التاريخ/الوقت اللي بتتشال من العنوان بعد ما تتفسر. */
    val timeWords: Set<String> = setOf(
        "النهارده", "النهاردة", "اليوم", "today", "امبارح", "امبارحه", "امس", "أمس", "yesterday",
        "بكره", "بكرة", "غدا", "غدًا", "tomorrow", "بعد", "بكره", "الاسبوع", "الجاي", "القادم",
        "الشهر", "الجديد", "اول", "اخر", "الساعه", "الصبح", "العصر", "الظهر", "المغرب", "العشا",
        "بالليل", "الليل", "مساء", "صباحا", "مساءا", "الجمعه", "السبت", "الاحد", "الاتنين",
        "الثلاثاء", "الاربع", "الاربعاء", "الخميس", "ساعه", "ساعات", "ساعتين", "دقيقه", "دقايق",
        "يوم", "ايام", "اسبوع", "اسابيع", "شهر", "شهور", "السنه", "سنه"
    )

    val currencyWords: Set<String> = setOf(
        "جنيه", "ج.م", "ج.م.", "ج", "egp", "pound", "pounds", "ريال", "درهم", "دولار", "usd"
    )

    val priorityHigh: Set<String> = setOf("عاليه", "مهم", "مهمه", "urgent", "high", "ضروري", "لازم")
    val priorityMedium: Set<String> = setOf("متوسطه", "عادي", "medium", "normal")
    val priorityLow: Set<String> = setOf("منخفضه", "بسيطه", "low", "وقت فراغ")

    val numberWords: Map<String, Int> = mapOf(
        "واحد" to 1, "واحده" to 1, "اتنين" to 2, "اثنين" to 2, "تلاته" to 3, "ثلاثه" to 3,
        "اربعه" to 4, "خمسه" to 5, "سته" to 6, "سبعه" to 7, "تمانيه" to 8, "تسعه" to 9,
        "عشره" to 10, "عشرين" to 20, "تلاتين" to 30, "ثلاثين" to 30, "اربعين" to 40,
        "خمسين" to 50, "ستين" to 60, "سبعين" to 70, "تمانين" to 80, "تسعين" to 90,
        "ميه" to 100, "مئه" to 100, "ميتين" to 200, "الف" to 1000, "الاف" to 1000,
        "مليون" to 1000000
    )

    val weekdayWords: Map<String, java.time.DayOfWeek> = mapOf(
        "السبت" to java.time.DayOfWeek.SATURDAY,
        "الاحد" to java.time.DayOfWeek.SUNDAY,
        "الاتنين" to java.time.DayOfWeek.MONDAY,
        "الثلاثاء" to java.time.DayOfWeek.TUESDAY,
        "الاربع" to java.time.DayOfWeek.WEDNESDAY,
        "الاربعاء" to java.time.DayOfWeek.WEDNESDAY,
        "الخميس" to java.time.DayOfWeek.THURSDAY,
        "الجمعه" to java.time.DayOfWeek.FRIDAY,
        "الجمعة" to java.time.DayOfWeek.FRIDAY
    )
}
