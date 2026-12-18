package com.mindy.app.ui.time

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mindy.app.MindyApp
import com.mindy.app.data.db.FocusSessionEntity
import com.mindy.app.data.prefs.AppSettings
import com.mindy.app.data.prefs.TimerState
import com.mindy.app.reminder.Notifier
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.mindy.app.ui.i18n.tr

class TimeViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as MindyApp).container
    private val settingsRepo = container.settings
    private val focusRepo = container.focusRepo
    private val notifier = container.notifier
    private val reminders = container.reminders
    private val taskRepo = container.taskRepo

    /** مهام مفتوحة لربط المؤقت بواحدة منها (أقرب ١٢ مهمة). */
    val openTasks: StateFlow<List<com.mindy.app.data.db.TaskEntity>> = taskRepo.observeAll()
        .map { list -> list.filter { !it.isCompleted }.take(12) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val timer: StateFlow<TimerState> = settingsRepo.timerState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TimerState())

    val settings: StateFlow<AppSettings> = settingsRepo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val sessions: StateFlow<List<FocusSessionEntity>> = focusRepo.observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun elapsedStopwatchMs(state: TimerState, now: Long): Long =
        state.stopwatchAccumMs + if (state.stopwatchStartedAt > 0L) (now - state.stopwatchStartedAt).coerceAtLeast(0) else 0L

    fun startStopwatch() {
        viewModelScope.launch {
            val current = timer.value
            settingsRepo.saveStopwatch(System.currentTimeMillis(), current.stopwatchAccumMs)
            notifier.showOngoingTimer(tr("ساعة الإيقاف"), tr("قيد التشغيل"), System.currentTimeMillis(), false)
        }
    }

    fun pauseStopwatch() {
        viewModelScope.launch {
            val current = timer.value
            val elapsed = elapsedStopwatchMs(current, System.currentTimeMillis())
            settingsRepo.saveStopwatch(0L, elapsed)
            notifier.cancel(Notifier.ID_ONGOING_TIMER)
        }
    }

    fun resetStopwatch() {
        viewModelScope.launch {
            settingsRepo.saveStopwatch(0L, 0L)
            notifier.cancel(Notifier.ID_ONGOING_TIMER)
        }
    }

    fun startCountdown(minutes: Int, label: String = tr("مؤقت"), taskId: Long = 0L) {
        viewModelScope.launch {
            val startedAt = System.currentTimeMillis()
            val endAt = startedAt + minutes * 60_000L
            val totalSeconds = minutes * 60
            settingsRepo.saveCountdown(endAt, totalSeconds, label, taskId)
            reminders.scheduleTimer(endAt, label, startedAt, totalSeconds, "COUNTDOWN", taskId)
            notifier.showOngoingTimer(label, "ينتهي بعد $minutes دقيقة", endAt, true)
        }
    }

    fun cancelCountdown() {
        viewModelScope.launch {
            reminders.cancelTimer()
            settingsRepo.clearCountdown()
            notifier.cancel(Notifier.ID_ONGOING_TIMER)
        }
    }

    fun startPomodoro() {
        viewModelScope.launch {
            val focusMinutes = settings.value.focusMinutes
            val startedAt = System.currentTimeMillis()
            val endAt = startedAt + focusMinutes * 60_000L
            settingsRepo.savePomodoro(endAt, "focus", focusMinutes * 60, 0, startedAt)
            reminders.scheduleTimer(endAt, tr("جلسة تركيز"), startedAt, focusMinutes * 60, "POMODORO")
            notifier.showOngoingTimer(tr("جلسة تركيز"), tr("استمر حتى النهاية"), endAt, true)
        }
    }

    fun cancelPomodoro() {
        viewModelScope.launch {
            reminders.cancelTimer()
            settingsRepo.clearPomodoro()
            notifier.cancel(Notifier.ID_ONGOING_TIMER)
        }
    }

    /** ينادى عند انتهاء مرحلة من البومودورو */
    fun onPomodoroPhaseEnded() {
        viewModelScope.launch {
            container.sounds.play(com.mindy.app.util.SoundEvent.TIMER_END)
            val current = timer.value
            if (current.pomodoroPhase == "focus") {
                val breakMinutes = settings.value.breakMinutes
                val startedAt = System.currentTimeMillis()
                val endAt = startedAt + breakMinutes * 60_000L
                settingsRepo.savePomodoro(endAt, "break", breakMinutes * 60, current.pomodoroRound + 1, startedAt)
                reminders.scheduleTimer(endAt, tr("فترة راحة"), startedAt, breakMinutes * 60, "BREAK")
                notifier.showOngoingTimer(tr("فترة راحة"), tr("خذ نفسًا"), endAt, true)
            } else {
                reminders.cancelTimer()
                settingsRepo.clearPomodoro()
                notifier.cancel(Notifier.ID_ONGOING_TIMER)
            }
        }
    }

    fun onCountdownElapsed() {
        viewModelScope.launch {
            container.sounds.play(com.mindy.app.util.SoundEvent.TIMER_END)
            settingsRepo.clearCountdown()
            notifier.cancel(Notifier.ID_ONGOING_TIMER)
        }
    }

    fun setFocusMinutes(value: Int) {
        viewModelScope.launch { settingsRepo.setFocusMinutes(value) }
    }

    fun setBreakMinutes(value: Int) {
        viewModelScope.launch { settingsRepo.setBreakMinutes(value) }
    }

    fun deleteSession(session: FocusSessionEntity) {
        viewModelScope.launch { focusRepo.delete(session) }
    }
}
