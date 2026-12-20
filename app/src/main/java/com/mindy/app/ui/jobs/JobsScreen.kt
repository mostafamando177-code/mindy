package com.mindy.app.ui.jobs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mindy.app.data.db.JobEntity
import com.mindy.app.ui.components.EmptyState
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.MindyChip
import com.mindy.app.ui.components.MindyScaffold
import com.mindy.app.ui.components.MindyTextField
import com.mindy.app.ui.i18n.jobDisplayName
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.theme.DangerRed
import com.mindy.app.util.toast
import com.mindy.app.ui.theme.Palette
import com.mindy.app.util.Money

/**
 * شاشة الوظائف: كل وظيفة بجدولها وأجرها ويوم قبضها، والتنقل بينها بضغطة.
 * الأجر اليومي هو المسار الافتراضي؛ الوظيفة الشهرية تُخزَّن بأجرها الشهري ولا تُحسب
 * لها خصومات بعد، لأن قاعدة الخصم الشهري لسه محتاجة قرار المستخدم.
 */
@Composable
fun JobsScreen() {
    val viewModel: JobsViewModel = viewModel()
    val jobs by viewModel.jobs.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<JobEntity?>(null) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<JobEntity?>(null) }
    val message by viewModel.message.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(message) {
        message?.let {
            context.toast(it)
            viewModel.clearMessage()
        }
    }

    MindyScaffold(
        title = tr("الوظائف"),
        subtitle = tr("مصادر دخلك في مكان واحد"),
        floatingActionButton = {
            IconButton(onClick = { adding = true }) {
                Icon(Icons.Filled.Add, contentDescription = tr("إضافة وظيفة"), tint = Palette.current.accent)
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MindyCard {
                    Text(tr("وظائفك"), style = MaterialTheme.typography.titleMedium, color = Palette.current.accent)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        tr("لكل وظيفة جدولها وأجرها ويوم قبضها وسجل حضورها المستقل."),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.current.textSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        tr("عدد الوظائف: ") + jobs.size.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = Palette.current.textPrimary
                    )
                }
            }

            if (jobs.isEmpty()) {
                item {
                    EmptyState(
                        title = tr("مفيش وظائف بعد"),
                        message = tr("أضف وظيفتك الأولى من علامة + فوق.")
                    )
                }
            }

            items(jobs) { job ->
                MindyCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                jobDisplayName(job),
                                style = MaterialTheme.typography.titleMedium,
                                color = Palette.current.textPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (job.rateType == JobEntity.RATE_MONTHLY)
                                    tr("أجر شهري: ") + Money.format(job.monthlyRate)
                                else tr("أجر يومي: ") + Money.format(job.dailyRate),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Palette.current.accent
                            )
                        }
                        IconButton(onClick = { deleting = job }) {
                            Icon(Icons.Filled.Delete, contentDescription = tr("حذف"), tint = DangerRed)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        tr("مواعيد الشغل: ") + clock(job.startMinute) + " - " + clock(job.endMinute),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.current.textSecondary
                    )
                    Text(
                        tr("يوم القبض: ") + job.paydayDay.toString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.current.textSecondary
                    )
                    if (!job.isActive) {
                        Text(
                            tr("وظيفة موقوفة"),
                            style = MaterialTheme.typography.labelSmall,
                            color = Palette.current.textTertiary
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { editing = job },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Palette.current.accent,
                            contentColor = Palette.current.background
                        )
                    ) { Text(tr("تعديل")) }
                }
            }
        }
    }

    if (adding) {
        JobEditorDialog(
            job = null,
            onDismiss = { adding = false },
            onSave = { job -> viewModel.save(job); adding = false }
        )
    }
    editing?.let { job ->
        JobEditorDialog(
            job = job,
            onDismiss = { editing = null },
            onSave = { updated -> viewModel.save(updated); editing = null }
        )
    }
    deleting?.let { job ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(tr("حذف الوظيفة")) },
            text = { Text(tr("لو الوظيفة عليها حضور أو سلف، مش هتتحذف: هتتوقف ويفضل سجلها المالي كما هو. الحذف الفعلي بيحصل بس لو مفيش أي سجل.")) },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(job); deleting = null }) {
                    Text(tr("حذف"), color = DangerRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text(tr("إلغاء")) }
            }
        )
    }
}

private fun clock(minuteOfDay: Int): String =
    String.format("%02d:%02d", (minuteOfDay / 60) % 24, minuteOfDay % 60)

