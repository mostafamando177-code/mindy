package com.mindy.app.ui.dashboard

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.graphics.vector.ImageVector
import com.mindy.app.R
import com.mindy.app.ui.i18n.tr

/**
 * MINDY 3.0 — الداشبورد القابل للتخصيص.
 *
 * كل أداة في الرئيسية معرّفة هنا بمرّة واحدة: الاسم، الوصف، الأيقونة، الحجم الافتراضي،
 * وهل هي مثبّتة (زي الترحيب) أو قابلة للإخفاء. الترتيب والأحجام والظهور بيتحفظوا في
 * DataStore كنص واحد ([DashboardLayout.encode]) فبيرجعوا زي ما هما بعد أي فتح للتطبيق.
 */
enum class WidgetSize(val id: String) {
    COMPACT("compact"),
    STANDARD("standard"),
    WIDE("wide");

    companion object {
        fun of(raw: String?): WidgetSize = entries.firstOrNull { it.id == raw } ?: STANDARD
    }
}

data class DashboardWidget(
    val id: String,
    val title: String,
    val description: String,
    val icon: ImageVector? = null,
    val iconRes: Int? = null,
    val defaultSize: WidgetSize = WidgetSize.STANDARD,
    /** مثبّت: بيظهر دايمًا وما بيتشالش (الترحيب). */
    val fixed: Boolean = false,
    val defaultVisible: Boolean = true,
    /** هل الأداة بتقبل تغيير الحجم؟ */
    val resizable: Boolean = true,
    /**
     * أقل عرض مسموح للكارت. الافتراضي نص الشاشة، وبطاقات الرسم بتقفل على التلثين
     * لأن محاور الرسم والأرقام ما بتشتغلش في نص كارت ضيق.
     */
    val minWidth: Float = 0.5f,
    /** اسم قصير يبان في نص الشاشة بدل قص العنوان الكامل بنقط. */
    val shortTitle: String = ""
)

object DashboardWidgets {
    const val GREETING = "greeting"
    const val DAY = "day"
    const val NEXT_EVENT = "next_event"
    const val FINANCE = "finance"
    const val EXPENSES = "expenses_chart"
    const val EVENTS = "events"
    const val HABITS = "habits"
    const val STREAK = "streak"
    const val UPCOMING = "upcoming"
    const val RECENT_TASKS = "recent_tasks"
    const val QUICK = "quick"
    const val COMMANDS = "commands"
    const val ADVANCES = "advances_chart"
    const val RADAR = "life_radar"

