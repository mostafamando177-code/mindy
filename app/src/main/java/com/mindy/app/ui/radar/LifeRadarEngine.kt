package com.mindy.app.ui.radar

/**
 * MINDY — Life Radar.
 *
 * محرك حساب محلي بالكامل: بياخد أرقام من الأنظمة الموجودة (المهام، العادات، المال،
 * الأهداف، جلسات التركيز، الشغل) وبيطلع درجة من ١٠٠ لكل مجال + مؤشر توازن عام.
 * القاعدة الأساسية: مجال من غير بيانات ما بيتحسبش فشل — بيتعلّم «ناقص بيانات»
 * وبيتشال من المتوسط، والتوصية بتقترح تسجيل بيانات بدل ما تحكم عليه.
 */
enum class RadarArea(
    val id: String,
    val title: String,
    val subtitle: String
) {
    WORK("work", "العمل والإنتاجية", "المهام والأهداف المهنية"),
    MONEY("money", "المال والمصروفات", "الدخل والإنفاق والادخار"),
    GOALS("goals", "الأهداف الشخصية", "تقدم أهدافك القصيرة والطويلة"),
    HABITS("habits", "العادات اليومية", "الانتظام وسلاسل الإنجاز"),
    LEARNING("learning", "التعلم والتطوير", "جلسات التركيز والملاحظات التعليمية"),
    TIME("time", "الوقت وإدارته", "توزيع وقتك وكفاءته");

    companion object {
        fun byId(id: String): RadarArea? = entries.firstOrNull { it.id == id }
        val defaultOrder: List<String> = entries.map { it.id }
    }
}

/** بيانات مجال واحد كما اتقرأت من قاعدة البيانات في فترة معيّنة. */
data class GoalInput(val title: String, val progress: Float, val stalled: Boolean)

data class RadarInputs(
    val periodDays: Int,
    val tasksCompleted: Int = 0,
    val tasksDue: Int = 0,
    val tasksOverdue: Int = 0,
    val income: Double = 0.0,
    val expense: Double = 0.0,
    val savingsProgress: Float? = null,
    val goals: List<GoalInput> = emptyList(),
    val habitsDone: Int = 0,
    val habitsExpected: Int = 0,
    val bestStreak: Int = 0,
    val learningMinutes: Int = 0,
    val learningItems: Int = 0,
    val focusMinutes: Int = 0,
    val workDays: Int = 0,
    val workDaysScheduled: Int = 0,
    /** رصيد المحفظة النقدية = صافي الرصيد في التطبيق كله (قرار المستخدم). */
    val cashBalance: Double = 0.0
)

data class AreaScore(
    val area: RadarArea,
    val score: Int,
    val hasData: Boolean,
    val facts: List<String>,
    val advice: String
)

data class RadarResult(
    val areas: List<AreaScore>,
    val overall: Int?,
    val best: AreaScore?,
    val weakest: AreaScore?,
    val suggestion: String
) {
    val scoredAreas: List<AreaScore> get() = areas.filter { it.hasData }
    val missingAreas: List<AreaScore> get() = areas.filter { !it.hasData }
}

object LifeRadarEngine {

    fun levelOf(score: Int): String = when {
        score >= 85 -> "ممتاز"
        score >= 70 -> "جيد جداً"
        score >= 55 -> "جيد"
        score >= 40 -> "يحتاج إلى تحسين"
        else -> "يحتاج إلى اهتمام"
    }

