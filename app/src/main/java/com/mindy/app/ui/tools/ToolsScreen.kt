package com.mindy.app.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindy.app.tools.Calculator
import com.mindy.app.tools.PercentTools
import com.mindy.app.tools.TimeTools
import com.mindy.app.tools.UnitConverter
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.MindyChip
import com.mindy.app.ui.components.MindyScaffold
import com.mindy.app.ui.components.MindyTextField
import com.mindy.app.ui.theme.Palette
import com.mindy.app.ui.i18n.tr

private enum class ToolTab(val label: String) {
    CALCULATOR(tr("آلة حاسبة")),
    CONVERTER(tr("محول وحدات")),
    PERCENT(tr("النسب")),
    TIME(tr("حساب الوقت"))
}

@Composable
fun ToolsScreen() {
    var tab by remember { mutableStateOf(ToolTab.CALCULATOR) }
    MindyScaffold(title = tr("الأدوات"), subtitle = tr("كل الأدوات تعمل بدون إنترنت")) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(ToolTab.values().toList()) { item ->
                    MindyChip(item.label, tab == item) { tab = item }
                }
            }
            Spacer(Modifier.height(12.dp))
            when (tab) {
                ToolTab.CALCULATOR -> CalculatorTool()
                ToolTab.CONVERTER -> ConverterTool()
                ToolTab.PERCENT -> PercentTool()
                ToolTab.TIME -> TimeTool()
            }
        }
    }
}

