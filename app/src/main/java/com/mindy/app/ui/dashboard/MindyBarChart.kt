package com.mindy.app.ui.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mindy.app.ui.theme.Palette
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/** عمود واحد في الرسم: تسمية قصيرة تحت المحور وقيمة. */
data class ChartBar(val label: String, val value: Double)

/**
 * رسم أعمدة بالشكل المعتمد: خط صفر ثابت، خطوط شبكة متقطعة عند النص وثلثي النص،
 * أعمدة عريضة بحواف مدوّرة، تسميات تحت المحور، والضغط بيختار العمود الأقرب للمس.
 * الأعمدة بتترسم من اليمين لليسار لأن الواجهة عربية.
 */
@Composable
fun MindyBarChart(
    bars: List<ChartBar>,
    barColor: Color,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    plotHeight: Dp = 120.dp,
    axisWidth: Dp = 38.dp,
    axisFormatter: (Double) -> String = ::defaultAxisLabel,
    /** في العرض الضيق بنشيل محور الأرقام: بيبقى ضيق ومش مقروء، والقيمة بتظهر عند الضغط. */
    showAxis: Boolean = true
) {
    if (bars.isEmpty()) return
    val top = axisCeiling(bars.maxOf { it.value })
    val grid = Palette.current.textTertiary.copy(alpha = 0.35f)
    val zero = Palette.current.textTertiary.copy(alpha = 0.7f)
    val maxLabels = 7
    val spoken = bars.joinToString("، ") { "${it.label}: ${axisFormatter(it.value)}" }

    Row(modifier = modifier.fillMaxWidth()) {
        // محور القيم على اليمين زي الفريمات (أول عنصر في صف RTL).
        // في العرض الضيق بيتشال خالص بدل ما يتزنق.
        if (showAxis) {
            Column(
                modifier = Modifier
                    .width(axisWidth * androidx.compose.ui.platform.LocalDensity.current.fontScale)
                    .height(plotHeight),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.Start
            ) {
                Text(axisFormatter(top), style = MaterialTheme.typography.labelSmall, color = Palette.current.textTertiary)
                Text(axisFormatter(top / 2), style = MaterialTheme.typography.labelSmall, color = Palette.current.textTertiary)
                Text(axisFormatter(0.0), style = MaterialTheme.typography.labelSmall, color = Palette.current.textTertiary)
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(plotHeight)
                    .semantics { contentDescription = spoken }
                    .pointerInput(bars) {
                        detectTapGestures { offset ->
                            val slot = size.width.toFloat() / bars.size
                            if (slot <= 0f) return@detectTapGestures
                            val index = ((size.width - offset.x) / slot).toInt().coerceIn(0, bars.size - 1)
                            onSelect(index)
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val slot = w / bars.size
                val barWidth = minOf(20.dp.toPx(), slot * 0.62f)
                val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))
                listOf(0f, 0.5f).forEach { fraction ->
                    val y = h * fraction
                    drawLine(
                        color = grid,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dash
                    )
                }
                drawLine(color = zero, start = Offset(0f, h), end = Offset(w, h), strokeWidth = 1.dp.toPx())
                bars.forEachIndexed { index, bar ->
                    if (bar.value <= 0.0) return@forEachIndexed
                    val fraction = (bar.value / top).toFloat().coerceIn(0f, 1f)
                    val height = (h * fraction).coerceAtLeast(3.dp.toPx())
                    val centerX = w - (index + 0.5f) * slot
                    drawRoundRect(
                        color = if (index == selectedIndex) barColor else barColor.copy(alpha = 0.72f),
                        topLeft = Offset(centerX - barWidth / 2f, h - height),
                        size = Size(barWidth, height),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }
            Box(Modifier.height(4.dp))
            // التسميات بتتقسم على مجموعات: كل تسمية بتاخد عرض خطوتها، فمفيش قص ولا تكرار.
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                // عرض التسمية بيكبر مع تكبير الخط، وإلا "31" بتتقص في وضع 130%.
                val minLabel = 34.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale
                val fits = (maxWidth / minLabel).toInt().coerceIn(2, maxLabels)
                val step = ceil(bars.size.toDouble() / fits.toDouble()).toInt().coerceAtLeast(1)
                // أقل عرض بياخده أي label بعدد خانات المحور، عشان الرقم ما يتقصش عند 130% و150%.
                val slotWidth = maxWidth / bars.size
                val minSlots = ceil(minLabel / slotWidth).toInt().coerceAtLeast(1)
                Row(modifier = Modifier.fillMaxWidth()) {
                    var index = 0
                    while (index < bars.size) {
                        val span = minOf(step, bars.size - index)
                        val isFirst = index == 0
                        val isLast = index + span >= bars.size
                        // الطرفين بياخدوا مساحة كفاية للرقم، والداخليين بيفضلوا بعرض الخطوة.
                        val weight = if (isFirst || isLast) maxOf(span, minSlots) else span
                        Text(
                            text = bars[index].label,
                            modifier = Modifier.weight(weight.toFloat()),
                            style = MaterialTheme.typography.labelSmall,
                            color = Palette.current.textTertiary,
                            textAlign = when {
                                isFirst -> TextAlign.Start
                                isLast -> TextAlign.End
                                else -> TextAlign.Center
                            },
                            maxLines = 1,
                            softWrap = false
                        )
                        index += step
                    }
                }
            }
        }
    }
}

/** أعلى قيمة على المحور: رقم مستدير أكبر من أو يساوي أكبر عمود. */
internal fun axisCeiling(max: Double): Double {
    if (max <= 0.0) return 10.0
    val exponent = floor(log10(max)).toInt()
    val base = 10.0.pow(exponent)
    val scaled = max / base
    val step = listOf(1.0, 2.0, 2.5, 5.0, 10.0).firstOrNull { scaled <= it } ?: 10.0
    return step * base
}

internal fun defaultAxisLabel(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString() else String.format("%.1f", value)
