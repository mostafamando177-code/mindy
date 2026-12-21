package com.mindy.app.ui.radar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.painterResource
import com.mindy.app.R
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.ProgressLine
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.i18n.trf
import com.mindy.app.ui.theme.DangerRed
import com.mindy.app.ui.theme.NumberStyle
import com.mindy.app.ui.theme.Palette
import com.mindy.app.ui.theme.SuccessGreen
import com.mindy.app.ui.theme.WarnAmber
import kotlin.math.cos
import kotlin.math.sin

/**
 * شاشة Life Radar: مؤشر توازن عام، رسم سداسي للمجالات الستة، بطاقات المجالات،
 * أفضل مجال وأكتر مجال محتاج اهتمام، مقارنة بالفترة السابقة، وتوصية واحدة عملية.
 * كل رقم جاي من [LifeRadarViewModel] اللي بيقرأ من الأنظمة الموجودة — مفيش أرقام ثابتة.
 */
@Composable
fun LifeRadarScreen(
    onBack: () -> Unit,
    onOpenRoute: (String) -> Unit = {},
    initialReport: Boolean = false
) {
    val viewModel: LifeRadarViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var detail by remember { mutableStateOf<AreaScore?>(null) }
    var customize by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf(initialReport) }
    var weights by remember { mutableStateOf(mapOf<String, Float>()) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .testTag("life_radar")
        ) {
            // رأس الصفحة
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(Palette.current.surfaceVariant, RoundedCornerShape(14.dp))
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.KeyboardArrowLeft,
                        contentDescription = tr("رجوع"),
                        tint = Palette.current.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        tr("رادار الحياة"),
                        style = MaterialTheme.typography.headlineSmall,
                        color = Palette.current.textPrimary
                    )
                    Text(
                        tr("صورة شاملة لتوازن حياتك"),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(Palette.current.surfaceVariant, RoundedCornerShape(14.dp))
                        .clickable { report = true },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        tr("تقرير"),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.accent
                    )
                }
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(Palette.current.surfaceVariant, RoundedCornerShape(14.dp))
                        .clickable { customize = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = tr("تخصيص"),
                        tint = Palette.current.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // اختيار الفترة
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RadarPeriod.entries.forEach { period ->
                    val selected = state.period == period
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                if (selected) Palette.current.accent.copy(alpha = 0.14f) else Palette.current.surfaceVariant,
                                RoundedCornerShape(10.dp)
                            )
                            .then(
                                if (selected) Modifier.border(
                                    1.dp,
                                    Palette.current.accent.copy(alpha = 0.55f),
                                    RoundedCornerShape(10.dp)
                                ) else Modifier
                            )
                            .clickable { viewModel.setPeriod(period) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = period.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) Palette.current.accent else Palette.current.textSecondary
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            val result = state.result
            if (result == null || state.loading) {
                MindyCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(R.drawable.ic_timer),
                            contentDescription = null,
                            tint = Palette.current.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            tr("بيتم حساب أرقامك…"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.current.textSecondary
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                return@Column
            }

            // مؤشر التوازن العام
            MindyCard(highlighted = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            tr("مؤشر توازن الحياة"),
                            style = MaterialTheme.typography.titleLarge,
                            color = Palette.current.textPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = result.overall?.let { LifeRadarEngine.levelOf(it) } ?: tr("لسه مفيش بيانات كفاية"),
                            style = MaterialTheme.typography.labelMedium,
                            color = Palette.current.accent
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = trf(
                                "محسوب من %s مجال فيهم بيانات",
                                result.scoredAreas.size.toString()
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = Palette.current.textSecondary
                        )
                        val delta = state.delta
                        if (delta != null && state.previousHasData) {
                            Spacer(Modifier.height(8.dp))
                            val up = delta >= 0
                            Row(
                                modifier = Modifier
                                    .background(
                                        (if (up) SuccessGreen else DangerRed).copy(alpha = 0.14f),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (up) "▲" else "▼",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (up) SuccessGreen else DangerRed
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (up) {
                                        trf("أعلى بـ%s نقطة من الفترة السابقة", Math.abs(delta).toString())
                                    } else {
                                        trf("أقل بـ%s نقطة من الفترة السابقة", Math.abs(delta).toString())
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (up) SuccessGreen else DangerRed
                                )
                            }
                        } else if (delta != null) {
                            // مفيش بيانات في الفترة السابقة: الفرق مش مقارنة حقيقية.
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = tr("مفيش بيانات للفترة السابقة"),
                                style = MaterialTheme.typography.labelSmall,
                                color = Palette.current.textTertiary
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    ScoreRing(score = result.overall ?: 0, enabled = result.overall != null)
                }
            }
            Spacer(Modifier.height(10.dp))

            // الرسم السداسي
            MindyCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        tr("خريطة المجالات"),
                        style = MaterialTheme.typography.titleLarge,
                        color = Palette.current.textPrimary
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        tr("من 100"),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textTertiary
                    )
                }
                Spacer(Modifier.height(8.dp))
                RadarChart(
                    areas = result.areas,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                )
            }
            // المجالات اللي مفيش بيانات كفاية ليها بتتقال بالاسم، بدل نقط فاضية على المحور.
            val missingAreas = result.areas.filter { !it.hasData }
            if (missingAreas.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = tr("مفيش بيانات كفاية لـ: ") + missingAreas.joinToString("، ") { it.area.title },
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textSecondary,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(10.dp))

            // أفضل مجال / أكتر مجال محتاج اهتمام
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                result.best?.let { best ->
                    HighlightCard(
                        modifier = Modifier.weight(1f),
                        title = tr("أفضل مجال"),
                        value = best.area.title,
                        score = best.score,
                        color = SuccessGreen
                    )
                }
                result.weakest?.let { weakest ->
                    HighlightCard(
                        modifier = Modifier.weight(1f),
                        title = tr("محتاج اهتمام"),
                        value = weakest.area.title,
                        score = weakest.score,
                        color = if (weakest.score < 40) DangerRed else WarnAmber
                    )
                }
            }
            if (result.best != null) Spacer(Modifier.height(10.dp))

            // كارت النصائح: اقتراحات عملية محسوبة من أرقام الرادار الحالية
            val tips = radarTips(result)
            if (tips.isNotEmpty()) {
                MindyCard {
                    Text(
                        tr("نصائح"),
                        style = MaterialTheme.typography.titleLarge,
                        color = Palette.current.accent
                    )
                    Spacer(Modifier.height(8.dp))
                    tips.forEach { tip ->
                        Row(verticalAlignment = Alignment.Top) {
                            Text("•", style = MaterialTheme.typography.bodyMedium, color = Palette.current.accent)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                tip.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Palette.current.textSecondary
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    val focusArea = tips.mapNotNull { it.areaId }.firstOrNull()
                    if (focusArea != null) {
                        Spacer(Modifier.height(2.dp))
                        androidx.compose.material3.Button(
                            onClick = { onOpenRoute(routeForRadarArea(focusArea)) },
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = Palette.current.accent,
                                contentColor = Palette.current.background
                            ),
                            modifier = Modifier.testTag("radar_tips_go")
                        ) { Text(tr("روح للقسم")) }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            // التوصية
            MindyCard {
                Text(
                    tr("توصية الفترة"),
                    style = MaterialTheme.typography.titleLarge,
                    color = Palette.current.textPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = result.suggestion,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.current.textSecondary
                )
            }
            Spacer(Modifier.height(10.dp))

            // بطاقات المجالات: بالترتيب اللي اختاره، ومن غير المخفي
            val orderedAreas = state.order.mapNotNull { id -> result.areas.firstOrNull { it.area.id == id } }
                .filter { !state.hidden.contains(it.area.id) }
            orderedAreas.forEach { area ->
                AreaCard(
                    area = area,
                    previousScore = state.previousAreas[area.area.id],
                    onClick = { detail = area }
                )
                Spacer(Modifier.height(10.dp))
            }

            val missingVisible = result.missingAreas.filter { !state.hidden.contains(it.area.id) }
            if (missingVisible.isNotEmpty()) {
                MindyCard {
                    Text(
                        tr("مجالات ناقصة بيانات"),
                        style = MaterialTheme.typography.titleMedium,
                        color = Palette.current.textPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = missingVisible.joinToString("، ") { it.area.title } +
                            " — " + tr("عدم تسجيل البيانات مش فشل، والمؤشر العام بيتحسب من المجالات اللي فيها بيانات بس."),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textSecondary
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }

        detail?.let { area ->
            AreaDetailSheet(area = area, onDismiss = { detail = null })
        }
        if (report) {
            RadarReportOverlay(
                state = state,
                onPeriod = { viewModel.setPeriod(it) },
                onClose = { report = false }
            )
        }
        if (customize) {
            RadarCustomizeSheet(
                weights = weights,
                order = state.order,
                hidden = state.hidden,
                onWeights = {
                    weights = it
                    viewModel.setWeights(it)
                },
                onMove = { id, delta -> viewModel.moveArea(id, delta) },
                onToggle = { id, visible -> viewModel.toggleArea(id, visible) },
                onDismiss = { customize = false }
            )
        }
    }
}

@Composable
private fun ScoreRing(score: Int, enabled: Boolean) {
    val color = when {
        !enabled -> Palette.current.textTertiary
        score >= 70 -> SuccessGreen
        score >= 40 -> Palette.current.accent
        else -> DangerRed
    }
    Box(modifier = Modifier.size(96.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 8.dp.toPx()
            val inset = stroke / 2f
            drawArc(
                color = Palette.current.surfaceStrong,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke)
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * (score.coerceIn(0, 100) / 100f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (enabled) score.toString() else "—",
                style = NumberStyle,
                color = color
            )
            Text(
                text = tr("من 100"),
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.textTertiary
            )
        }
    }
}

/**
 * رسم سداسي بيقرأ كويس حتى لو مجالين بس فيهم بيانات:
 * - الشبكة والمحاور والمسميات الستة موجودة دايماً.
 * - كل مجال فيه بيانات بيترسم له عمود ذهبي لنقطته + نقطة مليانة.
 * - المجال اللي مفيهوش بيانات بيترسم له محور متقطّع خافت ونقطة فاضية ومكتوب «—»،
 *   فالنقص بيبان مقصود مش شكل مكسور.
 * - المضلع الموصّل بيترسم بس لما ٣ مجالات على الأقل فيها بيانات.
 */
@Composable
private fun RadarChart(areas: List<AreaScore>, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.BoxWithConstraints(modifier = modifier) {
        val side = minOf(maxWidth, maxHeight)
        // مساحة المسميات حوالين الرسم: العرض 88dp (نصّه 44) والمسمّى بيتزح 30dp بعد نصف القطر،
        // فالحرف الأبعد بيفضل جوه الصندوق ومش بيتقص عند حافة الشاشة.
        val labelWidth = 88.dp
        val labelSpace = 78.dp
        val radius = (side / 2) - labelSpace
        val withData = areas.count { it.hasData }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val r = radius.toPx()
            val count = areas.size
            fun point(index: Int, fraction: Float): Offset {
                val angle = (-Math.PI / 2.0) + (2.0 * Math.PI * index / count)
                return Offset(
                    x = center.x + (r * fraction * cos(angle)).toFloat(),
                    y = center.y + (r * fraction * sin(angle)).toFloat()
                )
            }
            listOf(0.25f, 0.5f, 0.75f, 1f).forEach { fraction ->
                val path = Path()
                for (i in 0 until count) {
                    val p = point(i, fraction)
                    if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                }
                path.close()
                drawPath(
                    path = path,
                    color = Palette.current.textTertiary.copy(alpha = if (fraction == 1f) 0.34f else 0.13f),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
            areas.forEachIndexed { index, area ->
                if (area.hasData) {
                    drawLine(
                        color = Palette.current.textTertiary.copy(alpha = 0.18f),
                        start = center,
                        end = point(index, 1f),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                // المجال اللي مفيش بيانات ليه مالوش محور ولا نقطة: اسمه بيتكتب تحت الرسم.
            }
            if (withData >= 3) {
                val path = Path()
                var started = false
                areas.forEachIndexed { index, area ->
                    if (!area.hasData) return@forEachIndexed
                    val p = point(index, (area.score / 100f).coerceIn(0.08f, 1f))
                    if (!started) {
                        path.moveTo(p.x, p.y)
                        started = true
                    } else {
                        path.lineTo(p.x, p.y)
                    }
                }
                path.close()
                drawPath(path = path, color = Palette.current.accent.copy(alpha = 0.16f))
                drawPath(path = path, color = Palette.current.accent, style = Stroke(width = 2.dp.toPx()))
            }
            areas.forEachIndexed { index, area ->
                if (area.hasData) {
                    val fraction = (area.score / 100f).coerceIn(0.08f, 1f)
                    drawLine(
                        color = Palette.current.accent.copy(alpha = 0.55f),
                        start = center,
                        end = point(index, fraction),
                        strokeWidth = 2.dp.toPx()
                    )
                    drawCircle(
                        color = Palette.current.accent.copy(alpha = 0.18f),
                        radius = 8.dp.toPx(),
                        center = point(index, fraction)
                    )
                    drawCircle(
                        color = Palette.current.accent,
                        radius = 4.5.dp.toPx(),
                        center = point(index, fraction)
                    )
                }
            }
        }
        areas.forEachIndexed { index, area ->
            val angle = (-Math.PI / 2.0) + (2.0 * Math.PI * index / areas.size)
            val dx = ((radius + 30.dp).value * cos(angle)).toFloat().dp
            val dy = ((radius + 22.dp).value * sin(angle)).toFloat().dp
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(labelWidth)
                    .offset(x = dx - (labelWidth / 2), y = dy - 10.dp)
            ) {
                Text(
                    text = area.area.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (area.hasData) Palette.current.textSecondary else Palette.current.textTertiary,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
                Text(
                    text = if (area.hasData) area.score.toString() else "—",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (area.hasData) Palette.current.accent else Palette.current.textTertiary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun HighlightCard(
    modifier: Modifier,
    title: String,
    value: String,
    score: Int,
    color: Color
) {
    MindyCard(modifier = modifier, contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = Palette.current.textSecondary)
        Spacer(Modifier.height(4.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            color = Palette.current.textPrimary,
            maxLines = 2
        )
        Spacer(Modifier.height(6.dp))
        Text("$score/100", style = MaterialTheme.typography.labelMedium, color = color)
    }
}

@Composable
private fun AreaCard(area: AreaScore, previousScore: Int?, onClick: () -> Unit) {
    MindyCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    area.area.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Palette.current.textPrimary
                )
                Text(
                    area.area.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textSecondary
                )
            }
            if (area.hasData) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "${area.score}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = when {
                            area.score >= 70 -> SuccessGreen
                            area.score >= 40 -> Palette.current.accent
                            else -> DangerRed
                        }
                    )
                    Text(
                        LifeRadarEngine.levelOf(area.score),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textSecondary
                    )
                }
            } else {
                Text(
                    tr("ناقص بيانات"),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textTertiary
                )
            }
        }
        if (area.hasData) {
            Spacer(Modifier.height(8.dp))
            ProgressLine(
                fraction = area.score / 100f,
                color = when {
                    area.score >= 70 -> SuccessGreen
                    area.score >= 40 -> Palette.current.accent
                    else -> DangerRed
                },
                height = 6
            )
            if (area.facts.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    area.facts.first(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.current.textTertiary
                )
            }
            previousScore?.let {
                Spacer(Modifier.height(2.dp))
                val delta = area.score - it
                Text(
                    text = trf("الفترة السابقة: %s (%s)", it.toString(), if (delta >= 0) "+$delta" else "$delta"),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (delta >= 0) SuccessGreen else DangerRed
                )
            }
        }
    }
}

@Composable
private fun AreaDetailSheet(area: AreaScore, onDismiss: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Palette.current.background.copy(alpha = 0.66f))
            .clickable { onDismiss() },
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Palette.current.surface, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                .border(1.dp, Palette.current.cardBorder, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                .clickable(enabled = false) {}
                .padding(18.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(44.dp)
                    .height(4.dp)
                    .background(Palette.current.surfaceStrong, RoundedCornerShape(2.dp))
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        area.area.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Palette.current.textPrimary
                    )
                    Text(
                        area.area.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textSecondary
                    )
                }
                if (area.hasData) {
                    Text(
                        "${area.score}",
                        style = MaterialTheme.typography.headlineLarge,
                        color = Palette.current.accent
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            if (area.facts.isEmpty()) {
                Text(
                    tr("مفيش بيانات في الفترة دي."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.current.textSecondary
                )
            } else {
                area.facts.forEach { fact ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(5.dp)
                                .background(Palette.current.accent, CircleShape)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(fact, style = MaterialTheme.typography.bodyMedium, color = Palette.current.textPrimary)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Palette.current.accent.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    area.advice,
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.current.textSecondary
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .background(Palette.current.surfaceVariant, RoundedCornerShape(14.dp))
                    .clickable { onDismiss() },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(tr("تمام"), style = MaterialTheme.typography.labelLarge, color = Palette.current.textPrimary)
            }
        }
    }
}

/** تخصيص الأوزان: وزن كل مجال بيأثر على المؤشر العام بس. */
@Composable
private fun RadarCustomizeSheet(
    weights: Map<String, Float>,
    order: List<String>,
    hidden: Set<String>,
    onWeights: (Map<String, Float>) -> Unit,
    onMove: (String, Int) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var local by remember { mutableStateOf(weights) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Palette.current.background.copy(alpha = 0.66f))
            .clickable { onDismiss() },
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Palette.current.surface, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                .border(1.dp, Palette.current.cardBorder, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                .clickable(enabled = false) {}
                .padding(18.dp)
        ) {
            Text(
                tr("أهمية المجالات"),
                style = MaterialTheme.typography.headlineSmall,
                color = Palette.current.textPrimary
            )
            Text(
                tr("الوزن بيأثر على مؤشر التوازن العام بس، مش على درجة المجال نفسه."),
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.textSecondary
            )
            Spacer(Modifier.height(12.dp))
            Text(
                tr("الترتيب والإظهار"),
                style = MaterialTheme.typography.titleSmall,
                color = Palette.current.textPrimary,
                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
            )
            Text(
                tr("شيل المجالات اللي مش مستخدمها بالسهم، ورتّب كروتها بالسهمين."),
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.textSecondary
            )
            Spacer(Modifier.height(6.dp))
            order.mapNotNull { RadarArea.byId(it) }.forEachIndexed { index, area ->
                val isHidden = hidden.contains(area.id)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .background(
                                if (isHidden) Palette.current.surfaceVariant else Palette.current.accent.copy(alpha = 0.16f),
                                RoundedCornerShape(9.dp)
                            )
                            .clickable { onToggle(area.id, isHidden) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (isHidden) "+" else "✓",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isHidden) Palette.current.textSecondary else Palette.current.accent
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        area.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isHidden) Palette.current.textTertiary else Palette.current.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(Palette.current.surfaceVariant, RoundedCornerShape(8.dp))
                            .clickable(enabled = index > 0) { onMove(area.id, -1) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("▲", style = MaterialTheme.typography.labelSmall, color = if (index > 0) Palette.current.accent else Palette.current.textTertiary)
                    }
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(Palette.current.surfaceVariant, RoundedCornerShape(8.dp))
                            .clickable(enabled = index < order.lastIndex) { onMove(area.id, 1) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("▼", style = MaterialTheme.typography.labelSmall, color = if (index < order.lastIndex) Palette.current.accent else Palette.current.textTertiary)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                tr("أهمية المجالات"),
                style = MaterialTheme.typography.titleSmall,
                color = Palette.current.textPrimary
            )
            Spacer(Modifier.height(4.dp))
            RadarArea.entries.forEach { area ->
                val current = local[area.id] ?: 1f
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0.5f to tr("منخفض"), 1f to tr("عادي"), 2f to tr("مرتفع")).forEach { (value, label) ->
                            val selected = kotlin.math.abs(current - value) < 0.01f
                            Box(
                                modifier = Modifier
                                    .background(
                                        if (selected) Palette.current.accent.copy(alpha = 0.16f) else Palette.current.surfaceVariant,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable { local = local + (area.id to value) }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) Palette.current.accent else Palette.current.textSecondary
                                )
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        area.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = Palette.current.textPrimary
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .background(Palette.current.accent, RoundedCornerShape(14.dp))
                    .clickable {
                        onWeights(local)
                        onDismiss()
                    },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = Palette.current.background,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(tr("حفظ"), style = MaterialTheme.typography.labelLarge, color = Palette.current.background)
            }
        }
    }
}


/** تقرير المقارنة: الفترة الحالية مقابل الفترة اللي قبلها، لكل مجال، مع الفرق. */
@Composable
private fun RadarReportOverlay(
    state: RadarState,
    onPeriod: (RadarPeriod) -> Unit,
    onClose: () -> Unit
) {
    val result = state.result
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Palette.current.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(Palette.current.surfaceVariant, RoundedCornerShape(14.dp))
                        .clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.KeyboardArrowLeft,
                        contentDescription = tr("رجوع"),
                        tint = Palette.current.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(tr("تقرير المقارنة"), style = MaterialTheme.typography.headlineSmall, color = Palette.current.textPrimary)
                    Text(
                        tr("الفترة الحالية مقابل اللي قبلها"),
                        style = MaterialTheme.typography.labelSmall,
                        color = Palette.current.textSecondary
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RadarPeriod.entries.forEach { period ->
                    val selected = state.period == period
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                if (selected) Palette.current.accent.copy(alpha = 0.14f) else Palette.current.surfaceVariant,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { onPeriod(period) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            tr(period.label),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) Palette.current.accent else Palette.current.textSecondary
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (result == null) {
                Text(tr("بيتم الحساب…"), style = MaterialTheme.typography.bodyMedium, color = Palette.current.textSecondary)
            } else {
                MindyCard(highlighted = true) {
                    Text(tr("المؤشر العام"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            result.overall?.toString() ?: "—",
                            style = MaterialTheme.typography.displaySmall,
                            color = Palette.current.accent
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            tr("الفترة السابقة ") + (state.previousOverall?.toString() ?: "—"),
                            style = MaterialTheme.typography.labelSmall,
                            color = Palette.current.textSecondary
                        )
                        Spacer(Modifier.weight(1f))
                        state.delta?.let { delta ->
                            Text(
                                tr("الفرق ") + (if (delta > 0) "+" else "") + delta,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (delta >= 0) com.mindy.app.ui.theme.SuccessGreen else com.mindy.app.ui.theme.DangerRed
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                MindyCard {
                    Text(tr("مجال بمجال"), style = MaterialTheme.typography.titleMedium, color = Palette.current.textPrimary)
                    Spacer(Modifier.height(8.dp))
                    state.order.mapNotNull { id -> result.areas.firstOrNull { it.area.id == id } }.forEach { area ->
                        val previous = state.previousAreas[area.area.id]
                        val delta = if (previous != null && area.hasData) area.score - previous else null
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(area.area.title, style = MaterialTheme.typography.bodyMedium, color = Palette.current.textPrimary)
                                Text(
                                    if (area.hasData) LifeRadarEngine.levelOf(area.score) else tr("ناقص بيانات"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Palette.current.textTertiary
                                )
                            }
                            Text(
                                if (area.hasData) area.score.toString() else "—",
                                style = MaterialTheme.typography.titleSmall,
                                color = Palette.current.textPrimary
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                if (delta == null) "—" else (if (delta > 0) "+" else "") + delta,
                                style = MaterialTheme.typography.labelMedium,
                                color = when {
                                    delta == null -> Palette.current.textTertiary
                                    delta > 0 -> com.mindy.app.ui.theme.SuccessGreen
                                    delta < 0 -> com.mindy.app.ui.theme.DangerRed
                                    else -> Palette.current.textSecondary
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                MindyCard {
                    Text(tr("الخلاصة"), style = MaterialTheme.typography.titleMedium, color = Palette.current.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    val improved = result.scoredAreas.count { area ->
                        (state.previousAreas[area.area.id] ?: area.score) < area.score
                    }
                    val dropped = result.scoredAreas.count { area ->
                        (state.previousAreas[area.area.id] ?: area.score) > area.score
                    }
                    Text(
                        text = com.mindy.app.ui.i18n.trf(
                            "%s اتحسّن، %s نزل عن الفترة اللي قبلها. %s",
                            if (improved == 1) tr("مجال واحد") else trf("%s مجال", improved.toString()),
                            if (dropped == 0) tr("ومفيش مجال") else trf("و%s مجال", dropped.toString()),
                            result.suggestion
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.current.textSecondary
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/**
 * نصائح الرادار: حسابات ثابتة على أرقام الشاشة نفسها (بدون إنترنت وبدون ذكاء اصطناعي).
 * الترتيب بالأهم: أقل المجالات درجة الأول، وبعدها المجالات اللي ملهاش بيانات،
 * وبعدها سطر عام لو المؤشر الكلي أقل من 50، وفي الآخر تشجيع على أعلى مجال.
 * الحد الأقصى ٤ نصائح، ومفيش مجال بيتكرر مرتين.
 */
internal data class RadarTip(val text: String, val areaId: String?)

/** نصائح المجالات الضعيفة — دالة مش خريطة ثابتة عشان تتبدل مع اللغة فورًا. */
private fun lowAreaTips(): Map<String, String> = mapOf(
    "work" to tr("حدد مهمتين بس للنهاردة وخلّصهم قبل أي حاجة."),
    "money" to tr("سجّل كل مصروف النهاردة، وشوف أكبر بند وقلّله."),
    "habits" to tr("اختار عادة واحدة والتزم بيها بكرة، مش خمسة."),
    "time" to tr("حدد موعد ثابت للمهام الصعبة بدل ما تسيبها للآخر."),
    "goals" to tr("اكتب هدف واحد بموعد، وبعدها هيتحسب هنا."),
    "learning" to tr("شغّل جلسة تركيز اسمها «تعلّم» أو اكتب ملاحظة، عشان يتحسب.")
)

/** نصيحة المجال اللي لسه من غير بيانات: الخطوة العملية اللي تسجّله. */
private fun noDataTips(): Map<String, String> = mapOf(
    "work" to tr("أضف مهمة وخلّصها، عشان مجال العمل يتحسب."),
    "money" to tr("سجّل مصروف أو دخل، عشان مجال المال يتحسب."),
    "goals" to tr("أضف هدف بموعد، عشان مجال الأهداف يتحسب."),
    "habits" to tr("أضف عادة وسجّلها، عشان مجال العادات يتحسب."),
    "learning" to tr("شغّل جلسة تركيز اسمها «تعلّم» أو اكتب ملاحظة، عشان يتحسب."),
    "time" to tr("شغّل جلسة تركيز أو سجّل يوم شغل، عشان مجال الوقت يتحسب.")
)

/** القسم اللي بيتفتح من زرار «روح للقسم» لكل مجال. */
internal fun routeForRadarArea(areaId: String): String = when (areaId) {
    "work" -> com.mindy.app.ui.nav.Routes.TASKS
    "money" -> com.mindy.app.ui.nav.Routes.FINANCE
    "goals" -> com.mindy.app.ui.nav.Routes.GOALS
    "habits" -> com.mindy.app.ui.nav.Routes.HABITS
    else -> com.mindy.app.ui.nav.Routes.TIME
}

internal fun radarTips(result: RadarResult): List<RadarTip> {
    val tips = mutableListOf<RadarTip>()
    val usedAreas = mutableSetOf<String>()

    fun add(text: String, areaId: String?) {
        if (areaId != null && !usedAreas.add(areaId)) return
        if (tips.size >= 4) return
        tips.add(RadarTip(text, areaId))
    }

    // 1) المجالات الضعيفة، الأقل درجة الأول.
    result.areas
        .filter { it.hasData && it.score < 40 }
        .sortedBy { it.score }
        .forEach { area ->
            val text = lowAreaTips()[area.area.id] ?: return@forEach
            add(text, area.area.id)
        }

    // 2) أعلى مجال: تشجيع — أولوية أعلى من التذكير بأقسام ناقصة.
    result.best?.let { best ->
        add(trf("%s عندك %s — كمّل بنفس الروتين.", best.area.title, best.score.toString()), best.area.id)
    }

    // 3) مجالات ملهاش بيانات: المطلوب تسجيل حاجة عشان تتحسب.
    result.areas
        .filter { !it.hasData }
        .forEach { area ->
            val text = noDataTips()[area.area.id] ?: trf("سجّل حاجة في %s عشان يتحسب.", area.area.title)
            add(text, area.area.id)
        }

    // 4) المؤشر الكلي أقل من 50: سطر عام قصير.
    val overall = result.overall
    if (overall != null && overall < 50) {
        add(trf("المؤشر العام %s من 100 — ابدأ بمجال واحد النهاردة.", overall.toString()), null)
    }

    return tips
}
