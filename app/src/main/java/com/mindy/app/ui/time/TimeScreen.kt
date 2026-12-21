package com.mindy.app.ui.time

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mindy.app.data.prefs.TimerState
import com.mindy.app.ui.components.EmptyState
import com.mindy.app.ui.components.MindyCard
import com.mindy.app.ui.components.MindyChip
import com.mindy.app.ui.components.MindyScaffold
import com.mindy.app.util.Dates
import kotlinx.coroutines.delay
import com.mindy.app.ui.theme.Palette
import com.mindy.app.ui.i18n.tr
import com.mindy.app.ui.i18n.trf

private enum class TimeTab(val label: String) {
    STOPWATCH(tr("ساعة إيقاف")),
    COUNTDOWN(tr("مؤقت")),
    POMODORO(tr("بومودورو")),
    LOG(tr("السجل"))
}

@Composable
fun TimeScreen() {
    val viewModel: TimeViewModel = viewModel()
    val timer by viewModel.timer.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    // مؤقت شغّال بيفتح على تاب العد التنازلي، عشان المهمة المرتبطة تبان من غير ما المستخدم يدوّر
    var tab by remember { mutableStateOf(if (timer.countdownEndAt > 0) TimeTab.COUNTDOWN else TimeTab.STOPWATCH) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(200)
        }
    }

    // إنهاء المؤقت أو مرحلة البومودورو تلقائياً
    val openTasks by viewModel.openTasks.collectAsStateWithLifecycle()

    LaunchedEffect(timer.countdownEndAt, now) {
        if (timer.countdownEndAt in 1..now) viewModel.onCountdownElapsed()
    }
    LaunchedEffect(timer.pomodoroEndAt, now) {
        if (timer.pomodoroEndAt in 1..now) viewModel.onPomodoroPhaseEnded()
    }

    MindyScaffold(title = tr("إدارة الوقت"), subtitle = tr("مؤقتات تعمل في الخلفية")) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(TimeTab.values().toList()) { item ->
                    MindyChip(item.label, tab == item) { tab = item }
                }
            }
            Spacer(Modifier.height(12.dp))
            when (tab) {
                TimeTab.STOPWATCH -> StopwatchTab(timer, now, viewModel)
                TimeTab.COUNTDOWN -> CountdownTab(timer, now, viewModel, openTasks)
                TimeTab.POMODORO -> PomodoroTab(timer, now, settings.focusMinutes, settings.breakMinutes, viewModel)
                TimeTab.LOG -> LogTab(sessions, viewModel)
            }
        }
    }
}

@Composable
private fun BigTime(text: String, caption: String) {
    MindyCard(highlighted = true) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(caption, style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary)
            Spacer(Modifier.height(6.dp))
            Text(
                text,
                style = MaterialTheme.typography.displaySmall,
                color = Palette.current.accent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun StopwatchTab(timer: TimerState, now: Long, viewModel: TimeViewModel) {
    val running = timer.stopwatchStartedAt > 0L
    val elapsedMs = timer.stopwatchAccumMs +
        if (running) (now - timer.stopwatchStartedAt).coerceAtLeast(0) else 0L
    Column(Modifier.padding(16.dp)) {
        BigTime(
            text = Dates.formatDuration(elapsedMs / 1000),
            caption = if (running) tr("قيد التشغيل") else tr("متوقفة")
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { if (running) viewModel.pauseStopwatch() else viewModel.startStopwatch() },
                colors = ButtonDefaults.buttonColors(containerColor = Palette.current.accent, contentColor = Palette.current.background),
                modifier = Modifier.weight(1f)
            ) { Text(if (running) tr("إيقاف مؤقت") else tr("بدء")) }
            OutlinedButton(
                onClick = { viewModel.resetStopwatch() },
                modifier = Modifier.weight(1f)
            ) { Text(tr("تصفير"), color = Palette.current.accent) }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            tr("الساعة تستمر في العمل حتى لو أغلقت التطبيق، لأن الوقت محفوظ في قاعدة البيانات المحلية."),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.current.textTertiary
        )
    }
}

@Composable
private fun CountdownTab(
    timer: TimerState,
    now: Long,
    viewModel: TimeViewModel,
    tasks: List<com.mindy.app.data.db.TaskEntity>
) {
    val running = timer.countdownEndAt > now
    var minutes by remember { mutableStateOf(25) }
    var linkedTaskId by remember { mutableStateOf(0L) }
    val linkedTask = tasks.firstOrNull { it.id == linkedTaskId }
    Column(Modifier.padding(16.dp)) {
        if (running) {
            val remaining = ((timer.countdownEndAt - now) / 1000).coerceAtLeast(0)
            BigTime(
                text = Dates.formatDuration(remaining),
                caption = timer.countdownLabel.ifBlank { tr("مؤقت") }
            )
            Spacer(Modifier.height(16.dp))
            if (timer.countdownTaskId > 0L) {
                Text(
                    tr("المؤقت مربوط بمهمة، والجلسة هتتسجل عليها."),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.current.textSecondary
                )
                Spacer(Modifier.height(8.dp))
            }
            Button(
                onClick = { viewModel.cancelCountdown() },
                colors = ButtonDefaults.buttonColors(containerColor = Palette.current.surfaceVariant, contentColor = Palette.current.accent),
                modifier = Modifier.fillMaxWidth()
            ) { Text(tr("إلغاء المؤقت")) }
        } else {
            BigTime(text = Dates.formatDuration(minutes * 60L), caption = tr("المدة المختارة"))
            Spacer(Modifier.height(12.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(5, 10, 15, 20, 25, 30, 45, 60)) { value ->
                    MindyChip(trf("%s د", value.toString()), minutes == value) { minutes = value }
                }
            }
            if (tasks.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    tr("اربط المؤقت بمهمة (اختياري)"),
                    style = MaterialTheme.typography.labelMedium,
                    color = Palette.current.textSecondary
                )
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        MindyChip(tr("بدون مهمة"), linkedTaskId == 0L) { linkedTaskId = 0L }
                    }
                    items(tasks, key = { it.id }) { task ->
                        MindyChip(task.title, linkedTaskId == task.id) { linkedTaskId = task.id }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    viewModel.startCountdown(
                        minutes,
                        linkedTask?.title ?: "مؤقت $minutes دقيقة",
                        linkedTask?.id ?: 0L
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = Palette.current.accent, contentColor = Palette.current.background),
                modifier = Modifier.fillMaxWidth()
            ) { Text(tr("بدء المؤقت")) }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            tr("المؤقت يظهر في شريط الإشعارات ويُطلق تنبيهاً حتى لو كان التطبيق مغلقاً."),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.current.textTertiary
        )
    }
}

