package com.mindy.app.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.i18n.trf
import com.mindy.app.ui.theme.Palette
import com.mindy.app.util.DashboardCharts
import com.mindy.app.util.StreakMilestones

/**
 * استريك الشغل: العدد المصحّح للوظيفة المعروضة، وآخر عشرة أيام بالرموز،
 * ومستويات الإنجاز من نفس الرقم، ورابط عرض التقويم.
 *
 * الرموز: ✓ حضور، – راحة مسجّلة (مش حضور)، × غياب مسجّل (يقطع)، · غير مسجّل.
 * الصوت مش جزء من الشاشة: نقطة الإنجاز بتيجي من المستويات بس، والصوت هيتوصل بعدين.
 */
@Composable
fun StreakCard(
    jobName: String?,
    streak: Int,
    days: List<DashboardCharts.DayCell>,
    monthPresent: Int = 0,
    reached: Int?,
    next: Int?,
    remaining: Int?,
    onOpenCalendar: () -> Unit,
    compact: Boolean = false,
    /** أيام شغل جدول الوظيفة بصيغة مقروءة؛ فاضي = الجدول مش مفعّل والسطر ما يظهرش. */
    workDaysLabel: String = ""
) {
    MindyCard(highlighted = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column {
                Text(tr("استريك الشغل"), style = MaterialTheme.typography.titleSmall, color = Palette.current.accent)
                if (jobName != null) {
                    Text(jobName, style = MaterialTheme.typography.labelSmall, color = Palette.current.textTertiary)
                }
            }
            Text(
                streak.toString(),
                style = MaterialTheme.typography.displaySmall,
                fontSize = if (compact) 32.sp else 53.sp,
                color = Palette.current.accent,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            when (DashboardCharts.streakNoteFor(streak, days.count { it.state == DashboardCharts.DayState.PRESENT })) {
                DashboardCharts.StreakNote.PROGRESS -> trf("%s يوم حضور متتابع", streak)
                DashboardCharts.StreakNote.BROKEN_CHAIN ->
                    tr("فيه يوم شغل فات من غير تسجيل — سجّله عشان السلسلة ترجع")
                DashboardCharts.StreakNote.NEW_START -> tr("ابدأ بسلسلة حضور جديدة")
            },
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.current.textPrimary
        )
        if (monthPresent > 0) {
            Text(
                trf("إجمالي حضور الشهر: %s يوم", monthPresent),
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.textSecondary
            )
        }
        if (days.isNotEmpty() && !compact) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                days.forEach { cell ->
                    // «نار متتالية برقم اليوم»: يوم الحضور بيتعلّم بنار فوق تاريخه في نفس الصف،
                    // مكان علامة الصح. الراحة والغياب وغير المسجّل رموزهم زي ما هي.
                    // الحضور في يوم شغل مجدول = نار، والحضور في يوم مش مجدول (زي الجمعة) = نقطة،
                    // عشان عدد النيرات يساوي رقم السلسلة بالظبط (السلسلة بتعد أيام الشغل المجدولة بس).
                    val present = cell.state == DashboardCharts.DayState.PRESENT
                    val flame = present && cell.scheduled
                    val extra = present && !cell.scheduled
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = when {
                                flame -> "\uD83D\uDD25"
                                extra -> "\u2022"
                                else -> DashboardCharts.symbolOf(cell.state)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = when {
                                flame -> Modifier.testTag("streak_flame")
                                extra -> Modifier.testTag("streak_extra_dot")
                                else -> Modifier
                            },
                            color = when (cell.state) {
                                DashboardCharts.DayState.PRESENT -> Palette.current.accent
                                DashboardCharts.DayState.ABSENT -> com.mindy.app.ui.theme.DangerRed
                                DashboardCharts.DayState.REST -> Palette.current.textSecondary
                                DashboardCharts.DayState.UNRECORDED -> Palette.current.textTertiary
                            }
                        )
                        Text(
                            java.time.LocalDate.ofEpochDay(cell.epochDay).dayOfMonth.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Palette.current.textTertiary,
                            modifier = if (flame) Modifier.testTag("streak_flame_day") else Modifier
                        )
                    }
                }
            }
            // الصف بيبقى مختصر لما أيام السلسلة أطول من الحد؛ وساعتها الرقم في السطر = عدد الخانات
            // المعروضة بالظبط (مش عدد النيرات)، عشان السطر يوصف الصف اللي قدام المستخدم.
            val streakDaysShown = days.count { it.state == DashboardCharts.DayState.PRESENT && it.scheduled }
            if (streak > streakDaysShown) {
                Text(
                    trf("بيعرض آخر %s يوم من السلسلة", days.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textTertiary
                )
            }
            // سطر أيام الشغل من نفس جدول الوظيفة اللي السلسلة بتعدّه؛ ما يظهرش لو الجدول مش مفعّل.
            if (workDaysLabel.isNotEmpty()) {
                Text(
                    trf("السلسلة بتعد أيام الشغل بس: %s", workDaysLabel),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textTertiary,
                    modifier = Modifier.testTag("streak_work_days_line")
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                tr("\uD83D\uDD25 حضور • – راحة مسجّلة • × غياب • · غير مسجّل"),
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.textTertiary
            )
        }

        Spacer(Modifier.height(10.dp))
        // الرقم ما بيتكسرش أبداً: في العرض الضيق بنعرض مراحل أقل بحجم أصغر
        // بدل ما «100» تتقسم «10» و«0» على سطرين.
        val levels = if (compact) StreakMilestones.levels.take(4) else StreakMilestones.levels
        val chipSize = if (compact) 28.dp else 34.dp
        Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)) {
            levels.forEach { level ->
                val done = reached != null && level <= reached
                Box(
                    modifier = Modifier
                        .size(chipSize)
                        .background(
                            if (done) Palette.current.accent else Palette.current.surfaceVariant,
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        level.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (done) Palette.current.background else Palette.current.textSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
        if (next != null && remaining != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                remainingDaysTextOf(remaining, next),
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.textSecondary
            )
        } else if (next == null) {
            Spacer(Modifier.height(6.dp))
            Text(
                tr("وصلت لآخر مستوى"),
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.accent
            )
        }
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clickable { onOpenCalendar() },
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                tr("عرض تقويم الحضور"),
                style = MaterialTheme.typography.labelLarge,
                color = Palette.current.accent
            )
        }
    }
}

