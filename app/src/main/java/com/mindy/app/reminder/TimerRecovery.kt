package com.mindy.app.reminder

import com.mindy.app.AppContainer
import com.mindy.app.data.db.FocusSessionEntity
import com.mindy.app.data.prefs.TimerState
import kotlinx.coroutines.flow.first

sealed class TimerDecision {
    object None : TimerDecision()
    data class Resume(val endAt: Long, val startedAt: Long, val plannedSeconds: Int) : TimerDecision()
    data class Finish(val startedAt: Long, val plannedSeconds: Int) : TimerDecision()
}

/**
 * استعادة المؤقتات بعد إعادة تشغيل الجهاز أو موت العملية.
 * القرار دالة نقية؛ التنفيذ يستخدم AlarmManager والإشعارات وقاعدة البيانات.
 */
object TimerRecovery {

    fun decideCountdown(state: TimerState, now: Long): TimerDecision {
        if (state.countdownEndAt <= 0L) return TimerDecision.None
        val planned = state.countdownTotalSec
        return if (state.countdownEndAt > now) {
            TimerDecision.Resume(
                endAt = state.countdownEndAt,
                startedAt = state.countdownEndAt - planned * 1000L,
                plannedSeconds = planned
            )
        } else {
            TimerDecision.Finish(
                startedAt = state.countdownEndAt - planned * 1000L,
                plannedSeconds = planned
            )
        }
    }

    fun decidePomodoro(state: TimerState, now: Long): TimerDecision {
        if (state.pomodoroEndAt <= 0L) return TimerDecision.None
        val planned = state.pomodoroTotalSec
        val started = if (state.pomodoroStartedAt > 0L) state.pomodoroStartedAt
        else state.pomodoroEndAt - planned * 1000L
        return if (state.pomodoroEndAt > now) {
            TimerDecision.Resume(state.pomodoroEndAt, started, planned)
        } else {
            TimerDecision.Finish(started, planned)
        }
    }

    suspend fun reconcile(container: AppContainer) {
        val state = container.settings.timerState.first()
        val now = System.currentTimeMillis()
        val scheduler = container.reminders
        val notifier = container.notifier

        when (val decision = decideCountdown(state, now)) {
            is TimerDecision.Resume -> {
                val label = state.countdownLabel.ifBlank { "مؤقت" }
                scheduler.scheduleTimer(
                    decision.endAt,
                    label,
                    decision.startedAt,
                    decision.plannedSeconds,
                    "COUNTDOWN"
                )
                notifier.showOngoingTimer(label, "متابعة المؤقت", decision.endAt, true)
            }
            is TimerDecision.Finish -> {
                recordIfMissing(
                    container,
                    type = "COUNTDOWN",
                    label = state.countdownLabel.ifBlank { "مؤقت" },
                    startedAt = decision.startedAt,
                    plannedSeconds = decision.plannedSeconds
                )
                container.settings.clearCountdown()
                notifier.cancel(Notifier.ID_ONGOING_TIMER)
                notifier.notify(
                    id = 70_001,
                    title = "انتهى المؤقت",
                    text = state.countdownLabel.ifBlank { "مؤقت" },
                    channel = Notifier.CHANNEL_TIMERS
                )
            }
            TimerDecision.None -> Unit
        }

        when (val decision = decidePomodoro(state, now)) {
            is TimerDecision.Resume -> {
                val label = if (state.pomodoroPhase == "break") "فترة راحة" else "جلسة تركيز"
                val type = if (state.pomodoroPhase == "break") "BREAK" else "POMODORO"
                scheduler.scheduleTimer(decision.endAt, label, decision.startedAt, decision.plannedSeconds, type)
                notifier.showOngoingTimer(label, "متابعة الجلسة", decision.endAt, true)
            }
            is TimerDecision.Finish -> {
                val type = if (state.pomodoroPhase == "break") "BREAK" else "POMODORO"
                recordIfMissing(
                    container,
                    type = type,
                    label = if (state.pomodoroPhase == "break") "فترة راحة" else "جلسة تركيز",
                    startedAt = decision.startedAt,
                    plannedSeconds = decision.plannedSeconds
                )
                container.settings.clearPomodoro()
                notifier.cancel(Notifier.ID_ONGOING_TIMER)
            }
            TimerDecision.None -> Unit
        }
    }

    private suspend fun recordIfMissing(
        container: AppContainer,
        type: String,
        label: String,
        startedAt: Long,
        plannedSeconds: Int
    ) {
        if (startedAt <= 0L || plannedSeconds <= 0) return
        val already = container.focusRepo.all().any { it.startedAt == startedAt && it.type == type }
        if (already) return
        container.focusRepo.save(
            FocusSessionEntity(
                type = type,
                label = label,
                startedAt = startedAt,
                endedAt = startedAt + plannedSeconds * 1000L,
                plannedSeconds = plannedSeconds,
                actualSeconds = plannedSeconds,
                isCompleted = true
            )
        )
    }
}