    /** ترتيب الكتالوج = الترتيب الافتراضي في الرئيسية (من فوق لتحت). */
    val all: List<DashboardWidget> = listOf(
        DashboardWidget(
            id = GREETING,
            title = tr("الترحيب الشخصي"),
            description = tr("الساعة والتاريخ والتحية"),
            shortTitle = tr("الترحيب"),
            icon = Icons.Filled.Person
        ),
        DashboardWidget(
            id = DAY,
            title = tr("نظرة على يومك"),
            description = tr("المهام المكتملة والمتبقية"),
            shortTitle = tr("يومك"),
            minWidth = 0.6667f,
            icon = Icons.Filled.CheckCircle
        ),
        DashboardWidget(
            id = NEXT_EVENT,
            title = tr("أقرب موعد"),
            description = tr("الموعد أو الوردية الجاية بسطر واحد"),
            shortTitle = tr("أقرب موعد"),
            icon = Icons.Filled.DateRange
        ),
        DashboardWidget(
            id = FINANCE,
            minWidth = 0.6667f,
            title = tr("الملخص المالي"),
            description = tr("الرصيد والدخل والمصروف"),
            shortTitle = tr("المالية"),
            iconRes = R.drawable.ic_wallet
        ),
        DashboardWidget(
            id = EXPENSES,
            title = tr("حركة المصروفات"),
            description = tr("رسم المصروفات الشهرية"),
            iconRes = R.drawable.ic_chart
        ),
        DashboardWidget(
            id = EVENTS,
            title = tr("أحداث اليوم"),
            description = tr("مواعيدك ومهامك بالترتيب"),
            shortTitle = tr("الأحداث"),
            icon = Icons.Filled.DateRange,
            defaultSize = WidgetSize.WIDE
        ),
        DashboardWidget(
            id = HABITS,
            title = tr("العادات"),
            description = tr("متابعة عاداتك اليومية"),
            shortTitle = tr("العادات"),
            icon = Icons.Filled.Favorite
        ),
        DashboardWidget(
            id = STREAK,
            title = tr("ستريك العمل"),
            description = tr("أيام الحضور المتواصلة"),
            shortTitle = tr("الستريك"),
            minWidth = 0.6667f,
            icon = Icons.Filled.Star
        ),
        DashboardWidget(
            id = UPCOMING,
            title = tr("المواعيد القادمة"),
            description = tr("أقرب 3 مواعيد"),
            shortTitle = tr("القادمة"),
            icon = Icons.Filled.DateRange,
            // ظاهرة افتراضيًا: كارت المواعيد القادمة هو اللي بيعرض وردية الشغل الجاية،
            // وكان مخفي افتراضيًا فالمستخدم ما كانش بيشوفها في الرئيسية إلا لو فعّله بنفسه.
            defaultVisible = true
        ),
        DashboardWidget(
            id = RECENT_TASKS,
            title = tr("المهام الأخيرة"),
            description = tr("آخر المهام اللي فتحتها"),
            shortTitle = tr("المهام"),
            icon = Icons.Filled.List,
            defaultVisible = false
        ),
        DashboardWidget(
            id = QUICK,
            title = tr("إجراءات سريعة"),
            description = tr("اختصارات لإضافة مهمة أو مصروف"),
            shortTitle = tr("اختصارات"),
            icon = Icons.Filled.Warning,
            defaultVisible = false
        ),
        DashboardWidget(
            id = COMMANDS,
            title = tr("MINDY COMMANDS"),
            description = tr("اختصار مركز الأوامر: اكتب أمرك بالعربي"),
            shortTitle = tr("الأوامر"),
            iconRes = R.mipmap.ic_mindy_commands,
            defaultSize = WidgetSize.WIDE
        ),
        DashboardWidget(
            id = RADAR,
            minWidth = 0.6667f,
            title = tr("رادار الحياة"),
            description = tr("درجة التوازن والمجالات الستة"),
            shortTitle = tr("الرادار"),
            iconRes = R.drawable.ic_chart
        ),
        DashboardWidget(
            id = ADVANCES,
            minWidth = 0.6667f,
            title = tr("السلف الشهرية"),
            description = tr("رسم السلف على الوظائف"),
            shortTitle = tr("السلف"),
            iconRes = R.drawable.ic_wallet,
            defaultVisible = false
        )
    )

    fun byId(id: String): DashboardWidget? = all.firstOrNull { it.id == id }
    val defaultOrder: List<String> = all.map { it.id }
    val defaultHidden: Set<String> = all.filter { !it.defaultVisible }.map { it.id }.toSet()
    val defaultSizes: Map<String, WidgetSize> = all.associate { it.id to it.defaultSize }
}

/**
 * حالة تخصيص الرئيسية: الترتيب، المخفي، والحجم لكل أداة.
 * أي معرّف مش معروف بيتشال عند الفك، وأي أداة جديدة في الكتالوج بتتضاف في الآخر،
 * فالنسخ القديمة من الإعدادات ما بتكسرش الشاشة.
 */
/**
 * عرض الكارت: ثلاث درجات بس بدل السلايدر الحر — نص الشاشة (كارتين جنب بعض)،
 * تلثين، أو الشاشة كلها. الاختيار بيتحفظ وبيتنقل في النسخة الاحتياطية زي باقي التخصيص.
 */
enum class WidthPreset(val fraction: Float, val label: String, val hint: String) {
    SMALL(0.5f, "صغير", "نص الشاشة"),
    MEDIUM(0.6667f, "متوسط", "تلثين الشاشة"),
    LARGE(1f, "كبير", "الشاشة كلها");

    companion object {
        /** أقرب درجة لعرض متخزّن — بتخلّي أي قيمة قديمة من السلايدر الحر تتحول لدرجة معروفة. */
        fun nearest(fraction: Float): WidthPreset =
            entries.minByOrNull { kotlin.math.abs(it.fraction - fraction) } ?: LARGE
    }
}