@Composable
internal fun JobEditorDialog(
    job: JobEntity?,
    onDismiss: () -> Unit,
    onSave: (JobEntity) -> Unit
) {
    var name by remember { mutableStateOf(job?.name ?: "") }
    var rateType by remember { mutableStateOf(job?.rateType ?: JobEntity.RATE_DAILY) }
    var rate by remember {
        mutableStateOf(
            if (job == null) "" else if (job.rateType == JobEntity.RATE_MONTHLY)
                job.monthlyRate.toString() else job.dailyRate.toString()
        )
    }
    var payday by remember { mutableStateOf((job?.paydayDay ?: 3).toString()) }
    var startHour by remember { mutableStateOf(((job?.startMinute ?: 540) / 60).toString()) }
    var endHour by remember { mutableStateOf(((job?.endMinute ?: 1020) / 60).toString()) }
    // رسالة الخطأ بتظهر في مكانها وبتمنع الحفظ، بدل ما الحفظ يعدّي بقيمة افتراضية صامتة.
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Palette.current.dialogSurface,
        title = { Text(if (job == null) tr("وظيفة جديدة") else tr("تعديل الوظيفة")) },
        text = {
            Column {
                MindyTextField(name, { name = it }, tr("اسم الوظيفة"))
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MindyChip(tr("أجر يومي"), rateType == JobEntity.RATE_DAILY) { rateType = JobEntity.RATE_DAILY }
                    MindyChip(tr("أجر شهري"), rateType == JobEntity.RATE_MONTHLY) { rateType = JobEntity.RATE_MONTHLY }
                }
                Spacer(Modifier.height(8.dp))
                MindyTextField(rate, { rate = it }, tr("قيمة الأجر"), keyboardType = KeyboardType.Decimal)
                Spacer(Modifier.height(8.dp))
                MindyTextField(payday, { payday = it }, tr("يوم القبض (١-٣١)"), keyboardType = KeyboardType.Number)
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MindyTextField(
                        startHour, { startHour = it }, tr("بداية الشغل"),
                        modifier = Modifier.weight(1f),
                        keyboardType = KeyboardType.Number
                    )
                    MindyTextField(
                        endHour, { endHour = it }, tr("نهاية الشغل"),
                        modifier = Modifier.weight(1f),
                        keyboardType = KeyboardType.Number
                    )
                }
                val shownError = error
                if (shownError != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(shownError, style = MaterialTheme.typography.bodySmall, color = com.mindy.app.ui.theme.DangerRed)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsedStartHour = startHour.trim().toIntOrNull()
                val parsedEndHour = endHour.trim().toIntOrNull()
                val parsedPayday = payday.trim().toIntOrNull()
                val parsedRateOrNull = rate.trim().toDoubleOrNull()
                error = when (
                    com.mindy.app.util.validateJobInput(
                        parsedStartHour,
                        parsedEndHour,
                        parsedPayday,
                        parsedRateOrNull
                    )
                ) {
                    com.mindy.app.util.JobInputError.START_HOUR -> tr("اكتب ساعة البداية من 0 لـ 23")
                    com.mindy.app.util.JobInputError.END_HOUR -> tr("اكتب ساعة النهاية من 0 لـ 23")
                    com.mindy.app.util.JobInputError.SAME_HOURS -> tr("البداية والنهاية ما ينفعش يكونوا نفس الساعة")
                    com.mindy.app.util.JobInputError.PAYDAY -> tr("يوم القبض من 1 لـ 31")
                    com.mindy.app.util.JobInputError.RATE -> tr("اكتب قيمة أجر صحيحة")
                    null -> null
                }
                if (error != null) return@TextButton
                val parsedRate = parsedRateOrNull ?: 0.0
                val paydayValue = parsedPayday ?: 3
                val startMinute = (parsedStartHour ?: 9) * 60
                val endMinute = (parsedEndHour ?: 17) * 60
                val base = job ?: JobEntity(name = "")
                onSave(
                    base.copy(
                        name = if (name.isBlank()) base.name else name.trim(),
                        rateType = rateType,
                        dailyRate = if (rateType == JobEntity.RATE_DAILY) parsedRate else base.dailyRate,
                        monthlyRate = if (rateType == JobEntity.RATE_MONTHLY) parsedRate else base.monthlyRate,
                        paydayDay = paydayValue,
                        startMinute = startMinute,
                        endMinute = endMinute
                    )
                )
            }) { Text(tr("حفظ")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("إلغاء")) } }
    )
}