    /**
     * @param weights وزن كل مجال (١ = عادي). الأوزان بتتطبق على المتوسط العام بس،
     * والدرجة نفسها لكل مجال بتتحسب بمعاييرها الثابتة.
     */
    fun compute(
        inputs: RadarInputs,
        weights: Map<String, Float> = emptyMap(),
        hidden: Set<String> = emptySet()
    ): RadarResult {
        // المجالات المخفية بتتشال من الحساب خالص: مش في الرسم، ولا في درجة التوازن، ولا في التوصية.
        val areas = listOf(
            work(inputs),
            money(inputs),
            goals(inputs),
            habits(inputs),
            learning(inputs),
            time(inputs)
        ).filter { !hidden.contains(it.area.id) }
        val scored = areas.filter { it.hasData }
        val overall = if (scored.isEmpty()) null else {
            var sum = 0.0
            var totalWeight = 0.0
            scored.forEach { area ->
                val weight = (weights[area.area.id] ?: 1f).toDouble().coerceIn(0.2, 3.0)
                sum += area.score * weight
                totalWeight += weight
            }
            Math.round(sum / totalWeight).toInt().coerceIn(0, 100)
        }
        val best = scored.maxByOrNull { it.score }
        val weakest = scored.minByOrNull { it.score }
        return RadarResult(
            areas = areas,
            overall = overall,
            best = best,
            weakest = weakest,
            suggestion = suggestionFor(areas, best, weakest)
        )
    }

    private fun clamp(value: Double): Int = Math.round(value).toInt().coerceIn(0, 100)

    private fun work(inputs: RadarInputs): AreaScore {
        val area = RadarArea.WORK
        val hasData = inputs.tasksCompleted > 0 || inputs.tasksDue > 0 || inputs.tasksOverdue > 0
        if (!hasData) {
            return AreaScore(
                area = area,
                score = 0,
                hasData = false,
                facts = listOf("مفيش مهام مسجّلة في الفترة دي"),
                advice = "أضف مهامك في MINDY عشان رادار يقدر يقيس إنتاجيتك."
            )
        }
        val completion = if (inputs.tasksDue == 0) 1.0 else inputs.tasksCompleted.toDouble() / inputs.tasksDue
        val overdueRatio = if (inputs.tasksDue == 0) 0.0 else inputs.tasksOverdue.toDouble() / inputs.tasksDue
        val score = clamp(60.0 * completion.coerceIn(0.0, 1.0) + 40.0 * (1.0 - overdueRatio.coerceIn(0.0, 1.0)))
        val facts = buildList {
            add("خلصت ${inputs.tasksCompleted} من ${inputs.tasksDue} مهمة")
            if (inputs.tasksOverdue > 0) add("${inputs.tasksOverdue} مهمة متأخرة")
        }
        val advice = when {
            score >= 85 -> "إنتاجيتك عالية — حافظ على نفس الوتيرة."
            overdueRatio > 0.3 -> "عندك متأخرات كتير. ابدأ بإغلاق ${inputs.tasksOverdue} مهمة متأخرة قبل أي مهمة جديدة."
            else -> "حدّد ٣ مهام أساسية كل يوم بدل قائمة طويلة."
        }
        return AreaScore(area, score, true, facts, advice)
    }

    private fun money(inputs: RadarInputs): AreaScore {
        val area = RadarArea.MONEY
        val hasData = inputs.income > 0.0 || inputs.expense > 0.0 || inputs.savingsProgress != null
        if (!hasData) {
            return AreaScore(
                area = area,
                score = 0,
                hasData = false,
                facts = listOf("مفيش حركات مالية في الفترة دي"),
                advice = "سجّل دخل ومصروف الشهر في «المالية» عشان رادار يحسب معدل الادخار."
            )
        }
        val savingsRate = if (inputs.income <= 0.0) 0.0 else ((inputs.income - inputs.expense) / inputs.income)
        val rateScore = (savingsRate / 0.30).coerceIn(0.0, 1.0) * 60.0
        val goalScore = (inputs.savingsProgress ?: 0f).toDouble().coerceIn(0.0, 1.0) * 40.0
        val score = clamp(rateScore + goalScore)
        val facts = buildList {
            add("دخل ${moneyText(inputs.income)} · مصروف ${moneyText(inputs.expense)}")
            add("معدل الادخار ${Math.round(savingsRate * 100)}٪")
            add("رصيد المحفظة النقدية ${moneyText(inputs.cashBalance)}")
            inputs.savingsProgress?.let { add("أهداف الادخار ${Math.round(it * 100)}٪") }
        }
        val advice = when {
            inputs.cashBalance < 0 -> "رصيد المحفظة النقدية بالسالب — راجع الحركات أو سجّل سداد قبل ما تزود مصروف."
            savingsRate < 0 -> "مصروفك أكبر من دخلك الفترة دي. حدّد سقف أسبوعي للمصروف."
            savingsRate < 0.10 -> "وفّر ١٠٪ من دخلك قبل أي مصروف كبداية."
            else -> "معدل ادخارك كويس — حوّل جزء ثابت منه لأهداف الادخار."
        }
        return AreaScore(area, score, true, facts, advice)
    }