@Suppress("TooManyFunctions")
data class DashboardLayout(
    val order: List<String> = DashboardWidgets.defaultOrder,
    val hidden: Set<String> = DashboardWidgets.defaultHidden,
    val sizes: Map<String, WidgetSize> = DashboardWidgets.defaultSizes,
    /** عرض كل أداة كنسبة من عرض الشاشة (0.45 لحد 1.0) — تغيير حر مش درجات ثابتة. */
    val widths: Map<String, Float> = emptyMap(),
    /** ارتفاع كل أداة بالـ dp لما المستخدم يسحبه بنفسه. الغياب = ارتفاع المحتوى الطبيعي. */
    val heights: Map<String, Float> = emptyMap()
) {
    /** العرض بدرجة واحدة من ثلاث درجات بس: صغير 0.5، متوسط 0.6667، كبير 1.0. */
    fun widthOf(id: String): Float = WidthPreset.nearest(widths[id] ?: 1f).fraction

    fun withWidth(id: String, fraction: Float): DashboardLayout =
        copy(widths = widths + (id to WidthPreset.nearest(fraction).fraction))

    /** ارتفاع مخصص بالـ dp، أو null لو الكارت لسه بارتفاع محتواه. */
    fun heightOf(id: String): Float? = heights[id]?.coerceIn(MIN_HEIGHT, MAX_HEIGHT)

    fun withHeight(id: String, dp: Float): DashboardLayout =
        copy(heights = heights + (id to dp.coerceIn(MIN_HEIGHT, MAX_HEIGHT)))

    fun withoutHeight(id: String): DashboardLayout = copy(heights = heights - id)

    /**
     * توزيع الأدوات الظاهرة على صفوف: الأداة بتاخد نسبتها من العرض، واللي بعدها بيملا
     * المساحة الفاضية لو على الأقل [MIN_WIDTH]. مفيش تراكب لأن كل صف بيتحسب من الأول.
     */
    fun rows(): List<List<DashboardWidget>> {
        val result = mutableListOf<List<DashboardWidget>>()
        var row = mutableListOf<DashboardWidget>()
        var used = 0f
        visibleWidgets().forEach { widget ->
            val width = widthOf(widget.id)
            if (row.isNotEmpty() && used + width > 1.001f) {
                result.add(row)
                row = mutableListOf()
                used = 0f
            }
            row.add(widget)
            used += width
        }
        if (row.isNotEmpty()) result.add(row)
        return result
    }
    fun sizeOf(id: String): WidgetSize =
        sizes[id] ?: DashboardWidgets.byId(id)?.defaultSize ?: WidgetSize.STANDARD

    fun isVisible(id: String): Boolean =
        DashboardWidgets.byId(id)?.fixed == true || !hidden.contains(id)

    /** الأدوات الظاهرة بترتيبها. المثبّتة بتظهر دايمًا حتى لو اتخزنت مخفية بالغلط. */
    fun visibleWidgets(): List<DashboardWidget> =
        order.mapNotNull { DashboardWidgets.byId(it) }.filter { isVisible(it.id) }

    fun withOrder(newOrder: List<String>): DashboardLayout = copy(order = newOrder)

    fun withVisibility(id: String, visible: Boolean): DashboardLayout =
        copy(hidden = if (visible) hidden - id else hidden + id)

    fun withSize(id: String, size: WidgetSize): DashboardLayout = copy(sizes = sizes + (id to size))

    fun withAllVisible(): DashboardLayout = copy(hidden = emptySet())

    fun encode(): String {
        val orderText = order.joinToString(",")
        val hiddenText = hidden.joinToString(",")
        val sizesText = sizes.entries.joinToString(",") { "${it.key}:${it.value.id}" }
        val widthsText = widths.entries.joinToString(",") { "${it.key}:${String.format(java.util.Locale.US, "%.2f", it.value)}" }
        val heightsText = heights.entries.joinToString(",") {
            "${it.key}:${String.format(java.util.Locale.US, "%.0f", it.value)}"
        }
        return "v3;order=$orderText;hidden=$hiddenText;sizes=$sizesText;widths=$widthsText;heights=$heightsText"
    }

    companion object {
        /** أضيق عرض مسموح لأداة: أقل من كده النص بيتقطع. */
        const val MIN_WIDTH = 0.45f

        /** حدود الارتفاع المخصص: أقل من كده المحتوى بيتقطع، وأكتر من كده الكارت بياخد الشاشة. */
        const val MIN_HEIGHT = 96f
        const val MAX_HEIGHT = 760f

        val DEFAULT = DashboardLayout()

        fun decode(raw: String?): DashboardLayout {
            if (raw.isNullOrBlank()) return DEFAULT
            val parts = raw.split(";").associate { part ->
                val index = part.indexOf('=')
                if (index <= 0) part to "" else part.substring(0, index) to part.substring(index + 1)
            }
            val known = DashboardWidgets.all.map { it.id }.toSet()
            val order = parts["order"].orEmpty()
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() && known.contains(it) }
                .distinct()
            // أي أداة في الكتالوج مش موجودة في المحفوظ بتتضاف في الآخر بدل ما تختفي.
            val fullOrder = order + DashboardWidgets.defaultOrder.filter { !order.contains(it) }
            val hidden = parts["hidden"].orEmpty()
                .split(",")
                .map { it.trim() }
                .filter { known.contains(it) }
                .toSet()
            val widths = parts["widths"].orEmpty()
                .split(",")
                .mapNotNull { entry ->
                    val index = entry.indexOf(':')
                    if (index <= 0) null else {
                        val id = entry.substring(0, index).trim()
                        val value = entry.substring(index + 1).trim().toFloatOrNull()
                        if (value == null || !known.contains(id)) null else id to value.coerceIn(MIN_WIDTH, 1f)
                    }
                }
                .toMap()
            val sizes = parts["sizes"].orEmpty()
                .split(",")
                .mapNotNull { entry ->
                    val index = entry.indexOf(':')
                    if (index <= 0) null else {
                        val id = entry.substring(0, index).trim()
                        val size = entry.substring(index + 1).trim()
                        if (known.contains(id)) id to WidgetSize.of(size) else null
                    }
                }
                .toMap()
            val heights = parts["heights"].orEmpty()
                .split(",")
                .mapNotNull { entry ->
                    val index = entry.indexOf(':')
                    if (index <= 0) null else {
                        val id = entry.substring(0, index).trim()
                        val value = entry.substring(index + 1).trim().toFloatOrNull()
                        if (value == null || !known.contains(id)) null
                        else id to value.coerceIn(MIN_HEIGHT, MAX_HEIGHT)
                    }
                }
                .toMap()
            return DashboardLayout(
                order = fullOrder,
                hidden = hidden,
                sizes = sizes,
                widths = widths,
                heights = heights
            )
        }
    }
}