/**
 * سطر الأيام الباقية على المستوى الجاي بصيغة العدد الصحيحة:
 * يوم واحد، يومين، 3–10 أيام، وأكتر من كده يوم.
 */
internal fun remainingDaysTextOf(remaining: Int, next: Int): String = when (remaining) {
    1 -> trf("فاضل يوم واحد على مستوى %s", next.toString())
    2 -> trf("فاضل يومين على مستوى %s", next.toString())
    in 3..10 -> trf("فاضل %s أيام على مستوى %s", remaining.toString(), next.toString())
    else -> trf("فاضل %s يوم على مستوى %s", remaining.toString(), next.toString())
}

/** أيام الحضور في الفترة بصيغة العدد: يوم واحد، يومين، 3–10 أيام، وأكتر من كده يوم. */
internal fun attendanceDaysTextOf(days: Int): String = when (days) {
    1 -> tr("يوم حضور واحد في الفترة")
    2 -> tr("يومين حضور في الفترة")
    in 3..10 -> trf("%s أيام حضور في الفترة", days.toString())
    else -> trf("%s يوم حضور في الفترة", days.toString())
}

/** ملخص الشغل والمرتب للوظيفة المعروضة: أيام الحضور والمتوقع الصافي. */
@Composable
fun WorkPaySummaryCard(
    jobName: String?,
    days: Int,
    payable: Double,
    currency: String,
    onOpenWork: () -> Unit
) {
    MindyCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(tr("الشغل والمرتب"), style = MaterialTheme.typography.titleSmall, color = Palette.current.accent)
                if (jobName != null) {
                    Text(jobName, style = MaterialTheme.typography.labelSmall, color = Palette.current.textTertiary)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    attendanceDaysTextOf(days),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.current.textSecondary
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    com.mindy.app.util.Money.format(payable, currency),
                    style = MaterialTheme.typography.titleMedium,
                    color = Palette.current.accent,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    tr("متوقع"),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textTertiary
                )
            }
        }
        Box(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clickable { onOpenWork() },
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                tr("صفحة الشغل"),
                style = MaterialTheme.typography.labelLarge,
                color = Palette.current.accent
            )
        }
    }
}
