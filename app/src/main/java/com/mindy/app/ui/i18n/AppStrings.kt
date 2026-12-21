package com.mindy.app.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf

/** نصوص واجهة التطبيق بالعربية والإنجليزية. نصوص المستخدم (ملاحظاته ومهامه) لا تُترجم. */
data class AppStrings(
    val lang: String,
    val home: String,
    val tasks: String,
    val calendar: String,
    val finance: String,
    val more: String,
    val moreSubtitle: String,
    val work: String,
    val workDesc: String,
    val notes: String,
    val notesDesc: String,
    val habits: String,
    val habitsDesc: String,
    val time: String,
    val timeDesc: String,
    val files: String,
    val filesDesc: String,
    val reports: String,
    val reportsDesc: String,
    val tools: String,
    val toolsDesc: String,
    val settings: String,
    val settingsDesc: String,
    val language: String,
    val languageHint: String,
    val arabic: String,
    val arabicMsa: String,
    val english: String,
    val workStreak: String,
    val openWorkPage: String,
    val estimatedPay: String,
    val expectedNet: String
) {
    val isRtl: Boolean get() = lang != "EN"
}

val ArabicStrings = AppStrings(
    lang = "AR",
    home = "الرئيسية",
    tasks = "المهام",
    calendar = "التقويم",
    finance = "المالية",
    more = "المزيد",
    moreSubtitle = "كل أقسام MINDY",
    work = "الشغل",
    workDesc = "الحضور والأجر والسلف ويوم القبض",
    notes = "الملاحظات",
    notesDesc = "أفكارك وتصنيفاتك مع حفظ تلقائي",
    habits = "العادات",
    habitsDesc = "سلاسل الالتزام والنسب اليومية",
    time = "إدارة الوقت",
    timeDesc = "مؤقتات وجلسات تركيز في الخلفية",
    files = "الملفات",
    filesDesc = "مستنداتك من ذاكرة الهاتف بتصنيفات",
    reports = "التقارير",
    reportsDesc = "إحصائيات وتصدير PDF وExcel",
    tools = "الأدوات",
    toolsDesc = "حاسبة ومحولات ونسب وحساب وقت",
    settings = "الإعدادات",
    settingsDesc = "النسخ الاحتياطي والتفضيلات",
    language = "اللغة",
    languageHint = "لغة واجهة التطبيق. نصوصك وملاحظاتك تفضل زي ما كتبتها.",
    arabic = "العربية (مصري)",
    arabicMsa = "العربية (فصحى)",
    english = "English",
    workStreak = "استريك الشغل",
    openWorkPage = "صفحة الشغل",
    estimatedPay = "المتوقع يوم القبض",
    expectedNet = "المتوقع الصافي"
)

val EnglishStrings = AppStrings(
    lang = "EN",
    home = "Home",
    tasks = "Tasks",
    calendar = "Calendar",
    finance = "Finance",
    more = "More",
    moreSubtitle = "All MINDY sections",
    work = "Work",
    workDesc = "Attendance, wage, advances and payday",
    notes = "Notes",
    notesDesc = "Your ideas and categories, auto-saved",
    habits = "Habits",
    habitsDesc = "Streaks and daily completion",
    time = "Time",
    timeDesc = "Timers and focus sessions in background",
    files = "Files",
    filesDesc = "Documents from phone storage, categorised",
    reports = "Reports",
    reportsDesc = "Stats, PDF and Excel export",
    tools = "Tools",
    toolsDesc = "Calculator, converters, ratios and time math",
    settings = "Settings",
    settingsDesc = "Backup and preferences",
    language = "Language",
    languageHint = "App interface language. Your own notes and records are never translated.",
    arabic = "Arabic (Egyptian)",
    arabicMsa = "Arabic (Fusha)",
    english = "English",
    workStreak = "Work streak",
    openWorkPage = "Work page",
    estimatedPay = "Expected on payday",
    expectedNet = "Expected net"
)

val MsaStrings = ArabicStrings.copy(
    lang = "AR_MSA",
    moreSubtitle = "كل أقسام MINDY",
    workDesc = "الحضور والأجر والسلف ويوم القبض",
    notesDesc = "أفكارك وتصنيفاتك مع حفظ تلقائي",
    habitsDesc = "سلاسل الالتزام والنسب اليومية",
    timeDesc = "مؤقتات وجلسات تركيز في الخلفية",
    filesDesc = "مستنداتك من ذاكرة الهاتف بتصنيفات",
    reportsDesc = "إحصائيات وتصدير PDF وExcel",
    toolsDesc = "حاسبة ومحولات ونسب وحساب وقت",
    settingsDesc = "النسخ الاحتياطي والتفضيلات",
    languageHint = "لغة واجهة التطبيق. نصوصك وملاحظاتك تبقى كما كتبتها.",
    workStreak = "سلسلة أيام العمل"
)

fun stringsFor(language: String): AppStrings = when (language) {
    "EN" -> EnglishStrings
    "AR_MSA" -> MsaStrings
    else -> ArabicStrings
}

val LocalAppStrings = staticCompositionLocalOf { ArabicStrings }