/**
 * بلوك في الشبكة: إما كارت بعرض الشاشة، أو عمودين مستقلين الارتفاع.
 * العمودين مستقلين عشان الكارت القصير ما يسيبش فراغ: اللي بعده بينزل تحته
 * في نفس العمود بدل ما يستنى الكارت الطويل يخلص.
 */
data class DashboardBlock(
    val left: List<DashboardWidget> = emptyList(),
    val right: List<DashboardWidget> = emptyList(),
    val full: DashboardWidget? = null
) {
    val isEmpty: Boolean get() = full == null && left.isEmpty() && right.isEmpty()
}

/**
 * تقسيم الكروت لبلوكات: صغير (نص) بيتوزّع على العمود الأقصر، والمتوسط/الكبير
 * بياخدوا عرض الشاشة ويبدأوا بلوك جديد. الترتيب اليدوي بيتحفظ زي ما هو.
 */
fun DashboardLayout.blocks(estimate: (DashboardWidget) -> Float): List<DashboardBlock> {
    val result = mutableListOf<DashboardBlock>()
    var left = mutableListOf<DashboardWidget>()
    var right = mutableListOf<DashboardWidget>()
    var leftHeight = 0f
    var rightHeight = 0f

    fun flush() {
        if (left.isNotEmpty() || right.isNotEmpty()) {
            result.add(DashboardBlock(left = left.toList(), right = right.toList()))
            left = mutableListOf(); right = mutableListOf()
            leftHeight = 0f; rightHeight = 0f
        }
    }

    visibleWidgets().forEach { widget ->
        val width = widthOf(widget.id)
        // الصغير بس هو اللي بيتوزّع على عمودين. المتوسط بياخد عرض الشاشة لأن
        // مفيش كارت بتلت عرض يقف في التلت الباقي، والكبير عرض كامل وبيبدأ بلوك جديد.
        if (width > 0.6f) {
            flush()
            result.add(DashboardBlock(full = widget))
        } else {
            val h = estimate(widget)
            if (leftHeight <= rightHeight) {
                left.add(widget); leftHeight += h
            } else {
                right.add(widget); rightHeight += h
            }
        }
    }
    flush()
    return result
}