@Composable
private fun CalculatorTool() {
    var expression by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("") }

    val keys = listOf(
        listOf("C", "(", ")", "÷"),
        listOf("7", "8", "9", "×"),
        listOf("4", "5", "6", "−"),
        listOf("1", "2", "3", "+"),
        listOf("0", ".", "%", "=")
    )

    Column(Modifier.padding(16.dp)) {
        MindyCard(highlighted = true) {
            Text(
                text = expression.ifBlank { "0" },
                style = MaterialTheme.typography.headlineMedium,
                color = Palette.current.textPrimary,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (result.isBlank()) " " else "= $result",
                style = MaterialTheme.typography.titleMedium,
                color = Palette.current.accent,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(12.dp))
        keys.forEach { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { key ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .background(
                                if (key == "=") Palette.current.accent else Palette.current.surfaceVariant,
                                RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                when (key) {
                                    "C" -> { expression = ""; result = "" }
                                    "=" -> {
                                        val value = Calculator.evaluate(expression)
                                        result = if (value == null) tr("خطأ في التعبير") else Calculator.format(value)
                                    }
                                    "÷" -> expression += "/"
                                    "×" -> expression += "*"
                                    "−" -> expression += "-"
                                    else -> expression += key
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            key,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (key == "=") Palette.current.background else Palette.current.textPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConverterTool() {
    var categoryIndex by remember { mutableStateOf(0) }
    val category = UnitConverter.categories[categoryIndex]
    var fromUnit by remember { mutableStateOf(category.units.first().label) }
    var toUnit by remember {
        mutableStateOf(category.units.getOrNull(1)?.label ?: category.units.first().label)
    }
    var input by remember { mutableStateOf("1") }

    val value = input.toDoubleOrNull()
    val converted = if (value == null) null else UnitConverter.convert(category.name, value, fromUnit, toUnit)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(UnitConverter.categories.size) { index ->
                MindyChip(UnitConverter.categories[index].name, categoryIndex == index) {
                    categoryIndex = index
                    fromUnit = UnitConverter.categories[index].units.first().label
                    toUnit = UnitConverter.categories[index].units.getOrNull(1)?.label
                        ?: UnitConverter.categories[index].units.first().label
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        MindyTextField(input, { input = it }, tr("القيمة"), keyboardType = KeyboardType.Decimal)
        Spacer(Modifier.height(10.dp))
        Text(tr("من"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(category.units) { unit ->
                MindyChip(unit.label, fromUnit == unit.label) { fromUnit = unit.label }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(tr("إلى"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(category.units) { unit ->
                MindyChip(unit.label, toUnit == unit.label) { toUnit = unit.label }
            }
        }
        Spacer(Modifier.height(16.dp))
        MindyCard(highlighted = true) {
            Text(tr("النتيجة"), style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary)
            Text(
                converted?.let { Calculator.format(it) } ?: "—",
                style = MaterialTheme.typography.headlineSmall,
                color = Palette.current.accent
            )
        }
    }
}

@Composable
private fun PercentTool() {
    var mode by remember { mutableStateOf(0) }
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }

    val a = first.toDoubleOrNull()
    val b = second.toDoubleOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(3) { index ->
                val label = when (index) {
                    0 -> tr("نسبة من قيمة")
                    1 -> tr("كم بالمئة")
                    else -> tr("تغير النسبة")
                }
                MindyChip(label, mode == index) { mode = index }
            }
        }
        Spacer(Modifier.height(14.dp))
        when (mode) {
            0 -> {
                MindyTextField(first, { first = it }, tr("النسبة %"), keyboardType = KeyboardType.Decimal)
                Spacer(Modifier.height(10.dp))
                MindyTextField(second, { second = it }, tr("القيمة"), keyboardType = KeyboardType.Decimal)
                Spacer(Modifier.height(16.dp))
                ResultCard(
                    if (a != null && b != null) Calculator.format(PercentTools.percentOf(a, b)) else "—"
                )
            }
            1 -> {
                MindyTextField(first, { first = it }, tr("الجزء"), keyboardType = KeyboardType.Decimal)
                Spacer(Modifier.height(10.dp))
                MindyTextField(second, { second = it }, tr("الكل"), keyboardType = KeyboardType.Decimal)
                Spacer(Modifier.height(16.dp))
                val value = if (a != null && b != null) PercentTools.ratio(a, b) else null
                ResultCard(value?.let { "${Calculator.format(it)} %" } ?: "—")
            }
            else -> {
                MindyTextField(first, { first = it }, tr("القيمة القديمة"), keyboardType = KeyboardType.Decimal)
                Spacer(Modifier.height(10.dp))
                MindyTextField(second, { second = it }, tr("القيمة الجديدة"), keyboardType = KeyboardType.Decimal)
                Spacer(Modifier.height(16.dp))
                val value = if (a != null && b != null) PercentTools.change(a, b) else null
                ResultCard(value?.let { "${Calculator.format(it)} %" } ?: "—")
            }
        }
    }
}

@Composable
private fun ResultCard(value: String) {
    MindyCard(highlighted = true) {
        Text(tr("النتيجة"), style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary)
        Text(value, style = MaterialTheme.typography.headlineSmall, color = Palette.current.accent)
    }
}

@Composable
private fun TimeTool() {
    var h1 by remember { mutableStateOf("0") }
    var m1 by remember { mutableStateOf("0") }
    var s1 by remember { mutableStateOf("0") }
    var h2 by remember { mutableStateOf("0") }
    var m2 by remember { mutableStateOf("0") }
    var s2 by remember { mutableStateOf("0") }
    var addMode by remember { mutableStateOf(true) }

    val first = TimeTools.toSeconds(h1.toIntOrNull() ?: 0, m1.toIntOrNull() ?: 0, s1.toIntOrNull() ?: 0)
    val second = TimeTools.toSeconds(h2.toIntOrNull() ?: 0, m2.toIntOrNull() ?: 0, s2.toIntOrNull() ?: 0)
    val total = if (addMode) TimeTools.add(first, second) else TimeTools.subtract(first, second)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MindyChip(tr("جمع"), addMode) { addMode = true }
            MindyChip(tr("طرح"), !addMode) { addMode = false }
        }
        Spacer(Modifier.height(12.dp))
        Text(tr("المدة الأولى"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MindyTextField(h1, { h1 = it }, tr("ساعة"), modifier = Modifier.weight(1f), keyboardType = KeyboardType.Number)
            MindyTextField(m1, { m1 = it }, tr("دقيقة"), modifier = Modifier.weight(1f), keyboardType = KeyboardType.Number)
            MindyTextField(s1, { s1 = it }, tr("ثانية"), modifier = Modifier.weight(1f), keyboardType = KeyboardType.Number)
        }
        Spacer(Modifier.height(12.dp))
        Text(tr("المدة الثانية"), style = MaterialTheme.typography.labelMedium, color = Palette.current.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MindyTextField(h2, { h2 = it }, tr("ساعة"), modifier = Modifier.weight(1f), keyboardType = KeyboardType.Number)
            MindyTextField(m2, { m2 = it }, tr("دقيقة"), modifier = Modifier.weight(1f), keyboardType = KeyboardType.Number)
            MindyTextField(s2, { s2 = it }, tr("ثانية"), modifier = Modifier.weight(1f), keyboardType = KeyboardType.Number)
        }
        Spacer(Modifier.height(16.dp))
        MindyCard(highlighted = true) {
            Text(
                if (addMode) tr("الناتج") else tr("الفرق"),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.current.textSecondary
            )
            Text(TimeTools.format(total), style = MaterialTheme.typography.headlineSmall, color = Palette.current.accent)
            Spacer(Modifier.height(4.dp))
            Text(
                "بالدقائق: ${total / 60} دقيقة",
                style = MaterialTheme.typography.labelSmall,
                color = Palette.current.textTertiary
            )
        }
    }
}
