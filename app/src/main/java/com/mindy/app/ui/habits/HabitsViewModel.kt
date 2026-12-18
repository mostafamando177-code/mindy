package com.mindy.app.ui.habits

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mindy.app.MindyApp
import com.mindy.app.data.db.HabitEntity
import com.mindy.app.data.repo.HabitWithLogs
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HabitsViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as MindyApp).container
    private val repo = container.habitRepo
    private val reminders = container.reminders

    val habits: StateFlow<List<HabitWithLogs>> = combine(
        repo.observeHabits(),
        repo.observeLogs()
    ) { habits, logs ->
        habits.map { habit -> HabitWithLogs(habit, logs.filter { it.habitId == habit.id }) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun toggle(habitId: Long) {
        viewModelScope.launch {
            if (repo.toggleToday(habitId)) {
                container.sounds.play(com.mindy.app.util.SoundEvent.HABIT_DONE)
            }
        }
    }

    fun toggleOn(habitId: Long, epochDay: Long) {
        viewModelScope.launch {
            if (repo.toggleOn(habitId, epochDay)) {
                container.sounds.play(com.mindy.app.util.SoundEvent.HABIT_DONE)
            }
        }
    }

    fun save(habit: HabitEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val id = repo.saveHabit(habit)
            container.sounds.play(com.mindy.app.util.SoundEvent.SAVE_OK)
            val saved = repo.allHabits().firstOrNull { it.id == id }
            if (saved != null) {
                if (saved.reminderHour == null) reminders.cancelHabit(saved.id)
                else reminders.armHabit(saved)
            }
            onDone()
        }
    }

    fun delete(habit: HabitEntity) {
        viewModelScope.launch {
            reminders.cancelHabit(habit.id)
            repo.deleteHabit(habit)
        }
    }
}