@Composable
private fun PomodoroTab(
    timer: TimerState,
    now: Long,
    focusMinutes: Int,
    breakMinutes: Int,
    viewModel: TimeViewModel
) {
    val running = timer.pomodoroEndAt > now
    val isFocus = timer.pomodoroPhase == "focus"
    Column(Modifier.padding(16.dp)) {
        if (running) {
            val remaining = ((timer.pomodoroEndAt - now) / 1000).coerceAtLeast(0)
            BigTime(
                text = Dates.formatDuration(remaining),
                caption = if (isFocus) tr("جلسة تركيز") else tr("فترة راحة")
            )
        } else {
            BigTime(text = "${focusMinutes} : ${breakMinutes}", caption = tr("تركيز : راحة (دقائق)"))
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("مدة التركيز"), style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary)
            Spacer(Modifier.width(10.dp))
            MindyChip("−", false) { viewModel.setFocusMinutes(focusMinutes - 5) }
            Spacer(Modifier.width(6.dp))
            Text(trf("%s د", focusMinutes.toString()), style = MaterialTheme.typography.bodyMedium, color = Palette.current.accent)
            Spacer(Modifier.width(6.dp))
            MindyChip("+", false) { viewModel.setFocusMinutes(focusMinutes + 5) }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("مدة الراحة"), style = MaterialTheme.typography.bodySmall, color = Palette.current.textSecondary)
            Spacer(Modifier.width(10.dp))
            MindyChip("−", false) { viewModel.setBreakMinutes(breakMinutes - 1) }
            Spacer(Modifier.width(6.dp))
            Text(trf("%s د", breakMinutes.toString()), style = MaterialTheme.typography.bodyMedium, color = Palette.current.accent)
            Spacer(Modifier.width(6.dp))
            MindyChip("+", false) { viewModel.setBreakMinutes(breakMinutes + 1) }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { if (running) viewModel.cancelPomodoro() else viewModel.startPomodoro() },
                colors = ButtonDefaults.buttonColors(containerColor = Palette.current.accent, contentColor = Palette.current.background),
                modifier = Modifier.weight(1f)
            ) { Text(if (running) tr("إيقاف") else tr("بدء الجلسة")) }
            if (running) {
                OutlinedButton(
                    onClick = { viewModel.onPomodoroPhaseEnded() },
                    modifier = Modifier.weight(1f)
                ) { Text(tr("تخطي"), color = Palette.current.accent) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            tr("الدورة الكاملة: تركيز ثم راحة، وتُسجَّل كل جلسة في السجل تلقائياً."),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.current.textTertiary
        )
    }
}

@Composable
private fun LogTab(sessions: List<com.mindy.app.data.db.FocusSessionEntity>, viewModel: TimeViewModel) {
    if (sessions.isEmpty()) {
        EmptyState(title = tr("لا توجد جلسات"), message = tr("ابدأ مؤقتاً أو جلسة تركيز ليظهر السجل هنا."))
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(sessions, key = { it.id }) { session ->
            MindyCard(contentPadding = PaddingValues(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(
                                if (session.type == "BREAK") Palette.current.textTertiary else Palette.current.accent,
                                CircleShape
                            )
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            when (session.type) {
                                "POMODORO" -> tr("جلسة تركيز")
                                "BREAK" -> tr("فترة راحة")
                                else -> session.label.ifBlank { tr("مؤقت") }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Palette.current.textPrimary
                        )
                        Text(
                            "${Dates.formatDate(session.startedAt)} • ${Dates.formatTime(session.startedAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Palette.current.textSecondary
                        )
                    }
                    Text(
                        Dates.formatDuration(session.actualSeconds.toLong()),
                        style = MaterialTheme.typography.labelMedium,
                        color = Palette.current.accent
                    )
                    IconButton(onClick = { viewModel.deleteSession(session) }) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = tr("حذف"),
                            tint = Palette.current.textTertiary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(80.dp)) }
    }
}
