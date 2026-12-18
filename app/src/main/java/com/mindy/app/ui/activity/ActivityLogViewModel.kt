package com.mindy.app.ui.activity

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mindy.app.MindyApp
import com.mindy.app.data.db.ActivityLogEntity
import com.mindy.app.data.repo.ActivityLogRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * سجل النشاط: عرض فقط. البحث بالوصف، والفلترة بالقسم ونوع العملية،
 * والترتيب بالأحدث أولًا (الاستعلام نفسه بيرتّب بـ at DESC).
 */
class ActivityLogViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = (app as MindyApp).container.activityLog

    private val _items = MutableStateFlow<List<ActivityLogEntity>>(emptyList())
    val items: StateFlow<List<ActivityLogEntity>> = _items.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _section = MutableStateFlow<String?>(null)
    val section: StateFlow<String?> = _section.asStateFlow()

    private val _action = MutableStateFlow<String?>(null)
    val action: StateFlow<String?> = _action.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            _items.value = repo.search(
                section = _section.value,
                action = _action.value,
                query = _query.value
            )
        }
    }

    fun setQuery(value: String) {
        _query.value = value
        refresh()
    }

    fun toggleSection(value: String) {
        _section.value = if (_section.value == value) null else value
        refresh()
    }

    fun toggleAction(value: String) {
        _action.value = if (_action.value == value) null else value
        refresh()
    }

    fun clearFilters() {
        _query.value = ""
        _section.value = null
        _action.value = null
        refresh()
    }

    /** الأقسام المعروضة بالفلتر، بنفس ترتيب ثوابت المستودع. */
    val sections: List<String> = listOf(
        ActivityLogRepository.Section.TASKS,
        ActivityLogRepository.Section.NOTES,
        ActivityLogRepository.Section.EVENTS,
        ActivityLogRepository.Section.HABITS,
        ActivityLogRepository.Section.FINANCE,
        ActivityLogRepository.Section.DEBTS,
        ActivityLogRepository.Section.BUDGETS,
        ActivityLogRepository.Section.WORK,
        ActivityLogRepository.Section.JOBS,
        ActivityLogRepository.Section.WALLETS,
        ActivityLogRepository.Section.SAVINGS,
        ActivityLogRepository.Section.PROJECTS,
        ActivityLogRepository.Section.GOALS
    )

    val actions: List<String> = listOf(
        ActivityLogRepository.Action.ADD,
        ActivityLogRepository.Action.EDIT,
        ActivityLogRepository.Action.DELETE
    )
}
