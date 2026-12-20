package com.mindy.app.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.theme.MindyTheme
import com.mindy.app.ui.theme.MindyThemeConfig
import com.mindy.app.ui.theme.Palette
import com.mindy.app.ui.i18n.tr

/**
 * إعدادات نسخة ويدجت واحدة: العناصر الظاهرة ولون الأرقام.
 * بتتنادى من شاشة إضافة الودجت (Android configure) ومن قسم «Smart Widgets» في الإعدادات.
 */
class WidgetConfigActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // الافتراضي إلغاء لحد ما المستخدم يحفظ.
        setResult(RESULT_CANCELED)
        setContent {
            MindyTheme(config = MindyThemeConfig(language = "AR")) {
                WidgetConfigScreen(
                    widgetId = widgetId,
                    onSave = { settings ->
                        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                            WidgetPrefs.save(this, widgetId, settings)
                            MindyWidgetProvider.refresh(this)
                        }
                        setResult(
                            RESULT_OK,
                            Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                        )
                        finish()
                    },
                    onCancel = { finish() }
                )
            }
        }
    }
}

@Composable
internal fun WidgetConfigScreen(
    widgetId: Int,
    onSave: (WidgetSettings) -> Unit,
    onCancel: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var draft by remember { mutableStateOf(WidgetPrefs.load(context, widgetId)) }
    val backgrounds = listOf(
        0 to "افتراضي",
        1 to "غامق",
        2 to "رمادي"
    )
    val fontScales = listOf(0.9f to "صغير", 1f to "عادي", 1.15f to "كبير")
    val accents = listOf(
        0xFFD4AF37.toInt() to "ذهبي",
        0xFFF5F5F5.toInt() to "أبيض",
        0xFF4ADE80.toInt() to "أخضر"
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Palette.current.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(tr("إعدادات الودجت"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
        Spacer(Modifier.height(4.dp))
        Text(
            tr("اختار اللي يظهر في الودجت ولون الأرقام. الإعدادات دي للنسخة دي بس."),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.current.textSecondary
        )
        Spacer(Modifier.height(12.dp))
        MindyCard {
            ToggleRow(tr("المهام"), draft.showTasks) { draft = draft.copy(showTasks = it) }
            ToggleRow(tr("المال"), draft.showMoney) { draft = draft.copy(showMoney = it) }
            ToggleRow(tr("العادات"), draft.showHabits) { draft = draft.copy(showHabits = it) }
            ToggleRow(tr("التقرير المختصر"), draft.showReport) { draft = draft.copy(showReport = it) }
            ToggleRow(tr("أقرب موعد"), draft.showNext) { draft = draft.copy(showNext = it) }
            ToggleRow(tr("شعار MINDY"), draft.showWordmark) { draft = draft.copy(showWordmark = it) }
            ToggleRow(tr("عنوان التقرير"), draft.showReportTitle) { draft = draft.copy(showReportTitle = it) }
        }
        Spacer(Modifier.height(12.dp))
        MindyCard {
            Text(tr("لون الأرقام"), style = MaterialTheme.typography.labelLarge, color = Palette.current.textSecondary)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                accents.forEach { (color, name) ->
                    val selected = draft.accentColor == color
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .background(Color(color), CircleShape)
                            .clickable { draft = draft.copy(accentColor = color) }
                            .testTag("widget_accent_$name"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) Text("✓", color = Palette.current.background)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        MindyCard {
            Text(tr("الخلفية"), style = MaterialTheme.typography.labelLarge, color = Palette.current.textSecondary)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                backgrounds.forEach { (style, name) ->
                    val selected = draft.backgroundStyle == style
                    Box(
                        modifier = Modifier
                            .background(
                                if (selected) Palette.current.accent else Palette.current.surfaceVariant,
                                androidx.compose.foundation.shape.RoundedCornerShape(10.dp)
                            )
                            .clickable { draft = draft.copy(backgroundStyle = style) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("widget_bg_$name")
                    ) {
                        Text(
                            name,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) Palette.current.background else Palette.current.textSecondary
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(tr("الشفافية"), style = MaterialTheme.typography.labelLarge, color = Palette.current.textSecondary)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(255 to "كامل", 235 to "خفيف", 210 to "شفاف").forEach { (alpha, name) ->
                    val selected = draft.backgroundAlpha == alpha
                    Box(
                        modifier = Modifier
                            .background(
                                if (selected) Palette.current.accent else Palette.current.surfaceVariant,
                                androidx.compose.foundation.shape.RoundedCornerShape(10.dp)
                            )
                            .clickable { draft = draft.copy(backgroundAlpha = alpha) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("widget_alpha_$name")
                    ) {
                        Text(
                            name,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) Palette.current.background else Palette.current.textSecondary
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(tr("حجم الخط"), style = MaterialTheme.typography.labelLarge, color = Palette.current.textSecondary)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                fontScales.forEach { (scale, name) ->
                    val selected = kotlin.math.abs(draft.fontScale - scale) < 0.01f
                    Box(
                        modifier = Modifier
                            .background(
                                if (selected) Palette.current.accent else Palette.current.surfaceVariant,
                                androidx.compose.foundation.shape.RoundedCornerShape(10.dp)
                            )
                            .clickable { draft = draft.copy(fontScale = scale) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("widget_font_$name")
                    ) {
                        Text(
                            name,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) Palette.current.background else Palette.current.textSecondary
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        MindyCard {
            Spacer(Modifier.height(14.dp))
            Text(tr("ترتيب العناصر"), style = MaterialTheme.typography.labelLarge, color = Palette.current.textSecondary)
            Spacer(Modifier.height(4.dp))
            Text(
                tr("استخدم ▲ و▼ لتغيير ترتيب البلوكات جوه الودجت."),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.current.textTertiary
            )
            Spacer(Modifier.height(4.dp))
            val orderKeys = com.mindy.app.widget.MindyWidgetProvider.resolveOrder(
                com.mindy.app.widget.WidgetSize.LARGE, draft.elementOrder
            )
            val orderNames = mapOf(
                "stats" to "الأرقام",
                "report" to "التقرير المختصر",
                "next" to "أقرب موعد"
            )
            orderKeys.forEachIndexed { index, key ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        orderNames[key] ?: key,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.current.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            if (index > 0) {
                                val list = orderKeys.toMutableList()
                                val prev = list[index - 1]
                                list[index - 1] = list[index]
                                list[index] = prev
                                draft = draft.copy(elementOrder = list.joinToString(","))
                            }
                        },
                        modifier = Modifier.testTag("widget_order_up_$key")
                    ) { Text("▲", color = Palette.current.accent) }
                    TextButton(
                        onClick = {
                            if (index < orderKeys.size - 1) {
                                val list = orderKeys.toMutableList()
                                val nextItem = list[index + 1]
                                list[index + 1] = list[index]
                                list[index] = nextItem
                                draft = draft.copy(elementOrder = list.joinToString(","))
                            }
                        },
                        modifier = Modifier.testTag("widget_order_down_$key")
                    ) { Text("▼", color = Palette.current.accent) }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onCancel) { Text(tr("إلغاء"), color = Palette.current.textSecondary) }
            TextButton(
                onClick = { onSave(draft) },
                modifier = Modifier.testTag("widget_config_save")
            ) { Text(tr("حفظ"), color = Palette.current.accent) }
        }
        TextButton(
            onClick = { draft = WidgetSettings() },
            modifier = Modifier.testTag("widget_config_reset")
        ) { Text(tr("استعادة التصميم الافتراضي"), color = Palette.current.textSecondary) }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Palette.current.textPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
