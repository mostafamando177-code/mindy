package com.mindy.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mindy.app.ui.theme.Palette
import com.mindy.app.ui.i18n.tr

/** مخطط دائري (Donut) لتوزيع النسب مع مفتاح ألوان. */
@Composable
fun DonutChart(
    slices: List<Pair<String, Double>>,
    colors: List<Color>,
    modifier: Modifier = Modifier,
    centerLabel: String = "",
    centerValue: String = ""
) {
    val total = slices.sumOf { it.second }
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(132.dp)) {
                val stroke = 22.dp.toPx()
                val inset = stroke / 2f
                val arcSize = Size(size.width - stroke, size.height - stroke)
                if (total <= 0.0) {
                    drawArc(
                        color = Palette.current.surfaceVariant,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Butt)
                    )
                } else {
                    var start = -90f
                    slices.forEachIndexed { index, slice ->
                        val sweep = ((slice.second / total) * 360.0).toFloat()
                        drawArc(
                            color = colors[index % colors.size],
                            startAngle = start,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Butt)
                        )
                        start += sweep
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (centerValue.isNotBlank()) {
                    Text(
                        centerValue,
                        style = MaterialTheme.typography.titleSmall,
                        color = Palette.current.accent
                    )
                }
                if (centerLabel.isNotBlank()) {
                    Text(
                        centerLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textTertiary
                    )
                }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            slices.take(6).forEachIndexed { index, slice ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(colors[index % colors.size], RoundedCornerShape(3.dp))
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = slice.first +
                            " • " +
                            (if (total > 0) "${((slice.second / total) * 100).toInt()}%" else "0%"),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/** مخطط أعمدة بسيط: كل عمود بارتفاع نسبي مع تسمية أسفله. */
@Composable
fun ColumnChart(
    bars: List<Pair<String, Double>>,
    modifier: Modifier = Modifier,
    barColor: Color = Palette.current.accent,
    height: Int = 130
) {
    val maxValue = bars.maxOfOrNull { it.second } ?: 0.0
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        bars.forEach { bar ->
            val fraction = if (maxValue <= 0.0) 0f else (bar.second / maxValue).toFloat()
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Text(
                    text = if (bar.second > 0) bar.second.toInt().toString() else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textTertiary,
                    maxLines = 1
                )
                Spacer(Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.62f)
                        .height((fraction * (height - 40)).dp.coerceAtLeast(2.dp))
                        .background(if (bar.second > 0) barColor else Palette.current.surfaceVariant, RoundedCornerShape(4.dp))
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = bar.first,
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textSecondary,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/** مخطط خطي/مساحي لقيم متتالية (يُستخدم لاتجاه الإنفاق اليومي). */
@Composable
fun AreaChart(
    values: List<Double>,
    modifier: Modifier = Modifier,
    lineColor: Color = Palette.current.accent
) {
    if (values.isEmpty()) {
        Box(modifier = modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
            Text(tr("لا توجد بيانات"), style = MaterialTheme.typography.labelSmall, color = Palette.current.textTertiary)
        }
        return
    }
    val maxValue = values.maxOrNull() ?: 0.0
    Canvas(modifier = modifier.fillMaxWidth().height(120.dp)) {
        val maxY = if (maxValue <= 0.0) 1.0 else maxValue
        val stepX = if (values.size <= 1) size.width else size.width / (values.size - 1)
        val points = values.mapIndexed { index, value ->
            Offset(
                x = index * stepX,
                y = (size.height - (value / maxY * size.height * 0.92)).toFloat()
            )
        }
        // خطوط شبكية أفقية
        for (i in 0..3) {
            val y = size.height * i / 3f
            drawLine(
                color = Palette.current.surfaceVariant,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1f
            )
        }
        if (points.size == 1) {
            drawCircle(color = lineColor, radius = 4f, center = points.first())
        } else {
            for (i in 1 until points.size) {
                drawLine(
                    color = lineColor,
                    start = points[i - 1],
                    end = points[i],
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
            }
            points.forEach { drawCircle(color = lineColor, radius = 3.5f, center = it) }
        }
    }
}

@Composable
fun ChartCardTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
}