    private fun goals(inputs: RadarInputs): AreaScore {
        val area = RadarArea.GOALS
        if (inputs.goals.isEmpty()) {
            return AreaScore(
                area = area,
                score = 0,
                hasData = false,
                facts = listOf("مفيش أهداف مسجّلة"),
                advice = "أضف هدف واحد قابل للقياس في «الأهداف» عشان تتابع تقدمك."
            )
        }
        val avg = inputs.goals.map { it.progress.coerceIn(0f, 1f) }.average().toFloat()
        val stalled = inputs.goals.count { it.stalled }
        val score = clamp(avg.toDouble() * 100.0 - stalled * 8.0)
        val facts = buildList {
            add("${inputs.goals.size} هدف · متوسط التقدم ${Math.round(avg * 100)}٪")
            if (stalled > 0) add("$stalled هدف واقف من غير تقدم")
        }
        val advice = when {
            stalled > 0 -> "في $stalled هدف واقف. إما تحدّد له خطوة واحدة هذا الأسبوع أو تأرشفه."
            avg >= 0.7f -> "أهدافك ماشية — راجع مواعيدها وخلّيها واقعية."
            else -> "اختار هدف واحد وحدّد له ٣ خطوات صغيرة الأسبوع ده."
        }
        return AreaScore(area, score, true, facts, advice)
    }

    private fun habits(inputs: RadarInputs): AreaScore {
        val area = RadarArea.HABITS
        val hasData = inputs.habitsExpected > 0
        if (!hasData) {
            return AreaScore(
                area = area,
                score = 0,
                hasData = false,
                facts = listOf("مفيش عادات متابعة"),
                advice = "ابدأ بعادة واحدة يومية في «العادات» وعلّمها كل يوم."
            )
        }
        val ratio = (inputs.habitsDone.toDouble() / inputs.habitsExpected).coerceIn(0.0, 1.0)
        val streakBonus = (inputs.bestStreak.coerceAtMost(14) / 14.0) * 20.0
        val score = clamp(ratio * 80.0 + streakBonus)
        val facts = buildList {
            add("التزمت ${inputs.habitsDone} مرة من ${inputs.habitsExpected}")
            if (inputs.bestStreak > 0) add("أطول سلسلة ${inputs.bestStreak} يوم")
        }
        val advice = when {
            ratio >= 0.8 -> "التزامك عالي — كبّر العادة أو ضيف واحدة جديدة."
            ratio >= 0.5 -> "نص الطريق. ربط العادة بحاجة ثابتة في يومك بيزوّد الالتزام."
            else -> "اختار عادة واحدة بس الأسبوع ده لحد ما تثبت."
        }
        return AreaScore(area, score, true, facts, advice)
    }

