package com.mindy.app.ui.calendar

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mindy.app.MindyApp
import com.mindy.app.data.db.EventEntity
import com.mindy.app.data.db.TaskEntity
import com.mindy.app.data.prefs.WorkSchedule
import com.mindy.app.reminder.ReminderScheduler
import com.mindy.app.util.Dates
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class CalendarView { MONTH, WEEK, DAY }

class CalendarViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as MindyApp).container
    private val repo = container.eventRepo
    private val taskRepo = container.taskRepo
    private val reminders = container.reminders

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    private val _view = MutableStateFlow(CalendarView.MONTH)
    val view: StateFlow<CalendarView> = _view.asStateFlow()

    private val _visibleMonth = MutableStateFlow(LocalDate.now().withDayOfMonth(1))
    val visibleMonth: StateFlow<LocalDate> = _visibleMonth.asStateFlow()

    val events: StateFlow<List<EventEntity>> = repo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tasks: StateFlow<List<TaskEntity>> = taskRepo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val workSchedule: StateFlow<WorkSchedule> = container.settings.settings
        .map { it.workSchedule }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WorkSchedule())

    fun saveWorkSchedule(schedule: WorkSchedule) {
        val clean = schedule.normalized()
        viewModelScope.launch {
            container.settings.setWorkEnabled(clean.enabled)
            container.settings.setWorkDays(clean.encodeDays())
            container.settings.setWorkHours(clean.startMinute, clean.endMinute)
        }
    }

    fun select(date: LocalDate) {
        _selectedDate.value = date
        _visibleMonth.value = date.withDayOfMonth(1)
    }

    fun setView(view: CalendarView) { _view.value = view }

    fun nextMonth() { _visibleMonth.value = _visibleMonth.value.plusMonths(1) }
    fun previousMonth() { _visibleMonth.value = _visibleMonth.value.minusMonths(1) }
    fun nextWeek() { select(_selectedDate.value.plusWeeks(1)) }
    fun previousWeek() { select(_selectedDate.value.minusWeeks(1)) }
    fun nextDay() { select(_selectedDate.value.plusDays(1)) }
    fun previousDay() { select(_selectedDate.value.minusDays(1)) }
    fun today() { select(LocalDate.now()) }

    fun save(event: EventEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val id = repo.save(event)
            val saved = repo.all().firstOrNull { it.id == id }
            if (saved != null) reminders.armEvent(saved)
            onDone()
        }
    }

    fun delete(event: EventEntity) {
        viewModelScope.launch {
            reminders.cancelIdentity(ReminderScheduler.eventIdentity(event.id))
            repo.delete(event)
        }
    }

    fun eventsOn(date: LocalDate): List<EventEntity> {
        val start = Dates.startOfDay(date)
        val end = Dates.endOfDay(date)
        return events.value.filter { it.startAt in start..end }.sortedBy { it.startAt }
    }

    fun tasksOn(date: LocalDate): List<TaskEntity> {
        val start = Dates.startOfDay(date)
        val end = Dates.endOfDay(date)
        return tasks.value.filter { it.dueAt != null && it.dueAt in start..end }.sortedBy { it.dueAt }
    }
}
