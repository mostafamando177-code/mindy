package com.mindy.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.mindy.app.data.prefs.AppSettings
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.MindyChip
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.theme.Palette

/**
 * «مواعيد التنبيهات»: كل مواعيد التذكيرات القابلة للتعديل في مكان واحد.
 * تنبيها الشغل يُضبطان من هنا (قبل الشغل بعدد دقائق، وفي الميعاد نفسه)،
 * ويُحفظ الاختيار محليًا ويُعاد ضبط المنبّهات فورًا.
 */
@Composable
fun ReminderTimesSection(
    settings: AppSettings,
    onWorkAlertBefore: (Boolean) -> Unit,
    onWorkAlertAtStart: (Boolean) -> Unit,
    onWorkAlertLead: (Int) -> Unit
) {
    MindyCard(modifier = Modifier.testTag("reminder_times")) {
        Text(
            tr("مواعيد التنبيهات"),
            style = MaterialTheme.typography.titleMedium,
            color = Palette.current.accent
        )
        Spacer(Modifier.height(4.dp))
        Text(
            tr("اضبط مواعيد التنبيهات زي ما تحب. التغيير بيتحفظ على جهازك وبيسري على المنبّهات فورًا."),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.current.textSecondary
        )
        Spacer(Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(tr("تنبيه في ميعاد الشغل"), style = MaterialTheme.typography.bodyMedium, color = Palette.current.textPrimary)
                Text(tr("يظهر في نفس دقيقة بداية الشغل"), style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary)
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = settings.workAlertAtStart,
                onCheckedChange = onWorkAlertAtStart,
                colors = SwitchDefaults.colors(checkedThumbColor = Palette.current.background, checkedTrackColor = Palette.current.accent),
                modifier = Modifier.testTag("work_alert_at_switch")
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(tr("تنبيه قبل الشغل"), style = MaterialTheme.typography.bodyMedium, color = Palette.current.textPrimary)
                Text(tr("يظهر قبل بداية الشغل بالوقت اللي تختاره"), style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary)
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = settings.workAlertBefore,
                onCheckedChange = onWorkAlertBefore,
                colors = SwitchDefaults.colors(checkedThumbColor = Palette.current.background, checkedTrackColor = Palette.current.accent),
                modifier = Modifier.testTag("work_alert_before_switch")
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(tr("قبل الشغل بـ"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15, 30, 45, 60).forEach { minutes ->
                MindyChip(
                    text = "$minutes ${tr("دقيقة")}",
                    selected = settings.workAlertLeadMinutes == minutes,
                    modifier = Modifier.testTag("work_alert_lead_$minutes")
                ) { onWorkAlertLead(minutes) }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            tr("ميعاد بداية الشغل نفسه بيتظبط من صفحة الشغل. التنبيهان بيتبعوا الميعاد ده تلقائيًا."),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.current.textSecondary
        )
    }
}