    private fun learning(inputs: RadarInputs): AreaScore {
        val area = RadarArea.LEARNING
        val hasData = inputs.learningMinutes > 0 || inputs.learningItems > 0
        if (!hasData) {
            return AreaScore(
                area = area,
                score = 0,
                hasData = false,
                facts = listOf("مفيش وقت تعلم مسجّل"),
                advice = "شغّل جلسة تركيز باسم «تعلم» أو اكتب ملاحظة تصنيفها «تعلم» عشان رادار يقيسها."
            )
        }
        val dailyTarget = 30.0
        val perDay = inputs.learningMinutes.toDouble() / inputs.periodDays.coerceAtLeast(1)
        val score = clamp((perDay / dailyTarget).coerceIn(0.0, 1.0) * 75.0 + Math.min(inputs.learningItems, 5) * 5.0)
        val facts = buildList {
            add("${inputs.learningMinutes} دقيقة تعلم")
            add("بمتوسط ${Math.round(perDay)} دقيقة في اليوم")
            if (inputs.learningItems > 0) add("${inputs.learningItems} ملاحظة تعليمية")
        }
        val advice = when {
            perDay >= 30 -> "تعلمك منتظم — اربط اللي بتتعلمه بمهمة عملية."
            perDay >= 10 -> "زيد ١٠ دقايق يومياً على اللي بتعمله حالياً."
            else -> "خصّص ٣٠ دقيقة يومياً لمهارة واحدة محددة."
        }
        return AreaScore(area, score, true, facts, advice)
    }

    private fun time(inputs: RadarInputs): AreaScore {
        val area = RadarArea.TIME
        val hasData = inputs.focusMinutes > 0 || inputs.workDays > 0
        if (!hasData) {
            return AreaScore(
                area = area,
                score = 0,
                hasData = false,
                facts = listOf("مفيش وقت مسجّل"),
                advice = "سجّل ورديات الشغل أو استخدم مؤقت التركيز عشان رادار يشوف وقتك رايح فين."
            )
        }
        val focusTarget = 45.0 * inputs.periodDays.coerceAtLeast(1)
        val focusScore = (inputs.focusMinutes / focusTarget).coerceIn(0.0, 1.0) * 60.0
        val workScore = if (inputs.workDaysScheduled == 0) 40.0 else {
            (inputs.workDays.toDouble() / inputs.workDaysScheduled).coerceIn(0.0, 1.0) * 40.0
        }
        val score = clamp(focusScore + workScore)
        val facts = buildList {
            add("${inputs.focusMinutes} دقيقة تركيز")
            if (inputs.workDaysScheduled > 0) add("${inputs.workDays} من ${inputs.workDaysScheduled} يوم شغل")
        }
        val advice = when {
            inputs.focusMinutes == 0 -> "مفيش جلسات تركيز. ابدأ بجلسة ٢٥ دقيقة واحدة النهارده."
            focusScore < 30 -> "وقتك مش متسجل كفاية. استخدم مؤقت التركيز قبل كل بلوك شغل."
            else -> "كفاءة وقتك كويسة — راجع الأنشطة اللي بتاخد وقت من غير نتيجة."
        }
        return AreaScore(area, score, true, facts, advice)
    }

    /** توصية واحدة عملية: بتبدأ بأضع مجال فيه بيانات، أو بأول مجال ناقص بيانات. */
    private fun suggestionFor(areas: List<AreaScore>, best: AreaScore?, weakest: AreaScore?): String {
        val missing = areas.firstOrNull { !it.hasData }
        if (weakest == null) {
            return missing?.advice ?: "سجّل بياناتك في MINDY عشان رادار يبدأ يرسم صورتك."
        }
        if (missing != null && missing.area != weakest.area) {
            // لو فيه مجال ناقص تماماً، الأولوية لملء الفراغ قبل تحسين مجال موجود.
            return missing.advice
        }
        val bestText = best?.let { "أفضل مجال عندك ${it.area.title} (${it.score}/100). " } ?: ""
        return bestText + weakest.advice
    }

    private fun moneyText(value: Double): String {
        val rounded = Math.round(value).toLong()
        return "$rounded"
    }
}
